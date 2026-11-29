import React from "react";
import { AbsoluteFill, Easing, interpolate, Sequence, useCurrentFrame, useVideoConfig } from "remotion";
import { Cap, CaptionTrack, Tip } from "../components/Caption";
import { FloatingCards } from "../components/FloatingCards";
import { buildFollow, Clip, Shot } from "../components/follow";
import { Phone, PANEL_H, PANEL_W } from "../components/Phone";
import { TakeClip } from "../components/TakeClip";
import { C, FPS } from "../theme";
import { T } from "../timeline";

const clamp = { extrapolateLeft: "clamp", extrapolateRight: "clamp" } as const;
const out = Easing.bezier(0.16, 1, 0.3, 1);
const inOut = Easing.bezier(0.65, 0, 0.35, 1);

/** Everything here is timed in global seconds; the section starts at T.overview[0]. */
const START = T.overview[0];
const END = T.rotate[1];

const CLIPS: Clip[] = [
  { take: "launch", from: 0.9, at: 16.6, end: 30.5 },
  { take: "pan", from: 0.9, at: 30.5, end: 44.0 },
  { take: "pinch", from: 1.0, at: 44.0, end: 58.0 },
  { take: "select", from: 1.1, at: 58.0, end: 66.4 },
  { take: "hit", from: 1.0, at: 66.4, end: 80.0 },
  { take: "clock", from: 1.0, at: 80.0, end: 88.3 },
  { take: "legend", from: 0.9, at: 88.3, end: 98.6, until: 7.1 },
  { take: "search", from: 0.9, at: 98.6, end: 103.4 },
  { take: "search2", from: 0.8, at: 103.4, end: 106.6, until: 3.7 },
  { take: "filters", from: 0.8, at: 106.6, end: 112.0 },
  { take: "search2", from: 3.6, at: 112.0, end: 121.4 },
  { take: "sheet", from: 0.9, at: 121.4, end: 129.7, until: 8.9 },
  { take: "plan", from: 0.9, at: 129.7, end: 131.8 },
  { take: "plan2", from: 0.9, at: 131.8, end: 144.6 },
  { take: "reset", from: 0.9, at: 144.6, end: 153.8 },
  { take: "rotate", from: 1.0, at: 153.8, end: 165.8 },
];

const SHOTS: Shot[] = [
  { at: 0, end: 22.6, z: 1.0, follow: 0 },
  { at: 22.6, end: 30.3, z: 1.32, follow: 0, rest: [540, 950] },
  { at: 30.3, end: 44.0, z: 1.45, follow: 0.55, rest: [540, 1050] },
  { at: 44.0, end: 58.0, z: 1.45, follow: 0.6, rest: [560, 1000] },
  { at: 58.0, end: 66.4, z: 1.7, follow: 0.8, rest: [650, 1000] },
  { at: 66.4, end: 70.8, z: 1.35, follow: 0.5, rest: [650, 1050] },
  { at: 70.8, end: 75.4, z: 2.1, follow: 0.9, rest: [425, 1105] },
  { at: 75.4, end: 80.0, z: 1.4, follow: 0.4, rest: [540, 1050] },
  { at: 80.0, end: 88.3, z: 1.2, follow: 0, rest: [540, 1250] },
  { at: 88.3, end: 93.2, z: 1.2, follow: 0, rest: [540, 1500] },
  { at: 93.2, end: 98.6, z: 1.55, follow: 0, rest: [480, 1560] },
  { at: 98.6, end: 103.4, z: 1.25, follow: 0, rest: [540, 1000] },
  { at: 103.4, end: 106.6, z: 1.3, follow: 0.4, rest: [540, 1000] },
  { at: 106.6, end: 112.0, z: 1.35, follow: 0.6, rest: [540, 1500] },
  { at: 112.0, end: 121.4, z: 1.25, follow: 0, rest: [540, 1050] },
  { at: 121.4, end: 129.7, z: 1.25, follow: 0.3, rest: [540, 1200] },
  { at: 129.7, end: 131.8, z: 1.7, follow: 0.8, rest: [600, 1068] },
  { at: 131.8, end: 144.6, z: 1.3, follow: 0.5, rest: [540, 1200] },
  { at: 144.6, end: 153.8, z: 1.2, follow: 0.3, rest: [540, 1000] },
  { at: 153.8, end: 999, z: 0.92, follow: 0 },
];

