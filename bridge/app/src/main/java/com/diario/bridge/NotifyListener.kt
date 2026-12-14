package com.diario.bridge

import android.app.Notification
import android.content.ComponentName
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

class NotifyListener : NotificationListenerService() {

    companion object {
        private const val TAG = "bridge:listen"

        /** Ruído que não interessa mandar pro bot. */
        private val NOISE = setOf(
            "android",
            "com.diario.bridge",
            "com.android.systemui",
            "com.android.settings",
            "com.android.vending",
            "com.android.packageinstaller",
            "com.android.providers.downloads",
            "com.android.documentsui",
            "com.google.android.gms",
            "com.google.android.gsf",
            "com.google.android.packageinstaller",
            "com.google.android.apps.wellbeing",
            "com.google.android.apps.turbo",
            // Telegram fica fora por padrão: o bot escreve no próprio chat e
            // isso criaria um loop de notificação -> reenvio -> notificação.
            "org.telegram.messenger",
            "org.telegram.plus",
            "org.thunderdog.challegram"
        )
    }

    private val io = Executors.newSingleThreadExecutor()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var poller: Job? = null
    private val seen by lazy { Seen(this) }

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.i(TAG, "listener conectado")
        startPoller()

        val now = System.currentTimeMillis()
        if (now - Vault.onlineStamp(this) > 30 * 60_000L) {
            Vault.setOnlineStamp(this, now)
            io.execute {
                Telegram.send(
                    this,
                    "🟢 <b>Agente online</b>\n<code>" +
                        Telegram.escape("${Build.MANUFACTURER} ${Build.MODEL}") +
                        "</code> · Android ${Build.VERSION.RELEASE}"
                )
            }
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (Build.VERSION.SDK_INT >= 24) {
            runCatching {
                NotificationListenerService.requestRebind(
                    ComponentName(this, NotifyListener::class.java)
                )
            }.onFailure { Log.w(TAG, "rebind: ${it.message}") }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val n = sbn ?: return
        val posted = n.notification ?: return
        if (!Vault.enabled(this)) return
        if (n.isOngoing) return
        if (posted.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (!allowed(n.packageName)) return
        val key = n.key ?: return
        io.execute { handle(n, key) }
    }

    private fun handle(sbn: StatusBarNotification, key: String) {
        runCatching {
            val list = NotifParser.parse(this, sbn)
            if (list.isEmpty()) return
            Vault.setLastNotifAt(this, System.currentTimeMillis())
            for (m in list) {
                if (m.text.isBlank()) continue
                val fingerprint = if (m.ts > 0L) "${m.ts}|${m.text}" else "t|${m.text}"
                if (!seen.isNew(key, fingerprint)) continue

                Vault.noteApp(this, m.pkg)
                var sent = false
                for (body in Format.messages(m)) {
                    if (Telegram.send(this, body)) sent = true else Vault.pushPending(this, body)
                }
                if (sent) Vault.bump(this)
            }
        }.onFailure { Log.w(TAG, "handle: ${it.message}") }
    }

    private fun allowed(pkg: String): Boolean {
        if (pkg == packageName) return false
        if (Vault.unmuted(this).contains(pkg)) return true
        if (Vault.muted(this).contains(pkg)) return false
        if (Vault.captureAll(this)) return true
        return pkg !in NOISE
    }

    private fun startPoller() {
        if (poller?.isActive == true) return
        poller = scope.launch {
            while (isActive) {
                runCatching { pollOnce() }.onFailure { Log.w(TAG, "poll: ${it.message}") }
                delay(7000)
            }
        }
    }

    private fun pollOnce() {
        val token = Vault.token(this)
        if (token.isBlank()) return
        val chat = Vault.chat(this)

        // Token embutido no APK e chat ainda desconhecido: o primeiro /start no
        // bot vincula o aparelho sozinho e libera a fila acumulada.
        if (chat.isBlank()) {
            bindChat(token)
            return
        }

        val arr = Telegram.updates(token, Vault.lastUpdateId(this)) ?: return
        var offset = Vault.lastUpdateId(this)
        var changed = false

        for (i in 0 until arr.length()) {
            val u = arr.optJSONObject(i) ?: continue
            val id = u.optLong("update_id", 0L)
            if (id >= offset) {
                offset = id + 1
                changed = true
            }
            val msg = u.optJSONObject("message") ?: continue
            val from = msg.optJSONObject("chat")?.optString("id") ?: continue
            if (from != chat) continue
            val text = msg.optString("text", "").trim()
            if (text.isEmpty()) continue
            val reply = Commands.run(this, text) ?: continue
            Telegram.send(this, reply)
        }

        if (changed) Vault.setLastUpdateId(this, offset)
    }

    private fun bindChat(token: String) {
        val arr = Telegram.updates(token, 0L) ?: return
        for (i in arr.length() - 1 downTo 0) {
            val msg = arr.optJSONObject(i)?.optJSONObject("message") ?: continue
            val id = msg.optJSONObject("chat")?.optLong("id", 0L) ?: continue
            if (id == 0L) continue

            Vault.setCreds(this, token, id.toString())
            Telegram.sendText(token, id.toString(), "✅ <b>Chat vinculado</b> · este aparelho agora reporta aqui")
            Log.i(TAG, "chat vinculado: $id")

            for (body in Vault.drainPending(this)) Telegram.send(this, body)
            return
        }
    }

    override fun onDestroy() {
        poller?.cancel()
        scope.cancel()
        io.shutdown()
        super.onDestroy()
    }
}
