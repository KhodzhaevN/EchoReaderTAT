package com.brahmadeo.supertonic.tts.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.bi.Phrases
import com.brahmadeo.supertonic.tts.bi.Speak
import com.brahmadeo.supertonic.tts.read.Phrasal
import com.brahmadeo.supertonic.tts.read.ReadStore
import com.brahmadeo.supertonic.tts.read.form
import com.brahmadeo.supertonic.tts.read.serif
import com.brahmadeo.supertonic.tts.ui.theme.SupertonicTheme
import com.brahmadeo.supertonic.tts.utils.Quotes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.random.Random

/** EchoReaderTAT, «Фразовые глаголы»: the main ones in one list, what each particle adds, and an exercise: which particle is missing? */
class PhrasalActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(com.brahmadeo.supertonic.tts.utils.AppLanguage.wrap(newBase))
    companion object { fun intent(c: Context) = Intent(c, PhrasalActivity::class.java) }
    override fun onCreate(savedInstanceState: Bundle?) { enableEdgeToEdge(); super.onCreate(savedInstanceState); setContent { SupertonicTheme { PhrasalScreen { finish() } } } }
}

/** The list and its phrases, read from the app once. */
internal class Verbs(val all: List<Phrases.Task>, val ph: Phrasal) { fun of(t: Phrases.Task) = ph.named(t.name)!! }
internal fun verbs(n: Int) = form(n, "глагол", "глагола", "глаголов")

@Composable
internal fun PhrasalScreen(onBack: () -> Unit) {
    val c = LocalContext.current; var tick by remember { mutableIntStateOf(0) }; var quiz by remember { mutableStateOf<List<Phrases.Task>?>(null) }
    val v by produceState<Verbs?>(null) { value = withContext(Dispatchers.IO) { Verbs(Phrases.course(c), ReadStore.phrasal(c)) } }
    val x = v; if (x == null) { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)); return }
    val seen = remember(tick) { Phrases.of(c) }
    fun more() { quiz = Phrases.next(x.all, Phrases.of(c), LocalDate.now().toEpochDay().toInt(), 10, Random(System.nanoTime())) }
    val q = quiz
    if (q != null) { BackHandler { quiz = null; tick++ }
        androidx.compose.runtime.key(q) { PhrasalQuiz(x, q, onAnswer = { t, right -> Phrases.answered(c, t.name, right) }, onMore = { more() }, onClose = { quiz = null; tick++ }) } }
    else PhrasalList(x, seen, onBack, onStart = { more() })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PhrasalList(x: Verbs, seen: Map<String, Phrases.Seen>, onBack: () -> Unit, onStart: () -> Unit) {
    val cs = MaterialTheme.colorScheme; var kind by rememberSaveable { mutableStateOf("") }; var open by rememberSaveable { mutableStateOf("") }
    // (a particle of one or two verbs is not worth a chip of its own)
    val kinds = remember(x) { x.all.groupBy { it.kind }.filter { it.value.size >= 3 }.entries.sortedByDescending { it.value.size }.map { it.key to it.value.size } }
    val known = x.all.count { (seen[it.name]?.box ?: 0) >= Phrases.KNOWN }; val met = x.all.count { (seen[it.name]?.met ?: 0) > 0 }
    val shown = remember(kind, x) { if (kind.isEmpty()) x.all else x.all.filter { it.kind == kind } }
    Scaffold(topBar = { TopAppBar(title = { Text("Фразовые глаголы") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад") } }) }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(bottom = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            item { Surface(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).widthIn(max = 640.dp).fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = cs.surfaceContainer) { Column(Modifier.padding(20.dp)) {
                Text("Знаю $known из ${x.all.size}", style = MaterialTheme.typography.titleLarge)
                LinearProgressIndicator(progress = { known / x.all.size.toFloat() }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp), drawStopIndicator = {})
                Text((if (met > 0) "В книгах вы уже встретили $met, с них и начнём. " else "") + "Три верных ответа подряд, и глагол считается выученным.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
                Button(onClick = onStart, modifier = Modifier.fillMaxWidth().padding(top = 16.dp).heightIn(min = 52.dp)) { Text("Тренировка: 10 вопросов", style = MaterialTheme.typography.titleMedium) } } } }
            item { Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = kind.isEmpty(), onClick = { kind = "" }, label = { Text("Все ${x.all.size}") })
                for ((k, n) in kinds) FilterChip(selected = kind == k, onClick = { kind = if (kind == k) "" else k }, label = { Text("$k $n") }) } }
            Phrases.SENSE[kind]?.let { s -> item { Text(s, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp)) } }
            items(shown, key = { it.name }) { t -> VerbRow(t, x.of(t), seen[t.name], open == t.name) { open = if (open == t.name) "" else t.name } }
        }
    }
}

