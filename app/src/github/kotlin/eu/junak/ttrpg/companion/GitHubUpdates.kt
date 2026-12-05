package eu.junak.ttrpg.companion

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import eu.junak.ttrpg.companion.feature.update.Updater
import eu.junak.ttrpg.companion.feature.update.isPending
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** GitHub builds offer the repository's newer releases through [Updater]. */
class GitHubUpdates @Inject constructor(private val updater: Updater) : AppUpdates {
    override val pending: Flow<Boolean> = updater.state.map { it.isPending }.distinctUntilChanged()

    override fun checkOnLaunch() = updater.checkOnLaunch()
}

@Module
@InstallIn(SingletonComponent::class)
interface UpdatesModule {
    @Binds
    fun appUpdates(updates: GitHubUpdates): AppUpdates
}
