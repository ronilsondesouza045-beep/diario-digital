package com.diario.bridge

import android.content.Context

/**
 * Cache de deduplicação: guarda o hash da última carga vista por chave de
 * notificação. Sem isso, cada atualização da mesma notificação (WhatsApp
 * reposta a conversa inteira a cada mensagem) viraria spam no bot.
 */
class Seen(ctx: Context) {

    private val p = ctx.applicationContext.getSharedPreferences("seen", Context.MODE_PRIVATE)

    @Synchronized
    fun isNew(key: String, fingerprint: String): Boolean {
        if (p.all.size > 2000) p.edit().clear().apply()
        val id = "h:" + key
        val h = fingerprint.hashCode()
        if (p.getInt(id, Int.MIN_VALUE) == h) return false
        p.edit().putInt(id, h).apply()
        return true
    }
}