@Composable
private fun VerbRow(t: Phrases.Task, i: Phrasal.Item, s: Phrases.Seen?, open: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme; val c = LocalContext.current
    Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().clickable(onClickLabel = if (open) "Свернуть" else "Показать пример", onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 20.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(i.title, style = serif(19, 25, cs.onSurface)); Text(if (open) i.line else i.senses.take(2).joinToString("; ") { it.take(2).joinToString(", ") }, style = MaterialTheme.typography.bodyMedium, color = cs.primary)
                if (s != null && s.met > 0) Text("В книгах: ${s.met} ${form(s.met, "раз", "раза", "раз").substringAfter(' ')}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
            Steps(minOf(s?.box ?: 0, Phrases.KNOWN), (s?.box ?: 0) == 0) }
        if (open) Column(Modifier.padding(start = 24.dp, end = 8.dp, bottom = 10.dp)) {
            Text(said(t, cs.primary), style = serif(18, 26, cs.onSurface), modifier = Modifier.padding(end = 16.dp)); Text(t.ru, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp, end = 16.dp))
            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) { Keep(i, t); TextButton(onClick = { Speak.say(c, t.whole) }, contentPadding = PaddingValues(horizontal = 12.dp)) { Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp)); Text("Послушать", modifier = Modifier.padding(start = 6.dp)) } } }
        HorizontalDivider(Modifier.padding(start = 24.dp), color = cs.outlineVariant.copy(alpha = 0.6f))
    }
}

/** To the cards, with the sentence of the list: it is repeated there with the words of the books. */
@Composable
private fun Keep(i: Phrasal.Item, t: Phrases.Task) {
    val c = LocalContext.current; var on by remember(i) { mutableStateOf(Quotes.archive(c).any { it.isWord && it.text.equals(i.title, true) }) }
    TextButton(enabled = !on, onClick = { Quotes.add(c, "Фразовые глаголы", "", i.title, tr = i.senses[0].joinToString(", "), ex = t.whole); on = true }, contentPadding = PaddingValues(end = 12.dp)) {
        Icon(if (on) Icons.Default.CheckCircle else Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp)); Text(if (on) "В словарике" else "В словарик", modifier = Modifier.padding(start = 6.dp)) }
}

private fun said(t: Phrases.Task, color: androidx.compose.ui.graphics.Color) = buildAnnotatedString { append(t.before); withStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold)) { append(t.part) }; append(t.after) }

