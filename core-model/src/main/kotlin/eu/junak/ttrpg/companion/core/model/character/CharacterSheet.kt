package eu.junak.ttrpg.companion.core.model.character

import eu.junak.ttrpg.companion.core.model.HostFormatException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

/** The six abilities, by the sheet's IDs. Their names are the app's text. */
enum class Ability {
    STR, DEX, CON, INT, WIS, CHA;

    companion object {
        fun of(id: String): Ability? = entries.firstOrNull { it.name == id }
    }
}

/** The skills, by the sheet's IDs. Their names are the app's text. */
enum class Skill(val id: String) {
    ACROBATICS("acrobatics"), ANIMAL_HANDLING("animalHandling"), ARCANA("arcana"), ATHLETICS("athletics"),
    DECEPTION("deception"), HISTORY("history"), INSIGHT("insight"), INTIMIDATION("intimidation"),
    INVESTIGATION("investigation"), MEDICINE("medicine"), NATURE("nature"), PERCEPTION("perception"),
    PERFORMANCE("performance"), PERSUASION("persuasion"), RELIGION("religion"), SLEIGHT_OF_HAND("sleightOfHand"),
    STEALTH("stealth"), SURVIVAL("survival");

    companion object {
        fun of(id: String): Skill? = entries.firstOrNull { it.id == id }
    }
}

enum class Proficiency(val wire: String) {
    NONE("none"), PROFICIENT("proficient"), EXPERTISE("expertise");

    companion object {
        fun of(wire: String?): Proficiency = entries.firstOrNull { it.wire == wire } ?: NONE
    }
}

/** What a limited use is; its uses are spent through play changes. */
enum class ResourceKind(val id: String) {
    /** Uses or points of a feature, such as Lay on Hands or Channel Divinity. */
    POOL("pool"),

    /** A granted spell's free cast. */
    CHARGE("charge");

    companion object {
        fun of(id: String): ResourceKind? = entries.firstOrNull { it.id == id }
    }
}

/**
 * What a character screen shows of one play answer, read from the service's
 * play view (`character-view.v1`): its rows by kind, each with the rules
 * record it belongs to and the changes it accepts now. Names are the rules
 * data's English; IDs the app does not know are kept as they are, and a kind
 * of row it does not know is skipped. The view holds no rules text: a detail
 * fetches a [record][RecordRef] by itself. The character's own name is the
 * campaign record's, not part of the answer.
 */
data class CharacterSheet(
    val header: SheetHeader,
    val combat: SheetCombat,
    val abilities: SheetAbilities,
    val spells: SheetSpells,
    val gear: SheetGear,
    val features: List<SheetFeature>,
    /** The conditions the "+ Condition" picker offers; empty without the current rules. */
    val conditionOptions: List<ConditionOption>,
    val identity: SheetIdentity,
    /** The values temporary effects change; empty without the current rules. */
    val marks: List<ValueMark> = emptyList(),
    val feats: List<SheetFeat> = emptyList(),
    val training: SheetTraining = SheetTraining(),
    val defences: SheetDefences = SheetDefences(),
) {
    companion object {
        /**
         * Reads [answer]'s play view. Castable spells and condition options
         * need the current rules: they come from the answer's own view or,
         * for one without them (a refused or conflicting change, a repeated
         * operation), from [lent], the last such view the caller has. A part
         * that is absent reads as empty; a part of the wrong shape is a
         * [HostFormatException].
         */
        fun read(answer: CharacterAnswer, lent: PlayableView? = answer.play): CharacterSheet {
            val state = requireNotNull(answer.state) { "the answer has no saved sheet" }
            val own = Node(state.view, "view")
            return ViewReader(own, if (state.play != null) own else lent?.let { Node(it.view, "lent view") }).read()
        }
    }
}

data class SheetHeader(
    /** The species' name, such as "Human". */
    val species: String?,
    val classes: List<ClassLevel>,
    val hitPoints: Int,
    val maxHitPoints: Int,
    val temporaryHitPoints: Int,
    val armorClass: Int,
    val speed: Int,
    val initiative: Int,
    val inspiration: Boolean,
    val concentration: Concentration?,
    val conditions: List<ActiveCondition>,
    val initiativeRoll: RollMark? = null,
)

