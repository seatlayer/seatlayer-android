package io.seatlayer.android.compose

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.seatlayer.android.SeatLayerConnectionShown
import io.seatlayer.android.SeatLayerException
import io.seatlayer.android.SeatLayerPickerErrorCodes
import io.seatlayer.android.buyerMessage
import java.io.IOException
import java.util.WeakHashMap
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Why a page did not open, as far as the buyer is concerned. */
internal enum class PickerPageFailure {
    /** Nothing answered: the device has no connection, or a poor one. */
    Unreached,

    /** A server answered with a fault of its own. */
    Server,

    /** Anything else, a page that only answered too slowly included. */
    Other,
}

internal fun pickerPageFailure(error: SeatLayerException?): PickerPageFailure = when (error) {
    is SeatLayerException.Timeout -> PickerPageFailure.Unreached
    is SeatLayerException.Transport ->
        if (error.cause is IOException) PickerPageFailure.Unreached else PickerPageFailure.Other
    is SeatLayerException.Bridge -> bridgeFailure(error)
    else -> PickerPageFailure.Other
}

private fun bridgeFailure(error: SeatLayerException.Bridge): PickerPageFailure {
    val details = error.details
    val status = ((details.metadata as? JsonObject)?.get("status") as? JsonPrimitive)
        ?.content?.toIntOrNull()
    return when {
        // These have words of their own.
        error.buyerMessage != null || error.code == SeatLayerPickerErrorCodes.LINE_WAITING ->
            PickerPageFailure.Other
        error.code == "sl_timeout" || error.code == "host_timeout" -> PickerPageFailure.Unreached
        status == null -> if (pickerReachedNoServer(details.message)) {
            PickerPageFailure.Unreached
        } else {
            PickerPageFailure.Other
        }
        status >= SERVER_FAULT &&
            (error.code in PAGE_FALLBACK_CODES || details.message.startsWith("request_failed")) ->
            PickerPageFailure.Server
        else -> PickerPageFailure.Other
    }
}

private val PAGE_FALLBACK_CODES = setOf("command_failed", "picker_error", "internal_error")
private const val SERVER_FAULT = 500

/** How long the panel waits before its retry number [tries]: 10 s, 20 s, then 30 s. */
internal fun pickerOfflineRetryMillis(tries: Int): Long = when (tries) {
    0 -> 10_000L
    1 -> 20_000L
    else -> 30_000L
}

/**
 * How many times a page was opened again without the buyer, kept outside the
 * panel: each retry takes the panel down and may put it back.
 */
internal class PickerOfflineTries(private val now: () -> Long = SystemClock::elapsedRealtime) {
    private var count = 0
    private var last = now()

    /** The next wait. A picker that was fine for a while starts at the first again. */
    fun nextWait(): Long {
        if (now() - last > FORGET_AFTER_MILLIS) count = 0
        return pickerOfflineRetryMillis(count)
    }

    fun tried() {
        count += 1
        last = now()
    }

    private companion object {
        const val FORGET_AFTER_MILLIS = 120_000L
    }
}

private val offlineTries = WeakHashMap<Any, PickerOfflineTries>()

/** The tries of [owner], which outlives the panel. Read on the main thread only. */
internal fun pickerOfflineTriesOf(owner: Any): PickerOfflineTries =
    offlineTries.getOrPut(owner) { PickerOfflineTries() }

/**
 * The page did not open because nothing answered: a sign, "You’re offline", what
 * to do, and "Try again".
 *
 * While the app is in front it also tries again by itself; in the background it
 * waits.
 */
@Composable
internal fun PickerOfflinePanel(
    tries: PickerOfflineTries,
    onRetry: () -> Unit,
    strings: SeatLayerPickerStrings,
    buttonRadius: Dp,
    modifier: Modifier = Modifier,
) {
    val theme = LocalSeatLayerPickerTheme.current
    val inFront = pickerAppInFront()
    val currentOnRetry by rememberUpdatedState(onRetry)
    LaunchedEffect(tries, inFront) {
        while (inFront) {
            delay(tries.nextWait())
            tries.tried()
            currentOnRetry()
        }
    }
    Box(
        modifier = modifier.fillMaxSize().background(theme.background),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PANEL_GUTTER, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val dark = theme.background.luminance() < DARK_LUMINANCE
            Box(
                Modifier
                    .size(56.dp)
                    .background(if (dark) theme.surface else theme.background, CircleShape)
                    .border(1.dp, theme.divider, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                PickerConnectionSign(
                    shown = SeatLayerConnectionShown.Offline,
                    color = pickerConnectionSignColor(SeatLayerConnectionShown.Offline, theme),
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                strings.offline,
                modifier = Modifier.semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                },
                color = theme.text,
                fontSize = 17.sp,
                lineHeight = 1.3.em,
                fontWeight = FontWeight.Bold,
                fontFamily = theme.fontFamily,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                strings.checkConnection,
                modifier = Modifier.widthIn(max = 320.dp),
                color = theme.mutedText,
                fontSize = 14.sp,
                lineHeight = 1.45.em,
                fontFamily = theme.fontFamily,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onRetry,
                modifier = Modifier.sizeIn(
                    minWidth = 128.dp,
                    minHeight = SeatLayerSizeTokens.MINIMUM_HIT_TARGET.dp,
                ),
                shape = RoundedCornerShape(buttonRadius),
                colors = ButtonDefaults.buttonColors(
                    containerColor = theme.accent,
                    contentColor = theme.onAccent,
                ),
                contentPadding = PaddingValues(horizontal = 22.dp),
            ) {
                Text(
                    strings.retry,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = theme.fontFamily,
                )
            }
        }
    }
}

@Composable
private fun pickerAppInFront(): Boolean {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var inFront by remember(lifecycle) {
        mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> inFront = true
                Lifecycle.Event.ON_PAUSE -> inFront = false
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    return inFront
}

private val PANEL_GUTTER = 28.dp
private const val DARK_LUMINANCE = 0.35f
