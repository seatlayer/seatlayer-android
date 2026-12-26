package io.seatlayer.android.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/*
 * Where the card stands that asks how many: over the map of the ready-made picker, in
 * the place of the seat card, or over the whole screen in a layout of the app's own.
 */

/** The place of the ready-made picker's prompts. Null in a layout of the app's own. */
internal val LocalPickerPromptPlace = compositionLocalOf<PickerCardPlace?> { null }

/**
 * The prompts of the ready-made picker, at [place]. One that the app draws itself keeps
 * clear of the system's bar, and the ready-made one reaches over it.
 *
 * The one for a table is there where the seat card does not ask for its guests.
 */
@Composable
internal fun PickerPromptLayer(place: PickerCardPlace, builders: SeatLayerPickerBuilders) {
    val foot = if (place.docked) place.stage.foot else 0.dp
    Box(Modifier.fillMaxSize().padding(bottom = foot)) {
        CompositionLocalProvider(LocalPickerPromptPlace provides place) {
            SeatLayerPickerPart(
                SeatLayerPickerPart.GeneralAdmissionPrompt,
                builders[SeatLayerPickerPart.GeneralAdmissionPrompt],
            ) { SeatLayerPickerGeneralAdmissionPrompt() }
            if (!LocalSeatLayerPickerScope.current.options.seatCardAsksForGuests(builders)) {
                PickerAsksAboutTables()
                SeatLayerPickerPart(
                    SeatLayerPickerPart.TablePrompt,
                    builders[SeatLayerPickerPart.TablePrompt],
                ) { SeatLayerPickerTablePrompt() }
            }
        }
    }
}

/** Makes this as tall as the screen again, where [PickerPromptLayer] has left [foot] free. */
private fun Modifier.pickerReachesOver(foot: Dp): Modifier = layout { measurable, constraints ->
    val whole = measurable.measure(
        Constraints.fixed(constraints.maxWidth, constraints.maxHeight + foot.roundToPx()),
    )
    layout(constraints.maxWidth, constraints.maxHeight) { whole.place(0, 0) }
}

/** What a prompt asks. Its [question] is another one for each place. */
internal interface PickerPlacesAsk {
    val question: PickerPlacesQuestion
}

/**
 * The card about [ask], or none. [onAway] is a press beside it, or the way back.
 *
 * [content] draws the card, and is told whether it stands in the middle of a wide map.
 */
@Composable
internal fun <T : PickerPlacesAsk> PickerPromptCard(
    ask: T?,
    onAway: () -> Unit,
    content: @Composable (ask: T, wide: Boolean) -> Unit,
) {
    val card = rememberPickerCardStand(ask) ?: return
    val away by rememberUpdatedState(if (card.leaving) ({}) else onAway)
    val place = LocalPickerPromptPlace.current
    if (place != null) {
        val foot = if (place.docked) place.stage.foot else 0.dp
        Box(Modifier.pickerReachesOver(foot).pickerCardFades(card)) {
            PickerPromptInPlace(card, place, { away() }) { wide ->
                card.Content(card.ask.question) { content(card.ask, wide) }
            }
        }
        return
    }
    // Its own width, over the bars: a card of a phone stands on the foot of the screen.
    Dialog(
        onDismissRequest = { away() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().pickerCardFades(card)) {
            val docked = maxWidth < SeatLayerSizeTokens.CONFIRM_SHEET_MAX_WIDTH.dp
            val edges = WindowInsets.safeDrawing.asPaddingValues()
            val stage = remember { PickerMapStage() }
            stage.foot = edges.calculateBottomPadding()
            PickerPromptInPlace(
                card = card,
                place = PickerCardPlace(
                    stage = stage,
                    docked = docked,
                    beside = !docked,
                    topInset = edges.calculateTopPadding(),
                ),
                onAway = { away() },
                // The window has a wash of its own.
                washes = false,
                modifier = if (docked) Modifier else Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
            ) { wide -> card.Content(card.ask.question) { content(card.ask, wide) } }
        }
    }
}

/** The card at [place], what lies over the map behind it, and the way out beside it. */
@Composable
private fun PickerPromptInPlace(
    card: PickerCardStand<*>,
    place: PickerCardPlace,
    onAway: () -> Unit,
    washes: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable (wide: Boolean) -> Unit,
) {
    val scope = LocalSeatLayerPickerScope.current
    val immersive = scope.state.snapshot?.map?.isVenue3D == true
    val wash = when {
        !washes || immersive -> Color.Transparent
        place.beside -> scope.confirmScrim()
        // No light in it: the page says no point for the place.
        scope.options.seatCardGlass -> scope.cardVeil()
        else -> Color.Transparent
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(wash)
            .then(
                if (card.leaving) {
                    Modifier
                } else {
                    Modifier.pointerInput(Unit) { detectTapGestures { onAway() } }
                },
            ),
    )
    if (place.beside) {
        PickerBesideSeat(seat = { null }, modifier = modifier) {
            Box(Modifier.pickerCardRises(card)) { content(true) }
        }
        return
    }
    if (washes && immersive && !card.leaving) PickerWayBackOverCard()
    PickerCardAtFoot(place, card.leaving, modifier) {
        Box(Modifier.pickerCardRises(card)) { content(false) }
    }
}
