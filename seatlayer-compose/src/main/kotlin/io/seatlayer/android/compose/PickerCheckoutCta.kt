package io.seatlayer.android.compose

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.seatlayer.android.SeatLayerPickerPrompt
import io.seatlayer.android.SeatLayerWaitingLineButton
import io.seatlayer.android.SelectionValidity
import kotlinx.coroutines.launch

/** Which piece of work the checkout action is waiting on, if any. */
public enum class SeatLayerPickerCheckoutBusy {
    None,

    /** The hold is being created. */
    SecuringSeats,

    /** The hold exists and the host is opening its own checkout. */
    OpeningCheckout,
}

/**
 * Everything the checkout action draws, decided in one place.
 *
 * One rule for every checkout surface. Gating per call site is how a button
 * ends up saying "Continue" on a sold-out event, or offering the finder from
 * behind a seat card, because each site learned a different subset of the
 * facts.
 */
@Immutable
internal data class SeatLayerPickerCheckoutCtaState(
    val label: String,
    val enabled: Boolean,
    val busy: Boolean,
    /** True when the label is explaining a refusal rather than naming an action. */
    val statesReason: Boolean,
    /** True when pressing opens the best-seats form rather than checkout. */
    val findsBestSeats: Boolean,
)

/**
 * The checkout ladder, in the buyer picker's own precedence.
 *
 * [pendingCount] is the number of picked seats a live hold does not yet cover.
 * The bridge does not report the held/pending split, so callers pass zero and
 * the ladder answers `continueToCheckout`; the parameter is here so the day the
 * snapshot carries the split, the wording changes and nothing else does.
 */
@Suppress("LongParameterList", "ReturnCount", "CyclomaticComplexMethod")
internal fun seatLayerCheckoutCtaState(
    strings: SeatLayerPickerStrings,
    label: String,
    canCheckout: Boolean,
    salesClosed: Boolean,
    promptUnanswered: Boolean,
    seatCardOpen: Boolean,
    busy: SeatLayerPickerCheckoutBusy,
    selectionValidity: SelectionValidity?,
    ticketCount: Int,
    pendingCount: Int,
    holdActive: Boolean,
    canOfferFind: Boolean,
): SeatLayerPickerCheckoutCtaState {
    // 1. Nothing is for sale.
    if (salesClosed) {
        return SeatLayerPickerCheckoutCtaState(
            label = strings.salesClosedCta,
            enabled = false,
            busy = false,
            statesReason = true,
            findsBestSeats = false,
        )
    }
    // 2a. A general-admission question is still open.
    if (promptUnanswered) {
        return SeatLayerPickerCheckoutCtaState(
            label = strings.confirmYourTickets,
            enabled = false,
            busy = false,
            statesReason = true,
            findsBestSeats = false,
        )
    }
    // 2b. A seat card is asking. The button keeps the label it would have had
    // with no card up and is simply held down: the card is the question, and a
    // footer that changes its words as well makes the cart read as the card's.
    if (seatCardOpen) {
        val underneath = seatLayerCheckoutCtaState(
            strings = strings,
            label = label,
            canCheckout = canCheckout,
            salesClosed = false,
            promptUnanswered = false,
            seatCardOpen = false,
            busy = busy,
            selectionValidity = selectionValidity,
            ticketCount = ticketCount,
            pendingCount = pendingCount,
            holdActive = holdActive,
            canOfferFind = canOfferFind,
        )
        return underneath.copy(enabled = false, findsBestSeats = false)
    }
    // 3 and 4. Work in flight, each ending where the work ends.
    if (busy == SeatLayerPickerCheckoutBusy.SecuringSeats) {
        return SeatLayerPickerCheckoutCtaState(
            label = strings.securingSeats,
            enabled = false,
            busy = true,
            statesReason = false,
            findsBestSeats = false,
        )
    }
    if (busy == SeatLayerPickerCheckoutBusy.OpeningCheckout) {
        return SeatLayerPickerCheckoutCtaState(
            label = strings.openingCheckout,
            enabled = false,
            busy = true,
            statesReason = false,
            findsBestSeats = false,
        )
    }
    // 5. The selection breaks the event's own rules.
    if (selectionValidity != null && !selectionValidity.isValid) {
        val wording = when {
            selectionValidity.remaining > 0 -> strings.chooseMore(selectionValidity.remaining)
            selectionValidity.count > selectionValidity.required ->
                strings.removeTickets(selectionValidity.count - selectionValidity.required)
            else -> strings.adjustSelection
        }
        return SeatLayerPickerCheckoutCtaState(
            label = wording,
            enabled = false,
            busy = false,
            statesReason = true,
            findsBestSeats = false,
        )
    }
    // 6. An empty cart on a surface that can offer the finder gets a door, not
    // a full-width refusal.
    if (ticketCount == 0 && canOfferFind && !holdActive) {
        return SeatLayerPickerCheckoutCtaState(
            label = strings.findBestSeatsCta,
            enabled = true,
            busy = false,
            statesReason = false,
            findsBestSeats = true,
        )
    }
    // 7. A hold exists.
    if (holdActive) {
        return SeatLayerPickerCheckoutCtaState(
            label = if (pendingCount > 0) {
                strings.secureMoreAndCheckout(pendingCount)
            } else {
                strings.continueToCheckout
            },
            enabled = canCheckout,
            busy = false,
            statesReason = false,
            findsBestSeats = false,
        )
    }
    // 8. Nothing picked, and no finder to offer.
    if (ticketCount == 0) {
        return SeatLayerPickerCheckoutCtaState(
            label = strings.selectSeats,
            enabled = false,
            busy = false,
            statesReason = true,
            findsBestSeats = false,
        )
    }
    // 9. Tickets, no hold.
    return SeatLayerPickerCheckoutCtaState(
        label = label,
        enabled = canCheckout,
        busy = false,
        statesReason = false,
        findsBestSeats = false,
    )
}

