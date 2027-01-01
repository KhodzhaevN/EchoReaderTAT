package com.brahmadeo.supertonic.tts.read

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.Cards
import com.brahmadeo.supertonic.tts.bi.Ai
import com.brahmadeo.supertonic.tts.bi.AiFields
import com.brahmadeo.supertonic.tts.bi.HelpActivity
import com.brahmadeo.supertonic.tts.bi.Interpreter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * EchoReaderTAT: a story made for this reader: the AI (by the reader's own key) writes it with the words from his cards, and the app
 * counts how many of its words he knows. Too hard — it is sent back to be made simpler. Kept in files/mystories in the same form as
 * the stories of the app, so it is read, listened to and played in the same way.
 */
object MyStory {
    class Theme(val name: String, internal val en: String, internal val icon: String, internal val color: String)
    val THEMES = listOf(Theme("Детектив", "a detective story with clues", "magnifying-glass", "27406B"), Theme("Приключение", "an adventure", "treasure-map", "3F6B4A"), Theme("Комедия", "a comedy of everyday life", "party-popper", "8A6A1E"),
        Theme("Мистика", "a mystery with something strange in it", "evil-moon", "5D3A63"), Theme("Космос", "science fiction in space", "rocket", "2B2E57"), Theme("Игровой мир", "LitRPG: a person inside a video game, with levels and quests", "crossed-swords", "6A4BB0"),
        Theme("О любви", "a warm romantic comedy about adults", "rose", "9C2F4F"), Theme("Офис", "a funny story about people who make software", "office-chair", "3A5168"))
    private fun dir(c: Context) = File(c.filesDir, "mystories").apply { mkdirs() }
    internal fun all(c: Context): List<Story> = dir(c).listFiles().orEmpty().filter { it.name.endsWith(".txt") }.sortedByDescending { it.name }.mapNotNull { f -> try { StoryParser.parse(f.name.removeSuffix(".txt"), f.readLines().asSequence()).takeIf { it.size > 0 } } catch (e: Exception) { null } }
    fun own(s: Story) = s.id.startsWith("my_")
    /** For the copy of the reading: the stories as they are kept, by their names. */
    fun copy(c: Context): org.json.JSONObject = org.json.JSONObject().also { o -> dir(c).listFiles().orEmpty().filter { it.name.endsWith(".txt") }.sortedBy { it.name }.forEach { o.put(it.name.removeSuffix(".txt"), it.readText()) } }
    fun restore(c: Context, o: org.json.JSONObject?): Int { var n = 0; for (k in o?.keys() ?: return 0) { val f = File(dir(c), "$k.txt"); if (Regex("my_[a-z0-9]{4,16}").matches(k) && !f.exists()) { val t = o.optString(k); if (t.length in 200..200_000) { f.writeText(t); n++ } } }; if (n > 0) ReadStore.again(); return n }
    fun remove(c: Context, s: Story) { File(dir(c), s.id + ".txt").delete(); ReadStore.again() }

    /** The words of the reader's cards not learnt yet, those met least first: English ones, a word or two each. */
    suspend fun words(c: Context, most: Int = 10): List<String> = withContext(Dispatchers.IO) { try { Cards.all(c).filter { it.isWord && it.box < Cards.LEARNT_BOX && it.front.length in 3..24 && it.front[0].isLowerCase() && it.front.all { ch -> ch in 'a'..'z' || ch in 'A'..'Z' || ch in " -'’" } }.sortedBy { it.due }.map { it.front.lowercase() }.distinct().take(most) } catch (e: Exception) { emptyList() } }

    private val RULES = mapOf(
        "A1" to "CEFR A1. Mostly present tenses. Sentences of 4 to 9 words. Only the thousand most common English words.",
        "A2" to "CEFR A2. Simple past and present, a little future. Sentences of 5 to 12 words. Only the two thousand most common English words.",
        "B1" to "CEFR B1. Natural but plain English. Sentences up to 16 words. Common phrasal verbs are welcome. The three thousand most common words.",
        "B2" to "CEFR B2. Natural modern English with some idioms. Sentences up to 22 words. The five thousand most common words.", "C1" to "CEFR C1. Rich natural English.")

    internal fun prompt(t: Theme, about: String, level: String, own: List<String>, episodes: Int): String = """
You write short graded readers for adults who learn English. The reader's native language is Russian. Write one original story.

Genre: ${t.en}.${if (about.isBlank()) "" else "\nThe reader asks for: \"${about.trim().take(300)}\"."}
Language: ${RULES[level] ?: RULES.getValue("A2")}
Length: exactly $episodes episodes of 160 to 230 words each.${if (own.isEmpty()) "" else "\nThe reader is learning these words. Use each of them at least once where it is natural, better twice: ${own.joinToString(", ")}. Apart from them keep to the language level."}

The story: one clear hero, concrete places and things, much dialogue in "double quotes". The first episode begins at once with something odd or with a problem. Each episode turns the story and stops at the most interesting moment. The end is a surprise that was prepared earlier. No moral at the end, no summary, nothing unsuitable for a teenager.

Answer with the story only, in plain text, exactly in this form (keep the signs at the beginning of the lines, no other marks):
title: the title in English
ru: the title in Russian
about: one or two sentences in Russian that make one want to read, without giving the end away
# Title of the episode
A paragraph.

Another paragraph.
? A question about the plot in English | the right answer | a wrong answer | another wrong answer
> One sentence in English that calls to the next episode (after the last one: a last short line)
~ word: перевод; another word: перевод

The three answers are about equally long. After ~ stand the 5 to 9 hardest words of the episode, written as they stand in the text, each with its Russian translation in this very sentence.""".trim()

    internal fun simpler(story: String, hard: List<String>, level: String): String = "This story is too hard for the reader. His language level: ${RULES[level] ?: RULES.getValue("A2")}\nHe does not know these words: ${hard.joinToString(", ")}.\nReplace them with simpler ones or say it in another way; those that must stay go to the ~ line of their episode with a Russian translation. Make long sentences shorter. Keep the plot, the form and the signs at the beginning of the lines. Answer with the whole story only.\n\n$story"

    /** The answer without what models like to put around it. */
    internal fun clean(t: String): String = t.replace("\r", "").lines().map { it.trim().replace("**", "").replace("__", "") }.filter { !it.startsWith("```") }
        .map { l -> if (l.startsWith("##")) "# " + l.trimStart('#').trim() else if (Regex("^#[^ #]").containsMatchIn(l)) "# " + l.substring(1) else if (Regex("^[?>~][^ ]").containsMatchIn(l)) l.substring(0, 1) + " " + l.substring(1) else l }
        .map { l -> if (l.startsWith("# ")) "# " + l.substring(2).replace(Regex("^(Episode|Chapter|Part)\\s+\\d+\\s*[:.–—-]\\s*", RegexOption.IGNORE_CASE), "").trim() else l }
        .dropWhile { !Regex("^(title|ru|about|kind)\\s*:", RegexOption.IGNORE_CASE).containsMatchIn(it) }.map { l -> Regex("^(Title|RU|Ru|About|Kind)\\s*:").find(l)?.let { it.value.lowercase() + l.substring(it.value.length) } ?: l }.joinToString("\n").trim()

    /** [share] — how many of a hundred words are known, or explained by the story itself; [hard] — those that are not. */
    class Look(val story: Story, val share: Float, val hard: List<String>, val met: Int)
    /** Null — it is not in the form it was asked for: there is nothing to read. */
    internal fun look(w: Words, text: String, known: Int, own: List<String>): Look? {
        val s = try { StoryParser.parse("my", text.lineSequence()) } catch (e: Exception) { return null }
        if (s.title.isEmpty() || s.size < 2 || s.episodes.any { it.words < 60 } || s.episodes.count { it.question != null } * 2 < s.size) return null
        val gloss = s.gloss(s.size); val all = s.episodes.flatMap { it.paragraphs }; val mix = w.mix(all.joinToString("\n")); val mine = own.map { w.baseOf(it) }.toSet()
        val hard = LinkedHashMap<String, Int>(); var told = 0; var total = 0; val said = HashSet<String>()
        for (p in all) for (m in Words.WORD.findAll(p)) { val v = m.value; total++; val b = w.baseOf(v); if (b in mine) said += b
            if (!v[0].isLowerCase() || w.rank(v) <= known) continue; if (v.lowercase() in gloss || b in gloss || b in mine) told++ else hard[b] = (hard[b] ?: 0) + 1 }
        return Look(s, (mix.share(known) + told / total.toFloat().coerceAtLeast(1f)).coerceAtMost(1f), hard.entries.sortedByDescending { it.value * 100_000 + w.rank(it.key) }.map { it.key }.take(40), said.size)
    }

    class Made(val story: Story, val share: Float, val met: Int, val asked: Int)
    /** Written, looked through and, if need be, written again simpler. [step] — what is going on. */
    suspend fun make(c: Context, t: Theme, about: String, episodes: Int, step: (String) -> Unit): Made = withContext(Dispatchers.IO) {
        val w = ReadStore.words(c); val known = ReadStore.known(c); val level = Stock.level(known); val own = words(c)
        step("ИИ придумывает историю. Обычно это минута"); val ask = prompt(t, about, level, own, episodes)
        var text = clean(Ai.write(c, ask)); var x = look(w, text, known, own)
        if (x == null) { step("Ответ не по форме, прошу ещё раз"); text = clean(Ai.write(c, ask)); x = look(w, text, known, own) }
        if (x == null) throw java.io.IOException("ИИ ответил не по форме. Попробуйте другую модель или ещё раз.")
        if (x.share < 0.95f && x.hard.isNotEmpty()) { step("Для вас трудновато: знакомо ${(x.share * 100).toInt()} % слов. Прошу написать проще")
            try { val t2 = clean(Ai.write(c, simpler(text, x.hard, level))); look(w, t2, known, own)?.let { y -> if (y.share > x!!.share) { x = y; text = t2 } } } catch (e: CancellationException) { throw e } catch (_: Exception) { /* the first one is good enough */ } }
        val id = "my_" + System.currentTimeMillis().toString(36); val at = text.indexOf("\n# "); val head = text.substring(0, at).lines().filter { it.startsWith("title:") || it.startsWith("ru:") || it.startsWith("about:") }
        File(dir(c), "$id.txt").writeText((head + listOf("level: $level", "kind: ${t.name}", "by: Написал ИИ для вас", "icon: ${t.icon}", "color: ${t.color}", "relic: quill-ink | A Story of One's Own | Своя история | Второй такой нет ни у кого.")).joinToString("\n") + "\n" + text.substring(at))
        ReadStore.again(); Made(ReadStore.stories(c).first { it.id == id }, x!!.share, x!!.met, own.size)
    }
}

/** The page where a story is ordered, and the ones written before. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun TaleScreen(nav: Nav, tick: Int) {
    val c = LocalContext.current; val cs = MaterialTheme.colorScheme; val scope = rememberCoroutineScope(); val seq = Interpreter.changed.value
    var theme by rememberSaveable { mutableIntStateOf(0) }; var about by rememberSaveable { mutableStateOf("") }; var long by rememberSaveable { mutableStateOf(false) }
    var own by remember { mutableStateOf<List<String>?>(null) }; var made by remember { mutableStateOf<List<Pair<Story, Float>>>(emptyList()) }; var redo by remember { mutableIntStateOf(0) }
    var step by remember { mutableStateOf<String?>(null) }; var bad by remember { mutableStateOf<String?>(null) }; var good by remember { mutableStateOf<MyStory.Made?>(null) }; var job by remember { mutableStateOf<Job?>(null) }
    val ready = remember(seq, redo) { Ai.ready(c) }; var keys by remember { mutableStateOf(false) }
    LaunchedEffect(tick, redo) { own = MyStory.words(c); val k = ReadStore.known(c); made = ReadStore.stories(c).filter { MyStory.own(it) }.map { it to ReadStore.mix(c, it).share(k) } }
    if (keys) ModalBottomSheet(onDismissRequest = { keys = false; redo++ }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(androidx.compose.foundation.rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 24.dp)) { Text("Ключ ИИ", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 8.dp)); AiFields() } }
    Page("История под вас", nav) { pad -> LazyColumn(Modifier.fillMaxSize().padding(pad).imePadding(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item { Column(Modifier.padding(horizontal = 20.dp)) {
            Text("ИИ сочинит рассказ с вашими словами из словарика. Приложение посчитает, сколько слов в нём вы знаете, и, если трудно, попросит написать проще.", style = MaterialTheme.typography.bodyLarge)
            if (!ready) Surface(Modifier.fillMaxWidth().padding(top = 16.dp), shape = RoundedCornerShape(20.dp), color = cs.surfaceContainer) { Column(Modifier.padding(18.dp)) {
                Text("Нужен ключ ИИ", style = MaterialTheme.typography.titleMedium); Text("У OpenRouter есть бесплатные модели, у DeepSeek рассказ стоит меньше рубля. Где взять ключ, написано в справке.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { FilledTonalButton({ keys = true }) { Text("Ввести ключ") }; TextButton({ c.startActivity(Intent(c, HelpActivity::class.java)) }) { Text("Справка") } } } }
            Text("О чём", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 20.dp, bottom = 4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { MyStory.THEMES.forEachIndexed { i, t -> FilterChip(selected = i == theme, onClick = { theme = i }, label = { Text(t.name) }) } }
            OutlinedTextField(about, { about = it.take(300) }, label = { Text("Своё пожелание") }, placeholder = { Text("Кот, который чинит серверы") }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), maxLines = 3, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 14.dp)) { listOf("3 серии", "5 серий").forEachIndexed { i, n -> SegmentedButton(selected = long == (i == 1), onClick = { long = i == 1 }, shape = SegmentedButtonDefaults.itemShape(i, 2), icon = {}) { Text(n) } } }
            own?.let { Text(if (it.isEmpty()) "В словарике пока нет слов на повторение: история будет просто вашего уровня." else "Встретятся ваши слова: ${it.joinToString(", ")}.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 14.dp)) }
            val s = step
            if (s != null) { LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 18.dp)); Row(verticalAlignment = Alignment.CenterVertically) { Text(s, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(top = 8.dp)); TextButton({ job?.cancel(); step = null }) { Text("Отменить") } } }
            else Button(enabled = ready, colors = androidx.compose.material3.ButtonDefaults.buttonColors(disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest, disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant), modifier = Modifier.fillMaxWidth().padding(top = 18.dp), onClick = { bad = null; good = null; step = "Начинаю"
                job = scope.launch { try { good = MyStory.make(c.applicationContext, MyStory.THEMES[theme], about, if (long) 5 else 3) { step = it }; redo++ } catch (e: CancellationException) { throw e } catch (e: Exception) { bad = if (e is java.io.IOException && e.message?.startsWith("ИИ") == true) e.message else Interpreter.said(Interpreter.AI, e) } finally { step = null } } }) { Text("Сочинить историю") }
            bad?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = cs.error, modifier = Modifier.padding(top = 8.dp)) }
            good?.let { g -> Surface(Modifier.fillMaxWidth().padding(top = 14.dp), shape = RoundedCornerShape(20.dp), color = cs.primaryContainer, contentColor = cs.onPrimaryContainer) { Column(Modifier.padding(18.dp)) {
                Text(g.story.ru.ifEmpty { g.story.title }, style = MaterialTheme.typography.titleMedium); Text(g.story.about, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
                Text("Знакомо или объяснено ${(g.share * 100).toInt()} % слов." + (if (g.asked > 0) " Ваших слов: ${g.met} из ${g.asked}." else ""), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
                Button({ nav.go("story:${g.story.id}") }, Modifier.padding(top = 10.dp)) { Text("Читать") } } } }
        } }
        if (made.isNotEmpty()) item { Heading("Написаны для вас") }
        items(made, key = { it.first.id }) { (s, share) -> Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f)) { StoryRow(s, share, ReadStore.read(c, s.id)) { nav.go("story:${s.id}") } }
            var sure by remember { mutableStateOf(false) }; IconButton({ sure = true }, Modifier.padding(end = 12.dp)) { Icon(Icons.Default.DeleteOutline, contentDescription = "Удалить историю «${s.ru}»", tint = cs.onSurfaceVariant) }
            if (sure) AlertDialog(onDismissRequest = { sure = false }, title = { Text("Удалить историю?") }, text = { Text("«${s.ru.ifEmpty { s.title }}» исчезнет из приложения, вернуть её будет нельзя.") }, confirmButton = { TextButton({ sure = false; MyStory.remove(c, s); redo++ }) { Text("Удалить") } }, dismissButton = { TextButton({ sure = false }) { Text("Оставить") } }) } }
    } }
}
