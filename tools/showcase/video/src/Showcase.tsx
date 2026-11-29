import React from "react";
import { AbsoluteFill, Sequence, useVideoConfig } from "remotion";
import { Soundtrack, Sfx } from "./components/Soundtrack";
import { Stem, StemContext } from "./components/Stem";
import { LightStage, NightStage } from "./components/Stage";
import { Bridge, LogoReveal, Opener } from "./scenes/Intro";
import { Beyond, BEYOND_END, BEYOND_START } from "./scenes/Beyond";
import { Outro, Tech } from "./scenes/Finale";
import { Requirements, REQ_END, REQ_START } from "./scenes/Requirements";
import { T } from "./timeline";

const CHAPTER_STARTS = [T.pan[0], T.pinch[0], T.select[0], T.states[0], T.search[0], T.sheet[0], T.reset[0], T.rotate[0]];
const BEYOND_CUTS = [T.plan[0], T.night[0], T.lists[0], T.badge[0], T.account[0], T.wall[0], T.tech[0], T.outro[0]];

const SFX: Sfx[] = [
  { at: 0.0, name: "whoosh_long", volume: 0.35 },
  { at: 1.6, name: "shimmer", volume: 0.25 },
  { at: 5.7, name: "whoosh_soft", volume: 0.35 },
  { at: 7.0, name: "riser", volume: 0.45 },
  { at: 8.65, name: "whoosh", volume: 0.5 },
  { at: 9.2, name: "impact", volume: 0.55 },
  { at: 9.45, name: "sting", volume: 0.45 },
  ...[12.2, 13.23, 14.26, 15.29].map((at) => ({ at, name: "flick", volume: 0.32 })),
  { at: 16.1, name: "whoosh_long", volume: 0.5 },
  { at: 16.6, name: "impact", volume: 0.35 },
  ...CHAPTER_STARTS.map((b) => ({ at: b - 0.38, name: "whoosh", volume: 0.42 })),
  { at: 165.7, name: "whoosh_soft", volume: 0.4 },
  { at: 167.6, name: "riser", volume: 0.5 },
  { at: 169.4, name: "whoosh_long", volume: 0.45 },
  { at: 170.0, name: "impact", volume: 0.6 },
  ...BEYOND_CUTS.map((b) => ({ at: b - 0.45, name: "whoosh_soft", volume: 0.4 })),
  { at: 231.1, name: "shimmer", volume: 0.45 },
  { at: 234.0, name: "shimmer", volume: 0.35 },
  { at: 270.9, name: "sting", volume: 0.45 },
];

const span = (fps: number, a: number, b: number) => ({ from: Math.round(a * fps), durationInFrames: Math.round((b - a) * fps) });

export const Showcase: React.FC<{ hasRender?: boolean; stem?: Stem }> = ({ hasRender = false, stem = "all" }) => {
  const { fps } = useVideoConfig();
  return (
    <StemContext.Provider value={stem}>
    <AbsoluteFill style={{ background: "#000" }}>
      <Sequence name="Light stage" {...span(fps, T.logo[0], T.bridge[1])}>
        <LightStage grid={false} />
      </Sequence>
      <Sequence name="Night stage" {...span(fps, T.bridge[1], T.outro[1])}>
        <NightStage />
      </Sequence>
      <Sequence name="Opener" {...span(fps, T.opener[0], T.opener[1])}>
        <Opener hasRender={hasRender} />
      </Sequence>
      <Sequence name="Logo" {...span(fps, T.logo[0], T.logo[1] + 1.0)}>
        <LogoReveal />
      </Sequence>
      <Sequence name="Requirements" {...span(fps, REQ_START, REQ_END)}>
        <Requirements />
      </Sequence>
      <Sequence name="Bridge" {...span(fps, T.bridge[0], T.bridge[1])}>
        <Bridge />
      </Sequence>
      <Sequence name="Beyond" {...span(fps, BEYOND_START, BEYOND_END)}>
        <Beyond />
      </Sequence>
      <Sequence name="Tech" {...span(fps, T.tech[0], T.tech[1])}>
        <Tech />
      </Sequence>
      <Sequence name="Outro" {...span(fps, T.outro[0], T.outro[1])}>
        <Outro hasRender={hasRender} />
      </Sequence>
      <Soundtrack sfx={SFX} />
    </AbsoluteFill>
    </StemContext.Provider>
  );
};
