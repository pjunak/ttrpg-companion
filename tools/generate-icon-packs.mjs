// Generates the app's built-in icon packs from a ttrpg-codex checkout, so the
// phone draws the same icons, map markers and emblems as the website.
//
//   node tools/generate-icon-packs.mjs ../ttrpg-codex
//
// Needs Node 26 or newer (it loads the host's TypeScript pack modules).
// Writes app/src/main/kotlin/.../ui/icons/IconPacks.kt and copies the
// emblems into app/src/main/res/drawable-nodpi/art_<style>_<slot>.webp.
import fs from "node:fs";
import { registerHooks } from "node:module";
import path from "node:path";
import { pathToFileURL } from "node:url";

const host = path.resolve(process.argv[2] ?? "../ttrpg-codex");
const app = path.resolve(import.meta.dirname, "../app/src/main");
const iconsDir = path.join(host, "frontend/src/ui/icons");
if (!fs.existsSync(path.join(iconsDir, "types.ts"))) {
  throw new Error(`${host} is not a ttrpg-codex checkout (no frontend/src/ui/icons/types.ts)`);
}

// The packs import their emblems as Vite asset URLs; the generator copies the files instead.
// They name their shared shapes by the built file, which Node resolves to the source.
registerHooks({
  resolve(specifier, context, nextResolve) {
    const source = specifier.startsWith(".") ? specifier.replace(/\.js$/, ".ts") : specifier;
    return nextResolve(source, context);
  },
  load(url, context, nextLoad) {
    if (url.endsWith(".webp")) return { format: "module", shortCircuit: true, source: 'export default "";' };
    return nextLoad(url, context);
  },
});

const load = (file) => import(pathToFileURL(path.join(iconsDir, file)).href);
const { medievalIconPack } = await load("packs/medieval.ts");
const { modernIconPack } = await load("packs/modern.ts");
const { scifiIconPack } = await load("packs/scifi.ts");
const { allMapMarkerIds, allUiArtSlots, allUiIconNames } = await load("types.ts");

const styles = ["medieval", "modern", "scifi"];
const resDir = path.join(app, "res/drawable-nodpi");
fs.mkdirSync(resDir, { recursive: true });
const artResource = (style, slot) => `art_${style}_${slot.replaceAll("-", "_")}`;
for (const style of styles) {
  for (const slot of allUiArtSlots) {
    fs.copyFileSync(
      path.join(iconsDir, `packs/${style}/art/${slot}.webp`),
      path.join(resDir, `${artResource(style, slot)}.webp`),
    );
  }
}

const float = (n) => `${Number(n)}f`;
const kotlinString = (s) => `"${s.replaceAll("\\", "\\\\").replaceAll('"', '\\"').replaceAll("$", "\\$")}"`;

function shape(node) {
  const opacity = node.opacity !== undefined ? `, opacity = ${float(node.opacity)}` : "";
  const filled = node.fill === "currentColor" ? ", filled = true" : "";
  switch (node.kind) {
    case "path":
      return `VectorShape.Path(${kotlinString(node.d)}${filled}${opacity})`;
    case "circle":
      return `VectorShape.Circle(${float(node.cx)}, ${float(node.cy)}, ${float(node.r)}${filled}${opacity})`;
    case "line":
      return `VectorShape.Line(${float(node.x1)}, ${float(node.y1)}, ${float(node.x2)}, ${float(node.y2)}${opacity})`;
    case "rect": {
      const rx = node.rx !== undefined ? `, rx = ${float(node.rx)}` : "";
      return `VectorShape.Rect(${float(node.x)}, ${float(node.y)}, ${float(node.width)}, ${float(node.height)}${rx}${filled}${opacity})`;
    }
    case "polygon":
      return `VectorShape.Polygon(${kotlinString(node.points)}${filled}${opacity})`;
    default:
      throw new Error(`Unsupported shape kind: ${node.kind}`);
  }
}

function vector(definition, stroked) {
  let viewBox = "";
  if (definition.viewBox && definition.viewBox.trim() !== "0 0 24 24") {
    const [x, y, w, h] = definition.viewBox.trim().split(/\s+/).map(Number);
    viewBox = `, viewBoxX = ${float(x)}, viewBoxY = ${float(y)}, viewBoxWidth = ${float(w)}, viewBoxHeight = ${float(h)}`;
  }
  const shapes = definition.paths.map((node) => `            ${shape(node)},`).join("\n");
  return `IconDef.Vector(\n        listOf(\n${shapes}\n        )${viewBox}${stroked ? "" : ", stroked = false"},\n    )`;
}

