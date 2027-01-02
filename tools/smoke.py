#!/usr/bin/env python3
"""Пройти по приложению в эмуляторе, как это сделал бы читатель: открыть экраны, прочитать серию, снять картинки.

    python3 tools/smoke.py <apk> <папка для картинок> <apk прошлого выпуска> [часть]

Нужен запущенный эмулятор с правами root (образ google_apis). Частей четыре, и в сборке каждая идёт в своём эмуляторе:
way — обновление, первый запуск, серия до комнаты; reading — чтение и слова; books — библиотека и каталог; looks — темы,
виджет, движение. В папке остаются картинки, report-<часть>.txt и logcat-<часть>.txt.

Код возврата: 0 — прошло; 3 — приложение упало, сборка не попадёт на телефон; 4 — замолчал эмулятор: в <часть>.left
осталось, что не проверено, и запуск с тем же файлом продолжит с этого места; 5 — замолчал там же второй раз, и это уже
не случайность. Не нашедшаяся кнопка — только пометка.
"""
import pathlib
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PKG, NS = "ru.tolyos.teratts", "com.brahmadeo.supertonic.tts"
APK, OUT = sys.argv[1], pathlib.Path(sys.argv[2])
OLD = sys.argv[3] if len(sys.argv) > 3 and pathlib.Path(sys.argv[3]).is_file() else None
PART = sys.argv[4] if len(sys.argv) > 4 else "all"
LEFT, LIVE = OUT / f"{PART}.left", pathlib.Path("/tmp/live.txt")
OUT.mkdir(parents=True, exist_ok=True)
notes, falls, missed, faint = [], [], [], []
try:
    from PIL import Image
except ImportError:
    Image = None


def say(t):
    print(t, flush=True)
    notes.append(t)


class Dead(BaseException):
    """Эмулятор перестал отвечать: дальше спрашивать его не о чем."""


gone = False


def adb(*a, timeout=90, raw=False):
    if gone:
        return b"" if raw else "timeout"
    try:
        r = subprocess.run(["adb", *a], capture_output=True, timeout=timeout)
    except subprocess.TimeoutExpired:
        pulse(f"«{' '.join(a)[:60]}» без ответа {timeout} с")
        return b"" if raw else "timeout"
    if r.returncode and re.search(rb"device offline|no devices/emulators|device '[^']*' not found|error: closed", r.stderr):
        pulse(r.stderr.decode("utf8", "replace").strip()[:120])
    return r.stdout if raw else (r.stdout + r.stderr).decode("utf8", "replace")


def pulse(why):
    """Занят эмулятор или замолчал совсем. (В сборке 44 он замолчал, и час ушёл на вопросы без ответа.)"""
    global gone
    for _ in range(4):
        try:
            if b"alive" in subprocess.run(["adb", "shell", "echo alive"], capture_output=True, timeout=30).stdout:
                return
        except subprocess.TimeoutExpired:
            pass
        time.sleep(8)
    gone = True
    raise Dead(why)


def host(cmd):
    try:
        return subprocess.run(cmd, shell=True, capture_output=True, timeout=90).stdout.decode("utf8", "replace")
    except subprocess.TimeoutExpired:
        return "(без ответа)"


def autopsy(name, why):
    """Чем была занята машина, когда эмулятор замолчал, и что он сказал последним."""
    pid = host("pgrep -f '[q]emu-system' | head -1").strip()
    with open(OUT / f"dead-{PART}.txt", "a", encoding="utf8") as f:
        f.write(f"===== {name}: {why}\n\n" + host("top -b -n 1 | head -20") + "\n" + host("free -m") + "\n")
        f.write(host(f"top -H -b -n 2 -d 3 -p {pid} | awk '/^top -/{{n++}} n==2' | head -50") if pid else "эмулятор уже не запущен\n")
        f.write("\n" + host("sudo dmesg 2>/dev/null | tail -25"))
        if pid:
            f.write("\n" + host(f"timeout 80 sudo gdb -p {pid} -batch -ex 'thread apply all bt 9' 2>/dev/null | grep -v '^\\[New' | head -1500"))
        said = LIVE.read_bytes()[-60000:].decode("utf8", "replace").splitlines() if LIVE.is_file() else []
        f.write("\n\nПоследние строки журнала Android:\n" + "\n".join(said[-260:]) + "\n")
    host("pkill -9 -f '[q]emu-system'; sleep 2; adb kill-server")                  # иначе сборка ждала бы его до конца


def sh(cmd, timeout=90):
    return adb("shell", cmd, timeout=timeout)


