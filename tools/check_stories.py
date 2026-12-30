"""Проверка историй для раздела «Читать»: формат, подсказки, соответствие уровню.

    python tools/check_stories.py [имя]
    python tools/check_stories.py --count      посчитать серии и слова и записать в начало файлов

Для каждой серии: сколько слов, какая доля знакома читателю этого уровня (без подсказок) и какие трудные слова без подсказки.
Посчитанное заранее (строки episodes, words, count) нужно, чтобы зал открывался сразу, не читая все истории целиком.

История с выбором: «! вопрос», «+ ответ | метка | что вышло», а строка «[метка] …», «[!метка] …», «[a&!b] …» звучит, только если выбрано так.
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/assets/read"
KNOWN = {"A1": 1100, "A2": 2000, "B1": 3500, "B2": 5500}
WORD = re.compile(r"[A-Za-z]+(?:['’][A-Za-z]+)*")


def ranks():
    out = {}
    for n, line in enumerate(open(ROOT / "ranks.txt", encoding="utf8"), 1):
        for w in line.split():
            out.setdefault(w, n)
    return out


def rank(r, w):
    w = w.lower().replace("’", "'")
    if w.endswith("'s") and w[:-2] in r:
        return r[w[:-2]]
    if w in r:
        return r[w]
    for e in ("'s", "'ll", "'re", "'ve", "'d", "n't", "'m", "'"):
        if w.endswith(e) and w[: -len(e)] in r:
            return r[w[: -len(e)]]
    if w in ("can't", "won't", "shan't", "o'clock"):
        return 50
    return 99999


def parse(p):
    head, eps = {}, []
    for line in p.read_text(encoding="utf8").splitlines():
        line = line.strip()
        if not line:
            continue
        if line.startswith("# "):
            eps.append({"title": line[2:], "text": [], "q": None, "hook": "", "gloss": {}, "ask": "", "ways": [], "lines": [], "hooks": []})
        elif not eps:
            k, v = line.split(":", 1)
            head[k] = v.strip()
        elif line.startswith("? "):
            eps[-1]["q"] = [x.strip() for x in line[2:].split("|")]
        elif line.startswith("> "):
            eps[-1]["hooks"].append(cond(line[2:]))
        elif line.startswith("! "):
            eps[-1]["ask"] = line[2:]
        elif line.startswith("+ "):
            eps[-1]["ways"].append([x.strip() for x in line[2:].split("|")])
        elif line.startswith("~ "):
            for g in line[2:].split(";"):
                k, v = g.split(":", 1)
                eps[-1]["gloss"][k.strip().lower()] = v.strip()
        else:
            eps[-1]["lines"].append(cond(line))
    # как история идёт, если всегда выбирать первое: по этому пути считаются слова
    way = set()
    for e in eps:
        e["text"] = [t for c, t in e["lines"] if goes(c, way)]
        e["hook"] = next((t for c, t in reversed(e["hooks"]) if goes(c, way | {w[1] for w in e["ways"][:1]})), "")
        way |= {w[1] for w in e["ways"][:1] if len(w) > 1}
    return head, eps


def cond(line):
    m = re.match(r"\[([^\]]+)\]\s*(.*)", line)
    return (m.group(1), m.group(2)) if m else ("", line)


def goes(c, way):
    return all((x[1:] not in way) if x.startswith("!") else x in way for x in c.split("&")) if c else True


def paths(eps):
    """Все пути по истории: какие метки набраны к каждой серии."""
    ways = [frozenset()]
    out = []
    for e in eps:
        out.append(ways)
        if e["ways"]:
            ways = [w | {x[1]} for w in ways for x in e["ways"]]
    return out


def count():
    from make_books import mix       # тот же счёт, что и Words.mix в приложении
    for p in sorted((ROOT / "stories").glob("*.txt")):
        _, eps = parse(p)
        words = sum(len(WORD.findall("\n".join(e["text"]).replace("*", ""))) for e in eps)
        total, n = mix("\n".join("\n".join(e["text"]).replace("*", "") for e in eps))
        lines = [x for x in p.read_text(encoding="utf8").split("\n") if not re.match(r"(episodes|words|count): ", x)]
        i = next(k for k, x in enumerate(lines) if x.startswith("relic:")) + 1
        lines[i:i] = [f"episodes: {len(eps)}", f"words: {words}", f"count: {total};{','.join(map(str, n))}"]
        p.write_text("\n".join(lines), encoding="utf8", newline="\n")
        print(p.stem, len(eps), words)


# ошибки, которые в этих историях уже были: настоящее вместо прошедшего, «How long are you here?», «an» и «a»
SLIPS = [re.compile(x) for x in (
    r"\b[Hh]ow long (am|are|is) (I|you|he|she|it|we|they|these|those|the)\b", r"\b[Hh]ow do(es)? (you|he|she|they) (come|get) here\b",
    r"\bheard that (he|she|somebody|someone|they|it) \w+(ed|ing)\b", r"\b[Ww]hen is that\?", r"\bfor \w+ (years|months|weeks|days) \w+ (do|does) not\b",
    r"\b(got|came) so far\.", r"\bago\b[^.!?\"]{0,60}\b(walk|walks|goes|comes|runs|falls|opens|finds|takes|sees|says)\b", r"\ba [aeio][a-z]+\b(?<!a one)(?<!a once)",
    r"\bmade (one|two|a) steps?\b", r"\bstood the (same )?words?\b", r"\bin the picture stood\b")]


def main():
    if "--count" in sys.argv:
        return count()
    r = ranks()
    bad = 0
    sizes = [0, 0, 0]
    for p in sorted((ROOT / "stories").glob("*.txt")):
        if len(sys.argv) > 1 and sys.argv[1] not in p.stem:
            continue
        head, eps = parse(p)
        for k in ("title", "ru", "level", "kind", "by", "icon", "color", "about", "relic"):
            if not head.get(k):
                print(p.stem, "нет поля", k); bad += 1
        lim = KNOWN[head["level"]]
        print(f"\n== {p.stem} {head['level']} «{head['ru']}», серий {len(eps)}, слов {sum(len(WORD.findall(' '.join(e['text']))) for e in eps)}")
        for n, e in enumerate(eps, 1):
            text = "\n".join(e["text"])
            all_ways = " ".join([t for _, t in e["lines"] + e["hooks"]] + [e["ask"]] + [x for w in e["ways"] for x in w])
            low = " " + re.sub(r"[^a-z']+", " ", (all_ways + " " + " ".join(e["q"] or [])).lower().replace("’", "'").replace(" '", " ")) + " "
            glossed = set()
            for g in e["gloss"]:
                for part in g.split(","):
                    q = " " + re.sub(r"[^a-z']+", " ", part.strip()) + " "
                    if q not in low:
                        print(f"   серия {n}: подсказки «{part.strip()}» нет в тексте"); bad += 1
                    glossed |= set(q.split())
            if e["ways"]:
                if not e["ask"] or len(e["ways"]) < 2 or any(len(w) != 3 for w in e["ways"]) or not e["hook"] or not e["gloss"] or e["q"]:
                    print(f"   серия {n}: выбор записан не целиком"); bad += 1
            elif not e["q"] or len(e["q"]) != 4 or not e["hook"] or not e["gloss"]:
                print(f"   серия {n}: не хватает вопроса, крючка или подсказок"); bad += 1
            else:
                # верный ответ не должен выделяться длиной
                right, wrong = len(e["q"][1]), [len(x) for x in e["q"][2:]]
                sizes[0 if right <= 0.75 * min(wrong) else 2 if right >= 1.25 * max(wrong) else 1] += 1
            known = {x[1] for y in eps[: n if e["ways"] else n - 1] for x in y["ways"]}
            for c, _ in e["lines"] + e["hooks"]:
                for x in c.split("&") if c else []:
                    if x.lstrip("!") not in known:
                        print(f"   серия {n}: метки «{x}» никто не ставит"); bad += 1
            for way in paths(eps)[n - 1]:
                k = len(WORD.findall(" ".join(t for c, t in e["lines"] if goes(c, way))))
                if not 120 <= k <= 900:
                    print(f"   серия {n}: {k} слов на пути {sorted(way)}"); bad += 1
            for line in [t for _, t in e["lines"] + e["hooks"]] + [x for w in e["ways"] for x in (w[0], w[2])] + (e["q"] or [])[:1]:
                for x in SLIPS:
                    if m := x.search(line):
                        print(f"   серия {n}: похоже на ошибку «{m.group()}»: {line[:90]}"); bad += 1
            names = {m.group().lower() for m in re.finditer(r"(?<=[a-z,;] )[A-Z][a-z’']+", text)}
            names |= {w + "'s" for w in names}
            words = [w.lower().replace("’", "'") for w in WORD.findall(text)]
            hard = [w for w in words if rank(r, w) > lim and w not in names]
            free = sorted({w for w in hard if w not in glossed}, key=lambda w: -rank(r, w))
            print(f"  {n:2} {len(words):4} слов, знакомо {100 - 100 * len(hard) / len(words):4.1f}%  без подсказки: {' '.join(f'{w}({min(rank(r, w), 20000)})' for w in free)}")
    print(f"\nверный ответ заметно короче остальных: {sizes[0]}, вровень: {sizes[1]}, заметно длиннее: {sizes[2]}")
    print("ошибок:", bad)


if __name__ == "__main__":
    main()
