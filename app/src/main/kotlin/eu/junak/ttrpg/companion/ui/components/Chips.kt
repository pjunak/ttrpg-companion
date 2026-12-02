package eu.junak.ttrpg.companion.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import eu.junak.ttrpg.companion.R
import eu.junak.ttrpg.companion.ui.theme.Emphasis
import eu.junak.ttrpg.companion.ui.theme.LocalSpacing

/** How a [RemovableChip] looks: a condition in the alert colours, concentration in the accent. */
enum class ChipTone { CONDITION, CONCENTRATION }

/**
 * A pill naming something that can be ended, such as a condition; tapping it
 * ends it. [removeLabel] is what TalkBack reads, such as "Poisoned. End".
 * With [onOpen] the name opens more about it and only the cross ends it, so
 * reading what a condition does never removes it; the name stays usable
 * while the cross is not [enabled].
 */
@Composable
fun RemovableChip(
    text: String,
    tone: ChipTone,
    removeLabel: String,
    onRemove: () -> Unit,
    enabled: Boolean = true,
    leading: ImageVector? = null,
    onOpen: (() -> Unit)? = null,
) {
    val spacing = LocalSpacing.current
    val colors = MaterialTheme.colorScheme
    val (container, content, border) = when (tone) {
        ChipTone.CONDITION -> Triple(colors.tertiaryContainer, colors.onTertiaryContainer, colors.tertiary)
        ChipTone.CONCENTRATION -> Triple(colors.primaryContainer, colors.onPrimaryContainer, colors.primary)
    }
    if (onOpen != null) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = container, contentColor = content, border = BorderStroke(spacing.hairline, border)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier
                        .weight(1f, fill = false)
                        .clickable(onClickLabel = stringResource(R.string.action_details), role = Role.Button, onClick = onOpen)
                        .defaultMinSize(minHeight = spacing.control)
                        .padding(start = spacing.md - spacing.xs, end = spacing.xs),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs + spacing.xxs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (leading != null) Icon(leading, contentDescription = null, modifier = Modifier.size(spacing.iconSmall))
                    Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box(
                    Modifier
                        .clickable(enabled = enabled, role = Role.Button, onClick = onRemove)
                        .defaultMinSize(minWidth = spacing.control - spacing.sm, minHeight = spacing.control)
                        .alpha(if (enabled) 1f else Emphasis.DIMMED)
                        .clearAndSetSemantics { contentDescription = removeLabel },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(spacing.iconSmall))
                }
            }
        }
        return
    }
    Surface(
        onClick = onRemove,
        enabled = enabled,
        shape = MaterialTheme.shapes.extraLarge,
        color = container,
        contentColor = content,
        border = BorderStroke(spacing.hairline, border),
        modifier = Modifier
            .alpha(if (enabled) 1f else Emphasis.DIMMED)
            .clearAndSetSemantics { contentDescription = removeLabel },
    ) {
        Row(
            Modifier.defaultMinSize(minHeight = spacing.control).padding(horizontal = spacing.md - spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs + spacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) Icon(leading, contentDescription = null, modifier = Modifier.size(spacing.iconSmall))
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(spacing.iconSmall))
        }
    }
}

/** A dashed pill that adds something, such as "+ Condition". */
@Composable
fun AddChip(text: String, icon: ImageVector, onClick: () -> Unit, enabled: Boolean = true) {
    val spacing = LocalSpacing.current
    val outline = MaterialTheme.colorScheme.outline
    val dash = with(LocalDensity.current) { spacing.xs.toPx() }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.extraLarge,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .alpha(if (enabled) 1f else Emphasis.DIMMED)
            .drawBehind {
                val radius = size.height / 2
                drawRoundRect(
                    color = outline,
                    cornerRadius = CornerRadius(radius, radius),
                    style = Stroke(width = spacing.hairline.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))),
                )
            },
    ) {
        Row(
            Modifier.defaultMinSize(minHeight = spacing.control).padding(horizontal = spacing.md - spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs + spacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(spacing.iconSmall))
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** How a [Banner] looks: an alert (something is not saved) or information (the rules changed). */
enum class BannerTone { ALERT, INFO }

/** A strip above a screen's content that says what is wrong and offers [actions], such as Retry. */
@Composable
fun Banner(
    text: String,
    tone: BannerTone,
    modifier: Modifier = Modifier,
    actionsBelow: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val spacing = LocalSpacing.current
    val colors = MaterialTheme.colorScheme
    Surface(
        color = if (tone == BannerTone.ALERT) colors.tertiaryContainer else colors.primaryContainer,
        contentColor = if (tone == BannerTone.ALERT) colors.onTertiaryContainer else colors.onPrimaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier,
    ) {
        if (actionsBelow) {
            // Several actions beside the text would squeeze it into a narrow column.
            Column(Modifier.padding(spacing.md - spacing.xs), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Text(text, style = MaterialTheme.typography.bodyMedium)
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            }
        } else {
            Row(
                Modifier.padding(spacing.md - spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                actions()
            }
        }
    }
}

/** An outlined button in the banner's own colour. */
@Composable
fun BannerButton(text: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = LocalContentColor.current),
        border = BorderStroke(LocalSpacing.current.hairline, LocalContentColor.current),
    ) { Text(text) }
}
