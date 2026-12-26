package io.seatlayer.android.compose

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import io.seatlayer.android.BridgeErrorDetails
import io.seatlayer.android.SeatLayerException
import io.seatlayer.android.SeatLayerPickerErrorCodes
import io.seatlayer.android.SeatLayerPickerNotice
import io.seatlayer.android.SeatLayerPickerNoticeTone
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerSnapshot
import io.seatlayer.android.SeatLayerPickerThemeMode
import kotlinx.coroutines.runBlocking

/** The state a picker is in while one of its parts shows, and what that part is known by. */
internal class PartMoment(
    val scenario: PickerEvidenceScenario,
    val readyMade: SemanticsMatcher,
    private val options: SeatLayerPickerOptions = SeatLayerPickerOptions(),
    private val presentation: SeatLayerPickerPresentationState? = null,
    private val capabilities: List<String> = emptyList(),
    private val edit: (SeatLayerPickerSnapshot) -> SeatLayerPickerSnapshot = { it },
    /** What the page says once the picker stands. */
    val then: ((SeatLayerPickerScope) -> Unit)? = null,
) {
    fun scope(): SeatLayerPickerScope = pickerEvidenceScope(
        scenario = scenario,
        themeMode = SeatLayerPickerThemeMode.Light,
        options = options,
        extraCapabilities = capabilities,
        presentationOverride = presentation,
        snapshotEdit = edit,
    )
}

/**
 * When the ready-made picker shows [part], or null where its layout has no such part.
 *
 * There is no `else`: a part added to the picker needs its moment here.
 */
