package com.luachsport.tirs;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

/** The app's screen (the web app inside). Knows whether it is visible, so alerts only show when it isn't. */
public class MainActivity extends BridgeActivity {
    static volatile boolean visible = false;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(MeshPlugin.class);
        super.onCreate(savedInstanceState);
    }

    @Override
    public void onStart() {
        super.onStart();
        visible = true;
        Alerts.clearNew(this);
    }

    @Override
    public void onStop() {
        super.onStop();
        visible = false;
    }
}
