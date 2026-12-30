"""Каталог бесплатных книг: assets/catalog/books.tsv из исходников Standard Ebooks.

    python tools/make_catalog.py <папка с репозиториями standardebooks> <popular.txt>

Папка: по одному репозиторию на книгу, нужны src/epub/content.opf и src/epub/text. popular.txt — пути книг на сайте, от самых
читаемых. По тексту каждой книги считается, какую долю слов знает читатель с запасом в 500, 1000 … 10000 слов (так же, как в
приложении, read/Words.kt), сколько в ней разговоров, какой длины фразы и нет ли старинного языка.

В каталог не попадают книги, которые в России ещё охраняются: годы смерти авторов и переводчиков — tools/catalog_authors.txt.
"""
import collections
import html
import multiprocessing
import pathlib
import re
import sys

HERE = pathlib.Path(__file__).resolve().parent
ASSETS = HERE.parent / "app/src/main/assets"
WORD = re.compile(r"[A-Za-z]+(?:['’][A-Za-z]+)*")
KNOWN = [500, 1000, 1500, 2000, 2500, 3000, 4000, 5000, 6500, 8000, 10000]
SKIP = re.compile(r"^(colophon|titlepage|halftitlepage|imprint|uncopyright|endnotes|loi|toc|dedication|epigraph|introduction|preface|foreword|translators?-|editors?-|bibliography|glossary|dramatis-personae)")
OLD = {"thee", "thou", "thy", "thine", "hath", "doth", "ye", "art", "wilt", "shalt", "hast", "dost", "wherefore", "ere", "whence", "thence", "hither", "thither", "verily", "nay", "methinks", "saith", "o'er", "e'er", "ne'er", "'tis", "tis", "twas"}
UNKNOWN = 1_000_000
ENDS = ("'ll", "'re", "'ve", "'d", "n't", "'m")
SHORT = {"can't", "won't", "shan't", "ain't", "ma'am", "mr", "mrs", "dr", "st", "etc"}

AT = {}
for n, line in enumerate((ASSETS / "read/ranks.txt").read_text(encoding="utf8").splitlines(), 1):
    for w in line.split(" "):
        AT.setdefault(w, n)


def rank(word):
    w = word.lower().replace("’", "'").strip("'")
    if w in SHORT:
        return 50
    if w.endswith("'s") and w[:-2] in AT:
        return AT[w[:-2]]
    if w in AT:
        return AT[w]
    for e in ENDS:
        if w.endswith(e) and w[: -len(e)] in AT:
            return AT[w[: -len(e)]]
    return UNKNOWN


def meta(opf, name):
    return [html.unescape(x.strip()) for x in re.findall(rf"<meta[^>]*property=\"{name}\"[^>]*>(.*?)</meta>", opf, re.S)]


def people(opf, tag):
    """Имена с их ролями: автор, переводчик."""
    out = []
    for i, n in re.findall(rf"<dc:{tag} id=\"([^\"]+)\">(.*?)</dc:{tag}>", opf, re.S):
        roles = re.findall(rf"<meta property=\"role\" refines=\"#{re.escape(i)}\"[^>]*>(\w+)</meta>", opf)
        out.append((html.unescape(n.strip()), roles))
    return out


BLOCK = re.compile(r"</?(?:p|h[1-6]|li|dt|dd|tr|blockquote|div|section|article|header|hgroup|footer|table|ul|ol|dl|hr|body|tbody|thead)\b[^>]*>|<br\s*/?>")


def paragraphs(x):
    """Абзацы страницы: так же, как их собирает приложение (catalog/PageText.kt). Строка таблицы (реплика пьесы) — один абзац."""
    body = x[x.find("<body"):]
    body = re.sub(r"<a[^>]*epub:type=\"noteref\"[^>]*>.*?</a>|<figure\b.*?</figure>|<(h[1-6]|hgroup)\b.*?</\1>", "", body, flags=re.S)
    body = re.sub(r"</t[dh]>", " ", body.replace("\n", " "))
    lines = re.sub(r"<[^>]+>", "", BLOCK.sub("\n", body)).split("\n")
    return [t for t in (re.sub(r"\s+", " ", html.unescape(t).replace("\u2060", "").replace("\ufeff", "").replace("\u200a", "")).strip() for t in lines) if t]


def inside(t, at):
    """Слово стоит не в начале предложения: большая буква значит имя (read/Words.kt)."""
    i = at - 1
    while i >= 0 and (t[i] == " " or t[i] in "\"“”‘'(—–-"):
        i -= 1
    return i >= 0 and t[i] not in ".!?…:\n\r"


