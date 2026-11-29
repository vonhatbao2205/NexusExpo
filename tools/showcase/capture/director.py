"""Records one take: starts the gRPC grabber, runs a list of actions (touch
timelines, adb commands, pauses) and writes a sidecar with every touch placed
on the video's own clock.

Each take is saved as <out_dir>/<name>.mp4 plus <name>.touches.json:
  {"fps": 60, "frames": N, "panel": [1080, 2400], "events": [... times in seconds ...]}
"""
import bisect
import json
import os
import subprocess
import sys
import tempfile
import time

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from gestures import Timeline  # noqa: E402

SERIAL = os.environ.get("ANDROID_SERIAL", "emulator-5554")
PY = os.environ.get("GRAB_PY", sys.executable)
GEN = os.environ.get("EMU_GRPC_GEN")
TOUCH_DEV = os.environ.get("TOUCH_DEV", "/dev/input/event2")


def adb(*a):
    return subprocess.run(["adb", "-s", SERIAL, *a], capture_output=True, text=True).stdout


class Take:
    def __init__(self, name, out_dir, rot_k=1):
        self.name, self.out_dir = name, out_dir
        self.mp4 = os.path.join(out_dir, name + ".mp4")
        self.stop_file = os.path.join(tempfile.gettempdir(), f"stop_{name}_{os.getpid()}")
        self.rot_k = rot_k
        self.events = []
        self.marks = []

    def __enter__(self):
        if os.path.exists(self.stop_file):
            os.remove(self.stop_file)
        env = dict(os.environ, EMU_GRPC_GEN=GEN or "", GRAB_ROT_K=str(self.rot_k))
        self.proc = subprocess.Popen([PY, os.path.join(HERE, "grab.py"), self.mp4, "--stop-file", self.stop_file],
                                     env=env, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
        line = self.proc.stdout.readline()  # "display WxH"
        time.sleep(0.5)
        return self

    # ---- actions -------------------------------------------------------
    def touches(self, tl: Timeline):
        txt = os.path.join(tempfile.gettempdir(), f"tl_{self.name}.txt")
        tl.save(txt, txt + ".json")
        adb("push", txt, "/data/local/tmp/tl.txt")
        p = subprocess.Popen(["adb", "-s", SERIAL, "shell", f"/data/local/tmp/touchplay {TOUCH_DEV} /data/local/tmp/tl.txt"],
                             stdout=subprocess.PIPE, text=True)
        p.stdout.readline()  # start line
        t_start = time.time() - 0.004  # adb pipe latency
        p.wait()
        # touchplay exits at the last event; honour the timeline's trailing wait
        rest = t_start + tl.t / 1000.0 - time.time()
        if rest > 0:
            time.sleep(rest)
        for e in tl.log:
            e = dict(e)
            e["host"] = t_start + e["t"] / 1000.0
            if "fingers" in e:
                e["fingers"] = [[[t_start + s[0] / 1000.0, s[1], s[2]] for s in f] for f in e["fingers"]]
            self.events.append(e)
        return self

    def shell(self, cmd, label=None):
        t = time.time()
        adb("shell", cmd)
        self.events.append({"type": "cmd", "host": t, "label": label or cmd})
        return self

    def emu(self, *args, label=None):
        t = time.time()
        adb("emu", *args)
        self.events.append({"type": "emu", "host": t, "label": label or " ".join(args)})
        return self

    def sleep(self, s):
        time.sleep(s)
        return self

    def mark(self, label):
        self.events.append({"type": "mark", "host": time.time(), "label": label})
        return self

    def __exit__(self, *exc):
        time.sleep(0.4)
        open(self.stop_file, "w").close()
        out, _ = self.proc.communicate(timeout=60)
        os.remove(self.stop_file)
        meta = json.load(open(self.mp4 + ".json"))
        slots = [x / 1e6 for x in meta["slot_ts_us"]]
        fps = meta["fps"]

        def vt(host):  # host epoch seconds -> seconds on the video clock
            i = bisect.bisect_right(slots, host) - 1
            if i < 0:
                return (host - slots[0]) if slots else 0.0
            return (i + min(1.0, (host - slots[i]) * fps)) / fps
        evs = []
        for e in self.events:
            e = dict(e)
            e["at"] = round(vt(e.pop("host")), 4)  # seconds on the video clock
            e.pop("t", None)
            if "fingers" in e:
                e["fingers"] = [[[round(vt(s[0]), 4), s[1], s[2]] for s in f] for f in e["fingers"]]
            if "dur" in e:
                e["dur"] = round(e["dur"] / 1000.0, 4)
            evs.append(e)
        side = {"fps": meta["fps"], "frames": meta["frames"], "panel": [meta["w"], meta["h"]], "events": evs}
        json.dump(side, open(os.path.join(self.out_dir, self.name + ".touches.json"), "w"), indent=1)
        print(f"[{self.name}] {out.strip().splitlines()[-1] if out.strip() else ''} -> {self.mp4}")
        return False
