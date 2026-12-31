package com.akylas.enforcedoze;

import static com.akylas.enforcedoze.Utils.logToLogcat;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class SettingsChangeReceiver extends BroadcastReceiver {
    public static final String TAG = "EnforceDoze";

    @Override
    public void onReceive(Context context, Intent intent) {
        final String settingName = intent.getStringExtra("settingName");
        final String settingValue = intent.getStringExtra("settingValue");
        logToLogcat(TAG, "CHANGE_SETTING received: " + settingName + "=" + settingValue);

        if (settingName != null && settingValue != null && Utils.doesSettingExist(settingName)) {
            if (Utils.isSettingBool(settingName)) {
                Utils.updateSettingBool(context, settingName, Boolean.parseBoolean(settingValue));
            } else {
                try {
                    Utils.updateSettingInt(context, settingName, Integer.parseInt(settingValue));
                } catch (NumberFormatException e) {
                    logToLogcat(TAG, "Invalid integer for " + settingName + ": " + settingValue);
                    return;
                }
            }
            AppEventBus.INSTANCE.emit(AppEventBus.Event.ReloadSettings.INSTANCE);
        }
    }
}
