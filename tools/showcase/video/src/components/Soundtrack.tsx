import React from "react";
import { Audio } from "@remotion/media";
import { interpolate, Sequence, staticFile, useCurrentFrame, useVideoConfig } from "remotion";
import durations from "../data/vo_durations.json";
import { TOTAL, VO } from "../timeline";
import { useStem } from "./Stem";

const D = durations as Record<string, number>;

export type Sfx = { at: number; name: string; volume?: number };

/** Music level before ducking, by section (seconds). */
const BED: [number, number][] = [
  [0, 0.95],
  [15.8, 0.95],
  [17.0, 0.5],
  [165.8, 0.5],
  [168.0, 0.85],
  [170.6, 0.85],
  [254.0, 0.85],
  [256.0, 0.42],
  [268.5, 0.42],
  [270.6, 1.0],
  [TOTAL - 7, 1.0],
  [TOTAL - 0.2, 0],
];

const bedLevel = (t: number) =>
  interpolate(t, BED.map((b) => b[0]), BED.map((b) => b[1]), { extrapolateLeft: "clamp", extrapolateRight: "clamp" });

/** 0 = no voice, 1 = voice: soft attack before each line, release after. */
const voiceAmount = (t: number) => {
  let k = 0;
  for (const v of VO) {
    const d = D[v.id] ?? 3;
    const a = interpolate(t, [v.at - 0.35, v.at - 0.05, v.at + d, v.at + d + 0.6], [0, 1, 1, 0], {
      extrapolateLeft: "clamp",
      extrapolateRight: "clamp",
    });
    k = Math.max(k, a);
  }
  return k;
};

const Music: React.FC = () => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const t = f / fps;
  const vol = bedLevel(t) * (1 - 0.68 * voiceAmount(t));
  return <Audio src={staticFile("music/bed.wav")} volume={vol} />;
};

export const Soundtrack: React.FC<{ sfx: Sfx[] }> = ({ sfx }) => {
  const { fps } = useVideoConfig();
  const stem = useStem();
  return (
    <>
      {stem === "all" ? <Music /> : null}
      {stem !== "sfx" && VO.map((v) => (
        <Sequence key={v.id} name={`VO ${v.id}`} from={Math.round(v.at * fps)} durationInFrames={Math.ceil(((D[v.id] ?? 3) + 0.3) * fps)} layout="none">
          <Audio src={staticFile(`vo/${v.id}.wav`)} volume={1} />
        </Sequence>
      ))}
      {stem !== "voice" && sfx.map((s, i) => (
        <Sequence key={i} name={`SFX ${s.name}`} from={Math.max(0, Math.round(s.at * fps))} durationInFrames={Math.round(3 * fps)} layout="none">
          <Audio src={staticFile(`sfx/${s.name}.wav`)} volume={s.volume ?? 0.6} />
        </Sequence>
      ))}
    </>
  );
};

export const voDuration = (id: string) => D[id] ?? 3;
