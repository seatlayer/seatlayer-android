package io.seatlayer.android.compose

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.seatlayer.android.SeatLayerPickerCategoryTier
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerPriceOffer
import io.seatlayer.android.priceOfferOf
import kotlinx.coroutines.launch

@Composable
public fun SeatLayerPickerTierSelector(
    seat: SeatLayerPickerSelectedSeat,
    modifier: Modifier = Modifier,
) {
    val scope = LocalSeatLayerPickerScope.current
    // A whole suite is sold as one, whatever its seats would offer on their own.
    if (seat.tiers.size < 2 || seat.suite != null) return
    val coroutineScope = rememberCoroutineScope()
    var selectedTierId by remember(seat.id, seat.tierId) {
        mutableStateOf(seat.tierId ?: seat.tiers.first().id)
    }
    SeatLayerPickerTierChoices(
        seat = seat,
        selectedTierId = selectedTierId,
        modifier = modifier,
        onTierSelected = { tierId ->
            selectedTierId = tierId
            coroutineScope.launch {
                scope.performAction { scope.controller.setSeatTier(seat.id, tierId) }
            }
        },
    )
}

/** Visible native radio choices matching the ready picker tier decision. */
@Composable
public fun SeatLayerPickerTierChoices(
    seat: SeatLayerPickerSelectedSeat,
    selectedTierId: String?,
    onTierSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val snapshot = LocalSeatLayerPickerScope.current.state.snapshot
    TierChoices(
        tiers = seat.tiers,
        selectedTierId = selectedTierId,
        currency = seat.currency,
        enabled = enabled,
        modifier = modifier,
        // A seat's own ticket types do not say what is on offer; its category's do.
        offerOf = { tierId -> snapshot?.priceOfferOf(seat.categoryKey, tierId) },
        onTierSelected = onTierSelected,
    )
}

@Composable
internal fun TierChoices(
    tiers: List<SeatLayerPickerCategoryTier>,
    selectedTierId: String?,
    currency: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    offerOf: (tierId: String) -> SeatLayerPriceOffer? = { null },
    onTierSelected: (String) -> Unit,
) {
    val scope = LocalSeatLayerPickerScope.current
    Column(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(SeatLayerSizeTokens.CONFIRM_TIER_GAP.dp),
    ) {
        tiers.forEach { tier ->
            TierRow(
                tier = tier,
                price = scope.moneyFormatter.format(tier.price, tier.currency ?: currency),
                offer = offerOf(tier.id),
                selected = tier.id == selectedTierId,
                enabled = enabled,
                onSelected = { onTierSelected(tier.id) },
            )
        }
    }
}

/**
 * One ticket type and its price. The chosen one wears the accent on its edge, in
 * a rail at its start and in a tint, so it is told apart by more than a colour. An
 * accent too close to the card's colour marks the row in its readable shade.
 */
@Composable
private fun TierRow(
    tier: SeatLayerPickerCategoryTier,
    price: String,
    offer: SeatLayerPriceOffer?,
    selected: Boolean,
    enabled: Boolean,
    onSelected: () -> Unit,
) {
    val scope = LocalSeatLayerPickerScope.current
    val theme = scope.theme
    val guidance = tier.buyerMessage?.takeIf(String::isNotBlank)
        ?: scope.strings.tierCompanionGuidance.takeIf { tier.restriction == "companion" }
    val chosen = pickerWash(theme.accent, CHOSEN_WASH, theme.surface)
    val ground = if (selected) chosen else pickerWash(theme.background, ROW_WASH, theme.surface)
    val mark = pickerReadableAccent(theme.accent, theme.text, chosen, floor = PICKER_MARK_CONTRAST)
    Surface(
        onClick = onSelected,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                role = Role.RadioButton
                this.selected = selected
            },
        shape = RoundedCornerShape(scope.styles.buttonRadius),
        color = ground,
        contentColor = theme.text,
        border = BorderStroke(1.dp, if (selected) mark else theme.divider),
    ) {
        Row(
            modifier = Modifier
                .drawBehind {
                    if (!selected) return@drawBehind
                    val rail = RAIL_WIDTH.toPx()
                    val start = if (layoutDirection == LayoutDirection.Rtl) size.width - rail else 0f
                    drawRect(mark, Offset(start, 0f), Size(rail, size.height))
                }
                .heightIn(min = SeatLayerSizeTokens.CONFIRM_TIER_HEIGHT.dp)
                .padding(horizontal = ROW_PAD_X, vertical = ROW_PAD_Y),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                SeatLayerPickerText(
                    tier.name,
                    color = theme.text,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.W800,
                    style = LocalTextStyle.current.copy(lineHeight = 1.3.em),
                )
                offer?.name?.let { name ->
                    PickerOfferBadge(
                        name = name,
                        earlyBird = offer.earlyBird,
                        color = pickerOfferInk(theme, ground),
                    )
                }
                guidance?.let {
                    SeatLayerPickerText(
                        it,
                        // Once it is chosen its condition is what the buyer agrees
                        // to, so it takes the full ink.
                        color = if (selected) theme.text else theme.mutedText,
                        fontSize = 10.5.sp,
                        style = LocalTextStyle.current.copy(lineHeight = 1.3.em),
                    )
                }
            }
            Spacer(Modifier.width(ROW_PAD_X))
            SeatLayerPickerText(
                price,
                color = theme.text,
                fontSize = 13.sp,
                fontWeight = FontWeight.W800,
                maxLines = 1,
                softWrap = false,
                style = LocalTextStyle.current.copy(fontFeatureSettings = TABULAR_FIGURES),
            )
        }
    }
}

private const val CHOSEN_WASH = 0.13f
private const val ROW_WASH = 0.72f
private val RAIL_WIDTH = 3.dp
private val ROW_PAD_X = 10.dp
private val ROW_PAD_Y = 7.dp
