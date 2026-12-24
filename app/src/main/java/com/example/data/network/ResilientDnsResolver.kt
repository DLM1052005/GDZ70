package com.example.data.network

import okhttp3.Dns
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStreamReader
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.nio.charset.StandardCharsets
import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * Resilient DNS resolver tailored for mobile and Russian ISP networks without VPN:
 * - Queries System DNS in parallel with direct DNS-wire (UDP & TCP port 53) against
 *   Russia-hosted Yandex DNS (77.88.8.8, 77.88.8.1), AdGuard DNS (94.140.14.14),
 *   Quad9 (9.9.9.9), and Google/Cloudflare (8.8.8.8, 1.1.1.1), plus DoH JSON fallback.
 * - Filters bogon/loopback ISP block-page hijacks (127.x, 0.0.0.0, private ranges).
 * - Prioritizes IPv4 addresses ahead of IPv6 to prevent broken carrier IPv6 stalls.
 */
object ResilientDnsResolver : Dns {

    private const val CACHE_TTL_MS = 5 * 60 * 1000L
    private const val STALE_CACHE_TTL_MS = 60 * 60 * 1000L

    private val DNS_SERVERS_IPV4 = listOf(
        "77.88.8.8",      // Yandex DNS (works directly in RU/DNR without VPN)
        "77.88.8.1",      // Yandex DNS secondary
        "94.140.14.14",   // AdGuard DNS
        "94.140.15.15",   // AdGuard DNS secondary
        "195.208.4.1",    // Russia NSDI DNS
        "1.1.1.1",        // Cloudflare
        "9.9.9.9"         // Quad9
    )

    private val DOH_ENDPOINTS = listOf(
        "https://dns.adguard-dns.com/resolve",
        "https://cloudflare-dns.com/dns-query",
        "https://mozilla.cloudflare-dns.com/dns-query"
    )

    private data class CachedEntry(
        val addresses: List<InetAddress>,
        val expiresAtMs: Long,
        val staleUntilMs: Long,
        val rotationOffset: Int = 0
    )

    private val cache = ConcurrentHashMap<String, CachedEntry>()

    private val executor = Executors.newCachedThreadPool { r ->
        Thread(r, "resilient-dns-worker").apply { isDaemon = true }
    }

    override fun lookup(hostname: String): List<InetAddress> {
        val resolved = resolveHostAddresses(hostname)
        if (resolved.isEmpty()) {
            throw UnknownHostException("Не удалось разрешить DNS-имя: $hostname")
        }
        return resolved
    }

    fun invalidateHost(hostname: String) {
        val key = hostname.trim().lowercase()
        val existing = cache[key]
        if (existing != null) {
            cache[key] = existing.copy(expiresAtMs = 0L)
        }
    }

    fun rotateHostOrder(hostname: String) {
        val key = hostname.trim().lowercase()
        val cur = cache[key] ?: return
        if (cur.addresses.size > 1) {
            cache[key] = cur.copy(rotationOffset = (cur.rotationOffset + 1) % cur.addresses.size)
        }
    }

