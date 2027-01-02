package eu.junak.ttrpg.companion.core.model.character

import eu.junak.ttrpg.companion.core.model.HostFormatException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The sheet read from recorded play views: Bren Ashcroft (the mockup's
 * paladin), Corin Vale (a warlock with pact slots) and Mira Quill (a wizard).
 */
class CharacterSheetTest {

    private val placeholder = "Placeholder: compendium text removed."

    private fun answer(name: String) = Recordings.read(name).answer()

    private fun sheet(name: String) = CharacterSheet.read(answer(name))

    private val bren by lazy { sheet("sheet-bren-load") }
    private val mira by lazy { sheet("load-sheet") }
    private val corin by lazy { sheet("sheet-corin-load") }

    /** Channel Divinity gives one use back on a short rest and all on a long one. */
    private val channelRecharge = listOf(Recharge("short", "1"), Recharge("long", "full"))
    private val paladin = FeatureSource("class", "paladin", "Paladin", 5)

    /** The hash is the rules data's; the tests only need it to be there. */
    private fun RecordRef?.plain() = this?.copy(hash = null)

    @Test
    fun theHeaderShowsBrenAsTheMockupDoes() {
        val header = bren.header
        assertEquals(
            SheetHeader(
                species = "Human",
                classes = listOf(ClassLevel("paladin", "Paladin", 5, "oath-of-devotion", "Oath of Devotion")),
                hitPoints = 31,
                maxHitPoints = 44,
                temporaryHitPoints = 0,
                armorClass = 19,
                speed = 30,
                initiative = 3,
                inspiration = true,
                concentration = Concentration("bless", "Bless", RecordRef("spell", "bless")),
                conditions = listOf(ActiveCondition("poisoned", "Poisoned", 1, active = true, summary = placeholder)),
            ),
            header.copy(concentration = header.concentration!!.copy(record = header.concentration.record.plain())),
        )
        assertTrue("records carry the hash the sheet saw them at", header.concentration.record!!.hash!!.length == 64)
    }

    @Test
    fun combatHasAttacksLimitedUsesTogglesAndHitDice() {
        val combat = bren.combat
        assertEquals(
            listOf(
                Attack("Unarmed Strike", 7, "5", "bludgeoning", null, emptyList(), null, false, null, 5, null, key = "unarmed"),
                Attack("Longsword", 7, "1d8 +4", "slashing", "1d10 +4", listOf("versatile"), "Sap", true, null, 5, "sword", record = RecordRef("weapon", "longsword")),
            ),
            combat.attacks.map { it.copy(record = it.record.plain()) },
        )
        // Poisoned puts every attack roll at Disadvantage; it is the sheet's net mark.
        assertEquals(RollMark.DISADVANTAGE, combat.attackRoll)
        assertNull(mira.combat.attackRoll)
        assertEquals(
            listOf(
                LimitedUse(
                    "lay-on-hands", "Lay on Hands", "pool", ResourceKind.POOL, 25, 25, 0, listOf(Recharge("long", "full")), paladin,
                    featureId = "paladin-lay-on-hands", record = RecordRef("feature", "paladin-lay-on-hands"),
                ),
                LimitedUse(
                    "channel-divinity", "Channel Divinity", "pool", ResourceKind.POOL, 2, 2, 0, channelRecharge, paladin,
                    featureId = "paladin-channel-divinity", record = RecordRef("feature", "paladin-channel-divinity"),
                ),
            ),
            combat.limitedUses.map { it.copy(record = it.record.plain()) },
        )
        assertEquals(
            listOf(
                FeatureToggle(
                    "feature:oath-of-devotion-sacred-weapon:sacred-weapon", "Sacred Weapon", active = false, available = true, resourceKey = "channel-divinity",
                    source = FeatureSource("feature", "oath-of-devotion-sacred-weapon", "Sacred Weapon", 5),
                    featureId = "oath-of-devotion-sacred-weapon", record = RecordRef("feature", "oath-of-devotion-sacred-weapon"),
                ),
            ),
            combat.toggles.map { it.copy(record = it.record.plain()) },
        )
        assertEquals(listOf(HitDice("hit-dice-d10", "d10", 5, 4, 1)), combat.hitDice)
    }

