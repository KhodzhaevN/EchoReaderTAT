package com.brahmadeo.supertonic.tts.read

import com.brahmadeo.supertonic.tts.utils.Tier
import kotlin.random.Random

/** A find: a thing with an English name — one more word met. */
class Loot(val id: String, val icon: String, val tier: Tier, val en: String, val ru: String, val flavor: String)

/** A floor of the library: ten rooms and the guard at its end. */
class Floor(val name: String, val guard: String, val icon: String, val greet: String, val beaten: String, val laugh: String)

object LootCatalog {
    private fun c(i: String, en: String, ru: String, f: String) = Loot(i, i, Tier.COMMON, en, ru, f)
    private fun r(i: String, en: String, ru: String, f: String) = Loot(i, i, Tier.RARE, en, ru, f)
    private fun e(i: String, en: String, ru: String, f: String) = Loot(i, i, Tier.EPIC, en, ru, f)
    private fun l(i: String, en: String, ru: String, f: String) = Loot(i, i, Tier.LEGEND, en, ru, f)

    val ALL: List<Loot> = listOf(
        c("spoon", "A Suspicious Spoon", "Подозрительная ложка", "Ничего не делает. Это и подозрительно."),
        c("socks", "One and a Half Socks", "Полтора носка", "Вторая половина ушла за хлебом."),
        c("pencil", "A Pencil with Opinions", "Карандаш с мнением", "Подчёркивает только то, с чем не согласен."),
        c("feather", "A Used Feather", "Перо, бывшее в употреблении", "Прежним владельцем была курица. Писала с ошибками."),
        c("safety-pin", "A Safety Pin", "Булавка безопасности", "Держит в безопасности ровно одну пуговицу."),
        c("ticket", "A Tram Ticket", "Трамвайный билет", "Проезд давно недействителен. Закладывает отлично."),
        c("paper-plane", "A Letter That Never Landed", "Письмо, которое не долетело", "Адресат: «Тому, кто читает»."),
        c("cookie", "A Cookie from the Last Century", "Печенье прошлого века", "Крепче, чем здание вокруг."),
        c("key", "A Key to Nothing", "Ключ ни от чего", "Идеально подходит."),
        c("matchbox", "Damp Matches", "Отсыревшие спички", "Горят желанием. Больше ничем."),
        c("yarn", "The End of a Thread", "Конец нити", "Чьей-то. Рассуждения придётся начать заново."),
        c("button-finger", "A Forbidden Button", "Кнопка, которую нельзя нажимать", "Уже нажали. Ничего. Пока."),
        c("snail", "A Racing Snail", "Гоночная улитка", "Пришла второй. В прошлом году."),
        c("soap", "Slippery Argument", "Скользкий довод", "Пахнет лавандой, не держится в руках."),
        c("carrot", "An Honest Carrot", "Честная морковь", "Зрение не улучшит. Предупредила сразу."),
        c("sewing-needle", "A Needle without a Haystack", "Иголка без стога", "Искать было скучно, поэтому она нашлась сама."),
        c("banana", "A Banana of Average Quality", "Банан среднего качества", "На твёрдую четвёрку."),
        c("broken-bottle", "Half a Message in a Bottle", "Половина послания в бутылке", "«…и ни в коем случае не открывайте». Поздно."),
        c("paper-boat", "A Boat Made of Chapter Three", "Кораблик из третьей главы", "Теперь понятно, почему вторая так странно кончается."),
        c("salt-shaker", "A Pinch of Doubt", "Щепотка сомнения", "Солонка сомневается, что она солонка."),
        c("crab", "A Crab in the Wrong Section", "Краб не в том отделе", "Числится в кулинарии. Не согласен."),
        c("mushroom", "A Mushroom of Knowledge", "Гриб знаний", "Растёт на непрочитанном."),
        c("wrapped-sweet", "The Keeper's Candy", "Конфета Смотрителя", "Он всё пересчитал. Он знает."),
        c("sloth", "A Motivational Sloth", "Мотивирующий ленивец", "«Успеется», — говорит он. И ведь успевается."),

        r("coffee-pot", "The Endless Coffee Pot", "Бесконечный кофейник", "Кофе в нём кончается каждый раз. Бесконечен сам кофейник."),
        r("keyring", "Keys to Other People's Doors", "Ключи от чужих дверей", "Соседи снизу просили вернуть."),
        r("domino-mask", "The Villain's Day Off", "Выходной злодея", "По средам он просто Геннадий."),
        r("lantern", "A Lantern Afraid of the Dark", "Фонарь, который боится темноты", "Поэтому и светит."),
        r("chess-knight", "A Horse That Goes Sideways", "Конь, который ходит боком", "Всю жизнь буквой «Г». Доволен."),
        r("cactus", "A Cactus Who Needs a Hug", "Кактус, которому нужны объятия", "Все это понимают. Никто не решается."),
        r("pocket-watch", "A Watch That Runs Late", "Часы, которые опаздывают", "Зато искренне извиняются."),
        r("stapler", "The Office Weapon", "Офисное оружие", "Пятнадцать зарядов. Дальше — по-человечески."),
        r("bat", "An Umbrella That Woke Up", "Зонт, который проснулся", "Днём спит на вешалке. Не раскрывать."),
        r("duck", "The Duck of Debugging", "Утка-слушатель", "Выслушает любой сюжет и ни разу не перебьёт."),
        r("pocket-radio", "Radio from Yesterday", "Радио со вчерашними новостями", "Всегда право."),
        r("magnet", "A Magnet for Trouble", "Магнит для неприятностей", "Работает. Не проверяйте."),
        r("owl", "The Night Reader", "Ночной читатель", "Знает, во сколько вы на самом деле легли."),
        r("frog", "A Prince, Probably", "Вероятно, принц", "Целовать не обязательно. Он привык."),
        r("spider-web", "The First World Wide Web", "Самая первая сеть", "Ловит лучше, чем в метро."),
        r("evil-book", "A Book That Reads You", "Книга, которая читает вас", "Пока на середине. Говорит, интересно."),
        r("invisible-face", "The Unreliable Narrator", "Ненадёжный рассказчик", "Утверждает, что его тут не было."),
        r("trumpet", "A Trumpet for Quiet People", "Труба для тихих людей", "Один раз. Зато услышат все."),

        e("magic-lamp", "A Lamp with Terms and Conditions", "Лампа с условиями", "Три желания. Мелким шрифтом: «или одно, но с доставкой»."),
        e("crystal-ball", "A Ball That Knows the Ending", "Шар, который знает концовку", "Молчит изо всех сил. Уже весь запотел."),
        e("robot-golem", "A Robot Who Learned to Sigh", "Робот, который научился вздыхать", "Читает сводки погоды. Плачет на осадках."),
        e("submarine", "The Bathtub Submarine", "Подводная лодка для ванны", "Глубина погружения — до пробки."),
        e("pirate-flag", "The Flag of a Very Polite Pirate", "Флаг очень вежливого пирата", "«Позвольте вас ограбить»."),
        e("octopus", "The Eight-Handed Librarian", "Восьмирукий библиотекарь", "Выдаёт, принимает, штампует и грозит пальцем. Одновременно."),
        e("empty-hourglass", "One Spare Hour", "Запасной час", "Можно потратить на что угодно. Обычно уходит на главу."),
        e("harp", "A Harp That Knows Three Chords", "Арфа, которая знает три аккорда", "Все три — из одной песни у костра."),
        e("fox-head", "The Fox Who Ate the Plot", "Лиса, которая съела сюжет", "Остался только хвост. Зато какой."),
        e("time-bomb", "A Deadline", "Крайний срок", "Тикает, если на него смотреть. Можно не смотреть."),
        e("windmill", "A Giant, According to One Man", "Великан, по словам одного человека", "Человек был на лошади и очень уверен."),
        e("honeypot", "Honey, If There Is Any Left", "Мёд, если ещё остался", "Пустой горшок. Полезная вещь."),

        l("dragon-head", "A Dragon the Size of a Bookmark", "Дракон размером с закладку", "Охраняет страницу. Дышит тёплым."),
        l("crown", "The Crown of the Last Reader", "Корона последнего читателя", "Велика. Все говорят, что вырастете."),
        l("unicorn", "A Unicorn, Mostly", "Единорог, в основном", "Рог настоящий. Остальное обсуждается."),
        l("spell-book", "The Dictionary That Bites", "Словарь, который кусается", "Только если открывать не на той букве."),
        l("sea-dragon", "The Monster from the Footnotes", "Чудовище из примечаний", "Живёт внизу страницы. Всплывает к вечеру."),
        l("burning-eye", "The Eye of the Editor", "Око редактора", "Видит лишнюю запятую сквозь стену.")
    )
    val byId = ALL.associateBy { it.id }

