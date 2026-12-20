package com.example.sanivox

import com.example.sanivox.ProcesadorVoz.Evento
import com.example.sanivox.ProcesadorVoz.Modo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

// Cada test corresponde a un escenario Gherkin.
class ProcesadorVozTest {

    private lateinit var p: ProcesadorVoz

    @Before
    fun preparar() {
        p = ProcesadorVoz(palabraInicio = "dakota", palabraFin = "tango")
    }

    // Escenario: Activar por palabra clave
    @Test
    fun activarPorPalabraClave_elParcialIniciaLaGrabacion() {
        p.empezarEscucha()
        assertEquals(listOf(Evento.Inicio), p.parcial("vale dakota"))
        assertEquals(Modo.GRABANDO, p.modo)
        // Lo dicho antes de la palabra de inicio no se guarda, y la palabra tampoco.
        assertEquals(listOf(Evento.Texto("paciente consciente")), p.enunciado("vale dakota paciente consciente"))
        assertEquals(Modo.GRABANDO, p.modo)
    }

    @Test
    fun activarPorPalabraClave_sinParcialPrevio() {
        p.empezarEscucha()
        assertEquals(listOf(Evento.Inicio, Evento.Texto("varón de cincuenta años")), p.enunciado("dakota varón de cincuenta años"))
        assertEquals(Modo.GRABANDO, p.modo)
    }

    @Test
    fun sinPalabraClaveNoSeGraba() {
        p.empezarEscucha()
        assertTrue(p.parcial("buenas noches").isEmpty())
        assertTrue(p.enunciado("buenas noches qué ha pasado").isEmpty())
        assertEquals(Modo.ESCUCHANDO, p.modo)
    }

    // Escenario: Detener por palabra clave
    @Test
    fun detenerPorPalabraClave() {
        p.iniciarManual()
        assertEquals(
            listOf(Evento.Texto("tensión doce ocho"), Evento.Fin),
            p.enunciado("tensión doce ocho tango")
        )
        // Tras detenerse vuelve a esperar la palabra de inicio.
        assertEquals(Modo.ESCUCHANDO, p.modo)
        assertTrue(p.enunciado("esto ya no se guarda").isEmpty())
    }

    @Test
    fun inicioYFinEnElMismoEnunciado() {
        p.empezarEscucha()
        assertEquals(
            listOf(Evento.Inicio, Evento.Texto("saturación noventa y ocho"), Evento.Fin),
            p.enunciado("dakota saturación noventa y ocho tango gracias")
        )
        assertEquals(Modo.ESCUCHANDO, p.modo)
    }

    @Test
    fun soloPalabraDeFinNoGuardaTextoVacio() {
        p.iniciarManual()
        assertEquals(listOf(Evento.Fin), p.enunciado("tango"))
    }

    // Escenario: Iniciar y detener con los botones
    @Test
    fun iniciarYDetenerConBotones() {
        p.iniciarManual()
        assertEquals(Modo.GRABANDO, p.modo)
        assertEquals(listOf(Evento.Texto("glucemia ciento veinte")), p.enunciado("glucemia ciento veinte"))
        p.detener()
        assertEquals(Modo.INACTIVO, p.modo)
        assertTrue(p.enunciado("no se guarda").isEmpty())
    }

    // Escenario: Desactivar reconocimiento (de palabras clave)
    @Test
    fun desactivarReconocimiento() {
        p.palabrasClaveActivas = false
        p.empezarEscucha()
        assertTrue(p.parcial("dakota").isEmpty())
        assertTrue(p.enunciado("dakota paciente").isEmpty())
        // Con las palabras clave desactivadas, «tango» es una palabra más del texto.
        p.iniciarManual()
        assertEquals(listOf(Evento.Texto("bailaba un tango")), p.enunciado("bailaba un tango"))
        assertEquals(Modo.GRABANDO, p.modo)
    }

    // Escenario: Cambiar palabra clave
    @Test
    fun cambiarPalabraClave() {
        p.palabraInicio = "  Alfa "
        p.palabraFin = "BRAVO"
        p.empezarEscucha()
        assertTrue(p.enunciado("dakota no hace nada").isEmpty())
        assertEquals(
            listOf(Evento.Inicio, Evento.Texto("dolor torácico"), Evento.Fin),
            p.enunciado("alfa dolor torácico bravo")
        )
    }

    @Test
    fun lasPalabrasClaveNoSeGuardan() {
        p.iniciarManual()
        assertEquals(listOf(Evento.Texto("paciente estable")), p.enunciado("dakota paciente dakota estable"))
    }

    @Test
    fun enunciadoVacioNoGeneraEventos() {
        p.iniciarManual()
        assertTrue(p.enunciado("").isEmpty())
        assertTrue(p.enunciado("   ").isEmpty())
    }
}
