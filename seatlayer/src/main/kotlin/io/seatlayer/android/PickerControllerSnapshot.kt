package io.seatlayer.android

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * Takes the snapshot a command answered with, and waits for the one it names
 * when the answer carries only a revision. The caller holds the mutation lock.
 */
internal suspend fun SeatLayerPickerController.applyMutationResult(
    result: JsonElement?,
): SeatLayerPickerSnapshot? {
    val root = result as? JsonObject
    stateHolder.acceptSnapshot(root?.get("snapshot") ?: result)
    val targetRevision = exactPickerInteger(root?.get("revision"))
        ?: return snapshot
    if ((snapshot?.revision ?: -1) >= targetRevision) return snapshot

    withTimeoutOrNull(revisionWaitMillis) {
        stateHolder.state.first { state ->
            (state.snapshot?.revision ?: -1) >= targetRevision
        }
    }
    if ((snapshot?.revision ?: -1) >= targetRevision) return snapshot

    val refreshed = command("picker.getSnapshot")
    val refreshedRoot = refreshed as? JsonObject
    stateHolder.acceptSnapshot(refreshedRoot?.get("snapshot") ?: refreshed)
    if ((snapshot?.revision ?: -1) < targetRevision) {
        throw pickerDecodingFailure(
            "picker.getSnapshot did not reach revision $targetRevision",
        )
    }
    return snapshot
}
