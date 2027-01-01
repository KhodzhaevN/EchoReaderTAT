package com.brahmadeo.supertonic.tts.read

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** EchoReaderTAT: the constructions the touched word is a part of. The name is seen at once, what it is for — on a touch. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GrammarNotes(notes: List<Grammar.Note>) {
    val cs = MaterialTheme.colorScheme
    for (n in notes) { var open by remember(n) { mutableStateOf(false) }
        Column(Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(cs.surfaceContainer).clickable(onClickLabel = if (open) "Свернуть" else "Почему так") { open = !open }.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // (side by side while both fit, else the name goes under)
                FlowRow(Modifier.weight(1f).padding(end = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(n.said, style = serif(16, 21, cs.onSurface))
                    Text(n.name, style = MaterialTheme.typography.labelLarge, color = cs.tertiary)
                }
                Icon(if (open) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, contentDescription = null, tint = cs.onSurfaceVariant)
            }
            if (open) Text(n.why, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

/** The decision at the end of an episode. It may be changed until the door is opened; then the story goes by it. */
@Composable
internal fun Choose(ch: Choice, chosen: String?, onChoose: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = 18.dp).clip(RoundedCornerShape(18.dp)).background(cs.surfaceContainer).border(com.brahmadeo.supertonic.tts.ui.brass(cs.surface.luminance() < 0.5f), RoundedCornerShape(18.dp)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text("Решать вам", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
        Text(ch.prompt, style = serif(19, 26, cs.onSurface), modifier = Modifier.padding(bottom = 4.dp))
        for (w in ch.ways) { val on = w.flag == chosen
            Text(w.text, style = serif(17, 24, if (on) cs.onPrimaryContainer else cs.onSurface), modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (on) cs.primaryContainer else cs.surfaceContainerHighest).clickable { onChoose(w.flag) }.padding(horizontal = 16.dp, vertical = 14.dp)) }
        ch.ways.firstOrNull { it.flag == chosen }?.let { Text(it.reply, style = serif(18, 27, cs.onSurface), modifier = Modifier.padding(top = 6.dp)) }
        Text(if (chosen == null) "История запомнит, что вы выбрали." else "Передумать можно, пока дверь закрыта.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
    }
}

/** What was said aloud after an episode: kept while the episode is on the screen. */
private class Spoken { var line by mutableStateOf<Say.Heard?>(null); var told by mutableStateOf(""); var trouble by mutableStateOf<String?>(null) }

/**
 * «Сказать вслух»: a line of the episode said after the voice, the words heard are lit; then the episode told in one's own
 * words, with five words of it to lean on. The phone's own recogniser listens (it opens its window), the app only gets the text.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SayAloud(x: Piece, words: Words, known: Int, looked: Collection<String>, onListen: (String) -> Unit, onSpeak: () -> Unit) {
    val c = LocalContext.current; val cs = MaterialTheme.colorScheme; var open by remember(x) { mutableStateOf(false) }
    val s = remember(x) { Spoken() }
    Column(Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(18.dp)).background(cs.surfaceContainer)) {
        Row(Modifier.fillMaxWidth().clickable(onClickLabel = if (open) "Свернуть" else "Развернуть") { open = !open }.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Mic, contentDescription = null, tint = cs.primary)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text("Сказать вслух", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                Text(if (s.told.isNotEmpty() || s.line != null) "Вы уже говорили в этой серии" else "По желанию: фраза из серии и пересказ", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            }
            Icon(if (open) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, contentDescription = null, tint = cs.onSurfaceVariant)
        }
        if (!open) return@Column
        val line = remember(x) { Say.line(x.paragraphs, looked) }; val keys = remember(x) { Say.keys(words, x.paragraphs, known, x.gloss.keys) }
        fun heard(all: List<String>, use: (List<String>) -> Unit) { if (all.isEmpty()) s.trouble = "Ничего не расслышано. Попробуйте ещё раз, поближе к микрофону." else { s.trouble = null; use(all) } }
        val sayLine = rememberEar { a -> heard(a) { h -> s.line = h.map { Say.check(line.orEmpty(), it) }.maxByOrNull { it.right } } }
        val tell = rememberEar { a -> heard(a) { h -> s.told = (s.told + " " + h[0].trim().replaceFirstChar { it.uppercase() } + ".").trim() } }
        fun listen(l: androidx.activity.result.ActivityResultLauncher<Intent>, prompt: String) { onSpeak(); try { l.launch(ear(prompt)) } catch (_: ActivityNotFoundException) { s.trouble = "На телефоне нет распознавания речи. Обычно его даёт приложение Google." } }

        Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 18.dp)) {
            if (line != null) {
                Text("Прочитайте эту фразу", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                val h = s.line
                Text(buildAnnotatedString { append(line); h?.let { Say.places(line).forEachIndexed { i, r -> addStyle(SpanStyle(color = if (it.ok.getOrElse(i) { false }) cs.primary else cs.error, fontWeight = if (it.ok.getOrElse(i) { false }) null else FontWeight.Bold), r.first, r.last + 1) } } },
                    style = serif(20, 29, cs.onSurface), modifier = Modifier.padding(top = 4.dp))
                if (h != null) Text(when { h.right == h.all -> "Расслышано каждое слово."; h.share >= 0.7f -> "Расслышано ${h.right} из ${h.all}. Выделенные слова скажите чётче."; else -> "Расслышано ${h.right} из ${h.all}. Послушайте голос и повторите за ним." }, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton({ listen(sayLine, line) }) { Text(if (h == null) "Сказать" else "Ещё раз") }
                    TextButton({ onListen(line) }) { Text("Послушать") }
                }
            }
            if (keys.size >= 3) {
                Text("Перескажите серию в двух-трёх фразах", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 18.dp))
                val said = remember(s.told) { Say.used(words, keys, s.told) }
                FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (k in keys) { val on = k in said
                        Text(k, style = serif(16, 21, if (on) cs.onPrimaryContainer else cs.onSurface), modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (on) cs.primaryContainer else cs.surfaceContainerHighest).padding(horizontal = 12.dp, vertical = 6.dp)) }
                }
                if (s.told.isNotEmpty()) { Text(s.told, style = serif(18, 26, cs.onSurface), modifier = Modifier.padding(top = 10.dp))
                    Text("Слов: ${Words.WORD.findAll(s.told).count()}, опорных ${said.size} из ${keys.size}. Ошибки приложение не ищет, их увидит учитель.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp)) }
                FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton({ listen(tell, "What happened?") }) { Text(if (s.told.isEmpty()) "Рассказать" else "Добавить фразу") }
                    if (s.told.isNotEmpty()) { TextButton({ copy(c, "${x.book}, ${x.name.ifEmpty { "part ${x.number}" }}.\nMy retelling: ${s.told}") }) { Text("Скопировать") }; TextButton({ s.told = "" }) { Text("Стереть") } }
                }
            }
            s.trouble?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = cs.error, modifier = Modifier.padding(top = 8.dp)) }
        }
    }
}

/** What the phone's recogniser heard: a few guesses, the likeliest first. Closed without a word — nothing happens. */
@Composable
private fun rememberEar(use: (List<String>) -> Unit) = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
    if (r.resultCode == android.app.Activity.RESULT_OK) use(r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS).orEmpty().filter { it.isNotBlank() })
    else if (r.resultCode == RecognizerIntent.RESULT_NO_MATCH) use(emptyList()) }

private fun ear(prompt: String) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US").putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "en-US").putExtra(RecognizerIntent.EXTRA_PROMPT, prompt).putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)

private fun copy(c: Context, t: String) {
    (c.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("retelling", t))
    // Android 13 and later say it themselves
    if (android.os.Build.VERSION.SDK_INT < 33) android.widget.Toast.makeText(c, "Скопировано", android.widget.Toast.LENGTH_SHORT).show()
}
