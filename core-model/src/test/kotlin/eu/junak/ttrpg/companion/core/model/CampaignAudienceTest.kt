package eu.junak.ttrpg.companion.core.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CampaignAudienceTest {

    private fun dataset(preparation: String = "") = CampaignDataset.parse(
        Json.parseToJsonElement(
            """
            {"contractVersion": "campaign-data.v1", "collections": [
              {"name": "settings", "materialized": true, "revision": 1, "records": [$preparation]},
              {"name": "characters", "materialized": true, "revision": 1, "records": [
                {"key": "spy", "revision": 4, "value": {"name": "Spy", "visibility": "dm", "addon:x": 1}},
                {"key": "mayor", "revision": 1, "value": {"name": "Mayor", "location": "lair"}},
                {"key": "ryn", "revision": 1, "value": {"name": "Ryn", "faction": "party"}}
              ]},
              {"name": "locations", "materialized": true, "revision": 1, "records": [
                {"key": "lair", "revision": 1, "value": {"name": "Lair", "visibility": "dm"}}
              ]},
              {"name": "companions", "materialized": true, "revision": 1, "records": [
                {"key": "owl", "revision": 1, "value": {"name": "Owl"}}
              ]}
            ]}
            """.trimIndent(),
        ),
    )

    @Test
    fun offersOneChangeToWhoSeesARecord() {
        val campaign = dataset()
        assertEquals(AudienceChange.REVEAL, campaign.audienceChange(CampaignPage.CHARACTERS, "spy"))
        assertEquals(AudienceChange.HIDE, campaign.audienceChange(CampaignPage.CHARACTERS, "mayor"))
        assertEquals(AudienceChange.PARTY_STAYS_VISIBLE, campaign.audienceChange(CampaignPage.CHARACTERS, "ryn"))
        assertNull("a companion follows its owner", campaign.audienceChange(CampaignPage.COMPANIONS, "owl"))
        assertNull(campaign.audienceChange(CampaignPage.CHARACTERS, "gone"))
    }

    @Test
    fun revealingChangesOnlyTheVisibility() {
        val put = dataset().prepareVisibility(CampaignPage.CHARACTERS, "spy", hidden = false)!!
        assertEquals(4L, put.expectedRevision)
        assertEquals("public", put.value["visibility"]?.jsonPrimitive?.content)
        assertEquals("1", put.value["addon:x"]?.jsonPrimitive?.content)
        assertNull("already hidden", dataset().prepareVisibility(CampaignPage.CHARACTERS, "spy", hidden = true))
        assertNull("already gone", dataset().prepareVisibility(CampaignPage.CHARACTERS, "gone", hidden = true))
    }

    @Test
    fun rowsAndLinksSayWhichRecordsPlayersCannotSee() {
        val campaign = dataset()
        assertEquals(listOf("spy"), campaign.records("characters").map { it.summary(CampaignPage.CHARACTERS) }.filter { it.dmOnly }.map { it.key })
        assertTrue(campaign.recordRef(CampaignPage.LOCATIONS, "lair")!!.dmOnly)
        assertFalse(campaign.recordRef(CampaignPage.CHARACTERS, "mayor")!!.dmOnly)
    }

    @Test
    fun newEntriesStartHiddenUnlessTheCampaignSaysOtherwise() {
        assertTrue(dataset().newEntriesHidden)
        assertTrue(dataset("""{"key": "preparation", "revision": 1, "value": {"vault": "Notes"}}""").newEntriesHidden)
        assertFalse(dataset("""{"key": "preparation", "revision": 1, "value": {"newEntries": "public"}}""").newEntriesHidden)
    }
}
