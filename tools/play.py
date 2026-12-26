"""Plays the ice-breaking game by touch on a 1080x2400 phone emulator and keeps screenshots.

python tools/play.py <debug apk> <re-signed release apk> <output folder> [play | shell]
Two parts that do not need each other (CI runs them side by side): "play" is the rink itself; "shell" is what is around it (see tools/shell.py): the title and its pages, the pause, the ads, the release build. Without a part named, both.
The rink is a picture. What happens on it is read from what the debug build writes to the log (tag "eoreum": "field L T u W" (the field's left and top on the screen,
thousandths of a pixel to its measure, the screen's width), "sent 432" (the plank's place in tenths), "broke 23 10" (blocks left, score), "fish out", "fish got 60", "fish lost",
"dropped 2" (snowballs left), "cleared 1 340", "sheet 2", "over 230 0 1" (score, sheets cleared, fish caught), "held", "resumed", "go" (counted after a pause), "again", "leave").
This part opens the rink at once, on a game that is known, without ads (--ei seed N --ez ads false).
The script does not follow the snowball with the plank (it sees the game only through the log, late). It checks that the plank goes where the finger is, that letting go sends the snowball,
that the score is what the blocks broken make it, that the game can be held and gone on with, and that three dropped snowballs end it and are written down.
"""
import queue, re, subprocess, sys, threading, time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent)); import shell

DEBUG, RELEASE, OUT = sys.argv[1], sys.argv[2], Path(sys.argv[3]); PART = sys.argv[4] if len(sys.argv) > 4 else ""
PKG = "com.jeiel85.eoreum.debug"
OUT.mkdir(parents=True, exist_ok=True)
HAPPENED = ("sent", "broke", "fish", "dropped", "cleared", "sheet", "over", "held", "resumed", "go", "again")
HINT, RULES = "좌우로 끌어 자리를", "널빤지로 눈덩이를"
# As in core/Ice.kt.
FIELD_W, FIELD_H, PLANK, BALLS = 100, 180, 12, 3

def adb(*a, raw=False, wait=240):
    # A command the emulator never answers is named at once, instead of holding the whole run until its time is up.
    try: r = subprocess.run(["adb", *a], capture_output=True, check=True, timeout=wait).stdout
    except subprocess.TimeoutExpired: print(f"FAILED adb {' '.join(a)[:90]} gave no answer in {wait} s", flush=True); raise
    return r if raw else r.decode("utf-8", "replace")
