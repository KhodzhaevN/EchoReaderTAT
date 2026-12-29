package com.brahmadeo.supertonic.tts.utils

/**
 * EchoReaderTAT: the collection of medals — what there is to earn. Plain Kotlin (no Android): the rules are
 * tested on their own.
 *  - [GLOBAL]: the reader's own collection, in series (hours, streaks, words, the shelf, the clock, the calendar, secrets).
 *  - [book]: every book's own set, made from the book itself — its chapters, the names met in it, its own
 *    words, its genre; a few well-known books have hand-written steps ([PACKS]).
 * A medal is earned when its number ([Medal.metric] in the facts) reaches [Medal.goal]; before that the same
 * number is its progress.
 */
enum class Tier(val title: String, val points: Int) {
    COMMON("Обычная", 10), RARE("Редкая", 25), EPIC("Эпическая", 50), LEGEND("Легендарная", 100), PLATINUM("Платина", 200)
}

/** The medal's outline: one for each series, so a series is known at a glance. */
enum class MedalShape { HEX, FLAME, SHIELD, BOOK, STAR, CREST, ROUND, GEM }

class Medal(
    val id: String, val icon: String, val tier: Tier, val title: String, val how: String, val flavor: String,
    val metric: String, val goal: Float, val secret: Boolean = false, val unit: String = ""
) {
    fun value(f: Map<String, Float>) = f[metric] ?: 0f
    fun earned(f: Map<String, Float>) = value(f) + 1e-4f >= goal
    fun progress(f: Map<String, Float>) = if (goal <= 0f) 1f else (value(f) / goal).coerceIn(0f, 1f)
    /** «37 из 50» under a medal not earned yet; "" — nothing to count (one thing to do). */
    fun counted(f: Map<String, Float>): String = when {
        metric == "share" -> "${(value(f) * 100).toInt()} из ${(goal * 100).toInt()} %"
        goal <= 1f -> ""
        else -> "${value(f).toInt().coerceAtMost(goal.toInt())} из ${goal.toInt()}" + if (unit.isEmpty()) "" else " $unit"
    }
}

class Series(val id: String, val title: String, val line: String, val shape: MedalShape, val color: Int, val medals: List<Medal>)

enum class Genre(val title: String) {
    HORROR("Ужасы"), FANTASY("Фэнтези"), SCIFI("Фантастика"), DETECTIVE("Детектив"), ROMANCE("Роман о любви"),
    LITRPG("ЛитРПГ"), ADVENTURE("Приключения"), BUSINESS("Нон-фикшн"), TALE("Сказка"), NOVEL("Проза")
}

/** What the book is made of ([BookLook] works it out once). [chapters]: where each begins (0..1) and its title. */
class BookTraits(
    val chars: Int, val genre: Genre, val english: Boolean,
    val names: List<Pair<String, Float>>, val own: List<String>, val chapters: List<Pair<Float, String>>
) {
    /** Minutes of listening, about. */
    val minutes: Int get() = chars / 850
}

object AchCatalog {
    private const val MIN = "мин"

