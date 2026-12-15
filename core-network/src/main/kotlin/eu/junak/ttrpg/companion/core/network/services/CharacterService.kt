package eu.junak.ttrpg.companion.core.network.services

import eu.junak.ttrpg.companion.core.network.site.Site
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The character sheet module uses `dnd5e.character` from whichever add-on
 * provides it on a site. [CONTRACT] sets the minimum compatible version.
 */
@Singleton
class CharacterService @Inject constructor(private val services: AddonServices) {

    /** Whether [site] offers character sheets, asking the host each time. */
    suspend fun availability(site: Site): ServiceAvailability = services.availability(site, CONTRACT)

    companion object {
        val CONTRACT = ServiceContract("dnd5e.character", "^4.2.0")
    }
}
