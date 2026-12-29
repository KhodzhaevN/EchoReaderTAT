"""Проверка историй для раздела «Читать»: формат, подсказки, соответствие уровню.

    python tools/check_stories.py [имя]

Для каждой серии: сколько слов, какая доля знакома читателю этого уровня (без подсказок) и какие трудные слова без подсказки.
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
            eps.append({"title": line[2:], "text": [], "q": None, "hook": "", "gloss": {}})
        elif not eps:
            k, v = line.split(":", 1)
            head[k] = v.strip()
        elif line.startswith("? "):
            eps[-1]["q"] = [x.strip() for x in line[2:].split("|")]
        elif line.startswith("> "):
            eps[-1]["hook"] = line[2:]
        elif line.startswith("~ "):
            for g in line[2:].split(";"):
                k, v = g.split(":", 1)
                eps[-1]["gloss"][k.strip().lower()] = v.strip()
        else:
            eps[-1]["text"].append(line)
    return head, eps


def main():
    r = ranks()
    bad = 0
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
            low = " " + re.sub(r"[^a-z']+", " ", (text + " " + e["hook"] + " " + " ".join(e["q"] or [])).lower().replace("’", "'").replace(" '", " ")) + " "
            glossed = set()
            for g in e["gloss"]:
                for part in g.split(","):
                    q = " " + re.sub(r"[^a-z']+", " ", part.strip()) + " "
                    if q not in low:
                        print(f"   серия {n}: подсказки «{part.strip()}» нет в тексте"); bad += 1
                    glossed |= set(q.split())
            if not e["q"] or len(e["q"]) != 4 or not e["hook"] or not e["gloss"]:
                print(f"   серия {n}: не хватает вопроса, крючка или подсказок"); bad += 1
            names = {m.group().lower() for m in re.finditer(r"(?<=[a-z,;] )[A-Z][a-z’']+", text)}
            names |= {w + "'s" for w in names}
            words = [w.lower().replace("’", "'") for w in WORD.findall(text)]
            hard = [w for w in words if rank(r, w) > lim and w not in names]
            free = sorted({w for w in hard if w not in glossed}, key=lambda w: -rank(r, w))
            print(f"  {n:2} {len(words):4} слов, знакомо {100 - 100 * len(hard) / len(words):4.1f}%  без подсказки: {' '.join(f'{w}({min(rank(r, w), 20000)})' for w in free)}")
    print("\nошибок:", bad)


if __name__ == "__main__":
    main()
