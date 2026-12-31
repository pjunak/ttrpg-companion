package eu.junak.ttrpg.companion.core.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Record facts as the website's record page shows them: `factDefinitions`,
 * `articleFacts` in the host's `codex-record-page.ts`,
 * `investigationStatus` in `campaign-investigation.ts`, `articleOwner` in
 * `article-context.ts` and `#rankLabel` in `codex-character-profile.ts`.
 */
class RecordFactsTest {

    private val campaign = CampaignDataset.parse(
        Json.parseToJsonElement(
            """
            {"contractVersion": "campaign-data.v1", "collections": [
              {"name": "characters", "materialized": true, "revision": 1, "records": [
                {"key": "mira", "revision": 1, "value": {"name": "Mira", "faction": "guard", "rankChain": "officers", "rank": "Captain"}},
                {"key": "tom", "revision": 1, "value": {"name": "Tom", "faction": "guard", "rank": "Recruit"}},
                {"key": "ada", "revision": 1, "value": {"name": "Ada", "faction": "guard", "rankChain": "gone", "rank": "Scout"}}
              ]},
              {"name": "factions", "materialized": true, "revision": 1, "records": [
                {"key": "guard", "revision": 1, "value": {"name": "City guard", "rankChains": [{"id": "officers", "name": "Officers", "ranks": ["Captain"]}]}}
              ]},
              {"name": "locations", "materialized": true, "revision": 1, "records": [
                {"key": "fort", "revision": 1, "value": {"name": "Fort"}}
              ]},
              {"name": "mysteries", "materialized": true, "revision": 1, "records": [
                {"key": "bell", "revision": 1, "value": {"name": "Bell",
                  "theories": [{"id": "b", "text": "The wind", "state": "ruledOut"}, {"id": "a", "text": "The monk", "state": ""}],
                  "clues": [{"id": "1", "text": "Had the key", "theory": "a", "collection": "characters", "key": "mira"},
                    {"id": "2", "text": "Was away", "theory": "a", "against": true}, {"id": "3", "text": "A torn rope", "theory": "gone"},
                    {"id": "4", "text": "", "collection": "locations", "key": "fort"}]}},
                {"key": "map", "revision": 1, "value": {"name": "Map", "related": ["bell"], "questions": [{"text": "Where?", "answer": "North"}]}},
                {"key": "duke", "revision": 1, "value": {"name": "Duke", "theories": [{"id": "a", "text": "Poison", "state": "accepted"}]}}
              ]},
              {"name": "artifacts", "materialized": true, "revision": 1, "records": [
                {"key": "ring", "revision": 1, "value": {"name": "Ring", "ownerCharacterId": "mira", "locationId": "fort"}}
              ]},
              {"name": "creatures", "materialized": true, "revision": 1, "records": [
                {"key": "marsh-folk", "revision": 1, "value": {"name": "Marsh folk", "kind": "Fey", "locations": ["fort"]}}
              ]},
              {"name": "historicalEvents", "materialized": true, "revision": 1, "records": [
                {"key": "siege", "revision": 1, "value": {"name": "Siege", "characters": ["tom"], "locations": ["fort"]}}
              ]},
              {"name": "companions", "materialized": true, "revision": 1, "records": [
                {"key": "hound", "revision": 1, "value": {"name": "Hound", "ownerType": "faction", "ownerId": "guard"}}
              ]}
            ]}
            """,
        ),
    )

    private fun facts(page: CampaignPage, key: String) = campaign.details(page, key)!!.facts

    private fun related(page: CampaignPage, key: String) =
        campaign.details(page, key)!!.related.associate { group -> group.kind to group.records.map { it.key } }

    @Test
    fun aMysteryIsSolvedByAnAcceptedTheory() {
        assertEquals(listOf(Fact(FactKind.SOLVED, "", flag = false)), facts(CampaignPage.MYSTERIES, "bell"))
        assertEquals("answers do not solve it", false, facts(CampaignPage.MYSTERIES, "map").single().flag)
        assertEquals(true, facts(CampaignPage.MYSTERIES, "duke").single().flag)
    }

    @Test
    fun aMysteryListsItsTheoriesAndClues() {
        val details = campaign.details(CampaignPage.MYSTERIES, "bell")!!
        assertEquals(listOf("The monk" to TheoryState.OPEN, "The wind" to TheoryState.RULED_OUT), details.theories.map { it.text to it.state })
        assertEquals(
            listOf(Triple("Had the key", "mira", false), Triple("Was away", null, true)),
            details.theories.first().clues.map { Triple(it.text, it.record?.key, it.against) },
        )
        assertEquals(
            "a clue whose theory is gone stays readable",
            listOf("A torn rope" to null, "" to "fort"),
            details.clues.map { it.text to it.record?.key },
        )
    }

    @Test
    fun mysteriesAreLinkedFromBothSides() {
        assertEquals(listOf("map"), related(CampaignPage.MYSTERIES, "bell")[RelatedKind.RELATED_MYSTERIES])
        assertEquals(listOf("bell"), related(CampaignPage.MYSTERIES, "map")[RelatedKind.RELATED_MYSTERIES])
        assertEquals(listOf("bell"), related(CampaignPage.CHARACTERS, "mira")[RelatedKind.CLUE_IN])
        assertEquals(listOf("bell"), related(CampaignPage.LOCATIONS, "fort")[RelatedKind.CLUE_IN])
    }

    @Test
    fun anArtifactShowsItsHolderAndLocation() {
        assertEquals(
            listOf(FactKind.HOLDER to "mira", FactKind.LOCATION to "fort"),
            facts(CampaignPage.ARTIFACTS, "ring").map { it.kind to it.link?.key },
        )
    }

    @Test
    fun aCreatureShowsItsKindAndWhereItIsFound() {
        assertEquals(listOf(FactKind.TYPE to "Fey"), facts(CampaignPage.CREATURES, "marsh-folk").map { it.kind to it.text })
        assertEquals(mapOf(RelatedKind.LOCATIONS to listOf("fort")), related(CampaignPage.CREATURES, "marsh-folk"))
    }

    @Test
    fun historyNamesItsCharactersAndLocations() {
        assertEquals(
            mapOf(RelatedKind.CHARACTERS to listOf("tom"), RelatedKind.LOCATIONS to listOf("fort")),
            related(CampaignPage.HISTORY, "siege"),
        )
    }

    @Test
    fun aCompanionCanBelongToAFaction() {
        assertEquals("guard", facts(CampaignPage.COMPANIONS, "hound").single { it.kind == FactKind.OWNER }.link?.key)
    }

    @Test
    fun aRankNamesItsChainWhenTheFactionHasIt() {
        fun rank(key: String) = facts(CampaignPage.CHARACTERS, key).singleOrNull { it.kind == FactKind.RANK }?.text
        assertEquals("Officers — Captain", rank("mira"))
        assertEquals("Recruit", rank("tom"))
        assertEquals("a chain the faction no longer has", "Scout", rank("ada"))
    }
}
