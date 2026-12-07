// Renders the Google Play listing graphics from the launcher icon and the
// app's fonts, using the Playwright that a ttrpg-codex checkout installs.
//
//   node tools/render-store-graphics.mjs ../ttrpg-codex
//
// Writes play-store/graphics/icon-512.png (the listing icon) and
// feature-graphic-<language>.jpg (1024×500, opaque, as Play requires).
import fs from "node:fs";
import path from "node:path";
import { pathToFileURL } from "node:url";

const host = path.resolve(process.argv[2] ?? "../ttrpg-codex");
const repo = path.resolve(import.meta.dirname, "..");
const res = path.join(repo, "app/src/main/res");
const out = path.join(repo, "play-store/graphics");
const playwrightEntry = path.join(host, "node_modules/playwright/index.mjs");
if (!fs.existsSync(playwrightEntry)) {
  throw new Error(`${host} has no Playwright installed (run npm ci there first)`);
}
const { chromium } = await import(pathToFileURL(playwrightEntry).href);

// The launcher's adaptive icon: one background fill and stroked foreground paths.
const background = /fillColor="#FF([0-9A-F]{6})"/i.exec(
  fs.readFileSync(path.join(res, "drawable/ic_launcher_background.xml"), "utf8"),
)[1];
const foreground = fs.readFileSync(path.join(res, "drawable/ic_launcher_foreground.xml"), "utf8");
const strokes = [...foreground.matchAll(/<path([^>]*)\/>/g)].map(([, attributes]) => {
  const attribute = (name) => new RegExp(`android:${name}="([^"]*)"`).exec(attributes)?.[1];
  return `<path d="${attribute("pathData")}" fill="none" stroke="#${attribute("strokeColor").slice(3)}" stroke-width="${attribute("strokeWidth")}" stroke-linejoin="round" stroke-linecap="round"/>`;
});
if (strokes.length === 0) throw new Error("No paths in ic_launcher_foreground.xml");
// Launchers show the middle 72 of the adaptive icon's 108 units; so does the listing icon.
const die = (size) => `<svg xmlns="http://www.w3.org/2000/svg" width="${size}" height="${size}" viewBox="18 18 72 72">${strokes.join("")}</svg>`;

// Inlined, because a page set from a string may not load file URLs.
const font = (family, file, style = "normal") => {
  const data = fs.readFileSync(path.join(res, "font", file)).toString("base64");
  return `@font-face { font-family: "${family}"; font-style: ${style}; src: url("data:font/ttf;base64,${data}"); }`;
};
const fonts = [font("Cinzel", "cinzel_variable.ttf"), font("Lora", "lora_italic_variable.ttf", "italic")].join("\n");

const taglines = {
  "en-US": "Your campaign, maps and character sheet at the table",
  // Czech keeps a one-letter preposition on the line of the word after it.
  "cs-CZ": "Kampaň, mapy a deník postavy přímo u stolu",
};

const featureGraphic = (tagline) => `<!doctype html><html><head><meta charset="utf-8"><style>
${fonts}
html, body { margin: 0; width: 1024px; height: 500px; overflow: hidden; }
body {
  display: flex; align-items: center; gap: 40px; padding: 0 72px; box-sizing: border-box;
  background: radial-gradient(circle at 26% 50%, #3a2c10 0%, #1c1509 42%, #0e0a05 100%);
}
.die { flex: none; width: 280px; height: 280px; filter: drop-shadow(0 0 24px rgba(200, 160, 64, 0.35)); }
h1 { margin: 0; font: 600 68px/1.05 "Cinzel", serif; color: #f0d58c; letter-spacing: 0.02em; }
p { margin: 22px 0 0; font: italic 400 30px/1.3 "Lora", serif; color: #d4c49a; }
</style></head><body>
<div class="die">${die(280)}</div>
<div><h1>Living<br>Scroll</h1><p>${tagline}</p></div>
</body></html>`;

const iconPage = `<!doctype html><html><head><style>
html, body { margin: 0; width: 512px; height: 512px; background: #${background}; }
</style></head><body>${die(512)}</body></html>`;

fs.mkdirSync(out, { recursive: true });
const browser = await chromium.launch();
try {
  const page = await browser.newPage({ deviceScaleFactor: 1 });
  await page.setViewportSize({ width: 512, height: 512 });
  await page.setContent(iconPage);
  await page.screenshot({ path: path.join(out, "icon-512.png") });
  await page.setViewportSize({ width: 1024, height: 500 });
  for (const [language, tagline] of Object.entries(taglines)) {
    await page.setContent(featureGraphic(tagline));
    await page.evaluate(() => document.fonts.ready);
    await page.screenshot({ path: path.join(out, `feature-graphic-${language}.jpg`), type: "jpeg", quality: 92 });
  }
} finally {
  await browser.close();
}
console.log(`Wrote the listing graphics to ${path.relative(repo, out)}`);