/** Chapter boundaries: the camera zooms through the screen here. */
const BOUNDS = [T.pan[0], T.pinch[0], T.select[0], T.states[0], T.search[0], T.sheet[0], T.reset[0], T.rotate[0]];
const BASE_RY = [-8, 9, -9, 8, -8, 8, -8, 8, 0];

const FOLLOW = buildFollow(CLIPS, SHOTS, START, END, FPS);

const X = 1280;
const Y = 720;
const SCREEN_H = 1130;
const K = SCREEN_H / PANEL_H;
const SCREEN_W = (SCREEN_H * PANEL_W) / PANEL_H;

const ROT: [number, number, number, number] = [154.45, 155.1, 158.95, 159.6];

const CAPS: Cap[] = [
  { at: 17.6, out: 22.4, text: "NEXUS EXPO 2026 · [sơ đồ triển lãm tương tác]" },
  { at: 22.8, out: 29.8, text: "[278 đối tượng] trên 2 tầng, vẽ trên [một Canvas]" },
  { at: 30.9, out: 35.6, text: "Pan · [kéo một ngón theo mọi hướng]" },
  { at: 36.2, out: 43.4, text: "Pan · [phạm vi kéo có giới hạn]" },
  { at: 44.4, out: 48.4, text: "Pinch-to-Zoom · [quanh tâm hai ngón tay]" },
  { at: 48.6, out: 51.8, text: "Zoom tối đa · [logo, tên đơn vị, lĩnh vực]" },
  { at: 52.0, out: 55.7, text: "Zoom tối thiểu · [tỷ lệ có giới hạn]" },
  { at: 55.9, out: 57.7, text: "Double-tap · [phóng to nhanh]" },
  { at: 58.6, out: 65.9, text: "Chạm chọn · [nâng lên, viền xanh, ghim tên]" },
  { at: 66.6, out: 70.6, text: "Hit-testing · [đúng sau Pan và Zoom]" },
  { at: 70.8, out: 75.3, text: "Chạm sát mép · [G08 và G07 cách nhau 30 px]" },
  { at: 75.6, out: 79.6, text: "Màn hình sang bản đồ · [q = (screen − o) / s]" },
  { at: 80.6, out: 87.8, text: "Đồng hồ mô phỏng · [trạng thái đổi theo giờ]" },
  { at: 88.6, out: 93.0, text: "Bảng chú giải · [không che bản đồ]" },
  { at: 93.4, out: 98.2, text: "[Còn chỗ · Sắp đầy · Hết chỗ · Tạm đóng]" },
  { at: 99.0, out: 103.2, text: "Tìm kiếm · [không khớp thì làm mờ]" },
  { at: 103.6, out: 106.4, text: "Chạm một kết quả · [camera bay tới]" },
  { at: 106.8, out: 111.8, text: "Bộ lọc · [khu, loại, trạng thái]" },
  { at: 112.2, out: 114.8, text: "Xóa điều kiện · [trở về đầy đủ]" },
  { at: 115.0, out: 119.8, text: "Không có kết quả · [thông báo rõ ràng]" },
  { at: 121.8, out: 129.4, text: "Bottom Sheet · [thu gọn và mở rộng]" },
  { at: 129.8, out: 133.4, text: "Nhấn giữ trên Canvas · [thêm vào lịch trình]" },
  { at: 133.6, out: 137.4, text: "Lịch trình · [danh sách trong Bottom Sheet]" },
  { at: 137.6, out: 139.7, text: "Xóa trong sheet · [ghim trên Canvas biến mất]" },
  { at: 139.9, out: 144.2, text: "Chọn một dòng · [camera định vị gian]" },
  { at: 145.0, out: 148.6, text: "Reset View · [về góc nhìn mặc định]" },
  { at: 148.8, out: 153.4, text: "Vẫn giữ · [bộ lọc và gian đang chọn]" },
  { at: 154.2, out: 158.8, text: "Xoay ngang · [bố cục riêng cho chiều ngang]" },
  { at: 159.0, out: 165.0, text: "Xoay lại · [lựa chọn, bộ lọc, camera vẫn giữ]" },
];