/** Resolves the ladder from the live scope; every checkout surface shares it. */
@Composable
internal fun rememberCheckoutCtaState(
    label: String,
    securing: Boolean,
    canOfferFind: Boolean,
): SeatLayerPickerCheckoutCtaState {
    val scope = LocalSeatLayerPickerScope.current
    val snapshot = scope.state.snapshot
    val presentation = scope.state.presentation
    val confirmed = presentation.confirmedCart(snapshot)
    val closed = pickerClosedForThisBuyer(snapshot)
    val busy = when {
        presentation.checkoutHoldsTheCart -> SeatLayerPickerCheckoutBusy.OpeningCheckout
        securing -> SeatLayerPickerCheckoutBusy.SecuringSeats
        else -> SeatLayerPickerCheckoutBusy.None
    }
    return seatLayerCheckoutCtaState(
        strings = scope.strings,
        label = scope.strings.holdAndCheckout,
        canCheckout = scope.controller.canCheckout,
        salesClosed = closed,
        promptUnanswered = when (presentation.activePrompt) {
            null -> false
            is SeatLayerPickerPrompt.GeneralAdmission -> true
            is SeatLayerPickerPrompt.Table -> LocalPickerTablePrompts.current?.any == true
        },
        seatCardOpen = scope.cartWaitsForCard(),
        busy = busy,
        selectionValidity = snapshot?.selectionValidity,
        ticketCount = confirmed.totals.quantity,
        pendingCount = if (snapshot?.hold?.active == true) {
            confirmed.items.filter { it.held == false }.sumOf { it.quantity.coerceAtLeast(1) }
        } else {
            0
        },
        holdActive = snapshot?.hold?.active == true,
        canOfferFind = canOfferFind,
    ).let {
        when {
            closed -> it.copy(label = pickerSalesClosedWords(snapshot, scope.strings).button)
            label == scope.strings.holdAndCheckout -> it
            else -> it.copy(label = label)
        }
    }
}

/**
 * The one action at the foot of the sheet.
 *
 * It carries its own label only: the total is on the line above it, and a
 * button that restates the money is a second summary to keep in step.
 */
@Composable
public fun SeatLayerBookButton(
    modifier: Modifier = Modifier,
    style: SeatLayerPickerPartStyle? = null,
    onFindBestSeats: (() -> Unit)? = null,
) {
    PickerBookButton(modifier, style, onFindBestSeats)
}

/**
 * The same button. With [namesFinder] an empty cart names the way to seats and
 * leaves the button off: the best-seats card stands over it, and a second live
 * way there would ask the same question twice.
 */
