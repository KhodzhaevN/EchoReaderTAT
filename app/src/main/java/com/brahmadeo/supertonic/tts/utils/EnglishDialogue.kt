package com.brahmadeo.supertonic.tts.utils

import com.brahmadeo.supertonic.tts.utils.DialogueAnalyzer2.Character
import com.brahmadeo.supertonic.tts.utils.DialogueAnalyzer2.Manner
import com.brahmadeo.supertonic.tts.utils.DialogueAnalyzer2.Prior
import com.brahmadeo.supertonic.tts.utils.DialogueAnalyzer2.Result
import com.brahmadeo.supertonic.tts.utils.DialogueAnalyzer2.Role
import com.brahmadeo.supertonic.tts.utils.DialogueAnalyzer2.Span

/**
 * EchoReaderTAT: reading by roles for English books. DialogueAnalyzer2's rules are Russian (dashes,
 * «сказал Павел», Cyrillic names); an English text goes here instead and comes back in the same shape
 * (spans over the whole text, characters), so the voices, the Characters window and the corrections work
 * as for a Russian book.
 *
 * The lines are the quoted ones (“…”, "…", ‘…’; a quote left open runs to the paragraph's end, the next
 * paragraph opening a quote goes on with the same speaker). Who says a line, in this order:
 *  1. the author words: «said Tom», «Tom said», «Mrs Brown asked», «the old man whispered», «he said», «I said»;
 *  2. the subject of the sentence beside the line («Tom looked up. “Hello.”»);
 *  3. a quote going on from the paragraph before;
 *  4. turn-taking: two people talking, an unmarked line is the other one's.
 * «he»/«she» are the last man/woman who spoke. A name's sex: the user's / the book's, a title (Mr, Mrs…),
 * the pronouns after the name in the book, a list of common first names.
 * The role model (Russian) gets no lines from here: what the rules found is what is read.
 */
object EnglishDialogue {

    /** Latin letters well over Cyrillic ones: an English text. */
    fun isEnglish(text: String): Boolean {
        var lat = 0; var cyr = 0
        val n = minOf(text.length, 40_000)
        for (i in 0 until n) {
            val c = text[i]
            if (c in 'a'..'z' || c in 'A'..'Z') lat++
            else if (c in '\u0400'..'\u04FF') cyr++
        }
        return lat >= 200 && lat > cyr * 4
    }

    // ------------------------------------------------------------------ words

    private const val VERBS = "said|says|asked|asks|replied|replies|answered|answers|cried|shouted|whispered|muttered|" +
        "murmured|called|yelled|screamed|exclaimed|added|continued|began|laughed|sighed|snapped|growled|groaned|" +
        "breathed|demanded|insisted|explained|agreed|protested|admitted|suggested|repeated|roared|gasped|sobbed|" +
        "stammered|inquired|enquired|whimpered|hissed|grumbled|remarked|declared|announced|retorted|interrupted|" +
        "thought|wondered|told|warned|promised|ordered|begged|pleaded|giggled|chuckled|mumbled|spoke|says"

    private const val TITLES = "Mr|Mrs|Ms|Miss|Dr|Sir|Lady|Lord|Aunt|Uncle|Captain|Professor|King|Queen|Prince|Princess|" +
        "Father|Mother|Grandpa|Grandma|Mister|Madam|Madame|Inspector|Detective|Officer|Doctor|Sister|Brother|Count|Countess"

    private const val NAME = """(?:(?:$TITLES)\.?\s+)?[A-Z][a-z]+(?:[-'][A-Z]?[a-z]+)?(?:\s+[A-Z][a-z]+)?"""

