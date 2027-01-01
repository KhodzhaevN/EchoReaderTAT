package com.brahmadeo.supertonic.tts.ui.art

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * EchoReaderTAT: whether the pictures live. The system's «remove animations», the battery saver and the app's own
 * switch («Оформление» → «Живые картинки») all stop them; a still picture is always there instead.
 */
internal object Live {
    private const val KEY = "live_pictures"
    val on = mutableStateOf(true)
    @Volatile private var loaded = false
    private fun p(c: Context) = c.getSharedPreferences("SupertonicPrefs", Context.MODE_PRIVATE)
    fun load(c: Context) { if (!loaded) { loaded = true; on.value = p(c).getBoolean(KEY, true) } }
    fun set(c: Context, v: Boolean) { on.value = v; p(c).edit().putBoolean(KEY, v).apply() }

    fun moving(c: Context): Boolean {
        load(c); if (!on.value) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !ValueAnimator.areAnimatorsEnabled()) return false
        return (c.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode != true
    }
}

/** For the pictures drawn on a computer: there the system says nothing of animations. */
internal var liveAlways = false

@Composable
internal fun rememberLive(): Boolean { val c = LocalContext.current; val on = Live.on.value; return remember(on) { liveAlways || Live.moving(c) } }

/** Seconds since the drawing came up, some [fps] times a second. (A screen that is not seen gets no frames, so nothing runs behind.) */
@Composable
internal fun rememberClock(run: Boolean, fps: Int = 30): State<Float> {
    val t = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(run, fps) { if (run) { var last = 0L; val step = 1_000_000_000L / fps - 4_000_000L
        while (true) withFrameNanos { n -> if (last == 0L) last = n; val d = n - last; if (d >= step) { t.floatValue += minOf(d / 1e9f, 0.1f); last = n } } } }
    return t
}

/**
 * The app's own pictures (assets/art), each read once. The ones not seen for the longest are let go when they take too much: the
 * chip's own memory is not the app's, and nobody else would count it.
 */
internal object Pics {
    private const val ROOM = 72L * 1024 * 1024
    private val mem = LinkedHashMap<String, ImageBitmap>(16, 0.75f, true)
    private fun weight(b: ImageBitmap) = b.width * 4L * b.height
    fun now(name: String): ImageBitmap? = synchronized(mem) { mem[name] }
    private fun keep(key: String, b: ImageBitmap) = synchronized(mem) { mem[key] = b; var sum = mem.values.sumOf { weight(it) }; val i = mem.entries.iterator()
        while (sum > ROOM && i.hasNext()) { val e = i.next(); if (e.key == key) break; sum -= weight(e.value); i.remove() } }
    /** For drawing straight on the screen. */
    fun read(c: Context, name: String): ImageBitmap? = load(c, name, name, true)
    /** For drawing into another picture: kept in the ordinary memory. */
    fun soft(c: Context, name: String): ImageBitmap? = load(c, name, "soft:$name", false)
    private fun load(c: Context, name: String, key: String, chip: Boolean): ImageBitmap? {
        now(key)?.let { return it }
        return try {
            // (pictures the graphics chip keeps itself: half the memory, and nothing is sent to it again)
            val o = BitmapFactory.Options().apply { if (chip && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) inPreferredConfig = Bitmap.Config.HARDWARE }
            val b = c.assets.open("art/$name.webp").use { BitmapFactory.decodeStream(it, null, o) } ?: return null
            b.asImageBitmap().also { keep(key, it) }
        } catch (e: Exception) { android.util.Log.w("Art", "$name: ${e.message}"); null } catch (e: OutOfMemoryError) { null }
    }
}

@Composable
internal fun rememberPic(name: String): State<ImageBitmap?> {
    val c = LocalContext.current.applicationContext ?: LocalContext.current
    return produceState(Pics.now(name), name) { if (value == null) value = withContext(Dispatchers.IO) { Pics.read(c, name) } else value = Pics.now(name) ?: value }
}

/**
 * How the phone is held: x and y from -1 to 1 away from the way it was held a moment ago, smoothed. The gold on the covers
 * shines by it and the hall has depth. One listener for all who look at it; none when nobody does.
 */
internal object Tilt : SensorEventListener {
    val at = mutableStateOf(Offset.Zero)
    private var users = 0; private var x = 0f; private var y = 0f; private var restX = 0f; private var restY = 0f; private var first = true
    private var sm: SensorManager? = null
    fun hold(c: Context) { if (users++ == 0) { val m = c.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
        val s = m.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: m.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        first = true; sm = m; m.registerListener(this, s, SensorManager.SENSOR_DELAY_UI) } }
    fun release() { if (--users == 0) { sm?.unregisterListener(this); sm = null; at.value = Offset.Zero } }
    override fun onSensorChanged(e: SensorEvent) {
        val gx = e.values[0] / 9.81f; val gy = e.values[1] / 9.81f
        if (first) { first = false; restX = gx; restY = gy; x = 0f; y = 0f }
        // the way it is held becomes the rest again, slowly
        restX += (gx - restX) * 0.02f; restY += (gy - restY) * 0.02f
        x += ((gx - restX) * 2.6f - x) * 0.18f; y += ((gy - restY) * 2.6f - y) * 0.18f
        val n = Offset(x.coerceIn(-1f, 1f), y.coerceIn(-1f, 1f)); if ((n - at.value).getDistance() > 0.006f) at.value = n
    }
    override fun onAccuracyChanged(s: Sensor?, a: Int) {}
}

/** The tilt while this is on the screen; still when pictures do not live. */
@Composable
internal fun rememberTilt(live: Boolean): State<Offset> {
    val c = LocalContext.current; val none = remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(live) { if (live) Tilt.hold(c); onDispose { if (live) Tilt.release() } }
    return if (live) Tilt.at else none
}

/** Waits [ms] by the clock of the animations: it goes slower or faster with them, and not at all where they are switched off. */
internal suspend fun pause(ms: Int) { androidx.compose.animation.core.animate(0f, 1f, animationSpec = androidx.compose.animation.core.tween(ms, easing = androidx.compose.animation.core.LinearEasing)) { _, _ -> } }

/** Draws something of [size] round a point [down] below the top middle of its place, and takes no room there. */
internal fun androidx.compose.ui.Modifier.around(size: androidx.compose.ui.unit.Dp, down: androidx.compose.ui.unit.Dp) = layout { m, _ -> val s = size.roundToPx(); val p = m.measure(androidx.compose.ui.unit.Constraints.fixed(s, s)); layout(0, 0) { p.place(-s / 2, down.roundToPx() - s / 2) } }
/** Is drawn [w]×[h] round the point it is put at, and takes no room there. */
internal fun androidx.compose.ui.Modifier.loose(w: androidx.compose.ui.unit.Dp, h: androidx.compose.ui.unit.Dp) = layout { m, _ -> val p = m.measure(androidx.compose.ui.unit.Constraints.fixed(w.roundToPx(), h.roundToPx())); layout(0, 0) { p.place(-p.width / 2, -p.height / 2) } }
/** Goes out past the margins of its column by [x] on both sides: a picture from edge to edge among the text. */
internal fun androidx.compose.ui.Modifier.bleed(x: androidx.compose.ui.unit.Dp) = layout { m, c -> val e = x.roundToPx(); val w = c.maxWidth + 2 * e; val p = m.measure(c.copy(minWidth = w, maxWidth = w)); layout(c.maxWidth, p.height) { p.place(-e, 0) } }
