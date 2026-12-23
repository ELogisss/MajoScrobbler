package dev.elogisss.majoscrobbler.security

import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertEquals
import org.junit.Test

class ApiKeyCipherTest {
    private val key = SecretKeySpec(ByteArray(32) { it.toByte() }, "AES")
    private val provider = object : SecretKeyProvider {
        override fun getOrCreateKey() = key
    }
    private val cipher = ApiKeyCipher(provider)

    @Test
    fun encryptThenDecryptRoundTrips() {
        val plaintext = "clave-secreta-con-ñ-y-símbolos-123"
        val encrypted = cipher.encrypt(plaintext)

        assertNotEquals(plaintext, encrypted)
        assertEquals(plaintext, cipher.decrypt(encrypted))
    }

    @Test
    fun sameValueEncryptsDifferentlyEachTime() {
        val first = cipher.encrypt("misma-key")
        val second = cipher.encrypt("misma-key")

        assertNotEquals(first, second)
        assertEquals("misma-key", cipher.decrypt(first))
        assertEquals("misma-key", cipher.decrypt(second))
    }

    @Test
    fun tamperedCiphertextFailsAuthentication() {
        val encrypted = cipher.encrypt("secreta")
        val parts = encrypted.split(":")
        val tamperedBytes = java.util.Base64.getDecoder().decode(parts[1]).also { it[0] = (it[0].toInt() xor 0xFF).toByte() }
        val tampered = parts[0] + ":" + java.util.Base64.getEncoder().encodeToString(tamperedBytes)

        assertThrows(Exception::class.java) { cipher.decrypt(tampered) }
    }

    @Test
    fun wrongKeyCannotDecrypt() {
        val encrypted = cipher.encrypt("secreta")
        val other = ApiKeyCipher(object : SecretKeyProvider {
            override fun getOrCreateKey() = SecretKeySpec(ByteArray(32) { 9 }, "AES")
        })

        assertThrows(Exception::class.java) { other.decrypt(encrypted) }
    }

    @Test
    fun malformedPayloadIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { cipher.decrypt("sin-dos-partes") }
    }
}
