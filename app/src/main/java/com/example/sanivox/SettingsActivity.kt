package com.example.sanivox

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.example.sanivox.ui.IconoDestacado
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.unit.dp
import com.example.sanivox.ui.theme.SanivoxTheme
import kotlinx.coroutines.launch

class SettingsActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(Preferencias.conIdioma(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        DarkModeController.darkMode.value = Preferencias.modoOscuro(this)
        setContent {
            SanivoxTheme(darkTheme = DarkModeController.darkMode.value) {
                SettingsScreen(onBack = { finish() })
            }
        }
    }
    // MainActivity relee los ajustes en onStart.
}

/** Devuelve el mensaje de error, o null si la palabra es válida. */
fun validarPalabraClave(palabra: String, otra: String): String? {
    val p = ProcesadorVoz.normalizar(palabra)
    return when {
        p.isEmpty() -> "Escribe una palabra"
        !p.matches(Regex("^[a-záéíóúüñ]+$")) -> "Debe ser una sola palabra, sin espacios, números ni signos"
        p.length < 3 -> "Usa una palabra de al menos 3 letras"
        p == ProcesadorVoz.normalizar(otra) -> "Las palabras de inicio y de fin deben ser distintas"
        else -> null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var oscuro by remember { mutableStateOf(Preferencias.modoOscuro(context)) }
    var activas by remember { mutableStateOf(Preferencias.palabrasClaveActivas(context)) }
    var inicio by remember { mutableStateOf(Preferencias.palabraInicio(context)) }
    var fin by remember { mutableStateOf(Preferencias.palabraFin(context)) }
    var errorInicio by remember { mutableStateOf<String?>(null) }
    var errorFin by remember { mutableStateOf<String?>(null) }
    var mensaje by remember { mutableStateOf<String?>(null) }
    var bloqueo by remember { mutableStateOf(Preferencias.bloqueo(context)) }
    var avisoBloqueo by remember { mutableStateOf<String?>(null) }

    fun guardarPalabras() {
        errorInicio = validarPalabraClave(inicio, fin)
        errorFin = validarPalabraClave(fin, inicio)
        if (errorInicio != null || errorFin != null) return
        scope.launch {
            // Una palabra fuera del vocabulario de Vosk nunca se reconocería.
            val okInicio = ModeloVosk.estaEnVocabulario(context, inicio)
            val okFin = ModeloVosk.estaEnVocabulario(context, fin)
            if (okInicio == false) errorInicio = "El modelo de voz no conoce esta palabra; elige otra"
            if (okFin == false) errorFin = "El modelo de voz no conoce esta palabra; elige otra"
            if (okInicio == false || okFin == false) return@launch
            Preferencias.guardar(context, Preferencias.PALABRA_INICIO, ProcesadorVoz.normalizar(inicio))
            Preferencias.guardar(context, Preferencias.PALABRA_FIN, ProcesadorVoz.normalizar(fin))
            mensaje = if (okInicio == null || okFin == null)
                "Guardadas. No se ha podido comprobar el vocabulario porque el modelo aún no está preparado."
            else "Palabras clave guardadas"
        }
    }

    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = { Text("Ajustes") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Seccion("Apariencia", painterResource(R.drawable.ic_modo_oscuro)) {
                FilaInterruptor("Modo oscuro", "Reduce el brillo en intervenciones nocturnas", oscuro) {
                    oscuro = it
                    Preferencias.guardar(context, Preferencias.MODO_OSCURO, it)
                    DarkModeController.darkMode.value = it
                }
            }

            Seccion("Control por voz", painterResource(R.drawable.ic_microfono)) {
                FilaInterruptor(
                    "Activar palabras clave",
                    "Iniciar y detener la grabación diciendo una palabra, sin tocar la pantalla",
                    activas
                ) {
                    activas = it
                    Preferencias.guardar(context, Preferencias.PALABRA_CLAVE_ACTIVA, it)
                }
                OutlinedTextField(
                    value = inicio,
                    onValueChange = { inicio = it; errorInicio = null; mensaje = null },
                    label = { Text("Palabra para iniciar") },
                    enabled = activas,
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    isError = errorInicio != null,
                    supportingText = { Text(errorInicio ?: "Por defecto: ${Preferencias.PALABRA_INICIO_DEFECTO}") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = fin,
                    onValueChange = { fin = it; errorFin = null; mensaje = null },
                    label = { Text("Palabra para detener") },
                    enabled = activas,
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    isError = errorFin != null,
                    supportingText = { Text(errorFin ?: "Por defecto: ${Preferencias.PALABRA_FIN_DEFECTO}") },
                    modifier = Modifier.fillMaxWidth()
                )
                Nota(
                    "Elige palabras poco habituales en una conversación clínica, por ejemplo del alfabeto fonético " +
                        "(alfa, bravo, delta, tango…). No se guardan en el texto transcrito."
                )
                Button(
                    onClick = { guardarPalabras() },
                    enabled = activas,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) { Text("Guardar palabras clave") }
                mensaje?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            }

            Seccion("Privacidad", rememberVectorPainter(Icons.Default.Lock)) {
                FilaInterruptor(
                    "Bloquear con huella o PIN",
                    "Se pide al abrir la app y al volver tras más de 1 minuto fuera. También oculta la app en recientes e impide hacer capturas.",
                    bloqueo
                ) { activar ->
                    if (activar && !puedeBloquear(context)) {
                        avisoBloqueo = "Para activarlo, configura antes un bloqueo de pantalla (PIN, patrón, contraseña o huella) en los ajustes del dispositivo."
                        return@FilaInterruptor
                    }
                    avisoBloqueo = null
                    bloqueo = activar
                    Preferencias.guardar(context, Preferencias.BLOQUEO, activar)
                }
                avisoBloqueo?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Nota(
                    "Las transcripciones se guardan cifradas en el dispositivo y solo Sanivox puede leerlas. " +
                        "Los ficheros exportados no van cifrados, para poder compartirlos."
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun Seccion(titulo: String, icono: Painter, contenido: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconoDestacado(icono, tam = 40.dp)
                Spacer(Modifier.width(12.dp))
                Text(titulo, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            }
            contenido()
        }
    }
}

@Composable
private fun Nota(texto: String) {
    Text(texto, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
private fun puedeBloquear(context: android.content.Context) =
    BiometricManager.from(context).canAuthenticate(BIOMETRIC_WEAK or DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS

@Composable
private fun FilaInterruptor(titulo: String, detalle: String, valor: Boolean, onCambio: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = valor, role = Role.Switch, onValueChange = onCambio)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium)
            Text(detalle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = valor, onCheckedChange = null)
    }
}
