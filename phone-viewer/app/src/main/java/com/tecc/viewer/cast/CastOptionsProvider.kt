package com.tecc.viewer.cast

import android.content.Context
import com.google.android.gms.cast.framework.CastOptions
import com.google.android.gms.cast.framework.OptionsProvider
import com.google.android.gms.cast.framework.SessionProvider

/**
 * Enables Google Cast support so the stream can be sent to:
 * - Meta Quest (via Meta Horizon mobile app casting)
 * - Chromecast-compatible devices
 * - Any Miracast/screen mirroring target
 *
 * App ID: CC1AD845 = Default Media Receiver (works without Cast Developer registration)
 */
class CastOptionsProvider : OptionsProvider {
    override fun getCastOptions(context: Context): CastOptions {
        return CastOptions.Builder()
            .setReceiverApplicationId("CC1AD845") // Default Cast receiver
            .build()
    }

    override fun getAdditionalSessionProviders(context: Context): List<SessionProvider>? = null
}