    /** A find by chance: not met before if there is one; [key] makes the rare ones likelier. */
    fun draw(rnd: Random, have: Map<String, Int>, key: Boolean, atLeast: Tier): Loot {
        val x = rnd.nextFloat()
        var t = if (key) when { x < 0.05f -> Tier.LEGEND; x < 0.20f -> Tier.EPIC; x < 0.56f -> Tier.RARE; else -> Tier.COMMON }
                else when { x < 0.02f -> Tier.LEGEND; x < 0.11f -> Tier.EPIC; x < 0.36f -> Tier.RARE; else -> Tier.COMMON }
        if (t < atLeast) t = atLeast
        val fresh = { k: Tier -> ALL.filter { it.tier == k && it.id !in have } }
        // everything of this rarity is found: the neighbours are looked through before anything repeats
        val order = listOf(t) + Tier.entries.filter { it > t && it <= Tier.LEGEND } + Tier.entries.filter { it < t && it >= atLeast }.reversed()
        for (k in order) fresh(k).let { if (it.isNotEmpty()) return it.random(rnd) }
        return ALL.filter { it.tier == t }.random(rnd)
    }

    private val FLOORS = listOf(
        Floor("Читальный зал", "Сонный библиотекарь", "night-sleep", "Он поднимает один глаз. «Читательский билет есть? Тогда отвечайте».", "«Проходите, — бормочет он. — И не шумите страницами».", "«Зайдите после обеда», — говорит он и засыпает."),
        Floor("Отдел забытых закладок", "Пылевой кролик", "rabbit", "Комок пыли по-английски — dust bunny. Этот рос тут сорок лет и помнит всех, кто не вытер.", "Апчхи! Дверь за ним открыта.", "Вы чихаете, он становится больше. Нечестно."),
        Floor("Архив недочитанного", "Третья глава", "mummy-head", "Та самая, на которой все бросают. Она обижена и хочет поговорить.", "«Вы первый, кто дошёл», — шепчет она и отступает.", "«Все вы так говорите», — вздыхает она."),
        Floor("Зал громкого шёпота", "Тишина", "invisible-face", "Её не видно. Слышно, как она ждёт ошибки.", "Кто-то аплодирует. Очень тихо.", "Ш-ш-ш."),
        Floor("Кладовая опечаток", "Великая Опечатка", "scorpion-tail", "Из-за неё в одной книге рыцарь всю жизнь искал не «свет», а «совет».", "Её исправили. Она плачет от щастья.", "«Штож», — говорит она."),
        Floor("Словарный колодец", "Неправильный глагол", "minotaur", "Go, went, gone. Он меняет форму каждый раз, когда вы моргаете.", "Beat, beat, beaten. Теперь и он тоже.", "Lose, lost, lost. Бывает."),
        Floor("Оранжерея бумажных роз", "Садовник без лейки", "rose", "«Поливаете чернилами?» — спрашивает он с подозрением.", "Он молча дарит вам розу. Она колется буквами.", "«Приходите, когда распустятся», — говорит он."),
        Floor("Котельная сюжетов", "Дракон на батарее", "dragon-spiral", "Ему тепло, лень и немного любопытно.", "Он двигается ровно настолько, чтобы вы прошли.", "Он зевает. Брови придётся отращивать заново."),
        Floor("Фонд редких людей", "Тот, кто всё читал", "top-hat", "«А, — говорит он. — Это я прочёл ещё в шестом классе».", "«Признаю, — цедит он. — Этого я не знал».", "«В оригинале лучше», — усмехается он."),
        Floor("Нулевой экземпляр", "Ваше отражение", "android-mask", "Знает столько же, сколько вы. Но моргает чуть позже.", "Оно кивает и отходит в сторону. Дальше — глубже.", "Оно разводит руками вместе с вами.")
    )
    fun floor(n: Int): Floor = FLOORS[n % FLOORS.size]

    /** What the keeper says after a room; chosen by its number, so not the same twice in a row. */
    private val KEEPER = listOf(
        "Смотритель поставил галочку. Он любит галочки.",
        "Где-то наверху одна книга перестала пылиться.",
        "Смотритель делает вид, что не удивлён.",
        "Ещё одна комната больше не считается закрытой.",
        "Полки чуть подвинулись. Кажется, уступают дорогу.",
        "Смотритель записал: «Читает. Без принуждения. Странно».",
        "Ступенька скрипнула одобрительно.",
        "Мыши в подвале делали ставки. Вы разорили двоих.",
        "Смотритель спрашивает, что было дальше. Не говорите ему.",
        "Эту дверь не открывали с прошлой инвентаризации.",
        "Кто-то наверху листает ленту. Вы — глубже.",
        "Смотритель нашёл очки. Они были на нём.",
        "Комната пройдена. Свет выключите, пожалуйста.",
        "В журнале посещений прибавилась строчка. Почерк уверенный.",
        "Пыль осела. Прочитанное — нет.",
        "Смотритель пододвинул вам стул. Это много значит."
    )
    fun keeper(room: Int): String = KEEPER[(room * 7 + room / KEEPER.size) % KEEPER.size]
}
