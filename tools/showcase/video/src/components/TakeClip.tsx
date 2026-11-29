import React from "react";
import { Audio, Video } from "@remotion/media";
import { Freeze, Sequence, staticFile, useCurrentFrame, useVideoConfig } from "remotion";
import touches from "../data/touches.json";
import { useStem } from "./Stem";
import { takeEvents, Touches } from "./Touches";

type Props = {
  /** Recording name in public/takes. */
  name: string;
  /** Seconds into the recording where this clip starts. */
  from?: number;
  rate?: number;
  /** Draw finger indicators. */
  showTouches?: boolean;
  /** Play a soft click on taps and key presses. */
  sfx?: boolean;
  sfxVolume?: number;
  /** Seconds into the recording where playback stops and the frame is held. */
  until?: number;
};

const takeFrames = (name: string) => (touches as Record<string, { frames: number }>)[name]?.frames ?? 0;

/**
 * One recording on the phone screen, with its touch indicators on the same clock. When the clip runs
 * past the end of the recording, the last frame is held.
 */
export const TakeClip: React.FC<Props> = ({ name, from = 0, rate = 1, showTouches = true, sfx = true, sfxVolume = 0.32, until }) => {
  const frame = useCurrentFrame();
  const { fps, durationInFrames } = useVideoConfig();
  const total = takeFrames(name);
  const startFrame = Math.round(from * fps);
  const t = from + (frame / fps) * rate;
  const endFrame = until !== undefined ? Math.min(total - 2, Math.round(until * fps)) : total - 2;
  const lastLocal = Math.max(0, Math.floor((endFrame - startFrame) / rate));
  const events = takeEvents(name);
  const stem = useStem();

  const video = <Video src={staticFile(`takes/${name}.mp4`)} trimBefore={startFrame} playbackRate={rate} muted style={{ width: 1080, height: 2400 }} />;

  return (
    <>
      {frame > lastLocal ? <Freeze frame={lastLocal}>{video}</Freeze> : video}
      {showTouches ? <Touches events={events} t={Math.min(t, endFrame / fps)} /> : null}
      {sfx && stem !== "voice"
        ? events
            .filter((e) => (e.type === "tap" || e.type === "doubletap" || e.type === "longpress") && e.at >= from && e.at <= endFrame / fps)
            .map((e, i) => {
              const at = Math.round(((e.at - from) / rate) * fps);
              if (at < 0 || at >= durationInFrames) return null;
              const key = e.label === "key";
              return (
                <Sequence key={i} from={at} durationInFrames={Math.round(0.5 * fps)} layout="none">
                  <Audio src={staticFile(key ? "sfx/key.wav" : "sfx/tap.wav")} volume={key ? sfxVolume * 0.8 : sfxVolume} />
                </Sequence>
              );
            })
        : null}
    </>
  );
};

export const takeSeconds = (name: string, fps = 60) => takeFrames(name) / fps;
