package eu.junak.ttrpg.companion.core.model

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/** What the record is called: its name, or its title while the name is unknown, or its key (`recordName`). */
val CampaignRecord.displayName: String
    get() = value.text("name").ifEmpty { value.text("title") }.ifEmpty { key }

/**
 * A title that identifies one person, so links may use it like a name
 * (`linkableTitle` in the host's `record-name.ts`). A party member's title
 * holds the class instead.
 */
internal fun CampaignRecord.linkableTitle(page: CampaignPage): String =
    if (page == CampaignPage.CHARACTERS && value.text("faction") != "party") value.text("title") else ""

/** What a portrait says without words, as the website marks it (`character-marks.ts`). */
data class PortraitMarks(
    /** How the record stands towards the party; the border takes their colours. */
    val attitudes: List<Choice> = emptyList(),
    /** The party, when the character belongs to it. */
    val party: PartyIdentity? = null,
    /** A character's status, unless it is the ordinary "alive". */
    val status: Choice? = null,
) {
    val dead: Boolean get() = status?.id == "dead"

    /** The status's symbol. The starter ones for dead (a cross) and unknown (a dot) are too faint for a corner. */
    val statusSymbol: String
        get() {
            val icon = status?.icon.orEmpty()
            return when {
                dead && (icon.isEmpty() || storedIconName(icon) == "cross") -> "icon:skull"
                icon.isEmpty() || icon == "·" -> "?"
                else -> icon
            }
        }
}

/** What records' summaries need from the rest of the campaign, read once for a whole list. */
class SummaryContext internal constructor(dataset: CampaignDataset) {
    private val settings = dataset.settings
    /**
     * The DM's attitudes; one with no strength draws no border. The party has its own unless they
     * define it, in the party's colour; without one the portrait keeps the theme's accent, since the website's default
     * is lost on a light page.
     */
    private val attitudes: Map<String, Choice> = run {
        val faint = (dataset.record("settings", "attitudes")?.element as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
            .filter { (it.number("strength") ?: 1.0) <= 0 }.mapTo(HashSet()) { it.text("id") }
        val party = settings.party
        (listOf(Choice("party", party.name, party.color, "")) + settings.attitudes)
            .associateBy(Choice::id).filterKeys { it !in faint }
    }
    private val factionAttitudes = dataset.records(CampaignPage.FACTIONS.collection).associate { it.key to it.value.attitudeIds() }

    internal val partyBadge: String get() = settings.party.badge

    internal fun marks(page: CampaignPage, value: JsonObject): PortraitMarks {
        val character = page == CampaignPage.CHARACTERS
        val faction = if (character) value.text("faction") else ""
        val status = if (character) value.text("status") else ""
        // `effectiveAttitudes`: a character without its own takes its faction's.
        val ids = when (page) {
            CampaignPage.CHARACTERS -> value.attitudeIds().ifEmpty {
                if (faction == "party") listOf("party") else factionAttitudes[faction].orEmpty()
            }
            CampaignPage.LOCATIONS, CampaignPage.FACTIONS -> value.attitudeIds()
            else -> emptyList()
        }
        return PortraitMarks(
            attitudes = ids.mapNotNull(attitudes::get),
            party = settings.party.takeIf { faction == "party" },
            status = status.takeIf { it.isNotEmpty() && it != "alive" }
                ?.let { settings.characterStatus(it) ?: Choice(it, it, null, "") },
        )
    }
}

val CampaignDataset.summaryContext: SummaryContext get() = SummaryContext(this)

internal fun JsonObject.attitudeIds(): List<String> =
    (this["attitudes"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.text("id")?.takeIf(String::isNotEmpty) }
