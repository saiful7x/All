package com.saiful.vipremote.webrtc

import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjection
import android.os.Build
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import com.saiful.vipremote.data.model.RemoteControlCommand
import com.saiful.vipremote.data.model.TurnConfig
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.ScreenCapturerAndroid
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets

class WebRtcSessionManager(private val appContext: Context) {

    companion object {
        private const val TAG = "SaifulWebRtc"
        private const val CONTROL_CHANNEL_LABEL = "remote-control"
        private val DEFAULT_STUN_URLS = listOf(
            "stun:stun.l.google.com:19302",
            "stun:stun1.l.google.com:19302"
        )

        @Volatile
        private var factoryInitialized = false

        @Synchronized
        private fun ensureFactoryInitialized(context: Context) {
            if (!factoryInitialized) {
                PeerConnectionFactory.initialize(
                    PeerConnectionFactory.InitializationOptions.builder(context.applicationContext)
                        .setEnableInternalTracer(false)
                        .createInitializationOptions()
                )
                factoryInitialized = true
            }
        }
    }

    private var eglBase: EglBase? = null
    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var screenCapturer: ScreenCapturerAndroid? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var controlDataChannel: DataChannel? = null

    private val pendingIceCandidates = mutableListOf<IceCandidate>()
    private var remoteDescriptionSet = false

    private val _iceState = MutableStateFlow<PeerConnection.IceConnectionState?>(null)
    val iceState: StateFlow<PeerConnection.IceConnectionState?> = _iceState.asStateFlow()

    private val _isCapturing = MutableStateFlow(false)
    val isCapturing: StateFlow<Boolean> = _isCapturing.asStateFlow()

    private val _isDataChannelOpen = MutableStateFlow(false)
    val isDataChannelOpen: StateFlow<Boolean> = _isDataChannelOpen.asStateFlow()

    private val _remoteVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val remoteVideoTrack: StateFlow<VideoTrack?> = _remoteVideoTrack.asStateFlow()

    private val _localIceCandidates = MutableSharedFlow<IceCandidate>(extraBufferCapacity = 32)
    val localIceCandidates: SharedFlow<IceCandidate> = _localIceCandidates.asSharedFlow()

    private val _incomingCommands = MutableSharedFlow<RemoteControlCommand>(extraBufferCapacity = 64)
    val incomingCommands: SharedFlow<RemoteControlCommand> = _incomingCommands.asSharedFlow()

    private val _systemProjectionStopped = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val systemProjectionStopped: SharedFlow<Unit> = _systemProjectionStopped.asSharedFlow()

    private val _errors = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val errors: SharedFlow<String> = _errors.asSharedFlow()

    val eglContext: EglBase.Context?
        get() = eglBase?.eglBaseContext

    fun initPeerConnection(turnConfig: TurnConfig, isSharer: Boolean): Boolean {
        return try {
            release()
            ensureFactoryInitialized(appContext)
            val rootEgl = EglBase.create()
            eglBase = rootEgl

            val encoderFactory = DefaultVideoEncoderFactory(rootEgl.eglBaseContext, true, true)
            val decoderFactory = DefaultVideoDecoderFactory(rootEgl.eglBaseContext)
            val factory = PeerConnectionFactory.builder()
                .setVideoEncoderFactory(encoderFactory)
                .setVideoDecoderFactory(decoderFactory)
                .createPeerConnectionFactory()
            peerConnectionFactory = factory

            val iceServers = buildList {
                DEFAULT_STUN_URLS.forEach { url ->
                    add(PeerConnection.IceServer.builder(url).createIceServer())
                }
                if (turnConfig.useCustomTurn && turnConfig.turnUrl.isNotBlank()) {
                    val builder = PeerConnection.IceServer.builder(turnConfig.turnUrl.trim())
                    if (turnConfig.turnUsername.isNotBlank()) {
                        builder.setUsername(turnConfig.turnUsername.trim())
                    }
                    if (turnConfig.turnCredential.isNotBlank()) {
                        builder.setPassword(turnConfig.turnCredential)
                    }
                    add(builder.createIceServer())
                }
            }

            val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
                sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
                continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
            }

            val pc = factory.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
                override fun onSignalingChange(newState: PeerConnection.SignalingState?) {}

                override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {
                    _iceState.value = newState
                    Log.d(TAG, "ICE state: $newState")
                }

                override fun onIceConnectionReceivingChange(receiving: Boolean) {}

                override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) {}

