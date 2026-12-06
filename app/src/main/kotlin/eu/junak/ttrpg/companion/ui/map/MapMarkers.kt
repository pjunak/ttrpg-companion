package eu.junak.ttrpg.companion.ui.map

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import eu.junak.ttrpg.companion.R
import eu.junak.ttrpg.companion.core.model.MapEventStop
import eu.junak.ttrpg.companion.core.model.MapPin
import eu.junak.ttrpg.companion.core.model.RecordRef
import eu.junak.ttrpg.companion.ui.icons.StoredIcon
import eu.junak.ttrpg.companion.ui.icons.UiIcon
import eu.junak.ttrpg.companion.ui.icons.UiMapMarker
import eu.junak.ttrpg.companion.ui.theme.Emphasis
import eu.junak.ttrpg.companion.ui.theme.LocalSpacing
import eu.junak.ttrpg.companion.ui.theme.optionColor

/**
 * A location's marker: its uploaded image, the website's marker type from the
 * active icon pack, or the type's symbol, ringed in its first attitude's
 * colour. [scale] follows the DM's marker zoom setting; the touch area stays
 * the same. TalkBack opens it directly; a tap reaches [onOpen] through the
 * map's [detectMarkerTaps].
 */
@Composable
internal fun PinMarker(
    pin: MapPin,
    baseUrl: String,
    focused: Boolean,
    scale: () -> Float,
    onOpen: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val ring = optionColor(pin.attitudeColors.firstOrNull(), MaterialTheme.colorScheme.primary)
    Box(
        Modifier
            .size(maxOf(spacing.markerTouch, pin.size.dp))
            .markerSemantics(pin.ref.name, onOpen),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(if (focused) spacing.xs else spacing.xxs, ring),
            shadowElevation = spacing.xxs,
            modifier = Modifier
                .size(pin.size.dp)
                .graphicsLayer {
                    scaleX = scale()
                    scaleY = scale()
                },
        ) {
            Box(contentAlignment = Alignment.Center) { PinArtwork(pin, baseUrl) }
        }
    }
}

/**
 * A pin's name under its marker. It takes no touches, so a tap reaches the
 * map or a marker below, and TalkBack skips it: the marker reads the name.
 */
@Composable
internal fun PinLabel(name: String) {
    val spacing = LocalSpacing.current
    Text(
        name,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .widthIn(max = spacing.markerLabelWidth)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = Emphasis.MAP_LABEL), MaterialTheme.shapes.extraSmall)
            .padding(horizontal = spacing.xs)
            .clearAndSetSemantics {},
    )
}

@Composable
private fun PinArtwork(pin: MapPin, baseUrl: String) {
    val iconSize = (pin.size * ARTWORK_SHARE).dp
    var customFailed by remember(pin.customIcon) { mutableStateOf(false) }
    val custom = pin.customIcon
    when {
        custom != null && !customFailed -> AsyncImage(
            model = baseUrl + custom,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            onError = { customFailed = true },
            modifier = Modifier.size(iconSize),
        )
        pin.iconId.isNotEmpty() -> UiMapMarker(pin.iconId, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(iconSize))
        pin.glyph.isNotEmpty() -> StoredIcon(pin.glyph, tint = MaterialTheme.colorScheme.primary, size = iconSize, textStyle = MaterialTheme.typography.labelLarge)
        else -> UiIcon("locations", contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(iconSize))
    }
}

/**
 * A spot on the story trail, numbered with its first event's session.
 * [onTap] opens its one event or, for several, offers them in a menu, shown
 * while [choosing]. Taps arrive as [PinMarker]'s do.
 */
@Composable
internal fun EventStopMarker(
    stop: MapEventStop,
    choosing: Boolean,
    onTap: () -> Unit,
    onDismiss: () -> Unit,
    onOpen: (RecordRef) -> Unit,
) {
    val spacing = LocalSpacing.current
    val first = stop.events.first()
    val description = if (stop.events.size == 1) {
        stringResource(R.string.map_event_marker, first.ref.name)
    } else {
        pluralStringResource(R.plurals.map_event_stop, stop.events.size, stop.events.size)
    }
    Box(
        Modifier
            .size(spacing.markerTouch)
            .markerSemantics(description, onTap),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            border = BorderStroke(spacing.xxs, MaterialTheme.colorScheme.tertiary),
            modifier = Modifier.size(spacing.eventMarker),
        ) {
            Box(contentAlignment = Alignment.Center) {
                val label = if (stop.events.size == 1) first.sitting.takeIf { it > 0 }?.toString().orEmpty() else "${stop.events.size}"
                Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
        DropdownMenu(expanded = choosing, onDismissRequest = onDismiss) {
            stop.events.forEach { event ->
                DropdownMenuItem(
                    text = {
                        Text(
                            if (event.sitting > 0) stringResource(R.string.map_event_in_session, event.sitting, event.ref.name) else event.ref.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    onClick = {
                        onDismiss()
                        onOpen(event.ref)
                    },
                )
            }
        }
    }
}

/** A marker reads as a button named [description] that TalkBack can press. */
private fun Modifier.markerSemantics(description: String, onActivate: () -> Unit): Modifier =
    semantics(mergeDescendants = true) {
        contentDescription = description
        role = Role.Button
        onClick {
            onActivate()
            true
        }
    }

private const val ARTWORK_SHARE = 0.62f
