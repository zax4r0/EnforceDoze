package com.akylas.enforcedoze

enum class TunableCategory(val label: String) {
    LIGHT("Light Doze"),
    DEEP("Deep Doze"),
}

enum class TunableUnit {
    MILLISECONDS,
    MULTIPLIER,
    METERS,
}

data class DozeTunableSpec(
    val key: String,
    val category: TunableCategory,
    val humanTitle: String,
    val humanDescription: String,
    val defaultValue: String,
    val unit: TunableUnit,
) {
    fun formatHumanValue(raw: String): String {
        return when (unit) {
            TunableUnit.MULTIPLIER -> {
                val f = raw.toFloatOrNull() ?: defaultValue.toFloat()
                "${if (f % 1f == 0f) f.toInt().toString() else f.toString()}× multiplier"
            }

            TunableUnit.METERS -> "${raw.trim()} meters"
            TunableUnit.MILLISECONDS -> {
                val ms = raw.toLongOrNull() ?: defaultValue.toLong()
                val human = when {
                    ms >= 3_600_000L && ms % 3_600_000L == 0L -> "${ms / 3_600_000L} hr"
                    ms >= 60_000L && ms % 60_000L == 0L -> "${ms / 60_000L} min"
                    ms >= 1_000L && ms % 1_000L == 0L -> "${ms / 1_000L} sec"
                    else -> "$ms ms"
                }
                "$human ($ms ms)"
            }
        }
    }
}

/**
 * Plain-English catalog for all 26 Android Doze system tunables.
 */
