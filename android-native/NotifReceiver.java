package com.luachsport.tirs;

import android.app.RemoteInput;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;

/** The buttons of a message notification: "סימון כנקרא", and "תשובה" typed right inside the notification. */
public class NotifReceiver extends BroadcastReceiver {
    static final String READ = "com.luachsport.tirs.READ", REPLY = "com.luachsport.tirs.REPLY";

    @Override
    public void onReceive(Context c, Intent i) {
        String chat = i.getStringExtra(Alerts.EXTRA_CHAT);
        if (chat == null) return;
        Mesh m = Mesh.get(c);
        PendingResult pr = goAsync();
        m.h.post(() -> {
            try {
                if (READ.equals(i.getAction())) {
                    m.read(chat, System.currentTimeMillis());
                    Alerts.clearChat(c, chat);
                } else if (REPLY.equals(i.getAction()) && Build.VERSION.SDK_INT >= 24) {
                    Bundle b = RemoteInput.getResultsFromIntent(i);
                    CharSequence text = b == null ? null : b.getCharSequence(Alerts.REPLY_KEY);
                    if (text != null && text.toString().trim().length() > 0 && m.node != null) {
                        m.node.send(chat, text.toString().trim(), null, null);
                        m.read(chat, System.currentTimeMillis());
                        Alerts.replied(c, m.node, chat, text.toString().trim());
                        m.changed();
                    }
                }
            } catch (Exception e) { android.util.Log.w("Tirs", "notification action", e); }
            finally { pr.finish(); }
        });
    }
}
