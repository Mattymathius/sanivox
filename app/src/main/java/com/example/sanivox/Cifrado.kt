package com.example.sanivox

import java.io.IOException
import java.security.GeneralSecurityException
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface Cifrado {
    fun cifrar(datos: ByteArray): ByteArray
    /** Lo que no está cifrado (ficheros de versiones anteriores) se devuelve tal cual. */
    @Throws(IOException::class)
    fun descifrar(datos: ByteArray): ByteArray
    fun estaCifrado(datos: ByteArray): Boolean
}

object SinCifrado : Cifrado {
    override fun cifrar(datos: ByteArray) = datos
    override fun descifrar(datos: ByteArray) = datos
    override fun estaCifrado(datos: ByteArray) = true
}

/**
 * AES-256-GCM. Formato: «SVX1» + IV (12 bytes) + texto cifrado con la etiqueta de 16 bytes.
 * GCM detecta cualquier cambio en el fichero, así que uno manipulado no se descifra.
 * La clave se pide en cada operación para no guardarla en memoria más de lo necesario.
 */
class CifradoAesGcm(private val clave: () -> SecretKey) : Cifrado {

    private companion object {
        val CABECERA = "SVX1".toByteArray(Charsets.US_ASCII)
        const val TRANSFORMACION = "AES/GCM/NoPadding"
        const val LONGITUD_IV = 12
        const val BITS_ETIQUETA = 128
    }

    override fun cifrar(datos: ByteArray): ByteArray {
        // El IV lo genera el proveedor; Android Keystore no deja elegirlo.
        val cipher = Cipher.getInstance(TRANSFORMACION).apply { init(Cipher.ENCRYPT_MODE, clave()) }
        return CABECERA + cipher.iv + cipher.doFinal(datos)
    }

    override fun descifrar(datos: ByteArray): ByteArray {
        if (!estaCifrado(datos)) return datos
        val inicio = CABECERA.size + LONGITUD_IV
        if (datos.size < inicio) throw IOException("Fichero cifrado incompleto")
        return try {
            val iv = datos.copyOfRange(CABECERA.size, inicio)
            Cipher.getInstance(TRANSFORMACION).run {
                init(Cipher.DECRYPT_MODE, clave(), GCMParameterSpec(BITS_ETIQUETA, iv))
                doFinal(datos, inicio, datos.size - inicio)
            }
        } catch (e: GeneralSecurityException) {
            throw IOException("No se puede descifrar el fichero", e)
        } catch (e: java.security.ProviderException) {
            // Android Keystore lanza esta en algunos fallos internos.
            throw IOException("No se puede descifrar el fichero", e)
        }
    }

    override fun estaCifrado(datos: ByteArray) =
        datos.size >= CABECERA.size && CABECERA.indices.all { datos[it] == CABECERA[it] }
}