    @Test
    fun aToggledFeatureIsActiveAndSpendsItsUse() {
        val on = sheet("sheet-bren-save-toggle-on").combat
        assertTrue(on.toggles.single().active)
        assertEquals(1 to 1, on.limitedUses[1].let { it.left to it.spent })
    }

    @Test
    fun abilitiesSkillsAndSenses() {
        val abilities = bren.abilities
        assertEquals(listOf("STR", "DEX", "CON", "INT", "WIS", "CHA"), abilities.abilities.map { it.id })
        assertEquals(Ability.entries, abilities.abilities.map { it.ability })
        assertEquals(4, abilities.abilities.first().modifier)
        assertEquals(18, abilities.skills.size)
        assertTrue(abilities.skills.all { it.skill != null })
        assertEquals(3, abilities.proficiencyBonus)
        assertEquals(11, abilities.passivePerception)
        // Heavy armour puts Stealth at Disadvantage; proficiency is the sheet's word.
        assertEquals(RollMark.DISADVANTAGE, abilities.skills.first { it.id == "stealth" }.roll)
        assertTrue(abilities.skills.any { it.proficiency == Proficiency.PROFICIENT })
        assertTrue(mira.abilities.skills.any { it.proficiency == Proficiency.EXPERTISE })
        assertEquals(emptyList<Sense>(), abilities.senses)
        assertEquals(listOf(Sense("darkvision", 60)), mira.abilities.senses)
    }

    @Test
    fun spellsListEveryWayTheServiceOffers() {
        val spells = bren.spells
        assertEquals(listOf(SpellCaster("paladin", "Paladin", 5, 13, 5, 6, 6)), spells.casters)
        assertEquals(listOf(SpellSlot("slot-1", 1, 4, 3, false), SpellSlot("slot-2", 2, 2, 2, false)), spells.slots)
        assertEquals(
            listOf(
                "Bless", "Command", "Cure Wounds", "Divine Smite", "Heroism", "Protection from Evil and Good", "Shield of Faith",
                "Aid", "Find Steed", "Zone of Truth",
            ),
            spells.spells.map { it.name },
        )
        val bless = spells.spells.first { it.ref == "bless" }
        assertEquals(
            CastableSpell(
                ref = "bless", name = "Bless", level = 1, castingTime = "Action", range = "30 feet",
                duration = "Concentration, up to 1 minute", school = "Enchantment", concentration = true, ritual = false,
                options = listOf(
                    CastOption(CastKind.SLOT, PlayChange.CastSpell("paladin", "bless", "slot-1"), "slot-1", 1, 3),
                    CastOption(CastKind.SLOT, PlayChange.CastSpell("paladin", "bless", "slot-2"), "slot-2", 2, 2),
                ),
                components = listOf("V", "S", "M"), material = placeholder, record = RecordRef("spell", "bless"),
            ),
            bless.copy(record = bless.record.plain()),
        )
        // A free cast comes first and counts what is left of it; the class's slot follows once.
        val steed = spells.spells.first { it.ref == "find-steed" }
        val charge = "charge:feature:paladin-faithful-steed:find-steed"
        assertEquals(
            listOf(
                CastOption(CastKind.FREE, PlayChange.CastGrantedSpell("feature:paladin-faithful-steed:find-steed", charge), charge, null, 1),
                CastOption(CastKind.SLOT, PlayChange.CastSpell("paladin", "find-steed", "slot-2"), "slot-2", 2, 2),
            ),
            steed.options,
        )
        // Once the free cast is spent it stays listed, unavailable.
        val spent = sheet("sheet-bren-save-cast-granted").spells.spells.first { it.ref == "find-steed" }.options.first()
        assertEquals(CastKind.FREE to false, spent.kind to spent.available)
        assertEquals(0, spent.left)
    }

