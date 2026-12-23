package io.seatlayer.android.compose

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.seatlayer.android.SeatLayerPickerBranding
import io.seatlayer.android.SeatLayerPickerPhase
import io.seatlayer.android.SeatLayerPickerThemeMode
import io.seatlayer.android.SeatLayerRunConfiguration
import io.seatlayer.android.SeatLayerRunController
import io.seatlayer.android.SeatLayerRunHandoff
import io.seatlayer.android.SeatLayerRunMapView
import io.seatlayer.android.SeatLayerSeasonClose
import io.seatlayer.android.SeatLayerSeasonConfiguration
import io.seatlayer.android.SeatLayerSeasonController
import io.seatlayer.android.SeatLayerSeasonHandoff
import io.seatlayer.android.SeatLayerSeasonMapView
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

/**
 * The complete Season picker: the bar the event picker wears (brand mark, the
 * Season's name, hold clock, close) over the Season page, which draws the
 * package, the dates, the map and the cart.
 *
 * @param onContinue The buyer pressed continue: book the hold on your server,
 *   charge at your prices, then call [SeatLayerSeasonController.markBooked].
 * @param themeMode Which side to paint. [SeatLayerPickerThemeMode.Auto] follows
 *   the system, and the page repaints in place.
 * @param strings The bar's words. Pass the language the page speaks.
 * @param onBooked A hold is booked, after [SeatLayerSeasonController.markBooked].
 * @param onClose The buyer closed the Season, and how: with seats held the page
 *   first asks whether to release or keep them. Without it the bar has no close
 *   button and Back is the app's.
 */
@Composable
public fun SeatLayerSeasonPicker(
    configuration: SeatLayerSeasonConfiguration,
    onContinue: suspend (SeatLayerSeasonHandoff) -> Unit,
    modifier: Modifier = Modifier,
    controller: SeatLayerSeasonController = remember { SeatLayerSeasonController() },
    themeMode: SeatLayerPickerThemeMode = SeatLayerPickerThemeMode.Auto,
    theme: SeatLayerPickerTheme? = null,
    strings: SeatLayerPickerStrings = pickerDefaultStrings(
        configuration.locale ?: Locale.getDefault().toLanguageTag(),
    ),
    onBooked: (SeatLayerSeasonHandoff) -> Unit = {},
    onClose: ((SeatLayerSeasonClose) -> Unit)? = null,
) {
    val phase by controller.phase.collectAsStateWithLifecycle()
    val status by controller.status.collectAsStateWithLifecycle()
    val hold by controller.hold.collectAsStateWithLifecycle()
    val connection by controller.connection.collectAsStateWithLifecycle()
    val currentContinue by rememberUpdatedState(onContinue)
    val currentBooked by rememberUpdatedState(onBooked)
    val currentClose by rememberUpdatedState(onClose)
    val coroutineScope = rememberCoroutineScope()
    var closing by remember(controller) { mutableStateOf(false) }

    LaunchedEffect(controller) { controller.continues.collect { currentContinue(it) } }
    LaunchedEffect(controller) { controller.bookings.collect { currentBooked(it) } }

    // Each press is sent: a second one while the page's question is up
    // dismisses it, and both answer that the buyer stayed.
    val requestClose: () -> Unit = {
        if (!closing) {
            coroutineScope.launch {
                val close = runCatching { controller.requestClose() }.getOrNull()
                if (close != null && close.outcome.closes && !closing) {
                    closing = true
                    controller.destroy()
                    closing = false
                    currentClose?.invoke(close)
                }
            }
        }
    }

    AppShellPickerFrame(
        title = status?.seasonName,
        branding = status?.branding,
        holdExpiresAt = hold?.expiresAt,
        lineIsDown = connection?.isDown == true,
        phase = phase,
        themeMode = themeMode,
        theme = theme,
        strings = strings,
        followsTheme = { dark ->
            controller.isReady &&
                controller.supportsCommand("season.setThemeMode") &&
                runCatching {
                    controller.setThemeMode(
                        if (dark) SeatLayerPickerThemeMode.Dark else SeatLayerPickerThemeMode.Light,
                    )
                }.isSuccess
        },
        setForeground = { foreground ->
            if (controller.isReady) runCatching { controller.setForeground(foreground) }
        },
        onClose = if (onClose == null) null else requestClose,
        modifier = modifier,
    ) { bootMode, resumeLastHold, mapModifier ->
        val context = LocalContext.current
        val view = remember { SeatLayerSeasonMapView(context) }
        AndroidView(factory = { view }, modifier = mapModifier, onRelease = { it.release() })
        LaunchedEffect(view) {
            try {
                view.load(configuration, controller, bootMode, resumeLastHold)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // The controller's phase carries the failure to the frame.
            }
        }
    }
}

