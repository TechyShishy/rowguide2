#!/usr/bin/env python3
"""End-to-end check of the installed debug app on the test emulator.

Drives the real screens with adb (system file picker, force-stop, airplane mode) while the host
plays Bead Manager and a second device against the Firebase emulators.

Needs: the emulator booted, `npm run emulators`, and
`./gradlew installDebug -PfirebaseEmulator=true`.
Usage: e2e/run.py SCREENSHOT_DIR
"""
import gzip
import json
import os
import re
import subprocess
import sys
import tempfile
import time
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET

SERIAL = os.environ.get("ANDROID_SERIAL", "emulator-5580")
# These scripts clear app data, so they never run against a physical device.
if not re.fullmatch(r"emulator-\d+", SERIAL):
    sys.exit(f"ANDROID_SERIAL is {SERIAL!r}: the end-to-end scripts only run against an emulator.")
ADB = os.path.join(os.environ.get("ANDROID_HOME", os.path.expanduser("~/Android/Sdk")), "platform-tools/adb")
PACKAGE = "com.techyshishy.rowguide2.debug"
ACTIVITY = f"{PACKAGE}/com.techyshishy.rowguide2.MainActivity"
PROJECT = "demo-rowguide"
FIRESTORE = f"http://127.0.0.1:8080/v1/projects/{PROJECT}/databases/(default)/documents"
AUTH = "http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1"
SHOTS = sys.argv[1] if len(sys.argv) > 1 else tempfile.mkdtemp()


def adb(*args, binary=False):
    result = subprocess.run([ADB, "-s", SERIAL, *args], capture_output=True, check=True)
    return result.stdout if binary else result.stdout.decode(errors="replace")


def shell(command):
    return adb("shell", command)


def nodes():
    for _ in range(5):
        out = adb("exec-out", "uiautomator dump /dev/tty")
        start, end = out.find("<?xml"), out.rfind("</hierarchy>")
        if start >= 0 and end > 0:
            return list(ET.fromstring(out[start:end + len("</hierarchy>")]).iter("node"))
        time.sleep(1)
    raise AssertionError("no UI dump")


def matches(node, tag=None, text=None, desc=None):
    if tag is not None:
        return node.get("resource-id") == tag
    if text is not None:
        return text in node.get("text", "")
    return desc in node.get("content-desc", "")


def find(timeout=20, **query):
    end = time.time() + timeout
    while True:
        found = [n for n in nodes() if matches(n, **query)]
        if found:
            return found[0]
        if time.time() > end:
            shot("failure")
            raise AssertionError(f"not on screen: {query}")
        time.sleep(0.5)


def present(**query):
    return any(matches(n, **query) for n in nodes())


def tap(**query):
    node = find(**query)
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
    shell(f"input tap {(x1 + x2) // 2} {(y1 + y2) // 2}")
    time.sleep(0.8)


def shot(name):
    with open(os.path.join(SHOTS, f"{name}.png"), "wb") as out:
        out.write(adb("exec-out", "screencap", "-p", binary=True))


def check(case, condition, evidence):
    print(f"{'PASS' if condition else 'FAIL'} case {case}: {evidence}", flush=True)
    if not condition:
        shot(f"fail-case-{case}")
        sys.exit(1)


def launch():
    shell(f"am start -W -n {ACTIVITY}")
    time.sleep(2)


def network(on):
    shell(f"cmd connectivity airplane-mode {'disable' if on else 'enable'}")
    time.sleep(6 if on else 2)


# ---- fixtures ----

