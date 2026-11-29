import { takeEvents } from "./Touches";

export type Clip = { take: string; from: number; at: number; end: number; until?: number; rate?: number };
/** Camera framing for a time range: zoom, how much it follows the fingers, and where it rests. */
export type Shot = { at: number; end: number; z: number; follow: number; rest?: [number, number] };

type Pt = { t: number; x: number; y: number };

const CX = 540;
const CY = 1200;

/** Finger positions of every clip on the global clock (keyboard taps excluded: they would drag the camera down). */
const fingerPoints = (clips: Clip[]): Pt[] => {
  const pts: Pt[] = [];
  for (const c of clips) {
    const rate = c.rate ?? 1;
    const g = (tt: number) => c.at + (tt - c.from) / rate;
    const lastT = c.until ?? Infinity;
    for (const e of takeEvents(c.take)) {
      if (e.at < c.from - 0.3 || e.at > lastT) continue;
      if (e.label === "key") continue;
      if ((e.type === "tap" || e.type === "doubletap" || e.type === "longpress") && e.p) {
        const d = e.dur ?? 0.1;
        for (let s = -0.25; s <= d + 0.5; s += 0.05) pts.push({ t: g(e.at + s), x: e.p[0], y: e.p[1] });
      } else if (e.type === "drag" && e.fingers?.[0]) {
        for (const s of e.fingers[0]) pts.push({ t: g(s[0]), x: s[1], y: s[2] });
      } else if (e.type === "pinch" && e.focal && e.fingers?.[0]) {
        const f0 = e.fingers[0];
        for (const s of f0) pts.push({ t: g(s[0]), x: e.focal[0], y: e.focal[1] });
      }
    }
  }
  return pts.filter((p) => p.t >= 0).sort((a, b) => a.t - b.t);
};

/**
 * Precomputes, per frame, the panel point the camera looks at and its zoom. The raw target follows the
 * fingers (holding the last point when idle and drifting back to the shot's rest point), then a forward and a
 * backward smoothing pass give a steady move that starts slightly before the finger, like an operator would.
 */
export const buildFollow = (clips: Clip[], shots: Shot[], start: number, end: number, fps: number) => {
  const n = Math.ceil((end - start) * fps) + 1;
  const pts = fingerPoints(clips);
  const fx = new Float32Array(n);
  const fy = new Float32Array(n);
  const z = new Float32Array(n);
  let j = 0;
  let lastX = CX;
  let lastY = CY;
  let lastSeen = -99;
  for (let i = 0; i < n; i++) {
    const t = start + i / fps;
    const shot = shots.find((s) => t >= s.at && t < s.end) ?? shots[shots.length - 1];
    const [rx, ry] = shot.rest ?? [CX, CY];
    let sx = 0;
    let sy = 0;
    let cnt = 0;
    while (j < pts.length && pts[j].t < t - 0.04) j++;
    for (let q = j; q < pts.length && pts[q].t <= t + 0.04; q++) {
      sx += pts[q].x;
      sy += pts[q].y;
      cnt++;
    }
    if (cnt > 0) {
      lastX = sx / cnt;
      lastY = sy / cnt;
      lastSeen = t;
    }
    const idle = Math.min(1, Math.max(0, (t - lastSeen - 1.2) / 1.5));
    const tx = lastX + (rx - lastX) * idle;
    const ty = lastY + (ry - lastY) * idle;
    fx[i] = rx + (tx - rx) * shot.follow;
    fy[i] = ry + (ty - ry) * shot.follow;
    z[i] = shot.z;
  }
  const smooth = (a: Float32Array, tau: number) => {
    const k = 1 - Math.exp(-1 / (tau * fps));
    for (let i = 1; i < n; i++) a[i] = a[i - 1] + (a[i] - a[i - 1]) * k;
    for (let i = n - 2; i >= 0; i--) a[i] = a[i + 1] + (a[i] - a[i + 1]) * k;
  };
  smooth(fx, 0.32);
  smooth(fy, 0.32);
  smooth(z, 0.28);
  return { fx, fy, z, n };
};
