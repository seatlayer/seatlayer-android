package io.seatlayer.android.compose

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerCategoryTier
import io.seatlayer.android.SeatLayerPickerGeneralAdmissionArea
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerPrompt
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerPickerThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** Reference images of the seat card about standing tickets and about tables, and of a table in the cart. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SeatLayerPickerPlacesGoldenTest {
    @get:Rule
    public val composeRule = createComposeRule()

    @Test
    public fun standingTicketsLight() {
        captureStanding("places-card-light", SeatLayerPickerThemeMode.Light)
    }

    @Test
    public fun standingTicketsDark() {
        captureStanding("places-card-dark", SeatLayerPickerThemeMode.Dark)
    }

    @Test
    public fun standingTicketsOnATablet() {
        RuntimeEnvironment.setQualifiers("+sw820dp-w1180dp-h820dp-land")
        captureStanding("wide-places-card-light", SeatLayerPickerThemeMode.Light)
    }

    @Test
    public fun tableForAParty() {
        captureTable("table-card-light", table(), more = 2)
    }

    @Test
    public fun tableSoldWhole() {
        captureTable("table-card-whole-dark", table(evidenceWholeTable(), mode = SeatLayerPickerThemeMode.Dark))
    }

    @Test
    public fun otherGuestsForATableInTheCart() {
        captureTable("table-card-change-light", table(evidencePartyTable(guests = 4), inCart = true), more = 1)
    }

    @Test
    public fun tableInTheCart() {
        captureTable(
            "cart-table-light",
            TablePage(evidencePartyTable(guests = 4), inCart = true, asks = null, expanded = true),
        )
    }

    private fun captureStanding(name: String, mode: SeatLayerPickerThemeMode) {
        val scope = pickerEvidenceScope(
            scenario = PickerEvidenceScenario.SectionFocus,
            themeMode = mode,
            presentationOverride = SeatLayerPickerPresentationState(
                activePrompt = SeatLayerPickerPrompt.GeneralAdmission(FLOOR),
            ),
            extraCommands = listOf("picker.holdGA"),
            snapshotEdit = {
                it.copy(
                    cartLines = emptyList(),
                    ticketCount = 0,
                    maxSelection = 10,
                    generalAdmissionAreas = listOf(FLOOR),
                )
            },
        )
        composeRule.showWholePicker(scope, PickerEvidenceScenario.SectionFocus)
        press("More tickets")
        composeRule.settle()
        composeRule.captureReference(name)
    }

    private fun table(
        table: SeatLayerPickerSelectedSeat = evidencePartyTable(),
        inCart: Boolean = false,
        mode: SeatLayerPickerThemeMode = SeatLayerPickerThemeMode.Light,
    ) = TablePage(
        table = table,
        inCart = inCart,
        mode = mode,
        capabilities = listOf("seat-still-3d-v1", "seat-still-map-v1"),
        edit = { it.copy(capabilities = it.capabilities + "seatStillOnMap") },
    )

    private fun captureTable(name: String, page: TablePage, more: Int = 0) {
        composeRule.showWholePicker(page.scope, PickerEvidenceScenario.SectionFocus)
        repeat(more) { press("More guests") }
        composeRule.settle()
        composeRule.captureReference(name)
    }

    private fun press(name: String) {
        composeRule.onNode(
            hasContentDescription(name) and
                hasAnyAncestor(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions)),
        ).performClick()
    }

    private companion object {
        val FLOOR = SeatLayerPickerGeneralAdmissionArea(
            id = "floor",
            label = "dance-floor",
            capacity = 600,
            available = 600,
            categoryKey = "standard",
            price = 25.0,
            currency = "EUR",
            tiers = listOf(tier("standard", "Standard", 25.0), tier("student", "Student", 18.0)),
            displayLabel = "Dance Floor",
            displayType = "Standing area",
            entrance = "Gate C",
            wheelchairPlaces = 8,
            wheelchairAvailable = 8,
        )

        fun tier(id: String, name: String, price: Double) = SeatLayerPickerCategoryTier(
            id = id,
            name = name,
            price = price,
            currency = "EUR",
            buyerMessage = null,
            restriction = null,
        )
    }
}
