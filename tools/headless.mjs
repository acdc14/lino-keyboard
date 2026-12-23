// Headless Chromium screenshots and PNG encoding for the export scripts, run in the pinned Playwright image.
import { execFileSync } from "node:child_process";
import { mkdtempSync, readFileSync, readdirSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import zlib from "node:zlib";

function chrome() {
  const root = "/ms-playwright";
  const dir = readdirSync(root).find((d) => d.startsWith("chromium_headless_shell-"));
  if (!dir) throw new Error("headless Chromium not found in the Playwright image");
  return join(root, dir, "chrome-headless-shell-linux64", "chrome-headless-shell");
}

/** Screenshot of [url] in a [width] x [height] window, as RGBA pixels. */
export function shoot(url, width, height) {
  const dir = mkdtempSync(join(tmpdir(), "shot-"));
  const shot = join(dir, "shot.png");
  execFileSync(chrome(), [
    "--no-sandbox", "--hide-scrollbars", "--force-device-scale-factor=1", "--force-color-profile=srgb",
    `--window-size=${width},${height}`, `--screenshot=${shot}`, url,
  ], { stdio: "ignore" });
  return decode(readFileSync(shot), width, height);
}

/** Screenshot of the page [html]. */
export function render(html, width, height) {
  const dir = mkdtempSync(join(tmpdir(), "page-"));
  const page = join(dir, "page.html");
  writeFileSync(page, html);
  return shoot(`file://${page}`, width, height);
}

// PNG decode of Chromium's 8-bit RGB/RGBA screenshot into RGBA pixels.
function decode(png, width, height) {
  let pos = 8;
  let w = 0, h = 0, type = 0;
  const idat = [];
  while (pos < png.length) {
    const len = png.readUInt32BE(pos);
    const kind = png.toString("ascii", pos + 4, pos + 8);
    const data = png.subarray(pos + 8, pos + 8 + len);
    if (kind === "IHDR") {
      w = data.readUInt32BE(0); h = data.readUInt32BE(4); type = data[9];
      if (data[8] !== 8 || (type !== 2 && type !== 6)) throw new Error("unexpected screenshot format");
    } else if (kind === "IDAT") idat.push(data);
    pos += 12 + len;
  }
  if (w !== width || h !== height) throw new Error(`screenshot is ${w}x${h}, expected ${width}x${height}`);
  const bpp = type === 6 ? 4 : 3;
  const raw = zlib.inflateSync(Buffer.concat(idat));
  const stride = w * bpp;
  const pixels = Buffer.alloc(w * h * 4);
  let prev = Buffer.alloc(stride);
  for (let y = 0; y < h; y++) {
    const filter = raw[y * (stride + 1)];
    const line = Buffer.from(raw.subarray(y * (stride + 1) + 1, (y + 1) * (stride + 1)));
    for (let i = 0; i < stride; i++) {
      const a = i >= bpp ? line[i - bpp] : 0;
      const b = prev[i];
      const c = i >= bpp ? prev[i - bpp] : 0;
      let add = 0;
      if (filter === 1) add = a;
      else if (filter === 2) add = b;
      else if (filter === 3) add = (a + b) >> 1;
      else if (filter === 4) {
        const p = a + b - c, pa = Math.abs(p - a), pb = Math.abs(p - b), pc = Math.abs(p - c);
        add = pa <= pb && pa <= pc ? a : pb <= pc ? b : c;
      }
      line[i] = (line[i] + add) & 0xff;
    }
    for (let x = 0; x < w; x++) {
      for (let k = 0; k < 3; k++) pixels[(y * w + x) * 4 + k] = line[x * bpp + k];
      pixels[(y * w + x) * 4 + 3] = bpp === 4 ? line[x * bpp + 3] : 0xff;
    }
    prev = line;
  }
  return pixels;
}

const CRC = new Int32Array(256).map((_, n) => {
  let c = n;
  for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
  return c;
});
function crc32(buf) {
  let c = -1;
  for (const b of buf) c = CRC[(c ^ b) & 0xff] ^ (c >>> 8);
  return (c ^ -1) >>> 0;
}
function chunk(kind, data) {
  const head = Buffer.alloc(8);
  head.writeUInt32BE(data.length, 0);
  head.write(kind, 4, "ascii");
  const crc = Buffer.alloc(4);
  crc.writeUInt32BE(crc32(Buffer.concat([head.subarray(4), data])), 0);
  return Buffer.concat([head, data, crc]);
}

export function encode(pixels, width, height, alpha) {
  const bpp = alpha ? 4 : 3;
  const raw = Buffer.alloc(height * (width * bpp + 1));
  for (let y = 0; y < height; y++) {
    const row = y * (width * bpp + 1);
    for (let x = 0; x < width; x++) {
      for (let k = 0; k < bpp; k++) raw[row + 1 + x * bpp + k] = pixels[(y * width + x) * 4 + k];
    }
  }
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(width, 0);
  ihdr.writeUInt32BE(height, 4);
  ihdr[8] = 8;
  ihdr[9] = alpha ? 6 : 2;
  return Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
    chunk("IHDR", ihdr),
    chunk("IDAT", zlib.deflateSync(raw, { level: 9 })),
    chunk("IEND", Buffer.alloc(0)),
  ]);
}
