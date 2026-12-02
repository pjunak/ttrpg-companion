package eu.junak.ttrpg.companion.ui.sheet

import eu.junak.ttrpg.companion.core.model.character.CauseKind
import eu.junak.ttrpg.companion.core.model.character.ChangeKind
import eu.junak.ttrpg.companion.core.model.character.EffectCause
import eu.junak.ttrpg.companion.core.model.character.EffectChange
import eu.junak.ttrpg.companion.core.model.character.EffectTone
import eu.junak.ttrpg.companion.core.model.character.RollMark
import eu.junak.ttrpg.companion.core.model.character.ValueMark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MarkPresentationTest {

    private val words = MarkWords(
        onTheRoll = { "$it on the roll, not in the number" },
        setTo = { "Set to $it" },
        advantage = "Advantage",
        disadvantage = "Disadvantage",
        changed = "Changed",
        level = { name, level -> "$name $level" },
        sentence = { name, shown, causes -> "$name $shown, changed for now by $causes" },
    )

    private val poisoned = EffectCause(CauseKind.CONDITION, "poisoned", "Poisoned", "Poisoned", null, EffectTone.PENALTY, listOf(EffectChange(ChangeKind.DISADVANTAGE, null, null)))
    private val exhaustion = EffectCause(CauseKind.CONDITION, "exhaustion", "Exhaustion", "Exhaustion", 2, EffectTone.PENALTY, listOf(EffectChange(ChangeKind.ADD, -4, false)))
    private val sacred = EffectCause(CauseKind.ACTIVE_FEATURE, "paladin:sacred-weapon", "Sacred Weapon", null, null, EffectTone.BONUS, listOf(EffectChange(ChangeKind.ADD, 3, true)))

    @Test
    fun everyShownValueHasItsRowAndValueInTheView() {
        assertEquals(null to "armorClass", markTarget(Shown.Armor))
        assertEquals(null to "speed", markTarget(Shown.Speed))
        assertEquals(null to "initiative", markTarget(Shown.Initiative))
        assertEquals(null to "maxHitPoints", markTarget(Shown.MaxHitPoints))
        assertEquals(null to "passivePerception", markTarget(Shown.PassivePerception))
        assertEquals("ability:STR" to "modifier", markTarget(Shown.Check("STR")))
        assertEquals("ability:CON" to "save", markTarget(Shown.Save("CON")))
        assertEquals("skill:stealth" to "bonus", markTarget(Shown.Skill("stealth")))
        assertEquals("sense:darkvision" to "range", markTarget(Shown.Sense("darkvision")))
        assertEquals("attack:item:sword" to "toHit", markTarget(Shown.AttackBonus("item:sword")))
        assertEquals("attack:unarmed" to "damage", markTarget(Shown.Damage("unarmed")))
        assertEquals("caster:paladin" to "spellAttack", markTarget(Shown.SpellAttack("paladin")))
        assertEquals("caster:wizard" to "saveDC", markTarget(Shown.SaveDc("wizard")))
    }

    @Test
    fun aMarkIsFoundByRowAndValue() {
        val sword = ValueMark("attack:item:sword", "toHit", EffectTone.MIXED, listOf(poisoned, sacred))
        val marks = listOf(sword, ValueMark(null, "speed", EffectTone.PENALTY, listOf(exhaustion)), ValueMark("attack:item:sword", "damage", EffectTone.BONUS, listOf(sacred)))
        assertEquals(sword, markOf(marks, Shown.AttackBonus("item:sword")))
        assertNull("another row is not this one", markOf(marks, Shown.AttackBonus("unarmed")))
        assertEquals(EffectTone.PENALTY, markOf(marks, Shown.Speed)?.tone)
        assertNull(markOf(marks, Shown.Armor))
        assertNull(markOf(emptyList(), Shown.Speed))
    }

    @Test
    fun aRollTagTakesTheToneOfTheTemporaryCauseOnly() {
        assertEquals(EffectTone.PENALTY, tagTone(ValueMark("skill:athletics", "bonus", EffectTone.PENALTY, listOf(poisoned, exhaustion)), RollMark.DISADVANTAGE))
        // Exhaustion alone does not give the Disadvantage: armor's tag stays plain.
        assertNull(tagTone(ValueMark("skill:stealth", "bonus", EffectTone.PENALTY, listOf(exhaustion)), RollMark.DISADVANTAGE))
        assertNull("no mark, a plain tag", tagTone(null, RollMark.DISADVANTAGE))
        assertNull(tagTone(ValueMark("skill:athletics", "bonus", EffectTone.PENALTY, listOf(poisoned)), RollMark.ADVANTAGE))
    }

    @Test
    fun anAttackRollTagTakesItsRowsTone() {
        // Poisoned gives every attack roll Disadvantage; the row's mark also holds Sacred Weapon's bonus, which gives no roll mark.
        val marks = listOf(ValueMark("attack:item:sword", "toHit", EffectTone.MIXED, listOf(poisoned, exhaustion, sacred)))
        assertEquals(EffectTone.PENALTY, tagTone(markOf(marks, Shown.AttackBonus("item:sword")), RollMark.DISADVANTAGE))
        val blessed = EffectCause(CauseKind.TIMED_GRANT, "grant-1", "Blessing of battle", null, null, EffectTone.BONUS, listOf(EffectChange(ChangeKind.ADVANTAGE, null, null)))
        assertEquals(EffectTone.BONUS, tagTone(ValueMark("attack:unarmed", "toHit", EffectTone.BONUS, listOf(blessed)), RollMark.ADVANTAGE))
        // A roll mark from something lasting (a feature always on) has no temporary cause: a plain tag.
        assertNull(tagTone(markOf(marks, Shown.AttackBonus("unarmed")), RollMark.ADVANTAGE))
    }

    @Test
    fun causesSayWhatTheyDo() {
        assertEquals("Poisoned: Disadvantage", causeText(poisoned, words))
        assertEquals("Exhaustion 2: −4 on the roll, not in the number", causeText(exhaustion, words))
        assertEquals("Sacred Weapon: +3", causeText(sacred, words))
        assertEquals("Set to 0", changeText(EffectChange(ChangeKind.SET, 0, true), words))
        assertEquals("Changed", changeText(EffectChange(ChangeKind.OTHER, null, null), words))
        assertEquals("Advantage", changeText(EffectChange(ChangeKind.ADVANTAGE, null, null), words))
        val levelOne = exhaustion.copy(level = 1)
        assertEquals("a level of one is not shown, as on the chips", "Exhaustion", causeName(levelOne, words))
    }

    @Test
    fun aScreenReaderHearsOneSentence() {
        val mark = ValueMark("attack:item:sword", "toHit", EffectTone.MIXED, listOf(poisoned, exhaustion, sacred))
        assertEquals(
            "Longsword attack roll +10, changed for now by Poisoned: Disadvantage; Exhaustion 2: −4 on the roll, not in the number; Sacred Weapon: +3",
            markSentence("Longsword attack roll", "+10", mark, words),
        )
    }
}
