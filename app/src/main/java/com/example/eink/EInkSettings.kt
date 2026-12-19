package com.example.eink

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.EInkPaperTone
import com.example.ui.theme.ReaderFontChoice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.eInkDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cartaink_eink_prefs"
)

data class EInkSettings(
    val paperTone: EInkPaperTone = EInkPaperTone.WARM_PAPER,
    val shaderEnabled: Boolean = true,
    val ditheringEnabled: Boolean = true,
    val grainStrength: Float = 0.045f,
    val fullRefreshInterval: Int = 6,
    val refreshFlashMs: Int = 55,
    val ghostingEnabled: Boolean = true,
    val ghostingIntensity: Float = 0.015f,
    val ambientMatchingEnabled: Boolean = false,
    val manualBrightness: Float = 0.82f,
    val manualDimmer: Float = 0f,
    val blueLightFilter: Float = 0.08f,
    val fontChoice: ReaderFontChoice = ReaderFontChoice.LITERATA,
    val fontSizeSp: Float = 19f,
    val opticalBoldness: Int = 1,
    val lineHeightMult: Float = 1.55f,
    val marginDp: Int = 22,
    val justifyText: Boolean = true,
    val volumeKeyTurn: Boolean = true,
    val immersiveReaderMode: Boolean = true,
    val eyeRest202020: Boolean = true,
    val pdfAutoCrop: Boolean = true,
    val avgSecondsPerPage: Float = 42f,
    val driveFolderId: String = "",
    val driveFolderName: String = "",
    val driveAccountEmail: String = "",
    val driveLastSyncMs: Long = 0L,
    val quoteIntervalHours: Int = 24,
    val quoteNotificationsEnabled: Boolean = true,
    val quoteNotifyMode: String = "fixed_time",
    val quoteNotifyHour: Int = 7,
    val quoteNotifyMinute: Int = 0,
    val currentQuoteId: String = "",
    val quoteLastRotatedMs: Long = 0L
)

class EInkSettingsStore(private val context: Context) {

    private object Keys {
        val PAPER_TONE = stringPreferencesKey("paper_tone")
        val SHADER_ENABLED = booleanPreferencesKey("shader_enabled")
        val DITHERING_ENABLED = booleanPreferencesKey("dithering_enabled")
        val GRAIN_STRENGTH = floatPreferencesKey("grain_strength")
        val FULL_REFRESH_INTERVAL = intPreferencesKey("full_refresh_interval")
        val REFRESH_FLASH_MS = intPreferencesKey("refresh_flash_ms")
        val GHOSTING_ENABLED = booleanPreferencesKey("ghosting_enabled")
        val GHOSTING_INTENSITY = floatPreferencesKey("ghosting_intensity")
        val AMBIENT_MATCHING = booleanPreferencesKey("ambient_matching")
        val MANUAL_BRIGHTNESS = floatPreferencesKey("manual_brightness")
        val MANUAL_DIMMER = floatPreferencesKey("manual_dimmer")
        val BLUE_LIGHT_FILTER = floatPreferencesKey("blue_light_filter")
        val FONT_CHOICE = stringPreferencesKey("font_choice")
        val FONT_SIZE_SP = floatPreferencesKey("font_size_sp")
        val OPTICAL_BOLDNESS = intPreferencesKey("optical_boldness")
        val LINE_HEIGHT_MULT = floatPreferencesKey("line_height_mult")
        val MARGIN_DP = intPreferencesKey("margin_dp")
        val JUSTIFY_TEXT = booleanPreferencesKey("justify_text")
        val VOLUME_KEY_TURN = booleanPreferencesKey("volume_key_turn")
        val IMMERSIVE_READER = booleanPreferencesKey("immersive_reader")
        val EYE_REST_202020 = booleanPreferencesKey("eye_rest_202020")
        val PDF_AUTO_CROP = booleanPreferencesKey("pdf_auto_crop")
        val AVG_SECONDS_PER_PAGE = floatPreferencesKey("avg_seconds_per_page")
        val DRIVE_FOLDER_ID = stringPreferencesKey("drive_folder_id")
        val DRIVE_FOLDER_NAME = stringPreferencesKey("drive_folder_name")
        val DRIVE_ACCOUNT_EMAIL = stringPreferencesKey("drive_account_email")
        val DRIVE_LAST_SYNC_MS = longPreferencesKey("drive_last_sync_ms")
        val QUOTE_INTERVAL_HOURS = intPreferencesKey("quote_interval_hours")
        val QUOTE_NOTIFICATIONS_ENABLED = booleanPreferencesKey("quote_notifications_enabled")
        val QUOTE_NOTIFY_MODE = stringPreferencesKey("quote_notify_mode")
        val QUOTE_NOTIFY_HOUR = intPreferencesKey("quote_notify_hour")
        val QUOTE_NOTIFY_MINUTE = intPreferencesKey("quote_notify_minute")
        val CURRENT_QUOTE_ID = stringPreferencesKey("current_quote_id")
        val QUOTE_LAST_ROTATED_MS = longPreferencesKey("quote_last_rotated_ms")
    }