    private const val ADJ = "old|young|little|tall|short|small|fat|thin|big|other|first|second|kind|angry|poor|strange|pretty"
    private const val NOUNS = "man|woman|boy|girl|lady|gentleman|king|queen|prince|princess|father|mother|dad|mum|mom|" +
        "brother|sister|husband|wife|son|daughter|uncle|aunt|grandfather|grandmother|teacher|doctor|driver|officer|" +
        "policeman|policewoman|soldier|stranger|child|guard|waiter|waitress|farmer|captain|boss|friend|witch|wizard|" +
        "giant|beast|monster|servant|maid|nurse|priest|merchant|shopkeeper|clerk|detective|inspector|sailor|fisherman"
    private const val ROLE = """(?:[Tt]he|[Aa]n?|[Hh]is|[Hh]er|[Mm]y|[Oo]ur|[Tt]heir|[Yy]our)\s+(?:(?:$ADJ)\s+)?(?:$NOUNS)"""

    private const val SUBJ = """$NAME|$ROLE|[Hh]e|[Ss]he|I"""

    /** «said Tom», «asked the old man», «said he» */
    private val VERB_SUBJ = Regex("""(?<![A-Za-z])($VERBS)\s+($SUBJ)(?![A-Za-z])""")
    /** «Tom said», «the girl whispered», «she quietly asked» */
    private val SUBJ_VERB = Regex("""(?<![A-Za-z])($SUBJ)\s+(?:[a-z]+ly\s+)?($VERBS)(?![A-Za-z])""")
    /** a sentence starting with its subject: «Tom looked up», «She smiled» */
    private val SUBJ_START = Regex("""^\s*($SUBJ)\s+(?:[a-z]+ly\s+)?[a-z]{2,}""")
    private val ROLE_RX = Regex("""(?i)^(?:the|a|an|his|her|my|our|their|your)\s+(?:($ADJ)\s+)?($NOUNS)$""")

    /** Capitalised words that are not names (sentence starts, pronouns…). */
    private val NOT_NAMES = setOf(
        "The", "A", "An", "And", "But", "Or", "So", "Then", "Now", "When", "While", "After", "Before", "As", "If",
        "It", "Its", "They", "We", "You", "This", "That", "These", "Those", "There", "Here", "His", "Her", "Their",
        "Our", "My", "Your", "Suddenly", "Finally", "Again", "Still", "Yes", "No", "Oh", "Well", "Just", "Only",
        "Everyone", "Everybody", "Someone", "Somebody", "Nobody", "Noone", "Anyone", "All", "Both", "Some", "One",
        "Who", "What", "Why", "How", "Where", "Which", "At", "In", "On", "Of", "To", "For", "With", "From", "By",
        "Later", "Soon", "Even", "Also", "Perhaps", "Maybe", "Of", "Not", "Never", "Always", "Sometimes", "Once",
        "Mr", "Mrs", "Ms", "Miss", "Dr", "Sir", "Lady", "Lord", "God", "Mum", "Mom", "Dad", "Please", "Thank",
        "Hello", "Goodbye", "Good", "Dear", "Today", "Tomorrow", "Yesterday", "Monday", "Tuesday", "Wednesday",
        "Thursday", "Friday", "Saturday", "Sunday", "English", "Chapter", "Him", "Them", "Us", "Me"
    )

    private val MALE_TITLES = setOf("mr", "sir", "lord", "uncle", "king", "prince", "father", "grandpa", "mister", "brother", "count")
    private val FEMALE_TITLES = setOf("mrs", "ms", "miss", "lady", "aunt", "queen", "princess", "mother", "grandma", "madam", "madame", "sister", "countess")
    private val MALE_NOUNS = setOf("man", "boy", "gentleman", "king", "prince", "father", "dad", "brother", "husband", "son",
        "uncle", "grandfather", "policeman", "waiter", "wizard", "fisherman", "priest")
    private val FEMALE_NOUNS = setOf("woman", "girl", "lady", "queen", "princess", "mother", "mum", "mom", "sister", "wife",
        "daughter", "aunt", "grandmother", "policewoman", "waitress", "witch", "maid", "nurse")