    val GLOBAL: List<Series> = listOf(
        Series("road", "Дорога", "Часы, проведённые в книгах", MedalShape.HEX, 0xFF1F7A7A.toInt(), listOf(
            Medal("h1", "headphones", Tier.COMMON, "Разогрев", "Слушать книги 1 час", "Наушники ещё холодные, а вы уже нет.", "min", 60f, unit = MIN),
            Medal("h10", "walking-boot", Tier.RARE, "Попутчик", "Слушать книги 10 часов", "Дорога, посуда, очередь — теперь это всё время для чтения.", "min", 600f, unit = MIN),
            Medal("h24", "sunrise", Tier.RARE, "Сутки в чужом мире", "Слушать книги 24 часа", "Целые сутки вас не было дома. Никто и не заметил.", "min", 1440f, unit = MIN),
            Medal("h50", "compass", Tier.EPIC, "Дальний рейс", "Слушать книги 50 часов", "Столько едут на поезде через полстраны.", "min", 3000f, unit = MIN),
            Medal("h100", "wingfoot", Tier.LEGEND, "Клуб ста часов", "Слушать книги 100 часов", "Вход только для своих. Вы — свой.", "min", 6000f, unit = MIN),
            Medal("h300", "infinity", Tier.LEGEND, "Железные уши", "Слушать книги 300 часов", "Диктор уже спрашивает, всё ли у вас в порядке.", "min", 18000f, unit = MIN))),
        Series("fire", "Огонь", "Дни подряд с чтением", MedalShape.FLAME, 0xFFC8452B.toInt(), listOf(
            Medal("s1", "match-tip", Tier.COMMON, "Спичка", "Засчитать первый день", "Всё большое начинается с маленького чирка.", "streak", 1f, unit = "дн."),
            Medal("s3", "fluffy-flame", Tier.COMMON, "Искра", "3 дня подряд", "Ещё не костёр, но уже греет.", "streak", 3f, unit = "дн."),
            Medal("s7", "campfire", Tier.RARE, "Костёр", "7 дней подряд", "Неделя без пропусков. Можно жарить зефир.", "streak", 7f, unit = "дн."),
            Medal("s30", "anvil-impact", Tier.EPIC, "Кузница", "30 дней подряд", "Привычка выкована.", "streak", 30f, unit = "дн."),
            Medal("s100", "fire-ring", Tier.LEGEND, "Сто дней огня", "100 дней подряд", "Теперь пропустить день сложнее, чем почитать.", "streak", 100f, unit = "дн."),
            Medal("s365", "sun", Tier.LEGEND, "Личное солнце", "365 дней подряд", "Полный оборот. Земля старалась не отставать.", "streak", 365f, unit = "дн."))),
        Series("words", "Слова", "То, что осталось в голове", MedalShape.SHIELD, 0xFF6A4BB0.toInt(), listOf(
            Medal("w10", "acorn", Tier.COMMON, "Горсть желудей", "Выучить 10 слов", "Запас на первую зиму.", "learnt", 10f, unit = "слов"),
            Medal("w50", "squirrel", Tier.RARE, "Полное дупло", "Выучить 50 слов", "Прятать уже некуда, придётся разговаривать.", "learnt", 50f, unit = "слов"),
            Medal("w100", "brain", Tier.RARE, "Сотня в голове", "Выучить 100 слов", "И все помещаются.", "learnt", 100f, unit = "слов"),
            Medal("w250", "skeleton-key", Tier.EPIC, "Отмычка", "Выучить 250 слов", "Половина чужих фраз открывается сама.", "learnt", 250f, unit = "слов"),
            Medal("w500", "tied-scroll", Tier.EPIC, "Свой среди чужих", "Выучить 500 слов", "Субтитры начинают скучать без вас.", "learnt", 500f, unit = "слов"),
            Medal("w1000", "crown", Tier.LEGEND, "Тысяча ключей", "Выучить 1000 слов", "Язык сдал город без боя.", "learnt", 1000f, unit = "слов"),
            Medal("r100", "weight-lifting-up", Tier.COMMON, "Разминка", "Ответить на 100 карточек", "Память любит, когда её тягают.", "reviews", 100f, unit = "ответов"),
            Medal("r1000", "strong-man", Tier.EPIC, "Тренер памяти", "Ответить на 1000 карточек", "Забывчивость больше к вам не записывается.", "reviews", 1000f, unit = "ответов"),
            Medal("combo20", "archery-target", Tier.RARE, "Без промаха", "20 карточек «Помню» подряд", "Двадцать стрел — одна мишень.", "combo", 20f, unit = "подряд"))),
        Series("shelf", "Полка", "Дочитанные книги", MedalShape.BOOK, 0xFF8A5A2B.toInt(), listOf(
            Medal("b1", "open-book", Tier.RARE, "Последняя страница", "Дочитать первую книгу", "Та самая, после которой верится, что можете.", "books", 1f, unit = "книг"),
            Medal("b3", "book-pile", Tier.RARE, "Стопка", "Дочитать 3 книги", "На двух ещё можно было списать на удачу.", "books", 3f, unit = "книг"),
            Medal("b10", "bookshelf", Tier.EPIC, "Прогиб полки", "Дочитать 10 книг", "Доска скрипит. Это звук успеха.", "books", 10f, unit = "книг"),
            Medal("b25", "book-aura", Tier.LEGEND, "Хранитель библиотеки", "Дочитать 25 книг", "Вам уже можно шикать на шумных.", "books", 25f, unit = "книг"),
            Medal("genres3", "drama-masks", Tier.EPIC, "Всеядный", "Дочитать книги трёх разных жанров", "И страшное, и смешное, и про любовь.", "genres", 3f, unit = "жанров"),
            Medal("q25", "quill-ink", Tier.RARE, "Соавтор", "Сохранить 25 фраз из книг", "Лучшее вы уже выписали.", "phrases", 25f, unit = "фраз"))),
        Series("dungeon", "Подземелье", "Комнаты, пройденные чтением", MedalShape.GEM, 0xFF7A4B1F.toInt(), listOf(
            Medal("d1", "candle-light", Tier.COMMON, "Первый факел", "Прочитать одну серию", "Темнота отступила на один шаг.", "rooms", 1f, unit = "комнат"),
            Medal("d10", "dungeon-gate", Tier.RARE, "Этаж пройден", "Прочитать 10 серий", "Обратно можно подняться. Но не хочется.", "rooms", 10f, unit = "комнат"),
            Medal("d50", "treasure-map", Tier.EPIC, "Картограф", "Прочитать 50 серий", "Карта кончилась. Дальше рисуете вы.", "rooms", 50f, unit = "комнат"),
            Medal("d200", "castle", Tier.EPIC, "Местный житель", "Прочитать 200 серий", "Тени здороваются первыми.", "rooms", 200f, unit = "комнат"),
            Medal("d500", "portal", Tier.LEGEND, "Старожил глубин", "Прочитать 500 серий", "Архитектор спрашивает у вас дорогу.", "rooms", 500f, unit = "комнат"),
            Medal("torch7", "campfire", Tier.RARE, "Две недели света", "Факел горит 14 дней", "Мотыльки уже выучили ваше расписание.", "torch", 14f, unit = "дн."),
            Medal("torch30", "sun", Tier.EPIC, "Два месяца света", "Факел горит 60 дней", "Подземелье требует шторы.", "torch", 60f, unit = "дн."),
            Medal("guard1", "crossed-swords", Tier.RARE, "Словом, а не мечом", "Победить первого стража", "Он ожидал меч. Вы принесли перевод.", "guards", 1f, unit = "стражей"),
            Medal("guard5", "trophy-cup", Tier.EPIC, "Грозный собеседник", "Победить 5 стражей", "Стражи передают друг другу ваш портрет.", "guards", 5f, unit = "стражей"),
            Medal("guard20", "minotaur", Tier.LEGEND, "Вас узнают по шагам", "Победить 20 стражей", "Двери открываются раньше, чем вы успеваете постучать.", "guards", 20f, unit = "стражей"),
            Medal("story1", "bookmark", Tier.RARE, "Знаете, чем кончилось", "Дочитать историю до конца", "Теперь можно портить удовольствие другим.", "stories", 1f, unit = "историй"),
            Medal("story6", "bookshelf", Tier.EPIC, "Полдюжины концовок", "Дочитать 6 историй", "Половина из них даже счастливые.", "stories", 6f, unit = "историй"),
            Medal("whole1", "spell-book", Tier.LEGEND, "Целиком, без сокращений", "Дочитать одну из книг целиком", "Десятки серий. А вы просто хотели узнать, что дальше.", "whole", 1f),
            Medal("finds30", "locked-chest", Tier.EPIC, "Хомяк-коллекционер", "Собрать 30 разных находок", "Ни одна из них не нужна. Все прекрасны.", "finds", 30f, unit = "находок"),
            Medal("gold1", "crystal-ball", Tier.EPIC, "Золотая рама", "Найти одну вещь четыре раза", "Теперь она смотрит на остальных свысока.", "gold", 1f),
            Medal("findsall", "holy-grail", Tier.LEGEND, "Опись закончена", "Собрать все находки", "Смотритель снял шляпу. Под ней оказалась ещё одна.", "finds", com.brahmadeo.supertonic.tts.read.LootCatalog.ALL.size.toFloat(), unit = "находок"),
            Medal("legend1", "cut-diamond", Tier.LEGEND, "Повезло", "Найти легендарную вещь", "Смотритель проверил дважды. Всё честно.", "legend", 1f))),
        Series("clock", "Циферблат", "Когда вы читаете", MedalShape.STAR, 0xFF2D5FA8.toInt(), listOf(
            Medal("c8", "alarm-clock", Tier.COMMON, "Восемь делений", "Читать в 8 разных часов суток", "Собирайте циферблат: каждый час — отдельное деление.", "hours", 8f, unit = "часов"),
            Medal("c16", "clock-tower", Tier.RARE, "Две трети суток", "Читать в 16 разных часов суток", "Остались ночь и совесть.", "hours", 16f, unit = "часов"),
            Medal("c24", "clockwork", Tier.LEGEND, "Вокруг циферблата", "Читать в каждый из 24 часов суток", "Все деления собраны. Даже четыре утра.", "hours", 24f, unit = "часов"),
            Medal("day100", "stars-stack", Tier.RARE, "Запойный день", "100 минут чтения за один день", "Ужин остыл. Оно того стоило.", "bestday", 100f, unit = MIN),
            Medal("day240", "sofa", Tier.EPIC, "Диван принял форму", "4 часа чтения за один день", "Археологи найдут вмятину и всё поймут.", "bestday", 240f, unit = MIN),
            Medal("days100", "calendar", Tier.EPIC, "Сто вечеров", "100 дней с книгой, не обязательно подряд", "Пропуски не считаются. Возвращения — считаются.", "days", 100f, unit = "дн."))),
        Series("dates", "Календарь", "Можно получить только в свой день", MedalShape.CREST, 0xFF9C2F4F.toInt(), listOf(
            Medal("ny", "party-popper", Tier.EPIC, "Под бой курантов", "Читать 31 декабря или 1 января", "Оливье, мандарины и ещё одна глава.", "f:ny", 1f),
            Medal("love", "rose", Tier.RARE, "Роман с книгой", "Читать 14 февраля", "Она не опаздывает и не забывает цветы.", "f:love", 1f),
            Medal("leap", "rabbit", Tier.LEGEND, "День, которого нет", "Читать 29 февраля", "Бывает раз в четыре года. Вы успели.", "f:leap", 1f),
            Medal("bookday", "burning-book", Tier.RARE, "День книги", "Читать 23 апреля", "Всемирный день книги и заодно день английского языка.", "f:bookday", 1f),
            Medal("longday", "sunrise", Tier.RARE, "Самый длинный день", "Читать 21 июня", "Света хватит на лишнюю главу.", "f:longday", 1f),
            Medal("school", "school-bag", Tier.RARE, "Первый звонок", "Читать 1 сентября", "Без линейки, букетов и домашнего задания.", "f:school", 1f),
            Medal("friday", "cat", Tier.EPIC, "Пятница, 13-е", "Читать в пятницу 13-го", "Кошка перешла дорогу, вы перешли на следующую главу.", "f:friday", 1f),
            Medal("halloween", "pumpkin-lantern", Tier.RARE, "Не смотри назад", "Читать 31 октября", "За спиной никого. Наверное.", "f:halloween", 1f),
            Medal("longnight", "snowflake-2", Tier.RARE, "Самая длинная ночь", "Читать 21 декабря", "Лучшая ночь в году для толстой книги.", "f:longnight", 1f))),
        Series("secret", "Тайны", "Условие откроется вместе с медалью", MedalShape.ROUND, 0xFF3A2A5E.toInt(), listOf(
            Medal("s333", "evil-moon", Tier.LEGEND, "3:33", "Книга звучала ровно в 3:33 ночи", "Вы это слышали? Нет, не диктора.", "f:s333", 1f, true),
            Medal("s42", "ringed-planet", Tier.EPIC, "Главный ответ", "День ровно с 42 минутами чтения", "Осталось вспомнить вопрос.", "f:s42", 1f, true),
            Medal("onemin", "hourglass", Tier.RARE, "Одна минута, ага", "Начать с «одной минуты» и остаться на полчаса", "Самая длинная минута в вашей жизни.", "f:onemin", 1f, true),
            Medal("prodigal", "mummy-head", Tier.RARE, "Блудный читатель", "Вернуться к чтению после 30 дней тишины", "Книга не обиделась. Она ждала.", "f:prodigal", 1f, true),
            Medal("breath", "wine-glass", Tier.LEGEND, "Залпом", "Дочитать книгу от часа и длиннее в тот же день, когда начали", "Закусывать не стали.", "f:breath", 1f, true),
            Medal("juggle", "juggler", Tier.EPIC, "Жонглёр", "Слушать 3 разные книги за один день", "Главное — не перепутать, кто убийца.", "f:juggle", 1f, true),
            Medal("echo", "sound-waves", Tier.RARE, "Эхо", "Повторить одну фразу 10 раз подряд", "Эхо… эхо… эхо…", "f:echo", 1f, true),
            Medal("midnight", "candle-light", Tier.RARE, "Из вчера в завтра", "Читать через полночь без остановки", "Начали сегодня, закончили завтра. За один присест.", "f:midnight", 1f, true),
            Medal("lastcall", "stopwatch", Tier.EPIC, "За минуту до тыквы", "Выполнить цель дня после 23:30", "Карета почти превратилась. Но нет.", "f:lastcall", 1f, true))),
        Series("crown", "Корона", "Коллекция самой коллекции", MedalShape.GEM, 0xFF2B6E4F.toInt(), listOf(
            Medal("m10", "cut-diamond", Tier.COMMON, "Коллекционер", "Собрать 10 медалей", "Коробка из-под обуви уже мала.", "medals", 10f, unit = "медалей"),
            Medal("m50", "treasure-map", Tier.RARE, "Охотник за редкостями", "Собрать 50 медалей", "Вы читаете условия мелким шрифтом.", "medals", 50f, unit = "медалей"),
            Medal("m150", "dragon-head", Tier.LEGEND, "Дракон на сокровищах", "Собрать 150 медалей", "Спать на них неудобно, зато красиво.", "medals", 150f, unit = "медалей"),
            Medal("p1", "laurels-trophy", Tier.EPIC, "Первая платина", "Собрать все медали одной книги", "Книга прочитана до последней запятой.", "plat", 1f, unit = "платин"),
            Medal("p5", "trophy-cup", Tier.LEGEND, "Платиновая полка", "Собрать все медали пяти книг", "Музей уже звонил. Просит одолжить.", "plat", 5f, unit = "платин")))
    )

