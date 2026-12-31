package com.akylas.enforcedoze.ui

import android.content.Context
import android.content.SharedPreferences
import android.text.format.DateUtils
import java.util.Calendar
import java.util.Locale

/**
 * Parses persisted Doze session timestamps into a [DozeStatsSummary] for the Battery tab.
 *
 * Kept separate from [EnforceDozeViewModel] so parsing and date formatting stay isolated
 * and easy to read on background IO threads.
 */
internal object EnforceDozeStatsLoader {

    fun loadSummary(context: Context, prefs: SharedPreferences): DozeStatsSummary {
        val raw = prefs.getStringSet("dozeUsageDataAdvanced", emptySet()) ?: emptySet()
        if (raw.isEmpty()) return DozeStatsSummary()

        val sorted = raw.sortedDescending()
        val sessions = mutableListOf<DozeSessionItem>()
        var i = 0
        while (i < sorted.size - 1) {
            val exitParts = sorted[i].split(",")
            val enterParts = sorted[i + 1].split(",")
            if (exitParts.size >= 3 && enterParts.size >= 3) {
                val isDoze = enterParts[2] == "ENTER" && exitParts[2] == "EXIT"
                val isMaint = enterParts[2] == "ENTER_MAINTENANCE" && exitParts[2] == "EXIT_MAINTENANCE"
                if (isDoze || isMaint) {
                    val startMs = enterParts[0].toLongOrNull() ?: 0L
                    val endMs = exitParts[0].toLongOrNull() ?: 0L
                    val enterBatt = enterParts[1].toFloatOrNull()?.toInt() ?: 0
                    val exitBatt = exitParts[1].toFloatOrNull()?.toInt() ?: 0
                    if (endMs >= startMs && startMs > 0L) {
                        sessions.add(
                            DozeSessionItem(
                                startMs = startMs,
                                endMs = endMs,
                                drainPercent = (enterBatt - exitBatt).coerceAtLeast(0),
                                maintenance = isMaint,
                                dayHeader = formatDayHeader(context, startMs),
                            )
                        )
                    }
                    i += 2
                    continue
                }
            }
            i += 1
        }

        var totalMs = 0L
        var totalDrain = 0
        var dozeCount = 0
        for (session in sessions) {
            if (!session.maintenance) {
                totalMs += (session.endMs - session.startMs)
                totalDrain += session.drainPercent
                dozeCount++
            }
        }
        val hours = totalMs / 3_600_000.0
        val drainPerHr = if (hours >= 1.0 / 60.0) {
            String.format(Locale.getDefault(), "%.1f%%/hr", totalDrain / hours)
        } else {
            "–"
        }

        return DozeStatsSummary(
            totalDozeMs = totalMs,
            sessionCount = dozeCount,
            drainPerHourText = drainPerHr,
            sessions = sessions,
        )
    }

    private fun formatDayHeader(context: Context, timeMs: Long): String {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timeMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dayStart = cal.timeInMillis
        return when {
            DateUtils.isToday(dayStart) -> "Today"
            DateUtils.isToday(dayStart + DateUtils.DAY_IN_MILLIS) -> "Yesterday"
            else -> DateUtils.formatDateTime(
                context,
                dayStart,
                DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_ALL,
            )
        }
    }
}
