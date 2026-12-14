package com.diario.bridge

import android.app.Notification
import android.content.Context
import android.content.pm.PackageManager
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat

data class Msg(
    val app: String,
    val pkg: String,
    val sender: String?,
    val text: String,
    val ts: Long
)

object NotifParser {

    private val labels = HashMap<String, String>()

    fun label(ctx: Context, pkg: String): String = synchronized(labels) {
        labels.getOrPut(pkg) {
            runCatching {
                val pm = ctx.packageManager
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            }.getOrDefault(pkg)
        }
    }

    fun parse(ctx: Context, sbn: StatusBarNotification): List<Msg> {
        val app = label(ctx, sbn.packageName)
        val n: Notification = sbn.notification ?: return emptyList()
        val ex = n.extras
        val title = ex.getCharSequence(NotificationCompat.EXTRA_TITLE)?.toString()?.trim().orEmpty()

        val style = runCatching {
            NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)
        }.getOrNull()

        if (style != null && style.messages.isNotEmpty()) {
            val out = ArrayList<Msg>()
            for (m in style.messages) {
                val body = m.text?.toString()?.trim().orEmpty()
                if (body.isEmpty()) continue
                val who = m.person?.name?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                out.add(
                    Msg(
                        app = app,
                        pkg = sbn.packageName,
                        sender = who ?: title.takeIf { it.isNotEmpty() },
                        text = body,
                        ts = m.timestamp
                    )
                )
            }
            if (out.isNotEmpty()) return out
        }

        val body = (
            ex.getCharSequence(NotificationCompat.EXTRA_BIG_TEXT)?.toString()
                ?: ex.getCharSequence(NotificationCompat.EXTRA_TEXT)?.toString()
                ?: ex.getCharSequenceArray(NotificationCompat.EXTRA_TEXT_LINES)
                    ?.filterNotNull()?.joinToString("\n") { it.toString() }
            )?.trim().orEmpty()

        if (body.isEmpty()) return emptyList()

        val sub = ex.getCharSequence(NotificationCompat.EXTRA_SUB_TEXT)?.toString()?.trim()
        return listOf(
            Msg(
                app = app,
                pkg = sbn.packageName,
                sender = title.takeIf { it.isNotEmpty() } ?: sub?.takeIf { it.isNotEmpty() },
                text = body,
                ts = 0L
            )
        )
    }

    fun hasPackage(ctx: Context, pkg: String): Boolean = runCatching {
        ctx.packageManager.getApplicationInfo(pkg, 0)
        true
    }.getOrElse { e ->
        e !is PackageManager.NameNotFoundException
    }
}
