package io.seatlayer.android.compose

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerScreenPoint
import io.seatlayer.android.SeatLayerPickerSeatCommercial
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerPickerThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/**
 * Reference images of the seat card, the level button and the cart, on a phone
 * and on a tablet.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SeatLayerPickerLookGoldenTest {
    @get:Rule
    public val composeRule = createComposeRule()

    @Test
    public fun cardLight() {
        card(LIGHT, simpleSeat(), "seat-card-simple-light")
    }

    @Test
    public fun cardDark() {
        card(DARK, simpleSeat(), "seat-card-simple-dark")
    }

    @Test
    public fun cardWithNotesLight() {
        card(LIGHT, notedSeat(), "seat-card-notes-light")
    }

    @Test
    public fun cardWithNotesDark() {
        card(DARK, notedSeat(), "seat-card-notes-dark")
    }

    @Test
    public fun cardInLargeText() {
        card(LIGHT, longSeat(), "seat-card-large-text", fontScale = 2f)
    }

    @Test
    public fun cardWithTicketTypesInLargeText() {
        card(LIGHT, notedSeat(), "seat-card-types-large-text", fontScale = LARGE)
    }

    @Test
    public fun cardOnAShortScreen() {
        RuntimeEnvironment.setQualifiers("+w360dp-h560dp")
        card(LIGHT, notedSeat(), "seat-card-short-screen", fontScale = LARGE)
    }

    @Test
    public fun cardFromRightToLeft() {
        card(LIGHT, longSeat(), "seat-card-rtl", direction = LayoutDirection.Rtl)
    }

    @Test
    public fun cardInTheSceneLight() {
        card(LIGHT, simpleSeat(), "seat-card-3d-light", PickerEvidenceScenario.Venue3D)
    }

    @Test
    public fun cardInTheSceneDark() {
        card(DARK, simpleSeat(), "seat-card-3d-dark", PickerEvidenceScenario.Venue3D)
    }

    @Test
    public fun tabletCardLight() {
        tablet()
        card(LIGHT, simpleSeat(TABLET_SEAT), "wide-seat-card-light")
    }

    @Test
    public fun tabletCardDark() {
        tablet()
        card(DARK, notedSeat(TABLET_SEAT), "wide-seat-card-dark")
    }

    @Test
    public fun tabletCardInLargeText() {
        tablet()
        card(LIGHT, notedSeat(TABLET_SEAT), "wide-seat-card-large-text", fontScale = LARGE)
    }

    @Test
    public fun tabletCardOnAShortScreen() {
        RuntimeEnvironment.setQualifiers("+sw600dp-w1024dp-h600dp-land")
        // Near the top of the map, so the room under it is what the card gets.
        val high = SeatLayerPickerScreenPoint(330.0, 90.0)
        card(LIGHT, notedSeat(high), "wide-seat-card-short-screen", fontScale = LARGE)
    }

    @Test
    public fun tabletEmptyLight() {
        tablet()
        show(PickerEvidenceScenario.SectionFocus, LIGHT, SeatLayerPickerPresentationState())
        composeRule.captureReference("wide-empty-light")
    }

    @Test
    public fun tabletEmptyDark() {
        tablet()
        show(PickerEvidenceScenario.SectionFocus, DARK, SeatLayerPickerPresentationState())
        composeRule.captureReference("wide-empty-dark")
    }

    @Test
    public fun tabletLoading() {
        tablet()
        show(PickerEvidenceScenario.Loading, LIGHT, SeatLayerPickerPresentationState())
        composeRule.captureReference("wide-loading-light")
    }

    @Test
    public fun tabletCartInLargeText() {
        tablet()
        show(PickerEvidenceScenario.Cart, LIGHT, SeatLayerPickerPresentationState(), LARGE)
        composeRule.captureReference("wide-cart-large-text")
    }

    @Test
    public fun tabletCartFromRightToLeft() {
        tablet()
        show(
            PickerEvidenceScenario.Cart,
            LIGHT,
            SeatLayerPickerPresentationState(),
            direction = LayoutDirection.Rtl,
        )
        composeRule.captureReference("wide-cart-rtl")
    }

    @Test
    public fun tabletSceneLight() {
        tablet()
        show(PickerEvidenceScenario.Venue3D, LIGHT, SeatLayerPickerPresentationState())
        composeRule.captureReference("wide-3d-light")
    }

    @Test
    public fun tabletCartLight() {
        tablet()
        show(PickerEvidenceScenario.Cart, LIGHT, SeatLayerPickerPresentationState())
        composeRule.captureReference("wide-cart-light")
    }

    @Test
    public fun tabletCartDark() {
        tablet()
        show(PickerEvidenceScenario.Cart, DARK, SeatLayerPickerPresentationState())
        composeRule.captureReference("wide-cart-dark")
    }

    @Test
    public fun levelListLight() {
        levelList(LIGHT, "level-list-light")
    }

    @Test
    public fun levelListDark() {
        levelList(DARK, "level-list-dark")
    }

    private fun levelList(mode: SeatLayerPickerThemeMode, name: String) {
        val scenario = PickerEvidenceScenario.SectionFocus
        composeRule.showWholePicker(
            pickerEvidenceScope(scenario, mode, snapshotEdit = {
                it.copy(map = it.map.copy(floorMode = "single"))
            }),
            scenario,
        )
        composeRule.onNodeWithContentDescription("Floor, Lower").performClick()
        composeRule.settle()
        composeRule.captureScreenReference(name)
    }

    @Test
    public fun mapOfAVenueWithoutAccessibleSeats() {
        val scenario = PickerEvidenceScenario.Overview
        composeRule.showWholePicker(
            pickerEvidenceScope(
                scenario,
                LIGHT,
                snapshotEdit = { it.copy(map = it.map.copy(accessNeeds = emptyList())) },
            ),
            scenario,
        )
        composeRule.onNodeWithContentDescription("Display options").assertExists()
        composeRule.captureReference("map-display-options-light")
    }

    private fun card(
        mode: SeatLayerPickerThemeMode,
        seat: SeatLayerPickerSelectedSeat,
        name: String,
        scenario: PickerEvidenceScenario = PickerEvidenceScenario.Confirmation,
        fontScale: Float = 1f,
        direction: LayoutDirection = LayoutDirection.Ltr,
    ) {
        show(scenario, mode, SeatLayerPickerPresentationState(candidateSeat = seat), fontScale, direction)
        composeRule.captureReference(name)
    }

    private fun show(
        scenario: PickerEvidenceScenario,
        mode: SeatLayerPickerThemeMode,
        presentation: SeatLayerPickerPresentationState,
        fontScale: Float = 1f,
        direction: LayoutDirection = LayoutDirection.Ltr,
    ) {
        composeRule.showWholePicker(
            pickerEvidenceScope(scenario, mode, presentationOverride = presentation),
            scenario,
            fontScale,
            direction,
        )
    }

    private fun tablet() = RuntimeEnvironment.setQualifiers("+sw820dp-w1180dp-h820dp-land")

    /** A seat with one price. */
    private fun simpleSeat(at: SeatLayerPickerScreenPoint = PHONE_SEAT) = evidenceCardSeat().copy(
        tiers = emptyList(),
        tierId = null,
        accessibility = emptyList(),
        screenPoint = at,
    )

    /** A seat with ticket types, and with what the organizer says about it. */
    private fun notedSeat(at: SeatLayerPickerScreenPoint = PHONE_SEAT) = evidenceCardSeat().copy(
        accessibility = emptyList(),
        commercial = SeatLayerPickerSeatCommercial(
            restrictedView = true,
            obstructedView = false,
            premium = false,
            organizerNote = "Pillar at the aisle end.",
        ),
        screenPoint = at,
    )

    /** A seat whose section takes more than one line beside its price. */
    private fun longSeat() = simpleSeat().copy(sectionLabel = "Upper Grand Circle Left")

    private companion object {
        val LIGHT = SeatLayerPickerThemeMode.Light
        val DARK = SeatLayerPickerThemeMode.Dark
        const val LARGE = 1.6f

        /** Where the still map draws its chosen seats. */
        val PHONE_SEAT = SeatLayerPickerScreenPoint(185.0, 266.0)
        val TABLET_SEAT = SeatLayerPickerScreenPoint(400.0, 266.0)
    }
}