/** Ten sentences with the particle taken out. One answered wrong comes once more at the end, and again tomorrow. */
@Composable
internal fun PhrasalQuiz(x: Verbs, tasks: List<Phrases.Task>, onAnswer: (Phrases.Task, Boolean) -> Unit, onMore: () -> Unit, onClose: () -> Unit, start: Int = 0, chosen: String? = null, options: (Phrases.Task) -> List<String> = { t -> (t.wrong + t.part).shuffled() }) {
    val cs = MaterialTheme.colorScheme; val c = LocalContext.current
    val line = remember { mutableStateListOf<Phrases.Task>().also { it.addAll(tasks) } }; var at by remember { mutableIntStateOf(start) }; var answer by remember { mutableStateOf(chosen) }; val missed = remember { mutableStateListOf<Phrases.Task>() }
    Surface(Modifier.fillMaxSize(), color = cs.background, contentColor = cs.onBackground) { Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 24.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "Закончить") }
            LinearProgressIndicator(progress = { at / line.size.toFloat() }, modifier = Modifier.weight(1f).padding(start = 8.dp), drawStopIndicator = {}) }
        if (at >= line.size) { QuizDone(x, tasks.size, missed, onMore, onClose); return@Column }
        val t = line[at]; val i = x.of(t); val four = remember(at) { options(t) }; val a = answer
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) { Column(Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
            Text("Какой частицы не хватает?", style = MaterialTheme.typography.titleSmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 24.dp))
            Text(buildAnnotatedString { append(t.before); withStyle(SpanStyle(color = if (a == null) cs.outline else cs.primary, fontWeight = FontWeight.Bold)) { append(if (a == null) "____" else t.part) }; append(t.after) }, style = serif(25, 36, cs.onSurface), modifier = Modifier.padding(top = 10.dp))
            Text(t.ru, style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp, bottom = 22.dp))
            for (two in four.chunked(2)) Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) { for (o in two) { val right = a != null && o == t.part; val wrong = a == o && o != t.part
                Surface(onClick = { if (a == null) { answer = o; val ok = o == t.part; if (at < tasks.size) onAnswer(t, ok); if (!ok) { if (t !in missed) missed += t; if (at < tasks.size) line += t } } }, enabled = a == null, modifier = Modifier.weight(1f).heightIn(min = 60.dp), shape = RoundedCornerShape(18.dp),
                    color = if (right) cs.primaryContainer else if (wrong) cs.errorContainer else cs.surfaceContainerHigh, contentColor = if (right) cs.onPrimaryContainer else if (wrong) cs.onErrorContainer else cs.onSurface.copy(alpha = if (a == null) 1f else 0.55f)) {
                    Box(Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) { Text(o, style = MaterialTheme.typography.titleLarge, maxLines = 1) } } } }
            if (a != null) Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Text(if (a == t.part) "Верно" else "Здесь нужно ${t.part}", style = MaterialTheme.typography.titleMedium, color = if (a == t.part) cs.primary else cs.error, modifier = Modifier.weight(1f)); IconButton(onClick = { Speak.say(c, t.whole) }) { Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Послушать фразу", tint = cs.primary) } }
                Text(i.title, style = serif(20, 27, cs.onSurface)); Text(i.line, style = MaterialTheme.typography.bodyLarge, color = cs.onSurface, modifier = Modifier.padding(top = 2.dp))
                Phrases.SENSE[t.kind]?.let { s -> Text("${t.kind}: ${s.replaceFirstChar { it.lowercase() }}", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp)) } } } }
        if (a != null) Button(onClick = { answer = null; at++ }, modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp).widthIn(max = 560.dp).fillMaxWidth().heightIn(min = 54.dp).align(Alignment.CenterHorizontally)) { Text("Дальше", style = MaterialTheme.typography.titleMedium) }
    } }
}

@Composable
private fun QuizDone(x: Verbs, n: Int, missed: List<Phrases.Task>, onMore: () -> Unit, onClose: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) { Column(Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
        Text("Верно ${n - missed.size} из $n", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 32.dp))
        Text(if (missed.isEmpty()) "Ни одной ошибки. Эти глаголы вернутся завтра, потом реже." else "Эти вернутся завтра:", style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp, bottom = 12.dp))
        for (t in missed) Column(Modifier.padding(vertical = 8.dp)) { Text(x.of(t).title, style = serif(20, 27, cs.onSurface)); Text(x.of(t).senses[0].joinToString(", "), style = MaterialTheme.typography.bodyMedium, color = cs.primary); Text(t.whole, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant) }
        Button(onClick = onMore, modifier = Modifier.fillMaxWidth().padding(top = 24.dp).heightIn(min = 54.dp)) { Text("Ещё десять", style = MaterialTheme.typography.titleMedium) }
        TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) { Text("К списку") } } }
}

/** A way to the phrasal verbs from «Учёба». */
@Composable
internal fun PhrasalEntry(modifier: Modifier = Modifier) {
    val c = LocalContext.current; val cs = MaterialTheme.colorScheme
    val n by produceState<Pair<Int, Int>?>(null) { value = withContext(Dispatchers.IO) { val s = Phrases.of(c); val all = Phrases.course(c); all.count { (s[it.name]?.box ?: 0) >= Phrases.KNOWN } to all.size } }
    Surface(onClick = { c.startActivity(PhrasalActivity.intent(c)) }, modifier = modifier.widthIn(max = 640.dp).fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = cs.surfaceContainer, contentColor = cs.onSurface) {
        Row(Modifier.padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text("Фразовые глаголы", style = MaterialTheme.typography.titleMedium); Text(n?.let { (k, all) -> if (k > 0) "Знаю $k из $all" else "$all главных: give up, turn out, look after" } ?: " ", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant) }
            Text("Учить", style = MaterialTheme.typography.labelLarge, color = cs.primary) } }
}
