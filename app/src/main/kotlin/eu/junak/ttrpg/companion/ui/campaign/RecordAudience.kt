package eu.junak.ttrpg.companion.ui.campaign

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.junak.ttrpg.companion.R
import eu.junak.ttrpg.companion.core.model.AudienceChange
import eu.junak.ttrpg.companion.core.model.CampaignPage
import eu.junak.ttrpg.companion.core.network.campaign.AudienceWriter
import eu.junak.ttrpg.companion.core.network.campaign.WriteResult
import eu.junak.ttrpg.companion.core.network.site.SiteStore
import eu.junak.ttrpg.companion.navigation.SITE_ID_ARGUMENT
import eu.junak.ttrpg.companion.ui.icons.UiIcon
import eu.junak.ttrpg.companion.ui.sessions.SaveProblem
import eu.junak.ttrpg.companion.ui.sessions.saveProblemText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Reveals or hides the record on screen. */
@HiltViewModel
class RecordAudienceViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val sites: SiteStore,
    private val writer: AudienceWriter,
) : ViewModel() {
    private val siteId: String = checkNotNull(savedStateHandle[SITE_ID_ARGUMENT])
    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()
    private val _problem = MutableStateFlow<WriteResult?>(null)
    val problem: StateFlow<WriteResult?> = _problem.asStateFlow()

    fun set(page: CampaignPage, key: String, hidden: Boolean) {
        val site = sites.site(siteId) ?: return
        if (_saving.value) return
        _saving.value = true
        viewModelScope.launch {
            _problem.value = writer.set(site, page, key, hidden).takeIf { it != WriteResult.Saved }
            _saving.value = false
        }
    }

    fun dismissProblem() {
        _problem.value = null
    }
}

/** The DM's button showing who sees the record; it asks before revealing or hiding it. */
@Composable
internal fun AudienceButton(page: CampaignPage, key: String, change: AudienceChange, viewModel: RecordAudienceViewModel = hiltViewModel()) {
    val saving by viewModel.saving.collectAsStateWithLifecycle()
    val problem by viewModel.problem.collectAsStateWithLifecycle()
    var asking by rememberSaveable { mutableStateOf(false) }
    val hidden = change == AudienceChange.REVEAL
    IconButton(onClick = { asking = true }, enabled = !saving) {
        UiIcon(
            if (hidden) "eye-off" else "eye",
            contentDescription = stringResource(if (hidden) R.string.audience_hidden else R.string.audience_visible),
            tint = if (hidden) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = {
                Text(
                    stringResource(
                        when (change) {
                            AudienceChange.REVEAL -> R.string.audience_reveal_title
                            AudienceChange.HIDE -> R.string.audience_hide_title
                            AudienceChange.PARTY_STAYS_VISIBLE -> R.string.audience_visible
                        },
                    ),
                )
            },
            text = {
                Text(
                    stringResource(
                        when (change) {
                            AudienceChange.REVEAL -> R.string.audience_reveal_text
                            AudienceChange.HIDE -> R.string.audience_hide_text
                            AudienceChange.PARTY_STAYS_VISIBLE -> R.string.audience_party
                        },
                    ),
                )
            },
            confirmButton = {
                if (change != AudienceChange.PARTY_STAYS_VISIBLE) {
                    TextButton(
                        onClick = {
                            asking = false
                            viewModel.set(page, key, hidden = change == AudienceChange.HIDE)
                        },
                    ) { Text(stringResource(if (hidden) R.string.audience_reveal else R.string.audience_hide)) }
                }
            },
            dismissButton = {
                TextButton(onClick = { asking = false }) {
                    Text(stringResource(if (change == AudienceChange.PARTY_STAYS_VISIBLE) R.string.action_close else R.string.action_cancel))
                }
            },
        )
    }
    problem?.let {
        AlertDialog(
            onDismissRequest = viewModel::dismissProblem,
            text = { Text(saveProblemText(SaveProblem.NotSaved(it))) },
            confirmButton = { TextButton(onClick = viewModel::dismissProblem) { Text(stringResource(R.string.action_close)) } },
        )
    }
}
