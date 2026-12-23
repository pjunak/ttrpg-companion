package eu.junak.ttrpg.companion.core.model

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** A record hidden from players as a whole; only a DM's campaign holds any. */
val CampaignRecord.dmOnly: Boolean get() = value.text("visibility") == "dm"

/**
 * Whether the DM's new entries start hidden (`campaign-preparation.ts` in the
 * host): they do unless the campaign's settings say otherwise.
 */
val CampaignDataset.newEntriesHidden: Boolean
    get() = record("settings", "preparation")?.value?.text("newEntries") != "public"

/** What the DM can do about who sees a record. */
enum class AudienceChange { REVEAL, HIDE, PARTY_STAYS_VISIBLE }

/** The change offered for the record [key], as the website's `audienceMenuItem`; null where records are never hidden. */
fun CampaignDataset.audienceChange(page: CampaignPage, key: String): AudienceChange? {
    if (page == CampaignPage.COMPANIONS) return null
    val record = record(page.collection, key) ?: return null
    return when {
        record.dmOnly -> AudienceChange.REVEAL
        page == CampaignPage.CHARACTERS && record.value.text("faction") == "party" -> AudienceChange.PARTY_STAYS_VISIBLE
        else -> AudienceChange.HIDE
    }
}

/** Hides or reveals the latest stored record, leaving everything else in it; null when there is nothing to change. */
fun CampaignDataset.prepareVisibility(page: CampaignPage, key: String, hidden: Boolean): CampaignMutation.Put? {
    val record = record(page.collection, key)?.takeIf { it.dmOnly != hidden } ?: return null
    val value = JsonObject(record.value + ("visibility" to JsonPrimitive(if (hidden) "dm" else "public")))
    return CampaignMutation.Put(page.collection, key, record.revision, value)
}
