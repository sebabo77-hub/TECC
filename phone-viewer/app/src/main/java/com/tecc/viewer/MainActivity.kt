package com.tecc.viewer

import android.os.Bundle
import android.view.Menu
import android.view.View
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.mediarouter.app.MediaRouteButton
import com.google.android.gms.cast.framework.CastButtonFactory
import com.google.android.gms.cast.framework.CastContext
import com.tecc.viewer.databinding.ActivityMainBinding
import com.tecc.viewer.webrtc.SignalingClient
import com.tecc.viewer.webrtc.WebRTCViewer
import org.json.JSONObject
import org.webrtc.EglBase

/**
 * Phone Viewer Activity
 *
 * Receives live video from Google Glass via WebRTC.
 * The cast button (top-right) allows streaming to Meta Quest via:
 *   1. Meta Horizon mobile app → Cast → select phone screen
 *   2. Or use Android's built-in screen mirroring to Meta Quest
 *
 * To cast to Meta Quest:
 *   - Open Meta Horizon app on this phone
 *   - Tap Cast icon → Cast from phone
 *   - The Glass stream will appear on Meta Quest headset
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var eglBase: EglBase
    private var webRTCViewer: WebRTCViewer? = null
    private var signalingClient: SignalingClient? = null
    private var castContext: CastContext? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setSupportActionBar(binding.toolbar)

        // Initialize Google Cast (for Meta Quest casting)
        try {
            castContext = CastContext.getSharedInstance(this)
        } catch (e: Exception) {
            // Cast not available on this device
        }

        eglBase = EglBase.create()
        binding.remoteSurfaceView.init(eglBase.eglBaseContext, null)
        binding.remoteSurfaceView.setMirror(false)
        binding.remoteSurfaceView.setEnableHardwareScaler(true)

        binding.btnConnect.setOnClickListener {
            val serverHost = binding.etServerUrl.text.toString().trim()
            val roomId = binding.etRoomId.text.toString().trim()
            if (serverHost.isNotEmpty() && roomId.isNotEmpty()) {
                connectToGlass("http://$serverHost", roomId)
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        super.onCreateOptionsMenu(menu)
        menuInflater.inflate(R.menu.main_menu, menu)
        // Add Cast button to toolbar – tap to cast to Meta Quest
        CastButtonFactory.setUpMediaRouteButton(
            applicationContext,
            menu,
            R.id.media_route_menu_item
        )
        return true
    }

    private fun connectToGlass(serverUrl: String, roomId: String) {
        binding.connectPanel.visibility = View.GONE
        updateStatus("Łączenie z serwerem...")

        val client = SignalingClient(
            serverUrl = serverUrl,
            roomId = roomId,
            listener = object : SignalingClient.SignalingListener {

                override fun onConnected() {
                    runOnUiThread { updateStatus("Połączono – czekam na Google Glass...") }
                }

                override fun onStreamerAvailable(streamerId: String) {
                    runOnUiThread { updateStatus("Glass wykryte – inicjuję stream...") }
                    webRTCViewer?.connectToStreamer(streamerId)
                }

                override fun onWaitingForStreamer() {
                    runOnUiThread { updateStatus("Czekam na Google Glass...") }
                }

                override fun onOfferReceived(streamerId: String, sdp: String) {
                    webRTCViewer?.handleOffer(streamerId, sdp)
                }

                override fun onIceCandidateReceived(senderId: String, candidate: JSONObject) {
                    webRTCViewer?.handleRemoteIceCandidate(senderId, candidate)
                }

                override fun onStreamerDisconnected() {
                    runOnUiThread {
                        updateStatus("Google Glass rozłączony")
                        updateQuality("")
                    }
                }

                override fun onError(message: String) {
                    runOnUiThread { updateStatus("Błąd: $message") }
                }
            }
        )
        signalingClient = client

        val viewer = WebRTCViewer(
            context = this,
            eglBase = eglBase,
            remoteSurfaceView = binding.remoteSurfaceView,
            signalingClient = client,
            onStatusChange = { msg -> runOnUiThread { updateStatus(msg) } },
            onQualityChange = { q -> runOnUiThread { updateQuality(q) } }
        )
        webRTCViewer = viewer
        viewer.initialize()
        client.connect()
    }

    private fun updateStatus(msg: String) {
        binding.tvStatus.text = msg
    }

    private fun updateQuality(q: String) {
        binding.tvQuality.text = q
    }

    override fun onDestroy() {
        signalingClient?.disconnect()
        webRTCViewer?.release()
        binding.remoteSurfaceView.release()
        eglBase.release()
        super.onDestroy()
    }
}