const Tips: React.FC<{ t: number }> = ({ t }) => (
  <>
    <Tip t={t} at={45.3} out={47.9} p={[760, 1050]} text="Tâm zoom đứng yên" color="#FFB800" />
    <Tip t={t} at={59.6} out={61.3} p={[700, 920]} text="Đã chọn" color={C.signal} />
    <Tip t={t} at={61.6} out={63.0} p={[700, 920]} text="Bỏ chọn" />
    <Tip t={t} at={71.7} out={73.1} p={[410, 1105]} text="G08" color={C.success} />
    <Tip t={t} at={73.2} out={74.8} p={[440, 1105]} text="G07" color={C.success} />
    <Tip t={t} at={130.3} out={131.7} p={[600, 1068]} text="Đã thêm · số 6" color={C.signal} />
    <Tip t={t} at={137.6} out={139.4} p={[604, 347]} text="Ghim 6 biến mất" color={C.danger} below />
    <Tip t={t} at={148.8} out={152.8} p={[230, 230]} text="Bộ lọc vẫn còn" color={C.success} below />
  </>
);

const PhoneRig: React.FC = () => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const t = f / fps + START;
  const i = Math.max(0, Math.min(FOLLOW.n - 1, f));
  let z = FOLLOW.z[i];
  const fx = FOLLOW.fx[i];
  const fy = FOLLOW.fy[i];
  // zoom through the screen at each chapter boundary
  let blur = 0;
  for (const b of BOUNDS) {
    if (t >= b - 0.34 && t < b) z *= interpolate(t, [b - 0.34, b], [1, 2.2], { easing: Easing.in(Easing.cubic) });
    if (t >= b && t < b + 0.8) z *= interpolate(t, [b, b + 0.8], [1.9, 1], { easing: out });
    blur = Math.max(blur, interpolate(t, [b - 0.2, b, b + 0.32], [0, 9, 0], clamp));
  }
  const enter = interpolate(t, [16.6, 18.0], [0, 1], { ...clamp, easing: out });
  const chapter = BOUNDS.filter((b) => t >= b).length;
  const prevRy = BASE_RY[Math.max(0, chapter - 1)];
  const ryBase = interpolate(t, [BOUNDS[chapter - 1] ?? 0, (BOUNDS[chapter - 1] ?? 0) + 0.8], [prevRy, BASE_RY[chapter]], { ...clamp, easing: out });
  const calm = Math.max(0, Math.min(1, (1.75 - z) / 0.75));
  const ry = ryBase * calm + Math.sin(t / 2.7) * 1.6;
  const rx = 3 * calm + Math.sin(t / 3.9) * 1.2;
  const rz = interpolate(t, ROT, [0, 90, 90, 0], { ...clamp, easing: inOut });
  const leave = interpolate(t, [164.9, 165.8], [0, 1], { ...clamp, easing: Easing.in(Easing.cubic) });

  const sx = X - SCREEN_W / 2 + fx * K;
  const sy = Y - SCREEN_H / 2 + fy * K;
  const cx = X + (X - sx) * z;
  const cy = Y + (Y - sy) * z;
  return (
    <Phone
      screenH={SCREEN_H}
      x={cx}
      y={(enter < 1 ? interpolate(enter, [0, 1], [2000, cy]) : cy) - leave * 140}
      rotateX={interpolate(enter, [0, 1], [46, rx])}
      rotateY={interpolate(enter, [0, 1], [-24, ry]) * (1 - rz / 90)}
      rotateZ={rz + interpolate(enter, [0, 1], [-9, 0])}
      scale={z * (1 - 0.06 * leave)}
      opacity={1 - leave}
      blur={blur}
      overlay={<Tips t={t} />}
    >
      {CLIPS.map((c, idx) => {
        const lead = idx === 0 ? 0 : 0.12;
        const from = Math.round((c.at - lead - START) * fps);
        const dur = Math.round((c.end - c.at + lead + (idx === CLIPS.length - 1 ? 0 : 0.12)) * fps);
        return (
          <Sequence key={idx} name={`${c.take} @${c.at}`} from={from} durationInFrames={dur} layout="none">
            <ClipFade lead={lead}>
              <TakeClip name={c.take} from={c.from - lead * (c.rate ?? 1)} until={c.until} rate={c.rate} />
            </ClipFade>
          </Sequence>
        );
      })}
    </Phone>
  );
};

const ClipFade: React.FC<{ lead: number; children: React.ReactNode }> = ({ lead, children }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const o = lead > 0 ? interpolate(f / fps, [0, lead], [0, 1], clamp) : 1;
  return <AbsoluteFill style={{ opacity: o }}>{children}</AbsoluteFill>;
};

/** Overview and the eight required features on one continuous phone, filmed by a camera that follows the fingers. */
export const Requirements: React.FC = () => (
  <AbsoluteFill>
    <FloatingCards />
    <PhoneRig />
    <CaptionTrack caps={CAPS} offset={START} />
  </AbsoluteFill>
);

export const REQ_START = START;
export const REQ_END = END;
