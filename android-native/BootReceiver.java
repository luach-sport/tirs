package com.luachsport.tirs;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** After the phone restarts (or the app is updated), the network keeps running without opening the app. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Mesh m = Mesh.get(c);
        if (m.joined() && m.wantsRunning() && Phone.blePermsOk(c)) MeshService.start(c);
    }
}
