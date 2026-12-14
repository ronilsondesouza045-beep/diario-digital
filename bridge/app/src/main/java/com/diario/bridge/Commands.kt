package com.diario.bridge

import android.content.Context
import android.os.BatteryManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import java.util.Locale

/** Comandos aceitos pelo bot, executados dentro do próprio app. */
object Commands {

    fun run(ctx: Context, raw: String): String? {
        val text = raw.trim()
        if (!text.startsWith("/")) return null

        val cmd = text.substringBefore(' ')
            .removePrefix("/")
            .substringBefore('@')
            .lowercase(Locale.ROOT)
        val arg = text.substringAfter(' ', "").trim()

        return when (cmd) {
            "start", "help" -> help()
            "status" -> status(ctx)
            "debug" -> debug(ctx)
            "pause" -> {
                Vault.setEnabled(ctx, false)
                "⏸ <b>Captura pausada</b>"
            }
            "resume" -> {
                Vault.setEnabled(ctx, true)
                "▶️ <b>Captura ativa</b>"
            }
            "ping" -> "🏓 pong · <code>${System.currentTimeMillis() / 1000}</code>"
            "apps" -> apps(ctx)
            "mute" -> mute(ctx, arg, true)
            "unmute" -> mute(ctx, arg, false)
            "wipe" -> {
                Vault.drainPending(ctx)
                "🧹 <b>Fila de reenvio limpa</b>"
            }
            "test" -> if (Vault.enabled(ctx)) "✅ <b>Agente operando</b>" else "⚠️ <b>Agente pausado</b>"
            else -> null
        }
    }

    private fun help(): String = buildString {
        append("<b>Comandos</b>\n")
        append("/status — estado do agente\n")
        append("/debug — diagnóstico de captura\n")
        append("/pause — parar a captura\n")
        append("/resume — voltar a capturar\n")
        append("/apps — apps vistos recentemente\n")
        append("/mute pacote — silenciar app\n")
        append("/unmute pacote — reativar app\n")
        append("/wipe — limpar fila de reenvio\n")
        append("/test — checar se está vivo")
    }

    private fun status(ctx: Context): String {
        val listener = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
        val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val battery = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return buildString {
            append("<b>📟 Agente</b>\n")
            append("Modelo: <code>").append(Telegram.escape("${Build.MANUFACTURER} ${Build.MODEL}")).append("</code>\n")
            append("Android: <code>").append(Build.VERSION.RELEASE).append("</code> (SDK ").append(Build.VERSION.SDK_INT).append(")\n")
            append("Listener: ").append(if (listener) "✅ ativo" else "❌ desligado").append('\n')
            append("Captura: ").append(if (Vault.enabled(ctx)) "▶️ ativa" else "⏸ pausada").append('\n')
            append("Enviadas: <code>").append(Vault.counter(ctx)).append("</code>\n")
            append("Fila: <code>").append(Vault.pendingCount(ctx)).append("</code>\n")
            append("Bateria: <code>").append(battery).append("%</code>")
        }
    }

    private fun debug(ctx: Context): String {
        val listener = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
        val last = Vault.lastNotifAt(ctx)
        val ago = if (last == 0L) "nunca" else "${(System.currentTimeMillis() - last) / 1000}s atrás"
        return buildString {
            append("<b>🔧 Debug</b>\n")
            append("Pacote: <code>").append(ctx.packageName).append("</code>\n")
            append("Listener: ").append(if (listener) "✅" else "❌").append('\n')
            append("Captura: ").append(if (Vault.enabled(ctx)) "▶️" else "⏸").append('\n')
            append("Chat: <code>").append(Vault.chat(ctx).ifBlank { "—" }).append("</code>\n")
            append("Última notificação: ").append(ago).append('\n')
            append("Enviadas: ").append(Vault.counter(ctx)).append('\n')
            append("Fila: ").append(Vault.pendingCount(ctx))
        }
    }

    private fun apps(ctx: Context): String {
        val list = Vault.apps(ctx)
        if (list.isEmpty()) return "Nenhum app capturado ainda."
        return buildString {
            append("<b>Apps capturados</b>\n")
            list.takeLast(30).reversed().forEach { pkg ->
                append("• ").append(Telegram.escape(NotifParser.label(ctx, pkg)))
                append(" <code>(").append(Telegram.escape(pkg)).append(")</code>\n")
            }
        }.trimEnd()
    }

    private fun mute(ctx: Context, pkg: String, on: Boolean): String {
        if (pkg.isBlank()) return "Use <code>/mute com.exemplo.app</code>"
        if (on) {
            Vault.setMuted(ctx, pkg, true)
            Vault.setUnmuted(ctx, pkg, false)
            return "🔇 <code>${Telegram.escape(pkg)}</code> silenciado"
        }
        Vault.setMuted(ctx, pkg, false)
        Vault.setUnmuted(ctx, pkg, true)
        return "🔊 <code>${Telegram.escape(pkg)}</code> liberado"
    }
}
