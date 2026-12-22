package com.webapkbuilder.app.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONArray
import org.json.JSONObject

enum class Provider(val title: String, val baseUrl: String) {
    ANTHROPIC("Claude", "https://api.anthropic.com/v1"),
    OPENAI("OpenAI", "https://api.openai.com/v1"),
    GEMINI("Gemini", "https://generativelanguage.googleapis.com/v1beta/openai"),
    OPENROUTER("OpenRouter", "https://openrouter.ai/api/v1"),
    GROQ("Groq", "https://api.groq.com/openai/v1"),
    CUSTOM("Custom", ""),
}

class AiModel(val id: String, val provider: Provider, val baseUrl: String, val model: String, val apiKey: String) {
    val label get() = "${provider.title} · $model"
}

/** Saved AI models. API keys are encrypted with a key that never leaves the Android Keystore. */
class AiStore(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("ai_models", Context.MODE_PRIVATE)

    var selectedId: String?
        get() = prefs.getString("selected", null)
        set(v) { prefs.edit().putString("selected", v).apply() }

    fun load(): List<AiModel> = try {
        val arr = JSONArray(prefs.getString("models", "[]"))
        List(arr.length()) { arr.getJSONObject(it) }.mapNotNull { j ->
            try {
                AiModel(j.getString("id"), Provider.valueOf(j.getString("provider")), j.getString("baseUrl"), j.getString("model"), decrypt(j.getString("key")))
            } catch (_: Exception) { null }
        }
    } catch (_: Exception) { emptyList() }

    fun save(models: List<AiModel>) {
        val arr = JSONArray()
        models.forEach {
            arr.put(JSONObject().put("id", it.id).put("provider", it.provider.name).put("baseUrl", it.baseUrl).put("model", it.model).put("key", encrypt(it.apiKey)))
        }
        prefs.edit().putString("models", arr.toString()).apply()
    }

    private fun secretKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return gen.generateKey()
    }

    private fun encrypt(s: String): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, secretKey())
        return Base64.encodeToString(c.iv + c.doFinal(s.toByteArray()), Base64.NO_WRAP)
    }

    private fun decrypt(s: String): String {
        val raw = Base64.decode(s, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, raw, 0, 12))
        return String(c.doFinal(raw, 12, raw.size - 12))
    }

    private companion object { const val ALIAS = "webapk_ai_keys" }
}
