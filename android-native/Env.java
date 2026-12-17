package com.luachsport.tirs;

import org.json.JSONObject;

/**
 * One message in the mesh ("envelope"). Every user has a numbered chain: seq 1, 2, 3… Phones pass envelopes on
 * exactly as they got them; nobody can change one (signed) or read one without the code (encrypted).
 *
 * a  author id (hash of k)      s  number in the author's chain     k  author's public key
 * t  time (ms)                  y  type                             o  to whom (private messages), else ""
 * b  body: AES-GCM with the network key, or with the two people's key for "dm"     g  signature
 *
 * Types: gen (the admin opened the network), prof (name, shiur), post, dm, del (delete a post),
 * ban / unban (admin), rc (private messages that arrived).
 */
final class Env {
    static final int MAX_BYTES = 160_000;

    String a, k, y, o, b, g;
    int s;
    long t;

    String key() { return a + ":" + s; }

    static byte[] signed(byte[] tag, String a, int s, long t, String y, String o, String b) {
        return U.utf("tirs1|" + U.hex(tag, 4) + "|" + a + "|" + s + "|" + t + "|" + y + "|" + o + "|" + b);
    }

    boolean sigOk(byte[] tag) {
        byte[] pub = U.unb64(k);
        if (pub == null || !Keys.idOf(pub).equals(a)) return false;
        return Keys.verify(pub, signed(tag, a, s, t, y, o, b), U.unb64(g));
    }

    int size() { return a.length() + k.length() + y.length() + o.length() + b.length() + g.length() + 40; }

    static Env make(Keys me, Net net, int seq, long time, String type, String to, byte[] bodyKey, JSONObject content) {
        Env e = new Env();
        e.a = me.id;
        e.s = seq;
        e.k = me.pubB64();
        e.t = time;
        e.y = type;
        e.o = to == null ? "" : to;
        e.b = U.b64(U.seal(bodyKey, U.utf(content.toString())));
        e.g = U.b64(me.sign(signed(net.tag, e.a, e.s, e.t, e.y, e.o, e.b)));
        return e;
    }

    /** The content, or null when this phone has no key for it (someone else's private message). */
    JSONObject content(byte[] bodyKey) {
        if (bodyKey == null) return null;
        byte[] p = U.open(bodyKey, U.unb64(b));
        if (p == null) return null;
        try { return new JSONObject(U.str(p)); } catch (Exception e) { return null; }
    }

    JSONObject json() {
        JSONObject j = new JSONObject();
        try {
            j.put("a", a).put("s", s).put("k", k).put("t", t).put("y", y).put("o", o).put("b", b).put("g", g);
        } catch (Exception ignored) { }
        return j;
    }

    static Env from(JSONObject j) {
        try {
            Env e = new Env();
            e.a = j.getString("a");
            e.s = j.getInt("s");
            e.k = j.getString("k");
            e.t = j.getLong("t");
            e.y = j.getString("y");
            e.o = j.optString("o", "");
            e.b = j.getString("b");
            e.g = j.getString("g");
            if (e.a.length() != 32 || e.s < 1 || e.y.length() > 8 || e.o.length() > 32 || e.size() > MAX_BYTES) return null;
            return e;
        } catch (Exception ex) { return null; }
    }
}
