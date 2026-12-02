package eu.junak.ttrpg.companion.ui.sheet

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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import com.mikepenz.markdown.m3.Markdown
import eu.junak.ttrpg.companion.R
import eu.junak.ttrpg.companion.core.model.character.CharacterInputs
import eu.junak.ttrpg.companion.core.model.character.PlayChange
import eu.junak.ttrpg.companion.ui.components.Tag
import eu.junak.ttrpg.companion.ui.theme.ArticleTheme
import eu.junak.ttrpg.companion.ui.theme.LocalSpacing

/** Opens the detail of a row; the sheet screen provides it. */
val LocalSheetDetails = staticCompositionLocalOf<(DetailTarget) -> Unit> { {} }

/** [word] in the reader's language. */
@Composable
internal fun wordText(word: Word): String = when (word) {
    is Word.Plain -> word.text
    is Word.Named -> stringResource(word.id, *word.values.toTypedArray())
}

@Composable
private fun wordsText(words: List<Word>): String = words.map { wordText(it) }.joinToString(" · ")

/**
 * A row's detail: its name, what and where it is, its values, the player's
 * notes, what it can do now, then the rules text, which can be long.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DetailSheet(detail: Detail, actions: SheetActions, onDismiss: () -> Unit) {
    val spacing = LocalSpacing.current
    val colors = MaterialTheme.colorScheme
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
            detail.notes?.let { notes ->
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Text(stringResource(R.string.detail_notes), style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
                    Text(notes, style = MaterialTheme.typography.bodyMedium)
                }
            }
            detail.action?.let { DetailActionKey(it, actions, onDismiss) }
            detail.text?.let { text -> ArticleTheme { Markdown(content = text) } }
            if (detail.cut) RulesTextCut()
        }
    }
}

/** Says that the answer holds only the start of a long rules text. */
@Composable
internal fun RulesTextCut() = Text(
    stringResource(R.string.detail_text_cut),
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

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

/** What the detail can do, as one wide key; every change follows [SheetActions.canWrite]. */
@Composable
private fun DetailActionKey(action: DetailAction, actions: SheetActions, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val (label, enabled, run) = when (action) {
        is DetailAction.UseItem -> Triple(R.string.sheet_use, action.usable) { actions.play(PlayChange.ConsumeItem(action.itemId)) }
        is DetailAction.EndCondition -> Triple(R.string.detail_end_condition, true) { actions.edit { CharacterInputs.removeCondition(it, action.id) } }
        DetailAction.EndConcentration -> Triple(R.string.detail_end_concentration, true) { actions.play(PlayChange.EndConcentration) }
    }
    ActionKey(label, colors.primaryContainer, colors.onPrimaryContainer, colors.primary, actions.canWrite && enabled, Modifier.fillMaxWidth()) {
        run()
        onDismiss()
    }
}
