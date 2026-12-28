package com.growup.tracker;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.net.Uri;
import android.view.Gravity;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.ValueCallback;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final String APP_HOST = "appassets.androidplatform.net";
    private static final String ASSET_PREFIX = "/assets/";
    private static final String DEFAULT_SERVER_URL = "http://127.0.0.1:8000/";
    private static final int FILE_CHOOSER_REQUEST = 41;
    private WebView webView;
    private ValueCallback<Uri[]> fileChooserCallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(12), 0, dp(8), 0);
        TextView title = new TextView(this);
        title.setText("Growth Tracker");
        title.setTextSize(18);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        toolbar.addView(title, new LinearLayout.LayoutParams(0, dp(48), 1));
        Button options = new Button(this);
        options.setText("Options");
        options.setOnClickListener(v -> showOptions());
        toolbar.addView(options, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(48)));
        layout.addView(toolbar);

        webView = new WebView(this);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setSupportZoom(false);
        webView.setWebViewClient(new LocalAssetClient());
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (fileChooserCallback != null) {
                    fileChooserCallback.onReceiveValue(null);
                }
                fileChooserCallback = callback;
                try {
                    startActivityForResult(params.createIntent(), FILE_CHOOSER_REQUEST);
                    return true;
                } catch (Exception e) {
                    fileChooserCallback = null;
                    callback.onReceiveValue(null);
                    Toast.makeText(MainActivity.this, "Could not open file picker", Toast.LENGTH_SHORT).show();
                    return false;
                }
            }
        });
        layout.addView(webView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(layout);

        if (getPreferences(MODE_PRIVATE).getBoolean("server_mode", false)) {
            webView.loadUrl(getPreferences(MODE_PRIVATE)
                    .getString("server_url", DEFAULT_SERVER_URL));
        } else {
            loadOfflineApp();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER_REQUEST && fileChooserCallback != null) {
            Uri[] result = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
            fileChooserCallback.onReceiveValue(result);
            fileChooserCallback = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void loadOfflineApp() {
        getPreferences(MODE_PRIVATE).edit().putBoolean("server_mode", false).apply();
        webView.loadUrl("https://" + APP_HOST + ASSET_PREFIX + "www/index.html");
    }

    private void showOptions() {
        new AlertDialog.Builder(this)
                .setTitle("App mode")
                .setItems(new String[] {
                        "Connect to local Termux server",
                        "Use bundled offline app"
                }, (dialog, which) -> {
                    if (which == 0) {
                        promptForServerUrl();
                    } else {
                        loadOfflineApp();
                    }
                })
                .show();
    }

    private void promptForServerUrl() {
        EditText address = new EditText(this);
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        address.setSingleLine(true);
        address.setText(getPreferences(MODE_PRIVATE)
                .getString("server_url", DEFAULT_SERVER_URL));
        new AlertDialog.Builder(this)
                .setTitle("Termux server address")
                .setMessage("Start server.py in Termux, then connect here. Only this device's localhost is allowed.")
                .setView(address)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Connect", (dialog, which) -> connectToServer(address.getText().toString()))
                .show();
    }

    private void connectToServer(String address) {
        try {
            URI uri = URI.create(address.trim());
            String host = uri.getHost();
            if (!"http".equalsIgnoreCase(uri.getScheme())
                    || !("127.0.0.1".equals(host) || "localhost".equalsIgnoreCase(host))
                    || uri.getPort() < 1 || uri.getPort() > 65535
                    || uri.getUserInfo() != null
                    || (uri.getPath() != null && !uri.getPath().isEmpty() && !"/".equals(uri.getPath()))
                    || uri.getQuery() != null || uri.getFragment() != null) {
                throw new IllegalArgumentException();
            }
            String url = "http://" + host + ":" + uri.getPort() + "/";
            getPreferences(MODE_PRIVATE).edit()
                    .putBoolean("server_mode", true)
                    .putString("server_url", url)
                    .apply();
            webView.loadUrl(url);
        } catch (IllegalArgumentException e) {
            Toast.makeText(this, "Use a localhost URL such as http://127.0.0.1:8000", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onDestroy() {
        if (fileChooserCallback != null) {
            fileChooserCallback.onReceiveValue(null);
            fileChooserCallback = null;
        }
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    private final class LocalAssetClient extends WebViewClient {
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            if (!APP_HOST.equals(request.getUrl().getHost())) {
                return null;
            }

            String path = request.getUrl().getPath();
            if (path == null || path.startsWith("/api/") || "/ringtone".equals(path)) {
                return response("text/plain", 503, "Service Unavailable", "Unavailable in offline APK");
            }

            String assetPath = path.startsWith(ASSET_PREFIX)
                    ? path.substring(ASSET_PREFIX.length())
                    : "www/" + path.substring(1);
            if (assetPath.isEmpty()) {
                assetPath = "www/index.html";
            }
            if (assetPath.contains("..") || assetPath.indexOf('\\') >= 0) {
                return response("text/plain", 404, "Not Found", "Not found");
            }

            try {
                InputStream stream = getAssets().open(assetPath);
                return new WebResourceResponse(mimeType(assetPath), null, stream);
            } catch (IOException e) {
                return response("text/plain", 404, "Not Found", "Not found");
            }
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            Uri uri = request.getUrl();
            if (APP_HOST.equals(uri.getHost())) {
                return false;
            }
            String serverUrl = getPreferences(MODE_PRIVATE).getString("server_url", DEFAULT_SERVER_URL);
            Uri serverUri = Uri.parse(serverUrl);
            return !getPreferences(MODE_PRIVATE).getBoolean("server_mode", false)
                    || !serverUri.getHost().equals(uri.getHost())
                    || serverUri.getPort() != uri.getPort()
                    || !"http".equals(uri.getScheme());
        }

        @Override
        public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
            if (request.isForMainFrame()
                    && getPreferences(MODE_PRIVATE).getBoolean("server_mode", false)) {
                Toast.makeText(MainActivity.this,
                        "Termux server is unavailable. Start server.py and reconnect.",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    private static String mimeType(String path) {
        String lower = path.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".html")) return "text/html";
        if (lower.endsWith(".js")) return "application/javascript";
        if (lower.endsWith(".json") || lower.endsWith(".webmanifest")) return "application/json";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".css")) return "text/css";
        return "application/octet-stream";
    }

    private static WebResourceResponse response(String mime, int status, String reason, String body) {
        return new WebResourceResponse(
                mime,
                "UTF-8",
                status,
                reason,
                null,
                new ByteArrayInputStream(body.getBytes(java.nio.charset.StandardCharsets.UTF_8))
        );
    }
}
