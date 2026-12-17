package com.luachsport.tirs;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

/** The app's screen (the web app inside). Knows whether it is visible, so alerts only show when it isn't. */
public class MainActivity extends BridgeActivity {
    static volatile boolean visible = false;
    /** The chat a notification asked to open (the screen takes it with MeshPlugin.takeChat). */
    static volatile String pendingChat = null;

    private void takeIntent(android.content.Intent i) {
        String chat = i == null ? null : i.getStringExtra(Alerts.EXTRA_CHAT);
        if (chat != null) pendingChat = chat;
    }

    @Override
    protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        takeIntent(intent);
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(MeshPlugin.class);
        super.onCreate(savedInstanceState);
        takeIntent(getIntent());
    }

    @Override
    public void onStart() {
        super.onStart();
        visible = true;
    }

    @Override
    public void onStop() {
        super.onStop();
        visible = false;
    }
}
