package com.brahmadeo.supertonic.tts

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.layout.aspectRatio
import com.brahmadeo.supertonic.tts.ui.art.around
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brahmadeo.supertonic.tts.ui.theme.Motion
import com.brahmadeo.supertonic.tts.ui.theme.SupertonicTheme
import com.brahmadeo.supertonic.tts.utils.GoalCoach
import com.brahmadeo.supertonic.tts.utils.Quotes
import com.brahmadeo.supertonic.tts.utils.ReadingTools
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.random.Random

/**
 * EchoReaderTAT: «Учёба» — the words met in the books, learnt; and how much is read.
 *  - Карточки: the words and phrases from «Мои слова», by spaced repetition (boxes: again today, then in
 *    1, 3, 7, 14, 30, 60 days). Tap — the card turns over (the translation and the phrase it was met in);
 *    «Помню» / «Не помню» or a swipe right / left. 🔊 — said aloud by the phone's voice.
 *  - Прогресс: today's listening against a daily goal (a ring), the days in a row the goal was reached,
 *    the last 7 days, the month and the year, the words learnt.
 *  - Коллекция: the medals — the reader's own and every book's ([com.brahmadeo.supertonic.tts.ui.CollectionPane]).
 * All motion is transform / opacity / drawing only (no size or layout animated).
 */
class LearnActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) =
        super.attachBaseContext(com.brahmadeo.supertonic.tts.utils.AppLanguage.wrap(newBase))

    override fun onStop() {
        super.onStop()
        com.brahmadeo.supertonic.tts.utils.ContexLink.soon(this, force = true)      // the answers — to the common dictionary
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(); super.onCreate(savedInstanceState)
        val tab = intent.getIntExtra("tab", 0)
        setContent { SupertonicTheme { com.brahmadeo.supertonic.tts.ui.AchPopHost(); LearnScreen(startTab = tab, onBack = { finish() }) } }
    }
}

// ============================================================== the cards' memory

internal object Cards {
    private fun p(c: Context) = c.getSharedPreferences("LearnCards", Context.MODE_PRIVATE)
    /** days to the next showing, by box */
    internal val STEPS = intArrayOf(0, 1, 3, 7, 14, 30, 60)
    const val LEARNT_BOX = 3

    class Card(
        val key: String, val front: String, var back: String, val example: String,
        val book: String, val isWord: Boolean, val box: Int, val due: Long, val isNew: Boolean
    )

    private fun keyOf(q: Quotes.Quote) = q.text.trim().lowercase(Locale.ROOT)

    /** For the common dictionary with ContexTAT: the box, the day due, when it was answered (ms); null — never answered. */
    fun record(c: Context, word: String): Triple<Int, Long, Long>? {
        val r = p(c).getString("c:" + word.trim().lowercase(Locale.ROOT), null)?.split(',') ?: return null
        val box = (r.getOrNull(0)?.toIntOrNull() ?: return null).coerceIn(0, STEPS.size - 1)
        val due = r.getOrNull(1)?.toLongOrNull() ?: return null
        // (answers of the older versions have no time: the day it was moved to this box, at noon)
        return Triple(box, due, r.getOrNull(2)?.toLongOrNull() ?: ((due - STEPS[box]) * 86_400_000L + 43_200_000L))
    }
    /** An answer given in ContexTAT. */
    fun keep(c: Context, word: String, box: Int, due: Long, at: Long) =
        p(c).edit().putString("c:" + word.trim().lowercase(Locale.ROOT), "$box,$due,$at").apply()

    fun all(c: Context): List<Card> {
        val prefs = p(c)
        return Quotes.archive(c)
            .filter { it.isWord || it.tr.isNotBlank() }
            .distinctBy { keyOf(it) }
            .map { q ->
                val k = keyOf(q)
                val rec = prefs.getString("c:$k", null)?.split(',')
                val box = rec?.getOrNull(0)?.toIntOrNull() ?: 0
                val due = rec?.getOrNull(1)?.toLongOrNull() ?: 0L
                Card(k, q.text.trim(), q.tr.trim(), if (q.isWord) q.ex.trim() else "", q.book, q.isWord, box, due, rec == null)
            }
    }

    /** What to repeat today: the old ones first (the longest waiting), then up to [newMax] new ones. */
    fun today(c: Context, newMax: Int = 15): List<Card> {
        val now = LocalDate.now().toEpochDay()
        val cards = all(c)
        val old = cards.filter { !it.isNew && it.due <= now }.sortedBy { it.due }
        val fresh = cards.filter { it.isNew }.take(newMax)
        return old + fresh
    }

    /** Remembered: one box up, seen again in its days; not: back to the start (once more today). */
    fun grade(c: Context, card: Card, remembered: Boolean) {
        val box = if (remembered) minOf(card.box + 1, STEPS.size - 1) else 0
        val due = LocalDate.now().toEpochDay() + STEPS[box]
        // (remembered in a row: a medal of its own)
        val combo = if (remembered) p(c).getInt("combo", 0) + 1 else 0
        val e = p(c).edit().putString("c:${card.key}", "$box,$due,${System.currentTimeMillis()}").putInt("reviews", reviews(c) + 1).putInt("combo", combo)
        if (combo > p(c).getInt("combo_best", 0)) e.putInt("combo_best", combo)
        // a word just learnt: counted in its month (the recap)
        if (box == LEARNT_BOX && card.box < LEARNT_BOX) {
            val k = "learnt:" + LocalDate.now().toString().take(7)
            e.putInt(k, p(c).getInt(k, 0) + 1)
        }
        e.apply()
    }

    /** How many times cards were answered, all in all (for the experience points). */
    fun reviews(c: Context): Int = p(c).getInt("reviews", 0)

