package com.brahmadeo.supertonic.tts.read

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.ui.MedalArt
import com.brahmadeo.supertonic.tts.ui.MedalView
import com.brahmadeo.supertonic.tts.ui.art.Chest
import com.brahmadeo.supertonic.tts.ui.art.Doorway
import com.brahmadeo.supertonic.tts.ui.art.Flood
import com.brahmadeo.supertonic.tts.ui.art.Glory
import com.brahmadeo.supertonic.tts.ui.art.around
import com.brahmadeo.supertonic.tts.ui.art.pause
import com.brahmadeo.supertonic.tts.ui.art.rememberClock
import com.brahmadeo.supertonic.tts.ui.art.rememberLive
import com.brahmadeo.supertonic.tts.ui.art.rememberTilt
import com.brahmadeo.supertonic.tts.ui.lighter
import com.brahmadeo.supertonic.tts.ui.theme.Motion
import com.brahmadeo.supertonic.tts.utils.Achievements
import com.brahmadeo.supertonic.tts.utils.GoalCoach
import com.brahmadeo.supertonic.tts.utils.MedalShape
import com.brahmadeo.supertonic.tts.utils.Tier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch

/** How a find looks: a round plate, its rim — of its rarity. */
internal fun lookOf(l: Loot, locked: Boolean = false) = MedalArt.Look(MedalShape.ROUND, when (l.tier) { Tier.COMMON -> 0xFF5B4636; Tier.RARE -> 0xFF35566B; Tier.EPIC -> 0xFF5A3A6E; else -> 0xFF7A2A2A }.toInt(), l.tier, l.icon, locked)
internal fun lookOf(s: Story, locked: Boolean = false) = MedalArt.Look(MedalShape.CREST, s.color, Tier.PLATINUM, s.relic.icon, locked)

