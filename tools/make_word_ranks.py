"""Частотный список для «Читать»: какие слова человек, скорее всего, знает при словаре в N слов.

    python tools/make_word_ranks.py words.txt        # words.txt — английские слова, по одному в строке (что считать словом)

Строка = слово-основа и его формы, самые частые сверху. Частоты — wordfreq (CC BY-SA 4.0), формы — таблицы spaCy (MIT).
"""
import pathlib
import sys

import spacy
from wordfreq import word_frequency

ROOT = pathlib.Path(__file__).resolve().parent.parent
SHORT = "a i am an as at be by do go he hi if in is it me my no of oh ok on or so to up us we ah ha hm".split()
# что таблицы сводят не туда
OWN = set("""this that these those his her hers its our their them him us me my your she they we you being during morning evening
nothing something anything everything thing king ring spring string wedding building feeling meaning ceiling left last less
least most more best worst rather outer inner upper late lately hardly only early family reply july ugly lonely lovely friendly
likely silly holy belly jelly fly apply supply multiply rely bless press dress glass grass class mass pass news series species
means always perhaps yes thus bus gas does boss loss miss kiss cross across address business illness darkness witness princess
actress mistress united states glasses clothes stairs thanks trousers scissors jeans anybody everybody nobody number""".split())


def main(path: str) -> None:
    words = {w.strip().lower() for w in open(path, encoding="utf8") if w.strip()} | set(SHORT)
    lem = spacy.load("en_core_web_sm", exclude=["parser", "ner"]).get_pipe("lemmatizer").lookups
    exc, index, rules = (lem.get_table(t) for t in ("lemma_exc", "lemma_index", "lemma_rules"))

    def bases(w: str) -> set[str]:
        if w in OWN or len(w) < 3 and w not in ("am", "is"):
            return {w}
        out = set()
        for pos in ("verb", "noun", "adj", "adv"):
            hit = exc.get(pos, {}).get(w)
            if hit:
                out.update(hit)
                continue
            for old, new in rules.get(pos, []):
                if w.endswith(old):
                    b = w[: len(w) - len(old)] + new
                    if len(b) > 2 and b in words and b in index.get(pos, {}):
                        out.add(b)
        if w.endswith("ly") and len(w) > 5:          # quickly → quick
            for b in (w[:-2], w[:-3] + "y" if w.endswith("ily") else "", w[:-2] + "le"):
                if b in words and b in index.get("adj", {}):
                    out.add(b)
        out.discard("")
        return {b for b in out if b in words} or {w}

    freq = lambda w: word_frequency(w, "en")
    family: dict[str, list[str]] = {}
    for w in words:
        b = max(bases(w), key=lambda x: (freq(x), x))
        for _ in range(3):                                # «lives» → «live»: до самой основы
            n = max(bases(b), key=lambda x: (freq(x), x))
            if n == b or freq(n) < freq(b) * 0.2:
                break
            b = n
        family.setdefault(b, []).append(w)
    total = {b: sum(freq(w) for w in ws) for b, ws in family.items()}
    order = sorted(family, key=lambda b: (-total[b], b))
    # простые бытовые слова в статьях редки, но учат их первыми: каждое поднимается до своего места
    place = {b: n for n, b in enumerate(order)}
    root = {w: b for b, ws in family.items() for w in ws}
    for line in open(ROOT / "tools/basic_words.txt", encoding="utf8"):
        if not line.strip() or line.startswith("#"):
            continue
        at, *ws = line.split()
        for w in ws:
            b = root.get(w)
            if b is None:
                b = w; family[b] = [w]; place[b] = 10 ** 6
            place[b] = min(place[b], int(at) - 0.5)
    order = sorted(family, key=lambda b: (place[b], -total.get(b, 0), b))
    out = ROOT / "app/src/main/assets/read/ranks.txt"
    out.parent.mkdir(parents=True, exist_ok=True)
    with open(out, "w", encoding="utf8", newline="\n") as f:
        for b in order[:15000]:
            f.write(" ".join([b] + sorted(w for w in family[b] if w != b)) + "\n")
    print(len(order), "основ;", out.stat().st_size // 1024, "КБ")


if __name__ == "__main__":
    main(sys.argv[1])
