package io.seatlayer.android.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.seatlayer.android.SeatLayerPickerSuiteRequest
import io.seatlayer.android.SeatLayerSuiteRequestForm
import kotlinx.coroutines.flow.first

/**
 * What is typed for [suite], and "Your request is sent" in its place afterwards.
 *
 * Its pane is named after what it shows, so a screen reader hears the form's
 * title when it opens and the sentence that it is sent when that comes.
 */
@Composable
internal fun PickerSuiteForm(
    suite: SeatLayerPickerSuiteRequest,
    form: PickerSuiteFormState,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val words = suite.form
    val pane = if (form.sent) words.sent.ifEmpty { suite.name } else words.title
    Box(modifier.fillMaxWidth().semantics { paneTitle = pane }) {
        if (form.sent) {
            PickerSuiteSent(suite, onLeave)
        } else {
            PickerSuiteFields(words, form, onLeave)
        }
    }
}

@Composable
private fun PickerSuiteFields(
    words: SeatLayerSuiteRequestForm,
    form: PickerSuiteFormState,
    onLeave: () -> Unit,
) {
    val scope = LocalSeatLayerPickerScope.current
    val title = remember { FocusRequester() }
    val name = remember { FocusRequester() }
    val email = remember { FocusRequester() }
    val refused = remember { BringIntoViewRequester() }
    PickerFormStart(title = title, first = name.takeIf { form.name.isEmpty() })
    PickerFormAnswered(form, name, email, refused)

    val fields: @Composable ColumnScope.() -> Unit = {
        PickerFormHead(words, Modifier.focusRequester(title).focusable())
        PickerFormField(
            label = words.name,
            value = form.name,
            limit = words.nameLimit,
            keyboard = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Next,
            ),
            onValue = form::typeName,
            modifier = FIELD.focusRequester(name),
            fills = ContentType.PersonFullName,
            fault = form.answer.nameText,
        )
        PickerFormField(
            label = words.email,
            value = form.email,
            limit = words.emailLimit,
            keyboard = KeyboardOptions(
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
            ),
            onValue = form::typeEmail,
            modifier = FIELD.focusRequester(email),
            fills = ContentType.EmailAddress,
            fault = form.answer.emailText,
        )
        PickerFormField(
            label = words.phone,
            value = form.phone,
            limit = words.phoneLimit,
            keyboard = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Next,
            ),
            onValue = form::typePhone,
            modifier = FIELD,
            fills = ContentType.PhoneNumber,
        )
        PickerFormField(
            label = words.message,
            value = form.message,
            limit = words.messageLimit,
            keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            onValue = form::typeMessage,
            modifier = FIELD,
            lines = MESSAGE_LINES,
        )
    }
    val answers: @Composable () -> Unit = {
        PickerFormAnswers(words, form, refused, onLeave)
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // A phone on its side over its keyboard. The fields stay where they are in
        // the tree when that comes and goes, or the one typed in would lose its focus.
        val low = maxHeight < LOW_ROOM
        Column {
            PickerCardScroll(
                scroll = rememberScrollState(),
                ground = scope.theme.surface,
                modifier = Modifier.weight(1f, fill = false),
            ) {
                fields()
                if (low) answers()
            }
            if (!low) answers()
        }
    }
}

/**
 * Where the form starts: in its [first] field with the keyboard up, or at its
 * [title] with a screen reader. Null leaves a form that is typed in already as it is.
 */
@Composable
private fun PickerFormStart(title: FocusRequester, first: FocusRequester?) {
    val reader = pickerScreenReaderOn()
    val keyboard = LocalSoftwareKeyboardController.current
    val window = LocalWindowInfo.current
    LaunchedEffect(Unit) {
        val start = if (reader) title else first ?: return@LaunchedEffect
        // Placed first: what is not laid out yet takes no focus.
        withFrameNanos { }
        runCatching { start.requestFocus() }
        if (reader) return@LaunchedEffect
        // A window that is still opening shows no keyboard.
        snapshotFlow { window.isWindowFocused }.first { it }
        keyboard?.show()
    }
}

/** Takes the buyer to what is wrong each time a try was answered. */
@Composable
private fun PickerFormAnswered(
    form: PickerSuiteFormState,
    name: FocusRequester,
    email: FocusRequester,
    refused: BringIntoViewRequester,
) {
    // A form that comes back keeps its faults, and is no new answer.
    var heard by remember(form) { mutableIntStateOf(form.answers) }
    LaunchedEffect(form.answers) {
        if (form.answers == heard) return@LaunchedEffect
        heard = form.answers
        val answer = form.answer
        // The lines are drawn first, so the whole field comes into view.
        withFrameNanos { }
        when {
            answer.nameText != null -> runCatching { name.requestFocus() }
            answer.emailText != null -> runCatching { email.requestFocus() }
            answer.messageText != null -> refused.bringIntoView()
        }
    }
}

