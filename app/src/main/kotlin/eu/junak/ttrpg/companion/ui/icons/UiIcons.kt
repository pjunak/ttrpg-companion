package eu.junak.ttrpg.companion.ui.icons

import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import eu.junak.ttrpg.companion.core.model.BuiltInIconStyle
import eu.junak.ttrpg.companion.core.model.CampaignSettings
import eu.junak.ttrpg.companion.core.model.IconDef
import eu.junak.ttrpg.companion.core.model.SpriteSheetDef
import eu.junak.ttrpg.companion.core.model.UiArtSlot
import eu.junak.ttrpg.companion.core.model.VectorShape
import eu.junak.ttrpg.companion.core.model.storedIconName
import eu.junak.ttrpg.companion.core.model.storedIconPlainText
import kotlin.math.min
import kotlin.math.roundToInt

/** Whether the app uses each site's own icon style/pack or overrides it device-wide. */
enum class IconStylePreference {
    SITE,
    MEDIEVAL,
    MODERN,
    SCIFI,
}

val LocalIconStylePreference = staticCompositionLocalOf { IconStylePreference.SITE }

/** The active resolved icon pack for the current screen. */
@Immutable
data class ResolvedIconPack(
    val id: String,
    val sheets: Map<String, SpriteSheetDef>,
    val icons: Map<String, IconDef>,
    val markers: Map<String, IconDef>,
    val customArt: Map<UiArtSlot, IconDef>,
    val baseArtRes: Map<UiArtSlot, Int>,
)

fun resolveIconPack(preference: IconStylePreference, settings: CampaignSettings?): ResolvedIconPack {
    when (preference) {
        IconStylePreference.MEDIEVAL -> return builtInPack(BuiltInIconStyle.MEDIEVAL)
        IconStylePreference.MODERN -> return builtInPack(BuiltInIconStyle.MODERN)
        IconStylePreference.SCIFI -> return builtInPack(BuiltInIconStyle.SCIFI)
        IconStylePreference.SITE -> Unit
    }
    val styleId = settings?.iconStyle.orEmpty()
    val custom = settings?.iconPacks?.firstOrNull { it.id == styleId }
    if (custom != null) {
        val base = BuiltInIconPacks.of(custom.extends)
        return ResolvedIconPack(
            id = custom.id,
            sheets = custom.sheets,
            icons = base.icons + custom.icons,
            markers = base.markers + custom.markers,
            customArt = custom.art,
            baseArtRes = base.artRes,
        )
    }
    return builtInPack(BuiltInIconStyle.parseOrNull(styleId) ?: BuiltInIconStyle.MEDIEVAL)
}

private fun builtInPack(style: BuiltInIconStyle): ResolvedIconPack {
    val data = BuiltInIconPacks.of(style)
    return ResolvedIconPack(
        id = style.wire,
        sheets = emptyMap(),
        icons = data.icons,
        markers = data.markers,
        customArt = emptyMap(),
        baseArtRes = data.artRes,
    )
}

val LocalIconPack = staticCompositionLocalOf { builtInPack(BuiltInIconStyle.MEDIEVAL) }

/** Draws a semantic UI icon from the active built-in or custom icon pack. */
@Composable
fun UiIcon(
    name: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    val pack = LocalIconPack.current
    val def = pack.icons[name] ?: BuiltInIconPacks.medieval.icons[name] ?: return
    IconDefContent(def, pack, contentDescription, modifier, tint)
}

/** Draws a bundled or custom-pack map marker icon for [markerId]. */
@Composable
fun UiMapMarker(
    markerId: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val pack = LocalIconPack.current
    val def = pack.markers[markerId]
        ?: BuiltInIconPacks.medieval.markers[markerId]
        ?: pack.icons["locations"]
        ?: BuiltInIconPacks.medieval.icons["locations"]
        ?: return
    IconDefContent(def, pack, contentDescription = null, modifier = modifier, tint = tint)
}

