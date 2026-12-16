package cz.vlacek.cteci;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Po spuštění se podívá na poslední Release na GitHubu. Když je tam novější
 * verze, nabídne ji, stáhne APK a otevře instalaci (Android vždy chce jedno
 * potvrzení od člověka, potichu instalovat aplikace mimo obchod nejde).
 */
final class Updater {

    private static final String LATEST =
            "https://api.github.com/repos/Konypp/Cteci-vlacek/releases/latest";
    private static final String ASSET = "CteciVlacek.apk";

    private final Activity act;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private File pendingApk;

    Updater(Activity act) {
        this.act = act;
    }

    /** Zkontroluje novou verzi na pozadí. Chyby (třeba bez internetu) tiše ignoruje. */
    void check() {
        new Thread(() -> {
            try {
                JSONObject rel = new JSONObject(new String(get(LATEST), "UTF-8"));
                int remote = parseBuild(rel.optString("tag_name"));
                if (remote <= currentBuild()) return;
                JSONArray assets = rel.optJSONArray("assets");
                if (assets == null) return;
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject a = assets.getJSONObject(i);
                    if (ASSET.equals(a.optString("name"))) {
                        String url = a.getString("browser_download_url");
                        ui.post(() -> offer(remote, url));
                        return;
                    }
                }
            } catch (Exception ignored) {
            }
        }).start();
    }

    /** Volá se z onResume: po povolení instalace v nastavení pokračuje v instalaci. */
    void resume() {
        if (pendingApk != null && canInstall()) {
            File f = pendingApk;
            pendingApk = null;
            install(f);
        }
    }

    private void offer(int build, String url) {
        if (act.isFinishing()) return;
        new AlertDialog.Builder(act)
                .setTitle("Nová verze vláčku")
                .setMessage("Je tu verze 1." + build + ". Chceš ji teď nainstalovat? Pokrok zůstane.")
                .setPositiveButton("Aktualizovat", (d, w) -> download(url))
                .setNegativeButton("Později", null)
                .show();
    }

    private void download(String url) {
        ProgressBar bar = new ProgressBar(act);
        int pad = (int) (24 * act.getResources().getDisplayMetrics().density);
        bar.setPadding(pad, pad, pad, pad);
        AlertDialog wait = new AlertDialog.Builder(act)
                .setTitle("Stahuji novou verzi…")
                .setView(bar)
                .setCancelable(false)
                .show();
        new Thread(() -> {
            try {
                File dir = new File(act.getCacheDir(), "update");
                dir.mkdirs();
                File apk = new File(dir, ASSET);
                try (InputStream in = open(url); OutputStream out = new FileOutputStream(apk)) {
                    byte[] buf = new byte[64 * 1024];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
                ui.post(() -> {
                    wait.dismiss();
                    install(apk);
                });
            } catch (Exception e) {
                ui.post(() -> {
                    wait.dismiss();
                    Toast.makeText(act, "Stažení se nepovedlo, zkusím to příště.", Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private boolean canInstall() {
        return Build.VERSION.SDK_INT < 26 || act.getPackageManager().canRequestPackageInstalls();
    }

    private void install(File apk) {
        if (!canInstall()) {
            // Jednou je potřeba povolit "Instalovat neznámé aplikace" pro Čtecí vláček.
            pendingApk = apk;
            Toast.makeText(act, "Povol instalaci a vrať se zpátky do vláčku.", Toast.LENGTH_LONG).show();
            act.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + act.getPackageName())));
            return;
        }
        Uri uri = FileProvider.getUriForFile(act, act.getPackageName() + ".files", apk);
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(uri, "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        act.startActivity(i);
    }

    @SuppressWarnings("deprecation")
    private long currentBuild() {
        try {
            PackageInfo p = act.getPackageManager().getPackageInfo(act.getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28 ? p.getLongVersionCode() : p.versionCode;
        } catch (Exception e) {
            return Long.MAX_VALUE;
        }
    }

    /** "v1.12" -> 12 */
    private static int parseBuild(String tag) {
        try {
            return Integer.parseInt(tag.substring(tag.lastIndexOf('.') + 1));
        } catch (Exception e) {
            return -1;
        }
    }

    private static InputStream open(String url) throws Exception {
        // GitHub přesměrovává stažení na jiný server, redirecty následujeme ručně.
        for (int i = 0; i < 5; i++) {
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            c.setInstanceFollowRedirects(false);
            c.setRequestProperty("User-Agent", "CteciVlacek-Android");
            c.setRequestProperty("Accept", "application/vnd.github+json, */*");
            int code = c.getResponseCode();
            if (code >= 300 && code < 400) {
                url = new URL(new URL(url), c.getHeaderField("Location")).toString();
                c.disconnect();
                continue;
            }
            if (code != 200) throw new Exception("HTTP " + code);
            return c.getInputStream();
        }
        throw new Exception("Too many redirects");
    }

    private static byte[] get(String url) throws Exception {
        try (InputStream in = open(url)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }
}