/**
 * The complete run picker: the bar the event picker wears (brand mark, the
 * run's name, hold clock, close) over the run page, which draws the
 * performances, the map and the cart.
 *
 * @param onContinue The buyer pressed continue: take the hold to checkout, book
 *   it on your server, then call [SeatLayerRunController.markBooked].
 * @param onBooked A hold is booked, after [SeatLayerRunController.markBooked].
 * @param onClose The close button and Back. Without it the bar has none.
 */
@Composable
public fun SeatLayerRunPicker(
    configuration: SeatLayerRunConfiguration,
    onContinue: suspend (SeatLayerRunHandoff) -> Unit,
    modifier: Modifier = Modifier,
    controller: SeatLayerRunController = remember { SeatLayerRunController() },
    themeMode: SeatLayerPickerThemeMode = SeatLayerPickerThemeMode.Auto,
    theme: SeatLayerPickerTheme? = null,
    strings: SeatLayerPickerStrings = pickerDefaultStrings(
        configuration.locale ?: Locale.getDefault().toLanguageTag(),
    ),
    onBooked: (SeatLayerRunHandoff) -> Unit = {},
    onClose: (() -> Unit)? = null,
) {
    val phase by controller.phase.collectAsStateWithLifecycle()
    val descriptor by controller.descriptor.collectAsStateWithLifecycle()
    val status by controller.status.collectAsStateWithLifecycle()
    val hold by controller.hold.collectAsStateWithLifecycle()
    val connection by controller.connection.collectAsStateWithLifecycle()
    val currentContinue by rememberUpdatedState(onContinue)
    val currentBooked by rememberUpdatedState(onBooked)
    val currentClose by rememberUpdatedState(onClose)
    val coroutineScope = rememberCoroutineScope()
    var closing by remember(controller) { mutableStateOf(false) }

    LaunchedEffect(controller) { controller.continues.collect { currentContinue(it) } }
    LaunchedEffect(controller) { controller.bookings.collect { currentBooked(it) } }

    val requestClose: () -> Unit = {
        if (!closing) {
            closing = true
            coroutineScope.launch {
                controller.destroy()
                closing = false
                currentClose?.invoke()
            }
        }
    }

    AppShellPickerFrame(
        title = descriptor?.name,
        branding = status?.branding,
        holdExpiresAt = hold?.expiresAt,
        lineIsDown = connection?.isDown == true,
        phase = phase,
        themeMode = themeMode,
        theme = theme,
        strings = strings,
        // The run page opens on one side and keeps it.
        followsTheme = { false },
        setForeground = { foreground ->
            if (controller.isReady) runCatching { controller.setForeground(foreground) }
        },
        onClose = if (onClose == null) null else requestClose,
        modifier = modifier,
    ) { bootMode, resumeLastHold, mapModifier ->
        val context = LocalContext.current
        val view = remember { SeatLayerRunMapView(context) }
        AndroidView(factory = { view }, modifier = mapModifier, onRelease = { it.release() })
        LaunchedEffect(view) {
            try {
                view.load(configuration, controller, bootMode, resumeLastHold)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // The controller's phase carries the failure to the frame.
            }
        }
    }
}

