package com.example.zd2_v4

import android.content.Context
import android.util.Base64
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class Profile(context: Context) {
    private val prefs = context.getSharedPreferences("organizer", Context.MODE_PRIVATE)

    // При первом входе создаём профиль. При повторном сверяем данные.
    fun login(name: String, pin: String): Boolean {
        val saved = prefs.getString("profile", null)
        if (saved != null) {
            val json = JSONObject(saved)
            val salt = Base64.decode(json.getString("salt"), Base64.NO_WRAP)
            return json.getString("name") == name && json.getString("pinHash") == hash(pin, salt)
        }
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        val json = JSONObject()
            .put("name", name)
            .put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .put("pinHash", hash(pin, salt))
        prefs.edit().putString("profile", json.toString()).apply()
        return true
    }

    private fun hash(pin: String, salt: ByteArray): String {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 120000, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }
}
