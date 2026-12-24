package io.seatlayer.android.compose

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.seatlayer.android.SeatLayerPriceOffer
import io.seatlayer.android.SeatLayerTicketOffer
import kotlin.math.max

/*
 * What the picker draws of a ticket offer: its mark, its badge, and the banner
 * over the prices.
 *
 * The page reads the offer, counts it down and words it. Nothing here works out
 * a price or a time.
 */

/** Finds the mark in a test. It says nothing to a screen reader. */
internal const val PICKER_OFFER_MARK_TAG: String = "seatlayer-offer-mark"

/** The accent, or the shade of it that reads as words on the surface and on [ground]. */
internal fun pickerOfferInk(theme: SeatLayerPickerTheme, ground: Color = theme.surface): Color =
    pickerReadableAccent(theme.accent, theme.text, theme.surface, ground)

/** The price before [offer], written as the picker writes money; null for none. */
internal fun pickerPriceBefore(
    offer: SeatLayerPriceOffer?,
    currency: String,
    formatter: SeatLayerMoneyFormatter,
): String? = offer?.previousPrice?.let { formatter.format(it, currency) }

/**
 * The mark of an offer: a ticket tag in [color], or the early bird's orange tag
 * with a per cent sign.
 *
 * Whoever places it reads out the offer's name.
 */
