"""Целые книги для раздела «Читать»: из открытых изданий Standard Ebooks в assets/read/books/<имя>.txt.

    python tools/make_books.py <папка, где лежат репозитории standardebooks>

Берутся только книги, чьи авторы и переводчики умерли до 1956 года (срок охраны вышел и там, где он 70 лет после смерти).
Редкие слова заменяются простыми по tools/simple_words.txt. Глава режется на серии там же, где режет приложение (read/Episodes.kt).
"""
import html
import pathlib
import re
import sys

HERE = pathlib.Path(__file__).resolve().parent
READ = HERE.parent / "app/src/main/assets/read"
WORD = re.compile(r"[A-Za-z]+(?:['’][A-Za-z]+)*")
MIN, AIM, MAX = 1100, 1900, 2900

BOOKS = [
    dict(id="oz", src="l-frank-baum_the-wonderful-wizard-of-oz", level="B1", title="The Wonderful Wizard of Oz", ru="Удивительный волшебник из страны Оз", kind="Сказочное путешествие",
         by="Л. Фрэнк Баум, 1900", icon="tornado", color="2F7D4F", about="Ураган уносит дом вместе с девочкой и собакой в страну, где чучело мечтает поумнеть, а волшебник никого к себе не пускает.",
         relic="spectacles | The Green Glasses | Зелёные очки | В них любой город изумрудный."),
    dict(id="alice", src="lewis-carroll_alices-adventures-in-wonderland", level="B2", title="Alice's Adventures in Wonderland", ru="Алиса в Стране чудес", kind="Абсурд и игра слов",
         by="Льюис Кэрролл, 1865", icon="rabbit-head", color="3E6FA3", about="Кролик в жилете опаздывает, а вы падаете за ним в нору. Дальше логика устроена иначе.",
         relic="teapot | A Cup of Endless Tea | Чашка бесконечного чая | Всегда шесть часов. Чай не остывает из принципа."),
    dict(id="railway", src="e-nesbit_the-railway-children", level="B2", title="The Railway Children", ru="Дети железной дороги", kind="Тёплая история",
         by="Эдит Несбит, 1906", icon="steam-locomotive", color="8A3B2A", about="Отец внезапно уехал, и никто не говорит куда. Дети переезжают в дом у железной дороги и машут поездам.",
         relic="hand-bandage | A Red Flag Made of a Petticoat | Красный флаг из нижней юбки | Остановил поезд. Настоящий."),
    dict(id="sherlock", src="arthur-conan-doyle_the-adventures-of-sherlock-holmes", level="B2", title="The Adventures of Sherlock Holmes", ru="Приключения Шерлока Холмса", kind="Детективы, двенадцать дел",
         by="Артур Конан Дойл, 1892", icon="magnifying-glass", color="5A4632", about="Рыжих нанимают на работу за то, что они рыжие, а голубой камень находят в рождественском гусе. Двенадцать дел, каждое на несколько вечеров.",
         relic="magnifying-glass | The Second Look | Второй взгляд | Первый видел то же самое, но не заметил.",
         order="a-scandal-in-bohemia the-redheaded-league a-case-of-identity the-boscombe-valley-mystery the-five-orange-pips the-man-with-the-twisted-lip the-adventure-of-the-blue-carbuncle "
               "the-adventure-of-the-speckled-band the-adventure-of-the-engineers-thumb the-adventure-of-the-noble-bachelor the-adventure-of-the-beryl-coronet the-adventure-of-the-copper-beeches".split()),
    dict(id="hound", src="arthur-conan-doyle_the-hound-of-the-baskervilles", level="B2", title="The Hound of the Baskervilles", ru="Собака Баскервилей, целиком", kind="Детектив с болотом",
         by="Артур Конан Дойл, 1902", icon="hound", color="2B3A42", about="Роман целиком. На болотах нашли тело хозяина поместья, а рядом следы огромной собаки.",
         relic="wolf-howl | A Howl from the Moor | Вой с болот | Ночью лучше не отвечать."),
    dict(id="zenda", src="anthony-hope_the-prisoner-of-zenda", level="B2", title="The Prisoner of Zenda", ru="Пленник Зенды", kind="Приключения с двойником",
         by="Энтони Хоуп, 1894", icon="crown", color="7A2E3A", about="Англичанин как две капли воды похож на короля. В ночь перед коронацией короля похищают, и отступать уже некуда.",
         relic="mirror-mirror | Somebody Else's Face | Чужое лицо | Сидит как родное. Снимать жалко."),
    dict(id="phantom", src="gaston-leroux_the-phantom-of-the-opera_alexander-teixeira-de-mattos", level="B2", title="The Phantom of the Opera", ru="Призрак Оперы", kind="Готический роман",
         by="Гастон Леру, 1910", icon="duality-mask", color="4A1F2B", about="У Парижской оперы есть призрак. Он требует жалованье и пятую ложу, а молодая певица слышит его голос из стены.",
         relic="rose | Box Five, Reserved | Ложа номер пять, занято | Кресло тёплое. В зале никого."),
    dict(id="boat", src="jerome-k-jerome_three-men-in-a-boat", level="B2", title="Three Men in a Boat", ru="Трое в лодке, не считая собаки", kind="Юмор",
         by="Джером К. Джером, 1889", icon="sailboat", color="2E6E8E", about="Трое друзей решили, что переутомились, и поплыли отдыхать по Темзе. Собака была против с самого начала.",
         relic="opened-food-can | The Tin That Won | Банка, которая победила | Ананасы внутри. Открывалка дома."),
    dict(id="worlds", src="h-g-wells_the-war-of-the-worlds", level="C1", title="The War of the Worlds", ru="Война миров", kind="Фантастика",
         by="Герберт Уэллс, 1898", icon="alien-stare", color="7B3F1D", about="В поле под Лондоном упал огромный цилиндр. Через сутки крышка начинает отвинчиваться изнутри.",
         relic="virus | A Very Small Winner | Очень маленький победитель | Без микроскопа не видно. Медаль тоже."),
]
SKIP = re.compile(r"(colophon|titlepage|imprint|introduction|uncopyright|dedication|preface|epigraph|endnotes|foreword|loi|toc|book-\d+)")

