import React from "react";
import { interpolate, Easing } from "remotion";
import touches from "../data/touches.json";

export type TouchEvent = {
  type: string;
  at: number;
  dur?: number;
  label?: string | null;
  p?: number[];
  focal?: number[];
  fingers?: number[][][];
};

export const takeEvents = (name: string): TouchEvent[] =>
  ((touches as Record<string, { events: TouchEvent[] }>)[name]?.events ?? []) as TouchEvent[];

const R = 52; // finger radius in panel px (~9 mm pad)

const clamp = { extrapolateLeft: "clamp", extrapolateRight: "clamp" } as const;

/** Position of a finger at time t from its samples [[t, x, y], ...]. */
const along = (s: number[][], t: number): [number, number] => {
  if (t <= s[0][0]) return [s[0][1], s[0][2]];
  const last = s[s.length - 1];
  if (t >= last[0]) return [last[1], last[2]];
  let lo = 0;
  let hi = s.length - 1;
  while (hi - lo > 1) {
    const mid = (lo + hi) >> 1;
    if (s[mid][0] <= t) lo = mid;
    else hi = mid;
  }
  const a = s[lo];
  const b = s[hi];
  const k = (t - a[0]) / Math.max(1e-6, b[0] - a[0]);
  return [a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k];
};

const Finger: React.FC<{ x: number; y: number; press: number; opacity: number; tint?: string; r?: number }> = ({ x, y, press, opacity, tint = "#ffffff", r = R }) => (
  <div
    style={{
      position: "absolute",
      left: x - r,
      top: y - r,
      width: r * 2,
      height: r * 2,
      borderRadius: "50%",
      opacity,
      transform: `scale(${1 - 0.14 * press})`,
      background: `radial-gradient(circle at 50% 45%, ${tint}f2 0%, ${tint}c8 55%, ${tint}66 100%)`,
      boxShadow: `0 0 0 ${3 + 3 * press}px rgba(67,83,255,${0.55 * opacity}), 0 10px 26px rgba(10,14,40,${0.35 * opacity}), inset 0 -6px 12px rgba(67,83,255,0.18)`,
      backdropFilter: "blur(2px)",
    }}
  />
);

const Ripple: React.FC<{ x: number; y: number; k: number; color?: string }> = ({ x, y, k, color = "67,83,255" }) => {
  const r = R * (0.8 + 1.9 * k);
  return (
    <div
      style={{
        position: "absolute",
        left: x - r,
        top: y - r,
        width: r * 2,
        height: r * 2,
        borderRadius: "50%",
        border: `${6 * (1 - k) + 1}px solid rgba(${color},${0.75 * (1 - k)})`,
        background: `rgba(${color},${0.12 * (1 - k)})`,
      }}
    />
  );
};

const Tap: React.FC<{ e: TouchEvent; t: number; small?: boolean }> = ({ e, t, small }) => {
  const [x, y] = e.p ?? [0, 0];
  const dur = e.dur ?? 0.07;
  const rel = t - e.at;
  if (rel < -0.18 || rel > dur + 0.65) return null;
  const appear = interpolate(rel, [-0.18, -0.02], [0, 1], { ...clamp, easing: Easing.out(Easing.cubic) });
  const leave = interpolate(rel, [dur + 0.05, dur + 0.32], [1, 0], clamp);
  const press = interpolate(rel, [-0.04, 0.02, dur, dur + 0.1], [0, 1, 1, 0], clamp);
  const ripple = interpolate(rel, [0, 0.6], [0, 1], { ...clamp, easing: Easing.out(Easing.quad) });
  const r = small ? R * 0.62 : R;
  return (
    <>
      {!small && rel >= 0 && rel <= 0.6 ? <Ripple x={x} y={y} k={ripple} /> : null}
      <Finger x={x} y={y} press={press} opacity={appear * leave} r={r} />
    </>
  );
};

const LongPress: React.FC<{ e: TouchEvent; t: number }> = ({ e, t }) => {
  const [x, y] = e.p ?? [0, 0];
  const dur = e.dur ?? 0.65;
  const rel = t - e.at;
  if (rel < -0.18 || rel > dur + 0.8) return null;
  const appear = interpolate(rel, [-0.18, -0.02], [0, 1], clamp);
  const leave = interpolate(rel, [dur + 0.05, dur + 0.35], [1, 0], clamp);
  const prog = interpolate(rel, [0, dur], [0, 1], clamp);
  const ring = R * 1.55;
  const circ = 2 * Math.PI * ring;
  return (
    <>
      <svg style={{ position: "absolute", left: x - ring - 10, top: y - ring - 10, overflow: "visible" }} width={ring * 2 + 20} height={ring * 2 + 20}>
        <circle cx={ring + 10} cy={ring + 10} r={ring} fill="none" stroke="rgba(255,255,255,0.55)" strokeWidth={10} opacity={appear * leave} />
        <circle
          cx={ring + 10}
          cy={ring + 10}
          r={ring}
          fill="none"
          stroke="#4353FF"
          strokeWidth={10}
          strokeLinecap="round"
          strokeDasharray={`${circ * prog} ${circ}`}
          transform={`rotate(-90 ${ring + 10} ${ring + 10})`}
          opacity={appear * leave}
        />
      </svg>
      {rel > dur && rel < dur + 0.7 ? <Ripple x={x} y={y} k={interpolate(rel, [dur, dur + 0.7], [0, 1], clamp)} /> : null}
      <Finger x={x} y={y} press={interpolate(rel, [-0.04, 0.05, dur, dur + 0.1], [0, 1, 1, 0], clamp)} opacity={appear * leave} />
    </>
  );
};

