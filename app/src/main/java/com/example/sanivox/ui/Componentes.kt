package com.example.sanivox.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Icono decorativo sobre un recuadro de color. */
@Composable
fun IconoDestacado(
    icono: Painter,
    modifier: Modifier = Modifier,
    tam: Dp = 44.dp,
    fondo: Color = MaterialTheme.colorScheme.primaryContainer,
    color: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    Surface(modifier.size(tam), shape = MaterialTheme.shapes.small, color = fondo, contentColor = color) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icono, contentDescription = null, Modifier.size(tam * 0.55f))
        }
    }
}

@Composable
internal fun Etiqueta(texto: String, icono: Painter) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icono, contentDescription = null, Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                texto,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 110.dp)
            )
        }
    }
}

private val LetraMarca = FontFamily(Font(DeviceFontFamilyName("sans-serif-black"), FontWeight.Black))

/** Nombre de la app entre dos ondas de voz, como en el icono. */
@Composable
fun Marca(modifier: Modifier = Modifier) {
    val azul = MaterialTheme.colorScheme.primary
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Ondas(listOf(6.dp, 14.dp), azul)
        Text(
            buildAnnotatedString {
                append("SANI")
                withStyle(SpanStyle(color = azul)) { append("VOX") }
            },
            style = TextStyle(fontFamily = LetraMarca, fontWeight = FontWeight.Black, fontSize = 19.sp, letterSpacing = 4.sp),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Ondas(listOf(14.dp, 6.dp), azul)
    }
}

@Composable
private fun Ondas(alturas: List<Dp>, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        alturas.forEach { Box(Modifier.width(3.dp).height(it).background(color, CircleShape)) }
    }
}
