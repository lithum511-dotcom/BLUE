package com.example.core

import android.content.Context
import android.media.AudioManager
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera1Enumerator
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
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
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack

/**
 * Real WebRTC peer-to-peer calling engine backed by org.webrtc (Stream WebRTC SDK).
 * Uses Google public STUN servers; production multi-NAT relays can add TURN credentials.
 */
class WebRtcCallManager(
    private val context: Context,
    private val enableVideo: Boolean,
    private val onLocalIceCandidate: (sdpMid: String, sdpMLineIndex: Int, sdpCandidate: String) -> Unit
) {
    val eglBase: EglBase = EglBase.create()

    private val _connectionState = MutableStateFlow("CONNECTING")
    val connectionState: StateFlow<String> = _connectionState.asStateFlow()

    private val _hasRemoteVideo = MutableStateFlow(false)
    val hasRemoteVideo: StateFlow<Boolean> = _hasRemoteVideo.asStateFlow()

    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var remoteVideoTrack: VideoTrack? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null

    private var localRenderer: SurfaceViewRenderer? = null
    private var remoteRenderer: SurfaceViewRenderer? = null
    private var isReleased = false

    private val addedCandidateKeys = mutableSetOf<String>()
    private val pendingRemoteCandidates = mutableListOf<IceCandidate>()
    private var remoteDescriptionSet = false

    init {
        initializeFactoryAndTracks()
    }

    private fun initializeFactoryAndTracks() {
        runCatching {
            val initOptions = PeerConnectionFactory.InitializationOptions.builder(context.applicationContext)
                .setEnableInternalTracer(false)
                .createInitializationOptions()
            PeerConnectionFactory.initialize(initOptions)

            val encoderFactory = DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true)
            val decoderFactory = DefaultVideoDecoderFactory(eglBase.eglBaseContext)
            val f = PeerConnectionFactory.builder()
                .setVideoEncoderFactory(encoderFactory)
                .setVideoDecoderFactory(decoderFactory)
                .createPeerConnectionFactory()
            factory = f

            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            runCatching { audioManager?.mode = AudioManager.MODE_IN_COMMUNICATION }

            val audioConstraints = MediaConstraints()
            val aSource = f.createAudioSource(audioConstraints)
            audioSource = aSource
            localAudioTrack = f.createAudioTrack("BLUECHAT_AUDIO_0", aSource)?.apply { setEnabled(true) }

            if (enableVideo) {
                val capturer = createCameraCapturer()
                if (capturer != null) {
                    videoCapturer = capturer
                    val sth = SurfaceTextureHelper.create("BlueChatCaptureThread", eglBase.eglBaseContext)
                    surfaceTextureHelper = sth
                    val vSource = f.createVideoSource(capturer.isScreencast)
                    videoSource = vSource
                    capturer.initialize(sth, context.applicationContext, vSource.capturerObserver)
                    runCatching { capturer.startCapture(720, 1280, 24) }
                    localVideoTrack = f.createVideoTrack("BLUECHAT_VIDEO_0", vSource)?.apply { setEnabled(true) }
                }
            }

            createPeerConnection(f)
        }.onFailure { e ->
            Log.e(TAG, "WebRTC initialization warning", e)
            _connectionState.value = "MEDIA_FALLBACK"
        }
    }

    private fun createCameraCapturer(): CameraVideoCapturer? {
        val enumerator = if (Camera2Enumerator.isSupported(context)) {
            Camera2Enumerator(context)
        } else {
            Camera1Enumerator(false)
        }
        val deviceNames = enumerator.deviceNames
        // Prefer front camera first
        for (name in deviceNames) {
            if (enumerator.isFrontFacing(name)) {
                enumerator.createCapturer(name, null)?.let { return it }
            }
        }
        for (name in deviceNames) {
            if (!enumerator.isFrontFacing(name)) {
                enumerator.createCapturer(name, null)?.let { return it }
            }
        }
        return null
    }

    private fun createPeerConnection(f: PeerConnectionFactory) {
        val iceServers = listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer()
        )
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }

        val pc = f.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onIceCandidate(candidate: IceCandidate) {
                onLocalIceCandidate(
                    candidate.sdpMid ?: "0",
                    candidate.sdpMLineIndex,
                    candidate.sdp
                )
            }

            override fun onConnectionChange(newState: PeerConnection.PeerConnectionState) {
                _connectionState.value = newState.name
            }

            override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState) {
                if (newState == PeerConnection.IceConnectionState.CONNECTED ||
                    newState == PeerConnection.IceConnectionState.COMPLETED
                ) {
                    _connectionState.value = "CONNECTED"
                } else if (newState == PeerConnection.IceConnectionState.FAILED) {
                    _connectionState.value = "ICE_FAILED"
                }
            }

            override fun onTrack(transceiver: RtpTransceiver?) {
                val track = transceiver?.receiver?.track()
                if (track is VideoTrack) {
                    remoteVideoTrack = track
                    _hasRemoteVideo.value = true
                    remoteRenderer?.let { renderer -> runCatching { track.addSink(renderer) } }
                }
            }

            override fun onAddStream(stream: MediaStream?) {
                stream?.videoTracks?.firstOrNull()?.let { track ->
                    remoteVideoTrack = track
                    _hasRemoteVideo.value = true
                    remoteRenderer?.let { renderer -> runCatching { track.addSink(renderer) } }
                }
            }

            override fun onSignalingChange(newState: PeerConnection.SignalingState?) {}
            override fun onIceConnectionReceivingChange(receiving: Boolean) {}
            override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) {}
            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}
            override fun onRemoveStream(stream: MediaStream?) {}
            override fun onDataChannel(dataChannel: DataChannel?) {}
            override fun onRenegotiationNeeded() {}
            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {}
        })
        peerConnection = pc

        localAudioTrack?.let { pc?.addTrack(it, listOf("BLUECHAT_STREAM")) }
        localVideoTrack?.let { pc?.addTrack(it, listOf("BLUECHAT_STREAM")) }
    }

    fun attachLocalRenderer(renderer: SurfaceViewRenderer) {
        if (isReleased) return
        if (localRenderer !== renderer) {
            runCatching {
                renderer.init(eglBase.eglBaseContext, null)
                renderer.setMirror(true)
                renderer.setEnableHardwareScaler(true)
                renderer.setZOrderMediaOverlay(true)
            }
            localRenderer = renderer
            localVideoTrack?.let { runCatching { it.addSink(renderer) } }
        }
    }

    fun attachRemoteRenderer(renderer: SurfaceViewRenderer) {
        if (isReleased) return
        if (remoteRenderer !== renderer) {
            runCatching {
                renderer.init(eglBase.eglBaseContext, null)
                renderer.setMirror(false)
                renderer.setEnableHardwareScaler(true)
            }
            remoteRenderer = renderer
            remoteVideoTrack?.let { runCatching { it.addSink(renderer) } }
        }
    }

    fun createOffer(onOfferCreated: (String) -> Unit) {
        val pc = peerConnection ?: return
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (enableVideo) "true" else "false"))
        }
        pc.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(desc: SessionDescription) {
                pc.setLocalDescription(SimpleSdpObserver(), desc)
                onOfferCreated(desc.description)
            }
        }, constraints)
    }

    fun acceptRemoteOfferAndCreateAnswer(offerSdp: String, onAnswerCreated: (String) -> Unit) {
        val pc = peerConnection ?: return
        val offer = SessionDescription(SessionDescription.Type.OFFER, offerSdp)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                remoteDescriptionSet = true
                flushPendingRemoteCandidates()
                val constraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (enableVideo) "true" else "false"))
                }
                pc.createAnswer(object : SimpleSdpObserver() {
                    override fun onCreateSuccess(desc: SessionDescription) {
                        pc.setLocalDescription(SimpleSdpObserver(), desc)
                        onAnswerCreated(desc.description)
                    }
                }, constraints)
            }
        }, offer)
    }

    fun applyRemoteAnswer(answerSdp: String) {
        if (remoteDescriptionSet || answerSdp.isBlank()) return
        val pc = peerConnection ?: return
        val answer = SessionDescription(SessionDescription.Type.ANSWER, answerSdp)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                remoteDescriptionSet = true
                flushPendingRemoteCandidates()
            }
        }, answer)
    }

    fun addRemoteIceCandidate(id: String, sdpMid: String, sdpMLineIndex: Int, sdpCandidate: String) {
        if (!addedCandidateKeys.add(id)) return
        val candidate = IceCandidate(sdpMid, sdpMLineIndex, sdpCandidate)
        if (remoteDescriptionSet) {
            runCatching { peerConnection?.addIceCandidate(candidate) }
        } else {
            pendingRemoteCandidates.add(candidate)
        }
    }

    private fun flushPendingRemoteCandidates() {
        val pc = peerConnection ?: return
        pendingRemoteCandidates.forEach { runCatching { pc.addIceCandidate(it) } }
        pendingRemoteCandidates.clear()
    }

    fun setMicMuted(muted: Boolean) {
        runCatching { localAudioTrack?.setEnabled(!muted) }
    }

    fun setVideoEnabled(enabled: Boolean) {
        runCatching { localVideoTrack?.setEnabled(enabled) }
    }

    fun switchCamera() {
        runCatching { videoCapturer?.switchCamera(null) }
    }

    fun release() {
        if (isReleased) return
        isReleased = true
        runCatching { localRenderer?.let { localVideoTrack?.removeSink(it) } }
        runCatching { remoteRenderer?.let { remoteVideoTrack?.removeSink(it) } }
        runCatching { localRenderer?.release() }
        runCatching { remoteRenderer?.release() }
        runCatching { videoCapturer?.stopCapture() }
        runCatching { videoCapturer?.dispose() }
        runCatching { surfaceTextureHelper?.dispose() }
        runCatching { localVideoTrack?.dispose() }
        runCatching { videoSource?.dispose() }
        runCatching { localAudioTrack?.dispose() }
        runCatching { audioSource?.dispose() }
        runCatching { peerConnection?.close() }
        runCatching { peerConnection?.dispose() }
        runCatching { factory?.dispose() }
        runCatching { eglBase.release() }
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        runCatching {
            @Suppress("DEPRECATION")
            audioManager?.isSpeakerphoneOn = false
            audioManager?.mode = AudioManager.MODE_NORMAL
        }
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) {
            Log.w(TAG, "SDP create failure: $error")
        }
        override fun onSetFailure(error: String?) {
            Log.w(TAG, "SDP set failure: $error")
        }
    }

    private companion object {
        const val TAG = "WebRtcCallManager"
    }
}
