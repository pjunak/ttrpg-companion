package eu.junak.ttrpg.companion.core.network.campaign

import eu.junak.ttrpg.companion.core.model.CampaignPage
import eu.junak.ttrpg.companion.core.model.prepareVisibility
import eu.junak.ttrpg.companion.core.network.di.ApplicationScope
import eu.junak.ttrpg.companion.core.network.site.Site
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reveals or hides whole records. A write that races with another change is
 * prepared again on the refreshed campaign, so the other change is kept.
 * Like [EventWriter], a write finishes even when its screen is left.
 */
@Singleton
class AudienceWriter @Inject constructor(
    private val campaigns: CampaignRepository,
    @param:ApplicationScope private val scope: CoroutineScope,
) {

    suspend fun set(site: Site, page: CampaignPage, key: String, hidden: Boolean): WriteResult =
        scope.async { setNow(site, page, key, hidden) }.await()

    private suspend fun setNow(site: Site, page: CampaignPage, key: String, hidden: Boolean): WriteResult {
        repeat(MAX_ATTEMPTS) {
            val state = campaigns.state(site).value
            val mutation = state.dataset?.prepareVisibility(page, key, hidden) ?: return WriteResult.Saved
            val result = campaigns.commit(site, listOf(mutation), state.role)
            if (result != WriteResult.Conflict) return result
        }
        return WriteResult.Conflict
    }

    private companion object {
        const val MAX_ATTEMPTS = 3
    }
}
