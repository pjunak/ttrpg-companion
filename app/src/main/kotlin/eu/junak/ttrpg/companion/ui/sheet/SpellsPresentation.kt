package eu.junak.ttrpg.companion.ui.sheet

import eu.junak.ttrpg.companion.core.model.character.CastKind
import eu.junak.ttrpg.companion.core.model.character.CastOption
import eu.junak.ttrpg.companion.core.model.character.CastableSpell
import eu.junak.ttrpg.companion.core.model.character.Concentration
import eu.junak.ttrpg.companion.core.model.character.SheetSpells
import eu.junak.ttrpg.companion.core.model.character.SpellSlot

private val romanNumerals = listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX")

/** A spell level as the sheet heads it, "I" to "IX"; any other level as a number. */
fun romanLevel(level: Int): String = romanNumerals.getOrNull(level - 1) ?: level.toString()

/** The casting time the list shows: a trigger after a comma ("Reaction, which you take …") is left for the cast sheet. */
fun shortCastingTime(time: String): String = time.substringBefore(",").trim()

/** One level's part of the Spells tab: its spells and its (not pact) slots. Level 0 holds the cantrips. */
data class SpellSection(val level: Int, val slots: List<SpellSlot>, val spells: List<CastableSpell>)

/**
 * The Spells tab's sections, cantrips first, then each level that has spells
 * or slots, so slots for casting higher stay in view. Pact slots are shown
 * apart, with their own level.
 */
fun spellSections(spells: SheetSpells): List<SpellSection> {
    val slots = spells.slots.filterNot { it.pact }
    return (spells.spells.map { it.level } + slots.map { it.level }).distinct().sorted().map { level ->
        SpellSection(level, slots.filter { it.level == level }, spells.spells.filter { it.level == level })
    }
}

/** Whether the character has anything for the Spells tab to show. */
fun hasSpells(spells: SheetSpells): Boolean = spells.casters.isNotEmpty() || spells.spells.isNotEmpty() || spells.slots.isNotEmpty()

/**
 * Free casts left of the spell, for the list's "free" tag; null when there are
 * none. Options that spend the same charges count once, by the cheapest.
 */
fun freeCastsLeft(spell: CastableSpell): Int? = spell.options.filter { it.kind == CastKind.FREE }
    .groupBy { it.slotKey }.values
    .sumOf { same -> same.maxOf { (it.left ?: 0) / maxOf(1, it.cost ?: 1) } }
    .takeIf { it > 0 }

/** The option the cast sheet starts with: the only one that can be used, if there is just one. */
fun preselectedOption(options: List<CastOption>): CastOption? = options.filter { it.available }.singleOrNull()

/** A spell's components with what the material one is: "V, S, M (a pinch of sulfur)"; null without any. */
fun spellComponents(spell: CastableSpell): String? =
    spell.components.joinToString(", ").ifEmpty { null }?.let { components -> spell.material?.let { "$components ($it)" } ?: components }

/**
 * The school, components and [ritual] word for the line under a spell's
 * facts, each only when the spell's rules [text] does not already state it;
 * all of them until the text arrives.
 */
fun spellExtras(spell: CastableSpell, ritual: String, text: String?): List<String> = listOfNotNull(
    spell.school?.takeUnless { it.isEmpty() || states(text, it) },
    spellComponents(spell)?.takeUnless { states(text, "Components") },
    ritual.takeIf { spell.ritual && !states(text, "Ritual") },
)

/** The spell whose concentration casting [spell] ends, by name; null when nothing ends. */
fun concentrationEnded(spell: CastableSpell, current: Concentration?): String? = current?.name?.takeIf { spell.concentration }
