package eu.junak.ttrpg.companion.ui.sheet

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import com.mikepenz.markdown.m3.Markdown
import eu.junak.ttrpg.companion.R
import eu.junak.ttrpg.companion.core.model.character.CharacterSheet
import eu.junak.ttrpg.companion.core.model.character.PlayChange
import eu.junak.ttrpg.companion.core.model.character.RecordRef
import eu.junak.ttrpg.companion.core.model.character.RulesRecord
import eu.junak.ttrpg.companion.ui.components.CountStepper
import eu.junak.ttrpg.companion.ui.components.Tag
import eu.junak.ttrpg.companion.ui.theme.ArticleTheme
import eu.junak.ttrpg.companion.ui.theme.LocalSpacing

/** Opens the detail of a row; the sheet screen provides it. */
val LocalSheetDetails = staticCompositionLocalOf<(DetailTarget) -> Unit> { {} }

/**
 * Fetches a whole rules record by the reference a sheet row names; null when
 * it cannot be had. The sheet screen provides it.
 */
val LocalRulesRecords = staticCompositionLocalOf<suspend (RecordRef) -> RulesRecord?> { { null } }

/** How far the rules record of something shown has come. */
sealed interface RecordLoad {
    /** Nothing to fetch: the row names no record. */
    data object None : RecordLoad

    data object Loading : RecordLoad

    data class Loaded(override val record: RulesRecord) : RecordLoad

    /** The record could not be had: no connection and no copy on the device, or the site has none. */
    data object Unavailable : RecordLoad

    /** The record once it is here. */
    val record: RulesRecord? get() = null
}

/** The record [ref] names, fetched once per reference; a row keeps what it shows while it loads. */
@Composable
internal fun rulesRecord(ref: RecordRef?): RecordLoad {
    val fetch = LocalRulesRecords.current
    return produceState<RecordLoad>(if (ref == null) RecordLoad.None else RecordLoad.Loading, ref) {
        value = if (ref == null) RecordLoad.None else fetch(ref)?.let(RecordLoad::Loaded) ?: RecordLoad.Unavailable
    }.value
}

/** A line under a detail while its rules text loads, or when it could not be loaded. */
@Composable
internal fun RecordLoadNote(load: RecordLoad) {
    @StringRes val text = when (load) {
        RecordLoad.Loading -> R.string.detail_text_loading
        RecordLoad.Unavailable -> R.string.detail_text_unavailable
        RecordLoad.None, is RecordLoad.Loaded -> return
    }
    Text(stringResource(text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** [word] in the reader's language. */
@Composable
internal fun wordText(word: Word): String = when (word) {
    is Word.Plain -> word.text
    is Word.Named -> stringResource(word.id, *word.values.toTypedArray())
}

@Composable
private fun wordsText(words: List<Word>): String = words.map { wordText(it) }.joinToString(" · ")

/**
 * The detail of [target] on [sheet]: its name, what and where it is, its
 * values, the player's notes, what it can do now, then the rules text, which
 * can be long and arrives after the rest. The caller shows it only while the
 * sheet has the row.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DetailSheet(target: DetailTarget, sheet: CharacterSheet, actions: SheetActions, onDismiss: () -> Unit) {
    val spacing = LocalSpacing.current
    val colors = MaterialTheme.colorScheme
    val load = rulesRecord(detailRecord(target, sheet))
    val detail = detailOf(target, sheet, load.record) ?: return
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = spacing.md).padding(bottom = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md - spacing.xs),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm), itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(detail.title, style = MaterialTheme.typography.titleLarge, color = colors.primary)
                    detail.tags.forEach { Tag(wordText(it)) }
                }
                if (detail.line.isNotEmpty()) {
                    Text(wordsText(detail.line), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
            if (detail.facts.isNotEmpty()) DetailFacts(detail.facts)
            detail.count?.let { DetailQuantity(it, actions) }
            detail.notes?.let { notes ->
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Text(stringResource(R.string.detail_notes), style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
                    Text(notes, style = MaterialTheme.typography.bodyMedium)
                }
            }
            detail.action?.let { DetailActionKey(it, actions, onDismiss) }
            detail.text?.let { text -> ArticleTheme { Markdown(content = text) } }
            RecordLoadNote(load)
        }
    }
}

/** Labelled values over fine rules, the label in a column of its own so the values line up. */
@Composable
private fun DetailFacts(facts: List<DetailFact>) {
    val spacing = LocalSpacing.current
    val colors = MaterialTheme.colorScheme
    Column {
        facts.forEachIndexed { index, fact ->
            if (index > 0) HorizontalDivider(color = colors.outlineVariant)
            Row(
                Modifier.fillMaxWidth().heightIn(min = spacing.rowCompact).padding(vertical = spacing.xs).semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(spacing.md - spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(fact.label), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.width(spacing.glanceLabel))
                Text(wordsText(fact.value), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** An item's count with its stepper, under the same label column as the facts; each tap is one change. */
@Composable
private fun DetailQuantity(count: DetailCount, actions: SheetActions) {
    val spacing = LocalSpacing.current
    Row(horizontalArrangement = Arrangement.spacedBy(spacing.md - spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.detail_quantity),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(spacing.glanceLabel),
        )
        CountStepper(
            count.quantity,
            stringResource(R.string.detail_quantity_description, count.quantity),
            stringResource(R.string.detail_quantity_less),
            stringResource(R.string.detail_quantity_more),
            onStep = { actions.play(PlayChange.ChangeItemQuantity(count.itemId, it)) },
            enabled = actions.canWrite,
        )
    }
}

/** What the detail can do, as one wide key; every change follows [SheetActions.canWrite]. */
@Composable
private fun DetailActionKey(action: DetailAction, actions: SheetActions, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val (label, enabled, run) = when (action) {
        is DetailAction.UseItem -> Triple(R.string.sheet_use, action.usable) { actions.play(PlayChange.ConsumeItem(action.itemId)) }
        is DetailAction.EndCondition -> Triple(R.string.detail_end_condition, true) { actions.play(PlayChange.SetCondition(action.id, 0)) }
        DetailAction.EndConcentration -> Triple(R.string.detail_end_concentration, true) { actions.play(PlayChange.EndConcentration) }
    }
    ActionKey(label, colors.primaryContainer, colors.onPrimaryContainer, colors.primary, actions.canWrite && enabled, Modifier.fillMaxWidth()) {
        run()
        onDismiss()
    }
}
