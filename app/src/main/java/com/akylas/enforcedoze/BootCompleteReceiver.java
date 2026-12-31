package com.akylas.enforcedoze;

import static com.akylas.enforcedoze.Utils.logToLogcat;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import androidx.preference.PreferenceManager;

public class BootCompleteReceiver extends BroadcastReceiver {
    public static final String TAG = "EnforceDoze";

    @Override
    public void onReceive(Context context, Intent intent) {
        boolean isServiceEnabled = PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean("serviceEnabled", false);
        logToLogcat(TAG, "Received BOOT_COMPLETED, isServiceEnabled=" + isServiceEnabled);
        if (isServiceEnabled) {
            Utils.startForceDozeService(context);
        } else {
            Utils.stopForceDozeService(context);
        }
        Utils.scheduleNextCustomDozePeriodBoundary(context);
    }
}
