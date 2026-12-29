package com.brahmadeo.supertonic.tts.read

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.widget.RemoteViews
import com.brahmadeo.supertonic.tts.R
import com.brahmadeo.supertonic.tts.utils.GoalCoach

/** EchoReaderTAT: the home screen widget — the line the reading stopped at. A tap opens the next episode at once. */
class HookWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) { for (id in ids) m.updateAppWidget(id, view(c)) }

    companion object {
        fun refresh(c: Context) = try {
            val m = AppWidgetManager.getInstance(c); val ids = m.getAppWidgetIds(ComponentName(c, HookWidget::class.java))
            if (ids.isNotEmpty()) m.updateAppWidget(ids, view(c))
            Unit
        } catch (_: Exception) {}

        private fun view(c: Context): RemoteViews {
            val hook = ReadStore.hook(c); val q = ReadStore.quest(c); val t = q.torchOn(ReadStore.today()); val done = q.todayOn(ReadStore.today()) > 0
            return RemoteViews(c.packageName, R.layout.widget_hook).apply {
                setTextViewText(R.id.hook_line, hook?.let { h -> h.second.ifEmpty { h.first } } ?: "Выберите историю: серия на три минуты")
                setTextViewText(R.id.hook_note, listOf(if (t > 0) "Факел $t ${GoalCoach.days(t)}" else "Факел не горит", if (done) "сегодня читали" else "читать 3 минуты").joinToString(", "))
                setOnClickPendingIntent(R.id.hook_root, PendingIntent.getActivity(c, 7500, ReadActivity.intent(c, go = true).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            }
        }
    }
}
