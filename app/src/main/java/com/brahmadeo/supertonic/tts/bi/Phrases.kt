package com.brahmadeo.supertonic.tts.bi

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextLayoutResult
import com.brahmadeo.supertonic.tts.read.Phrasal
import java.time.LocalDate
import kotlin.random.Random

/**
 * EchoReaderTAT: the phrasal verbs and set expressions of a page have a dotted line under them: «gave up» is one thing, not two.
 * Here is which of them are shown, how many times each was met while reading, and the exercise with the main ones.
 */
object Phrases {
    /** None; those whose meaning is not in their words («give up»); all («sit down» too). */
    const val OFF = 0; const val MAIN = 1; const val ALL = 2
    private fun p(c: Context) = c.getSharedPreferences("Bilingual", Context.MODE_PRIVATE)
    val mode = mutableIntStateOf(MAIN); private var loaded = false
    fun load(c: Context) { if (loaded) return; loaded = true; mode.intValue = p(c).getInt("phrases", MAIN).coerceIn(OFF, ALL) }
    fun again(c: Context) { synchronized(this) { seen.clear(); read = false }; loaded = false; load(c) }
    fun setMode(c: Context, v: Int) { mode.intValue = v; p(c).edit().putInt("phrases", v).apply() }
    fun shown(c: Context, f: Phrasal.Found) = (mode.intValue == ALL || mode.intValue == MAIN && !f.item.plain) && !Bi.isSure(c, f.item.name)

    // ---- what is remembered of each ----
    /** [met] — times read past, the last at the minute [at]; [box] — right answers in a row, asked again on the day [due]. */
    class Seen(@JvmField val met: Int, @JvmField val at: Int, @JvmField val box: Int, @JvmField val due: Int)
    private val seen = HashMap<String, Seen>(); private var read = false; private var dirty = false
    /** Right so many times in a row: it is known. The days to the next question, by the box. */
    const val KNOWN = 3; internal val STEPS = intArrayOf(0, 1, 3, 7, 16, 35)
    internal fun parse(s: String): Map<String, Seen> = s.split('\n').mapNotNull { l -> val f = l.split('\t'); val n = f.drop(1).map { it.toIntOrNull() ?: return@mapNotNull null }; if (n.size == 4) f[0] to Seen(n[0], n[1], n[2], n[3]) else null }.toMap()
    internal fun lines(m: Map<String, Seen>) = m.entries.sortedBy { it.key }.joinToString("\n") { (w, x) -> "$w\t${x.met}\t${x.at}\t${x.box}\t${x.due}" }
    /** Of two phones: the answers of the later one, and it was met as many times as on either. */
    fun merged(a: String, b: String): String { val m = HashMap(parse(a)); for ((w, x) in parse(b)) { val h = m[w]; val y = if (h == null || x.due > h.due) x else h; m[w] = if (h == null) x else Seen(maxOf(x.met, h.met), maxOf(x.at, h.at), y.box, y.due) }; return lines(m) }
    @Synchronized private fun all(c: Context): HashMap<String, Seen> { if (!read) { read = true; seen.putAll(parse(p(c).getString("pv", "").orEmpty())) }; return seen }
    @Synchronized fun of(c: Context): Map<String, Seen> = HashMap(all(c))
    /** Read past: counted once in ten minutes, one page is one meeting. */
    @Synchronized fun meet(c: Context, names: Collection<String>, now: Int = (System.currentTimeMillis() / 60_000).toInt()) { val m = all(c); for (n in names) { val x = m[n]; if (x != null && now - x.at < 10) continue; m[n] = Seen((x?.met ?: 0) + 1, now, x?.box ?: 0, x?.due ?: 0); dirty = true } }
    @Synchronized fun save(c: Context) { if (!dirty) return; dirty = false; p(c).edit().putString("pv", lines(seen)).apply() }
    @Synchronized fun answered(c: Context, name: String, right: Boolean, day: Int = LocalDate.now().toEpochDay().toInt()) { val m = all(c); val x = m[name]; val box = if (right) minOf((x?.box ?: 0) + 1, STEPS.size - 1) else 0
        m[name] = Seen(x?.met ?: 0, x?.at ?: 0, box, day + STEPS[box]); dirty = true; save(c) }

    // ---- the exercise ----
    /** A sentence with the particle taken out: «He gave ___ smoking». [part] — the particle, [wrong] — those that do not fit here. */
    class Task(val name: String, val before: String, val part: String, val after: String, val ru: String, val wrong: List<String>) { val whole get() = before + part + after
        /** The particle is one of its words: by it the list is sorted. */
        val kind get() = when (part) { "into" -> "in"; "round", "around" -> "round"; else -> part } }
    internal fun tasks(lines: Sequence<String>): List<Task> = lines.filter { it.isNotEmpty() && it[0] != '#' }.map { l -> val f = l.split('|'); val a = f[1].indexOf('{'); val z = f[1].indexOf('}'); Task(f[0], f[1].substring(0, a), f[1].substring(a + 1, z), f[1].substring(z + 1), f[2], f[3].split(',')) }.toList()
    @Volatile private var course: List<Task>? = null
    fun course(c: Context): List<Task> = course ?: c.assets.open("read/phrasal_course.txt").bufferedReader().useLines { tasks(it) }.also { course = it }

