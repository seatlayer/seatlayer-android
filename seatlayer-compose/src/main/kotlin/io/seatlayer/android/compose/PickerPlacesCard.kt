package io.seatlayer.android.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import io.seatlayer.android.SeatLayerPickerAmounts
import io.seatlayer.android.SeatLayerPickerCategoryTier
import io.seatlayer.android.SeatLayerPickerHapticCue
import io.seatlayer.android.priceOfferOf

/*
 * The card that asks how many: tickets of a standing area, or guests at a table. It is
 * the seat card with another question on it.
 */

/** What the card offers a choice of. */
internal class PickerPlacesChoice(
    val categoryKey: String?,
    val currency: String,
    val tiers: List<SeatLayerPickerCategoryTier>,
    val tier: SeatLayerPickerCategoryTier?,
    val amounts: SeatLayerPickerAmounts,
    /** The number the card opens with. */
    val first: Int = amounts.least,
    /** Whether the minus and the plus are there. */
    val keys: Boolean = amounts.least < amounts.most,
)

/**
 * Says [words], and lets the buyer change what is in [choice].
 *
 * [onAnswer] and [onClose] are the card's two answers, and [other] is one more beside the
 * first. [wide] is the card in the middle of a wide map.
 */
@Composable
internal fun PickerPlacesCard(
    words: PickerPlacesWords,
    choice: PickerPlacesChoice,
    question: PickerPlacesQuestion,
    part: SeatLayerPickerPart,
    wide: Boolean,
    onAnswer: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    other: PickerCardLook? = null,
) {
    val scope = LocalSeatLayerPickerScope.current
    val shows = scope.options.seatCard
    val style = scope.styles.parts[part] ?: scope.styles[SeatLayerPickerPart.ConfirmCard]
    val category = scope.state.snapshot?.categories?.firstOrNull { it.key == choice.categoryKey }
    val busy = question.answering
    LaunchedEffect(question) {
        scope.controller.emitHaptic(SeatLayerPickerHapticCue.CardArrived)
    }
    PickerCardShell(
        question = question,
        name = scope.strings.seatIdentity(
            listOfNotNull(words.names.title, words.names.place.ifEmpty { null }, words.price?.whole),
        ),
        ways = PickerCardWays(
            answer = words.answer,
            onAnswer = onAnswer,
            onClose = suspend {
                onClose()
                true
            }.takeIf { !busy },
        ),
        style = style,
        modifier = modifier,
        wide = wide,
    ) { leave ->
        PickerCardFace(
            content = PickerCardContent(
                head = { besideClose ->
                    PickerSeatCardHead(
                        names = words.names,
                        color = (parseColor(category?.color.orEmpty()) ?: scope.theme.accent)
                            .takeIf { shows.showCategory },
                        price = words.price,
                        besideClose = besideClose,
                        priceQuiet = words.priceQuiet,
                    )
                },
                parts = pickerPlacesParts(words, choice, question),
                answer = { PickerSeatCardPrimary(label = words.answer, onClick = onAnswer) },
                labels = listOf(words.answer),
                other = other,
            ),
            ground = style.containerColor ?: scope.theme.surface,
            onClose = leave,
        )
    }
}

/** What is worth knowing, the ticket types, the number, and why an answer was refused. */
@Composable
private fun pickerPlacesParts(
    words: PickerPlacesWords,
    choice: PickerPlacesChoice,
    question: PickerPlacesQuestion,
): List<@Composable () -> Unit> {
    val scope = LocalSeatLayerPickerScope.current
    val busy = question.answering
    return buildList {
        if (words.notes.isNotEmpty()) add { SeatLayerSeatNotes(words.notes) }
        // One ticket type alone is no choice: only what it asks of the buyer is said.
        val told = choice.tiers.singleOrNull()?.guidance(scope.strings)
        if (choice.tiers.size > 1) {
            add {
                TierChoices(
                    tiers = choice.tiers,
                    selectedTierId = choice.tier?.id,
                    currency = choice.currency,
                    enabled = !busy,
                    showPrice = scope.options.seatCard.showPrice,
                    offerOf = { scope.state.snapshot?.priceOfferOf(choice.categoryKey, it) },
                    onTierSelected = { question.choose(scope, it) },
                )
            }
        } else if (told != null) {
            add { SeatLayerPickerText(told, style = pickerSoftNoteStyle()) }
        }
        add {
            PickerCountRow(
                words = words.count,
                count = question.count(choice.amounts, choice.first),
                range = choice.amounts.least..choice.amounts.most,
                onStep = { step: Int -> question.step(scope, step, choice.amounts, choice.first) }
                    .takeIf { !busy },
                keys = choice.keys,
            )
        }
        // Over the map the picker's small message tells a press that met no refusal.
        val aside = LocalPickerPromptPlace.current != null
        question.refusal.told?.takeUnless { aside && pickerToldBesideTheButton(it.error) }
            ?.let { add { PickerRefusedLine(it) } }
    }
}

/** Why the answer was refused, right above the button that gave it. */
@Composable
internal fun PickerRefusedLine(refused: PickerRefusedAnswer) {
    val scope = LocalSeatLayerPickerScope.current
    val words = pickerErrorWords(
        refused.error,
        scope.strings,
        refused.failure,
        pickerSuiteNames(scope.state.snapshot),
    )
    SeatLayerPickerText(
        listOfNotNull(words.message, words.detail).joinToString(" "),
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
        style = pickerNoteStyle(FontWeight.W400).copy(color = scope.theme.error),
    )
}
