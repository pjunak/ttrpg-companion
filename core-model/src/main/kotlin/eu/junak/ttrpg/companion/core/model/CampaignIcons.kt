package eu.junak.ttrpg.companion.core.model

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

const val CUSTOM_ICON_PACK_CONTRACT = "codex-icon-pack.v1"
const val MAX_CUSTOM_ICON_PACKS = 8
const val MAX_PACK_JSON_BYTES = 768 * 1024

private const val MAX_SHEETS_PER_PACK = 8
private const val MAX_SHEET_DATA_URL_CHARS = 520 * 1024
private const val MAX_ICON_DATA_URL_CHARS = 132 * 1024
private const val MAX_ART_DATA_URL_CHARS = 264 * 1024
private const val MAX_VECTOR_PRIMITIVES = 48
private const val MAX_PATH_LENGTH = 4096
private const val STORED_ICON_PREFIX = "icon:"

/** The three built-in icon styles offered by the host (`settings/appearance`). */
enum class BuiltInIconStyle(val wire: String) {
    MEDIEVAL("medieval"),
    MODERN("modern"),
    SCIFI("scifi"),
    ;

    companion object {
        fun parseOrNull(value: String): BuiltInIconStyle? = entries.firstOrNull { it.wire == value }
    }
}

/** Illustrated emblem slots used for empty states, loading seals and fallback portraits. */
enum class UiArtSlot(val wire: String) {
    LOADING_SEAL("loading-seal"),
    EMPTY_GRAPH("empty-graph"),
    EMPTY_ARCHIVE("empty-archive"),
    FALLBACK_CHARACTER("fallback-character"),
    FALLBACK_PARTY("fallback-party"),
    FALLBACK_COMPANION("fallback-companion"),
    ;

    companion object {
        fun parseOrNull(value: String): UiArtSlot? = entries.firstOrNull { it.wire == value }
    }
}

/** Every semantic UI icon name supported by `ttrpg-codex` and `codex-icon-pack.v1`. */
val ALL_UI_ICON_NAMES: Set<String> = setOf(
    "overview", "party", "characters", "locations", "events", "mysteries", "factions", "pantheon",
    "artifacts", "history", "companions", "world-map", "graph", "addons",
    "search", "dm", "settings", "appearance", "branding", "sidebar", "sessions", "recovery",
    "language", "menu", "eye",
    "edit", "delete", "add", "minus", "close", "check", "link", "download", "upload", "move",
    "target", "globe", "clock", "candle", "crown", "heart", "flag", "skull", "sparkle", "warning",
    "split-pane", "chevron-down", "chevron-right", "arrow-left", "arrow-right", "arrow-up",
    "arrow-down", "highlight", "list-menu", "more", "refresh", "undo", "redo", "external", "expand",
    "info", "copy", "grip", "swap", "filter", "send", "backspace", "route",
    "cloud-done", "cloud-sync", "cloud-off",
    "class", "subclass", "feature", "species", "background", "feat", "spell", "armor", "weapon",
    "gear", "tool", "pack", "mount", "poison", "magic-item", "monster", "rule", "library",
    "bolt", "speed", "abilities", "concentration", "senses",
    "shield", "shield-filled", "blades", "dagger", "bow", "fortress", "scales", "flame",
    "moon", "sun", "star", "star-filled", "dragon", "wolf", "bird", "rose", "tree", "anchor",
    "gem", "coin", "mask", "anvil", "orb", "chains", "cross", "frost",
)

/** Every bundled map marker ID supported by `ttrpg-codex` and `codex-icon-pack.v1`. */
val ALL_MAP_MARKER_IDS: Set<String> = DEFAULT_MARKER_SIZES.keys

private val legacyDefaultIconMap: Map<String, String> = mapOf(
    "🛡" to "party",
    "🛡️" to "party",
    "⚑" to "flag",
    "✝" to "cross",
    "✝️" to "cross",
    "🐾" to "companions",
    "📍" to "locations",
)

/**
 * Resolves a stored badge/icon value (`icon:<name>` or one of the host's legacy
 * default glyphs) to a semantic [ALL_UI_ICON_NAMES] identifier, or null when
 * [value] is user-authored text or a custom emoji.
 */
fun storedIconName(value: String?): String? {
    val trimmed = value?.trim()?.takeIf(String::isNotEmpty) ?: return null
    if (trimmed.startsWith(STORED_ICON_PREFIX)) {
        return trimmed.removePrefix(STORED_ICON_PREFIX).takeIf(ALL_UI_ICON_NAMES::contains)
    }
    return legacyDefaultIconMap[trimmed]
}