object DozeTunablesCatalog {
    val all: List<DozeTunableSpec> = listOf(
        // Light Doze
        DozeTunableSpec(
            key = DozeTunableConstants.KEY_LIGHT_IDLE_AFTER_INACTIVE_TIMEOUT,
            category = TunableCategory.LIGHT,
            humanTitle = "Wait before Light Doze",
            humanDescription = "How long after your screen turns off Android waits before entering its first Light Doze cycle.",
            defaultValue = "300000",
            unit = TunableUnit.MILLISECONDS,
        ),
        DozeTunableSpec(
            key = DozeTunableConstants.KEY_LIGHT_PRE_IDLE_TIMEOUT,
            category = TunableCategory.LIGHT,
            humanTitle = "Grace period for running jobs",
            humanDescription = "Maximum time Android waits for active background jobs to finish before entering Light Doze.",
            defaultValue = "600000",
            unit = TunableUnit.MILLISECONDS,
        ),
        DozeTunableSpec(
            key = DozeTunableConstants.KEY_LIGHT_IDLE_TIMEOUT,
            category = TunableCategory.LIGHT,
            humanTitle = "First Light Doze sleep duration",
            humanDescription = "How long the first Light Doze sleep lasts before briefly waking up for a maintenance window.",
            defaultValue = "300000",
            unit = TunableUnit.MILLISECONDS,
        ),
        DozeTunableSpec(
            key = DozeTunableConstants.KEY_LIGHT_IDLE_FACTOR,
            category = TunableCategory.LIGHT,
            humanTitle = "Light Doze growth factor",
            humanDescription = "Multiplies the Light Doze sleep duration after each completed cycle (e.g. 2× doubles it each time).",
            defaultValue = "2",
            unit = TunableUnit.MULTIPLIER,
        ),
        DozeTunableSpec(
            key = DozeTunableConstants.KEY_LIGHT_MAX_IDLE_TIMEOUT,
            category = TunableCategory.LIGHT,
            humanTitle = "Maximum Light Doze sleep",
            humanDescription = "Upper cap on how long a single Light Doze sleep cycle can grow before a maintenance check.",
            defaultValue = "900000",
            unit = TunableUnit.MILLISECONDS,
        ),
        DozeTunableSpec(
            key = DozeTunableConstants.KEY_LIGHT_IDLE_MAINTENANCE_MIN_BUDGET,
            category = TunableCategory.LIGHT,
            humanTitle = "Minimum Light maintenance budget",
            humanDescription = "Shortest time budget granted to apps during a Light Doze maintenance window to sync and deliver alerts.",
            defaultValue = "60000",
            unit = TunableUnit.MILLISECONDS,
        ),
        DozeTunableSpec(
            key = DozeTunableConstants.KEY_LIGHT_IDLE_MAINTENANCE_MAX_BUDGET,
            category = TunableCategory.LIGHT,
            humanTitle = "Maximum Light maintenance budget",
            humanDescription = "Longest time budget a Light Doze maintenance window can accumulate if earlier windows finished early.",
            defaultValue = "300000",
            unit = TunableUnit.MILLISECONDS,
        ),
        DozeTunableSpec(
            key = DozeTunableConstants.KEY_MIN_LIGHT_MAINTENANCE_TIME,
            category = TunableCategory.LIGHT,
            humanTitle = "Minimum Light wake duration",
            humanDescription = "Keeps the phone briefly awake during Light maintenance so apps have enough time to react and schedule work.",
            defaultValue = "5000",
            unit = TunableUnit.MILLISECONDS,
        ),
        DozeTunableSpec(
            key = DozeTunableConstants.KEY_MIN_DEEP_MAINTENANCE_TIME,
            category = TunableCategory.LIGHT,
            humanTitle = "Minimum Deep wake duration",
            humanDescription = "Minimum time Android stays in a Deep Doze maintenance window so pending syncs and notifications can run.",
            defaultValue = "30000",
            unit = TunableUnit.MILLISECONDS,
        ),

        // Deep Doze
        DozeTunableSpec(
            key = DozeTunableConstants.KEY_INACTIVE_TIMEOUT,
            category = TunableCategory.DEEP,
            humanTitle = "Wait before checking motion",
            humanDescription = "How long after screen-off Android waits before polling motion sensors to see if the phone is stationary.",
            defaultValue = "1800000",
            unit = TunableUnit.MILLISECONDS,
        ),
        DozeTunableSpec(
            key = DozeTunableConstants.KEY_SENSING_TIMEOUT,
            category = TunableCategory.DEEP,
            humanTitle = "Motion sensor check timeout",
            humanDescription = "Maximum time spent waiting for the motion sensor to confirm the phone is still before resetting.",
            defaultValue = "240000",
            unit = TunableUnit.MILLISECONDS,
        ),
        DozeTunableSpec(
            key = DozeTunableConstants.KEY_LOCATING_TIMEOUT,
            category = TunableCategory.DEEP,
            humanTitle = "Location check timeout",
            humanDescription = "How long Android tries to get a location fix to verify the phone isn't traveling before Deep Doze.",
            defaultValue = "30000",
            unit = TunableUnit.MILLISECONDS,
        ),
        DozeTunableSpec(
            key = DozeTunableConstants.KEY_LOCATION_ACCURACY,
            category = TunableCategory.DEEP,
            humanTitle = "Required location accuracy",
            humanDescription = "Target accuracy radius (in meters) used during the pre-Doze location check.",
            defaultValue = "20",
            unit = TunableUnit.METERS,
        ),
        DozeTunableSpec(
            key = DozeTunableConstants.KEY_MOTION_INACTIVE_TIMEOUT,
            category = TunableCategory.DEEP,
            humanTitle = "Cooldown after motion detected",
            humanDescription = "After movement cancels Doze, Android waits this long before checking motion sensors again.",
            defaultValue = "600000",
            unit = TunableUnit.MILLISECONDS,
        ),
        DozeTunableSpec(
            key = DozeTunableConstants.KEY_IDLE_AFTER_INACTIVE_TIMEOUT,
            category = TunableCategory.DEEP,
            humanTitle = "Stationary wait before Deep Doze",
            humanDescription = "How long the device must remain still after the inactive timeout before entering full Deep Doze.",
            defaultValue = "1800000",
            unit = TunableUnit.MILLISECONDS,
        ),
        DozeTunableSpec(
            key = DozeTunableConstants.KEY_IDLE_PENDING_TIMEOUT,
            category = TunableCategory.DEEP,
            humanTitle = "Initial maintenance window length",
            humanDescription = "Starting length of the active maintenance period between Deep Doze sleep cycles.",
            defaultValue = "300000",
            unit = TunableUnit.MILLISECONDS,
        ),
        DozeTunableSpec(
            key = DozeTunableConstants.KEY_MAX_IDLE_PENDING_TIMEOUT,
            category = TunableCategory.DEEP,
            humanTitle = "Maximum maintenance window length",
            humanDescription = "Longest time Android allows a single Deep Doze maintenance window to stay open.",
            defaultValue = "600000",
            unit = TunableUnit.MILLISECONDS,
        ),
        DozeTunableSpec(
            key = DozeTunableConstants.KEY_IDLE_PENDING_FACTOR,
            category = TunableCategory.DEEP,
            humanTitle = "Maintenance window growth factor",
            humanDescription = "Multiplies the Deep Doze maintenance window duration after each sleep cycle.",
            defaultValue = "2",
            unit = TunableUnit.MULTIPLIER,
        ),
        DozeTunableSpec(
            key = DozeTunableConstants.KEY_IDLE_TIMEOUT,
            category = TunableCategory.DEEP,
            humanTitle = "First Deep Doze sleep duration",
            humanDescription = "How long the phone sleeps in Deep Doze before its first scheduled maintenance wake-up.",
            defaultValue = "3600000",
            unit = TunableUnit.MILLISECONDS,
        ),
        DozeTunableSpec(
            key = DozeTunableConstants.KEY_MAX_IDLE_TIMEOUT,
            category = TunableCategory.DEEP,
            humanTitle = "Maximum Deep Doze sleep",
            humanDescription = "Longest uninterrupted Deep Doze sleep cycle allowed (default is 6 hours).",
            defaultValue = "21600000",
            unit = TunableUnit.MILLISECONDS,
        ),
        DozeTunableSpec(
            key = DozeTunableConstants.KEY_IDLE_FACTOR,
            category = TunableCategory.DEEP,
            humanTitle = "Deep Doze sleep growth factor",
            humanDescription = "Multiplies the Deep Doze sleep length after each maintenance cycle until reaching the maximum.",
            defaultValue = "2",
            unit = TunableUnit.MULTIPLIER,
        ),
        DozeTunableSpec(
            key = DozeTunableConstants.KEY_MIN_TIME_TO_ALARM,
            category = TunableCategory.DEEP,
            humanTitle = "Minimum time before next alarm",
            humanDescription = "Android skips entering Deep Doze if an alarm is scheduled sooner than this duration.",
            defaultValue = "3600000",
            unit = TunableUnit.MILLISECONDS,
        ),
        DozeTunableSpec(
            key = DozeTunableConstants.KEY_MAX_TEMP_APP_WHITELIST_DURATION,
            category = TunableCategory.DEEP,
            humanTitle = "Max temporary app wake-up time",
            humanDescription = "Maximum time an app can temporarily wake up during Doze when it receives a high-priority push.",
            defaultValue = "300000",
            unit = TunableUnit.MILLISECONDS,
        ),
        DozeTunableSpec(
            key = DozeTunableConstants.KEY_MMS_TEMP_APP_WHITELIST_DURATION,
            category = TunableCategory.DEEP,
            humanTitle = "MMS temporary wake-up time",
            humanDescription = "How long your messaging app is allowed to stay awake during Doze to download an MMS.",
            defaultValue = "60000",
            unit = TunableUnit.MILLISECONDS,
        ),
        DozeTunableSpec(
            key = DozeTunableConstants.KEY_SMS_TEMP_APP_WHITELIST_DURATION,
            category = TunableCategory.DEEP,
            humanTitle = "SMS temporary wake-up time",
            humanDescription = "How long your messaging app is allowed to stay awake during Doze when receiving an SMS.",
            defaultValue = "20000",
            unit = TunableUnit.MILLISECONDS,
        ),
        DozeTunableSpec(
            key = DozeTunableConstants.KEY_NOTIFICATION_WHITELIST_DURATION,
            category = TunableCategory.DEEP,
            humanTitle = "Notification action wake-up time",
            humanDescription = "How long an app stays awake during Doze when handling an action triggered by a notification.",
            defaultValue = "20000",
            unit = TunableUnit.MILLISECONDS,
        ),
    )
}
