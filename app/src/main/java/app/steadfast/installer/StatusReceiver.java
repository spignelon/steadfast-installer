package app.steadfast.installer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Hears how the installation went. Not exported: only Android, on our behalf, can reach it. */
public class StatusReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (MainActivity.current != null) MainActivity.current.onInstallStatus(intent);
    }
}