    fun learnt(c: Context): Int = all(c).count { it.box >= LEARNT_BOX }

    /** The day's goal: small to start with (5–10 minutes are enough to make it a habit). */
    fun goal(c: Context): Int = p(c).getInt("goal_min", 10)
    fun setGoal(c: Context, m: Int) = p(c).edit().putInt("goal_min", m).apply()
}

// ============================================================== the screen

@Composable
internal fun LearnScreen(startTab: Int = 0, onBack: (() -> Unit)?) {
    // (the numbers of the tabs are known outside: 0 cards, 1 progress, 2 collection; the words came later and are 3)
    var tab by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(startTab.coerceIn(0, 3)) }; val row = listOf(0, 3, 1, 2); val c = LocalContext.current
    val wait by androidx.compose.runtime.produceState<Int?>(null, tab) { value = withContext(Dispatchers.IO) { Cards.today(c).size } }
    com.brahmadeo.supertonic.tts.ui.art.RoomPage(com.brahmadeo.supertonic.tts.ui.art.DESK, "Учёба", wait?.let { if (it == 0) "Повторять сегодня нечего" else "Сегодня ждут " + com.brahmadeo.supertonic.tts.read.form(it, "карточка", "карточки", "карточек") }?.replace("ждут 1 ", "ждёт 1 "), onBack, tall = 196.dp, crop = 0.80f,
        below = { com.brahmadeo.supertonic.tts.ui.art.FireTabs(row.map { when (it) { 0 -> "Карточки"; 1 -> "Прогресс"; 2 -> "Коллекция"; else -> "Слова" } }, row.indexOf(tab), { tab = row[it] }) }) {
        // tabs change by a short fade and a slight shift (transform + opacity)
        AnimatedContent(
            targetState = tab,
            transitionSpec = {
                val dir = if (row.indexOf(targetState) > row.indexOf(initialState)) 1 else -1
                (fadeIn(tween(Motion.MEDIUM, easing = Motion.EaseOut)) +
                    slideInHorizontally(tween(Motion.MEDIUM, easing = Motion.EaseOut)) { w -> dir * w / 10 }) togetherWith
                    fadeOut(tween(Motion.SHORT))
            },
            label = "learnTab",
            modifier = Modifier.fillMaxSize()
        ) { t ->
            when (t) { 0 -> CardsPane(); 1 -> ProgressPane(); 3 -> com.brahmadeo.supertonic.tts.ui.WordsPane(); else -> com.brahmadeo.supertonic.tts.ui.CollectionPane(coverage = { CoverageBlock(it) }, loading = { Pulse() }) }
        }
    }
}

// ============================================================== cards

