package eu.junak.ttrpg.companion.core.model

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** An open or answered question, pinned to any record. */
data class Question(val text: String, val answer: String)

enum class TheoryState { OPEN, ACCEPTED, RULED_OUT }

/** Something the players consider evidence: words, a record, or both. It counts for its theory unless [against]. */
data class Clue(val text: String, val record: RecordRef?, val against: Boolean)

/** A possible answer to a mystery, with the clues about it. */
data class Theory(val text: String, val state: TheoryState, val clues: List<Clue>)

/** A record's `questions`, unanswered ones first, as the website lists them. */
internal fun questions(value: JsonObject): List<Question> =
    (value["questions"] as? JsonArray).orEmpty().mapNotNull { item ->
        val question = item.stringOrNull() ?: (item as? JsonObject)?.text("text")
        val answer = (item as? JsonObject)?.text("answer").orEmpty()
        question?.trim()?.takeIf(String::isNotEmpty)?.let { Question(it, answer) }
    }.sortedBy { it.answer.isNotEmpty() }

/** A mystery's theories: the accepted one first and those ruled out last. */
internal fun CampaignDataset.theories(value: JsonObject): List<Theory> {
    val clues = notes(value["clues"])
    return notes(value["theories"]).map { theory ->
        Theory(
            theory.text("text"),
            state(theory),
            clues.filter { it.text("theory") == theory.text("id") }.map(::clue),
        )
    }.sortedBy { listOf(TheoryState.ACCEPTED, TheoryState.OPEN, TheoryState.RULED_OUT).indexOf(it.state) }
}

/** The clues about the whole mystery, or about a theory that is gone. */
internal fun CampaignDataset.looseClues(value: JsonObject): List<Clue> {
    val theories = notes(value["theories"]).map { it.text("id") }.toSet()
    return notes(value["clues"]).filter { it.text("theory") !in theories }.map(::clue)
}

/** `mysterySolved`: one of its theories is accepted. */
internal fun mysterySolved(value: JsonObject): Boolean = notes(value["theories"]).any { state(it) == TheoryState.ACCEPTED }

/** `mysteriesAbout`: whether one of a mystery's clues names the record [key]. */
internal fun usesAsClue(mystery: JsonObject, page: CampaignPage, key: String): Boolean =
    notes(mystery["clues"]).any { it.text("collection") == page.collection && it.text("key") == key }

private fun CampaignDataset.clue(value: JsonObject): Clue {
    val page = CampaignPage.entries.firstOrNull { it.collection == value.text("collection") }
    return Clue(value.text("text"), page?.let { recordRef(it, value.text("key")) }, value["against"].booleanOrNull() == true)
}

private fun state(theory: JsonObject): TheoryState = when (theory.text("state")) {
    "accepted" -> TheoryState.ACCEPTED
    "ruledOut" -> TheoryState.RULED_OUT
    else -> TheoryState.OPEN
}

private fun notes(element: JsonElement?): List<JsonObject> = (element as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