def pattern(rows=36, width=12):
    """A synthetic peyote chevron; row 1 and 2 combine."""
    keys = "ABCDE"
    result = []
    for r in range(rows):
        beads = [keys[((abs(width // 2 - i) + r // 2) // 2) % len(keys)] for i in range(width)]
        steps = []
        for key in beads:
            if steps and steps[-1]["description"] == key:
                steps[-1]["count"] += 1
            else:
                steps.append({"id": len(steps) + 1, "count": 1, "description": key})
        result.append({"id": r + 1, "steps": steps})
    return result


COLORS = {"A": "DB0723", "B": "DB0200", "C": "DB0010", "D": "DB0730", "E": "#f59e0bff"}


def rgp(name):
    body = {"version": 2, "name": name, "rows": pattern(), "colorMapping": COLORS}
    return gzip.compress(json.dumps(body).encode())


def push(name, data):
    with tempfile.NamedTemporaryFile(delete=False) as file:
        file.write(data)
    adb("push", file.name, f"/sdcard/Download/{name}")
    os.unlink(file.name)


def pick(name):
    """Imports a file from Downloads through the system file picker."""
    tap(tag="import")
    if not present(text=name):
        tap(desc="Show roots")
        tap(text="Downloads")
    tap(text=name)
    time.sleep(2)


# ---- Firebase emulator, as Bead Manager and a second device ----

def http(url, body=None, method=None, token="owner"):
    data = None if body is None else json.dumps(body).encode()
    request = urllib.request.Request(url, data=data, method=method)
    request.add_header("Authorization", f"Bearer {token}")
    request.add_header("Content-Type", "application/json")
    request.add_header("User-Agent", "rowguide-e2e")
    with urllib.request.urlopen(request) as response:
        return json.loads(response.read() or b"{}")


def value(v):
    if isinstance(v, bool):
        return {"booleanValue": v}
    if isinstance(v, int):
        return {"integerValue": str(v)}
    if isinstance(v, float):
        return {"doubleValue": v}
    if isinstance(v, str):
        return {"stringValue": v}
    if isinstance(v, list):
        return {"arrayValue": {"values": [value(i) for i in v]}}
    return {"mapValue": {"fields": {k: value(i) for k, i in v.items()}}}


def write(path, fields):
    http(f"{FIRESTORE}/{path}", {"fields": {k: value(v) for k, v in fields.items()}}, "PATCH")


def read(path):
    try:
        return http(f"{FIRESTORE}/{path}").get("fields", {})
    except urllib.error.HTTPError as error:
        if error.code == 404:
            return None
        raise


def tester_uid():
    token = urllib.parse.quote(json.dumps({"sub": "tester", "email": "tester@example.com", "email_verified": True}))
    response = http(
        f"{AUTH}/accounts:signInWithIdp?key=demo-key",
        {"postBody": f"id_token={token}&providerId=google.com", "requestUri": "http://localhost",
         "returnSecureToken": True},
        "POST",
    )
    return response["localId"]


def reset_emulators():
    http(f"http://127.0.0.1:8080/emulator/v1/projects/{PROJECT}/databases/(default)/documents", method="DELETE")
    http(f"http://127.0.0.1:9099/emulator/v1/projects/{PROJECT}/accounts", method="DELETE")


def main():
    os.makedirs(SHOTS, exist_ok=True)
    reset_emulators()
    network(True)
    shell(f"pm clear {PACKAGE}")
    shell("rm -f /sdcard/Download/*.rgp /sdcard/Download/*.pdf")
    push("Chevron.rgp", rgp("Chevron"))
    push("chart.pdf", b"%PDF-1.7\n%%EOF\n")

    launch()
    find(tag="import")
    shot("01-empty")

    pick("chart.pdf")
    check(5, present(text="Bead Manager"), "a PDF picked in the system picker is refused, naming Bead Manager")
    shot("02-pdf-refused")
    tap(text="OK")
    check(5, present(text="No projects yet"), "nothing saved and the list stays usable")

    pick("Chevron.rgp")
    find(tag="next-step")
    for _ in range(3):
        tap(tag="forward-n")
    tap(tag="next-row")
    tap(tag="next-row")
    tap(tag="next-step")
    tap(tag="mark-switch")
    tap(tag="step:3:2")
    tap(tag="mark-switch")
    tap(tag="menu")
    tap(text="Project options")
    tap(text="Show L/R")
    tap(text="Close")
    before = (find(tag="progress").get("text"), find(tag="bead-count").get("text"))
    shot("03-following")

    shell(f"am force-stop {PACKAGE}")
    launch()
    find(tag="next-step")
    after = (find(tag="progress").get("text"), find(tag="bead-count").get("text"))
    marked = present(desc="marked rose")
    sides = present(desc="hold right") and present(desc="hold left")
    check(9, before == after and marked and sides,
          f"after force-stop the same project reopens at {after}, with the mark and L/R")
    shot("04-after-relaunch")

    # Out of the way, so the export gets its exact name.
    shell("rm /sdcard/Download/Chevron.rgp")
    tap(tag="menu")
    tap(text="Export to Downloads")
    find(text="Saved Chevron.rgp")
    tap(text="OK")
    body = json.loads(gzip.decompress(adb("exec-out", "cat /sdcard/Download/Chevron.rgp", binary=True)))
    check(6, body["version"] == 2 and "id" not in body and "image" not in body and body["rows"] == pattern()
          and body["markedSteps"] and body["colorMapping"] == COLORS,
          f"Chevron.rgp in Downloads is version 2, no id or image, same rows and colors, position {body['position']}")

    tap(tag="menu")
    tap(text="Details")
    find(tag="picture")
    shot("05-details")
    tap(tag="back")
    tap(tag="menu")
    tap(text="Colors and beads")
    find(tag="color:A")
    shot("06-colors")
    tap(tag="back")
    tap(tag="back")

    # Bead Manager data for the account the emulator build signs in as.
    uid = tester_uid()
    root = f"users_debug/{uid}"
    write(f"{root}/projects/bm1", {"name": "Sunrise cuff", "rowCount": 36, "colorMapping": COLORS})
    http(f"{FIRESTORE}:commit", {"writes": [{
        "transform": {"document": f"projects/{PROJECT}/databases/(default)/documents/{root}/projects/bm1",
                      "fieldTransforms": [{"fieldPath": "createdAt", "setToServerValue": "REQUEST_TIME"}]}}]}, "POST")
    write(f"{root}/projects/bm1/grid/0", {"rows": pattern()})
    write(f"{root}/inventory/DB0723", {"quantityGrams": 5.0})
    write(f"{root}/inventory/DB0200", {"quantityGrams": 0.1})

    tap(tag="settings")
    tap(tag="sign-in")
    find(tag="sign-out")
    tap(tag="back")
    find(tag="project:Sunrise cuff")
    shot("07-projects")
    tap(tag="project:Sunrise cuff")
    find(tag="next-step")
    tap(tag="next-row")
    time.sleep(3)
    cloud = read(f"{root}/projects/bm1/progress/current")
    check(13, cloud is not None and present(tag="menu"),
          f"a Bead Manager project's progress reaches the cloud (revision {cloud['revision']['integerValue']})")
    tap(tag="menu")
    check(13, not present(text="Rename") and not present(text="Delete"), "no rename or delete for it")
    shell("input keyevent KEYCODE_BACK")

    tap(tag="menu")
    tap(text="Colors and beads")
    for _ in range(2):
        shell("input swipe 1200 1300 1200 300 300")
    find(tag="needs")
    shot("08-bead-needs")
    check(15, present(text="DB0723") and present(text="Not matched to inventory"),
          "need / have / short listed per Delica code, hex color listed as unmatched")
    tap(tag="back")

    # Offline change behind a newer one: the other device goes further while we move a little.
    network(False)
    tap(tag="next-step")
    offline = find(tag="progress").get("text")
    write(f"{root}/projects/bm1/progress/current", {
        "position": {"row": 20, "step": 0}, "complete": False, "combine": True, "markedSteps": {}, "markedRows": {},
        "combinedMarkedSteps": {}, "combinedMarkedRows": {}, "revision": 50, "deviceId": "phone",
        "changedAt": int(time.time() * 1000)})
    network(True)
    find(tag=None, text="Which position should be kept?", timeout=45)
    shot("09-conflict")
    check(14, present(text="Row 21, step 1"), f"offline at {offline}; reconnecting asks before moving")
    tap(text="Use the other")
    check(14, "Rows 20 / 36" in find(tag="progress").get("text"), "the chosen position is shown")

    shell(f"am force-stop {PACKAGE}")
    network(False)
    launch()
    check(9, "Rows 20 / 36" in find(tag="progress").get("text"),
          "the shared project reopens offline after a force-stop")
    network(True)

    tap(tag="back")
    tap(tag="settings")
    tap(tag="delete-account")
    find(text="bead inventory")
    shot("10-delete-account")
    tap(text="Delete everything")
    find(text="have been deleted", timeout=60)
    tap(text="OK")
    left = [read(p) for p in (f"{root}/projects/bm1", f"{root}/projects/bm1/progress/current",
                              f"{root}/inventory/DB0723")]
    tap(tag="back")
    check(16, left == [None, None, None] and present(tag="project:Chevron")
          and not present(tag="project:Sunrise cuff"),
          "account documents gone from the emulator; the local project remains")
    print(f"screenshots: {SHOTS}")


if __name__ == "__main__":
    main()
