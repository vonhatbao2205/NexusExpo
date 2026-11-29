import React from "react";
import { AbsoluteFill } from "remotion";

/** Panel of the recorded emulator (portrait pixels). */
export const PANEL_W = 1080;
export const PANEL_H = 2400;

type Props = {
  /** Height of the visible screen in px; width follows the 9:20 panel. */
  screenH: number;
  /** Centre of the phone in the parent. */
  x: number;
  y: number;
  rotateX?: number;
  rotateY?: number;
  /** In-plane rotation in degrees; +90 turns the phone so landscape content reads upright. */
  rotateZ?: number;
  scale?: number;
  opacity?: number;
  dark?: boolean;
  /** Extra blur on the whole device (depth of field for background phones). */
  blur?: number;
  children?: React.ReactNode;
  shadow?: number;
  /** Drawn in panel pixels over the screen but not clipped to it, so labels tilt with the phone. */
  overlay?: React.ReactNode;
};

/**
 * A flat-front Android phone built from CSS: graphite body with a lit metal rim, thin bezel, side keys,
 * a soft contact shadow and a faint glass reflection over the screen. The screen content is laid out in
 * panel pixels (1080x2400) and scaled down, so touch overlays share the recording's coordinates.
 */
export const Phone: React.FC<Props> = ({
  screenH, x, y, rotateX = 0, rotateY = 0, rotateZ = 0, scale = 1, opacity = 1, dark = false, blur = 0, children, shadow = 1, overlay,
}) => {
  const screenW = (screenH * PANEL_W) / PANEL_H;
  const bezel = screenW * 0.026;
  const rim = screenW * 0.012;
  const bodyW = screenW + 2 * (bezel + rim);
  const bodyH = screenH + 2 * (bezel + rim);
  const radius = screenW * 0.12;
  const k = screenH / PANEL_H;
  const shadowColor = dark ? "rgba(0,0,0,0.65)" : "rgba(27,34,64,0.30)";

  return (
    <div
      style={{
        position: "absolute",
        left: x - bodyW / 2,
        top: y - bodyH / 2,
        width: bodyW,
        height: bodyH,
        perspective: 3200,
        opacity,
        filter: blur > 0 ? `blur(${blur}px)` : undefined,
      }}
    >
      <div
        style={{
          position: "absolute",
          inset: 0,
          transformStyle: "preserve-3d",
          transform: `rotateX(${rotateX}deg) rotateY(${rotateY}deg) rotateZ(${rotateZ}deg) scale(${scale})`,
        }}
      >
        {/* contact shadow */}
        <div
          style={{
            position: "absolute",
            inset: 0,
            borderRadius: radius + rim + bezel,
            boxShadow: `0 ${bodyH * 0.04 * shadow}px ${bodyH * 0.09 * shadow}px ${shadowColor}, 0 ${bodyH * 0.012 * shadow}px ${bodyH * 0.02 * shadow}px ${dark ? "rgba(0,0,0,0.5)" : "rgba(27,34,64,0.18)"}`,
          }}
        />
        {/* side keys */}
        <div style={{ position: "absolute", right: -rim * 1.6, top: bodyH * 0.2, width: rim * 2.2, height: bodyH * 0.075, borderRadius: rim, background: "linear-gradient(90deg,#2b2f3a,#6b7183,#2b2f3a)" }} />
        <div style={{ position: "absolute", right: -rim * 1.6, top: bodyH * 0.31, width: rim * 2.2, height: bodyH * 0.13, borderRadius: rim, background: "linear-gradient(90deg,#2b2f3a,#6b7183,#2b2f3a)" }} />
        {/* metal rim */}
        <div
          style={{
            position: "absolute",
            inset: 0,
            borderRadius: radius + rim + bezel,
            background: "linear-gradient(135deg,#9aa0b0 0%,#3a3f4c 18%,#1d2029 50%,#4a5060 82%,#b5bac7 100%)",
          }}
        />
        {/* body + bezel */}
        <div
          style={{
            position: "absolute",
            inset: rim,
            borderRadius: radius + bezel,
            background: "#05060a",
            boxShadow: "inset 0 0 0 1px rgba(255,255,255,0.06)",
          }}
        />
        {/* screen */}
        <div
          style={{
            position: "absolute",
            left: rim + bezel,
            top: rim + bezel,
            width: screenW,
            height: screenH,
            borderRadius: radius,
            overflow: "hidden",
            background: "#000",
            transform: "translateZ(0)",
          }}
        >
          <div style={{ position: "absolute", left: 0, top: 0, width: PANEL_W, height: PANEL_H, transform: `scale(${k})`, transformOrigin: "0 0" }}>
            {children}
          </div>
          {/* glass reflection */}
          <AbsoluteFill
            style={{
              background: "linear-gradient(115deg, rgba(255,255,255,0.10) 0%, rgba(255,255,255,0.03) 28%, rgba(255,255,255,0) 42%, rgba(255,255,255,0) 100%)",
              pointerEvents: "none",
            }}
          />
        </div>
        {overlay ? (
          <div style={{ position: "absolute", left: rim + bezel, top: rim + bezel, width: PANEL_W, height: PANEL_H, transform: `translateZ(30px) scale(${k})`, transformOrigin: "0 0", pointerEvents: "none" }}>
            {overlay}
          </div>
        ) : null}
      </div>
    </div>
  );
};

export const phoneSize = (screenH: number) => {
  const screenW = (screenH * PANEL_W) / PANEL_H;
  const pad = 2 * screenW * (0.026 + 0.012);
  return { w: screenW + pad, h: screenH + pad, screenW };
};