/** Plain text fallback for a stored icon value without exposing raw `icon:` tokens. */
fun storedIconPlainText(value: String?): String {
    val trimmed = value?.trim().orEmpty()
    if (trimmed.startsWith(STORED_ICON_PREFIX) && trimmed.removePrefix(STORED_ICON_PREFIX) in ALL_UI_ICON_NAMES) {
        return ""
    }
    return trimmed
}

/** One vector primitive inside a `24x24` (or custom viewBox) stroked icon. */
sealed interface VectorShape {
    val opacity: Float

    data class Path(val d: String, val filled: Boolean = false, override val opacity: Float = 1f) : VectorShape

    data class Circle(
        val cx: Float,
        val cy: Float,
        val r: Float,
        val filled: Boolean = false,
        override val opacity: Float = 1f,
    ) : VectorShape

    data class Line(
        val x1: Float,
        val y1: Float,
        val x2: Float,
        val y2: Float,
        override val opacity: Float = 1f,
    ) : VectorShape

    data class Rect(
        val x: Float,
        val y: Float,
        val width: Float,
        val height: Float,
        val rx: Float = 0f,
        val filled: Boolean = false,
        override val opacity: Float = 1f,
    ) : VectorShape

    data class Polygon(val points: String, val filled: Boolean = false, override val opacity: Float = 1f) : VectorShape
}

/** A vector, inline raster image or sprite-sheet cell definition for an icon, art slot or map marker. */
sealed interface IconDef {
    data class Vector(
        val paths: List<VectorShape>,
        val viewBoxX: Float = 0f,
        val viewBoxY: Float = 0f,
        val viewBoxWidth: Float = 24f,
        val viewBoxHeight: Float = 24f,
        val stroked: Boolean = true,
    ) : IconDef

    data class Image(val src: String, val pixelated: Boolean = false) : IconDef

    data class Sprite(val sheet: String, val col: Int, val row: Int) : IconDef
}

/** A sprite-sheet grid declared by a custom icon pack. */
data class SpriteSheetDef(
    val id: String,
    val src: String,
    val columns: Int,
    val rows: Int,
    val pixelated: Boolean = false,
)

/** A validated `codex-icon-pack.v1` pack from `settings/iconPacks`. */
data class CustomIconPack(
    val id: String,
    val name: String,
    val description: String,
    val extends: BuiltInIconStyle,
    val sheets: Map<String, SpriteSheetDef>,
    val icons: Map<String, IconDef>,
    val art: Map<UiArtSlot, IconDef>,
    val markers: Map<String, IconDef> = emptyMap(),
)

/**
 * Parses `settings/iconPacks` (`{ "packs": [...] }`), skipping malformed items
 * just as `readStoredCustomIconPacks` on the website does.
 */
fun readStoredCustomIconPacks(element: JsonElement?): List<CustomIconPack> {
    val array = (element as? JsonObject)?.get("packs") as? JsonArray ?: return emptyList()
    val result = mutableListOf<CustomIconPack>()
    val seen = HashSet<String>()
    for (item in array) {
        if (result.size >= MAX_CUSTOM_ICON_PACKS) break
        val parsed = parseCustomIconPack(item) ?: continue
        if (seen.add(parsed.id)) result += parsed
    }
    return result
}

/** Parses one `codex-icon-pack.v1` JSON object, or returns null when invalid. */
fun parseCustomIconPack(element: JsonElement): CustomIconPack? {
    val raw = element as? JsonObject ?: return null
    if (raw.exactString("contractVersion") != CUSTOM_ICON_PACK_CONTRACT) return null
    val id = raw.exactString("id")?.takeIf { packIdRegex.matches(it) && BuiltInIconStyle.parseOrNull(it) == null } ?: return null
    val name = readPackLine(raw["name"], 1, 80) ?: return null
    val description = if (raw["description"] == null) "" else readPackLine(raw["description"], 0, 240) ?: return null
    val baseWire = if (raw["extends"] == null) BuiltInIconStyle.MEDIEVAL.wire else raw.exactString("extends") ?: return null
    val base = BuiltInIconStyle.parseOrNull(baseWire) ?: return null

    if (Json.encodeToString(raw).toByteArray(Charsets.UTF_8).size > MAX_PACK_JSON_BYTES) return null

    val sheets = parseSheets(raw["sheets"] ?: JsonObject(emptyMap())) ?: return null
    val icons = parseIcons(raw["icons"] ?: JsonObject(emptyMap()), sheets) ?: return null
    val art = parseArt(raw["art"] ?: JsonObject(emptyMap()), sheets) ?: return null
    val markers = if (raw["markers"] != null) parseMarkers(raw["markers"]!!, sheets) ?: return null else emptyMap()

    return CustomIconPack(
        id = id,
        name = name,
        description = description,
        extends = base,
        sheets = sheets,
        icons = icons,
        art = art,
        markers = markers,
    )
}

