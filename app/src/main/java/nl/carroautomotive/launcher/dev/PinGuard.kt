package nl.carroautomotive.launcher.dev

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Pincode voor Dev Settings. Bewaart alleen een gezouten PBKDF2-hash, nooit de pin zelf.
 * Na [MAX_ATTEMPTS] foute pogingen volgt een lockout die telkens verdubbelt (30 s, 60 s, 120 s…).
 *
 * De standaard-pin komt uit de build (`carroDevPin`) en geldt tot iemand hem op het toestel wijzigt.
 */
class PinGuard(
    private val store: Store,
    defaultPin: String,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    interface Store {
        fun get(key: String): String?
        fun put(key: String, value: String?)
    }

    sealed interface Result {
        data object Ok : Result
        data class Wrong(val attemptsLeft: Int) : Result
        data class LockedOut(val remainingMs: Long) : Result
    }

    init {
        if (store.get(K_HASH) == null) setPin(defaultPin, custom = false)
    }

    val isDefaultPin: Boolean get() = store.get(K_CUSTOM) == null

    fun lockedOutFor(): Long = ((store.get(K_LOCK_UNTIL)?.toLongOrNull() ?: 0L) - clock()).coerceAtLeast(0L)

    fun verify(pin: String): Result {
        lockedOutFor().takeIf { it > 0 }?.let { return Result.LockedOut(it) }
        if (matches(pin)) {
            store.put(K_FAILS, null)
            store.put(K_LEVEL, null)
            return Result.Ok
        }
        val fails = (store.get(K_FAILS)?.toIntOrNull() ?: 0) + 1
        if (fails >= MAX_ATTEMPTS) {
            val level = store.get(K_LEVEL)?.toIntOrNull() ?: 0
            val duration = BASE_LOCKOUT_MS shl level.coerceAtMost(6)
            store.put(K_LOCK_UNTIL, (clock() + duration).toString())
            store.put(K_LEVEL, (level + 1).toString())
            store.put(K_FAILS, null)
            return Result.LockedOut(duration)
        }
        store.put(K_FAILS, fails.toString())
        return Result.Wrong(MAX_ATTEMPTS - fails)
    }

    fun change(oldPin: String, newPin: String): Boolean {
        if (!isValidPin(newPin) || lockedOutFor() > 0 || !matches(oldPin)) return false
        setPin(newPin, custom = true)
        return true
    }

    private fun matches(pin: String): Boolean {
        val salt = store.get(K_SALT)?.let(::decode) ?: return false
        val expected = store.get(K_HASH)?.let(::decode) ?: return false
        return MessageDigest.isEqual(hash(pin, salt), expected)
    }

    private fun setPin(pin: String, custom: Boolean) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        store.put(K_SALT, encode(salt))
        store.put(K_HASH, encode(hash(pin, salt)))
        store.put(K_CUSTOM, if (custom) "1" else null)
    }

    private fun hash(pin: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
            .generateSecret(PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, 256))
            .encoded

    // hex i.p.v. java.util.Base64 (die bestaat pas vanaf Android 8)
    private fun encode(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
    private fun decode(s: String) = ByteArray(s.length / 2) { i -> s.substring(i * 2, i * 2 + 2).toInt(16).toByte() }

    companion object {
        const val MAX_ATTEMPTS = 5
        const val BASE_LOCKOUT_MS = 30_000L
        private const val ITERATIONS = 20_000
        private const val K_SALT = "pin_salt"
        private const val K_HASH = "pin_hash"
        private const val K_CUSTOM = "pin_custom"
        private const val K_FAILS = "pin_fails"
        private const val K_LEVEL = "pin_lock_level"
        private const val K_LOCK_UNTIL = "pin_lock_until"

        fun isValidPin(pin: String) = pin.length in 4..8 && pin.all { it in '0'..'9' }
    }
}
