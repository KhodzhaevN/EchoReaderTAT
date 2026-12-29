package com.brahmadeo.supertonic.tts.read

import kotlin.random.Random

/**
 * EchoReaderTAT, «Читать»: the level test. Each next word is chosen by the answers before it — where it is not yet clear
 * whether the reader knows such words — so two dozen of them tell more than a fixed list of fifty.
 */
object LevelWords {
    /** Words with one plain meaning, from common to rare. Their places in the list of words are counted, not written here. */
    private val ALL = """
change изменять|leave уходить|believe верить|enough достаточно|together вместе|become становиться|understand понимать|always всегда|question вопрос|different другой, разный|remember помнить|important важный|allow разрешать|choose выбирать|reach достигать|increase увеличивать
strong сильный|street улица|window окно|answer ответ|dream мечта|heavy тяжёлый|empty пустой|bridge мост|kitchen кухня|weather погода|lucky удачливый|quiet тихий|hungry голодный|clean чистый|sister сестра|forget забывать|arrive прибывать|promise обещать
explain объяснять|ground земля|prepare готовить|effort усилие|private частный|ability способность|suggest предлагать|fail потерпеть неудачу|reduce уменьшать|manage справляться|opportunity возможность|purpose цель|lack нехватка|honest честный|health здоровье|knowledge знание|weak слабый|strange странный|narrow узкий|loud громкий
avoid избегать|survive выживать|replace заменять|warn предупреждать|rarely редко|struggle бороться|threat угроза|refuse отказываться|encourage поощрять|escape сбежать|delay задержка|properly как следует|steal красть|proud гордый|weapon оружие|aware осведомлённый|repair чинить|sharp острый|advice совет|customer покупатель|invite приглашать|tool инструмент|damage повреждение|knee колено|smooth гладкий
journey путешествие|ancient древний|shame стыд|confident уверенный|bury хоронить|swear клясться|gentle нежный|pretend притворяться|curious любопытный|shore берег|guilty виновный|abandon покидать|rescue спасение|slip поскользнуться|neighbour сосед|thief вор|bitter горький|wound рана|breathe дышать|thread нить|mud грязь|wisdom мудрость|deaf глухой|lazy ленивый
borrow брать взаймы|shelter убежище|mercy милосердие|punish наказывать|jealous ревнивый|awkward неловкий|beast зверь|silly глупый|loyal верный|merchant торговец|scratch царапать|drown тонуть|bold смелый|whisper шёпот|forehead лоб|ladder лестница|blanket одеяло|greet приветствовать|hollow пустой внутри|sew шить|sweep подметать|orphan сирота|rude грубый
ashamed пристыженный|humble скромный|grief горе|crawl ползти|cruel жестокий|reluctant неохотный|betray предавать|swallow глотать|nod кивать|fierce свирепый|miserable несчастный|anxious встревоженный|stumble спотыкаться|steep крутой|vague смутный|chin подбородок|kneel стоять на коленях|sigh вздыхать|yawn зевать|lame хромой|dull скучный, тусклый|flour мука|sour кислый|pillow подушка
stubborn упрямый|sorrow печаль|fragile хрупкий|greedy жадный|envy зависть|ripe спелый|linger задерживаться|weep плакать|cruelty жестокость|rusty ржавый|faint слабый, едва заметный|hatch вылупляться|bait приманка|scarce скудный|treason государственная измена|reckless безрассудный|clumsy неуклюжий|shiver дрожать|ash пепел|wrinkle морщина|thirst жажда|nostril ноздря|sneer насмешка|dread страх, ужас
haggard измождённый|sullen угрюмый|brittle ломкий|dwindle убывать|scorn презрение|shrewd проницательный|meek кроткий|loathe ненавидеть|barn амбар|quarrel ссора|gloomy мрачный|slender стройный|tremble трепетать|cunning хитрый|haste спешка|hoarse хриплый|idle праздный|plough плуг|hinder мешать|wither увядать|stern суровый|dusk сумерки|thorn шип|bewildered сбитый с толку""".trim()
        .split('\n', '|').map { val i = it.trim().indexOf(' '); it.trim().let { t -> t.substring(0, i) to t.substring(i + 1) } }.distinctBy { it.first }

    const val LEAST = 18; const val MOST = 28; private const val ENOUGH = 0.17
    /** One of four can be hit by chance; «Не знаю» makes it rarer. */
    private const val GUESS = 0.17

    class Ask(val word: String, val right: String, val options: List<String>, val rank: Int)

    /** The test as it goes: what is thought now and what was asked. */
    class Run(private val words: Words, private val rnd: Random, start: Int = 1800) {
        private val pool = ALL.map { Triple(it.first, it.second, words.rank(it.first)) }.filter { it.third != Words.UNKNOWN }.sortedBy { it.third }
        private val asked = HashSet<String>()
        var belief: Belief = Belief.of(start, 0.75); private set
        val count get() = asked.size
        val over get() = count >= MOST || count >= LEAST && belief.sd <= ENOUGH || asked.size >= pool.size
        var ask: Ask = next(); private set

        /** The next word: near the edge of what is known, now a little closer, now a little farther. */
        private fun next(): Ask {
            val edge = belief.known / 1.32 * SPREAD[count % SPREAD.size]
            val near = pool.filter { it.first !in asked }.sortedBy { Math.abs(Math.log(it.third / edge)) }.take(3); val w = near.random(rnd)
            asked += w.first
            val at = pool.indexOf(w); val around = pool.subList((at - 30).coerceAtLeast(0), (at + 31).coerceAtMost(pool.size)).map { it.second }
            return Ask(w.first, w.second, (around.filter { it != w.second && it.take(4) != w.second.take(4) }.distinct().shuffled(rnd).take(3) + w.second).shuffled(rnd), w.third)
        }
        /** [option] null — «Не знаю». */
        fun answer(option: String?) {
            val a = ask; val ok = option == a.right
            belief = belief.see { k -> val n = Belief.knows(a.rank, k); if (ok) n + (1 - n) * GUESS else (1 - n) * (1 - GUESS) + n * 0.03 }
            if (!over) ask = next()
        }
    }
    private val SPREAD = doubleArrayOf(0.8, 1.25, 1.0, 0.65, 1.5)
}
