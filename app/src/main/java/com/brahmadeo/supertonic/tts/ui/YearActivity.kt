package com.brahmadeo.supertonic.tts.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.read.FireButton
import com.brahmadeo.supertonic.tts.read.LightBars
import com.brahmadeo.supertonic.tts.read.Night
import com.brahmadeo.supertonic.tts.read.ReadActivity
import com.brahmadeo.supertonic.tts.read.form
import com.brahmadeo.supertonic.tts.read.serif
import com.brahmadeo.supertonic.tts.ui.theme.SupertonicTheme
import com.brahmadeo.supertonic.tts.utils.YearLights
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** EchoReaderTAT, «Гирлянда года»: the year on one picture, and what it gave. */
class YearActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(com.brahmadeo.supertonic.tts.utils.AppLanguage.wrap(newBase))
    companion object { fun intent(c: Context) = Intent(c, YearActivity::class.java) }
    private val seen = mutableIntStateOf(0)
    override fun onResume() { super.onResume(); seen.intValue++ }
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(); super.onCreate(savedInstanceState)
        setContent { SupertonicTheme { YearScreen(seen.intValue, onBack = { finish() }, onRead = { startActivity(ReadActivity.intent(this, go = true)) }) } }
    }
}

/** The colours of the lamps: fire, coral, mint, ice, rose. */
private val LAMPS = listOf(Color(0xFFFFB23E), Color(0xFFFF7E5C), Color(0xFF6FD9A6), Color(0xFF8CC1FF), Color(0xFFFF93B5))
private val MONTHS = listOf("янв", "фев", "мар", "апр", "май", "июн", "июл", "авг", "сен", "окт", "ноя", "дек")
private val MONTHS_FULL = listOf("Январь", "Февраль", "Март", "Апрель", "Май", "Июнь", "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь")
private val OF_MONTH = listOf("января", "февраля", "марта", "апреля", "мая", "июня", "июля", "августа", "сентября", "октября", "ноября", "декабря")
internal fun lamps(n: Int) = form(n, "огонёк", "огонька", "огоньков")
private fun said(d: LocalDate) = "${d.dayOfMonth} ${OF_MONTH[d.monthValue - 1]}"
private fun time(min: Int) = if (min < 60) "$min мин" else "${min / 60} ч" + if (min % 60 > 0) " ${min % 60} мин" else ""

/**
 * One wire with the lamps of a month, or of its half. [slots] — how many lamps a whole wire has room for; [today] — which of them
 * is today's, 0 — none; [before] — the lamps lit before this wire; [lit] — how many of the year's are on by now: they come on one
 * after another.
 */
@Composable
internal fun Wire(minutes: IntArray, month: Int, today: Int, before: Int, lamp: Dp, modifier: Modifier = Modifier, slots: Int = 31, lit: () -> Float) {
    val n = minutes.count { it > 0 }
    Canvas(modifier.clearAndSetSemantics { contentDescription = "${MONTHS_FULL[month - 1]}: ${lamps(n)}" }) {
        val r = lamp.toPx(); val stem = r * 0.9f; val len = minutes.size; val end = size.width * len / slots; val top = 1.dp.toPx(); val sag = (size.height - top - stem - r * 3f).coerceAtLeast(r)
        // the wire: a slack line from nail to nail
        drawPath(Path().apply { moveTo(0f, top); quadraticTo(end / 2, top + 2 * sag, end, top) }, Night.dim, style = Stroke(1.dp.toPx()))
        var at = before; val on = lit()
        for (i in 0 until len) {
            val u = (i + 0.5f) / len; val x = u * end; val y = top + 4 * sag * u * (1 - u); val o = Offset(x, y + stem + r)
            drawLine(Night.dim, Offset(x, y), Offset(x, y + stem), 1.dp.toPx())
            val m = minutes[i]
            val k = if (m > 0) (on - at).coerceIn(0f, 1f) else 0f; if (m > 0) at++
            if (k > 0f) {
                val c = LAMPS[(i + month * 2) % LAMPS.size]; val bright = if (m < 5) 0.55f else if (m < 15) 0.75f else if (m < 30) 0.9f else 1f
                drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.55f * bright * k), c.copy(alpha = 0f)), o, r * 3.6f), r * 3.6f, o)
                drawCircle(c.copy(alpha = k), r * (0.85f + 0.3f * bright), o)
                drawCircle(Color.White.copy(alpha = 0.7f * bright * k), r * 0.3f, o + Offset(-r * 0.28f, -r * 0.3f))
            } else { drawCircle(Night.wall, r * 0.85f, o); drawCircle(Night.edge, r * 0.85f, o, style = Stroke(1.dp.toPx())) }
            if (i + 1 == today) drawCircle(Night.text, r * 1.9f, o, style = Stroke(1.2.dp.toPx()))
        }
    }
}

