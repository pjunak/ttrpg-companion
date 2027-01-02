package eu.junak.ttrpg.companion.ui.sheet

import androidx.annotation.StringRes
import eu.junak.ttrpg.companion.R
import eu.junak.ttrpg.companion.core.model.character.ActiveCondition
import eu.junak.ttrpg.companion.core.model.character.Attack
import eu.junak.ttrpg.companion.core.model.character.CharacterSheet
import eu.junak.ttrpg.companion.core.model.character.FeatureToggle
import eu.junak.ttrpg.companion.core.model.character.GearItem
import eu.junak.ttrpg.companion.core.model.character.LimitedUse
import eu.junak.ttrpg.companion.core.model.character.Recharge
import eu.junak.ttrpg.companion.core.model.character.RecordRef
import eu.junak.ttrpg.companion.core.model.character.RulesRecord
import eu.junak.ttrpg.companion.core.model.character.SheetFeat
import eu.junak.ttrpg.companion.core.model.character.SheetFeature
import eu.junak.ttrpg.companion.core.model.character.SheetGear

/*
 * What a tap on a row of the sheet opens: the row's own values, then what the
 * rules say about it. The values come from the sheet; the rules text is the
 * row's rules record, which the sheet only names ([detailRecord]) and the
 * screen fetches. A detail is complete without it and gains its text, and the
 * facts only the record has, once it arrives.
 */

/** The rows that open a detail. */
enum class DetailKind { ITEM, ATTACK, USE, TOGGLE, CONDITION, CONCENTRATION, FEATURE, FEAT, SPECIES, BACKGROUND }

/**
 * A row by its kind and the sheet's own ID for it, so an open detail follows
 * the newest sheet and survives rotation.
 */
data class DetailTarget(val kind: DetailKind, val id: String = "") {
    fun encode(): String = kind.name + SEPARATOR + id

    companion object {
        private const val SEPARATOR = "|"

        fun decode(text: String): DetailTarget? {
            val kind = DetailKind.entries.firstOrNull { it.name == text.substringBefore(SEPARATOR) } ?: return null
            return DetailTarget(kind, text.substringAfter(SEPARATOR, ""))
        }
    }
}

/** A piece of a detail's wording: the answer's own text, or the app's with its values filled in. */
sealed interface Word {
    data class Plain(val text: String) : Word

    data class Named(@StringRes val id: Int, val values: List<Any> = emptyList()) : Word
}

/** A labelled value; its words are shown joined by " · ". */
data class DetailFact(@StringRes val label: Int, val value: List<Word>)

/** What a detail can do to the sheet. */
sealed interface DetailAction {
    /** Uses a quick-use item; [usable] follows the rules and what is left. */
    data class UseItem(val itemId: String, val usable: Boolean) : DetailAction

    data class EndCondition(val id: String) : DetailAction

    data object EndConcentration : DetailAction
}

/** How many of inventory entry [itemId] there are, for a detail that counts them one up or down. */
data class DetailCount(val itemId: String, val quantity: Int)

/**
 * A detail: [line] under the title says what the row is and where, [tags]
 * mark its state, [facts] are its values, [count] an item's count while the
 * sheet takes a change of it, [notes] the player's own words and [text] the
 * rules' in Markdown.
 */
data class Detail(
    val title: String,
    val line: List<Word> = emptyList(),
    val tags: List<Word> = emptyList(),
    val facts: List<DetailFact> = emptyList(),
    val notes: String? = null,
    val text: String? = null,
    val action: DetailAction? = null,
    val count: DetailCount? = null,
)

/** The rules record [target]'s detail shows the text of; null when the row has none. */
fun detailRecord(target: DetailTarget, sheet: CharacterSheet): RecordRef? = when (target.kind) {
    DetailKind.ITEM -> sheet.gear.items.firstOrNull { it.id == target.id }?.reference
    DetailKind.ATTACK -> sheet.combat.attacks.firstOrNull { it.key == target.id }?.record
    DetailKind.USE -> sheet.combat.limitedUses.firstOrNull { it.key == target.id }?.record
    DetailKind.TOGGLE -> sheet.combat.toggles.firstOrNull { it.key == target.id }?.record
    // A condition's summary is part of the sheet.
    DetailKind.CONDITION -> null
    DetailKind.CONCENTRATION -> sheet.header.concentration?.record
    DetailKind.FEATURE -> sheet.features.firstOrNull { it.id == target.id }?.record
    DetailKind.FEAT -> sheet.feats.firstOrNull { it.id == target.id }?.record
    DetailKind.SPECIES -> sheet.identity.speciesRecord
    DetailKind.BACKGROUND -> sheet.identity.backgroundRecord
}

