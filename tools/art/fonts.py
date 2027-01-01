"""Шрифты приложения из Alegreya и Alegreya Sans (OFL, github.com/huertatipografica): нужные буквы, ровные строки.

    python fonts.py <папка с Alegreya-Regular/Bold/ExtraBold.ttf и AlegreyaSans-Regular/Medium/Bold.ttf>

У Alegreya Sans высота строки в таблицах записана по-разному, и на телефоне строки расходились: hhea и typo сделаны равными.
alegreya_book_* — то же начертание, но буквы крупнее на девять сотых: рядом с другими шрифтами того же кегля оно мельче.
"""
import os, sys
from fontTools import subset
from fontTools.ttLib import TTFont
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'app', 'src', 'main', 'res', 'font')
LETTERS = '20-7E,A0-148,14A-17F,192,218-21B,300-304,306-308,30A-30C,327,400-45F,462-463,472-475,490-491,2010,2012-2015,2018-201A,201C-201E,2020-2022,2026,2030,2032-2033,2039-203A,2044,20AC,20BD,2116,2122,2190-2193,2212,2248,2260,2264-2265,25A0,25CA,FB01-FB02'
def make(src, name, upm=None):
    o = subset.Options(); o.layout_features = ['kern', 'liga', 'lnum', 'onum', 'pnum', 'tnum', 'mark', 'mkmk', 'ccmp', 'locl', 'calt']; o.hinting = False
    f = subset.load_font(src, o); s = subset.Subsetter(o); s.populate(unicodes=subset.parse_unicodes(LETTERS)); s.subset(f)
    h, w = f['hhea'], f['OS/2']; w.sTypoAscender, w.sTypoDescender, w.sTypoLineGap = h.ascent, h.descent, h.lineGap; w.usWinAscent, w.usWinDescent = h.ascent, -h.descent
    if upm: f['head'].unitsPerEm = upm
    f.save(os.path.join(OUT, name + '.ttf'))
if __name__ == '__main__':
    d = sys.argv[1]
    for w in ('Regular', 'Bold', 'ExtraBold'): make(f'{d}/Alegreya-{w}.ttf', 'alegreya_' + w.lower())
    for w in ('Regular', 'Bold'): make(f'{d}/Alegreya-{w}.ttf', 'alegreya_book_' + w.lower(), 917)
    for w in ('Regular', 'Medium', 'Bold'): make(f'{d}/AlegreyaSans-{w}.ttf', 'alegreya_sans_' + w.lower())
