package io.nekohasekai.sfa.compose.screen.dashboard

import androidx.annotation.StringRes
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.database.Profile
import java.text.Normalizer
import java.util.Locale

/** An illustration identifying a route in the UI. Its caption identifies the pictured building. */
internal data class NodeLandmark(val id: String, @StringRes val nameRes: Int)

internal class NodeLandmarkIndex(
    private val assigned: Map<Long, NodeLandmark>,
    private val cover: NodeLandmark?,
    private val alternatives: Map<NodeLandmark, NodeLandmark>,
) {
    operator fun get(profileId: Long): NodeLandmark? = assigned[profileId]

    /** Avoid only the last displayed artwork during a deliberate route change. Allocation stays stable. */
    fun preview(selectedId: Long? = null, avoidId: String? = null): NodeLandmark? {
        val art = selectedId?.let(assigned::get) ?: cover ?: return null
        return if (art.id == avoidId) alternatives[art] ?: art else art
    }
}

private class LandmarkCity(pattern: String, vararg val art: NodeLandmark) {
    val name = Regex(pattern)
}

private val landmarkCities = mapOf(
    "US" to listOf(
        LandmarkCity("""纽约|紐約|(?<![a-z])(?:new[ ._-]*york|nyc)(?![a-z])""",
            NodeLandmark("empire-state", R.string.kone_landmark_empire_state), NodeLandmark("brooklyn-bridge", R.string.kone_landmark_brooklyn_bridge)),
        LandmarkCity("""洛杉矶|洛杉磯|(?<![a-z])(?:los[ ._-]*angeles|la|lax)(?![a-z])""",
            NodeLandmark("griffith", R.string.kone_landmark_griffith), NodeLandmark("disney-hall", R.string.kone_landmark_disney_hall)),
        LandmarkCity("""西雅图|西雅圖|(?<![a-z])seattle(?![a-z])""",
            NodeLandmark("space-needle", R.string.kone_landmark_space_needle), NodeLandmark("seattle-library", R.string.kone_landmark_seattle_library)),
    ),
    "JP" to listOf(
        LandmarkCity("""东京|東京|とうきょう|(?<![a-z])(?:tokyo|tōkyō)(?![a-z])""",
            NodeLandmark("tokyo-tower", R.string.kone_landmark_tokyo_tower), NodeLandmark("tokyo-station", R.string.kone_landmark_tokyo_station)),
        LandmarkCity("""大阪|おおさか|(?<![a-z])(?:osaka|ōsaka)(?![a-z])""",
            NodeLandmark("osaka-castle", R.string.kone_landmark_osaka_castle), NodeLandmark("umeda-sky", R.string.kone_landmark_umeda_sky)),
        LandmarkCity("""京都|きょうと|(?<![a-z])(?:kyoto|kyōto)(?![a-z])""",
            NodeLandmark("kyoto-tower", R.string.kone_landmark_kyoto_tower), NodeLandmark("toji-pagoda", R.string.kone_landmark_toji_pagoda)),
    ),
    "SG" to listOf(LandmarkCity("""新加坡|(?<![a-z])singapore(?![a-z])""",
        NodeLandmark("marina-bay", R.string.kone_landmark_marina_bay), NodeLandmark("supertree", R.string.kone_landmark_supertree))),
    "GB" to listOf(LandmarkCity("""伦敦|倫敦|(?<![a-z])london(?![a-z])""",
        NodeLandmark("big-ben", R.string.kone_landmark_big_ben), NodeLandmark("tower-bridge", R.string.kone_landmark_tower_bridge))),
    "HK" to listOf(LandmarkCity("""香港|(?<![a-z])hong[ ._-]*kong(?![a-z])""",
        NodeLandmark("bank-of-china", R.string.kone_landmark_bank_of_china), NodeLandmark("clock-tower-hk", R.string.kone_landmark_clock_tower_hk))),
    "DE" to listOf(LandmarkCity("""柏林|(?<![a-z])berlin(?![a-z])""",
        NodeLandmark("brandenburg", R.string.kone_landmark_brandenburg), NodeLandmark("berlin-tv", R.string.kone_landmark_berlin_tv))),
    "KR" to listOf(LandmarkCity("""首尔|首爾|서울|(?<![a-z])seoul(?![a-z])""",
        NodeLandmark("n-seoul", R.string.kone_landmark_n_seoul), NodeLandmark("gyeongbokgung", R.string.kone_landmark_gyeongbokgung))),
)

private val routeSuffix = Regex("""(?<![0-9])([0-9]{1,3})\s*$""")
private data class LandmarkRequest(val id: Long, val city: LandmarkCity?, val seed: Long)

/** Build once per country. Database IDs are stable across sorting, latency refreshes and renames. */
internal fun nodeLandmarks(code: String?, profiles: List<Profile>): NodeLandmarkIndex {
    val country = code?.uppercase(Locale.ROOT)
    val cities = landmarkCities[if (country == "UK") "GB" else country]
        ?: return NodeLandmarkIndex(emptyMap(), null, emptyMap())
    val all = cities.flatMap { it.art.toList() }
    val requests = profiles.distinctBy { it.id }.sortedBy { it.id }.map { profile ->
        // Some imported labels can be raw share URLs. Do not parse their host, query or credentials.
        val text = if ("://" in profile.name) "" else Normalizer.normalize(profile.name, Normalizer.Form.NFKC).lowercase(Locale.ROOT)
        val city = cities.firstOrNull { it.name.containsMatchIn(text) }
        val number = routeSuffix.find(text)?.groupValues?.get(1)?.toLong()?.takeIf { it > 0 }
        LandmarkRequest(profile.id, city, number?.minus(1) ?: profile.id)
    }
    val assigned = mutableMapOf<Long, NodeLandmark>()
    val used = mutableMapOf<NodeLandmark, Int>()
    fun assign(request: LandmarkRequest, art: NodeLandmark) {
        assigned[request.id] = art
        used[art] = used.getOrDefault(art, 0) + 1
    }

    // Reserve local subjects for names that actually mention the city before allocating the rest.
    for (request in requests) {
        val local = request.city?.art ?: continue
        val start = Math.floorMod(request.seed, local.size.toLong()).toInt()
        for (offset in local.indices) {
            val art = local[(start + offset) % local.size]
            if (art !in used) {
                assign(request, art)
                break
            }
        }
    }
    // With spare illustrations use each once. For larger libraries reuse the least-used art,
    // preferring the named city when its subjects are equally available.
    for (request in requests) {
        if (request.id in assigned) continue
        val local = request.city?.art.orEmpty()
        val start = Math.floorMod(request.seed, all.size.toLong()).toInt()
        val choice = all.indices.minWith(compareBy<Int>(
            { used[all[it]] ?: 0 }, { all[it] !in local }, { (it - start + all.size) % all.size },
        ))
        assign(request, all[choice])
    }
    val alternatives = buildMap {
        for (city in cities) for ((i, art) in city.art.withIndex()) {
            val next = city.art[(i + 1) % city.art.size]
            put(art, if (next != art) next else all.firstOrNull { it != art } ?: art)
        }
    }
    val cover = requests.firstOrNull()?.let { assigned[it.id] } ?: all.first()
    return NodeLandmarkIndex(assigned, cover, alternatives)
}
