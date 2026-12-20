package com.example.sanivox

import android.app.ActivityManager
import android.content.Context
import android.content.res.AssetManager
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.vosk.Model
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Carga del modelo de Vosk.
 *
 * Orden de búsqueda: almacenamiento externo de la app, copia interna y assets del APK
 * (que se copian a almacenamiento interno la primera vez). Si hay dos modelos se usa el completo.
 */
object ModeloVosk {
    const val COMPLETO = "vosk-model-es-0.42"
    const val LIGERO = "vosk-model-small-es-0.42"
    private val NOMBRES = listOf(COMPLETO, LIGERO)
    const val FRECUENCIA_MUESTREO = 16000.0f
    private const val MARCA = ".copia_completa"
    private const val MARGEN_ESPACIO = 200L * 1024 * 1024
    private const val MB = 1024L * 1024
    private const val TAG = "Sanivox"

    @Volatile
    var modelo: Model? = null
        private set

    @Volatile
    var nombreCargado: String? = null
        private set
    @Volatile
    private var directorioCargado: File? = null

    private fun interno(context: Context, nombre: String) = File(context.filesDir, nombre)
    private fun externo(context: Context, nombre: String) = context.getExternalFilesDir(null)?.let { File(it, nombre) }

    /** Localiza, copia si hace falta y carga el modelo. [onProgreso] recibe valores entre 0 y 1. */
    suspend fun preparar(context: Context, onProgreso: (Float) -> Unit): Model = withContext(Dispatchers.IO) {
        modelo?.let { return@withContext it }
        val (nombre, dir) = localizar(context, onProgreso)
        comprobarFicheros(dir)
        comprobarMemoria(context, nombre, dir)
        Log.i(TAG, "Cargando $nombre desde ${dir.absolutePath}")
        val inicio = System.currentTimeMillis()
        val cargado = try {
            Model(dir.absolutePath)
        } catch (e: IOException) {
            throw IOException("El modelo de voz está dañado o incompleto. Pulsa «Reintentar» para prepararlo de nuevo.", e)
        } catch (e: UnsatisfiedLinkError) {
            throw IOException("Este dispositivo no es compatible con el reconocimiento de voz (se necesita un procesador de 64 bits).", e)
        } catch (e: OutOfMemoryError) {
            throw IOException("No hay memoria suficiente para cargar el modelo de voz.", e)
        }
        Log.i(TAG, "Modelo cargado en ${System.currentTimeMillis() - inicio} ms")
        modelo = cargado
        nombreCargado = nombre
        directorioCargado = dir
        cargado
    }

    private fun localizar(context: Context, onProgreso: (Float) -> Unit): Pair<String, File> {
        for (nombre in NOMBRES) {
            val ext = externo(context, nombre) ?: continue
            if (tieneFicheros(ext)) {
                if (!File(ext, "am/final.mdl").canRead()) {
                    throw IOException("No se puede leer el modelo de voz en ${ext.absolutePath}.")
                }
                return nombre to ext
            }
        }
        for (nombre in NOMBRES) {
            val int = interno(context, nombre)
            if (File(int, MARCA).exists()) return nombre to int
        }
        val assets = context.assets
        for (nombre in NOMBRES) {
            val archivos = mutableListOf<String>()
            listar(assets, nombre, archivos)
            if (archivos.isNotEmpty()) {
                copiar(context, nombre, archivos, onProgreso)
                return nombre to interno(context, nombre)
            }
        }
        // Copia interna sin fichero de marca (hecha fuera de la app).
        for (nombre in NOMBRES) {
            val int = interno(context, nombre)
            if (tieneFicheros(int)) return nombre to int
        }
        Log.w(TAG, "Modelo no encontrado en ${context.getExternalFilesDir(null)}, ${context.filesDir} ni en assets")
        throw IOException("No se ha encontrado el modelo de voz.")
    }

    /** Borra las copias internas para que la siguiente preparación empiece de cero. */
    suspend fun borrarCopia(context: Context) = withContext(Dispatchers.IO) {
        liberar()
        for (nombre in NOMBRES) {
            interno(context, nombre).deleteRecursively()
            File(context.filesDir, "$nombre.tmp").deleteRecursively()
        }
    }

    fun liberar() {
        modelo?.close()
        modelo = null
        nombreCargado = null
        directorioCargado = null
    }

