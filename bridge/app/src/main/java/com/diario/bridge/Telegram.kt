package com.diario.bridge

import android.content.Context
import android.util.Log
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object Telegram {

    private const val TAG = "bridge:tg"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    fun escape(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    /** Chamada genérica à Bot API. Sempre POST, Telegram aceita form em todos os métodos. */
    fun api(token: String, method: String, params: Map<String, String> = emptyMap()): JSONObject? {
        if (token.isBlank()) return null
        return runCatching {
            val body = FormBody.Builder().apply {
                params.forEach { (k, v) -> add(k, v) }
            }.build()
            val req = Request.Builder()
                .url("https://api.telegram.org/bot$token/$method")
                .post(body)
                .build()
            client.newCall(req).execute().use { r ->
                val raw = r.body?.string().orEmpty()
                if (raw.isBlank()) null else JSONObject(raw)
            }
        }.onFailure { Log.w(TAG, "api $method: ${it.message}") }.getOrNull()
    }

    fun sendText(token: String, chat: String, text: String): Boolean {
        if (token.isBlank() || chat.isBlank()) return false
        val res = api(
            token, "sendMessage",
            mapOf(
                "chat_id" to chat,
                "text" to text,
                "parse_mode" to "HTML",
                "disable_web_page_preview" to "true"
            )
        ) ?: return false
        return res.optBoolean("ok", false)
    }

    fun send(ctx: Context, text: String): Boolean =
        sendText(Vault.token(ctx), Vault.chat(ctx), text)

    fun discoverChat(token: String): String? {
        val res = api(token, "getUpdates", mapOf("limit" to "30", "timeout" to "0")) ?: return null
        val arr = res.optJSONArray("result") ?: return null
        var chat: String? = null
        for (i in 0 until arr.length()) {
            val msg = arr.optJSONObject(i)?.optJSONObject("message") ?: continue
            val c = msg.optJSONObject("chat") ?: continue
            chat = c.optLong("id", 0L).toString()
        }
        return chat
    }

    fun updates(token: String, offset: Long): org.json.JSONArray? {
        val res = api(
            token, "getUpdates",
            mapOf("offset" to offset.toString(), "timeout" to "0", "limit" to "50")
        ) ?: return null
        return res.optJSONArray("result")
    }
}
