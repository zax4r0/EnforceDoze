package com.akylas.enforcedoze;

import static com.akylas.enforcedoze.Utils.logToLogcat;

import android.content.SharedPreferences;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import androidx.annotation.RequiresApi;
import androidx.preference.PreferenceManager;

@RequiresApi(api = Build.VERSION_CODES.N)
public class ForceDozeTileService extends TileService {
    private static final String TAG = "ForceDozeTileService";
    private SharedPreferences settings;

    @Override
    public void onTileAdded() {
        super.onTileAdded();
        syncTileWithAppState();
    }

    @Override
    public void onStartListening() {
        super.onStartListening();
        syncTileWithAppState();
    }

    @Override
    public void onClick() {
        super.onClick();
        settings = PreferenceManager.getDefaultSharedPreferences(getApplicationContext());
        boolean currentlyActive = settings.getBoolean("serviceEnabled", false) || ForceDozeService.Companion.isRunning();
        if (currentlyActive) {
            logToLogcat(TAG, "QuickTile disabling EnforceDoze");
            settings.edit().putBoolean("serviceEnabled", false).apply();
            Utils.stopForceDozeService(this);
            applyTileVisual(false);
        } else {
            logToLogcat(TAG, "QuickTile enabling EnforceDoze");
            settings.edit().putBoolean("serviceEnabled", true).apply();
            Utils.startForceDozeService(this);
            applyTileVisual(true);
        }
    }

    private void syncTileWithAppState() {
        settings = PreferenceManager.getDefaultSharedPreferences(getApplicationContext());
        boolean enabled = settings.getBoolean("serviceEnabled", false);
        applyTileVisual(enabled);
    }

    private void applyTileVisual(boolean active) {
        Tile tile = getQsTile();
        if (tile != null) {
            tile.setLabel(getString(R.string.tile_label));
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.setSubtitle(active ? getString(R.string.tile_subtitle_on) : getString(R.string.tile_subtitle_off));
            }
            tile.setState(active ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
            tile.updateTile();
        }
        AppEventBus.INSTANCE.emit(new AppEventBus.Event.ServiceStateChanged(active));
    }
}