    @Test
    fun ritualsPactSlotsCantripsAndAtWillCasts() {
        val detect = mira.spells.spells.first { it.ref == "detect-magic" }
        assertEquals(listOf(CastKind.FREE, CastKind.SLOT, CastKind.SLOT, CastKind.SLOT, CastKind.RITUAL), detect.options.map { it.kind })
        assertEquals(PlayChange.CastRitual("wizard", "detect-magic"), detect.options.last().change)
        assertEquals(listOf(1, 2, 3), detect.options.filter { it.kind == CastKind.SLOT }.map { it.level })
        // A spell in the spellbook that is not prepared can only be cast as a ritual.
        val familiar = mira.spells.spells.first { it.ref == "find-familiar" }
        assertEquals(listOf(CastKind.RITUAL), familiar.options.map { it.kind })
        assertTrue(familiar.ritual)

        assertEquals(listOf(SpellSlot("pact-slot", 1, 2, 2, pact = true)), corin.spells.slots)
        val byName = corin.spells.spells.associateBy { it.name }
        assertEquals(listOf(CastOption(CastKind.NO_SLOT, PlayChange.CastSpell("warlock", "eldritch-blast", ""))), byName.getValue("Eldritch Blast").options)
        assertEquals(0, byName.getValue("Eldritch Blast").level)
        assertEquals(listOf(CastKind.AT_WILL, CastKind.PACT_SLOT), byName.getValue("Mage Armor").options.map { it.kind })
        assertEquals(PlayChange.CastSpell("warlock", "hex", "pact-slot"), byName.getValue("Hex").options.single().change)
        assertEquals(CastKind.PACT_SLOT, byName.getValue("Hex").options.single().kind)
        // Corin's dagger can be thrown; a warlock cannot use its mastery.
        val dagger = corin.combat.attacks.first { it.itemId == "dagger" }
        assertEquals(AttackRange(20, 60, true), dagger.range)
        assertEquals("Nick" to false, dagger.mastery to dagger.masteryActive)
    }

    @Test
    fun gearHasQuickUseHandsCoinsWeightAndItems() {
        val gear = bren.gear
        assertEquals(listOf(QuickUseItem("potions", "Potion of Healing", 2, true, "carried", "Belt pouch")), gear.quickUse)
        assertEquals(HeldItem("sword", "Longsword", true), gear.mainHand)
        assertEquals(HeldItem("shield", "Shield", true), gear.offHand)
        // The sheet takes a change of every coin, also of one the character has none of.
        assertEquals(
            listOf(Coins("pp", 2, true), Coins("gp", 87, true), Coins("ep", 0, true), Coins("sp", 30, true), Coins("cp", 12, true)),
            gear.coins,
        )
        assertEquals(97.62, gear.carriedPounds!!, 0.001)
        assertEquals(270.0, gear.capacityPounds!!, 0.001)
        assertEquals(Attunement(count = 0, limit = 3), gear.attunement)
        val rations = gear.items.first { it.id == "rations" }
        assertEquals(
            GearItem("rations", "Rations", 6, "carried", "Backpack", RecordRef("gear", "rations"), canCount = true),
            rations.copy(reference = rations.reference.plain()),
        )
        assertEquals(RecordRef("weapon", "javelin"), gear.items.first { it.id == "javelins" }.reference.plain())
        assertNull(gear.items.first { it.id == "javelins" }.container)
        assertNull(corin.gear.offHand)
        // An item's notes and attunement are the player's own.
        val result = Recordings.read("sheet-bren-load").result.jsonObject
        val noted = edited(result) { entry ->
            if (id(entry) != "item:sword") {
                entry
            } else {
                entry + ("item" to JsonObject(entry.getValue("item").jsonObject + mapOf("attuned" to JsonPrimitive(true), "notes" to JsonPrimitive(" Found in the crypt. "))))
            }
        }
        val sword = CharacterSheet.read(noted).gear.items.first { it.id == "sword" }
        assertEquals(true to "Found in the crypt.", sword.attuned to sword.notes)
    }

