package com.luachsport.tirs;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * This phone's user in the network: writes new envelopes and turns the store into what the screens show.
 * Chats: "main" (the whole yeshiva – type post), a person's id (type dm), "g:" + group id (type gm).
 * Plain Java, no Android (tested on a PC).
 */
final class Node {
    static final int MAX_TEXT = 2000, MAX_IMAGE_B64 = 110_000, MAX_PHOTO_B64 = 16_000;
    static final long STATUS_LIFE = 24L * 3600 * 1000;
    static final String MAIN = "main";

    final Keys keys;
    final Net net;
    final Store store;
    /** chat → the time of the newest message the user has seen there (kept by Mesh in the phone's settings). */
    final Map<String, Long> readAt = new HashMap<>();
    private final Map<String, JSONObject> seen = new HashMap<>();
    private final Set<String> undecodable = new HashSet<>();
    private Groups groups;
    private Map<String, String> lastEdits = new HashMap<>();
    private Set<String> atMe = new HashSet<>();
    private int groupsAt = -1;

    Node(Keys keys, Net net, Store store) {
        this.keys = keys;
        this.net = net;
        this.store = store;
    }

    String id() { return keys.id; }

    boolean amAdmin() { return keys.id.equals(store.adminId()) || (store.adminId() == null && net.isAdminKey(keys.pubDer)); }

    // =====================================================================================================
    // writing
    // =====================================================================================================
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

    /** Name, shiur, "about" line and a small photo (null photo = keep the one I had, "" = remove it). */
    Env profile(String name, String shiur, String about, String photo) throws Exception {
        JSONObject c = new JSONObject().put("n", clip(name, 40)).put("c", clip(shiur, 40)).put("ab", clip(about, 140));
        if (photo == null) photo = myPhoto();
        if (photo != null && !photo.isEmpty()) {
            if (photo.length() > MAX_PHOTO_B64) throw new IllegalStateException("photo too big");
            c.put("i", photo);
        }
        return write("prof", "", net.key, c);
    }

    Env profile(String name, String shiur) throws Exception { return profile(name, shiur, "", ""); }

    private String myPhoto() {
        Env last = null;
        for (Env e : store.all()) if ("prof".equals(e.y) && e.a.equals(keys.id)) last = e;
        return last == null ? null : image(last.key());
    }

    /** A message in a chat: "main", a person's id, or "g:<group>". quote = the message it answers; mentions = tagged user ids. */
    Env send(String chat, String text, String img, String quote, List<String> mentions) throws Exception {
        JSONObject c = content(text, img, MAX_IMAGE_B64);
        if (quote != null && !quote.isEmpty()) c.put("q", quote);
        if (mentions != null && !mentions.isEmpty()) c.put("mn", new JSONArray(mentions));
        return writeInChat(chat, "post", "dm", "gm", c);
    }

    Env send(String chat, String text, String img, String quote) throws Exception { return send(chat, text, img, quote, null); }

    /** Writes into a chat with the chat's own lock: everyone, the two people, or the group's current key. */
    private Env writeInChat(String chat, String mainType, String dmType, String gmType, JSONObject c) throws Exception {
        if (MAIN.equals(chat)) return write(mainType, "", net.key, c);
        if (chat.startsWith("g:")) {
            String g = chat.substring(2);
            Group gr = groups().get(g);
            if (gr == null || !gr.members.contains(keys.id) || gr.myKey == null) throw new IllegalStateException("not in group");
            return write(gmType, "g" + g + ":" + gr.version, gr.myKey, c);
        }
        byte[] pub = store.pubOf(chat);
        if (pub == null) throw new IllegalStateException("unknown person");
        return write(dmType, chat, keys.dmKey(pub, net.key), c);
    }

    /** Changes the text of my own message (everyone in that chat sees "נערך"). */
    Env edit(String key, String text) throws Exception {
        Env target = byKey(key);
        if (target == null || !target.a.equals(keys.id)) throw new IllegalStateException("not my message");
        String chat = chatOf(target);
        if (chat == null) throw new IllegalStateException("not a chat message");
        String x = clip(text, MAX_TEXT);
        if (x.isEmpty()) throw new IllegalStateException("empty");
        return writeInChat(chat, "ed", "ed", "ed", new JSONObject().put("r", key).put("x", x));
    }

