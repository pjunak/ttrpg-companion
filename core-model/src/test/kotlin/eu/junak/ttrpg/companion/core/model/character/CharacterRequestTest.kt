package eu.junak.ttrpg.companion.core.model.character

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CharacterRequestTest {

    private val fireball = PlayChange.CastSpell("wizard", "fireball", "slot-3")

    /** The change each recorded play save sent. */
    private val recordedChanges = mapOf(
        "save-play-rest-long" to PlayChange.Rest(RestLength.LONG),
        "save-play-damage" to PlayChange.Damage(9),
        "save-play-heal" to PlayChange.Heal(4),
        "save-play-set-temporary-hp" to PlayChange.SetTemporaryHp(5),
        "save-play-cast-spell" to PlayChange.CastSpell("wizard", "hold-person", "slot-2"),
        "save-play-end-concentration" to PlayChange.EndConcentration,
        "save-play-cast-ritual" to PlayChange.CastRitual("wizard", "identify"),
        "save-play-cast-fireball-1" to fireball,
        "save-play-cast-fireball-2" to fireball,
        "save-play-refused" to fireball,
        "save-play-rest-short" to PlayChange.Rest(RestLength.SHORT),
        "save-play-spend-hit-die" to PlayChange.SpendHitDie("hit-dice-d6", 4, "mira-roll-0001"),
        "save-play-consume-item" to PlayChange.ConsumeItem("potion"),
        "save-play-conflict" to PlayChange.Damage(1),
        "save-play-repeat-first" to PlayChange.Damage(2),
        "save-play-repeat-second" to PlayChange.Damage(2),
        "save-play-engine-disabled" to PlayChange.Damage(1),
        "save-play-rules-changed" to PlayChange.Damage(1),
        "save-play-missing-key" to PlayChange.Damage(1),
        "save-play-condition-add" to PlayChange.SetCondition("exhaustion", 1),
        "save-play-condition-raise" to PlayChange.SetCondition("exhaustion", 2),
        "save-play-condition-remove" to PlayChange.SetCondition("exhaustion", 0),
        "save-play-inspiration" to PlayChange.SetInspiration(true),
        "save-play-spend-use" to PlayChange.SpendResource("arcane-recovery", 1),
        "save-play-overspend-use" to PlayChange.SpendResource("arcane-recovery", 5),
        "save-play-give-back-slot" to PlayChange.SpendResource("slot-3", -1),
        "save-play-add-coins" to PlayChange.ChangeCoins("gp", 5),
        "save-play-overspend-coins" to PlayChange.ChangeCoins("pp", -1),
        "save-play-item-count" to PlayChange.ChangeItemQuantity("dagger", -1),
    )

    private val everyChange = recordedChanges.values.toSet() + listOf(
        PlayChange.CastGrantedSpell("species:elf:misty-step", "charge:species:elf:misty-step"),
        PlayChange.KeepConcentration,
        PlayChange.ToggleFeature("rage", true),
        PlayChange.SetInspiration(false),
    )

    @Test
    fun loadsMatchTheRecordings() {
        val loads = Recordings.calls().filter { it.method == "load" }
        assertTrue(loads.size >= 5)
        for (recording in loads) assertEquals(recording.name, CharacterRequest("load", recording.params), CharacterRequest.load(recording.key))
    }

    @Test
    fun playSavesMatchTheRecordings() {
        val plays = Recordings.calls().filter { it.operation == "play" }
        assertEquals(recordedChanges.keys, plays.map { it.name }.toSet())
        for (recording in plays) {
            val request = CharacterRequest.play(recording.key, recording.operationId, recordedChanges.getValue(recording.name), recording.expectedRevision)
            assertEquals(recording.name, CharacterRequest(recording.method, recording.params), request)
        }
        // Only the commands sent again name a revision: one made on an older sheet and a repeat.
        assertEquals(setOf("save-play-conflict", "save-play-repeat-second"), plays.filter { it.expectedRevision != null }.map { it.name }.toSet())
    }

    @Test
    fun featureTogglesAndGrantedCastsMatchTheirRecordings() {
        val on = Recordings.read("sheet-bren-save-toggle-on")
        val toggle = PlayChange.ToggleFeature("feature:oath-of-devotion-sacred-weapon:sacred-weapon", true)
        assertEquals(CharacterRequest(on.method, on.params), CharacterRequest.play(on.key, on.operationId, toggle))
        val cast = Recordings.read("sheet-bren-save-cast-granted")
        val granted = PlayChange.CastGrantedSpell("feature:paladin-faithful-steed:find-steed", "charge:feature:paladin-faithful-steed:find-steed")
        assertEquals(CharacterRequest(cast.method, cast.params), CharacterRequest.play(cast.key, cast.operationId, granted))
    }

    @Test
    fun everySaveIsAPlayCommand() {
        assertEquals(emptyList<String>(), Recordings.calls().filter { it.method == "save" && it.operation != "play" }.map { it.name })
    }

    @Test
    fun everyChangeHasTheShapeOfItsPlayCommand() {
        val variants = Recordings.schema().getValue("\$defs").jsonObject.getValue("PlayCommand").jsonObject.getValue("oneOf").jsonArray
            .map { it.jsonObject }
            .associateBy { it.getValue("properties").jsonObject.getValue("operation").jsonObject.getValue("const").jsonPrimitive.content }
        for (change in everyChange) {
            val sent = CharacterRequest.play("mira-quill", "mira-play-0001", change).params.getValue("change").jsonObject
            val variant = checkNotNull(variants[sent.getValue("operation").jsonPrimitive.content]) { "$change has no schema variant" }
            val properties = variant.getValue("properties").jsonObject
            val required = variant.getValue("required").jsonArray.map { it.jsonPrimitive.content }.toSet()
            assertEquals("$change", required, sent.keys)
            assertEquals("$change", properties.keys, sent.keys)
            for ((name, value) in sent - "operation") {
                val type = properties.getValue(name).jsonObject.getValue("type").jsonPrimitive.content
                assertEquals("$change $name", type, jsonType(value as JsonPrimitive))
            }
        }
    }

    @Test
    fun requestsUseOnlyMembersTheServiceKnows() {
        val members = Recordings.schema().getValue("properties").jsonObject.keys
        val requests = listOf(
            CharacterRequest.load("mira-quill"),
            CharacterRequest.play("mira-quill", "mira-play-0004", PlayChange.Heal(2)),
            CharacterRequest.play("mira-quill", "mira-play-0004", PlayChange.Heal(2), expectedRevision = 3),
        )
        for (request in requests) assertTrue("${request.params.keys}", members.containsAll(request.params.keys))
        // Every call asks for the play view; the app never adopts changed rules.
        assertEquals(setOf("contractVersion", "key", "view"), requests[0].params.keys)
        assertTrue("a command sent first names no revision", "expectedRevision" !in requests[1].params)
        assertEquals(JsonPrimitive(3), requests[2].params["expectedRevision"])
        for (request in requests) {
            assertEquals(JsonPrimitive(true), request.params["view"])
            assertTrue("adoptRules" !in request.params)
        }
    }

    @Test
    fun malformedRequestsAreRefusedBeforeSending() {
        assertThrows(IllegalArgumentException::class.java) { CharacterRequest.play("mira-quill", "short", PlayChange.Heal(2)) }
        assertThrows(IllegalArgumentException::class.java) { CharacterRequest.play("mira-quill", "-starts-with-a-dash", PlayChange.Heal(2)) }
        assertThrows("a sheet that was never saved has no revision to name", IllegalArgumentException::class.java) {
            CharacterRequest.play("mira-quill", "mira-play-0004", PlayChange.Heal(2), expectedRevision = 0)
        }
        assertThrows(IllegalArgumentException::class.java) { CharacterRequest.load("") }
    }

    private fun jsonType(value: JsonPrimitive): String = when {
        value.isString -> "string"
        value.content == "true" || value.content == "false" -> "boolean"
        else -> "integer"
    }
}
