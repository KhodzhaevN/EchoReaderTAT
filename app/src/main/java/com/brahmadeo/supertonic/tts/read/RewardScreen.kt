package com.brahmadeo.supertonic.tts.read

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.ui.MedalArt
import com.brahmadeo.supertonic.tts.ui.MedalView
import com.brahmadeo.supertonic.tts.ui.lighter
import com.brahmadeo.supertonic.tts.ui.theme.Motion
import com.brahmadeo.supertonic.tts.utils.GoalCoach
import com.brahmadeo.supertonic.tts.utils.MedalShape
import com.brahmadeo.supertonic.tts.utils.Tier
import kotlinx.coroutines.delay

/** How a find looks: a round plate, its rim — of its rarity. */
internal fun lookOf(l: Loot, locked: Boolean = false) = MedalArt.Look(MedalShape.ROUND, when (l.tier) { Tier.COMMON -> 0xFF5B4636; Tier.RARE -> 0xFF35566B; Tier.EPIC -> 0xFF5A3A6E; else -> 0xFF7A2A2A }.toInt(), l.tier, l.icon, locked)
internal fun lookOf(s: Story, locked: Boolean = false) = MedalArt.Look(MedalShape.CREST, s.color, Tier.PLATINUM, s.relic.icon, locked)

/** What is behind the door: the find, the torch, the words met — and the line that calls on. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RewardScreen(x: Piece, d: ReadStore.Done, looked: List<ReadStore.Looked>, then: Pair<Story, Float>?, onNext: (List<ReadStore.Looked>) -> Unit, onGuard: (List<ReadStore.Looked>) -> Unit, onStory: (Story, List<ReadStore.Looked>) -> Unit, onEnough: (List<ReadStore.Looked>) -> Unit) {
    LightBars()
    val keep = remember(d) { mutableStateListOf<String>().apply { addAll(looked.map { it.word }) } }
    val words = { looked.filter { it.word in keep } }
    val open = remember(d) { Animatable(0f) }; val rest = remember(d) { Animatable(0f) }; val haptic = LocalHapticFeedback.current
    LaunchedEffect(d) { delay(120); haptic.performHapticFeedback(HapticFeedbackType.LongPress); open.animateTo(1f, spring(dampingRatio = 0.58f, stiffness = 170f)) }
    LaunchedEffect(d) { delay(420); rest.animateTo(1f, tween(380, easing = Motion.EaseOut)) }
    val q = d.room.quest; val best = d.room.finds.maxBy { it.tier }

    Box(Modifier.fillMaxSize().background(Night.stone)) {
        // the light behind the find: of its rarity's colour
        val glow = Color(MedalArt.tierColor(best.tier))
        Canvas(Modifier.fillMaxSize()) { val r = size.width * (0.35f + 0.5f * open.value); drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.42f * open.value.coerceIn(0f, 1f)), Color.Transparent), Offset(size.width / 2, size.height * 0.24f), r), r, Offset(size.width / 2, size.height * 0.24f)) }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 520.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Комната ${q.rooms}, глубина ${q.depth} м", style = MaterialTheme.typography.labelLarge, color = Night.muted, modifier = Modifier.padding(top = 22.dp))
                if (d.room.chest) Text("В этой стоял сундук", style = MaterialTheme.typography.titleMedium, color = Night.flame, modifier = Modifier.padding(top = 4.dp))
                Row(Modifier.padding(top = 22.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for ((i, l) in d.room.finds.withIndex()) Column(Modifier.weight(1f).graphicsLayer { val k = open.value; scaleX = 0.3f + 0.7f * k; scaleY = scaleX; alpha = k.coerceIn(0f, 1f); rotationZ = (1f - k) * (if (i == 0) -24f else 24f) }, horizontalAlignment = Alignment.CenterHorizontally) { Find(l, d.room.finds.size > 1) }
                }
                Column(Modifier.graphicsLayer { alpha = rest.value; translationY = (1f - rest.value) * 24.dp.toPx() }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(LootCatalog.keeper(q.rooms), style = MaterialTheme.typography.bodyLarge, color = Night.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 18.dp))
                    d.finished?.let { s -> Ending(s) }
                    // the torch: said when it was lit today, or saved
                    if (d.room.lit) Row(Modifier.fillMaxWidth().padding(top = 20.dp).clip(RoundedCornerShape(18.dp)).background(Night.wall).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Torch(44.dp, true)
                        Column(Modifier.padding(start = 10.dp)) {
                            Text(if (q.torch == 1) "Факел зажжён" else "Факел горит ${q.torch} ${GoalCoach.days(q.torch)}", style = MaterialTheme.typography.titleMedium, color = Night.text)
                            Text(if (d.room.saved > 0) "Масло спасло его, пока вас не было. Осталось: ${q.oil}." else if (q.torch == 1) "На сегодня этого уже достаточно." else "Сегодняшний день засчитан.", style = MaterialTheme.typography.bodyMedium, color = Night.muted)
                        }
                    }
                    if (d.room.oil) Text("В сундуке нашлось масло: пропущенный день факел не погасит. Запас: ${q.oil} из ${Quest.OIL}.", style = MaterialTheme.typography.bodyMedium, color = Night.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
                    if (d.grew > 0) Text("Ваш словарь подрос: около ${thousands(d.known)} слов.", style = MaterialTheme.typography.bodyMedium, color = Night.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
                    if (looked.isNotEmpty()) {
                        Text("Возьмём в карточки", style = MaterialTheme.typography.titleSmall, color = Night.text, modifier = Modifier.padding(top = 22.dp))
                        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (l in looked) { val on = l.word in keep
                                Column(Modifier.clip(RoundedCornerShape(12.dp)).background(if (on) Night.edge else Night.wall).clickable { if (on) keep.remove(l.word) else keep.add(l.word) }.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                    Text(l.word, style = serif(16, 20, if (on) Night.text else Night.dim)); Text(l.tr.take(32), style = MaterialTheme.typography.labelMedium, color = if (on) Night.muted else Night.dim) } }
                        }
                    }
                    if (d.finished == null && x.hook.isNotEmpty()) Text(x.hook, style = serif(22, 31, Night.text), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 30.dp))
                    Box(Modifier.height(20.dp))
                    when {
                        q.guardWaits -> { val f = LootCatalog.floor(q.floor - 1)
                            Text("Этаж пройден. Выход закрывает «${f.guard}».", style = MaterialTheme.typography.titleMedium, color = Night.text, textAlign = TextAlign.Center)
                            FireButton({ onGuard(words()) }, Modifier.fillMaxWidth().padding(top = 14.dp)) { Text("Выйти к стражу", style = MaterialTheme.typography.titleMedium) }
                            if (d.finished == null) TextButton({ onNext(words()) }, Modifier.padding(top = 4.dp)) { Text("Сначала узнаю, что дальше", color = Night.muted) } }
                        d.finished != null -> { if (then != null) {
                                Text("Дальше может быть это", style = MaterialTheme.typography.titleSmall, color = Night.muted)
                                Row(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(18.dp)).background(Night.wall).clickable { onStory(then.first, words()) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StoryCover(then.first, Modifier.size(width = 64.dp, height = 94.dp))
                                    Column(Modifier.padding(start = 14.dp)) { Text(then.first.ru, style = MaterialTheme.typography.titleMedium, color = Night.text); Text(then.first.about, style = MaterialTheme.typography.bodyMedium, color = Night.muted) } } } }
                        else -> FireButton({ onNext(words()) }, Modifier.fillMaxWidth()) { Text("Дальше", style = MaterialTheme.typography.titleMedium) }
                    }
                    TextButton({ onEnough(words()) }, Modifier.padding(top = 6.dp, bottom = 28.dp)) { Text("На сегодня хватит", color = Night.muted) }
                }
            }
        }
    }
}

@Composable
private fun Find(l: Loot, small: Boolean) {
    MedalView(lookOf(l), if (small) 112.dp else 148.dp, null)
    Text("${l.tier.title} находка", style = MaterialTheme.typography.labelMedium, color = Color(MedalArt.tierColor(l.tier)).lighter(), modifier = Modifier.padding(top = 8.dp))
    Text(l.en, style = if (small) serif(18, 23, Night.text) else serif(25, 31, Night.text), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 2.dp))
    Text(l.ru, style = MaterialTheme.typography.bodyMedium, color = Night.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 2.dp))
    Text(l.flavor, style = MaterialTheme.typography.bodyMedium, color = Night.text, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
}

/** The story is over: what stays of it. */
@Composable
private fun Ending(s: Story) = Column(Modifier.fillMaxWidth().padding(top = 22.dp).clip(RoundedCornerShape(18.dp)).background(Night.wall).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Text("«${s.ru}» дочитана", style = MaterialTheme.typography.titleLarge, color = Night.text, textAlign = TextAlign.Center)
    MedalView(lookOf(s), 120.dp, null, Modifier.padding(top = 12.dp))
    Text(s.relic.en, style = serif(20, 26, Night.text), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
    Text(s.relic.ru, style = MaterialTheme.typography.bodyMedium, color = Night.muted, textAlign = TextAlign.Center)
    Text(s.relic.flavor, style = MaterialTheme.typography.bodyMedium, color = Night.text, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
}