    val globalById: Map<String, Medal> = GLOBAL.flatMap { it.medals }.associateBy { it.id }
    fun seriesOf(id: String): Series? = GLOBAL.firstOrNull { s -> s.medals.any { it.id == id } }

    // ------------------------------------------------------------------ a book's own set

    /** A step of the story: its title and the line under it. */
    class Step(val title: String, val line: String)
    /** [steps]: six — the beginning, a quarter, the middle, two thirds, near the end, the end. */
    class Pack(val keys: List<String>, val genre: Genre, val steps: List<Step>)

    private fun st(vararg p: String) = p.map { Step(it.substringBefore(" | "), it.substringAfter(" | ")) }

    private val STORY: Map<Genre, List<Step>> = mapOf(
        Genre.HORROR to st("Скрипнула дверь | Ещё можно было не входить.", "Свет мигнул | Это проводка. Точно проводка.",
            "Назад дороги нет | Ровно столько же, сколько вперёд.", "Не оборачивайся | Оно любит, когда смотрят.",
            "До рассвета немного | Продержитесь ещё чуть-чуть.", "Пережил ночь | И даже свет не включали. Почти."),
        Genre.FANTASY to st("За калитку | Дома было спокойнее, но там не было драконов.", "Первый перевал | Сапоги разношены, карта помята.",
            "Середина карты | Дальше картограф рисовал чудовищ.", "Тёмный лес | Короткая дорога, говорили они.",
            "У последних ворот | Меч наготове, припасы кончились.", "Песнь о вас | Барды уже врут про ваш рост."),
        Genre.SCIFI to st("Отрыв | Земля осталась в зеркале заднего вида.", "Выход на орбиту | Невесомость — это когда не замечаешь страниц.",
            "Точка невозврата | Топлива хватит только вперёд.", "Сигнал получен | Кто-то ответил. Лучше бы нет.",
            "Стыковка | Медленно, плавно, не дыша.", "Посадка | Экипаж цел, мозг расширен."),
        Genre.DETECTIVE to st("Место преступления | Ничего не трогать руками.", "Первая улика | Мелочь, на которую все махнули.",
            "Все под подозрением | Даже кошка.", "Алиби трещит | Кто-то врёт, и вы почти знаете кто.",
            "Всех в гостиную | Сейчас будет монолог.", "Дело закрыто | Вы догадались раньше. Скажем всем именно так."),
        Genre.ROMANCE to st("Случайная встреча | Случайностей на первой странице не бывает.", "Бабочки | Те самые, в животе.",
            "Всё сложно | Поговорили бы — книга вышла бы вдвое короче.", "Письмо без ответа | Ну напиши ты первым!",
            "Под дождём | Самые важные слова почему-то говорят без зонта.", "Вместе до титров | Платок можно убрать."),
        Genre.LITRPG to st("Обучение пройдено | Подсказки больше не всплывают.", "Первый босс | Полоска здоровья тоже ваша.",
            "Точка сохранения | Половина пути. Загрузиться нельзя.", "Редкий лут | Выпадает только дочитавшим досюда.",
            "Комната с боссом | Подозрительно много аптечек у двери.", "Прохождение 100 % | Новая игра+ ждёт на полке."),
        Genre.ADVENTURE to st("Отдать швартовы | Берег машет платком.", "Попутный ветер | Главы летят сами.",
            "Экватор | Нептун поздравляет и просит не останавливаться.", "Шторм | Держитесь за книгу.",
            "Земля! | Впередсмотрящий не соврал.", "Бросить якорь | Сокровищем была дорога. И сокровище тоже."),
        Genre.BUSINESS to st("Повестка дня | Кофе налит, блокнот открыт.", "Первый вывод | Уже можно вставить в разговор.",
            "Половина плана | В отличие от большинства планов — выполнена.", "На полях тесно | Мысли не помещаются.",
            "Подводя итоги | Осталось самое короткое.", "Внедрено | Не просто прочитано."),
        Genre.TALE to st("Жили-были | И вы теперь с ними.", "За тридевять земель | Клубочек катится, вы за ним.",
            "Развилка у камня | Прямо пойдёшь — книгу дочитаешь.", "В самой чаще | Избушка уже видна.",
            "Утро вечера мудренее | А до конца всего ничего.", "И я там был | Мёд-пиво пил, главы слушал."),
        Genre.NOVEL to st("Знакомство | Ещё на «вы».", "Втянулся | Обещали одну главу — вышло как всегда.",
            "Экватор | Прочитано столько же, сколько осталось.", "Уже не чужие | Вы бы узнали их голос в толпе.",
            "Финишная прямая | И жаль, и не оторваться.", "А говорили — не осилит! | Кто говорил — тем привет.")
    )

