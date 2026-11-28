package io.nekohasekai.sfa.compose.screen.dashboard

import java.net.URLEncoder

/**
 * Sample nodes for debug builds only (the import menu offers them when BuildConfig.DEBUG), so the
 * node sheet, the places and the connection card can be tried on an emulator with no real nodes.
 * Every address is in the documentation ranges (RFC 5737) and every name is made up: none of them
 * reaches a real server, so their latency shows as not answering.
 */
internal object DebugSampleNodes {
    private val spread = listOf(
        "美国" to listOf("洛杉矶", "圣何塞", "纽约"),
        "日本" to listOf("东京", "大阪"),
        "新加坡" to listOf("樟宜", "裕廊"),
        "香港" to listOf("九龙", "沙田"),
        "英国" to listOf("伦敦"),
        "德国" to listOf("柏林"),
        "韩国" to listOf("首尔"),
    )
    private val counts = listOf(6, 5, 4, 4, 3, 2, 2)

    /** 26 trojan links, each with its own documentation address and a "country city nn" name. */
    fun links(): List<String> = buildList {
        var host = 10
        spread.forEachIndexed { index, (country, cities) ->
            repeat(counts[index]) { n ->
                val name = "$country ${cities[n % cities.size]} %02d".format(n / cities.size + 1)
                val address = if (host % 2 == 0) "198.51.100.$host" else "203.0.113.$host"
                val fragment = URLEncoder.encode(name, "UTF-8").replace("+", "%20")
                add("trojan://kone-sample@$address:443?sni=sample.invalid#$fragment")
                host++
            }
        }
    }
}
