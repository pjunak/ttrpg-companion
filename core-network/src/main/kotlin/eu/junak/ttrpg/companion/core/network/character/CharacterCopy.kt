package eu.junak.ttrpg.companion.core.network.character

import eu.junak.ttrpg.companion.core.model.HostFormatException
import eu.junak.ttrpg.companion.core.model.HostJson
import eu.junak.ttrpg.companion.core.model.character.CharacterAnswer
import eu.junak.ttrpg.companion.core.model.character.PlayableView
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

/**
 * The sheet kept on the device: the newest answer with a saved sheet the
 * session took, the current-rules view its spells and options were read from
 * ([play], stored on its own only when the answer's view is not one) and when
 * it arrived. The answer's role is the session role it was received under.
 */
internal data class CharacterCopy(val answer: CharacterAnswer, val play: PlayableView?, val receivedAt: Long) {

    fun encode(): String = buildJsonObject {
        put("format", JsonPrimitive(FORMAT))
        put("receivedAt", JsonPrimitive(receivedAt))
        put("answer", answer.toJson())
        if (play != null && answer.play == null) put("play", play.view)
    }.toString()

    companion object {
        /** v2 holds a play answer; a v1 copy (the saved state and evaluation) is not read and is replaced by the next answer. */
        const val FORMAT = "character-copy.v2"
        private const val BOUNDARY = "device copy of a character"

        /** Reads a kept copy of record [key]; anything else is a [HostFormatException]. */
        fun decode(text: String, key: String): CharacterCopy {
            val body = try {
                HostJson.parseToJsonElement(text)
            } catch (error: IllegalArgumentException) {
                throw HostFormatException(BOUNDARY, "is not JSON")
            } as? JsonObject ?: throw HostFormatException(BOUNDARY, "must be an object")
            if ((body["format"] as? JsonPrimitive)?.contentOrNull != FORMAT) throw HostFormatException(BOUNDARY, "format is unknown")
            val receivedAt = (body["receivedAt"] as? JsonPrimitive)?.longOrNull ?: throw HostFormatException(BOUNDARY, "receivedAt is missing")
            val answer = CharacterAnswer.parse(body["answer"] ?: throw HostFormatException(BOUNDARY, "answer is missing"), key)
            if (answer.state == null) throw HostFormatException(BOUNDARY, "answer has no saved sheet")
            val lent = body["play"]?.let { PlayableView(it as? JsonObject ?: throw HostFormatException(BOUNDARY, "play must be an object")) }
            return CharacterCopy(answer, answer.play ?: lent, receivedAt)
        }
    }
}
