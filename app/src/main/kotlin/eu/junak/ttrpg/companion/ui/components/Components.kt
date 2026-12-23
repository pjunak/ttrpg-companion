package eu.junak.ttrpg.companion.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import eu.junak.ttrpg.companion.R
import eu.junak.ttrpg.companion.core.model.CampaignPage
import eu.junak.ttrpg.companion.core.model.Choice
import eu.junak.ttrpg.companion.core.model.DEFAULT_PARTY_BADGE
import eu.junak.ttrpg.companion.core.model.PortraitMarks
import eu.junak.ttrpg.companion.core.model.RecordRef
import eu.junak.ttrpg.companion.core.model.RecordSummary
import eu.junak.ttrpg.companion.core.model.UiArtSlot
import eu.junak.ttrpg.companion.ui.icons.StoredIcon
import eu.junak.ttrpg.companion.ui.icons.UiArt
import eu.junak.ttrpg.companion.ui.icons.UiIcon
import eu.junak.ttrpg.companion.ui.theme.LocalSpacing
import eu.junak.ttrpg.companion.ui.theme.ReadableWidth
import eu.junak.ttrpg.companion.ui.theme.optionColor

@Composable
fun BackButton(onBack: () -> Unit) {
    IconButton(onClick = onBack) {
        UiIcon("arrow-left", contentDescription = stringResource(R.string.action_back))
    }
}

/** The dot that marks a way into Settings while an app update waits there. */
@Composable
fun UpdateDot() {
    val description = stringResource(R.string.update_pending)
    Badge(Modifier.semantics { contentDescription = description })
}

/** [content], usually an icon, with an [UpdateDot] in its corner while [pending]. */
@Composable
fun UpdateBadge(pending: Boolean, content: @Composable () -> Unit) {
    BadgedBox(badge = { if (pending) UpdateDot() }) { content() }
}

/**
 * A record's portrait from the host; without one, the record's own [icon]
 * (such as a companion's emoji) or its page icon. The border takes the colours
 * of [marks]' attitudes, one line each; without any, [ring] draws the theme's
 * accent. The dead are grey.
 */
@Composable
fun Portrait(
    baseUrl: String,
    path: String?,
    page: CampaignPage,
    size: Dp,
    icon: String = "",
    ring: Boolean = false,
    shape: Shape = CircleShape,
    marks: PortraitMarks = PortraitMarks(),
) {
    val colors = MaterialTheme.colorScheme
    var modifier = Modifier.size(size)
    val line = size / 48 + LocalSpacing.current.xxs
    val attitudes = marks.attitudes.mapNotNull(Choice::color)
    attitudes.forEach { modifier = modifier.border(BorderStroke(line, Color(it)), shape).padding(line) }
    if (ring && attitudes.isEmpty()) modifier = modifier.border(BorderStroke(line, colors.primary), shape)
    modifier = modifier.clip(shape).background(colors.surfaceContainerHighest)
    if (path == null) {
        val customIcon = icon.takeUnless {
            (page == CampaignPage.CHARACTERS && it == DEFAULT_PARTY_BADGE) ||
                (page == CampaignPage.COMPANIONS && it == "🐾")
        }.orEmpty()
        Box(modifier, contentAlignment = Alignment.Center) {
            when {
                customIcon.isNotEmpty() -> StoredIcon(
                    value = customIcon,
                    tint = colors.primary,
                    size = size * 0.48f,
                    textStyle = MaterialTheme.typography.labelLarge.copy(fontSize = with(LocalDensity.current) { (size * 0.5f).toSp() }),
                )
                page == CampaignPage.CHARACTERS -> UiArt(UiArtSlot.FALLBACK_CHARACTER, modifier = Modifier.size(size * 0.72f))
                page == CampaignPage.COMPANIONS -> UiArt(UiArtSlot.FALLBACK_COMPANION, modifier = Modifier.size(size * 0.72f))
                else -> UiIcon(pageIconName(page), contentDescription = null, tint = colors.primary, modifier = Modifier.size(size * 0.45f))
            }
        }
    } else {
        AsyncImage(
            model = baseUrl + path,
            // Decorative: every portrait sits beside the record's name, which TalkBack reads instead.
            contentDescription = null,
            contentScale = ContentScale.Crop,
            colorFilter = if (marks.dead) grey else null,
            modifier = modifier,
        )
    }
}

