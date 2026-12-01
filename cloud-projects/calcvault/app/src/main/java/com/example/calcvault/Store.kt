package com.example.calcvault

import android.content.Context
import android.util.Base64
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class Store(context: Context) {
    private val p = context.getSharedPreferences("vault", Context.MODE_PRIVATE)

    fun hasPin() = p.contains("hash")

    fun setPin(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        p.edit().putString("salt", encode(salt)).putString("hash", hash(pin, salt)).apply()
    }

    fun checkPin(pin: String): Boolean {
        val salt = p.getString("salt", null) ?: return false
        return hash(pin, Base64.decode(salt, Base64.NO_WRAP)) == p.getString("hash", null)
    }

    fun hidden(): Set<String> = p.getStringSet("hidden", emptySet())!!.toSet()

    fun setHidden(pkg: String, hide: Boolean) {
        val set = if (hide) hidden() + pkg else hidden() - pkg
        p.edit().putStringSet("hidden", set).apply()
    }

    private fun encode(b: ByteArray) = Base64.encodeToString(b, Base64.NO_WRAP)

    private fun hash(pin: String, salt: ByteArray): String {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 20000, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
        return encode(factory.generateSecret(spec).encoded)
    }
}
