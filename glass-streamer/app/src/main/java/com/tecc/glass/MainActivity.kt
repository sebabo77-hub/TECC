package com.tecc.glass

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.PowerManager
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.tecc.glass.databinding.ActivityMainBinding
import com.tecc.glass.webrtc.SignalingClient
import com.tecc.glass.webrtc.WebRTCStreamer
import org.json.JSONObject
import org.webrtc.EglBase

/**
 * Main Activity for Google Glass TECC Streamer.
 *
 * Configuration:
 *   - SERVER_URL: address of the TECC signaling server
 *   - ROOM_ID: shared room identifier (must match the viewer app)
 */
class MainActivity : AppCompatActivity() {

    companion object {
        private const val SERVER_URL = "http://192.168.1.100:3000"  // Change to your server IP
        private const val ROOM_ID = "tecc-room-1"
        private val REQUIRED_PERMISSIONS = arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO
        )
        private const val PERMISSION_REQUEST_CODE = 1001
    }

    private lateinit var binding: ActivityMainBinding
    private lateinit var eglBase: EglBase
    private var webRTCStreamer: WebRTCStreamer? = null
    private var signalingClient: SignalingClient? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var viewerCount = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Keep screen on while streaming
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        binding.tvRoomId.text = "Pokój: $ROOM_ID"

        eglBase = EglBase.create()
        binding.localSurfaceView.init(eglBase.eglBaseContext, null)
        binding.localSurfaceView.setMirror(false)
        binding.localSurfaceView.setEnableHardwareScaler(true)

        if (hasPermissions()) {
            startStreaming()
        } else {
            ActivityCompat.requestPermissions(this, REQUIRED_PERMISSIONS, PERMISSION_REQUEST_CODE)
        }
    }

    private fun hasPermissions() = REQUIRED_PERMISSIONS.all {
        ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSION_REQUEST_CODE && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
            startStreaming()
        } else {
            updateStatus("Brak uprawnień do kamery/mikrofonu")
        }
    }

    private fun startStreaming() {
        val client = SignalingClient(
            serverUrl = SERVER_URL,
            roomId = ROOM_ID,
            listener = object : SignalingClient.SignalingListener {
                override fun onConnected() {
                    runOnUiThread { updateStatus("Połączono z serwerem – czekam na widzów") }
                }

                override fun onViewerJoined(viewerId: String) {
                    viewerCount++
                    runOnUiThread {
                        updateViewerCount()
                        updateStatus("Nowy widz! Tworzę stream...")
                    }
                    webRTCStreamer?.createOfferForViewer(viewerId)
                }

                override fun onAnswerReceived(viewerId: String, sdp: String) {
                    webRTCStreamer?.handleAnswer(viewerId, sdp)
                }

                override fun onIceCandidateReceived(senderId: String, candidate: JSONObject) {
                    webRTCStreamer?.handleRemoteIceCandidate(senderId, candidate)
                }

                override fun onViewerDisconnected(viewerId: String) {
                    viewerCount = maxOf(0, viewerCount - 1)
                    runOnUiThread { updateViewerCount() }
                }

                override fun onError(message: String) {
                    runOnUiThread { updateStatus("Błąd: $message") }
                }
            }
        )
        signalingClient = client

        val streamer = WebRTCStreamer(
            context = this,
            eglBase = eglBase,
            localSurfaceView = binding.localSurfaceView,
            signalingClient = client,
            onStatusChange = { msg -> runOnUiThread { updateStatus(msg) } }
        )
        webRTCStreamer = streamer
        streamer.initialize()
        client.connect()
    }

    private fun updateStatus(message: String) {
        binding.tvStatus.text = message
    }

    private fun updateViewerCount() {
        binding.tvViewers.text = "Widzowie: $viewerCount"
    }

    override fun onDestroy() {
        signalingClient?.disconnect()
        webRTCStreamer?.release()
        binding.localSurfaceView.release()
        eglBase.release()
        wakeLock?.release()
        super.onDestroy()
    }
}