@Composable
internal fun PickerOfferMark(
    earlyBird: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    extent: Dp = SeatLayerSizeTokens.OFFER_MARK_SIZE.dp,
) {
    val dark = pickerDarkGround(LocalSeatLayerPickerScope.current.theme)
    val path = remember(earlyBird) { if (earlyBird) earlyBirdPath() else tagPath() }
    val gold = Brush.linearGradient(
        colors = listOf(
            Color(if (dark) SeatLayerDarkTokens.OFFER_GOLD_DEEP else SeatLayerLightTokens.OFFER_GOLD_DEEP),
            Color(if (dark) SeatLayerDarkTokens.OFFER_GOLD else SeatLayerLightTokens.OFFER_GOLD),
        ),
        start = GOLD_FROM,
        end = GOLD_TO,
    )
    Canvas(modifier.testTag(PICKER_OFFER_MARK_TAG).size(extent)) {
        val box = if (earlyBird) EARLY_BIRD_BOX else TAG_BOX
        scale(size.minDimension / box, pivot = Offset.Zero) {
            if (earlyBird) {
                drawPath(path, gold)
            } else {
                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(width = TAG_STROKE, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }
    }
}

/** The mark and the name of an offer in one line, on a price that it sets. */
@Composable
internal fun PickerOfferBadge(
    name: String,
    earlyBird: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        PickerOfferMark(earlyBird, color, extent = BADGE_MARK)
        Spacer(Modifier.width(BADGE_GAP))
        SeatLayerPickerText(
            name,
            modifier = Modifier.weight(1f, fill = false),
            style = offerTextStyle(color, size = 11f, weight = 700, line = 1.3f),
        )
    }
}

/**
 * The ticket offer that runs, or the next one: its name, its price, how many
 * tickets are left and when it ends, in the page's words.
 *
 * Draws nothing while the event has no offer, so it can be placed
 * unconditionally. A new minute changes its words without announcing them again.
 */
@Composable
public fun SeatLayerPickerOfferBanner(modifier: Modifier = Modifier) {
    val scope = LocalSeatLayerPickerScope.current
    // Kept over the offer's snapshots: a new minute leaves the details open.
    var open by remember { mutableStateOf(false) }
    val offer = scope.state.snapshot?.offer ?: return
    val theme = scope.theme
    val colors = pickerOfferColors(theme, offer.earlyBird)
    val shape = RoundedCornerShape(SeatLayerRadiusTokens.PEEK_BUTTON.dp)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val ground = if (colors.ground == colors.fade) {
        SolidColor(colors.ground)
    } else {
        // From the top start to the bottom end.
        Brush.linearGradient(
            colors = listOf(colors.ground, colors.fade),
            start = Offset(if (rtl) Float.POSITIVE_INFINITY else 0f, 0f),
            end = Offset(if (rtl) 0f else Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
        )
    }
    val box = modifier
        .fillMaxWidth()
        .clip(shape)
        .background(ground)
        .border(1.dp, colors.border, shape)
    val kicker = offer.kicker
    if (kicker == null) {
        OfferOnTypes(offer, colors.ink, box)
        return
    }
    val detail = offer.detail
    Column(box) {
        Row {
            OfferWords(
                offer = offer,
                kicker = kicker,
                ink = colors.ink,
                modifier = Modifier
                    .weight(1f)
                    .padding(
                        start = OFFER_PAD,
                        top = OFFER_PAD,
                        end = if (detail == null) OFFER_PAD else 0.dp,
                        bottom = OFFER_PAD,
                    ),
            )
            if (detail != null) {
                OfferInfo(offer.detailLabel ?: offer.name, open) { open = !open }
            }
        }
        if (detail != null) OfferDetail(detail, open)
    }
}

/** The banner's colours. [ground] fades to [fade]; both are the same without a gradient. */
internal data class PickerOfferColors(
    val ground: Color,
    val fade: Color,
    val border: Color,
    /** The accent where it can be read on [ground]. */
    val ink: Color,
)

internal fun pickerOfferColors(theme: SeatLayerPickerTheme, earlyBird: Boolean): PickerOfferColors {
    if (!earlyBird) {
        val ground = pickerWash(theme.accent, ACCENT_WASH, theme.surface)
        return PickerOfferColors(
            ground = ground,
            fade = ground,
            border = pickerWash(theme.accent, ACCENT_BORDER, theme.divider),
            ink = pickerOfferInk(theme, ground),
        )
    }
    val dark = pickerDarkGround(theme)
    val gold = Color(if (dark) SeatLayerDarkTokens.OFFER_GOLD else SeatLayerLightTokens.OFFER_GOLD)
    // On light the gold is mixed into the page's own ground: into the grey of a
    // card it turns muddy.
    val base = if (dark) theme.surface else theme.background
    val ground = pickerWash(gold, GOLD_WASH_FROM, base)
    return PickerOfferColors(
        ground = ground,
        fade = pickerWash(gold, GOLD_WASH_TO, base),
        border = pickerWash(gold, GOLD_BORDER, base),
        ink = pickerReadableAccent(theme.accent, theme.text, ground),
    )
}

/** The banner as one sentence. */
internal fun pickerOfferSpoken(offer: SeatLayerTicketOffer): String =
    listOfNotNull(offer.kicker, offer.name, offer.line.takeIf(String::isNotEmpty))
        .joinToString(", ")

@Composable
private fun OfferWords(
    offer: SeatLayerTicketOffer,
    kicker: String,
    ink: Color,
    modifier: Modifier,
) {
    Column(modifier.offerSpoken(offer)) {
        SeatLayerPickerText(
            kicker,
            style = offerTextStyle(ink, size = 11f, weight = 700, line = 1.3f),
        )
        Spacer(Modifier.height(OFFER_LINE_GAP))
        OfferName(offer, ink)
        if (offer.line.isNotEmpty()) {
            Spacer(Modifier.height(OFFER_LINE_GAP))
            OfferLine(offer.line)
        }
    }
}

/**
 * An offer on some ticket types only: its name, and its end at the other side.
 * Where they do not fit beside each other the end goes under the name.
 */
@Composable
private fun OfferOnTypes(offer: SeatLayerTicketOffer, ink: Color, modifier: Modifier) {
    Layout(
        contents = listOf(
            { OfferName(offer, ink) },
            { if (offer.line.isNotEmpty()) OfferLine(offer.line) },
        ),
        modifier = modifier
            .offerSpoken(offer)
            .padding(horizontal = OFFER_PAD, vertical = SHORT_PAD_Y),
    ) { (names, lines), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val name = names.first().measure(loose)
        val line = lines.firstOrNull()?.measure(loose)
        val width = constraints.maxWidth
        if (line == null) {
            layout(width, name.height) { name.placeRelative(0, 0) }
        } else if (name.width + SHORT_GAP.roundToPx() + line.width <= width) {
            val height = max(name.height, line.height)
            layout(width, height) {
                name.placeRelative(0, (height - name.height) / 2)
                line.placeRelative(width - line.width, (height - line.height) / 2)
            }
        } else {
            val under = name.height + SHORT_RUN_GAP.roundToPx()
            layout(width, under + line.height) {
                name.placeRelative(0, 0)
                line.placeRelative(0, under)
            }
        }
    }
}

@Composable
private fun OfferName(offer: SeatLayerTicketOffer, ink: Color) {
    val theme = LocalSeatLayerPickerScope.current.theme
    Row(verticalAlignment = Alignment.CenterVertically) {
        PickerOfferMark(
            earlyBird = offer.earlyBird,
            color = ink,
            extent = if (offer.earlyBird) {
                SeatLayerSizeTokens.OFFER_MARK_LARGE_SIZE.dp
            } else {
                SeatLayerSizeTokens.OFFER_MARK_SIZE.dp
            },
        )
        Spacer(Modifier.width(NAME_GAP))
        SeatLayerPickerText(
            offer.name,
            modifier = Modifier.weight(1f, fill = false),
            style = offerTextStyle(theme.text, size = 14f, weight = 800, line = 1.3f),
        )
    }
}

@Composable
private fun OfferLine(line: String) {
    val theme = LocalSeatLayerPickerScope.current.theme
    SeatLayerPickerText(
        line,
        style = offerTextStyle(theme.mutedText, size = 12f, weight = 400, line = 1.35f)
            .copy(fontFeatureSettings = TABULAR_FIGURES),
    )
}

/** The "i" that opens how the offer works. */
@Composable
private fun OfferInfo(name: String, open: Boolean, onToggle: () -> Unit) {
    val theme = LocalSeatLayerPickerScope.current.theme
    Box(
        modifier = Modifier
            .size(SeatLayerSizeTokens.MINIMUM_HIT_TARGET.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics {
                contentDescription = name
                if (open) {
                    collapse { onToggle(); true }
                } else {
                    expand { onToggle(); true }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        PickerInfoGlyph(
            color = if (open) theme.text else theme.mutedText,
            modifier = Modifier.size(INFO_SIZE),
        )
    }
}

/** How the offer works, under the words and behind a hairline. */
@Composable
private fun OfferDetail(detail: String, open: Boolean) {
    val theme = LocalSeatLayerPickerScope.current.theme
    val still = pickerReducedMotion()
    Box(
        Modifier
            .fillMaxWidth()
            .animateContentSize(if (still) snap() else tween(SeatLayerMotionTokens.CROSSFADE)),
    ) {
        if (open) {
            Column(Modifier.padding(start = OFFER_PAD, end = OFFER_PAD, bottom = OFFER_PAD)) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(theme.divider))
                SeatLayerPickerText(
                    detail,
                    modifier = Modifier.padding(top = DETAIL_GAP),
                    style = offerTextStyle(theme.mutedText, size = 12f, weight = 400, line = 1.4f),
                )
            }
        }
    }
}

/** Reads the banner out as one, with no announcement when its words change. */
private fun Modifier.offerSpoken(offer: SeatLayerTicketOffer): Modifier =
    semantics(mergeDescendants = true) { contentDescription = pickerOfferSpoken(offer) }

@Composable
private fun offerTextStyle(color: Color, size: Float, weight: Int, line: Float): TextStyle =
    LocalTextStyle.current.copy(
        color = color,
        fontSize = size.sp,
        fontWeight = FontWeight(weight),
        lineHeight = line.em,
        letterSpacing = 0.sp,
        lineHeightStyle = PICKER_WHOLE_LINES,
    )

/** A ticket tag with its hole, in a box of 24, drawn as a line. */
private fun tagPath(): Path = PathParser().parsePathString(TAG_DATA).toPath().apply {
    addOval(Rect(center = Offset(7.5f, 8.5f), radius = 1f))
}

/** A tag with a per cent sign cut out of it, in a box of 32, filled. */
private fun earlyBirdPath(): Path = PathParser().parsePathString(EARLY_BIRD_DATA).toPath()

// Both drawings are the web picker's own path data.
internal const val TAG_DATA: String =
    "M20.6 13.6 13.7 20.5a2 2 0 0 1-2.8 0L3.5 13.1A2 2 0 0 1 3 11.7V4h7.7" +
        "a2 2 0 0 1 1.4.6l8.5 8.5a.7.7 0 0 1 0 .5Z"

internal const val EARLY_BIRD_DATA: String =
    "M16 22.751a1.071 1.071 0 1 0 0-2.142 1.071 1.071 0 0 0 0 2.142Z" +
        "M16 11.39a1.071 1.071 0 1 0 0-2.141 1.071 1.071 0 0 0 0 2.141Z" +
        "M31.137.863A2.928 2.928 0 0 0 29.054 0H17.836c-.787 0-1.527.307-2.083.863" +
        "L.863 15.753A2.93 2.93 0 0 0 0 17.836c0 .787.307 1.527.863 2.083" +
        "l11.218 11.218A2.927 2.927 0 0 0 14.164 32c.787 0 1.527-.307 2.083-.863" +
        "l14.89-14.89A2.928 2.928 0 0 0 32 14.164V2.946c0-.788-.307-1.527-.863-2.083Z" +
        "M16 7.374a2.946 2.946 0 1 1 0 5.891 2.946 2.946 0 0 1 0-5.891Z" +
        "m0 17.252a2.946 2.946 0 1 1 0-5.891 2.946 2.946 0 0 1 0 5.891Z" +
        "m6.025-7.689H9.975a.938.938 0 0 1 0-1.875h12.05a.938.938 0 0 1 0 1.875Z" +
        "m4.017-10.041a.938.938 0 1 1 0-1.875.938.938 0 0 1 0 1.875Z"

private const val TAG_BOX = 24f
private const val TAG_STROKE = 1.8f
private const val EARLY_BIRD_BOX = 32f

/** Where the early bird's gold runs from and to, in its own box. */
private val GOLD_FROM = Offset(29.492f, 0f)
private val GOLD_TO = Offset(20.028f, 36.183f)

private const val ACCENT_WASH = 0.08f
private const val ACCENT_BORDER = 0.34f
private const val GOLD_WASH_FROM = 0.14f
private const val GOLD_WASH_TO = 0.04f
private const val GOLD_BORDER = 0.58f

private val OFFER_PAD: Dp = SeatLayerSizeTokens.OFFER_PAD.dp
private val OFFER_LINE_GAP: Dp = 3.dp
private val NAME_GAP: Dp = 6.dp
private val INFO_SIZE: Dp = 18.dp
private val DETAIL_GAP: Dp = 9.dp
private val SHORT_PAD_Y: Dp = 9.dp
private val SHORT_GAP: Dp = 8.dp
private val SHORT_RUN_GAP: Dp = 2.dp
private val BADGE_MARK: Dp = 13.dp
private val BADGE_GAP: Dp = 4.dp
