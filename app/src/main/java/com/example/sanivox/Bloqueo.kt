package com.example.sanivox

/**
 * Decide cuándo pedir la huella o el PIN. Se deja un margen al volver a la app para no pedirlo
 * cada vez que se mira otra cosa durante una intervención, y nunca se bloquea grabando.
 */
class Bloqueo(var activado: Boolean = false, private val margenMs: Long = 60_000) {

    private var salida: Long? = null

    /**
     * Sin PIN ni huella en el dispositivo no habría forma de desbloquear y se perdería el acceso a
     * las transcripciones. Quitar el bloqueo de pantalla ya exige conocer el PIN.
     */
    fun configurar(activadoEnAjustes: Boolean, dispositivoProtegido: Boolean) {
        activado = activadoEnAjustes && dispositivoProtegido
    }

    fun bloqueadaAlAbrir() = activado

    fun alSalir(ahora: Long) {
        salida = ahora
    }

    fun alVolver(ahora: Long, grabando: Boolean): Boolean {
        val s = salida ?: return false
        salida = null
        return activado && !grabando && ahora - s > margenMs
    }
}
