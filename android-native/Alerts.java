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
    static final int ID_RUN = 1, ID_DM = 2, ID_POST = 3, ID_GROUP = 4, ID_UPDATE = 5;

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
        int dms = 0, groupMsgs = 0, posts = 0;
        String dmFrom = null, dmText = "", groupName = "", groupText = "", postFrom = null, postText = "";
        for (Env e : fresh) {
            if (m.node.store.isBanned(e.a) || me.equals(e.a)) continue;
            JSONObject x;
            switch (e.y) {
                case "dm":
                    if (!me.equals(e.o)) break;
                    dms++; dmFrom = e.a; x = m.node.decode(e); dmText = text(x);
                    break;
                case "gm": {
                    x = m.node.decode(e);
                    if (x == null) break;
                    String g = e.o.substring(1, e.o.indexOf(':'));
                    Node.Group gr = m.node.groups().get(g);
                    if (gr == null || !gr.members.contains(me)) break;
                    groupMsgs++; groupName = gr.name; groupText = text(x);
                    break;
                }
                case "post":
                    posts++; postFrom = e.a; x = m.node.decode(e); postText = text(x);
                    break;
                default: break;
            }
        }
        if (dms == 0 && posts == 0 && groupMsgs == 0) return;
        JSONArray people = m.names();
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (dms > 0) nm.notify(ID_DM, alert(c, dms == 1 ? nameOf(people, dmFrom) : dms + " הודעות פרטיות חדשות", dms == 1 ? dmText : "").build());
            if (groupMsgs > 0) nm.notify(ID_GROUP, alert(c, groupMsgs == 1 ? groupName : groupMsgs + " הודעות חדשות בקבוצות", groupMsgs == 1 ? groupText : "").build());
            if (posts > 0) nm.notify(ID_POST, alert(c, posts == 1 ? nameOf(people, postFrom) + " בקבוצה של הישיבה" : posts + " הודעות חדשות בקבוצה של הישיבה", posts == 1 ? postText : "").build());
        } catch (Exception ignored) { }
    }

    private static String text(JSONObject x) {
        if (x == null) return "";
        String t = x.optString("x");
        if (t.isEmpty() && x.optBoolean("img")) t = "📷 תמונה";
        return t.length() > 120 ? t.substring(0, 120) + "…" : t;
    }

    @SuppressWarnings("deprecation")
    private static Notification.Builder alert(Context c, String title, String text) {
        Notification.Builder b = builder(c, CH_NEW).setContentTitle(title).setContentText(text).setAutoCancel(true).setShowWhen(true);
        if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_HIGH).setDefaults(Notification.DEFAULT_ALL);
        return b;
    }

    static String nameOf(JSONArray people, String id) {
        for (int i = 0; people != null && i < people.length(); i++) {
            JSONObject p = people.optJSONObject(i);
            if (p != null && p.optString("id").equals(id) && !p.optString("n").isEmpty()) return p.optString("n");
        }
        return "מישהו";
    }

    /** A newer version arrived (from the internet or from another phone) and was checked. */
    static void updateReady(Context c, int version) {
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            nm.notify(ID_UPDATE, alert(c, "עדכון חדש לטיר'ס", "הגרסה החדשה הגיעה ומוכנה להתקנה. לחיצה לפתיחה").build());
        } catch (Exception ignored) { }
    }

    static void clearNew(Context c) {
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            nm.cancel(ID_DM);
            nm.cancel(ID_POST);
            nm.cancel(ID_GROUP);
        } catch (Exception ignored) { }
    }
}