/**
 * What is behind the door. The door itself comes first: it swings open, one goes in, and there the find is — with the torch,
 * the words met and the line that calls on. In a room with a chest the chest is opened. A touch hurries it all.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RewardScreen(x: Piece, d: ReadStore.Done, looked: List<ReadStore.Looked>, then: Pair<Story, Float>?, onNext: () -> Unit, onGuard: () -> Unit, onStory: (Story) -> Unit, onEnough: () -> Unit) {
    LightBars()
    val c = LocalContext.current.applicationContext; val scope = rememberCoroutineScope(); val live = rememberLive(); val page = MaterialTheme.colorScheme.surface
    val off = remember(d) { mutableStateListOf<String>() }                  // the words taken out of the cards again
    val veil = remember(d) { Animatable(if (live) 1f else 0f) }; val door = remember(d) { Animatable(if (live) 0f else 1f) }; val pass = remember(d) { Animatable(if (live) 0f else 1f) }; val lid = remember(d) { Animatable(if (live) 0f else 1f) }
    val open = remember(d) { Animatable(if (live) 0f else 1f) }; val rest = remember(d) { Animatable(if (live) 0f else 1f) }; val haptic = LocalHapticFeedback.current; var hurry by remember(d) { mutableStateOf(false) }
    // (the door stood at the end of the text: from that very place it comes to the middle)
    val from = remember(d) { Threshold.y.also { Threshold.y = Float.NaN } }; val slide = remember(d) { Animatable(if (from.isNaN()) 0f else 1f) }
    LaunchedEffect(d, hurry) {
        if (hurry || !live) { veil.snapTo(0f); door.snapTo(1f); pass.snapTo(1f); lid.snapTo(1f); open.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 260f)); rest.animateTo(1f, tween(260)); return@LaunchedEffect }
        launch { veil.animateTo(0f, tween(if (from.isNaN()) 340 else 260)) }; launch { slide.animateTo(0f, tween(480, easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f))) }
        pause(if (from.isNaN()) 300 else 430); haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        // (heavy: it is slow to start, then goes by itself)
        launch { door.animateTo(1f, tween(1150, easing = CubicBezierEasing(0.55f, 0.02f, 0.25f, 1f))) }
        pause(560); launch { pass.animateTo(1f, tween(1000, easing = CubicBezierEasing(0.5f, 0f, 0.3f, 1f))) }
        pause(if (d.room.chest) 620 else 430)
        if (d.room.chest) { launch { lid.animateTo(1f, tween(620, easing = CubicBezierEasing(0.5f, 0f, 0.3f, 1f))) }; pause(300) }
        haptic.performHapticFeedback(HapticFeedbackType.LongPress); launch { open.animateTo(1f, spring(dampingRatio = 0.52f, stiffness = 90f)) }
        pause(420); rest.animateTo(1f, tween(480, easing = Motion.EaseOut))
    }
    val q = d.room.quest; val best = d.room.finds.maxBy { it.tier }; val glow = Color(MedalArt.tierColor(best.tier)).lighter()
    // the medals earned by this episode are shown here, under the find, not over it
    val medals = remember(d) { Achievements.pops.toList() }; LaunchedEffect(d) { Achievements.pops.removeAll(medals) }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF241A14), Night.stone, Night.stone)))) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 520.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (d.room.chest) "Комната ${q.rooms}, и в ней сундук" else "Комната ${q.rooms}", style = MaterialTheme.typography.titleSmall, color = if (d.room.chest) Night.flame else Night.muted, modifier = Modifier.padding(top = 20.dp).graphicsLayer { alpha = rest.value })
                // (the light goes out past the edges of its own place: it takes no room)
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    val two = d.room.finds.size > 1; Glory(glow, { open.value * (if (two) 0.7f else 1f) }, Modifier.around(500.dp, if (two) 77.dp else 102.dp))
                    Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        for ((i, l) in d.room.finds.withIndex()) Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) { Find(l, q.bag[l.id] ?: 1, d.room.finds.size > 1, { open.value }, if (i == 0) -1f else 1f) { rest.value } }
                    }
                    if (d.room.chest) Chest({ lid.value }, 270.dp, Modifier.graphicsLayer { val k = open.value.coerceIn(0f, 1f); val p = ((pass.value - 0.3f) / 0.5f).coerceIn(0f, 1f); translationY = 40.dp.toPx() + 190.dp.toPx() * k * k; alpha = p * (1f - ((k - 0.35f) / 0.5f).coerceIn(0f, 1f)); val s = 0.8f + 0.2f * p; scaleX = s; scaleY = s })
                }
                Column(Modifier.graphicsLayer { alpha = rest.value; translationY = (1f - rest.value) * 30.dp.toPx() }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(LootCatalog.keeper(q.rooms), style = MaterialTheme.typography.bodyLarge, color = Night.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 18.dp))
                    d.finished?.let { s -> Ending(s) }
                    // the torch: said when it was lit today, or saved
                    if (d.room.lit) Slab(Modifier.padding(top = 20.dp)) {
                        Torch(54.dp, true)
                        Column(Modifier.padding(start = 10.dp)) {
                            Text(if (q.torch == 1) "Факел зажжён" else "Факел горит ${q.torch} ${GoalCoach.days(q.torch)}", style = MaterialTheme.typography.titleLarge, color = Night.text)
                            Text(if (d.room.saved > 0) "Масло спасло его, пока вас не было. Осталось: ${q.oil}." else if (q.torch == 1) "На сегодня этого уже достаточно." else "Сегодняшний день засчитан.", style = MaterialTheme.typography.bodyMedium, color = Night.muted)
                        }
                    }
                    for (g in medals.take(3)) Slab(Modifier.padding(top = 10.dp)) {
                        MedalView(g.look, 54.dp, null)
                        Column(Modifier.padding(start = 12.dp)) {
                            Text("Медаль «${g.medal.title}»", style = MaterialTheme.typography.titleMedium, color = Night.text)
                            Text(g.medal.flavor, style = MaterialTheme.typography.bodyMedium, color = Night.muted)
                        }
                    }
                    if (d.room.oil) Text("В сундуке нашлось масло: пропущенный день факел не погасит. Запас: ${q.oil} из ${Quest.OIL}.", style = MaterialTheme.typography.bodyMedium, color = Night.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
                    // the stock of words is spoken of when it passes a hundred, not every time
                    if (d.known / 100 > d.was / 100) Text("Ваш словарь: уже около ${thousands(d.known)} слов.", style = MaterialTheme.typography.bodyMedium, color = Night.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
                    if (d.met.isNotEmpty()) Text((if (d.met.size == 1) "Встретилось ваше слово: " else "Встретились ваши слова: ") + d.met.take(6).joinToString(", ") + ". Вы прочли его без подсказки.".let { if (d.met.size == 1) it else it.replace("его", "их") },
                        style = MaterialTheme.typography.bodyMedium, color = Night.flame, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp))
                    if (looked.isNotEmpty()) {
                        Text(if (looked.size == 1) "Новое слово уже в карточках" else "Новые слова уже в карточках", style = MaterialTheme.typography.titleMedium, color = Night.text, modifier = Modifier.padding(top = 24.dp))
                        FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (l in looked) { val on = l.word !in off
                                Column(Modifier.clip(RoundedCornerShape(8.dp)).background(if (on) Color(0xFFEBDFC4) else Night.wall).clickable(enabled = l.kept || !on) {
                                    if (on) off.add(l.word) else off.remove(l.word)
                                    scope.launch(Dispatchers.IO + NonCancellable) { if (on) ReadStore.outOfCards(c, x.book, l) else ReadStore.toCards(c, x.book, l) }
                                }.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                    Text(l.word, style = serif(16, 20, if (on) Color(0xFF241A10) else Night.dim).copy(textDecoration = if (on) null else TextDecoration.LineThrough)); Text(l.tr.take(32), style = MaterialTheme.typography.labelMedium, color = if (on) Color(0xFF6B5A42) else Night.dim) } }
                        }
                        if (looked.any { it.kept }) Text("Знакомое можно убрать нажатием.", style = MaterialTheme.typography.bodyMedium, color = Night.dim, modifier = Modifier.padding(top = 8.dp))
                    }
                    if (d.finished == null && d.hook.isNotEmpty()) Text(d.hook, style = serif(23, 31, Night.text), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 30.dp))
                    Box(Modifier.height(22.dp))
                    when {
                        q.guardWaits -> { val f = LootCatalog.floor(q.floor - 1)
                            Text("Этаж пройден. Выход закрывает «${f.guard}».", style = MaterialTheme.typography.titleMedium, color = Night.text, textAlign = TextAlign.Center)
                            FireButton(onGuard, Modifier.fillMaxWidth().padding(top = 14.dp)) { Text("Выйти к стражу", style = MaterialTheme.typography.titleMedium) }
                            if (d.finished == null) TextButton(onNext, Modifier.padding(top = 4.dp)) { Text("Сначала узнаю, что дальше", color = Night.muted) } }
                        d.finished != null -> { if (then != null) {
                                Text("Дальше может быть это", style = MaterialTheme.typography.titleSmall, color = Night.muted)
                                Slab(Modifier.padding(top = 10.dp).clickable { onStory(then.first) }) {
                                    StoryCover(then.first, Modifier.width(70.dp), small = true)
                                    Column(Modifier.padding(start = 16.dp)) { Text(then.first.ru, style = MaterialTheme.typography.titleMedium, color = Night.text); Text(then.first.about, style = MaterialTheme.typography.bodyMedium, color = Night.muted) } } } }
                        else -> FireButton(onNext, Modifier.fillMaxWidth()) { Text("Дальше", style = MaterialTheme.typography.titleMedium) }
                    }
                    TextButton(onEnough, Modifier.padding(top = 6.dp, bottom = 28.dp)) { Text("На сегодня хватит", color = Night.muted) }
                }
            }
        }
        if (pass.value < 1f) Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) { hurry = true }) { if (pass.value < 0.82f) Doorway(glow, { door.value }, { pass.value }, Modifier.graphicsLayer { if (!from.isNaN()) translationY = (from - size.height / 2) * slide.value }, above = !from.isNaN()); Flood(glow, { pass.value }) }
        if (veil.value > 0f) Box(Modifier.fillMaxSize().graphicsLayer { alpha = veil.value }.background(page))
    }
}

/** A slab of the dungeon's wall with something on it. */
@Composable
private fun Slab(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) = Row(Modifier.fillMaxWidth().then(modifier).clip(RoundedCornerShape(14.dp)).background(Brush.verticalGradient(listOf(Color(0xFF2A2322), Color(0xFF1F1A1A)))).padding(14.dp), verticalAlignment = Alignment.CenterVertically, content = content)

