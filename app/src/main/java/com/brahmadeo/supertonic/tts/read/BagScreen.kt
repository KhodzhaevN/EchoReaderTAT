package com.brahmadeo.supertonic.tts.read

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.ui.MedalArt
import com.brahmadeo.supertonic.tts.ui.MedalView
import com.brahmadeo.supertonic.tts.ui.art.Glory
import com.brahmadeo.supertonic.tts.ui.art.NICHE
import com.brahmadeo.supertonic.tts.ui.art.RoomPage
import com.brahmadeo.supertonic.tts.ui.art.Turning
import com.brahmadeo.supertonic.tts.ui.art.around
import com.brahmadeo.supertonic.tts.ui.art.rememberClock
import com.brahmadeo.supertonic.tts.ui.art.rememberLive
import com.brahmadeo.supertonic.tts.ui.lighter
import com.brahmadeo.supertonic.tts.utils.Tier
import kotlinx.coroutines.launch

/** A thing to be looked at closely: its metal, its name, what is said of it. */
internal class Shown(val look: MedalArt.Look, val en: String, val ru: String, val lines: List<String>, val note: String)

/** The finds: each in a niche of its own, lit if it is there. Touched, it is taken out and can be turned in the fingers. */
@Composable
internal fun BagScreen(nav: Nav, tick: Int) {
    val c = LocalContext.current; val cs = MaterialTheme.colorScheme; val q = remember(tick) { ReadStore.quest(c) }; var all by remember { mutableStateOf(ReadStore.storiesNow().orEmpty()) }; var open by remember { mutableStateOf<Shown?>(null) }
    LaunchedEffect(Unit) { all = ReadStore.stories(c) }
    Box(Modifier.fillMaxSize()) {
        RoomPage(NICHE, "Находки", "Найдено ${q.bag.keys.count { k -> LootCatalog.ALL.any { it.id == k } } + q.relics.size} из ${LootCatalog.ALL.size + all.size}", nav.back, crop = 0.12f) {
            LazyVerticalGrid(GridCells.Adaptive(104.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 40.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item(span = { GridItemSpan(maxLineSpan) }) { Text("Чем полнее сундук, тем чаще старая вещь возвращается с продолжением. Три звезды дают золотую раму.", style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)) }
                for (t in listOf(Tier.LEGEND, Tier.EPIC, Tier.RARE, Tier.COMMON)) { val list = LootCatalog.ALL.filter { it.tier == t }
                    item(span = { GridItemSpan(maxLineSpan) }) { Title(NAMES[t].orEmpty(), "${list.count { it.id in q.bag }} из ${list.size}") }
                    items(list, key = { it.id }) { l -> val n = q.bag[l.id] ?: 0; val stars = Loot.stars(n)
                        Niche(lookOf(l, n == 0), if (n > 0) l.en else "Не найдено", stars.takeIf { n > 0 } ?: 0) { open = Shown(lookOf(l), l.en, l.ru, listOfNotNull(l.flavor, l.more.takeIf { stars > 1 }), "★".repeat(stars) + "☆".repeat(Loot.STARS - stars)) } }
                }
                item(span = { GridItemSpan(maxLineSpan) }) { Title("Реликвии историй", "${q.relics.size} из ${all.size}") }
                items(all, key = { "s" + it.id }) { s -> val has = s.id in q.relics; Niche(lookOf(s, !has), if (has) s.relic.en else s.ru, 0) { open = Shown(lookOf(s), s.relic.en, s.relic.ru, listOf(s.relic.flavor), "«${s.ru}» дочитана") } }
            }
        }
        open?.let { x -> Close(x) { open = null } }
    }
}
private val NAMES = mapOf(Tier.LEGEND to "Легендарные", Tier.EPIC to "Эпические", Tier.RARE to "Редкие", Tier.COMMON to "Обычные")

@Composable
private fun Title(t: String, note: String) = androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 16.dp, bottom = 2.dp), verticalAlignment = Alignment.Bottom) {
    Text(t, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f).semantics { heading() }); Text(note, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 3.dp)) }

