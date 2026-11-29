import React from "react";
import { Video } from "@remotion/media";
import { AbsoluteFill, Easing, Img, interpolate, staticFile, useCurrentFrame, useVideoConfig } from "remotion";
import { CaptionTrack } from "../components/Caption";
import { NexusMark, Wordmark } from "../components/Logo";
import { Grain, Vignette } from "../components/Stage";
import { C, DISPLAY, SANS } from "../theme";
import { T } from "../timeline";

const clamp = { extrapolateLeft: "clamp", extrapolateRight: "clamp" } as const;
const out = Easing.bezier(0.16, 1, 0.3, 1);

type Layer = { title: string; items: string[]; color: string; image?: boolean };

const LAYERS: Layer[] = [
  { title: "Dữ liệu", items: ["venue JSON · 278 đối tượng", "Room · DataStore", "Supabase · Realtime"], color: "#4353FF" },
  { title: "Trạng thái", items: ["MapViewModel · StateFlow", "SavedStateHandle", "Rust · UniFFI"], color: "#8B5CF6" },
  { title: "Lớp vẽ", items: ["VenueCanvas", "một Canvas, một HitTester"], color: "#EC4899", image: true },
];

/** 255.2–270.6 s: the three layers lift apart, then the test and frame-time numbers. */
export const Tech: React.FC = () => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const t = f / fps + T.tech[0];
  const [a, b] = T.tech;
  const enter = interpolate(t, [a, a + 1.0], [0, 1], { ...clamp, easing: out });
  const leave = interpolate(t, [b - 0.5, b], [0, 1], { ...clamp, easing: Easing.in(Easing.cubic) });
  const gap = interpolate(t, [256.6, 258.6], [26, 230], { ...clamp, easing: Easing.bezier(0.45, 0, 0.2, 1) });
  const spin = interpolate(t, [a, b], [-38, -24]);
  const stat = (n: string, label: string, at: number, top: number) => {
    const k = interpolate(t, [at, at + 0.8], [0, 1], { ...clamp, easing: out });
    return (
      <div style={{ position: "absolute", left: 230, top, opacity: k * (1 - leave), transform: `translateY(${(1 - k) * 40}px)`, filter: `blur(${(1 - k) * 8}px)` }}>
        <div style={{ fontFamily: DISPLAY, fontWeight: 700, fontSize: 200, lineHeight: 1, letterSpacing: "-0.04em", color: C.nightInk }}>{n}</div>
        <div style={{ fontFamily: SANS, fontWeight: 500, fontSize: 40, color: C.nightSoft, marginTop: 12 }}>{label}</div>
      </div>
    );
  };
  return (
    <AbsoluteFill style={{ opacity: enter * (1 - leave) }}>
      <div style={{ position: "absolute", left: 1150, top: 160, width: 1300, height: 1100, perspective: 2600 }}>
        <div style={{ position: "absolute", inset: 0, transformStyle: "preserve-3d", transform: `rotateX(58deg) rotateZ(${spin}deg) translateY(${(1 - enter) * 200}px)` }}>
          {LAYERS.map((l, i) => {
            const z = (i - 1) * gap;
            const lit = interpolate(t, [256.6 + i * 0.35, 257.4 + i * 0.35], [0, 1], clamp);
            return (
              <div
                key={l.title}
                style={{
                  position: "absolute",
                  left: 200,
                  top: 220,
                  width: 900,
                  height: 640,
                  borderRadius: 48,
                  transform: `translateZ(${z}px)`,
                  background: `linear-gradient(140deg, rgba(20,24,40,0.88), rgba(14,16,28,0.78))`,
                  border: `2px solid ${l.color}${lit > 0.5 ? "cc" : "55"}`,
                  boxShadow: `0 0 ${60 * lit}px ${l.color}55, 0 40px 80px rgba(0,0,0,0.5)`,
                  padding: 50,
                  overflow: "hidden",
                }}
              >
                {l.image ? <Img src={staticFile("img/map.png")} style={{ position: "absolute", inset: 0, width: "100%", height: "100%", objectFit: "cover", opacity: 0.55 }} /> : null}
                <div style={{ position: "relative", fontFamily: DISPLAY, fontWeight: 700, fontSize: 76, color: "#fff" }}>{l.title}</div>
                <div style={{ position: "relative", marginTop: 26, display: "flex", flexDirection: "column", gap: 16 }}>
                  {l.items.map((it) => (
                    <div key={it} style={{ alignSelf: "flex-start", fontFamily: SANS, fontWeight: 600, fontSize: 36, color: "#fff", padding: "12px 24px", borderRadius: 999, background: `${l.color}40`, border: `1px solid ${l.color}88` }}>
                      {it}
                    </div>
                  ))}
                </div>
              </div>
            );
          })}
        </div>
      </div>
      {stat("4.170", "lần chạm được kiểm thử tự động", 259.9, 300)}
      {stat("11 ms", "trung vị mỗi khung hình khi kéo, đo trên máy thật", 262.9, 700)}
      <CaptionTrack
        caps={[
          { at: 256.4, out: 259.6, text: "Kiến trúc · [dữ liệu, trạng thái, lớp vẽ tách riêng]" },
          { at: 259.8, out: 262.7, text: "Kiểm thử hit-test · [278 đối tượng, 3 góc nghiêng, 5 camera]" },
          { at: 262.9, out: 269.8, text: "Hiệu năng · [vivo V2338A, Android 16, 120 Hz]" },
        ]}
        offset={T.tech[0]}
        dark
      />
    </AbsoluteFill>
  );
};

