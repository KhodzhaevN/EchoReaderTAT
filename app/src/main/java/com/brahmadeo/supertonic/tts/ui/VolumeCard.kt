package com.brahmadeo.supertonic.tts.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.bi.Hints
import com.brahmadeo.supertonic.tts.read.ReadStore
import com.brahmadeo.supertonic.tts.utils.Pace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** EchoReaderTAT: how much it takes to meet each word of the next thousand about twelve times, by reading alone: P. Nation, 2014, table 1. */
internal object Volume {
    private val NEED = mapOf(2 to 171_000, 3 to 300_000, 4 to 535_000, 5 to 1_061_000, 6 to 1_450_000, 7 to 2_036_000, 8 to 2_428_000, 9 to 2_957_000)
    /** The thousand a reader who knows [known] words is on now: the second at least, the first is not learnt by books. */
    fun thousand(known: Int) = (known / 1000 + 1).coerceIn(2, 9)
    fun need(thousand: Int) = NEED.getValue(thousand)
    /** «1 240», «45 тыс.», «1,2 млн» */
    fun number(n: Int): String = when { n < 10_000 -> n.toString().reversed().chunked(3).joinToString("\u00A0").reversed(); n < 1_000_000 -> "${(n + 500) / 1000}\u00A0тыс."; else -> String.format(java.util.Locale.ROOT, "%.1f", n / 1e6).replace('.', ',').removeSuffix(",0") + "\u00A0млн" }
    fun ordinal(t: Int) = listOf("вторая", "третья", "четвёртая", "пятая", "шестая", "седьмая", "восьмая", "девятая")[t - 2]
}

/** The words read: today, in a week, a minute; and how far the next thousand of words is. */
@Composable
fun VolumeCard() {
    val c = LocalContext.current; val cs = MaterialTheme.colorScheme
    class Data(val s: Pace.Sum, val pace: Int, val thousand: Int, val done: Int, val learnt: Int)
    var d by remember { mutableStateOf<Data?>(null) }
    LaunchedEffect(Unit) { d = withContext(Dispatchers.IO) { val s = Pace.sum(c); val t = Volume.thousand(ReadStore.known(c)); val p = c.getSharedPreferences("ReadingTools", 0)
        // the way to a thousand is measured from the day it became the next one
        val from = p.getString("next_1000", null)?.split(':')?.takeIf { it.size == 2 && it[0] == "$t" }?.get(1)?.toIntOrNull() ?: (if (p.contains("next_1000")) s.all else 0).also { p.edit().putString("next_1000", "$t:$it").apply() }
        Data(s, Pace.perMinute(c), t, (s.all - from).coerceAtLeast(0), Hints.learnt(c)) } }
    val x = d ?: return
    Surface(Modifier.fillMaxWidth().padding(bottom = 20.dp), shape = RoundedCornerShape(20.dp), color = cs.surfaceContainer, contentColor = cs.onSurface) {
        Column(Modifier.padding(18.dp)) {
            Text("Сколько прочитано", style = MaterialTheme.typography.titleSmall)
            if (x.s.all == 0) { Text("Прочитайте несколько страниц, и здесь появятся слова и ваша скорость.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp)); return@Column }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for ((v, name) in listOfNotNull(Volume.number(x.s.today) to "слов сегодня", Volume.number(x.s.week) to "за неделю", if (x.pace > 0) "${x.pace}" to "слов в минуту" else null))
                    Column(Modifier.weight(1f)) { Text(v, style = MaterialTheme.typography.titleLarge); Text(name, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) } }
            Pace.like(x.s.all)?.let { Text("Всего ${Volume.number(x.s.all)} слов: это как прочитать $it.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp)) }
            val need = Volume.need(x.thousand); val left = (need - x.done).coerceAtLeast(0)
            Text("До новой тысячи слов", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp))
            LinearProgressIndicator(progress = { x.done / need.toFloat() }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).height(8.dp), trackColor = cs.onSurface.copy(alpha = 0.12f), drawStopIndicator = {})
            Text("Прочитано ${Volume.number(x.done)} из ${Volume.number(need).removeSuffix(".")}. За столько текста каждое слово из следующей тысячи встретится раз двенадцать." +
                (if (x.pace > 0 && left > 0) " С вашей скоростью это ${Pace.time((left / x.pace / 365).coerceAtLeast(1))} в день в течение года." else ""), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            if (x.learnt > 0) Text("Слов, которым больше не нужна подсказка: ${x.learnt}.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
        }
    }
}
