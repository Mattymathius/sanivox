package com.example.sanivox

/**
 * Máquina de estados de las palabras clave. A partir del texto de Vosk decide cuándo empieza
 * y termina la grabación y qué hay que guardar. Sin dependencias de Android (tests con JUnit).
 */
class ProcesadorVoz(
    palabraInicio: String = Preferencias.PALABRA_INICIO_DEFECTO,
    palabraFin: String = Preferencias.PALABRA_FIN_DEFECTO,
    var palabrasClaveActivas: Boolean = true
) {
    enum class Modo { INACTIVO, ESCUCHANDO, GRABANDO }

    sealed interface Evento {
        data object Inicio : Evento
        data object Fin : Evento
        data class Texto(val texto: String) : Evento
    }

    var palabraInicio: String = normalizar(palabraInicio)
        set(valor) { field = normalizar(valor) }
    var palabraFin: String = normalizar(palabraFin)
        set(valor) { field = normalizar(valor) }

    var modo: Modo = Modo.INACTIVO
        private set

    /** true si la palabra de inicio llegó en un parcial y el enunciado aún no se ha cerrado. */
    private var inicioEnEnunciadoActual = false

    fun empezarEscucha() {
        if (modo == Modo.INACTIVO) modo = Modo.ESCUCHANDO
    }

    fun iniciarManual() {
        modo = Modo.GRABANDO
        inicioEnEnunciadoActual = false
    }

    fun detener() {
        modo = Modo.INACTIVO
        inicioEnEnunciadoActual = false
    }

    /** Los parciales solo sirven para detectar antes la palabra de inicio; el texto se guarda en [enunciado]. */
    fun parcial(texto: String): List<Evento> {
        if (!palabrasClaveActivas || modo != Modo.ESCUCHANDO) return emptyList()
        return if (contiene(tokens(texto), palabraInicio)) {
            modo = Modo.GRABANDO
            inicioEnEnunciadoActual = true
            listOf(Evento.Inicio)
        } else emptyList()
    }

    /** Resultado de onResult / onFinalResult. */
    fun enunciado(texto: String): List<Evento> {
        var resto = tokens(texto)
        val eventos = mutableListOf<Evento>()

        if (modo == Modo.ESCUCHANDO) {
            if (!palabrasClaveActivas) return eventos
            val i = resto.indexOfFirst { it == palabraInicio }
            if (i < 0) return eventos
            resto = resto.drop(i + 1)
            modo = Modo.GRABANDO
            eventos += Evento.Inicio
        } else if (modo == Modo.GRABANDO && inicioEnEnunciadoActual) {
            // La grabación ya empezó con el parcial: se descarta lo anterior a la palabra de inicio.
            val i = resto.indexOfFirst { it == palabraInicio }
            if (i >= 0) resto = resto.drop(i + 1)
        }
        inicioEnEnunciadoActual = false

        if (modo != Modo.GRABANDO) return eventos

        val fin = if (palabrasClaveActivas) resto.indexOfFirst { it == palabraFin } else -1
        if (fin >= 0) resto = resto.take(fin)

        val limpio = if (palabrasClaveActivas) {
            resto.filterNot { it == palabraInicio || it == palabraFin }
        } else resto
        if (limpio.isNotEmpty()) eventos += Evento.Texto(limpio.joinToString(" "))

        if (fin >= 0) {
            modo = Modo.ESCUCHANDO
            eventos += Evento.Fin
        }
        return eventos
    }

    companion object {
        fun normalizar(palabra: String): String = palabra.trim().lowercase()

        fun tokens(texto: String): List<String> =
            texto.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }

        private fun contiene(tokens: List<String>, palabra: String) = tokens.any { it == palabra }
    }
}