    val settingsFlow: Flow<EInkSettings> = context.eInkDataStore.data.map { prefs ->
        EInkSettings(
            paperTone = EInkPaperTone.fromId(prefs[Keys.PAPER_TONE] ?: EInkPaperTone.WARM_PAPER.id),
            shaderEnabled = prefs[Keys.SHADER_ENABLED] ?: true,
            ditheringEnabled = prefs[Keys.DITHERING_ENABLED] ?: true,
            grainStrength = (prefs[Keys.GRAIN_STRENGTH] ?: 0.045f).coerceIn(0f, 0.14f),
            fullRefreshInterval = (prefs[Keys.FULL_REFRESH_INTERVAL] ?: 6).coerceIn(1, 20),
            refreshFlashMs = (prefs[Keys.REFRESH_FLASH_MS] ?: 55).coerceIn(40, 80),
            ghostingEnabled = prefs[Keys.GHOSTING_ENABLED] ?: true,
            ghostingIntensity = (prefs[Keys.GHOSTING_INTENSITY] ?: 0.015f).coerceIn(0.005f, 0.03f),
            ambientMatchingEnabled = prefs[Keys.AMBIENT_MATCHING] ?: false,
            manualBrightness = (prefs[Keys.MANUAL_BRIGHTNESS] ?: 0.82f).coerceIn(0.03f, 1.0f),
            manualDimmer = (prefs[Keys.MANUAL_DIMMER] ?: 0f).coerceIn(0f, 0.65f),
            blueLightFilter = (prefs[Keys.BLUE_LIGHT_FILTER] ?: 0.08f).coerceIn(0f, 1.0f),
            fontChoice = ReaderFontChoice.fromId(prefs[Keys.FONT_CHOICE] ?: ReaderFontChoice.LITERATA.id),
            fontSizeSp = (prefs[Keys.FONT_SIZE_SP] ?: 19f).coerceIn(13f, 30f),
            opticalBoldness = (prefs[Keys.OPTICAL_BOLDNESS] ?: 1).coerceIn(0, 4),
            lineHeightMult = (prefs[Keys.LINE_HEIGHT_MULT] ?: 1.55f).coerceIn(1.15f, 2.1f),
            marginDp = (prefs[Keys.MARGIN_DP] ?: 22).coerceIn(10, 42),
            justifyText = prefs[Keys.JUSTIFY_TEXT] ?: true,
            volumeKeyTurn = prefs[Keys.VOLUME_KEY_TURN] ?: true,
            immersiveReaderMode = prefs[Keys.IMMERSIVE_READER] ?: true,
            eyeRest202020 = prefs[Keys.EYE_REST_202020] ?: true,
            pdfAutoCrop = prefs[Keys.PDF_AUTO_CROP] ?: true,
            avgSecondsPerPage = (prefs[Keys.AVG_SECONDS_PER_PAGE] ?: 42f).coerceIn(8f, 300f),
            driveFolderId = prefs[Keys.DRIVE_FOLDER_ID].orEmpty(),
            driveFolderName = prefs[Keys.DRIVE_FOLDER_NAME].orEmpty(),
            driveAccountEmail = prefs[Keys.DRIVE_ACCOUNT_EMAIL].orEmpty(),
            driveLastSyncMs = prefs[Keys.DRIVE_LAST_SYNC_MS] ?: 0L,
            quoteIntervalHours = normalizeQuoteInterval(prefs[Keys.QUOTE_INTERVAL_HOURS] ?: 24),
            quoteNotificationsEnabled = prefs[Keys.QUOTE_NOTIFICATIONS_ENABLED] ?: true,
            quoteNotifyMode = if (prefs[Keys.QUOTE_NOTIFY_MODE] == "on_change") "on_change" else "fixed_time",
            quoteNotifyHour = (prefs[Keys.QUOTE_NOTIFY_HOUR] ?: 7).coerceIn(0, 23),
            quoteNotifyMinute = (prefs[Keys.QUOTE_NOTIFY_MINUTE] ?: 0).coerceIn(0, 59),
            currentQuoteId = prefs[Keys.CURRENT_QUOTE_ID].orEmpty(),
            quoteLastRotatedMs = prefs[Keys.QUOTE_LAST_ROTATED_MS] ?: 0L
        )
    }