    val PACKS: List<Pack> = listOf(
        Pack(listOf("dracula", "дракула"), Genre.HORROR, st("Гость графа | Ужин превосходный. Хозяин не ест.", "Чемодан с землёй | Странный багаж для переезда.",
            "Чеснок на подоконнике | Выглядит глупо. Работает.", "Без отражения | Зеркало честнее людей.",
            "Наперегонки с закатом | Лошади устали, солнце — нет.", "Кол из осины | Можно снова открывать окно.")),
        Pack(listOf("dungeon crawler carl", "карл в подземелье", "подземелье карла"), Genre.LITRPG, st("Без штанов в подземелье | Дресс-код оказался не самым строгим.", "Её Величество Кошка | Главный герой здесь не вы. И не Карл.",
            "Этаж пройден | Зрителям понравилось. Это пугает.", "Коробка с сюрпризом | Открывать в безопасной комнате.",
            "Ноги босые, дух крепкий | Обувь так и не нашлась.", "Звезда эфира | Галактика требует следующий сезон.")),
        Pack(listOf("beauty and the beast", "красавица и чудовище"), Genre.TALE, st("Одна роза | Очень дорогая, как выяснится.", "Замок без хозяина | Ужин накрыт. Кем?",
            "Библиотека в подарок | Вот это я понимаю — ухаживания.", "Не такой уж зверь | Просто давно не стригся.",
            "Последний лепесток | Скорее!", "Расколдовано | Дело было не во внешности.")),
        Pack(listOf("sherlock", "шерлок", "baskerville", "баскервил"), Genre.DETECTIVE, st("Стук на Бейкер-стрит | Клиент ещё не сел, а о нём уже всё известно.", "Грязь на ботинке | И по ней виден весь город.",
            "Скрипка в три ночи | Соседи терпят. Преступники — нет.", "Собака, которая молчала | Самая громкая улика.",
            "Кэб, быстрее! | Туман сгущается, развязка тоже.", "Это же очевидно | Теперь — да.")),
        Pack(listOf("alice in wonderland", "alice's adventures", "алиса в стране", "алиса в зазеркалье"), Genre.TALE, st("Вниз по норе | Падать дольше, чем обычно падают.", "Опоздун с часами | Он спешит, а вы успеваете.",
            "Чай без конца | Чашек много, ответов нет.", "Улыбка без кота | Наоборот было бы скучнее.",
            "Партия во фламинго | Правила придумывают по ходу.", "Проснулась | А книга в руках настоящая.")),
        Pack(listOf("frankenstein", "франкенштейн"), Genre.HORROR, st("Лёд и письмо | Странный пассажир на краю света.", "Искра | Хороший учёный остановился бы здесь.",
            "Оно открыло глаза | И первым делом увидело вас.", "Имени не дали | С этого всё и началось.",
            "По следам на снегу | Кто кого преследует?", "Кто чудовище | Вопрос с подвохом.")),
        Pack(listOf("treasure island", "остров сокровищ"), Genre.ADVENTURE, st("Старый сундук | Пахнет солью и неприятностями.", "Карта с крестом | Крест большой, проблем больше.",
            "Бочка из-под яблок | Иногда полезно проголодаться.", "Чёрная метка | Почта у пиратов работает отлично.",
            "Скелет показывает дорогу | Хоть кто-то её знает.", "Пятнадцать человек | А дочитали вы.")),
        Pack(listOf("pride and prejudice", "гордость и предубеждение"), Genre.ROMANCE, st("Богатый холостяк | Соседи уже всё решили за него.", "Не настолько хороша | Он пожалеет об этих словах.",
            "Худшее предложение | Руку и сердце — с перечнем недостатков.", "Письмо на рассвете | Перечитать дважды.",
            "Прогулка в Пемберли | Дом красивый. И хозяин ничего.", "Без гордости и предубеждений | Мама счастлива.")),
        Pack(listOf("gatsby", "гэтсби"), Genre.NOVEL, st("Зелёный огонёк | На том берегу кто-то не спит.", "Без приглашения | Сюда с ними и не ходят.",
            "Дождь из рубашек | Самая дорогая истерика.", "Жёлтая машина | Слишком заметная.",
            "Пустой бассейн | Лето закончилось.", "Против течения | И всё-таки вперёд.")),
        Pack(listOf("мастер и маргарита", "master and margarita"), Genre.NOVEL, st("Разговор на Патриарших | С незнакомцами не говорить.", "Нехорошая квартира | Жилплощадь с характером.",
            "Сеанс с разоблачением | Разоблачили в основном зрителей.", "Крем и метла | Соседи снизу в шоке.",
            "Бал до утра | Колено болит, спина прямая.", "Покой | Рукопись дочитана.")),
        Pack(listOf("преступление и наказание", "crime and punishment"), Genre.NOVEL, st("Каморка | Потолок низкий, мысли высокие.", "Тринадцать ступенек | Дальше считать страшно.",
            "Жар | Не от погоды.", "Вежливый следователь | Он всё знает. И не торопится.",
            "Перекрёсток | Сказать вслух труднее, чем сделать.", "С чистой страницы | Наказание позади.")),
        Pack(listOf("harry potter", "гарри поттер"), Genre.FANTASY, st("Письмо с совой | Почта доставлена, каминов хватило.", "Поезд с тайной платформы | Разбег и не зажмуриваться.",
            "Лестницы с характером | Опоздали по уважительной причине.", "После отбоя | Кто-то шуршит мантией.",
            "Запретная дверь | Разумеется, вы вошли.", "Кубок ваш | Баллы за дочитывание."))
    )

