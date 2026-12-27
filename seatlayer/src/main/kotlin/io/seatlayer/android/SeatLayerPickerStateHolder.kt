package io.seatlayer.android

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonElement

/**
 * Lifecycle-neutral owner for one protocol-2 picker session.
 *
 * Custom Compose and View/XML applications observe [state] and invoke semantic
 * actions through [controller]. The holder never persists buyer credentials or
 * raw bridge envelopes.
 */
public class SeatLayerPickerStateHolder(
    public val configuration: SeatLayerConfiguration,
    public val behavior: SeatLayerPickerBehavior = SeatLayerPickerBehavior(),
) {
    private val lock = Any()
    private val closeMutex = Mutex()
    private val mutableState = MutableStateFlow(SeatLayerPickerState())
    private val mutableChartLoads = MutableSharedFlow<SeatLayerChartLoad>(
        extraBufferCapacity = 4,
    )
    private val mutableHapticCues = MutableSharedFlow<SeatLayerPickerHapticCue>(
        extraBufferCapacity = 8,
    )
    // A listener that is busy must not keep a request from the map.
    private val mutableReloadRequests = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    private val mutableHoldExpiries = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val mutableUnavailableSelections = MutableSharedFlow<List<String>>(
        extraBufferCapacity = 1,
    )
    private val answeredSeatIdentities = linkedSetOf<String>()
    private val focusPoints = SeatLayerPickerFocusPoints()
    private val lineFeed = SeatLayerWaitingLineFeed()
    internal val connectionWatch = SeatLayerConnectionWatch()
    private val mutableNotices = MutableSharedFlow<SeatLayerPickerNotice>(
        extraBufferCapacity = 8,
    )
    private val mutableSelectionLimits = MutableSharedFlow<Int>(extraBufferCapacity = 1)
    private val mutableRefusedPresses =
        MutableSharedFlow<SeatLayerPickerRefusedPress>(extraBufferCapacity = 1)
    private val mutableVenueShown = MutableStateFlow(false)
    private var presentationSessionId: String? = null

    @Volatile
    private var holdExpiredReported = false
    private val bookedHolds = SeatLayerBookedHolds()

    /** The app's own prices now; a page that opens again opens with them. */
    @Volatile
    internal var hostPricing: SeatLayerHostPricing? = behavior.pricing

    /**
     * Whether the layout around this picker shows [SeatLayerPickerController.suiteRequest].
     *
     * It decides where [SeatLayerPickerBehavior.suiteRequests] is null. The
     * ready-made picker sets it itself. The page is told when it opens, so set it
     * before the map loads.
     */
    @Volatile
    public var layoutAsksForSuites: Boolean = false

    internal val asksForSuites: Boolean
        get() = !behavior.readOnly && (behavior.suiteRequests ?: layoutAsksForSuites)

    /**
     * Asks the page to draw the venue's own blocks while it builds the map.
     *
     * Null, the default, asks for nothing. The page reads it once, when it opens:
     * set it before the map loads, and a change after that is for the next page.
     * `SeatLayerPickerMap` sets it itself. For a map view of your own, take the
     * cover off the map once [venueShown] is true, or nobody sees the blocks.
     */
    @Volatile
    public var venueSketch: SeatLayerVenueSketch? = null

    @Volatile
    internal var openingTheme: SeatLayerPickerOpeningTheme? = null
        private set

    /**
     * The side and the colours a page opens in.
     *
     * A page that hears them only afterwards draws its map and its 3D view twice.
     * `SeatLayerPickerScope` calls it itself. For a map view of your own, call it
     * before the map loads, and [SeatLayerPickerController.setThemeMode] for a
     * change on the open page. The page takes `#rrggbb` colours only: with any
     * other it opens in the colours of [mode].
     */
    public fun opensWithTheme(
        mode: SeatLayerPickerThemeMode?,
        mapTheme: SeatLayerPickerMapTheme? = null,
    ) {
        openingTheme = SeatLayerPickerOpeningTheme(mode, mapTheme)
    }

    internal val reloadHold = SeatLayerPickerReloadHold(behavior.initialHoldId)

    internal val bridgeProfile: SeatLayerPickerBridgeProfile =
        SeatLayerPickerBridgeProfile.create(
            enable3D = behavior.enable3D,
            enableSeatView = behavior.enableSeatView,
            config = behavior.bridgeConfig(),
        )

    public val state: StateFlow<SeatLayerPickerState> = mutableState.asStateFlow()
    /** Runtime-authored load records; late collectors do not receive old attempts. */
    public val chartLoads: SharedFlow<SeatLayerChartLoad> = mutableChartLoads.asSharedFlow()

    /** Cues the chrome plays; a late collector never feels an old moment. */
    public val hapticCues: SharedFlow<SeatLayerPickerHapticCue> =
        mutableHapticCues.asSharedFlow()

    /**
     * Requests to load the map again, from [SeatLayerPickerController.retry].
     *
     * The ready-made picker and `SeatLayerPickerMap` answer them. A
     * [SeatLayerPickerMapView] of your own does not: collect them, and call its
     * [load][SeatLayerPickerMapView.load] for each.
     */
    public val reloadRequests: SharedFlow<Unit> = mutableReloadRequests.asSharedFlow()

    /**
     * Where the seat a card asks about is on screen, on every camera frame.
     *
     * Null until the runtime reports the seat [SeatLayerPickerController.setSelectionFocus]
     * named, and always on a runtime without `seat-focus-point-v1`. Kept apart
     * from [state] because it changes on every frame the map moves.
     */
    public val focusPoint: StateFlow<SeatLayerPickerFocusPoint?> = focusPoints.point

    /**
     * What the event's waiting line says now, or null on an event without one.
     *
     * Kept apart from [state] because it changes once a second during a
     * countdown, with no snapshot. [SeatLayerPickerSnapshot.line] is the line as
     * of that snapshot; this one is always the latest.
     */
    public val waitingLine: StateFlow<SeatLayerWaitingLine?> = lineFeed.line

    /** Whether a [SeatLayerPickerController.joinLine] still waits for its answer. */
    public val joiningLine: StateFlow<Boolean> = lineFeed.joining

    /**
     * Whether the venue's own blocks stand on the page while it builds the map.
     *
     * Only where [venueSketch] asks for them, and on a page with
     * `venue-sketch-v1`. Take the cover off your own loading picture then;
     * `SeatLayerPickerLoadingView` gives way by itself. False again on a new page.
     */
    public val venueShown: StateFlow<Boolean> = mutableVenueShown.asStateFlow()

    /**
     * Messages the page asks the picker to show for a moment, such as "It’s your
     * turn". The ready-made picker shows each as a toast; a late collector does
     * not receive old ones.
     */
    public val notices: SharedFlow<SeatLayerPickerNotice> = mutableNotices.asSharedFlow()

    /**
     * The ticket limit of one order, each time a tap went past it.
     *
     * The page selected nothing, so no snapshot follows.
     */
    public val selectionLimits: SharedFlow<Int> = mutableSelectionLimits.asSharedFlow()

    /**
     * Presses on places that cannot be bought now, each with the reason.
     *
     * Nothing follows them: no card, and nothing in the cart. The ready-made picker
     * says each in a toast; in a layout of your own, say it yourself.
     */
    public val refusedPresses: SharedFlow<SeatLayerPickerRefusedPress> =
        mutableRefusedPresses.asSharedFlow()

    /**
     * The runtime's own expiry signal, once per expiry.
     *
     * A snapshot only shows a hold going inactive, which is also what a buyer
     * releasing their seats deliberately looks like, and what a sale looks
     * like. Only this event says the time ran out.
     */
    public val holdExpiries: SharedFlow<Unit> = mutableHoldExpiries.asSharedFlow()

    /**
     * Seats the buyer had, that the server has since given to someone else.
     *
     * Carried as an event rather than read off a snapshot: by the time the
     * next snapshot arrives the seats are simply gone, and a host cannot tell
     * a seat taken away from a seat the buyer removed.
     */
    public val unavailableSelections: SharedFlow<List<String>> =
        mutableUnavailableSelections.asSharedFlow()
    public val controller: SeatLayerPickerController = SeatLayerPickerController(this)

    public suspend fun close() {
        closeMutex.withLock {
            if (state.value.phase is SeatLayerPickerPhase.Destroyed) return
            if (state.value.phase is SeatLayerPickerPhase.Ready) {
                controller.close()
            }
            controller.destroy()
        }
    }

    internal fun beginLoading() {
        if (state.value.phase is SeatLayerPickerPhase.Destroyed) {
            throw SeatLayerException.Destroyed()
        }
        reloadHold.leave(state.value)
        controller.resetForLoad()
        focusPoints.reset()
        lineFeed.reset()
        connectionWatch.reset()
        mutableVenueShown.value = false
        replace(
            SeatLayerPickerState(
                phase = SeatLayerPickerPhase.Loading,
                presentation = SeatLayerPickerPresentationState(
                    cartExpanded = !behavior.panelInitiallyCollapsed,
                ),
            ),
        )
    }

    internal fun connect(
        transport: SeatLayerPickerCommandTransport,
        bundleInfo: BundleInfo,
    ) {
        bridgeProfile.validate(bundleInfo)
        controller.connect(transport, bundleInfo)
        update { it.copy(bundleInfo = bundleInfo, lastError = null) }
    }

    internal fun markReady(
        info: ReadyInfo,
        timing: SeatLayerPickerReadyTiming = SeatLayerPickerReadyTiming(),
    ) {
        update {
            it.copy(
                phase = SeatLayerPickerPhase.Ready(info, timing),
                lastError = null,
            )
        }
    }

    internal fun emitChartLoad(load: SeatLayerChartLoad) {
        mutableChartLoads.tryEmit(load)
    }

    internal fun emitHaptic(cue: SeatLayerPickerHapticCue) {
        mutableHapticCues.tryEmit(cue)
    }

    internal fun requestReload() {
        mutableReloadRequests.tryEmit(Unit)
    }

    /** Whether the picker or the app answers [reloadRequests]. */
    internal val answersReload: Boolean
        get() = mutableReloadRequests.subscriptionCount.value > 0

    internal fun acceptSnapshot(value: JsonElement?): SeatLayerPickerSnapshot? =
        decodeSeatLayerPickerSnapshot(value)?.takeIf(::acceptSnapshot)

    internal fun acceptSnapshot(reported: SeatLayerPickerSnapshot): Boolean =
        synchronized(lock) {
            if (reported.event.key != configuration.event) return@synchronized false
            val currentState = mutableState.value
            val current = currentState.snapshot
            if (
                current != null &&
                (reported.sessionId != current.sessionId ||
                    reported.revision <= current.revision)
            ) return@synchronized false
            val candidate = controller.pressesGivenBack
                .takeOut(currentState, reported.spokenWith(controller::supportsCapability))
            val asked = currentState.presentation.suiteRequest
            val presentation = currentState.presentation
                .makingRoomFor(current?.selection.orEmpty(), candidate.selection)

            write(
                currentState,
                currentState.copy(
                    snapshot = candidate,
                    holdLapse = if (candidate.hold.active) null else currentState.holdLapse,
                    presentation = presentationForSnapshot(presentation, candidate),
                ),
            )
            if (presentation.suiteRequest == null) asked?.let(controller.suiteAsking::giveBackLater)
            lineFeed.accept(candidate.line)
            if (controller.supportsCapability(CONNECTION_STATE_CAPABILITY)) {
                connectionWatch.hear(candidate.map.connection)
                connectionWatch.seatsRead()
            }
            true
        }

    /**
     * A second tap on a seat the buyer already has.
     *
     * The same card comes back with the opposite question. Dropping the seat
     * silently is how a held seat gets released by a stray thumb.
     */
    internal fun acceptSeatRetap(value: JsonElement?) {
        if (!controller.supportsEvent("seat.retap")) return
        if (behavior.readOnly || !state.value.isReady) return
        val root = value as? kotlinx.serialization.json.JsonObject
        val seat = decodeSeatLayerPickerRetappedSeat(root?.get("seat") ?: value) ?: return
        if (!seat.mayBeAskedAbout(state.value.snapshot?.hold?.active == true)) return
        if (controller.pressesGivenBack.again(seat)) return
        updateWithoutSuite { presentation ->
            if (presentation.candidateSeat != null || presentation.pendingTable != null) presentation
            else presentation.copy(
                candidateSeat = seat,
                cardIntent = SeatLayerPickerCardIntent.Remove,
            )
        }
    }

    /** A `suite.ask` from the page: a press on a suite that shows no price. */
    internal fun acceptSuiteAsk(value: JsonElement?) {
        if (!controller.supportsCapability(SUITE_ASK_CAPABILITY)) return
        if (behavior.readOnly || !state.value.isReady) return
        val suite = decodeSeatLayerSuiteRequest(value) ?: return
        controller.suiteAsking.heard()
        update { it.copy(presentation = it.presentation.askingFor(suite)) }
    }

    /** Takes the suite's card down, and answers which suite it was. */
    internal fun clearSuiteRequest(): SeatLayerPickerSuiteRequest? = synchronized(lock) {
        val before = mutableState.value
        before.presentation.suiteRequest?.also {
            write(before, before.copy(presentation = before.presentation.copy(suiteRequest = null)))
        }
    }

    /** An update for a press on another place, which gives a suite without a price back. */
    private fun updateWithoutSuite(
        transform: (SeatLayerPickerPresentationState) -> SeatLayerPickerPresentationState,
    ) = synchronized(lock) {
        val before = mutableState.value
        val asked = before.presentation.suiteRequest
        val rest = before.presentation.copy(suiteRequest = null)
        write(before, before.copy(presentation = transform(rest)))
        asked?.let(controller.suiteAsking::giveBackLater)
    }

    /** The seat the card now asks about, or none; see [focusPoint]. */
    internal fun focusSeat(seatId: String?) {
        focusPoints.focus(seatId)
    }

    /** A `picker.focusPoint` from the page, on a runtime that names the capability. */
    internal fun acceptFocusPoint(value: JsonElement?) {
        if (!controller.supportsCapability(SEAT_FOCUS_POINT_CAPABILITY)) return
        focusPoints.hear(value)
    }

    /** A `picker.line` from the page: the line says something else now. */
    internal fun acceptWaitingLine(value: JsonElement?) {
        if (!controller.supportsCapability(WAITING_LINE_CAPABILITY)) return
        synchronized(lock) { lineFeed.hear(value) }
    }

    /** A `connection.changed` from the page. */
    internal fun acceptConnection(value: JsonElement?) {
        if (!controller.supportsCapability(CONNECTION_STATE_CAPABILITY)) return
        connectionWatch.hear(decodeConnectionState(value))
    }

    /** A `picker.venueShown` from the page, which only a page that still loads sends. */
    internal fun acceptVenueShown() {
        if (state.value.phase is SeatLayerPickerPhase.Loading) mutableVenueShown.value = true
    }

    internal fun setJoiningLine(joining: Boolean) = lineFeed.setJoining(joining)

    /** A `picker.notice` from the page; one without a message is nothing to show. */
    internal fun acceptNotice(value: JsonElement?) {
        decodeSeatLayerPickerNotice(value)?.let(mutableNotices::tryEmit)
    }

    /** A `selection.limit` from the page; one without a number says nothing. */
    internal fun acceptSelectionLimit(value: JsonElement?) {
        decodeSelectionLimit(value)?.let(::reachLimit)
    }

    internal fun reachLimit(limit: Int) {
        mutableSelectionLimits.tryEmit(limit)
    }

    internal fun refuse(press: SeatLayerPickerRefusedPress) {
        mutableRefusedPresses.tryEmit(press)
    }

    /** An expiry the buyer was told about; a hold that just leaves is a sale. */
    internal fun acceptHoldExpired() {
        holdExpiredReported = true
        mutableHoldExpiries.tryEmit(Unit)
    }

    /** The runtime's own report that held seats went to someone else. */
    internal fun acceptSelectedObjectsUnavailable(value: JsonElement?) {
        val event = decodeSelectedObjectsUnavailable(value) ?: return
        if (event.labels.isEmpty()) return
        mutableUnavailableSelections.tryEmit(event.labels)
    }

    internal fun acceptSeatView(value: JsonElement?) {
        if (!controller.supportsNativeSeatViewChrome) return
        update { it.copy(seatView = decodeSeatLayerSeatView(value)) }
    }

    internal fun acceptGeneralAdmissionCandidate(value: JsonElement?) {
        val area = decodeSeatLayerPickerGeneralAdmissionArea(
            (value as? kotlinx.serialization.json.JsonObject)?.get("area") ?: value,
        )?.let { state.value.snapshot?.now(it) ?: it } ?: return
        if (state.value.isReady) {
            if (refusesArea(area)) return
            updateWithoutSuite { presentation ->
                if (presentation.activePrompt != null) presentation
                else presentation.copy(
                    activePrompt = SeatLayerPickerPrompt.GeneralAdmission(area),
                )
            }
        }
    }

    public fun dismissGeneralAdmissionCandidate() {
        update { current ->
            val presentation = current.presentation
            current.copy(
                presentation = presentation.copy(
                    activePrompt = presentation.pendingTable?.let(
                        SeatLayerPickerPrompt::Table,
                    ),
                ),
            )
        }
    }

    internal fun fail(error: SeatLayerException) {
        controller.disconnect()
        lineFeed.reset()
        connectionWatch.reset()
        update {
            it.copy(
                phase = SeatLayerPickerPhase.Failed(error),
                lastError = error,
                presentation = it.presentation.copy(suiteRequest = null),
            )
        }
    }

    internal fun record(error: SeatLayerException) {
        update { it.copy(lastError = error) }
    }

    /**
     * An `error` event that answered no command.
     *
     * The buyer reads it only where the page wrote a sentence for them.
     */
    internal fun acceptError(error: SeatLayerException) {
        if (error.buyerMessage == null) record(error) else recordActionError(error)
    }

    internal fun applyAvailabilityOutcome(outcome: SeatLayerPickerAvailabilityOutcome) {
        update { current ->
            val candidate = if (outcome.holdLapsed) {
                SeatLayerPickerHoldLapse(
                    lapsedLabels = outcome.lapsedLabels,
                    recoverableLabels = outcome.recoverableLabels,
                    heldForMillis = outcome.heldForMillis,
                )
            } else {
                null
            }
            val currentLapse = current.holdLapse
            current.copy(
                availabilityOutcome = outcome,
                holdLapse = when {
                    candidate == null -> currentLapse
                    currentLapse == null -> candidate
                    candidate.lapsedLabels.size > currentLapse.lapsedLabels.size -> candidate
                    else -> currentLapse
                },
            )
        }
    }

    internal fun clearHoldLapse() {
        update { it.copy(holdLapse = null) }
    }

    internal fun markDestroyed() {
        controller.disconnect()
        lineFeed.reset()
        connectionWatch.reset()
        update {
            it.copy(
                phase = SeatLayerPickerPhase.Destroyed,
                seatView = null,
                availabilityOutcome = null,
                holdLapse = null,
                presentation = it.presentation.copy(
                    candidateSeat = null,
                    pendingTable = null,
                    activePrompt = null,
                    actionInFlight = false,
                    seatLift = null,
                    cartLanding = SeatLayerPickerCartLanding.Idle,
                    suiteRequest = null,
                ),
            )
        }
    }

    internal fun confirmPendingSeat() {
        val pending = state.value.presentation.candidateSeat ?: return
        answer(pending)
    }

    internal fun confirmPendingTable() {
        val pending = state.value.presentation.pendingTable ?: return
        answer(pending)
    }

    internal fun answer(seat: SeatLayerPickerSelectedSeat) {
        synchronized(lock) {
            answeredSeatIdentities += SeatLayerPickerProjections.seatIdentity(seat)
            val current = mutableState.value
            val snapshot = current.snapshot ?: return@synchronized
            write(
                current,
                current.copy(
                    presentation = presentationForSnapshot(current.presentation, snapshot),
                ),
            )
        }
    }

    internal fun setCartSheetExpanded(expanded: Boolean) {
        update { it.copy(presentation = it.presentation.copy(cartExpanded = expanded)) }
    }

    internal fun setActionInFlight(inFlight: Boolean) {
        update {
            it.copy(presentation = it.presentation.copy(actionInFlight = inFlight))
        }
    }

    internal fun setCheckoutHandoff(handoff: SeatLayerPickerCheckoutHandoff?) {
        update {
            it.copy(
                presentation = it.presentation.copy(
                    checkoutHandoff = handoff,
                    // The app may have booked before its checkout callback returned.
                    bookedHandoff = bookedHolds.tell(handoff) ?: it.presentation.bookedHandoff,
                ),
            )
        }
    }

    /**
     * The refusal the buyer reads, or null once they have.
     *
     * [failure] is what they had asked for. A caller that records an error again
     * without it keeps what the command itself said.
     */
    internal fun recordActionError(
        error: SeatLayerException?,
        failure: SeatLayerPickerActionFailure? = null,
    ) {
        // The page went away under the command: its picker is closed, or loading
        // anew with nothing asked of it yet.
        if (error is SeatLayerException.Destroyed) return record(error)
        update {
            val known = it.presentation.lastActionFailure
                .takeIf { _ -> error != null && it.presentation.lastActionError === error }
            it.copy(
                lastError = error ?: it.lastError,
                presentation = it.presentation.copy(
                    lastActionError = error,
                    lastActionFailure = failure ?: known,
                ),
            )
        }
    }

    internal fun setCardIntent(
        seat: SeatLayerPickerSelectedSeat?,
        intent: SeatLayerPickerCardIntent,
    ) {
        update {
            it.copy(
                presentation = it.presentation.copy(candidateSeat = seat, cardIntent = intent),
            )
        }
    }

    internal fun setCartLanding(landing: SeatLayerPickerCartLanding) {
        update { it.copy(presentation = it.presentation.copy(cartLanding = landing)) }
    }

    internal fun setSeatLift(lift: SeatLayerPickerSeatLift?) {
        update { it.copy(presentation = it.presentation.copy(seatLift = lift)) }
    }

    internal fun setBlockedRegions(regions: List<SeatLayerPickerBlockedRegion>) {
        update { it.copy(presentation = it.presentation.copy(blockedRegions = regions)) }
    }

    internal fun setResumeAfterCheckout(resume: Boolean) {
        update { it.copy(presentation = it.presentation.copy(resumeAfterCheckout = resume)) }
    }

    /** The page said that [holdId] is booked; null is the hold handed to checkout. */
    internal fun acceptBooked(holdId: String?) {
        update {
            val handoff = it.presentation.checkoutHandoff
            (holdId ?: handoff?.holdId)?.let(bookedHolds::say)
            val booked = bookedHolds.tell(handoff) ?: return@update it
            it.copy(presentation = it.presentation.copy(bookedHandoff = booked))
        }
    }

    internal fun clearBookedHandoff() {
        update { it.copy(presentation = it.presentation.copy(bookedHandoff = null)) }
    }

    internal fun setRemovalUndo(removal: SeatLayerPickerRemovalUndo?) {
        update {
            it.copy(presentation = it.presentation.copy(removalUndo = removal))
        }
    }

    internal fun recomputePresentation() {
        update { current ->
            val snapshot = current.snapshot ?: return@update current
            current.copy(
                presentation = presentationForSnapshot(current.presentation, snapshot),
            )
        }
    }

    private fun presentationForSnapshot(
        current: SeatLayerPickerPresentationState,
        snapshot: SeatLayerPickerSnapshot,
    ): SeatLayerPickerPresentationState {
        val sameSession = presentationSessionId == snapshot.sessionId
        if (!sameSession) {
            presentationSessionId = snapshot.sessionId
            holdExpiredReported = false
            answeredSeatIdentities.clear()
            if (snapshot.hold.active) {
                snapshot.selection.mapTo(answeredSeatIdentities) {
                    SeatLayerPickerProjections.seatIdentity(it)
                }
            }
        }
        val answered = snapshot.selection.answeredIdentities(
            answeredSeatIdentities,
            snapshot.together,
        )
        answeredSeatIdentities.clear()
        answeredSeatIdentities += answered

        // A hold the session arrives with was answered before this screen
        // existed — a resumed hold, or one the host passed in. Its seats count
        // as answered, and every tap after that is asked about, including the
        // ones that join a live hold.
        val mayPrompt = !behavior.readOnly
        // A seat nobody can take raises no card: sold and blocked never, and
        // held only while the picker's own hold is live, which is when the
        // buyer's own seats report as held.
        val ownHold = snapshot.hold.active
        val pendingTable = if (mayPrompt) {
            snapshot.selection.asReversed().firstOrNull { seat ->
                seat.isVariableTable &&
                    seat.mayBeAskedAbout(ownHold) &&
                    SeatLayerPickerProjections.seatIdentity(seat) !in answeredSeatIdentities
            }
        } else {
            null
        }
        val unanswered = if (mayPrompt && behavior.confirmSelection) {
            snapshot.selection.seatToAskAbout(snapshot.together) { seat ->
                !seat.isVariableTable &&
                    seat.mayBeAskedAbout(ownHold) &&
                    SeatLayerPickerProjections.seatIdentity(seat) !in answeredSeatIdentities
            }
        } else {
            null
        }
        // The area as it is now. One that has nothing left to give is asked about no longer,
        // unless it has just been taken by the answer that is on its way.
        val retainedPrompt = (current.activePrompt as? SeatLayerPickerPrompt.GeneralAdmission)
            ?.let { SeatLayerPickerPrompt.GeneralAdmission(snapshot.now(it.area)) }
            ?.takeIf { it.area.id in controller.answersOnTheWay || snapshot.amountsOf(it.area) != null }
        // A page that takes the app's word for a booking says it itself: there a
        // hold that only leaves the map is no sale. On an older page a hold the
        // host took to checkout, gone without an expiry, is taken for one.
        val booked = current.checkoutHandoff
            ?.takeIf { sameSession && !snapshot.hold.active && !holdExpiredReported }
            ?.takeUnless { controller.supportsCapability(MARK_BOOKED_CAPABILITY) }
            ?.also { bookedHolds.say(it.holdId) }
            ?.let(bookedHolds::tell)
        val removalCandidate = current.candidateSeat
            ?.takeIf { current.cardIntent == SeatLayerPickerCardIntent.Remove }
            ?.takeIf { seat ->
                sameSession &&
                    snapshot.selection.any { it.id == seat.id || it.label == seat.label }
            }
        return current.copy(
            candidateSeat = removalCandidate ?: unanswered,
            cardIntent = if (removalCandidate != null) {
                SeatLayerPickerCardIntent.Remove
            } else {
                SeatLayerPickerCardIntent.Add
            },
            // A live hold is another purchase.
            bookedHandoff = booked
                ?: current.bookedHandoff.takeIf { sameSession && !snapshot.hold.active },
            seatLift = current.seatLift.takeIf { sameSession },
            cartLanding = if (sameSession) {
                current.cartLanding
            } else {
                SeatLayerPickerCartLanding.Idle
            },
            pendingTable = pendingTable,
            activePrompt = retainedPrompt
                ?: pendingTable?.let(SeatLayerPickerPrompt::Table),
            checkoutHandoff = current.checkoutHandoff.takeIf { sameSession },
            removalUndo = current.removalUndo.takeIf { sameSession },
            cartExpanded = if (sameSession) {
                current.cartExpanded
            } else {
                !behavior.panelInitiallyCollapsed
            },
            cartCountText = if (pendingTable != null || unanswered != null && removalCandidate == null) {
                current.cartCountText.takeIf { sameSession }
            } else {
                snapshot.cartCountText
            },
        )
    }

    private fun replace(state: SeatLayerPickerState) {
        synchronized(lock) { write(mutableState.value, state) }
    }

    private fun update(transform: (SeatLayerPickerState) -> SeatLayerPickerState) {
        synchronized(lock) {
            val before = mutableState.value
            write(before, transform(before))
        }
    }

    /**
     * Publishes [after], under [lock].
     *
     * A card raised over a seat starts without a point; see
     * [SeatLayerPickerFocusPoints.present].
     */
    private fun write(before: SeatLayerPickerState, after: SeatLayerPickerState) {
        fun raised(asked: SeatLayerPickerPresentationState.() -> SeatLayerPickerSelectedSeat?): String? =
            after.presentation.asked()?.id.takeIf { it != before.presentation.asked()?.id }
        (raised { candidateSeat } ?: raised { pendingTable })?.let(focusPoints::present)
        mutableState.value = after
    }
}

