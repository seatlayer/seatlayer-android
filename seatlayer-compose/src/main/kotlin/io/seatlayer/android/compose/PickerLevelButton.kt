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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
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

/** One row of the list: what the page is told, and what the buyer reads. */
internal data class PickerLevel(
    val id: String,
    val name: String,
    /** What stands at the end of the row: "From €140". */
    val note: String? = null,
)

/** The levels, or in 3D the areas, with the one that is chosen. */
internal class PickerLevelGroup(
    /** Said over the group where the list has more than one. */
    val title: String,
    val rows: List<PickerLevel>,
    val chosen: String?,
    val onChosen: (PickerLevel) -> Unit,
)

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

/** The level button with its list. It draws nothing where there is nothing to choose. */
@Composable
internal fun PickerLevelSelector(modifier: Modifier = Modifier) {
    val map = LocalSeatLayerPickerScope.current.state.snapshot?.map ?: return
    val places = map.scenePlaces
    if (places != null) {
        pickerSceneChoice(places)?.let { PickerSceneSelector(it, map.floorLabelStyle, modifier) }
    } else if (map.floors.pickerAuthoredFloors().size >= 2) {
        PickerMapLevelSelector(map, modifier)
    }
}

/** On the map: the level it shows, and the list of them. */
@Composable
private fun PickerMapLevelSelector(map: SeatLayerPickerMapState, modifier: Modifier) {
    val scope = LocalSeatLayerPickerScope.current
    val levels = pickerLevels(map, scope.controller.supportsFloorStack, scope.strings.allFloors)
    val chosen = if (map.showsAllFloors) SEATLAYER_ALL_FLOORS else map.activeFloorId
    val name = when {
        map.showsAllFloors -> scope.strings.allFloors
        else -> levels.firstOrNull { it.id == chosen }?.name ?: scope.strings.floorWord
    }
    val coroutineScope = rememberCoroutineScope()
    PickerLevelChooser(
        word = scope.strings.floorWord,
        place = name,
        groups = listOf(
            PickerLevelGroup(scope.strings.floorWord, levels, chosen) { level ->
                if (level.id != chosen) {
                    coroutineScope.launch {
                        scope.performAction { scope.controller.setFloor(level.id) }
                    }
                }
            },
        ),
        modifier = modifier,
    )
}

/**
 * In 3D: where the buyer is, and the list of the levels and areas to go to.
 *
 * Every press goes, also to the chosen row: the buyer may have turned the scene
 * since, and the press brings the place back.
 */
@Composable
private fun PickerSceneSelector(
    choice: PickerSceneChoice,
    floorLabelStyle: String?,
    modifier: Modifier,
) {
    val scope = LocalSeatLayerPickerScope.current
    val strings = scope.strings
    val coroutineScope = rememberCoroutineScope()
    PickerLevelChooser(
        word = choice.word(strings),
        place = choice.area?.label ?: choice.floor?.let { pickerFloorLabel(it, floorLabelStyle) },
        groups = buildList {
            if (choice.floors.isNotEmpty()) {
                val levels = choice.floors.map {
                    PickerLevel(it.id, pickerFloorLabel(it, floorLabelStyle))
                }
                add(
                    PickerLevelGroup(
                        title = strings.levels,
                        rows = listOf(PickerLevel(SEATLAYER_ALL_FLOORS, strings.allFloors)) + levels,
                        chosen = choice.floor?.id ?: SEATLAYER_ALL_FLOORS,
                    ) { level ->
                        coroutineScope.launch {
                            scope.performAction { scope.controller.setFloor(level.id) }
                        }
                    },
                )
            }
            if (choice.areas.isNotEmpty()) {
                add(
                    PickerLevelGroup(
                        title = strings.areas,
                        rows = choice.areas.map { PickerLevel(it.id, it.label, it.note) },
                        chosen = choice.area?.id,
                    ) { area ->
                        coroutineScope.launch {
                            scope.performAction { scope.controller.focusSection(area.id) }
                        }
                    },
                )
            }
        },
        modifier = modifier,
    )
}

/** The button, and over it the list while it is open. */
@Composable
private fun PickerLevelChooser(
    word: String,
    /** Where the buyer is; null while they look at all of it. */
    place: String?,
    groups: List<PickerLevelGroup>,
    modifier: Modifier,
) {
    var open by remember { mutableStateOf(false) }
    var button by remember { mutableStateOf(Rect.Zero) }
    Box(modifier.onGloballyPositioned { button = it.boundsInWindow() }) {
        PickerLevelButton(
            name = place ?: word,
            spoken = if (place == null) word else "$word, $place",
        ) { open = true }
        if (open) {
            PickerLevelList(
                title = word,
                groups = groups,
                button = button,
                onDismiss = { open = false },
                onChosen = { group, level ->
                    open = false
                    group.onChosen(level)
                },
            )
        }
    }
}

@Composable
private fun PickerLevelButton(name: String, spoken: String, onClick: () -> Unit) {
    val scope = LocalSeatLayerPickerScope.current
    val theme = scope.theme
    val plate = rememberPickerMapPlate()
    val style = scope.styles[SeatLayerPickerPart.FloorSelector]
    val ink = style.contentColor ?: theme.text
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
    title: String,
    groups: List<PickerLevelGroup>,
    /** Where the button stands in the window. */
    button: Rect,
    onDismiss: () -> Unit,
    onChosen: (PickerLevelGroup, PickerLevel) -> Unit,
) {
    val density = LocalDensity.current
    val inset = with(density) { SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp.roundToPx() }
    val gap = with(density) { LIST_GAP.roundToPx() }
    val window = LocalWindowInfo.current.containerSize
    // A long list ends over the button and scrolls: it never covers the button
    // or the system's own bar.
    val room = maxOf(
        button.top - gap - inset - WindowInsets.safeDrawing.getTop(density),
        window.height - button.bottom - gap - inset - WindowInsets.safeDrawing.getBottom(density),
        with(density) { SeatLayerSizeTokens.MINIMUM_HIT_TARGET.dp.toPx() },
    )
    val most = with(density) {
        DpSize(maxOf(0, window.width - inset * 2).toDp(), room.toDp())
    }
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
            PickerLevelListBox(title, groups, onChosen, Modifier.alpha(shown.value), most)
        }
    }
}

