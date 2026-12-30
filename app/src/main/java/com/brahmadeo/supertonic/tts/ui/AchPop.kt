package com.brahmadeo.supertonic.tts.ui

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.brahmadeo.supertonic.tts.LearnActivity
import com.brahmadeo.supertonic.tts.ui.theme.Motion
import com.brahmadeo.supertonic.tts.utils.Achievements
import com.brahmadeo.supertonic.tts.utils.Tier
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** A medal at [size]; [shine] 0..1 — a band of light crossing it (below 0 — none). */
@Composable
fun MedalView(look: MedalArt.Look, size: Dp, description: String?, modifier: Modifier = Modifier, shine: () -> Float = { -1f }) {
    val c = LocalContext.current
    val px = with(LocalDensity.current) { size.roundToPx() }
    val img = remember(look.key, px) { Achievements.prepare(c); MedalArt.bitmap(px, look).asImageBitmap() }
    Box(modifier.size(size)) {
        Image(img, contentDescription = description, modifier = Modifier.fillMaxSize())
        if (!look.locked) Canvas(Modifier.fillMaxSize()) {
            val k = shine()
            if (k in 0f..1f) drawIntoCanvas { MedalArt.shine(it.nativeCanvas, this.size.width, look, k) }
        }
    }
}

/**
 * EchoReaderTAT: a medal just earned — slides in at the top over whatever screen is open, turns once, a band of
 * light goes across; a tap opens the collection. Stands beside [UpdateDialogHost]; only the screen in front shows it.
 */
