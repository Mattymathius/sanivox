package com.example.sanivox.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Escenario: Localizar una transcripción por su hora */
class BusquedaHoraTest {
    @Test
    fun reconoceHorasValidas() {
        assertEquals("09:05", horaBuscada("9:05"))
        assertEquals("14:05:30", horaBuscada(" 14:05:30 "))
    }

    @Test
    fun noConfundeTextoNiHorasImposibles() {
        assertNull(horaBuscada("tensión 12/8"))
        assertNull(horaBuscada("25:00"))
        assertNull(horaBuscada("10:75"))
    }
}
