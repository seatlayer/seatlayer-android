package io.seatlayer.android.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * One field of a form: its name over it, and what is wrong with it under it.
 *
 * Name, field and fault are one node for a screen reader, and a press on any of
 * them types in the field. It takes no more than [limit]. More than one line
 * shows [lines] and grows by three before it scrolls.
 */
@Composable
internal fun PickerFormField(
    label: String,
    value: String,
    limit: Int,
    keyboard: KeyboardOptions,
    onValue: (String) -> Unit,
    modifier: Modifier = Modifier,
    fills: ContentType? = null,
    fault: String? = null,
    lines: Int = 1,
) {
    val theme = LocalSeatLayerPickerScope.current.theme
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val edge = when {
        fault != null -> theme.error
        focused -> theme.accent
        else -> theme.mutedText.copy(alpha = theme.mutedText.alpha * RESTING_EDGE)
    }
    val shape = RoundedCornerShape(SeatLayerRadiusTokens.CONTROL.dp)
    BasicTextField(
        value = value,
        onValueChange = { onValue(pickerWithinLimit(value, it, limit)) },
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                fills?.let { contentType = it }
                fault?.let(::error)
            },
        textStyle = TextStyle(
            color = theme.text,
            fontSize = 16.sp,
            fontWeight = FontWeight.W500,
            fontFamily = theme.fontFamily,
            lineHeight = 1.35.em,
        ),
        keyboardOptions = keyboard,
        singleLine = lines == 1,
        minLines = lines,
        maxLines = if (lines == 1) 1 else lines + MORE_LINES,
        interactionSource = interactions,
        cursorBrush = SolidColor(theme.accent),
        decorationBox = { typed ->
            Column {
                SeatLayerPickerText(
                    label,
                    color = theme.mutedText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.W600,
                    style = TextStyle(lineHeight = 1.3.em),
                )
                Box(
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .background(
                            theme.background.copy(alpha = GROUND).compositeOver(theme.surface),
                            shape,
                        )
                        .border(if (focused) 2.dp else 1.dp, edge, shape)
                        .padding(horizontal = 12.dp, vertical = 13.dp),
                    contentAlignment = Alignment.CenterStart,
                ) { typed() }
                if (fault != null) {
                    SeatLayerPickerText(
                        fault,
                        // Read as the field's own fault.
                        modifier = Modifier.padding(top = 6.dp).clearAndSetSemantics { },
                        style = pickerFaultStyle(),
                    )
                }
            }
        },
    )
}

/** How a form says what is wrong, under a field and over its buttons. */
@Composable
internal fun pickerFaultStyle(): TextStyle = TextStyle(
    color = LocalSeatLayerPickerScope.current.theme.error,
    fontSize = 13.sp,
    fontWeight = FontWeight.W600,
    lineHeight = 1.4.em,
)

private const val MORE_LINES = 3
private const val RESTING_EDGE = 0.6f

/** How much of the picker's ground shows in a field. */
private const val GROUND = 0.55f
