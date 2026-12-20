package com.example.sanivox

import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class Movimiento(val fecha: String, val desde: String, val hacia: String)

/** Texto que tenía la transcripción hasta que se editó en [fecha]. */
data class Version(val fecha: String, val texto: String)

/** Transcripción guardada en un fichero <millis>.txt. */
data class Transcripcion(
    val archivo: File,
    val millis: Long,
    val fecha: String,
    val texto: String,
    val movimientos: List<Movimiento> = emptyList(),
    val versiones: List<Version> = emptyList()
) {
    val editada: Boolean get() = versiones.isNotEmpty()
    /** Texto tal como se dictó. */
    val original: String get() = versiones.firstOrNull()?.texto ?: texto

    val id: String get() = archivo.absolutePath
    val hora: String get() = fecha.substringAfter(' ', fecha)
    val carpeta: String get() = archivo.parentFile?.name.orEmpty()
    /** Carpeta en la que se grabó. */
    val origen: String get() = movimientos.firstOrNull()?.desde ?: carpeta
    /** Resumen de dónde viene, o null si nunca se ha movido. */
    val traza: String? get() {
        val m = movimientos.lastOrNull() ?: return null
        val ultimo = "traída de ${m.desde} el ${m.fecha}"
        return if (movimientos.size == 1) ultimo.replaceFirstChar { it.uppercase() } else "Grabada en $origen · $ultimo"
    }
}

/** Línea del registro de cambios. */
data class EntradaRegistro(val fecha: String, val accion: String, val detalle: String)

/** Transcripción en la papelera. [carpeta] es de la que se borró. */
data class Eliminada(
    val archivo: File,
    val carpeta: String,
    val fechaBorrado: String,
    val millisBorrado: Long,
    val transcripcion: Transcripcion
)

/**
 * Carpetas y transcripciones en disco: raiz/<carpeta>/<millis>.txt. Cada fichero empieza con los
 * metadatos («#movida|fecha|desde|hacia» por cada movimiento y «#version|fecha|texto anterior» por
 * cada edición) y termina con «dd-MM-yyyy HH:mm:ss → texto».
 *
 * Lo borrado va a [papelera] como <millis borrado>_<millis original>.txt, con una primera línea
 * «#borrada|fecha|carpeta» seguida del fichero original tal cual.
 *
 * Las operaciones que cambian datos se apuntan en raiz/registro.log, que solo crece. En el registro
 * no se guarda el texto de las transcripciones, solo carpeta y fecha.
 *
 * No depende de Android para poder probarla con JUnit.
 */
