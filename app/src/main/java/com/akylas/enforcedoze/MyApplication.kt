package com.akylas.enforcedoze

import android.app.Application
import android.content.Context

class MyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        appContext = applicationContext
        // Apply device-tailored safe defaults on first run (e.g., Pixel screen-off fingerprint safety)
        DeviceProfileEngine.applyDefaultsIfFirstRun(applicationContext)
        // Initialize direct Porter SDK observation
        PorterController.init(applicationContext)
    }

    companion object {
        private lateinit var appContext: Context

        @JvmStatic
        fun getAppContext(): Context = appContext
    }
}