data class ClassLevel(val classId: String, val name: String, val level: Int, val subclassId: String?, val subclassName: String?)

/** The spell being concentrated on; `end-concentration` ends it. */
data class Concentration(val ref: String, val name: String, val record: RecordRef? = null)

/**
 * A condition on the character; [active] is false when it is immune or the
 * condition does not apply. [summary] is what the rules say it does.
 */
data class ActiveCondition(
    val id: String,
    val name: String,
    val level: Int,
    val active: Boolean,
    val summary: String? = null,
    /** Whether the player can end it; one a DM grant gives ends with the grant. */
    val canEnd: Boolean = true,
)

data class SheetCombat(
    val attacks: List<Attack>,
    /** Pools and anything of an unknown kind, spent by [PlayChange.SpendResource]. */
    val limitedUses: List<LimitedUse>,
    /** Features switched on and off with `toggle-feature`, some spending a resource. */
    val toggles: List<FeatureToggle>,
    val hitDice: List<HitDice>,
    /** The net mark on every attack roll (Poisoned gives Disadvantage); null when there is none. */
    val attackRoll: RollMark? = null,
)

/** A roll's net mark, after the Engine has cancelled Advantage against Disadvantage. */
enum class RollMark(val wire: String) {
    ADVANTAGE("advantage"), DISADVANTAGE("disadvantage");

    companion object {
        fun of(wire: String?): RollMark? = entries.firstOrNull { it.wire == wire }
    }
}

data class Attack(
    val name: String,
    val toHit: Int,
    /** The damage roll, such as "1d8 +4"; with [damageType] it reads "1d8 +4 slashing". */
    val damage: String,
    val damageType: String,
    val versatileDamage: String?,
    val properties: List<String>,
    /** The weapon mastery's name, such as "Sap", when the weapon has one. */
    val mastery: String?,
    val masteryActive: Boolean,
    val range: AttackRange?,
    val reach: Int?,
    val itemId: String?,
    /** The service's stable key of the row: `item:` and the inventory ID, `feature:…` or `unarmed`. */
    val key: String = itemId?.let { "item:$it" } ?: "",
    /** The rules record of the item it is made with (a magic weapon's own), or of the weapon. */
    val record: RecordRef? = null,
    /** What a magic weapon's hit adds beside [damage]. */
    val extraDamage: List<ExtraDamage> = emptyList(),
    /** What the character carries to shoot with it. */
    val ammunition: List<Ammunition> = emptyList(),
)

/** A carried stack a weapon shoots and the whole attack made with it, the weapon's own [extraDamage] first. */
data class Ammunition(
    val itemId: String,
    val name: String,
    val quantity: Int,
    val toHit: Int,
    val damage: String,
    val extraDamage: List<ExtraDamage> = emptyList(),
)

/** "1d6" "cold"; [condition] says in words on which hits it counts, if not on all. */
data class ExtraDamage(val damage: String, val damageType: String, val condition: String?)

data class AttackRange(val normal: Int, val long: Int, val thrown: Boolean)

/**
 * A limited use; [kindId] is the rules' kind, [kind] null when the app does
 * not know it. [featureId] is the feature it belongs to and [record] that
 * feature's rules record, when the service names them.
 */
data class LimitedUse(
    val key: String,
    val name: String,
    val kindId: String,
    val kind: ResourceKind?,
    val maximum: Int,
    val left: Int,
    val spent: Int,
    /** When uses come back, in the sheet's order. */
    val recharge: List<Recharge> = emptyList(),
    val source: FeatureSource? = null,
    val featureId: String? = null,
    val record: RecordRef? = null,
)

/**
 * Uses come back on a rest ([on] is `short` or `long`): [amount] of them, or
 * all when it is `full`. An amount the rules work out another way is null.
 */
/** When uses return and how many: a number, a roll such as "1d6+1", or "full". */
data class Recharge(val on: String, val amount: String?)

