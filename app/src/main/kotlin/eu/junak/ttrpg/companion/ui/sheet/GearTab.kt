package eu.junak.ttrpg.companion.ui.sheet

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.outlined.Scale
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import eu.junak.ttrpg.companion.R
import eu.junak.ttrpg.companion.core.model.character.CharacterSheet
import eu.junak.ttrpg.companion.core.model.character.Coins
import eu.junak.ttrpg.companion.core.model.character.PlayChange
import eu.junak.ttrpg.companion.core.model.character.SheetGear
import eu.junak.ttrpg.companion.ui.components.GlanceCard
import eu.junak.ttrpg.companion.ui.components.GlanceCount
import eu.junak.ttrpg.companion.ui.components.GlanceMeter
import eu.junak.ttrpg.companion.ui.components.GlanceRow
import eu.junak.ttrpg.companion.ui.components.GlanceTile
import eu.junak.ttrpg.companion.ui.components.LinkRow
import eu.junak.ttrpg.companion.ui.components.ListRow
import eu.junak.ttrpg.companion.ui.components.SectionHeader
import eu.junak.ttrpg.companion.ui.theme.LocalSpacing

/**
 * The Gear tab: its glance card (carried weight, attuned items and coins),
 * quick-use items with Use, what is in hand, worn and carried, and the way to
 * all equipment on the website. A tap on a coin opens its pad and a tap on an
 * item its detail, which also counts the item. Coins, counts and quick use
 * change the sheet here; the rest of the equipment is edited on the website.
 */
@Composable
fun GearTab(sheet: CharacterSheet, actions: SheetActions) {
    val spacing = LocalSpacing.current
    val gear = sheet.gear
    val carried = carriedItems(gear.items)
    val worn = wornItems(gear)
    val hands = listOfNotNull(gear.mainHand?.let { it to R.string.sheet_main_hand }, gear.offHand?.let { it to R.string.sheet_off_hand })
    val details = LocalSheetDetails.current
    // The coin whose pad is open, by its code, so it shows the newest sheet and survives rotation.
    var coinPad by rememberSaveable { mutableStateOf<String?>(null) }
    fun open(itemId: String): () -> Unit = { details(DetailTarget(DetailKind.ITEM, itemId)) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = spacing.md, end = spacing.md, bottom = spacing.lg)) {
        item(key = "glance") { GearGlance(gear, actions.canWrite) { coinPad = it } }
        if (gear.quickUse.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.sheet_quick_use)) }
            items(gear.quickUse, key = { "quick:" + it.itemId }) { item ->
                ListRow(item.name, subtitle = itemPlace(item.container, item.quantity), onOpen = open(item.itemId)) {
                    OutlinedButton(onClick = { actions.play(PlayChange.ConsumeItem(item.itemId)) }, enabled = actions.canWrite && canUse(item)) {
                        Text(stringResource(R.string.sheet_use))
                    }
                }
            }
        }
        if (hands.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.sheet_in_hand)) }
            items(hands, key = { "hand:" + it.second }) { (held, hand) ->
                ListRow(held.name, compact = true, onOpen = open(held.itemId)) { RowValue(stringResource(hand)) }
            }
        }
        if (worn.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.sheet_worn)) }
            items(worn, key = { "worn:" + it.id }) { item ->
                ListRow(item.name, compact = true, onOpen = open(item.id)) { RowValue(itemPlace(item.container, item.quantity)) }
            }
        }
        if (carried.isNotEmpty()) item { SectionHeader(stringResource(R.string.sheet_carried)) }
        items(carried, key = { "item:" + it.id }) { item ->
            ListRow(item.name, compact = true, onOpen = open(item.id)) { RowValue(itemPlace(item.container, item.quantity)) }
        }
        item {
            LinkRow(stringResource(R.string.sheet_all_equipment), actions.openWebsite, subtitle = stringResource(R.string.sheet_all_equipment_text))
        }
    }
    coinStrip(gear.coins).firstOrNull { it.coin == coinPad }?.let { CoinSheet(it, actions) { coinPad = null } }
}

