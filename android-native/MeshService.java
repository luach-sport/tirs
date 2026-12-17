package com.luachsport.tirs;

import android.app.Notification;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

/**
 * Keeps the phone passing messages while the app is closed or the screen is off (Android's rule: a visible
 * notification). Started by the app, and again after the phone restarts (BootReceiver).
 */
public class MeshService extends Service {
    private static volatile MeshService me;

    static void start(Context c) {
        Intent i = new Intent(c, MeshService.class);
        try {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
        } catch (Exception e) { android.util.Log.w("Tirs", "service", e); }
    }

    static void stop(Context c) {
        try { c.stopService(new Intent(c, MeshService.class)); } catch (Exception ignored) { }
    }

    static void refresh(Context c) {
        MeshService s = me;
        if (s == null) return;
        try {
            ((android.app.NotificationManager) c.getSystemService(NOTIFICATION_SERVICE)).notify(Alerts.ID_RUN, s.build());
        } catch (Exception ignored) { }
    }

    @Override public void onCreate() { super.onCreate(); me = this; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Mesh m = Mesh.get(this);
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(Alerts.ID_RUN, build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
            else startForeground(Alerts.ID_RUN, build());
        } catch (Exception e) {
            // Android 14 refuses without the Bluetooth permissions: the app asks for them and starts again
            android.util.Log.w("Tirs", "foreground", e);
            m.status = "perms";
            m.changed();
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!m.joined() || !m.wantsRunning()) { stopSelf(); return START_NOT_STICKY; }
        m.startBle();
        return START_STICKY;
    }

    @SuppressWarnings("deprecation")
    private Notification build() {
        Mesh m = Mesh.get(this);
        int near = m.nearCount();
        String title, text;
        switch (m.status) {
            case "btoff": title = "הבלוטות' כבוי"; text = "טיר'ס לא מעבירה הודעות עד שמדליקים אותו"; break;
            case "perms": title = "חסרה הרשאה"; text = "פותחים את טיר'ס כדי לאשר"; break;
            case "nobt": title = "אין בלוטות' בטלפון הזה"; text = ""; break;
            default:
                title = "טיר'ס פעילה";
                text = near == 0 ? "מחפשת טלפונים בסביבה" : near == 1 ? "טלפון אחד בסביבה" : near + " טלפונים בסביבה";
        }
        return Alerts.builder(this, Alerts.CH_RUN).setContentTitle(title).setContentText(text).setOngoing(true)
            .setOnlyAlertOnce(true).setShowWhen(false).build();
    }

    @Override
    public void onDestroy() {
        me = null;
        Mesh.get(this).stopBle();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