class AlmacenTranscripciones(
    private val raiz: File,
    private val papelera: File = File(raiz.parentFile, "papelera"),
    private val cifrado: Cifrado = SinCifrado
) {

    companion object {
        const val CARPETA_GENERAL = "General"
        const val SEPARADOR = "→"
        const val PATRON_FECHA = "dd-MM-yyyy HH:mm:ss"
        private const val PREFIJO_MOVIDA = "#movida|"
        private const val PREFIJO_VERSION = "#version|"
        private const val PREFIJO_BORRADA = "#borrada|"
        const val DIAS_PAPELERA = 30
        private const val DIA_MS = 24L * 60 * 60 * 1000
        private const val LONGITUD_MAXIMA_NOMBRE = 40
        // '|' está prohibido en los nombres porque se usa como separador en los metadatos y el registro.
        private val CARACTERES_PROHIBIDOS = Regex("[\\\\/:*?\"<>|]")
    }

    private val archivoRegistro = File(raiz, "registro.log")

    init {
        File(raiz, CARPETA_GENERAL).mkdirs()
    }

    private fun formato() = SimpleDateFormat(PATRON_FECHA, Locale.getDefault())
    private fun dir(carpeta: String) = File(raiz, carpeta)

    fun carpetas(): List<String> {
        val nombres = raiz.listFiles()?.filter { it.isDirectory }?.map { it.name }.orEmpty()
        return (nombres + CARPETA_GENERAL).distinct().sortedWith(String.CASE_INSENSITIVE_ORDER)
    }

    fun existe(carpeta: String) = dir(carpeta).isDirectory

    /** Devuelve el mensaje de error, o null si el nombre es válido. */
    fun validarNombre(nombre: String, ignorar: String? = null): String? {
        val n = nombre.trim()
        return when {
            n.isEmpty() -> "El nombre no puede estar vacío"
            n.length > LONGITUD_MAXIMA_NOMBRE -> "El nombre no puede tener más de $LONGITUD_MAXIMA_NOMBRE caracteres"
            n == "." || n == ".." || CARACTERES_PROHIBIDOS.containsMatchIn(n) ->
                "El nombre no puede contener los caracteres \\ / : * ? \" < > |"
            !n.equals(ignorar, ignoreCase = true) &&
                carpetas().any { it.equals(n, ignoreCase = true) } -> "Ya existe una carpeta con ese nombre"
            else -> null
        }
    }

    fun crearCarpeta(nombre: String): String? {
        validarNombre(nombre)?.let { return it }
        if (!dir(nombre.trim()).mkdirs()) return "No se pudo crear la carpeta"
        registrar("Carpeta creada", nombre.trim())
        return null
    }

    fun renombrarCarpeta(actual: String, nuevo: String): String? {
        if (actual == CARPETA_GENERAL) return "La carpeta General no se puede renombrar"
        validarNombre(nuevo, ignorar = actual)?.let { return it }
        val n = nuevo.trim()
        val destino = dir(n)
        if (actual == n) return null
        // Solo cambian mayúsculas: se pasa por un nombre temporal por si el sistema de ficheros no las distingue.
        val ok = if (actual.equals(n, ignoreCase = true)) {
            val tmp = dir("$actual.tmp_${System.nanoTime()}")
            dir(actual).renameTo(tmp) && tmp.renameTo(destino)
        } else dir(actual).renameTo(destino)
        if (!ok) return "No se pudo renombrar la carpeta"
        registrar("Carpeta renombrada", "$actual → $n")
        return null
    }

    /** Sus transcripciones van a la papelera; al restaurarlas se vuelve a crear la carpeta. */
    fun borrarCarpeta(nombre: String, instante: Date = Date()): String? {
        if (nombre == CARPETA_GENERAL) return "La carpeta General no se puede eliminar"
        val enviadas = try {
            aPapelera(leer(nombre), instante, registrarCada = false)
        } catch (e: IOException) {
            return "No se pudo eliminar la carpeta"
        }
        if (!dir(nombre).deleteRecursively()) return "No se pudo eliminar la carpeta"
        registrar("Carpeta eliminada", "$nombre (${enviadas.size} transcripciones a la papelera)", formato().format(instante))
        return null
    }

    /** Se escribe en un .tmp y se renombra para no dejar ficheros a medias. */
    @Throws(IOException::class)
    fun guardar(carpeta: String, texto: String, instante: Date = Date()): Transcripcion {
        val d = dir(carpeta).apply { mkdirs() }
        val archivo = libre(d, instante.time)
        val millis = archivo.nameWithoutExtension.toLong()
        escribir(archivo, formato().format(Date(millis)), texto.trim(), emptyList(), emptyList())
        return leerArchivo(archivo)!!
    }

    /**
     * Cambia el texto y guarda el anterior como versión, de modo que el original nunca se pierde.
     * Si el texto no cambia, no hace nada.
     */
    @Throws(IOException::class)
    fun editar(t: Transcripcion, nuevoTexto: String, instante: Date = Date()): Transcripcion {
        val texto = nuevoTexto.replace(Regex("\\s+"), " ").trim()
        if (texto.isEmpty()) throw IOException("El texto no puede estar vacío")
        val actual = leerArchivo(t.archivo) ?: throw IOException("La transcripción ya no existe")
        if (texto == actual.texto) return actual
        val fecha = formato().format(instante)
        escribir(actual.archivo, actual.fecha, texto, actual.movimientos, actual.versiones + Version(fecha, actual.texto))
        registrar("Transcripción editada", "${actual.fecha} (${actual.carpeta})", fecha)
        return leerArchivo(actual.archivo)!!
    }

    /**
     * Mueve las transcripciones a [destino] y añade el movimiento a cada una. Las que ya están en
     * [destino] se ignoran. Devuelve cuántas se han movido.
     */
    @Throws(IOException::class)
    fun mover(transcripciones: Collection<Transcripcion>, destino: String, instante: Date = Date()): Int {
        if (!existe(destino)) throw IOException("La carpeta «$destino» no existe")
        val fecha = formato().format(instante)
        val d = dir(destino)
        var movidas = 0
        for (t in transcripciones) {
            if (t.carpeta == destino || !t.archivo.exists()) continue
            val nuevo = libre(d, t.millis)
            escribir(nuevo, t.fecha, t.texto, t.movimientos + Movimiento(fecha, t.carpeta, destino), t.versiones)
            if (!t.archivo.delete()) {
                nuevo.delete()
                throw IOException("No se pudo mover la transcripción de las ${t.hora}")
            }
            registrar("Cambio de carpeta", "${t.fecha}: ${t.carpeta} → $destino", fecha)
            movidas++
        }
        return movidas
    }

    /**
     * Transcripciones de la carpeta en orden cronológico.
     * @param filtro texto a buscar en el contenido o en la fecha
     * @param dia cualquier instante del día a mostrar, o null para todos
     */
    fun leer(carpeta: String, filtro: String? = null, dia: Long? = null): List<Transcripcion> {
        val rango = dia?.let { rangoDelDia(it) }
        return dir(carpeta).listFiles { f -> f.isFile && f.name.endsWith(".txt") }
            .orEmpty()
            .mapNotNull { leerArchivo(it) }
            .filter { rango == null || it.millis in rango }
            .filter { filtro.isNullOrBlank() || coincide(it, filtro) }
            .sortedBy { it.millis }
    }

    fun coincide(t: Transcripcion, filtro: String): Boolean {
        val f = filtro.trim()
        return t.texto.contains(f, ignoreCase = true) || t.fecha.contains(f)
    }

    /**
     * Envía las transcripciones a la papelera. Se trabaja por fichero, no por texto, para no
     * llevarse duplicados. Devuelve lo enviado, que sirve para deshacer.
     */
    @Throws(IOException::class)
    fun borrar(transcripciones: Collection<Transcripcion>, instante: Date = Date()): List<Eliminada> =
        aPapelera(transcripciones, instante, registrarCada = true)

    @Throws(IOException::class)
    fun borrarTodas(carpeta: String, instante: Date = Date()): List<Eliminada> =
        aPapelera(leer(carpeta), instante, registrarCada = true)

    /** Contenido de la papelera, lo más reciente primero. */
    fun papelera(): List<Eliminada> =
        papelera.listFiles { f -> f.isFile && f.name.endsWith(".txt") }.orEmpty()
            .mapNotNull { leerEliminada(it) }
            .sortedWith(compareByDescending<Eliminada> { it.millisBorrado }.thenByDescending { it.transcripcion.millis })

    /** Devuelve cada una a su carpeta, que se crea si ya no existe. */
    @Throws(IOException::class)
    fun restaurar(eliminadas: Collection<Eliminada>): Int {
        var n = 0
        for (e in eliminadas) {
            if (!e.archivo.exists()) continue
            val d = dir(e.carpeta).apply { mkdirs() }
            val destino = libre(d, e.transcripcion.millis)
            val contenido = leerTexto(e.archivo).lines().filterNot { it.startsWith(PREFIJO_BORRADA) }.joinToString("\n")
            escribirTexto(destino, contenido)
            e.archivo.delete()
            registrar("Restaurada", "${e.transcripcion.fecha} (${e.carpeta})")
            n++
        }
        return n
    }

    fun eliminarDefinitivamente(eliminadas: Collection<Eliminada>): Int {
        val borradas = eliminadas.filter { it.archivo.delete() }
        borradas.forEach { registrar("Eliminada definitivamente", "${it.transcripcion.fecha} (${it.carpeta})") }
        return borradas.size
    }

    fun vaciarPapelera(): Int {
        val n = papelera().count { it.archivo.delete() }
        if (n > 0) registrar("Papelera vaciada", "$n transcripciones")
        return n
    }

    /** Elimina lo que lleva más de [DIAS_PAPELERA] días en la papelera. */
    fun purgarPapelera(ahora: Date = Date()): Int {
        val limite = ahora.time - DIAS_PAPELERA * DIA_MS
        val caducadas = papelera().filter { it.millisBorrado < limite }
        val n = caducadas.count { it.archivo.delete() }
        if (n > 0) registrar("Papelera purgada", "$n transcripciones con más de $DIAS_PAPELERA días", formato().format(ahora))
        return n
    }

    private fun aPapelera(transcripciones: Collection<Transcripcion>, instante: Date, registrarCada: Boolean): List<Eliminada> {
        papelera.mkdirs()
        val fecha = formato().format(instante)
        val enviadas = mutableListOf<Eliminada>()
        for (t in transcripciones) {
            if (!t.archivo.exists()) continue
            var borrado = instante.time
            var archivo = File(papelera, "${borrado}_${t.millis}.txt")
            while (archivo.exists()) { borrado++; archivo = File(papelera, "${borrado}_${t.millis}.txt") }
            escribirTexto(archivo, "$PREFIJO_BORRADA$fecha|${t.carpeta}\n" + leerTexto(t.archivo))
            if (!t.archivo.delete()) {
                archivo.delete()
                throw IOException("No se pudo borrar la transcripción de las ${t.hora}")
            }
            if (registrarCada) registrar("Enviada a la papelera", "${t.fecha} (${t.carpeta})", fecha)
            leerEliminada(archivo)?.let { enviadas += it }
        }
        return enviadas
    }

    private fun leerEliminada(archivo: File): Eliminada? = try {
        val partes = archivo.nameWithoutExtension.split('_')
        val lineas = leerTexto(archivo).lines()
        val cabecera = lineas.firstOrNull()?.takeIf { it.startsWith(PREFIJO_BORRADA) }?.removePrefix(PREFIJO_BORRADA)?.split('|', limit = 2)
        val millisOriginal = partes.getOrNull(1)?.toLongOrNull()
        val millisBorrado = partes.getOrNull(0)?.toLongOrNull()
        if (cabecera == null || cabecera.size != 2 || millisOriginal == null || millisBorrado == null) null
        else Eliminada(
            archivo, cabecera[1], cabecera[0], millisBorrado,
            parsear(archivo, lineas.drop(1), millisOriginal)
        )
    } catch (e: IOException) {
        null
    }

    fun registrar(accion: String, detalle: String, fecha: String = formato().format(Date())) {
        try {
            archivoRegistro.appendText("$fecha|$accion|${detalle.replace('\n', ' ')}\n")
        } catch (_: IOException) {
            // El registro no debe impedir la operación que se está registrando.
        }
    }

    /** Registro de cambios, del más reciente al más antiguo. */
    fun registro(): List<EntradaRegistro> {
        if (!archivoRegistro.exists()) return emptyList()
        return archivoRegistro.readLines()
            .mapNotNull { linea ->
                val p = linea.split('|', limit = 3)
                if (p.size == 3) EntradaRegistro(p[0], p[1], p[2]) else null
            }
            .asReversed()
    }

    @Throws(IOException::class)
    private fun leerTexto(archivo: File) = String(cifrado.descifrar(archivo.readBytes()))

    /**
     * Cifra los ficheros que quedan sin cifrar de versiones anteriores. No cambia su contenido ni
     * su nombre. Devuelve cuántos ha cifrado.
     */
    fun cifrarPendientes(): Int {
        val carpetasYPapelera = raiz.listFiles { f -> f.isDirectory }.orEmpty().toList() + papelera
        var n = 0
        for (f in carpetasYPapelera.flatMap { d -> d.listFiles { f -> f.isFile && f.name.endsWith(".txt") }.orEmpty().toList() }) {
            try {
                val bytes = f.readBytes()
                if (cifrado.estaCifrado(bytes)) continue
                escribirTexto(f, String(bytes))
                n++
            } catch (_: IOException) {
                // Se reintenta la próxima vez.
            }
        }
        if (n > 0) registrar("Transcripciones cifradas", "$n ficheros de versiones anteriores")
        return n
    }

    private fun libre(d: File, desde: Long): File {
        var millis = desde
        var archivo = File(d, "$millis.txt")
        while (archivo.exists()) { millis++; archivo = File(d, "$millis.txt") }
        return archivo
    }

    @Throws(IOException::class)
    private fun escribir(archivo: File, fecha: String, texto: String, movimientos: List<Movimiento>, versiones: List<Version>) {
        val contenido = buildString {
            movimientos.forEach { append("$PREFIJO_MOVIDA${it.fecha}|${it.desde}|${it.hacia}\n") }
            versiones.forEach { append("$PREFIJO_VERSION${it.fecha}|${it.texto.replace('\n', ' ')}\n") }
            append("$fecha $SEPARADOR $texto")
        }
        escribirTexto(archivo, contenido)
    }

    @Throws(IOException::class)
    private fun escribirTexto(archivo: File, contenido: String) {
        val tmp = File(archivo.parentFile, archivo.nameWithoutExtension + ".tmp")
        tmp.writeBytes(cifrado.cifrar(contenido.toByteArray()))
        // En Linux renameTo sustituye el destino; en Windows (tests) hay que borrarlo antes.
        if (!tmp.renameTo(archivo) && !(archivo.delete() && tmp.renameTo(archivo))) {
            tmp.delete()
            throw IOException("No se pudo guardar la transcripción")
        }
    }

    private fun leerArchivo(archivo: File): Transcripcion? = try {
        parsear(archivo, leerTexto(archivo).lines(), archivo.nameWithoutExtension.toLongOrNull() ?: archivo.lastModified())
    } catch (e: IOException) {
        null
    }

    private fun parsear(archivo: File, lineas: List<String>, millis: Long): Transcripcion {
        val (cabecera, cuerpo) = lineas.partition { it.startsWith(PREFIJO_MOVIDA) || it.startsWith(PREFIJO_VERSION) }
        val movimientos = cabecera.filter { it.startsWith(PREFIJO_MOVIDA) }.mapNotNull { linea ->
            val p = linea.removePrefix(PREFIJO_MOVIDA).split('|')
            if (p.size == 3) Movimiento(p[0], p[1], p[2]) else null
        }
        val versiones = cabecera.filter { it.startsWith(PREFIJO_VERSION) }.mapNotNull { linea ->
            val p = linea.removePrefix(PREFIJO_VERSION).split('|', limit = 2)
            if (p.size == 2) Version(p[0], p[1]) else null
        }
        val contenido = cuerpo.joinToString("\n").trim()
        return if (contenido.contains(SEPARADOR)) {
            Transcripcion(
                archivo, millis,
                contenido.substringBefore(SEPARADOR).trim(),
                contenido.substringAfter(SEPARADOR).trim(),
                movimientos, versiones
            )
        } else {
            Transcripcion(archivo, millis, formato().format(Date(millis)), contenido, movimientos, versiones)
        }
    }

    private fun rangoDelDia(instante: Long): LongRange {
        val c = Calendar.getInstance().apply {
            timeInMillis = instante
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val inicio = c.timeInMillis
        c.add(Calendar.DAY_OF_MONTH, 1)
        return inicio until c.timeInMillis
    }
}
