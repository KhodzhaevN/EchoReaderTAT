package com.brahmadeo.supertonic.tts.read

/**
 * EchoReaderTAT: the phrasal verbs of a text («gave up», «picked it up») and its set expressions («after all», «made up his mind»):
 * words that mean together something else than they do apart. The list and its rules are in assets/read/phrasal.txt; no net and no
 * Android here. A rule tells «put on his hat» from «put on the table»: where the words of the text do not tell it, nothing is marked.
 */
class Phrasal(lines: Sequence<String>) {
    /** [name] — as a dictionary has it, [plain] — clear from its words («sit down»), [verb] — a phrasal verb, not an expression. */
    class Item internal constructor(val name: String, val senses: List<List<String>>, private val cues: List<Set<String>>, private val rule: List<String>, private val lists: Map<String, Set<String>>) {
        val words = name.split(' '); internal val rest = words.drop(1)
        private val marks = rule.filter { it[0] !in "+-<>" }.joinToString("")
        internal val t = 'T' in marks; internal val s = 'S' in marks; internal val i = 'I' in marks; internal val p = 'P' in marks
        val plain = '~' in marks; val verb = 'E' !in marks; internal val last = '^' in marks; internal val free = '!' in marks
        private fun of(c: Char) = rule.firstOrNull { it[0] == c }?.drop(1)?.split(',')?.flatMap { if (it.startsWith("@")) lists.getValue(it) else listOf(it) }?.toSet()
        internal val only = of('+'); internal val never = of('-'); internal val before = of('<'); internal val shout = rule.any { it == ">!" }
        /** As the dictionary would have it. */
        val entry: WordBook.Entry by lazy { WordBook.Entry(title, "", senses.map { WordBook.Sense(if (verb) 'v' else 'h', it) }) }
        /** The meaning told by the words around it, with no translator: an alarm that went off rang, a gun that went off fired. −1 — there is no telling. */
        internal fun cue(near: List<String>, thing: Boolean): Int { if (senses.size == 1) return 0; if (cues.all { it.isEmpty() }) return -1
            for (w in near) { val i = cues.indexOfFirst { w in it }; if (i >= 0) return i }; return if (thing) cues.indexOfFirst { "=" in it } else -1 }
        /** All that it can mean, in one line. */
        val line get() = senses.joinToString("; ") { it.joinToString(", ") }
        /** As a book of phrasal verbs writes it: «make up one's mind», «pull oneself together», «keep (someone) company». */
        val title get() = words.joinToString(" ") { when (it) { "$" -> "one's"; "@" -> "oneself"; "*" -> "…"; else -> it } }
    }
    /** One met in a text: [parts] — its words, one range if they stand together. */
    class Found(val item: Item, val parts: List<IntRange>, /** Which meaning, by the words around; −1 — not clear. */ val sense: Int = -1) { val range get() = parts.first().first..parts.last().last; val apart get() = parts.size > 1; operator fun contains(at: Int) = parts.any { at in it } }

    val items: List<Item>
    private val at = HashMap<String, ArrayList<Item>>()
    init {
        val lists = HashMap<String, Set<String>>(); val all = ArrayList<Item>()
        for (l in lines) { if (l.isEmpty() || l[0] == '#') continue; val f = l.split('|')
            if (l[0] == '@') lists[f[0]] = f[1].split(',').toSet() else { val m = f[2].split(';'); all += Item(f[0], m.map { it.substringBefore('{').split(", ") }, m.map { s -> if ('{' !in s) emptySet() else s.substringAfter('{').trimEnd('}').split(',').flatMap { if (it.startsWith("@")) lists.getValue(it) else listOf(it) }.toSet() }, f[1].split(' '), lists) } }
        items = all; val verbs = all.filter { it.verb }.map { it.words[0] }.toSet() + VERBS
        // (the longer first: «look forward to» before «look forward»)
        for (x in all.sortedByDescending { it.words.size }) for (w in if (x.words[0] in verbs) inflected(x.words[0]) else listOf(x.words[0])) at.getOrPut(w) { ArrayList(4) } += x
    }
    private val named = items.groupBy { it.name }
    fun named(name: String): Item? = named[name]?.first()
    val size get() = items.size

