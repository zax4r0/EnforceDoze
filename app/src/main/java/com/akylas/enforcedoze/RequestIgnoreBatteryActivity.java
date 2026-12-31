package com.akylas.enforcedoze;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

public class RequestIgnoreBatteryActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ActivityResultLauncher<Intent> launcher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    boolean ignored = false;
                    PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                    if (pm != null) {
                        ignored = pm.isIgnoringBatteryOptimizations(getPackageName());
                    }
                    AppEventBus.INSTANCE.emit(new AppEventBus.Event.IgnoreBatteryResult(ignored));
                    finish();
                });

        Intent requestIntent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
        requestIntent.setData(Uri.parse("package:" + getPackageName()));
        launcher.launch(requestIntent);
    }
}
