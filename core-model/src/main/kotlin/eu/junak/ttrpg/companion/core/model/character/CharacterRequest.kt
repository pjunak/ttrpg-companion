package eu.junak.ttrpg.companion.core.model.character

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

/** How long a rest is. */
enum class RestLength(val wire: String) { SHORT("short"), LONG("long") }

/**
 * One play change the rules engine applies to a saved sheet. Slots and keys
 * are the ones the answer offers (`slot-2`, `hit-dice-d6`, a granted spell's
 * key); class IDs and spell refs are the rules data's IDs.
 */
sealed interface PlayChange {
    data class Damage(val amount: Int) : PlayChange

    data class Heal(val amount: Int) : PlayChange

    data class SetTemporaryHp(val amount: Int) : PlayChange

    data class CastSpell(val classId: String, val ref: String, val slot: String) : PlayChange

    data class CastRitual(val classId: String, val ref: String) : PlayChange

    data class CastGrantedSpell(val key: String, val slot: String) : PlayChange

    data class Rest(val length: RestLength) : PlayChange

    /** Spends one hit die of resource [key]; [result] is the die's roll, recorded as [rollId]. */
    data class SpendHitDie(val key: String, val result: Int, val rollId: String) : PlayChange

    data object EndConcentration : PlayChange

    data object KeepConcentration : PlayChange

    data class ConsumeItem(val itemId: String) : PlayChange

    data class ToggleFeature(val key: String, val enabled: Boolean) : PlayChange

    /** Adds condition [id] or sets its level; level 0 removes it. */
    data class SetCondition(val id: String, val level: Int) : PlayChange

    data class SetInspiration(val enabled: Boolean) : PlayChange

    /** Spends [amount] more uses of resource [key] (a limited use or a spell slot); a negative amount gives uses back. */
    data class SpendResource(val key: String, val amount: Int) : PlayChange

    /** Adds [amount] coins of [coin] (`gp`); a negative amount takes them. */
    data class ChangeCoins(val coin: String, val amount: Int) : PlayChange

    /** Adds [amount] to the count of inventory entry [itemId]; a negative amount takes from it. */
    data class ChangeItemQuantity(val itemId: String, val amount: Int) : PlayChange
}

/**
 * A `character.v3` call to the `dnd5e.character` service (4.2.0 or newer,
 * which answers the play view and takes every change as a play command): the
 * service [method] and its [params].
 */
data class CharacterRequest(val method: String, val params: JsonObject) {

    companion object {
        const val CONTRACT = "character.v3"
        private val operationPattern = Regex("^[a-zA-Z0-9][a-zA-Z0-9._-]{7,79}$")

        fun load(key: String): CharacterRequest = CharacterRequest("load", envelope(key))

        /**
         * A play command with an operation ID the caller chooses. Without
         * [expectedRevision] the service makes it on the character as it is
         * now. A command whose answer was lost is sent again with the same ID
         * and the revision it was made on: the service answers the one it
         * saved last with its receipt and makes one that names a revision
         * only on that revision, so a command is never made twice.
         */
        fun play(key: String, operationId: String, change: PlayChange, expectedRevision: Long? = null): CharacterRequest {
            require(expectedRevision == null || expectedRevision > 0) { "expected revision must be a saved one" }
            require(operationPattern.matches(operationId)) { "operation ID must be 8 to 80 letters, digits, '.', '_' or '-'" }
            return CharacterRequest(
                "save",
                envelope(key) {
                    put("operation", JsonPrimitive("play"))
                    put("operationId", JsonPrimitive(operationId))
                    expectedRevision?.let { put("expectedRevision", JsonPrimitive(it)) }
                    put("change", changeBody(change))
                },
            )
        }

        private fun envelope(key: String, rest: JsonObjectBuilder.() -> Unit = {}) = buildJsonObject {
            require(key.isNotEmpty() && key.length <= 200) { "character key is invalid" }
            put("contractVersion", JsonPrimitive(CONTRACT))
            put("key", JsonPrimitive(key))
            // Every call asks for the play answer: the play view and the inputs.
            put("view", JsonPrimitive(true))
            rest()
        }

        private fun changeBody(change: PlayChange): JsonObject {
            val (operation, fields) = when (change) {
                is PlayChange.Damage -> "damage" to listOf("amount" to number(change.amount))
                is PlayChange.Heal -> "heal" to listOf("amount" to number(change.amount))
                is PlayChange.SetTemporaryHp -> "set-temporary-hp" to listOf("amount" to number(change.amount))
                is PlayChange.CastSpell ->
                    "cast-spell" to listOf("classId" to text(change.classId), "ref" to text(change.ref), "slot" to text(change.slot))
                is PlayChange.CastRitual -> "cast-ritual" to listOf("classId" to text(change.classId), "ref" to text(change.ref))
                is PlayChange.CastGrantedSpell -> "cast-granted-spell" to listOf("key" to text(change.key), "slot" to text(change.slot))
                is PlayChange.Rest -> "rest" to listOf("rest" to text(change.length.wire))
                is PlayChange.SpendHitDie ->
                    "spend-hit-die" to listOf("key" to text(change.key), "result" to number(change.result), "rollId" to text(change.rollId))
                PlayChange.EndConcentration -> "end-concentration" to noFields
                PlayChange.KeepConcentration -> "keep-concentration" to noFields
                is PlayChange.ConsumeItem -> "consume-item" to listOf("itemId" to text(change.itemId))
                is PlayChange.ToggleFeature -> "toggle-feature" to listOf("key" to text(change.key), "enabled" to JsonPrimitive(change.enabled))
                is PlayChange.SetCondition -> "set-condition" to listOf("key" to text(change.id), "level" to number(change.level))
                is PlayChange.SetInspiration -> "set-inspiration" to listOf("enabled" to JsonPrimitive(change.enabled))
                is PlayChange.SpendResource -> "spend-resource" to listOf("key" to text(change.key), "amount" to number(change.amount))
                is PlayChange.ChangeCoins -> "change-coins" to listOf("coin" to text(change.coin), "amount" to number(change.amount))
                is PlayChange.ChangeItemQuantity -> "change-item-quantity" to listOf("itemId" to text(change.itemId), "amount" to number(change.amount))
            }
            return JsonObject(mapOf("operation" to text(operation)) + fields)
        }

        private val noFields = emptyList<Pair<String, JsonPrimitive>>()

        private fun text(value: String) = JsonPrimitive(value)

        private fun number(value: Int) = JsonPrimitive(value)
    }
}
