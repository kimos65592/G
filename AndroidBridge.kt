package com.doom.os // غيّرها إلى package مشروعك الحقيقي

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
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