@Composable
private fun CardsPane() {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    var queue by remember { mutableStateOf<List<Cards.Card>?>(null) }
    var done by remember { mutableIntStateOf(0) }
    var total by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        val q = withContext(Dispatchers.IO) { Cards.today(c) }
        queue = q; total = q.size
    }

    // the phone's voice for the word (English)
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        var t: TextToSpeech? = null
        t = TextToSpeech(c) { st ->
            if (st == TextToSpeech.SUCCESS) {
                try { t?.language = Locale.US } catch (_: Exception) {}
                tts = t
            }
        }
        onDispose { try { t?.shutdown() } catch (_: Exception) {} }
    }

    val q = queue
    when {
        q == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Pulse() }
        total == 0 -> EmptyCards()
        q.isEmpty() -> Finished(done)
        else -> {
            val card = q.first()
            Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                // how far: the thread burns down card by card
                val share by animateFloatAsState(if (total == 0) 0f else done.toFloat() / total, tween(500, easing = Motion.EaseOut), label = "cardsShare")
                Row(Modifier.fillMaxWidth().padding(bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) { com.brahmadeo.supertonic.tts.ui.BurntLine(share, Modifier.weight(1f)); Text("$done из $total", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 12.dp)) }

                FlipCard(
                    card = card, left = q.size,
                    speak = tts?.let { e -> { s: String -> e.speak(s, TextToSpeech.QUEUE_FLUSH, null, "w"); Unit } },
                    onGrade = { ok ->
                        scope.launch(Dispatchers.IO) {
                            Cards.grade(c, card, ok)
                            // new medals for the words: looked for now and then, and when the line is done
                            if (ok && (done % 5 == 4 || q.size == 1)) com.brahmadeo.supertonic.tts.utils.Achievements.check(c)
                        }
                        // not remembered: once more at the end of today's line
                        queue = if (ok) q.drop(1) else q.drop(1) + card
                        if (ok) done++
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun FlipCard(card: Cards.Card, left: Int, speak: ((String) -> Unit)?, onGrade: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    var flipped by remember(card.key) { mutableStateOf(false) }
    var back by remember(card.key) { mutableStateOf(card.back) }
    // a word kept without its translation: translated now (offline once the language is there), and kept
    LaunchedEffect(card.key) {
        if (back.isBlank()) {
            val tr = try { com.brahmadeo.supertonic.tts.bi.Interpreter.any(c, card.front, card.example) } catch (_: Exception) { "" }
            if (tr.isNotBlank()) {
                back = tr; card.back = tr
                withContext(Dispatchers.IO) { try { Quotes.setTranslation(c, card.book, card.front, tr) } catch (_: Exception) {} }
            }
        }
    }
    val rot by animateFloatAsState(if (flipped) 180f else 0f, androidx.compose.animation.core.spring(dampingRatio = 0.66f, stiffness = 150f), label = "flip")
    // the card's way out (a throw or a button) and in: transform and opacity only
    val dx = remember(card.key) { Animatable(0f) }; val struck = remember(card.key) { Animatable(0f) }; val enter = remember(card.key) { Animatable(0f) }; val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f; val desk = MaterialTheme.colorScheme.background; val far = with(androidx.compose.ui.platform.LocalDensity.current) { 520.dp.toPx() }; val mark = with(androidx.compose.ui.platform.LocalDensity.current) { 110.dp.toPx() }
    LaunchedEffect(card.key) { enter.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.7f, stiffness = 260f)) }

    fun leave(ok: Boolean, speed: Float = 0f) {
        scope.launch {
            // the stamp comes down, then the card goes
            if (abs(dx.value) < mark) { struck.animateTo(if (ok) 1f else -1f, tween(130)); haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); delay(150) }
            dx.animateTo(if (ok) far else -far, tween(300, easing = androidx.compose.animation.core.FastOutLinearInEasing), speed)
            onGrade(ok)
        }
    }

    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            // the cards still waiting lie under this one
            for (i in minOf(left - 1, 3) downTo 1) com.brahmadeo.supertonic.tts.ui.art.PaperCard(Modifier.fillMaxSize().padding(horizontal = 4.dp).graphicsLayer { rotationZ = floatArrayOf(0f, -1.7f, 1.5f, -0.7f)[i]; translationY = i * 4.dp.toPx() }, dark, deep = (if (dark) 0.14f else 0.05f) * i, hole = desk)
            Box(Modifier.fillMaxSize().padding(horizontal = 4.dp)
                .graphicsLayer {
                    val k = enter.value; val q = dx.value / far
                    translationX = dx.value; translationY = -abs(dx.value) * 0.07f + (1f - k) * 4.dp.toPx(); transformOrigin = TransformOrigin(0.5f, 1.25f); rotationZ = q * 24f - (1f - k) * 1.7f
                    alpha = (k * 3f).coerceIn(0f, 1f) * (1f - ((abs(q) - 0.75f) / 0.25f).coerceIn(0f, 1f))
                }
                .pointerInput(card.key, flipped) {
                    if (!flipped) return@pointerInput
                    val v = androidx.compose.ui.input.pointer.util.VelocityTracker()
                    detectHorizontalDragGestures(onDragStart = { v.resetTracking() },
                        onDragEnd = { val speed = v.calculateVelocity().x
                            if (abs(dx.value) > size.width * 0.28f || abs(speed) > 1600f && speed * dx.value > 0) leave(dx.value > 0, speed)
                            else scope.launch { dx.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.55f, stiffness = 300f), speed) }
                        },
                        onHorizontalDrag = { ch, d -> v.addPosition(ch.uptimeMillis, ch.position); ch.consume(); scope.launch { dx.snapTo(dx.value + d) } }
                    )
                }
                // (it is lifted off the pile while it turns)
                .graphicsLayer { val lift = kotlin.math.sin(Math.toRadians(rot.toDouble().coerceIn(0.0, 180.0))).toFloat(); scaleX = 1f + 0.05f * lift; scaleY = 1f + 0.05f * lift; rotationY = rot; cameraDistance = 16f * density }
                .clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) { flipped = !flipped; haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove) }) {
                // the back is drawn turned over, so it reads the right way after the turn
                com.brahmadeo.supertonic.tts.ui.art.PaperCard(Modifier.fillMaxSize().graphicsLayer { if (rot > 90f) rotationY = 180f }, dark, hole = desk) {
                    if (rot <= 90f) CardFront(card, speak) else CardBack(card, back)
                    // what it will be stamped with, by the way it is pulled
                    val said = { ok: Boolean -> val s = (if (ok) dx.value else -dx.value) / mark; maxOf(s, if (ok) struck.value else -struck.value) }
                    com.brahmadeo.supertonic.tts.ui.art.Stamp("Помню", Color(0xFF1C7A4C), -13f, Modifier.align(Alignment.BottomStart).padding(start = 18.dp, bottom = 52.dp)) { said(true) }
                    com.brahmadeo.supertonic.tts.ui.art.Stamp("Ещё раз", Color(0xFFB23A2C), 12f, Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 52.dp)) { said(false) }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        val buttonsAlpha by animateFloatAsState(if (flipped) 1f else 0f, tween(Motion.MEDIUM, easing = Motion.EaseOut), label = "btns")
        Row(Modifier.fillMaxWidth().graphicsLayer { alpha = buttonsAlpha; translationY = (1f - buttonsAlpha) * 24f }, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            com.brahmadeo.supertonic.tts.ui.Plaque(null, "Не помню", Modifier.weight(1f).height(56.dp)) { if (flipped) leave(false) }
            com.brahmadeo.supertonic.tts.read.FireButton({ if (flipped) leave(true) }, Modifier.weight(1f)) { Text("Помню", style = MaterialTheme.typography.titleMedium) }
        }
        Text(if (flipped) "или смахните: вправо помню, влево нет" else "Коснитесь карточки, чтобы перевернуть",
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 10.dp))
    }
}

/** What stands over the red line of a card: on the left what it is, on the right how well it is known. */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.CardHead(left: String, right: String) { val p = com.brahmadeo.supertonic.tts.ui.art.Paper
    Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(60.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(left, style = com.brahmadeo.supertonic.tts.read.serif(17, 22, p.FADED), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f)); Text(right, style = MaterialTheme.typography.labelLarge, color = p.FADED) } }