    @Test
    fun identityFeaturesFeatsTrainingAndDefences() {
        val identity = mira.identity
        assertEquals(
            SheetIdentity("Medium", "Sage", emptyList(), "elf", "sage", RecordRef("species", "elf"), RecordRef("background", "sage")),
            identity.copy(speciesRecord = identity.speciesRecord.plain(), backgroundRecord = identity.backgroundRecord.plain()),
        )
        val first = bren.features.first()
        assertEquals(
            SheetFeature("paladin-lay-on-hands", "Lay on Hands", FeatureSource("class", "paladin", "Paladin", 1), "feature", RecordRef("feature", "paladin-lay-on-hands")),
            first.copy(record = first.record.plain()),
        )
        assertEquals(FeatureSource("subclass", "oath-of-devotion", "Oath of Devotion", 3), bren.features.last().source)
        // A chosen subclass is a feature whose record is the subclass.
        assertEquals("subclass", bren.features.first { it.id == "oath-of-devotion" }.kind)
        assertTrue(bren.features.all { it.record != null })
        assertEquals(listOf("savage-attacker", "defense", "alert"), bren.feats.map { it.id })
        assertEquals(SheetFeat("alert", "Alert", 1, RecordRef("feat", "alert")), bren.feats.last().let { it.copy(record = it.record.plain()) })
        assertEquals(SheetTraining(listOf("light", "medium", "heavy", "shield"), listOf("simple", "martial"), listOf("playing-cards")), bren.training)
        assertEquals(SheetTraining(emptyList(), listOf("simple"), listOf("calligraphers-supplies")), mira.training)
        assertEquals(SheetDefences(), bren.defences)
        val result = Recordings.read("sheet-bren-load").result.jsonObject
        val view = result.getValue("view").jsonObject
        val warded = JsonObject(view + ("defences" to json("""{"resistances":["fire"],"damageImmunities":[],"conditionImmunities":["frightened"]}""")))
        assertEquals(
            SheetDefences(resistances = listOf("fire"), conditionImmunities = listOf("frightened")),
            CharacterSheet.read(CharacterAnswer.parse(JsonObject(result + ("view" to warded)), "bren-ashcroft")).defences,
        )
    }

    @Test
    fun trainingTakesTheRulesNamesWhenTheServiceGivesThem() {
        val result = Recordings.read("sheet-bren-load").result.jsonObject
        val view = result.getValue("view").jsonObject
        fun read(names: String) = CharacterSheet.read(
            CharacterAnswer.parse(
                JsonObject(result + ("view" to JsonObject(view + ("training" to json("""{"armor":[],"weapons":[],"tools":["brush-set"],"names":$names}"""))))),
                "bren-ashcroft",
            ),
        ).training
        assertEquals(SheetTraining(tools = listOf("brush-set"), names = mapOf("brush-set" to "Painter's Brushes")), read("""{"brush-set":"Painter's Brushes"}"""))
        assertThrows(HostFormatException::class.java) { read("""{"brush-set":4}""") }
    }

    @Test
    fun conditionOptionsComeFromTheCurrentRules() {
        assertEquals(15, bren.conditionOptions.size)
        assertEquals(ConditionOption("blinded", "Blinded", 1, true, placeholder), bren.conditionOptions.first())
        assertEquals(6, bren.conditionOptions.first { it.id == "exhaustion" }.maximumLevel)
    }

