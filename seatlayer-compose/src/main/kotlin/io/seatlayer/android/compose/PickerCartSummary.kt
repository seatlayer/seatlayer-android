package io.seatlayer.android.compose

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import io.seatlayer.android.SeatLayerPickerCartLanding
import io.seatlayer.android.SeatLayerPickerCartLine
import io.seatlayer.android.SeatLayerPickerSnapshot
import kotlinx.coroutines.flow.first

/** What the foot says about the cart: the same words on the phone and in the panel. */
internal data class PickerCartSummary(
    /** "2 tickets", "1 suite · 8 guests" or "No seats selected". */
    val count: String,
    /** The total, or nothing where there is none to state. */
    val total: String,
    /** The names of the seats, or null on an empty cart. */
    val seats: String?,
    /** Whether [count] is a phrase that may take a second line. */
    val wraps: Boolean,
    /** The event's date, where the row says that sales are closed. */
    val date: String? = null,
) {
    /** What a screen reader says. */
    val spoken: String get() = listOfNotNull(count, total.ifEmpty { null }, date).joinToString()
}

/** Reads what the buyer has agreed to; a seat whose card is still asking is left out. */
@Composable
internal fun pickerCartSummary(): PickerCartSummary {
    val scope = LocalSeatLayerPickerScope.current
    val snapshot = scope.state.snapshot
    val confirmed = scope.state.presentation.confirmedCart(snapshot)
    val totals = confirmed.totals
    val count = totals.quantity
    if (count == 0) {
        return PickerCartSummary(scope.strings.noSeatsSelected, total = "", seats = null, wraps = true)
    }
    // The page's own count, where it has a whole suite to count: a phrase, not
    // a number of tickets, so it may take a second line.
    val counted = scope.state.presentation.cartCountText
    val total = when {
        totals.hasMixedCurrencies -> ""
        // The lines of a suite carry parts of its price. Until the page has said
        // the whole of it, no total is true.
        confirmed.items.any { pickerSuiteBehind(it, snapshot)?.untold == true } -> ""
        else -> scope.pickerMoney(
            totals.total,
            totals.currency ?: snapshot?.currency.orEmpty(),
        )
    }
    return PickerCartSummary(
        count = counted ?: scope.strings.ticketCount(count),
        total = total,
        seats = pickerCartSeatLine(confirmed.items, snapshot, scope.strings),
        wraps = counted != null,
    )
}

/**
 * The seats under the count, as the hosted map writes them: the section once
 * when every ticket shares it, then each seat as row-seat ("Dress Circle · C-6,
 * D-7"). Seats that share their row too say it once as well ("Dress Circle ·
 * Row C · 6, 7").
 *
 * A table booked as one, a booth or a standing area is its own name, and the
 * same place stands once. So does a suite, which is never written as its seats.
 */
internal fun pickerCartSeatLine(
    items: List<SeatLayerPickerCartLine>,
    snapshot: SeatLayerPickerSnapshot?,
    strings: SeatLayerPickerStrings,
): String? {
    val lines = pickerSuitesAsOne(items)
    val hasSuite = lines.any { pickerSuiteBehind(it, snapshot) != null }
    val shared = lines.map { it.sectionLabel.orEmpty().trim() }.distinct()
        .singleOrNull()
        ?.takeIf { !hasSuite }
    val tables = lines.map { pickerCartTableName(it, pickerSeatBehind(it, snapshot?.selection.orEmpty()), strings) }
    val rows = lines.map { line ->
        pickerRowLabel(line.rowLabel, line.sectionLabel, pickerSectionCode(snapshot, line.sectionLabel))
    }
    val numbers = lines.map { it.seatNumber.orEmpty().trim() }
    if (shared != null && lines.size > 1 && rows.first().isNotEmpty() &&
        rows.distinct().size == 1 && numbers.all(String::isNotEmpty)
    ) {
        val seat = pickerSeatBehind(lines.first(), snapshot?.selection.orEmpty())
        val word = seat?.let { seatLayerRowWord(it, strings) } ?: strings.rowWord
        return listOf(
            shared,
            PickerCartFact(word, rows.first()).text,
            numbers.sortedWith(::pickerCompareSeats).joinToString(", "),
        ).filter(String::isNotEmpty).joinToString(PICKER_FACT_SEPARATOR)
    }
    val places = lines.mapIndexed { index, line ->
        val suite = pickerSuiteBehind(line, snapshot)
        if (suite != null) return@mapIndexed suite.name
        val place = tables[index]
            ?: listOf(rows[index], numbers[index]).filter(String::isNotEmpty).joinToString("-")
                .ifEmpty { line.displayLabel?.trim().orEmpty() }
                .ifEmpty { line.label.trim() }
        listOf(line.sectionLabel.orEmpty().trim().takeIf { shared == null }.orEmpty(), place)
            .filter(String::isNotEmpty)
            .joinToString(" ")
    }.filter(String::isNotEmpty).distinct()
    if (places.isEmpty()) return null
    return listOf(shared.orEmpty(), places.joinToString(", "))
        .filter(String::isNotEmpty)
        .joinToString(PICKER_FACT_SEPARATOR)
}

/**
 * The count and the total swelling once, when the ticket lands.
 *
 * Not on the press: the chip is still in the air then, and a total that has
 * already moved makes the flight look like a replay. The swell waits for the
 * landing the flight itself reports, and is skipped outright where the device
 * has asked for no animation.
 */
@Composable
internal fun pickerLandingSwell(token: String): Float {
    val scope = LocalSeatLayerPickerScope.current
    val reducedMotion = pickerReducedMotion()
    val landing by rememberUpdatedState(scope.state.presentation.cartLanding)
    var value by remember { mutableFloatStateOf(0f) }
    var last by remember { mutableStateOf(token) }
    LaunchedEffect(token) {
        if (token == last) return@LaunchedEffect
        last = token
        if (reducedMotion) return@LaunchedEffect
        // The landing goes on to its next step while the total swells, so it is waited for
        // here and is no key: as one it cut the swell off.
        snapshotFlow { landing }.first { it != SeatLayerPickerCartLanding.Flying }
        try {
            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = tween(durationMillis = SeatLayerMotionTokens.BUMP),
            ) { fraction, _ ->
                value = pickerSwellCurve(fraction)
            }
        } finally {
            value = 0f
        }
    }
    return value
}

/** Out to full at the peak, then back: a swell, not a step. */
internal fun pickerSwellCurve(fraction: Float): Float {
    val peak = CartSheetLiterals.SWELL_PEAK
    return if (fraction <= peak) fraction / peak else (1f - fraction) / (1f - peak)
}
