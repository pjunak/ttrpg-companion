package eu.junak.ttrpg.companion.core.model.character

import eu.junak.ttrpg.companion.core.model.HostFormatException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** `dnd5e.rules-engine` `get-record`, against the `rules-get-record-*` recordings (see the recordings' README). */
class RulesRecordTest {

    private val placeholder = "Placeholder: compendium text removed."

    private fun recording(name: String): JsonObject =
        Json.parseToJsonElement(checkNotNull(javaClass.getResource("/character/$name.json")).readText()).jsonObject

    private fun result(name: String) = recording(name).getValue("response").jsonObject.getValue("result")

    @Test
    fun theRequestIsTheOneRecorded() {
        assertEquals(recording("rules-get-record-item").getValue("params"), RulesRecord.request(RecordRef("gear", "rope", hash = "abc")))
        assertEquals(recording("rules-get-record-spell").getValue("params"), RulesRecord.request(RecordRef("spell", "fireball")))
    }

    @Test
    fun anItemsRecordHasItsTextWeightAndCost() {
        assertEquals(
            RulesRecord("gear", "rope", "Rope", text = placeholder, weight = "5 lb.", cost = "1 GP"),
            RulesRecord.parse(result("rules-get-record-item"), RecordRef("gear", "rope")),
        )
    }

    @Test
    fun aSpellsRecordHasItsText() {
        val fireball = RulesRecord.parse(result("rules-get-record-spell"), RecordRef("spell", "fireball"))
        assertEquals(RulesRecord("spell", "fireball", "Fireball", text = placeholder), fireball)
    }

    @Test
    fun anAnswerForAnotherRecordOrOfAnotherShapeIsRefused() {
        assertThrows(HostFormatException::class.java) { RulesRecord.parse(result("rules-get-record-item"), RecordRef("gear", "torch")) }
        assertThrows(HostFormatException::class.java) { RulesRecord.parse(result("rules-get-record-item"), RecordRef("weapon", "rope")) }
        assertThrows(HostFormatException::class.java) { RulesRecord.parse(Json.parseToJsonElement("""{"contractVersion":"rules-engine-record.v2"}"""), RecordRef("gear", "rope")) }
        assertThrows(HostFormatException::class.java) { RulesRecord.parse(Json.parseToJsonElement("[]"), RecordRef("gear", "rope")) }
    }

    @Test
    fun rulesDataOfAnotherShapeReadsAsAbsent() {
        val odd = Json.parseToJsonElement(
            """{"contractVersion":"rules-engine-record.v1","record":{"kind":"feature","id":"x","value":{"name":7,"description":["a"],"excerpt":"Short.","weight":" "}}}""",
        )
        assertEquals(RulesRecord("feature", "x", "x", excerpt = "Short."), RulesRecord.parse(odd, RecordRef("feature", "x")))
    }

    @Test
    fun aRecordSurvivesBeingKept() {
        val rope = RulesRecord("gear", "rope", "Rope", text = "Tie a knot.", excerpt = "A rope.", weight = "5 lb.", cost = "1 GP")
        assertEquals(rope, RulesRecord.decode(rope.encode()))
        val bare = RulesRecord("feat", "alert", "Alert")
        assertEquals(bare, RulesRecord.decode(bare.encode()))
        assertNull(RulesRecord.decode(bare.encode()).text)
        assertThrows(HostFormatException::class.java) { RulesRecord.decode("not json") }
        assertThrows(HostFormatException::class.java) { RulesRecord.decode("""{"name":"Alert"}""") }
    }
}
