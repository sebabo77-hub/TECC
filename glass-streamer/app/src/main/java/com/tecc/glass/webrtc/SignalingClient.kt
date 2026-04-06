package com.tecc.glass.webrtc

import io.socket.client.IO
import io.socket.client.Socket
import org.json.JSONObject
import java.net.URISyntaxException

/**
 * Handles Socket.io signaling communication with the TECC server.
 * Google Glass connects as "streamer".
 */
class SignalingClient(
    private val serverUrl: String,
    private val roomId: String,
    private val listener: SignalingListener
) {
    private var socket: Socket? = null

    interface SignalingListener {
        fun onViewerJoined(viewerId: String)
        fun onAnswerReceived(viewerId: String, sdp: String)
        fun onIceCandidateReceived(senderId: String, candidate: JSONObject)
        fun onViewerDisconnected(viewerId: String)
        fun onConnected()
        fun onError(message: String)
    }

    fun connect() {
        try {
            val options = IO.Options.builder()
                .setReconnection(true)
                .setReconnectionAttempts(5)
                .build()

            socket = IO.socket(serverUrl, options)
            setupListeners()
            socket?.connect()
        } catch (e: URISyntaxException) {
            listener.onError("Nieprawidłowy adres serwera: ${e.message}")
        }
    }

    private fun setupListeners() {
        socket?.on(Socket.EVENT_CONNECT) {
            // Register as streamer for this room
            val data = JSONObject().apply {
                put("roomId", roomId)
            }
            socket?.emit("join-as-streamer", data)
            listener.onConnected()
        }

        socket?.on("streamer-joined") {
            // Another viewer is present – will receive offer request
        }

        // A viewer connected and wants a stream
        socket?.on("viewer-ready") { args ->
            val data = args[0] as JSONObject
            val viewerId = data.getString("viewerId")
            listener.onViewerJoined(viewerId)
        }

        // Phone sent back an SDP answer
        socket?.on("answer") { args ->
            val data = args[0] as JSONObject
            val senderId = data.getString("senderId")
            val sdp = data.getString("sdp")
            listener.onAnswerReceived(senderId, sdp)
        }

        // ICE candidates from phone
        socket?.on("ice-candidate") { args ->
            val data = args[0] as JSONObject
            val senderId = data.getString("senderId")
            val candidate = data.getJSONObject("candidate")
            listener.onIceCandidateReceived(senderId, candidate)
        }

        socket?.on(Socket.EVENT_DISCONNECT) {
            listener.onError("Rozłączono z serwerem")
        }

        socket?.on(Socket.EVENT_CONNECT_ERROR) { args ->
            listener.onError("Błąd połączenia: ${args.firstOrNull()}")
        }
    }

    fun sendOffer(targetId: String, sdp: String) {
        val data = JSONObject().apply {
            put("targetId", targetId)
            put("sdp", sdp)
        }
        socket?.emit("offer", data)
    }

    fun sendIceCandidate(targetId: String, candidate: JSONObject) {
        val data = JSONObject().apply {
            put("targetId", targetId)
            put("candidate", candidate)
        }
        socket?.emit("ice-candidate", data)
    }

    fun disconnect() {
        socket?.disconnect()
        socket = null
    }
}