@Composable
internal fun PickerBookButton(
    modifier: Modifier = Modifier,
    style: SeatLayerPickerPartStyle? = null,
    onFindBestSeats: (() -> Unit)? = null,
    namesFinder: Boolean = false,
) {
    val scope = LocalSeatLayerPickerScope.current
    val resolvedStyle = style ?: scope.styles[SeatLayerPickerPart.CheckoutBar]
    val coroutineScope = rememberCoroutineScope()
    val presses = LocalPickerPresses.current ?: remember { PickerPresses() }
    // A door into an empty room is worse than none: the finder is only offered
    // where the form behind it would actually be drawn.
    val canOfferFind = (onFindBestSeats != null || namesFinder) &&
        scope.options.enableBestAvailable &&
        !scope.options.readOnly &&
        scope.controller.supportsCommand("picker.bestAvailable")
    val lineButton = pickerLinePart { it?.button }
    val joining by scope.stateHolder.joiningLine.collectAsStateWithLifecycle()
    val waiting = pickerLineCtaState(
        button = lineButton,
        holdActive = scope.state.snapshot?.hold?.active == true,
        joining = joining,
        seatCardOpen = scope.cartWaitsForCard(),
    )
    if (waiting != null) {
        SeatLayerPickerCtaButton(
            modifier = modifier,
            state = waiting,
            style = resolvedStyle,
            line = lineButton,
            onPress = {
                coroutineScope.launch { scope.performAction { scope.controller.joinLine() } }
            },
        )
        return
    }
    val cta = rememberCheckoutCtaState(
        label = scope.strings.holdAndCheckout,
        securing = presses.securing,
        canOfferFind = canOfferFind,
    ).let { if (it.findsBestSeats && namesFinder) it.copy(enabled = false) else it }
    SeatLayerPickerCtaButton(
        modifier = modifier,
        state = cta,
        style = resolvedStyle,
        onPress = {
            if (cta.findsBestSeats) {
                onFindBestSeats?.invoke()
                return@SeatLayerPickerCtaButton
            }
            coroutineScope.launch { presses.checkout(scope) }
        },
    )
}

/**
 * The checkout button: as wide as its place, or in the phone's cart row as wide
 * as its words.
 */
@Composable
internal fun SeatLayerPickerCtaButton(
    modifier: Modifier,
    state: SeatLayerPickerCheckoutCtaState,
    style: SeatLayerPickerPartStyle,
    line: SeatLayerWaitingLineButton? = null,
    onPress: () -> Unit,
) {
    if (!LocalPickerCartBarRow.current) {
        PickerCtaButtonFace(modifier, state, style, line, fit = null, onPress = onPress)
        return
    }
    BoxWithConstraints {
        val fit = rememberPickerCartBarFit(maxWidth, state.label, waits = line != null)
        PickerCtaButtonFace(modifier, state, style, line, fit = fit, onPress = onPress)
    }
}

/**
 * The drawn button. Disabled is a designed state, never a platform grey.
 *
 * With [line] the words are the waiting line's. They are the only thing that
 * says why the button waits, so they wrap and are never cut, and how far the
 * buyer has come is painted on the button's own ground.
 */
