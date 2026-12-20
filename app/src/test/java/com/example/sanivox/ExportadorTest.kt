package com.example.sanivox

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ExportadorTest {

    private val lista = listOf(
        Transcripcion(File("1.txt"), 1L, "10-05-2025 09:30:00", "TA 12/8 & FC < 100"),
        Transcripcion(File("2.txt"), 2L, "10-05-2025 09:31:00", "Paciente \"estable\"")
    )

    @Test
    fun escaparXmlEvitaDocumentosInvalidos() {
        assertEquals("a &amp; b &lt; c &gt; d &quot;e&quot; &apos;f&apos;", Exportador.escaparXml("a & b < c > d \"e\" 'f'"))
    }

    // Escenario: Exportar en XML
    @Test
    fun exportarXmlIncluyeSoloLasTranscripcionesRecibidas() {
        val xml = Exportador.construirXml("Aviso <1>", lista.take(1))
        assertTrue(xml.contains("carpeta=\"Aviso &lt;1&gt;\""))
        assertTrue(xml.contains("<contenido>TA 12/8 &amp; FC &lt; 100</contenido>"))
        assertFalse(xml.contains("estable"))
        // El documento resultante se puede analizar sin errores.
        javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(xml.byteInputStream())
    }

    // Escenario: Exportar en JSON
    @Test
    fun exportarJson() {
        val json = org.json.JSONObject(Exportador.construirJson("General", lista))
        assertEquals("General", json.getString("carpeta"))
        val items = json.getJSONArray("transcripciones")
        assertEquals(2, items.length())
        assertEquals("Paciente \"estable\"", items.getJSONObject(1).getString("contenido"))
        assertFalse(items.getJSONObject(0).has("movimientos"))
    }

    @Test
    fun laExportacionIncluyeLosMovimientos() {
        val movida = lista[0].copy(movimientos = listOf(Movimiento("10-05-2025 10:00:00", "General", "Aviso 1")))
        val item = org.json.JSONObject(Exportador.construirJson("Aviso 1", listOf(movida)))
            .getJSONArray("transcripciones").getJSONObject(0)
        assertEquals("General", item.getString("origen"))
        assertEquals("General", item.getJSONArray("movimientos").getJSONObject(0).getString("desde"))

        val xml = Exportador.construirXml("Aviso 1", listOf(movida))
        assertTrue(xml.contains("<origen>General</origen>"))
        javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.byteInputStream())
    }

    @Test
    fun laExportacionIncluyeElTextoOriginalDeLasEditadas() {
        val editada = lista[0].copy(versiones = listOf(Version("10-05-2025 09:40:00", "tension doce ocho")))
        val item = org.json.JSONObject(Exportador.construirJson("General", listOf(editada)))
            .getJSONArray("transcripciones").getJSONObject(0)
        assertEquals("tension doce ocho", item.getJSONArray("versionesAnteriores").getJSONObject(0).getString("textoAnterior"))

        val xml = Exportador.construirXml("General", listOf(editada))
        assertTrue(xml.contains("<version editadaEl=\"10-05-2025 09:40:00\">tension doce ocho</version>"))
        javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.byteInputStream())
    }
}
