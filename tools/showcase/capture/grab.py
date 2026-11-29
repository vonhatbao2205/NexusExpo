"""Host-side capture of the emulator display over gRPC, encoded with NVENC.

The emulator pushes a frame whenever the display changes, stamped with the
host clock. A reader thread only pulls frames off the stream; the main thread
places each frame by its spacing (a gap of ~1 period advances one slot, ~2
periods advances two) and pipes raw RGB to ffmpeg, so the clip keeps the app's
real 60 Hz timing. On stop, the reader keeps draining until it has frames up to
the stop moment, then the last frame is held to that moment.

The JSON sidecar stores slot_ts_us[i] = emulator timestamp shown in output
frame i, used to place touch events on the video clock.

usage: grab.py OUT.mp4 [--fps 60] [--seconds N] [--stop-file PATH]
Landscape frames are turned back to panel orientation (GRAB_ROT_K quarter turns).
"""
import argparse
import json
import os
import queue
import subprocess
import sys
import threading
import time

import numpy as np

sys.path.insert(0, os.environ.get("EMU_GRPC_GEN", "."))
import grpc  # noqa: E402
import emulator_controller_pb2 as pb  # noqa: E402
import emulator_controller_pb2_grpc as pbg  # noqa: E402

ROT_K = int(os.environ.get("GRAB_ROT_K", "1"))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("out")
    ap.add_argument("--fps", type=int, default=60)
    ap.add_argument("--seconds", type=float, default=600)
    ap.add_argument("--stop-file", default=None)
    ap.add_argument("--addr", default="localhost:8554")
    ap.add_argument("--cq", type=int, default=15)
    a = ap.parse_args()

    ch = grpc.insecure_channel(a.addr, options=[("grpc.max_receive_message_length", 64 * 1024 * 1024)])
    stub = pbg.EmulatorControllerStub(ch)
    fmt = pb.ImageFormat(format=pb.ImageFormat.RGB888)
    first = stub.getScreenshot(fmt)
    w, h = first.format.width, first.format.height
    if (w, h) != (1080, 2400) and (h, w) == (1080, 2400):
        w, h = h, w  # started in landscape: still record in panel orientation
    print(f"display {w}x{h}", flush=True)

    ff = subprocess.Popen([
        "ffmpeg", "-v", "error", "-y", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{w}x{h}",
        "-r", str(a.fps), "-i", "-", "-c:v", "h264_nvenc", "-preset", "p7", "-tune", "hq", "-g", "30", "-bf", "0",
        "-rc", "vbr", "-cq", str(a.cq), "-b:v", "0", "-maxrate", "120M", "-bufsize", "240M",
        "-pix_fmt", "yuv420p", "-profile:v", "high", "-movflags", "+faststart", a.out], stdin=subprocess.PIPE)

    def panel(img, fw, fh):
        if (fw, fh) == (w, h):
            return img
        if (fw, fh) == (h, w):
            arr = np.frombuffer(img, np.uint8).reshape(fh, fw, 3)
            return np.ascontiguousarray(np.rot90(arr, ROT_K)).tobytes()
        return None

    period_us = 1e6 / a.fps
    host_t0 = time.time()
    deadline = host_t0 + a.seconds
    frames = queue.Queue()
    stop_at = [None]  # wall-clock µs of the stop request
    lags = []
    stream = stub.streamScreenshot(fmt)

    def reader():
        try:
            for f in stream:
                now = time.time() * 1e6
                lags.append(now - f.timestampUs)
                frames.put((f.timestampUs, f.image, f.format.width, f.format.height))
                if stop_at[0] is not None and (f.timestampUs >= stop_at[0] or now > stop_at[0] + 2.5e6):
                    break
        except grpc.RpcError:
            pass
        finally:
            frames.put(None)

    def watchdog():
        while stop_at[0] is None:
            time.sleep(0.02)
            if time.time() > deadline or (a.stop_file and os.path.exists(a.stop_file)):
                stop_at[0] = time.time() * 1e6
        # safety net if the stream stays silent after the stop (static screen)
        time.sleep(2.6)
        stream.cancel()

    threading.Thread(target=reader, daemon=True).start()
    threading.Thread(target=watchdog, daemon=True).start()

    slot_ts = []
    arrivals = []
    collisions = 0
    pending_img, pending_ts = panel(first.image, first.format.width, first.format.height), int(host_t0 * 1e6)

    def write(img, n, ts):
        for k in range(n):
            ff.stdin.write(img)
            slot_ts.append(ts + k * period_us)

    while True:
        item = frames.get()
        if item is None:
            break
        ts, img, fw, fh = item
        img = panel(img, fw, fh)
        if img is None:
            continue
        if stop_at[0] is not None and ts > stop_at[0]:
            break
        if ts <= pending_ts:
            pending_img = img  # stale stamp: newest content wins
            continue
        steps = int(round((ts - pending_ts) / period_us))
        arrivals.append([ts, steps])
        if steps == 0:
            collisions += 1
            pending_img, pending_ts = img, ts
            continue
        write(pending_img, steps, pending_ts)
        pending_img, pending_ts = img, ts

    end_us = stop_at[0] or time.time() * 1e6
    tail = max(1, int(round((end_us - pending_ts) / period_us)))
    write(pending_img, tail, pending_ts)
    ff.stdin.close()
    ff.wait()
    with open(a.out + ".json", "w") as f:
        json.dump({"fps": a.fps, "w": w, "h": h, "host_start": host_t0, "frames": len(slot_ts),
                   "collisions": collisions, "slot_ts_us": [round(x) for x in slot_ts], "arrivals": arrivals}, f)
    lag_ms = sorted(x / 1000 for x in lags) or [0]
    print(f"frames {len(slot_ts)} received {len(arrivals)} collisions {collisions} "
          f"lag p50 {lag_ms[len(lag_ms) // 2]:.0f}ms max {lag_ms[-1]:.0f}ms", flush=True)


if __name__ == "__main__":
    main()
