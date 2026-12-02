package eu.junak.ttrpg.companion.core.network.services

import eu.junak.ttrpg.companion.core.model.HostFormatException
import eu.junak.ttrpg.companion.core.model.HostJson
import eu.junak.ttrpg.companion.core.model.character.RecordRef
import eu.junak.ttrpg.companion.core.model.character.RulesRecord
import eu.junak.ttrpg.companion.core.network.site.Site
import eu.junak.ttrpg.companion.core.network.site.SiteStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Whole rules records, which a character sheet names but does not carry:
 * fetched through `dnd5e.rules-engine` `get-record` from whichever add-on
 * provides it, and kept on the device by the content hash the sheet saw them
 * at. A record whose hash is unchanged is never fetched twice, so details
 * that were opened once also open without a connection.
 */
@Singleton
class RulesRecords @Inject constructor(private val services: AddonServices, private val store: SiteStore) {

    /** [ref]'s record: the device's copy when it is of the same content, else the site's; null when neither can be had. */
    suspend fun record(site: Site, ref: RecordRef): RulesRecord? = withContext(Dispatchers.IO) {
        kept(site, ref) ?: fetch(site, ref) ?: kept(site, ref.copy(hash = null))
    }

    /** The kept copy; one of another content than [ref] names is not it, and an unreadable one is none. */
    private fun kept(site: Site, ref: RecordRef): RulesRecord? {
        val body = store.readRule(site.id, ref.kind, ref.id) ?: return null
        return try {
            val copy = HostJson.parseToJsonElement(body) as? JsonObject ?: return null
            val hash = (copy["hash"] as? JsonPrimitive)?.contentOrNull
            if (ref.hash != null && hash != ref.hash) return null
            RulesRecord.decode((copy["record"] as? JsonPrimitive)?.contentOrNull ?: return null)
        } catch (error: IllegalArgumentException) {
            null
        } catch (error: HostFormatException) {
            null
        }
    }

    private suspend fun fetch(site: Site, ref: RecordRef): RulesRecord? {
        val result = services.call(site, CONTRACT, "get-record", RulesRecord.request(ref)) as? ServiceResult.Success ?: return null
        val record = try {
            RulesRecord.parse(result.value, ref)
        } catch (error: HostFormatException) {
            return null
        }
        try {
            val copy = buildJsonObject {
                ref.hash?.let { put("hash", JsonPrimitive(it)) }
                put("record", JsonPrimitive(record.encode()))
            }
            store.writeRule(site.id, ref.kind, ref.id, copy.toString())
        } catch (error: IOException) {
            // The record is shown now; it is only not kept for later.
        }
        return record
    }

    companion object {
        /** The rules engine contract the play view's hashes come from (Engine 6.6.0). */
        val CONTRACT = ServiceContract("dnd5e.rules-engine", "^6.1.0")
    }
}