    Env post(String text, String img) throws Exception { return send(MAIN, text, img, null); }

    Env dm(String to, String text, String img) throws Exception { return send(to, text, img, null); }

    /** A status for 24 hours: text on a coloured background, or a picture with a caption. */
    Env status(String text, String img, int bg) throws Exception {
        JSONObject c = content(text, img, MAX_IMAGE_B64).put("bg", bg);
        return write("st", "", net.key, c);
    }

    /** Deletes my own message (any kind), or – the admin – anything in the main chat and any status. */
    Env delete(String key) throws Exception {
        Env target = byKey(key);
        if (target == null) throw new IllegalStateException("no such message");
        boolean mine = target.a.equals(keys.id);
        boolean adminCan = amAdmin() && ("post".equals(target.y) || "st".equals(target.y));
        if (!mine && !adminCan) throw new IllegalStateException("not allowed");
        return write("del", "", net.key, new JSONObject().put("r", key));
    }

    Env ban(String user, boolean on) throws Exception {
        if (!amAdmin()) throw new IllegalStateException("not admin");
        return write(on ? "ban" : "unban", "", net.key, new JSONObject().put("u", user));
    }

    // ---------- groups ----------
    /** A new group: I am its admin; every member gets the group's key, locked with the key we two share. */
    Env createGroup(String name, List<String> members) throws Exception {
        String g = U.hex(U.rnd(8), 8);
        Set<String> m = new java.util.LinkedHashSet<>(members);
        m.add(keys.id);
        Set<String> ad = new HashSet<>();
        ad.add(keys.id);
        return writeGroup(g, clip(name, 50), m, ad, 1, U.rnd(32));
    }

    /** Changes a group (only its admins): name, members (adding keeps the key, removing makes a new one), admins. */
    Env editGroup(String g, String name, List<String> members, List<String> admins) throws Exception {
        Group gr = groups().get(g);
        if (gr == null || !gr.admins.contains(keys.id)) throw new IllegalStateException("not group admin");
        Set<String> m = new java.util.LinkedHashSet<>(members == null ? gr.members : members);
        m.add(keys.id);
        Set<String> ad = new HashSet<>(admins == null ? gr.admins : admins);
        ad.retainAll(m);
        if (ad.isEmpty()) ad.add(keys.id);
        boolean removed = gr.someoneLeft;
        for (String old : gr.members) if (!m.contains(old)) removed = true;
        byte[] key = removed || gr.myKey == null ? U.rnd(32) : gr.myKey;
        return writeGroup(g, name == null ? gr.name : clip(name, 50), m, ad, gr.version + 1, key);
    }

    private Env writeGroup(String g, String name, Set<String> members, Set<String> admins, int version, byte[] gkey) throws Exception {
        JSONObject wrapped = new JSONObject();
        for (String id : members) {
            byte[] pub = id.equals(keys.id) ? keys.pubDer : store.pubOf(id);
            if (pub == null) continue;
            wrapped.put(id, U.b64(U.seal(keys.dmKey(pub, net.key), gkey)));
        }
        JSONObject c = new JSONObject().put("g", g).put("n", name).put("v", version)
            .put("m", new JSONArray(members)).put("ad", new JSONArray(admins)).put("k", wrapped);
        return write("grp", "", net.key, c);
    }

    /** Leaving a group (members see "left"); the admins make a new key the next time they change it. */
    Env leaveGroup(String g) throws Exception {
        Group gr = groups().get(g);
        if (gr == null || !gr.members.contains(keys.id)) throw new IllegalStateException("not in group");
        if (gr.admins.contains(keys.id) && gr.admins.size() == 1 && gr.members.size() > 1) {
            List<String> m = new ArrayList<>(gr.members);
            m.remove(keys.id);
            List<String> ad = new ArrayList<>();
            ad.add(m.get(0));
            editGroup(g, null, new ArrayList<>(gr.members), ad); // hand the group over first
        }
        return write("gl", "", net.key, new JSONObject().put("g", g));
    }

