package io.seatlayer.android

/** The capability of a page that has the seats as a list. */
private const val SEAT_LIST_CAPABILITY = "seat-list-v1"

/** The list of seats, as [SeatLayerPickerMapState.buyerView] and `setBuyerView` name it. */
internal const val SEAT_LIST_VIEW: String = "list"

/**
 * Whether the page has the seats as a list: the sections, the rows of the one that is
 * open, and a button for every free seat. `setBuyerView("list")` shows it, and
 * [SeatLayerPickerMapState.isList] says that it is up.
 */
public val SeatLayerPickerController.supportsSeatList: Boolean
    get() = supportsCapabilityAndCommand(SEAT_LIST_CAPABILITY, "picker.setBuyerView")

/** Whether the page has [view] to show. An older one refuses the list. */
internal fun SeatLayerPickerController.canShow(view: String): Boolean = when (view) {
    SEAT_LIST_VIEW -> supportsSeatList
    "map" -> supportsVenue3D || supportsSeatList
    else -> supportsVenue3D
}
