package com.akylas.enforcedoze;

import static com.akylas.enforcedoze.Utils.logToLogcat;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class ReenterDoze extends BroadcastReceiver {
    public static final String TAG = "EnforceDoze";

    @Override
    public void onReceive(Context context, Intent intent) {
        logToLogcat(TAG, "Re-enter Doze broadcast received");
        AppEventBus.INSTANCE.emit(AppEventBus.Event.ReenterDoze.INSTANCE);
    }
}
