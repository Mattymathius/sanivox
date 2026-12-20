package com.example.sanivox

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import java.util.Locale

object Preferencias {
    private const val ARCHIVO = "configuracion"

    const val MODO_OSCURO = "modo_oscuro"
    const val PALABRA_CLAVE_ACTIVA = "palabra_clave_activa"
    const val PALABRA_INICIO = "palabra_clave" // nombre antiguo, se mantiene por compatibilidad
    const val PALABRA_FIN = "palabra_parada"
    const val CARPETA_PREDETERMINADA = "carpeta_predeterminada"
    const val BLOQUEO = "bloqueo"
    const val IDIOMA = "idioma"
    const val IDIOMA_DEFECTO = "es"

    // Tienen que estar en el vocabulario del modelo (graph/words.txt); «sanivox» no lo está.
    const val PALABRA_INICIO_DEFECTO = "dakota"
    const val PALABRA_FIN_DEFECTO = "tango"

    private fun prefs(context: Context) = context.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    fun modoOscuro(context: Context): Boolean {
        val p = prefs(context)
        if (p.contains(MODO_OSCURO)) return p.getBoolean(MODO_OSCURO, false)
        // Sin preferencia guardada se usa el tema del sistema.
        val modo = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return modo == Configuration.UI_MODE_NIGHT_YES
    }

    fun palabrasClaveActivas(context: Context) = prefs(context).getBoolean(PALABRA_CLAVE_ACTIVA, true)
    fun palabraInicio(context: Context) =
        prefs(context).getString(PALABRA_INICIO, null)?.takeIf { it.isNotBlank() } ?: PALABRA_INICIO_DEFECTO
    fun palabraFin(context: Context) =
        prefs(context).getString(PALABRA_FIN, null)?.takeIf { it.isNotBlank() } ?: PALABRA_FIN_DEFECTO
    fun carpetaPredeterminada(context: Context) =
        prefs(context).getString(CARPETA_PREDETERMINADA, null) ?: AlmacenTranscripciones.CARPETA_GENERAL

    fun bloqueo(context: Context) = prefs(context).getBoolean(BLOQUEO, false)

    fun idioma(context: Context) = prefs(context).getString(IDIOMA, null) ?: IDIOMA_DEFECTO

    /**
     * Contexto con el idioma de la app, independiente del idioma del sistema. Afecta también a los
     * textos de los componentes de Material (calendario, diálogos).
     */
    fun conIdioma(base: Context): Context {
        val locale = Locale.forLanguageTag(idioma(base))
        Locale.setDefault(locale)
        // Solo el idioma: si se copia la configuración entera, la orientación se queda fija al girar.
        val config = Configuration().apply { setLocales(LocaleList(locale)) }
        return base.createConfigurationContext(config)
    }

    fun guardar(context: Context, clave: String, valor: Boolean) =
        prefs(context).edit().putBoolean(clave, valor).apply()

    fun guardar(context: Context, clave: String, valor: String) =
        prefs(context).edit().putString(clave, valor).apply()
}
