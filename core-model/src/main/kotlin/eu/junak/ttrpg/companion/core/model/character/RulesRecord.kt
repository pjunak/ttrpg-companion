package eu.junak.ttrpg.companion.core.model.character

import eu.junak.ttrpg.companion.core.model.HostFormatException
import eu.junak.ttrpg.companion.core.model.HostJson
import eu.junak.ttrpg.companion.core.model.objectOrNull
import eu.junak.ttrpg.companion.core.model.stringOrNull
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

/**
 * A whole rules record, as `dnd5e.rules-engine` `get-record` answers it:
 * [text] is its rules text in the rules data's Markdown, [excerpt] the rules
 * data's own short wording, which features and feats have, and [weight] and
 * [cost] an item's, as the rules word them ("3 lb."). A record is free-form
 * rules data, so a member of another shape reads as absent.
 */
data class RulesRecord(
    val kind: String,
    val id: String,
    val name: String,
    val text: String? = null,
    val excerpt: String? = null,
    val weight: String? = null,
    val cost: String? = null,
) {
    /** The record as [decode] reads it back, for the device's copy. */
    fun encode(): String = buildJsonObject {
        put("kind", JsonPrimitive(kind))
        put("id", JsonPrimitive(id))
        put("name", JsonPrimitive(name))
        text?.let { put("text", JsonPrimitive(it)) }
        excerpt?.let { put("excerpt", JsonPrimitive(it)) }
        weight?.let { put("weight", JsonPrimitive(it)) }
        cost?.let { put("cost", JsonPrimitive(it)) }
    }.toString()

    companion object {
        const val REQUEST_CONTRACT = "rules-engine-get.v1"
        const val CONTRACT = "rules-engine-record.v1"
        private const val BOUNDARY = "POST /api/services/call dnd5e.rules-engine get-record"

        /** The params of a `get-record` call for [ref]. */
        fun request(ref: RecordRef): JsonObject = buildJsonObject {
            put("contractVersion", JsonPrimitive(REQUEST_CONTRACT))
            put("kind", JsonPrimitive(ref.kind))
            put("id", JsonPrimitive(ref.id))
        }

        /** Reads the result of a `get-record` call; one for another record is a format error. */
        fun parse(value: JsonElement, ref: RecordRef): RulesRecord {
            val body = value.objectOrNull() ?: fail("result must be an object")
            if (body["contractVersion"].stringOrNull() != CONTRACT) fail("contract is unsupported")
            val record = body["record"].objectOrNull() ?: fail("record must be an object")
            if (record["kind"].stringOrNull() != ref.kind || record["id"].stringOrNull() != ref.id) fail("answer is for another record")
            return of(ref.kind, ref.id, record["value"].objectOrNull() ?: fail("record.value must be an object"))
        }

        /** Reads a copy [encode] made. */
        fun decode(text: String): RulesRecord {
            val body = try {
                HostJson.parseToJsonElement(text)
            } catch (error: IllegalArgumentException) {
                throw HostFormatException("device copy of a rules record", "is not JSON")
            }.objectOrNull() ?: throw HostFormatException("device copy of a rules record", "must be an object")
            return of(
                body["kind"].stringOrNull() ?: throw HostFormatException("device copy of a rules record", "kind is missing"),
                body["id"].stringOrNull() ?: throw HostFormatException("device copy of a rules record", "id is missing"),
                body,
            )
        }

        private fun of(kind: String, id: String, value: JsonObject): RulesRecord {
            fun text(vararg fields: String): String? = fields.firstNotNullOfOrNull { value[it].stringOrNull()?.takeIf(String::isNotBlank) }
            // The Engine words a record's text from the same members, in this order.
            return RulesRecord(kind, id, text("name") ?: id, text("description", "text", "summary"), text("excerpt"), text("weight"), text("cost"))
        }

        private fun fail(problem: String): Nothing = throw HostFormatException(BOUNDARY, problem)
    }
}
