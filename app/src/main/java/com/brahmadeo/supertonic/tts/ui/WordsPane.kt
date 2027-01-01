package com.brahmadeo.supertonic.tts.ui

import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.Cards
import com.brahmadeo.supertonic.tts.bi.Bi
import com.brahmadeo.supertonic.tts.bi.Speak
import com.brahmadeo.supertonic.tts.read.serif
import com.brahmadeo.supertonic.tts.utils.Quotes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** EchoReaderTAT, «Слова»: all that was kept from the books: looked for, put right, thrown out, taken elsewhere. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WordsPane() {
    val c = LocalContext.current; val cs = MaterialTheme.colorScheme; val scope = rememberCoroutineScope(); var tick by remember { mutableIntStateOf(0) }
    val all by produceState<List<Cards.Card>?>(null, tick) { value = withContext(Dispatchers.IO) { Cards.all(c) } }
    var ask by rememberSaveable { mutableStateOf("") }; var part by rememberSaveable { mutableIntStateOf(0) }; var open by remember { mutableStateOf<Cards.Card?>(null) }; var sending by remember { mutableStateOf(false) }
    val sure = remember(tick, Bi.sureSeq.value) { Bi.sureList(c) }; val cards = all
    val ph by produceState<com.brahmadeo.supertonic.tts.read.Phrasal?>(null) { value = com.brahmadeo.supertonic.tts.read.ReadStore.phrasal(c) }; val titles = remember(ph) { ph?.items.orEmpty().filter { !it.plain }.map { it.title }.toSet() }
    if (cards == null) { LinearProgressIndicator(Modifier.fillMaxWidth()); return }
    if (cards.isEmpty() && sure.isEmpty()) { Column(Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Пока пусто", style = MaterialTheme.typography.titleLarge); Text("Откройте английскую книгу, коснитесь слова и нажмите «В словарик». Слово появится здесь и в карточках.", style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 8.dp)); PhrasalEntry(Modifier.padding(top = 32.dp)) }; return }
    val words = cards.filter { it.isWord }; val parts = listOf("Все" to words.size, "Учу" to words.count { it.box < Cards.LEARNT_BOX }, "Выучено" to words.count { it.box >= Cards.LEARNT_BOX }, "Фразы" to cards.size - words.size, "Знаю и так" to sure.size, "Фразовые" to words.count { it.front.lowercase() in titles })
    val q = ask.trim(); val shown = when (part) { 0 -> words; 1 -> words.filter { it.box < Cards.LEARNT_BOX }; 2 -> words.filter { it.box >= Cards.LEARNT_BOX }; 3 -> cards.filter { !it.isWord }; 5 -> words.filter { it.front.lowercase() in titles }; else -> emptyList() }.let { l -> if (q.isEmpty()) l else l.filter { it.front.contains(q, true) || it.back.contains(q, true) } }
    Column(Modifier.fillMaxSize().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(ask, { ask = it }, placeholder = { Text("Слово или перевод", maxLines = 1) }, singleLine = true, leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }, shape = RoundedCornerShape(28.dp),
                trailingIcon = { if (ask.isNotEmpty()) IconButton(onClick = { ask = "" }) { Icon(Icons.Default.Clear, contentDescription = "Стереть") } }, modifier = Modifier.weight(1f))
            IconButton(enabled = !sending && shown.isNotEmpty(), onClick = { sending = true; scope.launch { try { share(c, shown) } finally { sending = false } } }) { Icon(Icons.Default.Share, contentDescription = "Выгрузить таблицей для Anki") }
        }
        if (sending) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { parts.forEachIndexed { i, (n, k) -> if (k > 0 || i == 0) FilterChip(selected = part == i, onClick = { part = i }, label = { Text("$n $k") }) } }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {
            if ((part == 0 || part == 5) && q.isEmpty()) item(key = "phrasal") { PhrasalEntry(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
            if (part == 4) items(sure.filter { q.isEmpty() || it.contains(q, true) }, key = { "s$it" }) { w -> Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) { Text(ph?.named(w)?.title ?: w, style = serif(18, 24, cs.onSurface), modifier = Modifier.weight(1f)); TextButton(onClick = { Bi.setSure(c, w, false) }) { Text("Отмечать снова") } } }
            else items(shown, key = { it.key + it.isWord }) { w -> WordRow(w) { open = w }; HorizontalDivider(Modifier.padding(start = 20.dp), color = cs.outlineVariant.copy(alpha = 0.6f)) }
            if (part != 4 && shown.isEmpty()) item { Text(if (q.isEmpty()) "Здесь пока пусто." else "Такого слова здесь нет.", style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, modifier = Modifier.padding(20.dp)) }
        }
    }
    open?.let { w -> ModalBottomSheet(onDismissRequest = { open = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { WordEdit(w, onDone = { open = null; tick++ }) } }
}

@Composable
private fun WordRow(w: Cards.Card, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 20.dp, end = 16.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(w.front, style = serif(19, 25, cs.onSurface), maxLines = 2, overflow = TextOverflow.Ellipsis); if (w.back.isNotEmpty()) Text(w.back, style = MaterialTheme.typography.bodyMedium, color = cs.primary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (w.example.isNotEmpty() && !w.example.equals(w.front, true)) Text(w.example, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        Steps(w.box, w.isNew)
    }
}
/** How far the word is learnt: three marks to «выучено». */
@Composable
internal fun Steps(box: Int, fresh: Boolean) { val cs = MaterialTheme.colorScheme; val n = Cards.LEARNT_BOX; val on = minOf(box, n)
    Row(Modifier.padding(start = 12.dp).semantics { contentDescription = if (fresh) "Новое" else if (on >= n) "Выучено" else "Выучено на $on из $n" }, horizontalArrangement = Arrangement.spacedBy(4.dp)) { for (i in 0 until n) Box(Modifier.size(7.dp).background(if (i < on) cs.primary else cs.outlineVariant, CircleShape)) } }

@Composable
private fun WordEdit(w: Cards.Card, onDone: () -> Unit) {
    val c = LocalContext.current; val cs = MaterialTheme.colorScheme; var tr by remember(w) { mutableStateOf(w.back) }; var ex by remember(w) { mutableStateOf(w.example) }; var sure by remember(w) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Text(w.front, style = serif(24, 31, cs.onSurface), modifier = Modifier.weight(1f)); IconButton(onClick = { Speak.say(c, w.front) }) { Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Послушать", tint = cs.primary) } }
        OutlinedTextField(tr, { tr = it }, label = { Text("Перевод") }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
        if (w.isWord) OutlinedTextField(ex, { ex = it }, label = { Text("Фраза, где встретилось") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { if (!sure) sure = true else { Quotes.drop(c, w.front, w.isWord); onDone() } }) { Text(if (sure) "Точно удалить" else "Удалить", color = cs.error) }
            Box(Modifier.weight(1f)); Button(enabled = tr.trim() != w.back || ex.trim() != w.example, onClick = { Quotes.edit(c, w.front, w.isWord, tr, ex); onDone() }) { Text("Сохранить") }
        }
    }
}

/** The words shown, as a table: Anki, Excel and the reader's own lists take it. */
private suspend fun share(c: Context, cards: List<Cards.Card>) = try {
    val keys = cards.map { it.key to it.isWord }.toSet()
    val f = withContext(Dispatchers.IO) { val list = Quotes.archive(c).filter { (it.isWord || it.tr.isNotBlank()) && (it.text.trim().lowercase(java.util.Locale.ROOT) to it.isWord) in keys }.distinctBy { it.text.trim().lowercase() to it.isWord }
        File(File(c.cacheDir, "tts_output").apply { mkdirs() }, "EchoReader_words.tsv").apply { writeText(Quotes.tsv(c, list)) } }
    c.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/tab-separated-values").putExtra(Intent.EXTRA_STREAM, androidx.core.content.FileProvider.getUriForFile(c, c.packageName + ".fileprovider", f)).putExtra(Intent.EXTRA_SUBJECT, f.name).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Выгрузить слова"))
} catch (e: CancellationException) { throw e } catch (e: Exception) { android.widget.Toast.makeText(c, "Выгрузить не получилось: ${e.message.orEmpty()}", android.widget.Toast.LENGTH_LONG).show() }
