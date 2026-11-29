import React from "react";
import { interpolate, useCurrentFrame, useVideoConfig } from "remotion";
import { C, SANS } from "../theme";
import { VO } from "../timeline";
import { voDuration } from "./Soundtrack";

type Chunk = { text: string; start: number; end: number };

/** Splits each voice line into phrases at punctuation and spreads them over the line by length. */
const chunks: Chunk[] = VO.flatMap((v) => {
  const parts = v.text.match(/[^.,:;]+[.,:;]?/g)?.map((s) => s.trim()).filter(Boolean) ?? [v.text];
  // join very short phrases with the next one
  const merged: string[] = [];
  for (const p of parts) {
    if (merged.length && merged[merged.length - 1].length < 18) merged[merged.length - 1] += " " + p;
    else merged.push(p);
  }
  const total = merged.reduce((s, p) => s + p.length, 0);
  const d = voDuration(v.id);
  let at = v.at;
  return merged.map((p) => {
    const len = (p.length / total) * d;
    const c = { text: p.replace(/[,;:]$/, ""), start: at, end: at + len };
    at += len;
    return c;
  });
});

/** Subtle phrase subtitles for the narration. */
export const Subtitles: React.FC<{ dark?: (t: number) => boolean; left?: (t: number) => boolean }> = ({ dark, left }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const t = f / fps;
  const c = chunks.find((x) => t >= x.start - 0.05 && t < x.end + 0.25);
  if (!c) return null;
  const k = interpolate(t, [c.start - 0.05, c.start + 0.12, c.end + 0.05, c.end + 0.25], [0, 1, 1, 0], { extrapolateLeft: "clamp", extrapolateRight: "clamp" });
  const isDark = dark ? dark(t) : false;
  const atLeft = left ? left(t) : false;
  return (
    <div style={{ position: "absolute", left: atLeft ? 200 : 0, right: atLeft ? 1180 : 0, bottom: atLeft ? 64 : 34, display: "flex", justifyContent: atLeft ? "flex-start" : "center", pointerEvents: "none" }}>
      <div
        style={{
          opacity: k,
          transform: `translateY(${(1 - k) * 6}px)`,
          fontFamily: SANS,
          fontWeight: 500,
          fontSize: 34,
          letterSpacing: "0.005em",
          color: isDark ? "rgba(243,245,250,0.92)" : "rgba(13,18,32,0.82)",
          padding: "10px 26px",
          borderRadius: 14,
          background: isDark ? "rgba(9,11,18,0.55)" : "rgba(255,255,255,0.62)",
          backdropFilter: "blur(10px)",
          maxWidth: atLeft ? 1180 : 1900,
          textAlign: atLeft ? "left" : "center",
        }}
      >
        {c.text}
      </div>
    </div>
  );
};

export { C };
