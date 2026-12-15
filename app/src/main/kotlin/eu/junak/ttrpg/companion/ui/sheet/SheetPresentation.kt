package eu.junak.ttrpg.companion.ui.sheet

import eu.junak.ttrpg.companion.core.model.character.ActiveCondition
import eu.junak.ttrpg.companion.core.model.character.CharacterStatus
import eu.junak.ttrpg.companion.core.model.character.ConditionOption
import eu.junak.ttrpg.companion.core.model.character.PlayChange
import eu.junak.ttrpg.companion.core.model.character.SheetHeader
import eu.junak.ttrpg.companion.core.network.character.CharacterSessionState
import eu.junak.ttrpg.companion.core.network.character.SaveState
import eu.junak.ttrpg.companion.core.network.services.ServiceAvailability
import eu.junak.ttrpg.companion.core.network.services.ServiceFailure

/** The sheet's five tabs, in the bottom bar's order. */
enum class SheetTab { COMBAT, ABILITIES, SPELLS, GEAR, MORE }

/**
 * What a tab can do. Changes to the sheet are refused while [canWrite] is
 * false; made while one is being saved, they simply wait their turn.
 */
class SheetActions(
    val canWrite: Boolean,
    /** The rules changed or are unavailable: the Combat glance is dimmed, readable but not usable. */
    val dimmed: Boolean = false,
    val play: (PlayChange) -> Unit,
    /** Opens the character's page on the website, where the sheet is built. */
    val openWebsite: () -> Unit,
    /** Shows a short message, such as what the phone rolled. */
    val announce: (String) -> Unit,
    /** The character's name, from its campaign record. */
    val characterName: String = "",
    /** Whether this is the site's "My character": a preference of this device, not part of the sheet. */
    val myCharacter: Boolean = false,
    val setMyCharacter: (Boolean) -> Unit = {},
)

/**
 * The top bar's badge. While the phone's copy is shown it says the sheet is
 * being updated, or, once a load failed, that the site is offline.
 */
enum class SaveBadge { SAVED, SAVING, NOT_SAVED, UPDATING, OFFLINE }

fun saveBadge(state: CharacterSessionState): SaveBadge {
    val copy = state.copy
    return when {
        state.save is SaveState.NotSaved -> SaveBadge.NOT_SAVED
        copy != null -> if (copy.failure == null) SaveBadge.UPDATING else SaveBadge.OFFLINE
        state.save == SaveState.Saving || state.pending > 0 -> SaveBadge.SAVING
        else -> SaveBadge.SAVED
    }
}

/** The one banner under the top bar, the most urgent first. */
sealed interface SheetBanner {
    /** A change's answer was lost; it waits with everything behind it. */
    data class NotSaved(val failure: ServiceFailure, val retrying: Boolean) : SheetBanner

    /** The sheet is the phone's copy, from [receivedAt], and loading the live one failed. */
    data class DeviceCopy(val receivedAt: Long, val failure: ServiceFailure) : SheetBanner

    data object RulesChanged : SheetBanner

    data object RulesUnavailable : SheetBanner

    data object Incomplete : SheetBanner
}

/** The phone's copy gets a banner only once a load failed; before that the badge says it is updating. */
fun sheetBanner(state: CharacterSessionState): SheetBanner? {
    val save = state.save
    val copy = state.copy
    val copyFailure = copy?.failure
    return when {
        save is SaveState.NotSaved -> SheetBanner.NotSaved(save.failure, save.retrying)
        copy != null && copyFailure != null -> SheetBanner.DeviceCopy(copy.receivedAt, copyFailure)
        copy != null -> null
        state.answer?.rulesChanged == true -> SheetBanner.RulesChanged
        state.answer?.status == CharacterStatus.UNAVAILABLE -> SheetBanner.RulesUnavailable
        state.play?.ready == false -> SheetBanner.Incomplete
        else -> null
    }
}

/** The sheet is dimmed while the rules changed or are unavailable: readable, not usable. */
fun sheetDimmed(state: CharacterSessionState): Boolean =
    state.answer?.rulesChanged == true || state.answer?.status == CharacterStatus.UNAVAILABLE