@Composable
private fun PickerLevelListBox(
    title: String,
    groups: List<PickerLevelGroup>,
    onChosen: (PickerLevelGroup, PickerLevel) -> Unit,
    modifier: Modifier,
    most: DpSize,
) {
    val scope = LocalSeatLayerPickerScope.current
    Surface(
        modifier = modifier.semantics { paneTitle = title },
        shape = RoundedCornerShape(SeatLayerSizeTokens.LEVEL_LIST_RADIUS.dp),
        color = rememberPickerMapPlate().ground,
        contentColor = scope.theme.text,
        border = BorderStroke(1.dp, scope.theme.divider),
        shadowElevation = LIST_ELEVATION,
    ) {
        Column(
            Modifier
                .width(IntrinsicSize.Max)
                .widthIn(min = SeatLayerSizeTokens.LEVEL_LIST_MIN_WIDTH.dp, max = most.width)
                .heightIn(max = most.height)
                .verticalScroll(rememberScrollState())
                .padding(vertical = LIST_PAD_Y),
        ) {
            groups.forEachIndexed { index, group ->
                if (groups.size > 1) PickerLevelGroupTitle(group.title, first = index == 0)
                Column(Modifier.selectableGroup()) {
                    group.rows.forEach { level ->
                        PickerLevelRow(level, level.id == group.chosen) { onChosen(group, level) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerLevelGroupTitle(title: String, first: Boolean) {
    val theme = LocalSeatLayerPickerScope.current.theme
    if (!first) {
        Spacer(Modifier.height(TITLE_PAD_TOP))
        HorizontalDivider(thickness = 1.dp, color = theme.divider)
    }
    SeatLayerPickerText(
        title,
        modifier = Modifier
            .padding(
                start = ROW_PAD_X,
                end = ROW_PAD_X,
                top = if (first) TITLE_PAD_TOP else NEXT_TITLE_PAD_TOP,
                bottom = TITLE_PAD_BOTTOM,
            )
            .semantics { heading() },
        color = theme.mutedText,
        fontSize = (SeatLayerSizeTokens.LEVEL_BUTTON_FONT_SIZE - 2).sp,
        fontWeight = FontWeight.W700,
    )
}

@Composable
private fun PickerLevelRow(level: PickerLevel, chosen: Boolean, onClick: () -> Unit) {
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
            level.name,
            modifier = Modifier.weight(1f),
            color = ink,
            fontSize = ROW_FONT_SIZE.sp,
            fontWeight = FontWeight.W600,
        )
        if (level.note != null) {
            Spacer(Modifier.width(ROW_MARK_GAP))
            SeatLayerPickerText(
                level.note,
                color = theme.mutedText,
                fontSize = SeatLayerSizeTokens.LEVEL_BUTTON_FONT_SIZE.sp,
                fontWeight = FontWeight.W500,
                maxLines = 1,
            )
        }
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
    val foot = pickerLevelButtonFoot(
        map = scope.state.snapshot?.map,
        chrome = scope.options.chrome,
        ownStrip = builders[SeatLayerPickerPart.FloorStrip] != null,
        phone = phone,
    ) ?: return
    val disc = SeatLayerSizeTokens.MAP_CONTROL_SIZE.dp
    PickerMapChromeRegion(
        modifier = modifier
            .align(Alignment.BottomStart)
            .padding(
                start = SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp,
                // Clear of the column of buttons opposite.
                end = (SeatLayerSizeTokens.MAP_ANCHOR_INSET + SeatLayerSizeTokens.MAP_ANCHOR_GAP).dp + disc,
                bottom = bottomBand + foot,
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
 * How far over what else stands on the map's foot the level button starts; null where
 * there is no choice of a level, and so no button.
 */
internal fun pickerLevelButtonFoot(
    map: SeatLayerPickerMapState?,
    chrome: SeatLayerPickerChromeOptions,
    ownStrip: Boolean,
    phone: Boolean,
): Dp? {
    if (map == null) return null
    val places = map.scenePlaces
    val wanted = if (places != null) {
        // The strip is the map's alone, so in 3D the button is there beside it too.
        chrome.showFloorSelector && pickerSceneChoice(places) != null
    } else {
        pickerLevelButtonWanted(
            chrome = chrome,
            ownStrip = ownStrip,
            phone = phone,
        ) && map.floors.pickerAuthoredFloors().size >= 2
    }
    if (!wanted) return null
    val disc = SeatLayerSizeTokens.MAP_CONTROL_SIZE.dp
    val toggle = phone && chrome.showMapControls &&
        chrome.colorblindControlFor(phone = true)
    val lift = if (toggle) disc + SeatLayerSizeTokens.MAP_ANCHOR_GAP.dp else 0.dp
    return lift + SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp +
        max(0.dp, disc - SeatLayerSizeTokens.LEVEL_BUTTON_HEIGHT.dp) / 2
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
private val TITLE_PAD_TOP: Dp = 6.dp
private val TITLE_PAD_BOTTOM: Dp = 2.dp
private val NEXT_TITLE_PAD_TOP: Dp = 12.dp
private const val ROW_FONT_SIZE = 14
