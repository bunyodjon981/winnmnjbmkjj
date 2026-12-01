package com.example.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.ReklamasizApp
import com.example.data.db.BlockedEventEntity
import com.example.domain.FilterConfig
import com.example.domain.FilterDecision
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

class AdBlockVpnService : VpnService() {

    companion object {
        private const val TAG = "AdBlockVpnService"
        const val ACTION_START = "com.example.vpn.ACTION_START"
        const val ACTION_STOP = "com.example.vpn.ACTION_STOP"
        const val EXTRA_USER_INITIATED = "extra_user_initiated"

        private const val CHANNEL_ID = "reklamasiz_vpn_channel"
        private const val NOTIFICATION_ID = 1001
        private const val VIRTUAL_VPN_IP = "10.111.222.1"
        private const val VIRTUAL_DNS_IP = "10.111.222.2"

        fun start(context: Context, userInitiated: Boolean = true) {
            val intent = Intent(context, AdBlockVpnService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_USER_INITIATED, userInitiated)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, AdBlockVpnService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tunInterface: ParcelFileDescriptor? = null
    private var tunJob: Job? = null
    private var tunOutStream: FileOutputStream? = null
    private val writeLock = Any()

    @Volatile
    private var upstreamDnsIp: String = "1.1.1.1"

    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private val app by lazy { application as ReklamasizApp }
    private val dao by lazy { app.database.adBlockDao() }
    private val engine by lazy { app.adBlockEngine }
    private val settingsRepo by lazy { app.settingsRepository }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        observeSettingsAndRules()
        registerConnectivityMonitor()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            serviceScope.launch { settingsRepo.setProtectionDesired(false) }
            stopTunnelAndSelf()
            return START_NOT_STICKY
        }

        startAsForeground()
        serviceScope.launch { settingsRepo.setProtectionDesired(true) }
        ensureTunnelRunning()
        return START_STICKY
    }

    override fun onRevoke() {
        super.onRevoke()
        serviceScope.launch { settingsRepo.setProtectionDesired(false) }
        stopTunnelAndSelf()
    }

    override fun onDestroy() {
        unregisterConnectivityMonitor()
        closeTunnel()
        serviceScope.cancel()
        AdBlockVpnState.setRunning(false)
        super.onDestroy()
    }

    private fun startAsForeground() {
        val notification = buildNotification()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
    }

    private fun observeSettingsAndRules() {
        serviceScope.launch {
            settingsRepo.settingsFlow.collectLatest { settings ->
                upstreamDnsIp = settings.upstreamDns
                engine.updateConfig(
                    FilterConfig(
                        blockAppAds = settings.blockAppAds,
                        blockWebAds = settings.blockWebAds,
                        blockTrackers = settings.blockTrackers
                    )
                )
            }
        }
        serviceScope.launch {
            dao.observeAllRules().collectLatest { rules ->
                engine.updateRules(rules)
            }
        }
    }

