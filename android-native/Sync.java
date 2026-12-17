package com.luachsport.tirs;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * One meeting of two phones. Works the same over Bluetooth or in tests (it only sees whole messages).
 *
 *   starter → hi  {n: nonce, id: user, nd: node}
 *   other   → hi  {n: nonce, id, nd, p: proof that it knows the code}
 *   starter → ok  {p: its proof}, then (encrypted from here) vec {v: how far it has everyone}
 *   other   → vec, then what the starter is missing (m: [envelopes…]), then end
 *   starter → what the other is missing, then end
 *
 * Nobody without the code gets past "hi"; blocked users are turned away; nothing is sent twice.
 */
final class Sync {
    interface Out {
        void send(byte[] message);
        void finished(boolean ok, String why);
    }

    interface Arrived { void got(List<Env> fresh, String fromUser); }

    private static final byte PLAIN = 1, SEALED = 2;
    private static final int BATCH = 18_000;

    private final Store store;
    private final String me, node;
    private final boolean starter;
    private final Out out;
    private final Arrived arrived;
    private final byte[] myNonce = U.rnd(16);
    private byte[] theirNonce, sessionKey;
    private boolean authed, sentEnd, gotEnd, over;
    String peerUser = "", peerNode = "";
    int sent, received;

    Sync(Store store, String myUser, String myNode, boolean starter, Out out, Arrived arrived) {
        this.store = store;
        this.me = myUser;
        this.node = myNode;
        this.starter = starter;
        this.out = out;
        this.arrived = arrived;
    }

    boolean isOver() { return over; }

    void start() {
        if (!starter) return;
        plain(obj("t", "hi", "n", U.b64(myNonce), "id", me, "nd", node));
    }

    void onMessage(byte[] m) {
        if (over || m == null || m.length < 2) return;
        try {
            JSONObject j;
            if (m[0] == PLAIN) j = new JSONObject(U.str(java.util.Arrays.copyOfRange(m, 1, m.length)));
            else if (m[0] == SEALED && authed) {
                byte[] p = U.open(sessionKey, java.util.Arrays.copyOfRange(m, 1, m.length));
                if (p == null) { stop(false, "bad seal"); return; }
                j = new JSONObject(U.str(p));
            } else { stop(false, "unexpected"); return; }
            handle(j, m[0] == SEALED);
        } catch (Exception e) { stop(false, "error " + e.getClass().getSimpleName()); }
    }

    private void handle(JSONObject j, boolean sealed) throws Exception {
        String t = j.optString("t");
        if (!sealed) {
            if ("hi".equals(t) && !starter && theirNonce == null) {
                theirNonce = U.unb64(j.getString("n"));
                peerUser = j.optString("id");
                peerNode = j.optString("nd");
                if (theirNonce == null || theirNonce.length != 16) { stop(false, "bad hi"); return; }
                if (store.isBanned(peerUser)) { plain(obj("t", "no", "why", "banned")); stop(false, "banned"); return; }
                plain(obj("t", "hi", "n", U.b64(myNonce), "id", me, "nd", node, "p", U.b64(proof("R", theirNonce, myNonce))));
                return;
            }
            if ("hi".equals(t) && starter && theirNonce == null) {
                theirNonce = U.unb64(j.getString("n"));
                peerUser = j.optString("id");
                peerNode = j.optString("nd");
                if (theirNonce == null || theirNonce.length != 16 || !U.same(proof("R", myNonce, theirNonce), U.unb64(j.optString("p")))) {
                    stop(false, "wrong code"); return;
                }
                if (store.isBanned(peerUser)) { stop(false, "banned"); return; }
                authed = true;
                sessionKey = U.sha(U.utf("tirs-session"), store.net.key, myNonce, theirNonce);
                plain(obj("t", "ok", "p", U.b64(proof("I", myNonce, theirNonce))));
                sealed(new JSONObject().put("t", "vec").put("v", store.vector()));
                return;
            }
            if ("ok".equals(t) && !starter && theirNonce != null && !authed) {
                if (!U.same(proof("I", theirNonce, myNonce), U.unb64(j.optString("p")))) { stop(false, "wrong code"); return; }
                authed = true;
                sessionKey = U.sha(U.utf("tirs-session"), store.net.key, theirNonce, myNonce);
                return;
            }
            if ("no".equals(t)) { stop(false, "refused " + j.optString("why")); return; }
            stop(false, "unexpected " + t);
            return;
        }
        if ("vec".equals(t)) {
            JSONObject v = j.optJSONObject("v");
            if (!starter) sealed(new JSONObject().put("t", "vec").put("v", store.vector()));
            sendMissing(v);
        } else if ("m".equals(t)) {
            JSONArray a = j.optJSONArray("m");
            List<Env> fresh = new ArrayList<>();
            for (int i = 0; a != null && i < a.length(); i++) {
                Env e = Env.from(a.optJSONObject(i));
                if (e != null && store.add(e, false) == Store.OK) fresh.add(e);
            }
            received += fresh.size();
            if (!fresh.isEmpty() && arrived != null) arrived.got(fresh, peerUser);
        } else if ("end".equals(t)) {
            gotEnd = true;
            if (sentEnd) stop(true, "done");
        }
    }

    private void sendMissing(JSONObject peerVec) throws Exception {
        JSONArray batch = new JSONArray();
        int size = 0;
        for (Env e : store.missingFor(peerVec)) {
            batch.put(e.json());
            size += e.size();
            sent++;
            if (size >= BATCH) { sealed(new JSONObject().put("t", "m").put("m", batch)); batch = new JSONArray(); size = 0; }
        }
        if (batch.length() > 0) sealed(new JSONObject().put("t", "m").put("m", batch));
        sealed(new JSONObject().put("t", "end"));
        sentEnd = true;
        if (gotEnd) stop(true, "done");
    }

    private byte[] proof(String who, byte[] startNonce, byte[] otherNonce) {
        return U.hmac(store.net.key, U.utf("tirs-proof-" + who), startNonce, otherNonce);
    }

    private void plain(JSONObject j) { out.send(frame(PLAIN, U.utf(j.toString()))); }

    private void sealed(JSONObject j) { out.send(frame(SEALED, U.seal(sessionKey, U.utf(j.toString())))); }

    private static byte[] frame(byte kind, byte[] body) {
        byte[] f = new byte[body.length + 1];
        f[0] = kind;
        System.arraycopy(body, 0, f, 1, body.length);
        return f;
    }

    void stop(boolean ok, String why) {
        if (over) return;
        over = true;
        out.finished(ok, why);
    }

    private static JSONObject obj(String... kv) {
        JSONObject j = new JSONObject();
        try { for (int i = 0; i + 1 < kv.length; i += 2) j.put(kv[i], kv[i + 1]); } catch (Exception ignored) { }
        return j;
    }
}