/**
 * The detail of [target] on [sheet], with [record] (the one [detailRecord]
 * names) once it was fetched; null when the sheet no longer has the row.
 */
fun detailOf(target: DetailTarget, sheet: CharacterSheet, record: RulesRecord? = null): Detail? = when (target.kind) {
    DetailKind.ITEM -> sheet.gear.items.firstOrNull { it.id == target.id }?.let { itemDetail(it, sheet, record) }
    DetailKind.ATTACK -> sheet.combat.attacks.firstOrNull { it.key == target.id }?.let { attackDetail(it, sheet, record) }
    DetailKind.USE -> sheet.combat.limitedUses.firstOrNull { it.key == target.id }?.let { useDetail(it, record) }
    DetailKind.TOGGLE -> sheet.combat.toggles.firstOrNull { it.key == target.id }?.let { toggleDetail(it, sheet, record) }
    DetailKind.CONDITION -> sheet.header.conditions.firstOrNull { it.id == target.id }?.let(::conditionDetail)
    DetailKind.CONCENTRATION -> concentrationDetail(sheet, record)
    DetailKind.FEATURE -> sheet.features.firstOrNull { it.id == target.id }?.let { featureDetail(it, record) }
    DetailKind.FEAT -> sheet.feats.firstOrNull { it.id == target.id }?.let { featDetail(it, record) }
    DetailKind.SPECIES -> sheet.header.species?.let { Detail(title = it, line = listOf(Word.Named(R.string.sheet_species)), text = recordText(record)) }
    DetailKind.BACKGROUND -> sheet.identity.background?.let { Detail(title = it, line = listOf(Word.Named(R.string.sheet_background)), text = recordText(record)) }
}

/**
 * Rules text as a detail shows it: the rules data's Markdown without a
 * leading heading that only repeats [name]. A single line break inside a
 * paragraph stays a line break (Markdown would join the lines), so a block of
 * facts such as "Casting Time … Range …" keeps its lines.
 */
fun rulesText(text: String, name: String): String {
    val lines = text.trim().lines()
    val heading = lines.firstOrNull()?.trim()?.trimStart('#')?.trim()
    val body = (if (lines.firstOrNull()?.trimStart()?.startsWith("#") == true && heading.equals(name, ignoreCase = true)) lines.drop(1) else lines)
        .dropWhile(String::isBlank)
    return body.mapIndexed { index, line ->
        val next = body.getOrNull(index + 1)
        // Two trailing spaces are Markdown's hard line break; a heading needs none.
        if (next != null && line.isNotBlank() && next.isNotBlank() && !line.trimStart().startsWith("#")) line.trimEnd() + "  " else line
    }.joinToString("\n").trim()
}

/** A record's text for a detail: its rules text, or without one the rules data's short wording. */
fun recordText(record: RulesRecord?): String? = record?.let { (it.text ?: it.excerpt)?.let { text -> rulesText(text, it.name) } }?.ifEmpty { null }

/** An item's kind in the reader's language, or null for a kind the app does not know. */
@StringRes
fun itemKindName(kind: String): Int? = when (kind) {
    "weapon" -> R.string.detail_kind_weapon
    "armor" -> R.string.detail_kind_armor
    "gear" -> R.string.detail_kind_gear
    "tool" -> R.string.detail_kind_tool
    "magic-item" -> R.string.detail_kind_magic_item
    else -> null
}

/** Where an item is: the hand holding it, its container, or worn, carried or stored. */
fun itemPlace(item: GearItem, gear: SheetGear): Word? = when {
    item.id == gear.mainHand?.itemId -> Word.Named(R.string.sheet_main_hand)
    item.id == gear.offHand?.itemId -> Word.Named(R.string.sheet_off_hand)
    item.container != null -> Word.Plain(item.container.orEmpty())
    item.location == "equipped" -> Word.Named(R.string.sheet_worn)
    item.location == "carried" -> Word.Named(R.string.sheet_carried)
    item.location == "stored" -> Word.Named(R.string.detail_stored)
    item.location.isEmpty() -> null
    else -> Word.Plain(readableId(item.location))
}

/**
 * Whether rules [text] already says [value], as whole words: "5 lb." is not
 * stated by "55 lb.". A detail shows a value once, so what the text states is
 * not repeated above it.
 */
fun states(text: String?, value: String): Boolean = text != null && value.isNotEmpty() &&
    Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(value) + "(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE).containsMatchIn(text)

/** A fact the rules [text] does not already state, so a weapon's weight is not shown twice. */
private fun unstated(@StringRes label: Int, value: String?, text: String?): DetailFact? =
    value?.takeUnless { states(text, it) }?.let { DetailFact(label, listOf(Word.Plain(it))) }

