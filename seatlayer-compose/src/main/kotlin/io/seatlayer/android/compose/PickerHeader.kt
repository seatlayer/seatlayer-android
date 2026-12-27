package io.seatlayer.android.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.seatlayer.android.SeatLayerPickerEventDetails

/**
 * The picker's banner: who is selling, what is being sold, and the way out.
 *
 * The ground and its ink are resolved as a PAIR through the header's own style
 * slot. Two independent tokens is how a host that darkens the map's background
 * ends up with an unreadable event name.
 *
 * The date and the venue are a second line on the ready-made wide layout. On a
 * phone the event name alone is the identity, and the clock beside it is the
 * picker's one clock.
 */
@Composable
@Suppress("LongMethod")
public fun SeatLayerPickerHeader(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    holdContent: @Composable () -> Unit = { SeatLayerPickerHoldCountdown() },
    style: SeatLayerPickerPartStyle? = null,
    /** Retained for source compatibility: there is one header. */
    @Suppress("UNUSED_PARAMETER") compact: Boolean = false,
) {
    val scope = LocalSeatLayerPickerScope.current
    val event = scope.state.snapshot?.event
    val brandLabel = scope.state.snapshot?.branding?.brandName?.trim()?.takeIf(String::isNotEmpty)
    val title = if (scope.options.hideEventDetails) {
        brandLabel ?: scope.strings.chooseSeats
    } else {
        scope.options.eventName ?: event?.name ?: brandLabel ?: scope.strings.chooseSeats
    }
    val wide = LocalPickerWideLayout.current
    PickerHeaderBar(
        title = title,
        details = if (wide && !scope.options.hideEventDetails) pickerEventDetails(event) else null,
        wide = wide,
        brandLabel = brandLabel,
        closeLabel = scope.strings.close,
        onClose = onClose,
        modifier = modifier,
        // Before a sale opens its page says closed too: the waiting line says when.
        salesClosedLabel = if (pickerSaysSalesClosed()) {
            pickerSalesClosedWords(scope.state.snapshot, scope.strings).pill
        } else {
            null
        },
        style = style ?: scope.styles[SeatLayerPickerPart.Header],
        holdContent = holdContent,
    )
}

/**
 * "Fri 1 Jan, 19:30 · Grand Theatre", or the part of it the page sent.
 *
 * The date is the page's own words. An instant written on the phone would be in
 * the phone's time zone, which may not be the venue's.
 */
internal fun pickerEventDetails(event: SeatLayerPickerEventDetails?): String? =
    listOfNotNull(event?.startsAtLabel, event?.venue)
        .map(String::trim)
        .filter(String::isNotEmpty)
        .joinToString(PICKER_FACT_SEPARATOR)
        .ifEmpty { null }

/**
 * The header's drawing, shared by the event picker and the Season and run
 * pickers. Colours come from the picker theme in scope.
 */
@Composable
@Suppress("LongMethod", "LongParameterList")
internal fun PickerHeaderBar(
    title: String,
    brandLabel: String?,
    closeLabel: String,
    onClose: (() -> Unit)?,
    modifier: Modifier = Modifier,
    salesClosedLabel: String? = null,
    style: SeatLayerPickerPartStyle = SeatLayerPickerPartStyle(),
    details: String? = null,
    wide: Boolean = false,
    holdContent: @Composable () -> Unit = {},
) {
    val resolvedStyle = style
    val theme = LocalSeatLayerPickerTheme.current
    val ground = resolvedStyle.containerColor ?: theme.surface
    val ink = resolvedStyle.contentColor ?: theme.text
    val hairline = theme.divider

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = ground,
        contentColor = ink,
        tonalElevation = resolvedStyle.elevation ?: SeatLayerElevationTokens.HEADER.dp,
    ) {
        BoxWithConstraints {
            // Long words about closed sales leave the event's name the other half.
            val half = maxWidth / 2
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = SeatLayerSizeTokens.HEADER_HEIGHT.dp)
                    .drawBehind {
                        drawLine(hairline, Offset(0f, size.height), Offset(size.width, size.height), 1f)
                    }
                    .padding(
                        start = resolvedStyle.horizontalPadding
                            ?: (if (wide) HeaderLiterals.WIDE_PAD_START else HeaderLiterals.PAD_X).dp,
                        // The close button's target is wider than its ring.
                        end = resolvedStyle.horizontalPadding
                            ?: (if (wide) HeaderLiterals.WIDE_PAD_END else HeaderLiterals.PAD_X).dp,
                        top = resolvedStyle.verticalPadding
                            ?: (if (wide) HeaderLiterals.WIDE_PAD_Y else HeaderLiterals.PAD_Y).dp,
                        bottom = resolvedStyle.verticalPadding
                            ?: (if (wide) HeaderLiterals.WIDE_PAD_Y else HeaderLiterals.PAD_Y).dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PickerBrandMark(label = brandLabel ?: title, wide = wide)
                Spacer(Modifier.width((if (wide) HeaderLiterals.WIDE_MARK_GAP else HeaderLiterals.MARK_GAP).dp))
                PickerHeaderName(title, details, wide, ink, Modifier.weight(1f))
                holdContent()
                if (salesClosedLabel != null) {
                    Spacer(Modifier.width(HeaderLiterals.PILL_GAP.dp))
                    PickerSalesClosedPill(salesClosedLabel, Modifier.widthIn(max = half))
                }
                if (onClose != null) {
                    Spacer(Modifier.width(HeaderLiterals.PILL_GAP.dp))
                    PickerCloseRing(onClose = onClose, label = closeLabel)
                }
            }
        }
    }
}

