"""The whole game tried by touch on a phone or an emulator.

python3 tools/play.py <debug apk> <release apk> <folder for pictures> [game | release]
The game is one picture, so the debug build says to the log (tag "eoreum") which screen is up ("screen PLAY NONE"), where its buttons are ("places 게임 시작:0.500,0.790|…", in parts of the screen),
how the run stands ("run 1 0 AIM still 16 score 0 low 8.0") and what ads and shop do. The release build says nothing: there only pictures and the absence of a crash are looked at.
"game" plays the debug build only, "release" opens the release build only (the two can run at the same time on two emulators); without a word both are done.
"""
import re, subprocess, sys, threading, time
from pathlib import Path
DEBUG, RELEASE, OUT = sys.argv[1], sys.argv[2], Path(sys.argv[3]); PART = sys.argv[4] if len(sys.argv) > 4 else "both"; OUT.mkdir(parents=True, exist_ok=True)
APP = "com.jeiel85.eoreum"; PKG = APP + ".debug"; lines = []; begun = time.time()

def adb(*a, raw=False, wait=120, ok=True):
    r = subprocess.run(["adb", *a], capture_output=True, timeout=wait)
    if ok and r.returncode: raise SystemExit(f"FAILED adb {' '.join(a)[:80]}: {r.stderr.decode(errors='replace')[:300]}")
    return r.stdout if raw else r.stdout.decode("utf-8", "replace")
