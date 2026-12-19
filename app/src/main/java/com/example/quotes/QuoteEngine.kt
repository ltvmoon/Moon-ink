package com.example.quotes

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.R
import com.example.eink.EInkSettings
import com.example.eink.EInkSettingsStore
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.random.Random

data class QuoteItem(
    val id: String,
    val quote: String,
    val author: String,
    val language: String = "vi",
    val tags: List<String> = emptyList()
)

enum class QuoteNotifyMode(val id: String, val label: String) {
    FIXED_TIME("fixed_time", "Khung giờ cố định"),
    ON_QUOTE_CHANGE("on_change", "Mỗi lần đổi câu");

    companion object {
        fun fromId(id: String): QuoteNotifyMode {
            return entries.firstOrNull { it.id == id } ?: FIXED_TIME
        }
    }
}

data class QuoteUiState(
    val activeQuote: QuoteItem? = null,
    val onRefreshQuote: () -> Unit = {},
    val onSendTestNotification: () -> Unit = {}
)

val LocalQuoteUiState = staticCompositionLocalOf<QuoteUiState?> { null }

object QuoteSchedulerMath {
    const val HOUR_MS: Long = 3_600_000L
    const val DEFAULT_INTERVAL_HOURS: Int = 24
    const val DEFAULT_NOTIFY_HOUR: Int = 7
    const val DEFAULT_NOTIFY_MINUTE: Int = 0
    val ALLOWED_INTERVALS_HOURS: List<Int> = listOf(8, 12, 16, 24)

    fun normalizeIntervalHours(hours: Int): Int {
        return if (hours in ALLOWED_INTERVALS_HOURS) hours else DEFAULT_INTERVAL_HOURS
    }

    fun shouldRotateQuote(
        lastRotatedMs: Long,
        nowMs: Long,
        intervalHours: Int
    ): Boolean {
        if (lastRotatedMs <= 0L) return true
        if (nowMs < lastRotatedMs) return true
        val requiredMs = normalizeIntervalHours(intervalHours) * HOUR_MS
        return (nowMs - lastRotatedMs) >= requiredMs
    }

    fun nextFixedTimeTriggerMs(
        nowMs: Long,
        hour: Int,
        minute: Int,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= nowMs) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    fun nextIntervalTriggerMs(
        lastRotatedMs: Long,
        nowMs: Long,
        intervalHours: Int
    ): Long {
        val intervalMs = normalizeIntervalHours(intervalHours) * HOUR_MS
        if (lastRotatedMs <= 0L || nowMs < lastRotatedMs) {
            return nowMs + intervalMs
        }
        val elapsed = nowMs - lastRotatedMs
        val periodsPassed = (elapsed / intervalMs) + 1L
        return lastRotatedMs + (periodsPassed * intervalMs)
    }

    fun formatTime(hour: Int, minute: Int): String {
        return String.format(
            Locale.ROOT,
            "%02d:%02d",
            hour.coerceIn(0, 23),
            minute.coerceIn(0, 59)
        )
    }

    fun buildScheduleSummary(settings: EInkSettings): String {
        val interval = normalizeIntervalHours(settings.quoteIntervalHours)
        if (!settings.quoteNotificationsEnabled) {
            return "Đổi mỗi ${interval}g • Tắt thông báo"
        }
        return when (QuoteNotifyMode.fromId(settings.quoteNotifyMode)) {
            QuoteNotifyMode.FIXED_TIME ->
                "Đổi mỗi ${interval}g • Nhắc ${formatTime(settings.quoteNotifyHour, settings.quoteNotifyMinute)}"
            QuoteNotifyMode.ON_QUOTE_CHANGE ->
                "Đổi & nhắc mỗi ${interval}g"
        }
    }
}

/**
 * Pure-Kotlin JSON parser tailored for the bundled quotes.json array so unit tests
 * run cleanly on the local JVM without Robolectric or stubbed org.json classes.
 */
object QuoteParser {

    fun parseJson(rawJson: String): List<QuoteItem> {
        val parser = SimpleJsonReader(rawJson)
        val root = parser.parseValue()
        if (root !is List<*>) return emptyList()
        val result = ArrayList<QuoteItem>(root.size)
        for (item in root) {
            val obj = item as? Map<*, *> ?: continue
            val quoteText = (obj["quote"] as? String)?.trim().orEmpty()
            if (quoteText.isEmpty()) continue
            val id = (obj["id"] as? String)?.trim().orEmpty()
                .ifEmpty { "quote-${result.size + 1}" }
            val author = (obj["author"] as? String)?.trim().orEmpty()
                .ifEmpty { "Khuyết danh" }
            val language = (obj["language"] as? String)?.trim().orEmpty()
                .ifEmpty { "vi" }
            val tagsRaw = obj["tags"] as? List<*>
            val tags = tagsRaw?.mapNotNull { (it as? String)?.trim()?.takeIf { t -> t.isNotEmpty() } }
                ?: emptyList()
            result.add(
                QuoteItem(
                    id = id,
                    quote = quoteText,
                    author = author,
                    language = language,
                    tags = tags
                )
            )
        }
        return result
    }

    private class SimpleJsonReader(private val input: String) {
        private var pos = 0
        private val len = input.length

        fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= len) return null
            return when (input[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> parseLiteral("true", true)
                'f' -> parseLiteral("false", false)
                'n' -> parseLiteral("null", null)
                else -> parseNumber()
            }
        }

