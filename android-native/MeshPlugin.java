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
            call.resolve(js(mesh.node.view(call.getInt("max", 300))));
        } catch (Exception e) { fail(call, e); }
    }

    @PluginMethod public void chat(PluginCall call) {
        try {
            JSObject r = new JSObject();
            r.put("items", mesh.node.chat(call.getString("with", "")));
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

    @PluginMethod public void profile(PluginCall call) { act(call, () -> mesh.node.profile(call.getString("name", ""), call.getString("shiur", ""))); }

    @PluginMethod public void post(PluginCall call) { act(call, () -> mesh.node.post(call.getString("x", ""), call.getString("i", null))); }

    @PluginMethod public void dm(PluginCall call) { act(call, () -> mesh.node.dm(call.getString("to", ""), call.getString("x", ""), call.getString("i", null))); }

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
