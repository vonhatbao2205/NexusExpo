import React from "react";
import { Easing, interpolate, useCurrentFrame, useVideoConfig } from "remotion";
import { C, SANS } from "../theme";

const clamp = { extrapolateLeft: "clamp", extrapolateRight: "clamp" } as const;
const out = Easing.bezier(0.16, 1, 0.3, 1);

export type Cap = { at: number; out: number; text: string };

/** Renders "plain [blue] plain": the bracketed part takes the accent colour. */
const Rich: React.FC<{ text: string; accent: string }> = ({ text, accent }) => (
  <>
    {text.split(/(\[[^\]]+\])/).map((s, i) =>
      s.startsWith("[") ? (
        <span key={i} style={{ color: accent }}>
          {s.slice(1, -1)}
        </span>
      ) : (
        <span key={i}>{s}</span>
      ),
    )}
  </>
);

/**
 * One small pill at the bottom centre naming what is on screen, like the reference film's
 * "Mọi trang, nhìn là thấy." Captions are in global seconds; `offset` converts to the local clock.
 */
export const CaptionTrack: React.FC<{ caps: Cap[]; offset?: number; dark?: boolean; accent?: string }> = ({ caps, offset = 0, dark, accent = C.signal }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const t = f / fps + offset;
  const c = caps.find((x) => t >= x.at - 0.05 && t < x.out + 0.35);
  if (!c) return null;
  const k = interpolate(t, [c.at, c.at + 0.45], [0, 1], { ...clamp, easing: out });
  const g = interpolate(t, [c.out, c.out + 0.32], [0, 1], { ...clamp, easing: Easing.in(Easing.cubic) });
  return (
    <div style={{ position: "absolute", left: 0, right: 0, bottom: 58, display: "flex", justifyContent: "center", pointerEvents: "none" }}>
      <div
        style={{
          opacity: k * (1 - g),
          transform: `translateY(${(1 - k) * 22 + g * 10}px) scale(${0.94 + 0.06 * k})`,
          filter: `blur(${(1 - k) * 6 + g * 4}px)`,
          padding: "16px 34px",
          borderRadius: 999,
          background: dark ? "rgba(24,28,44,0.78)" : "rgba(255,255,255,0.86)",
          border: dark ? "1px solid rgba(255,255,255,0.10)" : "1px solid rgba(13,18,32,0.07)",
          boxShadow: dark ? "0 16px 40px rgba(0,0,0,0.4)" : "0 16px 40px rgba(27,34,64,0.13)",
          backdropFilter: "blur(16px)",
          fontFamily: SANS,
          fontWeight: 600,
          fontSize: 36,
          letterSpacing: "-0.005em",
          color: dark ? C.nightInk : C.ink,
          whiteSpace: "nowrap",
        }}
      >
        <Rich text={c.text} accent={dark ? "#9AA6FF" : accent} />
      </div>
    </div>
  );
};

/** Dark tooltip bubble pinned above a screen point; lives in the phone overlay (panel pixels). */
export const Tip: React.FC<{ t: number; at: number; out: number; p: [number, number]; text: string; below?: boolean; color?: string }> = ({ t, at, out: o, p, text, below, color }) => {
  const k = interpolate(t, [at, at + 0.35], [0, 1], { ...clamp, easing: out });
  const g = interpolate(t, [o, o + 0.25], [0, 1], clamp);
  if (k <= 0 || g >= 1) return null;
  const [x, y] = p;
  const fs = 52;
  const dy = below ? 70 : -70;
  return (
    <div style={{ position: "absolute", left: x, top: y + dy, opacity: k * (1 - g), transform: `translate(-50%, ${below ? "0%" : "-100%"}) scale(${0.85 + 0.15 * k})`, transformOrigin: below ? "50% 0%" : "50% 100%" }}>
      <div
        style={{
          position: "relative",
          padding: "20px 34px",
          borderRadius: 26,
          background: "rgba(13,18,32,0.92)",
          color: "#fff",
          fontFamily: SANS,
          fontWeight: 600,
          fontSize: fs,
          whiteSpace: "nowrap",
          boxShadow: "0 24px 50px rgba(13,18,32,0.35)",
          display: "flex",
          alignItems: "center",
          gap: 18,
        }}
      >
        {color ? <div style={{ width: 22, height: 22, borderRadius: 11, background: color, boxShadow: `0 0 16px ${color}` }} /> : null}
        {text}
        <div style={{ position: "absolute", left: "50%", [below ? "top" : "bottom"]: -14, width: 30, height: 30, background: "rgba(13,18,32,0.92)", transform: "translateX(-50%) rotate(45deg)", borderRadius: 4 }} />
      </div>
    </div>
  );
};
