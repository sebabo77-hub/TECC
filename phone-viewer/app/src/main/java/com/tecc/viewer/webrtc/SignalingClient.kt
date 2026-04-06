package com.tecc.viewer.webrtc

import io.socket.client.IO
import io.socket.client.Socket
import org.json.JSONObject
import java.net.URISyntaxException

/**
 * Handles Socket.io signaling for the Phone Viewer.
 * Phone connects as "viewer".
 */
class SignalingClient(
    private val serverUrl: String,
    private val roomId: String,
    private val listener: SignalingListener
) {
    private var socket: Socket? = null
    var mySocketId: String? = null

    interface SignalingListener {
        fun onStreamerAvailable(streamerId: String)
        fun onWaitingForStreamer()
        fun onOfferReceived(streamerId: String, sdp: String)
        fun onIceCandidateReceived(senderId: String, candidate: JSONObject)
        fun onStreamerDisconnected()
        fun onConnected()
        fun onError(message: String)
    }

    fun connect() {
        try {
            val options = IO.Options.builder()
                .setReconnection(true)
                .setReconnectionAttempts(10)
                .build()

            socket = IO.socket(serverUrl, options)
            setupListeners()
            socket?.connect()
        } catch (e: URISyntaxException) {
            listener.onError("Nieprawidłowy URL: ${e.message}")
        }
    }

    private fun setupListeners() {
        socket?.on(Socket.EVENT_CONNECT) {
            mySocketId = socket?.id()
            // Join room as viewer
            val data = JSONObject().apply { put("roomId", roomId) }
            socket?.emit("join-as-viewer", data)
            listener.onConnected()
        }

        socket?.on("streamer-available") { args ->
            val data = args[0] as JSONObject
            listener.onStreamerAvailable(data.getString("streamerId"))
        }

        socket?.on("waiting-for-streamer") {
            listener.onWaitingForStreamer()
        }

        socket?.on("offer") { args ->
            val data = args[0] as JSONObject
            listener.onOfferReceived(
                senderId = data.getString("senderId"),
                sdp = data.getString("sdp")
            )
        }

        socket?.on("ice-candidate") { args ->
            val data = args[0] as JSONObject
            listener.onIceCandidateReceived(
                senderId = data.getString("senderId"),
                candidate = data.getJSONObject("candidate")
            )
        }

        socket?.on("streamer-disconnected") {
            listener.onStreamerDisconnected()
        }

        socket?.on(Socket.EVENT_DISCONNECT) {
            listener.onError("Utracono połączenie z serwerem")
        }

        socket?.on(Socket.EVENT_CONNECT_ERROR) { args ->
            listener.onError("Błąd: ${args.firstOrNull()}")
        }
    }

    fun sendAnswer(targetId: String, sdp: String) {
        val data = JSONObject().apply {
            put("targetId", targetId)
            put("sdp", sdp)
        }
        socket?.emit("answer", data)
    }

    fun sendIceCandidate(targetId: String, candidate: JSONObject) {
        val data = JSONObject().apply {
            put("targetId", targetId)
            put("candidate", candidate)
        }
        socket?.emit("ice-candidate", data)
    }

    fun notifyReadyForStream(streamerId: String) {
        val data = JSONObject().apply {
            put("streamerId", streamerId)
            put("viewerId", mySocketId)
        }
        socket?.emit("viewer-ready", data)
    }

    fun disconnect() {
        socket?.disconnect()
        socket = null
    }
}