# ------------------------------------------------------------------ слова попроще

SIMPLE = dict(l.strip().split("=", 1) for l in open(HERE / "simple_words.txt", encoding="utf8") if "=" in l and not l.startswith("#"))
# прошедшее время и причастие у простого слова разные: «had commenced» — begun, «he commenced» — began
PAST = {"commenced": ("began", "begun"), "beheld": ("saw", "seen"), "perceived": ("saw", "seen"), "discerned": ("saw", "seen"), "proceeded": ("went on", "gone on"),
        "concealed": ("hid", "hidden"), "flung": ("threw", "thrown"), "hurled": ("threw", "thrown"), "devoured": ("ate", "eaten"), "bestowed": ("gave", "given")}
AFTER_AUX = re.compile(r"(?:\b(?:is|are|was|were|be|been|being|has|have|had|having|got|lay|stood|sat)|['’](?:ve|d|re|s|m))(?:\s+(?:not|never|ever|just|already|even|so|also|all|still|quite|been|now|then|once|half|\w+ly))*\s+$", re.I)


def past(m):
    before = m.string[:m.start()]
    p2 = AFTER_AUX.search(before) or re.search(r"\w+ly $", before) and m[0].lower() == "concealed" or re.match(r" (?:by|beneath|under|behind|among|from|in|on|upon)\b", m.string[m.end():]) and m[0].lower() == "concealed"
    return PAST[m[0].lower()][1 if p2 else 0]


RULES = [
    (r"\bbade (him|her|them|me|us|you) (good-?bye|good night|good morning|good day|farewell|adieu)\b", r"said goodbye to \1"),
    (r"\bbade (him|her|them|me|us) ([a-z]+)\b", r"told \1 to \2"),
    (r"\b(was|were) (?:obliged|compelled) to (?!you|him|her|them|me|us|the)", r"had to "),
    (r"\bam (?:obliged|compelled) to (?!you|him|her|them|me|us|the)", "have to "),
    (r"\b(?:is) (?:obliged|compelled) to (?!you|him|her|them|me|us|the)", "has to "),
    (r"\bbeen (?:obliged|compelled) to (?!you|him|her|them|me|us|the)", "had to "),
    (r"\bbe (?:obliged|compelled) to (?!you|him|her|them|me|us|the)", "have to "),
    (r"\bseated (?:himself|herself|myself|itself|themselves|ourselves)\b", "sat down"),
    (r"\bseat (?:yourself|yourselves)\b", "sit down"),
    (r"\b(was|were) seated\b", r"\1 sitting"),
    (r"\buttered (an?)\b", r"gave \1"), (r"\buttered\b", "said"), (r"\butter (an?|the|another) (word|sound|syllable)", r"say \1 \2"), (r"\butter\b", "complete"), (r"\buttering\b", "saying"),
    (r"\bhad ceased to be\b", "was no longer"), (r"\b(?:has|have) ceased to be\b", "is no longer"), (r"(?<!has )(?<!had )(?<!have )\bceased to be\b", "was no longer"),
    (r"\bproceeded to (?=[a-z])(?!the\b|a\b|an\b|his\b|her\b|my\b|our\b|their\b|its\b|where\b)", "began to "), (r"\bceased(?! to)\b", "stopped"), (r"\bcease(?! to)\b", "stop"),
    (r"\b(?:" + "|".join(PAST) + r")\b", past), (r"\bconceal\b", "hide"), (r"\bconcealing\b", "hiding"),
    (r"\boccurred to (?=(?:me|him|her|us|them|you|my|his|anyone|one|Holmes)\b)", "came to "), (r"\boccur to (?=(?:me|him|her|us|them|you|my|his|anyone|one)\b)", "come to "),
    (r"\b(my|his|her|their|our|a) former (?=[a-z])", r"\1 old "), (r"\bcomposed of\b", "made of"),
    (r"\ba fortnight\b", "two weeks"), (r"\bthis fortnight\b", "these two weeks"), (r"\bfortnight\b", "two weeks"),
    (r"\bsufficiently ([a-z]+)\b", r"\1 enough"),
    (r"\b(resolved|determined) to\b", "decided to"), (r"\bresolve to\b", "decide to"),
    (r"\bcontrived to\b", "managed to"), (r"\battempted to\b", "tried to"),
    (r"\bin the midst of\b", "in the middle of"), (r"\bin our midst\b", "among us"), (r"\bfrom time to time\b", "sometimes"),
    (r"\ba good deal\b", "a lot"), (r"\ba great deal\b", "a lot"),
    (r"\bfell upon\b", "fell on"), (r"\blooked upon\b", "looked at"), (r"\bupon my word\b", "really"),
    (r"\bmy dear fellow\b", "my dear friend"),
]
RULES = [(re.compile(a, re.I), b) for a, b in RULES]
ONE = re.compile(r"(?<![\w-])(?:(an?) )?(" + "|".join(sorted(map(re.escape, SIMPLE), key=len, reverse=True)) + r")\b(?!['’][a-z]|-)", re.I)