    fun resolveHostAddresses(hostname: String): List<InetAddress> {
        val cleanHost = hostname.trim().lowercase()
        if (cleanHost.isBlank()) return emptyList()

        // Numeric IP literal fast-path
        if (isIpLiteral(cleanHost)) {
            return try {
                listOf(InetAddress.getByName(cleanHost))
            } catch (_: Throwable) {
                emptyList()
            }
        }

        val now = System.currentTimeMillis()
        val cachedEntry = cache[cleanHost]
        if (cachedEntry != null && now < cachedEntry.expiresAtMs && cachedEntry.addresses.isNotEmpty()) {
            return rotateList(cachedEntry.addresses, cachedEntry.rotationOffset)
        }

        val combined = LinkedHashSet<InetAddress>()

        // Run System DNS and RU/AdGuard UDP DNS concurrently with 2G-resilient deadlines
        val sysFuture = executor.submit(Callable {
            querySystemDns(cleanHost)
        })
        val wireFuture = executor.submit(Callable {
            queryPublicUdpDns(cleanHost)
        })

        val sysAddrs = try {
            sysFuture.get(3_500, TimeUnit.MILLISECONDS)
        } catch (_: Throwable) {
            emptyList()
        }
        val wireAddrs = try {
            wireFuture.get(4_500, TimeUnit.MILLISECONDS)
        } catch (_: Throwable) {
            emptyList()
        }

        // Prefer IPv4 addresses returned by wire DNS + valid system DNS
        combined.addAll(wireAddrs.filterIsInstance<Inet4Address>())
        combined.addAll(sysAddrs.filterIsInstance<Inet4Address>())

        // If UDP 53 and System DNS both yielded no IPv4, fall back to TCP DNS & DoH over port 443
        if (combined.isEmpty()) {
            combined.addAll(queryPublicTcpDns(cleanHost).filterIsInstance<Inet4Address>())
        }
        if (combined.isEmpty()) {
            combined.addAll(queryDoHJson(cleanHost).filterIsInstance<Inet4Address>())
        }

        // Append IPv6 only after all IPv4 candidates
        combined.addAll(sysAddrs.filter { it !is Inet4Address })

        val finalList = combined.toList()
        if (finalList.isNotEmpty()) {
            val savedAt = System.currentTimeMillis()
            cache[cleanHost] = CachedEntry(
                addresses = finalList,
                expiresAtMs = savedAt + CACHE_TTL_MS,
                staleUntilMs = savedAt + STALE_CACHE_TTL_MS
            )
            return finalList
        }

        // Last-resort stale IPv4 fallback during 2G tower handoffs or transient DNS drops
        if (cachedEntry != null && now < cachedEntry.staleUntilMs && cachedEntry.addresses.isNotEmpty()) {
            return rotateList(cachedEntry.addresses, cachedEntry.rotationOffset)
        }
        return emptyList()
    }

    private fun rotateList(items: List<InetAddress>, offset: Int): List<InetAddress> {
        if (items.size <= 1 || offset == 0) return items
        val shift = offset % items.size
        return items.drop(shift) + items.take(shift)
    }

    private fun isIpLiteral(host: String): Boolean {
        return Regex("^\\d{1,3}(\\.\\d{1,3}){3}$").matches(host) || host.contains(':')
    }

    private fun isValidPublicAddress(addr: InetAddress): Boolean {
        if (addr.isAnyLocalAddress || addr.isLoopbackAddress || addr.isLinkLocalAddress || addr.isMulticastAddress) {
            return false
        }
        if (addr is Inet4Address && addr.isSiteLocalAddress) {
            // Bogus private IP (e.g., 10.x / 192.168.x) returned by ISP captive portal / DNS hijack
            return false
        }
        return true
    }