    /** What is in [text], in its order; one word belongs to one of them only. */
    fun find(text: String): List<Found> {
        // (one matcher for the whole text: see [each])
        val t = ArrayList<IntRange>(); Words.WORD.each(text) { m -> t += m.start() until m.end() }; if (t.size < 2) return emptyList()
        val x = Line(text, t); val out = ArrayList<Found>(); var i = 0
        while (i < t.size - 1) { val f = at[x.key(i)]?.firstNotNullOfOrNull { x.match(it, i) }; if (f == null) { i++; continue }
            out += Found(f.first, f.second.map { (a, z) -> t[a].first..t[z].last }, x.sense(f.first, f.second)); i = if (f.second.size == 1) f.second[0].second + 1 else i + 1 }
        // («picked it up and down»: what stands inside another is not counted)
        return if (out.size < 2) out else out.filterIndexed { k, f -> out.subList(0, k).none { g -> f.parts.any { r -> g.parts.any { r.first <= it.last && it.first <= r.last } } } }
    }
    /** What the word at [at] belongs to. */
    fun of(text: String, at: IntRange): Found? = find(text).firstOrNull { at.first in it }

    private class Line(val text: String, val t: List<IntRange>) {
        val low = t.map { text.substring(it).lowercase().replace('’', '\'') }
        private fun gap(i: Int) = text.substring(t[i].last + 1, if (i + 1 < t.size) t[i + 1].first else text.length)
        /** The next word follows with nothing but a space between. */
        private fun near(i: Int) = i + 1 < t.size && t[i + 1].first - t[i].last in 2..3 && gap(i).isBlank()
        private fun big(i: Int) = text[t[i].first].isUpperCase() && low[i] != "i" && !low[i].startsWith("i'") && !opens(i)
        private fun opens(i: Int): Boolean { var k = t[i].first - 1; while (k >= 0 && (text[k] == ' ' || text[k] in "\"“”‘'(—–-")) k--; return k < 0 || text[k] in ".!?…:\n" && !com.brahmadeo.supertonic.tts.bi.Hinting.titled(text, k) }
        /** Under what word the item is looked for: «it's over» is «be over». */
        fun key(i: Int) = low[i].let { w -> if ('\'' in w && (w.endsWith("'s") || w.endsWith("'re") || w.endsWith("'m")) && w.substringBefore('\'') in SUBJECTS) "be" else w }

        fun match(x: Item, i: Int): Pair<Item, List<Pair<Int, Int>>>? = (if (x.verb) verb(x, i) else whole(x, i))?.let { x to it }

        /** An expression word for word; its open places are filled by what may stand there. */
        private fun whole(x: Item, i: Int): List<Pair<Int, Int>>? {
            val parts = ArrayList<Pair<Int, Int>>(); var from = i; var k = i
            for (w in x.rest) { if (!near(k)) return null; val n = k + 1
                when (w) {
                    "$" -> if (low[n] !in OWNERS && !low[n].endsWith("'s")) return null else k = n
                    "@" -> if (low[n] !in SELVES) return null else k = n
                    "*" -> { val next = x.rest[x.rest.indexOf("*") + 1]; val e = (n..minOf(n + 2, t.size - 2)).firstOrNull { e -> near(e) && low[e + 1] == next && (n until e).all { near(it) } } ?: return null
                        if (low[n] !in OBJECTS && low[n] !in LEADS && !big(n)) return null; parts += from to k; from = e + 1; k = e }
                    // («made up their minds»)
                    else -> if (low[n] != w && !(n == i + x.rest.size && "$" in x.rest && low[n] == w + "s")) return null else k = n
                } }
            if (noun(i) && x.words[0] !in setOf("a", "the")) return null
            // («not a penny, let alone a pound», but «let him alone»)
            if (x.name == "let alone" && i > 0 && near(i - 1)) return null
            if (x.last && !ends(k) || x.never != null && near(k) && low[k + 1] in x.never) return null
            parts += from to k; return parts
        }

