"""Runs SearchGone against the fake Instagram on a connected emulator: python3 test/emulator_test.py"""
import re
import subprocess
import time
import xml.etree.ElementTree as ET


def adb(*args):
    return subprocess.run(["adb", "shell", *args], capture_output=True, text=True, timeout=60).stdout


def bounds(text=None, id=None):
    """Edges of the first view with this text in it, or with exactly this id. Pauses accessibility services."""
    for _ in range(10):
        adb("uiautomator", "dump", "/sdcard/ui.xml")
        dump = adb("cat", "/sdcard/ui.xml")
        if dump.startswith("<?xml"):
            for node in ET.fromstring(dump).iter("node"):
                if text and text in node.get("text") or id and node.get("resource-id").endswith(":id/" + id):
                    return [int(n) for n in re.findall(r"\d+", node.get("bounds"))]
        time.sleep(1)
    shown = re.findall(r'(?: text| resource-id)="([^"]+)"', dump)
    check(False, f"find {text or id}", shown)


def tap(b, fx=0.5, fy=0.5):
    adb("input", "tap", str(int(b[0] + (b[2] - b[0]) * fx)), str(int(b[1] + (b[3] - b[1]) * fy)))


def front():
    return re.findall(r"mCurrentFocus=.*", adb("dumpsys", "window"))


def log():
    return adb("logcat", "-d", "-s", "FakeIG:I")


def check(ok, name, detail=""):
    print(f"::{'notice' if ok else 'error'}::{'PASS' if ok else 'FAIL'} {name} {detail!r}", flush=True)
    if not ok:
        print("::error::crash log", repr(adb("logcat", "-b", "crash", "-d")[-3000:]))
        print("::error::activity log", repr(adb("logcat", "-b", "events", "-d", "-s", "wm_on_resume_called:*",
              "wm_on_create_called:*", "wm_on_destroy_called:*", "wm_finish_activity:*", "am_proc_died:*", "am_crash:*")[-3500:]))
    assert ok, name


def start(component):
    adb("am", "start", "-W", "-n", component)
    time.sleep(3)


def trace(name):
    adb("rm", "-f", "/sdcard/ui.xml")
    r = subprocess.run(["adb", "shell", "uiautomator", "dump", "/sdcard/ui.xml"], capture_output=True, text=True)
    print("::notice::TRACE", name, repr(r.stdout[-300:]), repr(r.stderr[-600:]), repr(re.findall(r' text="([^"]+)"', adb("cat", "/sdcard/ui.xml")))[:600], repr(adb("logcat", "-d", "-t", "60", "*:W")[-1800:]), flush=True)


FAKE = "com.instagram.android/.FakeActivity"
APP = "com.searchgone/.MainActivity"
SERVICE = "com.searchgone/com.searchgone.BlockerService"

start(FAKE)
search, link = bounds(id="search_tab"), bounds(id="deep_link")

# Terms gate: Agree does nothing until the box is ticked.
start(APP)
agree = bounds(id="agree")
tap(agree)
check(bounds("Terms of Service"), "agree is disabled until the box is ticked")
tap(bounds(id="check"))
tap(agree)
check(bounds("Blocking is OFF"), "terms accepted, setup screen shown")

adb("settings", "put", "secure", "enabled_accessibility_services", SERVICE)
adb("settings", "put", "secure", "accessibility_enabled", "1")
time.sleep(3)

# Explore: the button is covered edge to edge, and other routes are undone.
start(FAKE)
adb("logcat", "-c")
for fx, fy in [(0.5, 0.5), (0.05, 0.1), (0.95, 0.1), (0.05, 0.9), (0.95, 0.9)]:
    tap(search, fx, fy)
    time.sleep(0.5)
check("opened explore" not in log(), "search button cannot be tapped", log())
tap(link)
time.sleep(3)
events = re.findall(r"opened (\w+)", log())
check(events == ["explore", "feed"], "explore opened another way is sent back to feed", events)

# Timer: set 1 minute, use it up, then try to get back in.
start(APP)
trace("a resumed")
time.sleep(3)
trace("a2")
raise SystemExit(1)
tap(m)
time.sleep(1)
trace("b tapped")
adb("input", "text", "1")
trace("c typed")
adb("input", "keyevent", "KEYCODE_ESCAPE")
time.sleep(1)
trace("d escaped")
tap(bounds(id="set_limit"))
time.sleep(1)
trace("e set tapped")
tap(bounds(id="button1"))
check(bounds("of 1 minutes"), "limit saved")
start(FAKE)
time.sleep(40)
check("com.instagram.android" in str(front()), "still usable before the limit", front())
time.sleep(35)
check("com.instagram.android" not in str(front()), "closed when time runs out", front())
for attempt in range(3):
    start(FAKE)
    check("com.instagram.android" not in str(front()), f"re-entry {attempt + 1} refused", front())

# No going back: raising and removing are refused after use.
for value in ("60", "0"):
    start(APP)
    tap(bounds(id="minutes"))
    adb("input", "keyevent", "KEYCODE_MOVE_END")
    for _ in range(4):
        adb("input", "keyevent", "KEYCODE_DEL")
    adb("input", "text", value)
    adb("input", "keyevent", "KEYCODE_ESCAPE")
    time.sleep(1)
    tap(bounds(id="set_limit"))
    if value != "0":
        tap(bounds(id="button1"))
    check(bounds("Time is up"), f"limit cannot be changed to {value}")
start(FAKE)
check("com.instagram.android" not in str(front()), "still locked afterwards", front())