fun itemDetail(item: GearItem, sheet: CharacterSheet, record: RulesRecord? = null): Detail {
    val text = recordText(record)
    return Detail(
        title = item.name,
        line = listOfNotNull(
            item.reference?.let { itemKindName(it.kind) }?.let { Word.Named(it) },
            // An item the player renamed still says what it is.
            record?.name?.takeUnless { it.equals(item.name, ignoreCase = true) }?.let(Word::Plain),
            itemPlace(item, sheet.gear),
            // The count is shown once: in its stepper while it can be changed, else here.
            Word.Named(R.string.sheet_quantity, listOf(item.quantity)).takeIf { item.quantity != 1 && !item.canCount },
        ),
        tags = listOfNotNull(Word.Named(R.string.sheet_attuned).takeIf { item.attuned }),
        facts = listOfNotNull(unstated(R.string.detail_weight, record?.weight, text), unstated(R.string.detail_cost, record?.cost, text)),
        notes = item.notes.ifEmpty { null },
        text = text,
        action = sheet.gear.quickUse.firstOrNull { it.itemId == item.id }?.let { DetailAction.UseItem(item.id, canUse(it)) },
        count = DetailCount(item.id, item.quantity).takeIf { item.canCount },
    )
}

/**
 * An attack: its roll and damage, then a magic weapon's extra damage, the ammunition at hand, the character's versatile damage, the
 * properties and weapon mastery unless the rules text states them (a mastery
 * the character cannot use is always shown, marked), its range or reach, the
 * item's notes and the rules text of the item it is made with or, without
 * one of its own, of the weapon.
 */
fun attackDetail(attack: Attack, sheet: CharacterSheet, record: RulesRecord? = null): Detail {
    val item = attack.itemId?.let { id -> sheet.gear.items.firstOrNull { it.id == id } }
    fun damage(roll: String) = listOf(roll, attack.damageType).filter(String::isNotEmpty).joinToString(" ")
    val range = attack.range
    val text = recordText(record)
    val properties = attack.properties.map(::readableId)
    return Detail(
        title = attack.name,
        line = listOfNotNull(Word.Named(R.string.sheet_to_hit, listOf(signed(attack.toHit))), damage(attack.damage).ifEmpty { null }?.let(Word::Plain)),
        facts = listOfNotNull(
            attack.extraDamage.takeIf { it.isNotEmpty() }?.let { DetailFact(R.string.detail_extra_damage, listOf(Word.Plain(it.joinToString(", ", transform = ::extraDamageText)))) },
            attack.ammunition.takeIf { it.isNotEmpty() }?.let { stacks -> DetailFact(R.string.detail_ammunition, stacks.map { Word.Plain(ammunitionText(attack, it)) }) },
            attack.versatileDamage?.takeIf(String::isNotEmpty)?.let { DetailFact(R.string.detail_versatile, listOf(Word.Plain(damage(it)))) },
            properties.takeUnless { it.isEmpty() || it.all { property -> states(text, property) } }
                ?.let { DetailFact(R.string.detail_properties, listOf(Word.Plain(it.joinToString(", ")))) },
            attack.mastery?.takeUnless { attack.masteryActive && states(text, it) }?.let {
                DetailFact(R.string.detail_mastery, listOfNotNull(Word.Plain(it), Word.Named(R.string.detail_mastery_unusable).takeUnless { attack.masteryActive }))
            },
            range?.let {
                DetailFact(
                    if (it.thrown) R.string.detail_thrown_range else R.string.detail_range,
                    listOf(Word.Named(R.string.sheet_attack_range, listOf(if (it.long > it.normal) "${it.normal}/${it.long}" else "${it.normal}"))),
                )
            },
            attack.reach?.let { DetailFact(R.string.detail_reach, listOf(Word.Named(R.string.sheet_attack_range, listOf(it.toString())))) },
        ),
        notes = item?.notes?.ifEmpty { null },
        text = text,
    )
}

