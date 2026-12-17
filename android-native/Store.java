package com.luachsport.tirs;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONObject;

/**
 * Everything this phone holds: one chain per user, always without holes (seq 1..max), so two phones only need to
 * swap "how far do you have each person" to know what to send each other. Checks every envelope before keeping it.
 */
final class Store {
    interface Sink { void appended(Env e); }

    static final int OK = 0, OLD = 1, GAP = 2, BAD_SIG = 3, BANNED = 4, TOO_BIG = 5;

    final Net net;
    private final Map<String, ArrayList<Env>> chains = new LinkedHashMap<>();
    private final Set<String> banned = new HashSet<>();
    private final List<Env> order = new ArrayList<>();
    private String adminId;
    private Sink sink;
    private int total;

    Store(Net net) { this.net = net; }

    void setSink(Sink s) { sink = s; }

    synchronized String adminId() { return adminId; }

    synchronized boolean isBanned(String id) { return id != null && banned.contains(id) && !id.equals(adminId); }

    synchronized int max(String a) { ArrayList<Env> c = chains.get(a); return c == null ? 0 : c.size(); }

    synchronized int count() { return total; }

    synchronized byte[] pubOf(String a) {
        ArrayList<Env> c = chains.get(a);
        return c == null || c.isEmpty() ? null : U.unb64(c.get(0).k);
    }

    synchronized Env get(String a, int s) {
        ArrayList<Env> c = chains.get(a);
        return c == null || s < 1 || s > c.size() ? null : c.get(s - 1);
    }

    /** All envelopes in the order this phone got them. */
    synchronized List<Env> all() { return new ArrayList<>(order); }

    /** trusted = read back from this phone's own file (already checked once, skip the slow signature check). */
    synchronized int add(Env e, boolean trusted) {
        if (e == null || e.size() > Env.MAX_BYTES) return TOO_BIG;
        int have = max(e.a);
        if (e.s <= have) return OLD;
        if (e.s != have + 1) return GAP;
        if (have > 0 && !chains.get(e.a).get(0).k.equals(e.k)) return BAD_SIG;
        if (!trusted && !e.sigOk(net.tag)) return BAD_SIG;
        if (isBanned(e.a)) return BANNED;
        ArrayList<Env> c = chains.get(e.a);
        if (c == null) { c = new ArrayList<>(); chains.put(e.a, c); }
        c.add(e);
        order.add(e);
        total++;
        apply(e);
        if (!trusted && sink != null) sink.appended(e);
        return OK;
    }

    /** The admin's actions that the store itself must obey. */
    private void apply(Env e) {
        if ("gen".equals(e.y) && adminId == null && net.isAdminKey(U.unb64(e.k))) adminId = e.a;
        if (e.a.equals(adminId) && ("ban".equals(e.y) || "unban".equals(e.y))) {
            JSONObject c = e.content(net.key);
            String u = c == null ? "" : c.optString("u", "");
            if (u.isEmpty() || u.equals(adminId)) return;
            if ("ban".equals(e.y)) banned.add(u); else banned.remove(u);
        }
    }

    /** How far this phone has every person: {"id": max, …}. */
    synchronized JSONObject vector() {
        JSONObject v = new JSONObject();
        try { for (Map.Entry<String, ArrayList<Env>> c : chains.entrySet()) v.put(c.getKey(), c.getValue().size()); } catch (Exception ignored) { }
        return v;
    }

    /** What the other phone is missing, oldest first in each chain. Nothing from people this phone has blocked. */
    synchronized List<Env> missingFor(JSONObject peer) {
        List<Env> out = new ArrayList<>();
        for (Map.Entry<String, ArrayList<Env>> c : chains.entrySet()) {
            if (isBanned(c.getKey())) continue;
            int theirs = peer == null ? 0 : peer.optInt(c.getKey(), 0);
            ArrayList<Env> list = c.getValue();
            for (int i = Math.max(0, theirs); i < list.size(); i++) out.add(list.get(i));
        }
        return out;
    }

    /** 4 bytes that change whenever anything is added: equal digests = nothing to swap (no need to connect). */
    synchronized byte[] digest() {
        List<String> parts = new ArrayList<>();
        for (Map.Entry<String, ArrayList<Env>> c : chains.entrySet()) parts.add(c.getKey() + ":" + c.getValue().size());
        Collections.sort(parts);
        StringBuilder s = new StringBuilder();
        for (Iterator<String> it = parts.iterator(); it.hasNext(); ) s.append(it.next()).append(';');
        byte[] h = U.sha(U.utf(s.toString()));
        return new byte[] { h[0], h[1], h[2], h[3] };
    }
}