/** The event's name, and on a wide layout its date and venue under it. */
@Composable
private fun PickerHeaderName(
    title: String,
    details: String?,
    wide: Boolean,
    ink: Color,
    modifier: Modifier,
) {
    val theme = LocalSeatLayerPickerTheme.current
    Column(modifier) {
        Text(
            text = title,
            modifier = Modifier.semantics { heading() },
            color = ink,
            fontSize = (
                if (wide) SeatLayerTypeTokens.HEADER_TITLE_SIZE else SeatLayerSizeTokens.HEADER_NAME_FONT_SIZE
            ).sp,
            fontWeight = FontWeight(
                if (wide) SeatLayerTypeTokens.HEADER_TITLE_WEIGHT else HeaderLiterals.NAME_WEIGHT,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (details != null) {
            Text(
                text = details,
                color = theme.mutedText,
                fontSize = HeaderLiterals.DETAILS_FONT_SIZE.sp,
                lineHeight = HeaderLiterals.DETAILS_LINE_HEIGHT.em,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * The organizer's mark, or the first letter of their name.
 *
 * A slot rather than an image: a mark is a wordmark, a painter or a whole row
 * depending on the brand, and the picker is not the one to decide which.
 */
@Composable
private fun PickerBrandMark(label: String, wide: Boolean) {
    val theme = LocalSeatLayerPickerTheme.current
    val side = if (wide) HeaderLiterals.WIDE_MARK_SIZE else SeatLayerSizeTokens.HEADER_LOGO_SIZE
    val logo = theme.logo
    Box(
        modifier = Modifier
            .size(side.dp)
            .background(
                theme.accent,
                // The corner grows with the mark, so both have one shape.
                RoundedCornerShape(
                    (SeatLayerRadiusTokens.HEADER_LOGO * side / SeatLayerSizeTokens.HEADER_LOGO_SIZE).dp,
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (logo != null) {
            logo()
        } else {
            // The box has one size, so the letter and its line have one too.
            val letter = with(LocalDensity.current) {
                (
                    if (wide) SeatLayerTypeTokens.HEADER_TITLE_SIZE else SeatLayerSizeTokens.HEADER_NAME_FONT_SIZE
                ).dp.toSp()
            }
            Text(
                text = label.trim().take(1).uppercase(),
                color = theme.onAccent,
                fontSize = letter,
                lineHeight = letter,
                fontWeight = FontWeight(SeatLayerTypeTokens.HEADER_TITLE_WEIGHT),
                maxLines = 1,
            )
        }
    }
}

/** Same pill geometry as the clock, deliberately neutral: never the accent. */
@Composable
private fun PickerSalesClosedPill(label: String, modifier: Modifier) {
    val theme = LocalSeatLayerPickerTheme.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(SeatLayerRadiusTokens.PILL.dp),
        color = theme.text.copy(alpha = HeaderLiterals.CLOSED_PILL_WASH),
        contentColor = theme.text,
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = HeaderLiterals.PILL_PAD_X.dp,
                vertical = HeaderLiterals.PILL_PAD_Y.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PickerLockGlyph(theme.text, Modifier.size(HeaderLiterals.CLOSED_PILL_GLYPH.dp))
            Spacer(Modifier.width(HeaderLiterals.CLOSED_PILL_GAP.dp))
            Text(
                text = label,
                fontSize = SeatLayerTypeTokens.PILL_SIZE.sp,
                fontWeight = FontWeight(SeatLayerTypeTokens.PILL_WEIGHT),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * A ring at the token size, with the press target expanded around it.
 *
 * The ring is drawn at `size.headerCloseSize`; the box that answers the press
 * takes the design's own `size.minimumHitTarget` and then the platform's
 * minimum interactive size on top, because Android's floor is the higher of the
 * two and a control the buyer misses is not a control.
 */
@Composable
private fun PickerCloseRing(onClose: () -> Unit, label: String) {
    val theme = LocalSeatLayerPickerTheme.current
    Box(
        modifier = Modifier
            // The design's own target, raised to the platform's floor where
            // that is higher — read from the platform rather than written down
            // here, so a control the buyer misses is never the smaller of two
            // right answers.
            .size(
                SeatLayerSizeTokens.MINIMUM_HIT_TARGET.dp
                    .coerceAtLeast(LocalMinimumInteractiveComponentSize.current),
            )
            .clip(CircleShape)
            .clickable(onClick = onClose)
            .semantics {
                role = Role.Button
                contentDescription = label
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(SeatLayerSizeTokens.HEADER_CLOSE_SIZE.dp)
                .border(1.dp, theme.divider, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            SeatLayerPickerIcon(
                glyph = SeatLayerPickerGlyph.Close,
                color = theme.mutedText,
                modifier = Modifier.size(HeaderLiterals.CLOSE_GLYPH_SIZE.dp),
            )
        }
    }
}

/** Header-local numbers the design source keeps as literals. Reported as a gap. */
private object HeaderLiterals {
    const val PAD_X = 12f
    const val PAD_Y = 4f
    const val MARK_GAP = 10f
    const val WIDE_PAD_START = 16f
    const val WIDE_PAD_END = 4f
    const val WIDE_PAD_Y = 12f
    const val WIDE_MARK_SIZE = 36f
    const val WIDE_MARK_GAP = 12f
    const val DETAILS_FONT_SIZE = 12f
    const val DETAILS_LINE_HEIGHT = 1.35f
    const val PILL_GAP = 6f
    const val NAME_WEIGHT = 700
    const val CLOSED_PILL_WASH = 0.08f
    const val CLOSED_PILL_GLYPH = 13f
    const val CLOSED_PILL_GAP = 4f
    const val PILL_PAD_X = 10f
    const val PILL_PAD_Y = 5f
    const val CLOSE_GLYPH_SIZE = 14f
}
