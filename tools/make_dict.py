"""Словарь для раздела «Читать» и для слов в плеере: assets/read/dict.txt.

    python tools/make_dict.py <en-ru-enwiktionary.txt> [pos.json]

Источник: English Wiktionary в выгрузке User:Matthias_Buchmeier (https://github.com/open-dsl-dict/wiktionary-dict),
лицензия CC BY-SA 3.0. Правки руками — tools/dict_fix.txt («слово|часть речи:перевод, перевод;другой смысл|…»), они важнее.

Строка словаря: слово TAB транскрипция TAB n:банк;берег, брег|v:класть в банк TAB «1» у слов с одним ясным значением (их спрашивает Смотритель)
Части речи: n v a d p r t c i m x h (h — выражение). Смыслы — через «;», слова одного смысла — через запятую, главный смысл первый.
pos.json — как часто слово бывает какой частью речи в настоящих книгах: от этого зависит, что идёт первым.
"""
import collections
import json
import pathlib
import re
import sys

from wordfreq import zipf_frequency

HERE = pathlib.Path(__file__).resolve().parent
OUT = HERE.parent / "app/src/main/assets/read/dict.txt"
LINE = re.compile(r"^(?P<w>[^{]+?) \{(?P<pos>[^}]*)\}(?: \{[^}]*\})* ?(?P<ipa>/[^/]+/)?(?P<rest>.*?) ::(?P<tr>.*)$")
POS = {"n": "n", "v": "v", "adj": "a", "adv": "d", "prep": "p", "pron": "r", "conj": "c", "interj": "i", "num": "m", "det": "t", "determiner": "t",
       "particle": "x", "phrase": "h", "proverb": "h", "article": "t", "contraction": "x", "idiom": "h", "n p": "n"}
RARE = re.compile(r"\b(nautical|baseball|cricket|heraldr|chess|card game|golf|botany|zoology|anatom|mineral|geolog|astronom|archaic|obsolete|dated|vulgar|slang|"
                  r"mathematics|physics|chemi|computing|grammar|linguistic|taxonom|genus|species|music(al)?|military|typograph|billiard|poker|football|rugby|"
                  r"heroin|cocaine|drug|marijuana|penis|vagina|sexual|intercourse|breasts?|prostitut|derogatory|offensive|ethnic)", re.I)
BAD = re.compile(r"\[(?:[^\]]*(?:vulgar|slang|obscene|offensive|derogatory|archaic|obsolete|dated|rare)[^\]]*)\]", re.I)
STOP_HEADS = re.compile(r"^(the|an?|to|one's) ")


RUDE = re.compile(r"(^|[^а-я])(вы|за|от|до|на|у|по|про|съ|об|недо|разъ|въ|объ|подъ|долбо)?ъ?[её]б|ху[йеёяи]|пизд|бляд|блят|мудак|мудил|мудозв|гондон|дроч|залуп|целк|трахат|трахн|шлюх|говн|жоп|засран|сран|сучк|педик|пидор", re.I)


def clean(tr: str):
    """«доставать {impf} /…/, достать {pf} [note]» → список слов."""
    out = []
    tr = BAD.sub("¤", tr)
    tr = re.sub(r"\{[^}]*\}|\[[^\]]*\]|\([^)]*\)", " ", tr)
    tr = re.sub(r"/[^/]*/", " ", tr)
    for part in tr.split(","):
        if "¤" in part or re.search(r"[A-Za-z;+=]", part):
            continue
        p = re.sub(r"[^А-Яа-яЁё0-9 \-]", "", part.replace("\u2011", "-"))
        p = re.sub(r"\s+", " ", p).strip(" -")
        if len(p) < 1 or not re.search(r"[А-Яа-яЁё]", p) or len(p) > 34 or p.count(" ") > 3 or RUDE.search(p):
            continue
        if len(p) == 1 and p.lower() not in "авикосуя":
            continue
        if p not in out:
            out.append(p)
    return out


