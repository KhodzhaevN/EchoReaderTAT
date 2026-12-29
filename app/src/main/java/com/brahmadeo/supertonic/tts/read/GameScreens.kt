package com.brahmadeo.supertonic.tts.read

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.ui.MedalView
import com.brahmadeo.supertonic.tts.utils.Tier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

/** The guard of the floor: the reader's own words, six of them, two mistakes forgiven. A defeat takes nothing away. */
@Composable
internal fun GuardScreen(onClose: () -> Unit) {
    LightBars()
    val c = LocalContext.current; val scope = rememberCoroutineScope(); val haptic = LocalHapticFeedback.current
    var f by remember { mutableStateOf<Fight?>(null) }; var round by remember { mutableIntStateOf(0) }; var step by remember { mutableIntStateOf(0) }
    var said by remember { mutableStateOf<String?>(null) }; var prize by remember { mutableStateOf<Loot?>(null) }
    val floor = remember { LootCatalog.floor((ReadStore.quest(c).floor - 1).coerceAtLeast(0)) }
    LaunchedEffect(round) { f = ReadStore.fight(c); step = 0; said = null }
    val hit = remember { Animatable(0f) }
    Box(Modifier.fillMaxSize().background(Night.stone)) {
        val x = f ?: return@Box
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 520.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                val left = if (x.questions.isEmpty()) 0f else 1f - x.at / x.questions.size.toFloat()
                Glyph(floor.icon, 132.dp, if (prize != null) Night.dim else Night.flame, Modifier.padding(top = 34.dp).graphicsLayer { translationX = hit.value * 18.dp.toPx(); rotationZ = hit.value * 6f; alpha = 0.45f + 0.55f * left })
                Text(floor.guard, style = MaterialTheme.typography.headlineSmall, color = Night.text, modifier = Modifier.padding(top = 14.dp))
                if (x.questions.size < 3) {
                    // too few words met so far to fight with
                    Text("Он смотрит на вас, потом на часы. Слов пока мало, и он пропускает так.", style = MaterialTheme.typography.bodyLarge, color = Night.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
                    if (prize == null) FireButton({ scope.launch { prize = withContext(Dispatchers.IO) { ReadStore.beaten(c) } } }, Modifier.fillMaxWidth().padding(top = 24.dp)) { Text("Пройти") }
                } else {
                    Text(if (prize != null) floor.beaten else if (x.over) floor.laugh else if (x.at == 0 && x.hearts == Fight.HEARTS) floor.greet else "Осталось слов: ${x.questions.size - x.at}", style = MaterialTheme.typography.bodyLarge, color = Night.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
                    Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { for (i in 0 until Fight.HEARTS) Glyph(if (i < x.hearts) "crowned-heart" else "broken-heart", 26.dp, if (i < x.hearts) Color(0xFFE0604C) else Night.dim) }
                    if (!x.over || said != null) {
                        val a = x.questions[minOf(step, x.questions.lastIndex)]
                        Column(Modifier.fillMaxWidth().padding(top = 22.dp).clip(RoundedCornerShape(22.dp)).background(Night.wall).padding(20.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Text(a.word, style = serif(30, 38, Night.text))
                            if (a.phrase.isNotEmpty()) Text(a.phrase, style = serif(16, 23, Night.muted), maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 4.dp))
                            for (o in a.options) { val right = said != null && o == a.right; val wrong = said == o && o != a.right
                                Text(o, style = MaterialTheme.typography.bodyLarge, color = if (right) Night.ink else if (wrong) Color(0xFFFF9C8A) else Night.text,
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (right) Night.flame else Night.edge).clickable(enabled = said == null) {
                                        said = o; val ok = x.answer(o); haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        scope.launch(Dispatchers.IO) { ReadStore.answered(c, a.word, ok) }
                                        scope.launch { if (ok) { hit.animateTo(1f, spring(stiffness = 1400f)); hit.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = 500f)) } }
                                        // after a mistake — time to see the right answer
                                        scope.launch { delay(if (ok) 650 else 1700); if (x.won) prize = withContext(Dispatchers.IO) { ReadStore.beaten(c) }; step = x.at; said = null }
                                    }.padding(horizontal = 16.dp, vertical = 14.dp)) }
                        }
                    } else if (!x.won) {
                        FireButton({ round++; f = null }, Modifier.fillMaxWidth().padding(top = 24.dp)) { Text("Ещё раз", style = MaterialTheme.typography.titleMedium) }
                        Text("Ничего не потеряно. Он никуда не уйдёт, а слова уже знакомее.", style = MaterialTheme.typography.bodyMedium, color = Night.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
                    }
                }
                prize?.let { l -> val k = remember { Animatable(0f) }; LaunchedEffect(l) { k.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 180f)) }
                    Column(Modifier.padding(top = 22.dp).graphicsLayer { scaleX = 0.4f + 0.6f * k.value; scaleY = scaleX; alpha = k.value.coerceIn(0f, 1f) }, horizontalAlignment = Alignment.CenterHorizontally) {
                        MedalView(lookOf(l), 148.dp, null); Text(l.en, style = serif(24, 30, Night.text), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp)); Text(l.ru, style = MaterialTheme.typography.bodyMedium, color = Night.muted)
                        Text(l.flavor, style = MaterialTheme.typography.bodyMedium, color = Night.text, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp)) }
                    FireButton(onClose, Modifier.fillMaxWidth().padding(top = 24.dp)) { Text("Спуститься ниже", style = MaterialTheme.typography.titleMedium) } }
                if (prize == null) TextButton(onClose, Modifier.padding(top = 10.dp, bottom = 24.dp)) { Text("Вернуться позже", color = Night.muted) } else Box(Modifier.height(30.dp))
            }
        }
    }
}

