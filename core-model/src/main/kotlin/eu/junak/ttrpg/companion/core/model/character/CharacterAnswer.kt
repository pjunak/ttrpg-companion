package eu.junak.ttrpg.companion.core.model.character

import eu.junak.ttrpg.companion.core.model.HostFormatException
import eu.junak.ttrpg.companion.core.model.Role
import eu.junak.ttrpg.companion.core.model.booleanOrNull
import eu.junak.ttrpg.companion.core.model.longOrNull
import eu.junak.ttrpg.companion.core.model.objectOrNull
import eu.junak.ttrpg.companion.core.model.stringOrNull
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

/** How the character service answered a `load` or `save`. */
enum class CharacterStatus(val wire: String) {
    READY("ready"),

    /** The sheet changed in another session since [CharacterAnswer.revision] the caller expected. */
    CONFLICT("conflict"),

    /** The rules refused the change; nothing was saved and [CharacterAnswer.message] says why. */
    INVALID("invalid"),

    /** The site's rules changed since the sheet was saved; saves wait until the rules are adopted. */
    RULES_CHANGED("rules-changed"),

    TOO_LARGE("too-large"),

    /** No compatible rules answer; the saved sheet stays readable. */
    UNAVAILABLE("unavailable"),
}

/**
 * A saved sheet as a play answer carries it. [inputs] is the character's
 * authored data exactly as received: a build save sends it back with one
 * field changed, and the service rejects unknown or missing members. [view]
 * is the service's play view (`character-view.v1`), raw until the app reads
 * it ([CharacterSheet.read]).
 */
data class CharacterState(val inputs: JsonObject, val view: JsonObject) {
    /**
     * The view under the current rules, with castable spells, condition
     * options and commands; null when it shows the saved sheet without them
     * (changed rules, no rules, a refused change, a receipt of a repeated one).
     */
    val play: PlayableView?
        get() = if (view["playable"].booleanOrNull() == true) PlayableView(view) else null
}

/** A play view made with the current rules; [ready] means the character is complete for play. */
data class PlayableView(val view: JsonObject) {
    val ready: Boolean get() = view["ready"].booleanOrNull() == true
}

/**
 * The `character-response.v3` play answer of a `dnd5e.character` call for one
 * character [key], asked for with `view: true`. [message] is the service's
 * English text ("Saved", or why nothing was saved); [state] is absent for a
 * character without a sheet.
 */
data class CharacterAnswer(
    val key: String,
    val status: CharacterStatus,
    val revision: Long,
    val rulesChanged: Boolean,
    val message: String,
    val role: Role,
    val state: CharacterState?,
) {
    /** The answer's own view under the current rules; see [CharacterState.play]. */
    val play: PlayableView? get() = state?.play

    /**
     * Whether play changes can be sent from this answer: a saved sheet that the
     * current rules show as ready. An answer without them (a refused or
     * conflicting change, a repeated operation) says no; load again.
     */
    val canPlay: Boolean
        get() = play?.ready == true && !rulesChanged && status != CharacterStatus.UNAVAILABLE

    /** The answer as [parse] reads it back. */
    fun toJson(): JsonObject = buildJsonObject {
        put("contractVersion", JsonPrimitive(CONTRACT))
        put("status", JsonPrimitive(status.wire))
        put("message", JsonPrimitive(message))
        put("key", JsonPrimitive(key))
        put("revision", JsonPrimitive(revision))
        put("role", JsonPrimitive(role.wire))
        put("rulesChanged", JsonPrimitive(rulesChanged))
        state?.let {
            put("view", it.view)
            put("inputs", it.inputs)
        }
    }

    companion object {
        const val CONTRACT = "character-response.v3"
        const val VIEW_CONTRACT = "character-view.v1"
        private const val BOUNDARY = "POST /api/services/call dnd5e.character"

        /** Reads the result of a call for [key]; an answer for another character is a format error. */
        fun parse(value: JsonElement, key: String): CharacterAnswer {
            val body = value.objectOrNull() ?: fail("result must be an object")
            if (body["contractVersion"].stringOrNull() != CONTRACT) fail("contract is unsupported")
            if (body["key"].stringOrNull() != key) fail("answer is for another character")
            val status = CharacterStatus.entries.firstOrNull { it.wire == body["status"].stringOrNull() } ?: fail("status is unknown")
            return CharacterAnswer(
                key = key,
                status = status,
                revision = body["revision"].longOrNull()?.takeIf { it >= 0 } ?: fail("revision is invalid"),
                rulesChanged = body["rulesChanged"].booleanOrNull() ?: fail("rulesChanged is missing"),
                message = body["message"].stringOrNull() ?: fail("message is missing"),
                role = Role.entries.firstOrNull { it.wire == body["role"].stringOrNull() } ?: fail("role must be dm or player"),
                state = parseState(body),
            )
        }

        /** A sheet is its view and its inputs together; an answer with only one of them is malformed. */
        private fun parseState(body: JsonObject): CharacterState? {
            if (body["view"] == null && body["inputs"] == null) return null
            val view = body["view"].objectOrNull() ?: fail("view must be an object")
            if (view["contractVersion"].stringOrNull() != VIEW_CONTRACT) fail("view contract is unsupported")
            if (view["playable"].booleanOrNull() == null) fail("view.playable is missing")
            return CharacterState(inputs = body["inputs"].objectOrNull() ?: fail("inputs must be an object"), view = view)
        }

        private fun fail(problem: String): Nothing = throw HostFormatException(BOUNDARY, problem)
    }
}
