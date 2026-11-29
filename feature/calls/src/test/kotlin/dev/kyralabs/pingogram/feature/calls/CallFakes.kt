package dev.kyralabs.pingogram.feature.calls

import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.Call
import dev.kyralabs.pingogram.core.domain.model.CallConnection
import dev.kyralabs.pingogram.core.domain.model.CallProblem
import dev.kyralabs.pingogram.core.domain.model.CallProtocol
import dev.kyralabs.pingogram.core.domain.model.CallSignalingData
import dev.kyralabs.pingogram.core.domain.model.NetworkStatus
import dev.kyralabs.pingogram.core.domain.model.NetworkType
import dev.kyralabs.pingogram.core.domain.repository.CallRepository
import dev.kyralabs.pingogram.core.domain.repository.NetworkRepository
import dev.kyralabs.pingogram.feature.calls.engine.CallCamera
import dev.kyralabs.pingogram.feature.calls.engine.CallEngine
import dev.kyralabs.pingogram.feature.calls.engine.CallMediaState
import dev.kyralabs.pingogram.feature.calls.engine.CallSession
import dev.kyralabs.pingogram.feature.calls.engine.ConferenceEncryption
import dev.kyralabs.pingogram.feature.calls.engine.GroupCallMode
import dev.kyralabs.pingogram.feature.calls.engine.GroupCallSession
import dev.kyralabs.pingogram.feature.calls.engine.IncomingVideo
import dev.kyralabs.pingogram.feature.calls.engine.Presentation
import dev.kyralabs.pingogram.feature.calls.engine.RemoteVideo
import dev.kyralabs.pingogram.feature.calls.engine.SegmentResult
import dev.kyralabs.pingogram.feature.calls.engine.StreamRequest
import dev.kyralabs.pingogram.feature.calls.engine.VideoFrameSink
import dev.kyralabs.pingogram.feature.calls.engine.VideoQuality
import dev.kyralabs.pingogram.feature.calls.system.CallSystem
import dev.kyralabs.pingogram.feature.calls.system.SystemCall
import dev.kyralabs.pingogram.feature.calls.system.SystemCallListener
import dev.kyralabs.pingogram.feature.calls.system.SystemCallRequest
import dev.kyralabs.pingogram.feature.calls.system.SystemEndCause
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration

val FRONT_CAMERA = CallCamera(id = "1", isFront = true, metadata = "{\"id\":\"1\",\"is_front\":true}")
val BACK_CAMERA = CallCamera(id = "0", isFront = false, metadata = "{\"id\":\"0\",\"is_front\":false}")

val ENGINE_PROTOCOL = CallProtocol(true, true, 65, 92, persistentListOf("13.0.0", "12.0.0"))

/** TDLib's calls as a test scripts them: [calls] holds what `updateCall` announced. */
class FakeCallRepository : CallRepository {
    val callsFlow = MutableStateFlow<ImmutableMap<Int, Call>>(persistentMapOf())
    val signaling = MutableSharedFlow<CallSignalingData>(extraBufferCapacity = 16)

    var startResult: Outcome<Int> = Outcome.Success(STARTED_CALL_ID)

    /** When set, createCall answers only once it completes: Telegram is slow to create the call. */
    var startGate: CompletableDeferred<Unit>? = null
    var acceptResult: Outcome<Unit> = Outcome.Success(Unit)

    /** When set, acceptCall answers only once it completes. */
    var acceptGate: CompletableDeferred<Unit>? = null
    var discardResult: Outcome<Unit> = Outcome.Success(Unit)

    val started = mutableListOf<Pair<Long, CallProtocol>>()
    val accepted = mutableListOf<Pair<Int, CallProtocol>>()
    val discarded = mutableListOf<Discard>()

    /** `is_video` of each createCall and discardCall, in order. */
    val startedVideo = mutableListOf<Boolean>()
    val discardedVideo = mutableListOf<Boolean>()
    val discardedLinks = mutableListOf<String>()
    val sent = mutableListOf<Pair<Int, List<Byte>>>()
    val rated = mutableListOf<Rating>()

    data class Rating(
        val callId: Int,
        val stars: Int,
        val problems: Set<CallProblem>,
    )

