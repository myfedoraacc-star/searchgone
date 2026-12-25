"""Runs SearchGone against the fake Instagram on a connected emulator: python3 test/emulator_test.py"""
import re
import subprocess
import time
import xml.etree.ElementTree as ET


def adb(*args):
    return subprocess.run(["adb", "shell", *args], capture_output=True, text=True, timeout=60).stdout


def bounds(text=None, id=None):
    """Edges of the first view with this text in it, or with exactly this id. Needs the blocker off, or the dump fails."""
    for _ in range(10):
        adb("rm", "-f", "/sdcard/ui.xml")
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


def blocker(on):
    if on:
        adb("settings", "put", "secure", "enabled_accessibility_services", SERVICE)
    else:
        adb("settings", "delete", "secure", "enabled_accessibility_services")
    adb("settings", "put", "secure", "accessibility_enabled", "1" if on else "0")
    time.sleep(3)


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
record = bounds(id="record")

blocker(True)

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

# Screen report: record, visit the fake app, come back.
start(APP)
tap(record)
start(FAKE)
start(APP)
# Timer: set 1 minute, use it up, then try to get back in.
blocker(False)
check(bounds("search_tab"), "screen report lists Instagram's view ids")
adb("am", "force-stop", "com.searchgone")
start(APP)
tap(bounds(id="minutes"))
adb("input", "text", "1")
adb("input", "keyevent", "KEYCODE_BACK")
time.sleep(1)
tap(bounds(id="set_limit"))
tap(bounds(id="button1"))
check(bounds("of 1 minutes"), "limit saved")
blocker(True)
start(FAKE)
time.sleep(40)
check("com.instagram.android" in str(front()), "still usable before the limit", front())
time.sleep(35)
check("com.instagram.android" not in str(front()), "closed when time runs out", front())
for attempt in range(3):
    start(FAKE)
    check("com.instagram.android" not in str(front()), f"re-entry {attempt + 1} refused", front())

# No going back: raising and removing are refused after use.
blocker(False)
for value in ("60", "0"):
    start(APP)
    tap(bounds(id="minutes"))
    adb("input", "keyevent", "KEYCODE_MOVE_END")
    for _ in range(4):
        adb("input", "keyevent", "KEYCODE_DEL")
    adb("input", "text", value)
    adb("input", "keyevent", "KEYCODE_BACK")
    time.sleep(1)
    tap(bounds(id="set_limit"))
    if value != "0":
        tap(bounds(id="button1"))
    check(bounds("Time is up"), f"limit cannot be changed to {value}")
blocker(True)
start(FAKE)
check("com.instagram.android" not in str(front()), "still locked afterwards", front())
