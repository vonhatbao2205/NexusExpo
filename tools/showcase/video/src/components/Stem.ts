import { createContext, useContext } from "react";

/** Which audio a render carries: everything, or one stem for the offline mix (music is mixed outside Remotion). */
export type Stem = "all" | "voice" | "sfx";
export const StemContext = createContext<Stem>("all");
export const useStem = () => useContext(StemContext);
