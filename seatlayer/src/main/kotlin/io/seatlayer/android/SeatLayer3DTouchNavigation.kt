package io.seatlayer.android

/** How fingers move the 3D venue. */
public enum class SeatLayer3DTouchNavigation(internal val raw: String) {
    /**
     * One finger moves the view, a pinch zooms, a two-finger twist turns the
     * venue and a two-finger drag tilts it. The default.
     */
    Map("map"),

    /**
     * The earlier gestures: one finger turns the venue, until the buyer chooses
     * with a button that it moves the view.
     */
    Classic("classic"),
}