    @Test
    fun anAnswerWithoutTheCurrentRulesShowsTheSavedSheetAndBorrowsTheLastOptions() {
        val refused = answer("sheet-bren-save-refused")
        assertNull(refused.play)
        val alone = CharacterSheet.read(refused)
        assertTrue(alone.spells.spells.isEmpty() && alone.conditionOptions.isEmpty() && alone.marks.isEmpty())
        // The saved rows are all there: slots, uses and hit dice as they were saved.
        val before = sheet("sheet-bren-save-cast-granted")
        assertEquals(before.header, alone.header)
        assertEquals(before.spells.slots, alone.spells.slots)
        assertEquals(before.combat.limitedUses, alone.combat.limitedUses)
        assertEquals(before.gear.items.map { it.copy(canCount = false) }, alone.gear.items)
        // Nothing can be switched, used, counted or paid from a sheet shown without the rules.
        assertTrue(alone.combat.toggles.none { it.available } && alone.gear.quickUse.none { it.available })
        assertTrue(alone.gear.items.none { it.canCount } && alone.gear.coins.none { it.canChange })

        val lent = CharacterSheet.read(refused, answer("sheet-bren-save-cast-granted").play)
        assertEquals(before.spells, lent.spells)
        assertEquals(before.conditionOptions, lent.conditionOptions)
        assertTrue("a lent view's marks are of another moment", lent.marks.isEmpty())
    }

    @Test
    fun marksNameTheRowAndTheValueTheyChange() {
        val marks = sheet("sheet-bren-marks").marks
        assertEquals(36, marks.size)
        assertEquals(
            ValueMark(null, "speed", EffectTone.PENALTY, listOf(
                EffectCause(CauseKind.CONDITION, "exhaustion", "Exhaustion", "Exhaustion", 2, EffectTone.PENALTY, listOf(EffectChange(ChangeKind.ADD, -10, true))),
            )),
            marks.single { it.entry == null && it.value == "speed" },
        )
        val sword = marks.single { it.entry == "attack:item:sword" && it.value == "toHit" }
        assertEquals(EffectTone.MIXED, sword.tone)
        assertEquals(listOf(CauseKind.CONDITION, CauseKind.CONDITION, CauseKind.ACTIVE_FEATURE), sword.causes.map { it.kind })
        assertEquals(EffectChange(ChangeKind.ADD, -4, false), sword.causes.single { it.id == "exhaustion" }.changes.single())
        assertEquals(CauseKind.TIMED_GRANT, marks.single { it.entry == null && it.value == "armorClass" }.causes.single().kind)
        assertTrue(marks.any { it.entry == "ability:STR" && it.value == "modifier" })
        assertTrue(marks.any { it.entry == "caster:paladin" && it.value == "spellAttack" })
        assertEquals(emptyList<ValueMark>(), mira.marks)
        // The phone's copy keeps the answer with its view, so a copy shown offline keeps its marks.
        val answer = answer("sheet-bren-marks")
        assertEquals(marks, CharacterSheet.read(CharacterAnswer.parse(answer.toJson(), answer.key)).marks)
    }

    @Test
    fun aMarkThisAppCannotReadIsSkipped() {
        fun mark(tone: String, kind: String, change: String) = Json.parseToJsonElement(
            """{"value":"speed","tone":"$tone","causes":[{"kind":"$kind","id":"a","name":"A","tone":"penalty","changes":[{"kind":"$change","value":-5,"included":true}]}]}""",
        )
        val marks = JsonArray(listOf(
            mark("penalty", "condition", "add"),
            mark("radiant", "condition", "add"),
            mark("penalty", "weather", "add"),
            mark("penalty", "condition", "halve"),
            JsonPrimitive("broken"),
            json("""{"value":"speed","tone":"penalty","causes":[]}"""),
        ))
        assertEquals(
            listOf(ValueMark("attack:unarmed", "speed", EffectTone.PENALTY, listOf(
                EffectCause(CauseKind.CONDITION, "a", "A", null, null, EffectTone.PENALTY, listOf(EffectChange(ChangeKind.ADD, -5, true))),
            ))),
            TemporaryEffects.marks("attack:unarmed", marks),
        )
        assertEquals(emptyList<ValueMark>(), TemporaryEffects.marks(null, null))
    }