def article(a: str, word: str) -> str:
    v = re.match(r"(hour|honest|heir)", word) or re.match(r"[aeiou]", word) and not re.match(r"(uni[^nm]|use|eu|one|once)", word)
    r = "an" if v else "a"
    return r.capitalize() if a[0].isupper() else r


def simple(t: str) -> str:
    def cap(old, new):
        return new[0].upper() + new[1:] if old[0].isupper() else new

    def one(m):
        a, w = m[1], m[2]
        new = SIMPLE.get(w.lower())
        if w.lower() in ("occur", "occurs") and t_now[0][m.end():].startswith(" to "):          # «прийти в голову»
            return m[0]
        # слово с большой буквы внутри фразы — имя или титул
        if w[0].isupper() and m.start(2) > 0 and re.search(r"[a-z,;] $", t_now[0][:m.start(2)]):
            return m[0]
        new = cap(w, new)
        if not a:
            return new
        if new.lower() in ("enough", "many", "clothes", "at once", "very angry", "news", "sick people", "a little", "well enough"):
            return m[0]
        return f"{article(a, new.lower())} {new}"

    for a, b in RULES:
        t = a.sub(lambda m, b=b: cap(m[0], m.expand(b) if isinstance(b, str) else b(m)), t)
    t_now = [t]
    return ONE.sub(one, t)


# ------------------------------------------------------------------ главы

def chapter(f: pathlib.Path):
    s = f.read_text(encoding="utf8")
    s = s[s.index("<body"):]
    s = re.sub(r"<a\b[^>]*epub:type=\"noteref\"[^>]*>.*?</a>", "", s, flags=re.S)
    head = re.search(r"<(hgroup|header)\b.*?</\1>|<h[1-6]\b.*?</h[1-6]>", s, re.S)
    title = ""
    if head:
        t = re.search(r"<(?:p|h\d)[^>]*epub:type=\"[^\"]*title[^\"]*\"[^>]*>(.*?)</(?:p|h\d)>", head[0], re.S)
        title = plain(t[1] if t else (head[0] if "ordinal" not in head[0] else ""))
        s = s[:head.start()] + s[head.end():]
    s = re.sub(r"<br\s*/?>", " ", s)
    s = re.sub(r"<(p|li|blockquote|h[1-6]|tr|div|section|dd|dt)\b[^>]*>", "\n", s)
    paras = [plain(p) for p in s.split("\n")]
    return title, [p for p in paras if WORD.search(p)]


def plain(s: str) -> str:
    s = html.unescape(re.sub(r"<[^>]+>", "", s))
    return re.sub(r"\s+", " ", s.replace("\u2060", "").replace("\ufeff", "").replace("\u00a0", " ").replace("\u200a", "").replace("\u202f", " ")).strip()


# ------------------------------------------------------------------ серии: как в Episodes.kt

