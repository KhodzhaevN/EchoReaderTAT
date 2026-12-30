package com.brahmadeo.supertonic.tts.read

/**
 * EchoReaderTAT: why it is said so. The construction the touched word is a part of («had gone», «used to live», «taller than»)
 * and what it is for, in two lines of Russian. By rules, with no net; what is not sure is not said.
 */
object Grammar {
    /** [said] — the construction as it stands in the text, [name] — what it is called, [why] — what it is for and how it is made. */
    class Note(val said: String, val name: String, val why: String)

    /** A word of the sentence; «didn't» is two of them: did + not. */
    private class T(val w: String, val range: IntRange)

    private const val VERBS = "be was been|become became become|begin began begun|bend bent bent|bite bit bitten|blow blew blown|break broke broken|bring brought brought|build built built|burn burnt burnt|buy bought bought|catch caught caught|choose chose chosen|come came come|creep crept crept|cut cut cut|deal dealt dealt|dig dug dug|do did done|draw drew drawn|dream dreamt dreamt|drink drank drunk|drive drove driven|eat ate eaten|fall fell fallen|feed fed fed|feel felt felt|fight fought fought|find found found|fly flew flown|forget forgot forgotten|forgive forgave forgiven|freeze froze frozen|get got got|give gave given|go went gone|grow grew grown|hang hung hung|have had had|hear heard heard|hide hid hidden|hit hit hit|hold held held|hurt hurt hurt|keep kept kept|kneel knelt knelt|know knew known|lay laid laid|lead led led|lean leant leant|leave left left|lend lent lent|let let let|lie lay lain|light lit lit|lose lost lost|make made made|mean meant meant|meet met met|pay paid paid|put put put|read read read|ride rode ridden|ring rang rung|rise rose risen|run ran run|say said said|see saw seen|seek sought sought|sell sold sold|send sent sent|set set set|shake shook shaken|shine shone shone|shoot shot shot|show showed shown|shut shut shut|sing sang sung|sink sank sunk|sit sat sat|sleep slept slept|slide slid slid|speak spoke spoken|spend spent spent|spread spread spread|spring sprang sprung|stand stood stood|steal stole stolen|stick stuck stuck|strike struck struck|swear swore sworn|sweep swept swept|swim swam swum|swing swung swung|take took taken|teach taught taught|tear tore torn|tell told told|think thought thought|throw threw thrown|understand understood understood|wake woke woken|wear wore worn|weep wept wept|win won won|write wrote written"
    private val BASE = HashMap<String, List<String>>(); private val PAST = HashMap<String, List<String>>(); private val THIRD = HashSet<String>()
    init { for (v in VERBS.split('|')) { val f = v.split(' '); BASE[f[0]] = f; PAST.putIfAbsent(f[1], f); THIRD += f[2] }; PAST["were"] = listOf("be", "was / were", "been") }
    private val PLURAL = mapOf("men" to "man", "women" to "woman", "children" to "child", "feet" to "foot", "teeth" to "tooth", "geese" to "goose", "mice" to "mouse", "wolves" to "wolf", "knives" to "knife", "wives" to "wife", "lives" to "life", "leaves" to "leaf", "thieves" to "thief", "shelves" to "shelf", "policemen" to "policeman", "gentlemen" to "gentleman")