private fun SeatLayerPickerBehavior.bridgeConfig(): kotlinx.serialization.json.JsonObject =
    jsonObject(
        "readOnly" to kotlinx.serialization.json.JsonPrimitive(readOnly),
        "confirmSelection" to kotlinx.serialization.json.JsonPrimitive(confirmSelection),
        "enableBestAvailable" to kotlinx.serialization.json.JsonPrimitive(enableBestAvailable),
        "enable3D" to kotlinx.serialization.json.JsonPrimitive(enable3D),
        "enableList" to jsonBoolean(false.takeUnless { enableList }),
        "initialBuyerView" to jsonString(
            when {
                initialBuyerView == SeatLayerInitialBuyerView.List ->
                    if (enableList) initialBuyerView.raw else SeatLayerInitialBuyerView.Map.raw
                else -> initialBuyerView.raw.takeIf { enable3D }
            },
        ),
        "touchNavigation3D" to kotlinx.serialization.json.JsonPrimitive(touchNavigation3D.raw),
        "enable3DCrowd" to kotlinx.serialization.json.JsonPrimitive(enable3DCrowd),
        "prepare3D" to kotlinx.serialization.json.JsonPrimitive(enable3D && prepare3D),
        "leaveSlow3D" to kotlinx.serialization.json.JsonPrimitive(enable3D && leaveSlow3D),
        "unselectableAsUnavailable" to kotlinx.serialization.json.JsonPrimitive(unselectableAsUnavailable),
        "enableSeatView" to kotlinx.serialization.json.JsonPrimitive(enableSeatView),
        "holdTtlMs" to jsonNumber(holdTtlMillis),
        "initialHoldId" to jsonString(initialHoldId),
        "max3DSeats" to jsonNumber(max3DSeats),
        "open3DFromSeats" to jsonNumber(open3DFromSeats.takeIf { enable3D }),
        "hideEventDetails" to kotlinx.serialization.json.JsonPrimitive(hideEventDetails),
        "panelCollapsed" to kotlinx.serialization.json.JsonPrimitive(panelInitiallyCollapsed),
        "languages" to languages.takeIf { it.isNotEmpty() }?.let(::jsonStrings),
    )
