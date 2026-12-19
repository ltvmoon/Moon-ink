package com.example.reader

import com.example.data.ReadingDayEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Tracks actual page-turn reading pace using Exponential Moving Average (EMA).
 * Filters accidental taps (< 3s) and long pauses (> 5m).
 */
class ReadingPaceTracker(
    initialSecondsPerPage: Float = 42f
) {
    var avgSecondsPerPage: Float = initialSecondsPerPage.coerceIn(8f, 300f)
        private set

    private var hasSample = false

    fun recordPageDuration(durationMs: Long): Float? {
        val seconds = durationMs / 1000f
        if (seconds < MIN_SAMPLE_SECONDS || seconds > MAX_SAMPLE_SECONDS) {
            return null
        }
        val alpha = if (!hasSample) FIRST_SAMPLE_ALPHA else SUBSEQUENT_SAMPLE_ALPHA
        avgSecondsPerPage = (avgSecondsPerPage * (1f - alpha) + seconds * alpha)
            .coerceIn(8f, 300f)
        hasSample = true
        return avgSecondsPerPage
    }

    fun formatFooterSummary(
        currentPageIndex: Int,
        totalPages: Int,
        pagesLeftInChapter: Int
    ): String {
        val safeTotal = totalPages.coerceAtLeast(1)
        val pct = (((currentPageIndex + 1).toFloat() / safeTotal.toFloat()) * 100f)
            .roundToInt()
            .coerceIn(1, 100)
        val left = pagesLeftInChapter.coerceAtLeast(0)
        val etaSeconds = (left * avgSecondsPerPage).toLong()
        val etaText = formatEta(etaSeconds)
        return "$pct% • Còn $left tr. chương • $etaText"
    }

    companion object {
        const val MIN_SAMPLE_SECONDS = 3f
        const val MAX_SAMPLE_SECONDS = 300f
        const val FIRST_SAMPLE_ALPHA = 0.45f
        const val SUBSEQUENT_SAMPLE_ALPHA = 0.28f

        fun formatEta(seconds: Long): String {
            if (seconds <= 0L) return "Xong chương"
            val minutes = ceil(seconds / 60.0).toInt().coerceAtLeast(1)
            return if (minutes < 60) {
                "~$minutes phút"
            } else {
                val h = minutes / 60
                val m = minutes % 60
                if (m == 0) "~${h}g" else "~${h}g ${m}p"
            }
        }
    }
}

data class EyeRestState(
    val accumulatedSeconds: Int = 0,
    val isResting: Boolean = false,
    val remainingRestSeconds: Int = REST_DURATION_SECONDS
) {
    companion object {
        const val READING_INTERVAL_SECONDS = 1200 // 20 minutes
        const val REST_DURATION_SECONDS = 20 // 20 seconds
    }
}

/**
 * Calm 20-20-20 eye rest tracker: triggers after 1200s continuous reading,
 * counts down 20s silently, then resets.
 */
class EyeRestTracker {
    private var state = EyeRestState()

    val currentState: EyeRestState get() = state

    fun tick(elapsedSeconds: Int = 1): EyeRestState {
        if (elapsedSeconds <= 0) return state
        state = if (!state.isResting) {
            val next = state.accumulatedSeconds + elapsedSeconds
            if (next >= EyeRestState.READING_INTERVAL_SECONDS) {
                EyeRestState(
                    accumulatedSeconds = 0,
                    isResting = true,
                    remainingRestSeconds = EyeRestState.REST_DURATION_SECONDS
                )
            } else {
                state.copy(accumulatedSeconds = next)
            }
        } else {
            val remaining = state.remainingRestSeconds - elapsedSeconds
            if (remaining <= 0) {
                EyeRestState()
            } else {
                state.copy(remainingRestSeconds = remaining)
            }
        }
        return state
    }

    fun dismiss() {
        state = EyeRestState()
    }

    fun reset() {
        state = EyeRestState()
    }
}

data class DailyStatPoint(
    val dayOfMonth: Int,
    val dateKey: String,
    val secondsRead: Long,
    val wordsRead: Long
)