/**
 * A feature switched on and off. [resourceKey] is the limited use switching
 * it on spends from, such as Channel Divinity; [featureId] the feature it
 * belongs to, with [record] its rules record.
 */
data class FeatureToggle(
    val key: String,
    val name: String,
    val active: Boolean,
    val available: Boolean,
    val resourceKey: String?,
    val source: FeatureSource? = null,
    val featureId: String? = null,
    val record: RecordRef? = null,
)

data class HitDice(val key: String, val die: String, val maximum: Int, val left: Int, val spent: Int)

data class SheetAbilities(
    /** The six abilities in their usual order, then any others the sheet has. */
    val abilities: List<AbilityRow>,
    val proficiencyBonus: Int,
    val passivePerception: Int,
    val skills: List<SkillRow>,
    /** Special senses such as darkvision, in the sheet's order; empty when it has none. */
    val senses: List<Sense> = emptyList(),
)

/** A special sense by the sheet's ID (`darkvision`, `devils-sight`) and its range in the ruleset's distance unit. */
data class Sense(val id: String, val range: Int)

data class AbilityRow(
    val id: String,
    val ability: Ability?,
    val score: Int,
    val modifier: Int,
    val save: Int,
    val saveProficient: Boolean,
    val checkRoll: RollMark? = null,
    val saveRoll: RollMark? = null,
)

/** A skill with the net roll mark from its own view entry. */
data class SkillRow(
    val id: String,
    val skill: Skill?,
    val abilityId: String,
    val bonus: Int,
    val proficiency: Proficiency,
    val roll: RollMark? = null,
)

data class SheetSpells(
    val casters: List<SpellCaster>,
    /** Spell slots by level, and pact slots. */
    val slots: List<SpellSlot>,
    /** The spells the character can cast now, by level and name; empty without the current rules. */
    val spells: List<CastableSpell>,
)

/** A casting class; [preparedCount] and [preparedLimit] are null when the sheet does not say them. */
data class SpellCaster(
    val classId: String,
    val name: String,
    val level: Int,
    val saveDc: Int,
    val attackBonus: Int,
    val preparedCount: Int? = null,
    val preparedLimit: Int? = null,
)

/** A slot pool such as `slot-1` or `pact-slot`. */
data class SpellSlot(val key: String, val level: Int, val maximum: Int, val left: Int, val pact: Boolean)

/** How a cast option spends: in the order the cast sheet lists them. */
enum class CastKind { FREE, AT_WILL, NO_SLOT, SLOT, PACT_SLOT, RITUAL }

/**
 * One way to cast a spell now, as the service lists it. [left] is what remains
 * of what it spends (null when it spends nothing); [level] and [slotKey] name
 * a slot; [source] names the class when several classes can cast the spell;
 * [available] is whether it can be cast now. A magic item's spell names its
 * [item], how many charges it costs, and the level and save DC the item sets.
 */
data class CastOption(
    val kind: CastKind,
    val change: PlayChange,
    val slotKey: String? = null,
    val level: Int? = null,
    val left: Int? = null,
    val source: String? = null,
    val available: Boolean = true,
    val item: String? = null,
    val cost: Int? = null,
    val castLevel: Int? = null,
    val saveDc: Int? = null,
)

/**
 * A spell the character can cast, with the facts the cast sheet shows and
 * every way to cast it now, each listed once and in the order to show them.
 */
data class CastableSpell(
    val ref: String,
    val name: String,
    /** 0 for a cantrip. */
    val level: Int,
    val castingTime: String?,
    val range: String?,
    val duration: String?,
    val school: String?,
    val concentration: Boolean,
    val ritual: Boolean,
    val options: List<CastOption> = emptyList(),
    /** The components as the rules data codes them: V, S, M. */
    val components: List<String> = emptyList(),
    /** What the M component is. */
    val material: String? = null,
    val record: RecordRef? = null,
)

