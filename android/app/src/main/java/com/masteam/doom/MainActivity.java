package com.masteam.doom;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.webkit.GeolocationPermissions;
import android.webkit.PermissionRequest;
import android.webkit.WebResourceRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.doom.os.AndroidBridge;
import com.doom.os.DoomNotificationListener;

public class MainActivity extends AppCompatActivity {
    private static final String WEB_URL = "https://kimos65592.github.io/G/web/";
    private static final String TRUSTED_HOST = "kimos65592.github.io";
    private static final String TRUSTED_PATH = "/G/web";
    private static final int LOCATION_PERMISSION_REQUEST = 102;

    private WebView webView;
    private AndroidBridge androidBridge;
    private PermissionRequest pendingAudioPermissionRequest;
    private GeolocationPermissions.Callback pendingLocationCallback;
    private String pendingLocationOrigin;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setGeolocationEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            settings.setSafeBrowsingEnabled(true);
        }

        androidBridge = new AndroidBridge(webView, command -> {
            runOnUiThread(() -> Toast.makeText(
                    this,
                    "فعّل خدمة إمكانية الوصول من تبويب أندرويد/إشعارات أولاً.",
                    Toast.LENGTH_LONG
            ).show());
            return false;
        });
        webView.addJavascriptInterface(androidBridge, "AndroidBridge");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                if (!isTrustedAppUrl(Uri.parse(url))) view.stopLoading();
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (isTrustedAppUrl(uri)) return false;
                if (!request.isForMainFrame()) return true;
                String scheme = uri.getScheme();
                if ("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme)) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, uri));
                    } catch (ActivityNotFoundException e) {
                        Toast.makeText(MainActivity.this, "لا يوجد متصفح لفتح الرابط.", Toast.LENGTH_SHORT).show();
                    }
                }
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                if (!isTrustedAppUrl(Uri.parse(url))) return;
                androidBridge.pushNotificationsToWeb(DoomNotificationListener.toJsonArray());
                view.evaluateJavascript(
                        "window.DOOM_NATIVE && window.DOOM_NATIVE.onPermissionsChanged();",
                        null
                );
            }
        });
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(() -> {
                    if (!isTrustedOrigin(request.getOrigin().toString())) {
                        request.deny();
                        return;
                    }
                    boolean audioRequested = false;
                    for (String resource : request.getResources()) {
                        if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(resource)) {
                            audioRequested = true;
                            break;
                        }
                    }
                    if (!audioRequested) {
                        request.deny();
                    } else if (ContextCompat.checkSelfPermission(
                            MainActivity.this,
                            Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED) {
                        request.grant(new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE});
                    } else {
                        if (pendingAudioPermissionRequest != null) {
                            pendingAudioPermissionRequest.deny();
                        }
                        pendingAudioPermissionRequest = request;
                        ActivityCompat.requestPermissions(
                                MainActivity.this,
                                new String[]{Manifest.permission.RECORD_AUDIO},
                                101
                        );
                    }
                });
            }

            @Override
            public void onGeolocationPermissionsShowPrompt(
                    String origin,
                    GeolocationPermissions.Callback callback
            ) {
                if (!isTrustedOrigin(origin)) {
                    callback.invoke(origin, false, false);
                    return;
                }
                if (hasLocationPermission()) {
                    callback.invoke(origin, true, false);
                    return;
                }
                if (pendingLocationCallback != null) {
                    pendingLocationCallback.invoke(pendingLocationOrigin, false, false);
                }
                pendingLocationOrigin = origin;
                pendingLocationCallback = callback;
                ActivityCompat.requestPermissions(
                        MainActivity.this,
                        new String[]{
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                        },
                        LOCATION_PERMISSION_REQUEST
                );
            }
        });

        DoomNotificationListener.setOnNotificationsUpdated(json -> {
            runOnUiThread(() -> {
                if (webView != null && androidBridge != null) {
                    androidBridge.pushNotificationsToWeb(json);
                }
            });
            return kotlin.Unit.INSTANCE;
        });
        setContentView(webView);
        webView.loadUrl(WEB_URL);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) {
            webView.evaluateJavascript(
                    "window.DOOM_NATIVE && window.DOOM_NATIVE.onPermissionsChanged();",
                    null
            );
        }
    }

    @Override
    protected void onDestroy() {
        DoomNotificationListener.setOnNotificationsUpdated(null);
        if (pendingAudioPermissionRequest != null) {
            pendingAudioPermissionRequest.deny();
            pendingAudioPermissionRequest = null;
        }
        if (pendingLocationCallback != null) {
            pendingLocationCallback.invoke(pendingLocationOrigin, false, false);
            pendingLocationCallback = null;
            pendingLocationOrigin = null;
        }
        if (webView != null) {
            webView.removeJavascriptInterface("AndroidBridge");
            webView.destroy();
            webView = null;
        }
        androidBridge = null;
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            String[] permissions,
            int[] grantResults
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 101 && pendingAudioPermissionRequest != null) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                    == PackageManager.PERMISSION_GRANTED
                    && isTrustedOrigin(pendingAudioPermissionRequest.getOrigin().toString())) {
                pendingAudioPermissionRequest.grant(
                        new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE}
                );
            } else {
                pendingAudioPermissionRequest.deny();
            }
            pendingAudioPermissionRequest = null;
        }
        if (requestCode == LOCATION_PERMISSION_REQUEST && pendingLocationCallback != null) {
            boolean granted = hasLocationPermission();
            pendingLocationCallback.invoke(pendingLocationOrigin, granted, false);
            pendingLocationCallback = null;
            pendingLocationOrigin = null;
        }
    }

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private boolean isTrustedOrigin(String origin) {
        Uri uri = Uri.parse(origin);
        return "https".equalsIgnoreCase(uri.getScheme())
                && TRUSTED_HOST.equalsIgnoreCase(uri.getHost())
                && (uri.getPort() == -1 || uri.getPort() == 443);
    }

    private boolean isTrustedAppUrl(Uri uri) {
        String path = uri.getPath();
        return isTrustedOrigin(uri.toString())
                && path != null
                && (path.equals(TRUSTED_PATH) || path.startsWith(TRUSTED_PATH + "/"));
    }
}
