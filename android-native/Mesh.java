package com.luachsport.tirs;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.HandlerThread;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The app's heart on Android: this phone's identity and network (files in the app's private folder), the store,
 * Bluetooth (Ble) and the alerts. One instance for the screen and the background service.
 */
final class Mesh {
    interface Listener { void changed(JSONObject state); }

    private static Mesh one;
    final Context ctx;
    final Handler h;
    private final File dir;
    private final SharedPreferences prefs;
    private Keys keys;
    Node node;
    Updater updater;
    private Ble ble;
    private Listener listener;
    private FileOutputStream log;
    private boolean pendingEmit = false;

    // what the screens show about the Bluetooth side
    final Map<String, Long> near = new HashMap<>();
    long lastSync = 0, lastNew = 0;
    String lastPeer = "", status = "off", refused = "";
    volatile String lastError = "";
    /** node → what the "network" screen shows about each nearby phone. */
    private final Map<String, JSONObject> peers = new HashMap<>();
    boolean canAdvertise = true;
    int syncs = 0;

    static synchronized Mesh get(Context c) {
        if (one == null) one = new Mesh(c.getApplicationContext());
        return one;
    }

    private Mesh(Context c) {
        ctx = c;
        HandlerThread t = new HandlerThread("tirs-mesh");
        t.start();
        h = new Handler(t.getLooper());
        dir = new File(c.getFilesDir(), "tirs");
        dir.mkdirs();
        prefs = c.getSharedPreferences("tirs", Context.MODE_PRIVATE);
        updater = new Updater(this);
        load();
    }

    void setListener(Listener l) { listener = l; }

    boolean joined() { return node != null; }

    boolean wantsRunning() { return prefs.getBoolean("run", true); }

    // ---------- files ----------
    private void load() {
        try {
            JSONObject id = readJson("identity.json");
            if (id != null) keys = Keys.load(id.getString("priv"), id.getString("pub"));
            JSONObject n = readJson("net.json");
            if (keys != null && n != null) {
                Net net = Net.of(n.getString("code"));
                Store st = new Store(net);
                File f = new File(dir, "log.jsonl");
                if (f.exists()) {
                    try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = r.readLine()) != null) {
                            if (line.isEmpty()) continue;
                            try { st.add(Env.from(new JSONObject(line)), true); } catch (Exception ignored) { }
                        }
                    }
                }
                attach(new Node(keys, net, st));
            }
        } catch (Exception e) { android.util.Log.w("Tirs", "load", e); }
    }

    private void attach(Node n) {
        node = n;
        try {
            JSONObject r = new JSONObject(prefs.getString("readAt", "{}"));
            for (Iterator<String> it = r.keys(); it.hasNext(); ) { String k = it.next(); n.readAt.put(k, r.getLong(k)); }
        } catch (Exception ignored) { }
        n.store.setSink(e -> {
            try {
                if (log == null) log = new FileOutputStream(new File(dir, "log.jsonl"), true);
                log.write((e.json().toString() + "\n").getBytes(StandardCharsets.UTF_8));
                log.flush();
            } catch (Exception ex) { android.util.Log.w("Tirs", "log", ex); }
        });
    }

    private JSONObject readJson(String name) {
        File f = new File(dir, name);
        if (!f.exists()) return null;
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] b = new byte[(int) f.length()];
            int off = 0;
            while (off < b.length) { int r = in.read(b, off, b.length - off); if (r < 0) break; off += r; }
            return new JSONObject(new String(b, 0, off, StandardCharsets.UTF_8));
        } catch (Exception e) { return null; }
    }

    private void writeJson(String name, JSONObject j) throws Exception {
        File tmp = new File(dir, name + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) { out.write(j.toString().getBytes(StandardCharsets.UTF_8)); }
        if (!tmp.renameTo(new File(dir, name))) throw new IllegalStateException("save failed");
    }

    private Keys identity() throws Exception {
        if (keys == null) {
            keys = Keys.create();
            writeJson("identity.json", new JSONObject().put("priv", keys.privB64()).put("pub", keys.pubB64()));
        }
        return keys;
    }

    // ---------- joining ----------
    synchronized void create(String netName, String name, String shiur) throws Exception {
        if (node != null) throw new IllegalStateException("already in a network");
        Keys k = identity();
        String code = Net.newCode(k.pubDer);
        Net net = Net.of(code);
        writeJson("net.json", new JSONObject().put("code", code));
        attach(new Node(k, net, new Store(net)));
        node.open(netName);
        node.profile(name, shiur);
        changed();
    }

    synchronized void join(String rawCode, String name, String shiur) throws Exception {
        if (node != null) throw new IllegalStateException("already in a network");
        Net net = Net.of(rawCode);
        if (net == null) throw new IllegalArgumentException("code");
        Keys k = identity();
        writeJson("net.json", new JSONObject().put("code", net.code));
        attach(new Node(k, net, new Store(net)));
        node.profile(name, shiur);
        changed();
    }

    /** Leaves the network and forgets everything on this phone (a new identity next time). */
    synchronized void leave() {
        stopBle();
        try { if (log != null) log.close(); } catch (Exception ignored) { }
        log = null;
        node = null;
        keys = null;
        prefs.edit().remove("readAt").apply();
        File[] fs = dir.listFiles();
        if (fs != null) for (File f : fs) f.delete();
        near.clear();
        lastSync = 0;
        refused = "";
        changed();
    }

    /** The user saw a chat up to this time (kept for the unread counts, and "read" receipts for private chats). */
    void read(String chat, long upTo) throws Exception {
        if (node == null) return;
        node.read(chat, upTo);
        Alerts.clearChat(ctx, chat);
        JSONObject r = new JSONObject();
        for (Map.Entry<String, Long> e : node.readAt.entrySet()) r.put(e.getKey(), e.getValue());
        prefs.edit().putString("readAt", r.toString()).apply();
        changed();
    }

    void setRunning(boolean on) { prefs.edit().putBoolean("run", on).apply(); }

    // ---------- Bluetooth ----------
    void startBle() {
        h.post(() -> {
            if (node == null) return;
            if (ble == null) ble = new Ble(this);
            ble.start();
        });
    }

    void stopBle() {
        h.post(() -> { if (ble != null) ble.stop(); status = "off"; changed(); });
    }

    /** New envelopes from another phone: confirm private messages that reached me, and alert. */
    void arrived(List<Env> fresh, String fromUser) {
        lastNew = System.currentTimeMillis();
        boolean dmToMe = false;
        for (Env e : fresh) if ("dm".equals(e.y) && node != null && node.id().equals(e.o)) dmToMe = true;
        if (dmToMe) { try { node.receipts(); } catch (Exception ignored) { } }
        Alerts.arrived(ctx, this, fresh);
        changed();
    }

    void synced(String peerNode, String peerUser, boolean ok, String why) {
        if (ok) { lastSync = System.currentTimeMillis(); syncs++; lastPeer = peerUser; refused = ""; }
        else if (why != null && why.startsWith("refused")) refused = why;
        if (peerNode != null && !peerNode.isEmpty()) {
            JSONObject p = peer(peerNode);
            try {
                if (peerUser != null && !peerUser.isEmpty()) p.put("u", peerUser);
                if (ok) p.put("ok", System.currentTimeMillis()).put("err", ""); else p.put("err", why == null ? "" : why);
            } catch (Exception ignored) { }
        }
        if (!ok && why != null) lastError = why;
        changed();
    }

    private JSONObject peer(String node) {
        synchronized (peers) {
            JSONObject p = peers.get(node);
            if (p == null) {
                p = new JSONObject();
                try { p.put("node", node).put("u", "").put("seen", 0L).put("ok", 0L).put("err", "").put("rssi", 0); } catch (Exception ignored) { }
                peers.put(node, p);
            }
            return p;
        }
    }

    void peerSeen(String node, int rssi) {
        try { peer(node).put("seen", System.currentTimeMillis()).put("rssi", rssi); } catch (Exception ignored) { }
    }

    void peerFailed(String node, String why) {
        try { peer(node).put("err", why == null ? "" : why); } catch (Exception ignored) { }
        lastError = why == null ? "" : why;
    }

    JSONArray peersList() {
        JSONArray a = new JSONArray();
        long cut = System.currentTimeMillis() - 30 * 60_000L;
        synchronized (peers) { for (JSONObject p : peers.values()) if (p.optLong("seen") > cut || p.optLong("ok") > cut) a.put(p); }
        return a;
    }

    int nearCount() {
        long cut = System.currentTimeMillis() - 120_000;
        int n = 0;
        synchronized (near) {
            for (Iterator<Map.Entry<String, Long>> it = near.entrySet().iterator(); it.hasNext(); ) {
                if (it.next().getValue() < cut) it.remove(); else n++;
            }
        }
        return n;
    }

    // ---------- to the screens ----------
    JSONObject state() {
        JSONObject s = new JSONObject();
        try {
            s.put("joined", node != null).put("run", wantsRunning()).put("status", status).put("near", nearCount())
                .put("lastSync", lastSync).put("lastNew", lastNew).put("syncs", syncs).put("canAdvertise", canAdvertise)
                .put("refused", refused).put("update", updater.state()).put("peers", peersList()).put("lastError", lastError);
            if (node != null) {
                s.put("me", node.id()).put("amAdmin", node.amAdmin()).put("count", node.store.count())
                    .put("banned", node.store.isBanned(node.id()));
                if (node.amAdmin()) s.put("code", Net.pretty(node.net.code));
            }
        } catch (Exception ignored) { }
        return s;
    }

    /** Tells the screen something changed (at most ~3 times a second). */
    void changed() {
        if (pendingEmit) return;
        pendingEmit = true;
        h.postDelayed(() -> {
            pendingEmit = false;
            Listener l = listener;
            if (l != null) l.changed(state());
            MeshService.refresh(ctx);
            if (ble != null) ble.digestMaybeChanged();
        }, 300);
    }

    JSONArray names() {
        try { return node == null ? new JSONArray() : node.view().getJSONArray("people"); } catch (Exception e) { return new JSONArray(); }
    }
}
