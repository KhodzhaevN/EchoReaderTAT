package com.brahmadeo.supertonic.tts.bi

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.read.serif
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** EchoReaderTAT: the phrase held under the finger. [chunk] — where the voice would begin; [word] — a word of it was asked about. */
class Phrase(val text: String, val around: String, val chunk: Int, val word: String = "")

/** What can be done with it. Null — not here. */
class PhraseActions(val readHere: ((Int) -> Unit)? = null, val loop: ((Int) -> Unit)? = null, val say: ((String) -> Unit)? = null, val keep: ((text: String, tr: String) -> Boolean)? = null, val who: ((Int) -> Unit)? = null, val stress: ((Int) -> Unit)? = null)

/** The phrase, what it means, and what to do with it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PhraseSheet(x: Phrase, from: String, acts: PhraseActions, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { PhraseBody(x, from, acts, onDismiss) }
}

@Composable
internal fun PhraseBody(x: Phrase, from: String, acts: PhraseActions, onDismiss: () -> Unit) {
    val c = LocalContext.current; val cs = MaterialTheme.colorScheme
    var tr by remember(x) { mutableStateOf<String?>(null) }; var why by remember(x) { mutableStateOf<String?>(null) }; var tick by remember(x) { mutableStateOf(0) }; var kept by remember(x) { mutableStateOf(false) }; var ai by remember(x) { mutableStateOf(x.word.isNotEmpty()) }
    LaunchedEffect(x, tick, Interpreter.changed.value) { why = null; val a = Interpreter.one(c, x.text, from, x.around); tr = a.lines[0]; if (tr == null) why = a.trouble ?: "Перевести не получилось." }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(bottom = 12.dp)) {
        Column(Modifier.padding(horizontal = 24.dp)) {
            SelectionContainer { Text(x.text, style = serif(20, 29, cs.onSurface)) }
            val t = tr
            when { t != null -> SelectionContainer { Text(t, style = MaterialTheme.typography.bodyLarge, color = cs.primary, modifier = Modifier.padding(top = 12.dp)) }
                why != null -> { Text(why!!, style = MaterialTheme.typography.bodyMedium, color = cs.error, modifier = Modifier.padding(top = 12.dp)); TextButton(onClick = { tick++ }) { Text("Попробовать ещё раз") } }
                else -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 18.dp)) }
        }
        Column(Modifier.padding(top = 14.dp)) {
            acts.readHere?.let { f -> Do(Icons.Default.PlayArrow, "Читать вслух отсюда") { onDismiss(); f(x.chunk) } }
            acts.say?.let { f -> Do(Icons.AutoMirrored.Filled.VolumeUp, "Послушать фразу") { f(x.text) } }
            acts.loop?.let { f -> Do(Icons.Default.RepeatOne, "Повторять, пока не остановлю") { onDismiss(); f(x.chunk) } }
            acts.keep?.let { f -> Do(Icons.Default.BookmarkAdd, if (kept) "Фраза в словарике" else "Фразу в словарик", enabled = !kept) { kept = true; f(x.text, tr.orEmpty()) } }
            Do(Icons.Default.ContentCopy, "Скопировать с переводом") { copy(c, x.text + (tr?.let { "\n$it" } ?: "")) }
            acts.who?.let { f -> Do(Icons.Default.People, "Кто это говорит") { onDismiss(); f(x.chunk) } }
            acts.stress?.let { f -> Do(Icons.Default.Spellcheck, "Ударения в этой фразе") { onDismiss(); f(x.chunk) } }
            if (!ai) Do(Icons.Default.AutoAwesome, "Спросить ИИ") { ai = true }
        }
        if (ai) AskAi(x)
    }
}

@Composable
private fun Do(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).heightIn(min = 52.dp).padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Icon(icon, contentDescription = null, tint = if (enabled) cs.primary else cs.onSurfaceVariant); Text(label, style = MaterialTheme.typography.bodyLarge, color = if (enabled) cs.onSurface else cs.onSurfaceVariant) }
}

internal fun copy(c: Context, t: String) { try { (c.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("phrase", t)) } catch (_: Exception) { }
    // (since Android 13 the system itself shows what was copied)
    if (android.os.Build.VERSION.SDK_INT < 33) android.widget.Toast.makeText(c, "Скопировано", android.widget.Toast.LENGTH_SHORT).show() }

/** The language model asked about the phrase. No key yet: how to get one, right here. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AskAi(x: Phrase) {
    val c = LocalContext.current; val cs = MaterialTheme.colorScheme; val scope = rememberCoroutineScope()
    @Suppress("UNUSED_VARIABLE") val seq = Interpreter.changed.value; val ready = Ai.ready(c); var setup by remember { mutableStateOf(false) }
    var asked by remember(x) { mutableStateOf<String?>(null) }; var busy by remember(x) { mutableStateOf(false) }; var said by remember(x) { mutableStateOf<String?>(null) }; var bad by remember(x) { mutableStateOf<String?>(null) }; var own by remember(x) { mutableStateOf("") }
    fun ask(a: Ai.Ask?) { if (busy) return; asked = a?.id ?: "own"; busy = true; said = null; bad = null
        scope.launch { try { said = Ai.ask(c, a, x.text, x.around, own, x.word) } catch (e: CancellationException) { throw e } catch (e: Exception) { bad = Interpreter.said(Interpreter.AI, e).replaceFirst("ИИ", Ai.service(c).name) } finally { busy = false } } }
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
        Text(if (x.word.isEmpty()) "Спросить ИИ о фразе" else "Спросить ИИ о слове ${x.word}", style = MaterialTheme.typography.titleMedium)
        if (!ready) {
            Text("ИИ объяснит фразу, разберёт грамматику и ответит на вопрос. Он платный или с ограничением, поэтому нужен ваш ключ. Всё остальное в программе работает без него.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
            if (!setup) FilledTonalButton(onClick = { setup = true }, modifier = Modifier.padding(top = 10.dp)) { Text("Ввести ключ") } else AiFields()
            return@Column
        }
        FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { for (a in Ai.ASKS) FilterChip(selected = asked == a.id, enabled = !busy, onClick = { ask(a) }, label = { Text(a.name) }) }
        OutlinedTextField(own, { own = it }, placeholder = { Text("Свой вопрос") }, maxLines = 4, enabled = !busy, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = { if (own.isNotBlank()) ask(null) }),
            trailingIcon = { IconButton(onClick = { if (own.isNotBlank()) ask(null) }, enabled = own.isNotBlank() && !busy) { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Спросить") } }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
        if (busy) { LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 16.dp)); Text("Думает ${Ai.service(c).name}", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp)) }
        bad?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = cs.error, modifier = Modifier.padding(top = 12.dp)) }
        said?.let { a -> Column(Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(cs.surfaceContainerHighest).padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)) {
            SelectionContainer { Text(a, style = MaterialTheme.typography.bodyLarge, color = cs.onSurface) }
            Row(verticalAlignment = Alignment.CenterVertically) { Text("Ответил ${Ai.service(c).name}. Он может ошибаться.", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f)); IconButton(onClick = { copy(c, x.text + "\n\n" + a) }) { Icon(Icons.Default.ContentCopy, contentDescription = "Скопировать ответ", tint = cs.onSurfaceVariant) } } } }
    }
}

// ------------------------------------------------------------------ how it all is set

/** «Перевод»: what is shown under the paragraphs, how the words behave, who translates. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TranslationSheet(english: Boolean, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 24.dp)) { TranslationControls(english) } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ColumnScope.TranslationControls(english: Boolean = true) {
    val c = LocalContext.current; val cs = MaterialTheme.colorScheme; remember { Bi.load(c) }
    Text("Перевод под абзацем", style = MaterialTheme.typography.titleMedium)
    val modes = listOf(Bi.OFF to "Нет", Bi.SHOWN to "Показывать", Bi.COVERED to "Закрывать")
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp)) { modes.forEachIndexed { i, (m, name) -> SegmentedButton(selected = Bi.mode.value == m, onClick = { Bi.setMode(c, m) }, shape = SegmentedButtonDefaults.itemShape(i, modes.size), icon = {}) { Text(name, maxLines = 1) } } }
    Text(when (Bi.mode.value) { Bi.SHOWN -> "Перевод стоит под каждым абзацем. Предложение, которое звучит, подсвечено на обоих языках."; Bi.COVERED -> "Под абзацем полоски. Коснитесь их, когда сами поняли или не поняли, и откроется перевод."; else -> "Только текст книги. Перевод слова и фразы всё равно под рукой." },
        style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
    if (english) {
        Head("Подсказки над словами")
        val much = listOf(Hinting.OFF to "Нет", Hinting.FEW to "Реже", Hinting.USUAL to "Обычно", Hinting.MANY to "Чаще")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 4.dp)) { much.forEachIndexed { i, (m, name) -> SegmentedButton(selected = Hints.level.intValue == m, onClick = { Hints.setLevel(c, m) }, shape = SegmentedButtonDefaults.itemShape(i, much.size), icon = {}) { Text(name, maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelLarge) } } }
        Text(if (Hints.level.intValue == Hinting.OFF) "Перевод появится прямо над словом, которое вы вряд ли знаете. Подбирается по вашему запасу слов." else "Встретили слово три раза, и подсказка закрывается полоской: коснитесь слова и вспомните. Ещё две встречи, и она исчезает." + (Hints.learnt(c).let { n -> if (n > 0) " Так вы уже запомнили слов: $n." else "" }),
            style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
        Head("Фразовые глаголы и выражения")
        val marks = listOf(Phrases.OFF to "Нет", Phrases.MAIN to "Трудные", Phrases.ALL to "Все")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 4.dp)) { marks.forEachIndexed { i, (m, name) -> SegmentedButton(selected = Phrases.mode.intValue == m, onClick = { Phrases.setMode(c, m) }, shape = SegmentedButtonDefaults.itemShape(i, marks.size), icon = {}) { Text(name, maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelLarge) } } }
        Text(when (Phrases.mode.intValue) { Phrases.MAIN -> "Под give up, turn out, after all стоит пунктир, даже если слова разорваны: pick it up. Коснитесь, и увидите, что они значат вместе."; Phrases.ALL -> "Отмечены и те, что понятны по словам: sit down, come back, of course."; else -> "Без отметок. Коснитесь слова, и карточка всё равно покажет выражение целиком." },
            style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
        TextButton(onClick = { c.startActivity(com.brahmadeo.supertonic.tts.ui.PhrasalActivity.intent(c)) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(end = 12.dp)) { Text("Учить главные фразовые глаголы") }
        Head("Слова")
        Flip("Переводить слово одним касанием", "Выключено: двойным, а одно касание показывает и убирает кнопки.", Bi.oneTouch.value) { Bi.setOneTouch(c, it) }
        Flip("Отмечать незнакомые слова цветом", "Самые редкие для вашего запаса слов, не больше одного из двенадцати.", Bi.colour.value) { Bi.setColour(c, it) }
        Flip("Подчёркивать слова из словарика", "Видно, где слово встретилось снова.", Bi.mine.value) { Bi.setMine(c, it) }
        Flip("Сразу класть слово в словарик", "Каждое слово, которое вы посмотрели, станет карточкой.", Bi.keep.value) { Bi.setKeep(c, it) }
        Head("Чтение глазами")
        Flip("Выделять начало слов", "Первые буквы жирнее остальных: кому-то так легче держать строку.", Bi.bold.value) { Bi.setBold(c, it) }
    }
    Head("Кто переводит"); Engines()
    Head("ИИ для объяснений"); AiFields()
}

@Composable
private fun Head(t: String) = Text(t, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 26.dp, bottom = 4.dp))

@Composable
internal fun Flip(title: String, about: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 16.dp)) { Text(title, style = MaterialTheme.typography.bodyLarge); if (about.isNotEmpty()) Text(about, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Switch(checked = on, onCheckedChange = null) }
}

@Composable
private fun Engines() {
    val c = LocalContext.current; val cs = MaterialTheme.colorScheme; val scope = rememberCoroutineScope()
    @Suppress("UNUSED_VARIABLE") val seq = Interpreter.changed.value; val now = Interpreter.engine(c)
    var tried by remember(now) { mutableStateOf<Pair<Boolean, String>?>(null) }; var busy by remember(now) { mutableStateOf(false) }
    for (e in Interpreter.ENGINES) { val on = e.id == now
        Row(Modifier.fillMaxWidth().selectable(on, role = Role.RadioButton, onClick = { Interpreter.setEngine(c, e.id) }).padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
            RadioButton(selected = on, onClick = null, modifier = Modifier.padding(top = 2.dp, end = 14.dp))
            Column(Modifier.weight(1f)) { Text(e.name, style = MaterialTheme.typography.bodyLarge); Text(e.about, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant) } }
        if (on) Column(Modifier.padding(start = 34.dp)) {
            if (e.id == Interpreter.DEEPL || e.id == Interpreter.YANDEX) { var key by remember(e.id) { mutableStateOf(Interpreter.key(c, e.id)) }
                OutlinedTextField(key, { key = it; tried = null }, label = { Text("Ключ") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                    supportingText = { Text(if (e.id == Interpreter.YANDEX) "API-ключ сервисного аккаунта. Если просят каталог, допишите его через пробел." else "На сайте DeepL: профиль, API Keys.") }, modifier = Modifier.fillMaxWidth())
                if (key.trim() != Interpreter.key(c, e.id)) TextButton(onClick = { Interpreter.setKey(c, e.id, key) }) { Text("Сохранить ключ") } }
            if (Interpreter.ready(c, e.id)) Row(verticalAlignment = Alignment.CenterVertically) { TextButton(enabled = !busy, onClick = { busy = true; tried = null; scope.launch { try { tried = Interpreter.probe(c, e.id) } finally { busy = false } } }) { Text(if (busy) "Проверяется" else "Проверить") } }
            tried?.let { (ok, t) -> Text(t, style = MaterialTheme.typography.bodyMedium, color = if (ok) cs.primary else cs.error, modifier = Modifier.padding(bottom = 6.dp)) }
        } }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AiFields() {
    val c = LocalContext.current; val cs = MaterialTheme.colorScheme; val scope = rememberCoroutineScope()
    var s by remember { mutableStateOf(Ai.service(c)) }; var key by remember(s) { mutableStateOf(Ai.key(c, s)) }; var model by remember(s) { mutableStateOf(Ai.model(c, s)) }; var url by remember(s) { mutableStateOf(Ai.url(c, s)) }
    var tried by remember(s) { mutableStateOf<Pair<Boolean, String>?>(null) }; var busy by remember(s) { mutableStateOf(false) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { for (x in Ai.SERVICES) FilterChip(selected = x.id == s.id, onClick = { s = x; Ai.setService(c, x.id) }, label = { Text(x.name) }) }
    Text(s.about, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
    if (s.site.isNotEmpty()) TextButton(onClick = { try { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(s.site)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) { } }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text("Где взять ключ") }
    OutlinedTextField(key, { key = it; tried = null }, label = { Text("Ключ") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(autoCorrectEnabled = false), modifier = Modifier.fillMaxWidth())
    if (s.id == "own") OutlinedTextField(url, { url = it; tried = null }, label = { Text("Адрес") }, placeholder = { Text("https://…/v1") }, singleLine = true, isError = url.isNotBlank() && !url.trim().startsWith("https://"),
        supportingText = { if (url.isNotBlank() && !url.trim().startsWith("https://")) Text("Нужен адрес, который начинается с https://") }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
    OutlinedTextField(model, { model = it; tried = null }, label = { Text("Модель") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
    val fresh = key.trim() != Ai.key(c, s) || model.trim() != Ai.model(c, s) || s.id == "own" && Ai.whole(url.trim()) != Ai.url(c, s)
    TextButton(enabled = !busy && key.isNotBlank() && model.isNotBlank() && (s.id != "own" || url.trim().startsWith("https://")), onClick = { Ai.set(c, s, key, model, if (s.id == "own") url else s.url); busy = true; tried = null
        scope.launch { try { tried = Ai.probe(c) } finally { busy = false } } }) { Text(if (busy) "Проверяется" else if (fresh) "Сохранить и проверить" else "Проверить") }
    tried?.let { (ok, t) -> Text(if (ok) "Отвечает: $t" else t.replaceFirst("ИИ", s.name), style = MaterialTheme.typography.bodyMedium, color = if (ok) cs.primary else cs.error) }
}
