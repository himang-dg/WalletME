package com.himangdg.walletme.util

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** PIN disimpan sebagai hash PBKDF2 + salt acak, dengan jeda setelah 5x salah. */
class Security(context: Context) {
    private val prefs = context.getSharedPreferences("walletme_security", Context.MODE_PRIVATE)

    val isPinEnabled: Boolean get() = prefs.getString("hash", null) != null
    var biometricEnabled: Boolean
        get() = prefs.getBoolean("bio", false)
        set(v) { prefs.edit().putBoolean("bio", v).apply() }

    fun setPin(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        prefs.edit()
            .putString("salt", salt.toHex())
            .putString("hash", hash(pin, salt))
            .putInt("len", pin.length)
            .putInt("fails", 0)
            .apply()
    }

    val pinLength: Int get() = prefs.getInt("len", 4)

    fun disablePin() {
        prefs.edit().remove("hash").remove("salt").remove("len").putBoolean("bio", false).apply()
    }

    /** Sisa detik terkunci karena terlalu sering salah, 0 bila boleh mencoba. */
    fun lockoutSecondsLeft(): Int {
        val until = prefs.getLong("lockUntil", 0L)
        val left = ((until - System.currentTimeMillis()) / 1000).toInt()
        return left.coerceAtLeast(0)
    }

    fun verify(pin: String): Boolean {
        val salt = prefs.getString("salt", null)?.fromHex() ?: return false
        val ok = hash(pin, salt) == prefs.getString("hash", null)
        if (ok) {
            prefs.edit().putInt("fails", 0).apply()
        } else {
            val fails = prefs.getInt("fails", 0) + 1
            val e = prefs.edit().putInt("fails", fails)
            if (fails >= 5) e.putLong("lockUntil", System.currentTimeMillis() + 30_000L * (fails - 4))
            e.apply()
        }
        return ok
    }

    fun canUseBiometric(context: Context): Boolean =
        BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
        ) == BiometricManager.BIOMETRIC_SUCCESS

    fun promptBiometric(activity: FragmentActivity, onSuccess: () -> Unit) {
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Buka WalletMe")
            .setSubtitle("Gunakan sidik jari / wajah")
            .setNegativeButtonText("Pakai PIN")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
            )
            .build()
        runCatching { prompt.authenticate(info) }
    }

    private fun hash(pin: String, salt: ByteArray): String {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 20_000, 256)
        val f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
        return f.generateSecret(spec).encoded.toHex()
    }

    private fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }
    private fun String.fromHex(): ByteArray = chunked(2).map { it.toInt(16).toByte() }.toByteArray()
}
