package com.doom.os // غيّرها إلى package مشروعك الحقيقي

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private var bridge: AndroidBridge? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        webView = WebView(this)
        setContentView(webView)

        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE

        webView.webViewClient = WebViewClient()
        webView.webChromeClient = WebChromeClient()

        val androidBridge = AndroidBridge(webView) { false }
        bridge = androidBridge
        webView.addJavascriptInterface(androidBridge, "AndroidBridge")

        DoomNotificationListener.onNotificationsUpdated = { json ->
            bridge?.pushNotificationsToWeb(json)
        }

        webView.loadUrl("https://kimos65592.github.io/G/web/")
    }

    override fun onDestroy() {
        if (DoomNotificationListener.onNotificationsUpdated != null) {
            DoomNotificationListener.onNotificationsUpdated = null
        }
        webView.removeJavascriptInterface("AndroidBridge")
        webView.destroy()
        bridge = null
        super.onDestroy()
    }
}