    suspend fun update(transform: (EInkSettings) -> EInkSettings) {
        context.eInkDataStore.edit { prefs ->
            val current = EInkSettings(
                paperTone = EInkPaperTone.fromId(prefs[Keys.PAPER_TONE] ?: EInkPaperTone.WARM_PAPER.id),
                shaderEnabled = prefs[Keys.SHADER_ENABLED] ?: true,
                ditheringEnabled = prefs[Keys.DITHERING_ENABLED] ?: true,
                grainStrength = prefs[Keys.GRAIN_STRENGTH] ?: 0.045f,
                fullRefreshInterval = prefs[Keys.FULL_REFRESH_INTERVAL] ?: 6,
                refreshFlashMs = prefs[Keys.REFRESH_FLASH_MS] ?: 55,
                ghostingEnabled = prefs[Keys.GHOSTING_ENABLED] ?: true,
                ghostingIntensity = prefs[Keys.GHOSTING_INTENSITY] ?: 0.015f,
                ambientMatchingEnabled = prefs[Keys.AMBIENT_MATCHING] ?: false,
                manualBrightness = prefs[Keys.MANUAL_BRIGHTNESS] ?: 0.82f,
                manualDimmer = prefs[Keys.MANUAL_DIMMER] ?: 0f,
                blueLightFilter = prefs[Keys.BLUE_LIGHT_FILTER] ?: 0.08f,
                fontChoice = ReaderFontChoice.fromId(prefs[Keys.FONT_CHOICE] ?: ReaderFontChoice.LITERATA.id),
                fontSizeSp = prefs[Keys.FONT_SIZE_SP] ?: 19f,
                opticalBoldness = prefs[Keys.OPTICAL_BOLDNESS] ?: 1,
                lineHeightMult = prefs[Keys.LINE_HEIGHT_MULT] ?: 1.55f,
                marginDp = prefs[Keys.MARGIN_DP] ?: 22,
                justifyText = prefs[Keys.JUSTIFY_TEXT] ?: true,
                volumeKeyTurn = prefs[Keys.VOLUME_KEY_TURN] ?: true,
                immersiveReaderMode = prefs[Keys.IMMERSIVE_READER] ?: true,
                eyeRest202020 = prefs[Keys.EYE_REST_202020] ?: true,
                pdfAutoCrop = prefs[Keys.PDF_AUTO_CROP] ?: true,
                avgSecondsPerPage = prefs[Keys.AVG_SECONDS_PER_PAGE] ?: 42f,
                driveFolderId = prefs[Keys.DRIVE_FOLDER_ID].orEmpty(),
                driveFolderName = prefs[Keys.DRIVE_FOLDER_NAME].orEmpty(),
                driveAccountEmail = prefs[Keys.DRIVE_ACCOUNT_EMAIL].orEmpty(),
                driveLastSyncMs = prefs[Keys.DRIVE_LAST_SYNC_MS] ?: 0L,
                quoteIntervalHours = normalizeQuoteInterval(prefs[Keys.QUOTE_INTERVAL_HOURS] ?: 24),
                quoteNotificationsEnabled = prefs[Keys.QUOTE_NOTIFICATIONS_ENABLED] ?: true,
                quoteNotifyMode = if (prefs[Keys.QUOTE_NOTIFY_MODE] == "on_change") "on_change" else "fixed_time",
                quoteNotifyHour = (prefs[Keys.QUOTE_NOTIFY_HOUR] ?: 7).coerceIn(0, 23),
                quoteNotifyMinute = (prefs[Keys.QUOTE_NOTIFY_MINUTE] ?: 0).coerceIn(0, 59),
                currentQuoteId = prefs[Keys.CURRENT_QUOTE_ID].orEmpty(),
                quoteLastRotatedMs = prefs[Keys.QUOTE_LAST_ROTATED_MS] ?: 0L
            )
            val next = transform(current)
            prefs[Keys.PAPER_TONE] = next.paperTone.id
            prefs[Keys.SHADER_ENABLED] = next.shaderEnabled
            prefs[Keys.DITHERING_ENABLED] = next.ditheringEnabled
            prefs[Keys.GRAIN_STRENGTH] = next.grainStrength
            prefs[Keys.FULL_REFRESH_INTERVAL] = next.fullRefreshInterval
            prefs[Keys.REFRESH_FLASH_MS] = next.refreshFlashMs
            prefs[Keys.GHOSTING_ENABLED] = next.ghostingEnabled
            prefs[Keys.GHOSTING_INTENSITY] = next.ghostingIntensity
            prefs[Keys.AMBIENT_MATCHING] = next.ambientMatchingEnabled
            prefs[Keys.MANUAL_BRIGHTNESS] = next.manualBrightness
            prefs[Keys.MANUAL_DIMMER] = next.manualDimmer
            prefs[Keys.BLUE_LIGHT_FILTER] = next.blueLightFilter
            prefs[Keys.FONT_CHOICE] = next.fontChoice.id
            prefs[Keys.FONT_SIZE_SP] = next.fontSizeSp
            prefs[Keys.OPTICAL_BOLDNESS] = next.opticalBoldness
            prefs[Keys.LINE_HEIGHT_MULT] = next.lineHeightMult
            prefs[Keys.MARGIN_DP] = next.marginDp
            prefs[Keys.JUSTIFY_TEXT] = next.justifyText
            prefs[Keys.VOLUME_KEY_TURN] = next.volumeKeyTurn
            prefs[Keys.IMMERSIVE_READER] = next.immersiveReaderMode
            prefs[Keys.EYE_REST_202020] = next.eyeRest202020
            prefs[Keys.PDF_AUTO_CROP] = next.pdfAutoCrop
            prefs[Keys.AVG_SECONDS_PER_PAGE] = next.avgSecondsPerPage
            prefs[Keys.DRIVE_FOLDER_ID] = next.driveFolderId
            prefs[Keys.DRIVE_FOLDER_NAME] = next.driveFolderName
            prefs[Keys.DRIVE_ACCOUNT_EMAIL] = next.driveAccountEmail
            prefs[Keys.DRIVE_LAST_SYNC_MS] = next.driveLastSyncMs
            prefs[Keys.QUOTE_INTERVAL_HOURS] = normalizeQuoteInterval(next.quoteIntervalHours)
            prefs[Keys.QUOTE_NOTIFICATIONS_ENABLED] = next.quoteNotificationsEnabled
            prefs[Keys.QUOTE_NOTIFY_MODE] = if (next.quoteNotifyMode == "on_change") "on_change" else "fixed_time"
            prefs[Keys.QUOTE_NOTIFY_HOUR] = next.quoteNotifyHour.coerceIn(0, 23)
            prefs[Keys.QUOTE_NOTIFY_MINUTE] = next.quoteNotifyMinute.coerceIn(0, 59)
            prefs[Keys.CURRENT_QUOTE_ID] = next.currentQuoteId
            prefs[Keys.QUOTE_LAST_ROTATED_MS] = next.quoteLastRotatedMs
        }
    }

    private fun normalizeQuoteInterval(hours: Int): Int {
        return when (hours) {
            8, 12, 16, 24 -> hours
            else -> 24
        }
    }
}
