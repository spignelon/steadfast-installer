package app.steadfast.installer;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private final ExecutorService io = Executors.newSingleThreadExecutor();

    private TextView installedText, status;
    private Button stableButton, nightlyButton, retryButton, openButton;
    private ProgressBar progress;
    private Releases.Release stable, nightly, waitingForPermission;
    private boolean busy;

    /** The open screen, which StatusReceiver reports to. */
    static MainActivity current;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        buildScreen();
        current = this;
        load();
    }

    @Override protected void onDestroy() {
        if (current == this) current = null;
        io.shutdownNow();
        super.onDestroy();
    }

    @Override protected void onResume() {
        super.onResume();
        showInstalled();
        if (waitingForPermission != null && getPackageManager().canRequestPackageInstalls()) {
            Releases.Release r = waitingForPermission;
            waitingForPermission = null;
            download(r);
        }
    }

    // ---- screen ----

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView text(LinearLayout parent, String value, int size, String color, int top) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(Color.parseColor(color));
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(top);
        parent.addView(t, lp);
        return t;
    }

    private Button button(LinearLayout parent, String value, boolean filled, int top) {
        Button b = new Button(this);
        b.setText(value);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setMinHeight(dp(56));
        b.setTextColor(Color.parseColor(filled ? "#12121C" : "#FFF4E0"));
        b.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor(filled ? "#FFB454" : "#26263A")));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(top);
        parent.addView(b, lp);
        return b;
    }

    private void buildScreen() {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(24), dp(24), dp(24), dp(24));

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.mipmap.ic_launcher);
        column.addView(icon, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(88)));

        text(column, "Steadfast Installer", 24, "#FFF4E0", 12);
        text(column, "Downloads Steadfast Launcher from its official GitHub releases and installs it. Android asks you to confirm.", 14, "#B9B9C8", 8);
        installedText = text(column, "", 14, "#FFB454", 16);

        stableButton = button(column, "Stable", true, 20);
        text(column, "Recommended. The tested release.", 12, "#8E8EA0", 2);
        nightlyButton = button(column, "Nightly", false, 16);
        text(column, "New features early. May have problems.", 12, "#8E8EA0", 2);
        retryButton = button(column, "Try again", false, 16);
        retryButton.setVisibility(View.GONE);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setVisibility(View.GONE);
        column.addView(progress, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(24)));
        status = text(column, "", 14, "#FFF4E0", 8);
        openButton = button(column, "Open Steadfast", true, 12);
        openButton.setVisibility(View.GONE);

        text(column, "Steadfast's optional App guard, usage timer and bedtime features use Android's Accessibility permission. It stays off unless you switch it on yourself. The permission is used to notice which app is in front, not to read what is on screen.", 12, "#8E8EA0", 28);
        text(column, "Free software, GPL-3.0: github.com/spignelon/steadfast-installer", 12, "#8E8EA0", 12);

        stableButton.setOnClickListener(v -> start(stable));
        nightlyButton.setOnClickListener(v -> start(nightly));
        retryButton.setOnClickListener(v -> load());
        openButton.setOnClickListener(v -> {
            Intent open = getPackageManager().getLaunchIntentForPackage(Releases.PACKAGE);
            if (open != null) startActivity(open);
        });

        ScrollView scroll = new ScrollView(this);
        scroll.addView(column);
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            } else {
                v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(), insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            }
            return insets;
        });
        setContentView(scroll);
        refreshButtons();
    }

    private void refreshButtons() {
        stableButton.setText(stable == null ? "Install stable" : "Install stable " + stable.version());
        nightlyButton.setText(nightly == null ? "No newer nightly right now" : "Install nightly " + nightly.version());
        stableButton.setEnabled(!busy && stable != null);
        nightlyButton.setEnabled(!busy && nightly != null);
        stableButton.setAlpha(stableButton.isEnabled() ? 1f : 0.45f);
        nightlyButton.setAlpha(nightlyButton.isEnabled() ? 1f : 0.45f);
    }

    private PackageInfo installed() {
        try {
            return getPackageManager().getPackageInfo(Releases.PACKAGE, 0);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    private void showInstalled() {
        PackageInfo p = installed();
        installedText.setText(p == null ? "Steadfast is not installed yet." : "Installed: Steadfast " + p.versionName);
        openButton.setVisibility(p == null || busy ? View.GONE : View.VISIBLE);
    }

    private void done(String message) {
        busy = false;
        progress.setVisibility(View.GONE);
        status.setText(message);
        refreshButtons();
        showInstalled();
    }

    private void say(String message) { runOnUiThread(() -> status.setText(message)); }

    // ---- releases ----

    private void load() {
        busy = true;
        retryButton.setVisibility(View.GONE);
        status.setText("Looking for the latest versions…");
        refreshButtons();
        io.execute(() -> {
            try {
                ByteArrayOutputStream body = new ByteArrayOutputStream();
                fetch(Releases.API, body, false);
                List<Releases.Release> all = parse(body.toString("UTF-8"));
                runOnUiThread(() -> {
                    stable = Releases.stable(all);
                    nightly = Releases.nightly(all);
                    done("");
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    done("Couldn't reach GitHub. Check your internet connection and try again.\n(" + e.getMessage() + ")");
                    retryButton.setVisibility(View.VISIBLE);
                });
            }
        });
    }

    private static List<Releases.Release> parse(String json) throws Exception {
        JSONArray array = new JSONArray(json);
        List<Releases.Release> out = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject r = array.getJSONObject(i);
            JSONArray assets = r.getJSONArray("assets");
            String apk = null;
            for (int j = 0; j < assets.length(); j++) {
                JSONObject a = assets.getJSONObject(j);
                if (a.getString("name").endsWith(".apk")) apk = a.getString("browser_download_url");
            }
            out.add(new Releases.Release(r.getString("tag_name"), r.optString("published_at"), apk,
                    r.getBoolean("prerelease"), r.getBoolean("draft")));
        }
        return out;
    }

    private void fetch(String address, OutputStream to, boolean showProgress) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setConnectTimeout(20_000);
        c.setReadTimeout(30_000);
        c.setRequestProperty("User-Agent", "SteadfastInstaller");
        try {
            int code = c.getResponseCode();
            if (code == 403 || code == 429) throw new IOException("GitHub is limiting requests, try again in an hour");
            if (code != 200) throw new IOException("HTTP " + code);
            if (!"https".equals(c.getURL().getProtocol())) throw new IOException("Not a secure connection");
            long total = c.getContentLengthLong(), read = 0;
            try (InputStream in = c.getInputStream()) {
                byte[] buffer = new byte[64 * 1024];
                int n, shown = -1;
                while ((n = in.read(buffer)) > 0) {
                    to.write(buffer, 0, n);
                    read += n;
                    if (read > 200L * 1024 * 1024) throw new IOException("File is far too large");
                    int percent = total > 0 ? (int) (read * 100 / total) : 0;
                    if (showProgress && percent != shown) {
                        shown = percent;
                        runOnUiThread(() -> progress.setProgress(percent));
                    }
                }
            }
        } finally {
            c.disconnect();
        }
    }

    // ---- download, check, install ----

    private void start(Releases.Release r) {
        if (r == null || busy) return;
        if (!getPackageManager().canRequestPackageInstalls()) {
            waitingForPermission = r;
            status.setText("Allow Steadfast Installer to install apps on the next screen, then come back here.");
            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
            return;
        }
        download(r);
    }

    private void download(Releases.Release r) {
        busy = true;
        refreshButtons();
        openButton.setVisibility(View.GONE);
        progress.setProgress(0);
        progress.setVisibility(View.VISIBLE);
        status.setText("Downloading " + r.version() + "…");
        io.execute(() -> {
            File apk = new File(getCacheDir(), "steadfast.apk");
            try {
                try (OutputStream out = new FileOutputStream(apk)) {
                    fetch(r.apkUrl, out, true);
                }
                say("Checking the signature…");
                PackageInfo info = verify(apk);
                PackageInfo now = installed();
                if (now != null && code(now) > code(info)) {
                    runOnUiThread(() -> done("You already have a newer version (" + now.versionName + "). Android doesn't allow going back without uninstalling first."));
                    return;
                }
                say("Waiting for you to confirm…");
                install(apk);
            } catch (Exception e) {
                runOnUiThread(() -> done("Couldn't install: " + e.getMessage()));
            } finally {
                apk.delete();
            }
        });
    }

    private static long code(PackageInfo p) { return Build.VERSION.SDK_INT >= 28 ? p.getLongVersionCode() : p.versionCode; }

    /** Refuses anything that is not Steadfast Launcher signed with its own key. */
    @SuppressWarnings("deprecation")
    private PackageInfo verify(File apk) throws Exception {
        PackageManager pm = getPackageManager();
        String path = apk.getAbsolutePath();
        Signature[] signers = null;
        PackageInfo info = null;
        if (Build.VERSION.SDK_INT >= 28) {
            info = pm.getPackageArchiveInfo(path, PackageManager.GET_SIGNING_CERTIFICATES);
            if (info != null && info.signingInfo != null) signers = info.signingInfo.getApkContentsSigners();
        }
        if (signers == null) {
            info = pm.getPackageArchiveInfo(path, PackageManager.GET_SIGNATURES);
            if (info != null) signers = info.signatures;
        }
        if (info == null) throw new SecurityException("the download is damaged, or your Android version is too old for it");
        if (!Releases.PACKAGE.equals(info.packageName)) throw new SecurityException("the file is not Steadfast Launcher");
        if (signers == null || signers.length != 1
                || !Releases.CERT_SHA256.equals(Releases.hex(MessageDigest.getInstance("SHA-256").digest(signers[0].toByteArray())))) {
            throw new SecurityException("the file is not signed by Steadfast, so it was not installed");
        }
        return info;
    }

    private void install(File apk) throws IOException {
        PackageInstaller installer = getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(Releases.PACKAGE);
        int id = installer.createSession(params);
        boolean committed = false;
        try (PackageInstaller.Session session = installer.openSession(id)) {
            try (InputStream in = new FileInputStream(apk); OutputStream out = session.openWrite("base.apk", 0, apk.length())) {
                byte[] buffer = new byte[64 * 1024];
                int n;
                while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
                session.fsync(out);
            }
            // Explicit, to a receiver no other app can reach.
            Intent result = new Intent(this, StatusReceiver.class);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            session.commit(PendingIntent.getBroadcast(this, id, result, flags).getIntentSender());
            committed = true;
        } finally {
            if (!committed) installer.abandonSession(id);
        }
    }

    @SuppressWarnings("deprecation")
    void onInstallStatus(Intent intent) {
        int result = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (result == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            // Android's own "Install this app?" screen.
            Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) startActivity(confirm);
            // The person may still cancel; the buttons come back so nothing is stuck.
            busy = false;
            progress.setVisibility(View.GONE);
            refreshButtons();
        } else if (result == PackageInstaller.STATUS_SUCCESS) {
            done("Installed. Open Steadfast to set it up.");
        } else if (result == PackageInstaller.STATUS_FAILURE_ABORTED) {
            done("Cancelled. Nothing was installed.");
        } else {
            done("Android didn't install it: " + intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
        }
    }
}
