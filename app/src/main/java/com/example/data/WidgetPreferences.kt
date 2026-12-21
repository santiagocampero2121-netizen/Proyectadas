package com.example.data

import android.content.Context
import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class WidgetSnapshot(
    val quoteId: Long,
    val text: String,
    val reflection: String,
    val question: String,
    val emotion: String,
    val dateKey: String,
    val displayDate: String,
    val updatedAtLabel: String,
    val theme: WidgetTheme,
    val autoDailyEnabled: Boolean
)

class WidgetPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun readSnapshot(): WidgetSnapshot {
        val defaultSeed = DailyQuoteSeeds.entries.first()
        val now = Date()
        val dateKey = prefs.getString(KEY_DATE, null) ?: todayKey(now)
        val displayDate = prefs.getString(KEY_DISPLAY_DATE, null) ?: formatDisplayDate(now)
        val updatedAt = prefs.getString(KEY_UPDATED_AT, null) ?: formatTimestamp(now)

        return WidgetSnapshot(
            quoteId = prefs.getLong(KEY_QUOTE_ID, 1L),
            text = prefs.getString(KEY_TEXT, defaultSeed.text) ?: defaultSeed.text,
            reflection = prefs.getString(KEY_REFLECTION, defaultSeed.reflection) ?: defaultSeed.reflection,
            question = prefs.getString(KEY_QUESTION, defaultSeed.question) ?: defaultSeed.question,
            emotion = prefs.getString(KEY_EMOTION, defaultSeed.emotion) ?: defaultSeed.emotion,
            dateKey = dateKey,
            displayDate = displayDate,
            updatedAtLabel = updatedAt,
            theme = WidgetTheme.fromKey(prefs.getString(KEY_THEME, WidgetTheme.NIGHT.key)),
            autoDailyEnabled = prefs.getBoolean(KEY_AUTO_DAILY, true)
        )
    }

    fun saveQuoteForWidget(quote: QuoteEntity, dateKey: String = todayKey()) {
        val now = Date()
        prefs.edit()
            .putLong(KEY_QUOTE_ID, quote.id)
            .putString(KEY_TEXT, quote.text)
            .putString(KEY_REFLECTION, quote.reflection)
            .putString(KEY_QUESTION, quote.question)
            .putString(KEY_EMOTION, quote.emotion)
            .putString(KEY_DATE, dateKey)
            .putString(KEY_DISPLAY_DATE, formatDisplayDate(now))
            .putString(KEY_UPDATED_AT, formatTimestamp(now))
            .apply()
    }

    fun setTheme(theme: WidgetTheme) {
        prefs.edit().putString(KEY_THEME, theme.key).apply()
    }

    fun setAutoDailyEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_DAILY, enabled).apply()
    }

    fun getLastRotationIndex(): Int = prefs.getInt(KEY_ROTATION_INDEX, 0)

    fun setLastRotationIndex(index: Int) {
        prefs.edit().putInt(KEY_ROTATION_INDEX, index).apply()
    }

    companion object {
        private const val PREFS_NAME = "ecos_widget_prefs"
        private const val KEY_QUOTE_ID = "quote_id"
        private const val KEY_TEXT = "quote_text"
        private const val KEY_REFLECTION = "quote_reflection"
        private const val KEY_QUESTION = "quote_question"
        private const val KEY_EMOTION = "quote_emotion"
        private const val KEY_DATE = "quote_date_key"
        private const val KEY_DISPLAY_DATE = "quote_display_date"
        private const val KEY_UPDATED_AT = "quote_updated_at"
        private const val KEY_THEME = "widget_theme"
        private const val KEY_AUTO_DAILY = "widget_auto_daily"
        private const val KEY_ROTATION_INDEX = "rotation_index"

        fun todayKey(date: Date = Date()): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)

        fun formatDisplayDate(date: Date = Date()): String {
            val formatted = SimpleDateFormat("EEE · d MMM", Locale("es", "ES")).format(date)
            return formatted.replace(".", "").uppercase(Locale("es", "ES"))
        }

        fun formatTimestamp(date: Date = Date()): String =
            SimpleDateFormat("d MMM, HH:mm", Locale("es", "ES")).format(date)
    }
}
