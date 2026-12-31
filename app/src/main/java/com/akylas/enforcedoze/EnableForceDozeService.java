package com.akylas.enforcedoze;

import static com.akylas.enforcedoze.Utils.logToLogcat;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import androidx.preference.PreferenceManager;

public class EnableForceDozeService extends BroadcastReceiver {
    public static final String TAG = "EnforceDoze";

    @Override
    public void onReceive(Context context, Intent intent) {
        logToLogcat(TAG, "ENABLE_FORCEDOZE broadcast received");
        PreferenceManager.getDefaultSharedPreferences(context).edit().putBoolean("serviceEnabled", true).apply();
        Utils.startForceDozeService(context);
    }
}