def shot(name):
    d = adb("exec-out", "screencap", "-p", raw=True)
    if not d.startswith(b"\x89PNG"):
        return say(f"   картинка {name} не снялась")
    p = OUT / f"{name}.png"
    p.write_bytes(d)
    if Image:
        im = Image.open(p).convert("RGB")
        try:
            pale(name, im)
        except Exception as e:                                              # проверка цвета не важнее самой картинки
            say(f"   цвета не проверились: {e}")
        im.resize((540, im.height * 540 // im.width)).save(OUT / f"{name}.jpg", quality=82)
        p.unlink()


def nodes():
    """Всё, что сейчас написано на экране: текст, подпись, место."""
    for _ in range(4):
        if "dumped" in sh("uiautomator dump /sdcard/u.xml", timeout=45).lower():
            try:
                root = ET.fromstring(adb("exec-out", "cat", "/sdcard/u.xml", raw=True).decode("utf8", "replace"))
            except ET.ParseError:
                continue
            out = []
            for n in root.iter("node"):
                b = [int(x) for x in re.findall(r"-?\d+", n.get("bounds", ""))]
                if len(b) == 4 and b[3] > b[1]:
                    out.append((n.get("text") or "", n.get("content-desc") or "", b))
            # «Pixel Launcher isn't responding»: окно системы поверх приложения, к нему не относится
            stuck = next((b for t, _, b in out if t in ("Close app", "Закрыть приложение")), None)
            if stuck and any("respond" in t or "не отвечает" in t for t, _, _ in out):
                sh(f"input tap {(stuck[0] + stuck[2]) // 2} {(stuck[1] + stuck[3]) // 2}")
                time.sleep(2)
                continue
            return out
        time.sleep(1.5)
    return []


def light(c):
    f = [x / 255 / 12.92 if x <= 10 else ((x / 255 + 0.055) / 1.055) ** 2.4 for x in c]
    return 0.2126 * f[0] + 0.7152 * f[1] + 0.0722 * f[2]


def contrast(im, box):
    """Насколько буквы отличаются от фона (1 — не видны, 21 — чёрное на белом)."""
    part = im.crop(box)
    part.thumbnail((400, 400), Image.NEAREST)
    colours = sorted(part.quantize(24).convert("RGB").getcolors(100000), reverse=True)
    ground, all_ = light(colours[0][1]), part.width * part.height
    return max([1.0] + [(max(ground, light(c)) + 0.05) / (min(ground, light(c)) + 0.05) for n, c in colours[1:] if n >= all_ * 0.004])


def pale(name, im):
    """Каждая надпись на экране должна быть видна: чёрное по чёрному картинка сама не покажет."""
    for t, _, b in nodes():
        x = (max(0, b[0]), max(0, b[1]), min(im.width, b[2]), min(im.height, b[3]))
        if len(t.strip()) < 2 or x[2] - x[0] < 12 or x[3] - x[1] < 12 or (b[1] + b[3]) / 2 > im.height * 0.96:
            continue                                                        # (под полосой жестов строка видна наполовину)
        k = contrast(im, x)
        if k < 2.2:
            faint.append(f"{name}: «{t[:40]}» {k:.1f}")
            say(f"!? почти не видно ({k:.1f}): «{t[:60]}»")


def texts():
    return [t or d for t, d, _ in nodes() if t or d]


def spot(label, whole=False):
    for t, d, b in nodes():
        if (label in (t, d) if whole else label in t or label in d) and 0 < (b[1] + b[3]) // 2 < H * 0.96:
            return b
    return None


def touch(x, y, wait=1.0):
    sh(f"input tap {int(x)} {int(y)}")
    time.sleep(wait)


def tap(label, scrolls=0, wait=1.4, whole=False, quiet=False):
    for k in range(scrolls + 1):
        b = spot(label, whole)
        if b:
            touch((b[0] + b[2]) / 2, (b[1] + b[3]) / 2, wait)
            return True
        if k < scrolls:
            swipe()
    if not quiet:
        missed.append(label)
        say(f"   не нашлось на экране: «{label}»")
    return False


def swipe(up=True, ms=260):
    a, b = (0.76, 0.30) if up else (0.32, 0.78)
    sh(f"input swipe {W // 2} {int(H * a)} {W // 2} {int(H * b)} {ms}")
    time.sleep(0.7)


def back():
    sh("input keyevent 4")
    time.sleep(0.9)


def screen(cls, *more, wait=4.0):
    """Открыть экран приложения напрямую (закрытые для других — с правами root)."""
    r = sh(f"am start -W -n {PKG}/{NS}.{cls} " + " ".join(more))
    time.sleep(wait)
    if spot("isn't responding"):                                           # медленный эмулятор, а не приложение
        tap("Wait", quiet=True, wait=3)
    m = re.search(r"TotalTime: (\d+)", r)
    return int(m.group(1)) if m else -1


def check(where):
    """Не упало ли приложение с прошлой проверки."""
    log = adb("logcat", "-d", "-v", "time", "AndroidRuntime:E", "ActivityManager:E", "DEBUG:F", "libc:F", "*:S")
    for part in re.split(r"(?=^.*FATAL EXCEPTION)", log, flags=re.M)[1:]:
        if f"Process: {PKG}" in part:
            falls.append(where + "\n" + "\n".join(part.splitlines()[:28]))
            say(f"!! УПАЛО: {where}\n" + "\n".join(part.splitlines()[:28]))
    if f"ANR in {PKG}" in log:
        say(f"!! надолго замерло: {where}")
    with open(OUT / f"logcat-{PART}.txt", "a", encoding="utf8") as f:
        pid = sh(f"pidof {PKG}").strip().split(" ")[0]
        f.write(f"\n===== {where}\n" + (adb("logcat", "-d", "-v", "time", f"--pid={pid}", "*:W")[-20000:] if pid.isdigit() else "") + (log if "FATAL" in log else ""))
    adb("logcat", "-c")


BEGAN, ROOM = time.time(), 26 * 60                                            # больше этого одна часть не идёт


def written():
    (OUT / f"report-{PART}.txt").write_text("\n".join(notes) + "\n", encoding="utf8")


def stage(name, f):
    t0 = time.time()
    if t0 - BEGAN > ROOM:
        say(f"\n== {name}: не хватило времени")
        return
    say(f"\n== {name}")
    try:
        f()
    except Exception as e:                                                  # один сбойный шаг не мешает остальным
        say(f"   шаг сломался: {type(e).__name__}: {e}")
    check(name)
    say(f"   заняло {time.time() - t0:.0f} с")
    written()                                                               # если время выйдет, отчёт уже есть


def install(apk, *more):
    """Сначала тот самый файл для телефона (эмулятор умеет arm64), и только если он не встал — сборка для x86."""
    for f in (apk, apk.replace("arm64-v8a", "x86_64")):
        if pathlib.Path(f).is_file():
            r = adb("install", "-g", *more, f, timeout=300)
            say(f"   {pathlib.Path(f).name}: {'установлено' if 'Success' in r else r.strip()[-300:]}")
            if "Success" in r:
                return True
    return False


def read_episode(name, old=False):
    """Серия от начала до комнаты: слово, вопрос, дверь, находка."""
    time.sleep(1.5)
    shot(name + "-1-text")
    body = [b for t, _, b in nodes() if len(t) > 40]
    if body:
        b = body[0]
        for dx in (0.12, 0.45, 0.75):                                       # слово в первой строке абзаца: одно да найдётся
            touch(b[0] + (b[2] - b[0]) * dx, b[1] + 28, 2.2)
            if spot("Послушать слово"):
                break
        shot(name + "-2-word")
        tap("Убрать", quiet=True)
    for _ in range(16):
        if spot("Смотритель спрашивает") or spot("Открыть дверь") or spot("Дверь ещё закрыта"):
            break
        swipe()
    shot(name + "-3-question")
    q = nodes()
    asks = next((i for i, n in enumerate(q) if "Смотритель спрашивает" in n[0]), None)
    if asks is not None:
        opts = [b for t, _, b in q[asks + 2:] if t and "вер" not in t][:3]
        if opts:
            touch((opts[0][0] + opts[0][2]) / 2, (opts[0][1] + opts[0][3]) / 2)
            shot(name + "-3-answer")
    for _ in range(4):
        if spot("Открыть дверь") or spot("Дверь ещё закрыта"):
            break
        swipe()
    shot(name + "-4-door")
    if spot("Дверь ещё закрыта"):
        shot(name + "-4-shut")
        t0 = time.time()
        while time.time() - t0 < 100 and spot("Дверь ещё закрыта"):
            time.sleep(3)
        say(f"   дверь открылась через {time.time() - t0:.0f} с ожидания")
    if tap("Открыть дверь", scrolls=2, wait=3.0):
        shot(name + "-5-room")
        swipe()
        shot(name + "-6-room-below")


# ------------------------------------------------------------------ что проверяется

def update():
    """Новый выпуск встаёт поверх прошлого и сохраняет начатое. (До двери не доходит: она была бы ещё прошлого выпуска.)"""
    if not install(OLD):
        return
    russian()
    screen("MainActivity", wait=6)
    screen("read.ReadActivity", "-f 0x10008000")
    time.sleep(8)                                                           # зал прошлых выпусков открывался долго
    tap("Начать с этой истории", scrolls=3)
    tap("Открыть книгу", scrolls=3, wait=5)
    back()
    began = lambda: [t for t in texts() if t.startswith("Читать") or "Последний автобус" in t][:2]
    screen("read.ReadActivity", "-f 0x10008000", wait=6)
    shot("00-before-update")
    before = began()
    adb("logcat", "-c")
    ok = install(APK, "-r")
    ms = screen("read.ReadActivity", "-f 0x10008000", wait=5)
    shot("01-after-update")
    after = began()
    say(f"   было: {before}, стало: {after}; открылось за {ms} мс")
    if ok and before and not after:
        say("!! после обновления начатая история не видна")


def russian():
    """Приложение на русском, как у читателя, какой бы язык ни был у телефона."""
    sh(f"cmd locale set-app-locales {PKG} --user 0 --locales ru-RU")


def first_start():
    sh(f"pm clear {PKG}")
    russian()
    for p in ("POST_NOTIFICATIONS",):
        sh(f"pm grant {PKG} android.permission.{p}")
    say(f"   первый запуск: {screen('MainActivity', wait=7)} мс")
    shot("10-first-start")
    if tap("Выбрать", whole=True, wait=2):                                  # голос можно и не выбирать: «Назад» ведёт в библиотеку
        shot("10-voices")
        back()
        time.sleep(3)
        shot("10-library-new")
    sh(f"pm clear {PKG}")
    russian()
    screen("MainActivity", wait=6)
    tap("Начать с коротких историй", wait=5)
    shot("11-hall-new")
    swipe()
    shot("12-hall-new-below")


def level():
    screen("read.ReadActivity")
    tap("Проверить", scrolls=4)
    shot("20-test")
    for k in range(32):
        n = nodes()
        if any("Ваш уровень" in t for t, _, _ in n):
            break
        opts = [b for t, _, b in n if t and b[1] > H * 0.40 and "угадывайте" not in t and t != "Не знаю" and b[3] - b[1] < H * 0.09][:4]
        if k % 3 == 2 or not opts:
            tap("Не знаю", quiet=True, wait=0.6)
        else:
            touch((opts[k % len(opts)][0] + opts[k % len(opts)][2]) / 2, (opts[k % len(opts)][1] + opts[k % len(opts)][3]) / 2, 0.6)
    say("   " + " ".join(t for t in texts() if "слов" in t or "уровень" in t)[:260])
    shot("21-test-result")
    tap("Готово", scrolls=2)
    shot("22-hall-tested")


def story():
    screen("read.ReadActivity")
    tap("Истории по уровням", scrolls=5)
    shot("30-shelf")
    for n in (2, 3, 4):                                                     # новые истории: как они стоят на полках
        swipe()
        shot(f"30-shelf-{n}")
    if tap("Школа маленького волшебства", scrolls=3, wait=2.5, quiet=True):
        shot("36-magic")
        back()
    for _ in range(8):
        swipe(up=False)
    tap("Последний автобус", scrolls=1)
    shot("31-story")
    swipe()
    shot("31-story-below")
    tap("Открыть книгу", scrolls=1, wait=2.5)
    read_episode("32-episode")
    tap("Дальше", scrolls=4, whole=True, wait=2.5)
    shot("33-next-episode")
    tap("Закрыть")
    shot("34-hall-after")
    swipe()
    shot("35-hall-after-below")


def by_ear():
    """Серия на слух, грамматика под словом, фраза вслух."""
    screen("read.ReadActivity", "-f 0x10008000")
    if not tap("Читать,", scrolls=2, wait=3):
        return
    if tap("Сначала на слух", scrolls=1, wait=3):
        shot("37-by-ear")
        time.sleep(12)
        shot("38-by-ear-later")
        t = texts()
        if any("Голос не отвечает" in x for x in t):
            say("   голоса в эмуляторе нет, и приложение об этом говорит")
        tap("Показать весь текст", scrolls=0, quiet=True)
    for _ in range(3):
        for b in [b for t, _, b in nodes() if len(t) > 60][:3]:
            for dx in (0.2, 0.4, 0.6, 0.8):
                touch(b[0] + (b[2] - b[0]) * dx, b[1] + 28, 1.6)
                if any(d == "Послушать слово" for _, d, _ in nodes()) and (g := next((t for t in texts() if re.match(r"(Past|Present|Пассив|Неправильный глагол|did|do |used to|have to|would|there is|Чей)", t)), None)):
                    tap(g, wait=1)
                    shot("39-grammar")
                    say(f"   грамматика: {g}")
                    break
            else:
                continue
            break
        else:
            swipe()
            continue
        break
    tap("Убрать", quiet=True)
    if tap("Сказать вслух", scrolls=14):
        swipe()
        shot("39-say-aloud")
        tap("Сказать", whole=True, wait=3)
        shot("39-say-answer")
        if PKG not in sh("dumpsys window | grep mCurrentFocus"):            # открылось окно распознавания
            back()


def choice():
    """История с выбором: решение, что из него вышло, следующая серия."""
    screen("read.ReadActivity", "-f 0x10008000")
    if not (tap("Истории по уровням", scrolls=5) and tap("Переводчик", scrolls=9)):
        return
    shot("80-choice-story")
    tap("Открыть книгу", scrolls=1, wait=2.5)
    shot("81-choice-episode")
    for _ in range(16):
        if spot("Решать вам"):
            break
        swipe()
    swipe()
    shot("82-choice")
    if tap("Her name is Vera", scrolls=1):
        shot("83-choice-made")
    for _ in range(44):
        if spot("Открыть дверь"):
            break
        swipe()
        time.sleep(1.5)
    if tap("Открыть дверь", scrolls=2, wait=3):
        shot("84-choice-room")
        tap("Дальше", scrolls=4, whole=True, wait=2.5)
        shot("85-choice-next")


def when():
    if tap("За завтраком", scrolls=2):
        shot("36-reminder")


def whole():
    screen("read.ReadActivity", "-f 0x10008000")
    tap("Книги целиком", scrolls=4)
    shot("40-whole")
    tap("Оз", scrolls=3, wait=2.5)
    shot("41-whole-book")
    tap("Открыть книгу", scrolls=1, wait=2.5)
    shot("42-whole-episode")
    tap("Размер букв и голос")
    shot("43-text-menu")
    back()


def rest():
    for label, name in (("Находки", "50-finds"), ("Что читать дальше", "51-advice"), ("Мои книги сериями", "52-own-empty")):
        screen("read.ReadActivity", "-f 0x10008000")
        if tap(label, scrolls=6, whole=True):
            shot(name)
            if name == "50-finds":                                          # находку можно взять в руки
                swipe()
                shot("50-finds-below")
                if one := next((b for t, _, b in nodes() if re.fullmatch(r"★+", t)), None):
                    touch((one[0] + one[2]) / 2, one[1] - 60, 2)
                    shot("50-find-close")
    screen("LearnActivity")
    shot("53-learn")
    for t, n in (("Прогресс", "54-progress"), ("Коллекция", "55-collection")):
        tap(t)
        time.sleep(1.5)
        shot(n)
        if n == "54-progress":                                              # ниже: сколько слов прочитано и как быстро
            swipe()
            shot("54-progress-below")


def library():
    """Комната «Книги»: история уходит в плеер, потом она же в «Мои книги сериями»."""
    home = lambda: screen("MainActivity", "-f 0x10008000 -a android.intent.action.MAIN -c android.intent.category.LAUNCHER", wait=6)
    home()
    shot("60-home")
    tap("Книги", whole=True, wait=2)
    shot("60-library")
    if tap("Ещё", whole=True):
        shot("61-library-menu")
        back()
    tap("Зал", whole=True, wait=2)
    if tap("Истории по уровням", scrolls=5) and tap("Дар волхвов", scrolls=2) and tap("Слушать в плеере", scrolls=2, wait=8):
        shot("63-player")
    home()
    tap("Книги", whole=True, wait=2)
    shot("63-library-with-book")
    if tap("The Gift", wait=5):
        shot("63-book-again")
    screen("read.ReadActivity", "-f 0x10008000")
    if tap("Мои книги сериями", scrolls=6, wait=5):
        shot("64-own")
        if tap("The Gift", wait=4):
            shot("65-own-episode")


def words_on_page():
    """Абзацы книги на экране: их места, верхний первым."""
    return sorted((b for t, _, b in nodes() if len(t) > 60 and re.search(r"[a-z]{3}", t)), key=lambda b: b[1])


def book():
    """Книга из каталога от поиска до чтения без голоса: слово, фраза, кнопки, перевод под абзацем."""
    screen("MainActivity", "-f 0x10008000 -a android.intent.action.MAIN -c android.intent.category.LAUNCHER", wait=6)
    shot("90-home")
    if not tap("Каталог", whole=True, wait=5):
        return
    shot("91-catalog")
    if tap("B2", whole=True, wait=2) and tap("Детективы", wait=2):          # уровень и жанр вместе
        shot("91-catalog-marks")
        say("   " + next((t for t in texts() if t.startswith("Нашлось")), "!! сколько нашлось, не сказано"))
        tap("Сбросить", wait=2)
    tap("Название или автор", wait=1)
    sh("input text adventures%sof%ssherlock")
    time.sleep(2.5)
    sh("input keyevent 111")                                                # клавиатура уходит: она закрывает найденное
    time.sleep(1)
    shot("92-catalog-search")
    if not tap("The Adventures of Sherlock Holmes", scrolls=1, wait=3):
        return
    shot("93-catalog-book")
    t0 = time.time()
    if not tap("Скачать и читать", scrolls=1, wait=1):
        return
    stage_, since = "", t0
    while time.time() - t0 < 150 and not spot("Главы") and not spot("Попробуйте"):
        now = next((t for t in texts() if re.match(r"Соединение|Скачано|Глава \d|Собирается", t)), "")
        if now.split(" ")[0] != stage_.split(" ")[0]:
            if stage_:
                say(f"   {stage_.split(' ')[0]}: {time.time() - since:.0f} с")
            stage_, since = now, time.time()
        time.sleep(0.7)
    say(f"   книга скачана и открыта за {time.time() - t0:.0f} с")
    shot("94-chapters")
    if not tap("A Scandal in Bohemia", scrolls=1, wait=6):
        return
    shot("95-reader-first")
    tap("Понятно", quiet=True)
    for b in words_on_page()[:3]:
        for dx in (0.3, 0.55, 0.75):
            touch(b[0] + (b[2] - b[0]) * dx, b[1] + 40, 3.0)
            if spot("В словарик"):
                break
        if spot("В словарик"):
            break
    if spot("В словарик"):
        shot("96-word")
        if spot("Кто это"):
            say("   имя в тексте: " + next((t for t in texts() if t.startswith("Кто это")), ""))
        tap("Вся фраза", wait=4)
        tap("В словарик", wait=1)
        shot("96-word-phrase")
        tap("Закрыть карточку", quiet=True)
    else:
        missed.append("карточка слова в книге")
        say("!! касание слова не открыло карточку")
    if body := words_on_page():
        b = body[min(1, len(body) - 1)]
        x, y = int(b[0] + (b[2] - b[0]) * 0.5), b[1] + int((b[3] - b[1]) * 0.4)
        for ms in (900, 1800):                                              # (занятый эмулятор отдаёт удержание касанием)
            sh(f"input swipe {x} {y} {x} {y} {ms}")
            time.sleep(4)
            if held := spot("Читать вслух отсюда"):
                break
            tap("Закрыть карточку", quiet=True)
        shot("97-phrase")
        if held:
            back()
        else:
            say("!! удержание фразы не открыло лист")
    touch(10, H * 0.45, 1.5)                                                # поле слева: кнопки
    shot("98-bars")
    if tap("Перевод под абзацем", wait=9):
        shot("99-parallel")
        ru = [t for t in texts() if len(re.findall(r"[а-яё]", t)) > 40]
        said = adb("logcat", "-d", "-v", "brief", "Interpreter:W", "*:S").strip().splitlines()
        say("   переводчик: " + (said[-1][-140:] if any("Interpreter" in x for x in said) else "отвечает без ошибок"))
        say(f"   абзацев с переводом на экране: {len(ru)}" + (f", первый: «{ru[0][:90]}…»" if ru else " (сеть эмулятора могла не пустить)"))
        swipe()
        time.sleep(4)
        shot("99-parallel-below")
    if not spot("Аа", whole=True):
        touch(10, H * 0.45, 1.5)
    if tap("Аа", whole=True, wait=2):                                       # страницами: листается, слово под пальцем то же
        shot("99-look")
        if tap("Страницами", scrolls=3, wait=1.5):
            back()
            time.sleep(1)
            shot("99-pages")
            sh(f"input swipe {int(W * 0.8)} {H // 2} {int(W * 0.2)} {H // 2} 200")
            time.sleep(1.5)
            shot("99-pages-next")
            touch(10, H * 0.45, 1.5)
            if tap("Аа", whole=True, wait=2):
                tap("Лентой", scrolls=3, wait=1)
                back()
    hints()
    if spot("Читать вслух") or (touch(10, H * 0.45, 1.5) or spot("Читать вслух")):
        tap("Читать вслух", wait=2)
        shot("99-no-voice")
        if not tap("Читать глазами", quiet=True):
            say("!! без голоса приложение не предложило его скачать")
    sh("cmd uimode night yes")
    time.sleep(3)
    shot("99-parallel-dark")
    sh("cmd uimode night no")


def hints():
    """Перевод над словами: включить долгим нажатием на значок перевода, потом листать кнопками громкости."""
    if not spot("Перевод под абзацем"):
        touch(10, H * 0.45, 1.5)
    b = spot("Перевод под абзацем")
    if not b:
        return missed.append("значок перевода для подсказок")
    x, y = (b[0] + b[2]) // 2, (b[1] + b[3]) // 2
    sh(f"input swipe {x} {y} {x} {y} 900")
    time.sleep(1.5)
    shot("100-hints-sheet")
    if not tap("Обычно", whole=True, scrolls=1, wait=1):
        return
    back()
    time.sleep(9)
    shot("100-hints")
    # (длинный абзац после листания ещё на экране: сравнивается и место)
    was = [(t, b[1]) for t, _, b in nodes() if len(t) > 60][:1]
    sh("input keyevent 25")                                                 # громкость вниз: следующая страница
    time.sleep(6)
    shot("100-hints-next")
    now = [(t, b[1]) for t, _, b in nodes() if len(t) > 60][:1]
    say("   кнопка громкости " + ("перелистнула" if was != now else "!! не перелистнула"))


def tools_():
    """Слова, справка, настройки перевода."""
    screen("LearnActivity", "-f 0x10008000")
    if tap("Слова", wait=2):
        shot("56-words")
    screen("ui.PhrasalActivity", "-f 0x10008000", wait=5)
    shot("101-phrasal")
    if tap("find out", quiet=True):
        shot("102-phrasal-example")
    if tap("Тренировка: 10 вопросов", wait=2):
        shot("103-phrasal-ask")
        for w in ("up", "out", "on", "off", "over", "in", "down", "away"):
            if tap(w, whole=True, quiet=True):
                break
        shot("104-phrasal-answer")
        tap("Дальше", wait=1)
    screen("ui.YearActivity", "-f 0x10008000", wait=5)
    shot("58-year")
    screen("read.ReadActivity", "-f 0x10008000", wait=5)
    if tap("История под вас", scrolls=5, wait=2):
        shot("59-tale")
    screen("bi.HelpActivity", "-f 0x10008000")
    tap("Как включить перевод под абзацем", quiet=True)
    shot("57-help")


def looks():
    """Тёмная тема, крупный шрифт, маленький экран."""
    sh("cmd uimode night yes")
    screen("read.ReadActivity", "-f 0x10008000")
    shot("70-dark-hall")
    if tap("Читать,", scrolls=1, wait=3):
        shot("71-dark-episode")
        body = [b for t, _, b in nodes() if len(t) > 40]
        if body:
            touch(body[0][0] + (body[0][2] - body[0][0]) * 0.5, body[0][1] + 28, 2.2)
            shot("71-dark-word")
    screen("LearnActivity", "-f 0x10008000")
    shot("71-dark-learn")
    screen("read.ReadActivity", "-f 0x10008000")
    if tap("Истории по уровням", scrolls=5):
        shot("71-dark-shelf")
        if tap("Ночной поезд", scrolls=10):
            shot("71-dark-story")
    screen("read.ReadActivity", "-f 0x10008000")
    if tap("Находки", scrolls=6, whole=True):
        shot("71-dark-finds")
    sh("cmd uimode night no")
    sh("settings put system font_scale 1.3")
    screen("read.ReadActivity", "-f 0x10008000")
    shot("72-big-letters-hall")
    swipe()
    shot("73-big-letters-below")
    sh("settings put system font_scale 1.0")
    sh("wm size 720x1280")
    sh("wm density 320")
    time.sleep(2)
    screen("read.ReadActivity", "-f 0x10008000")
    shot("74-small-hall")
    sh("wm size reset")
    sh("wm density reset")


def film(name, seconds, act):
    """Видео с экрана, пока делается [act]: движение по одной картинке не увидеть."""
    p = subprocess.Popen(["adb", "shell", f"screenrecord --size 540x1200 --bit-rate 3000000 --time-limit {seconds} /sdcard/{name}.mp4"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    time.sleep(1.5)
    try:
        act()
    finally:
        try:
            p.wait(timeout=seconds + 30)
        except subprocess.TimeoutExpired:
            p.kill()
    time.sleep(1)
    adb("pull", f"/sdcard/{name}.mp4", str(OUT / f"{name}.mp4"), timeout=120)
    f = OUT / f"{name}.mp4"
    say(f"   видео {name}: {f.stat().st_size // 1024 if f.is_file() else 0} КБ")


def alive():
    """То же приложение с включённым движением: зал, комнаты, книга раскрывается, дверь открывается."""
    sh("settings put global animator_duration_scale 1")
    sh("am force-stop " + PKG)
    try:
        def rooms():
            screen("MainActivity", "-a android.intent.action.MAIN -c android.intent.category.LAUNCHER", wait=6)
            for t in ("Книги", "Каталог", "Учёба", "Зал"):
                tap(t, whole=True, wait=2.5)
        film("110-rooms", 40, rooms)
        shot("110-hall")

        def opening():
            tap("Истории по уровням", scrolls=5, wait=2.5)
            tap("Дар волхвов", scrolls=2, wait=3)
            if not tap("Открыть книгу", wait=5, quiet=True):
                tap("Читать серию", wait=5)
        film("111-book", 40, opening)
        shot("111-page")
        for _ in range(16):
            if spot("Открыть дверь") or spot("Дверь ещё закрыта"):
                break
            swipe()
        t0 = time.time()
        while time.time() - t0 < 100 and not spot("Открыть дверь"):
            time.sleep(3)
        shot("112-door")
        film("112-door", 16, lambda: tap("Открыть дверь", wait=8))
        shot("113-room")
        screen("read.ReadActivity", "-f 0x10008000", wait=5)
        sh(f"dumpsys gfxinfo {PKG} reset")
        time.sleep(6)
        for line in sh(f"dumpsys gfxinfo {PKG}").splitlines():
            if re.match(r"\s*(Total frames|Janky frames:|50th percentile|90th percentile|99th percentile)", line):
                say("   зал живёт: " + line.strip())
        say("   память: " + " ".join(x.strip() for x in sh(f"dumpsys meminfo {PKG}").splitlines() if re.match(r"\s*(TOTAL PSS|Graphics|Java Heap|Native Heap):", x))[:200])
    finally:
        sh("settings put global animator_duration_scale 0")
        sh("am force-stop " + PKG)


def widget():
    """Виджет ставится на главный экран из меню зала; система спрашивает согласия."""
    screen("MainActivity", "-a android.intent.action.MAIN -c android.intent.category.LAUNCHER", wait=5)
    tap("Ещё", whole=True, wait=2)
    if not tap("Виджет на главный экран", wait=4):
        return
    shot("115-widget-ask")
    for t in ("Add automatically", "Add to home screen", "Добавить автоматически", "Добавить на главный экран"):
        if tap(t, wait=3, quiet=True):
            break
    sh("input keyevent 3")
    time.sleep(6)
    shot("116-widget")
    say("   журнал: " + "; ".join(x.split("Widget", 1)[1].strip(" :") for x in adb("logcat", "-d", "-s", "Widget").splitlines() if "Widget" in x and "beginning" not in x)[:300])


def smooth():
    """Плавно ли листается текст: в эмуляторе без видеокарты числа хуже, чем на телефоне, но сравнимы между выпусками."""
    screen("read.ReadActivity", "-f 0x10008000")
    if not tap("Читать,", scrolls=1, wait=3):
        return
    sh(f"dumpsys gfxinfo {PKG} reset")
    for k in range(12):
        swipe(k % 6 < 3, 180)
    for line in sh(f"dumpsys gfxinfo {PKG}").splitlines():
        if re.match(r"\s*(Total frames|Janky frames:|50th percentile|90th percentile|99th percentile)", line):
            say("   " + line.strip())


def begin():
    """Приложение с чистого листа и начатая история: с этого места проверяют все части, кроме первой."""
    if not install(APK, "-r"):
        say("!! не устанавливается")
    sh(f"pm clear {PKG}")
    russian()
    sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
    screen("MainActivity", wait=6)
    tap("Начать с коротких историй", wait=5)
    screen("read.ReadActivity", "-f 0x10008000")
    if tap("Истории по уровням", scrolls=5) and tap("Последний автобус", scrolls=2) and tap("Открыть книгу", scrolls=1, wait=3):
        swipe()
        tap("Закрыть")


def old_door():
    """Разовая проверка: дверь ли выпуска 5.0 остановила эмулятор в сборке 44. Уйдёт, когда ответ будет известен."""
    if not OLD:
        return
    sh(f"pm uninstall {PKG}")
    if not install(OLD):
        return
    v = re.search(r"versionName=(\S+)", sh(f"dumpsys package {PKG}"))
    if not v or not v.group(1).startswith("5.0."):
        return say("   прошлый выпуск уже с новой дверью")
    russian()
    screen("MainActivity", wait=6)
    tap("Начать с коротких историй", wait=5)
    screen("read.ReadActivity", "-f 0x10008000")
    if tap("Истории по уровням", scrolls=5) and tap("Последний автобус", scrolls=2) and tap("Открыть книгу", scrolls=1, wait=3):
        for _ in range(7):
            swipe()
            time.sleep(1.5)
        shot("120-old-door")
        say(f"   дверь выпуска {v.group(1)} эмулятор не остановила")


OLD_DOOR = "дверь прошлого выпуска"
PARTS = {
    "way": [("обновление с прошлого выпуска", update), ("первый запуск", first_start), ("проверка уровня", level), ("серия", story), ("напоминание", when), ("остальные экраны", rest)],
    "reading": [("на слух и вслух", by_ear), ("история с выбором", choice), ("книга целиком", whole), ("слова и справка", tools_)],
    "books": [("библиотека", library), ("книга из каталога", book)],
    "looks": [("тема и размеры", looks), ("виджет", widget), ("плавность", smooth), ("живое приложение", alive), (OLD_DOOR, old_door)],
}
todo = PARTS.get(PART) or [x for p in PARTS.values() for x in p]
again = LEFT.read_text(encoding="utf8").split("\n") if LEFT.is_file() else []     # второй проход: с того места, где замолчал эмулятор
if again:
    todo = [x for x in todo if x[0] in again]
    LEFT.unlink()
    if (OUT / f"report-{PART}.txt").is_file():
        notes += [(OUT / f"report-{PART}.txt").read_text(encoding="utf8").rstrip(), "", "== эмулятор запущен заново"]
at, code, log = "запуск эмулятора", 0, None
try:
    adb("root")
    time.sleep(3)
    adb("wait-for-device")
    W, H = (int(x) for x in re.findall(r"(\d+)x(\d+)", sh("wm size"))[-1])
    say(f"Android {sh('getprop ro.build.version.release').strip()}, {W}x{H}, {sh('getprop ro.product.cpu.abilist').strip()}")
    say("   рисует: " + (", ".join(sorted(set(re.findall(r"/(gles_\w+|lib\w*(?:vulkan|vk_swiftshader)\w*)", host("cat /proc/$(pgrep -f '[q]emu-system' | head -1)/maps"))))) or "не видно") + "; " + next((x.strip() for x in sh("dumpsys SurfaceFlinger").splitlines() if "GLES:" in x), ""))
    sh("settings put global window_animation_scale 0; settings put global transition_animation_scale 0; settings put global animator_duration_scale 0")
    sh("settings put global hide_error_dialogs 1")                           # окна системы о чужих программах; падения приложения видны по журналу
    sh("svc power stayon true; input keyevent 82")
    log = subprocess.Popen(["adb", "logcat", "-v", "time"], stdin=subprocess.DEVNULL, stdout=open(LIVE, "wb"), stderr=subprocess.DEVNULL)   # (последние слова перед тишиной)
    adb("logcat", "-c")
    if not OLD:
        todo = [x for x in todo if x[1] is not update]
    if again or not todo or todo[0][1] is not update:
        at = "начало"
        stage(at, begin)
    for name, f in todo:
        at = name
        stage(name, f)
        if f is update:
            install(APK, "-r")                                              # (если прошлый выпуск не встал, проверять всё равно есть что)
except Dead as e:
    say(f"!! эмулятор замолчал: {at}: {e}")
    autopsy(at, e)
    names = [n for n, _ in todo]
    if at == OLD_DOOR:
        say("   дверь выпуска 5.0 и правда останавливает эмулятор, новая его не останавливала")
    else:
        code = 5 if again and at == again[0] and at != "обновление с прошлого выпуска" else 4
        LEFT.write_text("\n".join(names[names.index(at):] if at in names else names), encoding="utf8")
say(f"\nПадений: {len(falls)}. Не нашлось на экране: {', '.join(missed) or 'всё нашлось'}. Почти не видно: {'; '.join(faint) or 'всё видно'}.")
written()
if log:
    log.kill()
sys.exit(3 if falls else code)
