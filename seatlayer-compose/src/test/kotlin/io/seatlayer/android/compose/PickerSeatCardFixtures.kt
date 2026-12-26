package io.seatlayer.android.compose

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.seatlayer.android.BuyerAccessToken
import io.seatlayer.android.SeatLayerPickerCardIntent
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerPickerSnapshot
import io.seatlayer.android.SeatLayerPickerThemeMode
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.ByteArrayOutputStream
import java.util.Base64

/* Row D of the stalls, a card that asks about its seats, and what they see. */

/** Seat [number] of row D, at one price. */
internal fun evidenceRowSeat(number: Int = 3, price: Double = 60.0): SeatLayerPickerSelectedSeat =
    evidenceCardSeat().copy(
        id = "d$number",
        label = "D-$number",
        displayLabel = "Stalls · Row D · Seat $number",
        objectId = "d$number",
        sectionLabel = "Stalls",
        rowLabel = "D",
        seatNumber = "$number",
        price = price,
        tiers = emptyList(),
        tierId = null,
        accessibility = emptyList(),
    )

/** A picker that asks about [seat], on the map or [inScene]. */
internal fun evidenceCardScope(
    seat: SeatLayerPickerSelectedSeat = evidenceRowSeat(),
    intent: SeatLayerPickerCardIntent = SeatLayerPickerCardIntent.Add,
    options: SeatLayerPickerOptions = SeatLayerPickerOptions(),
    callbacks: SeatLayerPickerCallbacks = SeatLayerPickerCallbacks(),
    capabilities: List<String> = emptyList(),
    mode: SeatLayerPickerThemeMode = SeatLayerPickerThemeMode.Light,
    inScene: Boolean = false,
    busy: Boolean = false,
    answer: PickerEvidenceAnswer = { _, _ -> null },
    snapshotEdit: (SeatLayerPickerSnapshot) -> SeatLayerPickerSnapshot = { it },
): SeatLayerPickerScope = pickerEvidenceScope(
    scenario = evidenceCardScenario(inScene),
    themeMode = mode,
    options = options,
    callbacks = callbacks,
    extraCapabilities = capabilities,
    presentationOverride = SeatLayerPickerPresentationState(
        candidateSeat = seat,
        cardIntent = intent,
        actionInFlight = busy,
    ),
    extraCommands = listOf(
        "picker.seatStill",
        "picker.setSelectionFocus",
        "picker.deselectObjects",
    ),
    answer = answer,
    snapshotEdit = { snapshot ->
        val shown = if (inScene) snapshot.inTheScene(places = null) else snapshot
        snapshotEdit(shown.copy(selection = listOf(seat)))
    },
)

/** The still picture behind a card. */
internal fun evidenceCardScenario(inScene: Boolean): PickerEvidenceScenario =
    if (inScene) PickerEvidenceScenario.Venue3D else PickerEvidenceScenario.SectionFocus

/** This picker in another language. */
internal fun SeatLayerPickerScope.speaking(language: String): SeatLayerPickerScope {
    val words = SeatLayerPickerStrings.localized(language)
    return object : SeatLayerPickerScope by this {
        override val strings: SeatLayerPickerStrings = words
    }
}

/**
 * Draws [card] in an area [width] by [height], tagged [SEAT_CARD_AREA], as an app does in
 * a layout of its own. It follows the picker's state.
 */
internal fun ComposeContentTestRule.showSeatCard(
    scope: SeatLayerPickerScope,
    width: Dp = 360.dp,
    height: Dp = 700.dp,
    fontScale: Float = 1f,
    direction: LayoutDirection = LayoutDirection.Ltr,
    photograph: () -> ByteArray = ::evidencePicture,
    card: @Composable () -> Unit = { SeatLayerConfirmCard() },
) {
    setContent {
        SeatLayerPickerThemeProvider(
            mode = scope.themeMode,
            explicitTheme = scope.theme,
            branding = null,
        ) {
            CompositionLocalProvider(
                LocalDensity provides Density(LocalDensity.current.density, fontScale),
                LocalLayoutDirection provides direction,
                LocalSeatLayerPickerScope provides scope.following(),
                LocalPickerTablePrompts provides remember { PickerTablePrompts() },
                LocalSeatLayerBuyerAssets provides scope.evidenceAssets(photograph),
            ) {
                Box(Modifier.width(width).height(height)) {
                    Box(Modifier.testTag(SEAT_CARD_AREA)) { card() }
                }
            }
        }
    }
    waitForIdle()
}

/** The venue's photographs, each of them what [photograph] gives. */
internal fun SeatLayerPickerScope.evidenceAssets(photograph: () -> ByteArray) =
    SeatLayerBuyerAssetLoader(
        eventKey = stateHolder.configuration.event,
        token = BuyerAccessToken(token = "test-bearer"),
        fetch = { _, _ -> photograph() },
    )

/** The dialog the card is. */
internal fun ComposeContentTestRule.seatCard(): SemanticsNodeInteraction = onNode(DIALOG)

/** Waits until no card is up. */
internal fun ComposeContentTestRule.seatCardIsGone() {
    settle()
    onAllNodes(DIALOG).assertCountEquals(0)
}

/** Where [words] stand on the card. */
internal fun ComposeContentTestRule.boundsOf(words: String): DpRect =
    onNode(hasText(words), useUnmergedTree = true).getUnclippedBoundsInRoot()

internal fun SemanticsNodeInteraction.textLayout(): TextLayoutResult {
    val results = mutableListOf<TextLayoutResult>()
    fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
    return results.single()
}

/** Waits for the view: its bytes become a picture off the main thread. */
internal fun ComposeContentTestRule.waitForSeatPicture() = waitUntil(PICTURE_WAIT) {
    onAllNodesWithTag(PICKER_SEAT_PICTURE_TAG, useUnmergedTree = true)
        .fetchSemanticsNodes().isNotEmpty()
}

/** A stage between two walls, large enough to tell its sides apart. */
internal fun evidencePicture(): ByteArray {
    val bitmap = Bitmap.createBitmap(PICTURE_WIDTH, PICTURE_HEIGHT, Bitmap.Config.ARGB_8888)
    for (x in 0 until PICTURE_WIDTH) {
        for (y in 0 until PICTURE_HEIGHT) {
            val stage = x in 8..23 && y in 5..11
            val color = when {
                stage -> 0xFFE0A050
                y > 11 -> 0xFF6E6257
                x < 16 -> 0xFF26324A
                else -> 0xFF4A2632
            }
            bitmap.setPixel(x, y, color.toInt())
        }
    }
    val sink = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.PNG, 100, sink)
    return sink.toByteArray()
}

/** What a page answers that has drawn the view from a seat. */
internal fun evidenceStill(): JsonElement {
    val picture = Base64.getEncoder().encodeToString(evidencePicture())
    return JsonObject(mapOf("image" to JsonPrimitive("data:image/png;base64,$picture")))
}

internal const val SEAT_CARD_AREA = "card"
private val DIALOG = SemanticsMatcher.keyIsDefined(SemanticsProperties.IsDialog)
private const val PICTURE_WAIT = 5_000L
private const val PICTURE_WIDTH = 32
private const val PICTURE_HEIGHT = 18