                override fun onIceCandidate(candidate: IceCandidate?) {
                    if (candidate != null) {
                        _localIceCandidates.tryEmit(candidate)
                    }
                }

                override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}

                override fun onAddStream(stream: MediaStream?) {
                    val track = stream?.videoTracks?.firstOrNull()
                    if (track != null) {
                        _remoteVideoTrack.value = track
                    }
                }

                override fun onRemoveStream(stream: MediaStream?) {
                    _remoteVideoTrack.value = null
                }

                override fun onDataChannel(channel: DataChannel?) {
                    if (channel != null && channel.label() == CONTROL_CHANNEL_LABEL) {
                        attachDataChannel(channel)
                    }
                }

                override fun onRenegotiationNeeded() {}

                override fun onAddTrack(receiver: RtpReceiver?, mediaStreams: Array<out MediaStream>?) {
                    val track = receiver?.track() as? VideoTrack
                    if (track != null) {
                        _remoteVideoTrack.value = track
                    }
                }
            }) ?: return false

            peerConnection = pc
            remoteDescriptionSet = false
            pendingIceCandidates.clear()

            if (isSharer) {
                val dc = pc.createDataChannel(CONTROL_CHANNEL_LABEL, DataChannel.Init().apply {
                    ordered = true
                })
                attachDataChannel(dc)
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize PeerConnection: ${e.javaClass.simpleName}")
            _errors.tryEmit("WebRTC initialization failed: ${e.message}")
            release()
            false
        }
    }

    fun startScreenCapture(permissionData: Intent): Boolean {
        val pc = peerConnection ?: return false
        val factory = peerConnectionFactory ?: return false
        val rootEgl = eglBase ?: return false

        return try {
            val callback = object : MediaProjection.Callback() {
                override fun onStop() {
                    Log.i(TAG, "MediaProjection stopped by user or system")
                    _isCapturing.value = false
                    _systemProjectionStopped.tryEmit(Unit)
                }
            }

            val capturer = ScreenCapturerAndroid(permissionData, callback)
            screenCapturer = capturer

            val helper = SurfaceTextureHelper.create("SaifulScreenCapture", rootEgl.eglBaseContext)
            surfaceTextureHelper = helper

            val source = factory.createVideoSource(capturer.isScreencast)
            videoSource = source

            capturer.initialize(helper, appContext, source.capturerObserver)
            val (captureWidth, captureHeight) = computeCaptureDimensions()
            capturer.startCapture(captureWidth, captureHeight, 20)

            val track = factory.createVideoTrack("SAIFUL_SCREEN_VIDEO", source)
            track.setEnabled(true)
            localVideoTrack = track
            pc.addTrack(track, listOf("SAIFUL_SCREEN_STREAM"))

            _isCapturing.value = true
            true
        } catch (e: Exception) {
            Log.e(TAG, "Screen capture start failed: ${e.javaClass.simpleName}")
            _errors.tryEmit("Screen capture failed: ${e.message}")
            false
        }
    }

    fun createOffer(onCreated: (SessionDescription) -> Unit) {
        val pc = peerConnection ?: return
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "false"))
        }
        pc.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                if (sdp == null) return
                pc.setLocalDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        onCreated(sdp)
                    }
                }, sdp)
            }

            override fun onCreateFailure(error: String?) {
                _errors.tryEmit("Offer creation failed: $error")
            }
        }, constraints)
    }

    fun handleRemoteOfferAndCreateAnswer(
        offer: SessionDescription,
        onAnswerCreated: (SessionDescription) -> Unit
    ) {
        val pc = peerConnection ?: return
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                remoteDescriptionSet = true
                flushPendingIceCandidates()
                val constraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "false"))
                }
                pc.createAnswer(object : SimpleSdpObserver() {
                    override fun onCreateSuccess(answer: SessionDescription?) {
                        if (answer == null) return
                        pc.setLocalDescription(object : SimpleSdpObserver() {
                            override fun onSetSuccess() {
                                onAnswerCreated(answer)
                            }
                        }, answer)
                    }

                    override fun onCreateFailure(error: String?) {
                        _errors.tryEmit("Answer creation failed: $error")
                    }
                }, constraints)
            }

            override fun onSetFailure(error: String?) {
                _errors.tryEmit("Failed to set remote offer: $error")
            }
        }, offer)
    }

    fun setRemoteAnswer(answer: SessionDescription) {
        val pc = peerConnection ?: return
        if (remoteDescriptionSet) return
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                remoteDescriptionSet = true
                flushPendingIceCandidates()
            }

            override fun onSetFailure(error: String?) {
                _errors.tryEmit("Failed to set remote answer: $error")
            }
        }, answer)
    }

    fun addRemoteIceCandidate(candidate: IceCandidate) {
        val pc = peerConnection ?: return
        if (remoteDescriptionSet) {
            pc.addIceCandidate(candidate)
        } else {
            pendingIceCandidates.add(candidate)
        }
    }

    fun sendRemoteCommand(command: RemoteControlCommand): Boolean {
        val dc = controlDataChannel ?: return false
        if (dc.state() != DataChannel.State.OPEN) return false
        val encoded = RemoteCommandCodec.encode(command)
        val buffer = DataChannel.Buffer(
            ByteBuffer.wrap(encoded.toByteArray(StandardCharsets.UTF_8)),
            false
        )
        return dc.send(buffer)
    }

    private fun flushPendingIceCandidates() {
        val pc = peerConnection ?: return
        pendingIceCandidates.forEach { pc.addIceCandidate(it) }
        pendingIceCandidates.clear()
    }

    private fun attachDataChannel(channel: DataChannel) {
        controlDataChannel = channel
        _isDataChannelOpen.value = channel.state() == DataChannel.State.OPEN
        channel.registerObserver(object : DataChannel.Observer {
            override fun onBufferedAmountChange(previousAmount: Long) {}

            override fun onStateChange() {
                _isDataChannelOpen.value = channel.state() == DataChannel.State.OPEN
            }

            override fun onMessage(buffer: DataChannel.Buffer?) {
                val data = buffer?.data ?: return
                val bytes = ByteArray(data.remaining())
                data.get(bytes)
                val raw = String(bytes, StandardCharsets.UTF_8)
                RemoteCommandCodec.decode(raw)?.let { cmd ->
                    _incomingCommands.tryEmit(cmd)
                }
            }
        })
    }

    @Suppress("DEPRECATION")
    private fun computeCaptureDimensions(): Pair<Int, Int> {
        val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            ?: return 720 to 1280
        val (w, h) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = wm.maximumWindowMetrics.bounds
            b.width() to b.height()
        } else {
            val m = DisplayMetrics()
            wm.defaultDisplay.getRealMetrics(m)
            m.widthPixels to m.heightPixels
        }
        val maxDim = 1280f
        val scale = minOf(maxDim / maxOf(w, h).coerceAtLeast(1), 1f)
        val targetW = ((w * scale).toInt() / 2) * 2
        val targetH = ((h * scale).toInt() / 2) * 2
        return targetW.coerceAtLeast(360) to targetH.coerceAtLeast(640)
    }

    @Synchronized
    fun release() {
        _isCapturing.value = false
        _isDataChannelOpen.value = false
        _remoteVideoTrack.value = null
        _iceState.value = null
        remoteDescriptionSet = false
        pendingIceCandidates.clear()

        runCatching { screenCapturer?.stopCapture() }
        runCatching { screenCapturer?.dispose() }
        screenCapturer = null

        runCatching { localVideoTrack?.dispose() }
        localVideoTrack = null

        runCatching { videoSource?.dispose() }
        videoSource = null

        runCatching { surfaceTextureHelper?.dispose() }
        surfaceTextureHelper = null

        runCatching { controlDataChannel?.close() }
        runCatching { controlDataChannel?.dispose() }
        controlDataChannel = null

        runCatching { peerConnection?.close() }
        runCatching { peerConnection?.dispose() }
        peerConnection = null

        runCatching { peerConnectionFactory?.dispose() }
        peerConnectionFactory = null

        runCatching { eglBase?.release() }
        eglBase = null
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(sdp: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) {}
        override fun onSetFailure(error: String?) {}
    }
}
