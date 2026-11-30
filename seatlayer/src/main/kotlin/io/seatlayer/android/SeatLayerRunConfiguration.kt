package io.seatlayer.android

import kotlinx.serialization.json.JsonPrimitive

/**
 * Everything needed to open the run page: a few performances of one run,
 * chosen by one buyer.
 *
 * The page draws the run. The app draws its bar (brand, name, hold clock,
 * close) and takes the buyer to its own checkout.
 */
public data class SeatLayerRunConfiguration(
    /** Run key, e.g. `pg_xxx`. */
    val run: String,
    /** API origin. Defaults to `https://api.seatlayer.io`. */
    val apiBase: String? = null,
    /** The same seat at every performance, or seats chosen per performance. */
    val selectionMode: SeatLayerRunSelectionMode? = null,
    /** Whether the buyer may switch between the two. */
    val allowSelectionModeSwitch: Boolean? = null,
    /** How many places the buyer takes. Required with per-performance selection or the switch. */
    val numberOfPlacesToSelect: Int? = null,
    /** Most seats selectable at once. */
    val maxSelection: Int? = null,
    /** One-shot private-inventory bearer. Prefer [buyerAccessTokenProvider]. */
    val buyerAccessToken: BuyerAccessToken? = null,
    /** Called in memory whenever private buyer access needs a fresh bearer. */
    val buyerAccessTokenProvider: BuyerAccessTokenProvider? = null,
    /** Takes up a hold this buyer already has. Comes with [initialOperationId]. */
    val initialHoldId: String? = null,
    /** The operation of [initialHoldId]. */
    val initialOperationId: String? = null,
    /** BCP-47 language for the page. Defaults to the device language. */
    val locale: String? = null,
    /** Colorblind-safe rendering. */
    val colorblindSafe: Boolean? = null,
    /** Whether the page offers its 3D view. */
    val enable3D: Boolean? = null,
    /** How long one command waits for the page. Continue waits at least 45 seconds. */
    val commandTimeoutMillis: Long = 15_000,
    /** How long the page has to report ready. */
    val handshakeTimeoutMillis: Long = 45_000,
    /** Free-form host identification sent in `init.host`. */
    val hostInfo: Map<String, String> = emptyMap(),
) {
    init {
        require(run.isNotBlank()) { "run is required" }
        require(maxSelection == null || maxSelection > 0) { "maxSelection must be positive" }
        require(numberOfPlacesToSelect == null || numberOfPlacesToSelect > 0) {
            "numberOfPlacesToSelect must be positive"
        }
        require(
            numberOfPlacesToSelect != null ||
                (selectionMode != SeatLayerRunSelectionMode.PerPerformance && allowSelectionModeSwitch != true),
        ) { "numberOfPlacesToSelect is required with per-performance selection or the switch" }
        require((initialHoldId == null) == (initialOperationId == null)) {
            "initialHoldId and initialOperationId come both or neither"
        }
        require(buyerAccessToken == null || buyerAccessToken.token.isNotBlank()) {
            "buyerAccessToken.token must not be blank"
        }
        require(buyerAccessToken?.expiresAt?.isFinite() != false) {
            "buyerAccessToken.expiresAt must be finite"
        }
        require(commandTimeoutMillis > 0) { "commandTimeoutMillis must be positive" }
        require(handshakeTimeoutMillis > 0) { "handshakeTimeoutMillis must be positive" }
    }

    internal fun appShellSpec(): SeatLayerAppShellSpec = SeatLayerAppShellSpec(
        surface = SeatLayerAppShellSurface.Run,
        commandTimeoutMillis = commandTimeoutMillis,
        handshakeTimeoutMillis = handshakeTimeoutMillis,
        hostInfo = hostInfo,
        buyerAccessTokenProvider = buyerAccessTokenProvider,
        config = jsonObject(
            "performanceGroup" to JsonPrimitive(run),
            "apiBase" to jsonString(apiBase),
            "selectionMode" to jsonString(selectionMode?.raw),
            "allowSelectionModeSwitch" to jsonBoolean(allowSelectionModeSwitch),
            "numberOfPlacesToSelect" to jsonNumber(numberOfPlacesToSelect),
            "maxSelection" to jsonNumber(maxSelection),
            "buyerAccessToken" to buyerAccessToken?.appShellJson(),
            "nativeAccessProvider" to buyerAccessTokenProvider?.let { JsonPrimitive(true) },
            "initialHoldId" to jsonString(initialHoldId),
            "initialOperationId" to jsonString(initialOperationId),
            "locale" to jsonString(locale),
            "colorblindSafe" to jsonBoolean(colorblindSafe),
            "enable3D" to jsonBoolean(enable3D),
            // The app's bar is the only one, with the name, the clock and the
            // close button; checkout is the app's.
            "header" to JsonPrimitive(false),
            "appBar" to JsonPrimitive(true),
            "checkout" to JsonPrimitive("handoff"),
        ),
    )
}