    /** The next [n]: those whose day has come, then the new ones, first of all the ones met in the books read. */
    internal fun next(all: List<Task>, seen: Map<String, Seen>, day: Int, n: Int, rnd: Random): List<Task> {
        val due = all.filter { t -> seen[t.name]?.let { it.box > 0 && it.due <= day || it.box == 0 && it.due > 0 } == true }.sortedBy { seen.getValue(it.name).due }
        val fresh = all.filter { t -> seen[t.name].let { it == null || it.box == 0 && it.due == 0 } }.withIndex().sortedBy { (i, t) -> i - minOf(seen[t.name]?.met ?: 0, 5) * 1000 }.map { it.value }
        // (half of them are new at least: whoever comes every day must get further)
        val old = due.take(maxOf(n / 2, n - fresh.size)); val part = old + fresh.take(n - old.size)
        // nothing new is left and nothing is due: the ones that come next
        val more = if (part.size >= n) emptyList() else (all - part.toSet()).sortedBy { seen[it.name]?.due ?: 0 }.take(n - part.size)
        return (part + more).shuffled(rnd)
    }

    /** What a particle adds to a verb, most of the time. */
    val SENSE = mapOf(
        "up" to "Вверх (stand up), до конца (eat up, use up), появиться (turn up, show up), стать больше или лучше (speed up, cheer up).",
        "out" to "Наружу (go out), до конца или насовсем (work out, wear out), стать видным (find out, point out), погаснуть (go out, put out).",
        "off" to "Прочь, отделить (take off, cut off), отправиться (set off), прекратить или отложить (turn off, put off, call off).",
        "on" to "Продолжать (go on, carry on), надеть (put on, try on), включить (turn on), опираться на кого-то (count on).",
        "down" to "Вниз (sit down), меньше и тише (slow down, calm down), сломать (break down, knock down), записать (write down).",
        "in" to "Внутрь (break in, fill in), присоединиться (join in, drop in), уступить (give in). С into часто становится чем-то (turn into).",
        "away" to "Прочь (throw away, put away), постепенно исчезнуть (fade away, pass away).",
        "back" to "Назад, вернуть (pay back, call back), удержать (hold back).",
        "over" to "Через, на другую сторону (turn over, hand over), обдумать (think over), закончиться (be over).",
        "through" to "Сквозь (see through), от начала до конца (get through, go through).",
        "for" to "К цели: искать (look for), значить (stand for), заботиться (care for).",
        "with" to "С кем-то или чем-то: иметь дело (deal with).",
        "after" to "Следом: присматривать (look after), быть похожим (take after).",
        "about" to "Вокруг да около, взяться (set about), вызвать (bring about).",
        "along" to "Вместе, рядом (get along, come along).", "together" to "Вместе (get together), собрать (put together).", "apart" to "Врозь (fall apart).",
        "across" to "Поперёк пути, случайно (come across).", "round" to "Вокруг, заглянуть в гости (come round).", "by" to "Мимо (go by).", "ahead" to "Вперёд (go ahead).", "behind" to "Позади (leave behind).", "forward" to "Вперёд (look forward to).", "without" to "Без (do without).")
}

/** A piece of the dotted line; [soft] — the words between a verb and its particle: «picked [it] up». */
internal class Dots(val y: Float, val from: Float, val to: Float, val soft: Boolean)

/** Where the lines go under the phrases of a paragraph laid out as [l]; a phrase broken by the end of a line has a piece on each. (A page is cut at the bottom of its last line: the dots stay within it.) */
internal fun dots(l: TextLayoutResult, found: List<Phrasal.Found>, px: Float): List<Dots> {
    val n = l.layoutInput.text.length; val out = ArrayList<Dots>()
    fun under(r: IntRange, soft: Boolean) { if (r.isEmpty() || r.last >= n) return
        for (line in l.getLineForOffset(r.first)..l.getLineForOffset(r.last)) { val a = maxOf(r.first, l.getLineStart(line)); val z = minOf(r.last, l.getLineEnd(line, true) - 1); if (z < a) continue
            val from = l.getBoundingBox(a).left; val to = l.getBoundingBox(z).right; if (to > from) out += Dots(minOf(l.getLineBaseline(line) + px * 0.24f, l.getLineBottom(line) - px * 0.05f), from, to, soft) } }
    for (f in found) { f.parts.forEach { under(it, false) }; for (i in 1 until f.parts.size) under(f.parts[i - 1].last + 1..f.parts[i].first - 1, true) }
    return out
}
internal fun Modifier.underPhrases(d: List<Dots>, color: Color): Modifier = if (d.isEmpty()) this else drawBehind { val w = 1.6f * density; val effect = PathEffect.dashPathEffect(floatArrayOf(0.01f, 3.6f * density))
    for (x in d) drawLine(color.copy(alpha = if (x.soft) 0.35f else 0.9f), Offset(x.from + w / 2, x.y), Offset(x.to - w / 2, x.y), w, StrokeCap.Round, effect) }
