package io.seatlayer.android.compose

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import io.seatlayer.android.SEATLAYER_ALL_FLOORS
import io.seatlayer.android.SeatLayerPickerMapState
import kotlinx.coroutines.launch

/** One row of the list of levels: what the map is told, and what the buyer reads. */
internal data class PickerLevel(val id: String, val name: String)

/**
 * The levels to choose from, "All levels" first where the runtime can stack
 * them. The levels keep the order the page gave them.
 */
internal fun pickerLevels(
    map: SeatLayerPickerMapState,
    canStack: Boolean,
    allLevels: String,
): List<PickerLevel> = buildList {
    if (canStack && map.floorMode != null) add(PickerLevel(SEATLAYER_ALL_FLOORS, allLevels))
    map.floors.pickerAuthoredFloors().forEach {
        add(PickerLevel(it.id, pickerFloorLabel(it, map.floorLabelStyle)))
    }
}

/** The level button with its list. It draws nothing on a venue with fewer than two levels. */
@Composable
internal fun PickerLevelSelector(modifier: Modifier = Modifier) {
    val scope = LocalSeatLayerPickerScope.current
    val map = scope.state.snapshot?.map ?: return
    if (map.floors.pickerAuthoredFloors().size < 2) return
    val levels = pickerLevels(map, scope.controller.supportsFloorStack, scope.strings.allFloors)
    val chosen = if (map.showsAllFloors) SEATLAYER_ALL_FLOORS else map.activeFloorId
    val name = when {
        map.showsAllFloors -> scope.strings.allFloors
        else -> levels.firstOrNull { it.id == chosen }?.name ?: scope.strings.floorWord
    }
    var open by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    Box(modifier) {
        PickerLevelButton(name) { open = true }
        if (open) {
            PickerLevelList(
                levels = levels,
                chosen = chosen,
                onDismiss = { open = false },
                onChosen = { level ->
                    open = false
                    if (level.id != chosen) {
                        coroutineScope.launch {
                            scope.performAction { scope.controller.setFloor(level.id) }
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun PickerLevelButton(name: String, onClick: () -> Unit) {
    val scope = LocalSeatLayerPickerScope.current
    val theme = scope.theme
    val plate = rememberPickerMapPlate()
    val style = scope.styles[SeatLayerPickerPart.FloorSelector]
    val ink = style.contentColor ?: theme.text
    val spoken = "${scope.strings.floorWord}, $name"
    Surface(
        onClick = onClick,
        enabled = !scope.state.presentation.actionInFlight,
        modifier = Modifier.semantics {
            role = Role.DropdownList
            contentDescription = spoken
        },
        shape = RoundedCornerShape(style.cornerRadius ?: SeatLayerRadiusTokens.PILL.dp),
        color = style.containerColor ?: plate.ground,
        contentColor = ink,
        border = BorderStroke(1.dp, plate.line),
        shadowElevation = style.elevation ?: PICKER_PLATE_ELEVATION,
    ) {
        Row(
            modifier = Modifier
                .defaultMinSize(minHeight = SeatLayerSizeTokens.LEVEL_BUTTON_HEIGHT.dp)
                .padding(
                    start = style.horizontalPadding ?: BUTTON_PAD_START,
                    end = style.horizontalPadding ?: BUTTON_PAD_END,
                    top = style.verticalPadding ?: 0.dp,
                    bottom = style.verticalPadding ?: 0.dp,
                )
                .clearAndSetSemantics { },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SeatLayerPickerIcon(
                SeatLayerPickerGlyph.Levels,
                ink,
                Modifier.size(SeatLayerSizeTokens.LEVEL_BUTTON_ICON_SIZE.dp),
            )
            Spacer(Modifier.width(BUTTON_GLYPH_GAP))
            SeatLayerPickerText(
                name,
                modifier = Modifier.weight(1f, fill = false),
                color = ink,
                fontSize = SeatLayerSizeTokens.LEVEL_BUTTON_FONT_SIZE.sp,
                fontWeight = FontWeight.W600,
                maxLines = 1,
                style = LocalTextStyle.current.copy(lineHeight = 1.2.em),
            )
            Spacer(Modifier.width(BUTTON_MARK_GAP))
            SeatLayerPickerIcon(
                SeatLayerPickerGlyph.Unfold,
                theme.mutedText,
                Modifier.size((SeatLayerSizeTokens.LEVEL_BUTTON_ICON_SIZE - 1).dp),
            )
        }
    }
}

/**
 * The list over the button. It is a window of its own that takes the focus, so
 * the system's back gesture and a press beside it close it, and no press reaches
 * the map under it.
 */
@Composable
private fun PickerLevelList(
    levels: List<PickerLevel>,
    chosen: String?,
    onDismiss: () -> Unit,
    onChosen: (PickerLevel) -> Unit,
) {
    val density = LocalDensity.current
    val inset = with(density) { SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp.roundToPx() }
    val gap = with(density) { LIST_GAP.roundToPx() }
    val window = with(density) { LocalWindowInfo.current.containerSize.width.toDp() }
    val still = pickerReducedMotion()
    val shown = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(SeatLayerMotionTokens.POP)) }
    Popup(
        popupPositionProvider = remember(inset, gap) { PickerLevelListPosition(inset, gap) },
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        // A window takes the phone's own density: the list keeps the picker's.
        CompositionLocalProvider(LocalDensity provides density) {
            PickerLevelListBox(levels, chosen, onChosen, Modifier.alpha(shown.value), window)
        }
    }
}

@Composable
private fun PickerLevelListBox(
    levels: List<PickerLevel>,
    chosen: String?,
    onChosen: (PickerLevel) -> Unit,
    modifier: Modifier,
    window: Dp,
) {
    val scope = LocalSeatLayerPickerScope.current
    Surface(
        modifier = modifier.semantics { paneTitle = scope.strings.floorWord },
        shape = RoundedCornerShape(SeatLayerSizeTokens.LEVEL_LIST_RADIUS.dp),
        color = rememberPickerMapPlate().ground,
        contentColor = scope.theme.text,
        border = BorderStroke(1.dp, scope.theme.divider),
        shadowElevation = LIST_ELEVATION,
    ) {
        Column(
            Modifier
                .width(IntrinsicSize.Max)
                .widthIn(
                    min = SeatLayerSizeTokens.LEVEL_LIST_MIN_WIDTH.dp,
                    max = max(0.dp, window - (SeatLayerSizeTokens.MAP_ANCHOR_INSET * 2).dp),
                )
                .verticalScroll(rememberScrollState())
                .padding(vertical = LIST_PAD_Y)
                .selectableGroup(),
        ) {
            levels.forEach { level ->
                PickerLevelRow(level.name, level.id == chosen) { onChosen(level) }
            }
        }
    }
}

@Composable
private fun PickerLevelRow(name: String, chosen: Boolean, onClick: () -> Unit) {
    val theme = LocalSeatLayerPickerScope.current.theme
    // The accent as it can be read on the list.
    val ink = if (chosen) {
        pickerReadableAccent(theme.accent, theme.text, rememberPickerMapPlate().ground)
    } else {
        theme.text
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = chosen, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = SeatLayerSizeTokens.MINIMUM_HIT_TARGET.dp)
            .padding(horizontal = ROW_PAD_X, vertical = ROW_PAD_Y),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SeatLayerPickerText(
            name,
            modifier = Modifier.weight(1f),
            color = ink,
            fontSize = ROW_FONT_SIZE.sp,
            fontWeight = FontWeight.W600,
        )
        Spacer(Modifier.width(ROW_MARK_GAP))
        Box(Modifier.size(ROW_MARK_SIZE)) {
            if (chosen) SeatLayerPickerIcon(SeatLayerPickerGlyph.Check, ink, Modifier.size(ROW_MARK_SIZE))
        }
    }
}

/**
 * Over the button, with their start edges in line; under it only where the
 * window has no room over it. Always inside the window.
 */
internal class PickerLevelListPosition(
    private val inset: Int,
    private val gap: Int,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val start = if (layoutDirection == LayoutDirection.Ltr) {
            anchorBounds.left
        } else {
            anchorBounds.right - popupContentSize.width
        }
        val right = windowSize.width - inset - popupContentSize.width
        val over = anchorBounds.top - gap - popupContentSize.height
        val under = anchorBounds.bottom + gap
        val fitsUnder = under + popupContentSize.height <= windowSize.height
        return IntOffset(
            x = start.coerceIn(minOf(inset, right), maxOf(inset, right)),
            y = if (over >= 0 || !fitsUnder) maxOf(0, over) else under,
        )
    }
}

/**
 * The level button in the map's lower start corner, on the middle of the round
 * button opposite. [bottomBand] is what else stands on the map's foot. It goes
 * with the map's other controls while a card asks about a seat.
 */
@Composable
internal fun BoxScope.PickerMapLevels(
    builders: SeatLayerPickerBuilders,
    phone: Boolean,
    bottomBand: Dp,
    cardUp: Boolean,
    modifier: Modifier = Modifier,
) {
    val scope = LocalSeatLayerPickerScope.current
    val map = scope.state.snapshot?.map ?: return
    val chrome = scope.options.chrome
    val wanted = pickerLevelButtonWanted(
        chrome = chrome,
        ownStrip = builders[SeatLayerPickerPart.FloorStrip] != null,
        phone = phone,
    )
    if (!wanted || map.floors.pickerAuthoredFloors().size < 2) return
    val disc = SeatLayerSizeTokens.MAP_CONTROL_SIZE.dp
    val toggle = phone && chrome.showMapControls &&
        chrome.colorblindControlFor(phone = true)
    val lift = if (toggle) disc + SeatLayerSizeTokens.MAP_ANCHOR_GAP.dp else 0.dp
    PickerMapChromeRegion(
        modifier = modifier
            .align(Alignment.BottomStart)
            .padding(
                start = SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp,
                // Clear of the column of buttons opposite.
                end = (SeatLayerSizeTokens.MAP_ANCHOR_INSET + SeatLayerSizeTokens.MAP_ANCHOR_GAP).dp + disc,
                bottom = bottomBand + lift + SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp +
                    max(0.dp, disc - SeatLayerSizeTokens.LEVEL_BUTTON_HEIGHT.dp) / 2,
            )
            .pickerFadeUnderCard(cardUp),
    ) {
        SeatLayerPickerPart(
            SeatLayerPickerPart.FloorSelector,
            builders[SeatLayerPickerPart.FloorSelector],
        ) { SeatLayerPickerFloorSelector() }
    }
}

/**
 * Whether the ready-made layout draws the level button at this width.
 *
 * An app's own strip may be anything, so the button stays beside it.
 */
internal fun pickerLevelButtonWanted(
    chrome: SeatLayerPickerChromeOptions,
    ownStrip: Boolean,
    phone: Boolean,
): Boolean = chrome.showFloorSelector &&
    (!chrome.showFloorStrip || ownStrip || !chrome.floorStripFor(phone))

private val BUTTON_PAD_START: Dp = 11.dp
private val BUTTON_PAD_END: Dp = 9.dp
private val BUTTON_GLYPH_GAP: Dp = 6.dp
private val BUTTON_MARK_GAP: Dp = 3.dp
private val LIST_GAP: Dp = 8.dp
private val LIST_PAD_Y: Dp = 8.dp
private val LIST_ELEVATION: Dp = 8.dp
private val ROW_PAD_X: Dp = 14.dp
private val ROW_PAD_Y: Dp = 6.dp
private val ROW_MARK_GAP: Dp = 12.dp
private val ROW_MARK_SIZE: Dp = 18.dp
private const val ROW_FONT_SIZE = 14
