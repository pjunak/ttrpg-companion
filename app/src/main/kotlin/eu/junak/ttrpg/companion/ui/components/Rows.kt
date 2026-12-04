package eu.junak.ttrpg.companion.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import eu.junak.ttrpg.companion.R
import eu.junak.ttrpg.companion.ui.theme.Emphasis
import eu.junak.ttrpg.companion.ui.theme.LocalSpacing
import eu.junak.ttrpg.companion.ui.theme.NumberStyles

/**
 * A list row over a fine rule: a title with small [tags] ([Tag]) after it and an
 * optional line under it, and a trailing value or action. A [compact] row is
 * lower, for read-only lists. A row that cannot be used now ([enabled] false)
 * keeps its text readable but dimmed. With [onOpen] a tap on the row opens
 * more about it, whatever [enabled] says; a control in [trailing] keeps its
 * own tap.
 */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    tags: @Composable RowScope.() -> Unit = {},
    enabled: Boolean = true,
    compact: Boolean = false,
    onOpen: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val spacing = LocalSpacing.current
    val open = onOpen?.let { Modifier.clickable(onClickLabel = stringResource(R.string.action_details), role = Role.Button, onClick = it) } ?: Modifier
    Column(modifier.fillMaxWidth().then(open)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = if (compact) spacing.rowCompact else spacing.row).padding(vertical = spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(spacing.md - spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).alpha(if (enabled) 1f else Emphasis.DIMMED)) {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs + spacing.xxs), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f, fill = false))
                    tags()
                }
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            trailing()
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** A [ListRow] that opens something elsewhere, such as the website; the whole row takes the tap. */
@Composable
fun LinkRow(title: String, onClick: () -> Unit, modifier: Modifier = Modifier, subtitle: String? = null) =
    ListRow(title, modifier.clickable(role = Role.Button, onClick = onClick), subtitle) {
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }

/** A small outlined label after a name, such as "C" for concentration or "Dis" for disadvantage. */
@Composable
fun Tag(text: String, modifier: Modifier = Modifier, tone: Color? = null) {
    val spacing = LocalSpacing.current
    val colors = MaterialTheme.colorScheme
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = tone ?: colors.onSurfaceVariant,
        modifier = modifier
            .border(spacing.hairline, tone ?: colors.outline, MaterialTheme.shapes.extraSmall)
            .padding(horizontal = spacing.xs + spacing.xxs, vertical = spacing.xxs),
    )
}

/** One choice among several, as a bordered row with a radio mark; the chosen one takes the accent colour. */
@Composable
fun ChoiceRow(title: String, selected: Boolean, onSelect: () -> Unit, modifier: Modifier = Modifier, detail: String? = null, enabled: Boolean = true) {
    val spacing = LocalSpacing.current
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = spacing.row)
            .clip(shape)
            .background(if (selected) colors.primaryContainer else colors.surfaceContainer)
            .border(spacing.hairline, if (selected) colors.primary else colors.outlineVariant, shape)
            .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = spacing.md - spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(spacing.md - spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).alpha(if (enabled) 1f else Emphasis.DIMMED))
        if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
    }
}

/** A [ListRow] that switches something on and off; the whole row takes the tap. */
@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
) = ListRow(
    title,
    modifier.toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange),
    subtitle,
    enabled = enabled,
) {
    Switch(checked = checked, onCheckedChange = null, enabled = enabled)
}

/**
 * Uses as pips: [left] filled, the rest of [total] empty. With [onGiveBack],
 * each empty pip takes a tap that gives one use back, so a mis-tap can be
 * undone. The caller says how many are left in words; the pips themselves
 * are only read out where they can be tapped.
 */
@Composable
fun PipRow(total: Int, left: Int, onGiveBack: (() -> Unit)?, giveBackLabel: String, modifier: Modifier = Modifier) {
    val spacing = LocalSpacing.current
    val color = MaterialTheme.colorScheme.primary
    Row(modifier) {
        repeat(total) { index ->
            val filled = index < left
            val tap = if (!filled && onGiveBack != null) {
                Modifier
                    .clickable(role = Role.Button, onClick = onGiveBack)
                    .semantics { contentDescription = giveBackLabel }
            } else {
                Modifier.clearAndSetSemantics {}
            }
            Box(Modifier.size(spacing.pipTouch).clip(CircleShape).then(tap), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(spacing.pip)
                        .clip(CircleShape)
                        .then(if (filled) Modifier.background(color) else Modifier)
                        .border(spacing.xxs, color, CircleShape),
                )
            }
        }
    }
}

/**
 * A count between a button that takes one away and one that adds one;
 * [onStep] gets -1 or 1. Taking away stops at zero. [description] reads the
 * count out, and the buttons say what they do through [lessLabel] and
 * [moreLabel].
 */
@Composable
fun CountStepper(
    count: Int,
    description: String,
    lessLabel: String,
    moreLabel: String,
    onStep: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val spacing = LocalSpacing.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(onClick = { onStep(-1) }, enabled = enabled && count > 0) { Icon(Icons.Outlined.Remove, contentDescription = lessLabel) }
        Text(
            count.toString(),
            style = NumberStyles.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = spacing.xl).clearAndSetSemantics { contentDescription = description },
        )
        FilledTonalIconButton(onClick = { onStep(1) }, enabled = enabled) { Icon(Icons.Outlined.Add, contentDescription = moreLabel) }
    }
}