data class MonthlyReadingStats(
    val year: Int,
    val monthZeroIndexed: Int,
    val streakDays: Int,
    val last7DaysHours: Float,
    val averageWpm: Int,
    val points: List<DailyStatPoint>,
    val goalSecondsPerDay: Long = 1800L
) {
    companion object {
        private const val DATE_PATTERN = "yyyy-MM-dd"

        fun dateKeyFor(timeMs: Long): String {
            val fmt = SimpleDateFormat(DATE_PATTERN, Locale.US)
            return fmt.format(Date(timeMs))
        }

        fun dateKeyFor(year: Int, monthZeroIndexed: Int, day: Int): String {
            return String.format(Locale.US, "%04d-%02d-%02d", year, monthZeroIndexed + 1, day)
        }

        fun compute(
            days: List<ReadingDayEntity>,
            year: Int,
            monthZeroIndexed: Int,
            referenceDateKey: String = dateKeyFor(System.currentTimeMillis()),
            minGoalSeconds: Long = 1800L
        ): MonthlyReadingStats {
            val map = days.associateBy { it.dateKey }
            val cal = Calendar.getInstance(Locale.US).apply {
                clear()
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, monthZeroIndexed)
                set(Calendar.DAY_OF_MONTH, 1)
            }
            val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            val points = (1..maxDay).map { day ->
                val key = dateKeyFor(year, monthZeroIndexed, day)
                val entity = map[key]
                DailyStatPoint(
                    dayOfMonth = day,
                    dateKey = key,
                    secondsRead = entity?.secondsRead ?: 0L,
                    wordsRead = entity?.wordsRead ?: 0L
                )
            }

            // Compute streak ending at referenceDateKey (or yesterday if today hasn't hit reading yet)
            val refCal = parseDateKey(referenceDateKey)
            var streak = 0
            val checkCal = refCal.clone() as Calendar
            val todayRead = (map[dateKeyFor(checkCal.timeInMillis)]?.secondsRead ?: 0L) > 0L
            if (!todayRead) {
                checkCal.add(Calendar.DAY_OF_YEAR, -1)
            }
            while (true) {
                val key = dateKeyFor(checkCal.timeInMillis)
                val secs = map[key]?.secondsRead ?: 0L
                if (secs > 0L) {
                    streak++
                    checkCal.add(Calendar.DAY_OF_YEAR, -1)
                } else {
                    break
                }
            }

            // Last 7 days total hours
            var last7Seconds = 0L
            val weekCal = refCal.clone() as Calendar
            repeat(7) {
                val key = dateKeyFor(weekCal.timeInMillis)
                last7Seconds += map[key]?.secondsRead ?: 0L
                weekCal.add(Calendar.DAY_OF_YEAR, -1)
            }
            val last7Hours = last7Seconds / 3600f

            // Average WPM across recorded reading days with words
            val activeDays = days.filter { it.secondsRead >= 30L && it.wordsRead > 0L }
            val avgWpm = if (activeDays.isEmpty()) {
                0
            } else {
                val totalWords = activeDays.sumOf { it.wordsRead }.toDouble()
                val totalMinutes = activeDays.sumOf { it.secondsRead }.toDouble() / 60.0
                (totalWords / totalMinutes.coerceAtLeast(0.1)).roundToInt().coerceIn(0, 1200)
            }

            return MonthlyReadingStats(
                year = year,
                monthZeroIndexed = monthZeroIndexed,
                streakDays = streak,
                last7DaysHours = last7Hours,
                averageWpm = avgWpm,
                points = points,
                goalSecondsPerDay = minGoalSeconds
            )
        }

        private fun parseDateKey(key: String): Calendar {
            val parts = key.split("-")
            return Calendar.getInstance(Locale.US).apply {
                clear()
                val y = parts.getOrNull(0)?.toIntOrNull() ?: 2026
                val m = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
                val d = parts.getOrNull(2)?.toIntOrNull() ?: 1
                set(Calendar.YEAR, y)
                set(Calendar.MONTH, m)
                set(Calendar.DAY_OF_MONTH, d)
            }
        }
    }
}
