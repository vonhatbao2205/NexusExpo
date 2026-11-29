import React from "react";
import { Composition, continueRender, delayRender } from "remotion";
import { Showcase } from "./Showcase";
import { fontsReady, FPS, H, W } from "./theme";
import { TOTAL } from "./timeline";

const handle = delayRender("fonts");
fontsReady.then(() => continueRender(handle));

export const RemotionRoot: React.FC = () => (
  <>
    <Composition id="Showcase" component={Showcase} durationInFrames={Math.round(TOTAL * FPS)} fps={FPS} width={W} height={H} />
  </>
);
