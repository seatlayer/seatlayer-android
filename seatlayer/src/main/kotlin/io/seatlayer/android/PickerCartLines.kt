package io.seatlayer.android

/*
 * Several lines taken off the cart at once, such as the standing tickets of one
 * area, which the buyer sees as one line.
 */

/** The capability under which `picker.removeCartLine` takes several lines, with `labels`. */
internal const val CART_LINES_REMOVE_CAPABILITY: String = "cart-lines-remove-v1"

/**
 * Takes the lines with these [labels] off the cart.
 *
 * With a page that names `cart-lines-remove-v1` that is one command, and the
 * server holds the rest of the cart again once. Any other page takes them off one
 * after the other.
 */
public suspend fun SeatLayerPickerController.removeCartLines(
    labels: List<String>,
): SeatLayerPickerSnapshot? {
    requireNonEmptyValues(labels, "labels")
    if (labels.size > 1 && supportsCapability(CART_LINES_REMOVE_CAPABILITY)) {
        return mutation("picker.removeCartLine", jsonObject("labels" to jsonStrings(labels)))
    }
    return labels.fold(snapshot) { _, label -> removeObject(label) }
}

/**
 * Takes [lines] off the cart, and says so in [SeatLayerPickerPresentationState.removalUndo]
 * while the page has not answered, as [SeatLayerPickerController.removeWithUndo]
 * does for one line. That names the first of them.
 *
 * It is not offered back: a standing ticket has no place on the map that could be
 * chosen again. Returns false where the page refused.
 */
public suspend fun SeatLayerPickerController.removeTogether(
    lines: List<SeatLayerPickerCartLine>,
): Boolean = presentationCoordinator.removeTogether(lines)