    private val MALE_NAMES = setOf(
        "james", "john", "robert", "michael", "william", "david", "richard", "joseph", "thomas", "charles", "chris",
        "christopher", "daniel", "matthew", "anthony", "mark", "paul", "steven", "steve", "andrew", "kenneth", "joshua",
        "kevin", "brian", "george", "edward", "ronald", "timothy", "jason", "jeffrey", "ryan", "jacob", "gary", "nicholas",
        "eric", "jonathan", "stephen", "larry", "justin", "scott", "brandon", "benjamin", "ben", "samuel", "sam", "frank",
        "gregory", "raymond", "alexander", "patrick", "jack", "dennis", "jerry", "tyler", "aaron", "henry", "peter",
        "adam", "harry", "fred", "freddie", "tom", "tim", "jim", "jimmy", "bob", "bill", "billy", "joe", "mike", "nick",
        "tony", "max", "leo", "oliver", "charlie", "alfie", "arthur", "albert", "alfred", "ernest", "walter", "harold",
        "simon", "philip", "phil", "martin", "luke", "oscar", "ted", "teddy", "danny", "dan", "ron", "ronnie", "neville",
        "draco", "hagrid", "dudley", "vernon", "sherlock", "watson", "holmes", "dracula", "jonathan", "carl", "karl",
        "hans", "ivan", "victor", "hugo", "louis", "lewis", "ian", "colin", "neil", "keith", "roger", "graham", "tommy"
    )
    private val FEMALE_NAMES = setOf(
        "mary", "patricia", "jennifer", "linda", "elizabeth", "barbara", "susan", "jessica", "sarah", "sara", "karen",
        "nancy", "lisa", "betty", "margaret", "sandra", "ashley", "kimberly", "emily", "donna", "michelle", "dorothy",
        "carol", "amanda", "melissa", "deborah", "stephanie", "rebecca", "sharon", "laura", "cynthia", "kathleen", "amy",
        "shirley", "angela", "helen", "anna", "anne", "ann", "brenda", "pamela", "nicole", "emma", "samantha",
        "katherine", "kate", "katie", "christine", "debra", "rachel", "catherine", "carolyn", "janet", "ruth", "maria",
        "heather", "diane", "virginia", "julie", "joyce", "victoria", "olivia", "kelly", "christina", "lauren", "joan",
        "evelyn", "judith", "megan", "cheryl", "andrea", "hannah", "martha", "jacqueline", "frances", "gloria", "ann",
        "teresa", "kathryn", "sophie", "sophia", "lucy", "lily", "lilly", "alice", "grace", "jane", "jenny", "jill",
        "molly", "polly", "sally", "susie", "ella", "ellie", "chloe", "zoe", "mia", "amelia", "isabella", "isabel",
        "hermione", "ginny", "petunia", "minerva", "mina", "lucy", "belle", "beauty", "cinderella", "wendy", "dora",
        "clara", "rose", "rosie", "daisy", "beth", "meg", "jo", "amy", "nora", "eva", "eve", "irene", "natasha", "olga"
    )

    private val WHISPER_V = setOf("whispered", "murmured", "muttered", "breathed", "mumbled", "hissed")
    private val SHOUT_V = setOf("shouted", "yelled", "screamed", "roared", "cried", "exclaimed")

    // ------------------------------------------------------------------ the analysis

    private class Line(val a: Int, val b: Int)           // a quote [a, b), marks included
    private class Par(val ps: Int, val pe: Int, val lines: List<Line>, val open: Boolean)

    private class Who(val name: String?, val role: Role, val manner: Manner)