// The medieval style draws the host's bundled marker artwork (frontend/public/icons-defaults).
const medievalMarkers = {};
for (const id of allMapMarkerIds) {
  const file = path.join(host, `frontend/public/icons-defaults/${id}.svg`);
  const svg = fs.readFileSync(file, "utf8");
  const viewBox = svg.match(/viewBox="([^"]+)"/)?.[1];
  const paths = [...svg.matchAll(/<path[^>]*\sd="([^"]+)"[^>]*\/?>/g)].map((m) => ({
    kind: "path",
    d: m[1],
    fill: "currentColor",
  }));
  if (!viewBox || paths.length === 0) throw new Error(`Cannot read marker artwork ${file}`);
  medievalMarkers[id] = { viewBox, paths };
}

function iconsFunction(name, pack) {
  const entries = allUiIconNames.map((icon) => {
    const definition = pack.icons[icon];
    if (!definition?.paths) throw new Error(`${pack.id} has no vector icon ${icon}`);
    return `    "${icon}" to ${vector(definition, true)},`;
  });
  return `private fun ${name}(): Map<String, IconDef> = mapOf(\n${entries.join("\n")}\n)`;
}

function markersFunction(name, markers, stroked) {
  const entries = allMapMarkerIds.map((id) => {
    const definition = markers?.[id];
    if (!definition?.paths) throw new Error(`${name} has no vector marker ${id}`);
    return `    "${id}" to ${vector(definition, stroked)},`;
  });
  return `private fun ${name}(): Map<String, IconDef> = mapOf(\n${entries.join("\n")}\n)`;
}

const slotEnum = (slot) => `UiArtSlot.${slot.toUpperCase().replaceAll("-", "_")}`;
const artMap = (style) =>
  `mapOf(\n${allUiArtSlots.map((slot) => `                ${slotEnum(slot)} to R.drawable.${artResource(style, slot)},`).join("\n")}\n            )`;
const pack = (style) => `    val ${style}: BuiltInPackData by lazy {
        BuiltInPackData(
            style = BuiltInIconStyle.${style.toUpperCase()},
            icons = ${style}Icons(),
            markers = ${style}Markers(),
            artRes = ${artMap(style)},
        )
    }`;

const kotlin = `// Generated by tools/generate-icon-packs.mjs from ttrpg-codex's
// frontend/src/ui/icons/packs and frontend/public/icons-defaults. Do not edit;
// run the generator again after the host's icons change.
package eu.junak.ttrpg.companion.ui.icons

import androidx.annotation.DrawableRes
import eu.junak.ttrpg.companion.R
import eu.junak.ttrpg.companion.core.model.BuiltInIconStyle
import eu.junak.ttrpg.companion.core.model.IconDef
import eu.junak.ttrpg.companion.core.model.UiArtSlot
import eu.junak.ttrpg.companion.core.model.VectorShape

internal data class BuiltInPackData(
    val style: BuiltInIconStyle,
    val icons: Map<String, IconDef>,
    val markers: Map<String, IconDef>,
    val artRes: Map<UiArtSlot, Int>,
)

internal object BuiltInIconPacks {
${styles.map(pack).join("\n\n")}

    fun of(style: BuiltInIconStyle): BuiltInPackData = when (style) {
        BuiltInIconStyle.MEDIEVAL -> medieval
        BuiltInIconStyle.MODERN -> modern
        BuiltInIconStyle.SCIFI -> scifi
    }

    @DrawableRes
    fun fallbackArt(slot: UiArtSlot): Int = medieval.artRes.getValue(slot)
}

${iconsFunction("medievalIcons", medievalIconPack)}

${iconsFunction("modernIcons", modernIconPack)}

${iconsFunction("scifiIcons", scifiIconPack)}

${markersFunction("medievalMarkers", medievalMarkers, false)}

${markersFunction("modernMarkers", modernIconPack.markers, true)}

${markersFunction("scifiMarkers", scifiIconPack.markers, true)}
`;

const target = path.join(app, "kotlin/eu/junak/ttrpg/companion/ui/icons/IconPacks.kt");
fs.writeFileSync(target, kotlin, "utf8");
console.log(
  `Wrote ${path.relative(process.cwd(), target)}: ${allUiIconNames.length} icons, ${allMapMarkerIds.length} markers, ${allUiArtSlots.length} emblems per style`,
);
