package eu.junak.ttrpg.companion.ui.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import eu.junak.ttrpg.companion.R

/** The Updates part of Settings below the installed version: Google Play keeps the app current. */
@Composable
fun UpdatesSection() {
    Text(stringResource(R.string.update_from_play), color = MaterialTheme.colorScheme.onSurfaceVariant)
}
