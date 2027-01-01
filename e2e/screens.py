#!/usr/bin/env python3
"""The pattern-following acceptance cases, checked on the installed debug app's screens.

Needs the booted emulator and an installed debug build; see run.py, whose helpers this uses.
Usage: e2e/screens.py SCREENSHOT_DIR
"""
import gzip
import json
import re
import struct
import time
import zlib

import run as e


def row(number, runs):
    steps = []
    for index, token in enumerate(runs.split(), 1):
        count, key = re.fullmatch(r"(\d*)(\D+)", token).groups()
        steps.append({"id": index, "count": int(count or 1), "description": key})
    return {"id": number, "steps": steps}


def add(name, rows, colors):
    body = {"version": 2, "name": name, "rows": rows, "colorMapping": colors}
    e.push(f"{name}.rgp", gzip.compress(json.dumps(body).encode()))
    e.pick(f"{name}.rgp")
    e.find(tag="next-step")


def steps(row_index):
    """The text of each step chip in a row, in order."""
    found = {}
    for node in e.nodes():
        tag = node.get("resource-id")
        if tag.startswith(f"step:{row_index}:"):
            texts = [c.get("text") for c in node.iter("node") if c.get("text", "").startswith("(")]
            found[int(tag.split(":")[2])] = texts[0]
    return [found[i] for i in sorted(found)]


# A control's description and state are reported on a node sharing its bounds, not on the
# node that carries its id.
def twins(nodes, tagged):
    return [n for n in nodes if n.get("bounds") == tagged.get("bounds")]


def description(tag):
    tagged = e.find(tag=tag)
    return "".join(n.get("content-desc") for n in twins(e.nodes(), tagged))


def header(row_index):
    return description(f"row:{row_index}")


def selected_steps():
    # Android reports a selected step as "checked".
    return [
        n.get("resource-id") for n in e.nodes()
        if n.get("resource-id").startswith("step:") and n.get("checked") == "true"
    ]


def current():
    found = selected_steps()
    return found[0] if found else None


def progress():
    return e.find(tag="progress").get("text")


def press(label):
    """Taps the control whose text is exactly [label]; dialog titles contain button words."""
    node = next(n for n in e.nodes() if n.get("text") == label)
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
    e.shell(f"input tap {(x1 + x2) // 2} {(y1 + y2) // 2}")
    time.sleep(0.8)


def options(*labels):
    e.tap(tag="menu")
    e.tap(text="Project options")
    for label in labels:
        e.tap(text=label)
    e.tap(text="Close")