private val packIdRegex = Regex("^[a-z0-9][a-z0-9-]{0,47}$")
private val sheetIdRegex = Regex("^[a-z0-9][a-z0-9_-]{0,31}$")
private val rasterDataUrlRegex = Regex("^data:image/(?:png|webp|jpeg);base64,[A-Za-z0-9+/=]+$")
private val safePathRegex = Regex("^[0-9eE.,\\s+\\-MmLlHhVvCcSsQqTtAaZz]+$")
private val safePointsRegex = Regex("^[0-9eE.,\\s+-]+$")
private val safeViewBoxRegex = Regex("^-?\\d+(?:\\.\\d+)?\\s+-?\\d+(?:\\.\\d+)?\\s+\\d+(?:\\.\\d+)?\\s+\\d+(?:\\.\\d+)?$")
private val opacityRegex = Regex("^(?:0(?:\\.\\d+)?|1(?:\\.0+)?)$")
private val controlCharRegex = Regex("[\\u0000-\\u001f\\u007f]")

private fun readPackLine(element: JsonElement?, min: Int, max: Int): String? {
    val raw = (element as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
    val trimmed = raw.trim()
    if (controlCharRegex.containsMatchIn(trimmed)) return null
    if (trimmed.length !in min..max) return null
    return trimmed
}

private fun parseSheets(element: JsonElement): Map<String, SpriteSheetDef>? {
    val obj = element as? JsonObject ?: return null
    if (obj.size > MAX_SHEETS_PER_PACK) return null
    val result = LinkedHashMap<String, SpriteSheetDef>()
    for ((key, item) in obj) {
        if (!sheetIdRegex.matches(key)) return null
        val sheet = item as? JsonObject ?: return null
        val src = sheet.exactString("src")?.takeIf { it.length <= MAX_SHEET_DATA_URL_CHARS && rasterDataUrlRegex.matches(it) } ?: return null
        val columns = sheet.exactInt("columns")?.takeIf { it in 1..32 } ?: return null
        val rows = sheet.exactInt("rows")?.takeIf { it in 1..32 } ?: return null
        val pixelated = (sheet["pixelated"] as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull == true
        result[key] = SpriteSheetDef(key, src, columns, rows, pixelated)
    }
    return result
}

private fun parseIcons(element: JsonElement, sheets: Map<String, SpriteSheetDef>): Map<String, IconDef>? {
    val obj = element as? JsonObject ?: return null
    val result = LinkedHashMap<String, IconDef>()
    for ((key, item) in obj) {
        if (key !in ALL_UI_ICON_NAMES) return null
        result[key] = parseIconDef(item, sheets) ?: return null
    }
    return result
}

private fun parseIconDef(element: JsonElement, sheets: Map<String, SpriteSheetDef>): IconDef? {
    val obj = element as? JsonObject ?: return null
    return when (obj.exactString("kind")) {
        "image" -> {
            val src = obj.exactString("src")?.takeIf { it.length <= MAX_ICON_DATA_URL_CHARS && rasterDataUrlRegex.matches(it) } ?: return null
            val pixelated = (obj["pixelated"] as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull == true
            IconDef.Image(src, pixelated)
        }
        "sprite" -> parseSpriteRef(obj, sheets)
        else -> parseVectorDef(obj)
    }
}

private fun parseArt(element: JsonElement, sheets: Map<String, SpriteSheetDef>): Map<UiArtSlot, IconDef>? {
    val obj = element as? JsonObject ?: return null
    val result = LinkedHashMap<UiArtSlot, IconDef>()
    for ((key, item) in obj) {
        val slot = UiArtSlot.parseOrNull(key) ?: return null
        result[slot] = parseSlotDef(item, sheets, MAX_ART_DATA_URL_CHARS) ?: return null
    }
    return result
}

private fun parseMarkers(element: JsonElement, sheets: Map<String, SpriteSheetDef>): Map<String, IconDef>? {
    val obj = element as? JsonObject ?: return null
    val result = LinkedHashMap<String, IconDef>()
    for ((key, item) in obj) {
        if (key !in ALL_MAP_MARKER_IDS) return null
        result[key] = parseSlotDef(item, sheets, MAX_ICON_DATA_URL_CHARS) ?: return null
    }
    return result
}

private fun parseSlotDef(element: JsonElement, sheets: Map<String, SpriteSheetDef>, maxChars: Int): IconDef? {
    val primitive = element as? JsonPrimitive
    if (primitive != null && primitive.isString) {
        val src = primitive.content
        if (src.length > maxChars || !rasterDataUrlRegex.matches(src)) return null
        return IconDef.Image(src)
    }
    val obj = element as? JsonObject ?: return null
    if (obj.exactString("kind") == "sprite") return parseSpriteRef(obj, sheets)
    if (obj["paths"] is JsonArray) return parseVectorDef(obj)
    return null
}

private fun parseSpriteRef(obj: JsonObject, sheets: Map<String, SpriteSheetDef>): IconDef.Sprite? {
    val sheetId = obj.exactString("sheet") ?: return null
    val sheet = sheets[sheetId] ?: return null
    val col = obj.exactInt("col")?.takeIf { it in 0..<sheet.columns } ?: return null
    val row = obj.exactInt("row")?.takeIf { it in 0..<sheet.rows } ?: return null
    return IconDef.Sprite(sheetId, col, row)
}

private fun parseVectorDef(obj: JsonObject): IconDef.Vector? {
    val rawPaths = obj["paths"] as? JsonArray ?: return null
    if (rawPaths.isEmpty() || rawPaths.size > MAX_VECTOR_PRIMITIVES) return null
    var vbX = 0f
    var vbY = 0f
    var vbW = 24f
    var vbH = 24f
    if (obj["viewBox"] != null) {
        val vb = obj.exactString("viewBox")?.trim()?.takeIf(safeViewBoxRegex::matches) ?: return null
        val parts = vb.split(Regex("\\s+")).mapNotNull(String::toFloatOrNull)
        if (parts.size != 4 || parts[2] <= 0f || parts[3] <= 0f) return null
        vbX = parts[0]
        vbY = parts[1]
        vbW = parts[2]
        vbH = parts[3]
    }
    val shapes = ArrayList<VectorShape>(rawPaths.size)
    for (entry in rawPaths) {
        val item = entry as? JsonObject ?: return null
        val filled = item.exactString("fill") == "currentColor"
        val opacity = item.exactString("opacity")?.takeIf(opacityRegex::matches)?.toFloatOrNull() ?: 1f
        val shape = when (item.exactString("kind")) {
            "path" -> {
                val d = item.exactString("d")?.takeIf { it.isNotEmpty() && it.length <= MAX_PATH_LENGTH && safePathRegex.matches(it) } ?: return null
                VectorShape.Path(d, filled, opacity)
            }
            "circle" -> {
                val cx = item.exactFloat("cx") ?: return null
                val cy = item.exactFloat("cy") ?: return null
                val r = item.exactFloat("r")?.takeIf { it > 0f } ?: return null
                VectorShape.Circle(cx, cy, r, filled, opacity)
            }
            "line" -> {
                val x1 = item.exactFloat("x1") ?: return null
                val y1 = item.exactFloat("y1") ?: return null
                val x2 = item.exactFloat("x2") ?: return null
                val y2 = item.exactFloat("y2") ?: return null
                VectorShape.Line(x1, y1, x2, y2, opacity)
            }
            "rect" -> {
                val x = item.exactFloat("x") ?: return null
                val y = item.exactFloat("y") ?: return null
                val width = item.exactFloat("width")?.takeIf { it > 0f } ?: return null
                val height = item.exactFloat("height")?.takeIf { it > 0f } ?: return null
                val rx = if (item["rx"] != null) item.exactFloat("rx")?.takeIf { it >= 0f } ?: return null else 0f
                VectorShape.Rect(x, y, width, height, rx, filled, opacity)
            }
            "polygon" -> {
                val points = item.exactString("points")?.takeIf { it.isNotEmpty() && it.length <= MAX_PATH_LENGTH && safePointsRegex.matches(it) } ?: return null
                VectorShape.Polygon(points, filled, opacity)
            }
            else -> return null
        }
        shapes += shape
    }
    return IconDef.Vector(shapes, vbX, vbY, vbW, vbH)
}

private fun JsonObject.exactString(field: String): String? =
    (this[field] as? JsonPrimitive)?.takeIf { it.isString }?.content

private fun JsonObject.exactInt(field: String): Int? =
    (this[field] as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull?.takeIf { it in Int.MIN_VALUE..Int.MAX_VALUE }?.toInt()

private fun JsonObject.exactFloat(field: String): Float? =
    (this[field] as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull?.takeIf(Double::isFinite)?.toFloat()