@Composable
private fun androidx.compose.foundation.layout.BoxScope.CardFront(card: Cards.Card, speak: ((String) -> Unit)?) { val p = com.brahmadeo.supertonic.tts.ui.art.Paper
    CardHead(if (card.isWord) "Слово" else "Фраза", if (card.box > 0) "уровень ${card.box}" else "новая")
    Column(Modifier.align(Alignment.Center).padding(horizontal = 24.dp, vertical = 66.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(card.front, style = (if (card.isWord) MaterialTheme.typography.displayMedium else MaterialTheme.typography.headlineMedium), color = p.INK, textAlign = TextAlign.Center)
        if (speak != null) IconButton(onClick = { speak(card.front) }, modifier = Modifier.padding(top = 10.dp)) { Icon(Icons.Default.VolumeUp, contentDescription = "Произнести", tint = Color(0xFF8A5A1E), modifier = Modifier.size(28.dp)) }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.CardBack(card: Cards.Card, back: String) { val p = com.brahmadeo.supertonic.tts.ui.art.Paper; val green = Color(0xFF1B5E4B)
    CardHead(card.front, if (card.box > 0) "уровень ${card.box}" else "новая")
    Column(Modifier.align(Alignment.Center).padding(horizontal = 24.dp).padding(top = 66.dp, bottom = 40.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        if (back.isBlank()) Pulse()
        else Text(back, style = MaterialTheme.typography.headlineLarge, color = green, textAlign = TextAlign.Center)
        if (card.example.isNotBlank() && !card.example.equals(card.front, ignoreCase = true)) {
            Spacer(Modifier.height(20.dp))
            // the phrase it was met in, the word in it marked
            val ex = card.example
            val at = ex.lowercase(Locale.ROOT).indexOf(card.front.lowercase(Locale.ROOT))
            val text = buildAnnotatedString {
                if (at >= 0) {
                    append(ex.substring(0, at))
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = green)) { append(ex.substring(at, at + card.front.length)) }
                    append(ex.substring(at + card.front.length))
                } else append(ex)
            }
            Text(text, style = com.brahmadeo.supertonic.tts.read.serif(18, 25, p.INK), textAlign = TextAlign.Center)
        }
        // the same word in another book: a new line for it tells more than the old one said again
        val c = LocalContext.current; var other by remember(card.key) { mutableStateOf<Pair<String, String>?>(null) }
        LaunchedEffect(card.key) { if (card.isWord) other = try { com.brahmadeo.supertonic.tts.read.ReadStore.elsewhere(c, card.front, card.example) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { null } }
        other?.let { (line, book) ->
            Spacer(Modifier.height(18.dp))
            Text("А ещё так:", style = MaterialTheme.typography.labelLarge, color = p.FADED)
            Text(line, style = com.brahmadeo.supertonic.tts.read.serif(17, 24, p.INK), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
            Text(book, style = MaterialTheme.typography.labelMedium, color = p.FADED, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

/** There is nothing to do here yet: the library's cat looks out of the window, and under it what to do about it. */
@Composable
internal fun Quiet(title: String, line: String, below: @Composable () -> Unit = {}) = Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
    com.brahmadeo.supertonic.tts.ui.art.LivingHall(true, MaterialTheme.colorScheme.background, Modifier.fillMaxWidth().aspectRatio(1.36f), room = com.brahmadeo.supertonic.tts.ui.art.CAT, fade = 0.78f, crop = 0.6f, rise = 0.16f)
    Column(Modifier.padding(horizontal = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(line, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp)); below() }
}

@Composable
private fun EmptyCards() = Quiet("Пока нечего повторять", "Коснитесь английского слова в книге и нажмите «В словарик»: оно появится здесь карточкой.") { com.brahmadeo.supertonic.tts.ui.PhrasalEntry(Modifier.padding(top = 26.dp, bottom = 24.dp)) }

@Composable
private fun Finished(done: Int) {
    Box(Modifier.fillMaxSize()) {
        val pop = remember { Animatable(0f) }; LaunchedEffect(Unit) { pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 120f)) }
        Column(Modifier.fillMaxSize().padding(horizontal = 30.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            // the evening's work is done: the torch stands in its own light
            Box(contentAlignment = Alignment.TopCenter) { com.brahmadeo.supertonic.tts.ui.art.Glory(com.brahmadeo.supertonic.tts.ui.art.Fire.FLAME, { pop.value * 0.8f }, Modifier.around(380.dp, 74.dp)); com.brahmadeo.supertonic.tts.ui.art.Torch(150.dp, true, Modifier.graphicsLayer { scaleX = 0.6f + 0.4f * pop.value; scaleY = 0.6f + 0.4f * pop.value }) }
            Text("На сегодня всё!", style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(top = 14.dp))
            Text(if (done > 0) "Повторено: $done. Следующие карточки придут в свой день." else "Новые карточки появятся, когда вы добавите слова.",
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
            com.brahmadeo.supertonic.tts.ui.PhrasalEntry(Modifier.padding(top = 28.dp))
        }
        Confetti()
    }
}

/** A soft pulsing dot row — «loading» without a spinner. */
@Composable
private fun Pulse() {
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "pulse")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (i in 0 until 3) {
            val a by t.animateFloat(0.25f, 1f,
                androidx.compose.animation.core.infiniteRepeatable(
                    tween(600, delayMillis = i * 150, easing = Motion.EaseOut),
                    androidx.compose.animation.core.RepeatMode.Reverse), label = "dot$i")
            Box(Modifier.size(10.dp).graphicsLayer { alpha = a; scaleX = 0.7f + 0.3f * a; scaleY = 0.7f + 0.3f * a }
                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(5.dp)))
        }
    }
}

/** Confetti: drawn on a canvas from one clock (no layout, nothing measured per frame). */
@Composable
private fun Confetti() {
    val colors = listOf(Color(0xFFF2AA45), Color(0xFFE2503A), Color(0xFFFFE2A6), Color(0xFF8ACFAC), Color(0xFFC79A55), Color(0xFF7E2429))
    class P(val x: Float, val vx: Float, val vy: Float, val spin: Float, val size: Float, val color: Color)
    val parts = remember {
        val r = Random(7)
        List(70) { P(r.nextFloat(), (r.nextFloat() - 0.5f) * 0.5f, -(0.6f + r.nextFloat() * 0.7f),
            (r.nextFloat() - 0.5f) * 720f, 6f + r.nextFloat() * 8f, colors[it % colors.size]) }
    }
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(2200, easing = androidx.compose.animation.core.LinearEasing)) }
    Canvas(Modifier.fillMaxSize()) {
        val k = t.value
        if (k >= 1f) return@Canvas
        for (p in parts) {
            // thrown up from the bottom, falling back under gravity, fading at the end
            val x = (p.x + p.vx * k) * size.width
            val y = size.height * (1f + p.vy * k * 1.6f + 1.4f * k * k)
            val a = (1f - k).coerceIn(0f, 1f)
            rotate(p.spin * k, pivot = Offset(x, y)) {
                drawRect(p.color.copy(alpha = a), topLeft = Offset(x, y), size = Size(p.size * density, p.size * density * 0.5f))
            }
        }
    }
}

// ============================================================== progress

@Composable
private fun ProgressPane() {
    val c = LocalContext.current
    var goal by remember { mutableIntStateOf(Cards.goal(c)) }
    class Data(val st: GoalCoach.Stats, val week: List<Int>, val month: Int, val year: Int, val books: Int, val known: Int, val tested: Boolean)
    var data by remember { mutableStateOf<Data?>(null) }; var more by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(goal) {
        data = withContext(Dispatchers.IO) {
            ReadingTools.listen(c, 0, true)
            val st = GoalCoach.stats(c); GoalCoach.bestStreak(c, st)
            val all = c.getSharedPreferences("ReadingTools", 0).all; val now = LocalDate.now()
            fun sum(prefix: String) = (all.filterKeys { it.startsWith("ms:$prefix") }.values.sumOf { (it as? Long) ?: 0L } / 60000L).toInt()
            val books = all.filterKeys { it.startsWith("done:${now.year}") }.values.flatMap { (it as? Set<*>) ?: emptySet<Any>() }.distinct().size
            val read = com.brahmadeo.supertonic.tts.read.ReadStore
            Data(st, (6 downTo 0).map { GoalCoach.minutesOn(c, now.minusDays(it.toLong())) }, sum(now.toString().take(7)), sum(now.toString().take(4)), books, read.known(c), read.tested(c))
        }
    }
    val dd = data
    if (dd == null) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Pulse() }; return }
    val st = dd.st

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        NudgeCard(GoalCoach.nudge(st), st.streak > 0)
        // a week in a row: the goal may grow (asked once a week)
        var raise by remember(st) { mutableStateOf(GoalCoach.raiseTo(c, st)) }
        raise?.let { to ->
            Spacer(Modifier.height(12.dp))
            RaiseCard(goal, to,
                onYes = { goal = to; Cards.setGoal(c, to); GoalCoach.raiseAnswered(c); raise = null },
                onNo = { GoalCoach.raiseAnswered(c); raise = null })
        }
        Spacer(Modifier.height(16.dp))
        GoalRing(st.today, goal)
        Spacer(Modifier.height(20.dp))
        // three numbers that matter: the days, the words, the cards
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile("${st.streak}", if (st.streak == 0) "дней подряд" else "${GoalCoach.days(st.streak)} подряд", Modifier.weight(1f))
            StatTile("${st.learnt} из ${st.words}", "слов выучено", Modifier.weight(1f))
            StatTile("${st.due}", "повторить", Modifier.weight(1f))
        }
        Spacer(Modifier.height(24.dp))
        Text("Последние 7 дней", style = MaterialTheme.typography.titleSmall, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        WeekBars(dd.week, goal)
        Spacer(Modifier.height(20.dp))
        com.brahmadeo.supertonic.tts.ui.VolumeCard()
        com.brahmadeo.supertonic.tts.ui.YearCard(st.today) { c.startActivity(com.brahmadeo.supertonic.tts.ui.YearActivity.intent(c)) }
        Spacer(Modifier.height(16.dp))
        ReminderRow()
        // the goal, the sums, the level, the month: for one who looks for them
        androidx.compose.material3.TextButton(onClick = { more = !more }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) { Text(if (more) "Свернуть" else "Цель, итоги и уровень") }
        if (more) {
            Text("Цель на день", style = MaterialTheme.typography.titleSmall, modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (m in listOf(5, 10, 15, 20, 30, 45, 60))
                    FilterChip(selected = goal == m, onClick = { goal = m; Cards.setGoal(c, m) }, label = { Text("$m мин") })
            }
            Text("День засчитывается и без неё, если прочитана хотя бы одна серия.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(hours(dd.month), "за месяц", Modifier.weight(1f))
                StatTile(hours(dd.year), "за год", Modifier.weight(1f))
                StatTile("${dd.books}", "книг дочитано", Modifier.weight(1f))
            }
            if (dd.tested) Text("Ваш словарь — около ${dd.known / 10 * 10} слов.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth().padding(top = 16.dp))
            Spacer(Modifier.height(20.dp))
            LevelCard(st)
            Spacer(Modifier.height(20.dp))
            RecapCard()
        }
    }
}

