package com.doom.os

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.CopyOnWriteArrayList

data class CapturedNotification(
    val app: String,
    val title: String,
    val text: String,
    val timeMs: Long
)

class DoomNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val extras = sbn.notification.extras
        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val text = extras.getCharSequence("android.text")?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        val entry = CapturedNotification(
            app = sbn.packageName ?: "app",
            title = title,
            text = text,
            timeMs = sbn.postTime
        )
        latestNotifications.add(0, entry)
        while (latestNotifications.size > 30) {
            latestNotifications.removeAt(latestNotifications.lastIndex)
        }
        onNotificationsUpdated?.invoke(toJsonArray())
    }

    companion object {
        val latestNotifications = CopyOnWriteArrayList<CapturedNotification>()
        @JvmStatic
        @Volatile
        var onNotificationsUpdated: ((String) -> Unit)? = null

        @JvmStatic
        fun toJsonArray(): String {
            val arr = JSONArray()
            for (n in latestNotifications) {
                arr.put(
                    JSONObject()
                        .put("app", n.app)
                        .put("title", n.title)
                        .put("text", n.text)
                        .put("time", n.timeMs)
                )
            }
            return arr.toString()
        }
    }
}
