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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LearnScreen(startTab: Int = 0, onBack: () -> Unit) {
    // (the numbers of the tabs are known outside: 0 cards, 1 progress, 2 collection; the words came later and are 3)
    var tab by remember { mutableIntStateOf(startTab.coerceIn(0, 3)) }; val row = listOf(0, 3, 1, 2)
    Scaffold(topBar = {
        Column {
            TopAppBar(
                title = { Text("Учёба") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад") }
                }
            )
            TabRow(selectedTabIndex = row.indexOf(tab)) { for (n in row) Tab(selected = tab == n, onClick = { tab = n }, text = { Text(when (n) { 0 -> "Карточки"; 1 -> "Прогресс"; 2 -> "Коллекция"; else -> "Слова" }, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Visible, style = MaterialTheme.typography.titleSmall.copy(letterSpacing = androidx.compose.ui.unit.TextUnit(0f, androidx.compose.ui.unit.TextUnitType.Sp))) }) }
        }
    }) { pad ->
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
            modifier = Modifier.padding(pad).fillMaxSize()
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
                // how far: a thin line that grows (scaleX — not a new width)
                val share by animateFloatAsState(
                    if (total == 0) 0f else done.toFloat() / total, tween(Motion.MEDIUM, easing = Motion.EaseOut), label = "cardsShare")
                Box(Modifier.fillMaxWidth().height(4.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(2.dp))) {
                    Box(Modifier.fillMaxSize()
                        .graphicsLayer { scaleX = share; transformOrigin = TransformOrigin(0f, 0.5f) }
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)))
                }
                Text("$done из $total", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp, bottom = 16.dp))

                FlipCard(
                    card = card,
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
private fun FlipCard(card: Cards.Card, speak: ((String) -> Unit)?, onGrade: (Boolean) -> Unit, modifier: Modifier = Modifier) {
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
    val rot by animateFloatAsState(if (flipped) 180f else 0f, tween(420, easing = Motion.EaseOut), label = "flip")
    // the card's way out (a swipe or a button) and in: transform and opacity only
    val dx = remember(card.key) { Animatable(0f) }
    val enter = remember(card.key) { Animatable(0f) }
    LaunchedEffect(card.key) { enter.animateTo(1f, tween(Motion.MEDIUM + 60, easing = Motion.EaseOut)) }

    fun leave(ok: Boolean) {
        scope.launch {
            dx.animateTo(if (ok) 1400f else -1400f, tween(Motion.MEDIUM, easing = Motion.EaseOut))
            onGrade(ok)
        }
    }

    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.weight(1f).fillMaxWidth()
                .graphicsLayer {
                    translationX = dx.value
                    rotationZ = dx.value / 60f
                    alpha = enter.value * (1f - (abs(dx.value) / 1400f).coerceIn(0f, 1f))
                    val s = 0.92f + 0.08f * enter.value
                    scaleX = s; scaleY = s
                }
                .pointerInput(card.key, flipped) {
                    if (!flipped) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (abs(dx.value) > size.width * 0.28f) leave(dx.value > 0)
                            else scope.launch { dx.animateTo(0f, tween(Motion.MEDIUM, easing = Motion.EaseOut)) }
                        },
                        onHorizontalDrag = { ch, d -> ch.consume(); scope.launch { dx.snapTo(dx.value + d) } }
                    )
                }
        ) {
            Card(
                modifier = Modifier.fillMaxSize()
                    .graphicsLayer { rotationY = rot; cameraDistance = 14f * density }
                    .clickable { flipped = !flipped },
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                // the back is drawn turned over, so it reads the right way after the turn
                Box(Modifier.fillMaxSize().graphicsLayer { if (rot > 90f) rotationY = 180f }.padding(24.dp),
                    contentAlignment = Alignment.Center) {
                    if (rot <= 90f) CardFront(card, speak) else CardBack(card, back)
                }
            }
            // what the colour of a swipe means: green right, red left
            val hint = (dx.value / 400f).coerceIn(-1f, 1f)
            if (hint != 0f) Box(Modifier.fillMaxSize()
                .graphicsLayer { alpha = abs(hint) * 0.18f }
                .background(if (hint > 0) Color(0xFF2E7D32) else Color(0xFFC62828), MaterialTheme.shapes.extraLarge))
        }
        Spacer(Modifier.height(16.dp))
        val buttonsAlpha by animateFloatAsState(if (flipped) 1f else 0f, tween(Motion.MEDIUM, easing = Motion.EaseOut), label = "btns")
        Row(Modifier.fillMaxWidth().graphicsLayer { alpha = buttonsAlpha; translationY = (1f - buttonsAlpha) * 24f },
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FilledTonalButton(onClick = { if (flipped) leave(false) }, enabled = flipped, modifier = Modifier.weight(1f).height(52.dp)) {
                Text("Не помню")
            }
            Button(onClick = { if (flipped) leave(true) }, enabled = flipped, modifier = Modifier.weight(1f).height(52.dp)) {
                Text("Помню")
            }
        }
        Text(if (flipped) "или смахните: вправо — помню, влево — нет" else "коснитесь карточки, чтобы перевернуть",
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 10.dp))
    }
}