    fun packFor(title: String): Pack? {
        val t = title.lowercase()
        return PACKS.firstOrNull { p -> p.keys.any { k -> Regex("(?<!\\p{L})" + Regex.escape(k)).containsMatchIn(t) } }
    }

    private val STEP_ID = listOf("act1", "act2", "half", "act4", "almost", "done")
    private val STEP_AT = listOf(0.15f, 0.3f, 0.5f, 0.7f, 0.9f, 1f)
    private val STEP_TIER = listOf(Tier.COMMON, Tier.COMMON, Tier.RARE, Tier.RARE, Tier.EPIC, Tier.LEGEND)
    private val STEP_ICON: Map<Genre, List<String>> = mapOf(
        Genre.HORROR to listOf("castle", "coffin", "wolf-howl", "ghost", "evil-moon", "heart-stake"),
        Genre.FANTASY to listOf("walking-boot", "treasure-map", "dragon-head", "fairy-wand", "castle", "crown"),
        Genre.SCIFI to listOf("rocket", "ringed-planet", "atom", "radar-dish", "spaceship", "alien-stare"),
        Genre.DETECTIVE to listOf("magnifying-glass", "footsteps", "puzzle", "one-eyed", "pistol-gun", "scales"),
        Genre.ROMANCE to listOf("rose", "butterfly", "broken-heart", "envelope", "umbrella", "diamond-ring"),
        Genre.LITRPG to listOf("dungeon-gate", "minotaur", "save", "locked-chest", "perspective-dice-six-faces-random", "trophy-cup"),
        Genre.ADVENTURE to listOf("ship-bow", "compass", "sun", "lightning-tree", "lighthouse", "anchor"),
        Genre.BUSINESS to listOf("coffee-cup", "light-bulb", "chart", "notebook", "briefcase", "graduate-cap"),
        Genre.TALE to listOf("open-book", "rabbit", "crossroad", "castle", "fairy", "crown"),
        Genre.NOVEL to listOf("open-book", "bookmarklet", "mountaintop", "drama-masks", "checkered-flag", "graduate-cap"))