/**
 * A find and how many times it was found: each time there is something new to it, up to the golden frame. [come] 0…1 — it
 * rises turning; afterwards it sways with the phone and light runs over it. [said] — how much of its words is seen.
 */
@Composable
internal fun Find(l: Loot, times: Int, small: Boolean, come: () -> Float = { 1f }, way: Float = -1f, said: () -> Float = { 1f }) {
    val stars = Loot.stars(times); val live = rememberLive(); val tilt by rememberTilt(live); val t by rememberClock(live)
    MedalView(lookOf(l), if (small) 126.dp else 176.dp, null, Modifier.graphicsLayer { val k = come(); val s = 0.25f + 0.75f * k; scaleX = s; scaleY = s; alpha = (k * 2f).coerceIn(0f, 1f); translationY = (1f - k) * 130.dp.toPx() + (if (live) 3.dp.toPx() * kotlin.math.sin(t * 1.3f) else 0f); rotationY = (1f - k) * 420f * way + tilt.x * 26f; rotationX = -tilt.y * 20f; cameraDistance = 12f * density }) { if (live) ((t + 0.6f) % 5.5f) / 1.5f else -1f }
    Column(Modifier.graphicsLayer { alpha = said() }, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("★".repeat(stars) + "☆".repeat(Loot.STARS - stars), style = MaterialTheme.typography.titleMedium, color = if (stars == Loot.STARS) Night.flame else Night.muted, modifier = Modifier.padding(top = 8.dp).semantics { contentDescription = "Звёзд: $stars из ${Loot.STARS}" })
        Text(when (times) { 1 -> "${l.tier.title} находка"; 2, 3 -> "Нашлась снова"; 4 -> "Теперь в золотой раме"; else -> "Старая знакомая" }, style = MaterialTheme.typography.labelLarge, color = Color(MedalArt.tierColor(l.tier)).lighter(), modifier = Modifier.padding(top = 2.dp))
        Text(l.en, style = if (small) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineLarge, color = Night.text, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 2.dp))
        Text(l.ru, style = MaterialTheme.typography.bodyMedium, color = Night.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 2.dp))
        Text(if (times == 2 || times >= 4) l.more else l.flavor, style = MaterialTheme.typography.bodyLarge, color = Night.text, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
    }
}

/** The story is over: what stays of it. */
@Composable
private fun Ending(s: Story) = Column(Modifier.fillMaxWidth().padding(top = 22.dp).clip(RoundedCornerShape(14.dp)).background(Brush.verticalGradient(listOf(Color(0xFF2A2322), Color(0xFF1F1A1A)))).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Text("«${s.ru}» дочитана", style = MaterialTheme.typography.titleLarge, color = Night.text, textAlign = TextAlign.Center)
    MedalView(lookOf(s), 120.dp, null, Modifier.padding(top = 12.dp))
    Text(s.relic.en, style = serif(20, 26, Night.text), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
    Text(s.relic.ru, style = MaterialTheme.typography.bodyMedium, color = Night.muted, textAlign = TextAlign.Center)
    Text(s.relic.flavor, style = MaterialTheme.typography.bodyMedium, color = Night.text, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
}
