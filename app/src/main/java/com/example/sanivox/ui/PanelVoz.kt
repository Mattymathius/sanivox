package com.example.sanivox.ui

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.sanivox.MainActivity
import com.example.sanivox.MainActivity.EstadoModelo
import com.example.sanivox.ModeloVosk
import com.example.sanivox.ProcesadorVoz.Modo
import com.example.sanivox.R
import kotlinx.coroutines.delay

/** Estado del micrófono y botón de grabar. Cambia entero de color mientras se graba. */
@Composable
fun PanelVoz(controlador: MainActivity, forma: Shape, modifier: Modifier = Modifier, margen: Modifier = Modifier) {
    val modo by controlador.modoVoz
    val estado by controlador.estadoModelo
    val permiso by controlador.permisoMicrofono
    val colores = MaterialTheme.colorScheme
    val grabando = modo == Modo.GRABANDO
    val conError = !permiso || estado is EstadoModelo.Error

    val fondo by animateColorAsState(
        when {
            conError -> colores.errorContainer
            grabando -> colores.tertiary
            else -> colores.surfaceContainerHigh
        },
        label = "fondo"
    )
    Surface(
        modifier = modifier,
        shape = forma,
        color = fondo,
        contentColor = when {
            conError -> colores.onErrorContainer
            grabando -> colores.onTertiary
            else -> colores.onSurface
        }
    ) {
        Column(
            margen.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            EstadoVoz(controlador, estado, permiso, modo)
            if (!conError) {
                BotonGrabar(
                    grabando = grabando,
                    listo = estado == EstadoModelo.Listo,
                    onIniciar = controlador::iniciarTranscripcion,
                    onDetener = controlador::detenerTranscripcion
                )
            }
        }
    }
}

@Composable
private fun EstadoVoz(controlador: MainActivity, estado: EstadoModelo, permiso: Boolean, modo: Modo) {
    val microfono = painterResource(R.drawable.ic_microfono)
    val aviso = rememberVectorPainter(Icons.Default.Warning)
    val activas = controlador.palabrasClaveActivas.value
    val ligero = controlador.nombreModelo.value == ModeloVosk.LIGERO
    when {
        !permiso -> Column {
            Mensaje(aviso, "Falta el permiso del micrófono", "Sanivox lo necesita para transcribir.")
            Row {
                AccionAviso("Conceder permiso", controlador::solicitarPermiso)
                AccionAviso("Ajustes del sistema", controlador::abrirAjustesDelSistema)
            }
        }
        estado is EstadoModelo.Error -> Column {
            Mensaje(aviso, "No se ha podido cargar el modelo de voz", estado.mensaje)
            TextButton(onClick = controlador::reintentarModelo, colors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current)) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Reintentar")
            }
        }
        // Con progreso 0 no hay copia en curso: el modelo ya está y se está cargando.
        estado is EstadoModelo.Preparando && estado.progreso > 0f -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (estado.progreso < 1f) Mensaje(microfono, "Preparando el modelo de voz", "Solo la primera vez · ${(estado.progreso * 100).toInt()} %")
            else Mensaje(microfono, "Preparando el modelo de voz", "Comprobando los ficheros")
            LinearProgressIndicator(progress = { estado.progreso }, modifier = Modifier.fillMaxWidth())
        }
        estado != EstadoModelo.Listo -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Mensaje(microfono, "Cargando el modelo de voz", "Puedes consultar las transcripciones mientras tanto")
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        modo == Modo.GRABANDO -> Row(verticalAlignment = Alignment.CenterVertically) {
            PuntoGrabando()
            Spacer(Modifier.width(12.dp))
            Textos(
                "GRABANDO",
                if (activas) "Di «${controlador.palabraFin.value}» o pulsa Detener" else "Pulsa Detener para terminar",
                Modifier.weight(1f)
            )
            Cronometro()
        }
        modo == Modo.ESCUCHANDO ->
            Mensaje(microfono, "Escuchando", "Di «${controlador.palabraInicio.value}» para empezar a grabar".conModelo(ligero))
        activas -> Mensaje(microfono, "Micrófono en pausa", "Pulsa Iniciar para grabar".conModelo(ligero))
        else -> Mensaje(microfono, "Listo para grabar", "Las palabras clave están desactivadas".conModelo(ligero))
    }
}

private fun String.conModelo(ligero: Boolean) = if (ligero) "$this. Modelo ligero: menos preciso." else this

@Composable
private fun AccionAviso(texto: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, colors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current)) { Text(texto) }
}

@Composable
private fun Mensaje(icono: Painter, titulo: String, detalle: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconoDestacado(icono)
        Spacer(Modifier.width(12.dp))
        Textos(titulo, detalle, Modifier.weight(1f))
    }
}

@Composable
private fun Textos(titulo: String, detalle: String, modifier: Modifier = Modifier) {
    Column(modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
        Text(titulo, style = MaterialTheme.typography.titleMedium)
        Text(detalle, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun PuntoGrabando() {
    val transicion = rememberInfiniteTransition(label = "pulso")
    val pulso by transicion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "pulso"
    )
    val color = LocalContentColor.current
    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(44.dp).scale(0.4f + 0.6f * pulso).alpha(0.5f * (1f - pulso)).background(color, CircleShape))
        Box(Modifier.size(18.dp).background(color, CircleShape))
    }
}

@Composable
private fun Cronometro() {
    var segundos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val inicio = SystemClock.elapsedRealtime()
        while (true) {
            segundos = (SystemClock.elapsedRealtime() - inicio) / 1000
            delay(250)
        }
    }
    val texto = formatoDuracion(segundos)
    Text(
        texto,
        style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
        fontWeight = FontWeight.Bold,
        modifier = Modifier.semantics { contentDescription = "Tiempo de grabación $texto" }
    )
}

/**
 * Un solo botón grande, fácil de acertar con guantes. Justo después de cambiar de estado ignora las
 * pulsaciones, para que un doble toque no inicie y detenga la grabación.
 */
@Composable
private fun BotonGrabar(grabando: Boolean, listo: Boolean, onIniciar: () -> Unit, onDetener: () -> Unit) {
    val colores = MaterialTheme.colorScheme
    var ultimaPulsacion by remember { mutableLongStateOf(0L) }
    Button(
        onClick = {
            val ahora = SystemClock.elapsedRealtime()
            if (ahora - ultimaPulsacion > 700) {
                ultimaPulsacion = ahora
                if (grabando) onDetener() else onIniciar()
            }
        },
        enabled = listo || grabando,
        shape = MaterialTheme.shapes.large,
        colors = if (grabando) ButtonDefaults.buttonColors(containerColor = colores.onTertiary, contentColor = colores.tertiary)
        else ButtonDefaults.buttonColors(),
        modifier = Modifier.fillMaxWidth().heightIn(min = 76.dp)
    ) {
        Icon(
            painterResource(if (grabando) R.drawable.ic_detener else R.drawable.ic_microfono),
            contentDescription = null,
            Modifier.size(30.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(if (grabando) "Detener" else "Iniciar", style = MaterialTheme.typography.titleLarge)
    }
}