        private fun verb(x: Item, i: Int): List<Pair<Int, Int>>? {
            val n = x.rest.size; if (noun(i)) return null
            // («the light in the hall had gone out»: what goes out is named a few words before)
            if (x.before != null) { var b = i; while (b > 0 && b > i - 8 && near(b - 1) && low[b] !in x.before) b--; if (low[b] !in x.before) return null }
            // together
            if (i + n < t.size && (0 until n).all { near(i + it) && low[i + 1 + it] == x.rest[it] }) return if (fits(x, i, i + n)) listOf(i to i + n) else null
            if (!x.t && !x.s) return null
            // apart: «picked it up», «took his hat off»
            for (d in 1..4) { val p = i + d + 1; if (p + n - 1 >= t.size || !near(p - 2)) return null; if (d > 1 && (low[p - 2] in STOPS || low[p - 2] in SPOTS)) return null
                if (low[p] != x.rest[0] || !near(p - 1)) continue
                if (!(0 until n).all { low[p + it] == x.rest[it] && (it == 0 || near(p + it - 1)) }) return null
                val a = low[i + 1]; val thing = if (d == 1) a in OBJECTS || big(i + 1) else a in LEADS && low[p - 1].let { it !in STOPS && it !in SPOTS && it !in LEADS && it !in PAST && (it.length < 5 || !it.endsWith("ed")) }
                return if (thing && apart(x, p + n - 1)) listOf(i to i, p to p + n - 1) else null }
            return null
        }

        /** The particle stands by itself after the object: it does not lead another one («put it on the table»). */
        private fun apart(x: Item, k: Int): Boolean {
            if (!near(k)) return true; val p = low[k]; val w = low[k + 1]
            if (w == "and" && near(k + 1) && low[k + 2] in PAIRED) return false
            if (p == "out" || p == "away" || p == "back" || p == "together" || p == "apart" || p == "aside" || p == "forward") return !(p == "out" && w == "of" && x.t && !x.s)
            if (p in LEADING && (w.endsWith("ing") || w in TOWARDS || p == "on" && w in SET)) return false
            return !thing(k + 1, p) || time(k + 1)
        }

        /** The verb at [i], its particle ends at [k]: is it that verb, by what follows? */
        private fun fits(x: Item, i: Int, k: Int): Boolean {
            if (x.shout) return gap(k).startsWith("!")
            val more = near(k); val w = if (more) low[k + 1] else ""; val p = low[k]
            if (more && p == "out" && w == "of") return false
            if (more && w == "and" && near(k + 1) && low[k + 2] in PAIRED) return false
            if (p == "on" && w in SET) return false
            if (x.last) return ends(k) && (x.never == null || w !in x.never) && (x.name != "come to" || low.getOrNull(i - 1) in DOERS && low[i - 1] != "it")
            val thing = more && thing(k + 1, p); val time = thing && time(k + 1)
            if (x.only != null && !(thing && among(k + 1, x.only)) && !(x.i && !thing)) { if (x.t && !more && low.getOrNull(i - 1) in PASSIVE) return true; return false }
            if (x.never != null && thing && among(k + 1, x.never)) return false
            // («he lay down» is «lie», «he lay down the law» is «lay»)
            if (low[i] == "lay" && x.words[0] == "lay" && !thing) return false
            if (x.p && (thing && !time || more && (w.endsWith("ing") || w in ASKING) || !more)) return special(x, i, k)
            if (x.i && (!thing || time)) return !(more && w == p)
            if (x.t) return if (thing) (x.free || x.only != null || p !in LEADING) && !(x.words[0] in MOVES && p in ROADS && p != "over" && among(k + 1, PLACES)) else !(more && p in LEADING && w in TOWARDS)
            return false
        }
        /** «She looked after him as he went» is not the care she took of him. */
        private fun special(x: Item, i: Int, k: Int): Boolean = when (x.name) {
            "go over", "come across", "run across", "run into" -> near(k) || low.getOrNull(i - 1) in PASSIVE
            "take to" -> low[i] != "taken" && low[i] != "take"
            "look after" -> low[i] != "looked" || low.getOrNull(i - 1).let { it in PASSIVE || it == "well" || it == "had" || it == "have" }
            "see to" -> low.getOrNull(i - 1) !in ABLE
            "look upon" -> (k + 1..minOf(t.size - 1, k + 8)).any { low[it] == "as" }
            "turn into" -> !near(k) || !among(k + 1, WAYS)
            else -> true
        }