    @Test
    fun netRollMarksAreReadSeparatelyForInitiativeChecksSavesAndSkills() {
        val result = Recordings.read("sheet-bren-load").result.jsonObject
        val view = result.getValue("view").jsonObject
        val vitals = JsonObject(view.getValue("vitals").jsonObject + ("initiativeRoll" to JsonPrimitive("disadvantage")))
        val entries = JsonArray(listOf(
            json("""{"id":"ability:DEX","kind":"ability","name":"DEX","ability":{"checkRoll":"disadvantage","saveRoll":"advantage"}}"""),
            json("""{"id":"skill:perception","kind":"skill","name":"Perception","skill":{"roll":"advantage"}}"""),
            json("""{"id":"skill:stealth","kind":"skill","name":"Stealth","skill":{"roll":"unknown"}}"""),
        ))
        val changed = JsonObject(result + ("view" to JsonObject(view + mapOf("vitals" to vitals, "entries" to entries))))
        val read = CharacterSheet.read(CharacterAnswer.parse(changed, "bren-ashcroft"))
        assertEquals(RollMark.DISADVANTAGE, read.header.initiativeRoll)
        assertEquals(RollMark.DISADVANTAGE, read.abilities.abilities.single().checkRoll)
        assertEquals(RollMark.ADVANTAGE, read.abilities.abilities.single().saveRoll)
        assertEquals(RollMark.ADVANTAGE, read.abilities.skills.first().roll)
        assertNull(read.abilities.skills.last().roll)
    }

    @Test
    fun unknownRowsAndIdsAreKeptOrSkippedNotFatal() {
        val result = Recordings.read("sheet-bren-load").result.jsonObject
        val view = result.getValue("view").jsonObject
        val entries = view.getValue("entries") as JsonArray
        val more = JsonArray(
            entries + listOf(
                json("""{"id":"mount:steed","kind":"mount","name":"Steed","mount":{"speed":60}}"""),
                json("""{"id":"ability:LCK","kind":"ability","name":"LCK","ability":{"score":11,"modifier":0,"save":0,"saveProficient":false}}"""),
                json("""{"id":"skill:astrology","kind":"skill","name":"astrology","skill":{"ability":"INT","bonus":-1,"training":"none","glow":true}}"""),
                json("""{"id":"use:rage","kind":"use","name":"Rage","use":{"resource":"fury","maximum":3,"left":3,"spent":0,"recharge":[{"on":"long","amount":{"abilityMod":"CHA"}},{"on":"dawn","amount":"halfLevel"}],"source":{"type":"class"}}}"""),
            ),
        )
        val changed = JsonObject(result + ("view" to JsonObject(view + mapOf("entries" to more, "newPart" to JsonPrimitive(1)))))
        val read = CharacterSheet.read(CharacterAnswer.parse(changed, "bren-ashcroft"))
        assertEquals(AbilityRow("LCK", null, 11, 0, 0, false), read.abilities.abilities.last())
        assertEquals(SkillRow("astrology", null, "INT", -1, Proficiency.NONE), read.abilities.skills.last())
        // A use of a kind the app does not know stays a limited use; a recharge the rules work out another way has no amount.
        assertEquals(
            LimitedUse("rage", "Rage", "fury", null, 3, 3, 0, listOf(Recharge("long", null), Recharge("dawn", "halfLevel")), FeatureSource("class", null, null, null)),
            read.combat.limitedUses.last(),
        )
        assertEquals(bren.combat.attacks, read.combat.attacks)
    }