private fun hours(min: Int) = if (min < 60) "$min мин" else "${min / 60} ч ${min % 60} мин"

/** Today against the goal: a ring of fuse, and it has burnt as far as one has read. */
@Composable
private fun GoalRing(today: Int, goal: Int) {
    val target = (today.toFloat() / goal.coerceAtLeast(1)).coerceIn(0f, 1f); val sweep = remember { Animatable(0f) }; val cs = MaterialTheme.colorScheme; val dark = cs.surface.luminance() < 0.5f; val art = com.brahmadeo.supertonic.tts.ui.art.Fire
    LaunchedEffect(target) { sweep.animateTo(target, tween(1300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
    val live = com.brahmadeo.supertonic.tts.ui.art.rememberLive(); val t by com.brahmadeo.supertonic.tts.ui.art.rememberClock(live); val sheet by com.brahmadeo.supertonic.tts.ui.art.rememberPic("fire"); val n = com.brahmadeo.supertonic.tts.ui.art.rolling(today)
    Box(Modifier.size(224.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = 9.dp.toPx(); val inset = 24.dp.toPx(); val arc = Size(size.width - inset * 2, size.height - inset * 2); val at = Offset(inset, inset); val k = sweep.value
            drawArc(if (dark) Color(0xFF2E2826) else cs.surfaceContainerHighest, -90f, 360f, false, at, arc, style = Stroke(w)); drawArc(Color.Black.copy(alpha = if (dark) 0.35f else 0.06f), -90f, 360f, false, at, arc, style = Stroke(1.dp.toPx()))
            if (k > 0f) {
                rotate(-90f) { drawArc(androidx.compose.ui.graphics.Brush.sweepGradient(0f to art.EMBER, (k * 0.7f).coerceIn(0.01f, 0.98f) to art.FLAME, k.coerceIn(0.02f, 1f) to art.HEART, 1f to art.EMBER), 0f, 360f * k, false, at, arc, style = Stroke(w, cap = StrokeCap.Round)) }
                // the fire sits at the end of it
                val a = Math.toRadians(360.0 * k - 90); val r = arc.width / 2; val o = Offset(size.width / 2 + r * kotlin.math.cos(a).toFloat(), size.height / 2 + r * kotlin.math.sin(a).toFloat())
                with(art) { halo(o, 34.dp.toPx(), (if (dark) 0.8f else 0.5f) * light(t)); flame(sheet, o + Offset(0f, 3.dp.toPx()), 34.dp.toPx(), t, 2f); if (live) sparks(o, 34.dp.toPx(), t, 4) }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$n", style = MaterialTheme.typography.displayLarge)
            Text("из $goal мин", style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant)
            if (today >= goal) Text("цель есть", style = MaterialTheme.typography.titleSmall, color = cs.primary)
        }
    }
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier = Modifier) = Column(modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(vertical = 13.dp, horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    // (the first number runs up to itself)
    val first = Regex("\\d+").find(value); val n = first?.value?.toIntOrNull()?.let { com.brahmadeo.supertonic.tts.ui.art.rolling(it) }
    Text(if (first != null && n != null) value.replaceRange(first.range, "$n") else value, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}

/** The week in candles: as tall as the minutes of the day; the ones that reached the goal burn. */
@Composable
private fun WeekBars(week: List<Int>, goal: Int) {
    val max = maxOf(goal * 1.15f, (week.maxOrNull() ?: 0).toFloat(), 1f); val days = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс"); val now = LocalDate.now(); val cs = MaterialTheme.colorScheme; val dark = cs.surface.luminance() < 0.5f; val art = com.brahmadeo.supertonic.tts.ui.art.Fire
    val live = com.brahmadeo.supertonic.tts.ui.art.rememberLive(); val t by com.brahmadeo.supertonic.tts.ui.art.rememberClock(live); val sheet by com.brahmadeo.supertonic.tts.ui.art.rememberPic("fire"); val grow = remember { Animatable(0f) }; LaunchedEffect(Unit) { grow.animateTo(1f, tween(1100, easing = androidx.compose.animation.core.LinearEasing)) }
    Column(Modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(156.dp)) {
            val foot = size.height - 6.dp.toPx(); val tall = size.height - 44.dp.toPx(); val step = size.width / 7; val w = 17.dp.toPx(); val gy = foot - tall * goal / max
            drawLine(cs.outline.copy(alpha = 0.7f), Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
            week.forEachIndexed { i, m -> val k = Motion.EaseOut.transform(((grow.value - i * 0.07f) / 0.58f).coerceIn(0f, 1f)); val h = maxOf(tall * m / max, 7.dp.toPx()) * k; val x = step * (i + 0.5f); val top = foot - h; val won = m >= goal
                // the saucer, the wax, the wick
                drawOval(if (dark) Color(0xFF6B4D22) else Color(0xFFC6A266), Offset(x - w * 0.95f, foot - 3.dp.toPx()), Size(w * 1.9f, 7.dp.toPx()))
                val wax = if (m > 0) (if (dark) listOf(Color(0xFFB8A57F), Color(0xFFF3E8CE), Color(0xFFC9B78F)) else listOf(Color(0xFFD9CBA9), Color(0xFFFFFBEF), Color(0xFFDCCDA9))) else if (dark) listOf(Color(0xFF3A3431), Color(0xFF4A423E), Color(0xFF383230)) else listOf(Color(0xFFCFCBC0), Color(0xFFDEDAD0), Color(0xFFC9C5BA))
                drawRoundRect(androidx.compose.ui.graphics.Brush.horizontalGradient(wax, x - w / 2, x + w / 2), Offset(x - w / 2, top), Size(w, h), androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
                if (m > 0) { drawOval((if (dark) Color(0xFFFFF6E0) else Color(0xFFFFFFFF)).copy(alpha = 0.8f), Offset(x - w / 2, top - 2.dp.toPx()), Size(w, 5.dp.toPx())); drawLine(Color(0xFF2A2018), Offset(x, top), Offset(x, top - 5.dp.toPx()), 1.4f.dp.toPx())
                    if (won && k > 0.95f) with(art) { drawRoundRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFFFFB45A).copy(alpha = 0.75f), Color.Transparent), top, top + 26.dp.toPx()), Offset(x - w / 2, top), Size(w, minOf(h, 26.dp.toPx())), androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())); halo(Offset(x, top - 12.dp.toPx()), 26.dp.toPx(), (if (dark) 0.65f else 0.35f) * light(t, i * 2f)); flame(sheet, Offset(x, top - 3.dp.toPx()), 24.dp.toPx(), t, i * 1.9f) } } }
        }
        Row(Modifier.fillMaxWidth()) { week.forEachIndexed { i, m -> val d = now.minusDays((6 - i).toLong())
            Column(Modifier.weight(1f).padding(top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(if (m > 0) "$m" else "–", style = MaterialTheme.typography.titleSmall, color = if (m >= goal) cs.onSurface else cs.onSurfaceVariant); Text(days[d.dayOfWeek.value - 1], style = MaterialTheme.typography.labelMedium, color = if (i == 6) cs.primary else cs.onSurfaceVariant) } } }
    }
}


// ============================================================== motivation

/** The line of the day: what today's reading gives (the streak at stake, the cards waiting…). */
@Composable
private fun NudgeCard(n: Pair<String, String>, lit: Boolean) {
    val k = remember { Animatable(0f) }
    LaunchedEffect(n.first) { k.snapTo(0f); k.animateTo(1f, tween(Motion.MEDIUM + 100, easing = Motion.EaseOut)) }
    Row(Modifier.fillMaxWidth().graphicsLayer { alpha = k.value; translationY = (1f - k.value) * -12f }, verticalAlignment = Alignment.CenterVertically) {
        com.brahmadeo.supertonic.tts.ui.art.Torch(64.dp, lit)
        Column(Modifier.padding(start = 10.dp).weight(1f)) {
            Text(n.first.trimStart { !it.isLetterOrDigit() && it != '«' }, style = MaterialTheme.typography.headlineSmall)
            Text(n.second, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

/** Level and experience: minutes read, cards answered, words learnt, books finished. */
@Composable
private fun LevelCard(st: GoalCoach.Stats) {
    val share = ((st.xp - st.levelFrom).toFloat() / (st.levelTo - st.levelFrom).coerceAtLeast(1)).coerceIn(0f, 1f)
    val fill = remember { Animatable(0f) }
    LaunchedEffect(share) { fill.animateTo(share, tween(900, easing = Motion.EaseOut)) }
    Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(22.dp)),
                    contentAlignment = Alignment.Center) {
                    Text("${st.level}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimary)
                }
                Column(Modifier.padding(start = 12.dp)) {
                    Text("Уровень ${st.level}", style = MaterialTheme.typography.titleMedium)
                    Text("${st.xp} XP · до уровня ${st.level + 1} — ${st.levelTo - st.xp} XP",
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(8.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(4.dp))) {
                Box(Modifier.fillMaxSize()
                    .graphicsLayer { scaleX = fill.value; transformOrigin = TransformOrigin(0f, 0.5f) }
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp)))
            }
            Text("1 мин чтения = 1 XP · ответ карточкой = 3 · выученное слово = 10 · книга = 50",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp))
        }
    }
}

/** The evening reminder: on or off, and at what hour. */
@Composable
private fun ReminderRow() {
    val c = LocalContext.current
    var on by remember { mutableStateOf(GoalCoach.remindOn(c)) }
    var hour by remember { mutableIntStateOf(GoalCoach.remindHour(c)) }
    Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Напоминать о чтении", style = MaterialTheme.typography.titleSmall)
                    Text("Только если день ещё не засчитан", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                androidx.compose.material3.Switch(checked = on, onCheckedChange = { on = it; GoalCoach.setRemind(c, it, hour) })
            }
            if (on) Row(Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (h in listOf(7, 8, 9, 12, 13, 18, 19, 20, 21, 22, 23))
                    FilterChip(selected = hour == h, onClick = { hour = h; GoalCoach.setRemind(c, on, h) }, label = { Text("$h:00") })
            }
        }
    }
}