/** The wires of the year: twelve. The very first year begins with its first lamp, and while that is a month or two, the lamps are big. */
@Composable
internal fun YearWires(y: YearLights, small: Boolean, first: Boolean, modifier: Modifier = Modifier, lit: () -> Float = { Float.MAX_VALUE }) = Column(modifier) {
    val now = if (y.today > 0) y.day(y.today) else null; var before = 0
    val from = if (first && y.lamps > 0) y.day(y.minutes.indexOfFirst { it > 0 } + 1).monthValue else 1; val halves = from >= 11
    val row = if (halves) (if (small) 44.dp else 56.dp) else if (small) 25.dp else 31.dp; val lamp = if (halves) (if (small) 5.dp else 6.dp) else if (small) 2.7.dp else 3.4.dp
    for (m in from..12) { val days = remember(y, m) { y.month(m) }
        for (half in if (halves) listOf(0 until 16, 16 until days.size) else listOf(days.indices)) { val part = remember(days, half) { days.copyOfRange(half.first, half.last + 1) }
            Row(Modifier.fillMaxWidth().height(row), verticalAlignment = Alignment.Top) {
                Text(if (half.first == 0) MONTHS[m - 1] else "", style = MaterialTheme.typography.labelMedium, color = Night.muted, modifier = Modifier.width(36.dp))
                Wire(part, m, if (now?.monthValue == m && now.dayOfMonth - 1 in half) now.dayOfMonth - half.first else 0, before, lamp, Modifier.weight(1f).height(row), if (halves) 16 else 31, lit)
            }
            before += part.count { it > 0 } } }
}

@Composable
internal fun YearScreen(tick: Int, onBack: () -> Unit, onRead: () -> Unit) {
    val c = LocalContext.current; val scope = rememberCoroutineScope(); val now = remember(tick) { LocalDate.now() }
    val years by produceState(listOf(now.year), tick) { value = withContext(Dispatchers.IO) { YearLights.years(c, now) } }
    // the first days of January: the year that has just gone is the one to be looked at, till the new one has a lamp
    var picked by remember { mutableStateOf<Int?>(null) }
    val y by produceState<Pair<YearLights, YearLights.Told>?>(null, tick, picked, years) { value = withContext(Dispatchers.IO) {
        val year = picked ?: YearLights.of(c, now.year, now).let { if (it.lamps == 0 && now.year - 1 in years) now.year - 1 else now.year }
        YearLights.of(c, year, now) to YearLights.told(c, year) } }
    LightBars()
    val panel = rememberGraphicsLayer()
    Column(Modifier.fillMaxSize().background(Night.stone).verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = Night.text) }
            Text("", Modifier.weight(1f))
            if (years.size > 1) for (n in years.sorted().takeLast(3)) TextButton(onClick = { picked = n }) { Text("$n", style = MaterialTheme.typography.titleMedium, color = if (n == y?.first?.year) Night.flame else Night.muted) }
        }
        val x = y ?: return@Column; val lights = x.first
        val lit = remember(lights.year) { Animatable(0f) }
        LaunchedEffect(lights) { lit.animateTo(lights.lamps.toFloat(), tween((300 + 60 * lights.lamps).coerceAtMost(1_800), easing = LinearEasing)) }
        Column(Modifier.drawWithContent { panel.record { this@drawWithContent.drawContent() }; drawLayer(panel) }) { YearPanel(lights, x.second, first = lights.year == years.min()) { lit.value } }
        Column(Modifier.padding(horizontal = 22.dp).padding(top = 4.dp, bottom = 24.dp)) {
            if (lights.lamps > 0) FireButton({ scope.launch { try { share(c, panel.toImageBitmap().asAndroidBitmap(), lights.year) } catch (e: CancellationException) { throw e } catch (e: Exception) { android.util.Log.w("Year", "not sent: ${e.message}") } } }, Modifier.fillMaxWidth()) { Text("Поделиться картинкой", style = MaterialTheme.typography.titleMedium) }
            else if (lights.year == now.year) FireButton(onRead, Modifier.fillMaxWidth()) { Text("Зажечь первый огонёк", style = MaterialTheme.typography.titleMedium) }
        }
    }
}

