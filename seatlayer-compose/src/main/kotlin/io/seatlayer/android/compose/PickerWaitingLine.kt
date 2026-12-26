package io.seatlayer.android.compose

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.seatlayer.android.SeatLayerPickerProjections
import io.seatlayer.android.SeatLayerWaitingLine
import io.seatlayer.android.SeatLayerWaitingLineButton
import kotlinx.coroutines.delay

/*
 * What the waiting line of a big on-sale changes on the screen.
 *
 * The page runs the line and words it. The picker draws three things: the words
 * on the checkout button, a note above the cart, and the buyer's turn in the
 * header's pill. The line changes once a second during a countdown, so each of
 * them reads its own part of it and nothing else is drawn again.
 */

/**
 * One part of what the line says now.
 *
 * The caller is drawn again only when that part changes, however often the page
 * reports the line.
 */
@Composable
internal fun <T> pickerLinePart(read: (SeatLayerWaitingLine?) -> T): T {
    val line = LocalSeatLayerPickerScope.current.stateHolder.waitingLine
        .collectAsStateWithLifecycle()
    val part by remember(line) { derivedStateOf { read(line.value) } }
    return part
}

/**
 * Whether the line has words for the buyer.
 *
 * The sale has then not opened yet, whatever the event says of itself, so
 * nothing else on the picker says that sales are closed.
 */
@Composable
internal fun pickerLineSpeaks(): Boolean = pickerLinePart { it?.speaks == true }

/**
 * Whether there is nothing here to choose, with what the line says now.
 *
 * Closed sales are not a sold-out event: the header and the cart say so, and
 * the map stays in sight.
 */
@Composable
internal fun pickerProvenEmpty(): Boolean {
    val holder = LocalSeatLayerPickerScope.current.stateHolder
    val snapshot = LocalSeatLayerPickerScope.current.state.snapshot
    val line = holder.waitingLine.collectAsStateWithLifecycle()
    val empty by remember(line, snapshot) {
        derivedStateOf {
            val closed = snapshot?.event?.salesClosed == true && line.value?.speaks != true
            !closed && SeatLayerPickerProjections.isProvenEmpty(snapshot, line.value)
        }
    }
    return empty
}

/**
 * The checkout action while the line speaks for it, or null.
 *
 * It comes before the whole ladder until seats are held: seats already held
 * keep the button they have.
 */
internal fun pickerLineCtaState(
    button: SeatLayerWaitingLineButton?,
    holdActive: Boolean,
    joining: Boolean,
    seatCardOpen: Boolean,
): SeatLayerPickerCheckoutCtaState? {
    if (button == null || holdActive) return null
    return SeatLayerPickerCheckoutCtaState(
        label = button.words,
        enabled = button.joins && !joining && !seatCardOpen,
        busy = false,
        statesReason = !button.joins,
        findsBestSeats = false,
    )
}

/**
 * What the waiting line says above the cart: when tickets go on sale, and to
 * keep the page open.
 *
 * Draws nothing while the page has no note, so it can be placed
 * unconditionally. A screen reader is told once, when the note appears.
 */
@Composable
public fun SeatLayerPickerLineNote(modifier: Modifier = Modifier) {
    val note = pickerLinePart { it?.note } ?: return
    var announced by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(NOTE_ANNOUNCE_MILLIS)
        announced = true
    }
    PickerStatementCard(
        title = note.heading,
        body = note.sentence,
        modifier = modifier.semantics(mergeDescendants = true) {
            if (!announced) liveRegion = LiveRegionMode.Polite
        },
    )
}

/**
 * A title and a sentence where the tickets would have been.
 *
 * Neutral by design: an accent-coloured panel reads as something to act on,
 * and there is nothing here to act on. An empty text is left out.
 */
@Composable
internal fun PickerStatementCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    footnote: String? = null,
) {
    val theme = LocalSeatLayerPickerScope.current.theme
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = theme.text.copy(alpha = STATEMENT_WASH).compositeOver(theme.surface),
        contentColor = theme.text,
        shape = RoundedCornerShape(STATEMENT_RADIUS.dp),
        border = BorderStroke(1.dp, theme.divider),
    ) {
        Column(Modifier.padding(STATEMENT_PAD.dp)) {
            if (title.isNotEmpty()) {
                Text(
                    title,
                    color = theme.text,
                    fontSize = STATEMENT_TITLE_SIZE.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = theme.fontFamily,
                )
            }
            if (title.isNotEmpty() && body.isNotEmpty()) {
                Spacer(Modifier.height(STATEMENT_GAP.dp))
            }
            if (body.isNotEmpty()) {
                Text(
                    body,
                    color = theme.mutedText,
                    fontSize = STATEMENT_BODY_SIZE.sp,
                    fontFamily = theme.fontFamily,
                )
            }
            footnote?.let {
                Text(
                    it,
                    color = theme.text,
                    fontSize = STATEMENT_BODY_SIZE.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = theme.fontFamily,
                )
            }
        }
    }
}

/** Long enough for the platform to pick the note up as news. */
private const val NOTE_ANNOUNCE_MILLIS: Long = 1_000L
private const val STATEMENT_GAP: Float = 4f
private const val STATEMENT_WASH: Float = 0.05f
private const val STATEMENT_RADIUS: Float = 13f
private const val STATEMENT_PAD: Float = 13f
private const val STATEMENT_TITLE_SIZE: Float = 13f
private const val STATEMENT_BODY_SIZE: Float = 11.5f