// ============================================================== «you understand X % of this book»

@Composable
private fun CoverageBlock(path: String) {
    val c = LocalContext.current
    var cov by remember(path) { mutableStateOf<com.brahmadeo.supertonic.tts.utils.BookWords.Coverage?>(null) }
    var none by remember(path) { mutableStateOf(false) }
    LaunchedEffect(path) {
        val r = withContext(Dispatchers.IO) {
            val f = com.brahmadeo.supertonic.tts.utils.BookWords.freq(c, path) ?: return@withContext null
            com.brahmadeo.supertonic.tts.utils.BookWords.coverage(f, com.brahmadeo.supertonic.tts.utils.BookWords.unknownWords(c))
        }
        if (r == null) none = true else cov = r
    }
    val v = cov
    Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(14.dp)) {
            when {
                none -> Text("🧠 Откройте книгу в плеере — посчитаю, сколько слов вам понятно",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                v == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🧠 Считаю слова книги ", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Pulse()
                }
                else -> {
                    // the share counts up when shown
                    val shown = remember(v) { Animatable(0f) }
                    LaunchedEffect(v) { shown.animateTo(v.share * 100f, tween(1100, easing = Motion.EaseOut)) }
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(String.format(Locale("ru"), "%.1f %%", shown.value),
                            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer)
                        Text("  слов книги вам понятно", style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.padding(bottom = 4.dp))
                    }
                    if (v.top.isNotEmpty()) {
                        Text("Чаще всего встречаются незнакомые: " + v.top.joinToString(", ") { "${it.first} (${it.second})" },
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(top = 6.dp))
                        Text(String.format(Locale("ru"), "Выучите их в «Карточках» — станет %.1f %%", v.shareIfTop * 100f),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 4.dp))
                    } else Text("Все слова, что вы переводили, уже выучены 💪", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
    }
}

