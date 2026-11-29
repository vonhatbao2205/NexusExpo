import React from "react";
import { AbsoluteFill, Easing, interpolate, Sequence, useCurrentFrame, useVideoConfig } from "remotion";
import { Cap, CaptionTrack } from "../components/Caption";
import { Phone } from "../components/Phone";
import { TakeClip } from "../components/TakeClip";
import { C, DISPLAY, SANS } from "../theme";
import { T } from "../timeline";

const clamp = { extrapolateLeft: "clamp", extrapolateRight: "clamp" } as const;
const out = Easing.bezier(0.16, 1, 0.3, 1);
const inOut = Easing.bezier(0.65, 0, 0.35, 1);

const START = T.views[0];
const END = T.wall[1];

const useT = () => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  return f / fps + START;
};

/** Enter from below with a tilt, leave upwards with blur: the camera moving between shots. */
const shotIO = (t: number, a: number, b: number) => {
  const i = interpolate(t, [a, a + 0.9], [0, 1], { ...clamp, easing: out });
  const o = interpolate(t, [b - 0.45, b], [0, 1], { ...clamp, easing: Easing.in(Easing.cubic) });
  return { i, o, y: (1 - i) * 520 - o * 380, blur: (1 - i) * 10 + o * 12, op: Math.min(1, i * 1.4) * (1 - o) };
};

/** A recording on a phone inside a scene, positioned in stage pixels. */
const Device: React.FC<{
  take: string; from: number; at: number; until?: number; x: number; y: number; h: number;
  rx?: number; ry?: number; rz?: number; scale?: number; blur?: number; opacity?: number; touches?: boolean; sfx?: boolean;
}> = ({ take, from, at, until, x, y, h, rx = 0, ry = 0, rz = 0, scale = 1, blur = 0, opacity = 1, touches = true, sfx = true }) => {
  const { fps } = useVideoConfig();
  return (
    <Phone screenH={h} x={x} y={y} rotateX={rx} rotateY={ry} rotateZ={rz} scale={scale} blur={blur} opacity={opacity} dark>
      <Sequence from={Math.round((at - START) * fps)} layout="none">
        <TakeClip name={take} from={from} until={until} showTouches={touches} sfx={sfx} />
      </Sequence>
    </Phone>
  );
};

const Views: React.FC = () => {
  const t = useT();
  const [a, b] = T.views;
  const io = shotIO(t, a, b);
  const swap = interpolate(t, [183.6, 184.4], [0, 1], { ...clamp, easing: inOut });
  const push = interpolate(t, [a, b], [1.12, 1.32]);
  return (
    <AbsoluteFill style={{ opacity: io.op, filter: `blur(${io.blur}px)` }}>
      <Device take="views" from={0.9} at={170.2} x={1280 - swap * 700} y={720 + io.y} h={1130} ry={8 - swap * 18} rx={3} scale={push * (1 - swap * 0.18)} blur={swap * 6} opacity={1 - swap * 0.5} sfx={swap < 0.5} />
      {t > 183.4 ? <Device take="room" from={1.0} at={184.0} x={1280 + (1 - swap) * 700} y={720 + io.y} h={1130} ry={-10 + swap * 4} rx={3} scale={push} opacity={swap} /> : null}
    </AbsoluteFill>
  );
};