data class SheetGear(
    /** Items pinned for quick use; `consume-item` uses one. */
    val quickUse: List<QuickUseItem>,
    val mainHand: HeldItem?,
    val offHand: HeldItem?,
    /** Coins by kind: pp, gp, ep, sp, cp, then any other kind. */
    val coins: List<Coins>,
    /** The carried weight and what the character can carry; null when the sheet does not say them. */
    val carriedPounds: Double?,
    val capacityPounds: Double?,
    /** Every inventory item, with the container it is in. */
    val items: List<GearItem>,
    /** Attuned magic items and how many the character may attune; null when the sheet does not say. */
    val attunement: Attunement? = null,
)

data class Attunement(val count: Int, val limit: Int)

/**
 * Who the character is, as far as the answer says: [size] as the rules data
 * words it ("Medium"), the [background]'s name and the [languages], with the
 * rules records of the species and the background.
 */
data class SheetIdentity(
    val size: String?,
    val background: String?,
    val languages: List<String>,
    val speciesId: String? = null,
    val backgroundId: String? = null,
    val speciesRecord: RecordRef? = null,
    val backgroundRecord: RecordRef? = null,
)

data class QuickUseItem(val itemId: String, val name: String, val quantity: Int, val available: Boolean, val location: String?, val container: String?)

data class HeldItem(val itemId: String, val name: String, val active: Boolean)

/** How many coins of [coin] the character has; [canChange] while the sheet takes a change of them. */
data class Coins(val coin: String, val amount: Long, val canChange: Boolean = false)

/**
 * An inventory item; [reference] is its rules record and [notes] are the
 * player's own. [canCount] while the sheet takes a change of its count.
 */
data class GearItem(
    val id: String,
    val name: String,
    val quantity: Int,
    val location: String,
    val container: String?,
    val reference: RecordRef? = null,
    val attuned: Boolean = false,
    val notes: String = "",
    val canCount: Boolean = false,
)

/**
 * A feature and where it comes from, such as "Paladin 1" or "Oath of Devotion 3".
 * [kind] is its rules record's kind: `feature`, or `subclass` for a chosen subclass.
 */
data class SheetFeature(val id: String, val name: String, val source: FeatureSource, val kind: String = "feature", val record: RecordRef? = null)

/** A feat; [count] is how many times a repeatable one was taken. */
data class SheetFeat(val id: String, val name: String, val count: Int, val record: RecordRef? = null)

/**
 * What the character is trained with, by the sheet's IDs: `simple`, `heavy`,
 * `calligraphers-supplies`. [names] are the rules' names of single tools and
 * weapons, given by the service from 4.4.0; categories have none.
 */
data class SheetTraining(
    val armor: List<String> = emptyList(),
    val weapons: List<String> = emptyList(),
    val tools: List<String> = emptyList(),
    val names: Map<String, String> = emptyMap(),
)

/** Damage the character resists or is immune to and conditions it is immune to, by the sheet's IDs. */
data class SheetDefences(
    val resistances: List<String> = emptyList(),
    val damageImmunities: List<String> = emptyList(),
    val conditionImmunities: List<String> = emptyList(),
)

/**
 * A rules record's identity: its kind (`spell`, `weapon`, `feature`) and ID,
 * with the content [hash] the sheet saw it at. A fetched record is kept by
 * all three, so changed rules data is fetched again.
 */
data class RecordRef(val kind: String, val id: String, val hash: String? = null)

/** Where a feature, a use or a switch comes from; [name] is the source's name when the answer has it. */
data class FeatureSource(val type: String, val id: String?, val name: String?, val level: Int?)

data class ConditionOption(val id: String, val name: String, val maximumLevel: Int, val canAdd: Boolean, val summary: String? = null)

private const val BOUNDARY = "dnd5e.character play view"

private fun fail(path: String, problem: String): Nothing = throw HostFormatException(BOUNDARY, "$path $problem")

/** A JSON object at [path]: absent members read as null or empty; a member of the wrong type is a format error. */
internal class Node(val json: JsonObject, val path: String) {
    private fun present(field: String): JsonElement? = json[field]?.takeUnless { it is JsonNull }

    fun obj(field: String): Node? = present(field)?.let { it as? JsonObject ?: fail("$path.$field", "must be an object") }
        ?.let { Node(it, "$path.$field") }

    fun objects(field: String): List<Node> = array(field).mapIndexed { index, value ->
        Node(value as? JsonObject ?: fail("$path.$field[$index]", "must be an object"), "$path.$field[$index]")
    }