    @Test
    fun anItemsSpellNamesItsChargesLevelAndSaveDc() {
        val result = Recordings.read("sheet-bren-load").result.jsonObject
        val view = result.getValue("view").jsonObject
        val entries = view.getValue("entries") as JsonArray
        val more = JsonArray(
            entries + listOf(
                json("""{"id":"use:item:wand:charges","kind":"use","name":"Charges","use":{"resource":"pool","maximum":7,"left":5,"spent":2,"recharge":[{"on":"dawn","amount":{"roll":"1d6+1"}}],"source":{"type":"item","name":"Wand of Fireballs"}}}"""),
                json("""{"id":"spell:fireball","kind":"spell","name":"Fireball","spell":{"level":3},"commands":[{"operation":"cast-granted-spell","key":"item:wand:fireball@5","slot":"item:wand:charges","way":"free","spends":"use:item:wand:charges","cost":3,"item":"Wand of Fireballs","castLevel":5,"saveDC":15,"available":true}]}"""),
            ),
        )
        val changed = JsonObject(result + ("view" to JsonObject(view + ("entries" to more))))
        val read = CharacterSheet.read(CharacterAnswer.parse(changed, "bren-ashcroft"))
        assertEquals(listOf(Recharge("dawn", "1d6+1")), read.combat.limitedUses.last().recharge)
        assertEquals(
            listOf(
                CastOption(
                    CastKind.FREE, PlayChange.CastGrantedSpell("item:wand:fireball@5", "item:wand:charges"), "item:wand:charges", null, 5,
                    item = "Wand of Fireballs", cost = 3, castLevel = 5, saveDc = 15,
                ),
            ),
            read.spells.spells.last().options,
        )
    }

    @Test
    fun absentPartsAreEmpty() {
        val result = Recordings.read("sheet-bren-load").result.jsonObject
        val view = result.getValue("view").jsonObject
        val bare = JsonObject(view - setOf("gear", "training", "defences", "identity", "conditionOptions") + ("entries" to JsonArray(emptyList())))
        val read = CharacterSheet.read(CharacterAnswer.parse(JsonObject(result + ("view" to bare)), "bren-ashcroft"))
        assertTrue(read.combat.attacks.isEmpty() && read.combat.limitedUses.isEmpty() && read.combat.hitDice.isEmpty() && read.combat.toggles.isEmpty())
        assertTrue(read.spells.casters.isEmpty() && read.spells.slots.isEmpty() && read.features.isEmpty() && read.gear.quickUse.isEmpty())
        assertNull(read.header.concentration)
        assertNull(read.gear.carriedPounds)
        assertNull(read.gear.attunement)
        assertEquals(SheetIdentity(null, null, emptyList()), read.identity)
        assertEquals(31, read.header.hitPoints)
    }

    @Test
    fun aPartOfTheWrongShapeIsAFormatError() {
        val result = Recordings.read("sheet-bren-load").result.jsonObject
        val view = result.getValue("view").jsonObject
        fun read(changed: Map<String, JsonElement>) = CharacterSheet.read(CharacterAnswer.parse(JsonObject(result + ("view" to JsonObject(changed))), "bren-ashcroft"))
        val broken = listOf(
            view + ("entries" to JsonObject(emptyMap())),
            view - "vitals",
            view + ("vitals" to JsonObject(view.getValue("vitals").jsonObject + ("hitPoints" to JsonPrimitive("31")))),
            view + ("entries" to JsonArray(listOf(json("""{"kind":"attack","name":"X","attack":{}}""")))),
            view + ("entries" to JsonArray(listOf(json("""{"id":"use:x","kind":"use","name":"X","use":{"resource":"pool","maximum":"2","left":2}}""")))),
            view + ("entries" to JsonArray(listOf(json("""{"id":"use:x","kind":"use","name":"X"}""")))),
            view + ("entries" to JsonArray(listOf(json("""{"id":"item:x","kind":"item","name":"X","item":{"quantity":1,"location":"carried"},"record":{"kind":"gear"}}""")))),
        )
        for (changed in broken) assertThrows(HostFormatException::class.java) { read(changed) }
    }

