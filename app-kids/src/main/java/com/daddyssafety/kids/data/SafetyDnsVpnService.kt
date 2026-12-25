package com.daddyssafety.kids.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.daddyssafety.core.model.DnsPacketCodec
import com.daddyssafety.kids.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * Transparent, opt-in local DNS VPN web filter ($0, zero paid DNS service).
 *
 * Routes ONLY DNS resolver address `10.8.0.1/32` into the TUN interface so regular app
 * traffic is unaffected and zero TLS interception ever occurs.
 * Always displays a persistent notification with an immediate "Turn Off Filter" action
 * alongside Android's built-in VPN key status bar icon.
 */
class SafetyDnsVpnService : VpnService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tunInterface: ParcelFileDescriptor? = null
    private var workerJob: Job? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopFilter()
            return START_NOT_STICKY
        }

        val allowList = intent?.getStringArrayListExtra(EXTRA_ALLOW_DOMAINS)?.toSet().orEmpty()
        val blockList = intent?.getStringArrayListExtra(EXTRA_BLOCK_DOMAINS)?.toSet().orEmpty()
        updateRules(allowList, blockList)

        startForegroundNotification()
        if (tunInterface == null) {
            startTunnel()
        }
        return START_STICKY
    }

    private fun startForegroundNotification() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Transparent Web Filter",
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
        val stopIntent = Intent(this, SafetyDnsVpnService::class.java).apply { action = ACTION_STOP }
        val stopPending = PendingIntent.getService(
            this,
            201,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield_launcher)
            .setContentTitle("Web Safety Filter Active")
            .setContentText("Filtering DNS domains by family rules. Tap Turn Off to stop anytime.")
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Turn Off", stopPending)
            .build()
        startForeground(NOTIFICATION_ID, notif)
    }

    private fun startTunnel() {
        val pfd = runCatching {
            Builder()
                .setSession("Daddy's Safety DNS Filter")
                .addAddress(TUN_CLIENT_IP, 24)
                .addDnsServer(TUN_DNS_IP)
                .addRoute(TUN_DNS_IP, 32)
                .setBlocking(true)
                .establish()
        }.getOrNull() ?: run {
            stopFilter()
            return
        }

        tunInterface = pfd
        _isRunning.value = true

        workerJob = scope.launch {
            val input = FileInputStream(pfd.fileDescriptor)
            val output = FileOutputStream(pfd.fileDescriptor)
            val buf = ByteArray(2048)
            val upstream = InetAddress.getByName(UPSTREAM_DNS)

            while (isActive) {
                val len = runCatching { input.read(buf) }.getOrDefault(-1)
                if (len <= 0) {
                    if (!isActive) break
                    continue
                }
                val query = DnsPacketCodec.parseIpv4UdpDnsQuery(buf, len) ?: continue
                if (DnsPacketCodec.shouldBlock(query.domain, allowDomains, blockDomains)) {
                    _blockedCount.value = _blockedCount.value + 1
                    val nxResp = DnsPacketCodec.buildNxDomainResponse(buf, query)
                    runCatching { output.write(nxResp) }
                } else {
                    val dnsReq = buf.copyOfRange(query.dnsOffset, query.dnsOffset + query.dnsLength)
                    val dnsResp = forwardDns(dnsReq, upstream)
                    if (dnsResp != null) {
                        val ipResp = DnsPacketCodec.wrapIpv4UdpPacket(
                            srcIp = query.dstIp,
                            dstIp = query.srcIp,
                            srcPort = query.dstPort,
                            dstPort = query.srcPort,
                            payload = dnsResp
                        )
                        runCatching { output.write(ipResp) }
                    }
                }
            }
        }
    }

    private fun forwardDns(dnsQuery: ByteArray, upstream: InetAddress): ByteArray? = runCatching {
        DatagramSocket().use { socket ->
            protect(socket)
            socket.soTimeout = 3000
            socket.send(DatagramPacket(dnsQuery, dnsQuery.size, upstream, 53))
            val respBuf = ByteArray(1500)
            val respPacket = DatagramPacket(respBuf, respBuf.size)
            socket.receive(respPacket)
            respBuf.copyOfRange(0, respPacket.length)
        }
    }.getOrNull()

    private fun stopFilter() {
        _isRunning.value = false
        workerJob?.cancel()
        workerJob = null
        runCatching { tunInterface?.close() }
        tunInterface = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopFilter()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.daddyssafety.kids.action.START_DNS_VPN"
        const val ACTION_STOP = "com.daddyssafety.kids.action.STOP_DNS_VPN"
        const val EXTRA_ALLOW_DOMAINS = "allow_domains"
        const val EXTRA_BLOCK_DOMAINS = "block_domains"
        private const val CHANNEL_ID = "daddys_safety_dns_vpn"
        private const val NOTIFICATION_ID = 4301
        private const val TUN_CLIENT_IP = "10.8.0.2"
        private const val TUN_DNS_IP = "10.8.0.1"
        private const val UPSTREAM_DNS = "1.1.1.1"

        @Volatile
        private var allowDomains: Set<String> = emptySet()
        @Volatile
        private var blockDomains: Set<String> = emptySet()

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning

        private val _blockedCount = MutableStateFlow(0)
        val blockedCount: StateFlow<Int> = _blockedCount

        fun updateRules(allow: Set<String>, block: Set<String>) {
            allowDomains = allow
            blockDomains = block
        }
    }
}