/** Draws an illustrated emblem slot from the active icon pack (or custom pack override). */
@Composable
fun UiArt(
    slot: UiArtSlot,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    tint: Color = MaterialTheme.colorScheme.primary,
) {
    val pack = LocalIconPack.current
    val custom = pack.customArt[slot]
    if (custom != null) {
        IconDefContent(custom, pack, contentDescription, modifier, tint)
        return
    }
    Image(
        painter = painterResource(pack.baseArtRes[slot] ?: BuiltInIconPacks.fallbackArt(slot)),
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = modifier,
    )
}

/**
 * Renders a stored badge/icon value (`icon:<name>` or legacy default glyph)
 * through the active icon pack, or literal text/emoji when user-authored.
 */
@Composable
fun StoredIcon(
    value: String,
    tint: Color,
    size: Dp,
    contentDescription: String? = null,
    textStyle: TextStyle = LocalTextStyle.current,
) {
    val resolved = storedIconName(value)
    if (resolved != null) {
        UiIcon(resolved, contentDescription = contentDescription, modifier = Modifier.size(size), tint = tint)
        return
    }
    val plain = storedIconPlainText(value)
    if (plain.isNotEmpty()) {
        val semantics = if (contentDescription != null) {
            Modifier.semantics { this.contentDescription = contentDescription }
        } else {
            Modifier
        }
        Text(plain, color = tint, style = textStyle, maxLines = 1, modifier = semantics)
    }
}

@Composable
private fun IconDefContent(
    def: IconDef,
    pack: ResolvedIconPack,
    contentDescription: String?,
    modifier: Modifier,
    tint: Color,
) {
    when (def) {
        is IconDef.Vector -> {
            val vector = remember(def) { vectorCache.get(def) ?: buildImageVector(def).also { vectorCache.put(def, it) } }
            Icon(imageVector = vector, contentDescription = contentDescription, modifier = modifier, tint = tint)
        }
        is IconDef.Image -> {
            val bitmap = remember(def.src) { decodeDataUrlBitmap(def.src) }
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Fit,
                    filterQuality = if (def.pixelated) FilterQuality.None else FilterQuality.Low,
                    modifier = modifier.size(24.dp),
                )
            }
        }
        is IconDef.Sprite -> {
            val sheet = pack.sheets[def.sheet] ?: return
            val bitmap = remember(sheet.src) { decodeDataUrlBitmap(sheet.src) } ?: return
            val semantics = if (contentDescription != null) {
                Modifier.semantics {
                    this.contentDescription = contentDescription
                    this.role = Role.Image
                }
            } else {
                Modifier
            }
            Canvas(modifier.size(24.dp).then(semantics)) {
                val cellW = (bitmap.width / sheet.columns).coerceAtLeast(1)
                val cellH = (bitmap.height / sheet.rows).coerceAtLeast(1)
                val scale = min(size.width / cellW, size.height / cellH)
                val dstW = (cellW * scale).roundToInt().coerceAtLeast(1)
                val dstH = (cellH * scale).roundToInt().coerceAtLeast(1)
                val dstX = ((size.width - dstW) / 2f).roundToInt()
                val dstY = ((size.height - dstH) / 2f).roundToInt()
                drawImage(
                    image = bitmap,
                    srcOffset = IntOffset(def.col * cellW, def.row * cellH),
                    srcSize = IntSize(cellW, cellH),
                    dstOffset = IntOffset(dstX, dstY),
                    dstSize = IntSize(dstW, dstH),
                    filterQuality = if (sheet.pixelated) FilterQuality.None else FilterQuality.Low,
                )
            }
        }
    }
}

private val vectorCache = LruCache<IconDef.Vector, ImageVector>(512)
private val bitmapCache = LruCache<String, ImageBitmap>(32)

private fun decodeDataUrlBitmap(dataUrl: String): ImageBitmap? {
    bitmapCache.get(dataUrl)?.let { return it }
    val comma = dataUrl.indexOf(',')
    if (comma < 0) return null
    val bytes = runCatching { Base64.decode(dataUrl.substring(comma + 1), Base64.DEFAULT) }.getOrNull() ?: return null
    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() ?: return null
    bitmapCache.put(dataUrl, bitmap)
    return bitmap
}