/** "Human · Paladin 5", or with several classes "Human · Paladin 4 / Warlock 1". */
fun classLine(header: SheetHeader): String =
    listOfNotNull(header.species, header.classes.joinToString(" / ") { "${it.name} ${it.level}" }.ifEmpty { null }).joinToString(" · ")

/** A modifier with its sign: "+3", "−1" (a true minus sign), "+0". */
fun signed(value: Int): String = if (value >= 0) "+$value" else "−${-value}"

/** How much of the hit point bar is current hit points and how much temporary ones, each 0..1. */
fun hitPointShares(header: SheetHeader): Pair<Float, Float> {
    if (header.maxHitPoints <= 0) return 0f to 0f
    val current = (header.hitPoints.toFloat() / header.maxHitPoints).coerceIn(0f, 1f)
    val temporary = (header.temporaryHitPoints.toFloat() / header.maxHitPoints).coerceIn(0f, 1f - current)
    return current to temporary
}

/** A key of the hit point keypad. */
sealed interface KeypadKey {
    data class Digit(val digit: Int) : KeypadKey

    data object Clear : KeypadKey

    data object Delete : KeypadKey
}

/** The keypad holds up to this many digits. */
const val KEYPAD_DIGITS = 4

/** The keypad's number after [key]; a leading zero is replaced, and it never grows past [KEYPAD_DIGITS] digits. */
fun pressKey(number: String, key: KeypadKey): String = when (key) {
    KeypadKey.Clear -> ""
    KeypadKey.Delete -> number.dropLast(1)
    is KeypadKey.Digit -> when {
        number == "0" -> key.digit.toString()
        number.length >= KEYPAD_DIGITS -> number
        else -> number + key.digit
    }
}

/** The amount the keypad's actions send; null while nothing is typed. */
fun keypadAmount(number: String): Int? = number.toIntOrNull()

/** The keypad's three actions. */
enum class HitPointAction { DAMAGE, HEAL, TEMPORARY }

/** Damage and healing need an amount above zero; temporary hit points take zero, which clears them. */
fun keypadAllows(action: HitPointAction, amount: Int?): Boolean =
    amount != null && (amount > 0 || action == HitPointAction.TEMPORARY)

fun hitPointChange(action: HitPointAction, amount: Int): PlayChange = when (action) {
    HitPointAction.DAMAGE -> PlayChange.Damage(amount)
    HitPointAction.HEAL -> PlayChange.Heal(amount)
    HitPointAction.TEMPORARY -> PlayChange.SetTemporaryHp(amount)
}

/**
 * Tells a screen's return to the foreground (after another screen or app)
 * from its first start, so the sheet loads again only on a return.
 */
class ReturnWatch {
    private var away = false

    fun stopped() {
        away = true
    }

    /** True when this start follows a stop. */
    fun started(): Boolean = away.also { away = false }
}

/** One row of the condition picker; [level] is the level the character has it at now. */
data class ConditionChoice(val id: String, val name: String, val maximumLevel: Int, val enabled: Boolean, val level: Int?) {
    /** A condition with levels, such as exhaustion, asks for one. */
    val levelled: Boolean get() = maximumLevel > 1
}

/** The picker's rows, from the rules' condition options; one the character cannot get is off. */
fun conditionChoices(options: List<ConditionOption>, active: List<ActiveCondition>): List<ConditionChoice> =
    options.map { option ->
        ConditionChoice(option.id, option.name, option.maximumLevel.coerceAtLeast(1), option.canAdd, active.firstOrNull { it.id == option.id }?.level)
    }

/**
 * Whether a record page offers "Open sheet": on a signed-in site, when the host
 * says the sheet service is offered, or when it cannot be asked and the phone
 * holds a copy of this character's sheet. Before the host answers, it does not.
 */
fun offersSheet(signedIn: Boolean, availability: ServiceAvailability?, hasCopy: Boolean): Boolean = signedIn && when (availability) {
    is ServiceAvailability.Available -> true
    is ServiceAvailability.Unknown -> hasCopy && when (availability.failure) {
        ServiceFailure.SignedOut, ServiceFailure.Forbidden, ServiceFailure.NotFound -> false
        else -> true
    }
    ServiceAvailability.NotOffered, ServiceAvailability.HostTooOld, null -> false
}
