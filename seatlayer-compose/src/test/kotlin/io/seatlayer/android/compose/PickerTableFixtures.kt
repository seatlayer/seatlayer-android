package io.seatlayer.android.compose

import io.seatlayer.android.SeatLayerPickerCardIntent
import io.seatlayer.android.SeatLayerPickerCartLine
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerPrompt
import io.seatlayer.android.SeatLayerPickerScreenPoint
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerPickerSnapshot
import io.seatlayer.android.SeatLayerPickerThemeMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Table V6, which is sold as one to two to six guests at 50 each. */
internal fun evidencePartyTable(guests: Int = 2): SeatLayerPickerSelectedSeat = evidenceRowSeat().copy(
    id = "t6",
    label = "V6",
    displayLabel = "V6",
    objectId = "t6",
    objectType = "table",
    displayType = null,
    categoryKey = "premium",
    sectionLabel = "Main Floor",
    rowLabel = "V6",
    seatNumber = null,
    price = 50.0,
    currency = "EUR",
    quantity = guests,
    capacity = 6,
    minOccupancy = 2,
    maxOccupancy = 6,
    bookingMode = "variable",
    screenPoint = SeatLayerPickerScreenPoint(180.0, 260.0),
)

/** The same table, sold with all its chairs. */
internal fun evidenceWholeTable(): SeatLayerPickerSelectedSeat =
    evidencePartyTable(guests = 6).copy(bookingMode = "whole", minOccupancy = 6)

/** The cart line of [table] for the guests it has. */
internal fun evidenceTableLine(table: SeatLayerPickerSelectedSeat): SeatLayerPickerCartLine =
    evidenceTicketLine("V6", "Main Floor", "V6", "").copy(
        objectType = "table",
        objectId = table.id,
        seatId = table.id,
        seatNumber = null,
        categoryKey = table.categoryKey,
        quantity = table.quantity ?: 1,
        unitPrice = 50.0,
        currency = "EUR",
        tierId = table.tierId,
    )

/** A page that has [table], counts it for the guests it is told, and says what it was [sent]. */
internal class TablePage(
    private val table: SeatLayerPickerSelectedSeat = evidencePartyTable(),
    private val inCart: Boolean = false,
    private val options: SeatLayerPickerOptions = SeatLayerPickerOptions(),
    private val scenario: PickerEvidenceScenario = PickerEvidenceScenario.SectionFocus,
    private val mode: SeatLayerPickerThemeMode = SeatLayerPickerThemeMode.Light,
    private val capabilities: List<String> = emptyList(),
    /** What the card asks when the picker opens. Null is no card. */
    private val asks: SeatLayerPickerCardIntent? =
        if (inCart) SeatLayerPickerCardIntent.Remove else SeatLayerPickerCardIntent.Add,
    private val expanded: Boolean = false,
    private val edit: (SeatLayerPickerSnapshot) -> SeatLayerPickerSnapshot = { it },
) {
    val sent = mutableListOf<String>()
    val selected = mutableListOf<SeatLayerPickerSelectedSeat>()
    val removed = mutableListOf<String>()

    /** What the page answers the number of guests with. A throw is a refusal. */
    var seats: suspend (guests: Int) -> Unit = { has(table.copy(quantity = it)) }

    val scope: SeatLayerPickerScope = pickerEvidenceScope(
        scenario = scenario,
        themeMode = mode,
        options = options,
        callbacks = SeatLayerPickerCallbacks(
            onSeatSelected = { selected += it },
            onSeatRemoved = { removed += it.label },
        ),
        extraCapabilities = capabilities,
        presentationOverride = presentation(),
        extraCommands = listOf(
            "picker.setTableQuantity",
            "picker.setSelectionFocus",
            "picker.deselectObjects",
        ),
        answer = ::answer,
        snapshotEdit = { snapshot ->
            edit(
                snapshot.copy(
                    selection = listOf(table),
                    cartLines = listOf(evidenceTableLine(table)),
                    ticketCount = table.quantity ?: 0,
                    maxSelection = 10,
                    // What a hold has when the picker opens was answered before.
                    hold = snapshot.hold.copy(active = inCart),
                ),
            )
        },
    )

    /** The page says that it has [table] now. */
    fun has(table: SeatLayerPickerSelectedSeat) = scope.changeEvidence { state ->
        val now = state.snapshot?.copy(
            selection = listOf(table),
            cartLines = listOf(evidenceTableLine(table)),
            ticketCount = table.quantity ?: 0,
        )
        val presentation = state.presentation
        state.copy(
            snapshot = now,
            presentation = if (presentation.pendingTable == null) {
                presentation
            } else {
                presentation.copy(pendingTable = table, activePrompt = SeatLayerPickerPrompt.Table(table))
            },
        )
    }

    fun told(command: String): List<String> =
        sent.filter { it.startsWith("$command ") }.map { it.removePrefix("$command ") }

    private suspend fun answer(command: String, payload: JsonElement?): JsonElement? {
        sent += "$command ${payload?.let(Json::encodeToString)}"
        if (command == "picker.seatStill") return evidenceStill()
        if (command == "picker.setTableQuantity") {
            seats(requireNotNull(payload).jsonObject.getValue("quantity").jsonPrimitive.content.toInt())
        }
        return null
    }

    private fun presentation() = when {
        asks == null -> SeatLayerPickerPresentationState(cartExpanded = expanded)
        asks == SeatLayerPickerCardIntent.Add && table.isVariableTable -> SeatLayerPickerPresentationState(
            pendingTable = table,
            activePrompt = SeatLayerPickerPrompt.Table(table),
        )
        else -> SeatLayerPickerPresentationState(
            candidateSeat = table,
            cardIntent = asks,
            cartExpanded = expanded,
        )
    }
}
