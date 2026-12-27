package cl.planfutbol;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import androidx.core.content.FileProvider;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Muestra el plan (archivos dentro de la app, funciona sin internet).
 * Se carga con dirección https para que el reproductor de YouTube funcione dentro de la app.
 */
public class MainActivity extends Activity {
    private static final String BASE = "https://aikus0788.github.io/plan-futbol/index.html";
    private WebView web;
    private View pantallaCompleta;
    private WebChromeClient.CustomViewCallback cerrarPantallaCompleta;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);
        web.addJavascriptInterface(new Puente(), "Android");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                if (!r.isForMainFrame()) return false;
                Uri u = r.getUrl();
                String esquema = u.getScheme();
                if ("http".equals(esquema) || "https".equals(esquema)) {
                    abrirFuera(u);
                    return true;
                }
                return false;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onShowCustomView(View v, CustomViewCallback cb) {
                pantallaCompleta = v;
                cerrarPantallaCompleta = cb;
                ((ViewGroup) getWindow().getDecorView()).addView(v,
                        new FrameLayout.LayoutParams(-1, -1));
            }

            @Override
            public void onHideCustomView() {
                if (pantallaCompleta != null) {
                    ((ViewGroup) getWindow().getDecorView()).removeView(pantallaCompleta);
                    pantallaCompleta = null;
                }
                if (cerrarPantallaCompleta != null) cerrarPantallaCompleta.onCustomViewHidden();
            }
        });
        setContentView(web);
        web.loadDataWithBaseURL(BASE, leerPlan(), "text/html", "utf-8", null);
    }

    private String leerPlan() {
        try (InputStream in = getAssets().open("www/index.html")) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
            return out.toString(StandardCharsets.UTF_8.name());
        } catch (Exception e) {
            return "<p>No se pudo abrir el plan.</p>";
        }
    }

    private void abrirFuera(Uri u) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, u));
        } catch (ActivityNotFoundException e) {
            // sin navegador
        }
    }

    private void js(String codigo) {
        runOnUiThread(() -> web.evaluateJavascript(codigo, null));
    }

    /** Lo que la página puede pedirle a la app. */
    private class Puente {
        @JavascriptInterface
        public void actualizar(String url) {
            new Thread(() -> descargarEInstalar(url)).start();
        }
    }

    private void descargarEInstalar(String url) {
        File apk = new File(getCacheDir(), "PlanFutbol-nueva.apk");
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setInstanceFollowRedirects(true);
            c.setConnectTimeout(20000);
            c.setReadTimeout(30000);
            int total = c.getContentLength();
            try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(apk)) {
                byte[] b = new byte[16384];
                int n, leido = 0, ultimo = -1;
                while ((n = in.read(b)) > 0) {
                    out.write(b, 0, n);
                    leido += n;
                    if (total > 0) {
                        int p = (int) (leido * 100L / total);
                        if (p != ultimo && p % 5 == 0) {
                            ultimo = p;
                            js("window.progreso&&progreso(" + p + ")");
                        }
                    }
                }
            }
        } catch (Exception e) {
            js("avisar('No se pudo descargar. Revisa tu conexión e inténtalo otra vez.')");
            return;
        }
        runOnUiThread(() -> instalar(apk));
    }

    private void instalar(File apk) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && !getPackageManager().canRequestPackageInstalls()) {
            js("avisar('Android necesita un permiso: activa <b>Permitir de esta fuente</b> para Plan Fútbol, vuelve a la app y toca otra vez Buscar actualización.')");
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + getPackageName())));
            } catch (ActivityNotFoundException e) {
                // sin pantalla de permisos
            }
            return;
        }
        Uri u = FileProvider.getUriForFile(this, "cl.planfutbol.archivos", apk);
        Intent i = new Intent(Intent.ACTION_VIEW)
                .setDataAndType(u, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(i);
            js("window.descargado&&descargado()");
        } catch (ActivityNotFoundException e) {
            js("avisar('No se pudo abrir el instalador.')");
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (pantallaCompleta != null) {
            web.getWebChromeClient();
            ((ViewGroup) getWindow().getDecorView()).removeView(pantallaCompleta);
            pantallaCompleta = null;
            if (cerrarPantallaCompleta != null) cerrarPantallaCompleta.onCustomViewHidden();
        } else if (web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
