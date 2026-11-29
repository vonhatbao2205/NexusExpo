#!/usr/bin/env python3
"""A/B frame timing of the NEXUS EXPO map on a phone, driven by adb input (no root needed).

    python3 -I tools/perf/map_frames.py SERIAL OUT.jsonl LABEL:APK [LABEL:APK ...] [--rounds N]
    python3 -I tools/perf/map_frames.py SERIAL OUT.jsonl LABEL:APK ... --switch     (level switches only)

The app must already be past onboarding (guest mode is enough) with a few plan stops on L1, so the night scenarios
have a route to glow. Tap coordinates are for a 1260 x 2800 portrait screen (vivo V2338A); scale them for others.

Builds are installed with `pm install -r` (data kept) and run in alternation A B A B ... For every round and build the
app is restarted, zoomed to the same spot by two double taps, and five scenarios run while `dumpsys gfxinfo framestats`
is polled so that every frame is kept (the buffer only holds the last 120). Per frame:
  total  = FrameCompleted - IntendedVsync          (what gfxinfo percentiles use)
  ui     = SyncQueued - HandleInputStart           (main thread: input, animation, layout, draw recording)
  record = SyncQueued - DrawStart                  (draw recording only: what the single canvas changes)
  rt     = FrameCompleted - SyncStart              (render thread incl. waiting for the GPU)
"""
import json
import subprocess
import sys
import threading
import time

PKG = "com.nexus.expo"
ZOOM_AT = (760, 1180)


def sh(serial, cmd, timeout=90):
    return subprocess.run(["adb", "-s", serial, "shell", cmd], capture_output=True, text=True, timeout=timeout).stdout


class Poller(threading.Thread):
    def __init__(self, serial):
        super().__init__(daemon=True)
        self.serial, self.rows, self.done = serial, {}, False

    def run(self):
        while not self.done:
            self.grab()
            time.sleep(0.45)
        self.grab()

    def grab(self):
        out = sh(self.serial, f"dumpsys gfxinfo {PKG} framestats")
        hdr = None
        for line in out.splitlines():
            line = line.strip()
            if line.startswith("Flags,"):
                hdr = line.rstrip(",").split(",")
            elif hdr and line[:1].isdigit():
                vals = line.rstrip(",").split(",")
                if len(vals) >= len(hdr):
                    try:
                        row = dict(zip(hdr, map(int, vals)))
                    except ValueError:
                        continue
                    self.rows[row["IntendedVsync"]] = row


def summary(text):
    keys = {"Total frames rendered": "frames", "Janky frames": "janky", "50th percentile": "p50", "90th percentile": "p90",
            "95th percentile": "p95", "99th percentile": "p99"}
    out = {}
    for line in text.splitlines():
        line = line.strip()
        for k, name in keys.items():
            if line.startswith(k + ":") and name not in out:
                v = line.split(":", 1)[1].strip()
                if name == "janky":
                    out["janky_pct"] = float(v.split("(")[1].rstrip("%)")) if "(" in v else 0.0
                else:
                    out[name] = float(v.rstrip("ms"))
    return out


def pct(xs, q):
    if not xs:
        return None
    xs = sorted(xs)
    return round(xs[min(len(xs) - 1, int(q * (len(xs) - 1) + 0.5))], 2)


