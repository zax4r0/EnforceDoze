package com.akylas.enforcedoze;

import android.content.SharedPreferences;
import androidx.preference.PreferenceManager;

import java.util.ArrayList;

public class DozeTunableHandler {
    private static DozeTunableHandler single_instance = null;

    public static synchronized DozeTunableHandler getInstance() {
        if (single_instance == null) {
            single_instance = new DozeTunableHandler();
        }
        single_instance.loadTunables();
        return single_instance;
    }

    public static String TAG = "EnforceDoze";

    private long LIGHT_IDLE_AFTER_INACTIVE_TIMEOUT = 5 * 60 * 1000L;
    private long LIGHT_PRE_IDLE_TIMEOUT = 10 * 60 * 1000L;
    private long LIGHT_IDLE_TIMEOUT = 5 * 60 * 1000L;
    private float LIGHT_IDLE_FACTOR = 2f;
    private long LIGHT_MAX_IDLE_TIMEOUT = 15 * 60 * 1000L;
    private long LIGHT_IDLE_MAINTENANCE_MIN_BUDGET = 1 * 60 * 1000L;
    private long LIGHT_IDLE_MAINTENANCE_MAX_BUDGET = 5 * 60 * 1000L;
    private long MIN_LIGHT_MAINTENANCE_TIME = 5 * 1000L;
    private long MIN_DEEP_MAINTENANCE_TIME = 30 * 1000L;
    private long INACTIVE_TIMEOUT = 30 * 60 * 1000L;
    private long SENSING_TIMEOUT = 4 * 60 * 1000L;
    private long LOCATING_TIMEOUT = 30 * 1000L;
    private float LOCATION_ACCURACY = 20f;
    private long MOTION_INACTIVE_TIMEOUT = 10 * 60 * 1000L;
    private long IDLE_AFTER_INACTIVE_TIMEOUT = 30 * 60 * 1000L;
    private long IDLE_PENDING_TIMEOUT = 5 * 60 * 1000L;
    private long MAX_IDLE_PENDING_TIMEOUT = 10 * 60 * 1000L;
    private float IDLE_PENDING_FACTOR = 2f;
    private long IDLE_TIMEOUT = 60 * 60 * 1000L;
    private long MAX_IDLE_TIMEOUT = 6 * 60 * 60 * 1000L;
    private float IDLE_FACTOR = 2f;
    private long MIN_TIME_TO_ALARM = 60 * 60 * 1000L;
    private long MAX_TEMP_APP_WHITELIST_DURATION = 5 * 60 * 1000L;
    private long MMS_TEMP_APP_WHITELIST_DURATION = 60 * 1000L;
    private long SMS_TEMP_APP_WHITELIST_DURATION = 20 * 1000L;
    private long NOTIFICATION_WHITELIST_DURATION = 20 * 1000L;

