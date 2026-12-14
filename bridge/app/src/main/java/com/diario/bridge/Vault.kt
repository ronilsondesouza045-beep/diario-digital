package com.diario.bridge

import android.content.Context
import org.json.JSONArray

/**
 * Preferências do agente. Token/chat podem vir embutidos no build (BuildConfig)
 * ou ser gravados em runtime pela tela de configuração.
 */
object Vault {

    private fun p(ctx: Context) =
        ctx.applicationContext.getSharedPreferences("bridge", Context.MODE_PRIVATE)

    fun token(ctx: Context): String =
        p(ctx).getString("token", null)?.takeIf { it.isNotBlank() } ?: BuildConfig.TG_TOKEN

    fun chat(ctx: Context): String =
        p(ctx).getString("chat", null)?.takeIf { it.isNotBlank() } ?: BuildConfig.TG_CHAT

    fun setCreds(ctx: Context, token: String, chat: String) {
        p(ctx).edit().putString("token", token.trim()).putString("chat", chat.trim()).apply()
    }

    fun enabled(ctx: Context): Boolean = p(ctx).getBoolean("enabled", true)

    fun setEnabled(ctx: Context, value: Boolean) =
        p(ctx).edit().putBoolean("enabled", value).apply()

    fun captureAll(ctx: Context): Boolean = p(ctx).getBoolean("all", false)

    fun muted(ctx: Context): Set<String> =
        p(ctx).getStringSet("muted", null)?.toSet() ?: emptySet()

    fun setMuted(ctx: Context, pkg: String, on: Boolean) {
        val s = muted(ctx).toMutableSet()
        if (on) s.add(pkg) else s.remove(pkg)
        p(ctx).edit().putStringSet("muted", s).apply()
    }

    fun unmuted(ctx: Context): Set<String> =
        p(ctx).getStringSet("unmuted", null)?.toSet() ?: emptySet()

    fun setUnmuted(ctx: Context, pkg: String, on: Boolean) {
        val s = unmuted(ctx).toMutableSet()
        if (on) s.add(pkg) else s.remove(pkg)
        p(ctx).edit().putStringSet("unmuted", s).apply()
    }

    fun counter(ctx: Context): Int = p(ctx).getInt("count", 0)

    fun bump(ctx: Context) = p(ctx).edit().putInt("count", counter(ctx) + 1).apply()

    fun onlineStamp(ctx: Context): Long = p(ctx).getLong("online", 0L)

    fun setOnlineStamp(ctx: Context, t: Long) = p(ctx).edit().putLong("online", t).apply()

    fun lastNotifAt(ctx: Context): Long = p(ctx).getLong("lastnotif", 0L)

    fun setLastNotifAt(ctx: Context, t: Long) = p(ctx).edit().putLong("lastnotif", t).apply()

    fun lastUpdateId(ctx: Context): Long = p(ctx).getLong("offset", 0L)
    fun setLastUpdateId(ctx: Context, id: Long) = p(ctx).edit().putLong("offset", id).apply()

    // Fila persistente de mensagens que falharam no envio.
    fun pushPending(ctx: Context, msg: String) {
        val arr = JSONArray(p(ctx).getString("pending", "[]"))
        arr.put(msg)
        while (arr.length() > 200) arr.remove(0)
        p(ctx).edit().putString("pending", arr.toString()).apply()
    }

    fun pendingCount(ctx: Context): Int =
        runCatching { JSONArray(p(ctx).getString("pending", "[]")).length() }.getOrDefault(0)

    fun drainPending(ctx: Context): List<String> {
        val raw = p(ctx).getString("pending", "[]")
        if (raw == "[]") return emptyList()
        p(ctx).edit().putString("pending", "[]").apply()
        val arr = JSONArray(raw)
        return List(arr.length()) { arr.getString(it) }
    }

    fun noteApp(ctx: Context, pkg: String) {
        val arr = JSONArray(p(ctx).getString("apps", "[]"))
        val list = List(arr.length()) { arr.getString(it) }.toMutableList()
        list.remove(pkg)
        list.add(pkg)
        while (list.size > 40) list.removeAt(0)
        p(ctx).edit().putString("apps", JSONArray(list).toString()).apply()
    }

    fun apps(ctx: Context): List<String> {
        val arr = JSONArray(p(ctx).getString("apps", "[]"))
        return List(arr.length()) { arr.getString(it) }
    }
}