    fun analyze(text: String, prior: Prior? = null): Result {
        val pars = paragraphs(text)
        val genders = HashMap<String, Role>()
        prior?.genders?.forEach { (n, r) -> if (r == Role.MALE || r == Role.FEMALE) genders[n] = r }
        val aliases = prior?.aliases ?: emptyMap()
        val overrides = prior?.overrides ?: emptyMap()

        fun canon(n: String): String {
            var x = n; var k = 0
            while (k++ < 5) { x = aliases[x] ?: break }
            return x
        }
        val genderCache = HashMap<String, Role?>()
        fun genderOf(name: String): Role? {
            if (name == DialogueAnalyzer2.HERO) return genders[name]
            genders[name]?.let { return it }
            return genderCache.getOrPut(name) { guessGender(text, name) }
        }

        val spans = ArrayList<Span>()
        var pos = 0
        fun narr(to: Int) { if (to > pos) { spans.add(Span(pos, to, Role.NARRATOR)); pos = to } }

        val lineCount = LinkedHashMap<String, Int>()
        var lastMale: String? = null
        var lastFemale: String? = null
        var last: String? = null            // the last speaker of this talk
        var before: String? = null          // the one before him (a different person)
        var quiet = 0                       // narration since the last line (characters)
        var prevOpen = false
        var prevWho: Who? = null

        for (p in pars) {
            val ptext = text.substring(p.ps, p.pe)
            if (p.lines.isEmpty()) {
                quiet += ptext.trim().length
                if (ptext.contains("***") || ptext.contains("* * *") || quiet > 400) { last = null; before = null }
                prevOpen = false
                continue
            }
            // the author words of the paragraph: what is outside the quotes, the piece nearest the first quote first
            val pieces = ArrayList<Pair<Int, Int>>()
            var c = p.ps
            for (l in p.lines) { if (l.a > c) pieces.add(c to l.a); c = l.b }
            if (p.pe > c) pieces.add(c to p.pe)
            val first = p.lines[0]
            val ordered = pieces.sortedBy { (a, b) -> if (a >= first.b) a - first.b else first.a - b + 1 }

            var who: Who? = null
            // 1. «said Tom», «Tom said», «he said»
            for ((a, b) in ordered) {
                val t = text.substring(a, b)
                val m = VERB_SUBJ.find(t)?.let { it.groupValues[2] to it.groupValues[1] }
                    ?: SUBJ_VERB.find(t)?.let { it.groupValues[1] to it.groupValues[2] }
                    ?: continue
                val w = resolve(m.first, ::genderOf, lastMale, lastFemale, ::canon) ?: continue
                who = Who(w.first, w.second, manner(m.second))
                break
            }
            // 2. the subject of the sentence beside the line: «Tom looked up. “Hello.”»
            if (who == null) {
                val near = ArrayList<String>()
                pieces.firstOrNull { it.second <= first.a }?.let { (a, b) ->
                    val t = text.substring(a, b)
                    near.add(t.substring(lastSentenceStart(t)))
                }
                pieces.firstOrNull { it.first >= first.b }?.let { (a, b) ->
                    val t = text.substring(a, b).trimStart()
                    if (t.isNotEmpty() && t[0].isUpperCase()) near.add(t)
                }
                for (t in near) {
                    val m = SUBJ_START.find(t) ?: continue
                    val w = resolve(m.groupValues[1], ::genderOf, lastMale, lastFemale, ::canon) ?: continue
                    who = Who(w.first, w.second, Manner.NORMAL)
                    break
                }
            }
            // 3. a quote going on from the paragraph before (it was left open, this one opens anew)
            if (who == null && prevOpen && first.a - p.ps <= 2 && prevWho != null) who = prevWho
            // 4. turn-taking: the other one of the two talking
            if (who == null && quiet <= 400 && last != null && before != null && before != last) {
                val n = before ?: ""
                who = Who(n, roleOf(n, genderOf(n)), Manner.NORMAL)
            }
            val found = who ?: Who(null, Role.SPEECH, Manner.NORMAL)

            for (l in p.lines) {
                narr(l.a)
                // the user's correction of this line wins
                val ov = overrides[DialogueAnalyzer2.speechKey(text.substring(l.a, l.b))]
                val span = when {
                    ov == DialogueAnalyzer2.FORCE_NARRATOR -> Span(l.a, l.b, Role.NARRATOR)
                    ov == DialogueAnalyzer2.FORCE_UNKNOWN -> Span(l.a, l.b, Role.SPEECH, null, found.manner)
                    ov != null -> { val n = canon(ov); Span(l.a, l.b, roleOf(n, genderOf(n)), n, found.manner) }
                    else -> Span(l.a, l.b, found.role, found.name, found.manner)
                }
                spans.add(span)
                pos = l.b
            }
            narr(p.pe)

            // who has spoken: for «he»/«she» and the turns
            val sp = spans.lastOrNull { it.start >= p.ps && it.role != Role.NARRATOR }?.speaker
            if (sp != null) {
                lineCount[sp] = (lineCount[sp] ?: 0) + 1
                when (genderOf(sp)) { Role.MALE -> lastMale = sp; Role.FEMALE -> lastFemale = sp; else -> {} }
                if (sp != last) { before = last; last = sp }
            } else if (who == null) {
                // a line nobody is known for: the turns are lost
                before = null; last = null
            }
            quiet = 0
            prevOpen = p.open
            prevWho = found
        }
        narr(text.length)

        // «Harry Potter» and «Harry»: one person
        val merged = HashMap<String, String>()
        for (n in lineCount.keys) {
            val parts = n.split(' ')
            if (parts.size == 2 && parts[0] !in TITLE_SET && parts[0] in lineCount && parts[0] != n) merged[n] = parts[0]
        }
        val outSpans = if (merged.isEmpty()) spans else spans.map { s -> s.speaker?.let { merged[it] }?.let { s.copy(speaker = it) } ?: s }
        val counts = LinkedHashMap<String, Int>()
        for ((n, k) in lineCount) { val t = merged[n] ?: n; counts[t] = (counts[t] ?: 0) + k }

        val characters = counts.entries.sortedByDescending { it.value }.map { (n, k) ->
            Character(n, genderOf(n) ?: Role.SPEECH, k, 1.0f, emptyList())
        }
        return Result(outSpans, characters, merged)
    }