    public void loadTunables() {
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(MyApplication.getAppContext());
        LIGHT_IDLE_AFTER_INACTIVE_TIMEOUT = parseLong(preferences, DozeTunableConstants.KEY_LIGHT_IDLE_AFTER_INACTIVE_TIMEOUT, 300000L);
        LIGHT_PRE_IDLE_TIMEOUT = parseLong(preferences, DozeTunableConstants.KEY_LIGHT_PRE_IDLE_TIMEOUT, 600000L);
        LIGHT_IDLE_TIMEOUT = parseLong(preferences, DozeTunableConstants.KEY_LIGHT_IDLE_TIMEOUT, 300000L);
        LIGHT_IDLE_FACTOR = parseFloat(preferences, DozeTunableConstants.KEY_LIGHT_IDLE_FACTOR, 2f);
        LIGHT_MAX_IDLE_TIMEOUT = parseLong(preferences, DozeTunableConstants.KEY_LIGHT_MAX_IDLE_TIMEOUT, 900000L);
        LIGHT_IDLE_MAINTENANCE_MIN_BUDGET = parseLong(preferences, DozeTunableConstants.KEY_LIGHT_IDLE_MAINTENANCE_MIN_BUDGET, 60000L);
        LIGHT_IDLE_MAINTENANCE_MAX_BUDGET = parseLong(preferences, DozeTunableConstants.KEY_LIGHT_IDLE_MAINTENANCE_MAX_BUDGET, 300000L);
        MIN_LIGHT_MAINTENANCE_TIME = parseLong(preferences, DozeTunableConstants.KEY_MIN_LIGHT_MAINTENANCE_TIME, 5000L);
        MIN_DEEP_MAINTENANCE_TIME = parseLong(preferences, DozeTunableConstants.KEY_MIN_DEEP_MAINTENANCE_TIME, 30000L);
        INACTIVE_TIMEOUT = parseLong(preferences, DozeTunableConstants.KEY_INACTIVE_TIMEOUT, 1800000L);
        SENSING_TIMEOUT = parseLong(preferences, DozeTunableConstants.KEY_SENSING_TIMEOUT, 240000L);
        LOCATING_TIMEOUT = parseLong(preferences, DozeTunableConstants.KEY_LOCATING_TIMEOUT, 30000L);
        LOCATION_ACCURACY = parseFloat(preferences, DozeTunableConstants.KEY_LOCATION_ACCURACY, 20f);
        MOTION_INACTIVE_TIMEOUT = parseLong(preferences, DozeTunableConstants.KEY_MOTION_INACTIVE_TIMEOUT, 600000L);
        IDLE_AFTER_INACTIVE_TIMEOUT = parseLong(preferences, DozeTunableConstants.KEY_IDLE_AFTER_INACTIVE_TIMEOUT, 1800000L);
        IDLE_PENDING_TIMEOUT = parseLong(preferences, DozeTunableConstants.KEY_IDLE_PENDING_TIMEOUT, 300000L);
        MAX_IDLE_PENDING_TIMEOUT = parseLong(preferences, DozeTunableConstants.KEY_MAX_IDLE_PENDING_TIMEOUT, 600000L);
        IDLE_PENDING_FACTOR = parseFloat(preferences, DozeTunableConstants.KEY_IDLE_PENDING_FACTOR, 2f);
        IDLE_TIMEOUT = parseLong(preferences, DozeTunableConstants.KEY_IDLE_TIMEOUT, 3600000L);
        MAX_IDLE_TIMEOUT = parseLong(preferences, DozeTunableConstants.KEY_MAX_IDLE_TIMEOUT, 21600000L);
        IDLE_FACTOR = parseFloat(preferences, DozeTunableConstants.KEY_IDLE_FACTOR, 2f);
        MIN_TIME_TO_ALARM = parseLong(preferences, DozeTunableConstants.KEY_MIN_TIME_TO_ALARM, 3600000L);
        MAX_TEMP_APP_WHITELIST_DURATION = parseLong(preferences, DozeTunableConstants.KEY_MAX_TEMP_APP_WHITELIST_DURATION, 300000L);
        MMS_TEMP_APP_WHITELIST_DURATION = parseLong(preferences, DozeTunableConstants.KEY_MMS_TEMP_APP_WHITELIST_DURATION, 60000L);
        SMS_TEMP_APP_WHITELIST_DURATION = parseLong(preferences, DozeTunableConstants.KEY_SMS_TEMP_APP_WHITELIST_DURATION, 20000L);
        NOTIFICATION_WHITELIST_DURATION = parseLong(preferences, DozeTunableConstants.KEY_NOTIFICATION_WHITELIST_DURATION, 20000L);
    }

    private static long parseLong(SharedPreferences prefs, String key, long fallback) {
        try {
            return Long.parseLong(prefs.getString(key, String.valueOf(fallback)));
        } catch (Exception e) {
            return fallback;
        }
    }

    private static float parseFloat(SharedPreferences prefs, String key, float fallback) {
        try {
            return Float.parseFloat(prefs.getString(key, String.valueOf(fallback)));
        } catch (Exception e) {
            return fallback;
        }
    }

    public String getTunableString() {
        return buildTunableString(
                LIGHT_IDLE_AFTER_INACTIVE_TIMEOUT, LIGHT_PRE_IDLE_TIMEOUT, LIGHT_IDLE_TIMEOUT,
                LIGHT_IDLE_FACTOR, LIGHT_MAX_IDLE_TIMEOUT, LIGHT_IDLE_MAINTENANCE_MIN_BUDGET,
                LIGHT_IDLE_MAINTENANCE_MAX_BUDGET, MIN_LIGHT_MAINTENANCE_TIME, MIN_DEEP_MAINTENANCE_TIME,
                INACTIVE_TIMEOUT, SENSING_TIMEOUT, LOCATING_TIMEOUT, LOCATION_ACCURACY,
                MOTION_INACTIVE_TIMEOUT, IDLE_AFTER_INACTIVE_TIMEOUT, IDLE_PENDING_TIMEOUT,
                MAX_IDLE_PENDING_TIMEOUT, IDLE_PENDING_FACTOR, IDLE_TIMEOUT, MAX_IDLE_TIMEOUT,
                IDLE_FACTOR, MIN_TIME_TO_ALARM, MAX_TEMP_APP_WHITELIST_DURATION,
                MMS_TEMP_APP_WHITELIST_DURATION, SMS_TEMP_APP_WHITELIST_DURATION,
                NOTIFICATION_WHITELIST_DURATION
        );
    }

