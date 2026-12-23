package io.seatlayer.android.compose

import io.seatlayer.android.SeatLayerPickerCartLine
import io.seatlayer.android.SeatLayerPickerSeatSuite
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerPickerSnapshot
import io.seatlayer.android.SeatLayerPickerSuite

/*
 * One event that sells Suite 4 as a whole: twelve seats, a price for all of
 * them, and seats that would cost something else on their own.
 */

internal fun evidenceSuite(): SeatLayerPickerSuite = SeatLayerPickerSuite(
    id = "suite-4",
    name = "Suite 4",
    guests = SUITE_SEATS,
    guestsText = "12 guests",
    kindText = "Whole suite",
    placeText = "Rows A–B, seats 1–6",
    includedText = "Private bar and parking",
    addText = "Add suite",
    removeText = "Remove suite",
    price = 3_000.0,
    currency = "USD",
    labels = (1..SUITE_SEATS).map(::suiteSeatLabel),
    seatIds = (1..SUITE_SEATS).map { "suite-4:$it" },
)

/** Seat [number] of the suite, with everything one seat says that its suite must not. */
internal fun evidenceSuiteSeat(number: Int = 1): SeatLayerPickerSelectedSeat =
    SeatLayerPickerSelectedSeat(
        id = "suite-4:$number",
        label = suiteSeatLabel(number),
        displayLabel = "Suite 4 · Row A · Seat $number",
        displayType = "seat",
        objectId = "suite-4:$number",
        objectType = "seat",
        bookingMode = null,
        sectionLabel = "Suite 4",
        rowLabel = "A",
        seatNumber = "$number",
        categoryKey = "premium",
        price = 145.0,
        currency = "USD",
        tiers = emptyList(),
        tierId = null,
        accessibility = listOf("aisle-seat"),
        wheelchairSpaceType = null,
        quantity = 1,
        capacity = null,
        minOccupancy = null,
        maxOccupancy = null,
        suite = SeatLayerPickerSeatSuite("suite-4", "Suite 4", SUITE_SEATS),
    )

internal fun evidenceSuiteLines(): List<SeatLayerPickerCartLine> = (1..SUITE_SEATS).map { number ->
    evidenceTicketLine(suiteSeatLabel(number), "Suite 4", "A", "$number").copy(
        seatId = "suite-4:$number",
        categoryKey = "premium",
        unitPrice = 250.0,
        suiteId = "suite-4",
        suite = SeatLayerPickerSeatSuite("suite-4", "Suite 4", SUITE_SEATS),
    )
}

/** A ticket sold on its own. */
internal fun evidenceTicketLine(
    label: String,
    section: String,
    row: String,
    number: String,
): SeatLayerPickerCartLine = SeatLayerPickerCartLine(
    lineKey = "row-$row",
    label = label,
    displayLabel = null,
    displayType = "seat",
    objectId = "seat-$label",
    objectType = "seat",
    categoryKey = "standard",
    tierId = null,
    unitPrice = 78.0,
    currency = "USD",
    quantity = 1,
    seatId = "seat-$label",
    sectionLabel = section,
    rowLabel = row,
    seatNumber = number,
)

/** This snapshot with the suite in the cart, after one ticket of its own. */
internal fun SeatLayerPickerSnapshot.withSuite(
    selection: List<SeatLayerPickerSelectedSeat> = emptyList(),
    told: Boolean = true,
): SeatLayerPickerSnapshot {
    val lines = listOf(evidenceTicketLine("A-12", "Section 102", "A", "12")) + evidenceSuiteLines()
    return copy(
        selection = selection,
        cartLines = lines,
        ticketCount = lines.size,
        cartTotal = 3_078.0,
        suites = if (told) listOf(evidenceSuite()) else emptyList(),
        cartCountText = "1 suite · 12 guests, 1 ticket",
    )
}

private fun suiteSeatLabel(number: Int): String = "S4-A-$number"

private const val SUITE_SEATS = 12