// ============================================================== a bigger goal

@Composable
private fun RaiseCard(goal: Int, to: Int, onYes: () -> Unit, onNo: () -> Unit) {
    val k = remember { Animatable(0f) }
    LaunchedEffect(Unit) { k.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.6f, stiffness = 300f)) }
    Card(Modifier.fillMaxWidth().graphicsLayer { scaleX = 0.9f + 0.1f * k.value; scaleY = 0.9f + 0.1f * k.value; alpha = k.value.coerceIn(0f, 1f) },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
        Column(Modifier.padding(16.dp)) {
            Text("💪 Неделя подряд! $goal минут — уже легко", style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer)
            Text("Поднять цель до $to минут?", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.padding(top = 2.dp))
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onYes) { Text("Поднять до $to") }
                androidx.compose.material3.TextButton(onClick = onNo) { Text("Пока нет") }
            }
        }
    }
}

// ============================================================== the month's recap

@Composable
private fun RecapCard() {
    val c = LocalContext.current
    var months by remember { mutableStateOf<List<java.time.YearMonth>>(emptyList()) }
    var at by remember { mutableIntStateOf(0) }
    var recap by remember { mutableStateOf<GoalCoach.Recap?>(null) }
    LaunchedEffect(Unit) {
        months = withContext(Dispatchers.IO) { GoalCoach.recapMonths(c) }.ifEmpty { listOf(java.time.YearMonth.now()) }
        // the first days of a month: last month's recap is the interesting one
        at = if (LocalDate.now().dayOfMonth <= 7 && months.size > 1 && months[0] == java.time.YearMonth.now()) 1 else 0
    }
    LaunchedEffect(at, months) {
        val m = months.getOrNull(at) ?: return@LaunchedEffect
        recap = withContext(Dispatchers.IO) { GoalCoach.recap(c, m) }
    }
    val r = recap ?: return
    val name = r.month.month.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, Locale("ru")).replaceFirstChar { it.uppercase() }
    val current = r.month == java.time.YearMonth.now()
    val grad = androidx.compose.ui.graphics.Brush.linearGradient(
        listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary))
    val on = MaterialTheme.colorScheme.onPrimary
    Box(Modifier.fillMaxWidth().background(grad, MaterialTheme.shapes.extraLarge).padding(20.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (at < months.size - 1) at++ }, enabled = at < months.size - 1) {
                    Text("‹", style = MaterialTheme.typography.headlineSmall, color = on)
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Итоги месяца", style = MaterialTheme.typography.labelLarge, color = on.copy(alpha = 0.8f))
                    Text("$name ${r.month.year}" + if (current) " · пока" else "", style = MaterialTheme.typography.titleLarge, color = on)
                }
                IconButton(onClick = { if (at > 0) at-- }, enabled = at > 0) {
                    Text("›", style = MaterialTheme.typography.headlineSmall, color = on)
                }
            }
            Spacer(Modifier.height(12.dp))
            // the numbers count up one after another
            val items = buildList {
                add(Triple("⏱", r.minutes, if (r.minutes >= 60) "мин чтения (${r.minutes / 60} ч ${r.minutes % 60} мин)" else "мин чтения"))
                add(Triple("📅", r.days, "${GoalCoach.days(r.days)} с книгой"))
                if (r.bestDay > 0) add(Triple("🔥", r.bestDay, "мин — лучший день" + (r.bestDate?.let { " (${it.dayOfMonth} число)" } ?: "")))
                add(Triple("🧠", r.wordsAdded, "новых слов, выучено ${r.wordsLearnt}"))
                if (r.books > 0) add(Triple("🎓", r.books, "книг дочитано"))
            }
            items.forEachIndexed { i, (icon, value, label) -> RecapLine(icon, value, label, i, on) }
            if (r.topBook != null) RecapText("🏆 Книга месяца: ${r.topBook}", items.size, on)
            if (r.timeOfDay.isNotEmpty()) RecapText(r.timeOfDay, items.size + 1, on)
            Spacer(Modifier.height(12.dp))
            androidx.compose.material3.OutlinedButton(
                onClick = {
                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(android.content.Intent.EXTRA_TEXT, GoalCoach.recapText(r))
                    try { c.startActivity(android.content.Intent.createChooser(send, "Поделиться итогами")) } catch (_: Exception) {}
                },
                border = androidx.compose.foundation.BorderStroke(1.dp, on.copy(alpha = 0.6f)),
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) { Text("Поделиться", color = on) }
        }
    }
}

