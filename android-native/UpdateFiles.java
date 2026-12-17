package com.luachsport.tirs;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.RandomAccessFile;
import java.security.MessageDigest;
import org.json.JSONObject;

/**
 * New versions of the app passing from phone to phone. A phone can give the newest APK it has: the one it runs, or
 * one it already received and checked. A phone that gets one keeps the pieces (so a broken meeting continues next
 * time), checks the whole file (hash, same app, same signature, newer) and only then offers it for installing and
 * passes it on. Android itself also refuses an update not signed with our key. Plain Java (tested on a PC).
 */
final class UpdateFiles implements Sync.Updates {
    /** The Android check of a finished file: our package name, our signature, and exactly this version. */
    interface Checker { boolean ok(File apk, int version); }

    /** For the screens and the progress notification. */
    interface Progress {
        void receiving(int v, long have, long size);
        void sending(String toUser, int v, long upTo, long size);
    }

    private Progress progress;
    private JSONObject lastSent;

    void setProgress(Progress p) { progress = p; }

    /** {u, v, o, s, t}: whom this phone last sent the new version to, how far, and when. */
    synchronized JSONObject lastSent() { return lastSent; }

    @Override public synchronized void sending(String toUser, int v, long upTo, long size) {
        try { lastSent = new JSONObject().put("u", toUser == null ? "" : toUser).put("v", v).put("o", upTo).put("s", size).put("t", System.currentTimeMillis()); } catch (Exception ignored) { }
        if (progress != null) progress.sending(toUser, v, upTo, size);
    }

    static final int MAX_SIZE = 40 * 1024 * 1024;

    private final File dir, part, partInfo, ready, readyInfo;
    private final int installedVersion;
    private final File installedApk;
    private String installedHash;
    private final Checker checker;
    private final Runnable onReady;
    private JSONObject partJ, readyJ;

    UpdateFiles(File dir, int installedVersion, File installedApk, Checker checker, Runnable onReady) {
        this.dir = dir;
        dir.mkdirs();
        this.part = new File(dir, "part.apk");
        this.partInfo = new File(dir, "part.json");
        this.ready = new File(dir, "ready.apk");
        this.readyInfo = new File(dir, "ready.json");
        this.installedVersion = installedVersion;
        this.installedApk = installedApk;
        this.checker = checker;
        this.onReady = onReady;
        partJ = readJson(partInfo);
        readyJ = readJson(readyInfo);
        if (readyJ != null && (readyJ.optInt("v") <= installedVersion || !ready.exists())) { clearReady(); }
        if (partJ != null && (partJ.optInt("v") <= bestVersion() || !part.exists())) { clearPart(); }
    }

    int installedVersion() { return installedVersion; }

    /** A newer version waiting to be installed, or 0. */
    synchronized int readyVersion() { return readyJ == null ? 0 : readyJ.optInt("v"); }

    File readyFile() { return ready; }

    // ---------- what this phone can give ----------
    @Override public synchronized int bestVersion() { return Math.max(installedVersion, readyVersion()); }

    private synchronized File bestFile() { return readyVersion() > installedVersion ? ready : installedApk; }

    @Override public synchronized String bestHash() {
        if (readyVersion() > installedVersion) return readyJ.optString("h");
        if (installedHash == null && installedApk != null && installedApk.exists()) installedHash = hash(installedApk);
        return installedHash == null ? "" : installedHash;
    }

    @Override public synchronized long bestSize() { File f = bestFile(); return f == null ? 0 : f.length(); }

    @Override public synchronized byte[] read(long off, int len) {
        File f = bestFile();
        if (f == null || !f.exists() || off >= f.length()) return null;
        try (RandomAccessFile r = new RandomAccessFile(f, "r")) {
            int n = (int) Math.min(len, f.length() - off);
            byte[] b = new byte[n];
            r.seek(off);
            r.readFully(b);
            return b;
        } catch (Exception e) { return null; }
    }

    // ---------- receiving ----------
    /** {v, h, s, o}: the version this phone is in the middle of receiving, or null. */
    @Override public synchronized JSONObject getting() {
        if (partJ == null) return null;
        try { return new JSONObject(partJ.toString()).put("o", part.length()); } catch (Exception e) { return null; }
    }

    @Override public synchronized void got(int v, String h, long size, long off, byte[] data) {
        if (v <= bestVersion() || size <= 0 || size > MAX_SIZE || data == null || h == null || h.isEmpty()) return;
        try {
            boolean same = partJ != null && partJ.optInt("v") == v && h.equals(partJ.optString("h")) && partJ.optLong("s") == size;
            if (!same) {
                if (off != 0) return; // a different file: start it only from its beginning
                clearPart();
                partJ = new JSONObject().put("v", v).put("h", h).put("s", size);
                writeJson(partInfo, partJ);
            }
            if (off != part.length() || off + data.length > size) return; // not the next piece
            try (FileOutputStream out = new FileOutputStream(part, true)) { out.write(data); }
            if (progress != null) progress.receiving(v, part.length(), size);
            if (part.length() == size) finish();
        } catch (Exception e) { clearPart(); }
    }

    private void finish() throws Exception {
        int v = partJ.optInt("v");
        String h = partJ.optString("h");
        if (!h.equals(hash(part)) || (checker != null && !checker.ok(part, v))) { clearPart(); return; }
        if (ready.exists()) ready.delete();
        if (!part.renameTo(ready)) { clearPart(); return; }
        readyJ = new JSONObject().put("v", v).put("h", h).put("s", ready.length());
        writeJson(readyInfo, readyJ);
        clearPart();
        if (onReady != null) onReady.run();
    }

    /** A whole APK downloaded from the internet: check it like one from Bluetooth, then it is ready and passed on. */
    synchronized boolean adopt(File apk, int v) {
        try {
            if (v <= bestVersion() || apk.length() > MAX_SIZE) { apk.delete(); return false; }
            if (checker != null && !checker.ok(apk, v)) { apk.delete(); return false; }
            String h = hash(apk);
            if (ready.exists()) ready.delete();
            if (!apk.renameTo(ready)) return false;
            readyJ = new JSONObject().put("v", v).put("h", h).put("s", ready.length());
            writeJson(readyInfo, readyJ);
            if (partJ != null && partJ.optInt("v") <= v) clearPart();
            if (onReady != null) onReady.run();
            return true;
        } catch (Exception e) { return false; }
    }

    File downloadTarget() { return new File(dir, "download.apk"); }

    private void clearPart() { part.delete(); partInfo.delete(); partJ = null; }

    private void clearReady() { ready.delete(); readyInfo.delete(); readyJ = null; }

    // ---------- small file helpers ----------
    static String hash(File f) {
        try (FileInputStream in = new FileInputStream(f)) {
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            byte[] b = new byte[64 * 1024];
            int r;
            while ((r = in.read(b)) > 0) d.update(b, 0, r);
            return U.hex(d.digest(), 32);
        } catch (Exception e) { return null; }
    }

    private static JSONObject readJson(File f) {
        if (!f.exists()) return null;
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] b = new byte[(int) f.length()];
            int off = 0;
            while (off < b.length) { int r = in.read(b, off, b.length - off); if (r < 0) break; off += r; }
            return new JSONObject(U.str(java.util.Arrays.copyOf(b, off)));
        } catch (Exception e) { return null; }
    }

    private static void writeJson(File f, JSONObject j) throws Exception {
        try (FileOutputStream out = new FileOutputStream(f)) { out.write(U.utf(j.toString())); }
    }
}
