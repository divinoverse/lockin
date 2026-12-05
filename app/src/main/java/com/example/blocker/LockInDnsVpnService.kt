package com.example.blocker

import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.ServiceCompat
import com.example.app.LockInApplication
import com.example.notifications.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.nio.ByteBuffer

/**
 * Local-only DNS Website Blocker using Android VpnService.
 *
 * Privacy guarantees:
 * - Only intercepts UDP DNS queries routed to virtual local resolver 10.88.0.1/32.
 * - Does NOT tunnel HTTP/HTTPS traffic or send data to any remote VPN server.
 * - Does NOT inspect private page contents or store/log browsing history.
 * - Replies with NXDOMAIN locally for user-blocked domains (exact + subdomains).
 * - Forwards allowed DNS queries via a protected UDP socket to standard DNS (1.1.1.1).
 *
 * Known Android limitations (disclosed clearly in UI):
 * - Android allows only one active VPN at a time; starting another VPN revokes this one.
 * - Private DNS (DNS-over-TLS) or browser DNS-over-HTTPS (DoH) bypasses port-53 DNS.
 */
class LockInDnsVpnService : VpnService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var vpnInterface: ParcelFileDescriptor? = null
    private var packetLoopJob: Job? = null
    private var observerJob: Job? = null

    @Volatile
    private var blockedDomains: Set<String> = emptySet()

    companion object {
        const val ACTION_START = "com.example.blocker.VPN_START"
        const val ACTION_STOP = "com.example.blocker.VPN_STOP"

        private const val VIRTUAL_LOCAL_IP = "10.88.0.2"
        private const val VIRTUAL_DNS_IP = "10.88.0.1"
        private const val UPSTREAM_DNS_IP = "1.1.1.1"
        private const val DNS_PORT = 53

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _blockedQueryCountSession = MutableStateFlow(0)
        val blockedQueryCountSession: StateFlow<Int> = _blockedQueryCountSession.asStateFlow()

        private val _lastError = MutableStateFlow<String?>(null)
        val lastError: StateFlow<String?> = _lastError.asStateFlow()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopVpn(updatePref = true)
            return START_NOT_STICKY
        }

        val container = (application as LockInApplication).container
        val disconnectIntent = PendingIntent.getService(
            this,
            51,
            Intent(this, LockInDnsVpnService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = container.notificationHelper.buildVpnOngoingNotification(
            blockedCount = blockedDomains.size,
            disconnectPendingIntent = disconnectIntent
        )
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceCompat.startForeground(
                    this,
                    NotificationHelper.NOTIF_ID_VPN_ONGOING,
                    notif,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NotificationHelper.NOTIF_ID_VPN_ONGOING, notif)
            }
        }

        if (observerJob == null) {
            observerJob = scope.launch {
                container.repository.enabledWebsites.collect { list ->
                    blockedDomains = list.map { it.domain.lowercase() }.toHashSet()
                    if (_isRunning.value) {
                        val updated = container.notificationHelper.buildVpnOngoingNotification(
                            blockedCount = blockedDomains.size,
                            disconnectPendingIntent = disconnectIntent
                        )
                        val nm = getSystemService(NOTIFICATION_SERVICE) as? android.app.NotificationManager
                        runCatching { nm?.notify(NotificationHelper.NOTIF_ID_VPN_ONGOING, updated) }
                    }
                }
            }
        }

        if (!_isRunning.value) {
            startTunnel()
        }
        return START_STICKY
    }

    private fun startTunnel() {
        _lastError.value = null
        val pfd = runCatching {
            Builder()
                .setSession("LOCKIn Local DNS Shield")
                .addAddress(VIRTUAL_LOCAL_IP, 32)
                .addDnsServer(VIRTUAL_DNS_IP)
                .addRoute(VIRTUAL_DNS_IP, 32)
                .setMtu(1500)
                .apply {
                    runCatching { addDisallowedApplication(packageName) }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        setMetered(false)
                    }
                }
                .establish()
        }.getOrElse { e ->
            _lastError.value = e.message ?: "Unable to establish local VPN interface."
            null
        }

        if (pfd == null) {
            _lastError.value = _lastError.value ?: "VPN permission not granted or another VPN is active."
            stopVpn(updatePref = true)
            return
        }

        vpnInterface = pfd
        _isRunning.value = true
        _blockedQueryCountSession.value = 0

        val container = (application as LockInApplication).container
        scope.launch { container.preferencesManager.setWebsiteBlockingActive(true) }

        packetLoopJob?.cancel()
        packetLoopJob = scope.launch {
            val input = FileInputStream(pfd.fileDescriptor)
            val output = FileOutputStream(pfd.fileDescriptor)
            val buffer = ByteArray(4096)

            while (isActive && _isRunning.value) {
                val len = try {
                    input.read(buffer)
                } catch (_: Exception) {
                    break
                }
                if (len <= 0) continue

                val response = handleIpPacket(buffer, len)
                if (response != null) {
                    try {
                        synchronized(output) {
                            output.write(response)
                        }
                    } catch (_: Exception) {
                        break
                    }
                }
            }
        }
    }

    private fun handleIpPacket(packet: ByteArray, length: Int): ByteArray? {
        if (length < 28) return null
        val version = (packet[0].toInt() ushr 4) and 0x0F
        if (version != 4) return null // IPv4 local virtual DNS only
        val ihl = (packet[0].toInt() and 0x0F) * 4
        if (ihl < 20 || length < ihl + 8) return null
        val protocol = packet[9].toInt() and 0xFF
        if (protocol != 17) return null // UDP only

        val srcPort = ((packet[ihl].toInt() and 0xFF) shl 8) or (packet[ihl + 1].toInt() and 0xFF)
        val dstPort = ((packet[ihl + 2].toInt() and 0xFF) shl 8) or (packet[ihl + 3].toInt() and 0xFF)
        if (dstPort != DNS_PORT) return null

        val dnsOffset = ihl + 8
        val dnsLength = length - dnsOffset
        if (dnsLength < 12) return null

        val dnsQuery = packet.copyOfRange(dnsOffset, length)
        val queriedDomain = extractDomainName(dnsQuery)?.lowercase()

        val dnsResponse = if (queriedDomain != null && isDomainBlocked(queriedDomain)) {
            _blockedQueryCountSession.value = _blockedQueryCountSession.value + 1
            buildNxDomainResponse(dnsQuery)
        } else {
            forwardDnsQuery(dnsQuery) ?: buildServFailResponse(dnsQuery)
        }

        val srcIp = packet.copyOfRange(12, 16)
        val dstIp = packet.copyOfRange(16, 20)
        // Swap src and dst for reply packet
        return buildIpv4UdpPacket(
            srcIp = dstIp,
            dstIp = srcIp,
            srcPort = DNS_PORT,
            dstPort = srcPort,
            payload = dnsResponse
        )
    }

    private fun isDomainBlocked(domain: String): Boolean {
        val current = blockedDomains
        if (current.isEmpty()) return false
        if (current.contains(domain)) return true
        for (blocked in current) {
            if (domain.endsWith(".$blocked")) return true
        }
        return false
    }

    private fun forwardDnsQuery(query: ByteArray): ByteArray? {
        var socket: DatagramSocket? = null
        return try {
            socket = DatagramSocket()
            if (!protect(socket)) return null
            socket.soTimeout = 2500
            val upstream = InetAddress.getByName(UPSTREAM_DNS_IP)
            socket.send(DatagramPacket(query, query.size, upstream, DNS_PORT))
            val respBuf = ByteArray(1500)
            val respPacket = DatagramPacket(respBuf, respBuf.size)
            socket.receive(respPacket)
            respBuf.copyOfRange(0, respPacket.length)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { socket?.close() }
        }
    }

    private fun extractDomainName(dns: ByteArray): String? {
        var index = 12
        val sb = StringBuilder()
        var safety = 0
        while (index < dns.size && safety < 128) {
            val labelLen = dns[index].toInt() and 0xFF
            if (labelLen == 0) break
            if ((labelLen and 0xC0) != 0) break
            index++
            if (index + labelLen > dns.size) return null
            if (sb.isNotEmpty()) sb.append('.')
            for (i in 0 until labelLen) {
                sb.append(dns[index + i].toInt().toChar())
            }
            index += labelLen
            safety++
        }
        return sb.toString().takeIf { it.contains('.') }
    }

    private fun buildNxDomainResponse(query: ByteArray): ByteArray {
        val resp = query.copyOf()
        // QR=1 (response), preserve opcode & RD
        resp[2] = ((query[2].toInt() and 0x79) or 0x80).toByte()
        // RA=1, RCODE=3 (NXDOMAIN)
        resp[3] = 0x83.toByte()
        // Zero ANCOUNT, NSCOUNT, ARCOUNT
        for (i in 6..11) resp[i] = 0
        return resp
    }

    private fun buildServFailResponse(query: ByteArray): ByteArray {
        val resp = query.copyOf()
        resp[2] = ((query[2].toInt() and 0x79) or 0x80).toByte()
        resp[3] = 0x82.toByte() // SERVFAIL
        for (i in 6..11) resp[i] = 0
        return resp
    }

    private fun buildIpv4UdpPacket(
        srcIp: ByteArray,
        dstIp: ByteArray,
        srcPort: Int,
        dstPort: Int,
        payload: ByteArray
    ): ByteArray {
        val ipHeaderLen = 20
        val udpLen = 8 + payload.size
        val totalLen = ipHeaderLen + udpLen
        val out = ByteArray(totalLen)
        val bb = ByteBuffer.wrap(out)

        // IPv4 header
        bb.put(0x45.toByte()) // Version 4, IHL 5
        bb.put(0x00.toByte()) // TOS
        bb.putShort(totalLen.toShort())
        bb.putShort(0.toShort()) // ID
        bb.putShort(0x4000.toShort()) // Don't fragment
        bb.put(64.toByte()) // TTL
        bb.put(17.toByte()) // Protocol UDP
        bb.putShort(0.toShort()) // Checksum placeholder
        bb.put(srcIp)
        bb.put(dstIp)

        // Compute IPv4 header checksum
        val ipChecksum = computeChecksum(out, 0, ipHeaderLen)
        out[10] = ((ipChecksum ushr 8) and 0xFF).toByte()
        out[11] = (ipChecksum and 0xFF).toByte()

        // UDP header (checksum 0 is valid for IPv4 UDP)
        bb.putShort(srcPort.toShort())
        bb.putShort(dstPort.toShort())
        bb.putShort(udpLen.toShort())
        bb.putShort(0.toShort())
        bb.put(payload)

        return out
    }

    private fun computeChecksum(buf: ByteArray, offset: Int, length: Int): Int {
        var sum = 0
        var i = offset
        while (i < offset + length - 1) {
            val word = ((buf[i].toInt() and 0xFF) shl 8) or (buf[i + 1].toInt() and 0xFF)
            sum += word
            i += 2
        }
        if ((length and 1) != 0) {
            sum += (buf[offset + length - 1].toInt() and 0xFF) shl 8
        }
        while ((sum ushr 16) != 0) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        return sum.inv() and 0xFFFF
    }

    override fun onRevoke() {
        _lastError.value = "Website Shield was disconnected because another VPN or the system revoked VPN access."
        stopVpn(updatePref = true)
        super.onRevoke()
    }

    private fun stopVpn(updatePref: Boolean) {
        _isRunning.value = false
        packetLoopJob?.cancel()
        packetLoopJob = null
        runCatching { vpnInterface?.close() }
        vpnInterface = null
        if (updatePref) {
            val app = application as? LockInApplication
            app?.let {
                CoroutineScope(Dispatchers.IO).launch {
                    it.container.preferencesManager.setWebsiteBlockingActive(false)
                }
            }
        }
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    override fun onDestroy() {
        stopVpn(updatePref = false)
        observerJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }
}