    private fun ensureTunnelRunning() {
        if (tunJob?.isActive == true && tunInterface != null) {
            AdBlockVpnState.setRunning(true)
            return
        }

        try {
            val builder = Builder()
                .setSession(getString(R.string.app_name))
                .setMtu(1500)
                .addAddress(VIRTUAL_VPN_IP, 32)
                // Route ONLY the virtual DNS server through TUN so all non-DNS HTTPS/HTTP traffic runs natively at full speed
                .addRoute(VIRTUAL_DNS_IP, 32)
                .addDnsServer(VIRTUAL_DNS_IP)

            try {
                builder.addDisallowedApplication(packageName)
            } catch (_: PackageManager.NameNotFoundException) {
                // Ignore
            }

            val pfd = builder.establish()
            if (pfd == null) {
                AdBlockVpnState.setError("VPN ruxsati berilmagan yoki tizim tomonidan rad etildi.")
                stopTunnelAndSelf()
                return
            }

            tunInterface = pfd
            tunOutStream = FileOutputStream(pfd.fileDescriptor)
            AdBlockVpnState.setRunning(true)
            updateNotification()

            tunJob = serviceScope.launch {
                runDnsLoop(pfd)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to establish VPN tunnel", e)
            AdBlockVpnState.setError("Tunnelni ishga tushirishda xatolik: ${e.localizedMessage}")
            stopTunnelAndSelf()
        }
    }

    private suspend fun runDnsLoop(pfd: ParcelFileDescriptor) {
        val input = FileInputStream(pfd.fileDescriptor)
        val buffer = ByteArray(32767)

        try {
            while (serviceScope.isActive && tunInterface != null) {
                val readBytes = input.read(buffer)
                if (readBytes < 0) break
                if (readBytes == 0) continue

                val query = DnsPacketCodec.parseIpv4UdpDnsQuery(buffer, readBytes) ?: continue
                AdBlockVpnState.recordInspectedQuery()

                when (val decision = engine.evaluateDomain(query.domain)) {
                    is FilterDecision.Blocked -> {
                        val blockedPacket = DnsPacketCodec.buildBlockedDnsResponsePacket(query)
                        writeTunPacket(blockedPacket)
                        AdBlockVpnState.recordBlocked(decision.domain)
                        updateNotification()

                        serviceScope.launch {
                            dao.insertBlockedEvent(
                                BlockedEventEntity(
                                    domain = decision.domain,
                                    category = decision.category.labelUz,
                                    queryType = query.queryTypeLabel,
                                    timestamp = System.currentTimeMillis(),
                                    estimatedSavedBytes = estimateSavedBytes(decision.category.name)
                                )
                            )
                        }
                    }

                    is FilterDecision.Allowed -> {
                        serviceScope.launch {
                            forwardDnsQuery(query)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            if (serviceScope.isActive) {
                Log.w(TAG, "DNS loop ended: ${e.message}")
            }
        } finally {
            try {
                input.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun forwardDnsQuery(query: DnsPacketCodec.ParsedDnsQuery) {
        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket()
            protect(socket)
            socket.soTimeout = 4000

            val dnsAddr = InetAddress.getByName(upstreamDnsIp)
            val outPacket = DatagramPacket(query.dnsPayload, query.dnsPayload.size, dnsAddr, 53)
            socket.send(outPacket)

            val respBuffer = ByteArray(4096)
            val inPacket = DatagramPacket(respBuffer, respBuffer.size)
            socket.receive(inPacket)

            if (inPacket.length >= 12) {
                val wrapped = DnsPacketCodec.wrapDnsResponsePacket(query, respBuffer, inPacket.length)
                writeTunPacket(wrapped)
            }
        } catch (_: Exception) {
            // Network unreachable or DNS timeout; silently drop so client retries cleanly when online
        } finally {
            try {
                socket?.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun writeTunPacket(packet: ByteArray) {
        synchronized(writeLock) {
            try {
                tunOutStream?.write(packet)
            } catch (_: Exception) {
            }
        }
    }

    private fun estimateSavedBytes(categoryName: String): Long = when (categoryName) {
        "APP_AD" -> 86_400L
        "WEB_AD" -> 64_200L
        "TRACKER" -> 18_500L
        else -> 42_000L
    }

    private fun closeTunnel() {
        tunJob?.cancel()
        tunJob = null
        synchronized(writeLock) {
            try {
                tunOutStream?.close()
            } catch (_: Exception) {
            }
            tunOutStream = null
        }
        try {
            tunInterface?.close()
        } catch (_: Exception) {
        }
        tunInterface = null
    }

    private fun stopTunnelAndSelf() {
        closeTunnel()
        AdBlockVpnState.setRunning(false)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun registerConnectivityMonitor() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        updateInitialConnectivity(cm)

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                updateInitialConnectivity(cm)
                updateNotification()
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                updateInitialConnectivity(cm)
                updateNotification()
            }

            override fun onLost(network: Network) {
                updateInitialConnectivity(cm)
                updateNotification()
            }
        }
        networkCallback = callback
        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, callback)
        } catch (_: Exception) {
        }
    }

    private fun updateInitialConnectivity(cm: ConnectivityManager) {
        val activeNetwork = cm.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val transport = when {
            !hasInternet -> NetworkTransportType.NONE
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkTransportType.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkTransportType.CELLULAR
            else -> NetworkTransportType.OTHER
        }
        AdBlockVpnState.setConnectivity(hasInternet, transport)
    }

    private fun unregisterConnectivityMonitor() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        networkCallback?.let {
            try {
                cm.unregisterNetworkCallback(it)
            } catch (_: Exception) {
            }
        }
        networkCallback = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_desc)
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun updateNotification() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, AdBlockVpnService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val runtime = AdBlockVpnState.state.value
        val title = if (runtime.hasInternet) {
            getString(R.string.notif_title_active)
        } else {
            getString(R.string.notif_title_waiting)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield_notif)
            .setContentTitle(title)
            .setContentText(getString(R.string.notif_text_format, runtime.sessionBlockedCount))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, getString(R.string.notif_action_stop), stopIntent)
            .build()
    }
}
