package com.luachsport.tirs;

import android.Manifest;
import android.os.Build;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONObject;

/** The web app's door to the mesh (www/js/link/bridge.js). Event: "update" whenever something changed. */
@CapacitorPlugin(name = "Tirs", permissions = {
    @Permission(alias = "bt", strings = { "android.permission.BLUETOOTH_SCAN", "android.permission.BLUETOOTH_CONNECT", "android.permission.BLUETOOTH_ADVERTISE" }),
    @Permission(alias = "location", strings = { Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION }),
    @Permission(alias = "notifications", strings = { "android.permission.POST_NOTIFICATIONS" })
})
public class MeshPlugin extends Plugin {
    private Mesh mesh;

    @Override
    public void load() {
        mesh = Mesh.get(getContext());
        mesh.setListener(s -> notifyListeners("update", js(s), true));
        ensureRunning();
        mesh.updater.checkOnline(false);
    }

    private void ensureRunning() {
        if (mesh.joined() && mesh.wantsRunning() && Phone.blePermsOk(getContext())) MeshService.start(getContext());
    }

    private static JSObject js(JSONObject o) {
        try { return new JSObject(o.toString()); } catch (Exception e) { return new JSObject(); }
    }

    private void fail(PluginCall call, Exception e) {
        String m = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        call.reject(m);
    }

    @PluginMethod public void state(PluginCall call) { call.resolve(js(mesh.state())); }

    @PluginMethod public void env(PluginCall call) { call.resolve(js(Phone.env(getContext()))); }

    @PluginMethod public void view(PluginCall call) {
        try {
            if (mesh.node == null) { call.resolve(new JSObject()); return; }
            call.resolve(js(mesh.node.view()));
        } catch (Exception e) { fail(call, e); }
    }

    @PluginMethod public void chat(PluginCall call) {
        try {
            JSObject r = new JSObject();
            r.put("items", mesh.node.chat(call.getString("chat", ""), call.getInt("max", 400)));
            call.resolve(r);
        } catch (Exception e) { fail(call, e); }
    }

    @PluginMethod public void image(PluginCall call) {
        String img = mesh.node == null ? null : mesh.node.image(call.getString("k", ""));
        JSObject r = new JSObject();
        r.put("data", img == null ? "" : img);
        call.resolve(r);
    }

    @PluginMethod public void create(PluginCall call) {
        try {
            mesh.create(call.getString("netName", ""), call.getString("name", ""), call.getString("shiur", ""));
            call.resolve(js(mesh.state()));
        } catch (Exception e) { fail(call, e); }
    }

    @PluginMethod public void join(PluginCall call) {
        try {
            mesh.join(call.getString("code", ""), call.getString("name", ""), call.getString("shiur", ""));
            call.resolve(js(mesh.state()));
        } catch (Exception e) { fail(call, e); }
    }

    /** photo: Base64 JPEG, "" to remove it, or leave it out to keep the current one. */
    @PluginMethod public void profile(PluginCall call) {
        act(call, () -> mesh.node.profile(call.getString("name", ""), call.getString("shiur", ""), call.getString("about", ""), call.getString("photo", null)));
    }

    /** chat: "main", a person's id, or "g:<group>". mn: the tagged user ids. */
    @PluginMethod public void send(PluginCall call) {
        act(call, () -> mesh.node.send(call.getString("chat", ""), call.getString("x", ""), call.getString("i", null), call.getString("q", null),
            call.getArray("mn") == null ? null : list(call.getArray("mn"))));
    }

    @PluginMethod public void edit(PluginCall call) { act(call, () -> mesh.node.edit(call.getString("k", ""), call.getString("x", ""))); }

    /** The chat a tapped notification wants to open (once), or "". */
    @PluginMethod public void takeChat(PluginCall call) {
        JSObject r = new JSObject();
        String c = MainActivity.pendingChat;
        MainActivity.pendingChat = null;
        r.put("chat", c == null ? "" : c);
        call.resolve(r);
    }

    @PluginMethod public void status(PluginCall call) {
        act(call, () -> mesh.node.status(call.getString("x", ""), call.getString("i", null), call.getInt("bg", 0)));
    }

    @PluginMethod public void statusSeen(PluginCall call) {
        try {
            if (mesh.node != null && mesh.node.statusViewed(list(call.getArray("keys"))) > 0) mesh.changed();
            call.resolve();
        } catch (Exception e) { fail(call, e); }
    }