def sh(c, **k): return adb("shell", c, **k)
def shot(name): (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p", raw=True)); say(f"shot {name}")
def say(s): print(f"{time.time() - begun:6.1f} {s}", flush=True)
def fail(s): shot("failed"); say("FAILED " + s); print(sh("dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'", ok=False), [(w, b) for w, b in nodes()][:12]); print("\n".join(lines[-40:])); print("crashed:", (crashed() or [None])[0], "\n" + sh(f"dumpsys activity exit-info {PKG} | head -16; pidof {PKG}", ok=False)); raise SystemExit(1)
def nodes():
    """Words and places of what the system shows (the game itself is one picture without words)."""
    xml = sh("uiautomator dump /data/local/tmp/u.xml >/dev/null 2>&1; cat /data/local/tmp/u.xml", ok=False)
    return [(w, tuple(map(int, b))) for n in re.findall(r"<node [^>]*>", xml) for w in re.findall(r'(?:text|content-desc)="([^"]+)"', n) for b in re.findall(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)]
def middle(b): sh(f"input tap {(b[0] + b[2]) // 2} {(b[1] + b[3]) // 2}")
def clear():
    """Closes what the system lays over a game at first: the note about the full screen, and a slow emulator's "isn't responding"."""
    for _ in range(4):
        b = next((b for w, b in nodes() if w in ("Got it", "Wait", "확인", "대기")), None)
        if b is None: return
        say("closed a note of the system"); middle(b); time.sleep(1)
def listen():
    p = subprocess.Popen(["adb", "logcat", "-v", "raw", "-s", "eoreum:D"], stdout=subprocess.PIPE)
    for l in p.stdout: lines.append(l.decode("utf-8", "replace").rstrip())
def last(head): return next((l for l in reversed(lines) if l.startswith(head)), "")
def until(what, test, wait=25):
    end = time.time() + wait
    while time.time() < end:
        if test(): return
        time.sleep(.1)
    fail(f"waited {wait} s for {what}; screen: {last('screen')!r}, run: {last('run')!r}")
def screen(want, wait=25): until(f"screen {want}", lambda: last("screen") == f"screen {want}", wait); time.sleep(.25)
def places(): return {n: (float(x), float(y)) for n, x, y in re.findall(r"([^|:]+):([\d.]+),([\d.]+)", last("places").removeprefix("places "))}
def touches(): return sum(l.startswith("touch ") for l in list(lines))
def press(name):
    if APP not in sh("dumpsys window | grep mCurrentFocus", ok=False): clear()
    until(f"the button {name}", lambda: name in places(), 12); x, y = places()[name]
    # (Cards slide in: a finger goes for one when it has come to rest, not for where it was a moment ago.)
    still = time.time(); end = still + 6
    while time.time() < end and time.time() - still < .7:
        time.sleep(.1); now = places().get(name, (x, y))
        if now != (x, y): x, y = now; still = time.time()
    # (The game writes down every touch it gets. While windows change places a slow emulator may give one to nobody: only then the button is pressed again.)
    for _ in range(4):
        n = touches(); sh(f"input tap {round(x * W)} {round(y * H)}"); end = time.time() + 5
        while time.time() < end:
            if touches() > n: return
            time.sleep(.05)
        say(f"no touch reached the game for {name}")
    fail(f"the game gets no touches (for the button {name})")
def run(): m = re.match(r"run (\d+) (\d+) (\w+) (\w+) (\d+) score (\d+) low (\S+)", last("run")); return m.groups() if m else None
def throw(dx, dy=-900):
    """Drags to one side and lets go; waits until the volley is over."""
    until("a glacier at rest", lambda: run() and run()[2] == "AIM" and run()[3] == "still", 20); before = int(run()[1]); x, y = W // 2, round(H * .62); sh(f"input swipe {x} {y} {min(W - 20, max(20, x + dx))} {y + dy} 260")
    until("a throw", lambda: int(run()[1]) == before + 1 or run()[2] != "AIM", 8); until("the end of a volley", lambda: run()[2] != "FLY" and run()[2] != "FREED", 90)
def cards(): return [k for k in places() if k not in ("멈춤", "다시 뽑기")]
def pick():
    """The find and the cards come up one after another; takes the first card, and a second one where the glacier was worth two."""
    screen("PLAY CARDS", 12); taken = []
    while last("screen") == "screen PLAY CARDS" and len(taken) < 2:
        # (On a slow emulator the screen takes a while to go after the last card: until then there are none.)
        until("the cards", lambda: cards() or last("screen") != "screen PLAY CARDS", 20)
        if last("screen") != "screen PLAY CARDS": break
        taken.append(cards()[0]); time.sleep(.6); press(taken[-1]); until("the card to be taken", lambda: not cards() or last("screen") != "screen PLAY CARDS", 12)
    screen("PLAY NONE"); return taken
def lose(most, then="CRUSHED"):
    """Throws flat at the walls until the glacier is down. (A run that was gone on with once ends with its result, `then`.)"""
    n = 0
    while run()[2] != "CRUSHED" and n < most:
        throw(520 if n % 2 else -520, -60); n += 1
        if run()[2] == "CLEAR": pick()
    screen(f"PLAY {then}", 40)
def kept(name): m = re.search(rf'name="{name}">([^<]*)<', sh(f"run-as {PKG} cat shared_prefs/glacier.xml", ok=False)); return m and m[1]
def crashed(): return re.search(r"FATAL EXCEPTION.*|signal \d+ \(SIG.*|ANR in com\.jeiel85.*", adb("logcat", "-d", "-b", "main,crash,system", "-t", "3000"))
def start(*extra): sh(f"am start -W -n {PKG}/{APP}.MainActivity " + " ".join(extra))

adb("logcat", "-c"); threading.Thread(target=listen, daemon=True).start()
sh("settings put secure immersive_mode_confirmations confirmed", ok=False)
# (A slow emulator's launcher likes to stop answering, and says so over the game. What happens to the game itself is read from the log: crashed().)
sh("settings put global hide_error_dialogs 1", ok=False)
# (An emulator that draws without a graphics card is slow: with fewer points the same screen goes several times as fast. A phone is left as it is.)
if "sdk" in sh("getprop ro.product.model").lower(): sh("wm size 720x1600; wm density 280"); time.sleep(3)
size = re.findall(r"(\d+)x(\d+)", sh("wm size"))[-1]; W, H = map(int, size)
adb("uninstall", PKG, ok=False); adb("install", "-r", "-g", DEBUG, wait=240); start("--ei seed 11")
screen("TITLE NONE", 60); clear(); shot("title")

def game():
    for name, over in (("기지", "CAMP"), ("과제", "GOALS"), ("전시관", "MUSEUM"), ("놀이 방법", "HOW"), ("만든 이들", "CREDITS"), ("설정", "SETTINGS")):
        press(name); screen(f"TITLE {over}"); shot(over.lower())
        if over == "MUSEUM": press("유물 1"); time.sleep(.3)
        if over != "SETTINGS": press("돌아가기") if over == "CAMP" else sh("input keyevent 4"); screen("TITLE NONE")
    press("소리"); until("sound off", lambda: kept("sound") == "off", 8); press("소리"); until("sound on", lambda: kept("sound") == "on", 8)
    press("기록 지우기"); screen("TITLE WIPE"); press("그만두기"); screen("TITLE SETTINGS"); sh("input keyevent 4"); screen("TITLE NONE"); say("pages and the back key work")

    press("게임 시작"); screen("PLAY NONE"); until("a run", lambda: run() and run()[0] == "1", 10); shot("play")
    # A drag that ends low throws nothing.
    sh(f"input swipe {W // 2} {round(H * .6)} {W // 2} {round(H * .93)} 250"); time.sleep(.6); assert run()[1] == "0", run()
    sh("input keyevent 4"); screen("PLAY PAUSE"); shot("pause"); press("계속하기"); screen("PLAY NONE")
    sh("input keyevent 3"); time.sleep(1.5); start(); screen("PLAY PAUSE", 15); press("계속하기"); screen("PLAY NONE"); say("pausing, leaving and coming back work")
    again = 0; ways = [430, -430, 250, -250, 0, 500, -500, 120, -120, 340, -340]; n = 0
    while last("screen") == "screen PLAY NONE" and n < 40:
        throw(ways[n % len(ways)]); n += 1
        if n == 2: shot("thrown")
        if run()[2] == "CLEAR": screen("PLAY CARDS", 12); break
        if run()[2] == "CRUSHED": screen("PLAY CRUSHED", 12); break
    say(f"after {n} throws: {last('screen')}, {last('run')}; the ice is drawn {last('grain') or 'as fine as the screen'}")
    if last("screen") == "screen PLAY CARDS":
        time.sleep(1.5); shot("cards"); say(f"took {pick()}"); until("the second glacier", lambda: run()[0] == "2", 10); time.sleep(1.5)
        # The system closes the game: the run is still there, before the same glacier and with the card that was taken.
        was = kept("run"); assert was and was.split(";")[2] == "2", was; low = run()[6]; again = len(lines); sh(f"am force-stop {PKG}"); start(); screen("TITLE NONE", 60); until("the run to be offered", lambda: "이어 하기" in places(), 8); shot("left"); press("이어 하기"); screen("PLAY NONE")
        until("the second glacier once more", lambda: any(l.startswith("run 2 0 AIM") for l in lines[again:]), 40); assert kept("run") == was and run()[6] == low, (was, kept("run"), low, run()); say("a run the system has closed goes on"); lose(40)
    time.sleep(.6); shot("crushed")
    # Going on for an ad, if one came (that is up to the network): the test ad is watched, closed, and the run goes on.
    until("an answer of the ads", lambda: any(l.startswith("ads reward") for l in lines[again:]), 40); say(last("ads reward"))
    if "이어 하기" in places():
        press("이어 하기"); until("the ad", lambda: last("ads reward shown") or last("ads reward closed"), 20); say("an ad is up"); time.sleep(4); shot("ad")
        end = time.time() + 75
        while time.time() < end and not last("ads reward closed"):
            if last("ads reward earned"):
                b = next((b for w, b in nodes() if re.search("close|skip|닫기|dismiss", w, re.I)), None)
                if b: middle(b)
                else: sh("input keyevent 4")
            time.sleep(2)
        until("the ad to be closed", lambda: last("ads reward closed"), 5); say(last("ads reward closed"))
        if last("ads reward closed").endswith("true"):
            screen("PLAY NONE", 15); shot("revived"); lose(40, "RESULT")
        else: screen("PLAY CRUSHED", 15); press("끝내기")
    else: press("끝내기")
    screen("PLAY RESULT", 15); time.sleep(1.2); shot("result"); save = kept("save"); say(f"kept: {save}")
    # What was tried for: every goal the game told of is kept as done, and no other.
    told = {l for l in lines if l.startswith("goal ")}; goals = kept("goals"); say(f"goals {sorted(told)}: {goals}"); assert goals and goals.startswith("1;") and goals.split(";")[1].split(",").count("1") == len(told), (told, goals)
    assert not kept("run"), kept("run"); assert save and save.startswith("2;") and int(save.split(";")[1]) > 0, save
    press("다시 하기"); screen("PLAY NONE", 20); throw(300); press("멈춤"); screen("PLAY PAUSE"); press("처음 화면으로"); screen("TITLE NONE"); assert "이어 하기" in places(), places(); shot("going"); press("이어 하기"); screen("PLAY NONE")
    sh(f"am force-stop {PKG}"); start(); screen("TITLE NONE", 60); until("the run to be offered", lambda: "이어 하기" in places(), 8); assert kept("save") == save, (kept("save"), save); say("a run left, gone on with, and the record after a restart are right")
    if (c := crashed()): fail(c[0])
    sh(f"am force-stop {PKG}")

def release():
    spot = places()["게임 시작"][1]; sh(f"am force-stop {PKG}"); adb("uninstall", APP, ok=False); adb("install", "-r", RELEASE, wait=240); sh(f"am start -W -n {APP}/.MainActivity"); time.sleep(9); clear(); shot("release-title")
    x, y = .5, spot; sh(f"input tap {round(x * W)} {round(y * H)}"); time.sleep(2.5); sh(f"input swipe {W // 2} {round(H * .62)} {W // 2 + 380} {round(H * .25)} 300"); time.sleep(1.2); shot("release-play")
    a, b = ((OUT / f"release-{n}.png").stat().st_size for n in ("title", "play")); assert min(a, b) > 300_000, f"pictures of the release build are nearly empty: {a}, {b}"
    assert APP in sh("dumpsys activity activities | grep -m1 ResumedActivity"), "the release build is not in front"
    if (c := crashed()): fail(c[0])

if PART != "release": game()
if PART != "game": release()
say("everything passed")
