package cz.vlacek.cteci;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import androidx.webkit.WebViewAssetLoader;

/**
 * Celá hra je webová stránka v assets/www/index.html.
 * Načítá se přes https://appassets.androidplatform.net, aby fungoval localStorage
 * (uložený pokrok, garáž, odznaky) stejně jako v prohlížeči.
 */
public class MainActivity extends Activity {

    private static final String HOST = "appassets.androidplatform.net";
    private static final String START = "https://" + HOST + "/assets/www/index.html";

    private WebView web;
    private Updater updater;
    private Speech speech;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .setDomain(HOST)
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();

        web = new WebView(this);
        web.setBackgroundColor(0x00000000);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setTextZoom(100);

        web.addJavascriptInterface(new Store(this), "VlacekStore");
        speech = new Speech(this, id -> web.post(() -> web.evaluateJavascript(
                "window.__ttsDone&&window.__ttsDone('" + id.replaceAll("[^a-z0-9]", "") + "')", null)));
        web.addJavascriptInterface(speech, "VlacekTTS");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                if (HOST.equals(u.getHost()) && "/assets/www/index.html".equals(u.getPath())) {
                    try {
                        return page();
                    } catch (Exception ignored) {
                    }
                }
                return loader.shouldInterceptRequest(u);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                if (HOST.equals(u.getHost())) return false;
                // Odkazy ven otevřít v prohlížeči, ne v aplikaci.
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, u));
                } catch (Exception ignored) {
                }
                return true;
            }
        });

        // Obsah nemá zajíždět pod stavový a navigační pruh (Android 15+).
        FrameLayout root = new FrameLayout(this);
        root.addView(web, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int top, bottom, left, right;
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets i = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                top = i.top; bottom = i.bottom; left = i.left; right = i.right;
            } else {
                top = insets.getSystemWindowInsetTop();
                bottom = insets.getSystemWindowInsetBottom();
                left = insets.getSystemWindowInsetLeft();
                right = insets.getSystemWindowInsetRight();
            }
            v.setPadding(left, top, right, bottom);
            return insets;
        });

        setContentView(root);

        if (savedInstanceState != null) {
            web.restoreState(savedInstanceState);
        } else {
            web.loadUrl(START);
        }

        updater = new Updater(this);
        updater.check();
    }

    /** index.html z assets se zálohou pokroku vloženou hned za <head>. */
    private WebResourceResponse page() throws java.io.IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try (java.io.InputStream in = getAssets().open("www/index.html")) {
            byte[] b = new byte[16384];
            int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
        }
        String html = out.toString("UTF-8");
        int i = html.indexOf("<head>");
        html = i < 0 ? Store.BOOT_JS + html
                : html.substring(0, i + 6) + Store.BOOT_JS + html.substring(i + 6);
        return new WebResourceResponse("text/html", "UTF-8",
                new java.io.ByteArrayInputStream(html.getBytes("UTF-8")));
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        web.saveState(outState);
    }

    @Override
    protected void onPause() {
        super.onPause();
        web.onPause();
        if (speech != null) speech.stop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
        if (updater != null) updater.resume();
    }

    /**
     * Zpět (tlačítko i gesto od kraje): ze hry nebo z garáže se vrátí do hlavní nabídky
     * stejně jako tlačítko Domů. V hlavní nabídce se zeptá, jestli aplikaci ukončit.
     */
    private static final String BACK_JS =
            "(function(){var h=document.getElementById('home');if(h&&!h.hidden)return 'exit';var b=Array.prototype.find.call(document.querySelectorAll('[data-a=\"home\"]'),function(e){return e.offsetParent!==null});if(b){b.click();return 'home'}return 'exit'})()";

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        web.evaluateJavascript(BACK_JS, result -> {
            if (!"\"home\"".equals(result) && !isFinishing()) {
                new android.app.AlertDialog.Builder(MainActivity.this)
                        .setMessage("Chceš ukončit Čtecí vláček?")
                        .setPositiveButton("Ukončit", (d, w) -> finish())
                        .setNegativeButton("Zůstat", null)
                        .show();
            }
        });
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.destroy();
        }
        if (speech != null) speech.shutdown();
        super.onDestroy();
    }
}
