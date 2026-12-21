package com.example.data

import android.content.Context
import com.example.widget.DailyQuoteWidgetProvider
import kotlinx.coroutines.flow.Flow

class QuoteRepository(
    private val context: Context,
    private val quoteDao: QuoteDao,
    private val widgetPreferences: WidgetPreferences,
    private val aiQuoteService: AiQuoteService = AiQuoteService()
) {
    val allQuotes: Flow<List<QuoteEntity>> = quoteDao.observeAll()
    val favoriteQuotes: Flow<List<QuoteEntity>> = quoteDao.observeFavorites()

    fun observeQuoteById(id: Long): Flow<QuoteEntity?> = quoteDao.observeById(id)

    suspend fun getQuoteById(id: Long): QuoteEntity? = quoteDao.getById(id)

    suspend fun ensureSeededAndDailySynced(): WidgetSnapshot {
        if (quoteDao.count() == 0) {
            quoteDao.insertAll(DailyQuoteSeeds.entries)
            val seeded = quoteDao.getAllOnce()
            if (seeded.isNotEmpty()) {
                widgetPreferences.saveQuoteForWidget(seeded.first())
                widgetPreferences.setLastRotationIndex(0)
            }
        }
        DailyQuoteWidgetProvider.rotateIfNewDay(context, forceNext = false)
        val snapshot = widgetPreferences.readSnapshot()
        if (snapshot.autoDailyEnabled) {
            DailyQuoteWidgetProvider.scheduleDailyRefresh(context)
        }
        DailyQuoteWidgetProvider.updateAllWidgets(context)
        return snapshot
    }

    suspend fun generateNewQuote(emotion: QuoteEmotion, userContext: String): QuoteEntity {
        val generated = aiQuoteService.generateQuote(emotion, userContext)
        val entity = QuoteEntity(
            text = generated.text,
            reflection = generated.reflection,
            question = generated.question,
            emotion = generated.emotion,
            isFavorite = false,
            isAiGenerated = true,
            createdAt = System.currentTimeMillis()
        )
        val id = quoteDao.insert(entity)
        return entity.copy(id = id)
    }

    suspend fun toggleFavorite(id: Long, currentValue: Boolean) {
        quoteDao.updateFavorite(id, !currentValue)
    }

    suspend fun updatePersonalNote(id: Long, note: String) {
        quoteDao.updateNote(id, note.trim())
    }

    suspend fun deleteQuote(id: Long) {
        quoteDao.deleteById(id)
    }

    fun getWidgetSnapshot(): WidgetSnapshot = widgetPreferences.readSnapshot()

    fun pinQuoteToWidget(quote: QuoteEntity): WidgetSnapshot {
        widgetPreferences.saveQuoteForWidget(quote)
        DailyQuoteWidgetProvider.updateAllWidgets(context)
        return widgetPreferences.readSnapshot()
    }

    suspend fun advanceWidgetToNextQuote(): WidgetSnapshot {
        DailyQuoteWidgetProvider.rotateIfNewDay(context, forceNext = true)
        DailyQuoteWidgetProvider.updateAllWidgets(context)
        return widgetPreferences.readSnapshot()
    }

    fun updateWidgetTheme(theme: WidgetTheme): WidgetSnapshot {
        widgetPreferences.setTheme(theme)
        DailyQuoteWidgetProvider.updateAllWidgets(context)
        return widgetPreferences.readSnapshot()
    }

    fun updateAutoDaily(enabled: Boolean): WidgetSnapshot {
        widgetPreferences.setAutoDailyEnabled(enabled)
        if (enabled) {
            DailyQuoteWidgetProvider.scheduleDailyRefresh(context)
        } else {
            DailyQuoteWidgetProvider.cancelDailyRefresh(context)
        }
        DailyQuoteWidgetProvider.updateAllWidgets(context)
        return widgetPreferences.readSnapshot()
    }
}
