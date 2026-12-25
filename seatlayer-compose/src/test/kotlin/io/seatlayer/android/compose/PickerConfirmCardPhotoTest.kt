package io.seatlayer.android.compose

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerSeatConfidence
import io.seatlayer.android.SeatLayerPickerSeatViewThumbnail
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/**
 * The authored photograph, the sight line printed on it, and the honest line
 * about a view that was modelled rather than photographed.
 *
 * All three are present-only and all three are gated on the runtime saying it
 * reports them: an unadvertised capability is a feature NOT OFFERED, never an
 * empty frame and never an error.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PickerConfirmCardPhotoTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en-US")

    @Test
    fun thePhotographCarriesTheWayInAndTheMeasuredLine() {
        card(seat = seat(thumbnail = THUMB, sightlineMetres = 22.0), photograph = true)

        composeRule.onNodeWithContentDescription(strings.viewFromThisSeat).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(strings.lookAround).assertIsDisplayed()
        composeRule.onNodeWithText(strings.sightline("22")).assertIsDisplayed()
    }

    @Test
    fun theFigureIsPrintedTheWayTheRuntimeRoundedIt() {
        assertEquals("22", seatLayerSightlineFigure(22.0))
        assertEquals("7.4", seatLayerSightlineFigure(7.4))
        assertEquals("0", seatLayerSightlineFigure(0.0))
    }

    @Test
    fun noPhotographMeansNoFrameAndNoLineRatherThanAPlaceholder() {
        // A runtime that names no photograph on this seat. The measured line
        // stands on the picture, so it leaves with it: a lone measured line is not
        // worth a row of its own on a phone.
        card(seat = seat(sightlineMetres = 22.0), photograph = true)

        noFrame()
        composeRule.onNodeWithText(strings.sightline("22")).assertDoesNotExist()
        // The 3D way in keeps its full target: it stands beside the answer.
        composeRule.onNodeWithContentDescription(strings.lookAround).assertIsDisplayed()
    }

    @Test
    fun aRuntimeThatDoesNotReportThemIsACardWithoutThem() {
        // The fields are not read at all without the capability, even when the
        // seat carries them.
        card(
            seat = seat(
                thumbnail = THUMB,
                sightlineMetres = 22.0,
                confidence = CONFIDENCE,
            ),
            photograph = false,
            inScene = true,
        )

        noFrame()
        composeRule.onNodeWithText(strings.sightline("22")).assertDoesNotExist()
        composeRule.onNodeWithText(CONFIDENCE.headline).assertDoesNotExist()
    }

    @Test
    fun theDisclosureIsASentenceWhereTheHostCanOpenNothing() {
        card(seat = seat(confidence = CONFIDENCE), photograph = true, inScene = true)

        // The headline and the detail ARE the information, and there is nothing to open.
        composeRule.onNodeWithText(CONFIDENCE.headline).assertIsDisplayed()
        composeRule.onNodeWithText(CONFIDENCE.reality, substring = true).assertIsDisplayed()
        composeRule.onAllNodesWithText(strings.passport, substring = true).assertCountEquals(0)
        composeRule.onAllNodes(hasText(CONFIDENCE.headline) and hasClickAction())
            .assertCountEquals(0)
    }

    @Test
    fun theDisclosureIsAButtonWhereTheHostTookThePassportCallback() {
        val opened = mutableListOf<SeatLayerPickerSeatConfidence>()
        card(
            seat = seat(confidence = CONFIDENCE),
            photograph = true,
            inScene = true,
            callbacks = SeatLayerPickerCallbacks(onSeatConfidence = opened::add),
        )

        composeRule.onNodeWithText(strings.passport, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText(CONFIDENCE.headline).performClick()
        assertEquals(listOf(CONFIDENCE), opened)
    }

    @Test
    fun theDisclosureIsOfTheModelAndNotOfTheMap() {
        card(seat = seat(confidence = CONFIDENCE), photograph = true)

        composeRule.onNodeWithText(CONFIDENCE.headline).assertDoesNotExist()
    }

    @Test
    fun halfADisclosureIsNoDisclosure() {
        // The decoder is the gate — every prose field or nothing — so the card
        // is only ever handed a whole one, and a seat with none draws none.
        card(
            seat = seat(confidence = null),
            photograph = true,
            inScene = true,
            callbacks = SeatLayerPickerCallbacks(onSeatConfidence = { _ -> }),
        )

        composeRule.onNodeWithText(CONFIDENCE.headline).assertDoesNotExist()
        composeRule.onNodeWithText(strings.passport, useUnmergedTree = true).assertDoesNotExist()
    }

    private fun noFrame() =
        composeRule.onAllNodesWithTag(PICKER_SEAT_VIEW_TAG).assertCountEquals(0)

    private fun card(
        seat: SeatLayerPickerSelectedSeat,
        photograph: Boolean,
        inScene: Boolean = false,
        callbacks: SeatLayerPickerCallbacks = SeatLayerPickerCallbacks(),
    ) = composeRule.showSeatCard(
        evidenceCardScope(
            seat = seat,
            inScene = inScene,
            callbacks = callbacks,
            capabilities = if (photograph) listOf(THUMBNAIL_CAPABILITY) else emptyList(),
        ),
    )

    private fun seat(
        thumbnail: SeatLayerPickerSeatViewThumbnail? = null,
        sightlineMetres: Double? = null,
        confidence: SeatLayerPickerSeatConfidence? = null,
    ) = evidenceRowSeat().copy(
        seatViewThumbnail = thumbnail,
        sightlineMetres = sightlineMetres,
        seatViewConfidence = confidence,
    )

    private companion object {
        const val THUMBNAIL_CAPABILITY = "seat-view-thumbnail-v1"
        val THUMB = SeatLayerPickerSeatViewThumbnail(
            reference = "/pub/events/ev_android_visual_fixture/assets/seat-d3.jpg",
        )
        val CONFIDENCE = SeatLayerPickerSeatConfidence(
            headline = "Modelled from the venue plan",
            model = "Photogrammetry",
            reality = "Rebuilt from surveyed rows",
            coverage = "Every tier",
            provenance = "Venue-supplied drawings",
            freshness = "Checked this season",
        )
    }
}