@Composable
private fun PickerFormHead(words: SeatLayerSuiteRequestForm, title: Modifier) {
    val scope = LocalSeatLayerPickerScope.current
    SeatLayerPickerText(
        words.title,
        modifier = Modifier
            .padding(horizontal = PICKER_FORM_SIDE)
            .then(title)
            .semantics { heading() },
        style = pickerFormTitleStyle(),
    )
    if (words.about.isEmpty()) return
    SeatLayerPickerText(
        words.about,
        modifier = Modifier.padding(start = PICKER_FORM_SIDE, end = PICKER_FORM_SIDE, top = 4.dp),
        color = scope.theme.mutedText,
        fontSize = 13.sp,
        style = TextStyle(lineHeight = 1.45.em),
    )
}

@Composable
private fun PickerFormAnswers(
    words: SeatLayerSuiteRequestForm,
    form: PickerSuiteFormState,
    refused: BringIntoViewRequester,
    onLeave: () -> Unit,
) {
    val scope = LocalSeatLayerPickerScope.current
    Column(Modifier.fillMaxWidth().padding(PICKER_FORM_SIDE)) {
        // There before its words are: a region that arrives with them is not read out.
        Box(
            Modifier
                .bringIntoViewRequester(refused)
                .semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            form.answer.messageText?.let { text ->
                SeatLayerPickerText(
                    text,
                    modifier = Modifier.padding(bottom = 10.dp),
                    style = pickerFaultStyle(),
                )
            }
        }
        PromptActions(
            confirmLabel = words.send,
            onCancel = onLeave,
            onConfirm = { form.send(scope) },
            cancelLabel = words.back,
            enabled = true,
            waiting = form.sending,
        )
    }
}

/** In the form's place once the organizer has it: who answers, and how. */
@Composable
private fun PickerSuiteSent(suite: SeatLayerPickerSuiteRequest, onLeave: () -> Unit) {
    val scope = LocalSeatLayerPickerScope.current
    val theme = scope.theme
    val reader = pickerScreenReaderOn()
    val focus = LocalFocusManager.current
    val done = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        focus.clearFocus()
        withFrameNanos { }
        // A reader hears the sentence and goes on from the name over it.
        if (!reader) runCatching { done.requestFocus() }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(
                start = PICKER_FORM_SIDE,
                end = PICKER_FORM_SIDE,
                top = 6.dp,
                bottom = PICKER_FORM_SIDE,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(52.dp).background(theme.accent.copy(alpha = DISC), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            SeatLayerPickerIcon(
                glyph = SeatLayerPickerGlyph.Check,
                color = pickerReadableAccent(
                    theme.accent,
                    theme.text,
                    theme.surface,
                    theme.background,
                    floor = PICKER_MARK_CONTRAST,
                ),
                modifier = Modifier.size(28.dp),
            )
        }
        SeatLayerPickerText(
            suite.name,
            modifier = Modifier.padding(top = 14.dp).semantics { heading() },
            style = pickerFormTitleStyle().copy(textAlign = TextAlign.Center),
        )
        SeatLayerPickerText(
            suite.form.sent,
            modifier = Modifier.padding(top = 4.dp),
            color = theme.mutedText,
            fontSize = 14.sp,
            style = TextStyle(lineHeight = 1.45.em, textAlign = TextAlign.Center),
        )
        Button(
            onClick = onLeave,
            modifier = Modifier
                .padding(top = PICKER_FORM_SIDE)
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .focusRequester(done),
            shape = RoundedCornerShape(scope.styles.buttonRadius),
        ) { Text(suite.form.done, textAlign = TextAlign.Center) }
    }
}

@Composable
private fun pickerFormTitleStyle(): TextStyle = TextStyle(
    color = LocalSeatLayerPickerScope.current.theme.text,
    fontSize = 18.sp,
    fontWeight = FontWeight.W800,
    lineHeight = 1.25.em,
)

/** The one side padding of the form. */
internal val PICKER_FORM_SIDE = 18.dp

private val FIELD = Modifier.padding(start = PICKER_FORM_SIDE, end = PICKER_FORM_SIDE, top = 14.dp)

/** Under this much room the buttons scroll too: pinned, they would leave no field in sight. */
private val LOW_ROOM = 300.dp
private const val MESSAGE_LINES = 2
private const val DISC = 0.14f