@Composable
private fun RecapLine(icon: String, value: Int, label: String, index: Int, on: Color) {
    val k = remember(value, label) { Animatable(0f) }
    val n = remember(value, label) { Animatable(0f) }
    LaunchedEffect(value, label) {
        delay(index * 120L)
        launch { k.animateTo(1f, tween(Motion.MEDIUM + 80, easing = Motion.EaseOut)) }
        n.animateTo(value.toFloat(), tween(900, easing = Motion.EaseOut))
    }
    Row(Modifier.padding(vertical = 4.dp).graphicsLayer { alpha = k.value; translationX = (1f - k.value) * -24f },
        verticalAlignment = Alignment.CenterVertically) {
        Text(icon, fontSize = 20.sp)
        Text(" ${n.value.toInt()} ", style = MaterialTheme.typography.titleLarge, color = on, fontWeight = FontWeight.SemiBold)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = on.copy(alpha = 0.9f))
    }
}

@Composable
private fun RecapText(text: String, index: Int, on: Color) {
    val k = remember(text) { Animatable(0f) }
    LaunchedEffect(text) { delay(index * 120L); k.animateTo(1f, tween(Motion.MEDIUM + 80, easing = Motion.EaseOut)) }
    Text(text, style = MaterialTheme.typography.bodyLarge, color = on,
        modifier = Modifier.padding(vertical = 4.dp).graphicsLayer { alpha = k.value; translationX = (1f - k.value) * -24f })
}
