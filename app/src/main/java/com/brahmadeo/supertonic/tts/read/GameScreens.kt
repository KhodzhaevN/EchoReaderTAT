package com.brahmadeo.supertonic.tts.read

import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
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

/** The level: each next word is chosen by the answers before it. A minute and a half. */
@Composable
internal fun TestScreen(nav: Nav, onDone: () -> Unit) {
    val c = LocalContext.current; var run by remember { mutableStateOf<LevelWords.Run?>(null) }; var n by remember { mutableIntStateOf(1) }
    var result by remember { mutableStateOf<Belief?>(null) }; var next by remember { mutableStateOf<Story?>(null) }
    LaunchedEffect(Unit) { val w = ReadStore.words(c); run = LevelWords.Run(w, Random(System.nanoTime()), ReadStore.known(c)) }
    fun answer(o: String?) { val r = run ?: return; r.answer(o); if (r.over) { ReadStore.setTested(c, r.belief); result = r.belief } else n = r.count }
    LaunchedEffect(result) { if (result != null) next = ReadStore.forYou(c).firstOrNull { ReadStore.read(c, it.first.id) == 0 }?.first }
    Page("Проверка уровня", nav, com.brahmadeo.supertonic.tts.ui.art.DESK, if (result == null) "Полторы минуты, не больше ${LevelWords.MOST} слов" else "По вашим ответам", crop = 0.80f) { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        val b = result; val r = run; val cs = MaterialTheme.colorScheme
        if (b == null) { if (r != null) {
            val share by androidx.compose.animation.core.animateFloatAsState((n - 1) / LevelWords.MOST.toFloat(), androidx.compose.animation.core.tween(400), label = "test"); com.brahmadeo.supertonic.tts.ui.BurntLine(share, Modifier.fillMaxWidth().padding(top = 12.dp))
            // one word goes out to the left, the next comes from the right
            androidx.compose.animation.AnimatedContent(n, transitionSpec = { (androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(280, easing = com.brahmadeo.supertonic.tts.ui.theme.Motion.EaseOut)) { it / 3 } + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220))) togetherWith (androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(200)) { -it / 3 } + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(140))) }, label = "word") { at ->
                val a = remember(at) { r.ask }
                Column { Text(a.word, style = MaterialTheme.typography.displayLarge, color = cs.onBackground, modifier = Modifier.padding(top = 22.dp, bottom = 20.dp))
                    for (o in a.options) Option(o, null, "", Modifier.padding(bottom = 10.dp)) { if (at == n) answer(o) }
                    com.brahmadeo.supertonic.tts.ui.Plaque(null, "Не знаю", Modifier.fillMaxWidth().padding(top = 6.dp).height(54.dp)) { if (at == n) answer(null) } } }
            Text("Не угадывайте: следующее слово подбирается по вашим ответам.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 14.dp, bottom = 24.dp))
        } } else {
            Text("Около ${thousands(com.brahmadeo.supertonic.tts.ui.art.rolling(b.known))} слов", style = MaterialTheme.typography.displayMedium, color = cs.onBackground, modifier = Modifier.padding(top = 18.dp))
            Text("Ваш уровень: ${Stock.levelLine(b)}. Скорее всего, вы знаете от ${thousands(b.range.first)} до ${thousands(b.range.second)} слов. Дальше оценку уточнит само чтение: по тому, какие слова вы смотрите.", style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            next?.let { s -> Text("Вам подойдёт", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 28.dp, bottom = 14.dp))
                Row(Modifier.fillMaxWidth().clickable { onDone(); nav.go("story:${s.id}") }, verticalAlignment = Alignment.Top) {
                    StoryCover(s, Modifier.width(104.dp)); Column(Modifier.padding(start = 20.dp)) { Text(s.ru, style = MaterialTheme.typography.titleLarge); Text(s.about, style = serif(17, 23, cs.onSurfaceVariant), modifier = Modifier.padding(top = 6.dp)) } } }
            FireButton(onDone, Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 28.dp)) { Text("Готово", style = MaterialTheme.typography.titleMedium) }
        }
    } }
}
