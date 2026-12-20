package com.example.sanivox

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BloqueoTest {

    private val minuto = 60_000L

    // CA-13.1
    @Test
    fun porDefectoNoSeBloquea() {
        val b = Bloqueo()
        assertFalse(b.bloqueadaAlAbrir())
        b.alSalir(0)
        assertFalse(b.alVolver(10 * minuto, grabando = false))
    }

    // CA-13.2
    @Test
    fun alAbrirSePideDesbloquear() {
        val b = Bloqueo(activado = true)
        assertTrue(b.bloqueadaAlAbrir())
    }

    // CA-13.3
    @Test
    fun volverAntesDelMinutoNoBloquea() {
        val b = Bloqueo(activado = true)
        b.alSalir(0)
        assertFalse(b.alVolver(59_000, grabando = false))
    }

    // CA-13.3
    @Test
    fun volverDespuesDelMinutoBloquea() {
        val b = Bloqueo(activado = true)
        b.alSalir(0)
        assertTrue(b.alVolver(minuto + 1, grabando = false))
    }

    @Test
    fun volverSinHaberSalidoNoBloquea() {
        assertFalse(Bloqueo(activado = true).alVolver(10 * minuto, grabando = false))
    }

    // CA-13.7
    @Test
    fun sinBloqueoDePantallaEnElDispositivoNoSeBloquea() {
        val b = Bloqueo()
        b.configurar(activadoEnAjustes = true, dispositivoProtegido = false)
        assertFalse(b.bloqueadaAlAbrir())
        b.configurar(activadoEnAjustes = true, dispositivoProtegido = true)
        assertTrue(b.bloqueadaAlAbrir())
    }

    // CA-13.4
    @Test
    fun grabandoNoSeBloquea() {
        val b = Bloqueo(activado = true)
        b.alSalir(0)
        assertFalse(b.alVolver(10 * minuto, grabando = true))
    }
}
