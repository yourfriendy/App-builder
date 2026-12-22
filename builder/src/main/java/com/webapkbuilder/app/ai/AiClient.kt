package com.webapkbuilder.app.ai

import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONArray
import org.json.JSONObject

class AiReply(val text: String, val truncated: Boolean)

/** Minimal client for the Anthropic Messages API and OpenAI-compatible chat APIs. All calls block. */
object AiClient {
    private const val SYSTEM = "You are a coding assistant inside a mobile web app studio. The project is plain HTML, CSS and JavaScript " +
        "shown in an Android WebView. When you change the current file, reply with the COMPLETE new file in a single fenced code block, " +
        "followed by a short explanation. Keep the page mobile friendly."

    private fun open(provider: Provider, url: String, key: String): HttpURLConnection {
        require(url.startsWith("https://")) { "The API address must start with https://" }
        return (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20000
            readTimeout = 600000
            instanceFollowRedirects = false // never forward the API key to another host
            if (provider == Provider.ANTHROPIC) {
                setRequestProperty("x-api-key", key)
                setRequestProperty("anthropic-version", "2023-06-01")
            } else {
                setRequestProperty("Authorization", "Bearer $key")
            }
        }
    }

    private fun read(c: HttpURLConnection): JSONObject {
        val code = c.responseCode
        val body = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        if (code !in 200..299) {
            val message = try { JSONObject(body).getJSONObject("error").getString("message") } catch (_: Exception) { body.take(200) }
            error("API error $code: $message")
        }
        return JSONObject(body)
    }

    fun listModels(provider: Provider, baseUrl: String, key: String): List<String> {
        val query = if (provider == Provider.ANTHROPIC) "?limit=100" else ""
        val data = read(open(provider, baseUrl.trimEnd('/') + "/models" + query, key)).getJSONArray("data")
        return List(data.length()) { data.getJSONObject(it).getString("id").removePrefix("models/") }
    }

    fun ask(m: AiModel, prompt: String): AiReply {
        val anthropic = m.provider == Provider.ANTHROPIC
        val c = open(m.provider, m.baseUrl.trimEnd('/') + if (anthropic) "/messages" else "/chat/completions", m.apiKey)
        c.requestMethod = "POST"
        c.doOutput = true
        c.setRequestProperty("content-type", "application/json")
        val user = JSONObject().put("role", "user").put("content", prompt)
        val body = JSONObject().put("model", m.model)
        if (anthropic) body.put("max_tokens", 16000).put("system", SYSTEM).put("messages", JSONArray().put(user))
        else body.put("messages", JSONArray().put(JSONObject().put("role", "system").put("content", SYSTEM)).put(user))
        c.outputStream.use { it.write(body.toString().toByteArray()) }
        val json = read(c)
        return if (anthropic) {
            val blocks = json.getJSONArray("content")
            val text = (0 until blocks.length()).map { blocks.getJSONObject(it) }.filter { it.optString("type") == "text" }.joinToString("") { it.getString("text") }
            val stop = json.optString("stop_reason")
            AiReply(text.ifEmpty { "No text in the reply (stop reason: $stop)." }, stop == "max_tokens")
        } else {
            val choice = json.getJSONArray("choices").getJSONObject(0)
            val message = choice.getJSONObject("message")
            val text = if (message.isNull("content")) "" else message.getString("content")
            AiReply(text.ifEmpty { "No text in the reply." }, choice.optString("finish_reason") == "length")
        }
    }

    /** The first fenced code block of a reply (or of pasted text), if any. */
    fun codeBlock(text: String): String? =
        Regex("```[A-Za-z0-9_+-]*[ \\t]*\\r?\\n([\\s\\S]*?)\\r?\\n?```").find(text)?.groupValues?.get(1)
}
