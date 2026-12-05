package eu.junak.ttrpg.companion

import kotlinx.coroutines.flow.Flow

/**
 * How this build gets new versions. Each distribution flavour binds its own:
 * GitHub builds check the repository's releases, Play builds leave updates
 * to Google Play. Settings shows the flavour's `UpdatesSection`.
 */
interface AppUpdates {
    /** A newer build waits for the user; shown as a dot on the ways into Settings. */
    val pending: Flow<Boolean>

    /** Looks for a newer build once per process, silently. */
    fun checkOnLaunch()
}
