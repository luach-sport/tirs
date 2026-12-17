package com.luachsport.tirs;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;
import org.json.JSONObject;

/** What this phone has and allows (Bluetooth, permissions, battery), and the settings screens to fix it. */
final class Phone {
    private Phone() { }

    static boolean granted(Context c, String p) { return c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }

    /** Bluetooth permissions: Android 12+ has its own, older versions need location to scan. */
    static boolean blePermsOk(Context c) {
        if (Build.VERSION.SDK_INT >= 31) {
            return granted(c, "android.permission.BLUETOOTH_SCAN") && granted(c, "android.permission.BLUETOOTH_CONNECT")
                && granted(c, "android.permission.BLUETOOTH_ADVERTISE");
        }
        return granted(c, Manifest.permission.ACCESS_FINE_LOCATION);
    }

    static boolean locationOn(Context c) {
        try {
            LocationManager lm = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
            if (Build.VERSION.SDK_INT >= 28) return lm.isLocationEnabled();
            return lm.isProviderEnabled(LocationManager.GPS_PROVIDER) || lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER);
        } catch (Exception e) { return true; }
    }

    static boolean isXiaomiLike() {
        String s = (Build.MANUFACTURER + " " + Build.BRAND).toLowerCase(Locale.ROOT);
        return s.contains("xiaomi") || s.contains("redmi") || s.contains("poco") || s.contains("qin") || s.contains("duoqin");
    }

    static JSONObject env(Context c) {
        JSONObject j = new JSONObject();
        try {
            BluetoothManager bm = (BluetoothManager) c.getSystemService(Context.BLUETOOTH_SERVICE);
            BluetoothAdapter ad = bm == null ? null : bm.getAdapter();
            PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
            j.put("sdk", Build.VERSION.SDK_INT).put("release", Build.VERSION.RELEASE)
                .put("model", Build.MANUFACTURER + " " + Build.MODEL).put("xiaomi", isXiaomiLike())
                .put("bt", ad != null).put("ble", c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE))
                .put("btOn", ad != null && ad.isEnabled())
                .put("locationNeeded", Build.VERSION.SDK_INT < 31).put("locationOn", locationOn(c))
                .put("perms", blePermsOk(c))
                .put("notifications", Build.VERSION.SDK_INT < 33 || granted(c, "android.permission.POST_NOTIFICATIONS"))
                .put("batteryFree", pm == null || pm.isIgnoringBatteryOptimizations(c.getPackageName()))
                .put("version", c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName);
        } catch (Exception ignored) { }
        return j;
    }

    private static boolean open(Activity a, Intent i) {
        try { a.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; } catch (Exception e) { return false; }
    }

    @SuppressWarnings("MissingPermission")
    static boolean enableBt(Activity a) { return open(a, new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) || open(a, new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)); }

    static boolean openLocation(Activity a) { return open(a, new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)); }

    static boolean openAppSettings(Activity a) {
        return open(a, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.getPackageName())));
    }

    @android.annotation.SuppressLint("BatteryLife")
    static boolean openBattery(Activity a) {
        return open(a, new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + a.getPackageName())))
            || open(a, new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
    }

    /** Xiaomi's "Autostart" list (and the battery saver page of this app); else the app's own settings page. */
    static boolean openAutostart(Activity a) {
        String[][] screens = {
            { "com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity" },
            { "com.miui.securitycenter", "com.miui.powercenter.PowerSettings" },
            { "com.android.settings", "com.android.settings.BackgroundApplicationsManager" }
        };
        for (String[] s : screens) {
            if (open(a, new Intent().setComponent(new ComponentName(s[0], s[1])))) return true;
        }
        return openAppSettings(a);
    }

    /** Sends the app itself (its APK) with Android's share menu, e.g. by Bluetooth to a friend's phone. */
    static boolean shareApp(Activity a) {
        try {
            File src = new File(a.getApplicationInfo().sourceDir);
            File dir = new File(a.getCacheDir(), "share");
            dir.mkdirs();
            File dst = new File(dir, "tirs.apk");
            try (InputStream in = new FileInputStream(src); OutputStream out = new FileOutputStream(dst)) {
                byte[] b = new byte[64 * 1024];
                int r;
                while ((r = in.read(b)) > 0) out.write(b, 0, r);
            }
            Uri u = FileProvider.getUriForFile(a, a.getPackageName() + ".fileprovider", dst);
            Intent send = new Intent(Intent.ACTION_SEND).setType("application/vnd.android.package-archive")
                .putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            a.startActivity(Intent.createChooser(send, "שליחת טיר'ס לחבר"));
            return true;
        } catch (Exception e) { android.util.Log.w("Tirs", "share", e); return false; }
    }
}