private val grey = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/**
 * A [Portrait] with small emblems in its corner: the party, and any status but
 * the ordinary one. TalkBack reads them and the attitudes the border shows.
 */
@Composable
fun MarkedPortrait(baseUrl: String, path: String?, page: CampaignPage, size: Dp, icon: String, marks: PortraitMarks, ring: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val spacing = LocalSpacing.current
    val party = marks.party
    val status = marks.status
    val description = (marks.attitudes.filter { it.color != null }.map { it.label } + listOfNotNull(party?.let { partyName(it.name) }, status?.label))
        .distinct().joinToString()
    Box(if (description.isEmpty()) Modifier else Modifier.clearAndSetSemantics { contentDescription = description }) {
        Portrait(baseUrl, path, page, size, icon, ring = ring, marks = marks)
        if (party != null || status != null) {
            // The corner sticks out a little, so the emblems leave the face free.
            Row(Modifier.align(Alignment.BottomEnd).offset(x = spacing.xs, y = spacing.xs)) {
                party?.let { CornerMark(it.badge.ifEmpty { DEFAULT_PARTY_BADGE }, optionColor(it.color, colors.primary)) }
                status?.let { CornerMark(marks.statusSymbol, optionColor(it.color, colors.onSurfaceVariant)) }
            }
        }
    }
}

@Composable
private fun CornerMark(symbol: String, color: Color) {
    val spacing = LocalSpacing.current
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.size(spacing.iconMedium).background(colors.surfaceContainerLowest, CircleShape).border(spacing.hairline, color, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        StoredIcon(symbol, tint = color, size = spacing.iconMedium * 0.65f, textStyle = MaterialTheme.typography.labelSmall)
    }
}

/** A character's title, above the name. */
@Composable
private fun TitleLine(title: String) =
    Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)

/** A record's name on one line, marked when players cannot see the record. */
@Composable
fun RecordName(name: String, dmOnly: Boolean, modifier: Modifier = Modifier, style: TextStyle = LocalTextStyle.current) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(LocalSpacing.current.xs), verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        if (dmOnly) HiddenMark()
    }
}

/** Marks what only the DM sees. */
@Composable
fun HiddenMark(modifier: Modifier = Modifier) = UiIcon(
    "dm",
    contentDescription = stringResource(R.string.event_dm_only),
    modifier = modifier.size(LocalSpacing.current.iconSmall),
    tint = MaterialTheme.colorScheme.tertiary,
)