private fun buildImageVector(def: IconDef.Vector): ImageVector {
    val builder = ImageVector.Builder(
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = def.viewBoxWidth,
        viewportHeight = def.viewBoxHeight,
    )
    val strokeWidth = if (def.stroked) 1.75f * (min(def.viewBoxWidth, def.viewBoxHeight) / 24f) else 0f
    val strokeBrush = if (def.stroked) SolidColor(Color.White) else null

    fun ImageVector.Builder.emitShapes() {
        for (shape in def.paths) {
            val nodes = shapeNodes(shape)
            if (nodes.isEmpty()) continue
            val filled = when (shape) {
                is VectorShape.Path -> shape.filled
                is VectorShape.Circle -> shape.filled
                is VectorShape.Line -> false
                is VectorShape.Rect -> shape.filled
                is VectorShape.Polygon -> shape.filled
            }
            addPath(
                pathData = nodes,
                fill = if (filled) SolidColor(Color.White) else null,
                fillAlpha = shape.opacity,
                stroke = strokeBrush,
                strokeAlpha = shape.opacity,
                strokeLineWidth = strokeWidth,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }

    if (def.viewBoxX != 0f || def.viewBoxY != 0f) {
        builder.group(translationX = -def.viewBoxX, translationY = -def.viewBoxY) {
            builder.emitShapes()
        }
    } else {
        builder.emitShapes()
    }
    return builder.build()
}

private fun shapeNodes(shape: VectorShape): List<PathNode> = when (shape) {
    is VectorShape.Path -> runCatching { PathParser().parsePathString(shape.d).toNodes() }.getOrDefault(emptyList())
    is VectorShape.Circle -> listOf(
        PathNode.MoveTo(shape.cx - shape.r, shape.cy),
        PathNode.ArcTo(shape.r, shape.r, 0f, isMoreThanHalf = true, isPositiveArc = true, shape.cx + shape.r, shape.cy),
        PathNode.ArcTo(shape.r, shape.r, 0f, isMoreThanHalf = true, isPositiveArc = true, shape.cx - shape.r, shape.cy),
        PathNode.Close,
    )
    is VectorShape.Line -> listOf(
        PathNode.MoveTo(shape.x1, shape.y1),
        PathNode.LineTo(shape.x2, shape.y2),
    )
    is VectorShape.Rect -> {
        val x = shape.x
        val y = shape.y
        val w = shape.width
        val h = shape.height
        val r = min(shape.rx, min(w / 2f, h / 2f))
        if (r <= 0f) {
            listOf(
                PathNode.MoveTo(x, y),
                PathNode.LineTo(x + w, y),
                PathNode.LineTo(x + w, y + h),
                PathNode.LineTo(x, y + h),
                PathNode.Close,
            )
        } else {
            listOf(
                PathNode.MoveTo(x + r, y),
                PathNode.LineTo(x + w - r, y),
                PathNode.ArcTo(r, r, 0f, isMoreThanHalf = false, isPositiveArc = true, x + w, y + r),
                PathNode.LineTo(x + w, y + h - r),
                PathNode.ArcTo(r, r, 0f, isMoreThanHalf = false, isPositiveArc = true, x + w - r, y + h),
                PathNode.LineTo(x + r, y + h),
                PathNode.ArcTo(r, r, 0f, isMoreThanHalf = false, isPositiveArc = true, x, y + h - r),
                PathNode.LineTo(x, y + r),
                PathNode.ArcTo(r, r, 0f, isMoreThanHalf = false, isPositiveArc = true, x + r, y),
                PathNode.Close,
            )
        }
    }
    is VectorShape.Polygon -> {
        val nums = shape.points.trim().split(Regex("[\\s,]+")).mapNotNull(String::toFloatOrNull)
        if (nums.size < 4) {
            emptyList()
        } else {
            buildList {
                add(PathNode.MoveTo(nums[0], nums[1]))
                var i = 2
                while (i + 1 < nums.size) {
                    add(PathNode.LineTo(nums[i], nums[i + 1]))
                    i += 2
                }
                add(PathNode.Close)
            }
        }
    }
}
