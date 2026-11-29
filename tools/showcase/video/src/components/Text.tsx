import React from "react";
import { Easing, interpolate, useCurrentFrame, useVideoConfig } from "remotion";
import { C, DISPLAY, SANS } from "../theme";

const clamp = { extrapolateLeft: "clamp", extrapolateRight: "clamp" } as const;
const out = Easing.bezier(0.16, 1, 0.3, 1);

/** Word-by-word reveal: each word rises out of a soft blur. `at` and `outAt` are seconds in the parent. */
export const RevealText: React.FC<{
  text: string;
  at?: number;
  outAt?: number;
  stagger?: number;
  size: number;
  weight?: number;
  color?: string;
  font?: string;
  lineHeight?: number;
  letterSpacing?: number;
  maxWidth?: number;
  style?: React.CSSProperties;
  highlight?: string[];
  highlightColor?: string;
}> = ({ text, at = 0, outAt, stagger = 0.06, size, weight = 700, color = C.ink, font = SANS, lineHeight = 1.12, letterSpacing = -0.02, maxWidth, style, highlight = [], highlightColor = C.signal }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const t = f / fps;
  const words = text.split(" ");
  const gone = outAt !== undefined ? interpolate(t, [outAt, outAt + 0.45], [0, 1], { ...clamp, easing: Easing.in(Easing.cubic) }) : 0;
  return (
    <div style={{ fontFamily: font, fontSize: size, fontWeight: weight, color, lineHeight, letterSpacing: `${letterSpacing}em`, maxWidth, ...style }}>
      {words.map((w, i) => {
        const k = interpolate(t, [at + i * stagger, at + i * stagger + 0.7], [0, 1], { ...clamp, easing: out });
        const strip = (x: string) => x.replace(/[.,:;!?]/g, "");
        const hl = highlight.some((h) => strip(w) === strip(h));
        return (
          <span
            key={i}
            style={{
              display: "inline-block",
              whiteSpace: "pre",
              opacity: k * (1 - gone),
              transform: `translateY(${(1 - k) * size * 0.45 - gone * size * 0.3}px)`,
              filter: `blur(${(1 - k) * 10 + gone * 8}px)`,
              color: hl ? highlightColor : undefined,
            }}
          >
            {w}
            {i < words.length - 1 ? " " : ""}
          </span>
        );
      })}
    </div>
  );
};

/** Small uppercase label with a leading rule, e.g. "01 — PAN". */
export const Kicker: React.FC<{ text: string; at?: number; outAt?: number; color?: string; size?: number }> = ({ text, at = 0, outAt, color = C.signal, size = 30 }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const t = f / fps;
  const k = interpolate(t, [at, at + 0.6], [0, 1], { ...clamp, easing: out });
  const gone = outAt !== undefined ? interpolate(t, [outAt, outAt + 0.4], [0, 1], clamp) : 0;
  return (
    <div style={{ display: "flex", alignItems: "center", gap: 22, opacity: k * (1 - gone) }}>
      <div style={{ width: 70 * k, height: 4, borderRadius: 2, background: color }} />
      <div style={{ fontFamily: DISPLAY, fontWeight: 600, fontSize: size, letterSpacing: "0.22em", color, transform: `translateX(${(1 - k) * -20}px)` }}>{text}</div>
    </div>
  );
};

/** Requirement checklist: each row ticks at its time. */
export const Checklist: React.FC<{ items: { text: string; at: number }[]; dark?: boolean; size?: number; outAt?: number }> = ({ items, dark, size = 40, outAt }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const t = f / fps;
  const gone = outAt !== undefined ? interpolate(t, [outAt, outAt + 0.4], [0, 1], clamp) : 0;
  return (
    <div style={{ display: "flex", flexDirection: "column", gap: size * 0.62, opacity: 1 - gone }}>
      {items.map((it, i) => {
        const show = interpolate(t, [it.at - 0.5, it.at - 0.1], [0, 1], { ...clamp, easing: out });
        const tick = interpolate(t, [it.at, it.at + 0.45], [0, 1], { ...clamp, easing: out });
        const pop = interpolate(t, [it.at, it.at + 0.18, it.at + 0.4], [1, 1.18, 1], clamp);
        return (
          <div key={i} style={{ display: "flex", alignItems: "center", gap: size * 0.55, opacity: show, transform: `translateX(${(1 - show) * -24}px)` }}>
            <div
              style={{
                width: size * 1.15,
                height: size * 1.15,
                borderRadius: "50%",
                flexShrink: 0,
                background: tick > 0 ? `rgba(18,161,80,${0.12 + 0.88 * tick})` : dark ? "rgba(255,255,255,0.08)" : "rgba(13,18,32,0.06)",
                border: `3px solid ${tick > 0.01 ? C.success : dark ? "rgba(255,255,255,0.25)" : "rgba(13,18,32,0.18)"}`,
                display: "flex",
                alignItems: "center",
                justifyContent: "center",
                transform: `scale(${pop})`,
              }}
            >
              <svg width={size * 0.7} height={size * 0.7} viewBox="0 0 24 24">
                <path d="M5 12.5 L10 17.5 L19 7" fill="none" stroke="#fff" strokeWidth={3.2} strokeLinecap="round" strokeLinejoin="round" strokeDasharray={24} strokeDashoffset={24 * (1 - tick)} />
              </svg>
            </div>
            <div style={{ fontFamily: SANS, fontSize: size, fontWeight: 500, color: dark ? C.nightInk : C.ink, opacity: 0.55 + 0.45 * Math.max(tick, 0.0) }}>{it.text}</div>
          </div>
        );
      })}
    </div>
  );
};

