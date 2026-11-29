"""Drives the emulator's physical model over gRPC: device rotation (portrait /
landscape) and gentle tilts for the holographic badge."""
import math
import os
import sys
import time

sys.path.insert(0, os.environ.get("EMU_GRPC_GEN", "."))
import grpc  # noqa: E402
import emulator_controller_pb2 as pb  # noqa: E402
import emulator_controller_pb2_grpc as pbg  # noqa: E402

_stub = None


def stub():
    global _stub
    if _stub is None:
        _stub = pbg.EmulatorControllerStub(grpc.insecure_channel("localhost:8554"))
    return _stub


def get_rotation():
    v = stub().getPhysicalModel(pb.PhysicalModelValue(target=pb.PhysicalModelValue.ROTATION))
    return list(v.value.data)


def set_rotation(x, y, z):
    stub().setPhysicalModel(pb.PhysicalModelValue(target=pb.PhysicalModelValue.ROTATION,
                                                  value=pb.ParameterValue(data=[x, y, z])))


def animate_rotation(frm, to, dur, hz=60, ease=lambda u: u * u * (3 - 2 * u)):
    n = max(1, int(dur * hz))
    t0 = time.time()
    for i in range(n + 1):
        u = ease(i / n)
        set_rotation(*[a + (b - a) * u for a, b in zip(frm, to)])
        target = t0 + (i + 1) / hz
        d = target - time.time()
        if d > 0:
            time.sleep(d)


def wobble(dur, amp_pitch=14, amp_roll=26, hz=60, base=(0, 0, 0)):
    """Slow figure-eight tilt, like turning a card in the light: roll moves gravity
    along the screen's x axis, pitch along y."""
    n = int(dur * hz)
    t0 = time.time()
    for i in range(n + 1):
        t = i / hz
        env = math.sin(math.pi * min(1, t / dur))  # ease in/out of the motion
        set_rotation(base[0] + amp_pitch * env * math.sin(2 * math.pi * t / 3.4),
                     base[1],
                     base[2] + amp_roll * env * math.sin(2 * math.pi * t / 2.3))
        d = t0 + (i + 1) / hz - time.time()
        if d > 0:
            time.sleep(d)


if __name__ == "__main__":
    print(get_rotation())