    fun array(field: String): JsonArray = present(field)?.let { it as? JsonArray ?: fail("$path.$field", "must be an array") }
        ?: JsonArray(emptyList())

    fun strings(field: String): List<String> = array(field).mapIndexed { index, value ->
        (value as? JsonPrimitive)?.takeIf { it.isString }?.content ?: fail("$path.$field[$index]", "must be text")
    }

    /** Every member as text. */
    fun texts(): Map<String, String> = json.keys.associateWith(::requireString)

    fun string(field: String): String? = present(field)?.let {
        (it as? JsonPrimitive)?.takeIf { primitive -> primitive.isString }?.content ?: fail("$path.$field", "must be text")
    }

    fun int(field: String): Int? = present(field)?.let { (it.number(field))?.intOrNull ?: fail("$path.$field", "must be a whole number") }

    fun double(field: String): Double? = present(field)?.let { (it.number(field))?.doubleOrNull ?: fail("$path.$field", "must be a number") }

    fun bool(field: String): Boolean? = present(field)?.let {
        (it as? JsonPrimitive)?.takeIf { primitive -> !primitive.isString }?.booleanOrNull ?: fail("$path.$field", "must be true or false")
    }

    /** A number or text as written, such as a recharge's `1` or `full`; null for anything else. */
    fun scalar(field: String): String? = (json[field] as? JsonPrimitive)?.takeUnless { it is JsonNull }?.content

    fun requireString(field: String): String = string(field) ?: fail("$path.$field", "is missing")

    fun requireInt(field: String): Int = int(field) ?: fail("$path.$field", "is missing")

    fun require(field: String): Node = obj(field) ?: fail("$path.$field", "is missing")

    private fun JsonElement.number(field: String): JsonPrimitive? =
        (this as? JsonPrimitive)?.takeIf { !it.isString } ?: fail("$path.$field", "must be a number")
}

/**
 * Reads a play view. [play] is the view castable spells, condition options
 * and marks are taken from: the view itself when it was made with the current
 * rules, else one the caller lends, else none.
 */
private class ViewReader(private val view: Node, private val play: Node?) {
    /** A row: its envelope, its ID's key after the kind, and the block named like its kind. */
    private inner class Entry(val node: Node) {
        val id = node.requireString("id")
        val kind = node.requireString("kind")
        val key = id.removePrefix("$kind:")
        val name = node.string("name") ?: key
        val links = node.strings("links")
        val record = recordOf(node)
        val commands = node.objects("commands")
        val block: Node get() = node.require(kind)

        /** The entry's command of [operation], which it lists only while the sheet can take it. */
        fun command(operation: String): Node? = commands.firstOrNull { it.string("operation") == operation }

        /** The key of the first linked entry of [linked] kind. */
        fun link(linked: String): String? = links.firstOrNull { it.startsWith("$linked:") }?.removePrefix("$linked:")
    }

    private val entries = view.objects("entries").map(::Entry)
    private val byId = entries.associateBy { it.id }
    private val vitals = view.require("vitals")
    private val identity = view.obj("identity")

    private fun of(kind: String) = entries.filter { it.kind == kind }

    private fun source(node: Node?): FeatureSource? = node?.let {
        FeatureSource(it.string("type") ?: "", it.string("id")?.takeIf(String::isNotEmpty), it.string("name")?.takeIf(String::isNotEmpty), it.int("level"))
    }

    /** The `record` of a row or a named thing, with the hash the sheet saw it at. */
    private fun recordOf(owner: Node): RecordRef? =
        owner.obj("record")?.let { RecordRef(it.requireString("kind"), it.requireString("id"), it.string("hash")?.takeIf(String::isNotEmpty)) }

