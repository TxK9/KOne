package io.nekohasekai.sfa.compose.screen.dashboard

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Process
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.runInterruptible
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.Proxy
import java.net.URL

/**
 * The address a proxy exit presents, and the country Cloudflare places it in, when known; once
 * described ([ExitIpDetector.describe]), its network's number, operator and city too.
 */
internal data class ExitInfo(
    val ip: String,
    val country: String?,
    val asn: String? = null,
    val operator: String? = null,
    val city: String? = null,
)

/** An exit's network: "AS2914", "NTT America, Inc." and the city it answers from, each when known. */
internal data class ExitNetwork(val asn: String?, val operator: String?, val city: String?)

/** Exit descriptions by address, so a reconnect to the same exit asks nobody again. */
internal object ExitNetworks {
    private const val MOST = 16
    private val known = LinkedHashMap<String, ExitNetwork>()

    @Synchronized fun of(ip: String): ExitNetwork? = known[ip]

    @Synchronized fun keep(ip: String, network: ExitNetwork) {
        known.remove(ip)
        known[ip] = network
        while (known.size > MOST) known.remove(known.keys.first())
    }
}

/** A read-only check through this app's existing VPN; never falls back to Wi-Fi/mobile. */
internal class ExitIpDetector(context: Context) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    internal fun currentVpn(): Network? {
        if (Build.VERSION.SDK_INT < 30) return null // Ownership cannot be verified on older Android.
        val network = connectivity.activeNetwork ?: return null
        val capabilities = connectivity.getNetworkCapabilities(network) ?: return null
        return network.takeIf {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
                capabilities.ownerUid == Process.myUid()
        }
    }

    fun networks() = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { trySend(currentVpn()) }
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) { trySend(currentVpn()) }
            override fun onLost(network: Network) { trySend(currentVpn()) }
        }
        val request = NetworkRequest.Builder()
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .addTransportType(NetworkCapabilities.TRANSPORT_VPN)
            .build()
        connectivity.registerNetworkCallback(request, callback)
        trySend(currentVpn())
        awaitClose { connectivity.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()

    suspend fun detect(network: Network): ExitInfo? = runInterruptible(Dispatchers.IO) {
        if (currentVpn() != network) return@runInterruptible null
        // One request returns both the exit address and its country code.
        val connection = network.openConnection(URL("https://www.cloudflare.com/cdn-cgi/trace"), Proxy.NO_PROXY) as HttpURLConnection
        try {
            connection.connectTimeout = 4_000
            connection.readTimeout = 4_000
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.setRequestProperty("Accept", "text/plain")
            if (connection.responseCode != 200) return@runInterruptible null
            // The trace is a few short "key=value" lines. Cap the response before parsing.
            val text = connection.inputStream.bufferedReader(Charsets.US_ASCII).use { reader ->
                val buffer = CharArray(2048)
                var size = 0
                while (size < buffer.size) {
                    val count = reader.read(buffer, size, buffer.size - size)
                    if (count < 0) break
                    size += count
                }
                String(buffer, 0, size)
            }
            if (currentVpn() != network) null else parseExitTrace(text)
        } finally {
            connection.disconnect()
        }
    }

    /**
     * The exit's network number, operator and city, asked through the same VPN network as
     * [detect], so it describes the exit and never the phone's own line. An answer for another
     * address than [ip] means the exit changed meanwhile, and says nothing. Kept per address.
     */
    suspend fun describe(network: Network, ip: String): ExitNetwork? = runInterruptible(Dispatchers.IO) {
        ExitNetworks.of(ip)?.let { return@runInterruptible it }
        if (currentVpn() != network) return@runInterruptible null
        val connection = network.openConnection(URL("https://ipinfo.io/json"), Proxy.NO_PROXY) as HttpURLConnection
        try {
            connection.connectTimeout = 4_000
            connection.readTimeout = 4_000
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.setRequestProperty("Accept", "application/json")
            if (connection.responseCode != 200) return@runInterruptible null
            val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val buffer = CharArray(4096)
                var size = 0
                while (size < buffer.size) {
                    val count = reader.read(buffer, size, buffer.size - size)
                    if (count < 0) break
                    size += count
                }
                String(buffer, 0, size)
            }
            if (currentVpn() != network) null else parseExitNetwork(text, ip)?.also { ExitNetworks.keep(ip, it) }
        } finally {
            connection.disconnect()
        }
    }
}

/**
 * Reads ipinfo's "ip", "org" ("AS2914 NTT America, Inc.") and "city". Null when the answer is for
 * another address than [ip], is not JSON, or says nothing worth showing.
 */
internal fun parseExitNetwork(response: String, ip: String): ExitNetwork? {
    val json = runCatching { org.json.JSONObject(response) }.getOrNull() ?: return null
    if (json.optString("ip").trim() != ip) return null
    fun clean(value: String, most: Int) = value.filter { !it.isISOControl() }.trim().take(most).ifBlank { null }
    val org = clean(json.optString("org"), 96)
    val asn = org?.substringBefore(' ')?.takeIf { it.length in 3..12 && it.startsWith("AS") && it.drop(2).all(Char::isDigit) }
    val operator = if (asn != null) org?.substringAfter(' ', "")?.trim()?.ifBlank { null } else org
    val city = clean(json.optString("city"), 48)
    return if (asn == null && operator == null && city == null) null else ExitNetwork(asn, operator, city)
}

/** Reads "ip=" and "loc=" from a Cloudflare trace; anything unexpected has no display value. */
internal fun parseExitTrace(response: String): ExitInfo? {
    val fields = response.lineSequence()
        .mapNotNull { line -> line.indexOf('=').takeIf { it > 0 }?.let { line.substring(0, it).trim() to line.substring(it + 1).trim() } }
        .toMap()
    val ip = fields["ip"]?.let(::parseExitIp) ?: return null
    // "XX" is unknown and "T1" is Tor; neither is a country.
    val country = fields["loc"]?.uppercase()?.takeIf { it.length == 2 && it.all { c -> c in 'A'..'Z' } && it != "XX" && it != "T1" }
    return ExitInfo(ip, country)
}

internal fun parseExitIp(response: String): String? {
    val value = response.trim()
    if (value.isEmpty() || value.length > 45) return null
    val isV6 = ':' in value
    if (isV6) {
        if (value.any { it !in "0123456789abcdefABCDEF:." }) return null
    } else {
        val parts = value.split('.')
        if (parts.size != 4 || parts.any {
                it.isEmpty() || it.length > 3 || it.any { char -> char !in '0'..'9' } ||
                    (it.length > 1 && it.startsWith('0')) || it.toIntOrNull() !in 0..255
            }) return null
    }
    // Character validation above prevents DNS lookups for arbitrary hostnames.
    val address = runCatching { InetAddress.getByName(value) }.getOrNull() ?: return null
    if (address.isAnyLocalAddress || address.isLoopbackAddress || address.isLinkLocalAddress ||
        address.isSiteLocalAddress || address.isMulticastAddress) return null
    val bytes = address.address
    if (bytes.size == 16 && (bytes[0].toInt() and 0xfe) == 0xfc) return null
    if (bytes.size == 4) {
        val a = bytes[0].toInt() and 0xff
        val b = bytes[1].toInt() and 0xff
        if (a == 0 || a >= 240 || (a == 100 && b in 64..127)) return null
    }
    return value
}