/** When uses come back, a word per time: "Short rest: 1", "Long rest: all", "Dawn: 1d6+1". */
fun rechargeWords(recharge: List<Recharge>): List<Word> = recharge.map {
    val amount = it.amount
    val counted = amount?.takeIf { it.firstOrNull()?.isDigit() == true }
    when (it.on) {
        "short" -> when {
            amount == "full" -> Word.Named(R.string.detail_recharge_short_all)
            counted != null -> Word.Named(R.string.detail_recharge_short_some, listOf(counted))
            else -> Word.Named(R.string.sheet_short_rest)
        }
        "long" -> when {
            amount == "full" -> Word.Named(R.string.detail_recharge_long_all)
            counted != null -> Word.Named(R.string.detail_recharge_long_some, listOf(counted))
            else -> Word.Named(R.string.sheet_long_rest)
        }
        "dawn" -> when {
            amount == "full" -> Word.Named(R.string.detail_recharge_dawn_all)
            counted != null -> Word.Named(R.string.detail_recharge_dawn_some, listOf(counted))
            else -> Word.Named(R.string.detail_recharge_dawn)
        }
        else -> Word.Plain(readableId(it.on))
    }
}

/** A limited use: what is left, when it comes back, where it comes from, and its feature's rules text. */
fun useDetail(use: LimitedUse, record: RulesRecord? = null): Detail = Detail(
    title = use.name,
    line = listOf(Word.Named(R.string.sheet_left, listOf(use.left, use.maximum))),
    facts = listOfNotNull(
        rechargeWords(use.recharge).takeIf { it.isNotEmpty() }?.let { DetailFact(R.string.detail_recharge, it) },
        use.source?.let(::featureSourceLabel)?.ifEmpty { null }?.let { DetailFact(R.string.detail_source, listOf(Word.Plain(it))) },
    ),
    text = recordText(record),
)

/** A feature switch: where its feature comes from, what switching it on spends, and the feature's rules text. */
fun toggleDetail(toggle: FeatureToggle, sheet: CharacterSheet, record: RulesRecord? = null): Detail {
    val feature = toggle.featureId?.let { id -> sheet.features.firstOrNull { it.id == id } }
    return Detail(
        title = toggle.name,
        line = listOfNotNull(feature?.let { featureSourceLabel(it.source) }?.ifEmpty { null }?.let(Word::Plain)),
        tags = listOfNotNull(Word.Named(R.string.detail_switched_on).takeIf { toggle.active }),
        facts = listOfNotNull(toggleSpends(toggle, sheet.combat.limitedUses)?.let { DetailFact(R.string.detail_spends, listOf(Word.Plain(it))) }),
        text = recordText(record),
    )
}

/** A condition: its level, whether it applies now, what the rules say it does, and the way to end it. */
fun conditionDetail(condition: ActiveCondition): Detail = Detail(
    title = condition.name,
    line = listOfNotNull(
        Word.Named(R.string.detail_condition),
        Word.Named(R.string.sheet_condition_level_option, listOf(condition.level)).takeIf { condition.level > 1 },
    ),
    tags = listOfNotNull(Word.Named(R.string.detail_condition_inactive).takeUnless { condition.active }),
    text = condition.summary?.let { rulesText(it, condition.name) }?.ifEmpty { null },
    action = DetailAction.EndCondition(condition.id).takeIf { condition.canEnd },
)

/**
 * The spell being concentrated on: its rules text, which states its range
 * and duration, or until that arrives those two facts while the character
 * can still cast the spell.
 */
fun concentrationDetail(sheet: CharacterSheet, record: RulesRecord? = null): Detail? {
    val concentration = sheet.header.concentration ?: return null
    val spell = sheet.spells.spells.firstOrNull { it.ref == concentration.ref }
    val text = recordText(record)
    return Detail(
        title = concentration.name,
        line = listOf(Word.Named(R.string.detail_concentration)),
        facts = if (text != null) emptyList() else listOfNotNull(
            spell?.range?.takeIf(String::isNotEmpty)?.let { DetailFact(R.string.detail_range, listOf(Word.Plain(it))) },
            spell?.duration?.takeIf(String::isNotEmpty)?.let { DetailFact(R.string.detail_duration, listOf(Word.Plain(it))) },
        ),
        text = text,
        action = DetailAction.EndConcentration,
    )
}

fun featureDetail(feature: SheetFeature, record: RulesRecord? = null): Detail = Detail(
    title = feature.name,
    line = listOfNotNull(featureSourceLabel(feature.source).ifEmpty { null }?.let(Word::Plain)),
    text = recordText(record),
)

fun featDetail(feat: SheetFeat, record: RulesRecord? = null): Detail = Detail(
    title = feat.name,
    line = listOfNotNull(Word.Named(R.string.detail_feat), Word.Named(R.string.sheet_quantity, listOf(feat.count)).takeIf { feat.count > 1 }),
    text = recordText(record),
)

/** A list of the sheet's IDs as names: a condition's name when [named] has one, else read from the ID. */
fun idNames(ids: List<String>, named: (String) -> String? = { null }): String? =
    ids.filter(String::isNotEmpty).joinToString(", ") { named(it) ?: readableId(it) }.ifEmpty { null }
