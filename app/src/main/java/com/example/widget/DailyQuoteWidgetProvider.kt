package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.AppDatabase
import com.example.data.DailyQuoteSeeds
import com.example.data.WidgetPreferences
import com.example.data.WidgetTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Calendar

private const val TAG = "DailyQuoteWidget"

class DailyQuoteWidgetProvider : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        val prefs = WidgetPreferences(context)
        if (prefs.readSnapshot().autoDailyEnabled) {
            scheduleDailyRefresh(context)
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        cancelDailyRefresh(context)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        scope.launch {
            try {
                rotateIfNewDay(context, forceNext = false)
                val snapshot = WidgetPreferences(context).readSnapshot()
                appWidgetIds.forEach { widgetId ->
                    val views = buildRemoteViews(context, snapshot)
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error updating widget", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        when (action) {
            ACTION_REFRESH_QUOTE -> {
                val pendingResult = goAsync()
                scope.launch {
                    try {
                        rotateIfNewDay(context, forceNext = true)
                        updateAllWidgets(context)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error cycling widget quote", e)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            ACTION_DAILY_ROTATE,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val pendingResult = goAsync()
                scope.launch {
                    try {
                        if (WidgetPreferences(context).readSnapshot().autoDailyEnabled) {
                            rotateIfNewDay(context, forceNext = false)
                        }
                        updateAllWidgets(context)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error handling daily rotation", e)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_REFRESH_QUOTE = "com.example.widget.ACTION_REFRESH_QUOTE"
        const val ACTION_DAILY_ROTATE = "com.example.widget.ACTION_DAILY_ROTATE"
        const val EXTRA_QUOTE_ID = "extra_quote_id"
        const val EXTRA_FROM_WIDGET = "extra_from_widget"

        private const val REQUEST_CODE_OPEN_DETAIL = 2001
        private const val REQUEST_CODE_REFRESH = 2002
        private const val REQUEST_CODE_DAILY_ALARM = 2003

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        suspend fun rotateIfNewDay(context: Context, forceNext: Boolean) {
            val prefs = WidgetPreferences(context)
            val snapshot = prefs.readSnapshot()
            val today = WidgetPreferences.todayKey()
            val shouldRotate = forceNext || (snapshot.autoDailyEnabled && snapshot.dateKey != today)
            if (!shouldRotate) return

            val dao = AppDatabase.getInstance(context).quoteDao()
            if (dao.count() == 0) {
                dao.insertAll(DailyQuoteSeeds.entries)
            }
            val quotes = dao.getAllOnce()
            if (quotes.isEmpty()) return

            val nextIndex = if (forceNext) {
                (prefs.getLastRotationIndex() + 1) % quotes.size
            } else {
                val daySeed = Calendar.getInstance().get(Calendar.DAY_OF_YEAR) +
                    Calendar.getInstance().get(Calendar.YEAR) * 366
                daySeed % quotes.size
            }

            val selected = quotes[nextIndex]
            prefs.setLastRotationIndex(nextIndex)
            prefs.saveQuoteForWidget(selected, dateKey = today)
        }

        fun updateAllWidgets(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val componentName = ComponentName(context, DailyQuoteWidgetProvider::class.java)
            val widgetIds = appWidgetManager.getAppWidgetIds(componentName)
            if (widgetIds.isEmpty()) return

            val snapshot = WidgetPreferences(context).readSnapshot()
            widgetIds.forEach { widgetId ->
                appWidgetManager.updateAppWidget(widgetId, buildRemoteViews(context, snapshot))
            }
        }

        fun scheduleDailyRefresh(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, DailyQuoteWidgetProvider::class.java).apply {
                action = ACTION_DAILY_ROTATE
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_DAILY_ALARM,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val calendar = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 5)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            // Use inexact repeating alarm so no special exact-alarm permission is required.
            alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                calendar.timeInMillis,
                AlarmManager.INTERVAL_DAY,
                pendingIntent
            )
            Log.d(TAG, "Scheduled daily widget refresh starting at ${calendar.time}")
        }

        fun cancelDailyRefresh(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, DailyQuoteWidgetProvider::class.java).apply {
                action = ACTION_DAILY_ROTATE
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_DAILY_ALARM,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }

        private fun buildRemoteViews(
            context: Context,
            snapshot: com.example.data.WidgetSnapshot
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_daily_quote)

            val bgRes = when (snapshot.theme) {
                WidgetTheme.NIGHT -> R.drawable.widget_bg_night
                WidgetTheme.ASH -> R.drawable.widget_bg_ash
            }
            views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)
            val heroBackdropRes = com.example.ui.components.QuoteBackdropResolver.resolveForEmotion(
                emotion = snapshot.emotion,
                quoteId = snapshot.quoteId
            )
            views.setImageViewResource(R.id.widget_bg_image, heroBackdropRes)
            views.setTextViewText(R.id.widget_emotion, snapshot.emotion)
            views.setTextViewText(R.id.widget_quote_text, "“${snapshot.text}”")
            views.setTextViewText(R.id.widget_date, "ECOS · ${snapshot.displayDate}")

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_QUOTE_ID, snapshot.quoteId)
                putExtra(EXTRA_FROM_WIDGET, true)
                action = "com.example.ACTION_OPEN_QUOTE_${snapshot.quoteId}"
            }
            val openPendingIntent = PendingIntent.getActivity(
                context,
                REQUEST_CODE_OPEN_DETAIL,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            // Both "Ver más" button and quote text open the full reflection detail screen.
            views.setOnClickPendingIntent(R.id.widget_btn_more, openPendingIntent)
            views.setOnClickPendingIntent(R.id.widget_quote_text, openPendingIntent)

            val refreshIntent = Intent(context, DailyQuoteWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_QUOTE
            }
            val refreshPendingIntent = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_REFRESH,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_refresh, refreshPendingIntent)

            return views
        }
    }
}
