package com.example.sanivox

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Calendar
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class CifradoTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var raiz: File
    private lateinit var clave: SecretKey
    private lateinit var a: AlmacenTranscripciones

    private fun nuevaClave(): SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Before
    fun preparar() {
        raiz = tmp.newFolder("transcripciones")
        clave = nuevaClave()
        a = AlmacenTranscripciones(raiz, cifrado = CifradoAesGcm { clave })
    }

    private fun instante(minuto: Int) = Calendar.getInstance().apply {
        clear(); set(2025, Calendar.MAY, 10, 9, minuto, 0)
    }.time

    private fun contenidoEnDisco(t: Transcripcion) = String(t.archivo.readBytes(), Charsets.ISO_8859_1)

    // CA-12.1
    @Test
    fun elFicheroGuardadoNoContieneElTextoEnClaro() {
        val t = a.guardar("General", "paciente con dolor torácico", instante(0))
        val disco = contenidoEnDisco(t)
        assertFalse(disco.contains("dolor"))
        assertFalse(disco.contains("10-05-2025"))
    }

    // CA-12.2
    @Test
    fun seLeeLoCifradoConTodoSuHistorial() {
        a.crearCarpeta("Aviso 1")
        val t = a.guardar("General", "tension 12 8", instante(0))
        a.mover(listOf(a.editar(t, "tensión 12/8", instante(1))), "Aviso 1", instante(2))

        val leida = AlmacenTranscripciones(raiz, cifrado = CifradoAesGcm { clave }).leer("Aviso 1").single()
        assertEquals("tensión 12/8", leida.texto)
        assertEquals("tension 12 8", leida.original)
        assertEquals("General", leida.origen)
        assertEquals("10-05-2025 09:00:00", leida.fecha)
        assertFalse(contenidoEnDisco(leida).contains("General"))
    }

    // CA-12.3
    @Test
    fun lasTranscripcionesAntiguasSeCifranSinPerderNada() {
        val sinCifrar = AlmacenTranscripciones(raiz)
        sinCifrar.crearCarpeta("Aviso 2")
        sinCifrar.guardar("General", "primera", instante(0))
        sinCifrar.guardar("Aviso 2", "segunda", instante(1))
        sinCifrar.borrar(listOf(sinCifrar.guardar("General", "borrada", instante(2))))

        assertEquals(3, a.cifrarPendientes())
        assertEquals(0, a.cifrarPendientes())

        assertEquals(listOf("primera"), a.leer("General").map { it.texto })
        assertEquals(listOf("segunda"), a.leer("Aviso 2").map { it.texto })
        assertEquals(listOf("borrada"), a.papelera().map { it.transcripcion.texto })
        (a.leer("General") + a.leer("Aviso 2") + a.papelera().map { it.transcripcion }).forEach {
            assertFalse(contenidoEnDisco(it).contains("→"))
        }
    }

    // CA-12.4
    @Test
    fun laPapeleraTambienSeCifra() {
        a.borrar(listOf(a.guardar("General", "dato clínico", instante(0))))
        val e = a.papelera().single()
        assertFalse(String(e.archivo.readBytes(), Charsets.ISO_8859_1).contains("clínico"))
        assertEquals("General", e.carpeta)

        a.restaurar(listOf(e))
        assertEquals("dato clínico", a.leer("General").single().texto)
    }

    // CA-12.5
    @Test
    fun unFicheroManipuladoSeIgnora() {
        val t = a.guardar("General", "original", instante(0))
        a.guardar("General", "intacta", instante(1))
        val bytes = t.archivo.readBytes()
        bytes[bytes.size - 1] = (bytes[bytes.size - 1].toInt() xor 1).toByte()
        t.archivo.writeBytes(bytes)

        assertEquals(listOf("intacta"), a.leer("General").map { it.texto })
    }

    // CA-12.5
    @Test
    fun unFicheroDeOtraClaveSeIgnora() {
        AlmacenTranscripciones(raiz, cifrado = CifradoAesGcm(nuevaClave().let { k -> { k } })).guardar("General", "ajena", instante(0))
        a.guardar("General", "propia", instante(1))
        assertEquals(listOf("propia"), a.leer("General").map { it.texto })
    }

    @Test
    fun cifrarDosVecesLoMismoDaResultadosDistintos() {
        val c = CifradoAesGcm { clave }
        val x = c.cifrar("hola".toByteArray())
        val y = c.cifrar("hola".toByteArray())
        assertFalse(x.contentEquals(y))
        assertTrue(c.estaCifrado(x))
        assertEquals("hola", String(c.descifrar(y)))
    }
}