    data class Discard(
        val callId: Int,
        val isDisconnected: Boolean,
        val duration: Duration,
    )

    /** What TDLib announces for [call]: its new state. */
    fun update(call: Call) {
        callsFlow.value = (callsFlow.value + (call.id to call)).toImmutable()
    }

    override val calls: Flow<ImmutableMap<Int, Call>> = callsFlow

    override fun call(id: Int): Flow<Call?> = callsFlow.map { it[id] }

    override val signalingData: Flow<CallSignalingData> = signaling

    override suspend fun startCall(
        userId: Long,
        isVideo: Boolean,
        protocol: CallProtocol,
    ): Outcome<Int> {
        started += userId to protocol
        startedVideo += isVideo
        startGate?.await()
        return startResult
    }

    override suspend fun acceptCall(
        callId: Int,
        protocol: CallProtocol,
    ): Outcome<Unit> {
        accepted += callId to protocol
        acceptGate?.await()
        return acceptResult
    }

    override suspend fun discardCall(
        callId: Int,
        isDisconnected: Boolean,
        duration: Duration,
        isVideo: Boolean,
        connectionId: Long,
        inviteLink: String,
    ): Outcome<Unit> {
        discarded += Discard(callId, isDisconnected, duration)
        discardedLinks += inviteLink
        discardedVideo += isVideo
        return discardResult
    }

    override suspend fun rateCall(
        callId: Int,
        stars: Int,
        problems: Set<CallProblem>,
    ): Outcome<Unit> {
        rated += Rating(callId, stars, problems)
        return Outcome.Success(Unit)
    }

    override suspend fun sendSignalingData(
        callId: Int,
        data: ByteArray,
    ): Outcome<Unit> {
        sent += callId to data.toList()
        return Outcome.Success(Unit)
    }

    companion object {
        const val STARTED_CALL_ID = 7
    }
}

private fun Map<Int, Call>.toImmutable(): ImmutableMap<Int, Call> = toImmutableMap()

class FakeCallEngine : CallEngine {
    var failsToLoad = false

    /**
     * When set, [connect] and [createGroupCall] wait for it as the engine's native code does: on a context of their
     * own (the engine's thread), which cancelling the caller does not stop.
     */
    var gate: CompletableDeferred<Unit>? = null

    private suspend fun passGate() = gate?.let { withContext(NonCancellable + Dispatchers.Unconfined) { it.await() } }

    val sessions = mutableListOf<FakeCallSession>()
    var cameras = listOf(FRONT_CAMERA, BACK_CAMERA)

    override suspend fun protocol(): CallProtocol {
        if (failsToLoad) throw UnsatisfiedLinkError("no libntgcalls")
        return ENGINE_PROTOCOL
    }

    override suspend fun cameras(): List<CallCamera> {
        if (failsToLoad) throw UnsatisfiedLinkError("no libntgcalls")
        return cameras
    }

    override suspend fun connect(
        callId: Int,
        isOutgoing: Boolean,
        connection: CallConnection,
    ): CallSession {
        passGate()
        return FakeCallSession(callId, isOutgoing, connection).also { sessions += it }
    }

    val groupSessions = mutableListOf<FakeGroupCallSession>()

    /** Whether each group call was opened with the microphone, in the order their sessions were made. */
    val groupMicrophones = mutableListOf<Boolean>()

    override suspend fun createGroupCall(
        groupCallId: Int,
        muted: Boolean,
        withMicrophone: Boolean,
    ): GroupCallSession {
        if (failsToLoad) throw UnsatisfiedLinkError("no libntgcalls")
        passGate()
        groupMicrophones += withMicrophone
        return FakeGroupCallSession(groupCallId, muted).also { groupSessions += it }
    }

    /** The conference calls' encryptions, in the order their sessions were made. */
    val encryptions = mutableListOf<ConferenceEncryption>()

    override suspend fun createConference(
        muted: Boolean,
        encryption: ConferenceEncryption,
    ): GroupCallSession {
        if (failsToLoad) throw UnsatisfiedLinkError("no libntgcalls")
        encryptions += encryption
        return FakeGroupCallSession(0, muted).also { groupSessions += it }
    }
}

