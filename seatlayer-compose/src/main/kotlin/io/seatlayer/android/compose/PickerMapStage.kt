package io.seatlayer.android.compose

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max

/*
 * The map, the cart under it, and the card that may stand over both.
 *
 * On a phone a card stands on the foot of the screen, over the cart: the cart waits for
 * its answer. The map keeps its own size, for one that is measured anew frames the
 * venue again.
 */

/** What is measured of the map and of the card over it, each from the map's top. */
@Stable
internal class PickerMapStage {
    var mapHeight: Dp by mutableStateOf(0.dp)

    /** What lies under the picker's own foot: the system's bar. A card reaches over it. */
    var foot: Dp by mutableStateOf(0.dp)

    private var card: Any? = null
    private var cardTop: Dp? by mutableStateOf(null)

    /** The top edge of [card] is at [top]. */
    fun stands(card: Any, top: Dp) {
        this.card = card
        if (cardTop != top) cardTop = top
    }

    /** [card] is on its way out. Another may stand there already. */
    fun leaves(card: Any) {
        if (this.card !== card) return
        this.card = null
        cardTop = null
    }

    /** How much of the map the card covers, from the map's foot. */
    fun band(topInset: Dp): Dp = cardTop?.let { pickerCardBand(it, mapHeight, topInset) } ?: 0.dp
}

/** Measures what [inset] leaves free under it, where the system's own bar is. */
@Composable
internal fun Modifier.pickerFootOf(
    stage: PickerMapStage,
    inset: @Composable Modifier.() -> Modifier,
): Modifier {
    val edges = remember { floatArrayOf(0f, 0f) }
    val density = LocalDensity.current.density
    fun measure(edge: Int, of: LayoutCoordinates) {
        edges[edge] = of.positionInRoot().y + of.size.height
        stage.foot = (max(0f, edges[0] - edges[1]) / density).dp
    }
    return onGloballyPositioned { measure(0, it) }.inset().onGloballyPositioned { measure(1, it) }
}

/** Where a card stands, and what it has to keep clear of. */
internal data class PickerCardPlace(
    val stage: PickerMapStage,
    /** Whether it stands on the foot of a phone's screen, over the cart. */
    val docked: Boolean = false,
    /** Whether it stands beside its seat, as on the wide map. */
    val beside: Boolean = false,
    /** What the chrome over the map takes at its top and at its foot. */
    val topInset: Dp = 0.dp,
    val bottomInset: Dp = 0.dp,
)

/**
 * [map] over [cart], [over] both, and the [notices] of the map over everything.
 *
 * The cart takes the height it needs, and the map the rest.
 */
@Composable
internal fun PickerMapOverCart(
    stage: PickerMapStage,
    map: @Composable () -> Unit,
    cart: @Composable () -> Unit,
    over: @Composable () -> Unit,
    notices: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(contents = listOf(map, cart, over, notices), modifier = modifier) { parts, constraints ->
        val (maps, carts, overs, told) = parts
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val foot = carts.map { it.measure(Constraints(minWidth = width, maxWidth = width, maxHeight = height)) }
        val left = max(0, height - (foot.maxOfOrNull { it.height } ?: 0))
        stage.mapHeight = left.toDp()
        val onMap = Constraints.fixed(width, left)
        val drawn = maps.map { it.measure(onMap) }
        // A card stands on the foot of the screen, not on that of the picker.
        val all = Constraints.fixed(width, height + stage.foot.roundToPx())
        val asked = overs.map { it.measure(all) }
        val words = told.map { it.measure(onMap) }
        layout(width, height) {
            drawn.forEach { it.place(0, 0) }
            foot.forEach { it.place(0, left) }
            asked.forEach { it.place(0, 0) }
            words.forEach { it.place(0, 0) }
        }
    }
}

/**
 * Puts [card] at the foot of this area.
 *
 * A docked one stands on the foot of the screen itself. Any other floats over the foot
 * of the map, clear of the chrome there and with daylight all round. A [leaving] card has
 * no say any more in where the map's own words stand.
 */
@Composable
internal fun PickerCardAtFoot(
    place: PickerCardPlace,
    leaving: Boolean,
    modifier: Modifier = Modifier,
    card: @Composable () -> Unit,
) {
    val stage = place.stage
    val self = remember { Any() }
    DisposableEffect(leaving, stage) {
        if (leaving) stage.leaves(self)
        onDispose { stage.leaves(self) }
    }
    val docked = place.docked
    val top = place.topInset
    val under = if (docked) 0.dp else place.bottomInset
    val rest = if (docked) 0.dp else SeatLayerSizeTokens.CONFIRM_CARD_REST_INSET.dp
    val gutter = if (docked) 0.dp else SeatLayerSizeTokens.CONFIRM_CARD_GUTTER.dp
    BoxWithConstraints(modifier.fillMaxSize()) {
        val foot = if (docked) stage.foot else 0.dp
        val room = pickerCardRoom(maxHeight, top, under, rest, docked, foot)
        CompositionLocalProvider(LocalPickerCardRoom provides room) {
            Layout(card, Modifier.fillMaxSize()) { cards, constraints ->
                val area = constraints.maxHeight.toDp()
                val across = max(0, constraints.maxWidth - 2 * gutter.roundToPx())
                val drawn = cards.map { it.measure(Constraints(maxWidth = across)) }
                val tall = (drawn.maxOfOrNull { it.height } ?: 0).toDp()
                val at = pickerCardTop(tall, area, top, under, rest)
                val scale = pickerCardScale(tall, area, under, rest)
                if (!leaving && tall > 0.dp) stage.stands(self, at)
                layout(constraints.maxWidth, constraints.maxHeight) {
                    drawn.forEach {
                        it.placeWithLayer((constraints.maxWidth - it.width) / 2, at.roundToPx()) {
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0.5f, 0f)
                        }
                    }
                }
            }
        }
    }
}
