package io.seatlayer.android.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.seatlayer.android.SeatLayerConfiguration
import io.seatlayer.android.SeatLayerPickerController
import io.seatlayer.android.SeatLayerPickerState
import io.seatlayer.android.SeatLayerPickerStateHolder
import io.seatlayer.android.SeatLayerPickerThemeMode

@Immutable
public interface SeatLayerPickerScope {
    public val stateHolder: SeatLayerPickerStateHolder
    public val state: SeatLayerPickerState
    public val controller: SeatLayerPickerController
    public val theme: SeatLayerPickerTheme
    public val themeMode: SeatLayerPickerThemeMode
    public val strings: SeatLayerPickerStrings
    public val options: SeatLayerPickerOptions
    public val styles: SeatLayerPickerStyles
    public val moneyFormatter: SeatLayerMoneyFormatter
    public val callbacks: SeatLayerPickerCallbacks
}

private data class DefaultSeatLayerPickerScope(
    override val stateHolder: SeatLayerPickerStateHolder,
    override val state: SeatLayerPickerState,
    override val theme: SeatLayerPickerTheme,
    override val themeMode: SeatLayerPickerThemeMode,
    override val strings: SeatLayerPickerStrings,
    override val options: SeatLayerPickerOptions,
    override val styles: SeatLayerPickerStyles,
    override val moneyFormatter: SeatLayerMoneyFormatter,
    override val callbacks: SeatLayerPickerCallbacks,
) : SeatLayerPickerScope {
    override val controller: SeatLayerPickerController = stateHolder.controller
}

internal val LocalSeatLayerPickerScope = compositionLocalOf<SeatLayerPickerScope> {
    error("SeatLayer picker component must be placed inside SeatLayerPickerScope")
}

@Composable
public fun rememberSeatLayerPickerStateHolder(
    configuration: SeatLayerConfiguration,
    options: SeatLayerPickerOptions = SeatLayerPickerOptions(),
): SeatLayerPickerStateHolder {
    val behavior = options.behavior()
    // Other prices are told to the page in place, without a new picker.
    return remember(configuration, behavior.copy(pricing = null)) {
        SeatLayerPickerStateHolder(
            configuration = configuration,
            behavior = behavior,
        )
    }
}

