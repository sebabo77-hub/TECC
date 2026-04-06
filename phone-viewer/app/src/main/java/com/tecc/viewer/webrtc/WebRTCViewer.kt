package com.tecc.viewer.webrtc

import android.content.Context
import org.json.JSONObject
import org.webrtc.*

/**
 * Manages WebRTC peer connection on the Phone side.
 * Receives video/audio stream from Google Glass and renders it.
 */
class WebRTCViewer(
    private val context: Context,
    private val eglBase: EglBase,
    private val remoteSurfaceView: SurfaceViewRenderer,
    private val signalingClient: SignalingClient,
    private val onStatusChange: (String) -> Unit,
    private val onQualityChange: (String) -> Unit
) {
    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var currentStreamerId: String? = null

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
    }

    fun connectToStreamer(streamerId: String) {
        currentStreamerId = streamerId
        createPeerConnection(streamerId)
        signalingClient.notifyReadyForStream(streamerId)
    }

    private fun createPeerConnection(streamerId: String) {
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
                signalingClient.sendIceCandidate(streamerId, json)
            }

            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                val track = receiver?.track() ?: return
                if (track is VideoTrack) {
                    track.addSink(remoteSurfaceView)
                    onStatusChange("Odbieram stream z Google Glass")
                }
            }

            override fun onConnectionChange(newState: PeerConnection.PeerConnectionState) {
                when (newState) {
                    PeerConnection.PeerConnectionState.CONNECTED -> {
                        onStatusChange("Połączono z Google Glass")
                        onQualityChange("Jakość: HD")
                    }
                    PeerConnection.PeerConnectionState.CONNECTING ->
                        onStatusChange("Łączenie z Glass...")
                    PeerConnection.PeerConnectionState.DISCONNECTED -> {
                        onStatusChange("Glass rozłączony")
                        onQualityChange("")
                    }
                    PeerConnection.PeerConnectionState.FAILED -> {
                        onStatusChange("Błąd połączenia z Glass")
                        onQualityChange("")
                    }
                    else -> {}
                }
            }

            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                when (state) {
                    PeerConnection.IceConnectionState.CHECKING -> onQualityChange("Sprawdzanie ICE...")
                    PeerConnection.IceConnectionState.CONNECTED -> onQualityChange("Jakość: dobra")
                    PeerConnection.IceConnectionState.FAILED -> onStatusChange("ICE nie powiodło się")
                    else -> {}
                }
            }

            override fun onSignalingChange(state: PeerConnection.SignalingState?) {}
            override fun onIceConnectionReceivingChange(p0: Boolean) {}
            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {}
            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}
            override fun onAddStream(stream: MediaStream?) {}
            override fun onRemoveStream(stream: MediaStream?) {}
            override fun onDataChannel(channel: DataChannel?) {}
            override fun onRenegotiationNeeded() {}
        }

        peerConnection = factory.createPeerConnection(rtcConfig, observer)
    }

    /**
     * Handle SDP offer from Google Glass and send answer back.
     */
    fun handleOffer(streamerId: String, sdpString: String) {
        val pc = peerConnection ?: run {
            // Create connection if not yet created
            currentStreamerId = streamerId
            createPeerConnection(streamerId)
            peerConnection!!
        }

        val sdp = SessionDescription(SessionDescription.Type.OFFER, sdpString)
        pc.setRemoteDescription(object : SdpObserver {
            override fun onSetSuccess() {
                // Create answer
                pc.createAnswer(object : SdpObserver {
                    override fun onCreateSuccess(answer: SessionDescription) {
                        pc.setLocalDescription(object : SdpObserver {
                            override fun onSetSuccess() {
                                signalingClient.sendAnswer(streamerId, answer.description)
                            }
                            override fun onSetFailure(error: String?) {
                                onStatusChange("Błąd lokalnego SDP: $error")
                            }
                            override fun onCreateSuccess(p0: SessionDescription?) {}
                            override fun onCreateFailure(p0: String?) {}
                        }, answer)
                    }
                    override fun onCreateFailure(error: String?) {
                        onStatusChange("Błąd tworzenia odpowiedzi: $error")
                    }
                    override fun onSetSuccess() {}
                    override fun onSetFailure(error: String?) {}
                }, MediaConstraints())
            }
            override fun onSetFailure(error: String?) {
                onStatusChange("Błąd zdalnego SDP: $error")
            }
            override fun onCreateSuccess(p0: SessionDescription?) {}
            override fun onCreateFailure(p0: String?) {}
        }, sdp)
    }

    fun handleRemoteIceCandidate(senderId: String, candidateJson: JSONObject) {
        val pc = peerConnection ?: return
        val candidate = IceCandidate(
            candidateJson.getString("sdpMid"),
            candidateJson.getInt("sdpMLineIndex"),
            candidateJson.getString("candidate")
        )
        pc.addIceCandidate(candidate)
    }

    fun release() {
        peerConnection?.close()
        peerConnection = null
        peerConnectionFactory?.dispose()
    }
}