    // ---------- who watched my status ----------
    /**
     * I watched these statuses: tell each one's author (only him – locked with the key we two share), once per status.
     * Returns how many "sv" envelopes were written.
     */
    synchronized int statusViewed(List<String> statusKeys) throws Exception {
        Set<String> told = new HashSet<>();
        for (Env e : store.all()) {
            if (!"sv".equals(e.y) || !e.a.equals(keys.id)) continue;
            JSONObject c = decode(e);
            JSONArray r = c == null ? null : c.optJSONArray("r");
            for (int i = 0; r != null && i < r.length(); i++) told.add(r.optString(i));
        }
        Map<String, JSONArray> byAuthor = new HashMap<>();
        for (String k : statusKeys) {
            Env st = byKey(k);
            if (st == null || !"st".equals(st.y) || st.a.equals(keys.id) || told.contains(k)) continue;
            JSONArray a = byAuthor.get(st.a);
            if (a == null) { a = new JSONArray(); byAuthor.put(st.a, a); }
            a.put(k);
        }
        int n = 0;
        for (Map.Entry<String, JSONArray> b : byAuthor.entrySet()) {
            byte[] pub = store.pubOf(b.getKey());
            if (pub == null) continue;
            write("sv", b.getKey(), keys.dmKey(pub, net.key), new JSONObject().put("r", b.getValue()));
            n++;
        }
        return n;
    }

    // ---------- receipts ----------
    /** One "rc" that says which private messages reached me (✓✓). Null when nothing is new. */
    synchronized Env receipts() throws Exception {
        Set<String> acked = myReceipts("rc");
        List<String> todo = new ArrayList<>();
        for (Env e : store.all()) if ("dm".equals(e.y) && keys.id.equals(e.o) && !acked.contains(e.key())) todo.add(e.key());
        return todo.isEmpty() ? null : write("rc", "", net.key, new JSONObject().put("r", last(todo, 200)));
    }

    /** The user opened a chat: remember it, and tell the other person his messages were read (blue ✓✓). */
    synchronized Env read(String chat, long upTo) throws Exception {
        Long had = readAt.get(chat);
        if (had == null || upTo > had) readAt.put(chat, upTo);
        if (MAIN.equals(chat) || chat.startsWith("g:")) return null;
        Set<String> done = myReceipts("rd");
        List<String> todo = new ArrayList<>();
        for (Env e : store.all()) if ("dm".equals(e.y) && keys.id.equals(e.o) && chat.equals(e.a) && !done.contains(e.key())) todo.add(e.key());
        return todo.isEmpty() ? null : write("rd", "", net.key, new JSONObject().put("r", last(todo, 200)));
    }

    private Set<String> myReceipts(String type) {
        Set<String> s = new HashSet<>();
        for (Env e : store.all()) {
            if (!type.equals(e.y) || !e.a.equals(keys.id)) continue;
            JSONObject c = decode(e);
            JSONArray r = c == null ? null : c.optJSONArray("r");
            for (int i = 0; r != null && i < r.length(); i++) s.add(r.optString(i));
        }
        return s;
    }

    private static JSONArray last(List<String> l, int n) {
        JSONArray r = new JSONArray();
        for (int i = Math.max(0, l.size() - n); i < l.size(); i++) r.put(l.get(i));
        return r;
    }

    private static JSONObject content(String text, String img, int maxImg) throws Exception {
        String x = clip(text, MAX_TEXT);
        if (img != null && img.length() > maxImg) throw new IllegalStateException("image too big");
        if (x.isEmpty() && (img == null || img.isEmpty())) throw new IllegalStateException("empty");
        JSONObject c = new JSONObject().put("x", x);
        if (img != null && !img.isEmpty()) c.put("i", img);
        return c;
    }

    private static String clip(String s, int n) {
        s = s == null ? "" : s.trim();
        return s.length() > n ? s.substring(0, n) : s;
    }

    // =====================================================================================================
    // groups, rebuilt from the "grp" and "gl" envelopes whenever the store grew
    // =====================================================================================================
    static final class Group {
        String id, name = "", by = "";
        int version;
        long created, changed;
        Set<String> members = new java.util.LinkedHashSet<>(), admins = new HashSet<>(), left = new HashSet<>();
        boolean someoneLeft;
        byte[] myKey;
        final Map<Integer, byte[]> keysByVersion = new HashMap<>();
    }

    private static final class Groups extends HashMap<String, Group> { }