    fun read(): CharacterSheet {
        val attacks = of("attack")
        return CharacterSheet(
            header = header(),
            combat = SheetCombat(
                attacks = attacks.map(::attack),
                limitedUses = of("use").map(::use).filter { it.kind == ResourceKind.POOL || it.kind == null },
                toggles = of("switch").map(::toggle),
                hitDice = of("hitDice").map {
                    val dice = it.block
                    HitDice(it.key, dice.string("die") ?: "", dice.requireInt("maximum"), dice.requireInt("left"), dice.int("spent") ?: 0)
                },
                attackRoll = attacks.firstNotNullOfOrNull { RollMark.of(it.block.string("roll")) },
            ),
            abilities = abilities(),
            spells = spells(),
            gear = gear(),
            features = of("feature").map {
                val record = it.record
                SheetFeature(it.key, it.name, source(it.block.obj("source")) ?: FeatureSource("", null, null, null), record?.kind ?: "feature", record)
            },
            conditionOptions = play?.objects("conditionOptions").orEmpty().map {
                val id = it.requireString("id")
                ConditionOption(id, it.string("name") ?: id, it.int("maximumLevel") ?: 1, it.bool("canAdd") ?: true, it.string("summary")?.takeIf(String::isNotBlank))
            },
            identity = SheetIdentity(
                size = identity?.string("size")?.takeIf(String::isNotEmpty),
                background = identity?.obj("background")?.let { it.string("name") ?: it.requireString("id") },
                languages = identity?.strings("languages").orEmpty().filter(String::isNotEmpty),
                speciesId = identity?.obj("species")?.requireString("id"),
                backgroundId = identity?.obj("background")?.requireString("id"),
                speciesRecord = identity?.obj("species")?.let(::recordOf),
                backgroundRecord = identity?.obj("background")?.let(::recordOf),
            ),
            // Marks are the current rules' own; a lent view's are of another moment.
            marks = if (view === play) {
                TemporaryEffects.marks(null, vitals.array("marks")) + entries.flatMap { TemporaryEffects.marks(it.id, it.node.array("marks")) }
            } else {
                emptyList()
            },
            feats = of("feat").map { SheetFeat(it.key, it.name, it.block.int("count") ?: 1, it.record) },
            training = view.obj("training")?.let { SheetTraining(it.strings("armor"), it.strings("weapons"), it.strings("tools"), it.obj("names")?.texts().orEmpty()) } ?: SheetTraining(),
            defences = view.obj("defences")?.let {
                SheetDefences(it.strings("resistances"), it.strings("damageImmunities"), it.strings("conditionImmunities"))
            } ?: SheetDefences(),
        )
    }

    private fun header() = SheetHeader(
        species = identity?.obj("species")?.let { it.string("name") ?: it.string("id") },
        classes = identity?.objects("classes").orEmpty().map {
            val id = it.requireString("classId")
            val subclass = it.obj("subclass")
            ClassLevel(id, it.string("name") ?: id, it.int("level") ?: 0, subclass?.requireString("id"), subclass?.string("name"))
        },
        hitPoints = vitals.int("hitPoints") ?: 0,
        maxHitPoints = vitals.int("maxHitPoints") ?: 0,
        temporaryHitPoints = vitals.int("temporaryHitPoints") ?: 0,
        armorClass = vitals.int("armorClass") ?: 0,
        speed = vitals.int("speed") ?: 0,
        initiative = vitals.int("initiative") ?: 0,
        initiativeRoll = RollMark.of(vitals.string("initiativeRoll")),
        inspiration = vitals.bool("inspiration") ?: false,
        concentration = of("concentration").firstOrNull()?.let { Concentration(it.block.requireString("ref"), it.name, it.record) },
        conditions = of("condition").map {
            val condition = it.block
            ActiveCondition(
                it.key, it.name, condition.int("level") ?: 1, condition.bool("active") ?: true, condition.string("summary")?.takeIf(String::isNotBlank),
                canEnd = condition.bool("granted") != true,
            )
        },
    )

