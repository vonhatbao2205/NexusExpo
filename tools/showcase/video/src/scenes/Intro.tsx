import React from "react";
import { Video } from "@remotion/media";
import { AbsoluteFill, Easing, Freeze, interpolate, Sequence, staticFile, useCurrentFrame, useVideoConfig } from "remotion";
import { CaptionTrack } from "../components/Caption";
import { NexusMark, Wordmark } from "../components/Logo";
import { Phone } from "../components/Phone";
import { TakeClip } from "../components/TakeClip";
import { NightStage, Vignette, Grain } from "../components/Stage";
import { RevealText } from "../components/Text";
import { C, DISPLAY, SANS } from "../theme";

const clamp = { extrapolateLeft: "clamp", extrapolateRight: "clamp" } as const;
const out = Easing.bezier(0.16, 1, 0.3, 1);

/** 0–9.2 s: the venue model at dusk (Blender), letterboxed, with two lines of type. */
export const Opener: React.FC<{ hasRender: boolean }> = ({ hasRender }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const t = f / fps;
  const bars = interpolate(t, [0, 1.2, 8.4, 9.2], [190, 150, 150, 0], { ...clamp, easing: out });
  const push = interpolate(t, [0, 9.2], [1.0, 1.06]);
  const flash = interpolate(t, [8.75, 9.2], [0, 1], { ...clamp, easing: Easing.in(Easing.quad) });
  const video = <Video src={staticFile("blender/opener.mp4")} muted style={{ width: 2560, height: 1440 }} />;
  return (
    <AbsoluteFill style={{ background: C.night }}>
      <AbsoluteFill style={{ transform: `scale(${push})` }}>
        {hasRender ? (f >= 538 ? <Freeze frame={538}>{video}</Freeze> : video) : <NightStage />}
      </AbsoluteFill>
      <Vignette strength={0.55} />
      <Grain opacity={0.05} />
      <div style={{ position: "absolute", left: 0, right: 0, top: 410, display: "flex", flexDirection: "column", alignItems: "center", textShadow: "0 8px 40px rgba(0,0,0,0.55)" }}>
        <div style={{ fontFamily: DISPLAY, fontWeight: 600, fontSize: 30, letterSpacing: "0.5em", color: "rgba(243,245,250,0.8)", opacity: interpolate(t, [1.2, 2.2, 5.0, 5.6], [0, 1, 1, 0], clamp) }}>
          THỦ THIÊM · 10 ĐẾN 12.12.2026
        </div>
        <div style={{ height: 30 }} />
        <RevealText text="Sáu khu triển lãm quanh một vòng Ring" at={1.7} outAt={5.3} size={112} color="#F3F5FA" weight={600} stagger={0.08} style={{ textAlign: "center" }} />
      </div>
      <div style={{ position: "absolute", left: 0, right: 0, top: 560, display: "flex", justifyContent: "center", textShadow: "0 8px 50px rgba(0,0,0,0.6)" }}>
        <div style={{ opacity: interpolate(t, [5.9, 6.6, 8.5, 9.0], [0, 1, 1, 0], clamp), transform: `scale(${interpolate(t, [5.9, 9.0], [0.96, 1.04])})` }}>
          <Wordmark size={170} at={5.9} color="#F3F5FA" />
        </div>
      </div>
      <div style={{ position: "absolute", left: 0, right: 0, top: 0, height: bars, background: "#000" }} />
      <div style={{ position: "absolute", left: 0, right: 0, bottom: 0, height: bars, background: "#000" }} />
      <AbsoluteFill style={{ background: "#F5F6FA", opacity: flash }} />
    </AbsoluteFill>
  );
};

const WORDS = ["bản đồ triển lãm tương tác", "278 đối tượng · 2 tầng", "vẽ trên một Canvas duy nhất", "Android · Jetpack Compose"];

