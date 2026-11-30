package io.seatlayer.android

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Everything needed to open a Season: a package of dates, sold as the same
 * seat for every date, with your app's own checkout.
 *
 * The page draws the package, the dates, the map and the cart. The app draws
 * its bar (brand, the Season's name, hold clock, close).
 */
public data class SeatLayerSeasonConfiguration(
    /** Season key, e.g. `sea_xxx`. */
    val season: String,
    /** API origin. Defaults to `https://api.seatlayer.io`. */
    val apiBase: String? = null,
    /**
     * Publishable `pk_` key for a public Season. For a members-only Season use
     * [buyerAccessTokenProvider] instead.
     */
    val publicKey: String? = null,
    /**
     * The package to open on, by its key. Without it, or for a key not on
     * sale, the Season opens on its first package. Ignored with a buyer access
     * token, which is bound to one package.
     */
    val packageKey: String? = null,
    /**
     * The price types the buyer may choose per seat (`adult`, `child`, …), for
     * a package priced by type. Null or `["adult"]`: every seat is adult.
     */
    val priceTypes: List<String>? = null,
    /** Your checkout emails a ticket for every date, so the first step says so. */
    val ticketsByEmail: Boolean? = null,
    /** Most seats the buyer may hold at once. */
    val maxSelection: Int? = null,
    /** One-shot private buyer bearer. Prefer [buyerAccessTokenProvider]. */
    val buyerAccessToken: BuyerAccessToken? = null,
    /** Called in memory whenever private buyer access needs a fresh bearer. */
    val buyerAccessTokenProvider: BuyerAccessTokenProvider? = null,
    /**
     * A hold your app already has, by its `sop_` operation id: the page opens
     * on it instead of starting a new one. Only the buyer who placed it gets it
     * back, so pass that buyer's token too.
     */
    val initialOperationId: String? = null,
    /** BCP-47 language for the page. Defaults to the device language. */
    val locale: String? = null,
    /** Colorblind-safe rendering. */
    val colorblindSafe: Boolean? = null,
    /** Whether the page offers its 3D view. */
    val enable3D: Boolean? = null,
    /**
     * How long one command waits for the page. A command that can place a hold
     * waits at least 45 seconds, and the close question waits for the buyer.
     */
    val commandTimeoutMillis: Long = 15_000,
    /** How long the page has to report ready. */
    val handshakeTimeoutMillis: Long = 45_000,
    /** Free-form host identification sent in `init.host`. */
    val hostInfo: Map<String, String> = emptyMap(),
) {
    init {
        require(season.isNotBlank()) { "season is required" }
        require(maxSelection == null || maxSelection > 0) { "maxSelection must be positive" }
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
        surface = SeatLayerAppShellSurface.Season,
        commandTimeoutMillis = commandTimeoutMillis,
        handshakeTimeoutMillis = handshakeTimeoutMillis,
        hostInfo = hostInfo,
        buyerAccessTokenProvider = buyerAccessTokenProvider,
        config = jsonObject(
            "season" to JsonPrimitive(season),
            "apiBase" to jsonString(apiBase),
            "publicKey" to jsonString(publicKey),
            "package" to jsonString(packageKey),
            "priceTypes" to priceTypes?.let(::jsonStrings),
            "ticketsByEmail" to jsonBoolean(ticketsByEmail),
            "maxSelection" to jsonNumber(maxSelection),
            "buyerAccessToken" to buyerAccessToken?.appShellJson(),
            "nativeAccessProvider" to buyerAccessTokenProvider?.let { JsonPrimitive(true) },
            "initialOperationId" to jsonString(initialOperationId),
            "locale" to jsonString(locale),
            "colorblindSafe" to jsonBoolean(colorblindSafe),
            "enable3D" to jsonBoolean(enable3D),
            // The app's bar is the only one, with the name, the clock and the
            // close button.
            "appBar" to JsonPrimitive(true),
        ),
    )
}

internal fun BuyerAccessToken.appShellJson(): JsonObject = jsonObject(
    "token" to JsonPrimitive(token),
    "expiresAt" to jsonNumber(expiresAt),
)
