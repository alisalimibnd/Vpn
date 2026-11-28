package com.omidvpn.app

import android.net.VpnService
import android.content.Intent
import android.os.IBinder
import android.util.Log

/**
 * Android VPN service entry point.
 *
 * This scaffold is intentionally not establishing a TUN or reporting a connected state.
 * libbox PlatformInterface and CommandServer lifecycle integration are the next stage.
 */
class OmidVpnService : VpnService() {
    companion object {
        const val ACTION_STOP = "com.omidvpn.app.action.STOP_VPN"
        private const val TAG = "OmidVpnService"
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        Log.i(TAG, "VPN service scaffold started; engine integration is not active yet.")
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = super.onBind(intent)

    override fun onDestroy() {
        Log.i(TAG, "VPN service scaffold stopped.")
        super.onDestroy()
    }
}