    /** Two medals only this kind of book has. */
    private fun genreOwn(g: Genre, m: Int): List<Medal> {
        // (a short book asks for less: never more than about a third of it)
        fun min(want: Int) = want.coerceAtMost((m / 3).coerceAtLeast(3)).toFloat()
        fun mm(v: Float) = "${v.toInt()} мин"
        return when (g) {
            Genre.HORROR -> { val a = min(30); val b = min(40); listOf(
                Medal("g1", "candle-light", Tier.EPIC, "Не выключай свет", "Слушать эту книгу ночью (23:00–5:00) ${mm(a)}", "Одеяло защищает от всего. Проверено.", "night", a, unit = MIN),
                Medal("g2", "ghost", Tier.RARE, "Кто там?", "Слушать эту книгу ${mm(b)} не отрываясь", "Пошевелиться всё равно было страшно.", "sit", b, unit = MIN)) }
            Genre.FANTASY -> { val b = min(45); listOf(
                Medal("g1", "campfire", Tier.RARE, "Привал у костра", "Возвращаться к книге в 5 разных дней", "Отряд каждый вечер ждёт рассказчика.", "days", 5f, unit = "дн."),
                Medal("g2", "dragon-head", Tier.EPIC, "Верхом на драконе", "Слушать эту книгу ${mm(b)} не отрываясь", "Слезать на полной скорости не советуют.", "sit", b, unit = MIN)) }
            Genre.SCIFI -> { val a = min(30); val b = min(45); listOf(
                Medal("g1", "ringed-planet", Tier.RARE, "Ночная вахта", "Слушать эту книгу ночью (23:00–5:00) ${mm(a)}", "Экипаж спит. Корабль ведёте вы.", "night", a, unit = MIN),
                Medal("g2", "rocket", Tier.EPIC, "Автопилот", "Слушать эту книгу ${mm(b)} не отрываясь", "Руки свободны, голова в космосе.", "sit", b, unit = MIN)) }
            Genre.DETECTIVE -> { val a = min(30); listOf(
                Medal("g1", "magnifying-glass", Tier.EPIC, "Материалы дела", "Оставить 3 заметки к фразам книги", "Подозреваемый, мотив, странная кошка.", "notes", 3f, unit = "заметок"),
                Medal("g2", "top-hat", Tier.RARE, "Бессонница сыщика", "Слушать эту книгу ночью (23:00–5:00) ${mm(a)}", "Убийца тоже не спит.", "night", a, unit = MIN)) }
            Genre.ROMANCE -> { val a = min(20); val b = min(40); listOf(
                Medal("g1", "coffee-cup", Tier.RARE, "Утро вдвоём", "Слушать эту книгу утром (5:00–10:00) ${mm(a)}", "Она говорит, вы молчите. Идеально.", "morning", a, unit = MIN),
                Medal("g2", "crowned-heart", Tier.EPIC, "Ну ещё пять минуточек", "Слушать эту книгу ${mm(b)} не отрываясь", "Пять, ага.", "sit", b, unit = MIN)) }
            Genre.LITRPG -> { val b = min(60); listOf(
                Medal("g1", "scroll-quill", Tier.RARE, "Ежедневный квест", "Возвращаться к книге в 7 разных дней", "Награда выдаётся за упрямство.", "days", 7f, unit = "дн."),
                Medal("g2", "crossed-swords", Tier.EPIC, "Рейд", "Слушать эту книгу ${mm(b)} не отрываясь", "Пауза во время рейда — позор на весь сервер.", "sit", b, unit = MIN)) }
            Genre.ADVENTURE -> { val a = min(60); listOf(
                Medal("g1", "pirate-flag", Tier.RARE, "Увольнительная на берег", "Слушать эту книгу в выходные ${mm(a)}", "Суббота, гамак, абордаж.", "weekend", a, unit = MIN),
                Medal("g2", "wave-crest", Tier.EPIC, "Полный вперёд", "Возвращаться к книге в 7 разных дней", "Семь дней в море и ни одного бунта.", "days", 7f, unit = "дн.")) }
            Genre.BUSINESS -> { val a = min(30); listOf(
                Medal("g1", "notebook", Tier.EPIC, "Конспект", "Сохранить 10 фраз из книги", "Книга стоила своих денег.", "phrases", 10f, unit = "фраз"),
                Medal("g2", "coffee-cup", Tier.RARE, "Утренняя планёрка", "Слушать эту книгу утром (5:00–10:00) ${mm(a)}", "Участники: вы и автор. Опоздавших нет.", "morning", a, unit = MIN)) }
            Genre.TALE -> { val a = min(15); listOf(
                Medal("g1", "night-sleep", Tier.RARE, "Сказка на ночь", "Слушать эту книгу вечером (20:00–24:00) ${mm(a)}", "Взрослым тоже положено.", "evening", a, unit = MIN),
                Medal("g2", "fairy", Tier.EPIC, "Расскажи ещё раз", "Возвращаться к книге в 3 разных дня", "Конец известен, но ведь хорошо же.", "days", 3f, unit = "дн.")) }
            Genre.NOVEL -> { val a = min(60); val b = min(40); listOf(
                Medal("g1", "teapot", Tier.RARE, "Воскресный роман", "Слушать эту книгу в выходные ${mm(a)}", "Плед, чай, никаких планов.", "weekend", a, unit = MIN),
                Medal("g2", "candle-holder", Tier.EPIC, "При свечах", "Слушать эту книгу ${mm(b)} не отрываясь", "Воск закончился раньше главы.", "sit", b, unit = MIN)) }
        }
    }