internal fun momentOf(part: SeatLayerPickerPart, wide: Boolean): PartMoment? {
    val words = SeatLayerPickerStrings.localized("en-US")
    val open = SeatLayerPickerPresentationState(cartExpanded = !wide)
    fun chrome(options: SeatLayerPickerChromeOptions) = SeatLayerPickerOptions(chrome = options)
    return when (part) {
        SeatLayerPickerPart.Header ->
            PartMoment(PickerEvidenceScenario.Overview, hasText("Fixture Arena"))
        SeatLayerPickerPart.Legend ->
            PartMoment(PickerEvidenceScenario.Overview, says("Premium"))
        SeatLayerPickerPart.FloorSelector -> PartMoment(
            scenario = PickerEvidenceScenario.Overview,
            readyMade = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList),
            options = chrome(SeatLayerPickerChromeOptions(showFloorStrip = !wide)),
        )
        SeatLayerPickerPart.FloorStrip -> PartMoment(
            scenario = PickerEvidenceScenario.Overview,
            readyMade = says("Upper"),
            options = chrome(SeatLayerPickerChromeOptions(showFloorStripOnPhone = true)),
        )
        SeatLayerPickerPart.SectionNavigator -> PartMoment(
            scenario = PickerEvidenceScenario.Overview,
            readyMade = says("Section 103"),
            options = chrome(SeatLayerPickerChromeOptions(showSectionNavigator = true)),
        ).takeIf { wide }
        SeatLayerPickerPart.DockBar -> PartMoment(
            scenario = PickerEvidenceScenario.SectionFocus,
            readyMade = says("Section 102, "),
            options = SeatLayerPickerOptions(showDockBar = true),
        ).takeUnless { wide }
        SeatLayerPickerPart.AccessibilityFilters ->
            PartMoment(PickerEvidenceScenario.Overview, hasContentDescription(words.accessibility))
        // The still picture stands where a test has no map of its own.
        SeatLayerPickerPart.Map ->
            PartMoment(PickerEvidenceScenario.Overview, hasText("Renderer-owned test canvas"))
        SeatLayerPickerPart.MapControls ->
            PartMoment(PickerEvidenceScenario.Overview, hasContentDescription(words.zoomIn))
        SeatLayerPickerPart.BestAvailable -> PartMoment(
            scenario = PickerEvidenceScenario.Overview,
            readyMade = hasText(words.findSeatsTogether),
            presentation = open,
        )
        SeatLayerPickerPart.SeatConfirmation ->
            PartMoment(PickerEvidenceScenario.Confirmation, says(words.addSeat)).takeIf { wide }
        SeatLayerPickerPart.ConfirmCard ->
            PartMoment(PickerEvidenceScenario.Confirmation, says(words.addSeat)).takeUnless { wide }
        SeatLayerPickerPart.GeneralAdmissionPrompt ->
            PartMoment(PickerEvidenceScenario.GeneralAdmission, hasText("Standing floor"))
        SeatLayerPickerPart.TablePrompt ->
            // Elsewhere the seat card asks about a table.
            PartMoment(
                scenario = PickerEvidenceScenario.Table,
                readyMade = says("2 to 8 at this table"),
                options = SeatLayerPickerOptions(confirmSelection = false),
            )
        SeatLayerPickerPart.CartList ->
            PartMoment(PickerEvidenceScenario.Cart, says(words.removeSeat), presentation = open)
        SeatLayerPickerPart.CartSheet ->
            PartMoment(PickerEvidenceScenario.Overview, hasContentDescription(words.expandCart))
                .takeUnless { wide }
        SeatLayerPickerPart.Venue3D ->
            PartMoment(PickerEvidenceScenario.Venue3D, says(words.recentre))
        SeatLayerPickerPart.SeatViewChrome -> PartMoment(
            scenario = PickerEvidenceScenario.Panorama,
            readyMade = hasText("Drag to look around from this seat"),
        )
        SeatLayerPickerPart.HoldCountdown -> PartMoment(
            scenario = PickerEvidenceScenario.Cart,
            readyMade = says("8:00"),
            presentation = SeatLayerPickerPresentationState(),
        )
        SeatLayerPickerPart.HoldLapse -> PartMoment(
            scenario = PickerEvidenceScenario.Recovery,
            readyMade = hasText(words.holdLapsedTitle),
            presentation = SeatLayerPickerPresentationState(),
        )
        SeatLayerPickerPart.ActionError -> PartMoment(
            scenario = PickerEvidenceScenario.Overview,
            readyMade = hasText(words.holdAlreadyHeldTitle),
            presentation = SeatLayerPickerPresentationState(lastActionError = refusal()),
        )
        SeatLayerPickerPart.CheckoutBar ->
            PartMoment(PickerEvidenceScenario.Overview, hasText(words.findBestSeatsCta))
        SeatLayerPickerPart.Loading ->
            PartMoment(PickerEvidenceScenario.Loading, hasTestTag(PICKER_LOADING_PICTURE_TAG))
        SeatLayerPickerPart.Error ->
            PartMoment(PickerEvidenceScenario.Error, hasText(words.mapDidNotLoad))
        SeatLayerPickerPart.Empty ->
            PartMoment(PickerEvidenceScenario.Empty, hasText(words.soldOutTitle))
        SeatLayerPickerPart.SuiteRequest -> PartMoment(
            scenario = PickerEvidenceScenario.SectionFocus,
            readyMade = says("Price on request"),
            presentation = SeatLayerPickerPresentationState(suiteRequest = evidenceSuiteRequest()),
            capabilities = listOf("suite-ask-v1"),
        )
        SeatLayerPickerPart.AccessPanel -> PartMoment(
            scenario = PickerEvidenceScenario.Overview,
            readyMade = says(words.accessPausedTitle),
            edit = { it.copy(accessStatus = "unavailable", accessReason = "paused") },
        )
        SeatLayerPickerPart.BookedOverlay -> PartMoment(
            scenario = PickerEvidenceScenario.Overview,
            readyMade = hasText(words.allSetTitle),
            presentation = SeatLayerPickerPresentationState(bookedHandoff = fixtureHandoff()),
        )
        SeatLayerPickerPart.Toast -> PartMoment(
            scenario = PickerEvidenceScenario.Overview,
            readyMade = hasText("It’s your turn"),
            then = { scope ->
                runBlocking {
                    scope.stateHolder.hearNotice(
                        SeatLayerPickerNotice("It’s your turn", SeatLayerPickerNoticeTone.Success),
                    )
                }
            },
        )
    }
}

/** A refusal the red line tells, and not the small message. */
internal fun refusal(): SeatLayerException = SeatLayerException.Bridge(
    BridgeErrorDetails(
        code = SeatLayerPickerErrorCodes.HOLD_ALREADY_ACTIVE,
        message = "a hold is already active",
        retryable = false,
        conflicts = emptyList(),
        metadata = null,
    ),
)

/** Drawn as [words], or spoken as them. */
private fun says(words: String): SemanticsMatcher =
    hasText(words, substring = true) or hasContentDescription(words, substring = true)
