package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.seatlayer.android.SeatLayerPickerSeatNote
import io.seatlayer.android.SeatLayerPickerSeatNoteTone
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.seatNotes

/*
 * What the organizer has marked on a seat, and where the seat is.
 *
 * The rows themselves are decided in the core module, once, so the card, the cart
 * and the scene's caption cannot disagree about which facts a seat has. This file
 * draws them on the card.
 */

/**
 * The colour of a note's drawing: only a warning and a premium seat have one of
 * their own. The words stay in the ink of the text.
 */
internal fun seatLayerSeatNoteInk(
    tone: SeatLayerPickerSeatNoteTone,
    theme: SeatLayerPickerTheme,
): Color = when (tone) {
    SeatLayerPickerSeatNoteTone.Warn -> theme.warnText
    SeatLayerPickerSeatNoteTone.Premium -> theme.premiumText
    SeatLayerPickerSeatNoteTone.Access,
    SeatLayerPickerSeatNoteTone.Note,
    SeatLayerPickerSeatNoteTone.Place,
    -> theme.mutedText
}

/**
 * The words one row's [SeatLayerPickerSeatNote.labelKey] stands for.
 *
 * The accommodation keys go through the runtime's own dictionary, so the card
 * and the map say the same thing in the buyer's language; the rest are named
 * strings. A key this build has no name for prints the key rather than an empty
 * row, which is what the model already promised by keeping the row.
 */
internal fun seatLayerSeatNoteTitle(
    labelKey: String,
    strings: SeatLayerPickerStrings,
): String = when (labelKey) {
    "emptyWheelchairSpace" -> strings.emptyWheelchairSpace
    "accessiblePhysicalSeat" -> strings.accessiblePhysicalSeat
    "restrictedView" -> strings.restrictedView
    "obstructedView" -> strings.obstructedView
    "premiumSeat" -> strings.premiumSeat
    "organizerNote" -> strings.organizerNote
    "aisleSeat" -> strings.aisleSeat
    "entrance" -> strings.entrance
    RESALE -> strings.resale
    else -> if (labelKey.startsWith(BOOTH_PREFIX)) {
        strings.boothType(labelKey.removePrefix(BOOTH_PREFIX)) ?: labelKey
    } else {
        strings.accessNeed(labelKey)
    }
}

/**
 * What the card of a seat that its holder sells on says first, with [count] seats on
 * that card. Null for any other seat.
 */
internal fun SeatLayerPickerSelectedSeat.resaleNote(
    count: Int,
    strings: SeatLayerPickerStrings,
): SeatLayerPickerSeatNote? = resale?.let {
    SeatLayerPickerSeatNote(
        key = RESALE,
        iconKey = RESALE,
        labelKey = RESALE,
        tone = SeatLayerPickerSeatNoteTone.Access,
        note = if (count > 1) strings.soldTogether(count) else strings.resaleHolder,
    )
}

/** The notes of a seat in the cart. One that is sold on its own says no more than what it is. */
internal fun SeatLayerPickerSelectedSeat.cartNotes(
    strings: SeatLayerPickerStrings,
): List<SeatLayerPickerSeatNote> {
    val together = resale?.seatIds?.size ?: 0
    val sold = resaleNote(together, strings)?.let { if (together > 1) it else it.copy(note = null) }
    return listOfNotNull(sold) + seatNotes()
}

/** A seat's notes, one under the other. */
@Composable
internal fun SeatLayerSeatNotes(
    notes: List<SeatLayerPickerSeatNote>,
    modifier: Modifier = Modifier,
) {
    if (notes.isEmpty()) return
    val scope = LocalSeatLayerPickerScope.current
    Column(
        modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SeatLayerSizeTokens.CONFIRM_BODY_GAP.dp),
    ) {
        notes.forEach { note ->
            val title = seatLayerSeatNoteTitle(note.labelKey, scope.strings)
            val icon: @Composable () -> Unit = {
                SeatLayerSeatIcon(
                    iconKey = note.iconKey,
                    color = seatLayerSeatNoteInk(note.tone, scope.theme),
                    modifier = Modifier.size(SeatLayerSizeTokens.CONFIRM_NOTE_ICON_SIZE.dp),
                )
            }
            if (note.tone == SeatLayerPickerSeatNoteTone.Place) {
                PlaceNote(listOfNotNull(title, note.note).joinToString(": "), icon)
            } else {
                PickerQuietBox(title = title, detail = note.note, leading = icon)
            }
        }
    }
}

/** Where the seat is needs no box: it is a fact, not something to weigh. */
@Composable
private fun PlaceNote(words: String, icon: @Composable () -> Unit) {
    val style = pickerNoteStyle(FontWeight.W400)
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { },
        horizontalArrangement = Arrangement.spacedBy(SeatLayerSizeTokens.CONFIRM_NOTE_GAP.dp),
    ) {
        PickerFirstLine(style, icon)
        SeatLayerPickerText(words, modifier = Modifier.weight(1f), style = style)
    }
}

/** What the page says of a whole suite: its words alone, without an icon. */
@Composable
internal fun SeatLayerSuiteNotes(notes: List<String>, modifier: Modifier = Modifier) {
    if (notes.isEmpty()) return
    Column(
        modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SeatLayerSizeTokens.CONFIRM_BODY_GAP.dp),
    ) {
        notes.forEach { PickerQuietBox(title = it) }
    }
}

private const val RESALE = "resale"
private const val BOOTH_PREFIX = "boothType."