        private fun parseObject(): Map<String, Any?> {
            pos++ // '{'
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (pos < len && input[pos] == '}') {
                pos++
                return map
            }
            while (pos < len) {
                skipWhitespace()
                if (pos >= len || input[pos] != '"') break
                val key = parseString()
                skipWhitespace()
                if (pos < len && input[pos] == ':') pos++
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                if (pos < len && input[pos] == ',') {
                    pos++
                } else if (pos < len && input[pos] == '}') {
                    pos++
                    break
                } else {
                    break
                }
            }
            return map
        }

        private fun parseArray(): List<Any?> {
            pos++ // '['
            val list = ArrayList<Any?>()
            skipWhitespace()
            if (pos < len && input[pos] == ']') {
                pos++
                return list
            }
            while (pos < len) {
                val value = parseValue()
                list.add(value)
                skipWhitespace()
                if (pos < len && input[pos] == ',') {
                    pos++
                } else if (pos < len && input[pos] == ']') {
                    pos++
                    break
                } else {
                    break
                }
            }
            return list
        }

        private fun parseString(): String {
            pos++ // opening '"'
            val sb = StringBuilder()
            while (pos < len) {
                val ch = input[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= len) break
                        val esc = input[pos++]
                        when (esc) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 <= len) {
                                    val hex = input.substring(pos, pos + 4)
                                    val code = hex.toIntOrNull(16)
                                    if (code != null) {
                                        sb.append(code.toChar())
                                    }
                                    pos += 4
                                }
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            return sb.toString()
        }

        private fun parseLiteral(literal: String, value: Any?): Any? {
            if (input.startsWith(literal, pos)) {
                pos += literal.length
                return value
            }
            return null
        }

        private fun parseNumber(): Number? {
            val start = pos
            if (pos < len && input[pos] == '-') pos++
            while (pos < len && input[pos].isDigit()) pos++
            var isDouble = false
            if (pos < len && input[pos] == '.') {
                isDouble = true
                pos++
                while (pos < len && input[pos].isDigit()) pos++
            }
            if (pos < len && (input[pos] == 'e' || input[pos] == 'E')) {
                isDouble = true
                pos++
                if (pos < len && (input[pos] == '+' || input[pos] == '-')) pos++
                while (pos < len && input[pos].isDigit()) pos++
            }
            val token = input.substring(start, pos)
            if (token.isEmpty()) {
                pos++ // prevent infinite loop on unexpected token
                return null
            }
            return if (isDouble) token.toDoubleOrNull() else token.toLongOrNull()
        }

        private fun skipWhitespace() {
            while (pos < len) {
                val c = input[pos]
                if (c == ' ' || c == '\n' || c == '\r' || c == '\t' || c == '\uFEFF') {
                    pos++
                } else {
                    break
                }
            }
        }
    }
}

class QuoteRepository(private val context: Context) {

    @Volatile
    private var cachedQuotes: List<QuoteItem>? = null

    fun loadQuotes(): List<QuoteItem> {
        cachedQuotes?.let { return it }
        synchronized(this) {
            cachedQuotes?.let { return it }
            val loaded = runCatching {
                context.resources.openRawResource(R.raw.quotes)
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                    .let { QuoteParser.parseJson(it) }
            }.getOrElse { emptyList() }
            val finalList = loaded.ifEmpty { listOf(FALLBACK_QUOTE) }
            cachedQuotes = finalList
            return finalList
        }
    }

    fun getQuoteById(id: String): QuoteItem? {
        if (id.isBlank()) return null
        return loadQuotes().firstOrNull { it.id == id }
    }

    fun pickRandomQuote(excludeId: String? = null, random: Random = Random.Default): QuoteItem {
        val list = loadQuotes()
        if (list.size == 1) return list.first()
        val candidates = if (!excludeId.isNullOrBlank()) {
            list.filter { it.id != excludeId }.ifEmpty { list }
        } else {
            list
        }
        return candidates[random.nextInt(candidates.size)]
    }

    suspend fun resolveActiveQuote(
        settings: EInkSettings,
        settingsStore: EInkSettingsStore,
        nowMs: Long = System.currentTimeMillis()
    ): QuoteItem {
        val existing = getQuoteById(settings.currentQuoteId)
        val needRotate = existing == null || QuoteSchedulerMath.shouldRotateQuote(
            lastRotatedMs = settings.quoteLastRotatedMs,
            nowMs = nowMs,
            intervalHours = settings.quoteIntervalHours
        )
        if (!needRotate && existing != null) {
            return existing
        }
        val next = pickRandomQuote(excludeId = existing?.id)
        settingsStore.update {
            it.copy(
                currentQuoteId = next.id,
                quoteLastRotatedMs = nowMs
            )
        }
        return next
    }

    suspend fun forceRotateQuote(
        settings: EInkSettings,
        settingsStore: EInkSettingsStore,
        nowMs: Long = System.currentTimeMillis()
    ): QuoteItem {
        val next = pickRandomQuote(excludeId = settings.currentQuoteId)
        settingsStore.update {
            it.copy(
                currentQuoteId = next.id,
                quoteLastRotatedMs = nowMs
            )
        }
        return next
    }

    companion object {
        val FALLBACK_QUOTE = QuoteItem(
            id = "vn-book-fallback",
            quote = "Đọc sách là cách tốt nhất để sống nhiều cuộc đời.",
            author = "Khuyết danh",
            language = "vi",
            tags = listOf("inspiration")
        )
    }
}
