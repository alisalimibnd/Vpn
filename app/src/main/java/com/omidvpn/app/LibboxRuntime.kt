package com.omidvpn.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.core.app.NotificationCompat
import java.lang.reflect.Proxy
import java.io.File

/**
 * Experimental libbox bridge. Uses Java proxies for the broad platform interface so unsupported
 * optional platform callbacks remain explicit defaults. Only TUN creation and socket protection
 * are implemented; this adapter still requires device validation.
 */
internal class LibboxRuntime(private val vpn: OmidVpnService) {
    companion object {
        private const val TAG = "OmidLibbox"
    }

    private var commandServer: Any? = null
    private var tunDescriptor: ParcelFileDescriptor? = null

    fun start(config: String) {
        setupLibbox()
        val platformType = Class.forName("io.nekohasekai.libbox.PlatformInterface")
        val handlerType = Class.forName("io.nekohasekai.libbox.CommandServerHandler")
        val platform = Proxy.newProxyInstance(platformType.classLoader, arrayOf(platformType)) { _, method, args ->
            when (method.name) {
                "usePlatformAutoDetectInterfaceControl" -> true
                "autoDetectInterfaceControl" -> {
                    val fd = (args?.getOrNull(0) as? Number)?.toInt() ?: -1
                    if (fd >= 0 && !vpn.protect(fd)) error("Unable to protect libbox socket")
                    null
                }
                "openTun" -> establishTun()
                "underNetworkExtension", "includeAllNetworks", "usePlatformShell", "usePlatformBridge" -> false
                "readWIFIState", "localDNSTransport", "lookupUser", "lookupSFTPServer", "readSystemSSHHostKey", "createBridge", "openShellSession" -> null
                "clearDNSCache", "registerMyInterface", "closeDefaultInterfaceMonitor", "closeNeighborMonitor", "cancelNotification" -> null
                "startDefaultInterfaceMonitor", "startNeighborMonitor" -> null
                "checkPlatformShell" -> null
                "getInterfaces" -> emptyIteratorProxy(method.returnType)
                "findConnectionOwner" -> throw UnsupportedOperationException("Process-owner lookup is not enabled")
                "tailscaleHostname" -> ""
                "sendNotification" -> null
                else -> defaultValue(method.returnType)
            }
        }
        val handler = Proxy.newProxyInstance(handlerType.classLoader, arrayOf(handlerType)) { _, method, _ ->
            when (method.name) {
                "serviceStop" -> { stopEngine(); null }
                "serviceReload" -> null
                "getSystemProxyStatus" -> null
                "setSystemProxyEnabled", "triggerNativeCrash", "writeDebugMessage", "connectSSHAgent" -> defaultValue(method.returnType)
                else -> defaultValue(method.returnType)
            }
        }
        val serverClass = Class.forName("io.nekohasekai.libbox.CommandServer")
        val ctor = serverClass.constructors.firstOrNull { it.parameterTypes.size == 2 }
            ?: error("libbox CommandServer constructor not found")
        val server = ctor.newInstance(handler, platform)
        commandServer = server
        serverClass.getMethod("start").invoke(server)
        val overrideClass = Class.forName("io.nekohasekai.libbox.OverrideOptions")
        val override = overrideClass.getConstructor().newInstance()
        serverClass.getMethod("startOrReloadService", String::class.java, overrideClass).invoke(server, config, override)
    }

    fun stopEngine() {
        runCatching {
            commandServer?.javaClass?.getMethod("closeService")?.invoke(commandServer)
        }.onFailure { Log.w(TAG, "closeService failed", it) }
        runCatching {
            commandServer?.javaClass?.getMethod("close")?.invoke(commandServer)
        }.onFailure { Log.w(TAG, "CommandServer close failed", it) }
        commandServer = null
        tunDescriptor?.close()
        tunDescriptor = null
    }

    private fun setupLibbox() {
        val optionsClass = Class.forName("io.nekohasekai.libbox.SetupOptions")
        val options = optionsClass.getConstructor().newInstance()
        val base = vpn.filesDir
        val working = File(vpn.getExternalFilesDir(null) ?: vpn.filesDir, "libbox-working").apply { mkdirs() }
        val temp = vpn.cacheDir
        setOption(options, "basePath", base.absolutePath)
        setOption(options, "workingPath", working.absolutePath)
        setOption(options, "tempPath", temp.absolutePath)
        setOption(options, "appVersion", BuildConfig.VERSION_CODE.toString())
        setOption(options, "appMarketingVersion", BuildConfig.VERSION_NAME)
        setOption(options, "logMaxLines", 1000)
        setOption(options, "debug", BuildConfig.DEBUG)
        setOption(options, "crashReportSource", "OmidVPN")
        Class.forName("io.nekohasekai.libbox.Libbox").getMethod("setup", optionsClass).invoke(null, options)
    }

    private fun setOption(target: Any, property: String, value: Any) {
        val setter = target.javaClass.methods.firstOrNull {
            it.name.equals("set" + property.replaceFirstChar { it.uppercase() }, true) && it.parameterTypes.size == 1
        } ?: error("libbox setup option setter not found: $property")
        setter.invoke(target, value)
    }

    private fun establishTun(): Int {
        val builder = vpn.Builder().setSession("OmidVPN").setMtu(1400)
        builder.addAddress("172.19.0.1", 30)
        builder.addAddress("fdfe:dcba:9876::1", 126)
        builder.addRoute("0.0.0.0", 0)
        builder.addRoute("::", 0)
        builder.addDnsServer("1.1.1.1")
        builder.addDnsServer("2606:4700:4700::1111")
        val pfd = builder.establish() ?: error("Android failed to establish TUN")
        tunDescriptor?.close()
        tunDescriptor = pfd
        return pfd.fd
    }

    private fun emptyIteratorProxy(type: Class<*>): Any {
        return Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, _ ->
            when (method.name) {
                "hasNext" -> false
                "next" -> null
                else -> defaultValue(method.returnType)
            }
        }
    }

    private fun defaultValue(type: Class<*>): Any? = when {
        type == java.lang.Boolean.TYPE -> false
        type == java.lang.Integer.TYPE -> 0
        type == java.lang.Long.TYPE -> 0L
        type == java.lang.Float.TYPE -> 0f
        type == java.lang.Double.TYPE -> 0.0
        type == java.lang.Short.TYPE -> 0.toShort()
        type == java.lang.Byte.TYPE -> 0.toByte()
        type == java.lang.Character.TYPE -> 0.toChar()
        else -> null
    }
}
