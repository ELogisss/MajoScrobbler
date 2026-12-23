package dev.elogisss.majoscrobbler.security

import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Fuente de la clave AES usada para cifrar secretos locales. */
interface SecretKeyProvider {
    fun getOrCreateKey(): SecretKey
}

/**
 * Cifra secretos con AES-GCM usando la clave que provea [keyProvider].
 *
 * El formato guardado es `Base64(iv):Base64(ciphertext+tag)`. Cada cifrado usa un IV
 * aleatorio nuevo, así que dos cifrados del mismo valor son distintos.
 */
class ApiKeyCipher(
    private val keyProvider: SecretKeyProvider,
) {
    fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keyProvider.getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val encoder = Base64.getEncoder()
        return "${encoder.encodeToString(iv)}:${encoder.encodeToString(ciphertext)}"
    }

    fun decrypt(encoded: String): String {
        val parts = encoded.split(":")
        require(parts.size == 2) { "Formato cifrado inválido" }
        val decoder = Base64.getDecoder()
        val iv = decoder.decode(parts[0])
        val ciphertext = decoder.decode(parts[1])
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, keyProvider.getOrCreateKey(), GCMParameterSpec(TAG_BITS, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    companion object {
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val TAG_BITS = 128
    }
}
