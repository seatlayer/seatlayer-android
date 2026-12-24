package io.seatlayer.android

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/*
 * A whole suite that shows no price: the buyer asks the organizer for it.
 *
 * The page writes every word of its card and its form in the buyer's language,
 * checks what was typed and sends it. The picker prints and asks.
 */

/** The capability of a page that hands the picker a suite buyers ask for. */
internal const val SUITE_ASK_CAPABILITY: String = "suite-ask-v1"
internal const val SUITE_ASK_EVENT: String = "suite.ask"
internal const val REQUEST_SUITE_COMMAND: String = "picker.requestSuite"

/**
 * The suite the buyer has pressed, which the organizer sells on request.
 *
 * It is in no cart and in no selection; the map keeps it lit until
 * [SeatLayerPickerController.dismissSuiteRequest]. All words are ready to print.
 */
public data class SeatLayerPickerSuiteRequest(
    /** What the page calls the suite. */
    val id: String,
    /** "Suite 4". */
    val name: String,
    /** The seat that was pressed: the 3D view and the view from here are its. */
    val seatId: String,
    /** The words of the form that asks for it. */
    val form: SeatLayerSuiteRequestForm,
    val guests: Int = 0,
    /** "12 guests". */
    val guestsText: String = "",
    /** What it is, in the place of a ticket type: "Whole suite". */
    val kindText: String = "",
    /** Where its seats are, "Rows A–B, seats 1–6"; null on a plan without rows. */
    val placeText: String? = null,
    /** "Private bar and parking", or null when the organizer wrote nothing. */
    val includedText: String? = null,
    /** In the place of a price: "Price on request". */
    val priceText: String = "",
    /** The card's button: "Ask for this suite". */
    val askText: String = "",
    /** Its category in the catalog, whose colour the card shows. */
    val categoryKey: String? = null,
    /** The page's ids of all its seats. */
    val seatIds: List<String> = emptyList(),
)

/** The words of the form that asks for a suite, and the longest answers. */
public data class SeatLayerSuiteRequestForm(
    /** "Ask for Suite 4". */
    val title: String,
    /** The button that sends the form. */
    val send: String,
    /** Under the title: the guests, and the level on a plan with more than one. */
    val about: String = "",
    /** The name of each field. */
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val message: String = "",
    /** The button that brings the card again. */
    val back: String = "",
    /** What stands in the form's place once the organizer has it. */
    val sent: String = "",
    /** The button under [sent]. */
    val done: String = "",
    /** How many characters each field takes. */
    val nameLimit: Int = 120,
    val emailLimit: Int = 254,
    val phoneLimit: Int = 40,
    val messageLimit: Int = 1_000,
)

/** What became of a request that was sent. The sentences are the page's own. */
public data class SeatLayerSuiteRequestAnswer(
    /** Whether the organizer has it. */
    val sent: Boolean,
    /** What is wrong with the name; null when nothing is. */
    val nameText: String? = null,
    /** What is wrong with the email address; null when nothing is. */
    val emailText: String? = null,
    /** Why the request as a whole was refused; null when it was not. */
    val messageText: String? = null,
)

/** `evt suite.ask`, or null without what the card and its form need. */
internal fun decodeSeatLayerSuiteRequest(value: JsonElement?): SeatLayerPickerSuiteRequest? {
    val root = (value as? JsonObject)?.objectValue("suite") ?: return null
    return SeatLayerPickerSuiteRequest(
        id = root.words("id") ?: return null,
        name = root.words("name") ?: return null,
        seatId = root.words("seatId") ?: return null,
        form = decodeSuiteRequestForm(root.objectValue("form")) ?: return null,
        guests = exactPickerInteger(root["guests"])?.coerceAtLeast(0) ?: 0,
        guestsText = root.words("guestsText").orEmpty(),
        kindText = root.words("kindText").orEmpty(),
        placeText = root.words("placeText"),
        includedText = root.words("includedText"),
        priceText = root.words("priceText").orEmpty(),
        askText = root.words("askText").orEmpty(),
        categoryKey = root.words("categoryKey"),
        seatIds = uniquePickerStrings(root["seatIds"]),
    )
}

private fun decodeSuiteRequestForm(root: JsonObject?): SeatLayerSuiteRequestForm? {
    root ?: return null
    val limits = root.objectValue("limits")
    fun limit(field: String, most: Int): Int =
        exactPickerInteger(limits?.get(field))?.takeIf { it > 0 } ?: most

    val form = SeatLayerSuiteRequestForm(
        title = root.words("title") ?: return null,
        send = root.words("send") ?: return null,
        about = root.words("about").orEmpty(),
        name = root.words("name").orEmpty(),
        email = root.words("email").orEmpty(),
        phone = root.words("phone").orEmpty(),
        message = root.words("message").orEmpty(),
        back = root.words("back").orEmpty(),
        sent = root.words("sent").orEmpty(),
        done = root.words("done").orEmpty(),
    )
    return form.copy(
        nameLimit = limit("name", form.nameLimit),
        emailLimit = limit("email", form.emailLimit),
        phoneLimit = limit("phone", form.phoneLimit),
        messageLimit = limit("message", form.messageLimit),
    )
}

/** The answer to `picker.requestSuite`; one that says nothing was not sent. */
internal fun decodeSuiteRequestAnswer(value: JsonElement?): SeatLayerSuiteRequestAnswer {
    val root = value as? JsonObject
    val fields = root?.objectValue("fields")
    return SeatLayerSuiteRequestAnswer(
        sent = root?.boolean("sent") ?: false,
        nameText = fields?.words("name"),
        emailText = fields?.words("email"),
        messageText = root?.words("messageText"),
    )
}

/** The latest press counts: a standing area is asked about no longer. */
internal fun SeatLayerPickerPresentationState.askingFor(
    suite: SeatLayerPickerSuiteRequest,
): SeatLayerPickerPresentationState = copy(
    suiteRequest = suite,
    activePrompt = if (activePrompt is SeatLayerPickerPrompt.GeneralAdmission) {
        pendingTable?.let(SeatLayerPickerPrompt::Table)
    } else {
        activePrompt
    },
)

/**
 * This state without its suite where [now] has a seat that was not there
 * [before] and is not the suite's own: the buyer pressed another place.
 */
internal fun SeatLayerPickerPresentationState.makingRoomFor(
    before: List<SeatLayerPickerSelectedSeat>,
    now: List<SeatLayerPickerSelectedSeat>,
): SeatLayerPickerPresentationState {
    val asked = suiteRequest ?: return this
    val known = asked.seatIds + before.map { it.id }
    return if (now.all { it.id in known }) this else copy(suiteRequest = null)
}
