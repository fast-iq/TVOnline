package com.example.tvapp.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

class AppPreferences(private val prefs: SharedPreferences) {
    constructor(context: Context) : this(PreferenceManager.getDefaultSharedPreferences(context.applicationContext))

    companion object {
        private const val KEY_LAST_CHANNEL = "last_channel_id"
        private const val KEY_TIMEZONE_OFFSET = "timezone_offset"
        private const val KEY_QUALITY_MODE = "quality_mode"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_UI_THEME = "ui_theme"
        private const val KEY_LIMEHD_DEVICE_ID = "limehd_device_id"
        private const val KEY_LIMEHD_REGION = "limehd_region"
        private const val KEY_LIMEHD_REGION_NAME = "limehd_region_name"
        private const val KEY_LIMEHD_REGION_TZ = "limehd_region_tz"
        private const val KEY_LIMEHD_REGIONS_CACHE = "limehd_regions_cache"
        private const val KEY_FAVORITES = "favorite_channel_ids"
        private const val KEY_WATCH_HISTORY = "watch_history"
        private const val KEY_LAST_UPDATE_CHECK = "last_update_check_ms"
        private const val KEY_MARKED_PROGRAMS = "marked_programs"
        private const val KEY_LIMEHD_SESSION = "limehd_session_id"
        private const val DEFAULT_LIMEHD_REGION = 0
        const val DEFAULT_MOSCOW_OFFSET = 3
    }

    var lastChannelId: String?
        get() = prefs.getString(KEY_LAST_CHANNEL, null)
        set(value) {
            prefs.edit { putString(KEY_LAST_CHANNEL, value) }
        }

    var timezoneOffset: Int
        get() {
            val stored = prefs.getInt(KEY_TIMEZONE_OFFSET, Int.MIN_VALUE)
            if (stored == Int.MIN_VALUE) {
                val offsetMinutes = java.util.TimeZone.getDefault().getRawOffset() / 60000
                return offsetMinutes / 60
            }
            return stored
        }
        set(value) {
            prefs.edit { putInt(KEY_TIMEZONE_OFFSET, value) }
        }

    var qualityMode: QualityMode
        get() {
            val idx = prefs.getInt(KEY_QUALITY_MODE, QualityMode.AUTO.ordinal)
            return if (idx in QualityMode.values().indices) QualityMode.values()[idx] else QualityMode.AUTO
        }
        set(value) {
            prefs.edit { putInt(KEY_QUALITY_MODE, value.ordinal) }
        }

    var language: String
        get() = prefs.getString(KEY_LANGUAGE, "ru") ?: "ru"
        set(value) {
            prefs.edit { putString(KEY_LANGUAGE, value) }
        }

    /** id темы оформления (ThemeCatalog.UiTheme.id); по умолчанию «midnight». */
    var uiTheme: String
        get() = prefs.getString(KEY_UI_THEME, "midnight") ?: "midnight"
        set(value) {
            prefs.edit { putString(KEY_UI_THEME, value) }
        }

    var limehdDeviceId: String?
        get() = prefs.getString(KEY_LIMEHD_DEVICE_ID, null)
        set(value) {
            prefs.edit { putString(KEY_LIMEHD_DEVICE_ID, value) }
        }

    var limehdRegion: Int
        get() = prefs.getInt(KEY_LIMEHD_REGION, DEFAULT_LIMEHD_REGION)
        set(value) {
            prefs.edit { putInt(KEY_LIMEHD_REGION, value) }
        }

    var limehdRegionName: String?
        get() = prefs.getString(KEY_LIMEHD_REGION_NAME, null)
        set(value) {
            prefs.edit { putString(KEY_LIMEHD_REGION_NAME, value) }
        }

    var limehdRegionTzOffsets: List<Int>
        get() {
            val raw = prefs.getString(KEY_LIMEHD_REGION_TZ, "") ?: ""
            return raw.split(",").mapNotNull { it.trim().toIntOrNull() }
        }
        set(value) {
            prefs.edit { putString(KEY_LIMEHD_REGION_TZ, value.joinToString(",")) }
        }

    var limehdRegionsCache: String?
        get() = prefs.getString(KEY_LIMEHD_REGIONS_CACHE, null)
        set(value) {
            prefs.edit { putString(KEY_LIMEHD_REGIONS_CACHE, value) }
        }

    var favoriteChannelIds: Set<String>
        get() = prefs.getStringSet(KEY_FAVORITES, emptySet())?.toMutableSet() ?: emptySet()
        set(value) {
            prefs.edit { putStringSet(KEY_FAVORITES, value) }
        }

    var watchHistory: List<String>
        get() {
            val raw = prefs.getString(KEY_WATCH_HISTORY, "") ?: ""
            return raw.split(",").filter { it.isNotEmpty() }.toMutableList()
        }
        set(value) {
            prefs.edit { putString(KEY_WATCH_HISTORY, value.joinToString(",")) }
        }

    fun addToWatchHistory(channelId: String) {
        val history = watchHistory.toMutableList()
        history.remove(channelId)
        history.add(0, channelId)
        watchHistory = if (history.size > 20) history.take(20) else history
    }

    var lastUpdateCheckMs: Long
        get() = prefs.getLong(KEY_LAST_UPDATE_CHECK, 0L)
        set(value) {
            prefs.edit { putLong(KEY_LAST_UPDATE_CHECK, value) }
        }

    var markedPrograms: List<MarkedProgram>
        get() = MarkedProgramsCodec.decode(prefs.getString(KEY_MARKED_PROGRAMS, null))
        set(value) {
            prefs.edit { putString(KEY_MARKED_PROGRAMS, MarkedProgramsCodec.encode(value)) }
        }

    /**
     * ID сессии LimeHD: ОДИН на установку. Сервер привязывает выданные ссылки к
     * сессии и отвечает «сессия должна быть уникальной» на запросы с другим
     * X-Session-ID (а клиентов в приложении несколько: репозиторий, EPG, плеер).
     */
    val limehdSessionId: String
        get() {
            prefs.getString(KEY_LIMEHD_SESSION, null)?.let { return it }
            return UUID.randomUUID().toString().also { prefs.edit { putString(KEY_LIMEHD_SESSION, it) } }
        }

    /**
     * Новый id сессии по требованию сервера («сессия должна быть уникальной» —
     * наш id уже занят живой сессией). Возвращает новый id.
     */
    fun rotateLimehdSession(): String = UUID.randomUUID().toString().also { prefs.edit { putString(KEY_LIMEHD_SESSION, it) } }

    fun programTimezoneOffset(): Int {
        val regionOffset = if (limehdRegion != 0) limehdRegionTzOffsets.firstOrNull() else null
        return regionOffset ?: timezoneOffset
    }

    fun programTimeZone(): java.util.TimeZone {
        val offset = programTimezoneOffset()
        val id = "GMT" + (if (offset >= 0) "+" else "-") + String.format(java.util.Locale.US, "%02d:00", Math.abs(offset))
        return java.util.TimeZone.getTimeZone(id)
    }

    enum class QualityMode {
        MINIMUM,
        MEDIUM,
        MAXIMUM,
        AUTO
    }
}
