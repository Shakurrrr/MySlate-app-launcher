package com.myslates.launcher.security

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.math.min

object PasswordStore {
    private const val PREFS = "prefs_encrypted"
    private const val KEY_HASH = "pw_hash"
    private const val KEY_SALT = "pw_salt"
    private const val KEY_ITER = "pw_iter"
    private const val KEY_FAILS = "failed_attempts"
    private const val KEY_LOCK_UNTIL = "lock_until_epoch_ms"
    private const val DEFAULT_ITERS = 120_000
    /** After this many consecutive failures, backoff begins */
    const val MAX_BEFORE_BACKOFF = 5


    private fun prefs(ctx: android.content.Context): android.content.SharedPreferences {
        val masterKey = androidx.security.crypto.MasterKey.Builder(ctx)
            .setKeyScheme(androidx.security.crypto.MasterKey.KeyScheme.AES256_GCM)
            .build()
        return androidx.security.crypto.EncryptedSharedPreferences.create(
            ctx, PREFS, masterKey,
            androidx.security.crypto.EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            androidx.security.crypto.EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun hasPassword(ctx: android.content.Context): Boolean = prefs(ctx).contains(KEY_HASH)

    fun setPassword(ctx: android.content.Context, newPassword: CharArray, iterations: Int = DEFAULT_ITERS) {
        val salt = java.security.SecureRandom().generateSeed(32)
        val hash = pbkdf2(newPassword, salt, iterations)
        prefs(ctx).edit()
            .putString(KEY_HASH, android.util.Base64.encodeToString(hash, android.util.Base64.NO_WRAP))
            .putString(KEY_SALT, android.util.Base64.encodeToString(salt, android.util.Base64.NO_WRAP))
            .putInt(KEY_ITER, iterations)
            .apply()
        newPassword.fill('\u0000')
        resetThrottle(ctx)
    }

    fun verify(ctx: android.content.Context, password: CharArray): Boolean {
        val p = prefs(ctx)
        val hashB64 = p.getString(KEY_HASH, null) ?: return false
        val saltB64 = p.getString(KEY_SALT, null) ?: return false
        val iters = p.getInt(KEY_ITER, DEFAULT_ITERS)
        val calc = pbkdf2(password, android.util.Base64.decode(saltB64, android.util.Base64.NO_WRAP), iters)
        val ok = java.security.MessageDigest.isEqual(calc, android.util.Base64.decode(hashB64, android.util.Base64.NO_WRAP))
        if (ok) resetThrottle(ctx) else recordFailure(ctx)
        password.fill('\u0000')
        return ok
    }

    fun isLocked(ctx: android.content.Context, now: Long = System.currentTimeMillis()): Boolean =
        prefs(ctx).getLong(KEY_LOCK_UNTIL, 0L) > now

    fun remainingLockMs(ctx: android.content.Context, now: Long = System.currentTimeMillis()): Long =
        (prefs(ctx).getLong(KEY_LOCK_UNTIL, 0L) - now).coerceAtLeast(0L)

    /** NEW: expose current failed attempt count (since last success) */
    fun failedAttempts(ctx: android.content.Context): Int = prefs(ctx).getInt(KEY_FAILS, 0)

    private fun recordFailure(ctx: android.content.Context) {
        val p = prefs(ctx)
        val fails = p.getInt(KEY_FAILS, 0) + 1
        val backoffSec = if (fails < MAX_BEFORE_BACKOFF) 0 else kotlin.math.min(600, 30 shl (fails - MAX_BEFORE_BACKOFF))
        p.edit()
            .putInt(KEY_FAILS, fails)
            .putLong(KEY_LOCK_UNTIL, if (backoffSec == 0) 0L else System.currentTimeMillis() + backoffSec * 1000L)
            .apply()
    }


    private fun resetThrottle(ctx: android.content.Context) {
        prefs(ctx).edit()
            .putInt(KEY_FAILS, 0)
            .putLong(KEY_LOCK_UNTIL, 0L)
            .apply()
    }

    private fun pbkdf2(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = javax.crypto.spec.PBEKeySpec(password, salt, iterations, 256)
        return javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }
}
