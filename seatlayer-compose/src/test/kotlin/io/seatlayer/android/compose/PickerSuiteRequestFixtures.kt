package io.seatlayer.android.compose

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerSuiteRequest
import io.seatlayer.android.SeatLayerPickerThemeMode
import io.seatlayer.android.SeatLayerSuiteRequestForm
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/* One event that sells Suite 4 on request, and a page that answers for its organizer. */

internal fun evidenceSuiteRequest(
    id: String = "suite-4",
    name: String = "Suite 4",
): SeatLayerPickerSuiteRequest = SeatLayerPickerSuiteRequest(
    id = id,
    name = name,
    seatId = "$id:2",
    form = SeatLayerSuiteRequestForm(
        title = "Ask for $name",
        send = "Send request",
        about = "12 guests · Suite level",
        name = "Name",
        email = "Email",
        phone = "Phone (optional)",
        message = "Message (optional)",
        back = "Back",
        sent = "Your request is sent. The organizer answers by email.",
        done = "Done",
        nameLimit = 12,
    ),
    guests = 12,
    guestsText = "12 guests",
    kindText = "Whole suite",
    placeText = "Rows A–B, seats 1–6",
    includedText = "Private bar and parking",
    priceText = "Price on request",
    askText = "Ask for this suite",
    categoryKey = "premium",
    seatIds = (1..12).map { "$id:$it" },
)

/** A picker whose buyer has pressed [suite], over a page that answers with [answer]. */
internal fun suiteRequestScope(
    suite: SeatLayerPickerSuiteRequest? = evidenceSuiteRequest(),
    scenario: PickerEvidenceScenario = PickerEvidenceScenario.SectionFocus,
    themeMode: SeatLayerPickerThemeMode = SeatLayerPickerThemeMode.Light,
    options: SeatLayerPickerOptions = SeatLayerPickerOptions(),
    answer: PickerEvidenceAnswer = { _, _ -> null },
): SeatLayerPickerScope = pickerEvidenceScope(
    scenario = scenario,
    themeMode = themeMode,
    options = options,
    extraCapabilities = listOf("suite-ask-v1"),
    presentationOverride = SeatLayerPickerPresentationState(suiteRequest = suite),
    extraCommands = listOf("picker.requestSuite", "picker.deselectObjects"),
    answer = answer,
)

/** What the page answers to a request: that the organizer has it, or what is wrong. */
internal fun suiteRequestAnswer(
    sent: Boolean = false,
    name: String? = null,
    email: String? = null,
    message: String? = null,
): JsonElement = buildJsonObject {
    put("sent", sent)
    putJsonObject("fields") {
        name?.let { put("name", JsonPrimitive(it)) }
        email?.let { put("email", JsonPrimitive(it)) }
    }
    message?.let { put("messageText", it) }
}

/** The text under [key], as the page reads it. */
internal fun JsonObject.words(key: String): String? = (get(key) as? JsonPrimitive)?.content

/** The texts of the list under [key]. */
internal fun JsonObject?.wordList(key: String): List<String> =
    (this?.get(key) as? JsonArray).orEmpty().map { (it as JsonPrimitive).content }

/** Whether a word or a line of this text has no room. */
internal fun SemanticsNodeInteraction.isCut(): Boolean {
    val results = mutableListOf<TextLayoutResult>()
    performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
    val layout = results.single()
    // A line box may be a few pixels lower than the letters measured in it.
    val missing = layout.multiParagraph.height - layout.size.height
    return missing > layout.getLineBottom(0) / 4 ||
        (0 until layout.lineCount).any(layout::isLineEllipsized)
}