/** The finds: what is met and what is not yet. */
@Composable
internal fun BagScreen(nav: Nav, tick: Int) {
    val c = LocalContext.current; val q = remember(tick) { ReadStore.quest(c) }; var all by remember { mutableStateOf<List<Story>>(emptyList()) }
    LaunchedEffect(Unit) { all = ReadStore.stories(c) }
    var open by remember { mutableStateOf<Triple<com.brahmadeo.supertonic.tts.ui.MedalArt.Look, Triple<String, String, String>, String>?>(null) }
    Page("Находки", nav) { pad -> LazyVerticalGrid(GridCells.Adaptive(96.dp), Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (t in listOf(Tier.LEGEND, Tier.EPIC, Tier.RARE, Tier.COMMON)) {
            val list = LootCatalog.ALL.filter { it.tier == t }
            item(span = { GridItemSpan(maxLineSpan) }) { Text("${NAMES[t]}: ${list.count { it.id in q.bag }} из ${list.size}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 6.dp, top = 16.dp)) }
            items(list, key = { it.id }) { l -> val n = q.bag[l.id] ?: 0
                Cell(if (n > 0) l.en else "Не найдено", n > 0, { MedalView(lookOf(l, n == 0), 76.dp, null) }) { open = Triple(lookOf(l), Triple(l.en, l.ru, l.flavor), if (n > 1) "Найдено $n раза".replace("раза", if (n % 10 in 2..4 && n % 100 !in 12..14) "раза" else "раз") else "") } }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { Text("Реликвии историй: ${q.relics.size} из ${all.size}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 6.dp, top = 16.dp)) }
        items(all, key = { "s" + it.id }) { s -> val has = s.id in q.relics; Cell(if (has) s.relic.en else s.ru, has, { MedalView(lookOf(s, !has), 76.dp, null) }) { open = Triple(lookOf(s), Triple(s.relic.en, s.relic.ru, s.relic.flavor), "«${s.ru}» дочитана") } }
    } }
    open?.let { (look, t, note) -> AlertDialog(onDismissRequest = { open = null }, confirmButton = { TextButton({ open = null }) { Text("Закрыть") } }, icon = { MedalView(look, 132.dp, null) },
        title = { Text(t.first, style = serif(22, 28, MaterialTheme.colorScheme.onSurface), textAlign = TextAlign.Center) }, text = { Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text(t.second, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center); Text(t.third, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
            if (note.isNotEmpty()) Text(note, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp)) } }) }
}
private val NAMES = mapOf(Tier.LEGEND to "Легендарные", Tier.EPIC to "Эпические", Tier.RARE to "Редкие", Tier.COMMON to "Обычные")

@Composable
private fun Cell(name: String, has: Boolean, art: @Composable () -> Unit, onClick: () -> Unit) = Column(Modifier.clip(RoundedCornerShape(14.dp)).clickable(enabled = has, onClick = onClick).padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    art(); Text(name, style = MaterialTheme.typography.labelMedium, color = if (has) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp)) }

/** The level: words from common to rare, three of each kind, until they stop being known. A minute or so. */
@Composable
internal fun TestScreen(nav: Nav, onDone: () -> Unit) {
    val c = LocalContext.current; val rnd = remember { Random(System.nanoTime()) }
    val done = remember { ArrayList<Triple<Int, Int, Int>>() }
    var band by remember { mutableIntStateOf(0) }; var asks by remember { mutableStateOf(LevelWords.ask(0, rnd)) }; var i by remember { mutableIntStateOf(0) }; var right by remember { mutableIntStateOf(0) }; var n by remember { mutableIntStateOf(1) }
    var result by remember { mutableStateOf<Int?>(null) }; var next by remember { mutableStateOf<Story?>(null) }
    fun answer(o: String?) {
        val r = right + if (o == asks[i].right) 1 else 0
        if (i + 1 < asks.size) { right = r; i++; n++; return }
        done += Triple(band, r, asks.size)
        if (LevelWords.ends(done)) { val k = Stock.fromTest(done); ReadStore.setKnown(c, k); result = k } else { band++; asks = LevelWords.ask(band, rnd); i = 0; right = 0; n++ }
    }
    LaunchedEffect(result) { if (result != null) next = ReadStore.forYou(c).firstOrNull { ReadStore.read(c, it.first.id) == 0 }?.first }
    Page("Проверка уровня", nav) { pad -> Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        val k = result
        if (k == null) {
            val a = asks[i]
            Text("Слово $n. Их будет не больше ${Stock.BANDS.size * LevelWords.PER_BAND}.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp))
            Text(a.word, style = serif(40, 50, MaterialTheme.colorScheme.onSurface), modifier = Modifier.padding(top = 26.dp, bottom = 22.dp))
            for (o in a.options) Text(o, style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable { answer(o) }.padding(horizontal = 18.dp, vertical = 17.dp))
            TextButton({ answer(null) }, Modifier.padding(top = 4.dp)) { Text("Не знаю") }
            Text("Не угадывайте: так книги подберутся точнее.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, bottom = 24.dp))
        } else {
            Text("Около ${thousands(k)} слов", style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(top = 26.dp))
            Text("Это уровень ${Stock.level(k)}. Оценка примерная: дальше её уточнит само чтение.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            next?.let { s -> Text("Вам подойдёт", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 30.dp, bottom = 12.dp))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainer).clickable { onDone(); nav.go("story:${s.id}") }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    StoryCover(s, Modifier.padding(end = 16.dp).height(118.dp)); Column { Text(s.ru, style = MaterialTheme.typography.titleLarge); Text(s.about, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp)) } } }
            Button(onDone, Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 24.dp).height(52.dp), shape = RoundedCornerShape(16.dp)) { Text("Готово") }
        }
    } }
}
