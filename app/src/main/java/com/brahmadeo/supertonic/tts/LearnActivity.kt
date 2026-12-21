package com.brahmadeo.supertonic.tts

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import com.brahmadeo.supertonic.tts.utils.PhraseTranslator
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
 * All motion is transform / opacity / drawing only (no size or layout animated).
 */
class LearnActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) =
        super.attachBaseContext(com.brahmadeo.supertonic.tts.utils.AppLanguage.wrap(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SupertonicTheme { LearnScreen(onBack = { finish() }) } }
    }
}

// ============================================================== the cards' memory

internal object Cards {
    private fun p(c: Context) = c.getSharedPreferences("LearnCards", Context.MODE_PRIVATE)
    /** days to the next showing, by box */
    private val STEPS = intArrayOf(0, 1, 3, 7, 14, 30, 60)
    const val LEARNT_BOX = 3

    class Card(
        val key: String, val front: String, var back: String, val example: String,
        val book: String, val isWord: Boolean, val box: Int, val due: Long, val isNew: Boolean
    )

    private fun keyOf(q: Quotes.Quote) = q.text.trim().lowercase(Locale.ROOT)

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
        p(c).edit().putString("c:${card.key}", "$box,$due").apply()
    }

    fun learnt(c: Context): Int = all(c).count { it.box >= LEARNT_BOX }

    fun goal(c: Context): Int = p(c).getInt("goal_min", 20)
    fun setGoal(c: Context, m: Int) = p(c).edit().putInt("goal_min", m).apply()
}

// ============================================================== the screen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LearnScreen(onBack: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    Scaffold(topBar = {
        Column {
            TopAppBar(
                title = { Text("Учёба") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад") }
                }
            )
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Карточки") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Прогресс") })
            }
        }
    }) { pad ->
        // tabs change by a short fade and a slight shift (transform + opacity)
        AnimatedContent(
            targetState = tab,
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (fadeIn(tween(Motion.MEDIUM, easing = Motion.EaseOut)) +
                    slideInHorizontally(tween(Motion.MEDIUM, easing = Motion.EaseOut)) { w -> dir * w / 10 }) togetherWith
                    fadeOut(tween(Motion.SHORT))
            },
            label = "learnTab",
            modifier = Modifier.padding(pad).fillMaxSize()
        ) { t ->
            if (t == 0) CardsPane() else ProgressPane()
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
                        scope.launch(Dispatchers.IO) { Cards.grade(c, card, ok) }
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
            val tr = try { PhraseTranslator.translate(card.front) } catch (_: Exception) { "" }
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
        Text("Дважды коснитесь английского слова в книге и добавьте его в «Мои слова» — оно появится здесь карточкой.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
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
    class Data(val today: Int, val week: List<Int>, val streak: Int, val month: Int, val year: Int,
               val books: Int, val words: Int, val learnt: Int, val due: Int)
    var data by remember { mutableStateOf<Data?>(null) }
    LaunchedEffect(goal) {
        data = withContext(Dispatchers.IO) {
            ReadingTools.listen(c, 0, true)
            val all = c.getSharedPreferences("ReadingTools", 0).all
            fun minutesOn(d: LocalDate) = (((all["ms:$d"] as? Long) ?: 0L) / 60000L).toInt()
            val now = LocalDate.now()
            val week = (6 downTo 0).map { minutesOn(now.minusDays(it.toLong())) }
            // the days in a row the goal was reached (today counts once reached; not yet — from yesterday)
            var streak = 0
            var d = if (minutesOn(now) >= goal) now else now.minusDays(1)
            while (minutesOn(d) >= goal && streak < 3650) { streak++; d = d.minusDays(1) }
            fun sum(prefix: String) = (all.filterKeys { it.startsWith("ms:$prefix") }.values.sumOf { (it as? Long) ?: 0L } / 60000L).toInt()
            val books = all.filterKeys { it.startsWith("done:${now.year}") }.values.flatMap { (it as? Set<*>) ?: emptySet<Any>() }.distinct().size
            val cards = Cards.all(c)
            val today = now.toEpochDay()
            Data(minutesOn(now), week, streak, sum(now.toString().take(7)), sum(now.toString().take(4)), books,
                cards.size, cards.count { it.box >= Cards.LEARNT_BOX }, cards.count { it.isNew || it.due <= today })
        }
    }
    val dd = data
    if (dd == null) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Pulse() }; return }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        GoalRing(dd.today, goal)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (m in listOf(10, 20, 30, 45, 60))
                FilterChip(selected = goal == m, onClick = { goal = m; Cards.setGoal(c, m) }, label = { Text("$m мин") })
        }
        Text("цель на день", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(if (dd.streak > 0) "🔥 ${dd.streak}" else "—", streakWord(dd.streak), Modifier.weight(1f), glow = dd.streak > 0)
            StatTile("${dd.learnt} / ${dd.words}", "слов выучено", Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(hours(dd.month), "за месяц", Modifier.weight(1f))
            StatTile(hours(dd.year), "за год", Modifier.weight(1f))
            StatTile("${dd.books}", "книг дочитано", Modifier.weight(1f))
        }
        Spacer(Modifier.height(24.dp))
        Text("Последние 7 дней", style = MaterialTheme.typography.titleSmall, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        WeekBars(dd.week, goal)
        if (dd.due > 0) {
            Spacer(Modifier.height(20.dp))
            Text("К повторению сегодня: ${dd.due} — вкладка «Карточки»", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary, modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(12.dp))
        Text("Считается время, когда звучит голос.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth())
    }
}

private fun hours(min: Int) = if (min < 60) "$min мин" else "${min / 60} ч ${min % 60} мин"

private fun streakWord(n: Int): String {
    val m10 = n % 10; val m100 = n % 100
    val w = when { m10 == 1 && m100 != 11 -> "день"; m10 in 2..4 && m100 !in 12..14 -> "дня"; else -> "дней" }
    return if (n == 0) "серия: начните сегодня" else "$w подряд с целью"
}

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
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.graphicsLayer { alpha = grow.value })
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