def frame_stats(rows):
    # low 4 bits are the AOSP frame flags (visibility change, RT animation, surface canvas, skipped); vendors use the rest
    ok = [r for r in rows if r.get("Flags", 1) & 0xF == 0]
    ms = lambda a, b: [(r[b] - r[a]) / 1e6 for r in ok if r[b] > 0 and r[a] > 0]
    res = {"n": len(ok)}
    for name, (a, b) in {"total": ("IntendedVsync", "FrameCompleted"), "ui": ("HandleInputStart", "SyncQueued"),
                         "record": ("DrawStart", "SyncQueued"), "rt": ("SyncStart", "FrameCompleted")}.items():
        xs = ms(a, b)
        res[name] = {"p50": pct(xs, .5), "p90": pct(xs, .9), "p99": pct(xs, .99), "mean": round(sum(xs) / len(xs), 2) if xs else None}
    # frames that finished after their deadline
    late = [r for r in ok if r.get("FrameDeadline", 0) and r["FrameCompleted"] > r["FrameDeadline"]]
    res["late_pct"] = round(100 * len(late) / len(ok), 2) if ok else None
    hz = sorted(round(1e9 / r["FrameInterval"]) for r in ok if r.get("FrameInterval"))
    res["hz_p50"] = hz[len(hz) // 2] if hz else None
    return res


def scenario(serial, action):
    sh(serial, f"dumpsys gfxinfo {PKG} reset")
    poller = Poller(serial)
    poller.start()
    action()
    time.sleep(0.8)
    poller.done = True
    poller.join()
    return {"gfxinfo": summary(sh(serial, f"dumpsys gfxinfo {PKG}")), "frames": frame_stats(list(poller.rows.values()))}


def double_tap(serial, x, y):
    sh(serial, f"input tap {x} {y} & sleep 0.07; input tap {x} {y}; wait")


def run_build(serial, apk):
    sh(serial, "cmd uimode night no")
    subprocess.run(["adb", "-s", serial, "push", "-q", apk, "/data/local/tmp/nx-measure.apk"], check=True)
    assert "Success" in sh(serial, "pm install -r --user 0 /data/local/tmp/nx-measure.apk"), "install failed"
    sh(serial, f"am force-stop {PKG}")
    time.sleep(1.5)
    sh(serial, f"am start -W -n {PKG}/.MainActivity")
    time.sleep(5)
    double_tap(serial, *ZOOM_AT)
    time.sleep(1.5)
    double_tap(serial, *ZOOM_AT)
    time.sleep(2.5)

    def select():
        for x, y in [(875, 1172), (962, 1375), (122, 1242), (962, 1375), (500, 1560)]:
            sh(serial, f"input tap {x} {y}")
            time.sleep(1.3)

    def pan():
        for _ in range(5):
            sh(serial, "input swipe 260 1500 1000 900 320")
            time.sleep(0.6)
            sh(serial, "input swipe 1000 900 260 1500 320")
            time.sleep(0.6)

    idle = lambda: time.sleep(6)
    out = {"select": scenario(serial, select), "idle": scenario(serial, idle), "pan": scenario(serial, pan)}
    sh(serial, "cmd uimode night yes")
    time.sleep(4)
    out["night_pan"] = scenario(serial, pan)
    out["night_idle"] = scenario(serial, idle)
    sh(serial, "cmd uimode night no")
    time.sleep(2)
    return out


def run_switch(serial, apk):
    """Level switches only: tap L2, then L1, three times."""
    subprocess.run(["adb", "-s", serial, "push", "-q", apk, "/data/local/tmp/nx-measure.apk"], check=True)
    assert "Success" in sh(serial, "pm install -r --user 0 /data/local/tmp/nx-measure.apk"), "install failed"
    sh(serial, f"am force-stop {PKG}")
    time.sleep(1.5)
    sh(serial, f"am start -W -n {PKG}/.MainActivity")
    time.sleep(5)

    def switch():
        for _ in range(3):
            sh(serial, "input tap 1130 458")
            time.sleep(1.6)
            sh(serial, "input tap 1130 602")
            time.sleep(1.6)

    return {"switch": scenario(serial, switch)}


def main():
    serial, path = sys.argv[1], sys.argv[2]
    args = sys.argv[3:]
    only_switch = "--switch" in args
    args = [a for a in args if a != "--switch"]
    rounds = 3
    if "--rounds" in args:
        i = args.index("--rounds")
        rounds = int(args[i + 1])
        args = args[:i] + args[i + 2:]
    builds = [a.split(":", 1) for a in args]
    with open(path, "a") as f:
        for rnd in range(rounds):
            for label, apk in builds:
                t0 = time.time()
                res = run_switch(serial, apk) if only_switch else run_build(serial, apk)
                rec = {"round": rnd, "build": label, "time": time.strftime("%H:%M:%S"), "secs": round(time.time() - t0), "result": res}
                f.write(json.dumps(rec) + "\n")
                f.flush()
                print(label, rnd, {k: (v["gfxinfo"].get("p50"), v["frames"]["record"]["p50"], v["frames"]["n"]) for k, v in res.items()}, flush=True)


if __name__ == "__main__":
    main()
