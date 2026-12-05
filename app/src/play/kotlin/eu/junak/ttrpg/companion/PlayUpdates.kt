package eu.junak.ttrpg.companion

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

/** Google Play updates the app itself; Play's policy forbids it to update itself. */
class PlayUpdates @Inject constructor() : AppUpdates {
    override val pending: Flow<Boolean> = flowOf(false)

    override fun checkOnLaunch() = Unit
}

@Module
@InstallIn(SingletonComponent::class)
interface UpdatesModule {
    @Binds
    fun appUpdates(updates: PlayUpdates): AppUpdates
}
