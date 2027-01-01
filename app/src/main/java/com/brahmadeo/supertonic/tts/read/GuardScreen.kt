package com.brahmadeo.supertonic.tts.read

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.ui.MedalArt
import com.brahmadeo.supertonic.tts.ui.MedalView
import com.brahmadeo.supertonic.tts.ui.art.Doorway
import com.brahmadeo.supertonic.tts.ui.art.Flood
import com.brahmadeo.supertonic.tts.ui.art.Glory
import com.brahmadeo.supertonic.tts.ui.art.around
import com.brahmadeo.supertonic.tts.ui.art.pause
import com.brahmadeo.supertonic.tts.ui.art.rememberClock
import com.brahmadeo.supertonic.tts.ui.art.rememberLive
import com.brahmadeo.supertonic.tts.ui.lighter
import com.brahmadeo.supertonic.tts.utils.MedalShape
import com.brahmadeo.supertonic.tts.utils.Tier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The guard of the floor stands before the closed door with the reader's own words, six of them, two mistakes forgiven.
 * A defeat takes nothing away; beaten, he steps aside, the door opens, and the find is behind it.
 */
@Composable
internal fun GuardScreen(onClose: () -> Unit, known: Fight? = null) {
    LightBars()
    val c = LocalContext.current; val scope = rememberCoroutineScope(); val haptic = LocalHapticFeedback.current; val live = rememberLive(); val t by rememberClock(live)
    var f by remember { mutableStateOf<Fight?>(null) }; var round by remember { mutableIntStateOf(0) }; var step by remember { mutableIntStateOf(0) }
    var said by remember { mutableStateOf<String?>(null) }; var prize by remember { mutableStateOf<Loot?>(null) }
    val floor = remember { LootCatalog.floor((ReadStore.quest(c).floor - 1).coerceAtLeast(0)) }; val face = remember(floor) { MedalArt.Look(MedalShape.SHIELD, 0xFF5B2320.toInt(), Tier.LEGEND, floor.icon) }
    LaunchedEffect(round) { f = known ?: ReadStore.fight(c); step = 0; said = null }
    val hit = remember { Animatable(0f) }; val blow = remember { Animatable(0f) }; val door = remember { Animatable(0f) }; val pass = remember { Animatable(0f) }; val come = remember { Animatable(0f) }; val rest = remember { Animatable(0f) }
    LaunchedEffect(prize) { if (prize == null) return@LaunchedEffect
        if (!live) { door.snapTo(1f); pass.snapTo(1f); come.snapTo(1f); rest.snapTo(1f); return@LaunchedEffect }
        pause(650); haptic.performHapticFeedback(HapticFeedbackType.LongPress); launch { door.animateTo(1f, tween(1150, easing = CubicBezierEasing(0.55f, 0.02f, 0.25f, 1f))) }
        pause(600); launch { pass.animateTo(1f, tween(1000, easing = CubicBezierEasing(0.5f, 0f, 0.3f, 1f))) }; pause(460); launch { come.animateTo(1f, spring(dampingRatio = 0.52f, stiffness = 90f)) }; pause(420); rest.animateTo(1f, tween(460)) }
    val glow = prize?.let { Color(MedalArt.tierColor(it.tier)).lighter() } ?: Night.flame
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF241A14), Night.stone, Night.stone)))) {
        val x = f ?: return@Box; val out = ((pass.value - 0.05f) / 0.30f).coerceIn(0f, 1f); val beaten = ((door.value) / 0.35f).coerceIn(0f, 1f)
        if (pass.value < 0.82f) { Doorway(glow, { door.value }, { pass.value }); Box(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - beaten }.background(Brush.verticalGradient(0f to Color(0x66100C0B), 0.45f to Color(0x8C100C0B), 1f to Color(0xF2100C0B)))) }
        if (out < 1f) Column(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - maxOf(out, beaten) }.verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 520.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                // his shield takes the blows; a wrong word — and it comes forward
                MedalView(face, 164.dp, null, Modifier.padding(top = 26.dp).graphicsLayer { translationX = hit.value * 20.dp.toPx() + beaten * 220.dp.toPx(); rotationZ = hit.value * 7f; rotationY = hit.value * 24f; cameraDistance = 12f * density; val s = 1f - 0.06f * hit.value + 0.13f * blow.value; scaleX = s; scaleY = s; translationY = if (live) 2.5.dp.toPx() * kotlin.math.sin(t * 1.1f) else 0f }) { if (live) (t % 6f) / 1.6f else -1f }
                Text(floor.guard, style = MaterialTheme.typography.headlineLarge, color = Night.text, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
                if (x.questions.size < 3) {
                    // too few words met so far to fight with
                    Text("Он смотрит на вас, потом на часы. Слов пока мало, и он пропускает так.", style = MaterialTheme.typography.bodyLarge, color = Night.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
                    if (prize == null) FireButton({ scope.launch { prize = withContext(Dispatchers.IO) { ReadStore.beaten(c) } } }, Modifier.fillMaxWidth().padding(top = 24.dp)) { Text("Пройти", style = MaterialTheme.typography.titleMedium) }
                } else {
                    Text(if (prize != null) floor.beaten else if (x.over) floor.laugh else if (x.at == 0 && x.hearts == Fight.HEARTS) floor.greet else "Осталось слов: ${x.questions.size - x.at}", style = MaterialTheme.typography.bodyLarge, color = Night.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { for (i in 0 until Fight.HEARTS) { val whole = i < x.hearts; val beat = if (live && whole) 1f + 0.07f * maxOf(0f, kotlin.math.sin(t * 5.2f - i * 0.5f)) else 1f; Glyph(if (whole) "crowned-heart" else "broken-heart", 30.dp, if (whole) Color(0xFFE0604C) else Night.dim, Modifier.graphicsLayer { scaleX = beat; scaleY = beat }) } }
                    if (!x.over || said != null) AnimatedContent(minOf(step, x.questions.lastIndex), transitionSpec = { (slideInHorizontally(tween(260)) { it / 3 } + fadeIn(tween(220))) togetherWith (slideOutHorizontally(tween(200)) { -it / 3 } + fadeOut(tween(150))) }, label = "word") { at ->
                        val a = x.questions[at]
                        Column(Modifier.fillMaxWidth().padding(top = 18.dp).clip(RoundedCornerShape(18.dp)).background(Brush.verticalGradient(listOf(Color(0xF02C2422), Color(0xF01C1817)))).padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Text(a.word, style = serif(32, 40, Night.text))
                            if (a.phrase.isNotEmpty()) Text(a.phrase, style = serif(17, 23, Night.muted), maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 4.dp))
                            for (o in a.options) { val right = at == step && said != null && o == a.right; val wrong = at == step && said == o && o != a.right
                                Text(o, style = MaterialTheme.typography.bodyLarge, color = if (right) Night.ink else if (wrong) Color(0xFFFF9C8A) else Night.text,
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (right) Night.flame else Night.edge).clickable(enabled = said == null && at == step) {
                                        said = o; val ok = x.answer(o); haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        scope.launch(Dispatchers.IO) { ReadStore.answered(c, a.word, ok) }
                                        scope.launch { if (ok) { hit.animateTo(1f, spring(stiffness = 1400f)); hit.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 420f)) } else { blow.animateTo(1f, tween(110)); blow.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 260f)) } }
                                        // after a mistake — time to see the right answer
                                        scope.launch { delay(if (ok) 650 else 1700); if (x.won) prize = withContext(Dispatchers.IO) { ReadStore.beaten(c) }; step = x.at; said = null }
                                    }.padding(horizontal = 16.dp, vertical = 14.dp)) }
                        }
                    } else if (!x.won) {
                        FireButton({ round++; f = null }, Modifier.fillMaxWidth().padding(top = 24.dp)) { Text("Ещё раз", style = MaterialTheme.typography.titleMedium) }
                        Text("Ничего не потеряно. Он никуда не уйдёт, а слова уже знакомее.", style = MaterialTheme.typography.bodyMedium, color = Night.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
                    }
                }
                if (prize == null) TextButton(onClose, Modifier.padding(top = 10.dp, bottom = 24.dp)) { Text("Вернуться позже", color = Night.muted) }
            }
        }
        prize?.let { l -> if (pass.value > 0.35f) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp, vertical = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) { Glory(glow, { come.value }, Modifier.around(520.dp, 88.dp)); Column(Modifier.widthIn(max = 520.dp), horizontalAlignment = Alignment.CenterHorizontally) { Find(l, remember(l) { ReadStore.quest(c).bag[l.id] ?: 1 }, false, { come.value }) { rest.value } } }
            Column(Modifier.widthIn(max = 520.dp).graphicsLayer { alpha = rest.value; translationY = (1f - rest.value) * 24.dp.toPx() }, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(floor.beaten, style = MaterialTheme.typography.bodyLarge, color = Night.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 20.dp))
                FireButton(onClose, Modifier.fillMaxWidth().padding(top = 26.dp)) { Text("Спуститься ниже", style = MaterialTheme.typography.titleMedium) }; Box(Modifier.height(20.dp)) } } }
        if (pass.value > 0f && pass.value < 1f) Flood(glow, { pass.value })
    }
}
