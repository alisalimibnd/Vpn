package com.omidvpn.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import android.net.VpnService

class OmidVpnService : VpnService() {
    companion object {
        const val ACTION_CONNECT = "com.omidvpn.app.action.CONNECT"
        const val ACTION_DISCONNECT = "com.omidvpn.app.action.DISCONNECT"
        const val ACTION_STATUS = "com.omidvpn.app.action.STATUS"
        const val EXTRA_CONFIG = "config"
        const val EXTRA_NODE = "node"
        const val EXTRA_MESSAGE = "message"
        const val EXTRA_CONNECTED = "connected"\n        const val EXTRA_ENGINE_ACTIVE = "engine_active"
        private const val CHANNEL = "omidvpn_tunnel"
        private const val NOTIFICATION_ID = 41
        private const val TAG = "OmidVpnService"
    }

    private var runtime: LibboxRuntime? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISCONNECT -> disconnect()
            ACTION_CONNECT -> {
                val config = intent.getStringExtra(EXTRA_CONFIG)
                val node = intent.getStringExtra(EXTRA_NODE) ?: "server"
                if (config.isNullOrBlank()) {
                    publishStatus(false, "کانفیگ خالی است")
                    stopSelf()
                } else startTunnel(config, node)
            }
        }
        return START_NOT_STICKY
    }

    private fun startTunnel(config: String, node: String) {
        startForeground(NOTIFICATION_ID, notification("در حال اتصال به $node"))
        runCatching {
            val engine = LibboxRuntime(this)
            engine.start(config)
            runtime = engine
            publishStatus(false, "موتور sing-box اجرا شد؛ اتصال تونل تأیید نشده", true)
            updateNotification("موتور اجراست؛ تونل تأیید نشده")
        }.onFailure { error ->
            Log.e(TAG, "libbox start failed", error)
            runtime?.stopEngine()
            runtime = null
            publishStatus(false, "اتصال ناموفق: ${error.message ?: "خطای موتور"}", false)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun disconnect() {
        runCatching { runtime?.stopEngine() }
        runtime = null
        publishStatus(false, "VPN متوقف شد", false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun publishStatus(connected: Boolean, message: String, engineActive: Boolean = false) {
        sendBroadcast(Intent(ACTION_STATUS).setPackage(packageName)
            .putExtra(EXTRA_CONNECTED, connected).putExtra(EXTRA_ENGINE_ACTIVE, engineActive).putExtra(EXTRA_MESSAGE, message))
    }

    private fun notification(text: String): android.app.Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "OmidVPN Tunnel", NotificationManager.IMPORTANCE_LOW))
        }
        val pending = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle("OmidVPN")
            .setContentText(text)
            .setContentIntent(pending)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(text))
    }

    override fun onBind(intent: Intent?): IBinder? = super.onBind(intent)

    override fun onRevoke() {
        disconnect()
        super.onRevoke()
    }

    override fun onDestroy() {
        runtime?.stopEngine()
        runtime = null
        super.onDestroy()
    }
}
