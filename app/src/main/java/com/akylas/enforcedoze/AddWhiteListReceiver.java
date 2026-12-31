package com.akylas.enforcedoze;

import static com.akylas.enforcedoze.Utils.logToLogcat;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AddWhiteListReceiver extends BroadcastReceiver {
    public static final String TAG = "EnforceDoze";

    @Override
    public void onReceive(Context context, Intent intent) {
        final String packageName = intent.getStringExtra("packageName");
        logToLogcat(TAG, "ADD_WHITELIST received: " + packageName);
        if (packageName != null && !packageName.trim().isEmpty()) {
            PrivilegeExecutor.INSTANCE.execAsync(
                    context.getApplicationContext(),
                    "cmd deviceidle whitelist +" + packageName.trim() + " || dumpsys deviceidle whitelist +" + packageName.trim(),
                    false,
                    null
            );
        }
    }
}
