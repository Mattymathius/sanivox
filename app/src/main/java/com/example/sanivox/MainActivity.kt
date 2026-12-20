package com.example.sanivox

import android.Manifest
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.StrictMode
import android.provider.Settings
import android.util.Log
import android.view.View
import android.view.WindowManager
import android.view.inspector.WindowInspector
import android.widget.Toast
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity
import android.os.SystemClock
import com.example.sanivox.ui.PantallaBloqueo
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.sanivox.ui.PantallaPrincipal
import com.example.sanivox.ui.theme.SanivoxTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import java.io.File
import java.io.IOException

/**
 * Controlador de la pantalla principal: expone el estado a Compose y gestiona el micrófono,
 * el reconocedor de Vosk y las operaciones sobre carpetas y transcripciones.
 */
// FragmentActivity porque BiometricPrompt lo necesita.
class MainActivity : FragmentActivity() {

    sealed interface EstadoModelo {
        data class Preparando(val progreso: Float) : EstadoModelo
        data object Cargando : EstadoModelo
        data object Listo : EstadoModelo
        data class Error(val mensaje: String) : EstadoModelo
    }

    val estadoModelo = mutableStateOf<EstadoModelo>(EstadoModelo.Preparando(0f))
    val permisoMicrofono = mutableStateOf(false)
    val modoVoz = mutableStateOf(ProcesadorVoz.Modo.INACTIVO)
    val transcripcionActiva = mutableStateOf(false)
    val carpetaActual = mutableStateOf(AlmacenTranscripciones.CARPETA_GENERAL)
    val carpetaPredeterminada = mutableStateOf(AlmacenTranscripciones.CARPETA_GENERAL)
    val carpetas = mutableStateOf(listOf(AlmacenTranscripciones.CARPETA_GENERAL))
    val palabraInicio = mutableStateOf(Preferencias.PALABRA_INICIO_DEFECTO)
    val palabraFin = mutableStateOf(Preferencias.PALABRA_FIN_DEFECTO)
    val palabrasClaveActivas = mutableStateOf(true)
    val nombreModelo = mutableStateOf<String?>(null)
    /** Se incrementa al cambiar los datos en disco para que la lista se recargue. */
    val versionDatos = mutableIntStateOf(0)
    val avisos = SnackbarHostState()
    val bloqueada = mutableStateOf(false)

    private val bloqueo = Bloqueo()
    private lateinit var dialogoDesbloqueo: BiometricPrompt
    private var pidiendoDesbloqueo = false

    lateinit var almacen: AlmacenTranscripciones
        private set
    private val procesador = ProcesadorVoz()
    private var recognizer: Recognizer? = null
    private var speechService: SpeechService? = null
    private var escuchando = false
    private var accionTrasParar: (() -> Unit)? = null
    private var visible = false
    private var tono: ToneGenerator? = null