def sh(c): return adb("shell", c)
def shot(name): (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p", raw=True)); print("shot", name, flush=True)
def save(): return sh(f"run-as {PKG} cat shared_prefs/play.xml 2>/dev/null || true") if PKG.endswith(".debug") else ""

class Log:
    """What the debug build says as it happens, each word with the moment it arrived here."""
    def __init__(self):
        subprocess.run(["adb", "logcat", "-c"], check=False, timeout=60)
        self.p = subprocess.Popen(["adb", "logcat", "-v", "raw", "-s", "eoreum:D"], stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)
        self.q = queue.Queue(); self.all = []; self.box = None
        threading.Thread(target=self.read, daemon=True).start()
    def read(self):
        for line in self.p.stdout: self.q.put((time.time(), line.decode("utf-8", "replace").split()))
    def take(self, wait=0.0):
        """Takes in what was said since the last call; waits up to `wait` seconds for the first of it."""
        got = []
        try:
            got.append(self.q.get(timeout=wait) if wait > 0 else self.q.get_nowait())
            while True: got.append(self.q.get_nowait())
        except queue.Empty: pass
        for t, w in got:
            if not w: continue
            if w[0] == "field" and len(w) == 5: self.box = tuple(int(v) for v in w[1:])
            elif w[0] in HAPPENED: self.all.append((t, w))
    def said(self, word, since=0.0, until=None): self.take(); return [w for t, w in self.all if w[0] == word and t >= since and (until is None or t < until)]
    def wait(self, word, seconds, since):
        """The first time `word` is said after the moment `since`, waited for up to some seconds from now; None if it is not said."""
        end = time.time() + seconds
        while True:
            x = self.said(word, since)
            if x or time.time() >= end: return x[0] if x else None
            self.take(.3)

def screen(tries=4):
    xml = sh("uiautomator dump /data/local/tmp/u.xml >/dev/null 2>&1; cat /data/local/tmp/u.xml 2>/dev/null; rm -f /data/local/tmp/u.xml")
    # Another app of the emulator that hangs puts its dialog over the rink: it is told to wait. A screen that could not be read is read again.
    m = re.search(r'text="Wait"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
    if m and tries: x0, y0, x1, y1 = map(int, m.groups()); sh(f"input tap {(x0 + x1) // 2} {(y0 + y1) // 2}"); time.sleep(1); return screen(tries - 1)
    if "<node" not in xml and tries: time.sleep(.3); return screen(tries - 1)
    return xml
def tap(p, rest=.15): sh(f"input tap {int(p[0])} {int(p[1])}"); time.sleep(rest)
def check(ok, what, seconds=8):
    """ok may be a function: it is then asked again for a few seconds."""
    if callable(ok):
        end = time.time() + seconds; good = ok()
        while not good and time.time() < end: time.sleep(.4); good = ok()
        ok = good
    print("ok" if ok else "FAILED", what, flush=True)
    if not ok:
        shot("failed"); xml = screen(); (OUT / "failed.xml").write_text(xml, "utf-8")
        print("on the screen:", says(xml)[:30], "| saved:", saved(), "| the log's last words:", [" ".join(w) for t, w in log.all[-25:]], flush=True)
        raise SystemExit(what)
def nodes(xml):
    out = []
    for n in re.findall(r"<node [^>]*>", xml):
        words = re.search(r'content-desc="([^"]+)"', n) or re.search(r'text="([^"]+)"', n); b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        if words and b: out.append((words[1], tuple(int(v) for v in b.groups())))
    return out
def says(xml=None): return [w for w, b in nodes(xml or screen())]
def middle(b): return ((b[0] + b[2]) / 2, (b[1] + b[3]) / 2)
def find(words, xml=None, starts=False):
    b = next((b for w, b in nodes(xml or screen()) if (w.startswith(words) if starts else w == words)), None)
    return middle(b) if b else None
def named(words, xml=None, starts=False): return find(words, xml, starts) is not None
def rink(xml=None):
    """The rink as the screen tells it: the snowballs left, the score, and which panel is up. None while it cannot be read."""
    xml = xml or screen(); g = {"xml": xml, "balls": None, "score": None, "panel": None}
    for w in says(xml):
        if x := re.fullmatch(r"남은 눈덩이 (\d+)개", w): g["balls"] = int(x[1])
        elif x := re.fullmatch(r"점수 (\d+)", w): g["score"] = int(x[1])
        elif w == "다시 하기": g["panel"] = "end"
        elif w == "계속하기": g["panel"] = "held"
        elif w.startswith(RULES): g["panel"] = "rules"
    return g if g["balls"] is not None and g["score"] is not None else None
def saved():
    """What is written down (the debug build only): the best score, the most sheets cleared, games played to the end."""
    b = re.search(r'name="best">1;(\d+);(\d+);(\d+)<', save()); return tuple(int(v) for v in b.groups()) if b else None
def start(fresh=False, seed=7):
    """Opens the game on a game of its own, `fresh` with nothing written down at all (the debug build only). Gives the rink as it came up."""
    sh("input keyevent 3"); time.sleep(.6); sh(f"am force-stop {PKG}")
    if fresh: subprocess.run(["adb", "shell", f"run-as {PKG} sh -c 'rm -f shared_prefs/play.xml'"], check=True)
    sh(f"am start -W -n {PKG}/com.jeiel85.eoreum.ui.MainActivity --ei seed {seed} --ez ads false"); began = time.time(); g = rink()
    while not g:
        if time.time() - began > 40: check(False, "the rink came up")
        time.sleep(1); g = rink()
    return g
def px(across):
    """The place on the screen of a place across the field."""
    return log.box[0] + across * log.box[2] / 1000
def left(since):
    """The snowballs left, as the log makes them: each one dropped is one less, each sheet cleared gives one back, up to three."""
    n = BALLS
    for at, w in log.all:
        if at >= since and w[0] == "dropped": n = int(w[1])
        elif at >= since and w[0] == "sheet": n = min(BALLS, n + 1)
    return n
def drag(a, b, ms=700):
    """A finger put down at a place across the field, moved to another and lifted, low on the screen. Gives the log's "sent" line if the lift sent a snowball off."""
    t = time.time(); y = int(HIGH * .86); sh(f"input swipe {int(px(a))} {y} {int(px(b))} {y} {ms}"); return log.wait("sent", 3, t)

if PART in ("", "play"):
    adb("install", "-r", DEBUG); log = Log(); WIDE, HIGH = (int(v) for v in re.search(r"(\d+)x(\d+)", sh("wm size")).groups())
    g = start(fresh=True); shot("1-start"); log.take()
    check(g["balls"] == BALLS and g["score"] == 0 and g["panel"] is None and named(HINT, g["xml"], starts=True), "a new game waits: three snowballs, no points")
    b = log.box; check(b is not None and 0 <= b[0] < WIDE / 2 and 0 < b[1] < HIGH / 2 and b[2] > 1000 and b[0] + FIELD_W * b[2] / 1000 <= WIDE + 1 and b[1] + FIELD_H * b[2] / 1000 <= HIGH + 1 and saved() is None, f"the field is on the screen ({b}), and nothing is written down yet")
    def goes_on(what):
        """계속하기 is touched: the panel goes, three numbers are counted, and only then does the snowball fly on."""
        t = time.time(); tap(find("계속하기")); check(log.wait("resumed", 3, t) is not None, f"{what}: 계속하기"); check(log.wait("go", 6, t) is not None, f"{what}: counted, it goes on"); check(lambda: (lambda s: s is not None and s["panel"] is None)(rink()), f"{what}: the panel is gone")

    # The plank goes where the finger is, also to the field's side, and letting go sends the snowball from there.
    t0 = time.time(); g = start(); log.take()
    w = drag(30, 70); check(w is not None and abs(int(w[1]) / 10 - 70) <= 2, f"dragged to 70 across and let go, the snowball is sent from there: {w}"); sends = 1
    # Back while it is on its way holds the game: nothing happens until it is gone on with.
    time.sleep(.5); sh("input keyevent 4"); check(log.wait("held", 3, t0) is not None, "back holds the game"); check(lambda: (rink() or {}).get("panel") == "held", "and says so"); shot("3-held")
    log.take(2.5); n = max(k for k, (a, x) in enumerate(log.all) if x[0] == "held"); after = [x for a, x in log.all[n + 1:] if x[0] in HAPPENED]; check(not after, f"held, nothing happens after it: {after}")
    goes_on("held by back")
    # The plank is left where it is: sooner or later the snowball is dropped; sent off again each time, three are dropped and the game is over.
    deadline = time.time() + 420; away = False
    while not log.said("over", t0):
        check(time.time() < deadline, f"the game comes to an end with the plank left alone ({len(log.said('dropped', t0))} dropped)")
        if 1 + len(log.said("dropped", t0)) + len(log.said("sheet", t0)) > sends:
            g = rink(); check(g is not None and g["balls"] == left(t0), f"the snowballs left are what the log makes them ({left(t0)}): {g and g['balls']}")
            w = drag(50, 50); check(w is not None and abs(int(w[1]) / 10 - 50) <= 2, f"a touch sends the next one off: {w}"); sends += 1
            if not away:
                # Leaving the game while it is on its way holds it too.
                away = True; t = time.time(); time.sleep(.4); sh("input keyevent 3"); check(log.wait("held", 4, t) is not None, "leaving holds the game"); time.sleep(1)
                sh(f"am start -W -n {PKG}/com.jeiel85.eoreum.ui.MainActivity --ez ads false"); check(lambda: (rink() or {}).get("panel") == "held", "come back to, it is still held", 20)
                goes_on("left and come back to")
        log.take(1)
    over = log.said("over", t0)[-1]; S, N, F = int(over[1]), int(over[2]), int(over[3]); broke = log.said("broke", t0); got = [w for w in log.said("fish", t0) if w[1] == "got"]
    check(len(broke) >= 1 and S == 10 * len(broke) + 50 * len(got) + 100 * len(log.said("cleared", t0)) and F == len(got) and N == len(log.said("cleared", t0)), f"the score is what was broken and caught: {over}, {len(broke)} blocks, {len(got)} fish")
    check(all(int(a[1]) - 1 == int(b[1]) for a, b in zip(broke, broke[1:]) if not log.said("sheet", t0)), "each block broken is one block less")
    check(lambda: (rink() or {}).get("panel") == "end", "the end panel comes up"); g = rink(); shot("4-end")
    check(named(f"{S}점", g["xml"]) and named(f"다 깬 얼음 판 {N} · 받은 물고기 {F}", g["xml"]) and g["balls"] == 0 and g["score"] == S and named(f"최고 {S}점", g["xml"]) and not named("새 기록", g["xml"]), "the panel says how the game went; a first game beats nothing")
    check(lambda: saved() == (S, N, 1), "written down")
    check(drag(30, 60) is None and (rink() or {}).get("panel") == "end", "after the end nothing is sent")
    t = time.time(); tap(find("다시 하기", g["xml"])); check(log.wait("again", 5, t) is not None, "again"); g = rink()
    check(g is not None and g["panel"] is None and g["balls"] == BALLS and g["score"] == 0 and not named(HINT, g["xml"], starts=True), "a new game waits, and the first hint is gone")
    w = drag(88, 99); check(w is not None and int(w[1]) / 10 <= FIELD_W - PLANK + .2 and int(w[1]) / 10 >= FIELD_W - PLANK - 2, f"dragged to the very side, the plank stops at the field's edge: {w}")

    # Other shapes of screen: opened anew in each, the field is on the screen and the plank goes where the finger is.
    def whole(what, wide, high):
        global WIDE, HIGH
        log.take(); log.box = None; g = start(); log.take(); b = log.box; WIDE, HIGH = wide, high
        shot(what.replace(" ", "-")); check(b is not None and b[0] >= 0 and b[1] > 0 and b[0] + FIELD_W * b[2] / 1000 <= wide + 1 and b[1] + FIELD_H * b[2] / 1000 <= high + 1 and g["panel"] is None, f"{what}: the field is on the screen ({b})")
        w = drag(40, 60); check(w is not None and abs(int(w[1]) / 10 - 60) <= 2, f"{what}: the plank goes where the finger is, and the snowball is sent: {w}")
    W0, H0 = WIDE, HIGH
    sh("wm size 720x1280; wm density 320"); time.sleep(2); whole("a small phone", 720, 1280)
    sh("wm size reset; wm density reset; settings put system accelerometer_rotation 0; settings put system user_rotation 1"); time.sleep(3); whole("on its side", H0, W0)
    sh("settings put system user_rotation 0"); time.sleep(3); sh("settings put system font_scale 1.3"); time.sleep(2); whole("large letters", W0, H0)
    sh("settings put system font_scale 1.0"); time.sleep(1); WIDE, HIGH = W0, H0
    # (Only this app's crashes: another app of the emulator may well have crashed meanwhile.)
    crashes = adb("logcat", "-b", "crash", "-d"); bad = [l for l in crashes.splitlines() if "com.jeiel85.eoreum" in l]
    check(not bad, f"nothing crashed: {bad[:3]}")

if PART in ("", "shell"):
    def send(): sh("input swipe 432 2060 648 2060 500")
    def begin(): mark = shell.log.note(); send(); shell.check(shell.log.heard("sent", 5, mark) is not None, "a snowball is sent"); time.sleep(.6)
    def finish():
        # The plank is left where it is: each snowball sent is dropped sooner or later.
        end = time.time() + 420; mark = shell.log.note()
        while not shell.log.heard("over", 1, mark):
            shell.check(time.time() < end, "the game comes to an end with the plank left alone"); send(); time.sleep(1.5)
    def released():
        send(); shell.check(lambda: any((m := re.fullmatch(r"점수 (\d+)", w)) and int(m[1]) > 0 for w, b in shell.nodes(shell.screen())), "a snowball is sent and breaks ice in the release build", 40)
    shell.run(shell.Game(tag="eoreum", name="얼음 깨기", out=OUT, debug=DEBUG, release=RELEASE, how=["끌어서 옮기고", "다음"], rules=RULES, begin=begin, finish=finish, playing=lambda xml: shell.named("남은 눈덩이", xml, starts=True), released=released))
print("all good", flush=True)
