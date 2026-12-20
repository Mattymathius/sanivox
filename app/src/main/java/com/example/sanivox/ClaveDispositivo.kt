package com.example.sanivox

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Clave AES de la app en Android Keystore. No se puede extraer: el cifrado se hace dentro del
 * almacén de claves. No exige autenticación para usarse, porque hay que poder guardar lo que se
 * dicta aunque la app esté bloqueada o en segundo plano.
 */
object ClaveDispositivo {
    private const val ALMACEN = "AndroidKeyStore"
    private const val ALIAS = "sanivox_transcripciones"

    @Synchronized
    fun obtener(): SecretKey {
        val ks = KeyStore.getInstance(ALMACEN).apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ALMACEN).run {
            init(spec)
            generateKey()
        }
    }
}