        /** «the break up», «a good look round»: a noun, not a verb. «too long for», «came back up»: nor these. */
        private fun noun(i: Int): Boolean {
            val b = low.getOrNull(i - 1).takeIf { i > 0 && near(i - 1) }; val w = low[i]; val bare = !w.endsWith("ed") && !w.endsWith("ing")
            if (w in LOOSE) return !(opens(i) && w != "back" && w != "long" && w != "own") && b !in DOERS
            if (b == null || !bare || w in PAST) return false
            if (b in LEADS && b !in setOf("all", "that", "this", "some", "her") || b == "her" && w in NOUNS || b == "of") return true
            return i > 1 && near(i - 2) && (low[i - 2] == "a" || low[i - 2] == "an") && b !in DOERS
        }

        /** The words of the same sentence nearest to the verb come first. */
        fun sense(x: Item, p: List<Pair<Int, Int>>): Int { if (!x.verb) return if (x.senses.size == 1) 0 else -1; val a = p.first().first; val z = p.last().second
            fun same(i: Int, j: Int) = text.substring(t[i].last + 1, t[j].first).none { it in ".!?;:\n" }
            val near = ArrayList<String>(); for (i in a + 1 until z) near += low[i]
            for (d in 1..7) { if (z + d < t.size && same(z, z + d)) near += low[z + d]; if (a - d >= 0 && same(a - d, a)) near += low[a - d] }
            return x.cue(near, p.size > 1 || near(z) && thing(z + 1, low[z]) && !time(z + 1)) }
        private fun ends(k: Int) = !near(k) || low[k + 1] in ENDINGS || low[k + 1].endsWith("ly")
        /** The words from [k] on are a thing: «the book», «him», «London». A word of no list is one after «in» and «on» («on deck»), not after «up» («woke up hungry»). */
        private fun thing(k: Int, p: String): Boolean { val w = low[k]; return w in LEADS || w in OBJECTS || w in NUMBERS || big(k) || w !in PLAIN && !w.endsWith("ly") && !w.endsWith("ing") && w !in ASKING && (p in LEADING || p in ROADS && p != "up" && p != "down" || text[t[k].first].isLowerCase() && p != "up" && p != "down" && p !in SIDES) }
        private fun time(k: Int): Boolean { if (low[k] !in TIMELY) return false; var e = k; while (e < minOf(k + 4, t.size)) { if (low[e] in TIMES) return true; if (e > k && low[e] !in WHEN || !near(e)) return false; e++ }; return false }
        /** The thing spoken of is one of [set]: its name is looked for up to the next small word. */
        private fun among(k: Int, set: Set<String>): Boolean { var e = k; while (e < t.size && e < k + 5) { if (low[e] in set && (low[e] !in PERSONS || e == k && !(low[e] == "her" && near(e) && low[e + 1] !in PLAIN))) return true; if (e > k && low[e] in STOPS || !near(e)) return false; e++ }; return false }
    }