    /** Every member the reader takes from a play answer is declared in the pinned response schema. */
    @Test
    fun theReaderTakesOnlyDeclaredMembers() {
        val schema = Recordings.responseSchema()
        val defs = schema.getValue("\$defs").jsonObject
        assertTrue(schema.getValue("properties").jsonObject.keys.containsAll(listOf("contractVersion", "status", "message", "key", "revision", "role", "rulesChanged", "view", "inputs")))
        val read = mapOf(
            "View" to listOf("contractVersion", "playable", "ready", "identity", "vitals", "gear", "training", "defences", "entries", "conditionOptions"),
            "ViewEntry" to listOf(
                "id", "kind", "name", "record", "links", "marks", "commands", "ability", "skill", "sense", "attack", "use", "slot", "hitDice", "switch",
                "concentration", "condition", "caster", "spell", "item", "feature", "feat", "coin",
            ),
            "ViewRecord" to listOf("kind", "id", "hash"),
            "ViewMark" to listOf("value", "tone", "causes"),
            "ViewCommand" to listOf("operation", "key", "classId", "ref", "slot", "way", "spends", "available"),
            "ViewIdentity" to listOf("species", "background", "size", "classes", "languages"),
            "ViewNamed" to listOf("id", "name", "record"),
            "ViewClass" to listOf("classId", "name", "level", "subclass"),
            "ViewVitals" to listOf("hitPoints", "maxHitPoints", "temporaryHitPoints", "armorClass", "speed", "initiative", "proficiencyBonus", "passivePerception", "inspiration", "marks"),
            "ViewGear" to listOf("carrying", "attunement"),
            "ViewCarrying" to listOf("weightLb", "capacityLb"),
            "ViewAttunement" to listOf("count", "limit"),
            "ViewTraining" to listOf("armor", "weapons", "tools"),
            "ViewDefences" to listOf("resistances", "damageImmunities", "conditionImmunities"),
            "ViewConditionOption" to listOf("id", "name", "summary", "maximumLevel", "canAdd"),
            "ViewSource" to listOf("type", "id", "name", "level"),
            "ViewAbility" to listOf("score", "modifier", "save", "saveProficient"),
            "ViewSkill" to listOf("ability", "bonus", "training", "roll"),
            "ViewSense" to listOf("range"),
            "ViewAttack" to listOf("toHit", "roll", "damage", "damageType", "versatileDamage", "properties", "mastery", "masteryUsable", "reach", "range", "extraDamage", "ammunition"),
            "Ammunition" to listOf("itemId", "name", "quantity", "attackBonus", "damage", "extraDamage"),
            "ViewRange" to listOf("normal", "long", "thrown"),
            "ViewUse" to listOf("resource", "maximum", "left", "spent", "recharge", "source"),
            "ViewSlot" to listOf("level", "maximum", "left", "pact"),
            "ViewHitDice" to listOf("die", "maximum", "left", "spent"),
            "ViewSwitch" to listOf("active", "source"),
            "ViewConcentration" to listOf("ref"),
            "ViewCondition" to listOf("level", "active", "summary"),
            "ViewCaster" to listOf("level", "saveDC", "spellAttack", "preparedCount", "preparedLimit"),
            "ViewSpell" to listOf("level", "school", "castingTime", "range", "duration", "components", "material", "concentration", "ritual"),
            "ViewItem" to listOf("quantity", "location", "hand", "container", "attuned", "quickUse", "notes"),
            "ViewFeature" to listOf("source"),
            "ViewFeat" to listOf("count"),
            "ViewCoin" to listOf("amount"),
            "Recharge" to listOf("on", "amount"),
        )
        for ((type, fields) in read) {
            val declared = defs.getValue(type).jsonObject.getValue("properties").jsonObject.keys
            assertTrue("$type lacks ${fields - declared}", declared.containsAll(fields))
        }
    }

    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

    private fun id(entry: JsonObject): String = (entry.getValue("id") as JsonPrimitive).content

    /** [result]'s answer with each row of its view changed by [edit]. */
    private fun edited(result: JsonObject, edit: (JsonObject) -> Map<String, JsonElement>): CharacterAnswer {
        val view = result.getValue("view").jsonObject
        val entries = JsonArray((view.getValue("entries") as JsonArray).map { JsonObject(edit(it.jsonObject)) })
        val key = (result.getValue("key") as JsonPrimitive).content
        return CharacterAnswer.parse(JsonObject(result + ("view" to JsonObject(view + ("entries" to entries)))), key)
    }
}
