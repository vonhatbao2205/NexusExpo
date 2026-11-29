import React from "react";
import { AbsoluteFill, Img, interpolate, staticFile, useCurrentFrame, useVideoConfig } from "remotion";

const CARDS = [
  { img: "card_agenda.jpg", x: 250, y: 330, w: 300, r: -9, blur: 16, o: 0.42, p: 0.6 },
  { img: "card_exhibitors.jpg", x: 560, y: 1080, w: 250, r: 7, blur: 22, o: 0.32, p: 1.0 },
  { img: "card_badge.jpg", x: 2320, y: 360, w: 280, r: 10, blur: 18, o: 0.4, p: 0.8 },
  { img: "card_room.jpg", x: 2010, y: 1120, w: 240, r: -6, blur: 24, o: 0.3, p: 1.2 },
  { img: "card_legend.jpg", x: 120, y: 980, w: 220, r: 4, blur: 28, o: 0.26, p: 1.4 },
  { img: "card_views.jpg", x: 2470, y: 960, w: 230, r: -11, blur: 26, o: 0.26, p: 1.1 },
];

/** Out-of-focus screens of the app drifting behind the hero phone, for depth. */
export const FloatingCards: React.FC<{ opacity?: number }> = ({ opacity = 1 }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const t = f / fps;
  return (
    <AbsoluteFill style={{ opacity, pointerEvents: "none" }}>
      {CARDS.map((c, i) => {
        const dx = Math.sin(t / (5 + i) + i) * 30 * c.p;
        const dy = Math.cos(t / (6 + i * 0.7) + i * 2) * 26 * c.p - t * 4 * c.p;
        const h = (c.w * 2400) / 1080;
        return (
          <div
            key={c.img}
            style={{
              position: "absolute",
              left: c.x - c.w / 2 + dx,
              top: c.y - h / 2 + ((dy % 200) + 200) % 200 - 100,
              width: c.w,
              height: h,
              borderRadius: c.w * 0.1,
              overflow: "hidden",
              transform: `rotate(${c.r + Math.sin(t / 7 + i) * 2}deg)`,
              filter: `blur(${c.blur}px)`,
              opacity: c.o * interpolate(Math.sin(t / 9 + i), [-1, 1], [0.75, 1]),
              boxShadow: "0 30px 60px rgba(27,34,64,0.25)",
            }}
          >
            <Img src={staticFile(`img/${c.img}`)} style={{ width: "100%", height: "100%", objectFit: "cover" }} />
          </div>
        );
      })}
    </AbsoluteFill>
  );
};
