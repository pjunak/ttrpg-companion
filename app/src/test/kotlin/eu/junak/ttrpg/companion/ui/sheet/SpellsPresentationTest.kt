package eu.junak.ttrpg.companion.ui.sheet

import eu.junak.ttrpg.companion.core.model.character.CastKind
import eu.junak.ttrpg.companion.core.model.character.CastOption
import eu.junak.ttrpg.companion.core.model.character.CastableSpell
import eu.junak.ttrpg.companion.core.model.character.Concentration
import eu.junak.ttrpg.companion.core.model.character.PlayChange
import eu.junak.ttrpg.companion.core.model.character.SheetSpells
import eu.junak.ttrpg.companion.core.model.character.SpellCaster
import eu.junak.ttrpg.companion.core.model.character.SpellSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpellsPresentationTest {

    private val paladin = SpellCaster("paladin", "Paladin", 5, 13, 5)
    private val slots = listOf(SpellSlot("slot-1", 1, 4, 3, false), SpellSlot("slot-2", 2, 2, 0, false))

    private fun spell(ref: String, level: Int = 1, concentration: Boolean = false, options: List<CastOption> = emptyList()) =
        CastableSpell(ref, ref, level, "Action", "30 feet", null, null, concentration, ritual = false, options = options)

    private fun slot(ref: String, key: String, level: Int, left: Int) =
        CastOption(CastKind.SLOT, PlayChange.CastSpell("paladin", ref, key), key, level, left, available = left > 0)

    @Test
    fun levelsReadAsRomanNumeralsAndTriggersAreShortened() {
        assertEquals("I", romanLevel(1))
        assertEquals("IX", romanLevel(9))
        assertEquals("10", romanLevel(10))
        assertEquals("Reaction", shortCastingTime("Reaction, which you take when you are hit by an attack roll"))
        assertEquals("Bonus Action", shortCastingTime("Bonus Action"))
    }

    @Test
    fun theOnlyUsableWayToCastStartsChosen() {
        val options = listOf(slot("cure-wounds", "slot-1", 1, 3), slot("cure-wounds", "slot-2", 2, 0))
        assertEquals("no level II slot is left", options[0], preselectedOption(options))
        assertNull("two can be used: the player chooses", preselectedOption(listOf(options[0], slot("cure-wounds", "slot-2", 2, 1))))
        assertNull(preselectedOption(emptyList()))
    }

    @Test
    fun freeCastsAreCountedForTheListsTag() {
        val free = CastOption(CastKind.FREE, PlayChange.CastGrantedSpell("feature:find-steed", "charge:find-steed"), left = 1)
        val steed = spell("find-steed", level = 2, options = listOf(free, slot("find-steed", "slot-2", 2, 2)))
        assertEquals(1, freeCastsLeft(steed))
        assertNull("the free cast is spent", freeCastsLeft(steed.copy(options = listOf(free.copy(left = 0, available = false)))))
        val wand = free.copy(slotKey = "item:wand:charges", left = 7)
        val levels = listOf(wand.copy(cost = 1), wand.copy(cost = 2), wand.copy(cost = 3))
        assertEquals("one wand's charges count once", 7, freeCastsLeft(steed.copy(options = levels)))
        assertEquals(2, freeCastsLeft(steed.copy(options = listOf(wand.copy(cost = 3)))))
        assertNull("a slot is not a free cast", freeCastsLeft(spell("aid", options = listOf(slot("aid", "slot-2", 2, 2)))))
    }

    @Test
    fun sectionsGoByLevelWithTheirSlotsAndPactSlotsApart() {
        val spells = SheetSpells(
            casters = listOf(paladin),
            slots = slots + SpellSlot("slot-3", 3, 1, 1, false) + SpellSlot("pact-slot", 2, 2, 2, true),
            spells = listOf(spell("light", level = 0), spell("bless"), spell("aid", level = 2)),
        )
        val sections = spellSections(spells)
        assertEquals(listOf(0, 1, 2, 3), sections.map { it.level })
        assertEquals(listOf("slot-1"), sections[1].slots.map { it.key })
        assertEquals("a level with slots and no spells still shows its slots", emptyList<CastableSpell>(), sections[3].spells)
        assertTrue(sections.none { section -> section.slots.any { it.pact } })
        assertTrue(hasSpells(spells))
        assertFalse(hasSpells(SheetSpells(emptyList(), emptyList(), emptyList())))
    }

    @Test
    fun aSummaryDropsAHeadingThatRepeatsTheName() {
        assertEquals("*Level 1*\n\nHeals.", rulesText("# Cure Wounds\n*Level 1*\n\nHeals.", "Cure Wounds"))
        assertEquals("Heals.", rulesText("Heals.", "Cure Wounds"))
        assertEquals("another heading stays", "## Notes\nHeals.", rulesText("## Notes\nHeals.", "Cure Wounds"))
        assertEquals(
            "a line break inside a paragraph stays one",
            "**Casting Time:** Action  \n**Range:** Touch\n\nA creature you touch.",
            rulesText("# Cure Wounds\n**Casting Time:** Action\n**Range:** Touch\n\nA creature you touch.", "Cure Wounds"),
        )
    }

    @Test
    fun aConcentrationSpellEndsTheOneConcentratedOn() {
        val shield = spell("shield-of-faith", concentration = true)
        assertEquals("Bless", concentrationEnded(shield, Concentration("bless", "Bless")))
        assertNull(concentrationEnded(shield, null))
        assertNull(concentrationEnded(spell("command"), Concentration("bless", "Bless")))
    }
}