def hook(t, a, end):
    e = end
    while e > a and t[e - 1].isspace(): e -= 1
    if e <= a: return -5
    q = e
    while q > a and t[q - 1] in "\"”’'»)": q -= 1
    start = max(t.rfind("\n", 0, e), a)
    n = e - start
    c = t[q - 1]
    s = {"?": 1.6, "!": 1.1, "…": 1.4, ".": 0.4, ":": -2, ",": -2}.get(c, 0)
    if t[max(0, q - 3):q] == "...": s = 1.4
    return s + (0.7 if 8 <= n <= 90 else 0)


def split(t):
    out, at, n = [], 0, len(t.rstrip())
    while at < n:
        if n - at <= MAX:
            out.append((at, n)); break
        best, score, i = -1, -1e9, t.find("\n", at + MIN)
        while 0 <= i <= at + MAX:
            s = hook(t, at, i) - abs(i - at - AIM) / 900 - (3 if n - i < MIN else 0)
            if s > score: score, best = s, i
            i = t.find("\n", i + 1)
        if best < 0:
            m = re.compile(r"[.!?][”’\"']?\s").search(t, at + AIM, at + MAX)
            best = m.end() if m else t.find(" ", at + AIM)
        out.append((at, best)); at = best
        while at < n and t[at].isspace(): at += 1
    return out


# ------------------------------------------------------------------ сколько каких слов: как Words.mix

def ranks():
    at = {}
    for n, l in enumerate((x for x in open(READ / "ranks.txt", encoding="utf8") if x.strip()), 1):
        for w in l.split(): at.setdefault(w, n)
    return at


AT = ranks()
SHORT = {"can't", "won't", "shan't", "ain't", "ma'am", "mr", "mrs", "dr", "st", "etc"}


def rank(w):
    w = w.lower().replace("’", "'").strip("'")
    if w in SHORT: return 50
    if w.endswith("'s") and w[:-2] in AT: return AT[w[:-2]]
    if w in AT: return AT[w]
    for e in ("'ll", "'re", "'ve", "'d", "n't", "'m"):
        if w.endswith(e) and w[:-len(e)] in AT: return AT[w[:-len(e)]]
    return 10 ** 6


def mix(t):
    names, bins, ms = set(), [0] * 141, list(WORD.finditer(t))
    for m in ms:
        v = m[0]
        if v[0].isupper() and v not in names and rank(v) > 700:
            i = m.start() - 1
            while i >= 0 and t[i] in " \"“”‘'(—–-": i -= 1
            if i >= 0 and t[i] not in ".!?…:\n\r": names.add(v)
    total = 0
    for m in ms:
        if m[0] in names: continue
        r = rank(m[0]); total += 1; bins[140 if r == 10 ** 6 else min((r - 1) // 100, 139)] += 1
    return total, bins


def share(total, bins, known):
    k = known // 100
    return (sum(bins[:k]) + (bins[k] * (known % 100) / 100 if k < 140 else 0)) / total


def main():
    root = pathlib.Path(sys.argv[1]); out = READ / "books"; out.mkdir(exist_ok=True)
    for b in BOOKS:
        d = root / b["src"] / "src/epub/text"
        files = [d / (x + ".xhtml") for x in b["order"]] if "order" in b else \
            sorted((f for f in d.glob("*.xhtml") if not SKIP.search(f.name)), key=lambda f: ([0 if "prologue" in f.name else 2 if "epilogue" in f.name else 1] + [int(x) for x in re.findall(r"\d+", f.name)]))
        body, whole, eps, was = [], [], 0, []
        for k, f in enumerate(files, 1):
            title, paras = chapter(f); was += paras
            if not paras:
                continue
            paras = [simple(p) for p in paras]
            t = "\n".join(paras); whole.append(t)
            body.append("# " + (title or f"Chapter {k}"))
            for i, (x, y) in enumerate(split(t)):
                if i: body.append("=")
                body.append(t[x:y].strip()); eps += 1
        text = "\n".join(whole); total, bins = mix(text); n = len(WORD.findall(text)); t0, b0 = mix("\n".join(was))
        head = [f"{k}: {b[k]}" for k in ("title", "ru", "level", "kind", "by", "icon", "color", "about", "relic")]
        head += [f"episodes: {eps}", f"words: {n}", f"mix: {total};" + ",".join(map(str, bins))]
        (out / (b["id"] + ".txt")).write_text("\n".join(head) + "\n\n" + "\n".join(body) + "\n", encoding="utf8")
        print(f"{b['id']:9} {b['level']} глав {len(files):2} серий {eps:4} слов {n:6} | было/стало 2500: {share(t0, b0, 2500) * 100:4.1f}/{share(total, bins, 2500) * 100:4.1f}  "
              f"3500: {share(t0, b0, 3500) * 100:4.1f}/{share(total, bins, 3500) * 100:4.1f}  5000: {share(t0, b0, 5000) * 100:4.1f}/{share(total, bins, 5000) * 100:4.1f}")


if __name__ == "__main__":
    main()
