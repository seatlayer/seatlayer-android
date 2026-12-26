package io.seatlayer.android

import java.util.concurrent.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class SeatLayerPickerPresentationCoordinator(
    private val stateHolder: SeatLayerPickerStateHolder,
    private val controller: SeatLayerPickerController,
) {
    private val handoffLock = Any()
    private val closeLock = Any()
    private var handoffFlight: CompletableDeferred<SeatLayerPickerCheckoutHandoff>? = null
    private var closeFlight: CompletableDeferred<Unit>? = null
    private val removals = Mutex()

    /** The labels on their way out of the cart, or waiting for that. */
    private val leaving = mutableSetOf<String>()

    suspend fun handoffCheckout(
        handler: suspend (SeatLayerPickerCheckoutHandoff) -> Unit,
    ): SeatLayerPickerCheckoutHandoff {
        stateHolder.state.value.presentation.checkoutHandoff?.let { return it }
        val (flight, leader) = synchronized(handoffLock) {
            handoffFlight?.let { it to false }
                ?: CompletableDeferred<SeatLayerPickerCheckoutHandoff>().also {
                    handoffFlight = it
                }.let { it to true }
        }
        if (!leader) return flight.await()

        stateHolder.setActionInFlight(true)
        try {
            val handoff = controller.checkout(stateHolder.behavior.holdTtlMillis)
            try {
                handler(handoff)
            } catch (error: CancellationException) {
                runCatching { controller.rejectCheckoutHandoff(handoff) }
                throw error
            } catch (error: Throwable) {
                runCatching { controller.rejectCheckoutHandoff(handoff) }
                throw SeatLayerException.Transport(
                    "The host rejected the SeatLayer checkout handoff.",
                    error,
                )
            }
            stateHolder.setCheckoutHandoff(handoff)
            flight.complete(handoff)
            return handoff
        } catch (error: Throwable) {
            if (error is SeatLayerException) stateHolder.recordActionError(error)
            flight.completeExceptionally(error)
            throw error
        } finally {
            stateHolder.setActionInFlight(false)
            synchronized(handoffLock) {
                if (handoffFlight === flight) handoffFlight = null
            }
        }
    }

    fun confirmPending() = stateHolder.confirmPendingSeat()

    suspend fun confirmPending(tierId: String?): Boolean {
        val pending = stateHolder.state.value.presentation.candidateSeat ?: return false
        // A whole suite is sold as one, whatever its seats would offer on their own.
        val whole = pending.suite != null
        val selectedTier = if (whole || pending.tiers.isEmpty() && tierId == null) {
            null
        } else {
            pending.tiers.firstOrNull { it.id == tierId }
                ?: throw SeatLayerException.Bridge(
                    BridgeErrorDetails(
                        code = "bad_payload",
                        message = "The chosen tier is not available for this seat.",
                        retryable = false,
                        conflicts = emptyList(),
                        metadata = null,
                    ),
                )
        }
        if (stateHolder.state.value.presentation.actionInFlight) return false
        stateHolder.setActionInFlight(true)
        return try {
            if (selectedTier != null && selectedTier.id != pending.tierId) {
                controller.setSeatTier(pending.id, selectedTier.id)
            }
            // The one that was sent: the buyer may have pressed another seat meanwhile.
            stateHolder.answer(pending)
            true
        } catch (error: CancellationException) {
            throw error
        } catch (error: SeatLayerException) {
            stateHolder.recordActionError(error)
            false
        } finally {
            stateHolder.setActionInFlight(false)
        }
    }

    fun confirmPendingTable() = stateHolder.confirmPendingTable()

    fun setCartSheetExpanded(expanded: Boolean) =
        stateHolder.setCartSheetExpanded(expanded)

    fun dismissError() = stateHolder.recordActionError(null)

    suspend fun removeWithUndo(line: SeatLayerPickerCartLine): Boolean = inTurn(listOf(line)) {
        remove(line, offersUndo = true) { controller.removeObject(line.label) }
    }

    suspend fun removeTogether(lines: List<SeatLayerPickerCartLine>): Boolean {
        val first = lines.firstOrNull() ?: return false
        return inTurn(lines) {
            remove(first, offersUndo = false) {
                controller.removeCartLines(lines.map(SeatLayerPickerCartLine::label))
            }
        }
    }

    /**
     * Runs [remove] after the removals before it. One of the same tickets does nothing:
     * they are on their way out already.
     */
    private suspend fun inTurn(
        lines: List<SeatLayerPickerCartLine>,
        remove: suspend () -> Boolean,
    ): Boolean {
        val labels = lines.map(SeatLayerPickerCartLine::label).toSet()
        val waits = synchronized(leaving) {
            if (labels.any(leaving::contains)) return false
            leaving.isNotEmpty().also { leaving += labels }
        }
        try {
            return removals.withLock {
                // Seats that are sold together leave the cart together.
                val cart = stateHolder.state.value.snapshot?.cartLines.orEmpty()
                if (waits && cart.none { it.label in labels }) false else remove()
            }
        } finally {
            synchronized(leaving) { leaving -= labels }
        }
    }

    private suspend fun remove(
        line: SeatLayerPickerCartLine,
        offersUndo: Boolean,
        send: suspend () -> Unit,
    ): Boolean {
        val presentation = stateHolder.state.value.presentation
        if (presentation.actionInFlight) return false
        val sessionId = stateHolder.state.value.snapshot?.sessionId ?: return false
        stateHolder.setActionInFlight(true)
        val undo = SeatLayerPickerRemovalUndo(
            line = line,
            sessionId = sessionId,
            phase = SeatLayerPickerRemovalPhase.AwaitingRemove,
        )
        stateHolder.setRemovalUndo(undo)
        return try {
            send()
            stateHolder.setRemovalUndo(
                undo.copy(phase = SeatLayerPickerRemovalPhase.UndoWindow).takeIf { offersUndo },
            )
            true
        } catch (error: CancellationException) {
            stateHolder.setRemovalUndo(null)
            throw error
        } catch (error: SeatLayerException) {
            stateHolder.setRemovalUndo(null)
            stateHolder.recordActionError(error)
            false
        } finally {
            stateHolder.setActionInFlight(false)
        }
    }

    suspend fun undoLastRemoval(): Boolean {
        val presentation = stateHolder.state.value.presentation
        val undo = presentation.removalUndo ?: return false
        if (
            !presentation.canUndoRemoval(stateHolder.state.value.snapshot) ||
            presentation.actionInFlight
        ) return false
        stateHolder.setActionInFlight(true)
        return try {
            controller.selectObjects(listOf(undo.line.label))
            stateHolder.setRemovalUndo(null)
            true
        } catch (error: CancellationException) {
            throw error
        } catch (error: SeatLayerException) {
            stateHolder.recordActionError(error)
            false
        } finally {
            stateHolder.setActionInFlight(false)
        }
    }

    fun dismissRemovalUndo() = stateHolder.setRemovalUndo(null)

    suspend fun cancelPending(): Boolean {
        val pending = stateHolder.state.value.presentation.candidateSeat ?: return false
        return cancelPendingSeat(pending)
    }

    suspend fun cancelPendingTable(): Boolean {
        val pending = stateHolder.state.value.presentation.pendingTable ?: return false
        return cancelPendingSeat(pending)
    }

    suspend fun close(handler: suspend () -> Unit = {}) {
        val (flight, leader) = synchronized(closeLock) {
            closeFlight?.let { it to false }
                ?: CompletableDeferred<Unit>().also { closeFlight = it }.let { it to true }
        }
        if (!leader) return flight.await()
        try {
            try {
                controller.abort()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // Runtime expiry is the final safety net for best-effort close.
            }
            handler()
            flight.complete(Unit)
        } catch (error: Throwable) {
            flight.completeExceptionally(error)
            throw error
        } finally {
            synchronized(closeLock) {
                if (closeFlight === flight) closeFlight = null
            }
        }
    }

    suspend fun back(
        closeHandler: suspend () -> Unit = {},
    ): SeatLayerPickerBackStep {
        val step = controller.nextBackStep
        when (step) {
            SeatLayerPickerBackStep.Prompt -> when (
                stateHolder.state.value.presentation.activePrompt
            ) {
                is SeatLayerPickerPrompt.GeneralAdmission -> leaveArea()
                is SeatLayerPickerPrompt.Table -> cancelPendingTable()
                null -> Unit
            }
            SeatLayerPickerBackStep.Cart -> setCartSheetExpanded(false)
            SeatLayerPickerBackStep.SuiteRequest -> runAction {
                controller.dismissSuiteRequest()
            }
            // New runtimes can expose a close command. Older ones safely no-op,
            // preserving the target/session for the runtime-owned close control.
            SeatLayerPickerBackStep.Panorama -> runAction {
                controller.closeSeatView()
            }
            SeatLayerPickerBackStep.Venue3D -> runAction {
                controller.venue3D(SeatLayerPickerVenue3DAction.Back)
            }
            // Away from a Remove card is a way out of its question: the seat stays.
            SeatLayerPickerBackStep.Confirmation -> if (
                stateHolder.state.value.presentation.seatAwaitingRemoval != null
            ) {
                controller.dismissSeatRemoval()
            } else {
                cancelPending()
            }
            SeatLayerPickerBackStep.Section -> runAction {
                if (controller.snapshot?.map?.isList == true) {
                    controller.overview()
                } else {
                    controller.zoomOut()
                }
            }
            SeatLayerPickerBackStep.Venue -> runAction {
                if (
                    controller.snapshot?.map?.buyerView != "map" &&
                    controller.canShow("map")
                ) {
                    controller.setBuyerView("map")
                } else {
                    controller.overview()
                }
            }
            SeatLayerPickerBackStep.Close -> close(closeHandler)
        }
        return step
    }

    fun reset() {
        synchronized(handoffLock) {
            handoffFlight?.cancel()
            handoffFlight = null
        }
        synchronized(closeLock) {
            closeFlight?.cancel()
            closeFlight = null
        }
    }

    /** The card of an area whose answer is on its way stays, and says where that is refused. */
    private fun leaveArea() {
        val prompt = stateHolder.state.value.presentation.activePrompt
        val area = (prompt as? SeatLayerPickerPrompt.GeneralAdmission)?.area ?: return
        if (area.id !in controller.answersOnTheWay) stateHolder.dismissGeneralAdmissionCandidate()
    }

    private suspend fun cancelPendingSeat(seat: SeatLayerPickerSelectedSeat): Boolean {
        if (stateHolder.state.value.presentation.actionInFlight) return false
        if (seat.label in controller.answersOnTheWay) return false
        stateHolder.setActionInFlight(true)
        return try {
            controller.deselectObjects(listOf(seat.label))
            stateHolder.answer(seat)
            true
        } catch (error: CancellationException) {
            throw error
        } catch (error: SeatLayerException) {
            stateHolder.recordActionError(error)
            false
        } finally {
            stateHolder.setActionInFlight(false)
        }
    }

    private suspend fun runAction(action: suspend () -> Unit) {
        try {
            action()
        } catch (error: CancellationException) {
            throw error
        } catch (error: SeatLayerException) {
            stateHolder.recordActionError(error)
        }
    }
}
