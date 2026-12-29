"""Добавить рисунки game-icons.net (CC BY 3.0) в assets/ach/icons.txt: только M, L, Q, C и Z с целыми числами.

    python tools/add_icons.py <папка с репозиторием game-icons> имя имя …
"""
import pathlib
import re
import sys

from svgelements import Arc, Close, CubicBezier, Line, Matrix, Move, Path, QuadraticBezier

FILE = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/assets/ach/icons.txt"


def simple(d: str) -> str:
    out = []
    p = lambda *q: " ".join(str(round(v)) for z in q for v in (z.x, z.y))
    for s in Path(d):
        if isinstance(s, Move):
            out.append("M" + p(s.end))
        elif isinstance(s, Close):
            out.append("Z")
        elif isinstance(s, Line):
            out.append("L" + p(s.end))
        elif isinstance(s, QuadraticBezier):
            out.append("Q" + p(s.control, s.end))
        elif isinstance(s, CubicBezier):
            out.append("C" + p(s.control1, s.control2, s.end))
        elif isinstance(s, Arc):
            for c in s.as_cubic_curves():
                out.append("C" + p(c.control1, c.control2, c.end))
    return " ".join(out)


def main() -> None:
    root, names = pathlib.Path(sys.argv[1]), sys.argv[2:]
    have = dict(l.rstrip("\n").split("\t", 1) for l in open(FILE, encoding="utf8") if "\t" in l)
    for n in names:
        if n in have:
            continue
        f = next(root.glob(f"*/{n}.svg"), None)
        if f is None:
            sys.exit(f"нет рисунка {n}")
        ds = [d for d in re.findall(r'<path[^>]*?\sd="([^"]+)"', f.read_text()) if not d.startswith(("M0 0h512v512H0z", "M0 0h512v512H0Z"))]
        have[n] = " ".join(simple(d) for d in ds)
        print(n, f.parent.name, len(have[n]))
    with open(FILE, "w", encoding="utf8", newline="\n") as o:
        for n in sorted(have):
            o.write(f"{n}\t{have[n]}\n")


if __name__ == "__main__":
    main()