    /**
     * Copia el modelo desde assets. Se escribe en una carpeta temporal que solo se renombra al
     * terminar, para no dar por buena una copia interrumpida.
     */
    private fun copiar(context: Context, nombre: String, archivos: List<String>, onProgreso: (Float) -> Unit) {
        val assets = context.assets
        // En assets, available() devuelve el tamaño completo del fichero.
        val tamanos = archivos.associateWith { ruta -> assets.open(ruta).use { it.available().toLong() } }
        val total = tamanos.values.sum().coerceAtLeast(1)
        val destinoFinal = interno(context, nombre)

        // Copia de una versión anterior sin marca: si los tamaños cuadran se reutiliza.
        if (destinoFinal.isDirectory && tamanos.all { (ruta, tam) -> File(destinoFinal, ruta.removePrefix("$nombre/")).length() == tam }) {
            File(destinoFinal, MARCA).writeText("ok")
            onProgreso(1f)
            return
        }
        destinoFinal.deleteRecursively()
        val tmp = File(context.filesDir, "$nombre.tmp")
        tmp.deleteRecursively()

        val libre = context.filesDir.usableSpace
        if (libre < total + MARGEN_ESPACIO) {
            throw IOException(
                "No hay espacio suficiente para el modelo de voz. Se necesitan unos ${(total + MARGEN_ESPACIO) / MB} MB " +
                    "libres y hay ${libre / MB} MB."
            )
        }

        var copiados = 0L
        var ultimoAviso = -1
        val buffer = ByteArray(256 * 1024)
        for (ruta in archivos) {
            val destino = File(tmp, ruta.removePrefix("$nombre/"))
            destino.parentFile?.mkdirs()
            assets.open(ruta).use { entrada ->
                FileOutputStream(destino).use { salida ->
                    while (true) {
                        val leidos = entrada.read(buffer)
                        if (leidos < 0) break
                        salida.write(buffer, 0, leidos)
                        copiados += leidos
                        val porcentaje = (copiados * 100 / total).toInt()
                        if (porcentaje != ultimoAviso) {
                            ultimoAviso = porcentaje
                            onProgreso(porcentaje / 100f)
                        }
                    }
                }
            }
        }
        File(tmp, MARCA).writeText("ok")
        if (!tmp.renameTo(destinoFinal)) {
            throw IOException("No se pudo preparar la carpeta del modelo de voz.")
        }
        Log.i(TAG, "Modelo $nombre copiado (${total / MB} MB)")
    }

    private fun listar(assets: AssetManager, ruta: String, salida: MutableList<String>) {
        val hijos = try { assets.list(ruta) } catch (e: IOException) { null } ?: return
        if (hijos.isEmpty()) {
            // list() devuelve vacío tanto para un fichero como para una carpeta inexistente.
            if (ruta.contains('/')) salida += ruta
        } else hijos.forEach { listar(assets, "$ruta/$it", salida) }
    }

    private fun grafo(dir: File) = File(dir, "graph/HCLG.fst").exists() || File(dir, "graph/Gr.fst").exists()

    private fun tieneFicheros(dir: File) =
        File(dir, "am/final.mdl").exists() && File(dir, "conf/model.conf").exists() && grafo(dir)

    private fun comprobarFicheros(dir: File) {
        val faltan = listOf("am/final.mdl", "conf/model.conf").filterNot { File(dir, it).exists() }.toMutableList()
        if (!grafo(dir)) faltan += "graph/HCLG.fst"
        if (faltan.isNotEmpty()) {
            throw IOException("Faltan ficheros del modelo de voz: ${faltan.joinToString()}. Pulsa «Reintentar».")
        }
    }

    /**
     * El modelo completo ocupa más de 2 GB en RAM. Si no cabe, se avisa antes de cargarlo
     * en lugar de dejar que el sistema cierre la app.
     */
    private fun comprobarMemoria(context: Context, nombre: String, dir: File) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
        val info = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val necesario = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() } * 13 / 10
        if (info.availMem < necesario) {
            val consejo = if (nombre == COMPLETO) " Prueba con el modelo ligero." else ""
            throw IOException(
                "Memoria insuficiente para el modelo de voz: necesita unos ${necesario / MB} MB y hay " +
                    "${info.availMem / MB} MB libres.$consejo"
            )
        }
    }

    /** Indica si la palabra está en graph/words.txt, o null si todavía no hay modelo. */
    suspend fun estaEnVocabulario(context: Context, palabra: String): Boolean? = withContext(Dispatchers.IO) {
        val dir = directorioCargado
            ?: NOMBRES.flatMap { listOfNotNull(externo(context, it), interno(context, it)) }.firstOrNull { tieneFicheros(it) }
            ?: return@withContext null
        val words = File(dir, "graph/words.txt")
        if (!words.exists()) return@withContext null
        val buscada = palabra.trim().lowercase()
        words.useLines { lineas -> lineas.any { it.substringBefore(' ') == buscada } }
    }
}