/** Installs one state/controller/theme scope for host-owned composition. */
@Composable
public fun SeatLayerPickerScope(
    configuration: SeatLayerConfiguration,
    options: SeatLayerPickerOptions = SeatLayerPickerOptions(),
    stateHolder: SeatLayerPickerStateHolder = rememberSeatLayerPickerStateHolder(
        configuration,
        options,
    ),
    themeMode: SeatLayerPickerThemeMode = SeatLayerPickerThemeMode.Auto,
    theme: SeatLayerPickerTheme? = null,
    strings: SeatLayerPickerStrings = pickerDefaultStrings(),
    styles: SeatLayerPickerStyles = SeatLayerPickerStyles(),
    moneyFormatter: SeatLayerMoneyFormatter = SeatLayerMoneyFormatter.localized(),
    callbacks: SeatLayerPickerCallbacks = SeatLayerPickerCallbacks(),
    content: @Composable SeatLayerPickerScope.() -> Unit,
) {
    val state by stateHolder.state.collectAsStateWithLifecycle()
    SeatLayerPickerThemeProvider(
        mode = themeMode,
        explicitTheme = theme,
        branding = state.snapshot?.branding,
    ) {
        val resolvedTheme = LocalSeatLayerPickerTheme.current
        val scope = remember(
            stateHolder,
            state,
            resolvedTheme,
            themeMode,
            strings,
            options,
            styles,
            moneyFormatter,
            callbacks,
        ) {
            DefaultSeatLayerPickerScope(
                stateHolder = stateHolder,
                state = state,
                theme = resolvedTheme,
                themeMode = themeMode,
                strings = strings,
                options = options,
                styles = styles,
                moneyFormatter = options.pricing?.formatter ?: moneyFormatter,
                callbacks = callbacks,
            )
        }

        val pricing = options.pricing?.forPage()
        var pagePricing by remember(stateHolder) {
            mutableStateOf(stateHolder.behavior.pricing)
        }
        LaunchedEffect(stateHolder, state.isReady, pricing) {
            if (state.isReady && pricing != pagePricing) {
                pagePricing = pricing
                scope.performAction { stateHolder.controller.setPricing(pricing) }
            }
        }

        PickerPageTheme(scope, themeMode, resolvedTheme.mapTheme)

        LaunchedEffect(state.phase) {
            (state.phase as? io.seatlayer.android.SeatLayerPickerPhase.Ready)
                ?.info
                ?.let(callbacks.onReady)
        }
        LaunchedEffect(stateHolder, callbacks.onChartLoad) {
            stateHolder.chartLoads.collect(callbacks.onChartLoad)
        }
        LaunchedEffect(state.snapshot?.map?.focusedSectionId, state.snapshot?.sessionId) {
            state.snapshot?.let { snapshot ->
                callbacks.onSectionFocused(
                    snapshot.map.focusedSection
                        ?: snapshot.sections.firstOrNull {
                            it.id == snapshot.map.focusedSectionId
                        },
                )
            }
        }
        LaunchedEffect(state.snapshot?.sessionId, state.snapshot?.revision) {
            state.snapshot?.let { snapshot ->
                callbacks.onSnapshot(snapshot)
                callbacks.onSelectionChanged(snapshot.selection)
                callbacks.onHoldChanged(snapshot.hold)
            }
        }
        // The palette the picker actually resolved, after branding and the
        // host's own theme have had their say — a host matching its checkout
        // to the map cannot compute this itself.
        LaunchedEffect(resolvedTheme, callbacks.onThemeResolved) {
            callbacks.onThemeResolved(resolvedTheme)
        }
        LaunchedEffect(state.snapshot?.selectionValidity, callbacks.onSelectionValidityChanged) {
            callbacks.onSelectionValidityChanged(state.snapshot?.selectionValidity)
        }
        // The sale, not the hand-off: a buyer on the way to pay has not paid.
        LaunchedEffect(state.presentation.bookedHandoff, callbacks.onBooked) {
            state.presentation.bookedHandoff?.let(callbacks.onBooked)
        }
        // The runtime's own expiry signal. A snapshot only shows a hold going
        // inactive, which is also what a deliberate release and a sale look
        // like, so the host is told from the event rather than from state.
        LaunchedEffect(stateHolder, callbacks.onHoldExpired) {
            stateHolder.holdExpiries.collect { callbacks.onHoldExpired() }
        }
        // Seats taken from under the buyer. Also an event rather than a state:
        // the next snapshot shows a shorter cart, which is what removing a
        // seat looks like too.
        val told by rememberUpdatedState(callbacks)
        LaunchedEffect(stateHolder) {
            stateHolder.unavailableSelections.collect { told.onSelectedObjectUnavailable(it) }
        }
        // The page's own words for the buyer's access, in both cases.
        LaunchedEffect(stateHolder) {
            stateHolder.accessExpirations.collect { told.onAccessExpired(it) }
        }
        LaunchedEffect(stateHolder) {
            stateHolder.accessUnavailability.collect { told.onAccessUnavailable(it) }
        }

        // The buyer's own image transport, and the two anchors the flight chip
        // travels between: both belong to the SESSION rather than to a card,
        // so a card closing neither drops the small photo cache nor forgets
        // where the cart is.
        val assets = remember(stateHolder) {
            SeatLayerBuyerAssetLoader(stateHolder.configuration)
        }
        androidx.compose.runtime.DisposableEffect(assets) {
            onDispose(assets::clear)
        }
        val flight = remember(stateHolder) { SeatLayerPickerFlightState() }
        val tablePrompts = remember(stateHolder) { PickerTablePrompts() }
        androidx.compose.runtime.CompositionLocalProvider(
            LocalSeatLayerPickerScope provides scope,
            LocalSeatLayerBuyerAssets provides assets,
            LocalSeatLayerPickerFlight provides flight,
            LocalPickerTablePrompts provides tablePrompts,
        ) {
            scope.content()
        }
    }
}

@Composable
internal fun SeatLayerPickerPart(
    part: SeatLayerPickerPart,
    builder: SeatLayerPickerPartBuilder?,
    content: @Composable () -> Unit,
) {
    val scope = LocalSeatLayerPickerScope.current
    if (builder == null) {
        content()
    } else {
        builder(
            SeatLayerPickerPartContext(
                part = part,
                state = scope.state,
                snapshot = scope.state.snapshot,
                presentation = scope.state.presentation,
                controller = scope.controller,
                themeMode = scope.themeMode,
                theme = scope.theme,
                strings = scope.strings,
                options = scope.options,
                styles = scope.styles,
                style = scope.styles[part],
            ),
            content,
        )
    }
}

/**
 * The wash drawn over the map while a card is up.
 *
 * A host's own [SeatLayerPickerStyles.scrimColor] wins outright; otherwise the
 * theme's background carries the design source's confirm scrim, so a rebranded
 * picker dims to its own ground rather than to somebody else's grey.
 */
internal fun SeatLayerPickerScope.confirmScrim(): Color =
    styles.scrimColor
        ?: theme.background.copy(alpha = SeatLayerOpacityTokens.CONFIRM_SCRIM)
