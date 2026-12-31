package com.akylas.enforcedoze

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.preference.PreferenceManager
import java.util.Calendar
import java.util.LinkedHashSet

/**
 * Scheduling and window evaluation helpers for user-defined custom Doze periods.
 * Uses exact alarms when permitted (Android 12+ enforces [AlarmManager.canScheduleExactAlarms])
 * and falls back to inexact allow-while-idle alarms to avoid [SecurityException].
 */
internal object CustomDozeScheduleUtils {
    private const val CUSTOM_DOZE_PERIOD_REQUEST_CODE = 9012

    fun applyForceDozeSchedule(context: Context) {
        scheduleNextCustomDozePeriodBoundary(context)
        val shouldRunService = isInsideCustomDozePeriod(context)
        if (shouldRunService) {
            Utils.updateSettingBool(context, "serviceEnabled", true)
            Utils.startForceDozeService(context)
        } else {
            Utils.updateSettingBool(context, "serviceEnabled", false)
            Utils.stopForceDozeService(context)
        }
    }

    fun scheduleNextCustomDozePeriodBoundary(context: Context) {
        cancelCustomDozePeriodAlarm(context)
        if (!hasCustomDozePeriods(context)) return

        val delay = getMillisUntilNextCustomDozePeriodBoundary(context)
        if (delay < 0) return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = getCustomDozePeriodPendingIntent(context)
        val triggerAtMillis = System.currentTimeMillis() + delay
        try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        } catch (e: SecurityException) {
            // Exact alarm privilege can be revoked at runtime on Android 12+.
            Utils.logToLogcat("EnforceDoze", "Exact custom period alarm not allowed, using inexact alarm")
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    fun cancelCustomDozePeriodAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(getCustomDozePeriodPendingIntent(context))
    }

    fun hasCustomDozePeriods(context: Context): Boolean = getCustomDozePeriods(context).isNotEmpty()

    fun isInsideCustomDozePeriod(context: Context): Boolean {
        val customDozePeriods = getCustomDozePeriods(context)
        if (customDozePeriods.isEmpty()) return true
        val now = getCurrentMinuteOfDay()
        for (period in customDozePeriods) {
            val parsed = parseCustomDozePeriod(period) ?: continue
            val start = parsed[0]
            val end = parsed[1]
            if (start < end && now >= start && now < end) return true
            // Overnight windows wrap past midnight (e.g. 23:00-07:00).
            if (start > end && (now >= start || now < end)) return true
        }
        return false
    }

    fun parseCustomDozePeriod(period: String?): IntArray? {
        if (period == null) return null
        val parts = period.split("-")
        if (parts.size != 2) return null
        val start = parseCustomDozeTime(parts[0])
        val end = parseCustomDozeTime(parts[1])
        if (start < 0 || end < 0 || start == end) return null
        return intArrayOf(start, end)
    }

    private fun getCustomDozePeriodPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, CustomDozePeriodReceiver::class.java).apply {
            action = Utils.ACTION_CUSTOM_DOZE_PERIOD_BOUNDARY
            setPackage(context.packageName)
        }
        return PendingIntent.getBroadcast(
            context,
            CUSTOM_DOZE_PERIOD_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun getCustomDozePeriods(context: Context): Set<String> =
        PreferenceManager.getDefaultSharedPreferences(context)
            .getStringSet("customDozePeriods", LinkedHashSet()) ?: emptySet()

    private fun getMillisUntilNextCustomDozePeriodBoundary(context: Context): Long {
        val now = Calendar.getInstance()
        val nowMillis = now.timeInMillis
        var nextBoundaryMillis = Long.MAX_VALUE
        for (period in getCustomDozePeriods(context)) {
            val parsed = parseCustomDozePeriod(period) ?: continue
            nextBoundaryMillis = minOf(nextBoundaryMillis, getNextBoundaryMillis(now, parsed[0]))
            nextBoundaryMillis = minOf(nextBoundaryMillis, getNextBoundaryMillis(now, parsed[1]))
        }
        if (nextBoundaryMillis == Long.MAX_VALUE) return -1L
        return maxOf(1000L, nextBoundaryMillis - nowMillis)
    }

    private fun getNextBoundaryMillis(now: Calendar, minuteOfDay: Int): Long {
        val boundary = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, minuteOfDay / 60)
            set(Calendar.MINUTE, minuteOfDay % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (!after(now)) add(Calendar.DAY_OF_YEAR, 1)
        }
        return boundary.timeInMillis
    }

    private fun getCurrentMinuteOfDay(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    private fun parseCustomDozeTime(time: String): Int {
        val parts = time.split(":")
        if (parts.size != 2) return -1
        val hour = parts[0].toIntOrNull() ?: return -1
        val minute = parts[1].toIntOrNull() ?: return -1
        if (hour !in 0..23 || minute !in 0..59) return -1
        return hour * 60 + minute
    }
}