const Trail: React.FC<{ s: number[][]; t: number; len?: number; opacity: number }> = ({ s, t, len = 0.32, opacity }) => {
  const pts: [number, number][] = [];
  const steps = 18;
  for (let i = 0; i <= steps; i++) {
    const tt = t - len + (len * i) / steps;
    if (tt < s[0][0]) continue;
    pts.push(along(s, Math.min(tt, t)));
  }
  if (pts.length < 2) return null;
  return (
    <svg style={{ position: "absolute", left: 0, top: 0, overflow: "visible" }} width={1} height={1}>
      {pts.slice(1).map((p, i) => {
        const a = pts[i];
        const k = (i + 1) / (pts.length - 1);
        return (
          <line key={i} x1={a[0]} y1={a[1]} x2={p[0]} y2={p[1]} stroke={`rgba(67,83,255,${0.55 * k * opacity})`} strokeWidth={R * 1.3 * (0.25 + 0.75 * k)} strokeLinecap="round" />
        );
      })}
    </svg>
  );
};

const Drag: React.FC<{ e: TouchEvent; t: number }> = ({ e, t }) => {
  const s = e.fingers?.[0];
  if (!s || s.length < 2) return null;
  const t0 = s[0][0];
  const t1 = s[s.length - 1][0];
  if (t < t0 - 0.2 || t > t1 + 0.5) return null;
  const appear = interpolate(t, [t0 - 0.2, t0 - 0.02], [0, 1], clamp);
  const leave = interpolate(t, [t1 + 0.04, t1 + 0.32], [1, 0], clamp);
  const press = interpolate(t, [t0 - 0.05, t0 + 0.03, t1, t1 + 0.1], [0, 1, 1, 0], clamp);
  const [x, y] = along(s, t);
  return (
    <>
      <Trail s={s} t={Math.min(t, t1)} opacity={appear * leave} />
      <Finger x={x} y={y} press={press} opacity={appear * leave} />
    </>
  );
};

const Pinch: React.FC<{ e: TouchEvent; t: number }> = ({ e, t }) => {
  const f = e.fingers;
  if (!f || f.length < 2) return null;
  const t0 = f[0][0][0];
  const t1 = f[0][f[0].length - 1][0];
  if (t < t0 - 0.2 || t > t1 + 0.55) return null;
  const appear = interpolate(t, [t0 - 0.2, t0 - 0.02], [0, 1], clamp);
  const leave = interpolate(t, [t1 + 0.05, t1 + 0.35], [1, 0], clamp);
  const press = interpolate(t, [t0 - 0.05, t0 + 0.03, t1, t1 + 0.1], [0, 1, 1, 0], clamp);
  const a = along(f[0], t);
  const b = along(f[1], t);
  const [fx, fy] = e.focal ?? [(a[0] + b[0]) / 2, (a[1] + b[1]) / 2];
  const o = appear * leave;
  return (
    <>
      <svg style={{ position: "absolute", left: 0, top: 0, overflow: "visible" }} width={1} height={1}>
        <line x1={a[0]} y1={a[1]} x2={b[0]} y2={b[1]} stroke={`rgba(255,255,255,${0.85 * o})`} strokeWidth={6} strokeDasharray="4 18" strokeLinecap="round" />
        <circle cx={fx} cy={fy} r={30} fill="none" stroke={`rgba(255,184,0,${o})`} strokeWidth={6} />
        <line x1={fx - 48} y1={fy} x2={fx - 18} y2={fy} stroke={`rgba(255,184,0,${o})`} strokeWidth={6} strokeLinecap="round" />
        <line x1={fx + 18} y1={fy} x2={fx + 48} y2={fy} stroke={`rgba(255,184,0,${o})`} strokeWidth={6} strokeLinecap="round" />
        <line x1={fx} y1={fy - 48} x2={fx} y2={fy - 18} stroke={`rgba(255,184,0,${o})`} strokeWidth={6} strokeLinecap="round" />
        <line x1={fx} y1={fy + 18} x2={fx} y2={fy + 48} stroke={`rgba(255,184,0,${o})`} strokeWidth={6} strokeLinecap="round" />
      </svg>
      <Finger x={a[0]} y={a[1]} press={press} opacity={o} />
      <Finger x={b[0]} y={b[1]} press={press} opacity={o} />
    </>
  );
};

/** All touch indicators of a take at clip time t (seconds), drawn in panel pixels. */
export const Touches: React.FC<{ events: TouchEvent[]; t: number }> = ({ events, t }) => (
  <div style={{ position: "absolute", inset: 0, pointerEvents: "none" }}>
    {events.map((e, i) => {
      switch (e.type) {
        case "tap":
          return <Tap key={i} e={e} t={t} small={e.label === "key"} />;
        case "doubletap":
          return (
            <React.Fragment key={i}>
              <Tap e={{ ...e, dur: 0.06 }} t={t} />
              <Tap e={{ ...e, at: e.at + 0.16, dur: 0.06 }} t={t} />
            </React.Fragment>
          );
        case "longpress":
          return <LongPress key={i} e={e} t={t} />;
        case "drag":
          return <Drag key={i} e={e} t={t} />;
        case "pinch":
          return <Pinch key={i} e={e} t={t} />;
        default:
          return null;
      }
    })}
  </div>
);