class FakeGroupCallSession(
    val groupCallId: Int,
    var muted: Boolean,
) : GroupCallSession {
    override val joinPayload = "{\"ssrc\":$AUDIO_SOURCE}"
    override val audioSourceId = AUDIO_SOURCE
    override val state = MutableStateFlow(CallMediaState.Connecting)
    override val mode = MutableStateFlow<GroupCallMode?>(null)
    private val requests = Channel<StreamRequest>(Channel.UNLIMITED)
    override val streamRequests: Flow<StreamRequest> = requests.receiveAsFlow()

    var params: String? = null
    var onHold = false

    /** What the engine does not know the senders of, and the senders the manager told it. */
    val unknown = Channel<List<Int>>(Channel.UNLIMITED)
    override val unknownSources: Flow<List<Int>> = unknown.receiveAsFlow()
    val mappedSources = mutableListOf<Map<Int, Long>>()

    override suspend fun mapSources(sources: Map<Int, Long>) {
        mappedSources += sources
    }

    /** The presentation: whether it opens, its parameters once connected (null: none), and "closed" once stopped. */
    var opensPresentation = true
    var presentationParams: String? = null
    val presentationEvents = mutableListOf<String>()
    val endScreen = Channel<Unit>(Channel.UNLIMITED)
    override val screenEnded: Flow<Unit> = endScreen.receiveAsFlow()

    override suspend fun startPresentation(): Presentation? {
        presentationEvents += "open"
        return Presentation("{\"ssrc\":$PRESENTATION_SOURCE}", PRESENTATION_SOURCE).takeIf { opensPresentation }
    }

    override suspend fun connectPresentation(
        params: String,
        quality: VideoQuality,
    ) {
        presentationEvents += "connect"
        presentationParams = params
    }

    override suspend fun stopPresentation() {
        presentationEvents += "stop"
        presentationParams = null
    }

    var closed = false
    var videoSink: VideoFrameSink? = null
    val times = mutableListOf<Long>()
    val segments = mutableListOf<Pair<StreamRequest.Segment, SegmentResult>>()

    /** The engine asks for [request], as NTgCalls does while the call is a stream. */
    fun ask(request: StreamRequest) {
        requests.trySend(request)
    }

    override suspend fun connect(params: String) {
        this.params = params
    }

    override suspend fun setMuted(muted: Boolean) {
        this.muted = muted
    }

    override suspend fun setOnHold(onHold: Boolean) {
        this.onHold = onHold
    }

    override suspend fun sendTime(timeMs: Long) {
        times += timeMs
    }

    override suspend fun sendSegment(
        request: StreamRequest.Segment,
        result: SegmentResult,
    ) {
        segments += request to result
    }

    override suspend fun setVideoSink(sink: VideoFrameSink?) {
        videoSink = sink
    }

    /** The camera sent and its quality, null while none sends. */
    var camera: Pair<CallCamera, VideoQuality>? = null
    var selfSink: VideoFrameSink? = null

    override suspend fun setCamera(
        camera: CallCamera?,
        quality: VideoQuality,
    ) {
        this.camera = camera?.let { it to quality }
    }

    override suspend fun setSelfVideoSink(sink: VideoFrameSink?) {
        selfSink = sink
    }

    /** The others' videos received, as the manager last asked. */
    var received: List<IncomingVideo> = emptyList()
    var incomingSinks: Map<String, VideoFrameSink> = emptyMap()

    override suspend fun receiveVideos(videos: List<IncomingVideo>) {
        received = videos
    }

    override fun setIncomingVideoSinks(sinks: Map<String, VideoFrameSink>) {
        incomingSinks = sinks
    }

    override suspend fun close() {
        closed = true
        state.value = CallMediaState.Closed
    }

    companion object {
        const val AUDIO_SOURCE = 1234
        const val PRESENTATION_SOURCE = 5678
    }
}

