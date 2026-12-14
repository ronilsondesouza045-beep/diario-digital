package com.diario.bridge

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Format {

    private const val MAX = 3600

    private fun clock(ts: Long): String {
        val f = SimpleDateFormat("dd/MM HH:mm", Locale("pt", "BR"))
        return f.format(Date(if (ts > 0L) ts else System.currentTimeMillis()))
    }

    fun chunks(text: String): List<String> {
        if (text.length <= MAX) return listOf(text)
        val out = ArrayList<String>()
        var rest = text
        while (rest.length > MAX) {
            var cut = rest.lastIndexOf('\n', MAX)
            if (cut < MAX / 2) cut = rest.lastIndexOf(' ', MAX)
            if (cut < MAX / 2) cut = MAX
            out.add(rest.substring(0, cut).trim())
            rest = rest.substring(cut).trimStart()
        }
        if (rest.isNotEmpty()) out.add(rest)
        return out
    }

    fun messages(m: Msg): List<String> {
        val parts = chunks(m.text)
        return parts.mapIndexed { i, part ->
            buildString {
                append("<b>").append(Telegram.escape(m.app)).append("</b>")
                val who = m.sender
                if (!who.isNullOrBlank() && who != m.app) {
                    append(" · 👤 <b>").append(Telegram.escape(who)).append("</b>")
                }
                append("\n<blockquote>").append(Telegram.escape(part)).append("</blockquote>")
                if (i == 0) append("\n<code>").append(clock(m.ts)).append("</code>")
            }
        }
    }
}