    synchronized Map<String, Group> groups() {
        if (groups != null && groupsAt == store.count()) return groups;
        Groups gs = new Groups();
        for (Env e : store.all()) {
            if (!"grp".equals(e.y) && !"gl".equals(e.y)) continue;
            JSONObject c = e.content(net.key);
            if (c == null) continue;
            String g = c.optString("g");
            Group gr = gs.get(g);
            if ("gl".equals(e.y)) {
                if (gr != null && gr.members.remove(e.a)) { gr.admins.remove(e.a); gr.left.add(e.a); gr.someoneLeft = true; gr.changed = Math.max(gr.changed, e.t); }
                continue;
            }
            int v = c.optInt("v");
            if (gr == null) {
                if (v != 1) continue;
                gr = new Group();
                gr.id = g;
                gr.by = e.a;
                gr.created = e.t;
                gs.put(g, gr);
            } else if (!gr.admins.contains(e.a) || v <= gr.version) continue;
            gr.version = v;
            gr.name = c.optString("n");
            gr.changed = Math.max(gr.changed, e.t);
            gr.members = toSet(c.optJSONArray("m"));
            gr.admins = toSet(c.optJSONArray("ad"));
            gr.left.removeAll(gr.members);
            gr.someoneLeft = false;
            JSONObject k = c.optJSONObject("k");
            String mine = k == null ? null : k.optString(keys.id, null);
            if (mine != null) {
                byte[] pub = U.unb64(e.k);
                byte[] key = U.open(keys.dmKey(pub, net.key), U.unb64(mine));
                if (key != null) { gr.keysByVersion.put(v, key); gr.myKey = key; }
            } else gr.myKey = null;
        }
        groups = gs;
        groupsAt = store.count();
        return gs;
    }

    private static Set<String> toSet(JSONArray a) {
        Set<String> s = new java.util.LinkedHashSet<>();
        for (int i = 0; a != null && i < a.length(); i++) s.add(a.optString(i));
        return s;
    }

    /** "g<id>:<version>" → [id, version] */
    private static String[] groupOf(Env e) {
        if (e.o == null || !e.o.startsWith("g")) return null;
        int c = e.o.indexOf(':');
        return c < 0 ? null : new String[] { e.o.substring(1, c), e.o.substring(c + 1) };
    }

    // =====================================================================================================
    // reading
    // =====================================================================================================
    Env byKey(String key) {
        int c = key == null ? -1 : key.lastIndexOf(':');
        if (c < 0) return null;
        try { return store.get(key.substring(0, c), Integer.parseInt(key.substring(c + 1))); } catch (Exception e) { return null; }
    }

    /** Messages to a group have o = "g<group>:<version>" (user ids are hex, they never start with "g"). */
    private static boolean toGroup(Env e) { return e.o != null && e.o.startsWith("g") && e.o.indexOf(':') > 0; }

    /** The key of an envelope: by whom it is for – everyone (o empty), a person, or a group. */
    private byte[] keyFor(Env e) {
        if (e.o == null || e.o.isEmpty()) return net.key;
        if (toGroup(e)) {
            String[] g = groupOf(e);
            Group gr = g == null ? null : groups().get(g[0]);
            try { return gr == null ? null : gr.keysByVersion.get(Integer.parseInt(g[1])); } catch (Exception x) { return null; }
        }
        String other = e.a.equals(keys.id) ? e.o : keys.id.equals(e.o) ? e.a : null;
        byte[] pub = other == null ? null : store.pubOf(other);
        return pub == null ? null : keys.dmKey(pub, net.key);
    }

    /** The content with the right key; group messages try every key of the group this phone has. */
    private JSONObject open(Env e) {
        if (!toGroup(e)) return e.content(keyFor(e));
        byte[] exact = keyFor(e);
        JSONObject c = exact == null ? null : e.content(exact);
        if (c != null) return c;
        String[] g = groupOf(e);
        Group gr = g == null ? null : groups().get(g[0]);
        if (gr == null) return null;
        for (byte[] k : gr.keysByVersion.values()) { c = e.content(k); if (c != null) return c; }
        return null;
    }

    /** The content without its picture (null when this phone has no key for it), remembered after the first time. */
    synchronized JSONObject decode(Env e) {
        String k = e.key();
        JSONObject c = seen.get(k);
        if (c != null || undecodable.contains(k)) return c;
        c = open(e);
        if (c == null) {
            if (!toGroup(e)) undecodable.add(k); // a group key may still arrive
            return null;
        }
        if (c.has("i")) c = copyWithout(c, "i");
        seen.put(k, c);
        return c;
    }

