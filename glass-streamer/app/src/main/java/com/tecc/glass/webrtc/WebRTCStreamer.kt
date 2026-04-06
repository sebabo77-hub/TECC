package com.tecc.glass.webrtc

import android.content.Context
import org.json.JSONObject
import org.webrtc.*

/**
 * Manages WebRTC peer connections for streaming Google Glass camera to viewers.
 * Supports multiple simultaneous viewers (one PeerConnection per viewer).
 */
class WebRTCStreamer(
    private val context: Context,
    private val eglBase: EglBase,
    private val localSurfaceView: SurfaceViewRenderer,
    private val signalingClient: SignalingClient,
    private val onStatusChange: (String) -> Unit
) {
    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var localAudioTrack: AudioTrack? = null
    private var localVideoTrack: VideoTrack? = null
    private var videoCapturer: VideoCapturer? = null
    private val peerConnections = mutableMapOf<String, PeerConnection>()

    private val iceServers = listOf(
        PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer()
    )

    fun initialize() {
        val initOptions = PeerConnectionFactory.InitializationOptions.builder(context)
            .setEnableInternalTracer(false)
            .createInitializationOptions()
        PeerConnectionFactory.initialize(initOptions)

        val encoderFactory = DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true)
        val decoderFactory = DefaultVideoDecoderFactory(eglBase.eglBaseContext)

        peerConnectionFactory = PeerConnectionFactory.builder()
            .setVideoEncoderFactory(encoderFactory)
            .setVideoDecoderFactory(decoderFactory)
            .createPeerConnectionFactory()

        setupLocalMedia()
    }

    private fun setupLocalMedia() {
        val factory = peerConnectionFactory ?: return

        // Video
        videoCapturer = createCameraCapturer()
        val surfaceTextureHelper = SurfaceTextureHelper.create("CaptureThread", eglBase.eglBaseContext)
        val videoSource = factory.createVideoSource(false)
        videoCapturer?.initialize(surfaceTextureHelper, context, videoSource.capturerObserver)
        videoCapturer?.startCapture(1280, 720, 30)

        localVideoTrack = factory.createVideoTrack("GLASS_VIDEO", videoSource)
        localVideoTrack?.addSink(localSurfaceView)

        // Audio
        val audioSource = factory.createAudioSource(MediaConstraints())
        localAudioTrack = factory.createAudioTrack("GLASS_AUDIO", audioSource)

        onStatusChange("Kamera gotowa – czekam na widzów")
    }

    private fun createCameraCapturer(): VideoCapturer? {
        val enumerator = Camera2Enumerator(context)
        // Prefer back camera on Glass (it's the main camera)
        val deviceNames = enumerator.deviceNames
        for (name in deviceNames) {
            if (!enumerator.isFrontFacing(name)) {
                if (enumerator.isBackFacing(name)) {
                    return enumerator.createCapturer(name, null)
                }
            }
        }
        // Fallback to any camera
        return deviceNames.firstOrNull()?.let { enumerator.createCapturer(it, null) }
    }

    /**
     * Called when a new viewer connects – create offer and send it.
     */
    fun createOfferForViewer(viewerId: String) {
        val factory = peerConnectionFactory ?: return

        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }

        val observer = object : PeerConnection.Observer {
            override fun onIceCandidate(candidate: IceCandidate) {
                val json = JSONObject().apply {
                    put("sdpMid", candidate.sdpMid)
                    put("sdpMLineIndex", candidate.sdpMLineIndex)
                    put("candidate", candidate.sdp)
                }
                signalingClient.sendIceCandidate(viewerId, json)
            }

            override fun onConnectionChange(newState: PeerConnection.PeerConnectionState) {
                when (newState) {
                    PeerConnection.PeerConnectionState.CONNECTED ->
                        onStatusChange("Strumieniuję do: $viewerId")
                    PeerConnection.PeerConnectionState.DISCONNECTED,
                    PeerConnection.PeerConnectionState.FAILED -> {
                        peerConnections.remove(viewerId)?.close()
                        onStatusChange("Widz rozłączony ($viewerId)")
                    }
                    else -> {}
                }
            }

            override fun onSignalingChange(state: PeerConnection.SignalingState?) {}
            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {}
            override fun onIceConnectionReceivingChange(p0: Boolean) {}
            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {}
            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}
            override fun onAddStream(stream: MediaStream?) {}
            override fun onRemoveStream(stream: MediaStream?) {}
            override fun onDataChannel(channel: DataChannel?) {}
            override fun onRenegotiationNeeded() {}
            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {}
        }

        val pc = factory.createPeerConnection(rtcConfig, observer) ?: return
        peerConnections[viewerId] = pc

        // Add local tracks to the connection
        val streamId = "TECC_GLASS_STREAM"
        localVideoTrack?.let { pc.addTrack(it, listOf(streamId)) }
        localAudioTrack?.let { pc.addTrack(it, listOf(streamId)) }

        // Create and send offer
        val sdpConstraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "false"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
        }

        pc.createOffer(object : SdpObserver {
            override fun onCreateSuccess(sdp: SessionDescription) {
                pc.setLocalDescription(object : SdpObserver {
                    override fun onSetSuccess() {
                        signalingClient.sendOffer(viewerId, sdp.description)
                    }
                    override fun onSetFailure(error: String?) {
                        onStatusChange("Błąd SDP: $error")
                    }
                    override fun onCreateSuccess(p0: SessionDescription?) {}
                    override fun onCreateFailure(p0: String?) {}
                }, sdp)
            }
            override fun onCreateFailure(error: String?) {
                onStatusChange("Błąd tworzenia oferty: $error")
            }
            override fun onSetSuccess() {}
            override fun onSetFailure(error: String?) {}
        }, sdpConstraints)
    }

    fun handleAnswer(viewerId: String, sdpString: String) {
        val pc = peerConnections[viewerId] ?: return
        val sdp = SessionDescription(SessionDescription.Type.ANSWER, sdpString)
        pc.setRemoteDescription(object : SdpObserver {
            override fun onSetSuccess() {}
            override fun onSetFailure(error: String?) {
                onStatusChange("Błąd ustawiania odpowiedzi: $error")
            }
            override fun onCreateSuccess(p0: SessionDescription?) {}
            override fun onCreateFailure(p0: String?) {}
        }, sdp)
    }

    fun handleRemoteIceCandidate(senderId: String, candidateJson: JSONObject) {
        val pc = peerConnections[senderId] ?: return
        val candidate = IceCandidate(
            candidateJson.getString("sdpMid"),
            candidateJson.getInt("sdpMLineIndex"),
            candidateJson.getString("candidate")
        )
        pc.addIceCandidate(candidate)
    }

    fun release() {
        videoCapturer?.stopCapture()
        videoCapturer?.dispose()
        localVideoTrack?.dispose()
        localAudioTrack?.dispose()
        peerConnections.values.forEach { it.close() }
        peerConnections.clear()
        peerConnectionFactory?.dispose()
    }
}
