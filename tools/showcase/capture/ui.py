"""Small adb helpers: UI dump lookup, taps, screenshots."""
import os
import re
import subprocess
import time
import xml.etree.ElementTree as ET

SERIAL = os.environ.get("ANDROID_SERIAL", "emulator-5554")


def adb(*args, check=False, text=True):
    r = subprocess.run(["adb", "-s", SERIAL, *args], capture_output=True, text=text)
    if check and r.returncode:
        raise RuntimeError(r.stderr)
    return r.stdout


def sh(cmd):
    return adb("shell", cmd)


def dump():
    sh("uiautomator dump /sdcard/ui.xml >/dev/null 2>&1")
    xml = adb("exec-out", "cat /sdcard/ui.xml")
    root = ET.fromstring(xml)
    nodes = []
    for n in root.iter("node"):
        b = [int(v) for v in re.findall(r"\d+", n.get("bounds", "[0,0][0,0]"))]
        nodes.append({"text": n.get("text", ""), "desc": n.get("content-desc", ""), "b": b,
                      "click": n.get("clickable") == "true", "scroll": n.get("scrollable") == "true",
                      "cls": n.get("class", "")})
    return nodes


def find(nodes, text=None, desc=None, contains=False, index=0):
    hits = []
    for n in nodes:
        for key, val in (("text", text), ("desc", desc)):
            if val is None:
                continue
            v = n[key]
            if (val in v) if contains else (v == val):
                hits.append(n)
    if len(hits) <= index:
        return None
    return hits[index]


def center(n):
    b = n["b"]
    return ((b[0] + b[2]) / 2, (b[1] + b[3]) / 2)


def tap(x, y):
    sh(f"input tap {int(x)} {int(y)}")


def tap_node(n):
    tap(*center(n))


def tap_text(text=None, desc=None, contains=False, nodes=None, wait=0.6):
    nodes = nodes or dump()
    n = find(nodes, text=text, desc=desc, contains=contains)
    if not n:
        raise LookupError(f"not found: {text or desc}")
    tap_node(n)
    time.sleep(wait)
    return n


def shot(path):
    with open(path, "wb") as f:
        f.write(subprocess.run(["adb", "-s", SERIAL, "exec-out", "screencap -p"], capture_output=True).stdout)


def texts(nodes=None):
    nodes = nodes or dump()
    return [(n["text"] or n["desc"], n["b"]) for n in nodes if n["text"] or n["desc"]]
