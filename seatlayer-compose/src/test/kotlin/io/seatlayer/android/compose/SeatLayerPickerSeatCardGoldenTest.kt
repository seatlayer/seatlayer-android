package io.seatlayer.android.compose

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerCardIntent
import io.seatlayer.android.SeatLayerPickerScreenPoint
import io.seatlayer.android.SeatLayerPickerSeatCommercial
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerPickerThemeMode
import io.seatlayer.android.SeatLayerSeatsTogether
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** Reference images of the seat card with the view, and with the seats beside its own. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SeatLayerPickerSeatCardGoldenTest {
    @get:Rule
    public val composeRule = createComposeRule()

    @Test
    public fun oneSeatOfSeveralLight() {
        capture("seat-card-one-light")
    }

    @Test
    public fun seatsTogetherLight() {
        capture("seat-card-together-light", together = listOf(2, 3, 4))
    }

    @Test
    public fun seatsTogetherDark() {
        capture("seat-card-together-dark", together = listOf(2, 3, 4), mode = DARK)
    }

    @Test
    public fun removeDark() {
        capture("seat-card-remove-dark", mode = DARK, intent = SeatLayerPickerCardIntent.Remove)
    }

    @Test
    public fun placeAndOwnWordsInArabic() {
        capture(
            "seat-card-notes-arabic",
            seat = evidenceRowSeat().copy(
                aisle = true,
                entrance = "Door 4",
                commercial = SeatLayerPickerSeatCommercial(
                    restrictedView = true,
                    obstructedView = false,
                    premium = false,
                    organizerNote = "Pillar at the aisle end.",
                ),
            ),
            options = SeatLayerPickerOptions(
                seatCard = SeatLayerSeatCardOptions(
                    text = { _, _ -> listOf("Bar on this level", "Open until the interval") },
                ),
            ),
            language = "ar",
        )
    }

    @Test
    public fun phoneOnItsSide() {
        RuntimeEnvironment.setQualifiers("+w844dp-h390dp-land")
        // No room for the view here. The map has its seat in the strip over the card.
        capture(
            "seat-card-sideways-light",
            seat = evidenceRowSeat().copy(screenPoint = SeatLayerPickerScreenPoint(422.0, 40.0)),
            together = listOf(2, 3, 4),
            picture = false,
        )
    }

    @Test
    public fun mapWithoutGlass() {
        capture("seat-card-no-glass-light", options = SeatLayerPickerOptions(seatCardGlass = false))
    }

    @Test
    public fun tabletSeatsTogether() {
        RuntimeEnvironment.setQualifiers("+sw820dp-w1180dp-h820dp-land")
        capture(
            "wide-seat-card-together-dark",
            seat = evidenceRowSeat().copy(screenPoint = SeatLayerPickerScreenPoint(400.0, 266.0)),
            together = listOf(2, 3, 4),
            mode = DARK,
        )
    }

    /** The whole picker over the map, asking about [seat] or about the seats [together]. */
    private fun capture(
        name: String,
        seat: SeatLayerPickerSelectedSeat = evidenceRowSeat().copy(screenPoint = PHONE_SEAT),
        together: List<Int> = listOf(3),
        mode: SeatLayerPickerThemeMode = SeatLayerPickerThemeMode.Light,
        intent: SeatLayerPickerCardIntent = SeatLayerPickerCardIntent.Add,
        options: SeatLayerPickerOptions = SeatLayerPickerOptions(),
        language: String = "en",
        picture: Boolean = true,
    ) {
        val seats = together.map { if (it == 3) seat else evidenceRowSeat(it) }
        val scope = evidenceCardScope(
            seat = seat,
            intent = intent,
            options = options,
            capabilities = listOf("seat-still-3d-v1", "seat-still-map-v1", "seats-together-v1"),
            mode = mode,
            answer = { command, _ -> if (command == "picker.seatStill") evidenceStill() else null },
            snapshotEdit = {
                it.copy(
                    capabilities = it.capabilities + "seatStillOnMap",
                    selection = seats,
                    together = SeatLayerSeatsTogether(
                        seatId = seat.id,
                        seatIds = seats.map(SeatLayerPickerSelectedSeat::id),
                        most = 6,
                    ),
                )
            },
        )
        composeRule.showWholePicker(
            scope.speaking(language),
            evidenceCardScenario(inScene = false),
            direction = if (language == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr,
        )
        if (picture) composeRule.waitForSeatPicture()
        composeRule.settle()
        composeRule.captureReference(name)
    }

    private companion object {
        val DARK = SeatLayerPickerThemeMode.Dark

        /** Where the still map draws its chosen seats. */
        val PHONE_SEAT = SeatLayerPickerScreenPoint(185.0, 266.0)
    }
}