def main() -> None:
    src = pathlib.Path(sys.argv[1])
    stat = json.load(open(sys.argv[2])) if len(sys.argv) > 2 else {"pos": {}, "phr": {}}
    raw = collections.defaultdict(list)          # слово -> [(pos, ipa, смысл, переводы)]
    see = {}
    for line in open(src, encoding="utf8"):
        m = LINE.match(line.rstrip("\n"))
        if not m:
            continue
        w = m["w"].strip().replace("’", "'")
        pos = POS.get(m["pos"].strip())
        if not pos or not re.fullmatch(r"[A-Za-z][A-Za-z' -]*[A-Za-z.]|[AI]", w) or w.count(" ") > 4:
            continue
        if w[0].isupper() and " " in w or re.search(r"[a-z][A-Z]|^[A-Z]{2}", w):
            continue
        key = w.lower()
        gloss = m["rest"]
        to = re.search(r"SEE: (.+?)\s*$", gloss)
        tr = clean(m["tr"])
        if tr:
            raw[key].append((pos, (m["ipa"] or "").strip("/"), gloss, tr))
        elif to:
            see.setdefault(key, []).append((pos, to[1].strip().lower(), (m["ipa"] or "").strip("/")))
    for w, refs in see.items():                    # «см. …»: значения берутся оттуда, если своих нет
        for pos, to, ipa in refs:
            if any(x[0] == pos for x in raw.get(w, [])):
                continue
            for x in [y for y in raw.get(to, []) if y[0] == pos][:1]:
                raw[w].append((pos, ipa, "see", x[3]))
    out = {}
    for w, items in raw.items():
        ipa = next((x[1] for x in items if x[1]), "")
        by = collections.defaultdict(list)
        for pos, ip, gloss, tr in items:
            by[pos].append((ip, gloss, tr))
        have = stat["pos"].get(w, {})
        total = sum(have.values())
        rows = []
        for pos, senses in by.items():
            common = collections.Counter(t for _, _, tr in senses for t in tr)
            scored = []
            for n, (ip, gloss, tr) in enumerate(senses):
                z = max(zipf_frequency(t, "ru") if " " not in t else 2.4 for t in tr)
                s = 2.2 * bool(ip) + 0.9 * (max(common[t] for t in tr) - 1) + 0.2 * min(4, len(tr)) + 0.75 * (z - 4) - 2.2 * bool(RARE.search(gloss)) - 0.001 * n
                scored.append((-s, tr))
            scored.sort(key=lambda x: x[0])
            seen, best = set(), []
            for s, tr in scored:
                t = [x for x in tr if x not in seen]
                if not t or len(best) >= 5 or (best and -s < -3):
                    continue
                seen.update(tr)
                best.append(", ".join(t[:4]))
            share = have.get(pos, 0) / total if total else 0
            rows.append((-(share * 10 + min(len(senses), 6) * 0.1 + (pos == "h") * 0.05), pos, best))
        rows.sort(key=lambda x: x[0])
        # часть речи, которой слово в книгах почти не бывает, — в конец; пустые убираем
        out[w] = (ipa, [(p, b) for _, p, b in rows if b][:4])
    fix = HERE / "dict_fix.txt"
    if fix.exists():
        for line in open(fix, encoding="utf8"):
            line = line.strip()
            if not line or line.startswith("#"):
                continue
            w, *parts = line.split("|")
            new = [(p.split(":", 1)[0], [x.strip() for x in p.split(":", 1)[1].split(";")]) for p in parts]
            old = out.get(w, ("", []))
            # «n:-» — этой части речи у слова нет
            out[w] = (old[0], [(p, b) for p, b in new if b != ["-"]] + [(p, b) for p, b in old[1] if p not in {q for q, _ in new}])
    rows = []
    for w in sorted(out):
        ipa, senses = out[w]
        if not senses or (STOP_HEADS.match(w) and w not in ("a few", "a little", "a lot", "a bit", "a lot of", "the same")):
            continue
        ipa = re.sub(r"[()ˑ͡]", "", ipa).replace("ɹ", "r").replace("ɫ", "l")
        have = {k: v for k, v in stat["pos"].get(w, {}).items() if k != "x"}
        first, top = senses[0][1][0].split(", ")[0], max(have.values(), default=0)
        clear = (" " not in w and senses[0][0] in "nva" and sum(have.values()) >= 4 and top >= 0.8 * sum(have.values()) and have.get(senses[0][0], 0) == top
                 and sum(len(b) for _, b in senses) <= 4 and " " not in first and 3 <= len(first) <= 16 and zipf_frequency(first, "ru") >= 3.1)
        rows.append(f"{w}\t{ipa}\t" + "|".join(p + ":" + ";".join(b) for p, b in senses) + ("\t1" if clear else ""))
    OUT.write_text("\n".join(rows) + "\n", encoding="utf8")
    print("ясных слов:", sum(r.endswith("\t1") for r in rows))
    print("слов и выражений:", len(rows), "из них выражений:", sum(" " in r.split("\t")[0] for r in rows), "КБ:", OUT.stat().st_size // 1024)


if __name__ == "__main__":
    main()