    private static JSONObject copyWithout(JSONObject c, String field) {
        JSONObject o = new JSONObject();
        try {
            for (Iterator<String> it = c.keys(); it.hasNext(); ) { String n = it.next(); if (!n.equals(field)) o.put(n, c.get(n)); }
            o.put("img", true);
        } catch (Exception ignored) { }
        return o;
    }

    /** The picture of a message, status or profile (Base64 JPEG), read only when a screen shows it. */
    String image(String key) {
        Env e = byKey(key);
        if (e == null) return null;
        JSONObject c = open(e);
        return c == null ? null : c.optString("i", null);
    }

    /** Which chat an envelope belongs to, from my point of view (null = not a chat message, or not for me). */
    String chatOf(Env e) {
        switch (e.y) {
            case "post": return MAIN;
            case "dm": return e.a.equals(keys.id) ? e.o : keys.id.equals(e.o) ? e.a : null;
            case "gm": { String[] g = groupOf(e); return g == null ? null : "g:" + g[0]; }
            default: return null;
        }
    }

    /** A chat's name for notifications: the yeshiva, the group, or the person. */
    synchronized String chatTitle(String chat) {
        if (MAIN.equals(chat)) {
            String admin = store.adminId();
            for (Env e : store.all()) if ("gen".equals(e.y) && e.a.equals(admin)) { JSONObject c = decode(e); if (c != null) return c.optString("n", "הישיבה"); }
            return "הישיבה";
        }
        if (chat.startsWith("g:")) { Group g = groups().get(chat.substring(2)); return g == null ? "קבוצה" : g.name; }
        return nameOf(chat);
    }

    synchronized String nameOf(String user) {
        String n = "";
        for (Env e : store.all()) if ("prof".equals(e.y) && e.a.equals(user)) { JSONObject c = decode(e); if (c != null) n = c.optString("n"); }
        return n.isEmpty() ? "מישהו" : n;
    }