    private val NOT_ED = setOf("need", "indeed", "red", "bed", "hundred", "seed", "speed", "shed", "naked", "wicked", "sacred", "kindred", "embed", "bleed", "breed", "exceed", "proceed", "succeed", "weed", "greed", "reed", "wed", "led", "fed", "sled", "ted", "fred", "ned", "ragged", "crooked", "wretched", "beloved")
    private val NOT_ING = setOf("thing", "something", "nothing", "anything", "everything", "morning", "evening", "king", "ring", "spring", "string", "wing", "bring", "sing", "during", "ceiling", "building", "wedding", "darling", "sting", "swing", "cling", "sling", "fling", "being", "clothing", "lightning", "interesting", "exciting", "boring", "surprising", "amazing", "sterling", "viking", "pudding", "stocking", "according", "willing", "missing")
    /** A state, not something done: «he was tired», «the door is closed» — no passive is explained there. */
    private val STATE = setOf("tired", "closed", "gone", "married", "interested", "surprised", "scared", "worried", "bored", "excited", "lost", "frightened", "pleased", "ashamed", "drunk", "used", "supposed", "crowded", "finished", "done", "hurt", "satisfied", "disappointed", "confused", "shocked", "determined", "convinced", "old-fashioned", "alarmed", "delighted", "astonished", "amazed", "puzzled", "annoyed", "relieved", "embarrassed", "exhausted", "wounded", "accustomed", "inclined", "engaged", "dressed", "seated", "concerned", "prepared", "experienced", "limited", "advanced", "blessed", "left", "set", "hidden", "bent", "worn", "red", "mistaken", "terrified", "obliged", "devoted", "acquainted")
    private val BE = setOf("am", "is", "are", "'m", "'re"); private val WAS = setOf("was", "were")
    private val MODAL = setOf("would", "could", "should", "must", "might", "may", "can", "will", "'ll", "shall")
    private val SUBJ = setOf("i", "you", "he", "she", "it", "we", "they", "somebody", "someone", "anybody", "anyone", "everybody", "everyone", "nobody", "there", "this", "that", "people")
    private val OBJ = setOf("me", "you", "him", "her", "it", "us", "them", "himself", "herself", "myself", "somebody", "anybody", "people", "everybody", "yourself", "themselves")
    private val DET = setOf("the", "a", "an", "his", "her", "my", "your", "their", "our", "its", "this", "that", "these", "those", "no", "every", "some", "any", "another", "one", "two", "three")
    private val BETWEEN = setOf("not", "never", "ever", "just", "already", "always", "still", "also", "only", "really", "almost", "nearly", "even", "probably", "suddenly", "once", "often", "all", "both", "now", "then", "too", "quite", "hardly", "simply", "soon", "yet", "again", "perhaps", "certainly", "usually", "sometimes")
    private val STRONG = setOf("know", "want", "like", "love", "believe", "think", "look", "have", "hope", "wish", "need", "mean", "remember", "understand", "see", "feel", "go", "say", "try", "happen", "let", "come", "break", "open", "care", "seem", "tell", "help")
    private val PREP = setOf("in", "of", "at", "on", "to", "from", "with", "by", "for", "about", "like", "than", "all", "after", "before")
    private val NOT_BASE = setOf("the", "a", "an", "to", "of", "and", "or", "but", "in", "on", "at", "for", "with", "from", "by", "as", "that", "this", "his", "her", "my", "your", "their", "our", "its", "me", "him", "them", "us", "it", "not", "no", "so", "if", "all", "very", "up", "down", "out", "off", "over", "back", "away", "there", "here", "be", "than")

    private fun ed(w: String) = w.length > 3 && w.endsWith("ed") && w !in NOT_ED
    private fun third(w: String) = w in THIRD || ed(w)
    private fun past(w: String) = w in PAST || ed(w)
    private fun ing(w: String) = w.length > 4 && w.endsWith("ing") && w !in NOT_ING
    private fun ly(w: String) = w.length > 4 && w.endsWith("ly") && w !in setOf("only", "family", "early", "silly", "ugly", "lovely", "lonely", "friendly", "belly", "reply", "apply", "supply", "jelly", "lily", "italy", "holy", "bully")

    private fun split(m: MatchResult): List<T> {
        val w = m.value.lowercase().replace('’', '\''); val a = m.range.first; val z = m.range.last
        fun two(x: String, y: String, n: Int) = listOf(T(x, a..z - n), T(y, z - n + 1..z))
        return when {
            w == "won't" -> listOf(T("will", a..z), T("not", a..z)); w == "can't" -> listOf(T("can", a..z), T("not", a..z)); w == "shan't" -> listOf(T("shall", a..z), T("not", a..z))
            w.endsWith("n't") -> two(w.dropLast(3), "not", 3)
            w.endsWith("'s") -> two(w.dropLast(2), "'s", 2); w.endsWith("'d") -> two(w.dropLast(2), "'d", 2); w.endsWith("'m") -> two(w.dropLast(2), "'m", 2)
            w.endsWith("'ll") -> two(w.dropLast(3), "'ll", 3); w.endsWith("'re") -> two(w.dropLast(3), "'re", 3); w.endsWith("'ve") -> two(w.dropLast(3), "'ve", 3)
            else -> listOf(T(w, a..z))
        }
    }