@Composable
private fun CardFront(card: Cards.Card, speak: ((String) -> Unit)?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(card.front, style = if (card.isWord) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
        if (speak != null) IconButton(onClick = { speak(card.front) }, modifier = Modifier.padding(top = 8.dp)) {
            Icon(Icons.Default.VolumeUp, contentDescription = "Произнести", tint = MaterialTheme.colorScheme.primary)
        }
        if (card.box > 0) Text("уровень ${card.box}", style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun CardBack(card: Cards.Card, back: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.verticalScroll(rememberScrollState())) {
        Text(card.front, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        if (back.isBlank()) Pulse()
        else Text(back, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center)
        if (card.example.isNotBlank() && !card.example.equals(card.front, ignoreCase = true)) {
            Spacer(Modifier.height(20.dp))
            // the phrase it was met in, the word in it marked
            val ex = card.example
            val at = ex.lowercase(Locale.ROOT).indexOf(card.front.lowercase(Locale.ROOT))
            val text = buildAnnotatedString {
                append("«")
                if (at >= 0) {
                    append(ex.substring(0, at))
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)) {
                        append(ex.substring(at, at + card.front.length))
                    }
                    append(ex.substring(at + card.front.length))
                } else append(ex)
                append("»")
            }
            Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        }
        // the same word in another book: a new line for it tells more than the old one said again
        val c = LocalContext.current; var other by remember(card.key) { mutableStateOf<Pair<String, String>?>(null) }
        LaunchedEffect(card.key) { if (card.isWord) other = try { com.brahmadeo.supertonic.tts.read.ReadStore.elsewhere(c, card.front, card.example) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { null } }
        other?.let { (line, book) ->
            Spacer(Modifier.height(18.dp))
            Text("А ещё так:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(line, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
            Text(book, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun EmptyCards() {
    Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text("📚", fontSize = 56.sp)
        Spacer(Modifier.height(16.dp))
        Text("Пока нечего повторять", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text("Коснитесь английского слова в книге и нажмите «В словарик»: оно появится здесь карточкой.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        com.brahmadeo.supertonic.tts.ui.PhrasalEntry(Modifier.padding(top = 32.dp))
    }
}

@Composable
private fun Finished(done: Int) {
    Box(Modifier.fillMaxSize()) {
        Confetti()
        Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally) {
            val pop = remember { Animatable(0.6f) }
            LaunchedEffect(Unit) { pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 300f)) }
            Text("🎉", fontSize = 64.sp, modifier = Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value })
            Spacer(Modifier.height(16.dp))
            Text("На сегодня всё!", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            Text(if (done > 0) "Повторено: $done. Следующие карточки придут в свой день." else "Новые карточки появятся, когда вы добавите слова.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            com.brahmadeo.supertonic.tts.ui.PhrasalEntry(Modifier.padding(top = 32.dp))
        }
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
    val colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary,
        Color(0xFFE57373), Color(0xFFFFD54F), Color(0xFF81C784), Color(0xFF64B5F6))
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
        NudgeCard(GoalCoach.nudge(st))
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
            StatTile(if (st.streak > 0) "🔥 ${st.streak}" else "—", if (st.streak == 0) "дни подряд" else "${GoalCoach.days(st.streak)} подряд", Modifier.weight(1f), glow = st.streak > 0)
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

/** Today against the goal: a ring that fills from zero when shown (drawing only). */
@Composable
private fun GoalRing(today: Int, goal: Int) {
    val target = (today.toFloat() / goal.coerceAtLeast(1)).coerceIn(0f, 1f)
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(target) { sweep.animateTo(target, tween(900, easing = Motion.EaseOut)) }
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val fill = MaterialTheme.colorScheme.primary
    val reached = today >= goal
    Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = 16.dp.toPx()
            val inset = w / 2
            val arcSize = Size(size.width - w, size.height - w)
            drawArc(track, -90f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(w, cap = StrokeCap.Round))
            if (sweep.value > 0f)
                drawArc(fill, -90f, 360f * sweep.value, false, Offset(inset, inset), arcSize, style = Stroke(w, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$today", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.SemiBold)
            Text("из $goal мин", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (reached) Text("цель есть ✓", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier = Modifier, glow: Boolean = false) {
    // a tile appears by fading and rising a little; the streak's flame breathes softly
    val k = remember { Animatable(0f) }
    LaunchedEffect(Unit) { k.animateTo(1f, tween(Motion.MEDIUM + 80, easing = Motion.EaseOut)) }
    val breathe = if (glow) {
        val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "glow")
        val v by t.animateFloat(1f, 1.06f, androidx.compose.animation.core.infiniteRepeatable(
            tween(1200, easing = Motion.EaseOut), androidx.compose.animation.core.RepeatMode.Reverse), label = "glowV")
        v
    } else 1f
    Card(modifier.graphicsLayer { alpha = k.value; translationY = (1f - k.value) * 16f },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge, maxLines = 1,
                modifier = Modifier.graphicsLayer { scaleX = breathe; scaleY = breathe })
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center)
        }
    }
}

/** Seven bars that grow up one after another (scaleY from the bottom); the goal is a dashed line. */
@Composable
private fun WeekBars(week: List<Int>, goal: Int) {
    val max = maxOf(goal, week.maxOrNull() ?: 0, 1)
    val days = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
    val now = LocalDate.now()
    val primary = MaterialTheme.colorScheme.primary
    val soft = MaterialTheme.colorScheme.primaryContainer
    val line = MaterialTheme.colorScheme.outline
    Box(Modifier.fillMaxWidth().height(160.dp)) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
            week.forEachIndexed { i, m ->
                val grow = remember { Animatable(0f) }
                LaunchedEffect(Unit) { delay(i * 60L); grow.animateTo(1f, tween(600, easing = Motion.EaseOut)) }
                val d = now.minusDays((6 - i).toLong())
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(if (m > 0) "$m" else "", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.graphicsLayer { alpha = grow.value; translationY = (1f - m.toFloat() / max) * 120.dp.toPx() })
                    Box(Modifier.width(22.dp).height(120.dp), contentAlignment = Alignment.BottomCenter) {
                        Box(Modifier.fillMaxSize()
                            .graphicsLayer {
                                scaleY = grow.value * (m.toFloat() / max).coerceAtLeast(0.02f)
                                transformOrigin = TransformOrigin(0.5f, 1f)
                            }
                            .background(if (m >= goal) primary else soft, RoundedCornerShape(6.dp)))
                    }
                    Text(days[d.dayOfWeek.value - 1], style = MaterialTheme.typography.labelSmall,
                        color = if (i == 6) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        // the goal's height over the bars
        Canvas(Modifier.fillMaxWidth().height(120.dp).padding(top = 16.dp)) {
            val y = size.height * (1f - goal.toFloat() / max)
            drawLine(line, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx(),
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
        }
    }
}


// ============================================================== motivation

/** The line of the day: what today's reading gives (the streak at stake, the cards waiting…). */
@Composable
private fun NudgeCard(n: Pair<String, String>) {
    val k = remember { Animatable(0f) }
    LaunchedEffect(n.first) { k.snapTo(0f); k.animateTo(1f, tween(Motion.MEDIUM + 100, easing = Motion.EaseOut)) }
    Card(Modifier.fillMaxWidth().graphicsLayer { alpha = k.value; translationY = (1f - k.value) * -12f },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(16.dp)) {
            Text(n.first, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(n.second, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(top = 2.dp))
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
