package com.example.sanivox

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.widget.Toast
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Exportador {

    enum class Formato(val extension: String, val mime: String) {
        PDF("pdf", "application/pdf"),
        JSON("json", "application/json"),
        XML("xml", "text/xml")
    }

    /**
     * Las exportaciones van sin cifrar porque son para compartirlas. Se borran al abrir la app para
     * que no queden copias en claro.
     */
    fun limpiar(context: Context) {
        File(context.cacheDir, "exportaciones").listFiles()?.forEach { it.delete() }
    }

    /** Genera el fichero en cacheDir/exportaciones. Llamar fuera del hilo principal. */
    fun exportar(context: Context, formato: Formato, carpeta: String, lista: List<Transcripcion>): File {
        require(lista.isNotEmpty()) { "No hay transcripciones que exportar" }
        val dir = File(context.cacheDir, "exportaciones").apply {
            mkdirs()
            listFiles()?.forEach { it.delete() }
        }
        val sello = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val nombreSeguro = carpeta.replace(Regex("[^\\p{L}\\p{N}_-]"), "_")
        val archivo = File(dir, "sanivox_${nombreSeguro}_$sello.${formato.extension}")
        when (formato) {
            Formato.JSON -> archivo.writeText(construirJson(carpeta, lista))
            Formato.XML -> archivo.writeText(construirXml(carpeta, lista))
            Formato.PDF -> escribirPdf(archivo, carpeta, lista)
        }
        return archivo
    }

    fun construirJson(carpeta: String, lista: List<Transcripcion>): String {
        val array = JSONArray()
        lista.forEach { t ->
            val item = JSONObject().put("fecha", t.fecha).put("contenido", t.texto)
            if (t.movimientos.isNotEmpty()) {
                item.put("origen", t.origen)
                val movs = JSONArray()
                t.movimientos.forEach { m ->
                    movs.put(JSONObject().put("fecha", m.fecha).put("desde", m.desde).put("hacia", m.hacia))
                }
                item.put("movimientos", movs)
            }
            if (t.editada) {
                val vers = JSONArray()
                t.versiones.forEach { v -> vers.put(JSONObject().put("editadaEl", v.fecha).put("textoAnterior", v.texto)) }
                item.put("versionesAnteriores", vers)
            }
            array.put(item)
        }
        return JSONObject()
            .put("carpeta", carpeta)
            .put("generado", ahora())
            .put("transcripciones", array)
            .toString(2)
    }

    fun construirXml(carpeta: String, lista: List<Transcripcion>): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        append("<transcripciones carpeta=\"${escaparXml(carpeta)}\">\n")
        lista.forEach { t ->
            append("  <transcripcion>\n")
            append("    <fecha>${escaparXml(t.fecha)}</fecha>\n")
            append("    <contenido>${escaparXml(t.texto)}</contenido>\n")
            if (t.movimientos.isNotEmpty()) {
                append("    <origen>${escaparXml(t.origen)}</origen>\n")
                append("    <movimientos>\n")
                t.movimientos.forEach { m ->
                    append("      <movimiento fecha=\"${escaparXml(m.fecha)}\" desde=\"${escaparXml(m.desde)}\" hacia=\"${escaparXml(m.hacia)}\"/>\n")
                }
                append("    </movimientos>\n")
            }
            if (t.editada) {
                append("    <versionesAnteriores>\n")
                t.versiones.forEach { v ->
                    append("      <version editadaEl=\"${escaparXml(v.fecha)}\">${escaparXml(v.texto)}</version>\n")
                }
                append("    </versionesAnteriores>\n")
            }
            append("  </transcripcion>\n")
        }
        append("</transcripciones>\n")
    }

    fun escaparXml(texto: String): String = texto
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    /** A4 (595x842 pt) con salto de página automático. */
    private fun escribirPdf(archivo: File, carpeta: String, lista: List<Transcripcion>) {
        val ancho = 595
        val alto = 842
        val margen = 48f
        val anchoUtil = ancho - 2 * margen

        val pTitulo = Paint().apply { isAntiAlias = true; textSize = 18f; typeface = Typeface.DEFAULT_BOLD }
        val pSub = Paint().apply { isAntiAlias = true; textSize = 11f; color = Color.DKGRAY }
        val pFecha = Paint().apply { isAntiAlias = true; textSize = 10f; color = Color.rgb(30, 90, 160); typeface = Typeface.DEFAULT_BOLD }
        val pTexto = Paint().apply { isAntiAlias = true; textSize = 12f }
        val pPie = Paint().apply { isAntiAlias = true; textSize = 9f; color = Color.GRAY }

        val doc = PdfDocument()
        var pagina: PdfDocument.Page? = null
        var numero = 0
        var y = 0f

        fun cerrarPagina() {
            pagina?.let {
                it.canvas.drawText("Sanivox · página $numero", margen, alto - 24f, pPie)
                doc.finishPage(it)
            }
            pagina = null
        }
        fun nuevaPagina() {
            cerrarPagina()
            numero++
            pagina = doc.startPage(PdfDocument.PageInfo.Builder(ancho, alto, numero).create())
            y = margen
        }
        fun reservar(altura: Float) {
            if (pagina == null || y + altura > alto - margen - 16f) nuevaPagina()
        }
        fun linea(texto: String, paint: Paint, altura: Float) {
            reservar(altura)
            y += altura
            pagina!!.canvas.drawText(texto, margen, y, paint)
        }

        try {
            linea("Informe de transcripciones", pTitulo, 22f)
            linea("Carpeta: $carpeta · ${lista.size} registros · generado el ${ahora()}", pSub, 16f)
            y += 12f
            lista.forEach { t ->
                reservar(14f + 16f) // que la fecha no quede sola al final de la página
                linea(t.fecha, pFecha, 14f)
                t.traza?.let { linea(it, pPie, 12f) }
                t.versiones.lastOrNull()?.let { v ->
                    dividirEnLineas("Editada el ${v.fecha}. Texto original: ${t.original}", pPie, anchoUtil).forEach { linea(it, pPie, 12f) }
                }
                dividirEnLineas(t.texto, pTexto, anchoUtil).forEach { linea(it, pTexto, 16f) }
                y += 8f
            }
            cerrarPagina()
            FileOutputStream(archivo).use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
    }

    // Las palabras más largas que una línea se cortan.
    private fun dividirEnLineas(texto: String, paint: Paint, anchoMax: Float): List<String> {
        val lineas = mutableListOf<String>()
        var actual = ""
        for (palabraOriginal in texto.split(" ").filter { it.isNotEmpty() }) {
            var palabra = palabraOriginal
            while (paint.measureText(palabra) > anchoMax) {
                if (actual.isNotEmpty()) { lineas += actual; actual = "" }
                val corte = paint.breakText(palabra, true, anchoMax, null).coerceAtLeast(1)
                lineas += palabra.substring(0, corte)
                palabra = palabra.substring(corte)
            }
            val tentativa = if (actual.isEmpty()) palabra else "$actual $palabra"
            if (paint.measureText(tentativa) <= anchoMax) {
                actual = tentativa
            } else {
                lineas += actual
                actual = palabra
            }
        }
        if (actual.isNotEmpty()) lineas += actual
        return lineas.ifEmpty { listOf("") }
    }

    fun compartir(context: Context, archivo: File, formato: Formato) {
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", archivo)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = formato.mime
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, archivo.name)
                clipData = ClipData.newRawUri(archivo.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Compartir ${archivo.name}"))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "No hay ninguna aplicación para compartir el archivo", Toast.LENGTH_LONG).show()
        } catch (e: IllegalArgumentException) {
            Toast.makeText(context, "No se pudo compartir el archivo", Toast.LENGTH_LONG).show()
        }
    }

    private fun ahora() = SimpleDateFormat(AlmacenTranscripciones.PATRON_FECHA, Locale.getDefault()).format(Date())
}