@Composable
fun AchPopHost(hold: Boolean = false) {
    if (hold) return                                                        // while an episode is read: the reward screen shows them in its own place
    val g = Achievements.pops.firstOrNull() ?: return
    if (!LocalWindowInfo.current.isWindowFocused) return
    val c = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val come = remember(g) { Animatable(0f) }
    val turn = remember(g) { Animatable(0f) }
    val light = remember(g) { Animatable(0f) }
    val tier = Color(MedalArt.tierColor(g.medal.tier))
    // (a popup has no insets of its own: the status bar's height is taken here)
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    LaunchedEffect(g) {
        if (Achievements.sound(c)) AchSound.play(g.medal.tier)
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        launch { turn.animateTo(1f, tween(900, easing = Motion.EaseOut)) }
        launch { delay(700); light.animateTo(1f, tween(1100, easing = Motion.EaseOut)); if (g.medal.tier >= Tier.EPIC) { light.snapTo(0f); light.animateTo(1f, tween(1300, easing = Motion.EaseOut)) } }
        come.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 260f))
        delay(if (g.medal.tier >= Tier.EPIC) 5200L else 3800L)
        come.animateTo(0f, tween(260, easing = Motion.EaseOut))
        Achievements.pops.remove(g)
    }
    Popup(alignment = Alignment.TopCenter, properties = PopupProperties(focusable = false, dismissOnClickOutside = false)) {
        Row(Modifier.padding(top = top).padding(horizontal = 12.dp, vertical = 8.dp).widthIn(max = 460.dp).fillMaxWidth()
            .graphicsLayer { translationY = (come.value - 1f) * 40.dp.toPx(); alpha = come.value.coerceIn(0f, 1f) }
            .clip(RoundedCornerShape(22.dp)).background(Color(0xFF17191B))
            .clickable {
                Achievements.pops.clear()
                try { c.startActivity(Intent(c, LearnActivity::class.java).putExtra("tab", 2).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
            }
            .padding(start = 10.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center) {
                // a ring of the rarity's colour spreads once
                Canvas(Modifier.size(76.dp)) {
                    val k = turn.value
                    if (k < 1f) drawCircle(tier.copy(alpha = 0.7f * (1f - k)), radius = this.size.minDimension / 2 * (0.5f + 0.6f * k), style = Stroke(4.dp.toPx() * (1f - k)))
                }
                MedalView(g.look, 72.dp, null, Modifier.graphicsLayer {
                    rotationY = (1f - turn.value) * -360f; cameraDistance = 14f * density
                    val s = 0.6f + 0.4f * turn.value; scaleX = s; scaleY = s
                }) { if (light.value <= 0f || light.value >= 1f) -1f else light.value }
            }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text("Медаль · ${g.medal.tier.title.lowercase()} · +${g.medal.tier.points}", style = MaterialTheme.typography.labelMedium, color = tier.lighter())
                Text(g.medal.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(g.medal.flavor, style = MaterialTheme.typography.bodySmall, color = Color(0xFFC3C8CA), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** For small text on a dark ground. */
internal fun Color.lighter() = Color(red + (1f - red) * 0.45f, green + (1f - green) * 0.45f, blue + (1f - blue) * 0.45f, 1f)

/** A short chime, made here (no file): the rarer the medal, the longer the run of notes. Quiet, over the voice. */
object AchSound {
    private const val RATE = 22050
    private val NOTES = floatArrayOf(659.26f, 987.77f, 1318.51f, 1567.98f, 1975.53f)

    fun samples(t: Tier): ShortArray {
        val n = 2 + t.ordinal.coerceAtMost(3)
        val step = (RATE * 0.095f).toInt(); val tail = (RATE * 0.7f).toInt()
        val out = FloatArray(step * (n - 1) + tail)
        for (i in 0 until n) for (k in 0 until tail) {
            val s = k.toFloat() / RATE
            val a = minOf(1f, k / 60f) * exp(-s * 6.5f)
            val w = 2 * PI.toFloat() * NOTES[i] * s
            out[i * step + k] += a * (sin(w) + 0.35f * sin(2 * w) * exp(-s * 9f) + 0.12f * sin(3.01f * w) * exp(-s * 14f))
        }
        // (faded to nothing at the very end: no click)
        return ShortArray(out.size) { val f = minOf(1f, (out.size - it) / 400f); (out[it] * f * 0.13f * 32767f).toInt().coerceIn(-32768, 32767).toShort() }
    }

    fun play(t: Tier) {
        Thread {
            try {
                val pcm = samples(t)
                val track = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.size * 2).build()
                try {
                    track.write(pcm, 0, pcm.size)
                    track.play()
                    Thread.sleep(pcm.size * 1000L / RATE + 150)
                } finally { track.release() }
            } catch (_: Exception) {}
        }.start()
    }
}

/** A medal as a picture to send: drawn whole, with its title and what it is for. */
object AchShare {
    fun send(c: Context, look: MedalArt.Look, title: String, flavor: String, how: String, from: String, tier: Tier) {
        try {
            Achievements.prepare(c)
            val w = 1080; val h = 1350
            val b = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
            val cv = android.graphics.Canvas(b)
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            p.shader = android.graphics.RadialGradient(w / 2f, 480f, 900f, intArrayOf(look.color, 0xFF17191B.toInt(), 0xFF0E1011.toInt()),
                floatArrayOf(0f, 0.62f, 1f), android.graphics.Shader.TileMode.CLAMP)
            cv.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
            p.shader = null
            cv.save(); cv.translate(210f, 130f); MedalArt.draw(cv, 660f, look); cv.restore()
            val serif = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
            fun text(s: String, y: Float, size: Float, color: Int, face: android.graphics.Typeface?, lines: Int): Float {
                val tp = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textSize = size; this.color = color; typeface = face }
                val l = android.text.StaticLayout.Builder.obtain(s, 0, s.length, tp, 920)
                    .setAlignment(android.text.Layout.Alignment.ALIGN_CENTER).setMaxLines(lines).setEllipsize(android.text.TextUtils.TruncateAt.END).build()
                cv.save(); cv.translate(80f, y); l.draw(cv); cv.restore()
                return y + l.height
            }
            var y = text("${tier.title.uppercase()}  ·  +${tier.points}", 840f, 34f, 0xFFE9D9B0.toInt(), null, 1) + 14f
            y = text(title, y, 76f, -1, serif, 2) + 16f
            y = text(flavor, y, 42f, 0xFFD6DADB.toInt(), null, 3) + 18f
            text(how, y, 34f, 0xFF9AA2A4.toInt(), null, 2)
            text("$from  ·  EchoReaderTAT", 1270f, 32f, 0xFF8C9496.toInt(), null, 1)
            val dir = java.io.File(c.cacheDir, "tts_output").apply { mkdirs() }
            val f = java.io.File(dir, "medal.png")
            f.outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            val uri = androidx.core.content.FileProvider.getUriForFile(c, "${c.packageName}.fileprovider", f)
            c.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Показать медаль"))
        } catch (e: Exception) { android.util.Log.w("AchShare", "not sent: ${e.message}") }
    }
}