    companion object {
        private fun set(s: String) = s.split(' ').toSet()
        private val SUBJECTS = set("it he she that there what who i you we they this here everything all")
        internal val OWNERS = set("my your his her its our their one's")
        internal val SELVES = set("myself yourself himself herself itself ourselves yourselves themselves oneself")
        private val OBJECTS = set("it him her them me you us this that himself herself itself myself yourself ourselves themselves one everything something nothing anything everyone somebody someone anybody everybody nobody things people both mine hers theirs") 
        private val LEADS = set("the a an his her my your their our its this that these those all some each every any no another one's such")
        private val NUMBERS = set("one two three four five six seven eight nine ten twelve twenty hundred thousand half several many most few more enough")
        /** Before these words the thing named is over. */
        private val STOPS = set("and or but of in on at to for with by from as that which who whom when while where if because than then is was were are be been had has have do did does will would can could should must may might not i he she we they into upon over under through after before until till like inside outside upside about against without between among behind beyond so nor yet whose what how why")
        private val PERSONS = set("me you him her us them it")
        /** «on board», «on foot»: the word goes with these, not with the verb. */
        private val SET = set("board foot top purpose fire horseback deck tiptoe shore credit trust duty leave earth sudden record sunday monday tuesday wednesday thursday friday saturday condition behalf account")
        private val ASKING = set("what who whom which how why where when whether whatever")
        private val TOWARDS = set("to top toward towards")
        private val PAIRED = set("down up on out off in over through away back forth by round")
        /** A thing may follow these and have nothing to do with the verb. */
        private val LEADING = set("in on through by into at for after to with upon across of from behind as")
        private val ROADS = set("up down off over along round around about through across by")
        private val SIDES = set("out away back together apart aside forward ahead"); private val SPOTS = SIDES + ROADS
        private val PASSIVE = set("be been being was were is are am get got gets getting well not never it's he's she's they're i'm")
        private val ABLE = set("can could can't couldn't able")
        private val TIMELY = set("the this that next last one every each some a an early late all")
        private val TIMES = set("day morning night evening afternoon week month year time moment minute hour hours minutes second seconds instant while season summer winter spring autumn fortnight century days weeks months years nights mornings evenings")
        private val WHEN = set("next last same following first second third whole very other few long early late previous single fine cold dark hot bright winter summer spring autumn sunday monday tuesday wednesday thursday friday saturday two three four five six ten")
        /** Words that are not the beginning of a thing. */
        private val PLAIN = STOPS + set("again now just still also too very quite rather almost always never ever soon early late today tomorrow yesterday tonight here there home once twice together alone first last next well better best sometimes often perhaps maybe indeed instead however though although unless since during within inside outside above below near across along around round away back down up off out forward apart aside ahead past toward towards straight right even only much more less least most enough please thank thanks yes sir madam dear o'clock afterwards afterward upstairs downstairs indoors outdoors i'm i'll i'd i've you're you'll he's he'll he'd she's she'll it's it'll we're we'll we've they're they'll that's there's what's don't didn't doesn't isn't wasn't won't wouldn't can't couldn't let let's being having am shall ought said says asked cried replied answered hungry tired cold happy angry afraid asleep awake dead sick safe ready free full empty open shut")
        private val ENDINGS = set("and or but when while with again now then so as for at to by early late until till before after from because if yet too once suddenly upon like than that though although unless since where there here presently together alone last soon first")
        /** Who does something, or is told to: after these a word is a verb. */
        private val DOERS = set("to i you he she we they who will would shall should can could may might must let let's don't didn't doesn't won't wouldn't can't couldn't i'll you'll he'll she'll we'll they'll i'd he'd she'd we'd they'd never please and not do did help him them me us it ought dare need")
        /** In their plain form these are verbs the least. */
        private val LOOSE = set("close clear clean open dry cool warm calm slow light back long own hand head part mark pile line dawn store heat lower even")
        private val NOUNS = set("look hand head face back turn break walk run step cry call show watch light mind heart eyes work hold fall stand")
        private val PAST = set("gave got took made held kept brought drew caught found went came ran set put cut let shut broke threw wore spoke stood sat fell wrote rose sprang struck stuck hung blew grew woke left sent told thought was were had did")
        private val WAYS = set("street road lane path avenue alley passage drive driveway gate gateway yard courtyard court park square field fields garden room house door doorway shop corridor hall side wood woods forest track station entrance building hotel church bed")
        private val PLACES = set("street road lane path hill stairs staircase stair steps passage corridor river stream valley avenue alley drive aisle slope mountain ladder track hall garden field fields beach shore coast room rooms house door doorway window windows gate gateway wall walls fence hedge ditch bridge water sea ocean lake pond wood woods forest jungle desert town city village country station platform yard court courtyard square park lawn grass ground floor roof edge cliff bank banks hillside stile rocks rock sands sand moor marsh plain prairie meadow channel border frontier counter table desk bar threshold tunnel hole gap opening crack keyhole crowd trees tree bushes leaves branches air sky clouds snow mud rain darkness fog mist smoke dark streets roads hills mountains landing companionway gangway deck ship world earth island terrace veranda porch kitchen gallery church shop office building space place side way wire cable brow crest shoulder")
        /** One can also do these along a road: «turned down the lane». */
        private val MOVES = set("turn run lead follow roll drive carry send")
        private val VERBS = set("make draw pull take burst come see shake shrug change pay play lend find mind have do lose catch hold keep get put turn set go fall give run stand break think throw be bear")

        private val ODD = HashMap<String, List<String>>().apply { for (l in "be am is are was were been being|have has had having|do does did done doing|go goes went gone going|get gets got gotten getting|give gives gave given giving|take takes took taken taking|make makes made making|put puts putting|set sets setting|cut cuts cutting|let lets letting|shut shuts shutting|burst bursts bursting|run runs ran running|come comes came coming|see sees saw seen seeing|hold holds held holding|keep keeps kept keeping|bring brings brought bringing|draw draws drew drawn drawing|grow grows grew grown growing|wake wakes woke woken waked waking|break breaks broke broken breaking|catch catches caught catching|light lights lit lighted lighting|throw throws threw thrown throwing|wind winds wound winding|hang hangs hung hanged hanging|build builds built building|blow blows blew blown blowing|lead leads led leading|spring springs sprang sprung springing|tear tears tore torn tearing|eat eats ate eaten eating|ring rings rang rung ringing|bind binds bound binding|dig digs dug digging|buy buys bought buying|beat beats beat beaten beating|write writes wrote written writing|pay pays paid paying|speak speaks spoke spoken speaking|strike strikes struck stricken striking|stand stands stood standing|sit sits sat sitting|lie lies lay lain lying|lay lays laid laying|fall falls fell fallen falling|rise rises rose risen rising|drive drives drove driven driving|feed feeds fed feeding|steal steals stole stolen stealing|stick sticks stuck sticking|shake shakes shook shaken shaking|leave leaves left leaving|send sends sent sending|fight fights fought fighting|cast casts casting|bite bites bit bitten biting|find finds found finding|wear wears wore worn wearing|sell sells sold selling|think thinks thought thinking|sing sings sang sung singing|seek seeks sought seeking|sweep sweeps swept sweeping|win wins won winning|tell tells told telling|read reads reading|hit hits hitting|sink sinks sank sunk sinking|sleep sleeps slept sleeping|live lives lived living|fly flies flew flown flying|deal deals dealt dealing|fit fits fitted fitting|show shows showed shown showing|die dies died dying|tie ties tied tying|lean leans leaned leant leaning|bend bends bent bending|kneel kneels knelt kneeling|lose loses lost losing|lend lends lent lending|burn burns burned burnt burning|drink drinks drank drunk drinking|ride rides rode ridden riding|bear bears bore borne born bearing|wipe wipes wiped wiping|split splits splitting|spread spreads spreading|dwell dwells dwelt dwelling|figure figures figured figuring|hurry hurries hurried hurrying|tidy tidies tidied tidying|slip slips slipped slipping|drop drops dropped dropping|drag drags dragged dragging|wrap wraps wrapped wrapping|hunt hunts hunted hunting".split('|')) { val f = l.split(' '); put(f[0], f) } }
        internal fun inflected(v: String): List<String> = ODD[v] ?: run { val vowel = "aeiou"; val n = v.length
            val twice = n in 3..4 && v[n - 1] !in "aeiouwxy" && v[n - 2] in vowel && v[n - 3] !in vowel; val s = if (v.endsWith("s") || v.endsWith("sh") || v.endsWith("ch") || v.endsWith("x")) v + "es" else if (v.endsWith("y") && v[n - 2] !in vowel) v.dropLast(1) + "ies" else v + "s"
            val b = if (v.endsWith("e")) v.dropLast(1) else if (twice) v + v[n - 1] else v; listOf(v, s, if (v.endsWith("y") && v[n - 2] !in vowel) v.dropLast(1) + "ied" else b + "ed", b + "ing") }
    }
}