    private val solicitudPermiso = registerForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        permisoMicrofono.value = concedido
        if (concedido) prepararModelo()
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Preferencias.conIdioma(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        activarStrictModeEnDepuracion()
        enableEdgeToEdge()

        almacen = AlmacenTranscripciones(
            File(filesDir, "transcripciones"),
            cifrado = CifradoAesGcm(ClaveDispositivo::obtener)
        )
        leerBloqueo()
        bloqueada.value = bloqueo.bloqueadaAlAbrir()
        dialogoDesbloqueo = BiometricPrompt(this, ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    pidiendoDesbloqueo = false
                    bloqueada.value = false
                    if (visible) iniciarEscucha()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    // Cancelado o sin más intentos: la pantalla sigue bloqueada con su botón.
                    pidiendoDesbloqueo = false
                }
            })
        DarkModeController.darkMode.value = Preferencias.modoOscuro(this)
        refrescarCarpetas()
        val predeterminada = Preferencias.carpetaPredeterminada(this)
        carpetaPredeterminada.value =
            if (almacen.existe(predeterminada)) predeterminada else AlmacenTranscripciones.CARPETA_GENERAL
        carpetaActual.value = carpetaPredeterminada.value
        leerAjustes()
        lifecycleScope.launch {
            val cifradas = withContext(Dispatchers.IO) {
                Exportador.limpiar(this@MainActivity)
                almacen.purgarPapelera()
                almacen.cifrarPendientes()
            }
            if (cifradas > 0) versionDatos.intValue++
        }

        // El constructor de ToneGenerator bloquea; se crea en IO.
        lifecycleScope.launch {
            tono = withContext(Dispatchers.IO) {
                try { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 70) } catch (e: RuntimeException) { null }
            }
        }

        setContent {
            SanivoxTheme(darkTheme = DarkModeController.darkMode.value) {
                if (bloqueada.value) PantallaBloqueo(onDesbloquear = ::pedirDesbloqueo)
                else PantallaPrincipal(controlador = this)
            }
        }

        permisoMicrofono.value = tienePermiso()
        if (permisoMicrofono.value) prepararModelo() else solicitarPermiso()
    }

    override fun onStart() {
        super.onStart()
        visible = true
        leerBloqueo()
        if (!bloqueo.activado) bloqueada.value = false
        if (bloqueo.alVolver(SystemClock.elapsedRealtime(), modoVoz.value == ProcesadorVoz.Modo.GRABANDO)) {
            bloqueada.value = true
        }
        leerAjustes()
        DarkModeController.darkMode.value = Preferencias.modoOscuro(this)
        if (!permisoMicrofono.value && tienePermiso()) {
            permisoMicrofono.value = true
            prepararModelo()
        }
        when {
            palabrasClaveActivas.value && modoVoz.value == ProcesadorVoz.Modo.INACTIVO -> iniciarEscucha()
            !palabrasClaveActivas.value && modoVoz.value == ProcesadorVoz.Modo.ESCUCHANDO -> pararServicio()
        }
    }

    override fun onResume() {
        super.onResume()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) ocultarContenido(false)
        if (bloqueada.value) pedirDesbloqueo()
    }

    override fun onPause() {
        super.onPause()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) ocultarContenido(true)
    }

    override fun onTopResumedActivityChanged(isTopResumedActivity: Boolean) {
        super.onTopResumedActivityChanged(isTopResumedActivity)
        ocultarContenido(!isTopResumedActivity)
    }

    /**
     * FLAG_SECURE solo tapa las capturas. Al abrir recientes Android sigue mostrando la app en vivo
     * unos instantes, así que con el bloqueo activado se ocultan también sus ventanas y diálogos.
     */
    private fun ocultarContenido(ocultar: Boolean) {
        val alfa = if (ocultar && bloqueo.activado) 0f else 1f
        // En la ventana principal se oculta lo de dentro y no la raíz: es opaca, y si la raíz se hace
        // transparente no se repinta y se queda la última imagen.
        findViewById<View>(android.R.id.content).alpha = alfa
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            WindowInspector.getGlobalWindowViews().filter { it !== window.decorView }.forEach { it.alpha = alfa }
        }
    }

    private fun leerBloqueo() {
        val activado = Preferencias.bloqueo(this)
        val protegido = getSystemService(KeyguardManager::class.java).isDeviceSecure
        bloqueo.configurar(activado, protegido)
        // Oculta el contenido en la vista de recientes y en las capturas de pantalla.
        if (bloqueo.activado) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if (activado && !protegido) {
            Preferencias.guardar(this, Preferencias.BLOQUEO, false)
            avisar("Bloqueo desactivado: el móvil no tiene PIN ni huella")
        }
    }

    fun pedirDesbloqueo() {
        if (pidiendoDesbloqueo) return
        pidiendoDesbloqueo = true
        dialogoDesbloqueo.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Desbloquear Sanivox")
                .setSubtitle("Usa la huella, la cara o el bloqueo de pantalla del dispositivo")
                .setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
                .build()
        )
    }

    override fun onStop() {
        super.onStop()
        visible = false
        // Con el diálogo de desbloqueo abierto la app también pasa por onStop; no cuenta como salida.
        if (!bloqueada.value) bloqueo.alSalir(SystemClock.elapsedRealtime())
        // En segundo plano Android solo entrega silencio al micrófono, así que se para aquí.
        if (modoVoz.value == ProcesadorVoz.Modo.GRABANDO) avisar("Grabación detenida al salir de Sanivox")
        if (modoVoz.value != ProcesadorVoz.Modo.INACTIVO) pararServicio()
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            speechService?.stop()
            speechService?.shutdown()
        } catch (e: Exception) {
            Log.w(TAG, "Error liberando el micrófono", e)
        }
        speechService = null
        recognizer?.close()
        recognizer = null
        tono?.release()
        // El modelo no se libera: ModeloVosk lo conserva si la Activity se recrea.
    }

    private fun activarStrictModeEnDepuracion() {
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return
        StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build())
    }

    private fun tienePermiso() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun solicitarPermiso() = solicitudPermiso.launch(Manifest.permission.RECORD_AUDIO)

    fun abrirAjustesDelSistema() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
    }

    private var trabajoModelo: Job? = null

    fun prepararModelo() {
        if (estadoModelo.value == EstadoModelo.Listo || trabajoModelo?.isActive == true) return
        trabajoModelo = lifecycleScope.launch {
            try {
                estadoModelo.value = EstadoModelo.Preparando(0f)
                val modelo = ModeloVosk.preparar(this@MainActivity) { progreso ->
                    lifecycleScope.launch { estadoModelo.value = EstadoModelo.Preparando(progreso) }
                }
                estadoModelo.value = EstadoModelo.Cargando
                recognizer = withContext(Dispatchers.IO) { Recognizer(modelo, ModeloVosk.FRECUENCIA_MUESTREO) }
                nombreModelo.value = ModeloVosk.nombreCargado
                estadoModelo.value = EstadoModelo.Listo
                if (visible && palabrasClaveActivas.value) iniciarEscucha()
            } catch (e: Throwable) {
                Log.e(TAG, "Error preparando el modelo", e)
                val mensaje = if (e is IOException && !e.message.isNullOrBlank()) e.message!!
                else "Error inesperado al cargar el modelo de voz"
                estadoModelo.value = EstadoModelo.Error(mensaje)
            }
        }
    }

    fun reintentarModelo() {
        if (trabajoModelo?.isActive == true) return
        lifecycleScope.launch {
            recognizer?.close()
            recognizer = null
            ModeloVosk.borrarCopia(this@MainActivity)
            estadoModelo.value = EstadoModelo.Preparando(0f)
            prepararModelo()
        }
    }

    private fun leerAjustes() {
        palabrasClaveActivas.value = Preferencias.palabrasClaveActivas(this)
        palabraInicio.value = Preferencias.palabraInicio(this)
        palabraFin.value = Preferencias.palabraFin(this)
        procesador.palabrasClaveActivas = palabrasClaveActivas.value
        procesador.palabraInicio = palabraInicio.value
        procesador.palabraFin = palabraFin.value
    }

    private fun arrancarServicio(): Boolean {
        val rec = recognizer ?: return false
        if (escuchando) return true
        return try {
            val servicio = speechService ?: SpeechService(rec, ModeloVosk.FRECUENCIA_MUESTREO).also { speechService = it }
            escuchando = servicio.startListening(oyente)
            escuchando
        } catch (e: IOException) {
            // AudioRecord falla si otra app tiene el micrófono.
            avisar("No se puede acceder al micrófono. Comprueba que no lo esté usando otra aplicación.")
            speechService = null
            false
        }
    }

    /** Tras stop(), Vosk entrega el último enunciado en onFinalResult y ahí se ejecuta [despues]. */
    private fun pararServicio(despues: (() -> Unit)? = null) {
        val servicio = speechService
        if (!escuchando || servicio == null) {
            finalizarParada()
            despues?.invoke()
            return
        }
        accionTrasParar = despues
        lifecycleScope.launch {
            val parado = withContext(Dispatchers.IO) {
                try { servicio.stop() } catch (e: Exception) { false }
            }
            if (!parado) {
                finalizarParada()
                accionTrasParar?.invoke()
                accionTrasParar = null
            }
        }
    }

    private fun finalizarParada() {
        escuchando = false
        procesador.detener()
        actualizarModo()
    }

    /** Escucha sin grabar hasta oír la palabra de inicio. Con la app bloqueada el micrófono no se abre. */
    fun iniciarEscucha() {
        if (bloqueada.value) return
        if (estadoModelo.value != EstadoModelo.Listo || !permisoMicrofono.value || !palabrasClaveActivas.value) return
        if (modoVoz.value != ProcesadorVoz.Modo.INACTIVO) return
        if (arrancarServicio()) {
            procesador.empezarEscucha()
            actualizarModo()
        }
    }

    fun iniciarTranscripcion() {
        when {
            bloqueada.value -> return
            !permisoMicrofono.value -> { solicitarPermiso(); return }
            estadoModelo.value != EstadoModelo.Listo -> { avisar("El modelo de voz todavía se está preparando"); return }
            modoVoz.value == ProcesadorVoz.Modo.GRABANDO -> return
        }
        if (arrancarServicio()) {
            procesador.iniciarManual()
            actualizarModo()
            pitido()
        }
    }

    /** Guarda lo último dicho y, si están activas, vuelve a esperar la palabra clave. */
    fun detenerTranscripcion() {
        if (modoVoz.value != ProcesadorVoz.Modo.GRABANDO) return
        pararServicio {
            if (visible && palabrasClaveActivas.value) iniciarEscucha()
        }
    }

    private val oyente = object : RecognitionListener {
        // Vosk llama a estos métodos desde el hilo principal.
        override fun onPartialResult(hypothesis: String?) {
            aplicar(procesador.parcial(extraerTexto(hypothesis, "partial")))
        }

        override fun onResult(hypothesis: String?) {
            aplicar(procesador.enunciado(extraerTexto(hypothesis, "text")))
        }

        override fun onFinalResult(hypothesis: String?) {
            aplicar(procesador.enunciado(extraerTexto(hypothesis, "text")))
            finalizarParada()
            accionTrasParar?.invoke()
            accionTrasParar = null
        }

        override fun onError(exception: Exception?) {
            Log.e(TAG, "Error de reconocimiento", exception)
            avisar("Error en el reconocimiento de voz: ${exception?.message ?: "desconocido"}")
            pararServicio()
        }

        override fun onTimeout() {
            pararServicio()
        }
    }

    private fun aplicar(eventos: List<ProcesadorVoz.Evento>) {
        for (evento in eventos) when (evento) {
            ProcesadorVoz.Evento.Inicio -> pitido()
            ProcesadorVoz.Evento.Fin -> pitido()
            is ProcesadorVoz.Evento.Texto -> guardarTranscripcion(evento.texto)
        }
        actualizarModo()
    }

    private fun actualizarModo() {
        modoVoz.value = procesador.modo
        val grabando = procesador.modo == ProcesadorVoz.Modo.GRABANDO
        transcripcionActiva.value = grabando
        // Pantalla encendida mientras se graba.
        if (grabando) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun guardarTranscripcion(texto: String) {
        val carpeta = carpetaActual.value
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) { almacen.guardar(carpeta, texto) }
                versionDatos.intValue++
            } catch (e: IOException) {
                avisar("No se pudo guardar la transcripción: ${e.message}")
            }
        }
    }

    private fun extraerTexto(json: String?, campo: String): String = try {
        if (json.isNullOrBlank()) "" else JSONObject(json).optString(campo, "")
    } catch (e: Exception) {
        ""
    }

    private fun pitido() {
        try { tono?.startTone(ToneGenerator.TONE_PROP_BEEP, 120) } catch (_: RuntimeException) { }
    }

    fun refrescarCarpetas() {
        carpetas.value = almacen.carpetas()
    }

    fun cambiarCarpeta(nombre: String) {
        if (modoVoz.value == ProcesadorVoz.Modo.GRABANDO) {
            avisar("Detén la grabación antes de cambiar de carpeta")
            return
        }
        carpetaActual.value = nombre
    }

    fun crearCarpeta(nombre: String): String? {
        val error = almacen.crearCarpeta(nombre)
        if (error == null) {
            refrescarCarpetas()
            cambiarCarpeta(nombre.trim())
        }
        return error
    }

    fun renombrarCarpeta(nuevo: String): String? {
        val actual = carpetaActual.value
        val error = almacen.renombrarCarpeta(actual, nuevo)
        if (error == null) {
            val n = nuevo.trim()
            if (carpetaPredeterminada.value == actual) establecerPredeterminada(n)
            carpetaActual.value = n
            refrescarCarpetas()
        }
        return error
    }

    fun borrarCarpetaActual(): String? {
        if (modoVoz.value == ProcesadorVoz.Modo.GRABANDO) return "Detén la grabación antes de eliminar la carpeta"
        val nombre = carpetaActual.value
        val error = almacen.borrarCarpeta(nombre)
        if (error == null) {
            if (carpetaPredeterminada.value == nombre) establecerPredeterminada(AlmacenTranscripciones.CARPETA_GENERAL)
            carpetaActual.value = carpetaPredeterminada.value
            refrescarCarpetas()
            versionDatos.intValue++
        }
        return error
    }

    fun establecerPredeterminada(nombre: String) {
        carpetaPredeterminada.value = nombre
        Preferencias.guardar(this, Preferencias.CARPETA_PREDETERMINADA, nombre)
    }

    suspend fun leerTranscripciones(filtro: String?, dia: Long?): List<Transcripcion> =
        withContext(Dispatchers.IO) { almacen.leer(carpetaActual.value, filtro, dia) }

    fun borrarTranscripciones(lista: Collection<Transcripcion>) {
        aPapelera { almacen.borrar(lista) }
    }

    private fun aPapelera(borrar: () -> List<Eliminada>) {
        lifecycleScope.launch {
            val enviadas = try {
                withContext(Dispatchers.IO) { borrar() }
            } catch (e: IOException) {
                avisar(e.message ?: "No se pudo borrar")
                emptyList()
            }
            versionDatos.intValue++
            if (enviadas.isEmpty()) return@launch
            val n = enviadas.size
            val resultado = avisos.showSnackbar(
                if (n == 1) "1 transcripción enviada a la papelera" else "$n transcripciones enviadas a la papelera",
                actionLabel = "Deshacer",
                duration = SnackbarDuration.Long
            )
            if (resultado == SnackbarResult.ActionPerformed) restaurar(enviadas)
        }
    }

    suspend fun leerPapelera(): List<Eliminada> = withContext(Dispatchers.IO) { almacen.papelera() }

    fun restaurar(lista: Collection<Eliminada>) {
        lifecycleScope.launch {
            val n = try {
                withContext(Dispatchers.IO) { almacen.restaurar(lista) }
            } catch (e: IOException) {
                avisar(e.message ?: "No se pudo restaurar")
                0
            }
            refrescarCarpetas()
            versionDatos.intValue++
            if (n > 0) avisos.showSnackbar(if (n == 1) "1 transcripción restaurada" else "$n transcripciones restauradas")
        }
    }

    fun eliminarDefinitivamente(lista: Collection<Eliminada>) {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) { almacen.eliminarDefinitivamente(lista) }
            versionDatos.intValue++
        }
    }

    fun vaciarPapelera() {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) { almacen.vaciarPapelera() }
            versionDatos.intValue++
        }
    }

    fun moverTranscripciones(lista: Collection<Transcripcion>, destino: String) {
        lifecycleScope.launch {
            try {
                val n = withContext(Dispatchers.IO) { almacen.mover(lista, destino) }
                versionDatos.intValue++
                avisar(if (n == 1) "1 transcripción guardada en «$destino»" else "$n transcripciones guardadas en «$destino»")
            } catch (e: IOException) {
                versionDatos.intValue++
                avisar(e.message ?: "No se pudieron mover las transcripciones")
            }
        }
    }

    fun editarTranscripcion(t: Transcripcion, texto: String) {
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) { almacen.editar(t, texto) }
                avisar("Transcripción corregida. El texto original se conserva.")
            } catch (e: IOException) {
                avisar(e.message ?: "No se pudo guardar el cambio")
            }
            versionDatos.intValue++
        }
    }

    suspend fun leerRegistro(): List<EntradaRegistro> = withContext(Dispatchers.IO) { almacen.registro() }

    fun borrarTodasLasTranscripciones() {
        val carpeta = carpetaActual.value
        aPapelera { almacen.borrarTodas(carpeta) }
    }

    fun exportar(formato: Exportador.Formato, lista: List<Transcripcion>) {
        if (lista.isEmpty()) {
            avisar("No hay transcripciones que exportar")
            return
        }
        val carpeta = carpetaActual.value
        lifecycleScope.launch {
            try {
                val archivo = withContext(Dispatchers.IO) {
                    Exportador.exportar(this@MainActivity, formato, carpeta, lista).also {
                        almacen.registrar("Exportación", "$carpeta: ${lista.size} transcripciones en ${formato.name}")
                    }
                }
                Exportador.compartir(this@MainActivity, archivo, formato)
            } catch (e: Exception) {
                Log.e(TAG, "Error exportando", e)
                avisar("No se pudo generar el archivo ${formato.extension.uppercase()}")
            }
        }
    }

    fun abrirAjustes() {
        startActivity(Intent(this, SettingsActivity::class.java))
    }

    fun avisar(mensaje: String) {
        runOnUiThread { Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show() }
    }

    companion object {
        private const val TAG = "Sanivox"
    }
}
