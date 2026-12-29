package com.brahmadeo.supertonic.tts.read

import kotlin.random.Random

/** EchoReaderTAT, «Читать»: the words of the level test, by the bands of [Stock.BANDS] (common → rare), with translations. */
object LevelWords {
    val BANDS: List<List<Pair<String, String>>> = listOf(
        listOf("change" to "изменять", "leave" to "уходить", "believe" to "верить", "enough" to "достаточно", "together" to "вместе", "become" to "становиться", "understand" to "понимать", "always" to "всегда", "question" to "вопрос", "different" to "другой, разный", "remember" to "помнить", "important" to "важный", "allow" to "разрешать", "choose" to "выбирать", "reach" to "достигать", "increase" to "увеличивать"),
        listOf("explain" to "объяснять", "ground" to "земля", "prepare" to "готовить", "effort" to "усилие", "private" to "частный", "ability" to "способность", "suggest" to "предлагать", "fail" to "потерпеть неудачу", "reduce" to "уменьшать", "manage" to "справляться", "opportunity" to "возможность", "purpose" to "цель", "lack" to "нехватка", "honest" to "честный"),
        listOf("avoid" to "избегать", "survive" to "выживать", "replace" to "заменять", "warn" to "предупреждать", "rarely" to "редко", "struggle" to "бороться", "threat" to "угроза", "refuse" to "отказываться", "encourage" to "поощрять", "escape" to "сбежать", "delay" to "задержка", "properly" to "как следует", "steal" to "красть", "proud" to "гордый", "weapon" to "оружие", "aware" to "осведомлённый"),
        listOf("journey" to "путешествие", "ancient" to "древний", "shame" to "стыд", "confident" to "уверенный", "bury" to "хоронить", "swear" to "клясться", "gentle" to "нежный", "pretend" to "притворяться", "curious" to "любопытный", "shore" to "берег", "guilty" to "виновный", "abandon" to "покидать", "rescue" to "спасение", "slip" to "поскользнуться"),
        listOf("borrow" to "брать взаймы", "shelter" to "убежище", "mercy" to "милосердие", "punish" to "наказывать", "jealous" to "ревнивый", "awkward" to "неловкий", "bow" to "кланяться", "beast" to "зверь", "silly" to "глупый", "loyal" to "верный", "merchant" to "торговец", "chaos" to "хаос", "scratch" to "царапать", "drown" to "тонуть", "bold" to "смелый"),
        listOf("ashamed" to "пристыженный", "humble" to "скромный", "grief" to "горе", "crawl" to "ползти", "cruel" to "жестокий", "reluctant" to "неохотный", "betray" to "предавать", "swallow" to "глотать", "nod" to "кивать", "fierce" to "свирепый", "miserable" to "несчастный", "anxious" to "встревоженный", "stumble" to "спотыкаться", "blunt" to "тупой", "steep" to "крутой", "vague" to "смутный"),
        listOf("stubborn" to "упрямый", "sorrow" to "печаль", "fragile" to "хрупкий", "greedy" to "жадный", "envy" to "зависть", "ripe" to "спелый", "linger" to "задерживаться", "weep" to "плакать", "cruelty" to "жестокость", "rusty" to "ржавый", "faint" to "слабый, едва заметный", "hatch" to "вылупляться", "bait" to "приманка", "scarce" to "скудный", "treason" to "государственная измена", "reckless" to "безрассудный")
    )
    const val PER_BAND = 3

    class Ask(val band: Int, val word: String, val right: String, val options: List<String>)

    /** Three words of band [band]; the wrong answers are from the same band and the ones beside it. */
    fun ask(band: Int, rnd: Random): List<Ask> {
        val near = (BANDS[band] + BANDS.getOrElse(band - 1) { emptyList() } + BANDS.getOrElse(band + 1) { emptyList() }).map { it.second }.distinct()
        return BANDS[band].shuffled(rnd).take(PER_BAND).map { (w, t) -> Ask(band, w, t, (near.filter { it != t && it.take(4) != t.take(4) }.shuffled(rnd).take(3) + t).shuffled(rnd)) }
    }

    /** The test ends when two bands in a row went badly, or the words ran out. */
    fun ends(done: List<Triple<Int, Int, Int>>): Boolean = done.size == BANDS.size || done.size >= 2 && done.takeLast(2).all { it.second <= 1 } || done.lastOrNull()?.let { it.first > 0 && it.second == 0 } == true
}