    private fun attack(entry: Entry): Attack {
        val attack = entry.block
        return Attack(
            name = entry.name,
            toHit = attack.int("toHit") ?: 0,
            damage = attack.string("damage") ?: "",
            damageType = attack.string("damageType") ?: "",
            versatileDamage = attack.string("versatileDamage")?.takeIf(String::isNotEmpty),
            properties = attack.strings("properties"),
            mastery = attack.string("mastery")?.takeIf(String::isNotEmpty),
            masteryActive = attack.bool("masteryUsable") ?: false,
            range = attack.obj("range")?.let { AttackRange(it.int("normal") ?: 0, it.int("long") ?: 0, it.bool("thrown") ?: false) },
            reach = attack.int("reach"),
            itemId = entry.link("item"),
            key = entry.key,
            record = entry.record,
            extraDamage = extraDamage(attack),
            ammunition = attack.objects("ammunition").map {
                Ammunition(
                    it.requireString("itemId"), it.requireString("name"), it.requireInt("quantity"),
                    it.requireInt("attackBonus"), it.requireString("damage"), extraDamage(it),
                )
            },
        )
    }

    private fun extraDamage(of: Node): List<ExtraDamage> = of.objects("extraDamage").map {
        ExtraDamage(it.requireString("damage"), it.string("damageType") ?: "", it.string("when")?.takeIf(String::isNotBlank))
    }

    private fun use(entry: Entry): LimitedUse {
        val use = entry.block
        val kind = use.requireString("resource")
        return LimitedUse(
            entry.key, entry.name, kind, ResourceKind.of(kind), use.requireInt("maximum"), use.requireInt("left"), use.int("spent") ?: 0,
            recharge = use.objects("recharge").mapNotNull { r -> r.string("on")?.let { on -> Recharge(on, r.scalar("amount") ?: r.obj("amount")?.string("roll")) } },
            source = source(use.obj("source")),
            featureId = entry.link("feature"),
            record = entry.record,
        )
    }

    private fun toggle(entry: Entry): FeatureToggle {
        val toggle = entry.block
        return FeatureToggle(
            key = entry.key,
            name = entry.name,
            active = toggle.bool("active") ?: false,
            available = entry.command("toggle-feature")?.bool("available") ?: false,
            resourceKey = entry.link("use"),
            source = source(toggle.obj("source")),
            featureId = entry.link("feature"),
            record = entry.record,
        )
    }

    private fun abilities(): SheetAbilities = SheetAbilities(
        abilities = of("ability").map {
            val ability = it.block
            val modifier = ability.int("modifier") ?: 0
            AbilityRow(
                it.key, Ability.of(it.key), ability.int("score") ?: 0, modifier, ability.int("save") ?: modifier, ability.bool("saveProficient") ?: false,
                checkRoll = RollMark.of(ability.string("checkRoll")),
                saveRoll = RollMark.of(ability.string("saveRoll")),
            )
        },
        proficiencyBonus = vitals.int("proficiencyBonus") ?: 0,
        passivePerception = vitals.int("passivePerception") ?: 0,
        skills = of("skill").map {
            val skill = it.block
            SkillRow(
                it.key, Skill.of(it.key), skill.string("ability") ?: "", skill.int("bonus") ?: 0, Proficiency.of(skill.string("training")),
                RollMark.of(skill.string("roll")),
            )
        },
        senses = of("sense").map { Sense(it.key, it.block.int("range") ?: 0) },
    )

    private fun spells(): SheetSpells {
        val casters = of("caster").map {
            val caster = it.block
            SpellCaster(
                it.key, it.name, caster.int("level") ?: 0, caster.int("saveDC") ?: 0, caster.int("spellAttack") ?: 0,
                caster.int("preparedCount"), caster.int("preparedLimit"),
            )
        }
        val slots = of("slot").map {
            val slot = it.block
            SpellSlot(it.key, slot.int("level") ?: 0, slot.requireInt("maximum"), slot.requireInt("left"), slot.bool("pact") ?: false)
        }
        // Castable spells are the current rules' own; with a lent view, what its commands spend is still counted on this sheet.
        val castable = play?.objects("entries").orEmpty().map(::Entry).filter { it.kind == "spell" }
        return SheetSpells(casters, slots, castable.map { spell(it, casters, slots) })
    }

