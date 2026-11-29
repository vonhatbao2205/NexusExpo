import { loadFont } from "@remotion/fonts";
import { staticFile } from "remotion";

export const W = 2560;
export const H = 1440;
export const FPS = 60;

export const C = {
  ink: "#0D1220",
  inkSoft: "#4A5367",
  inkFaint: "#8A93A8",
  paper: "#F5F6FA",
  surface: "#FFFFFF",
  line: "#E3E6EE",
  signal: "#4353FF",
  signalSoft: "#E9EBFF",
  violet: "#8B5CF6",
  pink: "#EC4899",
  live: "#FF2E63",
  amber: "#E38B00",
  danger: "#E5484D",
  success: "#12A150",
  gold: "#C88A2E",
  night: "#090B12",
  nightSurface: "#11141D",
  nightInk: "#F3F5FA",
  nightSoft: "#A9B1C4",
  markBlue: "#7C88FF",
};

export const SANS = "Be Vietnam Pro";
export const DISPLAY = "Space Grotesk";

const fonts = [
  { family: SANS, file: "be_vietnam_pro_regular.ttf", weight: "400" },
  { family: SANS, file: "be_vietnam_pro_medium.ttf", weight: "500" },
  { family: SANS, file: "be_vietnam_pro_semibold.ttf", weight: "600" },
  { family: SANS, file: "be_vietnam_pro_bold.ttf", weight: "700" },
  { family: DISPLAY, file: "space_grotesk.ttf", weight: "300 700" },
];

export const fontsReady = Promise.all(
  fonts.map((f) => loadFont({ family: f.family, url: staticFile(`fonts/${f.file}`), weight: f.weight })),
);

/** Seconds to frames. */
export const sec = (s: number) => Math.round(s * FPS);

/** Smooth ease-out used across the film. */
export const EASE_OUT = [0.16, 1, 0.3, 1] as const;
export const EASE_IN_OUT = [0.65, 0, 0.35, 1] as const;