/** One niche: an arch in the wall; a light burns in it when the thing is there. */
@Composable
internal fun Niche(look: MedalArt.Look, name: String, stars: Int, onClick: () -> Unit) { val cs = MaterialTheme.colorScheme; val dark = cs.surface.luminance() < 0.5f; val has = !look.locked; val glow = Color(MedalArt.tierColor(look.tier))
    Column(Modifier.clickable(remember { MutableInteractionSource() }, null, enabled = has, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.90f).drawWithCache {
            val w = size.width; val h = size.height; val bend = w * 0.46f
            val arch = Path().apply { moveTo(0f, h); lineTo(0f, bend); cubicTo(w * 0.01f, bend * 0.42f, w * 0.22f, 0f, w / 2, 0f); cubicTo(w * 0.78f, 0f, w * 0.99f, bend * 0.42f, w, bend); lineTo(w, h); close() }
            val wall = Brush.verticalGradient(if (dark) (if (has) listOf(Color(0xFF221B19), Color(0xFF3B2A1D)) else listOf(Color(0xFF191616), Color(0xFF1D1918))) else if (has) listOf(Color(0xFFDDD6C8), Color(0xFFF7F0DF)) else listOf(Color(0xFFE2DFD6), Color(0xFFEAE7DF)))
            val light = Brush.radialGradient(listOf((if (dark) com.brahmadeo.supertonic.tts.ui.art.lerp(Night.flame, glow, 0.45f) else Color.White).copy(alpha = if (dark) 0.42f else 0.9f), Color.Transparent), Offset(w / 2, h * 0.86f), w * 0.72f); val edge = if (dark) (if (has) Color(0xFF7A5A34) else Color(0xFF322B28)) else if (has) Color(0xFFC2A878) else Color(0xFFD3CFC4); val sh = Brush.verticalGradient(listOf(Color.Black.copy(alpha = if (dark) 0.5f else 0.16f), Color.Transparent), 0f, h * 0.45f)
            onDrawBehind { drawPath(arch, wall); clipPath(arch) { if (has) drawRect(light); drawRect(sh) }; drawPath(arch, edge, style = Stroke(1.2.dp.toPx())) }
        }, contentAlignment = Alignment.BottomCenter) { androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) { MedalView(look, maxWidth * 0.80f, null, Modifier.padding(bottom = maxWidth * 0.035f).graphicsLayer { alpha = if (!has && !dark) 0.38f else 1f }) } }
        if (stars > 0) Text("★".repeat(stars), style = MaterialTheme.typography.labelSmall, color = if (stars == Loot.STARS) (if (dark) Night.flame else Color(0xFF9A6A12)) else cs.onSurfaceVariant, modifier = Modifier.padding(top = 5.dp))
        Text(name, style = MaterialTheme.typography.labelMedium, color = if (has) cs.onSurface else cs.outline, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = if (stars > 0) 0.dp else 6.dp)) } }

/** The thing taken out of its niche: large, in the light of the candles; a finger turns it, and it spins on by itself. */
@Composable
internal fun Close(x: Shown, onClose: () -> Unit) {
    val cs = MaterialTheme.colorScheme; val live = rememberLive(); val t by rememberClock(live); val k = remember(x) { Animatable(if (live) 0f else 1f) }; val scope = rememberCoroutineScope(); val glow = Color(MedalArt.tierColor(x.look.tier)).lighter(); val dark = cs.surface.luminance() < 0.5f
    LaunchedEffect(x) { k.animateTo(1f, spring(dampingRatio = 0.58f, stiffness = 150f)) }
    fun away() { scope.launch { if (live) k.animateTo(0f, androidx.compose.animation.core.tween(190)); onClose() } }
    BackHandler { away() }
    Column(Modifier.fillMaxSize().graphicsLayer { alpha = (k.value * 1.6f).coerceIn(0f, 1f) }.background(cs.background).clickable(remember { MutableInteractionSource() }, null) { away() }.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Box { Stage(part = 0.47f) { w -> val side: Dp = w
                Glory(glow, { k.value * (if (dark) 1f else 0.5f) }, Modifier.align(Alignment.BottomCenter).around(side * 2.5f, side * -0.5f))
                Turning(Modifier.graphicsLayer { val s = 0.55f + 0.45f * k.value; scaleX = s; scaleY = s; translationY = (1f - k.value) * 60.dp.toPx(); rotationY = (1f - k.value) * -160f; cameraDistance = 12f * density }, back = false) { MedalView(x.look, side, null, Modifier) { if (live) ((t + 0.4f) % 5f) / 1.5f else -1f } } }
            Box(Modifier.statusBarsPadding().padding(horizontal = 10.dp, vertical = 4.dp)) { GlassTool(Icons.AutoMirrored.Filled.ArrowBack, "Назад") { away() } } }
        Column(Modifier.padding(horizontal = 28.dp).navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(x.en, style = MaterialTheme.typography.displaySmall, color = cs.onBackground, textAlign = TextAlign.Center)
            Text(x.ru, style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
            for (l in x.lines) Text(l, style = serif(19, 26, cs.onBackground), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 14.dp))
            Text(x.note, style = MaterialTheme.typography.titleMedium, color = cs.primary, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp, bottom = 30.dp))
        }
    }
}