    @PluginMethod public void read(PluginCall call) {
        try {
            mesh.read(call.getString("chat", ""), call.getLong("upTo", System.currentTimeMillis()));
            call.resolve();
        } catch (Exception e) { fail(call, e); }
    }

    @PluginMethod public void createGroup(PluginCall call) {
        try {
            if (mesh.node == null) throw new IllegalStateException("not joined");
            Env e = mesh.node.createGroup(call.getString("name", ""), list(call.getArray("members")));
            JSONObject c = e.content(mesh.node.net.key);
            mesh.changed();
            JSObject r = new JSObject();
            r.put("chat", "g:" + c.getString("g"));
            call.resolve(r);
        } catch (Exception e) { fail(call, e); }
    }

    @PluginMethod public void editGroup(PluginCall call) {
        act(call, () -> mesh.node.editGroup(call.getString("g", "").replaceFirst("^g:", ""), call.getString("name", null),
            call.getArray("members") == null ? null : list(call.getArray("members")), call.getArray("admins") == null ? null : list(call.getArray("admins"))));
    }

    @PluginMethod public void leaveGroup(PluginCall call) { act(call, () -> mesh.node.leaveGroup(call.getString("g", "").replaceFirst("^g:", ""))); }

    private static List<String> list(com.getcapacitor.JSArray a) {
        List<String> l = new ArrayList<>();
        for (int i = 0; a != null && i < a.length(); i++) l.add(a.optString(i));
        return l;
    }

    @PluginMethod public void del(PluginCall call) { act(call, () -> mesh.node.delete(call.getString("k", ""))); }

    @PluginMethod public void ban(PluginCall call) { act(call, () -> mesh.node.ban(call.getString("u", ""), call.getBoolean("on", true))); }

    private interface Act { Object run() throws Exception; }

    private void act(PluginCall call, Act a) {
        try {
            if (mesh.node == null) throw new IllegalStateException("not joined");
            a.run();
            mesh.changed();
            call.resolve(js(mesh.state()));
        } catch (Exception e) { fail(call, e); }
    }

    @PluginMethod public void run(PluginCall call) {
        boolean on = call.getBoolean("on", true);
        mesh.setRunning(on);
        if (on) ensureRunning(); else MeshService.stop(getContext());
        mesh.changed();
        call.resolve(js(mesh.state()));
    }

    @PluginMethod public void leave(PluginCall call) {
        MeshService.stop(getContext());
        mesh.leave();
        call.resolve(js(mesh.state()));
    }

    // ---------- permissions and settings screens ----------
    @PluginMethod public void requestPerms(PluginCall call) {
        List<String> a = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 31) a.add("bt"); else a.add("location");
        if (Build.VERSION.SDK_INT >= 33) a.add("notifications");
        requestPermissionForAliases(a.toArray(new String[0]), call, "permsDone");
    }

    @PermissionCallback
    private void permsDone(PluginCall call) {
        ensureRunning();
        call.resolve(js(Phone.env(getContext())));
    }

    @PluginMethod public void enableBt(PluginCall call) { screen(call, Phone.enableBt(getActivity())); }

    @PluginMethod public void openLocation(PluginCall call) { screen(call, Phone.openLocation(getActivity())); }

    @PluginMethod public void openBattery(PluginCall call) { screen(call, Phone.openBattery(getActivity())); }

    @PluginMethod public void openAutostart(PluginCall call) { screen(call, Phone.openAutostart(getActivity())); }

    @PluginMethod public void openAppSettings(PluginCall call) { screen(call, Phone.openAppSettings(getActivity())); }

    @PluginMethod public void shareApp(PluginCall call) { screen(call, Phone.shareApp(getActivity())); }

    @PluginMethod public void checkUpdate(PluginCall call) {
        mesh.updater.checkOnline(true);
        call.resolve(js(mesh.state()));
    }

    @PluginMethod public void installUpdate(PluginCall call) { screen(call, mesh.updater.install(getActivity())); }

    @PluginMethod public void restart(PluginCall call) {
        MeshService.stop(getContext());
        mesh.h.postDelayed(this::ensureRunning, 800);
        call.resolve();
    }

    private void screen(PluginCall call, boolean ok) {
        JSObject r = new JSObject();
        r.put("ok", ok);
        call.resolve(r);
    }
}