const Plan: React.FC = () => {
  const t = useT();
  const [a, b] = T.plan;
  const io = shotIO(t, a, b);
  const card = interpolate(t, [194.2, 195.2], [0, 1], { ...clamp, easing: out });
  const flow = (t * 0.9) % 1;
  const nodes = ["MapViewModel · Kotlin", "UniFFI", "nexus-core · Rust"];
  return (
    <AbsoluteFill style={{ opacity: io.op, filter: `blur(${io.blur}px)` }}>
      <Device take="plan2" from={2.6} until={4.45} at={192.8} x={1560} y={760 + io.y} h={1180} ry={-12} rx={3} scale={1.08} />
      <div style={{ position: "absolute", left: 300, top: 470 + (1 - card) * 60, perspective: 1600, opacity: card }}>
        <div style={{ transform: "rotateY(16deg) rotateX(4deg)", padding: "44px 52px", borderRadius: 36, background: "rgba(20,24,40,0.72)", border: "1px solid rgba(255,255,255,0.10)", boxShadow: "0 40px 90px rgba(0,0,0,0.45)", backdropFilter: "blur(20px)", width: 760 }}>
          <div style={{ fontFamily: DISPLAY, fontSize: 30, letterSpacing: "0.2em", color: "#9AA6FF", fontWeight: 600 }}>TỐI ƯU THỨ TỰ</div>
          <div style={{ marginTop: 28, display: "flex", flexDirection: "column", gap: 0 }}>
            {nodes.map((n, i) => (
              <React.Fragment key={n}>
                <div style={{ fontFamily: SANS, fontSize: 40, fontWeight: 600, color: "#F3F5FA", padding: "18px 26px", borderRadius: 18, background: i === 2 ? "rgba(222,165,132,0.18)" : "rgba(255,255,255,0.06)", border: `1px solid ${i === 2 ? "rgba(222,165,132,0.5)" : "rgba(255,255,255,0.08)"}` }}>{n}</div>
                {i < 2 ? (
                  <div style={{ position: "relative", height: 54, marginLeft: 46 }}>
                    <div style={{ position: "absolute", left: 0, top: 0, bottom: 0, width: 4, background: "rgba(154,166,255,0.25)", borderRadius: 2 }} />
                    <div style={{ position: "absolute", left: -6, top: `${flow * 100}%`, width: 16, height: 16, borderRadius: 8, background: "#9AA6FF", boxShadow: "0 0 18px #9AA6FF", transform: "translateY(-50%)" }} />
                  </div>
                ) : null}
              </React.Fragment>
            ))}
          </div>
          <div style={{ marginTop: 30, fontFamily: SANS, fontSize: 32, color: C.nightSoft, lineHeight: 1.45 }}>Giữ đúng giờ các phiên, chèn gian hàng vào khoảng trống để quãng đi ngắn nhất.</div>
        </div>
      </div>
    </AbsoluteFill>
  );
};

const Pair: React.FC<{ span: readonly [number, number]; left: { take: string; from: number; at: number; until?: number }; right: { take: string; from: number; at: number; until?: number } }> = ({ span, left, right }) => {
  const t = useT();
  const [a, b] = span;
  const io = shotIO(t, a, b);
  const drift = interpolate(t, [a, b], [0, 1]);
  return (
    <AbsoluteFill style={{ opacity: io.op, filter: `blur(${io.blur}px)` }}>
      <Device {...left} x={880 - drift * 30} y={730 + io.y} h={1080} ry={14 - drift * 4} rx={4} scale={1.0 + drift * 0.05} />
      <Device {...right} x={1680 + drift * 30} y={730 + io.y * 1.15} h={1080} ry={-14 + drift * 4} rx={4} scale={1.0 + drift * 0.05} />
    </AbsoluteFill>
  );
};

/** Badge: the phone tilts in step with the tilt the emulator's sensors were given while recording. */
const Badge: React.FC = () => {
  const t = useT();
  const [a, b] = T.badge;
  const io = shotIO(t, a, b);
  const w0 = 231.14;
  const tt = Math.max(0, t - w0);
  const env = t > w0 ? Math.sin(Math.PI * Math.min(1, tt / 7.5)) : 0;
  const roll = 26 * env * Math.sin((2 * Math.PI * tt) / 2.3);
  const pitch = 14 * env * Math.sin((2 * Math.PI * tt) / 3.4);
  const push = interpolate(t, [a, a + 2.4], [1.0, 1.18], { ...clamp, easing: inOut });
  return (
    <AbsoluteFill style={{ opacity: io.op, filter: `blur(${io.blur}px)` }}>
      <Device take="badge" from={0.9} at={228.8} x={1280} y={740 + io.y} h={1150} ry={-roll * 0.75} rx={pitch * 0.6 + 2} rz={-roll * 0.08} scale={push} />
    </AbsoluteFill>
  );
};

const Account: React.FC = () => {
  const t = useT();
  const [a, b] = T.account;
  const io = shotIO(t, a, b);
  const d = interpolate(t, [a, b], [0, 1]);
  return (
    <AbsoluteFill style={{ opacity: io.op, filter: `blur(${io.blur}px)` }}>
      <Device take="onboarding" from={1.4} at={238.8} x={620 + d * 40} y={760 + io.y * 0.8} h={960} ry={22} rx={4} scale={0.95} blur={3} touches={false} sfx={false} />
      <Device take="vietnamese" from={0.9} at={238.8} x={1940 - d * 40} y={760 + io.y * 0.8} h={960} ry={-22} rx={4} scale={0.95} blur={3} touches={false} sfx={false} />
      <Device take="signin" from={0.6} at={238.8} x={1280} y={720 + io.y} h={1120} rx={3} scale={1.04 + d * 0.04} touches={false} sfx={false} />
    </AbsoluteFill>
  );
};

