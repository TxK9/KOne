package io.nekohasekai.sfa.compose.screen.dashboard

import java.net.InetAddress
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

// Kept free of Android imports so the parser and retry policy can be unit-tested on a plain JVM.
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

/** Pauses before each retry: the VPN network can appear before the tunnel carries traffic. */
internal val EXIT_IP_RETRY_DELAYS_MS = longArrayOf(1_500, 4_000)

/** Runs [attempt] until it yields an address, once more after each delay; failures count as no address. */
internal suspend fun detectWithRetry(
    delays: LongArray = EXIT_IP_RETRY_DELAYS_MS,
    pause: suspend (Long) -> Unit = { delay(it) },
    attempt: suspend () -> String?,
): String? {
    suspend fun once() = try {
        attempt()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
    once()?.let { return it }
    for (wait in delays) {
        pause(wait)
        once()?.let { return it }
    }
    return null
}
