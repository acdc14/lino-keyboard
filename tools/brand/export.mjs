// Renders brand/src SVGs to brand/store PNGs (021) with the image's headless Chromium.
// Play sizes: icon 512x512 32-bit PNG (full square, Play masks it); feature graphic 1024x500 24-bit, no alpha.
import { readFileSync, writeFileSync } from "node:fs";
import { join } from "node:path";
import { encode, render } from "../headless.mjs";

const SRC = "brand/src";
const OUT = "brand/store";
const LINEN = "#ECEDE9";

const svg = (name) => readFileSync(join(SRC, `${name}.svg`), "utf8");
const inner = (text) => text.replace(/^[\s\S]*?<svg[^>]*>/, "").replace(/<\/svg>\s*$/, "");
const dataUri = (text) => `url('data:image/svg+xml;base64,${Buffer.from(text).toString("base64")}')`;

const page = (width, height, body) =>
  `<!DOCTYPE html><html><body style="margin:0;width:${width}px;height:${height}px;overflow:hidden">${body}</body></html>`;

// Store icon: the launcher's visible 72 dp square (background + foreground), full bleed.
const icon = page(512, 512,
  `<svg width="512" height="512" viewBox="18 18 72 72">${inner(svg("launcher-background"))}${inner(svg("launcher-foreground"))}</svg>`);
writeFileSync(join(OUT, "icon-512.png"), encode(render(icon, 512, 512), 512, 512, true));

// Feature graphic: the logo centered on linen with the weave at the logo's scale, no text.
const logoSize = 380;
const weaveTile = (108 / 68) * logoSize;
const feature = page(1024, 500,
  `<div style="width:1024px;height:500px;background:${LINEN} ${dataUri(svg("launcher-background"))} center/${weaveTile}px ${weaveTile}px repeat;` +
  `display:flex;align-items:center;justify-content:center">` +
  `<img width="${logoSize}" height="${logoSize}" src='data:image/svg+xml;base64,${Buffer.from(svg("logo-light")).toString("base64")}'></div>`);
writeFileSync(join(OUT, "feature-graphic.png"), encode(render(feature, 1024, 500), 1024, 500, false));