const WALL = [
  { take: "badge", from: 4.0 },
  { take: "agenda", from: 6.6 },
  { take: "immersive", from: 6.5 },
  { take: "exhibitors", from: 5.8 },
  { take: "night", from: 8.0 },
  { take: "room", from: 3.0 },
  { take: "views", from: 9.0 },
  { take: "onboarding", from: 5.0 },
  { take: "search2", from: 1.2 },
];

/** A slow carousel of screens on a curved wall, like the closing montage of the reference film. */
const Wall: React.FC = () => {
  const t = useT();
  const [a, b] = T.wall;
  const io = shotIO(t, a, b);
  const scroll = interpolate(t, [a, b], [0, 1]);
  return (
    <AbsoluteFill style={{ opacity: io.op, filter: `blur(${io.blur}px)`, perspective: 2200 }}>
      {WALL.map((w, i) => {
        const slot = i - 4 + 1.6 - scroll * 3.2;
        const ang = slot * 17;
        const x = 1280 + Math.sin((ang * Math.PI) / 180) * 1500;
        const zf = Math.cos((ang * Math.PI) / 180);
        if (zf < 0.2) return null;
        return (
          <Device key={i} take={w.take} from={w.from} at={a} x={x} y={730 + io.y} h={900} ry={-ang * 0.9} rx={3} scale={0.72 + 0.32 * zf} blur={(1 - zf) * 7} opacity={Math.min(1, zf * 1.3)} touches={false} sfx={false} />
        );
      })}
    </AbsoluteFill>
  );
};

const CAPS: Cap[] = [
  { at: 170.6, out: 177.2, text: "2D và 2.5D · [chuyển trong một chạm]" },
  { at: 177.6, out: 183.4, text: "Đổi tầng · [L1 Expo Floor, L2 Summit Level]" },
  { at: 184.4, out: 192.0, text: "Phòng họp · [đặt theo khung giờ]" },
  { at: 193.2, out: 200.6, text: "Lịch trình · [tối ưu thứ tự bằng lõi Rust]" },
  { at: 201.6, out: 207.8, text: "Ban đêm · [bảng màu đêm, tuyến đường phát sáng]" },
  { at: 208.0, out: 215.0, text: "Mô hình 3D · [Filament, tách hai tầng]" },
  { at: 215.8, out: 221.8, text: "Agenda · [đăng ký phiên, danh sách chờ]" },
  { at: 222.0, out: 228.2, text: "Exhibitors · [216 đơn vị, dải chữ cái A-Z]" },
  { at: 229.2, out: 235.0, text: "Holographic Entry Badge · [đổi màu theo độ nghiêng]" },
  { at: 235.2, out: 238.2, text: "Thẻ QR của Nexus · [luôn dễ quét]" },
  { at: 239.0, out: 243.0, text: "Supabase · [đồng bộ tài khoản]" },
  { at: 243.2, out: 247.0, text: "Tiếng Anh, [tiếng Việt] · chủ đề sáng và tối" },
  { at: 247.8, out: 254.8, text: "Kotlin · Jetpack Compose · [Rust] · Supabase · Filament" },
];

const Visible: React.FC<{ span: readonly [number, number]; children: React.ReactNode }> = ({ span, children }) => {
  const t = useT();
  return t >= span[0] - 0.05 && t < span[1] ? <>{children}</> : null;
};

/** Everything beyond the brief, on the night stage. Scenes share one clock (global seconds). */
export const Beyond: React.FC = () => (
  <AbsoluteFill>
    <Visible span={T.views}><Views /></Visible>
    <Visible span={T.plan}><Plan /></Visible>
    <Visible span={T.night}>
      <Pair span={T.night} left={{ take: "night", from: 5.3, at: 201.2 }} right={{ take: "immersive", from: 3.8, at: 201.6 }} />
    </Visible>
    <Visible span={T.lists}>
      <Pair span={T.lists} left={{ take: "agenda", from: 0.9, at: 215.6 }} right={{ take: "exhibitors", from: 0.9, at: 215.8 }} />
    </Visible>
    <Visible span={T.badge}><Badge /></Visible>
    <Visible span={T.account}><Account /></Visible>
    <Visible span={T.wall}><Wall /></Visible>
    <CaptionTrack caps={CAPS} offset={START} dark />
  </AbsoluteFill>
);

export const BEYOND_START = START;
export const BEYOND_END = END;