/** What goes into the picture: the year, its wires, its numbers. */
@Composable
internal fun YearPanel(y: YearLights, told: YearLights.Told, first: Boolean, lit: () -> Float) = Column(Modifier.fillMaxWidth().background(Night.stone).padding(horizontal = 22.dp).padding(bottom = 18.dp)) {
    Text("${y.year}", style = serif(68, 72, Night.text))
    val day = y.minutes.indexOfFirst { it > 0 } + 1
    Text(when { y.lamps == 0 -> "Пока темно. Первый огонёк зажжёт одна серия на три минуты."; y.lamps == 1 -> "Первый огонёк зажёгся ${said(y.day(day))}."
        else -> form(y.lamps, "день", "дня", "дней") + " с английским. Первый огонёк зажёгся ${said(y.day(day))}." }, style = serif(20, 28, Night.text), modifier = Modifier.padding(top = 2.dp, bottom = 22.dp))
    YearWires(y, small = false, first = first, lit = lit)
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (y.total > 0) Fact(time(y.total), "чтения и слушания")
        if (told.episodes > 0) Fact("${told.episodes}", form(told.episodes, "серия", "серии", "серий").substringAfter(' ') + " по три минуты")
        if (told.words > 0) Fact("${told.words}", form(told.words, "новое слово", "новых слова", "новых слов").substringAfter(' ') + if (told.learnt > 0) ", выучено ${told.learnt}" else "")
        else if (told.learnt > 0) Fact("${told.learnt}", form(told.learnt, "слово выучено", "слова выучено", "слов выучено").substringAfter(' '))
        if (y.row > 1) Fact("${y.row}", form(y.row, "день", "дня", "дней").substringAfter(' ') + " подряд без пропуска")
        if (y.best > 0 && y.lamps > 1) Fact(time(y.minutes[y.best - 1]), "самый долгий день, ${said(y.day(y.best)).replace(' ', '\u00A0')}")
        if (told.books > 0) Fact("${told.books}", form(told.books, "книга дочитана", "книги дочитаны", "книг дочитано").substringAfter(' '))
        if (told.book != null) Fact(time(told.bookMinutes), "с книгой «${told.book}»")
    }
    Text("EchoReaderTAT", style = MaterialTheme.typography.labelLarge, color = Night.muted, modifier = Modifier.padding(top = 18.dp))
}

@Composable
private fun Fact(number: String, what: String) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text(number, style = serif(20, 26, Night.flame), modifier = Modifier.width(118.dp)); Text(what, style = MaterialTheme.typography.bodyLarge, color = Night.text, modifier = Modifier.weight(1f))
}