@Composable
@Suppress("LongParameterList", "CyclomaticComplexMethod")
private fun PickerCtaButtonFace(
    modifier: Modifier,
    state: SeatLayerPickerCheckoutCtaState,
    style: SeatLayerPickerPartStyle,
    line: SeatLayerWaitingLineButton?,
    fit: PickerCartBarFit?,
    onPress: () -> Unit,
) {
    val scope = LocalSeatLayerPickerScope.current
    val theme = scope.theme
    val fill = line?.fill?.takeUnless { state.enabled }
    val ground = if (state.enabled) {
        style.containerColor ?: theme.accent
    } else {
        theme.text.copy(alpha = CheckoutCtaLiterals.DISABLED_GROUND_ALPHA)
    }
    val ink = when {
        state.enabled -> style.contentColor ?: theme.onAccent
        // The disabled ink is too faint over the painted part.
        fill != null -> theme.text
        else -> theme.text.copy(alpha = CheckoutCtaLiterals.DISABLED_INK_ALPHA)
    }
    val height = SeatLayerSizeTokens.CHECKOUT_BUTTON_HEIGHT.dp
    // The row's button is lower than the design's own radius was drawn for. A
    // radius of the app's own is kept.
    val radius = style.cornerRadius ?: scope.styles.buttonRadius.let {
        if (fit != null && it == SeatLayerRadiusTokens.BUTTON.dp) {
            SeatLayerSizeTokens.CART_BAR_BUTTON_RADIUS.dp
        } else {
            it
        }
    }
    val shape = RoundedCornerShape(radius)
    // A plain clickable rather than a clickable Surface: Material's own button
    // pads itself to 48 whatever the style says, and the foot's button is
    // exactly `size.checkoutButtonHeight`.
    Surface(
        modifier = modifier
            .then(if (fit == null) Modifier.fillMaxWidth() else Modifier.width(fit.buttonWidth))
            // Words too long for one line take another, and the button grows.
            .heightIn(min = height)
            .clickable(enabled = state.enabled, onClick = onPress)
            .semantics { role = Role.Button },
        shape = shape,
        color = ground,
        contentColor = ink,
        border = if (state.enabled) {
            null
        } else {
            androidx.compose.foundation.BorderStroke(1.dp, theme.divider)
        },
    ) {
        Box(
            modifier = if (fill == null) Modifier else Modifier.pickerLineFill(fill, theme.accent),
            contentAlignment = Alignment.Center,
        ) {
            if (fit != null) {
                Text(
                    text = state.label,
                    modifier = Modifier
                        .padding(vertical = SeatLayerSizeTokens.CART_BAR_BUTTON_PAD_Y.dp)
                        .widthIn(max = fit.textWidth),
                    style = fit.style,
                )
                return@Box
            }
            if (line != null) {
                PickerLineWords(state.label)
                return@Box
            }
            Row(
                modifier = Modifier.padding(
                    horizontal = CheckoutCtaLiterals.LINE_PAD_X.dp,
                    vertical = CheckoutCtaLiterals.LINE_PAD_Y.dp,
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (state.busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(CheckoutCtaLiterals.SPINNER_SIZE.dp),
                        strokeWidth = CheckoutCtaLiterals.SPINNER_STROKE.dp,
                        color = ink,
                    )
                    Spacer(Modifier.width(CheckoutCtaLiterals.SPINNER_GAP.dp))
                }
                Text(
                    text = state.label,
                    fontSize = SeatLayerTypeTokens.BOOK_BUTTON_SIZE.sp,
                    fontWeight = FontWeight(SeatLayerTypeTokens.BOOK_BUTTON_WEIGHT),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** The line's words: as many lines as they need, two of them in the usual height. */
@Composable
private fun PickerLineWords(words: String) {
    Text(
        text = words,
        modifier = Modifier.padding(
            horizontal = CheckoutCtaLiterals.LINE_PAD_X.dp,
            vertical = CheckoutCtaLiterals.LINE_PAD_Y.dp,
        ),
        fontSize = SeatLayerTypeTokens.BOOK_BUTTON_SIZE.sp,
        fontWeight = FontWeight(SeatLayerTypeTokens.BOOK_BUTTON_WEIGHT),
        lineHeight = CheckoutCtaLiterals.LINE_HEIGHT.sp,
        textAlign = TextAlign.Center,
        // Digits of one width, or a countdown shifts its own words every second.
        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
    )
}

/** [percent] of the width in [accent], from the side the buyer reads from. */
private fun Modifier.pickerLineFill(percent: Double, accent: Color): Modifier = drawBehind {
    val width = size.width * (percent / FULL_PERCENT).toFloat()
    drawRect(
        color = accent.copy(alpha = CheckoutCtaLiterals.LINE_FILL_ALPHA),
        topLeft = Offset(
            x = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f,
            y = 0f,
        ),
        size = Size(width, size.height),
    )
}

private const val FULL_PERCENT = 100.0

/**
 * The wide panel's checkout bar.
 *
 * Same ladder, same button; the wide composition simply has room to draw the
 * total beside it rather than above it.
 */
@Composable
public fun SeatLayerPickerCheckoutBar(
    modifier: Modifier = Modifier,
    style: SeatLayerPickerPartStyle? = null,
) {
    val scope = LocalSeatLayerPickerScope.current
    val resolvedStyle = style ?: scope.styles[SeatLayerPickerPart.CheckoutBar]
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = resolvedStyle.containerColor
            ?: if (LocalPickerWideLayout.current) scope.theme.surface else scope.theme.background,
        contentColor = resolvedStyle.contentColor ?: scope.theme.text,
    ) {
        // The panel has its own place for the waiting line's note.
        PickerPanelFoot()
    }
}

/**
 * Card-local numbers the design source keeps as literals.
 *
 * Reported as a tokens.json gap rather than invented as tokens here: a constant
 * this file makes up is a design decision the design source never took.
 */
private object CheckoutCtaLiterals {
    const val DISABLED_GROUND_ALPHA = 0.08f
    const val DISABLED_INK_ALPHA = 0.55f
    const val SPINNER_SIZE = 16f
    const val SPINNER_STROKE = 2f
    const val SPINNER_GAP = 8f
    const val LINE_FILL_ALPHA = 0.3f
    const val LINE_HEIGHT = 17f
    const val LINE_PAD_X = 12f
    const val LINE_PAD_Y = 4f
}