    private fun short(t: String) = t.replace(Regex("\\s+"), " ").trim().let { if (it.length <= 42) it else it.take(41).trimEnd() + "…" }

    /** The set of the book [title]. [info] null — the book is not looked through yet: the common part only. */
    fun book(title: String, info: BookTraits?): List<Medal> {
        val pack = packFor(title)
        val genre = pack?.genre ?: info?.genre ?: Genre.NOVEL
        val steps = pack?.steps ?: STORY.getValue(genre)
        val icons = STEP_ICON.getValue(genre)
        val m = info?.minutes ?: 300
        val out = ArrayList<Medal>()
        for (i in 0 until 6) {
            var at = STEP_AT[i]
            var how = when (i) { 2 -> "Дойти до середины книги"; 4 -> "Прочитать 90 % книги"; 5 -> "Дочитать книгу до конца"; else -> "Прочитать ${(at * 100).toInt()} % книги" }
            // a real chapter of the book near the place: «Дойти до главы …»
            if (i == 0 || i == 1 || i == 3) info?.chapters?.filter { it.second.isNotBlank() && it.first > 0.02f && Math.abs(it.first - STEP_AT[i]) <= 0.07f }
                ?.minByOrNull { Math.abs(it.first - STEP_AT[i]) }?.let { ch -> at = ch.first; how = "Дойти до «${short(ch.second)}»" }
            out += Medal(STEP_ID[i], icons[i], STEP_TIER[i], steps[i].title, how, steps[i].line, if (i == 5) "done" else "share", if (i == 5) 1f else at)
        }
        // the names met in it
        info?.names?.takeIf { it.size >= 3 }?.let { n ->
            out += Medal("cast", "three-friends", Tier.RARE, "Вся труппа", "Встретить в книге: " + n.joinToString(", ") { it.first },
                "Теперь вы знакомы. Кое с кем — зря.", "names", n.size.toFloat(), unit = "имён")
        }
        out += genreOwn(genre, m)
        out += Medal("first", "bookmark", Tier.COMMON, "Привет, книга!", "Первые 5 минут с этой книгой", "Обложка больше не чужая.", "min", 5f.coerceAtMost((m / 2).coerceAtLeast(1).toFloat()), unit = MIN)
        // the words (an English book: they are what it is read for)
        out += Medal("word1", "sprout", Tier.COMMON, "Первая находка", "Сохранить первое слово из книги", "Маленькое, но уже ваше.", "words", 1f, unit = "слов")
        out += Medal("word10", "squirrel", Tier.RARE, "Белка-запасливка", "Сохранить 10 слов из книги", "На зиму хватит. На весну — посмотрим.", "words", 10f, unit = "слов")
        if (m >= 60) out += Medal("word50", "vacuum-cleaner", Tier.EPIC, "Пылесос словаря", "Сохранить 50 слов из книги", "Страницы стали заметно чище.", "words", 50f, unit = "слов")
        out += Medal("learn5", "brain", Tier.EPIC, "Унёс с собой", "Выучить в карточках 5 слов из этой книги", "Книга закроется, слова останутся.", "learnt", 5f, unit = "слов")
        info?.own?.takeIf { it.size >= 8 }?.let { w ->
            out += Medal("own", "spell-book", Tier.EPIC, "Словарь этого мира", "Сохранить 5 особых слов книги из этих: " + w.joinToString(", "),
                "В других книгах их почти не встретишь.", "own", 5f, unit = "слов")
        }
        // the listener's own marks
        out += Medal("quote5", "parrot-head", Tier.RARE, "Цитатник", "Сохранить 5 фраз", "Теперь можно вставлять в разговор к месту. И нет.", "phrases", 5f, unit = "фраз")
        out += Medal("note", "quill-ink", Tier.RARE, "Философ", "Написать заметку к фразе", "Автор бы оценил. Или обиделся.", "notes", 1f)
        // when and how much
        out += Medal("owl", "owl", Tier.RARE, "Сова", "Слушать эту книгу после полуночи", "Завтра рано вставать? Не слышали.", "f:owl", 1f)
        out += Medal("lark", "rooster", Tier.RARE, "Жаворонок", "Слушать эту книгу с 5 до 7 утра", "Петух спросил у вас, который час.", "f:lark", 1f)
        if (m >= 80) out += Medal("binge", "popcorn", Tier.RARE, "Ещё одну главу…", "Час с этой книгой за один день", "Последнюю. Честно. Ну ещё одну.", "day", 60f, unit = MIN)
        if (m >= 300) out += Medal("binge3", "sofa", Tier.EPIC, "Диван победил", "3 часа с этой книгой за один день", "Сопротивление было бесполезно.", "day", 180f, unit = MIN)
        if (m >= 60) out += Medal("loyal", "diamond-ring", Tier.EPIC, "Верность", "5 дней подряд с этой книгой", "Другие книги смотрят с завистью.", "run", 5f, unit = "дн.")
        if (m >= 300) out += Medal("hours3", "running-shoe", Tier.RARE, "Марафонец", "3 часа с этой книгой всего", "Второе дыхание уже открылось.", "min", 180f, unit = MIN)
        return out
    }

