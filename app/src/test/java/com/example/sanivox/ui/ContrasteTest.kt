package com.example.sanivox.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.sanivox.ui.theme.DarkColorScheme
import com.example.sanivox.ui.theme.LightColorScheme
import org.junit.Assert.assertTrue
import org.junit.Test

/** Contraste mínimo WCAG 2.1 nivel AA: 4,5:1 en textos y 3:1 en bordes de controles. */
class ContrasteTest {
    private fun contraste(a: Color, b: Color): Float {
        val (claro, oscuro) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (claro + 0.05f) / (oscuro + 0.05f)
    }

    private fun comprobar(tema: String, c: ColorScheme) {
        val fondos = mapOf(
            "surface" to c.surface, "containerLow" to c.surfaceContainerLow, "container" to c.surfaceContainer,
            "containerHigh" to c.surfaceContainerHigh, "containerHighest" to c.surfaceContainerHighest
        )
        val textos = mapOf("onSurface" to c.onSurface, "onSurfaceVariant" to c.onSurfaceVariant, "primary" to c.primary, "error" to c.error)
        val pares = fondos.flatMap { (nf, f) -> textos.map { (nt, t) -> Triple("$nt/$nf", t, f) } } + listOf(
            Triple("onPrimary", c.onPrimary, c.primary),
            Triple("onPrimaryContainer", c.onPrimaryContainer, c.primaryContainer),
            Triple("onSecondaryContainer", c.onSecondaryContainer, c.secondaryContainer),
            Triple("onTertiary", c.onTertiary, c.tertiary),
            Triple("onTertiaryContainer", c.onTertiaryContainer, c.tertiaryContainer),
            Triple("onError", c.onError, c.error),
            Triple("onErrorContainer", c.onErrorContainer, c.errorContainer)
        )
        val fallos = pares.filter { (_, a, b) -> contraste(a, b) < 4.5f }.map { (n, a, b) -> "$n=${contraste(a, b)}" } +
            listOf("outline" to contraste(c.outline, c.surface)).filter { it.second < 3f }.map { "${it.first}=${it.second}" }
        assertTrue("$tema: $fallos", fallos.isEmpty())
    }

    @Test fun elTemaClaroTieneContrasteSuficiente() = comprobar("claro", LightColorScheme)
    @Test fun elTemaOscuroTieneContrasteSuficiente() = comprobar("oscuro", DarkColorScheme)
}