    /** The constructions of [text] with the word at [at] in them, the most telling first; two at most. */
    fun of(words: Words, text: String, at: Int): List<Note> {
        val s = ReadText.sentenceAt(text, at); val t = Words.WORD.findAll(text).filter { it.range.first >= s.first && it.range.last <= s.last }.flatMap { split(it) }.toList()
        val k = t.indexOfFirst { at in it.range }; if (k < 0) return emptyList()
        val out = ArrayList<Note>()
        fun w(i: Int) = t.getOrNull(i)?.w.orEmpty()
        /** Nothing but a space stands between the words [i] and [i]+1: no comma, no dash. */
        fun near(i: Int) = i + 1 < t.size && t[i + 1].range.first - t[i].range.last <= 2 && text.substring(minOf(t[i].range.last + 1, t[i + 1].range.first), t[i + 1].range.first).all { it == ' ' }
        /** The verb after the auxiliary at [i], over «not», «never», «suddenly» — and over the subject in a question. */
        fun main(i: Int, fit: (String) -> Boolean): Int {
            var j = i + 1; var subj = 0; var n = 0
            while (j < t.size && n < 4 && near(j - 1)) { val x = w(j)
                if (fit(x) && !(x in BETWEEN)) return j
                if (x in BETWEEN || ly(x)) { j++; n++; continue }
                if (subj == 0 && x in SUBJ && (i == 0 || w(i - 1) in setOf("what", "why", "where", "when", "how", "who", "which") || !near(i - 1))) { subj++; j++; n++; continue }
                return -1 }
            return -1
        }
        fun base(x: String) = x.length > 1 && x !in NOT_BASE && x !in SUBJ && !ly(x) && (x == "be" || x in BASE && true || !past(x) && !ing(x) && words.rank(x) != Words.UNKNOWN && words.baseOf(x) == x)
        fun add(from: Int, to: Int, name: String, why: String, parts: Collection<Int>? = null) {
            if (k !in from..to || parts != null && k !in parts || out.any { it.name == name }) return
            var a = t[from].range.first; while (a > 0 && (text[a - 1].isLetter() || text[a - 1] in "'’" && a > 1 && text[a - 2].isLetter())) a--       // «He'd», not «'d»
            out += Note(text.substring(a, t[to].range.last + 1), name, why)
        }
        val iff = t.indexOfFirst { it.w == "if" }
        val wouldHave = t.indices.firstOrNull { (w(it) in setOf("would", "could", "might", "'d")) && (main(it) { x -> x == "have" || x == "'ve" }).let { h -> h > 0 && main(h, ::third) > 0 } }
        val would = t.indices.firstOrNull { w(it) in setOf("would", "could", "might") || w(it) == "'d" && main(it, ::base) > 0 && main(it, ::third) < 0 }

        for (i in t.indices) { val x = w(i)
            // ---- if
            if (x == "if" && i == iff && (i == 0 || w(i - 1) != "as")) {
                val had = (i + 1 until minOf(t.size, i + 7)).firstOrNull { (w(it) == "had" || w(it) == "'d") && main(it, ::third) > 0 }
                var end = i; while (end < t.lastIndex && end - i < 6 && near(end)) end++
                val clause = i..end
                if (had != null && wouldHave != null) add(i, main(had, ::third), "Условие о прошлом", "Если бы тогда было иначе. Уже ничего не изменить: if + had + третья форма, а во второй части would have + третья форма.")
                else if (would != null && clause.any { past(w(it)) && w(it) !in setOf("had") || w(it) in WAS }) { val v = clause.first { past(w(it)) || w(it) in WAS }; add(i, v, "Воображаемое условие", "«Если бы»: этого нет или вряд ли будет. После if стоит прошедшая форма, хотя речь о сейчас, а во второй части would.") }
                else if (t.any { it.w == "will" || it.w == "'ll" } && t.indices.none { it in clause && w(it) == "will" }) add(i, minOf(end, i + 3), "Реальное условие", "Так вполне может случиться. После if будущее не ставят: if you go, а не if you will go. Will только во второй части.")
            }
            // ---- would have done
            if (x in setOf("would", "could", "should", "must", "might", "may") || x == "'d") {
                val h = main(i) { it == "have" || it == "'ve" }; val v = if (h > 0) main(h, ::third) else -1
                if (v > 0) add(i, v, when (x) { "should" -> "should have + третья форма"; "must" -> "must have + третья форма"; "could" -> "could have + третья форма"; "might", "may" -> "might have + третья форма"; else -> "would have + третья форма" },
                    when (x) { "should" -> "Надо было, но этого не сделали. Упрёк или сожаление о прошлом."; "must" -> "Должно быть, так и было: вывод о прошлом, а не обязанность."; "could" -> "Мог бы, но не сделал. Или: возможно, так и было."; "might", "may" -> "Возможно, так и было. Говорящий не уверен."; else -> "Сделал бы, но этого не случилось. Мысль о прошлом, которое уже не изменить." })
            }
            // ---- perfect
            if (x == "had" || x == "'d") { val b = main(i) { it == "been" }; val g = if (b > 0) main(b, ::ing) else -1; val v = main(i, ::third)
                if (g > 0) add(i, g, "Past Perfect Continuous", "Это уже какое-то время длилось к моменту, о котором рассказ. had been + -ing.")
                else if (b > 0 && main(b, ::third) > 0) add(i, main(b, ::third), "Past Perfect, пассив", "К тому моменту это уже сделали с ним. had been + третья форма.")
                else if (v > 0 && !(x == "had" && w(v) == "to")) add(i, v, "Past Perfect", "Это случилось раньше остального в рассказе: «к тому времени уже». had + третья форма.") }
            if (x in setOf("have", "has", "'ve") || x == "'s" && i > 0 && w(i - 1) in SUBJ && main(i, ::third).let { it > 0 && (w(it) in setOf("been", "gone", "got", "come", "done", "taken", "lost", "seen", "had", "left", "become", "made", "forgotten", "found", "never") ) }) {
                if (i > 0 && (w(i - 1) in MODAL || w(i - 1) == "not" && w(i - 2) in MODAL || w(i - 1) == "'d" || w(i - 1) == "to")) { /* would have done: said above */ } else {
                val b = main(i) { it == "been" }; val g = if (b > 0) main(b, ::ing) else -1; val v = main(i, ::third)
                if (v > 0 && w(v) == "got") { if (w(v + 1) == "to") add(i, v + 1, "have got to", "«Должен, надо»: то же, что have to, только разговорнее.") else if (w(v + 1) in DET || w(v + 1) in OBJ || w(v + 1) in SUBJ || w(v + 1) in setOf("something", "nothing", "time", "money", "plenty", "enough")) add(i, v, "have got", "То же, что have: «у меня есть».") }
                else if (g > 0) add(i, g, "Present Perfect Continuous", "Началось раньше и длится до сих пор, или только что закончилось и это видно. have been + -ing.")
                else if (v > 0) add(i, v, "Present Perfect", "Важен итог сейчас, а не когда это было. С yesterday и in 2010 так не говорят. have + третья форма.") } }
            // ---- be + …
            if (x in BE || x in WAS || x == "'s" && i > 0 && w(i - 1) in SUBJ) {
                val g = main(i, ::ing); val v = main(i, ::third); val r = main(i) { it == "being" }
                if (r > 0 && main(r, ::third) > 0) add(i, main(r, ::third), "Пассив в процессе", "Это делали с ним как раз в тот момент. be being + третья форма.")
                else if (g > 0 && w(g) == "going" && w(g + 1) == "to" && near(g) && base(w(g + 2))) add(i, g + 2, "be going to", if (x in WAS) "Собирался это сделать. Часто дальше выясняется, что помешало." else "Собирается это сделать: решение уже принято. Или видно, что вот-вот случится.")
                else if (g > 0) { if (x in WAS) add(i, g, "Past Continuous", "Действие было в разгаре: «как раз делал», когда случилось что-то ещё. was / were + -ing.") else add(i, g, "Present Continuous", "Происходит прямо сейчас. Или уже решено на ближайшее время: I am leaving tomorrow. be + -ing.") }
                else if (v > 0 && (w(v) !in STATE || w(v + 1) == "by") && w(v) !in setOf("got", "had", "been") && !(x == "'s")) add(i, v, "Пассив", "Важно, что сделали с ним, а не кто это сделал" + (if (w(v + 1) == "by") ". Кто, стоит после by. " else ". ") + "be + третья форма.") }
            // ---- modal and other verbs before a verb
            if (x == "used" && w(i + 1) == "to" && near(i)) { val got = i > 0 && (w(i - 1) in BE || w(i - 1) in WAS || w(i - 1) in setOf("get", "got", "getting", "'s", "been") || i > 1 && w(i - 1) in BETWEEN && (w(i - 2) in WAS || w(i - 2) in BE))
                if (got) add(i, i + 1, "be used to", "Привык к этому, теперь это обычно. Дальше стоит предмет или глагол с -ing.") else if (base(w(i + 2))) add(i, i + 2, "used to", "Раньше так было, а теперь нет. Для привычек и того, что давно прошло.") }
            if (x == "had" || x == "have" || x == "has" || x == "having") if (w(i + 1) == "to" && near(i) && base(w(i + 2))) add(i, i + 2, "have to", if (x == "had") "Пришлось, был вынужден: у must нет прошедшего времени, вместо него had to." else "Надо, приходится: так требуют обстоятельства. Don't have to значит «не обязан».")
            if (x == "would") { val v = main(i, ::base); if (v > 0 && w(v) != "have") add(i, v, if (w(v) == "like") "would like" else "would + глагол", if (w(v) == "like") "Вежливое «хотел бы»." else "Либо «бы», либо в рассказе о прошлом: собирался сделать, обычно делал. Понятно по соседним фразам.") }
            if (x in setOf("did", "do", "does")) { val v = main(i, ::base); if (v > 0) { val no = (i + 1 until v).any { w(it) == "not" }; val q = (i + 1 until v).any { w(it) in SUBJ }
                if (no || q) add(i, v, "$x + глагол", (if (q && !no) "Вопрос. " else "Отрицание. ") + (if (x == "did") "Прошедшее время уже в did, поэтому сам глагол в начальной форме: didn't go, а не didn't went." else if (x == "does") "Окончание -s уже в does, поэтому сам глагол без него." else "do здесь не переводится."))
                else if (v == i + 1 && w(v) in STRONG && i > 0) add(i, v, "$x для силы", "«Действительно, всё-таки»: I do know. Без do смысл тот же, но слабее.") } }
            if (x == "there" && (w(i + 1) in WAS || w(i + 1) in BE || w(i + 1) == "'s" || w(i + 1) in MODAL && w(i + 2) == "be" || w(i + 1) in setOf("has", "had", "have") && w(i + 2) == "been")) add(i, i + 1, "there is", "«Есть, имеется»: говорим, что где-то что-то находится. Слово there не переводится, перевод начинают с места.")
            // ---- comparing
            if (x == "than") { val j = (i - 1 downTo maxOf(0, i - 4)).firstOrNull { w(it).endsWith("er") && w(it).length > 3 && words.baseOf(w(it)) != w(it) || w(it) in setOf("more", "less", "better", "worse", "rather", "other", "further") }; if (j != null && w(j) !in setOf("rather", "other")) add(j, i, "Сравнение", "Короткое прилагательное получает -er, длинное слово more перед собой. Than значит «чем».") }
            if (x == "as" && i + 2 < t.size) { val j = (i + 2..minOf(t.lastIndex, i + 3)).firstOrNull { w(it) == "as" }; if (j != null && w(i + 1) !in setOf("the", "a", "if", "for", "to", "he", "she", "i") && (i until j).all { near(it) }) add(i, j, if (w(i + 1) == "soon" && j == i + 2) "as soon as" else if (w(i + 1) == "well" && j == i + 2) "as well as" else if (w(i + 1) == "long" && j == i + 2) "as long as" else "as … as",
                if (w(i + 1) == "soon" && j == i + 2) "«Как только». Будущее после него не ставят: as soon as he comes." else if (w(i + 1) == "well" && j == i + 2) "«А также, как и». Иногда буквально: «так же хорошо, как»." else if (w(i + 1) == "long" && j == i + 2) "«Пока» или «при условии, что». Иногда буквально: такой же длинный." else "«Такой же, как». С not: «не такой, как».") }
            if (x == "the" && near(i)) { val j = i + 1; if (w(j) == "most" && near(j) && w(j + 1) !in setOf("of", "the")) add(i, j + 1, "Превосходная степень", "«Самый». Перед длинным прилагательным the most, к короткому прибавляется -est."); else if (w(j).length > 4 && w(j).endsWith("est") && w(j) !in setOf("forest", "west", "guest", "request", "interest", "chest", "nest", "test", "rest", "priest", "harvest", "protest", "quest", "honest", "crest", "vest", "arrest", "contest", "modest", "tempest", "west") || w(j) in setOf("best", "worst")) add(i, j, "Превосходная степень", "«Самый». К короткому прилагательному прибавляется -est, перед длинным стоит the most. Best и worst надо запомнить.") }
            if (x == "too" && near(i) && i + 2 < t.size) { val j = (i + 2..minOf(t.lastIndex, i + 4)).firstOrNull { w(it) == "to" && base(w(it + 1)) }; if (j != null && (i until j).all { near(it) }) add(i, j + 1, "too … to", "«Слишком, чтобы»: и поэтому не сделал.") }
            if ((x == "so" || x == "such") && near(i)) { val j = (i + 2..minOf(t.lastIndex, i + 6)).firstOrNull { w(it) == "that" }; if (j != null && w(i + 1) !in setOf("that", "the", "i", "he", "she", "they", "we", "it", "you", "something", "somebody", "nobody", "people", "what", "there") && w(j - 1) !in PREP && (i until j).none { w(it) == "as" } && (i until j).all { near(it) }) add(i, j, "$x … that", if (x == "so") "«Настолько, что»: после so прилагательное или наречие." else "«Такой, что»: после such предмет.") }
            // ---- a verb and what follows it
            if (x in setOf("let", "lets", "letting", "make", "makes", "made", "making", "help", "helped", "see", "saw", "hear", "heard", "watch", "watched", "feel", "felt")) { var j = i + 1; if (w(j) in DET && near(i)) { j++; while (j - i < 4 && near(j - 1) && !(base(w(j)) && w(j) in BASE)) j++ } else if (w(j) in OBJ && near(i)) j++ else j = -1
                if (j > 0 && near(j - 1) && w(j) in BASE && w(j) !in setOf("have", "light", "read", "lead", "hit", "cut", "set", "run", "ring") && !(x in setOf("made", "make", "saw", "see", "felt", "feel") && w(i + 1) in DET && j == i + 2)) add(i, j, "${words.baseOf(x)} кого-то + глагол", "После ${words.baseOf(x)} второй глагол стоит без to: ${when (words.baseOf(x)) { "let" -> "let him go, «дай ему уйти»"; "make" -> "make him go, «заставь его уйти»"; else -> "saw him go, «видел, как он ушёл»" }}.") }
            if (words.baseOf(x) in setOf("want", "ask", "tell", "expect", "allow", "order", "help", "force", "teach", "advise") && near(i) && w(i + 1) in OBJ && w(i + 2) == "to" && near(i + 1) && base(w(i + 3))) add(i, i + 3, "${words.baseOf(x)} кого-то to", if (words.baseOf(x) == "want") "«Хочу, чтобы он…»: по-английски без слова «чтобы», want him to go." else "«Попросить, велеть кому-то сделать»: сначала кого, потом to и глагол.")
            if (words.baseOf(x) in setOf("stop", "start", "begin", "keep", "enjoy", "mind", "finish", "avoid", "suggest", "hate", "love", "like", "remember", "imagine", "practise") && near(i) && ing(w(i + 1)) && (x != "like" || w(i - 1) in setOf("i", "you", "we", "they", "not", "don't", "to"))) add(i, i + 1, "${words.baseOf(x)} + -ing", when (words.baseOf(x)) { "stop" -> "«Перестать это делать». А stop to do значит «остановиться, чтобы сделать»."; "keep" -> "«Продолжать, не переставать»."; "remember" -> "«Помнить, как это было». А remember to do значит «не забыть сделать»."; else -> "После этого слова глагол берёт -ing, как название занятия." })
            if (x in setOf("without", "before", "after", "by", "of", "for", "about", "instead") && near(i) && ing(w(i + 1))) add(i, i + 1, "$x + -ing", when (x) { "without" -> "«Не делая этого»: without looking, «не глядя»."; "by" -> "«Тем, что»: каким способом."; "before", "after" -> "По-русски здесь «прежде чем сделать» или «сделав». После предлога глагол всегда с -ing."; else -> "После предлога глагол всегда с -ing." })
            // ---- he said that he was
            if (x in setOf("said", "thought", "knew", "believed", "told", "saw", "felt", "understood", "remembered", "hoped", "explained", "answered", "realized", "noticed", "decided") && (near(i) || w(i + 1) == "that")) { var j = i + 1; if (x == "told" && w(j) in OBJ) j++; val that = w(j) == "that"; if (that) j++
                if (w(j) in setOf("i", "he", "she", "it", "we", "they") && near(j - 1)) { val v = (j + 1..minOf(t.lastIndex, j + 2)).firstOrNull { past(w(it)) || w(it) in WAS || w(it) in setOf("would", "could", "had", "'d") }; if (v != null && (that || x != "said" || text.substring(t[i].range.last + 1, t[i + 1].range.first).none { it in ",.\"" })) add(j, v, "Согласование времён", "Рассказ о прошлом, поэтому и здесь прошедшая форма. По-русски чаще ставят настоящее: «сказал, что он дома».") } }
        }
        // ---- the word itself
        val me = w(k)
        if (out.isEmpty() || out.size == 1 && me in PAST) PAST[me]?.takeIf { me !in WAS && me !in setOf("had", "did", "lay", "found", "felt", "saw", "left", "wound") || me in setOf("found", "felt", "saw", "left") && k > 0 && (w(k - 1) in SUBJ || w(k - 1) !in DET && w(k - 1) != "to") }?.let { f ->
            if (f[0] != f[1]) out += Note(text.substring(t[k].range), "Неправильный глагол", "${f[0]}, ${f[1]}, ${f[2]}. Здесь это " + (if (f[1] == f[2] && (maxOf(0, k - 4) until k).any { w(it) in WAS || w(it) in BE || w(it) in setOf("had", "have", "has", "'ve", "'d", "'s", "been", "be") }) "третья форма" else "прошедшее") + " от ${f[0]}.") }
        PLURAL[me]?.let { if (me != "lives" && me != "leaves" || k > 0 && w(k - 1) in DET) out += Note(text.substring(t[k].range), "Особое множественное", "${it} во множественном числе. Окончания -s здесь нет.".let { s -> if (me.endsWith("ves")) "$me: много, ${PLURAL[me]}: один. Буква f меняется на v." else s }) }
        if (out.isEmpty() && k + 1 < t.size && w(k + 1) == "'s" && me !in SUBJ && me !in setOf("let", "what", "who", "where", "here", "how", "when", "that", "nobody", "everything", "nothing", "something") && t.getOrNull(k + 2)?.let { !ing(it.w) && !third(it.w) && it.w !in NOT_BASE && it.w !in setOf("been", "got") } == true && near(k + 1))
            out += Note(text.substring(t[k].range.first, t[k + 1].range.last + 1), "Чей?", "’s показывает, кому это принадлежит. Владелец стоит первым: Anna's bag, «сумка Анны».")
        return out.take(2)
    }
}