/**
 * The bar over a hosted page that draws everything else, the failure view with
 * its retry, the app's lifecycle and Back.
 *
 * The page opens on the side the app shows when it first appears. A later
 * change of side is sent to the page through [followsTheme]; the bar follows
 * only when the page did.
 */
@Composable
@Suppress("LongParameterList", "LongMethod")
private fun AppShellPickerFrame(
    title: String?,
    branding: SeatLayerPickerBranding?,
    holdExpiresAt: Double?,
    lineIsDown: Boolean,
    phase: SeatLayerPickerPhase,
    themeMode: SeatLayerPickerThemeMode,
    theme: SeatLayerPickerTheme?,
    strings: SeatLayerPickerStrings,
    followsTheme: suspend (dark: Boolean) -> Boolean,
    setForeground: suspend (Boolean) -> Unit,
    onClose: (() -> Unit)?,
    modifier: Modifier,
    page: @Composable (
        bootMode: SeatLayerPickerThemeMode,
        resumeLastHold: Boolean,
        modifier: Modifier,
    ) -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val bootDark = remember { systemDark }
    var pageDark by remember { mutableStateOf(bootDark) }
    val bootMode = when (themeMode) {
        SeatLayerPickerThemeMode.Auto ->
            if (bootDark) SeatLayerPickerThemeMode.Dark else SeatLayerPickerThemeMode.Light
        else -> themeMode
    }
    val barMode = when (themeMode) {
        SeatLayerPickerThemeMode.Auto ->
            if (pageDark) SeatLayerPickerThemeMode.Dark else SeatLayerPickerThemeMode.Light
        else -> themeMode
    }
    var pageNumber by remember { mutableIntStateOf(0) }
    var failedPage by remember { mutableIntStateOf(-1) }
    var pageWasUp by remember { mutableStateOf(false) }
    val tries = remember { PickerOfflineTries() }
    val ready = phase is SeatLayerPickerPhase.Ready
    val currentFollowsTheme by rememberUpdatedState(followsTheme)
    val currentSetForeground by rememberUpdatedState(setForeground)

    LaunchedEffect(phase) {
        when (phase) {
            is SeatLayerPickerPhase.Ready -> pageWasUp = true
            is SeatLayerPickerPhase.Failed -> failedPage = pageNumber
            else -> Unit
        }
    }
    // A page that just booted is on its boot side; a later change is sent.
    LaunchedEffect(ready, systemDark) {
        if (ready && themeMode == SeatLayerPickerThemeMode.Auto && systemDark != pageDark) {
            if (currentFollowsTheme(systemDark)) pageDark = systemDark
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> coroutineScope.launch { currentSetForeground(true) }
                Lifecycle.Event.ON_STOP -> coroutineScope.launch { currentSetForeground(false) }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    BackHandler(enabled = onClose != null) { onClose?.invoke() }

    SeatLayerPickerThemeProvider(mode = barMode, explicitTheme = theme, branding = branding) {
        val resolved = LocalSeatLayerPickerTheme.current
        val brandLabel = branding?.brandName?.trim()?.takeIf(String::isNotEmpty)
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(resolved.background)
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            PickerHeaderBar(
                // Until the page names it, the bar keeps the event picker's
                // loading words.
                title = title ?: brandLabel ?: strings.chooseSeats,
                brandLabel = brandLabel,
                closeLabel = strings.close,
                onClose = onClose,
                holdContent = {
                    if (holdExpiresAt != null) {
                        PickerHoldClock(
                            expiresAt = holdExpiresAt,
                            strings = strings,
                            awaitingServer = lineIsDown,
                        )
                    }
                },
            )
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                if (phase is SeatLayerPickerPhase.Failed && failedPage == pageNumber) {
                    PickerMapErrorView(
                        error = phase.error,
                        tries = tries,
                        onRetry = { pageNumber += 1 },
                        strings = strings,
                        buttonRadius = SeatLayerPickerStyles().buttonRadius,
                    )
                } else {
                    key(pageNumber) {
                        page(bootMode, pageWasUp, Modifier.fillMaxSize())
                    }
                }
            }
        }
    }
}
