package com.example.sanivox.ui

import com.example.sanivox.Transcripcion
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Filas de la lista: una cabecera por día y sus transcripciones. */
internal sealed interface Fila {
    data class Dia(val titulo: String, val clave: String) : Fila
    data class Elemento(val transcripcion: Transcripcion) : Fila
}

internal fun filasPorDia(
    lista: List<Transcripcion>,
    ahora: Long = System.currentTimeMillis(),
    idioma: Locale = Locale.getDefault()
): List<Fila> {
    val filas = ArrayList<Fila>(lista.size + 4)
    var anterior: String? = null
    for (t in lista) {
        val titulo = tituloDia(t.millis, ahora, idioma)
        if (titulo != anterior) filas += Fila.Dia(titulo, "dia-${t.id}")
        anterior = titulo
        filas += Fila.Elemento(t)
    }
    return filas
}

internal fun tituloDia(millis: Long, ahora: Long, idioma: Locale): String {
    val dia = Calendar.getInstance().apply { timeInMillis = millis }
    val hoy = Calendar.getInstance().apply { timeInMillis = ahora }
    val ayer = Calendar.getInstance().apply { timeInMillis = ahora; add(Calendar.DAY_OF_YEAR, -1) }
    return when {
        mismoDia(dia, hoy) -> "Hoy"
        mismoDia(dia, ayer) -> "Ayer"
        else -> {
            val patron = if (dia.get(Calendar.YEAR) == hoy.get(Calendar.YEAR)) "EEEE, d 'de' MMMM" else "EEEE, d 'de' MMMM 'de' yyyy"
            SimpleDateFormat(patron, idioma).format(Date(millis)).replaceFirstChar { it.uppercase() }
        }
    }
}

private fun mismoDia(a: Calendar, b: Calendar) =
    a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

internal fun formatoDuracion(segundos: Long): String {
    val h = segundos / 3600
    val m = segundos / 60 % 60
    val s = segundos % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
