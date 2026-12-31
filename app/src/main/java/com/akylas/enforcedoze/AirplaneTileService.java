package com.akylas.enforcedoze;

import static com.akylas.enforcedoze.Utils.logToLogcat;

import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import androidx.annotation.RequiresApi;
import androidx.preference.PreferenceManager;

@RequiresApi(api = Build.VERSION_CODES.N)
public class AirplaneTileService extends TileService {
    private static final String TAG = "AirplaneTileService";
    private SharedPreferences settings;

    @Override
    public void onTileAdded() {
        super.onTileAdded();
        settings = PreferenceManager.getDefaultSharedPreferences(getApplicationContext());
        updateTileState(settings.getBoolean("turnOnAirplaneInDoze", false));
    }

    @Override
    public void onStartListening() {
        super.onStartListening();
        settings = PreferenceManager.getDefaultSharedPreferences(getApplicationContext());
        updateTileState(settings.getBoolean("turnOnAirplaneInDoze", false));
    }

    @Override
    public void onClick() {
        super.onClick();
        settings = PreferenceManager.getDefaultSharedPreferences(getApplicationContext());
        boolean newValue = !settings.getBoolean("turnOnAirplaneInDoze", false);
        logToLogcat(TAG, (newValue ? "Enabling" : "Disabling") + " airplane mode in Doze");
        settings.edit().putBoolean("turnOnAirplaneInDoze", newValue).apply();
        updateTileState(newValue);
        AppEventBus.INSTANCE.emit(AppEventBus.Event.ReloadSettings.INSTANCE);
    }

    private void updateTileState(final boolean active) {
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            Tile tile = getQsTile();
            if (tile != null) {
                tile.setLabel(getString(R.string.airplane_tile_label));
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.setSubtitle(active ? getString(R.string.tile_subtitle_on) : getString(R.string.tile_subtitle_off));
                }
                tile.setState(active ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
                tile.updateTile();
            }
        }, 120);
    }
}