/** 9.2–16.6 s: the Nexus N, the wordmark and a slot of phrases that tick on the beat. */
export const LogoReveal: React.FC = () => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const t = f / fps; // local, 0 = 9.2 s
  const flashOut = interpolate(t, [0, 0.5], [1, 0], clamp);
  const lift = interpolate(t, [1.9, 2.8], [0, 1], { ...clamp, easing: out });
  const leave = interpolate(t, [6.6, 7.4], [0, 1], { ...clamp, easing: Easing.in(Easing.cubic) });
  const step = 1.03; // two beats
  const slotT = t - 3.0;
  const idx = Math.max(0, Math.min(WORDS.length - 1, Math.floor(slotT / step)));
  return (
    <AbsoluteFill>
      <AbsoluteFill style={{ transform: `translateY(${-leave * 260}px) scale(${1 - leave * 0.08})`, opacity: 1 - leave, filter: `blur(${leave * 14}px)` }}>
        <div style={{ position: "absolute", left: 0, right: 0, top: interpolate(lift, [0, 1], [470, 330]), display: "flex", justifyContent: "center" }}>
          <NexusMark size={interpolate(lift, [0, 1], [360, 230])} at={0.15} />
        </div>
        <div style={{ position: "absolute", left: 0, right: 0, top: 640, display: "flex", justifyContent: "center", opacity: lift }}>
          <Wordmark size={128} at={1.9} />
        </div>
        <div style={{ position: "absolute", left: 0, right: 0, top: 830, height: 90, overflow: "hidden", display: "flex", justifyContent: "center" }}>
          {WORDS.map((w, i) => {
            const local = slotT - i * step;
            const inK = interpolate(local, [0, 0.38], [0, 1], { ...clamp, easing: out });
            const outK = i === WORDS.length - 1 ? 0 : interpolate(local, [step - 0.12, step + 0.26], [0, 1], { ...clamp, easing: Easing.in(Easing.cubic) });
            if (local < 0 || outK >= 1) return null;
            return (
              <div
                key={w}
                style={{
                  position: "absolute",
                  fontFamily: SANS,
                  fontWeight: 600,
                  fontSize: 64,
                  color: i === idx ? C.signal : C.inkSoft,
                  transform: `translateY(${(1 - inK) * 70 - outK * 70}px)`,
                  opacity: inK * (1 - outK),
                  filter: `blur(${(1 - inK) * 8 + outK * 8}px)`,
                  whiteSpace: "nowrap",
                }}
              >
                {w}
              </div>
            );
          })}
        </div>
      </AbsoluteFill>
      <AbsoluteFill style={{ background: "#F5F6FA", opacity: flashOut, pointerEvents: "none" }} />
    </AbsoluteFill>
  );
};

/**
 * 165.8–170.0 s: the phone switches the app to the dark theme in Settings, and the app's circular reveal
 * spreads from the "Dark" button across the whole frame, taking the film into the night section.
 */
export const Bridge: React.FC = () => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const t = f / fps + 165.8;
  const enter = interpolate(t, [165.8, 166.6], [0, 1], { ...clamp, easing: out });
  const leave = interpolate(t, [169.55, 170.0], [0, 1], { ...clamp, easing: Easing.in(Easing.cubic) });
  const r = interpolate(t, [167.85, 168.9], [0, 3200], { ...clamp, easing: Easing.bezier(0.55, 0, 0.75, 0.4) });
  const ry = interpolate(t, [165.8, 170], [-10, 6]);
  const k = 1130 / 2400;
  const ox = 1280 - (1080 * k) / 2 + 831 * k;
  const oy = 720 - 1130 / 2 + 489 * k;
  return (
    <AbsoluteFill>
      <AbsoluteFill style={{ clipPath: `circle(${r}px at ${ox}px ${oy}px)` }}>
        <NightStage />
      </AbsoluteFill>
      <Phone
        screenH={1130}
        x={1280}
        y={720 + (1 - enter) * 900 - leave * 380}
        rotateX={(1 - enter) * 30 + 3}
        rotateY={ry}
        scale={1.0 + 0.08 * enter}
        blur={(1 - enter) * 8 + leave * 12}
        opacity={1 - leave}
        dark={r > 600}
      >
        <Sequence from={Math.round(0.2 * fps)} layout="none">
          <TakeClip name="night" from={0.9} until={4.4} />
        </Sequence>
      </Phone>
      <CaptionTrack caps={[{ at: 166.6, out: 169.5, text: "Settings · [chủ đề sáng, tối, theo hệ thống]" }]} offset={165.8} dark={r > 1200} />
    </AbsoluteFill>
  );
};
