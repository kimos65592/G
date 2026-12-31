package com.doom.os // غيّرها إلى package مشروعك الحقيقي

import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.WebView
import org.json.JSONArray
import org.json.JSONObject

class AndroidBridge(
    private val webView: WebView,
    private val onUiAction: (String) -> Boolean
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun openApp(packageOrName: String): Boolean {
        val ctx = webView.context
        val pm = ctx.packageManager
        val target = packageOrName.trim().lowercase()

        val resolvedPkg = when (target) {
            "واتساب", "whatsapp" -> "com.whatsapp"
            "يوتيوب", "youtube" -> "com.google.android.youtube"
            "تيليجرام", "telegram" -> "org.telegram.messenger"
            "الإعدادات", "settings" -> "com.android.settings"
            else -> packageOrName.trim()
        }

        val launchIntent = pm.getLaunchIntentForPackage(resolvedPkg)
            ?: findPackageByLabel(pm, target)?.let { pm.getLaunchIntentForPackage(it) }
            ?: return false

        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        mainHandler.post { ctx.startActivity(launchIntent) }
        return true
    }

    @JavascriptInterface
    fun getNotifications(): String {
        if (!hasNotificationAccess()) return "[]"
        val list = DoomNotificationListener.latestNotifications
        val arr = JSONArray()
        for (item in list) {
            val obj = JSONObject()
            obj.put("app", item.app)
            obj.put("title", item.title)
            obj.put("text", item.text)
            obj.put("time", item.timeMs)
            arr.put(obj)
        }
        return arr.toString()
    }

    @JavascriptInterface
    fun performUiAction(command: String): Boolean {
        return DoomAccessibilityService.instance?.executeCommand(command)
            ?: onUiAction(command)
    }

    @JavascriptInterface
    fun hasNotificationAccess(): Boolean {
        val enabledListeners = Settings.Secure.getString(
            webView.context.contentResolver,
            "enabled_notification_listeners"
        ).orEmpty()
        val listener = ComponentName(webView.context, DoomNotificationListener::class.java)
        return enabledListeners.split(':').any {
            ComponentName.unflattenFromString(it) == listener
        }
    }

    @JavascriptInterface
    fun openNotificationAccessSettings() {
        mainHandler.post {
            webView.context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
    }

    @JavascriptInterface
    fun hasAccessibilityAccess(): Boolean {
        val context = webView.context
        if (Settings.Secure.getInt(
                context.contentResolver,
                Settings.Secure.ACCESSIBILITY_ENABLED,
                0
            ) != 1
        ) return false

        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        val service = ComponentName(context, DoomAccessibilityService::class.java)
        return enabledServices.split(':').any {
            ComponentName.unflattenFromString(it) == service
        }
    }

    @JavascriptInterface
    fun openAccessibilitySettings() {
        mainHandler.post {
            webView.context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
    }

    fun pushNotificationsToWeb(jsonArrayStr: String) {
        val escaped = JSONObject.quote(jsonArrayStr)
        mainHandler.post {
            webView.evaluateJavascript(
                "window.DOOM_NATIVE && window.DOOM_NATIVE.onNotifications($escaped);",
                null
            )
        }
    }

    private fun findPackageByLabel(pm: PackageManager, query: String): String? {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activities = pm.queryIntentActivities(intent, 0)
        for (info in activities) {
            val label = info.loadLabel(pm)?.toString()?.lowercase().orEmpty()
            if (label.contains(query)) return info.activityInfo.packageName
        }
        return null
    }
}
