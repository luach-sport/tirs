package com.luachsport.tirs;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.Build;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONObject;

/**
 * Notifications: the quiet one of the background service; one per chat for new messages (with "mark as read" and
 * replying right from the notification); the app's update (progress while it arrives, then "ready to install").
 */
final class Alerts {
    static final String CH_RUN = "run", CH_NEW = "new", CH_UPD = "upd";
    static final int ID_RUN = 1, ID_UPDATE = 5, ID_UPDATE_PROGRESS = 6;
    static final String EXTRA_CHAT = "tirs_chat", REPLY_KEY = "tirs_reply";

    /** chat → the last lines shown in its notification (cleared when the chat is read). */
    private static final Map<String, ArrayList<String>> lines = new HashMap<>();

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
            n.setDescription("כל הודעה חדשה: פרטית, בקבוצה ובצ'אט של הישיבה");
            nm.createNotificationChannel(n);
        }
        if (nm.getNotificationChannel(CH_UPD) == null) {
            NotificationChannel u = new NotificationChannel(CH_UPD, "עדכוני האפליקציה", NotificationManager.IMPORTANCE_DEFAULT);
            u.setDescription("גרסה חדשה מגיעה ומוכנה להתקנה");
            nm.createNotificationChannel(u);
        }
    }

    private static NotificationManager nm(Context c) { return (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE); }

    private static PendingIntent openApp(Context c, String chat) {
        Intent open = new Intent(c, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (chat != null) open.putExtra(EXTRA_CHAT, chat);
        return PendingIntent.getActivity(c, chat == null ? 0 : 100 + (chat.hashCode() & 0xFFFF), open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    @SuppressWarnings("deprecation")
    static Notification.Builder builder(Context c, String ch) {
        channels(c);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, ch) : new Notification.Builder(c);
        b.setSmallIcon(R.drawable.ic_stat_tirs).setColor(0xFF1F4E8C).setContentIntent(openApp(c, null));
        return b;
    }

    // ---------------------------------------------------------------------------------------------------
    // new messages
    // ---------------------------------------------------------------------------------------------------
    static int chatId(String chat) { return 1000 + (chat.hashCode() & 0x7FFF); }

    /** New envelopes from another phone: one notification per chat, with its last lines. */
    static void arrived(Context c, Mesh m, List<Env> fresh) {
        Node node = m.node;
        if (node == null) return;
        String me = node.id();
        Map<String, Boolean> touched = new HashMap<>();
        for (Env e : fresh) {
            if (me.equals(e.a) || node.store.isBanned(e.a)) continue;
            if (!"post".equals(e.y) && !"dm".equals(e.y) && !"gm".equals(e.y)) continue;
            String chat = node.chatOf(e);
            if (chat == null) continue;
            if (chat.startsWith("g:")) { Node.Group g = node.groups().get(chat.substring(2)); if (g == null || !g.members.contains(me)) continue; }
            JSONObject x = node.decode(e);
            if (x == null) continue;
            String text = x.optString("x");
            if (text.isEmpty() && x.optBoolean("img")) text = "📷 תמונה";
            if (text.length() > 140) text = text.substring(0, 140) + "…";
            boolean mention = node.mentionsMe(x);
            String line = (chat.equals(e.a) ? "" : node.nameOf(e.a) + ": ") + text;
            synchronized (lines) {
                ArrayList<String> l = lines.get(chat);
                if (l == null) { l = new ArrayList<>(); lines.put(chat, l); }
                l.add(line);
                while (l.size() > 7) l.remove(0);
            }
            Boolean was = touched.get(chat);
            touched.put(chat, (was != null && was) || mention);
        }
        if (MainActivity.visible) { synchronized (lines) { for (String chat : touched.keySet()) lines.remove(chat); } return; }
        for (Map.Entry<String, Boolean> t : touched.entrySet()) showChat(c, node, t.getKey(), t.getValue(), true);
    }

    /** Draws a chat's notification. alert=false after replying from it (no sound, just the new state). */
    @SuppressWarnings("deprecation")
    static void showChat(Context c, Node node, String chat, boolean mention, boolean alert) {
        List<String> l;
        synchronized (lines) { ArrayList<String> x = lines.get(chat); l = x == null ? new ArrayList<>() : new ArrayList<>(x); }
        if (l.isEmpty()) return;
        String title = (mention ? "@ תייגו אותך · " : "") + node.chatTitle(chat);
        Notification.InboxStyle style = new Notification.InboxStyle().setBigContentTitle(title);
        for (String s : l) style.addLine(s);
        if (l.size() > 1) style.setSummaryText(l.size() + " הודעות חדשות");
        Notification.Builder b = builder(c, CH_NEW).setContentTitle(title).setContentText(l.get(l.size() - 1)).setStyle(style)
            .setContentIntent(openApp(c, chat)).setAutoCancel(true).setShowWhen(true).setOnlyAlertOnce(!alert).setNumber(l.size());
        if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_HIGH).setDefaults(alert ? Notification.DEFAULT_ALL : 0);
        int req = chatId(chat);
        Intent read = new Intent(c, NotifReceiver.class).setAction(NotifReceiver.READ).putExtra(EXTRA_CHAT, chat);
        PendingIntent readPi = PendingIntent.getBroadcast(c, req, read, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        b.addAction(new Notification.Action.Builder(Icon.createWithResource(c, R.drawable.ic_stat_tirs), "סימון כנקרא", readPi).build());
        if (Build.VERSION.SDK_INT >= 24 && !node.store.isBanned(node.id())) {
            Intent reply = new Intent(c, NotifReceiver.class).setAction(NotifReceiver.REPLY).putExtra(EXTRA_CHAT, chat);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            PendingIntent replyPi = PendingIntent.getBroadcast(c, req + 50_000, reply, flags);
            RemoteInput ri = new RemoteInput.Builder(REPLY_KEY).setLabel("תשובה…").build();
            b.addAction(new Notification.Action.Builder(Icon.createWithResource(c, R.drawable.ic_stat_tirs), "תשובה", replyPi).addRemoteInput(ri).build());
        }
        try { nm(c).notify(chatId(chat), b.build()); } catch (Exception ignored) { }
    }

    /** After replying from the notification: add my line, keep the notification without sound. */
    static void replied(Context c, Node node, String chat, String text) {
        synchronized (lines) {
            ArrayList<String> l = lines.get(chat);
            if (l == null) { l = new ArrayList<>(); lines.put(chat, l); }
            l.add("אני: " + text);
        }
        showChat(c, node, chat, false, false);
    }

    static void clearChat(Context c, String chat) {
        synchronized (lines) { lines.remove(chat); }
        try { nm(c).cancel(chatId(chat)); } catch (Exception ignored) { }
    }

    static void clearNew(Context c) {
        List<String> chats;
        synchronized (lines) { chats = new ArrayList<>(lines.keySet()); lines.clear(); }
        for (String chat : chats) { try { nm(c).cancel(chatId(chat)); } catch (Exception ignored) { } }
    }

    // ---------------------------------------------------------------------------------------------------
    // the app's update
    // ---------------------------------------------------------------------------------------------------
    private static int lastPct = -1;

    /** A new version is arriving over Bluetooth: a quiet notification with a progress bar. */
    static void updateProgress(Context c, int version, int pct) {
        if (pct == lastPct) return;
        lastPct = pct;
        try {
            Notification.Builder b = builder(c, CH_UPD).setContentTitle("מקבל גרסה חדשה של טיר'ס")
                .setContentText(pct + "% · עובר בבלוטות' מטלפונים בסביבה").setProgress(100, pct, false)
                .setOnlyAlertOnce(true).setShowWhen(false);
            nm(c).notify(ID_UPDATE_PROGRESS, b.build());
        } catch (Exception ignored) { }
    }

    /** A newer version arrived (from the internet or from another phone) and was checked. */
    @SuppressWarnings("deprecation")
    static void updateReady(Context c, int version) {
        lastPct = -1;
        try {
            nm(c).cancel(ID_UPDATE_PROGRESS);
            Notification.Builder b = builder(c, CH_UPD).setContentTitle("עדכון חדש לטיר'ס מוכן להתקנה")
                .setContentText("הגרסה החדשה הגיעה במלואה ונבדקה. לחיצה להתקנה").setAutoCancel(true);
            if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_HIGH).setDefaults(Notification.DEFAULT_ALL);
            nm(c).notify(ID_UPDATE, b.build());
        } catch (Exception ignored) { }
    }
}