    private fun spell(entry: Entry, casters: List<SpellCaster>, slots: List<SpellSlot>): CastableSpell {
        val spell = entry.block
        // The class is named only when several classes can cast the spell.
        val classes = entry.commands.mapNotNull { it.string("classId")?.takeIf(String::isNotEmpty) }.distinct()
        fun className(command: Node) = command.string("classId")?.takeIf { classes.size > 1 }?.let { id -> casters.firstOrNull { it.classId == id }?.name ?: id }
        val options = entry.commands.mapNotNull { command ->
            val slotKey = command.string("slot").orEmpty()
            val slot = slots.firstOrNull { it.key == slotKey }
            val spent = command.string("spends")?.let(byId::get)
            val left = when (spent?.kind) {
                "slot", "use" -> spent.block.int("left")
                else -> null
            }
            val kind = when (command.string("way")) {
                "free" -> CastKind.FREE
                "atWill" -> CastKind.AT_WILL
                "noSlot" -> CastKind.NO_SLOT
                "slot" -> if (slot?.pact == true) CastKind.PACT_SLOT else CastKind.SLOT
                "ritual" -> CastKind.RITUAL
                else -> return@mapNotNull null
            }
            val change = when (command.requireString("operation")) {
                "cast-spell" -> PlayChange.CastSpell(command.requireString("classId"), command.requireString("ref"), slotKey)
                "cast-ritual" -> PlayChange.CastRitual(command.requireString("classId"), command.requireString("ref"))
                "cast-granted-spell" -> PlayChange.CastGrantedSpell(command.requireString("key"), slotKey)
                else -> return@mapNotNull null
            }
            CastOption(
                kind, change, slotKey.ifEmpty { null }, slot?.level, left, className(command), command.bool("available") ?: false,
                item = command.string("item")?.takeIf(String::isNotEmpty),
                cost = command.int("cost"),
                castLevel = command.int("castLevel"),
                saveDc = command.int("saveDC"),
            )
        }
        return CastableSpell(
            ref = entry.key,
            name = entry.name,
            level = spell.int("level") ?: 0,
            castingTime = spell.string("castingTime")?.takeIf(String::isNotEmpty),
            range = spell.string("range")?.takeIf(String::isNotEmpty),
            duration = spell.string("duration")?.takeIf(String::isNotEmpty),
            school = spell.string("school")?.takeIf(String::isNotEmpty),
            concentration = spell.bool("concentration") ?: false,
            ritual = spell.bool("ritual") ?: false,
            options = options,
            components = spell.strings("components"),
            material = spell.string("material")?.takeIf(String::isNotBlank),
            record = entry.record,
        )
    }

    private fun gear(): SheetGear {
        val items = of("item")
        fun held(hand: String): HeldItem? = items.firstOrNull { it.block.string("hand") == hand }?.let { HeldItem(it.key, it.name, true) }
        val order = listOf("pp", "gp", "ep", "sp", "cp")
        val gear = view.obj("gear")
        return SheetGear(
            quickUse = items.filter { it.block.bool("quickUse") == true }.map {
                val item = it.block
                QuickUseItem(
                    it.key, it.name, item.int("quantity") ?: 0, it.command("consume-item")?.bool("available") ?: false,
                    item.string("location"), item.string("container")?.takeIf(String::isNotEmpty),
                )
            },
            mainHand = held("main"),
            offHand = held("off"),
            coins = of("coin").map { Coins(it.key, (it.block.double("amount") ?: 0.0).toLong(), it.command("change-coins")?.bool("available") ?: false) }
                .sortedBy { coin -> order.indexOf(coin.coin).let { if (it < 0) order.size else it } },
            carriedPounds = gear?.obj("carrying")?.double("weightLb"),
            capacityPounds = gear?.obj("carrying")?.double("capacityLb"),
            items = items.map {
                val item = it.block
                GearItem(
                    it.key, it.name, item.int("quantity") ?: 1, item.string("location") ?: "", item.string("container")?.takeIf(String::isNotEmpty),
                    reference = it.record, attuned = item.bool("attuned") ?: false, notes = item.string("notes").orEmpty().trim(),
                    canCount = it.command("change-item-quantity")?.bool("available") ?: false,
                )
            },
            attunement = gear?.obj("attunement")?.let { Attunement(it.int("count") ?: 0, it.requireInt("limit")) },
        )
    }
}