/** 270.6–288 s: the mark, a thank-you, credits, fade to black. */
export const Outro: React.FC<{ hasRender: boolean }> = ({ hasRender }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const t = f / fps + T.outro[0];
  const [a, b] = T.outro;
  const bg = interpolate(t, [a, a + 1.5], [0, 1], clamp);
  const credits = interpolate(t, [276.6, 277.6], [0, 1], { ...clamp, easing: out });
  const black = interpolate(t, [b - 2.2, b - 0.2], [0, 1], clamp);
  const lift = interpolate(t, [275.8, 276.8], [0, 1], { ...clamp, easing: out });
  return (
    <AbsoluteFill>
      {hasRender ? (
        <AbsoluteFill style={{ opacity: bg * 0.55, filter: "blur(14px) saturate(1.1)", transform: "scale(1.08)" }}>
          <Video src={staticFile("blender/opener.mp4")} trimBefore={120} playbackRate={0.45} muted style={{ width: 2560, height: 1440 }} />
        </AbsoluteFill>
      ) : null}
      <Vignette strength={0.6} />
      <div style={{ position: "absolute", left: 0, right: 0, top: 300 - lift * 90, display: "flex", flexDirection: "column", alignItems: "center" }}>
        <NexusMark size={230} at={0.3} />
        <div style={{ height: 50 }} />
        <Wordmark size={140} at={1.0} color="#F3F5FA" />
        <div style={{ height: 40 }} />
        <div style={{ fontFamily: SANS, fontWeight: 500, fontSize: 48, color: C.nightSoft, opacity: interpolate(t, [272.9, 273.8], [0, 1], clamp) }}>Cảm ơn thầy cô và các bạn đã theo dõi</div>
      </div>
      <div style={{ position: "absolute", left: 0, right: 0, top: 1000, display: "flex", flexDirection: "column", alignItems: "center", gap: 18, opacity: credits, transform: `translateY(${(1 - credits) * 30}px)`, fontFamily: SANS }}>
        <div style={{ fontSize: 38, fontWeight: 600, color: C.nightInk }}>Võ Nhất Bảo · Phát triển phần mềm cho thiết bị di động · Đề tài 4</div>
        <div style={{ fontFamily: DISPLAY, fontSize: 34, fontWeight: 500, color: "#9AA6FF" }}>github.com/vonhatbao2205/NexusExpo</div>
        <div style={{ fontSize: 26, fontWeight: 500, color: C.nightSoft, marginTop: 16 }}>
          Quay trực tiếp từ ứng dụng trên Android Emulator · Dựng bằng Remotion · 3D: Blender · Giọng đọc: OmniVoice (VoiceStudio) · Nhạc: ACE-Step 1.5
        </div>
      </div>
      <Grain opacity={0.05} />
      <AbsoluteFill style={{ background: "#000", opacity: black }} />
    </AbsoluteFill>
  );
};
