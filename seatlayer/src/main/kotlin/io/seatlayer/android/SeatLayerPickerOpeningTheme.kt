package io.seatlayer.android

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * The mode and the colours a page opens in.
 *
 * A page that hears them only afterwards draws its map and its 3D view twice.
 * `SeatLayerPickerScope` calls it itself. For a map view of your own, call it
 * before the map loads, and [SeatLayerPickerController.setThemeMode] for a
 * change on the open page. The page takes `#rrggbb` colours only: with any
 * other it opens in the colours of [mode].
 */
public fun SeatLayerPickerStateHolder.opensWithTheme(
    mode: SeatLayerPickerThemeMode?,
    mapTheme: SeatLayerPickerMapTheme? = null,
) {
    openingTheme = SeatLayerPickerOpeningTheme(mode, mapTheme)
}

/** What a page is told of the app's theme when it opens. */
internal data class SeatLayerPickerOpeningTheme(
    val mode: SeatLayerPickerThemeMode?,
    val mapTheme: SeatLayerPickerMapTheme?,
) {
    /** Only what the page takes: it does not open at all with a mode or a colour it cannot read. */
    fun toBridge(): Map<String, JsonObject> = buildMap {
        mode?.raw?.takeIf(MODES::contains)?.let { put("theme", jsonObject("mode" to JsonPrimitive(it))) }
        mapTheme?.takeIf { theme -> theme.colours.all(COLOUR::matches) }?.let { put("mapTheme", it.toBridge()) }
    }

    private companion object {
        val MODES = setOf("light", "dark", "auto")
        val COLOUR = Regex("#[0-9a-fA-F]{6}")
    }
}

private val SeatLayerPickerMapTheme.colours: List<String>
    get() = listOf(background, rowLabel, text, selection)

internal fun SeatLayerPickerMapTheme.toBridge(): JsonObject = jsonObject(
    "background" to JsonPrimitive(background),
    "rowLabelColor" to JsonPrimitive(rowLabel),
    "textColor" to JsonPrimitive(text),
    "selectionColor" to JsonPrimitive(selection),
)
