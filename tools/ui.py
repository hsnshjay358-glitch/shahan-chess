#!/usr/bin/env python3
"""Tiny adb/uiautomator helper for the emulator smoke test.
  ui.py tap TEXT       tap the centre of the first node whose text/description contains TEXT
  ui.py has TEXT       exit 0 when such a node exists
  ui.py board          print: left top right bottom of the chess board view
  ui.py cell COL ROW   tap the centre of a board square (COL 0..7 = a..h, ROW 1..8; white at bottom)
  ui.py drag C1 R1 C2 R2   drag a piece between two squares
"""
import re, subprocess, sys, time
import xml.etree.ElementTree as ET

def dump():
    subprocess.run(["adb", "shell", "uiautomator", "dump", "/sdcard/ui.xml"], capture_output=True)
    raw = subprocess.run(["adb", "exec-out", "cat", "/sdcard/ui.xml"], capture_output=True).stdout.decode("utf-8", "replace")
    return ET.fromstring(raw)

def box(n):
    return tuple(map(int, re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds")).groups()))

def find(root, text):
    for n in root.iter("node"):
        if text in (n.get("text") or "") or text in (n.get("content-desc") or ""):
            return n
    return None

def sq_center(b, col, row):
    l, t, r, btm = b
    size = r - l
    frame = size * 0.052
    cell = (size - 2 * frame) / 8
    return int(l + frame + (col + 0.5) * cell), int(t + frame + (8 - row + 0.5) * cell)

def tap(x, y):
    subprocess.run(["adb", "shell", "input", "tap", str(x), str(y)])

cmd = sys.argv[1]
root = dump()
if cmd in ("tap", "has"):
    n = find(root, sys.argv[2])
    if n is None:
        print("NOT FOUND:", sys.argv[2]); sys.exit(1)
    if cmd == "tap":
        l, t, r, b = box(n); tap((l + r) // 2, (t + b) // 2)
elif cmd == "board":
    n = find(root, "صفحهٔ شطرنج")
    if n is None: print("board not found"); sys.exit(1)
    print(*box(n))
elif cmd in ("cell", "drag"):
    n = find(root, "صفحهٔ شطرنج")
    if n is None: print("board not found"); sys.exit(1)
    b = box(n)
    a = list(map(int, sys.argv[2:]))
    x1, y1 = sq_center(b, a[0], a[1])
    if cmd == "cell":
        tap(x1, y1)
    else:
        x2, y2 = sq_center(b, a[2], a[3])
        subprocess.run(["adb", "shell", "input", "swipe", str(x1), str(y1), str(x2), str(y2), "350"])
