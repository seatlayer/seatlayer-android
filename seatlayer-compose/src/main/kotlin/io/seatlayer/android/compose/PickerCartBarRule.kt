package io.seatlayer.android.compose

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** The button's letters in the phone's cart row, the largest that fits first. */
internal val PICKER_CART_BAR_LETTERS: List<Float> = listOf(
    SeatLayerTypeTokens.BOOK_BUTTON_SIZE,
    SeatLayerSizeTokens.CART_BAR_BUTTON_SECOND_FONT_SIZE,
    SeatLayerSizeTokens.CART_BAR_BUTTON_LEAST_FONT_SIZE,
)

/** The widths of one label: [whole] on one line, and each part that is not broken. */
internal class PickerCartBarWidths(val whole: Float, val parts: List<Float>) {
    private val gap: Float =
        if (parts.size < 2) 0f else max(0f, (whole - parts.sum()) / (parts.size - 1))
    private val longest: Float = parts.maxOrNull() ?: 0f

    /** How many lines the label takes in [room]. */
    fun linesIn(room: Float): Int {
        var lines = 1
        var used = 0f
        parts.forEach { part ->
            val next = if (used == 0f) part else used + gap + part
            if (used > 0f && next > room + SLACK) {
                lines += 1
                used = part
            } else {
                used = next
            }
        }
        return lines
    }

    /** Whether it stands on two lines of [room] with no word cut. */
    fun fitsTwoLines(room: Float): Boolean = longest <= room && linesIn(room) <= 2

    /** The narrowest width that keeps the label on as many lines as [room] gives it. */
    fun balancedIn(room: Float): Float {
        val lines = linesIn(room)
        if (lines < 2) return min(room, whole)
        var low = min(room, longest)
        var high = room
        while (high - low > HALF) {
            val middle = (low + high) / 2f
            if (linesIn(middle) <= lines) high = middle else low = middle
        }
        return high
    }

    private companion object {
        const val SLACK = 0.01f
        const val HALF = 0.5f
    }
}

/**
 * The parts of [label] a line may not break. A script written without spaces
 * breaks between its own letters.
 */
internal fun pickerCartBarParts(label: String): List<String> =
    label.split(WHITE_SPACE).filter(String::isNotEmpty).flatMap { word ->
        if (word.any(::writtenWithoutSpaces)) {
            word.codePoints().toArray().map { String(Character.toChars(it)) }
        } else {
            listOf(word)
        }
    }

private val WHITE_SPACE = Regex("\\s+")

/** Thai, Lao and Tibetan, the kana, and the Chinese characters. */
private fun writtenWithoutSpaces(letter: Char): Boolean =
    letter in '\u0E00'..'\u0FFF' ||
        letter in '\u3040'..'\u30FF' ||
        letter in '\u3400'..'\u9FFF' ||
        letter in '\uF900'..'\uFAFF'

/** Where the button stands, and how wide it and its words are. */
internal data class PickerCartBarPlan(
    val under: Boolean,
    val buttonWidth: Float,
    val textWidth: Float,
    /** An index into [PICKER_CART_BAR_LETTERS]. */
    val letters: Int,
)

/**
 * Works out the button of a row that is [inner] wide inside its padding.
 *
 * The button takes the width of its own words, up to its share of the row and
 * two balanced lines. Only where its words need more than that does it go under
 * the others, at full width.
 *
 * [own] is every label that stays on the button. All of them are tested, so
 * that the row stands the same in every state. [label] is the one it says now,
 * at each of [PICKER_CART_BAR_LETTERS]; one of its own never gets smaller.
 */
internal fun pickerCartBarPlan(
    inner: Float,
    own: List<PickerCartBarWidths>,
    label: List<PickerCartBarWidths>,
    labelIsOwn: Boolean,
): PickerCartBarPlan {
    val padding = SeatLayerSizeTokens.CART_BAR_BUTTON_PAD_X * 2
    val most = inner * SeatLayerSizeTokens.CART_BAR_BUTTON_MAX_SHARE
    val room = most - padding
    if (own.any { !it.fitsTwoLines(room) }) {
        val textRoom = max(0f, inner - padding)
        return PickerCartBarPlan(
            under = true,
            buttonWidth = inner,
            textWidth = min(textRoom, ceil(label.first().balancedIn(textRoom)) + 1f),
            letters = 0,
        )
    }
    val letters = if (labelIsOwn) {
        0
    } else {
        label.indexOfFirst { it.fitsTwoLines(room) }.takeIf { it >= 0 } ?: label.lastIndex
    }
    val words = label[letters]
    val natural = ceil(words.whole + padding) + 1f
    val buttonWidth = min(most, max(SeatLayerSizeTokens.CART_BAR_BUTTON_MIN_WIDTH, natural))
    val textRoom = buttonWidth - padding
    return PickerCartBarPlan(
        under = false,
        buttonWidth = buttonWidth,
        textWidth = min(textRoom, ceil(words.balancedIn(textRoom)) + 1f),
        letters = letters,
    )
}
