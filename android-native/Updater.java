package com.luachsport.tirs;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Updating the app: from GitHub when the phone has internet, and from phone to phone over Bluetooth (UpdateFiles,
 * carried by every Sync). Either way the file is checked before it is offered: our package, our signature, newer.
 */
final class Updater {
    static final String LATEST = "https://api.github.com/repos/luach-sport/tirs/releases/latest";
    private static final long AUTO_EVERY = 3L * 3600 * 1000;

    final UpdateFiles files;
    private final Mesh m;
    private final Context ctx;
    private final SharedPreferences prefs;
    volatile String online = "";   // "", "checking", "downloading", "none" (already newest), "error"
    volatile int progress = 0;      // 0..100 while downloading
    private volatile boolean busy = false;

    Updater(Mesh m) {
        this.m = m;
        this.ctx = m.ctx;
        this.prefs = ctx.getSharedPreferences("tirs", Context.MODE_PRIVATE);
        files = new UpdateFiles(new File(ctx.getFilesDir(), "update"), installedVersion(ctx), new File(ctx.getApplicationInfo().sourceDir),
            this::sameApp, this::becameReady);
        files.setProgress(new UpdateFiles.Progress() {
            private int last = -1;
            @Override public void receiving(int v, long have, long size) {
                int pct = (int) (100 * have / Math.max(1, size));
                if (pct == last) return;
                last = pct;
                Alerts.updateProgress(ctx, v, pct);
                m.changed();
            }
            @Override public void sending(String toUser, int v, long upTo, long size) { m.changed(); }
        });
    }

    private void becameReady() {
        Alerts.updateReady(ctx, files.readyVersion());
        m.changed();
    }

    @SuppressWarnings("deprecation")
    static int installedVersion(Context c) {
        try {
            PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28 ? (int) p.getLongVersionCode() : p.versionCode;
        } catch (Exception e) { return 0; }
    }

    @SuppressWarnings("deprecation")
    private Signature[] signatures(PackageInfo p) {
        if (p == null) return null;
        if (Build.VERSION.SDK_INT >= 28 && p.signingInfo != null) return p.signingInfo.getApkContentsSigners();
        return p.signatures;
    }

    /** The file is טיר'ס, exactly version v, signed with the same key as the app that runs now. */
    @SuppressWarnings("deprecation")
    private boolean sameApp(File apk, int v) {
        try {
            PackageManager pm = ctx.getPackageManager();
            int flags = Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
            PackageInfo a = pm.getPackageArchiveInfo(apk.getPath(), flags);
            if (a == null || !ctx.getPackageName().equals(a.packageName)) return false;
            int av = Build.VERSION.SDK_INT >= 28 ? (int) a.getLongVersionCode() : a.versionCode;
            if (av != v) return false;
            Signature[] mine = signatures(pm.getPackageInfo(ctx.getPackageName(), flags));
            Signature[] theirs = signatures(a);
            if (mine == null || theirs == null) return true; // can't read here: Android checks again when installing
            return Arrays.equals(mine, theirs);
        } catch (Exception e) { return false; }
    }

    JSONObject state() {
        JSONObject s = new JSONObject();
        try {
            s.put("installed", files.installedVersion()).put("ready", files.readyVersion()).put("online", online).put("progress", progress);
            JSONObject g = files.getting();
            if (g != null) s.put("getting", new JSONObject().put("v", g.optInt("v")).put("pct", (int) (100 * g.optLong("o") / Math.max(1, g.optLong("s"))))
                .put("have", g.optLong("o")).put("size", g.optLong("s")));
            JSONObject sent = files.lastSent();
            if (sent != null) s.put("sent", new JSONObject().put("u", sent.optString("u")).put("v", sent.optInt("v"))
                .put("pct", (int) (100 * sent.optLong("o") / Math.max(1, sent.optLong("s")))).put("t", sent.optLong("t")));
            s.put("size", files.bestSize());
        } catch (Exception ignored) { }
        return s;
    }

    /** Looks for a newer version on GitHub. manual = the user pressed the button (else at most every few hours, quietly). */
    void checkOnline(boolean manual) {
        if (busy) return;
        long last = prefs.getLong("updCheck", 0);
        if (!manual && System.currentTimeMillis() - last < AUTO_EVERY) return;
        busy = true;
        online = "checking";
        m.changed();
        new Thread(() -> {
            try {
                JSONObject rel = new JSONObject(get(LATEST));
                prefs.edit().putLong("updCheck", System.currentTimeMillis()).apply();
                Matcher mt = Pattern.compile("build(\\d+)").matcher(rel.optString("tag_name"));
                int v = mt.find() ? Integer.parseInt(mt.group(1)) : 0;
                String url = null;
                JSONArray assets = rel.optJSONArray("assets");
                for (int i = 0; assets != null && i < assets.length(); i++) {
                    JSONObject a = assets.getJSONObject(i);
                    if (a.optString("name").endsWith(".apk")) url = a.optString("browser_download_url");
                }
                if (v <= files.bestVersion() || url == null) { online = "none"; return; }
                online = "downloading";
                File f = files.downloadTarget();
                download(url, f);
                online = files.adopt(f, v) ? "" : "error";
            } catch (Exception e) {
                online = manual ? "error" : "";
            } finally {
                busy = false;
                progress = 0;
                m.changed();
            }
        }, "tirs-update").start();
    }

    private static String get(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(15000);
        c.setRequestProperty("Accept", "application/vnd.github+json");
        c.setRequestProperty("User-Agent", "tirs-app");
        try (InputStream in = c.getInputStream()) {
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) > 0) b.write(buf, 0, r);
            return b.toString("UTF-8");
        } finally { c.disconnect(); }
    }

    private void download(String url, File to) throws Exception {
        HttpURLConnection c = null;
        for (int hops = 0; hops < 5; hops++) { // GitHub sends the file from another address
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(10000);
            c.setReadTimeout(30000);
            c.setRequestProperty("User-Agent", "tirs-app");
            int code = c.getResponseCode();
            if (code / 100 == 3) { url = c.getHeaderField("Location"); c.disconnect(); continue; }
            if (code != 200) throw new IllegalStateException("http " + code);
            break;
        }
        long total = c.getContentLength();
        try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(to)) {
            byte[] buf = new byte[32 * 1024];
            long done = 0;
            int r;
            while ((r = in.read(buf)) > 0) {
                out.write(buf, 0, r);
                done += r;
                if (total > 0) {
                    int p = (int) (100 * done / total);
                    if (p != progress) { progress = p; if (p % 5 == 0) m.changed(); }
                }
                if (done > UpdateFiles.MAX_SIZE) throw new IllegalStateException("too big");
            }
        } finally { c.disconnect(); }
    }

    /** Opens Android's installer for the version that is ready (Android asks once to allow installing from טיר'ס). */
    boolean install(Activity a) {
        if (files.readyVersion() <= files.installedVersion()) return false;
        try {
            File dir = new File(a.getCacheDir(), "share");
            dir.mkdirs();
            File copy = new File(dir, "tirs-update.apk");
            try (InputStream in = new FileInputStream(files.readyFile()); OutputStream out = new FileOutputStream(copy)) {
                byte[] b = new byte[64 * 1024];
                int r;
                while ((r = in.read(b)) > 0) out.write(b, 0, r);
            }
            Uri u = FileProvider.getUriForFile(a, a.getPackageName() + ".fileprovider", copy);
            Intent i = new Intent(Intent.ACTION_VIEW).setDataAndType(u, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(i);
            return true;
        } catch (Exception e) { android.util.Log.w("Tirs", "install", e); return false; }
    }
}