    /** Not part of the platinum (it takes leaving the book for a week): shown once earned. */
    val BACK = Medal("back", "mummy-head", Tier.EPIC, "Восставший из пыли", "Вернуться к книге после недели перерыва", "Закладка на месте. Паутину стряхнули.", "f:back", 1f, secret = true)
    val PLATINUM = Medal("plat", "laurels-trophy", Tier.PLATINUM, "Платина", "Собрать все медали этой книги", "Больше эта книга от вас ничего не скрывает.", "all", 1f)

    /** The colour of a book's medals when it has no cover. */
    fun genreColor(g: Genre): Int = when (g) {
        Genre.HORROR -> 0xFF7A1F2B; Genre.FANTASY -> 0xFF2F6B45; Genre.SCIFI -> 0xFF23508F; Genre.DETECTIVE -> 0xFF4A4458
        Genre.ROMANCE -> 0xFFA83E62; Genre.LITRPG -> 0xFF7A3FA0; Genre.ADVENTURE -> 0xFF1E6F86; Genre.BUSINESS -> 0xFF3F5B6B
        Genre.TALE -> 0xFF8C5A9E; Genre.NOVEL -> 0xFF6B4F35
    }.toInt()

    // ------------------------------------------------------------------ the collector's rank

    private val RANKS = listOf(0 to "Случайный прохожий", 50 to "Читатель с закладкой", 150 to "Завсегдатай", 400 to "Искатель",
        800 to "Знаток", 1500 to "Книжный волк", 3000 to "Мастер коллекции", 6000 to "Легенда библиотеки")
    class Rank(val title: String, val from: Int, val next: Int?, val nextTitle: String?)
    fun rank(points: Int): Rank {
        val i = RANKS.indexOfLast { points >= it.first }.coerceAtLeast(0)
        return Rank(RANKS[i].second, RANKS[i].first, RANKS.getOrNull(i + 1)?.first, RANKS.getOrNull(i + 1)?.second)
    }

    /** The dates of «Календарь» and of the clock's secrets true at this moment. */
    fun flagsAt(t: java.time.LocalDateTime): Set<String> {
        val out = HashSet<String>()
        val md = t.monthValue * 100 + t.dayOfMonth
        when (md) {
            1231, 101 -> out += "ny"; 214 -> out += "love"; 229 -> out += "leap"; 423 -> out += "bookday"; 621 -> out += "longday"
            901 -> out += "school"; 1031 -> out += "halloween"; 1221 -> out += "longnight"
        }
        if (t.dayOfMonth == 13 && t.dayOfWeek == java.time.DayOfWeek.FRIDAY) out += "friday"
        if (t.hour == 3 && t.minute == 33) out += "s333"
        return out
    }

    /** The nearest date of «Календарь» not earned yet, and in how many days it comes. */
    fun nextDate(today: java.time.LocalDate, got: Set<String>): Pair<Medal, Int>? {
        val dates = GLOBAL.first { it.id == "dates" }.medals.filter { it.id !in got }.map { it.id }.toSet()
        for (d in 0..366) for (f in flagsAt(today.plusDays(d.toLong()).atTime(12, 0))) if (f in dates) return globalById.getValue(f) to d
        return null
    }

    /**
     * How far of the book is counted: the place saved may jump (the contents, a search), the count follows it only
     * as fast as one can read: four times the voice's pace. Reading by eye counts too: the clock is a wall clock.
     */
    fun credit(had: Float, place: Float, chars: Int, passedMs: Long): Float {
        if (place <= had) return had
        val perMin = 850f * 4 / chars.coerceAtLeast(1)
        return minOf(place, had + perMin * (passedMs / 60_000f).coerceAtLeast(0f))
    }
}
