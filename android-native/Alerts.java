package com.luachsport.tirs;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Notifications: the quiet one of the background service, and alerts for new private messages and posts. */
final class Alerts {
    static final String CH_RUN = "run", CH_NEW = "new";
    static final int ID_RUN = 1, ID_DM = 2, ID_POST = 3;

    static void channels(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CH_RUN) == null) {
            NotificationChannel r = new NotificationChannel(CH_RUN, "הרשת פעילה", NotificationManager.IMPORTANCE_LOW);
            r.setDescription("מופיעה כל זמן שהטלפון מעביר הודעות ברשת");
            r.setShowBadge(false);
            nm.createNotificationChannel(r);
        }
        if (nm.getNotificationChannel(CH_NEW) == null) {
            NotificationChannel n = new NotificationChannel(CH_NEW, "הודעות חדשות", NotificationManager.IMPORTANCE_HIGH);
            n.setDescription("הודעות פרטיות ופוסטים חדשים");
            nm.createNotificationChannel(n);
        }
    }

    @SuppressWarnings("deprecation")
    static Notification.Builder builder(Context c, String ch) {
        channels(c);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, ch) : new Notification.Builder(c);
        b.setSmallIcon(R.drawable.ic_stat_tirs).setColor(0xFF1F4E8C);
        Intent open = new Intent(c, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        b.setContentIntent(PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        return b;
    }

    @SuppressWarnings("deprecation")
    static void arrived(Context c, Mesh m, List<Env> fresh) {
        if (MainActivity.visible || m.node == null) return;
        String me = m.node.id();
        int dms = 0, posts = 0;
        String dmFrom = null, postFrom = null, dmText = "", postText = "";
        for (Env e : fresh) {
            if (m.node.store.isBanned(e.a)) continue;
            if ("dm".equals(e.y) && me.equals(e.o)) {
                dms++; dmFrom = e.a;
                JSONObject x = m.node.decode(e);
                dmText = x == null ? "" : x.optBoolean("img") && x.optString("x").isEmpty() ? "📷 תמונה" : x.optString("x");
            } else if ("post".equals(e.y) && !me.equals(e.a)) {
                posts++; postFrom = e.a;
                JSONObject x = m.node.decode(e);
                postText = x == null ? "" : x.optBoolean("img") && x.optString("x").isEmpty() ? "📷 תמונה" : x.optString("x");
            }
        }
        if (dms == 0 && posts == 0) return;
        JSONArray people = m.names();
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (dms > 0) {
                String t = dms == 1 ? "הודעה פרטית מ" + nameOf(people, dmFrom) : dms + " הודעות פרטיות חדשות";
                nm.notify(ID_DM, alert(c, t, dms == 1 ? clip(dmText) : "").build());
            }
            if (posts > 0) {
                String t = posts == 1 ? nameOf(people, postFrom) + " פרסם בפיד" : posts + " פוסטים חדשים בפיד";
                nm.notify(ID_POST, alert(c, t, posts == 1 ? clip(postText) : "").build());
            }
        } catch (Exception ignored) { }
    }

    @SuppressWarnings("deprecation")
    private static Notification.Builder alert(Context c, String title, String text) {
        Notification.Builder b = builder(c, CH_NEW).setContentTitle(title).setContentText(text).setAutoCancel(true).setShowWhen(true);
        if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_HIGH).setDefaults(Notification.DEFAULT_ALL);
        return b;
    }

    private static String clip(String s) { return s.length() > 120 ? s.substring(0, 120) + "…" : s; }

    static String nameOf(JSONArray people, String id) {
        for (int i = 0; people != null && i < people.length(); i++) {
            JSONObject p = people.optJSONObject(i);
            if (p != null && p.optString("id").equals(id) && !p.optString("n").isEmpty()) return p.optString("n");
        }
        return "מישהו";
    }

    static void clearNew(Context c) {
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            nm.cancel(ID_DM);
            nm.cancel(ID_POST);
        } catch (Exception ignored) { }
    }
}
