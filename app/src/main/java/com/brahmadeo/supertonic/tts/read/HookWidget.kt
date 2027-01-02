package com.brahmadeo.supertonic.tts.read

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.RemoteViews
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.brahmadeo.supertonic.tts.R
import com.brahmadeo.supertonic.tts.ui.art.Binding
import com.brahmadeo.supertonic.tts.ui.art.HomePicture
import com.brahmadeo.supertonic.tts.utils.GoalCoach
import kotlinx.coroutines.runBlocking
import java.util.concurrent.Executors
import kotlin.math.sqrt

/**
 * EchoReaderTAT: the home screen widget — the book that waits, in its niche, and the line the reading stopped at. A tap opens
 * the next episode at once. It is drawn whole (HomePicture), for the very size it has on the screen.
 */
class HookWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) { val p = goAsync(); draw(c, ids) { p?.finish() } }
    override fun onAppWidgetOptionsChanged(c: Context, m: AppWidgetManager, id: Int, o: Bundle) { val p = goAsync(); draw(c, intArrayOf(id)) { p?.finish() } }

    companion object {
        /** One at a time, and not on the screen's thread: a picture takes a moment. */
        private val hand = Executors.newSingleThreadExecutor()
        fun refresh(c: Context) = try { val a = c.applicationContext ?: c
            val ids = AppWidgetManager.getInstance(a).getAppWidgetIds(ComponentName(a, HookWidget::class.java)); if (ids.isNotEmpty()) draw(a, ids) {}
            Unit
        } catch (_: Exception) {}

        /** Whether the home screen takes a widget from the app itself (Android 8 and later, not every launcher). */
        fun canPin(c: Context) = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && try { AppWidgetManager.getInstance(c).isRequestPinAppWidgetSupported } catch (_: Exception) { false }
        /** The system asks the reader and puts the widget on the home screen. False — it has to be put there by hand. */
        fun pin(c: Context): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && try { AppWidgetManager.getInstance(c).requestPinAppWidget(ComponentName(c, HookWidget::class.java), null, null) } catch (_: Exception) { false }

        private fun draw(c: Context, ids: IntArray, done: () -> Unit) = hand.execute {
            try { val m = AppWidgetManager.getInstance(c); for (id in ids) m.updateAppWidget(id, view(c, m.getAppWidgetOptions(id))); Log.i("Widget", "drawn: ${ids.size}") }
            catch (e: Exception) { Log.w("Widget", "not drawn: ${e.message}") } catch (e: OutOfMemoryError) { Log.w("Widget", "no memory for it") } finally { done() }
        }

        /** Upright the widget is narrow and tall, on its side — wide and low: two pictures, if the two are not the same. */
        private fun view(c: Context, o: Bundle?): RemoteViews {
            fun dp(k: String, or: Int) = (o?.getInt(k, 0) ?: 0).let { if (it > 0) it else or }
            val w = dp(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 300); val h = dp(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 130); val w2 = dp(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, w); val h2 = dp(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, h)
            val up = one(c, w, h); return if (w2 == w && h2 == h) up else RemoteViews(one(c, w2, h2), up)
        }
        private fun one(c: Context, w: Int, h: Int): RemoteViews = RemoteViews(c.packageName, R.layout.widget_hook).apply {
            val t = told(c); setImageViewBitmap(R.id.hook_picture, picture(c, w, h).asAndroidBitmap()); setContentDescription(R.id.hook_picture, listOf(t.book, t.line, t.note).filter { it.isNotBlank() }.joinToString(". "))
            setOnClickPendingIntent(R.id.hook_root, PendingIntent.getActivity(c, 7500, ReadActivity.intent(c, go = true).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        }

        internal fun told(c: Context): HomePicture.Told { val q = ReadStore.quest(c); val t = q.torchOn(ReadStore.today()); val done = q.todayOn(ReadStore.today()) > 0; val h = ReadStore.hook(c)
            return HomePicture.Told(h?.first ?: "", if (h == null) "Выберите историю: серия на три минуты" else h.second, if (t == 0) "Факел не горит, зажечь: 3 мин" else if (done) "Факел горит $t ${GoalCoach.days(t)}" else "Факел $t ${GoalCoach.days(t)}, ждёт серию") }

        /** [w]×[h] dp. The picture is kept under a million pixels: what is sent to the home screen has a limit. */
        internal fun picture(c: Context, w: Int, h: Int) = run {
            val dm = c.resources.displayMetrics; val k = minOf(dm.density, 3f, sqrt(1_000_000f / (w * h).coerceAtLeast(1))); val d = Density(k, c.resources.configuration.fontScale.coerceIn(0.85f, 1.3f))
            val key = ReadStore.current(c); val all = ReadStore.storiesNow() ?: runBlocking { ReadStore.stories(c) }; val s = if (key == null) all.firstOrNull { it.id == "night_train" } ?: all.firstOrNull() else all.firstOrNull { "s:${it.id}" == key }; val title = s?.title ?: ReadStore.hook(c)?.first ?: "EchoReader"
            val b = if (s != null) Binding.story(s.id, (0xFF000000 or (s.color.toLong() and 0xFFFFFF)).toInt(), s.icon) else Binding.of(title)
            val q = ReadStore.quest(c); val light = if (q.torchOn(ReadStore.today()) == 0) HomePicture.Light.MOON else if (q.todayOn(ReadStore.today()) > 0) HomePicture.Light.FULL else HomePicture.Light.CANDLE
            HomePicture.make(c, TextMeasurer(createFontFamilyResolver(c), d, LayoutDirection.Ltr, 0), (w * k).toInt().coerceAtLeast(60), (h * k).toInt().coerceAtLeast(60), d, b, title, told(c), light)
        }
    }
}
