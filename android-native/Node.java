package com.luachsport.tirs;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * This phone's user in the network: writes new envelopes (posts, private messages, admin actions) and turns the
 * store into what the screens show. Plain Java, no Android (tested on a PC).
 */
final class Node {
    static final int MAX_TEXT = 2000, MAX_IMAGE_B64 = 110_000;

    final Keys keys;
    final Net net;
    final Store store;
    private final Map<String, JSONObject> seen = new HashMap<>();
    private final Set<String> undecodable = new HashSet<>();

    Node(Keys keys, Net net, Store store) {
        this.keys = keys;
        this.net = net;
        this.store = store;
    }

    String id() { return keys.id; }

    boolean amAdmin() { return keys.id.equals(store.adminId()) || (store.adminId() == null && net.isAdminKey(keys.pubDer)); }

    // ---------- writing ----------
    private synchronized Env write(String type, String to, byte[] bodyKey, JSONObject content) {
        if (store.isBanned(keys.id)) throw new IllegalStateException("blocked");
        Env e = Env.make(keys, net, store.max(keys.id) + 1, System.currentTimeMillis(), type, to, bodyKey, content);
        if (store.add(e, false) != Store.OK) throw new IllegalStateException("not added");
        return e;
    }

    Env open(String netName) throws Exception {
        if (!net.isAdminKey(keys.pubDer)) throw new IllegalStateException("not admin");
        return write("gen", "", net.key, new JSONObject().put("n", clip(netName, 60)));
    }

    Env profile(String name, String shiur) throws Exception {
        return write("prof", "", net.key, new JSONObject().put("n", clip(name, 40)).put("c", clip(shiur, 40)));
    }

    Env post(String text, String imgB64) throws Exception {
        return write("post", "", net.key, content(text, imgB64));
    }

    Env dm(String to, String text, String imgB64) throws Exception {
        byte[] pub = store.pubOf(to);
        if (pub == null) throw new IllegalStateException("unknown person");
        return write("dm", to, keys.dmKey(pub, net.key), content(text, imgB64));
    }

    Env delete(String key) throws Exception {
        Env target = byKey(key);
        if (target == null) throw new IllegalStateException("no such post");
        if (!target.a.equals(keys.id) && !amAdmin()) throw new IllegalStateException("not allowed");
        return write("del", "", net.key, new JSONObject().put("r", key));
    }

    Env ban(String user, boolean on) throws Exception {
        if (!amAdmin()) throw new IllegalStateException("not admin");
        return write(on ? "ban" : "unban", "", net.key, new JSONObject().put("u", user));
    }

    /** One "rc" that says which private messages reached me, so the sender sees ✓✓. Null when nothing is new. */
    synchronized Env receipts() throws Exception {
        Set<String> acked = new HashSet<>();
        List<String> todo = new ArrayList<>();
        for (Env e : store.all()) {
            if ("rc".equals(e.y) && e.a.equals(keys.id)) {
                JSONObject c = decode(e);
                JSONArray r = c == null ? null : c.optJSONArray("r");
                for (int i = 0; r != null && i < r.length(); i++) acked.add(r.optString(i));
            }
        }
        for (Env e : store.all()) if ("dm".equals(e.y) && keys.id.equals(e.o) && !acked.contains(e.key())) todo.add(e.key());
        if (todo.isEmpty()) return null;
        JSONArray r = new JSONArray();
        for (int i = Math.max(0, todo.size() - 200); i < todo.size(); i++) r.put(todo.get(i));
        return write("rc", "", net.key, new JSONObject().put("r", r));
    }

    private static JSONObject content(String text, String img) throws Exception {
        String x = clip(text, MAX_TEXT);
        if (img != null && img.length() > MAX_IMAGE_B64) throw new IllegalStateException("image too big");
        if (x.isEmpty() && (img == null || img.isEmpty())) throw new IllegalStateException("empty");
        JSONObject c = new JSONObject().put("x", x);
        if (img != null && !img.isEmpty()) c.put("i", img);
        return c;
    }

    private static String clip(String s, int n) {
        s = s == null ? "" : s.trim();
        return s.length() > n ? s.substring(0, n) : s;
    }

    // ---------- reading ----------
    Env byKey(String key) {
        int c = key == null ? -1 : key.lastIndexOf(':');
        if (c < 0) return null;
        try { return store.get(key.substring(0, c), Integer.parseInt(key.substring(c + 1))); } catch (Exception e) { return null; }
    }

    /** The content (null for other people's private messages), remembered after the first time. */
    synchronized JSONObject decode(Env e) {
        String k = e.key();
        JSONObject c = seen.get(k);
        if (c != null || undecodable.contains(k)) return c;
        byte[] key;
        if ("dm".equals(e.y)) {
            String other = e.a.equals(keys.id) ? e.o : keys.id.equals(e.o) ? e.a : null;
            byte[] pub = other == null ? null : store.pubOf(other);
            key = pub == null ? null : keys.dmKey(pub, net.key);
        } else key = net.key;
        c = e.content(key);
        if (c == null) { undecodable.add(k); return null; }
        if (c.has("i")) c = copyWithout(c, "i", true);
        seen.put(k, c);
        return c;
    }

    private static JSONObject copyWithout(JSONObject c, String field, boolean flag) {
        JSONObject o = new JSONObject();
        try {
            for (java.util.Iterator<String> it = c.keys(); it.hasNext(); ) { String n = it.next(); if (!n.equals(field)) o.put(n, c.get(n)); }
            if (flag) o.put("img", true);
        } catch (Exception ignored) { }
        return o;
    }