/** Glass caption pill, bottom centre by default. */
export const Pill: React.FC<{ text: string; at: number; outAt: number; dark?: boolean; x?: number; y?: number; accent?: string; size?: number }> = ({ text, at, outAt, dark, x, y, accent = C.signal, size = 34 }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const t = f / fps;
  const k = interpolate(t, [at, at + 0.5], [0, 1], { ...clamp, easing: out });
  const g = interpolate(t, [outAt, outAt + 0.35], [0, 1], clamp);
  if (k <= 0 || g >= 1) return null;
  return (
    <div
      style={{
        position: "absolute",
        left: x ?? 200,
        top: y,
        bottom: y === undefined ? 150 : undefined,
        transform: `translateY(${(1 - k) * 18 + g * 10}px) scale(${0.96 + 0.04 * k})`,
        transformOrigin: "left center",
        opacity: k * (1 - g),
        padding: `${size * 0.42}px ${size * 0.9}px`,
        borderRadius: 999,
        background: dark ? "rgba(20,24,40,0.72)" : "rgba(255,255,255,0.78)",
        border: dark ? "1px solid rgba(255,255,255,0.12)" : "1px solid rgba(13,18,32,0.08)",
        boxShadow: dark ? "0 18px 40px rgba(0,0,0,0.35)" : "0 18px 40px rgba(27,34,64,0.14)",
        backdropFilter: "blur(18px)",
        display: "flex",
        alignItems: "center",
        gap: size * 0.45,
        whiteSpace: "nowrap",
        fontFamily: SANS,
        fontSize: size,
        fontWeight: 600,
        color: dark ? C.nightInk : C.ink,
      }}
    >
      <div style={{ width: size * 0.36, height: size * 0.36, borderRadius: "50%", background: accent, boxShadow: `0 0 18px ${accent}` }} />
      {text}
    </div>
  );
};

/** Callout: a dot on a screen point and a label joined by a thin leader line. Coordinates are stage pixels. */
export const Callout: React.FC<{ from: [number, number]; to: [number, number]; text: string; sub?: string; at: number; outAt: number; dark?: boolean; color?: string }> = ({ from, to, text, sub, at, outAt, dark, color = C.signal }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const t = f / fps;
  const k = interpolate(t, [at, at + 0.55], [0, 1], { ...clamp, easing: out });
  const g = interpolate(t, [outAt, outAt + 0.35], [0, 1], clamp);
  if (k <= 0 || g >= 1) return null;
  const [x0, y0] = from;
  const [x1, y1] = to;
  const lx = x0 + (x1 - x0) * k;
  const ly = y0 + (y1 - y0) * k;
  const right = x1 >= x0;
  return (
    <div style={{ position: "absolute", inset: 0, opacity: 1 - g, pointerEvents: "none" }}>
      <svg style={{ position: "absolute", inset: 0, overflow: "visible" }} width={2560} height={1440}>
        <line x1={x0} y1={y0} x2={lx} y2={ly} stroke={color} strokeWidth={3} />
        <circle cx={x0} cy={y0} r={10 * k} fill={color} />
        <circle cx={x0} cy={y0} r={10 + 22 * ((t * 1.2) % 1)} fill="none" stroke={color} strokeWidth={2} opacity={1 - ((t * 1.2) % 1)} />
      </svg>
      <div
        style={{
          position: "absolute",
          left: right ? x1 + 18 : undefined,
          right: right ? undefined : 2560 - x1 + 18,
          top: y1 - 34,
          opacity: interpolate(k, [0.6, 1], [0, 1], clamp),
          fontFamily: SANS,
          textAlign: right ? "left" : "right",
        }}
      >
        <div style={{ fontSize: 34, fontWeight: 700, color: dark ? C.nightInk : C.ink, whiteSpace: "nowrap" }}>{text}</div>
        {sub ? <div style={{ fontSize: 26, fontWeight: 500, color: dark ? C.nightSoft : C.inkSoft, marginTop: 4, whiteSpace: "nowrap" }}>{sub}</div> : null}
      </div>
    </div>
  );
};