    public static String buildTunableString(
            long lightAfterInactiveTo, long lightPreIdleTo, long lightIdleTo, float lightIdleFactor,
            long lightMaxIdleTo, long lightMaintMin, long lightMaintMax, long minLightMaint,
            long minDeepMaint, long inactiveTo, long sensingTo, long locatingTo, float locationAccuracy,
            long motionInactiveTo, long idleAfterInactiveTo, long idlePendingTo, long maxIdlePendingTo,
            float idlePendingFactor, long idleTo, long maxIdleTo, float idleFactor, long minTimeToAlarm,
            long maxTempWhitelist, long mmsWhitelist, long smsWhitelist, long notifWhitelist
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append(DozeTunableConstants.KEY_LIGHT_IDLE_AFTER_INACTIVE_TIMEOUT).append("=").append(lightAfterInactiveTo).append(",");
        sb.append(DozeTunableConstants.KEY_LIGHT_PRE_IDLE_TIMEOUT).append("=").append(lightPreIdleTo).append(",");
        sb.append(DozeTunableConstants.KEY_LIGHT_IDLE_TIMEOUT).append("=").append(lightIdleTo).append(",");
        sb.append(DozeTunableConstants.KEY_LIGHT_IDLE_FACTOR).append("=").append(lightIdleFactor).append(",");
        sb.append(DozeTunableConstants.KEY_LIGHT_MAX_IDLE_TIMEOUT).append("=").append(lightMaxIdleTo).append(",");
        sb.append(DozeTunableConstants.KEY_LIGHT_IDLE_MAINTENANCE_MIN_BUDGET).append("=").append(lightMaintMin).append(",");
        sb.append(DozeTunableConstants.KEY_LIGHT_IDLE_MAINTENANCE_MAX_BUDGET).append("=").append(lightMaintMax).append(",");
        sb.append(DozeTunableConstants.KEY_MIN_LIGHT_MAINTENANCE_TIME).append("=").append(minLightMaint).append(",");
        sb.append(DozeTunableConstants.KEY_MIN_DEEP_MAINTENANCE_TIME).append("=").append(minDeepMaint).append(",");
        sb.append(DozeTunableConstants.KEY_INACTIVE_TIMEOUT).append("=").append(inactiveTo).append(",");
        sb.append(DozeTunableConstants.KEY_SENSING_TIMEOUT).append("=").append(sensingTo).append(",");
        sb.append(DozeTunableConstants.KEY_LOCATING_TIMEOUT).append("=").append(locatingTo).append(",");
        sb.append(DozeTunableConstants.KEY_LOCATION_ACCURACY).append("=").append(locationAccuracy).append(",");
        sb.append(DozeTunableConstants.KEY_MOTION_INACTIVE_TIMEOUT).append("=").append(motionInactiveTo).append(",");
        sb.append(DozeTunableConstants.KEY_IDLE_AFTER_INACTIVE_TIMEOUT).append("=").append(idleAfterInactiveTo).append(",");
        sb.append(DozeTunableConstants.KEY_IDLE_PENDING_TIMEOUT).append("=").append(idlePendingTo).append(",");
        sb.append(DozeTunableConstants.KEY_MAX_IDLE_PENDING_TIMEOUT).append("=").append(maxIdlePendingTo).append(",");
        sb.append(DozeTunableConstants.KEY_IDLE_PENDING_FACTOR).append("=").append(idlePendingFactor).append(",");
        sb.append(DozeTunableConstants.KEY_IDLE_TIMEOUT).append("=").append(idleTo).append(",");
        sb.append(DozeTunableConstants.KEY_MAX_IDLE_TIMEOUT).append("=").append(maxIdleTo).append(",");
        sb.append(DozeTunableConstants.KEY_IDLE_FACTOR).append("=").append(idleFactor).append(",");
        sb.append(DozeTunableConstants.KEY_MIN_TIME_TO_ALARM).append("=").append(minTimeToAlarm).append(",");
        sb.append(DozeTunableConstants.KEY_MAX_TEMP_APP_WHITELIST_DURATION).append("=").append(maxTempWhitelist).append(",");
        sb.append(DozeTunableConstants.KEY_MMS_TEMP_APP_WHITELIST_DURATION).append("=").append(mmsWhitelist).append(",");
        sb.append(DozeTunableConstants.KEY_SMS_TEMP_APP_WHITELIST_DURATION).append("=").append(smsWhitelist).append(",");
        sb.append(DozeTunableConstants.KEY_NOTIFICATION_WHITELIST_DURATION).append("=").append(notifWhitelist);
        return sb.toString();
    }

    /**
     * Generates Android 14–18 `device_config put device_idle <key> <value>` commands.
     */
    public ArrayList<String> getCommandsList() {
        return buildDeviceConfigCommands(getTunableString());
    }

    public static ArrayList<String> buildDeviceConfigCommands(String tunableString) {
        ArrayList<String> commands = new ArrayList<>();
        final String prefix = "device_config put device_idle ";
        for (String pair : tunableString.split(",")) {
            String[] kv = pair.split("=");
            if (kv.length == 2) {
                commands.add(prefix + kv[0].trim() + " " + kv[1].trim());
            }
        }
        return commands;
    }
}
