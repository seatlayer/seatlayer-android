package io.seatlayer.android

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Answers one `access.token.request` from a hosted page: the provider's token,
 * or `access.token.unavailable` when there is no provider or it fails.
 *
 * Provider errors and bearer content never cross into diagnostics.
 */
internal suspend fun answerBuyerAccessTokenRequest(
    client: BridgeClient,
    provider: BuyerAccessTokenProvider?,
    payload: JsonElement?,
) {
    val root = payload as? JsonObject ?: return
    val requestId = root.string("requestId") ?: return
    val reason = BuyerAccessRefreshReason(
        root.string("reason") ?: BuyerAccessRefreshReason.Initial.raw,
    )
    val unavailable = jsonObject("requestId" to JsonPrimitive(requestId))
    if (provider == null) {
        runCatching { client.command("access.token.unavailable", unavailable) }
        return
    }
    try {
        val token = provider.provide(BuyerAccessRequestContext(reason))
        check(token.token.isNotBlank() && token.expiresAt?.isFinite() != false) {
            "buyer access provider returned an invalid token"
        }
        client.command(
            "access.token.provide",
            jsonObject(
                "requestId" to JsonPrimitive(requestId),
                "token" to JsonPrimitive(token.token),
                "expiresAt" to jsonNumber(token.expiresAt),
            ),
        )
    } catch (error: CancellationException) {
        throw error
    } catch (_: Throwable) {
        runCatching { client.command("access.token.unavailable", unavailable) }
    }
}