class FakeCallSession(
    val callId: Int,
    val isOutgoing: Boolean,
    val connection: CallConnection,
) : CallSession {
    override val state = MutableStateFlow(CallMediaState.Connecting)
    private val outgoing = Channel<ByteArray>(Channel.UNLIMITED)
    override val signalingData: Flow<ByteArray> = outgoing.receiveAsFlow()

    val received = mutableListOf<List<Byte>>()
    var muted = false
    var onHold = false
    var closed = false

    /** Every camera the session was told to send, in order (null: none). */
    val cameras = mutableListOf<CallCamera?>()

    /** The quality each camera above was sent at. */
    val qualities = mutableListOf<VideoQuality>()
    var localSink: VideoFrameSink? = null
    var remoteSink: VideoFrameSink? = null
    override val remoteVideo = MutableStateFlow(RemoteVideo.Off)
    override val remoteIsScreen = MutableStateFlow(false)

    /** Every screen state the session was told, in order. */
    val screens = mutableListOf<Boolean>()

    /** The capture ending by itself: the test sends it. */
    val endScreen = Channel<Unit>(Channel.UNLIMITED)
    override val screenEnded: Flow<Unit> = endScreen.receiveAsFlow()

    override suspend fun setScreen(
        on: Boolean,
        quality: VideoQuality,
    ) {
        screens += on
    }

    override suspend fun setCamera(
        camera: CallCamera?,
        quality: VideoQuality,
    ) {
        cameras += camera
        qualities += quality
    }

    override suspend fun setVideoSinks(
        local: VideoFrameSink?,
        remote: VideoFrameSink?,
    ) {
        localSink = local
        remoteSink = remote
    }

    fun send(data: ByteArray) {
        outgoing.trySend(data)
    }

    /** How long the engine takes over each packet of the other side's data; none by default. */
    var receiveDelayMillis: (ByteArray) -> Long = { 0 }

    override suspend fun receiveSignalingData(data: ByteArray) {
        delay(receiveDelayMillis(data))
        received += data.toList()
    }

    override suspend fun setMuted(muted: Boolean) {
        this.muted = muted
    }

    override suspend fun setOnHold(onHold: Boolean) {
        this.onHold = onHold
    }

    override suspend fun close() {
        closed = true
        state.value = CallMediaState.Closed
    }
}

class FakeCallSystem : CallSystem {
    val calls = mutableListOf<FakeSystemCall>()

    override fun add(
        scope: CoroutineScope,
        request: SystemCallRequest,
        listener: SystemCallListener,
    ): SystemCall = FakeSystemCall(request, listener).also { calls += it }
}

class FakeSystemCall(
    val request: SystemCallRequest,
    val listener: SystemCallListener,
) : SystemCall {
    override val audio = MutableStateFlow(CallAudio())
    override val isMuted = MutableStateFlow(false)
    var answered = false
    var active = false
    var routes = mutableListOf<AudioRoute>()
    var ended: SystemEndCause? = null

    override fun answer() {
        answered = true
    }

    override fun setActive() {
        active = true
    }

    override fun setInactive() {
        active = false
    }

    override fun selectRoute(route: AudioRoute) {
        routes += route
    }

    override fun end(cause: SystemEndCause) {
        ended = ended ?: cause
    }
}

class FakeCallForeground : CallForeground {
    /** Each start, with whether it asked for the microphone, and each change of the screen's capture. */
    val events = mutableListOf<String>()

    override fun start(withMicrophone: Boolean) {
        events += if (withMicrophone) "start+mic" else "start"
    }

    /** Whether Android lets the service run as `mediaProjection`. */
    var allowsScreenCapture = true

    override suspend fun setScreenCapture(on: Boolean): Boolean {
        events += if (on) "screen" else "no screen"
        return allowsScreenCapture || !on
    }
}

class FakeCallTones : CallTones {
    val played = mutableListOf<String>()

    override fun ringback() {
        played += "ringback"
    }

    override fun busy() {
        played += "busy"
    }

    override fun stop() {
        played += "stop"
    }
}

class FakeCallClock(
    var now: Long = 1_000_000,
) : CallClock {
    override fun elapsedRealtimeMillis(): Long = now
}

/** Starts [block] right here until it first suspends, as a call from the screen would. */
fun CoroutineScope.launchNow(block: suspend CoroutineScope.() -> Unit) =
    launch(start = CoroutineStart.UNDISPATCHED, block = block)

/** The network a call goes over: Wi-Fi without Data Saver until a test changes [networkStatus]. */
class FakeNetworkRepository : NetworkRepository {
    override val networkStatus =
        MutableStateFlow(NetworkStatus(NetworkType.WiFi, isMetered = false, isDataSaverOn = false))
}