    /** The picture of a post or private message (Base64 JPEG), read only when the screen shows it. */
    String image(String key) {
        Env e = byKey(key);
        if (e == null) return null;
        if ("dm".equals(e.y) && !keys.id.equals(e.a) && !keys.id.equals(e.o)) return null;
        byte[] k = net.key;
        if ("dm".equals(e.y)) {
            String other = e.a.equals(keys.id) ? e.o : e.a;
            byte[] pub = store.pubOf(other);
            k = pub == null ? null : keys.dmKey(pub, net.key);
        }
        JSONObject c = e.content(k);
        return c == null ? null : c.optString("i", null);
    }

    /** Everything the screens need except pictures and private conversations. */
    synchronized JSONObject view(int maxPosts) throws Exception {
        String admin = store.adminId();
        Map<String, JSONObject> people = new HashMap<>();
        Set<String> deleted = new HashSet<>(), acked = new HashSet<>();
        String netName = "";
        List<Env> posts = new ArrayList<>();
        Map<String, Env> lastDm = new HashMap<>();
        Map<String, Integer> dmCount = new HashMap<>();
        for (Env e : store.all()) {
            JSONObject p = people.get(e.a);
            if (p == null) { p = new JSONObject().put("id", e.a).put("n", "").put("c", "").put("t", 0L).put("posts", 0); people.put(e.a, p); }
            if (e.t > p.optLong("t")) p.put("t", e.t);
            JSONObject c = decode(e);
            if (c == null) continue;
            switch (e.y) {
                case "gen": if (e.a.equals(admin)) netName = c.optString("n"); break;
                case "prof": p.put("n", c.optString("n")).put("c", c.optString("c")); break;
                case "post": posts.add(e); p.put("posts", p.optInt("posts") + 1); break;
                case "del": {
                    Env target = byKey(c.optString("r"));
                    if (target != null && (target.a.equals(e.a) || e.a.equals(admin))) deleted.add(target.key());
                    break;
                }
                case "rc": {
                    JSONArray r = c.optJSONArray("r");
                    for (int i = 0; r != null && i < r.length(); i++) acked.add(r.optString(i));
                    break;
                }
                case "dm": {
                    String other = e.a.equals(keys.id) ? e.o : e.a;
                    lastDm.put(other, e);
                    Integer n = dmCount.get(other);
                    dmCount.put(other, n == null ? 1 : n + 1);
                    break;
                }
                default: break;
            }
        }
        boolean iAmAdmin = amAdmin();
        JSONArray pl = new JSONArray();
        for (JSONObject p : people.values()) {
            String id = p.getString("id");
            if (p.optString("n").isEmpty() && !id.equals(keys.id)) continue;
            p.put("ban", store.isBanned(id)).put("adm", id.equals(admin)).put("me", id.equals(keys.id));
            pl.put(p);
        }
        JSONArray ps = new JSONArray();
        for (int i = posts.size() - 1; i >= 0 && ps.length() < maxPosts; i--) {
            Env e = posts.get(i);
            boolean del = deleted.contains(e.key());
            if (store.isBanned(e.a) && !iAmAdmin) continue;
            if (del && !iAmAdmin) continue;
            JSONObject c = decode(e);
            ps.put(new JSONObject().put("k", e.key()).put("a", e.a).put("t", e.t).put("x", c.optString("x"))
                .put("img", c.optBoolean("img")).put("del", del).put("ban", store.isBanned(e.a)));
        }
        JSONArray chats = new JSONArray();
        for (Map.Entry<String, Env> d : lastDm.entrySet()) {
            Env e = d.getValue();
            if (store.isBanned(d.getKey()) && !iAmAdmin) continue;
            JSONObject c = decode(e);
            chats.put(new JSONObject().put("with", d.getKey()).put("t", e.t).put("x", c.optString("x")).put("img", c.optBoolean("img"))
                .put("mine", e.a.equals(keys.id)).put("got", acked.contains(e.key())).put("n", dmCount.get(d.getKey())));
        }
        return new JSONObject().put("me", keys.id).put("admin", admin == null ? (iAmAdmin ? keys.id : "") : admin)
            .put("amAdmin", iAmAdmin).put("banned", store.isBanned(keys.id)).put("netName", netName)
            .put("people", pl).put("posts", ps).put("chats", chats).put("count", store.count());
    }

    /** The private conversation with one person, oldest first. */
    synchronized JSONArray chat(String with) throws Exception {
        Set<String> acked = new HashSet<>();
        List<Env> msgs = new ArrayList<>();
        for (Env e : store.all()) {
            if ("rc".equals(e.y) && e.a.equals(with)) {
                JSONObject c = decode(e);
                JSONArray r = c == null ? null : c.optJSONArray("r");
                for (int i = 0; r != null && i < r.length(); i++) acked.add(r.optString(i));
            } else if ("dm".equals(e.y) && ((e.a.equals(keys.id) && with.equals(e.o)) || (e.a.equals(with) && keys.id.equals(e.o)))) msgs.add(e);
        }
        JSONArray out = new JSONArray();
        for (Env e : msgs) {
            JSONObject c = decode(e);
            if (c == null) continue;
            out.put(new JSONObject().put("k", e.key()).put("t", e.t).put("x", c.optString("x")).put("img", c.optBoolean("img"))
                .put("mine", e.a.equals(keys.id)).put("got", acked.contains(e.key())));
        }
        return out;
    }
}
