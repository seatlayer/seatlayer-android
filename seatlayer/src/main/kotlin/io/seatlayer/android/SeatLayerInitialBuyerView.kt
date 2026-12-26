package io.seatlayer.android

/** What the picker opens on. A page without `first-view-v1` opens on the map. */
public enum class SeatLayerInitialBuyerView(internal val raw: String) {
    /**
     * The view the chart's author chose: "Opens in", under Venue look in the
     * Designer. The default.
     */
    Chart("chart"),

    /** The seat map, whatever the chart says. */
    Map("map"),

    /**
     * The venue in 3D, whatever the chart says. Where 3D cannot be shown the
     * map stays.
     */
    Venue3D("venue3d"),

    /**
     * The list of sections, rows and seats. A page that does not name
     * `first-view-list-v1` opens on the map.
     */
    List("list"),
}