    /** Everything the screens need except pictures and the messages inside each chat. */
    synchronized JSONObject view() throws Exception {
        String admin = store.adminId();
        boolean iAmAdmin = amAdmin();
        long now = System.currentTimeMillis();
        Map<String, JSONObject> people = new HashMap<>();
        Set<String> deleted = new HashSet<>(), got = new HashSet<>(), read = new HashSet<>();
        String netName = "";
        Map<String, Env> lastIn = new HashMap<>();
        Map<String, Integer> unread = new HashMap<>();
        Map<String, JSONArray> statuses = new HashMap<>();
        Map<String, JSONObject> views = new HashMap<>(); // my status → {viewer: time}
        Map<String, String> edits = edits();
        List<Env> chatMsgs = new ArrayList<>();
        Map<String, Group> gs = groups();
        for (Env e : store.all()) {
            JSONObject p = people.get(e.a);
            if (p == null) { p = new JSONObject().put("id", e.a).put("n", "").put("c", "").put("ab", "").put("t", 0L).put("ph", ""); people.put(e.a, p); }
            if (e.t > p.optLong("t")) p.put("t", e.t);
            JSONObject c = decode(e);
            if (c == null) continue;
            switch (e.y) {
                case "gen": if (e.a.equals(admin)) netName = c.optString("n"); break;
                case "prof": p.put("n", c.optString("n")).put("c", c.optString("c")).put("ab", c.optString("ab")).put("ph", c.optBoolean("img") ? e.key() : ""); break;
                case "del": {
                    Env target = byKey(c.optString("r"));
                    if (target != null && (target.a.equals(e.a) || (e.a.equals(admin) && ("post".equals(target.y) || "st".equals(target.y))))) deleted.add(target.key());
                    break;
                }
                case "rc": case "rd": {
                    JSONArray r = c.optJSONArray("r");
                    for (int i = 0; r != null && i < r.length(); i++) { got.add(r.optString(i)); if ("rd".equals(e.y)) read.add(r.optString(i)); }
                    break;
                }
                case "post": case "dm": case "gm": chatMsgs.add(e); break;
                case "sv": {
                    if (!keys.id.equals(e.o)) break;
                    JSONArray r = c.optJSONArray("r");
                    for (int i = 0; r != null && i < r.length(); i++) {
                        JSONObject v = views.get(r.optString(i));
                        if (v == null) { v = new JSONObject(); views.put(r.optString(i), v); }
                        if (!v.has(e.a)) v.put(e.a, e.t);
                    }
                    break;
                }
                default: break;
            }
        }
        for (Env e : store.all()) {
            if (!"st".equals(e.y) || now - e.t > STATUS_LIFE || deleted.contains(e.key())) continue;
            if (store.isBanned(e.a) && !iAmAdmin) continue;
            JSONObject c = decode(e);
            if (c == null) continue;
            JSONArray l = statuses.get(e.a);
            if (l == null) { l = new JSONArray(); statuses.put(e.a, l); }
            JSONObject item = new JSONObject().put("k", e.key()).put("t", e.t).put("x", c.optString("x")).put("img", c.optBoolean("img")).put("bg", c.optInt("bg"));
            if (e.a.equals(keys.id)) {
                JSONArray vs = new JSONArray();
                JSONObject v = views.get(e.key());
                if (v != null) for (Iterator<String> it = v.keys(); it.hasNext(); ) { String who = it.next(); if (!store.isBanned(who)) vs.put(new JSONObject().put("u", who).put("t", v.getLong(who))); }
                item.put("views", vs);
            }
            l.put(item);
        }
        Map<String, Env> last = new HashMap<>();
        Set<String> mentioned = new HashSet<>();
        for (Env e : chatMsgs) {
            String chat = chatOf(e);
            if (chat == null) continue;
            if (store.isBanned(e.a) && !iAmAdmin) continue;
            last.put(chat, e);
            Long seenUpTo = readAt.get(chat);
            if (!e.a.equals(keys.id) && !deleted.contains(e.key()) && (seenUpTo == null || e.t > seenUpTo)) {
                Integer n = unread.get(chat);
                unread.put(chat, n == null ? 1 : n + 1);
                if (mentionsMe(decode(e))) mentioned.add(chat);
            }
        }

        JSONArray pl = new JSONArray();
        for (JSONObject p : people.values()) {
            String id = p.getString("id");
            if (p.optString("n").isEmpty() && !id.equals(keys.id)) continue;
            if (store.isBanned(id) && !iAmAdmin) continue;
            p.put("ban", store.isBanned(id)).put("adm", id.equals(admin)).put("me", id.equals(keys.id));
            pl.put(p);
        }

        lastEdits = edits;
        atMe = mentioned;
        JSONArray chats = new JSONArray();
        Env lm = last.get(MAIN);
        chats.put(chatRow(MAIN, netName.isEmpty() ? "הישיבה" : netName, lm, deleted, got, read, unread).put("main", true));
        for (Group gr : gs.values()) {
            if (!gr.members.contains(keys.id)) continue;
            String id = "g:" + gr.id;
            chats.put(chatRow(id, gr.name, last.get(id), deleted, got, read, unread).put("group", true).put("created", gr.created));
        }
        for (Map.Entry<String, Env> d : last.entrySet()) {
            if (MAIN.equals(d.getKey()) || d.getKey().startsWith("g:")) continue;
            chats.put(chatRow(d.getKey(), "", d.getValue(), deleted, got, read, unread));
        }

        JSONArray groupsOut = new JSONArray();
        for (Group gr : gs.values()) {
            if (!gr.members.contains(keys.id)) continue;
            groupsOut.put(new JSONObject().put("id", "g:" + gr.id).put("n", gr.name).put("m", new JSONArray(gr.members)).put("ad", new JSONArray(gr.admins))
                .put("by", gr.by).put("created", gr.created).put("left", new JSONArray(gr.left)));
        }

        JSONArray st = new JSONArray();
        for (Map.Entry<String, JSONArray> s : statuses.entrySet()) st.put(new JSONObject().put("a", s.getKey()).put("items", s.getValue()));

        return new JSONObject().put("me", keys.id).put("admin", admin == null ? (iAmAdmin ? keys.id : "") : admin)
            .put("amAdmin", iAmAdmin).put("banned", store.isBanned(keys.id)).put("netName", netName)
            .put("people", pl).put("chats", chats).put("groups", groupsOut).put("statuses", st).put("count", store.count());
    }

