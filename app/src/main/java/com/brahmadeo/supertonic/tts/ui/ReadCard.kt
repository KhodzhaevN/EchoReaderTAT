package com.brahmadeo.supertonic.tts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.read.FireButton
import com.brahmadeo.supertonic.tts.read.Night
import com.brahmadeo.supertonic.tts.read.ReadStore
import com.brahmadeo.supertonic.tts.read.Torch
import com.brahmadeo.supertonic.tts.read.serif
import com.brahmadeo.supertonic.tts.utils.GoalCoach

/** EchoReaderTAT: the way into «Читать» at the top of the library: the torch and the line the reading stopped at. */
@Composable
internal fun ReadCard(tick: Int, onHall: () -> Unit, onGo: () -> Unit) {
    val c = LocalContext.current; val now = ReadStore.today()
    val q = remember(tick) { ReadStore.quest(c) }; val hook = remember(tick) { ReadStore.hook(c) }; val on = remember(tick) { ReadStore.current(c) != null }
    val t = q.torchOn(now); val today = q.todayOn(now)
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).clip(RoundedCornerShape(26.dp)).background(Night.stone).clickable(onClick = onHall)) {
        // on the holidays a garland hangs over it: the days of the month with English are its lamps
        if (remember(tick) { ReadStore.holidays(java.time.LocalDate.now()) }) MonthStrip(tick) { c.startActivity(YearActivity.intent(c)) }
        Column(Modifier.padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Torch(46.dp, t > 0)
            Column(Modifier.padding(start = 8.dp).weight(1f)) {
                Text(if (q.rooms == 0) "Читать сериями" else if (t > 0) "Факел горит $t ${GoalCoach.days(t)}" else "Факел погас", style = MaterialTheme.typography.titleMedium, color = Night.text)
                Text(if (q.rooms == 0) "Истории вашего уровня, по три минуты" else if (today > 0) "Комната ${q.rooms}, сегодня засчитано" else "Комната ${q.rooms}. Сегодня ещё не заходили", style = MaterialTheme.typography.bodyMedium, color = Night.muted)
            }
        }
        if (hook != null && on) {
            Text(hook.second.ifEmpty { hook.first }, style = serif(19, 27, Night.text), maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 12.dp))
            FireButton(onGo, Modifier.fillMaxWidth().padding(top = 14.dp)) { Text("Узнать, что дальше", style = MaterialTheme.typography.titleMedium) }
        } else FireButton(onHall, Modifier.fillMaxWidth().padding(top = 14.dp)) { Text(if (q.rooms == 0) "Выбрать историю" else "Выбрать следующую историю", style = MaterialTheme.typography.titleMedium) }
        }
    }
}

/** EchoReaderTAT: the reader's folders over the list of books; a second tap on the open one — rename, remove. */
@Composable
internal fun FolderRow(names: List<String>, open: String?, onPick: (String?) -> Unit, onNew: (String) -> Unit, onRename: (String, String) -> Unit, onRemove: (String) -> Unit) {
    var asking by remember { mutableStateOf(false) }; var renaming by remember { mutableStateOf<String?>(null) }; var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        FilterChip(open == null, onClick = { onPick(null) }, label = { Text("Все книги") })
        // a second tap on the open folder — what can be done with it
        for (n in names) Box { FilterChip(open == n, onClick = { if (open == n) menu = true else onPick(n) }, label = { Text(n, maxLines = 1) })
            if (open == n) DropdownMenu(menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Переименовать папку") }, onClick = { menu = false; renaming = n })
                DropdownMenuItem(text = { Text("Убрать папку, книги останутся") }, onClick = { menu = false; onRemove(n) }) } }
        TextButton(onClick = { asking = true }) { Text("Новая папка") }
    }
    if (asking) NameDialog("Новая папка", "", "Создать", onOk = { asking = false; onNew(it) }, onDismiss = { asking = false })
    renaming?.let { old -> NameDialog("Название папки", old, "Сохранить", onOk = { renaming = null; onRename(old, it) }, onDismiss = { renaming = null }) }
}

@Composable
private fun NameDialog(title: String, start: String, ok: String, onOk: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(start) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { OutlinedTextField(name, { name = it }, singleLine = true, placeholder = { Text("Например, на вечер") }) },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onOk(name) }) { Text(ok) } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } })
}

/** Which folder the book is in. */
@Composable
internal fun FolderDialog(book: String, names: List<String>, now: String?, onPick: (String?) -> Unit, onNew: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(book, maxLines = 2, overflow = TextOverflow.Ellipsis) }, text = {
        Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
            for (n in listOf<String?>(null) + names) Row(Modifier.fillMaxWidth().clickable { onPick(n) }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) { RadioButton(now == n, onClick = { onPick(n) }); Text(n ?: "Без папки", style = MaterialTheme.typography.bodyLarge) }
            OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Новая папка") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        }
    }, confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onNew(name) }) { Text("Создать и положить") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } })
}
