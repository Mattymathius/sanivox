package com.example.sanivox

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.Calendar

class AlmacenTranscripcionesTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var a: AlmacenTranscripciones

    @Before
    fun preparar() {
        a = AlmacenTranscripciones(tmp.newFolder("transcripciones"))
    }

    private fun instante(dia: Int, hora: Int, minuto: Int) = Calendar.getInstance().apply {
        clear(); set(2025, Calendar.MAY, dia, hora, minuto, 0)
    }.time

    // Escenario: Crear carpeta
    @Test
    fun crearCarpeta() {
        assertNull(a.crearCarpeta("Turno noche"))
        assertTrue("Turno noche" in a.carpetas())
        assertTrue(AlmacenTranscripciones.CARPETA_GENERAL in a.carpetas())
    }

    @Test
    fun crearCarpetaConNombreRepetidoOVacioDaError() {
        a.crearCarpeta("Turno noche")
        assertNotNull(a.crearCarpeta("turno NOCHE"))
        assertNotNull(a.crearCarpeta("   "))
        assertNotNull(a.crearCarpeta("a/b"))
        assertNotNull(a.crearCarpeta(".."))
    }

    // Escenario: Renombrar carpeta
    @Test
    fun renombrarCarpetaConservaLasTranscripciones() {
        a.crearCarpeta("Aviso 1")
        a.guardar("Aviso 1", "paciente consciente")
        assertNull(a.renombrarCarpeta("Aviso 1", "Accidente A-6"))
        assertFalse(a.existe("Aviso 1"))
        assertEquals(1, a.leer("Accidente A-6").size)
    }

    // Escenario: Eliminar carpeta
    @Test
    fun eliminarCarpeta() {
        a.crearCarpeta("Prueba")
        a.guardar("Prueba", "texto")
        assertNull(a.borrarCarpeta("Prueba"))
        assertFalse(a.existe("Prueba"))
    }

    @Test
    fun laCarpetaGeneralEstaProtegida() {
        assertNotNull(a.borrarCarpeta(AlmacenTranscripciones.CARPETA_GENERAL))
        assertNotNull(a.renombrarCarpeta(AlmacenTranscripciones.CARPETA_GENERAL, "Otra"))
        assertTrue(a.existe(AlmacenTranscripciones.CARPETA_GENERAL))
    }

    // Escenario: Guardar transcripción con fecha y hora
    @Test
    fun guardarYLeerEnOrdenCronologico() {
        a.guardar("General", "segunda", instante(10, 14, 5))
        a.guardar("General", "primera", instante(10, 9, 30))
        val lista = a.leer("General")
        assertEquals(listOf("primera", "segunda"), lista.map { it.texto })
        assertEquals("10-05-2025 09:30:00", lista[0].fecha)
        assertEquals("09:30:00", lista[0].hora)
    }

    @Test
    fun dosTranscripcionesEnElMismoInstanteNoSeSobrescriben() {
        val t = instante(10, 9, 30)
        a.guardar("General", "uno", t)
        a.guardar("General", "dos", t)
        assertEquals(2, a.leer("General").size)
    }

    // Escenario: Buscar por texto
    @Test
    fun buscarPorTextoSinDistinguirMayusculas() {
        a.guardar("General", "Dolor torácico opresivo", instante(10, 9, 0))
        a.guardar("General", "Glucemia normal", instante(10, 9, 5))
        assertEquals(listOf("Dolor torácico opresivo"), a.leer("General", filtro = "TORÁCICO").map { it.texto })
    }

    // Escenario: Filtrar por fecha
    @Test
    fun filtrarPorDia() {
        a.guardar("General", "día diez", instante(10, 23, 59))
        a.guardar("General", "día once", instante(11, 0, 1))
        val dia = instante(11, 12, 0).time
        assertEquals(listOf("día once"), a.leer("General", dia = dia).map { it.texto })
    }

    // Escenario: Borrar transcripciones seleccionadas
    @Test
    fun borrarSeleccionadasNoBorraDuplicados() {
        val t1 = a.guardar("General", "repetido", instante(10, 9, 0))
        a.guardar("General", "repetido", instante(10, 9, 1))
        assertEquals(1, a.borrar(listOf(t1)).size)
        assertEquals(1, a.leer("General").size)
    }

    // Escenario: Borrar todas las transcripciones
    @Test
    fun borrarTodas() {
        a.guardar("General", "uno")
        a.guardar("General", "dos")
        assertEquals(2, a.borrarTodas("General").size)
        assertTrue(a.leer("General").isEmpty())
    }

    // CA-11.1
    @Test
    fun borrarEnviaALaPapelera() {
        a.crearCarpeta("Aviso 1")
        val t = a.guardar("Aviso 1", "dolor abdominal", instante(10, 9, 0))
        a.borrar(listOf(t), instante(10, 10, 0))

        assertTrue(a.leer("Aviso 1").isEmpty())
        val e = a.papelera().single()
        assertEquals("Aviso 1", e.carpeta)
        assertEquals("10-05-2025 10:00:00", e.fechaBorrado)
        assertEquals("dolor abdominal", e.transcripcion.texto)
        assertEquals("10-05-2025 09:00:00", e.transcripcion.fecha)
    }

    // CA-11.2
    @Test
    fun restaurarDevuelveLaTranscripcionIntacta() {
        a.crearCarpeta("A")
        val original = a.editar(a.guardar("General", "texto", instante(10, 9, 0)), "texto corregido", instante(10, 9, 5))
        a.mover(listOf(original), "A", instante(10, 9, 10))
        a.borrar(a.leer("A"))

        assertEquals(1, a.restaurar(a.papelera()))

        assertTrue(a.papelera().isEmpty())
        val r = a.leer("A").single()
        assertEquals("texto corregido", r.texto)
        assertEquals("10-05-2025 09:00:00", r.fecha)
        assertEquals("texto", r.original)
        assertEquals("General", r.origen)
        assertEquals(instante(10, 9, 0).time, r.millis)
    }

    // CA-11.3 y CA-11.4
    @Test
    fun eliminarCarpetaEnviaSusTranscripcionesALaPapeleraYRestaurarLaRecrea() {
        a.crearCarpeta("Aviso 2")
        a.guardar("Aviso 2", "uno", instante(10, 9, 0))
        a.guardar("Aviso 2", "dos", instante(10, 9, 1))
        assertNull(a.borrarCarpeta("Aviso 2"))
        assertFalse(a.existe("Aviso 2"))
        assertEquals(2, a.papelera().size)

        a.restaurar(a.papelera())
        assertTrue(a.existe("Aviso 2"))
        assertEquals(listOf("uno", "dos"), a.leer("Aviso 2").map { it.texto })
    }

    @Test
    fun restaurarNoSobrescribeUnaTranscripcionDelMismoInstante() {
        val momento = instante(10, 9, 0)
        a.borrar(listOf(a.guardar("General", "borrada", momento)))
        a.guardar("General", "nueva", momento)
        a.restaurar(a.papelera())
        assertEquals(setOf("borrada", "nueva"), a.leer("General").map { it.texto }.toSet())
    }

    @Test
    fun laPapeleraMuestraPrimeroLoMasReciente() {
        a.borrar(listOf(a.guardar("General", "primera")), instante(10, 9, 0))
        a.borrar(listOf(a.guardar("General", "segunda")), instante(10, 10, 0))
        assertEquals(listOf("segunda", "primera"), a.papelera().map { it.transcripcion.texto })
    }

    // CA-11.5
    @Test
    fun loQueLlevaMasDe30DiasSeEliminaDefinitivamente() {
        a.borrar(listOf(a.guardar("General", "antigua")), instante(1, 9, 0))
        a.borrar(listOf(a.guardar("General", "reciente")), instante(20, 9, 0))

        assertEquals(1, a.purgarPapelera(Calendar.getInstance().apply { clear(); set(2025, Calendar.JUNE, 5) }.time))
        assertEquals(listOf("reciente"), a.papelera().map { it.transcripcion.texto })
    }

    // CA-11.6
    @Test
    fun vaciarYEliminarDefinitivamente() {
        a.borrar(listOf(a.guardar("General", "uno"), a.guardar("General", "dos"), a.guardar("General", "tres")))
        assertEquals(1, a.eliminarDefinitivamente(a.papelera().take(1)))
        assertEquals(2, a.papelera().size)
        assertEquals(2, a.vaciarPapelera())
        assertTrue(a.papelera().isEmpty())
        assertTrue(a.leer("General").isEmpty())
    }

    // CA-11.7: deshacer = restaurar justo lo que devolvió el borrado
    @Test
    fun deshacerElUltimoBorrado() {
        a.borrar(listOf(a.guardar("General", "otra")))
        val borradas = a.borrar(listOf(a.guardar("General", "por error")))
        a.restaurar(borradas)
        assertEquals(listOf("por error"), a.leer("General").map { it.texto })
        assertEquals(listOf("otra"), a.papelera().map { it.transcripcion.texto })
    }

    // CA-11.8
    @Test
    fun laPapeleraQuedaEnElRegistro() {
        a.borrar(listOf(a.guardar("General", "x", instante(10, 9, 0))))
        a.restaurar(a.papelera())
        a.borrar(a.leer("General"))
        a.vaciarPapelera()
        assertEquals(
            listOf("Papelera vaciada", "Enviada a la papelera", "Restaurada", "Enviada a la papelera"),
            a.registro().map { it.accion }
        )
    }

    // Escenario: Mover transcripciones a otra carpeta
    @Test
    fun moverTranscripcionesGuardaElOrigen() {
        a.crearCarpeta("Aviso 1")
        val t = a.guardar("General", "dolor torácico", instante(10, 9, 0))
        a.guardar("General", "se queda", instante(10, 9, 1))

        assertEquals(1, a.mover(listOf(t), "Aviso 1", instante(10, 10, 0)))

        assertEquals(listOf("se queda"), a.leer("General").map { it.texto })
        val movida = a.leer("Aviso 1").single()
        assertEquals("dolor torácico", movida.texto)
        assertEquals("10-05-2025 09:00:00", movida.fecha)
        assertEquals("General", movida.origen)
        assertEquals(listOf(Movimiento("10-05-2025 10:00:00", "General", "Aviso 1")), movida.movimientos)
        assertEquals("Traída de General el 10-05-2025 10:00:00", movida.traza)
    }

    @Test
    fun variosMovimientosConservanElHistorialCompleto() {
        a.crearCarpeta("A")
        a.crearCarpeta("B")
        a.guardar("General", "texto", instante(10, 9, 0))
        a.mover(a.leer("General"), "A", instante(10, 10, 0))
        a.mover(a.leer("A"), "B", instante(10, 11, 0))

        val t = a.leer("B").single()
        assertEquals(listOf("General", "A"), t.movimientos.map { it.desde })
        assertEquals("General", t.origen)
        assertEquals("Grabada en General · traída de A el 10-05-2025 11:00:00", t.traza)
    }

    @Test
    fun moverAUnaCarpetaConElMismoInstanteNoSobrescribe() {
        a.crearCarpeta("A")
        val momento = instante(10, 9, 0)
        a.guardar("A", "ya estaba", momento)
        a.mover(listOf(a.guardar("General", "llega", momento)), "A")
        assertEquals(setOf("ya estaba", "llega"), a.leer("A").map { it.texto }.toSet())
    }

    @Test
    fun moverALaMismaCarpetaNoHaceNada() {
        val t = a.guardar("General", "texto")
        assertEquals(0, a.mover(listOf(t), "General"))
        assertTrue(a.leer("General").single().movimientos.isEmpty())
    }

    @Test(expected = java.io.IOException::class)
    fun moverAUnaCarpetaInexistenteDaError() {
        a.mover(listOf(a.guardar("General", "texto")), "No existe")
    }

    @Test
    fun elRegistroApuntaLosCambiosSinGuardarElTexto() {
        a.crearCarpeta("Aviso 1")
        val t = a.guardar("General", "dato clínico", instante(10, 9, 0))
        a.mover(listOf(t), "Aviso 1", instante(10, 10, 0))
        a.borrar(a.leer("Aviso 1"))

        val registro = a.registro()
        assertEquals(listOf("Enviada a la papelera", "Cambio de carpeta", "Carpeta creada"), registro.map { it.accion })
        assertEquals("10-05-2025 09:00:00: General → Aviso 1", registro[1].detalle)
        assertFalse(registro.any { it.detalle.contains("dato clínico") })
    }

    // Escenario: Corregir una transcripción
    @Test
    fun editarConservaElTextoOriginal() {
        val t = a.guardar("General", "tensión ciento veinte ochenta", instante(10, 9, 0))
        val e1 = a.editar(t, "TA 120/80", instante(10, 9, 30))
        val e2 = a.editar(e1, "TA 120/80 mmHg", instante(10, 9, 45))

        val leida = a.leer("General").single()
        assertEquals("TA 120/80 mmHg", leida.texto)
        assertEquals("10-05-2025 09:00:00", leida.fecha)
        assertEquals("tensión ciento veinte ochenta", leida.original)
        assertEquals(
            listOf(Version("10-05-2025 09:30:00", "tensión ciento veinte ochenta"), Version("10-05-2025 09:45:00", "TA 120/80")),
            leida.versiones
        )
        assertEquals(e2, leida)
    }

    @Test
    fun editarSinCambiosNoCreaVersion() {
        val t = a.guardar("General", "texto")
        assertFalse(a.editar(t, "  texto ").editada)
    }

    @Test(expected = java.io.IOException::class)
    fun editarConTextoVacioDaError() {
        a.editar(a.guardar("General", "texto"), "   ")
    }

    @Test
    fun moverUnaTranscripcionEditadaConservaSusVersiones() {
        a.crearCarpeta("A")
        val t = a.editar(a.guardar("General", "original"), "corregido | con barra")
        a.mover(listOf(t), "A")
        val movida = a.leer("A").single()
        assertEquals("corregido | con barra", movida.texto)
        assertEquals("original", movida.original)
        assertEquals("General", movida.origen)
    }

    @Test
    fun leeElFormatoDeLaVersionAnterior() {
        // La versión anterior guardaba el texto sin fecha; se toma la del nombre del fichero.
        val dir = java.io.File(tmp.root, "transcripciones/General")
        val millis = instante(10, 8, 0).time
        java.io.File(dir, "$millis.txt").writeText("texto antiguo")
        val t = a.leer("General").single()
        assertEquals("texto antiguo", t.texto)
        assertEquals("10-05-2025 08:00:00", t.fecha)
    }
}