    private val TITLE_SET = TITLES.split('|').toSet()

    private fun roleOf(name: String, g: Role?): Role = g ?: Role.SPEECH

    private fun manner(verb: String): Manner = when (verb) {
        in WHISPER_V -> Manner.WHISPER
        in SHOUT_V -> Manner.SHOUT
        else -> Manner.NORMAL
    }

    /** The subject words → (name or null, role). null — not someone (a sentence start, «Everyone»). */
    private fun resolve(s0: String, genderOf: (String) -> Role?, lastMale: String?, lastFemale: String?,
                        canon: (String) -> String): Pair<String?, Role>? {
        val s = s0.trim()
        when (s) {
            "I" -> return DialogueAnalyzer2.HERO to (genderOf(DialogueAnalyzer2.HERO) ?: Role.SPEECH)
            "he", "He" -> return lastMale to Role.MALE
            "she", "She" -> return lastFemale to Role.FEMALE
        }
        ROLE_RX.find(s)?.let { m ->
            val adj = m.groupValues[1].lowercase()
            val noun = m.groupValues[2].lowercase()
            val name = (if (adj == "old" || adj == "young" || adj == "little") "$adj $noun" else noun)
                .replaceFirstChar { it.uppercase() }
            val g = genderOf(name) ?: when (noun) { in MALE_NOUNS -> Role.MALE; in FEMALE_NOUNS -> Role.FEMALE; else -> null }
            return name to (g ?: Role.SPEECH)
        }
        // a name: no sentence-start words before it, titles without their dot
        var words = s.split(Regex("""\s+""")).map { it.trimEnd('.') }.filter { it.isNotEmpty() }
        while (words.size > 1 && words[0] in NOT_NAMES && words[0] !in TITLE_SET) words = words.drop(1)
        if (words.isEmpty() || (words.size == 1 && words[0] in NOT_NAMES)) return null
        if (words.size == 1 && words[0] in TITLE_SET) return null
        val name = canon(words.joinToString(" "))
        return name to (genderOf(name) ?: Role.SPEECH)
    }

