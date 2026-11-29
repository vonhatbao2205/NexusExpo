import React from "react";
import { Easing, interpolate, useCurrentFrame, useVideoConfig } from "remotion";
import { C, DISPLAY } from "../theme";

const N_PATH =
  "M 119,369 C 133,348 140,326 140,302 L 140,191 C 140,159 158,137 184,137 C 204,137 221,149 239,171 L 283,226 L 242,261 L 204,214 C 199,208 193,210 193,219 L 193,303 C 193,337 170,359 119,369 Z";

const clamp = { extrapolateLeft: "clamp", extrapolateRight: "clamp" } as const;
const out = Easing.bezier(0.16, 1, 0.3, 1);

/**
 * The Nexus N app mark (Night Duo): two identical strokes, one turned half a circle, on a night tile.
 * The strokes slide in from opposite corners and lock; a light sweep crosses the tile.
 */
export const NexusMark: React.FC<{ size: number; at?: number; tile?: boolean; light?: boolean }> = ({ size, at = 0, tile = true, light = false }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const t = f / fps - at;
  const tileK = interpolate(t, [0, 0.8], [0, 1], { ...clamp, easing: out });
  const a = interpolate(t, [0.15, 1.05], [0, 1], { ...clamp, easing: out });
  const b = interpolate(t, [0.3, 1.2], [0, 1], { ...clamp, easing: out });
  const sweep = interpolate(t, [1.1, 1.9], [-0.6, 1.6], clamp);
  const strokeA = light ? C.ink : "#F3F5FA";
  const strokeB = light ? C.signal : C.markBlue;
  return (
    <div style={{ width: size, height: size, position: "relative", transform: `scale(${0.82 + 0.18 * tileK})`, opacity: tileK, filter: `blur(${(1 - tileK) * 12}px)` }}>
      <svg viewBox="0 0 512 512" width={size} height={size} style={{ position: "absolute", inset: 0, overflow: "visible" }}>
        <defs>
          <linearGradient id="nx-tile" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0" stopColor="#1a1f33" />
            <stop offset="1" stopColor="#090B12" />
          </linearGradient>
          <linearGradient id="nx-sweep" x1="0" y1="0" x2="1" y2="0">
            <stop offset="0" stopColor="#fff" stopOpacity="0" />
            <stop offset="0.5" stopColor="#fff" stopOpacity="0.35" />
            <stop offset="1" stopColor="#fff" stopOpacity="0" />
          </linearGradient>
          <clipPath id="nx-clip">
            <rect x="24" y="24" width="464" height="464" rx="112" />
          </clipPath>
        </defs>
        {tile ? <rect x="24" y="24" width="464" height="464" rx="112" fill="url(#nx-tile)" /> : null}
        {tile ? <rect x="24" y="24" width="464" height="464" rx="112" fill="none" stroke="rgba(255,255,255,0.08)" strokeWidth="3" /> : null}
        <g transform={`translate(${(1 - a) * -90} ${(1 - a) * 90})`} opacity={a}>
          <path d={N_PATH} fill={strokeA} />
        </g>
        <g transform={`translate(${(1 - b) * 90} ${(1 - b) * -90})`} opacity={b}>
          <path d={N_PATH} transform="rotate(180 256 256)" fill={strokeB} />
        </g>
        {tile ? (
          <g clipPath="url(#nx-clip)">
            <rect x={-200 + sweep * 512} y="-100" width="180" height="720" fill="url(#nx-sweep)" transform="rotate(20 256 256)" />
          </g>
        ) : null}
      </svg>
    </div>
  );
};

/** "NEXUS EXPO" wordmark, letters spread then settle. */
export const Wordmark: React.FC<{ size: number; at?: number; color?: string; year?: boolean }> = ({ size, at = 0, color = C.ink, year = true }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const t = f / fps - at;
  const k = interpolate(t, [0, 1.0], [0, 1], { ...clamp, easing: out });
  return (
    <div style={{ display: "flex", alignItems: "baseline", gap: size * 0.35, fontFamily: DISPLAY, color }}>
      <div style={{ fontSize: size, fontWeight: 700, letterSpacing: `${0.02 + (1 - k) * 0.25}em`, opacity: k, filter: `blur(${(1 - k) * 8}px)` }}>NEXUS EXPO</div>
      {year ? (
        <div style={{ fontSize: size * 0.5, fontWeight: 500, color: C.signal, opacity: interpolate(t, [0.5, 1.2], [0, 1], clamp) }}>2026</div>
      ) : null}
    </div>
  );
};
