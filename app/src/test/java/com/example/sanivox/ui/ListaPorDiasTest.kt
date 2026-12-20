package com.example.sanivox.ui

import com.example.sanivox.Transcripcion
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.util.Calendar
import java.util.Locale

class ListaPorDiasTest {
    private val es = Locale("es")
    private fun fecha(a: Int, m: Int, d: Int, h: Int = 12) =
        Calendar.getInstance().apply { clear(); set(a, m - 1, d, h, 0) }.timeInMillis
    private fun t(millis: Long) = Transcripcion(File("$millis.txt"), millis, "", "texto")

    private val ahora = fecha(2026, 12, 18, 9)

    @Test
    fun hoyYAyerSeNombranAsi() {
        assertEquals("Hoy", tituloDia(fecha(2026, 12, 18, 0), ahora, es))
        assertEquals("Ayer", tituloDia(fecha(2026, 12, 17, 23), ahora, es))
    }

    @Test
    fun losDemasDiasLlevanLaFechaYElAnioSoloSiEsOtro() {
        assertEquals("Miércoles, 16 de diciembre", tituloDia(fecha(2026, 12, 16), ahora, es))
        assertEquals("Miércoles, 31 de diciembre de 2025", tituloDia(fecha(2025, 12, 31), ahora, es))
    }

    @Test
    fun ayerFuncionaEnCambioDeAnio() {
        assertEquals("Ayer", tituloDia(fecha(2026, 12, 31), fecha(2027, 1, 1), es))
    }

    @Test
    fun cadaDiaLlevaUnaSolaCabeceraYNoSePierdeNinguna() {
        val lista = listOf(t(fecha(2026, 12, 17, 8)), t(fecha(2026, 12, 17, 9)), t(fecha(2026, 12, 18, 8)))
        val filas = filasPorDia(lista, ahora, es)
        assertEquals(listOf("Ayer", "Hoy"), filas.filterIsInstance<Fila.Dia>().map { it.titulo })
        assertEquals(lista, filas.filterIsInstance<Fila.Elemento>().map { it.transcripcion })
        assertEquals("Hoy", (filas[3] as Fila.Dia).titulo)
    }

    @Test
    fun laDuracionSeMuestraEnMinutosYSegundos() {
        assertEquals("00:07", formatoDuracion(7))
        assertEquals("12:05", formatoDuracion(725))
        assertEquals("1:02:03", formatoDuracion(3723))
    }
}