    private fun querySystemDns(host: String): List<InetAddress> {
        return try {
            InetAddress.getAllByName(host)
                .filter { isValidPublicAddress(it) }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun queryPublicUdpDns(host: String): List<InetAddress> {
        val query = buildDnsARecordQuery(host)
        for (serverIp in DNS_SERVERS_IPV4) {
            try {
                DatagramSocket().use { socket ->
                    socket.soTimeout = 1_800
                    val serverAddr = InetAddress.getByName(serverIp)
                    val pkt = DatagramPacket(query, query.size, serverAddr, 53)
                    socket.send(pkt)
                    val buf = ByteArray(1024)
                    val resp = DatagramPacket(buf, buf.size)
                    socket.receive(resp)
                    val parsed = parseDnsARecords(buf, resp.length)
                        .filter { isValidPublicAddress(it) }
                    if (parsed.isNotEmpty()) return parsed
                }
            } catch (_: Throwable) {
            }
        }
        return emptyList()
    }

    private fun queryPublicTcpDns(host: String): List<InetAddress> {
        val query = buildDnsARecordQuery(host)
        for (serverIp in DNS_SERVERS_IPV4.take(5)) {
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(serverIp, 53), 2_500)
                    socket.soTimeout = 2_500
                    val out = DataOutputStream(socket.getOutputStream())
                    out.writeShort(query.size)
                    out.write(query)
                    out.flush()

                    val inp = DataInputStream(socket.getInputStream())
                    val len = inp.readUnsignedShort()
                    if (len in 12..4096) {
                        val buf = ByteArray(len)
                        inp.readFully(buf)
                        val parsed = parseDnsARecords(buf, len)
                            .filter { isValidPublicAddress(it) }
                        if (parsed.isNotEmpty()) return parsed
                    }
                }
            } catch (_: Throwable) {
            }
        }
        return emptyList()
    }

    private fun queryDoHJson(host: String): List<InetAddress> {
        val encoded = URLEncoder.encode(host, "UTF-8")
        for (endpoint in DOH_ENDPOINTS) {
            try {
                val url = URL("$endpoint?name=$encoded&type=A")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 4_500
                    readTimeout = 4_500
                    setRequestProperty("Accept", "application/dns-json")
                }
                try {
                    if (conn.responseCode in 200..299) {
                        val text = BufferedReader(InputStreamReader(conn.inputStream, StandardCharsets.UTF_8))
                            .use { it.readText() }
                        val json = JSONObject(text)
                        val answers = json.optJSONArray("Answer") ?: continue
                        val out = mutableListOf<InetAddress>()
                        for (i in 0 until answers.length()) {
                            val ans = answers.optJSONObject(i) ?: continue
                            if (ans.optInt("type") == 1) {
                                val data = ans.optString("data").trim()
                                if (Regex("^\\d{1,3}(\\.\\d{1,3}){3}$").matches(data)) {
                                    val addr = InetAddress.getByName(data)
                                    if (isValidPublicAddress(addr)) out.add(addr)
                                }
                            }
                        }
                        if (out.isNotEmpty()) return out
                    }
                } finally {
                    conn.disconnect()
                }
            } catch (_: Throwable) {
            }
        }
        return emptyList()
    }

    internal fun buildDnsARecordQuery(host: String): ByteArray {
        val baos = ByteArrayOutputStream(64)
        val dos = DataOutputStream(baos)
        val txId = Random.nextInt(1, 65535)
        dos.writeShort(txId)
        dos.writeShort(0x0100) // Standard query, Recursion Desired = 1
        dos.writeShort(1)      // QDCOUNT = 1
        dos.writeShort(0)      // ANCOUNT = 0
        dos.writeShort(0)      // NSCOUNT = 0
        dos.writeShort(0)      // ARCOUNT = 0

        for (label in host.split('.')) {
            if (label.isEmpty()) continue
            val bytes = label.toByteArray(StandardCharsets.UTF_8)
            dos.writeByte(bytes.size.coerceAtMost(63))
            dos.write(bytes, 0, bytes.size.coerceAtMost(63))
        }
        dos.writeByte(0)       // Root label terminator
        dos.writeShort(1)      // QTYPE = A (1)
        dos.writeShort(1)      // QCLASS = IN (1)
        dos.flush()
        return baos.toByteArray()
    }

    internal fun parseDnsARecords(packet: ByteArray, length: Int): List<InetAddress> {
        if (length < 12) return emptyList()
        val qdCount = ((packet[4].toInt() and 0xFF) shl 8) or (packet[5].toInt() and 0xFF)
        val anCount = ((packet[6].toInt() and 0xFF) shl 8) or (packet[7].toInt() and 0xFF)
        if (anCount <= 0) return emptyList()

        var pos = 12
        repeat(qdCount) {
            pos = skipDnsName(packet, pos, length)
            if (pos < 0 || pos + 4 > length) return emptyList()
            pos += 4 // QTYPE(2) + QCLASS(2)
        }

        val out = mutableListOf<InetAddress>()
        repeat(anCount) {
            if (pos >= length) return out
            pos = skipDnsName(packet, pos, length)
            if (pos < 0 || pos + 10 > length) return out
            val type = ((packet[pos].toInt() and 0xFF) shl 8) or (packet[pos + 1].toInt() and 0xFF)
            val rdLength = ((packet[pos + 8].toInt() and 0xFF) shl 8) or (packet[pos + 9].toInt() and 0xFF)
            pos += 10
            if (pos + rdLength > length) return out
            if (type == 1 && rdLength == 4) {
                val ipBytes = packet.copyOfRange(pos, pos + 4)
                try {
                    out.add(InetAddress.getByAddress(ipBytes))
                } catch (_: Throwable) {
                }
            }
            pos += rdLength
        }
        return out
    }

    private fun skipDnsName(packet: ByteArray, start: Int, limit: Int): Int {
        var pos = start
        var steps = 0
        while (pos < limit && steps < 128) {
            val len = packet[pos].toInt() and 0xFF
            if (len == 0) return pos + 1
            if ((len and 0xC0) == 0xC0) {
                return if (pos + 2 <= limit) pos + 2 else -1
            }
            pos += 1 + len
            steps++
        }
        return -1
    }
}