    /** message key → its latest text, from its author's edits ("ed"). */
    private Map<String, String> edits() {
        Map<String, String> ed = new HashMap<>();
        for (Env e : store.all()) {
            if (!"ed".equals(e.y)) continue;
            JSONObject c = decode(e);
            Env target = c == null ? null : byKey(c.optString("r"));
            if (target != null && target.a.equals(e.a)) ed.put(target.key(), c.optString("x"));
        }
        return ed;
    }

    boolean mentionsMe(JSONObject c) {
        JSONArray mn = c == null ? null : c.optJSONArray("mn");
        for (int i = 0; mn != null && i < mn.length(); i++) if (keys.id.equals(mn.optString(i))) return true;
        return false;
    }

    private JSONObject chatRow(String id, String name, Env e, Set<String> deleted, Set<String> got, Set<String> read, Map<String, Integer> unread) throws Exception {
        JSONObject r = new JSONObject().put("id", id).put("n", name).put("unread", unread.containsKey(id) ? unread.get(id) : 0)
            .put("at", atMe.contains(id));
        if (e == null) return r.put("t", 0L);
        JSONObject c = decode(e);
        boolean del = deleted.contains(e.key());
        String x = c == null ? "" : lastEdits.containsKey(e.key()) ? lastEdits.get(e.key()) : c.optString("x");
        return r.put("t", e.t).put("from", e.a).put("mine", e.a.equals(keys.id)).put("del", del)
            .put("x", del ? "" : x).put("img", !del && c != null && c.optBoolean("img"))
            .put("got", got.contains(e.key())).put("read", read.contains(e.key()));
    }

    /** The messages of one chat, oldest first (the newest `max`). */
    synchronized JSONArray chat(String chat, int max) throws Exception {
        String admin = store.adminId();
        boolean iAmAdmin = amAdmin();
        Set<String> deleted = new HashSet<>(), got = new HashSet<>(), read = new HashSet<>();
        List<Env> msgs = new ArrayList<>();
        for (Env e : store.all()) {
            if ("del".equals(e.y)) {
                JSONObject c = decode(e);
                Env target = c == null ? null : byKey(c.optString("r"));
                if (target != null && (target.a.equals(e.a) || (e.a.equals(admin) && "post".equals(target.y)))) deleted.add(target.key());
            } else if ("rc".equals(e.y) || "rd".equals(e.y)) {
                if (MAIN.equals(chat) || chat.startsWith("g:") || !e.a.equals(chat)) continue;
                JSONObject c = decode(e);
                JSONArray r = c == null ? null : c.optJSONArray("r");
                for (int i = 0; r != null && i < r.length(); i++) { got.add(r.optString(i)); if ("rd".equals(e.y)) read.add(r.optString(i)); }
            } else if (chat.equals(chatOf(e))) msgs.add(e);
        }
        Map<String, String> ed = edits();
        JSONArray out = new JSONArray();
        for (int i = Math.max(0, msgs.size() - max); i < msgs.size(); i++) {
            Env e = msgs.get(i);
            if (store.isBanned(e.a) && !iAmAdmin) continue;
            JSONObject c = decode(e);
            boolean del = deleted.contains(e.key());
            if (c == null && !del) continue;
            JSONObject m = new JSONObject().put("k", e.key()).put("a", e.a).put("t", e.t).put("mine", e.a.equals(keys.id)).put("del", del)
                .put("ban", store.isBanned(e.a)).put("got", got.contains(e.key())).put("read", read.contains(e.key()));
            if (!del && c != null) {
                m.put("x", ed.containsKey(e.key()) ? ed.get(e.key()) : c.optString("x")).put("img", c.optBoolean("img")).put("ed", ed.containsKey(e.key()));
                if (c.has("mn")) m.put("mn", c.optJSONArray("mn"));
                String q = c.optString("q", "");
                Env qe = q.isEmpty() ? null : byKey(q);
                JSONObject qc = qe == null ? null : decode(qe);
                if (qc != null && !deleted.contains(q)) m.put("q", new JSONObject().put("k", q).put("a", qe.a).put("x", ed.containsKey(q) ? ed.get(q) : qc.optString("x")).put("img", qc.optBoolean("img")));
            }
            out.put(m);
        }
        return out;
    }
}
