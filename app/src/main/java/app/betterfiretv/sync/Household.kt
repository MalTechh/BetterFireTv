package app.betterfiretv.sync

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * A household is a set of TVs sharing a short pairing code (e.g. "K7QM-2XPA").
 * The code is stretched into an AES-256 key; every sync message is AES-GCM encrypted and
 * authenticated, so devices without the code can neither read nor inject state.
 */
object Household {
    private const val ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ" // no 0/O/1/I confusion
    private val rnd = SecureRandom()

    fun newCode(): String = buildString {
        repeat(8) { i -> if (i == 4) append('-'); append(ALPHABET[rnd.nextInt(ALPHABET.length)]) }
    }

    /** Normalises user input (case, spaces, dashes). Returns null if it isn't a valid code. */
    fun normalize(input: String): String? {
        val c = input.uppercase().filter { it.isLetterOrDigit() }
        if (c.length != 8 || c.any { it !in ALPHABET }) return null
        return c.substring(0, 4) + "-" + c.substring(4)
    }

    fun key(code: String): ByteArray {
        val spec = PBEKeySpec(code.replace("-", "").toCharArray(), "betterfiretv-household-v1".toByteArray(), 20_000, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded
    }

    fun seal(key: ByteArray, plain: ByteArray): ByteArray {
        val nonce = ByteArray(12).also(rnd::nextBytes)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
        return nonce + c.doFinal(plain)
    }

    /** Throws if the message was not produced with the same household key. */
    fun open(key: ByteArray, sealed: ByteArray): ByteArray {
        require(sealed.size > 12 + 16) { "message too short" }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, sealed, 0, 12))
        return c.doFinal(sealed, 12, sealed.size - 12)
    }
}
