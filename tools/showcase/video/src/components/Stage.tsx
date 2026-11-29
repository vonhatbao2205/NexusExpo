import React from "react";
import { AbsoluteFill, Img, staticFile, useCurrentFrame } from "remotion";
import { C } from "../theme";

const Glow: React.FC<{ x: number; y: number; r: number; color: string; opacity: number }> = ({ x, y, r, color, opacity }) => (
  <div
    style={{
      position: "absolute",
      left: x - r,
      top: y - r,
      width: r * 2,
      height: r * 2,
      borderRadius: "50%",
      background: `radial-gradient(circle, ${color} 0%, transparent 68%)`,
      opacity,
    }}
  />
);

/** Paper-white stage: drifting brand glows, a faint blueprint grid (the map is a drawing) and grain. */
export const LightStage: React.FC<{ grid?: boolean; glow?: number }> = ({ grid = true, glow = 1 }) => {
  const f = useCurrentFrame();
  const s = (p: number, a: number) => Math.sin(f / p) * a;
  return (
    <AbsoluteFill style={{ background: "linear-gradient(160deg, #F7F8FC 0%, #EEF0F8 55%, #F4F1FA 100%)", overflow: "hidden" }}>
      <Glow x={420 + s(190, 60)} y={260 + s(230, 40)} r={900} color="#C9CFFF" opacity={0.55 * glow} />
      <Glow x={2180 + s(210, 70)} y={420 + s(170, 50)} r={820} color="#E3D6FF" opacity={0.6 * glow} />
      <Glow x={1700 + s(260, 90)} y={1380 + s(200, 40)} r={900} color="#FFD9EC" opacity={0.42 * glow} />
      {grid ? (
        <AbsoluteFill
          style={{
            backgroundImage:
              "linear-gradient(rgba(67,83,255,0.07) 1.5px, transparent 1.5px), linear-gradient(90deg, rgba(67,83,255,0.07) 1.5px, transparent 1.5px)",
            backgroundSize: "96px 96px",
            backgroundPosition: `${(f * 0.25) % 96}px ${(f * 0.12) % 96}px`,
            maskImage: "radial-gradient(ellipse 70% 65% at 55% 50%, black 0%, transparent 85%)",
            WebkitMaskImage: "radial-gradient(ellipse 70% 65% at 55% 50%, black 0%, transparent 85%)",
          }}
        />
      ) : null}
      <Grain opacity={0.035} />
    </AbsoluteFill>
  );
};

/** Night stage: deep navy with the app's aurora (indigo, violet, pink) and a few stars. */
export const NightStage: React.FC<{ glow?: number; stars?: boolean }> = ({ glow = 1, stars = true }) => {
  const f = useCurrentFrame();
  const s = (p: number, a: number) => Math.sin(f / p) * a;
  return (
    <AbsoluteFill style={{ background: `radial-gradient(ellipse 120% 90% at 50% 110%, #141a3a 0%, ${C.night} 60%)`, overflow: "hidden" }}>
      <Glow x={500 + s(200, 80)} y={1250 + s(240, 50)} r={1000} color="#4353FF" opacity={0.32 * glow} />
      <Glow x={1350 + s(230, 90)} y={1500 + s(180, 40)} r={1100} color="#8B5CF6" opacity={0.28 * glow} />
      <Glow x={2150 + s(260, 70)} y={1200 + s(210, 50)} r={950} color="#EC4899" opacity={0.22 * glow} />
      {stars
        ? Array.from({ length: 70 }).map((_, i) => {
            const x = (i * 977) % 2560;
            const y = (i * 613) % 900;
            const tw = 0.35 + 0.35 * Math.sin(f / (18 + (i % 7) * 5) + i);
            return <div key={i} style={{ position: "absolute", left: x, top: y, width: 3, height: 3, borderRadius: 2, background: "#fff", opacity: tw * (1 - y / 1100) }} />;
          })
        : null}
      <Grain opacity={0.05} />
    </AbsoluteFill>
  );
};

export const Grain: React.FC<{ opacity: number }> = ({ opacity }) => {
  const f = useCurrentFrame();
  const ox = ((f * 37) % 320) - 160;
  const oy = ((f * 71) % 320) - 160;
  return (
    <AbsoluteFill style={{ opacity, mixBlendMode: "overlay", pointerEvents: "none", overflow: "hidden" }}>
      <div style={{ position: "absolute", left: ox - 320, top: oy - 320, width: 2560 + 960, height: 1440 + 960, backgroundImage: `url(${staticFile("img/grain.png")})`, backgroundSize: "320px 320px" }} />
    </AbsoluteFill>
  );
};

export const Vignette: React.FC<{ strength?: number }> = ({ strength = 0.35 }) => (
  <AbsoluteFill style={{ background: `radial-gradient(ellipse 80% 75% at 50% 50%, transparent 55%, rgba(5,8,20,${strength}) 100%)`, pointerEvents: "none" }} />
);

export { Img };
