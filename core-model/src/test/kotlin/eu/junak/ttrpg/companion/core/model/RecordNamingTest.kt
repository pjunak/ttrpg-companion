package eu.junak.ttrpg.companion.core.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Titles beside names and the marks on portraits, as `record-name.ts` and `character-marks.ts` in the host have them. */
class RecordNamingTest {

    private fun record(key: String, value: String) = """{"key": "$key", "revision": 1, "value": $value}"""

    private fun collection(name: String, vararg records: String) =
        """{"name": "$name", "materialized": true, "revision": 1, "records": [${records.joinToString(",")}]}"""

    private fun dataset(vararg collections: String) = CampaignDataset.parse(
        Json.parseToJsonElement("""{"contractVersion": "campaign-data.v1", "collections": [${collections.joinToString(",")}]}"""),
    )

    private val campaign = dataset(
        collection(
            "characters",
            record("tom", """{"name": "Tom", "title": "Reeve", "species": "Human", "faction": "guard", "status": "alive"}"""),
            record("monk", """{"title": "The Monk", "species": "Elf", "status": "dead", "attitudes": [{"id": "ally"}]}"""),
            record("mira", """{"name": "Mira", "title": "Ranger", "faction": "party", "status": "missing"}"""),
            record("nobody", """{"faction": "crowd"}"""),
        ),
        collection("locations", record("reeve", """{"name": "The Monk"}""")),
        collection(
            "factions",
            record("guard", """{"name": "Guard", "attitudes": [{"id": "enemy"}]}"""),
            record("crowd", """{"name": "Crowd", "attitudes": [{"id": "neutral"}]}"""),
        ),
        collection(
            "settings",
            record(
                "attitudes",
                """[{"id": "ally", "label": "Ally", "bg": "#00ff00"}, {"id": "enemy", "label": "Enemy", "bg": "#ff0000"},
                    {"id": "neutral", "label": "Neutral", "bg": "#888888", "strength": 0}]""",
            ),
            record("characterStatuses", """[{"id": "dead", "label": "Fallen", "icon": "✝", "color": "#990000"}, {"id": "missing", "label": "Missing", "icon": "?"}]"""),
            record("playerParty", """{"name": "Heroes", "color": "#0000ff"}"""),
        ),
    )
    private val summaries = campaign.summaries(CampaignPage.CHARACTERS).associateBy { it.key }

    private fun summary(key: String) = summaries.getValue(key)

    @Test
    fun aTitleStandsAboveTheNameOrInItsPlace() {
        assertEquals(Triple("Tom", "Reeve", ""), summary("tom").let { Triple(it.name, it.title, it.subtitle) })
        assertEquals(Triple("The Monk", "", "Elf"), summary("monk").let { Triple(it.name, it.title, it.subtitle) })
        assertEquals("a party member's class stays below", Triple("Mira", "", "Ranger"), summary("mira").let { Triple(it.name, it.title, it.subtitle) })
        assertEquals("nobody", summary("nobody").name)
    }

    @Test
    fun linksFindACharacterByTitleButNamesWin() {
        assertEquals(CampaignPage.CHARACTERS to "tom", CampaignMarkdown.resolve("reeve", "", campaign))
        assertEquals("a place of that name comes first", CampaignPage.LOCATIONS to "reeve", CampaignMarkdown.resolve("The Monk", "", campaign))
        assertEquals(CampaignPage.CHARACTERS to "monk", CampaignMarkdown.resolve("The Monk", "characters", campaign))
        assertNull("a class names nobody", CampaignMarkdown.resolve("Ranger", "", campaign))
    }

    @Test
    fun theListFilterFindsTitles() {
        assertEquals(listOf("tom"), campaign.collectionView(CampaignPage.CHARACTERS, "reeve", null).shown.map { it.key })
        assertEquals(listOf("monk"), campaign.collectionView(CampaignPage.CHARACTERS, "monk", null).shown.map { it.key })
    }

    @Test
    fun onlyThePartyAndUnusualStatusesAreMarked() {
        assertEquals(PortraitMarks(attitudes = listOf(Choice("enemy", "Enemy", 0xFFFF0000, ""))), summary("tom").marks)
        assertEquals("Fallen", summary("monk").marks.status?.label)
        assertEquals("icon:skull", summary("monk").marks.statusSymbol)
        assertEquals("Heroes", summary("mira").marks.party?.name)
        assertEquals("?", summary("mira").marks.statusSymbol)
    }

    @Test
    fun theBorderFollowsTheCharacterThenItsGroup() {
        assertEquals(listOf("ally"), summary("monk").marks.attitudes.map { it.id })
        assertEquals("the party's own colour", listOf(0xFF0000FF), summary("mira").marks.attitudes.map { it.color })
        assertEquals("an attitude without strength draws none", emptyList<Choice>(), summary("nobody").marks.attitudes)
    }

    @Test
    fun aCharactersPageDoesNotRepeatItsTitle() {
        val kinds = campaign.details(CampaignPage.CHARACTERS, "tom")!!.listedFacts.map { it.kind }
        assertEquals(listOf(FactKind.SPECIES, FactKind.FACTION), kinds)
    }
}
