package eu.junak.ttrpg.companion.core.model.character

import eu.junak.ttrpg.companion.core.model.HostFormatException
import eu.junak.ttrpg.companion.core.model.Role
import eu.junak.ttrpg.companion.core.model.character.CharacterStatus.CONFLICT
import eu.junak.ttrpg.companion.core.model.character.CharacterStatus.INVALID
import eu.junak.ttrpg.companion.core.model.character.CharacterStatus.READY
import eu.junak.ttrpg.companion.core.model.character.CharacterStatus.UNAVAILABLE
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CharacterAnswerTest {

    /** [sheet] is whether the answer has a saved sheet, [current] whether its view was made with the current rules. */
    private data class Expected(
        val status: CharacterStatus,
        val revision: Long,
        val rulesChanged: Boolean,
        val canPlay: Boolean,
        val sheet: Boolean,
        val current: Boolean,
    )

    private fun ready(revision: Long) = Expected(READY, revision, rulesChanged = false, canPlay = true, sheet = true, current = true)

    /** A saved sheet shown without the current rules. */
    private fun saved(status: CharacterStatus, revision: Long, rulesChanged: Boolean = false) =
        Expected(status, revision, rulesChanged, canPlay = false, sheet = true, current = false)

    private val none = Expected(READY, 0, rulesChanged = false, canPlay = false, sheet = false, current = false)

    /** Every recorded answer the host passed on (HTTP 200). */
    private val expected = mapOf(
        "load-dm-agent-no-sheet" to none,
        "load-player-missing" to none,
        "load-sheet" to ready(1),
        "save-play-rest-long" to ready(2),
        "save-play-damage" to ready(3),
        "save-play-heal" to ready(4),
        "save-play-set-temporary-hp" to ready(5),
        "save-play-cast-spell" to ready(6),
        "save-play-end-concentration" to ready(7),
        "save-play-cast-ritual" to ready(8),
        "save-play-cast-fireball-1" to ready(9),
        "save-play-cast-fireball-2" to ready(10),
        "save-play-refused" to saved(INVALID, 10),
        "save-play-rest-short" to ready(11),
        "save-play-spend-hit-die" to ready(12),
        "save-play-consume-item" to ready(13),
        "save-play-conflict" to saved(CONFLICT, 13),
        "save-play-repeat-first" to ready(14),
        "save-play-repeat-second" to saved(READY, 14),
        "save-play-condition-add" to ready(15),
        "save-play-condition-raise" to ready(16),
        "save-play-condition-remove" to ready(17),
        "save-play-inspiration" to ready(18),
        "save-play-spend-use" to ready(19),
        // The rules refuse more uses than there are.
        "save-play-overspend-use" to saved(INVALID, 19),
        "save-play-give-back-slot" to ready(20),
        "save-play-add-coins" to ready(21),
        // The character has no platinum to spend.
        "save-play-overspend-coins" to saved(INVALID, 21),
        "save-play-item-count" to ready(22),
        // The DM removed the book of Mira's potion: the change needs a review on the website.
        "load-rules-changed" to saved(READY, 22, rulesChanged = true),
        "save-play-rules-changed" to saved(INVALID, 22),
        // A book no character uses left: adopted without a review.
        "load-rules-adopted" to ready(22),
        "load-engine-disabled" to saved(UNAVAILABLE, 22),
        "save-play-engine-disabled" to saved(UNAVAILABLE, 22),
        // A play command for a character without a sheet.
        "save-play-missing-key" to Expected(INVALID, 0, rulesChanged = false, canPlay = false, sheet = false, current = false),
    )

    @Test
    fun everyRecordedAnswerParsesToItsStatusRevisionAndFlags() {
        val answered = Recordings.calls().filter { it.http == 200 }
        assertEquals(expected.keys, answered.map { it.name }.toSet())
        for (recording in answered) {
            val answer = recording.answer()
            assertEquals(
                recording.name,
                expected.getValue(recording.name),
                Expected(answer.status, answer.revision, answer.rulesChanged, answer.canPlay, answer.state != null, answer.play != null),
            )
            assertEquals(recording.name, if (recording.name == "load-dm-agent-no-sheet") Role.DM else Role.PLAYER, answer.role)
        }
    }

    @Test
    fun theLoadKeepsItsInputsExactly() {
        val recording = Recordings.read("load-sheet")
        val answer = recording.answer()
        val received = recording.result.jsonObject.getValue("inputs")

        val inputs = answer.state!!.inputs
        assertEquals(received, inputs)
        assertEquals(received, Json.parseToJsonElement(inputs.toString()))
        assertEquals("", answer.message)
        assertTrue(answer.play!!.ready)
        assertEquals(recording.result.jsonObject.getValue("view"), answer.state.view)
    }

    @Test
    fun aPlayAnswerCarriesNeitherTheSavedStateNorTheEvaluation() {
        for (recording in Recordings.calls().filter { it.http == 200 }) {
            val result = recording.result.jsonObject
            assertTrue(recording.name, "state" !in result && "evaluation" !in result)
        }
    }

    @Test
    fun refusedAndRepeatedSavesSayWhy() {
        assertEquals("No uses remain for this resource.", Recordings.read("save-play-refused").answer().message)
        assertEquals("", Recordings.read("save-play-repeat-second").answer().message)
        assertEquals("Saved", Recordings.read("save-play-repeat-first").answer().message)
    }

    @Test
    fun aCharacterWithoutASheetHasNothingToShow() {
        val answer = Recordings.read("load-dm-agent-no-sheet").answer()
        assertNull(answer.state)
        assertNull(answer.play)
        assertFalse(answer.canPlay)
    }

    @Test
    fun anUnfinishedCharacterIsShownButCannotPlay() {
        val recording = Recordings.read("load-sheet")
        val result = recording.result.jsonObject
        val unfinished = JsonObject(result + ("view" to JsonObject(result.getValue("view").jsonObject + ("ready" to JsonPrimitive(false)))))
        val answer = CharacterAnswer.parse(unfinished, recording.key)
        assertTrue(answer.play != null && !answer.play!!.ready)
        assertFalse(answer.canPlay)
    }

    @Test
    fun answersReadBackFromTheirJson() {
        for (recording in Recordings.calls().filter { it.http == 200 }) {
            val answer = recording.answer()
            assertEquals(recording.name, answer, CharacterAnswer.parse(answer.toJson(), answer.key))
        }
    }

    @Test
    fun anotherFormatIsRejected() {
        val result = Recordings.read("save-play-damage").result.jsonObject
        fun changed(field: String, value: String?) =
            JsonObject(if (value == null) result - field else result + (field to JsonPrimitive(value)))

        assertThrows(HostFormatException::class.java) { CharacterAnswer.parse(changed("contractVersion", "character-response.v4"), "mira-quill") }
        assertThrows(HostFormatException::class.java) { CharacterAnswer.parse(result, "hollow-agent") }
        assertThrows(HostFormatException::class.java) { CharacterAnswer.parse(changed("status", "saved"), "mira-quill") }
        assertThrows(HostFormatException::class.java) { CharacterAnswer.parse(changed("role", "guest"), "mira-quill") }
        assertThrows(HostFormatException::class.java) { CharacterAnswer.parse(changed("rulesChanged", null), "mira-quill") }
        // A sheet is its view and its inputs together.
        assertThrows(HostFormatException::class.java) { CharacterAnswer.parse(JsonObject(result - "inputs"), "mira-quill") }
        assertThrows(HostFormatException::class.java) { CharacterAnswer.parse(JsonObject(result - "view"), "mira-quill") }
        val view = result.getValue("view").jsonObject
        assertThrows(HostFormatException::class.java) {
            CharacterAnswer.parse(JsonObject(result + ("view" to JsonObject(view + ("contractVersion" to JsonPrimitive("character-view.v2"))))), "mira-quill")
        }
        assertThrows(HostFormatException::class.java) { CharacterAnswer.parse(JsonObject(result + ("view" to JsonObject(view - "playable"))), "mira-quill") }
        assertThrows(HostFormatException::class.java) { CharacterAnswer.parse(JsonPrimitive("ready"), "mira-quill") }
    }
}
