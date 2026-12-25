package io.seatlayer.android.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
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
    SeatTierChoices(seat, selectedTierId, onTierSelected, modifier, enabled)
}

/** The ticket types of [seat], as rows. */
@Composable
internal fun SeatTierChoices(
    seat: SeatLayerPickerSelectedSeat,
    selectedTierId: String?,
    onTierSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showPrice: Boolean = true,
) {
    val snapshot = LocalSeatLayerPickerScope.current.state.snapshot
    TierChoices(
        tiers = seat.tiers,
        selectedTierId = selectedTierId,
        currency = seat.currency,
        enabled = enabled,
        modifier = modifier,
        showPrice = showPrice,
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
    showPrice: Boolean = true,
    offerOf: (tierId: String) -> SeatLayerPriceOffer? = { null },
    onTierSelected: (String) -> Unit,
) {
    val scope = LocalSeatLayerPickerScope.current
    val group = scope.strings.ticketType
    Column(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup()
            // The rows say what they are. What they are together is only spoken.
            .semantics { contentDescription = group },
        verticalArrangement = Arrangement.spacedBy(SeatLayerSizeTokens.CONFIRM_TIER_GAP.dp),
    ) {
        tiers.forEach { tier ->
            TierRow(
                tier = tier,
                price = if (showPrice) {
                    scope.pickerMoney(tier.price, tier.currency ?: currency)
                } else {
                    null
                },
                offer = offerOf(tier.id),
                selected = tier.id == selectedTierId,
                enabled = enabled,
                onSelected = { onTierSelected(tier.id) },
            )
        }
    }
}

/**
 * What a ticket type has to say for itself: the organizer's own sentence, or who a
 * companion ticket is for.
 */
internal fun SeatLayerPickerCategoryTier.guidance(strings: SeatLayerPickerStrings): String? =
    buyerMessage?.trim()?.ifEmpty { null }
        ?: strings.tierCompanionGuidance.takeIf { restriction == "companion" }

/**
 * One ticket type and its price. The chosen one has a filled mark and a ring in the
 * accent. An accent too close to the card's colour draws both in its readable shade.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TierRow(
    tier: SeatLayerPickerCategoryTier,
    price: String?,
    offer: SeatLayerPriceOffer?,
    selected: Boolean,
    enabled: Boolean,
    onSelected: () -> Unit,
) {
    val scope = LocalSeatLayerPickerScope.current
    val theme = scope.theme
    val ground = pickerQuietGround(theme)
    val mark = pickerReadableAccent(theme.accent, theme.text, ground, floor = PICKER_MARK_CONTRAST)
    val shape = RoundedCornerShape(scope.styles.radiusOr(SeatLayerRadiusTokens.CONFIRM_TIER.dp))
    val name = tierStyle(SeatLayerSizeTokens.CONFIRM_TIER_FONT_SIZE, FontWeight.W600)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ground)
            .then(if (selected) Modifier.border(CHOSEN_RING, mark, shape) else Modifier)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onSelected,
            )
            .heightIn(min = SeatLayerSizeTokens.CONFIRM_TIER_HEIGHT.dp)
            .padding(
                horizontal = SeatLayerSizeTokens.CONFIRM_TIER_PAD_X.dp,
                vertical = SeatLayerSizeTokens.CONFIRM_TIER_PAD_Y.dp,
            ),
        horizontalArrangement = Arrangement.spacedBy(SeatLayerSizeTokens.CONFIRM_TIER_MARK_GAP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(SeatLayerSizeTokens.CONFIRM_TIER_MARK.dp)
                .border(
                    width = if (selected) CHOSEN_MARK else IDLE_MARK,
                    color = if (selected) mark else theme.mutedText,
                    shape = CircleShape,
                ),
        )
        Column(Modifier.weight(1f)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                SeatLayerPickerText(tier.name, style = name)
                offer?.name?.let {
                    PickerOfferBadge(it, offer.earlyBird, pickerInkOnQuiet(theme, theme.accent))
                }
            }
            tier.guidance(scope.strings)?.let {
                SeatLayerPickerText(
                    it,
                    modifier = Modifier.padding(top = 2.dp),
                    style = tierStyle(SeatLayerSizeTokens.CONFIRM_TIER_NOTE_FONT_SIZE, FontWeight.W400)
                        .copy(color = pickerInkOnQuiet(theme, theme.mutedText)),
                )
            }
        }
        if (price != null) {
            SeatLayerPickerText(
                price,
                maxLines = 1,
                softWrap = false,
                style = name.copy(fontFeatureSettings = TABULAR_FIGURES),
            )
        }
    }
}

@Composable
private fun tierStyle(size: Float, weight: FontWeight): TextStyle {
    val theme = LocalSeatLayerPickerScope.current.theme
    return LocalTextStyle.current.copy(
        color = theme.text,
        fontSize = size.sp,
        fontWeight = weight,
        fontFamily = theme.fontFamily,
        lineHeight = 1.3.em,
        lineHeightStyle = PICKER_WHOLE_LINES,
    )
}

private val CHOSEN_RING = 2.dp
private val CHOSEN_MARK = 6.dp
private val IDLE_MARK = 2.dp
