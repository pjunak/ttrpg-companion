package eu.junak.ttrpg.companion.ui.sheet

import eu.junak.ttrpg.companion.R
import eu.junak.ttrpg.companion.core.model.character.ActiveCondition
import eu.junak.ttrpg.companion.core.model.character.CharacterAnswer
import eu.junak.ttrpg.companion.core.model.character.CharacterSheet
import eu.junak.ttrpg.companion.core.model.character.FeatureSource
import eu.junak.ttrpg.companion.core.model.character.GearItem
import eu.junak.ttrpg.companion.core.model.character.Recharge
import eu.junak.ttrpg.companion.core.model.character.RecordRef
import eu.junak.ttrpg.companion.core.model.character.RulesRecord
import eu.junak.ttrpg.companion.core.model.character.SheetDefences
import eu.junak.ttrpg.companion.core.model.character.SheetFeat
import eu.junak.ttrpg.companion.core.model.character.SheetFeature
import eu.junak.ttrpg.companion.core.model.character.SheetTraining
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * What a tap opens, read from the character service recordings in core-model's
 * `src/test/resources/character`: Bren Ashcroft (the mockup's paladin), Mira
 * Quill (a wizard) and Corin Vale (a warlock). A sheet names its rules records
 * and the screen fetches them, so a detail is asked for with and without one.
 */
class DetailPresentationTest {

    private val placeholder = "Placeholder: compendium text removed."

    private fun sheet(name: String, key: String): CharacterSheet {
        val recording = Json.parseToJsonElement(File("../core-model/src/test/resources/character/$name.json").readText()).jsonObject
        return CharacterSheet.read(CharacterAnswer.parse(recording.getValue("response").jsonObject.getValue("result"), key))
    }

    private val bren by lazy { sheet("sheet-bren-load", "bren-ashcroft") }
    private val mira by lazy { sheet("load-sheet", "mira-quill") }

    private fun open(sheet: CharacterSheet, kind: DetailKind, id: String = "", record: RulesRecord? = null) = detailOf(DetailTarget(kind, id), sheet, record)

    /** The record a row names, without the content hash it was seen at. */
    private fun names(sheet: CharacterSheet, kind: DetailKind, id: String = "") = detailRecord(DetailTarget(kind, id), sheet)?.copy(hash = null)

    private fun plain(text: String) = Word.Plain(text)

    private fun named(id: Int, vararg values: Any) = Word.Named(id, values.toList())

    @Test
    fun aTargetSurvivesBeingSaved() {
        val key = "charge:feat:magic-initiate@background%3Asage:mi-spell"
        assertEquals(DetailTarget(DetailKind.USE, key), DetailTarget.decode(DetailTarget(DetailKind.USE, key).encode()))
        assertEquals(DetailTarget(DetailKind.CONCENTRATION), DetailTarget.decode(DetailTarget(DetailKind.CONCENTRATION).encode()))
        assertEquals("an item may hold the separator", DetailTarget(DetailKind.ITEM, "a|b"), DetailTarget.decode(DetailTarget(DetailKind.ITEM, "a|b").encode()))
        assertNull(DetailTarget.decode("SPELLBOOK|x"))
    }

    @Test
    fun anItemSaysWhatAndWhereItIs() {
        val rope = open(bren, DetailKind.ITEM, "rope")!!
        assertEquals("Hempen Rope (50 ft)", rope.title)
        assertEquals(listOf(named(R.string.detail_kind_gear), plain("Backpack")), rope.line)
        assertNull("the rules text is the record's, which the screen fetches", rope.text)
        assertEquals(RecordRef("gear", "rope"), names(bren, DetailKind.ITEM, "rope"))
        assertNull("a rope is not used from quick use", rope.action)

        assertEquals(listOf(named(R.string.detail_kind_weapon), named(R.string.sheet_main_hand)), open(bren, DetailKind.ITEM, "sword")!!.line)
        assertEquals(listOf(named(R.string.detail_kind_armor), named(R.string.sheet_off_hand)), open(bren, DetailKind.ITEM, "shield")!!.line)
        assertEquals(listOf(named(R.string.detail_kind_armor), named(R.string.sheet_worn)), open(bren, DetailKind.ITEM, "mail")!!.line)
        assertEquals(listOf(named(R.string.detail_kind_weapon), named(R.string.sheet_carried)), open(bren, DetailKind.ITEM, "javelins")!!.line)
        assertNull(open(bren, DetailKind.ITEM, "gone"))
        assertNull(names(bren, DetailKind.ITEM, "gone"))
    }

    @Test
    fun aQuickUseItemCanBeUsedFromItsDetail() {
        val potion = open(mira, DetailKind.ITEM, "potion")!!
        assertEquals(DetailAction.UseItem("potion", usable = true), potion.action)
        assertEquals(RecordRef("magic-item", "potion-of-healing"), names(mira, DetailKind.ITEM, "potion"))
        val record = RulesRecord("magic-item", "potion-of-healing", "Potion of Healing", placeholder)
        assertEquals(placeholder, open(mira, DetailKind.ITEM, "potion", record)!!.text)
        assertEquals("a magic item has neither weight nor cost", emptyList<DetailFact>(), potion.facts)
        val none = mira.copy(gear = mira.gear.copy(quickUse = mira.gear.quickUse.map { it.copy(quantity = 0) }))
        assertEquals(DetailAction.UseItem("potion", usable = false), open(none, DetailKind.ITEM, "potion")!!.action)
    }

    @Test
    fun anItemShowsOnlyTheFactsItsTextLeavesOut() {
        val rope = RulesRecord("gear", "rope", "Rope", "As a Utilize action, you can tie a knot.", weight = "5 lb.", cost = "1 GP")
        val sword = RulesRecord(
            "weapon", "longsword", "Longsword",
            "# Longsword\n\n*Weapon, Martial Melee Weapons*\n\n**Damage:** 1d8 Slashing\n**Weight:** 3 lb.\n**Cost:** 15 GP",
            weight = "3 lb.", cost = "15 GP",
        )
        assertEquals(
            listOf(DetailFact(R.string.detail_weight, listOf(plain("5 lb."))), DetailFact(R.string.detail_cost, listOf(plain("1 GP")))),
            open(bren, DetailKind.ITEM, "rope", rope)!!.facts,
        )
        assertEquals("until the record arrives there is neither", emptyList<DetailFact>(), open(bren, DetailKind.ITEM, "rope")!!.facts)
        val detail = open(bren, DetailKind.ITEM, "sword", sword)!!
        assertEquals("the text states both", emptyList<DetailFact>(), detail.facts)
        assertEquals("*Weapon, Martial Melee Weapons*\n\n**Damage:** 1d8 Slashing  \n**Weight:** 3 lb.  \n**Cost:** 15 GP", detail.text)
        // The record names what a renamed item is.
        assertEquals(
            listOf(named(R.string.detail_kind_gear), plain("Rope"), plain("Backpack")),
            open(bren, DetailKind.ITEM, "rope", rope)!!.line,
        )
    }

    @Test
    fun anItemKeepsThePlayersNotesAndItsAttunement() {
        val ring = GearItem("ring", "Ring of Protection", 1, "equipped", null, RecordRef("magic-item", "ring-of-protection"), attuned = true, notes = "From the crypt.")
        val detail = open(bren.copy(gear = bren.gear.copy(items = bren.gear.items + ring)), DetailKind.ITEM, "ring")!!
        assertEquals(listOf(named(R.string.sheet_attuned)), detail.tags)
        assertEquals("From the crypt.", detail.notes)
        assertEquals(listOf(named(R.string.detail_kind_magic_item), named(R.string.sheet_worn)), detail.line)
        assertNull(open(bren, DetailKind.ITEM, "sword")!!.notes)
        // An item of the player's own, without a rules record, still opens.
        val trinket = GearItem("trinket", "Lucky coin", 1, "stored", null)
        assertEquals(listOf(named(R.string.detail_stored)), open(bren.copy(gear = bren.gear.copy(items = listOf(trinket))), DetailKind.ITEM, "trinket")!!.line)
    }

    @Test
    fun anItemIsCountedWhileTheSheetTakesIt() {
        // The count is shown once: in the stepper, not in the line under the name.
        val rations = open(bren, DetailKind.ITEM, "rations")!!
        assertEquals(DetailCount("rations", 6), rations.count)
        assertEquals(listOf(named(R.string.detail_kind_gear), plain("Backpack")), rations.line)
        // A sheet shown without the current rules only says the count.
        val read = open(sheet("sheet-bren-save-refused", "bren-ashcroft"), DetailKind.ITEM, "rations")!!
        assertNull(read.count)
        assertEquals(listOf(named(R.string.detail_kind_gear), plain("Backpack"), named(R.string.sheet_quantity, 6)), read.line)
    }

    @Test
    fun aRulesTextIsShownWhole() {
        val long = RulesRecord("magic-item", "potion-of-healing", "Potion of Healing", "a".repeat(5000))
        assertEquals(5000, open(mira, DetailKind.ITEM, "potion", long)!!.text!!.length)
    }

    @Test
    fun anAttackListsItsRollsAndTheWeaponsText() {
        val sword = open(bren, DetailKind.ATTACK, "item:sword", RulesRecord("weapon", "longsword", "Longsword", "Sharp."))!!
        assertEquals(RecordRef("weapon", "longsword"), names(bren, DetailKind.ATTACK, "item:sword"))
        // The weapon's own block states the properties and the mastery, so only the character's numbers stay above it.
        val block = RulesRecord("weapon", "longsword", "Longsword", "**Properties:** Versatile(1d10)\n**Mastery:** Sap")
        assertEquals(
            listOf(R.string.detail_versatile, R.string.detail_reach),
            open(bren, DetailKind.ATTACK, "item:sword", block)!!.facts.map { it.label },
        )
        assertEquals("Longsword", sword.title)
        assertEquals(listOf(named(R.string.sheet_to_hit, "+7"), plain("1d8 +4 slashing")), sword.line)
        assertEquals(
            listOf(
                DetailFact(R.string.detail_versatile, listOf(plain("1d10 +4 slashing"))),
                DetailFact(R.string.detail_properties, listOf(plain("Versatile"))),
                DetailFact(R.string.detail_mastery, listOf(plain("Sap"))),
                DetailFact(R.string.detail_reach, listOf(named(R.string.sheet_attack_range, "5"))),
            ),
            sword.facts,
        )
        assertEquals("Sharp.", sword.text)

        val dagger = open(sheet("sheet-corin-load", "corin-vale"), DetailKind.ATTACK, "item:dagger")!!
        assertEquals(
            listOf(
                DetailFact(R.string.detail_properties, listOf(plain("Finesse, Light, Thrown"))),
                // A warlock is not trained in weapon masteries.
                DetailFact(R.string.detail_mastery, listOf(plain("Nick"), named(R.string.detail_mastery_unusable))),
                DetailFact(R.string.detail_thrown_range, listOf(named(R.string.sheet_attack_range, "20/60"))),
                DetailFact(R.string.detail_reach, listOf(named(R.string.sheet_attack_range, "5"))),
            ),
            dagger.facts,
        )
        assertEquals(RecordRef("weapon", "quarterstaff"), names(mira, DetailKind.ATTACK, "item:staff"))

        val unarmed = open(bren, DetailKind.ATTACK, "unarmed")!!
        assertEquals(listOf(named(R.string.sheet_to_hit, "+7"), plain("5 bludgeoning")), unarmed.line)
        assertNull("an unarmed strike has no record", names(bren, DetailKind.ATTACK, "unarmed"))
    }

    @Test
    fun anAttackShowsItsItemsNotesAndTheRecordTheSheetNames() {
        val items = bren.gear.items.map { if (it.id == "sword") it.copy(notes = "Speak “ignis”.") else it }
        val detail = open(bren.copy(gear = bren.gear.copy(items = items)), DetailKind.ATTACK, "item:sword", RulesRecord("magic-item", "flame-tongue", "Flame Tongue", "It burns."))!!
        assertEquals("It burns.", detail.text)
        assertEquals("Speak “ignis”.", detail.notes)
    }

    @Test
    fun aLimitedUseSaysWhenItComesBackAndWhatItsFeatureDoes() {
        val layOnHands = RulesRecord("feature", "paladin-lay-on-hands", "Lay on Hands", "## Lay on Hands\nYour blessed touch heals.")
        val detail = open(bren, DetailKind.USE, "channel-divinity")!!
        assertEquals(listOf(named(R.string.sheet_left, 2, 2)), detail.line)
        assertEquals(
            listOf(
                DetailFact(R.string.detail_recharge, listOf(named(R.string.detail_recharge_short_some, "1"), named(R.string.detail_recharge_long_all))),
                DetailFact(R.string.detail_source, listOf(plain("Paladin 5"))),
            ),
            detail.facts,
        )
        assertNull(detail.text)
        // The sheet names the feature a use belongs to.
        assertEquals(RecordRef("feature", "paladin-channel-divinity"), names(bren, DetailKind.USE, "channel-divinity"))
        assertEquals("Your blessed touch heals.", open(bren, DetailKind.USE, "lay-on-hands", layOnHands)!!.text)
    }

    @Test
    fun aRechargeIsWordedByItsRest() {
        assertEquals(
            listOf(named(R.string.detail_recharge_short_all), named(R.string.sheet_long_rest), named(R.string.sheet_short_rest)),
            rechargeWords(listOf(Recharge("short", "full"), Recharge("long", null), Recharge("short", "halfLevel"))),
        )
        assertEquals(
            listOf(named(R.string.detail_recharge_dawn_all), named(R.string.detail_recharge_dawn_some, "1d6+1"), named(R.string.detail_recharge_dawn), plain("Dusk")),
            rechargeWords(listOf(Recharge("dawn", "full"), Recharge("dawn", "1d6+1"), Recharge("dawn", null), Recharge("dusk", "full"))),
        )
    }

    @Test
    fun aSwitchShowsItsFeature() {
        val record = RulesRecord("feature", "oath-of-devotion-sacred-weapon", "Sacred Weapon", excerpt = "Imbue a weapon.")
        val key = bren.combat.toggles.single().key
        assertEquals(RecordRef("feature", "oath-of-devotion-sacred-weapon"), names(bren, DetailKind.TOGGLE, key))
        val detail = open(bren, DetailKind.TOGGLE, key, record)!!
        assertEquals("Sacred Weapon", detail.title)
        assertEquals(listOf(plain("Oath of Devotion 3")), detail.line)
        assertEquals(listOf(DetailFact(R.string.detail_spends, listOf(plain("Channel Divinity")))), detail.facts)
        assertEquals("without a rules text, the rules data's short wording", "Imbue a weapon.", detail.text)
        assertEquals(emptyList<Word>(), detail.tags)
        val on = bren.copy(combat = bren.combat.copy(toggles = bren.combat.toggles.map { it.copy(active = true) }))
        assertEquals(listOf(named(R.string.detail_switched_on)), open(on, DetailKind.TOGGLE, key)!!.tags)
    }

    @Test
    fun aConditionSaysWhatItDoesAndCanBeEnded() {
        val poisoned = open(bren, DetailKind.CONDITION, "poisoned")!!
        assertEquals("Poisoned", poisoned.title)
        assertEquals(listOf(named(R.string.detail_condition)), poisoned.line)
        assertEquals(placeholder, poisoned.text)
        assertEquals(DetailAction.EndCondition("poisoned"), poisoned.action)
        assertNull("what a condition does is part of the sheet", names(bren, DetailKind.CONDITION, "poisoned"))

        val exhausted = conditionDetail(ActiveCondition("exhaustion", "Exhaustion", 2, active = false, summary = "# Exhaustion\nIt is cumulative."))
        assertEquals(listOf(named(R.string.detail_condition), named(R.string.sheet_condition_level_option, 2)), exhausted.line)
        assertEquals(listOf(named(R.string.detail_condition_inactive)), exhausted.tags)
        assertEquals("It is cumulative.", exhausted.text)
        assertNull("it ended elsewhere", open(bren, DetailKind.CONDITION, "charmed"))
    }

    @Test
    fun concentrationShowsItsSpell() {
        assertEquals(RecordRef("spell", "bless"), names(bren, DetailKind.CONCENTRATION))
        val bless = open(bren, DetailKind.CONCENTRATION, record = RulesRecord("spell", "bless", "Bless", placeholder))!!
        assertEquals("Bless", bless.title)
        assertEquals(listOf(named(R.string.detail_concentration)), bless.line)
        assertEquals("the text states the range and duration", emptyList<DetailFact>(), bless.facts)
        assertEquals(placeholder, bless.text)
        assertEquals(
            "until the text arrives",
            listOf(
                DetailFact(R.string.detail_range, listOf(plain("30 feet"))),
                DetailFact(R.string.detail_duration, listOf(plain("Concentration, up to 1 minute"))),
            ),
            open(bren, DetailKind.CONCENTRATION)!!.facts,
        )
        assertEquals(DetailAction.EndConcentration, bless.action)
        assertNull(open(mira, DetailKind.CONCENTRATION))
    }

    @Test
    fun featuresFeatsSpeciesAndBackgroundOpenTheirRecords() {
        val savant = open(mira, DetailKind.FEATURE, "evoker-evocation-savant", RulesRecord("feature", "evoker-evocation-savant", "Evocation Savant", placeholder))!!
        assertEquals("Evocation Savant", savant.title)
        assertEquals(listOf(plain("Evoker 3")), savant.line)
        assertEquals(placeholder, savant.text)
        assertEquals(RecordRef("feature", "evoker-evocation-savant"), names(mira, DetailKind.FEATURE, "evoker-evocation-savant"))
        assertEquals("the chosen subclass opens its own record", RecordRef("subclass", "evoker"), names(mira, DetailKind.FEATURE, "evoker"))

        val initiate = open(mira, DetailKind.FEAT, "magic-initiate")!!
        assertEquals(listOf(named(R.string.detail_feat)), initiate.line)
        assertEquals(RecordRef("feat", "magic-initiate"), names(mira, DetailKind.FEAT, "magic-initiate"))
        val twice = mira.copy(feats = listOf(SheetFeat("magic-initiate", "Magic Initiate", 2)))
        assertEquals(listOf(named(R.string.detail_feat), named(R.string.sheet_quantity, 2)), open(twice, DetailKind.FEAT, "magic-initiate")!!.line)

        assertEquals("Elf", open(mira, DetailKind.SPECIES)!!.title)
        assertEquals(RecordRef("species", "elf"), names(mira, DetailKind.SPECIES))
        assertEquals(listOf(named(R.string.sheet_background)), open(mira, DetailKind.BACKGROUND)!!.line)
        assertEquals(RecordRef("background", "sage"), names(mira, DetailKind.BACKGROUND))
        // Without a record there is nothing to open, so the row is not a button.
        assertNull(names(mira.copy(identity = mira.identity.copy(speciesRecord = null)), DetailKind.SPECIES))
        // A feature without one still opens, with its source.
        val plainFeature = SheetFeature("x", "Mystery", FeatureSource("class", "wizard", "Wizard", 2))
        assertEquals(Detail("Mystery", line = listOf(plain("Wizard 2"))), open(mira.copy(features = listOf(plainFeature)), DetailKind.FEATURE, "x"))
    }

    @Test
    fun rulesTextDropsAHeadingThatRepeatsTheName() {
        assertEquals("Heals.", rulesText("# Cure Wounds\n\nHeals.", "cure wounds"))
        assertEquals("# Other\n\nHeals.", rulesText("# Other\n\nHeals.", "Cure Wounds"))
        assertNull(recordText(RulesRecord("spell", "x", "X", "# X")))
        assertNull(recordText(null))
    }

    @Test
    fun trainingAndDefencesAreNamed() {
        assertEquals(
            listOf(NamedList(R.string.sheet_training_weapons, "Simple"), NamedList(R.string.sheet_training_tools, "Calligraphers supplies")),
            trainingRows(mira),
        )
        assertEquals(
            listOf(
                NamedList(R.string.sheet_training_armor, "Light, Medium, Heavy, Shield"),
                NamedList(R.string.sheet_training_weapons, "Simple, Martial"),
                NamedList(R.string.sheet_training_tools, "Playing cards"),
            ),
            trainingRows(bren),
        )
        assertEquals(
            listOf(
                NamedList(R.string.sheet_training_weapons, "Simple, Long Hook"),
                NamedList(R.string.sheet_training_tools, "Painter's Brushes, Unknown kit"),
            ),
            trainingRows(
                bren.copy(
                    training = SheetTraining(
                        weapons = listOf("simple", "long-hook"),
                        tools = listOf("brush-set", "unknown-kit"),
                        names = mapOf("long-hook" to "Long Hook", "brush-set" to "Painter's Brushes"),
                    ),
                ),
            ),
        )
        assertEquals(emptyList<NamedList>(), trainingRows(bren.copy(training = SheetTraining())))

        assertEquals(emptyList<NamedList>(), defenceRows(bren))
        val warded = bren.copy(defences = SheetDefences(resistances = listOf("fire", "cold"), conditionImmunities = listOf("frightened", "devils-dread")))
        assertEquals(
            listOf(
                NamedList(R.string.sheet_resistances, "Fire, Cold"),
                // A condition takes the rules' name; one the rules do not offer is read from its ID.
                NamedList(R.string.sheet_condition_immunities, "Frightened, Devils dread"),
            ),
            defenceRows(warded),
        )
    }

    @Test
    fun aValueIsStatedOnlyAsWholeWords() {
        assertTrue(states("**Weight:** 3 lb.\n**Cost:** 15 GP", "3 lb."))
        assertTrue(states("mastery: sap", "Sap"))
        assertTrue("55 lb. does not state 5 lb.", !states("**Weight:** 55 lb.", "5 lb."))
        assertTrue("disappear does not state Sap", !states("They disappear.", "Sap"))
        assertTrue(!states(null, "Sap") && !states("anything", ""))
    }

    @Test
    fun aSpellsLineLeavesOutWhatItsTextStates() {
        val bless = bren.spells.spells.first { it.ref == "bless" }
        assertEquals("all of it until the text arrives", listOf("Enchantment", "V, S, M ($placeholder)"), spellExtras(bless, "Ritual", null))
        val text = "*Level 1 Enchantment*\n**Components:** V, S, M (a Holy Symbol)\nYou bless."
        assertEquals(listOf("Ritual"), spellExtras(bless.copy(ritual = true), "Ritual", text))
        assertEquals(emptyList<String>(), spellExtras(bless.copy(ritual = true), "Ritual", "$text It is a ritual."))
    }

    @Test
    fun aSpellsComponentsNameTheMaterial() {
        val bless = bren.spells.spells.first { it.ref == "bless" }
        assertEquals("V, S, M ($placeholder)", spellComponents(bless))
        assertEquals("V, S", spellComponents(bless.copy(components = listOf("V", "S"), material = null)))
        assertNull(spellComponents(bless.copy(components = emptyList())))
    }
}