/** On the holidays it hangs in the hall itself: a lamp of coloured glass for every day of the month; they twinkle by turns, and the days with English burn. */
@Composable
internal fun Garland(tick: Int, modifier: Modifier = Modifier, onYear: () -> Unit) {
    val c = LocalContext.current; val now = remember(tick) { LocalDate.now() }; val y by produceState<YearLights?>(null, tick) { value = withContext(Dispatchers.IO) { YearLights.of(c, now.year, now) } }
    val days = remember(y) { y?.month(now.monthValue) ?: IntArray(now.lengthOfMonth()) }; val live = com.brahmadeo.supertonic.tts.ui.art.rememberLive(); val t by com.brahmadeo.supertonic.tts.ui.art.rememberClock(live, 20); val n = days.count { it > 0 }
    Canvas(modifier.fillMaxWidth().height(58.dp).clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null, onClickLabel = "Гирлянда года", onClick = onYear).clearAndSetSemantics { contentDescription = "Гирлянда: ${lamps(n)} за ${MONTHS_FULL[now.monthValue - 1].lowercase()}" }) {
        val arcs = 3; val each = size.width / arcs; val sag = size.height * 0.42f; val w = 2.9f.dp.toPx(); val wire = Color(0xFF241C18)
        for (a in 0 until arcs) drawPath(Path().apply { moveTo(a * each, 3.dp.toPx()); quadraticTo((a + 0.5f) * each, 3.dp.toPx() + 2 * sag, (a + 1) * each, 3.dp.toPx()) }, wire, style = Stroke(1.3.dp.toPx()))
        for (i in days.indices) { val p = (i + 0.5f) / days.size * arcs; val a = p.toInt().coerceAtMost(arcs - 1); val u = p - a; val x = p * each; val yy = 3.dp.toPx() + 4 * sag * u * (1 - u); val col = LAMPS[i % LAMPS.size]; val won = days[i] > 0
            // (each breathes at its own pace; one in five is bright at any moment)
            val k = if (won) 0.92f + 0.08f * kotlin.math.sin(t * 2.1f + i) else 0.34f + 0.50f * Math.pow((0.5 + 0.5 * kotlin.math.sin(t * 0.9f + i * 2.4f)), 3.0).toFloat(); val o = Offset(x, yy + 7.dp.toPx())
            drawCircle(Brush.radialGradient(listOf(col.copy(alpha = (if (won) 0.75f else 0.42f) * k), col.copy(alpha = 0f)), o, w * (if (won) 6.5f else 4.6f)), w * 6.5f, o, blendMode = androidx.compose.ui.graphics.BlendMode.Plus)
            drawRect(wire, Offset(x - w * 0.55f, yy), androidx.compose.ui.geometry.Size(w * 1.1f, 3.2f.dp.toPx())); drawOval(androidx.compose.ui.graphics.lerp(androidx.compose.ui.graphics.lerp(col, Color.Black, 0.55f), androidx.compose.ui.graphics.lerp(col, Color.White, 0.35f), k), Offset(x - w, yy + 2.6f.dp.toPx()), androidx.compose.ui.geometry.Size(w * 2, w * 2.9f)); drawOval(Color.White.copy(alpha = 0.25f + 0.6f * k), Offset(x - w * 0.55f, yy + 3.8f.dp.toPx()), androidx.compose.ui.geometry.Size(w * 0.6f, w * 1.0f)) }
    }
}

/** «Прогресс»: the whole year in small. */
@Composable
internal fun YearCard(tick: Int, onYear: () -> Unit) {
    val c = LocalContext.current; val now = remember(tick) { LocalDate.now() }; val y by produceState<Pair<YearLights, Boolean>?>(null, tick) { value = withContext(Dispatchers.IO) { YearLights.of(c, now.year, now) to (YearLights.years(c, now).min() == now.year) } }
    val (x, first) = y ?: return
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Night.stone).clickable(onClick = onYear).padding(start = 18.dp, end = 14.dp, top = 16.dp, bottom = 10.dp)) {
        Row(Modifier.fillMaxWidth().padding(end = 4.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) { Text("Гирлянда ${x.year} года", style = MaterialTheme.typography.titleMedium, color = Night.text, modifier = Modifier.weight(1f)); Text(if (x.lamps == 0) "ждёт первого" else lamps(x.lamps), style = MaterialTheme.typography.labelLarge, color = Night.flame) }
        YearWires(x, small = true, first = first)
    }
}

private suspend fun share(c: Context, picture: android.graphics.Bitmap, year: Int) {
    val uri = withContext(Dispatchers.IO) { val dir = java.io.File(c.cacheDir, "tts_output").apply { mkdirs() }; val f = java.io.File(dir, "english-$year.png")
        f.outputStream().use { picture.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }; androidx.core.content.FileProvider.getUriForFile(c, "${c.packageName}.fileprovider", f) }
    c.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Показать мой год"))
}