/** A list row for a record: portrait, name and a short description. */
@Composable
fun RecordRow(
    baseUrl: String,
    summary: RecordSummary,
    supporting: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val secondLine = supporting ?: summary.detailLine
    ListItem(
        overlineContent = summary.title.takeIf(String::isNotEmpty)?.let { { TitleLine(it) } },
        headlineContent = { RecordName(summary.name, summary.dmOnly) },
        supportingContent = secondLine.takeIf(String::isNotEmpty)?.let { { Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis) } },
        leadingContent = { MarkedPortrait(baseUrl, summary.portrait, summary.page, spacing.portrait, summary.icon, summary.marks) },
        trailingContent = trailing,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

/** A compact row for a linked record inside a card. */
@Composable
fun RefRow(baseUrl: String, ref: RecordRef, supporting: String? = null, onClick: () -> Unit) {
    ListItem(
        overlineContent = ref.title.takeIf(String::isNotEmpty)?.let { { TitleLine(it) } },
        headlineContent = { RecordName(ref.name, ref.dmOnly) },
        supportingContent = supporting?.takeIf(String::isNotEmpty)?.let { { Text(it, maxLines = 3, overflow = TextOverflow.Ellipsis) } },
        leadingContent = { MarkedPortrait(baseUrl, ref.portrait, ref.page, LocalSpacing.current.portraitSmall, ref.icon, ref.marks) },
        trailingContent = { UiIcon("chevron-right", contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

/** A portrait with the name under it, for the party strip, whose heading already says they are the party. */
@Composable
fun PortraitTile(baseUrl: String, ref: RecordRef, onClick: () -> Unit) {
    val spacing = LocalSpacing.current
    Column(
        Modifier.width(spacing.tileWidth).clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).padding(vertical = spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        MarkedPortrait(baseUrl, ref.portrait, ref.page, spacing.portraitMedium, ref.icon, ref.marks.copy(party = null), ring = true)
        Text(
            ref.name,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * A section title in the accent colour with a fine rule, as the website heads
 * its panels; [trailing] text and [extra] content (such as slot pips) sit at its end.
 */
@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, trailing: String? = null, extra: @Composable RowScope.() -> Unit = {}) {
    val spacing = LocalSpacing.current
    Column(modifier.fillMaxWidth().padding(top = spacing.md, bottom = spacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                // A heading for TalkBack, read as written rather than in capitals.
                modifier = Modifier.weight(1f).clearAndSetSemantics {
                    heading()
                    contentDescription = title
                },
            )
            if (trailing != null) {
                Text(trailing, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            extra()
        }
        Spacer(Modifier.height(spacing.xs))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** A tonal card that groups related rows. */
@Composable
fun SectionCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = LocalSpacing.current.xs), content = content)
    }
}

/** A small filled circle in a status or option colour. */
@Composable
fun StatusDot(color: Color, size: Dp = LocalSpacing.current.sm + LocalSpacing.current.xxs) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

/** A notice above a screen's content, such as an offline or signed-out state. */
@Composable
fun Notice(text: String, action: (@Composable () -> Unit)? = null) {
    val spacing = LocalSpacing.current
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.md, vertical = spacing.sm),
    ) {
        Column(Modifier.padding(horizontal = spacing.md, vertical = spacing.sm), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            Text(text, style = MaterialTheme.typography.bodyMedium)
            action?.invoke()
        }
    }
}

/** Caps content at [ReadableWidth], centred, so articles and lists do not stretch across a wide screen. */
fun Modifier.readableWidth(): Modifier =
    fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = ReadableWidth).fillMaxWidth()

/** A tappable card on the page background, as list entries such as sessions, events and sites show. */
@Composable
fun TappableCard(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
        content = content,
    )
}

/**
 * A screen's main action as an extended floating button. Material's own
 * clears the semantics of its text, so the button carries the [label] itself
 * for TalkBack.
 */
@Composable
fun ActionButton(label: String, icon: String, onClick: () -> Unit) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        icon = { UiIcon(icon, contentDescription = null) },
        text = { Text(label) },
        modifier = Modifier.semantics { contentDescription = label },
    )
}

/** A centred message for empty or loading screens, with an optional [title], [art] and [action] such as "Try again". */
@Composable
fun CenteredMessage(
    text: String?,
    loading: Boolean = false,
    title: String? = null,
    art: UiArtSlot? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val spacing = LocalSpacing.current
    Column(
        Modifier.fillMaxSize().padding(spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.md, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (loading) {
            UiArt(UiArtSlot.LOADING_SEAL, modifier = Modifier.size(spacing.heroSymbol))
            CircularProgressIndicator()
        } else if (art != null) {
            UiArt(art, modifier = Modifier.size(spacing.heroSymbol))
        }
        if (title != null) {
            Text(title, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        }
        if (text != null) {
            Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        action?.invoke()
    }
}