def book(d):
    opf = (d / "src/epub/content.opf").read_text(encoding="utf8")
    path = re.search(r"standardebooks\.org/ebooks/([^<\s\"]+)</dc:identifier>", opf)[1]
    title = html.unescape(re.search(r"<dc:title id=\"title\">(.*?)</dc:title>", opf, re.S)[1].strip())
    authors = [n for n, _ in people(opf, "creator")]
    translators = [n for n, r in people(opf, "contributor") if "trl" in r]
    spine = re.findall(r"<itemref[^>]*idref=\"([^\"]+)\"", opf)
    hrefs = dict((m[1], m[0]) if False else (i, h) for h, i in re.findall(r"<item\b[^>]*?href=\"(text/[^\"]+)\"[^>]*?id=\"([^\"]+)\"", opf))
    if not hrefs:
        hrefs = {i: h for i, h in re.findall(r"<item\b[^>]*?id=\"([^\"]+)\"[^>]*?href=\"(text/[^\"]+)\"", opf)}
    files = [hrefs[s] for s in spine if s in hrefs]
    main = [f for f in files if not SKIP.match(pathlib.Path(f).name)]
    ps = []
    for f in main:
        p = d / "src/epub" / f
        if p.exists():
            ps += paragraphs(p.read_text(encoding="utf8"))
    text = "\n".join(ps)
    names = {m[0] for m in WORD.finditer(text) if m[0][0].isupper() and rank(m[0]) > 700 and inside(text, m.start())}
    count = collections.Counter(w for w in WORD.findall(text) if w not in names)
    total = sum(count.values())
    if total < 1500:
        return None
    ranks = sorted((rank(w), n) for w, n in count.items())
    shares = []
    for k in KNOWN:
        shares.append(round(1000 * sum(n for r, n in ranks if r <= k) / total))
    said = sum(1 for p in ps if p[:1] in "“‘\"") / max(1, len(ps))
    sents = [len(WORD.findall(s)) for s in re.split(r"(?<=[.!?…])[”’\"]?\s+", text)]
    sents = [s for s in sents if s]
    old = 1000 * sum(n for w, n in count.items() if w.lower().replace("’", "'") in OLD) / total
    gut = re.findall(r"gutenberg\.org/(?:ebooks|files|cache/epub)/(\d+)", opf)
    about = (meta(opf, "schema:abstract") or [""])[0]
    # серия, а не список («100 лучших романов»): его пометка — set
    series = [html.unescape(n) for i, n in re.findall(r"<meta id=\"(collection-\d+)\" property=\"belongs-to-collection\">(.*?)</meta>", opf) if re.search(rf"property=\"collection-type\" refines=\"#{i}\">series<", opf)]
    return dict(path=path, title=title, authors=authors, translators=translators, tags=meta(opf, "schema:genre"), words=int((meta(opf, "schema:wordCount") or [total])[0]), shares=shares,
                said=round(100 * said), sent=round(sum(sents) / max(1, len(sents))), old=round(old, 1), gut=gut[0] if gut else "", about=re.sub(r"\s+", " ", re.sub(r"<[^>]+>", "", about)), files=len(main), series=html.unescape(series[0]) if series else "")


def main():
    src, popular = pathlib.Path(sys.argv[1]), [l.strip() for l in open(sys.argv[2], encoding="utf8") if l.strip()]
    place = {p: i for i, p in enumerate(popular)}
    dirs = [d for d in sorted(src.iterdir()) if (d / "src/epub/content.opf").exists()]
    with multiprocessing.Pool() as pool:
        books = [b for b in pool.imap_unordered(book, dirs, chunksize=4) if b]
    dead = {}
    for l in open(HERE / "catalog_authors.txt", encoding="utf8"):
        if "=" in l and not l.startswith("#"):
            n, y = l.rsplit("=", 1)
            dead[n.strip()] = int(y)
    out = []
    for b in sorted(books, key=lambda b: place.get(b["path"], 9999)):
        year = max([dead.get(n, 0) for n in b["authors"] + b["translators"]] + [0])
        out.append("\t".join([b["path"], b["title"], "; ".join(b["authors"]), "; ".join(b["translators"]), ",".join(b["tags"]), str(b["words"]), " ".join(map(str, b["shares"])), str(b["said"]), str(b["sent"]), str(b["old"]), b["gut"], str(year or ""), b["series"], b["about"], str(b["files"])]))
    (ASSETS / "catalog").mkdir(exist_ok=True)
    (ASSETS / "catalog/books.tsv").write_text("# " + " ".join(map(str, KNOWN)) + "\n" + "\n".join(out) + "\n", encoding="utf8")
    print(len(out), "книг")


if __name__ == "__main__":
    main()