def pixels(png):
    """Decodes an 8-bit RGBA or RGB screenshot into (width, height, rows of RGB tuples)."""
    position, data = 8, b""
    width = height = channels = 0
    while position < len(png):
        length, kind = struct.unpack(">I4s", png[position:position + 8])
        chunk = png[position + 8:position + 8 + length]
        if kind == b"IHDR":
            width, height = struct.unpack(">II", chunk[:8])
            channels = {2: 3, 6: 4}[chunk[9]]
        elif kind == b"IDAT":
            data += chunk
        position += 12 + length
    raw, stride = zlib.decompress(data), width * channels
    rows, previous = [], bytearray(stride)
    for y in range(height):
        kind = raw[y * (stride + 1)]
        line = bytearray(raw[y * (stride + 1) + 1:(y + 1) * (stride + 1)])
        for i in range(stride):
            a = line[i - channels] if i >= channels else 0
            b = previous[i]
            c = previous[i - channels] if i >= channels else 0
            if kind == 1:
                line[i] = (line[i] + a) & 255
            elif kind == 2:
                line[i] = (line[i] + b) & 255
            elif kind == 3:
                line[i] = (line[i] + (a + b) // 2) & 255
            elif kind == 4:
                p = a + b - c
                pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                line[i] = (line[i] + (a if pa <= pb and pa <= pc else b if pb <= pc else c)) & 255
        rows.append([tuple(line[x:x + 3]) for x in range(0, stride, channels)])
        previous = line
    return width, height, rows


def picture_matches():
    """Case 11: each bead cell on screen has the color Bead Manager's geometry puts there."""
    node = e.find(tag="picture")
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
    # Rows "A B" and "Z H" (Z has no color) make a 12 by 6 image, fitted and centered.
    scale = min((x2 - x1) / 12, (y2 - y1) / 6)
    left, top = (x1 + x2 - 12 * scale) / 2, (y1 + y2 - 6 * scale) / 2
    expected = ["AAA...BBB...", "AAA...BBB...", "AAAHHHBBB...", "AAAHHHBBB...", "...HHH......", "...HHH......"]
    colors = {"A": (0xC0, 0, 0), "B": (0, 0x80, 0), "H": (0, 0, 0xC0)}
    _, _, image = pixels(e.adb("exec-out", "screencap", "-p", binary=True))
    background = image[int(top + scale / 2)][int(left + 3.5 * scale)]
    wrong = []
    for y, line in enumerate(expected):
        for x, key in enumerate(line):
            seen = image[int(top + (y + 0.5) * scale)][int(left + (x + 0.5) * scale)]
            want = colors.get(key, background)
            if max(abs(a - b) for a, b in zip(seen, want)) > 8:
                wrong.append((x, y, key, seen))
    return not wrong, wrong[:4]


def main():
    e.os.makedirs(e.SHOTS, exist_ok=True)
    e.network(True)
    e.shell(f"pm clear {e.PACKAGE}")
    e.shell("rm -f /sdcard/Download/*.rgp /sdcard/Download/*.pdf")
    e.launch()

    add("Combine", [row(1, "A B C D"), row(2, "E F G H"), row(3, "2A 2B"), row(4, "C 3D"), row(5, "4A")], {})
    combined = steps(0)
    e.check(1, combined == [f"(1){k}" for k in "EDFCGBHA"], f"rows 1 & 2 show as {''.join(s[-1] for s in combined)}")
    options("Combine rows 1 & 2")
    # Row 1 is current and open; open row 2 beside it.
    e.tap(tag="row:1")
    first, second = steps(0), steps(1)
    e.check(1, [s[-1] for s in first] == list("ABCD") and [s[-1] for s in second] == list("EFGH"),
            "toggled back to A B C D and E F G H")
    options("Combine rows 1 & 2")

    options("Show L/R")
    alternating = [header(i).split(", ")[1] for i in (0, 2, 3, 4)]
    e.check(3, alternating == ["hold left", "hold right", "hold left", "hold right"], f"starting L: {alternating}")
    options("Start on the right")
    right = [header(i).split(", ")[1] for i in (0, 2, 3)]
    e.check(3, right == ["hold right", "hold left", "hold right"], f"starting R: {right}")
    options("Start on the right", "Same side every row")
    constant = [header(i).split(", ")[1] for i in (0, 2, 3, 4)]
    e.check(3, constant == ["hold left"] * 4, f"constant L: {constant}")

    e.tap(tag="prev-step")
    e.check(7, current() == "step:0:0", "back at the very first step changes nothing")
    for _ in range(3):
        e.tap(tag="forward-n")
    e.check(8, current() == "step:0:7", "forward N stops at the end of the row")
    e.tap(tag="next-step")
    e.check(7, current() == "step:2:0", "next at a row's last step selects the next row's first")
    e.tap(tag="prev-step")
    e.check(7, current() == "step:0:7", "previous at a first step selects the previous row's last")
    e.tap(tag="next-row")
    count = e.find(tag="bead-count").get("text")
    e.check(8, current() == "step:2:0" and count == "2 / 4" and progress() == "Rows 2 / 5 · 50% of beads",
            f"next row lands on its first step: {count}, {progress()}")
    e.tap(tag="next-step")
    e.tap(tag="back-n")
    e.check(8, current() == "step:2:0", "back N stops at the start of the row")
    for _ in range(3):
        e.tap(tag="next-row")
    for _ in range(2):
        e.tap(tag="forward-n")
    e.tap(tag="next-step")
    e.shot("11-complete")
    highlighted = len(selected_steps())
    e.check(7, e.present(tag="complete") and "100%" in progress() and highlighted == 1,
            f"past the final step: complete, {progress()}, {highlighted} step highlighted")

    e.tap(tag="prev-step")
    before = current()
    e.tap(tag="mark-switch")
    target = "step:4:0"
    e.tap(tag=target)
    rose = description(target)
    e.tap(tag="mark-mode")
    e.tap(tag=target)
    amber = description(target)
    e.tap(tag=target)
    none = description(target)
    e.tap(tag=target)
    e.check(10, "marked rose" in rose and "marked amber" in amber and "marked" not in none and current() == before,
            "tapping marks, recolors and unmarks without moving")
    # Ends on row 5 again, so the marked step is on screen.
    for tag in ("prev-row", "next-step", "forward-n", "back-n", "prev-step", "next-row", "next-row"):
        e.tap(tag=tag)
    nodes = e.nodes()
    marked = [
        n.get("resource-id") for n in nodes
        if n.get("resource-id").startswith(("step:", "row:"))
        and any("marked" in t.get("content-desc") for t in twins(nodes, n))
    ]
    e.check(10, marked == [target], f"navigation in mark mode added no marks: {marked}")
    e.tap(tag="menu")
    e.tap(text="Clear all marks")
    press("Clear")
    e.find(tag="next-step")
    left = description(target)
    e.check(10, "marked" not in left, f"clear all removes them: {left}")
    e.tap(tag="back")

    add("Uneven", [row(1, "4A"), row(2, "6B"), row(3, "4A")], {})
    labels = [header(i).split(",")[0] for i in (0,)] + [header(1).split(",")[0]]
    e.tap(tag="menu")
    e.tap(text="Project options")
    switch = e.find(tag=None, text="Combine rows 1 & 2")
    e.shot("12-uneven")
    offered = [n for n in e.nodes() if n.get("checkable") == "true" and n.get("enabled") == "true"
               and any("Combine" in c.get("text", "") for c in n.iter("node"))]
    e.check(2, switch is not None and not offered and labels == ["Row 1 (separate)", "Row 2 (separate)"],
            f"combine is not offered; rows show as {labels}")
    e.tap(text="Close")
    e.tap(tag="back")

    add("Picture", [row(1, "A B"), row(2, "Z H")], {"A": "#c00000", "B": "#008000", "H": "#0000c0"})
    e.tap(tag="menu")
    e.tap(text="Details")
    time.sleep(1)
    matches, wrong = picture_matches()
    e.shot("13-picture")
    e.check(11, matches, "all 72 cells of the on-screen picture have the expected color" if matches else str(wrong))
    print(f"screenshots: {e.SHOTS}")


if __name__ == "__main__":
    main()
