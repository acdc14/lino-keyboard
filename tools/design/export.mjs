// Captures docs/design/guide.html (theme/R14) to one PNG per part, trimmed to its content.
import { writeFileSync } from "node:fs";
import { join, resolve } from "node:path";
import { encode, shoot } from "../headless.mjs";

const DIR = "docs/design";
const WINDOW = { width: 4200, height: 2600 };
const MARGIN = 32;
const WHITE = 250;

// The page's content ends where the white background starts on every side to the right and below.
function trim(pixels, width, height) {
  let right = 0, bottom = 0;
  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      const i = (y * width + x) * 4;
      if (pixels[i] < WHITE || pixels[i + 1] < WHITE || pixels[i + 2] < WHITE) {
        if (x > right) right = x;
        if (y > bottom) bottom = y;
      }
    }
  }
  const w = Math.min(width, right + 1 + MARGIN), h = Math.min(height, bottom + 1 + MARGIN);
  if (w >= width || h >= height) throw new Error(`content reaches the ${WINDOW.width}x${WINDOW.height} window's edge`);
  const out = Buffer.alloc(w * h * 4);
  for (let y = 0; y < h; y++) pixels.copy(out, y * w * 4, y * width * 4, (y * width + w) * 4);
  return { out, w, h };
}

for (const part of ["foundations", "components", "screens"]) {
  const pixels = shoot(`file://${resolve(DIR, "guide.html")}?part=${part}`, WINDOW.width, WINDOW.height);
  const { out, w, h } = trim(pixels, WINDOW.width, WINDOW.height);
  writeFileSync(join(DIR, `${part}.png`), encode(out, w, h, false));
}