/**
 * The carried weight against what the character can carry, the attuned items
 * against the limit, and the five coins, zeros dimmed (a character without
 * money shows five zeros). A box the sheet has no value for is left out. A
 * coin the sheet takes a change of opens its pad through [onCoin].
 */
@Composable
private fun GearGlance(gear: SheetGear, canWrite: Boolean, onCoin: (String) -> Unit) {
    val spacing = LocalSpacing.current
    val locale = LocalConfiguration.current.locales[0]
    val share = weightShare(gear.carriedPounds, gear.capacityPounds)
    val attunement = gear.attunement
    GlanceCard {
        if (share != null || attunement != null) {
            GlanceRow {
                if (share != null) {
                    val carried = formatPounds(gear.carriedPounds ?: 0.0, locale)
                    val capacity = formatPounds(gear.capacityPounds ?: 0.0, locale)
                    GlanceMeter(
                        Icons.Outlined.Scale,
                        stringResource(R.string.sheet_carried_weight),
                        stringResource(R.string.sheet_weight, carried, capacity),
                        share,
                        stringResource(R.string.sheet_weight_description, carried, capacity),
                        Modifier.weight(1f).fillMaxHeight(),
                    )
                }
                if (attunement != null) {
                    GlanceTile(
                        Icons.Outlined.Diamond,
                        countOf(attunement.count, attunement.limit),
                        stringResource(R.string.sheet_attuned),
                        stringResource(R.string.sheet_attuned_description, attunement.count, attunement.limit),
                        (if (share != null) Modifier.widthIn(min = spacing.glanceSide) else Modifier.weight(1f)).fillMaxHeight(),
                    )
                }
            }
        }
        GlanceRow {
            coinStrip(gear.coins).forEach { coin ->
                val name = coinName(coin.coin)?.let { stringResource(it) } ?: coin.coin
                GlanceCount(
                    coin.amount.toString(),
                    coin.coin.uppercase(locale),
                    stringResource(R.string.sheet_coin_description, name, coin.amount.toString()),
                    Modifier.weight(1f).fillMaxHeight(),
                    dimmed = coin.amount == 0L,
                    onClick = if (canWrite && coin.canChange) ({ onCoin(coin.coin) }) else null,
                )
            }
        }
    }
}

/** Spends or adds an amount of one coin, counted on the coins the sheet has saved now. */
@Composable
private fun CoinSheet(coins: Coins, actions: SheetActions, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var number by rememberSaveable(coins.coin) { mutableStateOf("") }
    val amount = keypadAmount(number)
    val name = coinName(coins.coin)?.let { stringResource(it) } ?: coins.coin.uppercase(LocalConfiguration.current.locales[0])
    NumberPadSheet(number, { number = it }, stringResource(R.string.sheet_coins_now, coins.amount.toString()), onDismiss, title = name) {
        @Composable
        fun Action(action: CoinAction, label: Int, container: Color, content: Color, border: Color) =
            ActionKey(label, container, content, border, actions.canWrite && coinPadAllows(action, amount, coins), Modifier.weight(1f)) {
                amount?.let { actions.play(coinChange(coins.coin, action, it)) }
                onDismiss()
            }
        Action(CoinAction.SPEND, R.string.sheet_coins_spend, colors.primaryContainer, colors.onPrimaryContainer, colors.primary)
        Action(CoinAction.ADD, R.string.sheet_coins_add, colors.surfaceContainer, colors.onSurface, colors.outline)
    }
}

/** "Backpack · × 6", or "× 4" outside a container. */
@Composable
private fun itemPlace(container: String?, quantity: Int): String =
    listOfNotNull(container, stringResource(R.string.sheet_quantity, quantity)).joinToString(" · ")

/** A row's read-only value at its end, such as "Main hand". */
@Composable
internal fun RowValue(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
