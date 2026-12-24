package io.seatlayer.android.compose

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.seatlayer.android.SeatLayerPickerSuiteRequest
import kotlinx.coroutines.launch

/**
 * The form that asks for [suite], over the whole picker: a sheet at the foot of
 * a phone, a dialog in the middle of a large window.
 *
 * It is a window of its own, so the system's Back closes it and it stands over
 * the keyboard. [onClosed] runs once it is gone, whichever way it went.
 */
@Composable
internal fun PickerSuiteFormWindow(
    suite: SeatLayerPickerSuiteRequest,
    form: PickerSuiteFormState,
    onClosed: () -> Unit,
) {
    val window = LocalConfiguration.current
    if (minOf(window.screenWidthDp, window.screenHeightDp) >= DIALOG_WINDOW) {
        PickerSuiteFormDialog(suite, form, onClosed)
    } else {
        PickerSuiteFormSheet(suite, form, onClosed)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickerSuiteFormSheet(
    suite: SeatLayerPickerSuiteRequest,
    form: PickerSuiteFormState,
    onClosed: () -> Unit,
) {
    val scope = LocalSeatLayerPickerScope.current
    val coroutineScope = rememberCoroutineScope()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // The sheet keeps its content clear of the bars and the keyboard itself.
    ModalBottomSheet(
        onDismissRequest = onClosed,
        sheetState = sheet,
        containerColor = scope.theme.surface,
        contentColor = scope.theme.text,
        shape = RoundedCornerShape(
            topStart = scope.styles.cardRadius,
            topEnd = scope.styles.cardRadius,
        ),
    ) {
        PickerSuiteForm(
            suite = suite,
            form = form,
            onLeave = {
                coroutineScope.launch { sheet.hide() }.invokeOnCompletion {
                    if (!sheet.isVisible) onClosed()
                }
            },
        )
    }
}

@Composable
private fun PickerSuiteFormDialog(
    suite: SeatLayerPickerSuiteRequest,
    form: PickerSuiteFormState,
    onClosed: () -> Unit,
) {
    val scope = LocalSeatLayerPickerScope.current
    Dialog(
        onDismissRequest = onClosed,
        // Its own width, and the keyboard as an inset rather than a pan.
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            // The dialog fills its window, so a press beside the card is told here.
            Box(
                Modifier
                    .matchParentSize()
                    .pointerInput(onClosed) { detectTapGestures { onClosed() } },
            )
            Surface(
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(DIALOG_MARGIN)
                    .widthIn(max = DIALOG_WIDTH)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(scope.styles.cardRadius),
                color = scope.theme.surface,
                contentColor = scope.theme.text,
                shadowElevation = 12.dp,
            ) {
                PickerSuiteForm(
                    suite = suite,
                    form = form,
                    onLeave = onClosed,
                    modifier = Modifier.padding(top = PICKER_FORM_SIDE),
                )
            }
        }
    }
}

/** A window at least this wide and this high, in dp, gets the dialog. */
private const val DIALOG_WINDOW = 600
private val DIALOG_WIDTH = 440.dp
private val DIALOG_MARGIN = 24.dp