/** Where a sentence of a text begins and ends. */
object ReadText {
    fun sentenceAt(t: String, at: Int): IntRange {
        var a = at.coerceIn(0, t.length); while (a > 0 && !(t[a - 1] in ".!?…" && t.getOrElse(a) { ' ' }.isWhitespace() && !abbr(t, a - 1))) { if (t[a - 1] in "\"”" && a > 1 && t[a - 2] in ".!?…" && t.getOrElse(a) { ' ' }.isWhitespace()) break; a-- }
        while (a < t.length && t[a].isWhitespace()) a++
        var b = at.coerceIn(0, t.length); while (b < t.length && (t[b] !in ".!?…" || abbr(t, b))) b++
        while (b < t.length && t[b] in ".!?…\"”’')") b++
        return a until maxOf(b, a + 1).coerceAtMost(t.length)
    }
    private val ABBR = setOf("mr", "mrs", "dr", "st", "ms")
    private fun abbr(t: String, dot: Int): Boolean { if (t[dot] != '.') return false; var i = dot; while (i > 0 && t[i - 1].isLetter()) i--; return t.substring(i, dot).lowercase() in ABBR || dot - i == 1 && t[i].isUpperCase() && t.getOrNull(dot + 1) == ' ' && t.getOrNull(dot + 2)?.isUpperCase() == true }
}
