package com.seventeenpi.feature.protection.vpn

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.seventeenpi.MainActivity
import com.seventeenpi.R
import com.seventeenpi.container
import com.seventeenpi.core.common.Notifications
import com.seventeenpi.data.db.EventSource
import com.seventeenpi.engine.ProtectionLevel
import com.seventeenpi.engine.dns.DnsFilter
import com.seventeenpi.engine.dns.DnsMessage
import com.seventeenpi.engine.dns.DnsQuery
import com.seventeenpi.engine.dns.DnsVerdict
import com.seventeenpi.engine.dns.Ipv4UdpPacket
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference

/**
 * Module A — Website Protection.
 *
 * A local-only VPN that captures DNS traffic and nothing else: only the route to a
 * private DNS address is sent through the tunnel, so ordinary app traffic never
 * enters it. Each lookup is checked against the adult-domain list:
 *   - blocked domains get a sinkhole answer (0.0.0.0 / ::)
 *   - search engines are pointed at their Safe Search hosts (if enabled)
 *   - everything else is forwarded unchanged to the selected resolver.
 *
 * No page content is inspected. Domain names are not logged or stored.
 */
class FilterVpnService : VpnService() {

    private var tun: ParcelFileDescriptor? = null
    private var scope: CoroutineScope? = null
    private val filter = AtomicReference<DnsFilter?>(null)
    private val resolver = AtomicReference<UpstreamResolver?>(null)
    // Duplicate-count guard: keyed by a hash of the name, so not even memory holds a list of domains.
    private val lastCounted = ConcurrentHashMap<Int, Long>()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            shutdown()
            stopSelf()
            return START_NOT_STICKY
        }
        startInForeground()
        if (prepare(this) != null) {
            _lastError.value = "VPN permission has not been granted."
            shutdown()
            stopSelf()
            return START_NOT_STICKY
        }
        if (tun == null) startTunnel()
        return START_STICKY
    }

    private fun startInForeground() {
        val stop = PendingIntent.getService(
            this, 1, Intent(this, FilterVpnService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = Notifications.protection(this, getString(R.string.notif_vpn_title), getString(R.string.notif_vpn_text), stop)
        ServiceCompat.startForeground(
            this, Notifications.ID_VPN, n,
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0,
        )
    }

    private fun startTunnel() {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = s
        // Protected time for the dashboard: one minute counted per minute the filter is running.
        s.launch {
            while (isActive) {
                kotlinx.coroutines.delay(60_000)
                if (isRunning.value) runCatching { container.growth.addProtectedMinute() }
            }
        }
        s.launch {
            try {
                // Build the filter before any packet can arrive.
                val initial = container.settings.current()
                filter.set(DnsFilter(container.blocklist.buildMatcher(initial), initial.safeSearch, initial.youtubeRestricted))
                resolver.set(UpstreamResolver(this@FilterVpnService, initial.upstream.servers))

                // Rebuild it whenever relevant settings change.
                launch {
                    container.settings.settings
                        .map { listOf(it.customBlocked, it.customAllowed, it.blockedKeywords, it.safeSearch, it.youtubeRestricted, it.upstream) }
                        .distinctUntilChanged()
                        .collect {
                            val st = container.settings.current()
                            filter.set(DnsFilter(container.blocklist.buildMatcher(st), st.safeSearch, st.youtubeRestricted))
                            resolver.set(UpstreamResolver(this@FilterVpnService, st.upstream.servers))
                        }
                }

                val pfd = Builder()
                    .setSession("17π website protection")
                    .addAddress(VPN_ADDRESS, 32)
                    .addDnsServer(DNS_ADDRESS)
                    .addRoute(DNS_ADDRESS, 32)
                    .addDisallowedApplication(packageName)
                    .setMtu(MTU)
                    .setBlocking(true)
                    .setConfigureIntent(
                        PendingIntent.getActivity(this@FilterVpnService, 0, Intent(this@FilterVpnService, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE),
                    )
                    .apply { if (Build.VERSION.SDK_INT >= 29) setMetered(false) }
                    .establish()
                if (pfd == null) {
                    _lastError.value = "Android did not allow the VPN to start."
                    stopSelf()
                    return@launch
                }
                tun = pfd
                _isRunning.value = true
                _lastError.value = null
                runLoop(pfd, s)
            } catch (e: Exception) {
                Log.w(TAG, "VPN stopped", e)
                _lastError.value = e.message ?: "VPN stopped unexpectedly"
            } finally {
                _isRunning.value = false
            }
        }
    }

    private suspend fun runLoop(pfd: ParcelFileDescriptor, s: CoroutineScope) {
        val input = FileInputStream(pfd.fileDescriptor)
        val output = FileOutputStream(pfd.fileDescriptor)
        val buf = ByteArray(MTU)
        val forwardLimit = Semaphore(MAX_INFLIGHT)

        fun reply(req: Ipv4UdpPacket, dns: ByteArray) {
            val bytes = Ipv4UdpPacket.buildReply(req, dns)
            synchronized(output) { output.write(bytes) }
        }

        while (s.isActive) {
            val n = try { input.read(buf) } catch (e: IOException) { break }
            if (n <= 0) continue
            val pkt = Ipv4UdpPacket.parse(buf, n) ?: continue
            if (pkt.destinationPort != 53) continue
            val query = DnsMessage.parseQuery(pkt.payload) ?: continue
            val f = filter.get()

            when (val verdict = f?.evaluate(query) ?: DnsVerdict.Forward) {
                is DnsVerdict.Block -> {
                    runCatching { reply(pkt, DnsMessage.buildBlockedResponse(query)) }
                    countBlock(verdict.host)
                }
                // At most MAX_INFLIGHT lookups wait for the resolver; beyond that answer SERVFAIL at once,
                // so a flood of DNS queries from any app cannot exhaust memory.
                is DnsVerdict.SafeSearch -> if (!forwardLimit.tryAcquire()) runCatching { reply(pkt, servFail(query)) } else s.launch {
                    try {
                        val addrs = resolver.get()?.resolveSafeTarget(verdict.target).orEmpty()
                        val answer = if (addrs.isNotEmpty()) {
                            DnsMessage.buildResponse(query, ipv4Answers = addrs, ttlSeconds = 300)
                        } else {
                            DnsMessage.buildResponse(query, rcode = RCODE_SERVFAIL) // fail closed
                        }
                        runCatching { reply(pkt, answer) }
                    } finally { forwardLimit.release() }
                }
                DnsVerdict.Forward -> if (!forwardLimit.tryAcquire()) runCatching { reply(pkt, servFail(query)) } else s.launch {
                    try {
                        val answer = resolver.get()?.forward(pkt.payload) ?: servFail(query)
                        runCatching { reply(pkt, answer) }
                    } finally { forwardLimit.release() }
                }
            }
        }
    }

    private fun servFail(q: DnsQuery) = DnsMessage.buildResponse(q, rcode = RCODE_SERVFAIL)

    /** Counts one block per domain per 30 s (apps retry lookups); the domain itself is not stored. */
    private fun countBlock(host: String) {
        val now = System.currentTimeMillis()
        val key = host.lowercase().hashCode()
        val prev = lastCounted[key]
        if (prev != null && now - prev < 30_000) return
        lastCounted[key] = now
        if (lastCounted.size > 512) lastCounted.clear()
        scope?.launch { container.stats.record(EventSource.WEBSITE, ProtectionLevel.BLOCK) }
        com.seventeenpi.core.buddy.BuddyAlerts.blockedTry(this)
    }

    private fun shutdown() {
        runCatching { tun?.close() }
        tun = null
        scope?.cancel()
        scope = null
        _isRunning.value = false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    override fun onRevoke() {
        // The user turned the VPN off in system settings, or another VPN took over.
        _lastError.value = "Website protection was turned off from Android settings or by another VPN app."
        container.appScope.launch { container.settings.setWebsiteProtection(false) }
        com.seventeenpi.core.buddy.BuddyAlerts.send(this, com.seventeenpi.core.buddy.BuddyAlerts.WEBSITE_OFF)
        shutdown()
        stopSelf()
    }

    override fun onDestroy() {
        shutdown()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "17pi.Vpn"
        const val ACTION_START = "com.seventeenpi.vpn.START"
        const val ACTION_STOP = "com.seventeenpi.vpn.STOP"
        private const val VPN_ADDRESS = "10.111.222.2"
        private const val DNS_ADDRESS = "10.111.222.1"
        private const val MTU = 4200
        private const val MAX_INFLIGHT = 32
        private const val RCODE_SERVFAIL = 2

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning
        private val _lastError = MutableStateFlow<String?>(null)
        val lastError: StateFlow<String?> = _lastError

        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context, Intent(context, FilterVpnService::class.java).setAction(ACTION_START),
            )
        }

        fun stop(context: Context) {
            if (!_isRunning.value) return
            context.startService(Intent(context, FilterVpnService::class.java).setAction(ACTION_STOP))
        }
    }
}