    /** A name's sex: its title, the pronouns that follow it in the book, a list of common first names. */
    private fun guessGender(text: String, name: String): Role? {
        val parts = name.split(' ')
        val t = parts[0].lowercase()
        if (parts.size > 1 && t in MALE_TITLES) return Role.MALE
        if (parts.size > 1 && t in FEMALE_TITLES) return Role.FEMALE
        if (name.contains(' ').not()) {
            val low = name.lowercase()
            if (low in MALE_NOUNS) return Role.MALE
            if (low in FEMALE_NOUNS) return Role.FEMALE
        }
        val first = (if (parts.size > 1 && parts[0] in TITLE_SET) parts[1] else parts[0]).lowercase()
        if (first in MALE_NAMES) return Role.MALE
        if (first in FEMALE_NAMES) return Role.FEMALE
        // «Tom … he», «Anna … she» in the same sentence, all over the book (not «him»/«her»: often someone else)
        var m = 0; var f = 0
        val rx = Regex("""(?<![A-Za-z])""" + Regex.escape(name) + """(?![A-Za-z])""")
        var seen = 0
        for (hit in rx.findAll(text)) {
            if (++seen > 400) break
            var i = hit.range.last + 1
            val end = minOf(text.length, i + 120)
            while (i < end) {
                val ch = text[i]
                if (ch == '.' || ch == '!' || ch == '?' || ch == '\n' || ch == '“' || ch == '"') break
                if (ch.isLetter() && (i == 0 || !text[i - 1].isLetter())) {
                    var j = i; while (j < end && text[j].isLetter()) j++
                    when (text.substring(i, j)) {
                        "he", "himself" -> { m++; i = end }
                        "she", "herself" -> { f++; i = end }
                    }
                    i = j
                } else i++
            }
        }
        if (m >= 2 && m >= f * 2) return Role.MALE
        if (f >= 2 && f >= m * 2) return Role.FEMALE
        return null
    }

    /** Where the last sentence of [t] starts. */
    private fun lastSentenceStart(t: String): Int {
        var i = t.trimEnd().length - 1
        // the piece's own end (a colon or a comma before the quote) does not end the sentence
        while (i > 0 && t[i] in ":,—–- ") i--
        while (i > 0) {
            if (t[i] in ".!?" ) return i + 1
            i--
        }
        return 0
    }

    // ------------------------------------------------------------------ the quotes

    private fun paragraphs(text: String): List<Par> {
        val out = ArrayList<Par>()
        var s = 0
        while (s <= text.length) {
            var e = text.indexOf('\n', s)
            if (e < 0) e = text.length
            if (e > s) {
                val (lines, open) = quotes(text, s, e)
                out.add(Par(s, e, lines, open))
            }
            s = e + 1
        }
        return out
    }

    /** The spoken quotes of the paragraph [ps, pe); true — the last one was left open (it goes on). */
    private fun quotes(text: String, ps: Int, pe: Int): Pair<List<Line>, Boolean> {
        val out = ArrayList<Line>()
        var open = false
        var i = ps
        val firstChar = (ps until pe).firstOrNull { !text[it].isWhitespace() } ?: return out to false
        while (i < pe) {
            val c = text[i]
            val prev = if (i > ps) text[i - 1] else ' '
            val opens = when (c) {
                '“' -> true
                '"' -> !prev.isLetterOrDigit()
                '‘' -> !prev.isLetterOrDigit()
                else -> false
            }
            if (!opens) { i++; continue }
            var j = i + 1
            var close = -1
            while (j < pe) {
                val d = text[j]
                if (c == '“' && (d == '”' || d == '“')) { if (d == '”') close = j; break }
                if (c == '"' && d == '"') { close = j; break }
                if (c == '‘' && d == '’') {
                    val next = if (j + 1 < pe) text[j + 1] else ' '
                    if (!next.isLetter()) { close = j; break }   // not an apostrophe (don’t, Tom’s)
                }
                j++
            }
            val end = if (close >= 0) close + 1 else if (c == '“' && j < pe && text[j] == '“') j else pe
            val inner = text.substring(i + 1, if (close >= 0) close else end).trim()
            val words = inner.split(Regex("""\s+""")).count { w -> w.any { it.isLetter() } }
            // a «word» in quotes inside a sentence is not a line; a line has words and ends as speech does
            val spoken = inner.isNotEmpty() && (words >= 3 || i == firstChar || inner.last() in ".,!?…—-–")
            if (spoken) {
                out.add(Line(i, end))
                open = close < 0
            }
            i = end
        }
        return out to open
    }
}
