package io.nekohasekai.sfa.compose.screen.dashboard

import io.nekohasekai.sfa.database.Profile
import java.util.Locale

internal data class CountryProfileGroup(val key: String, val profiles: List<Profile>)

/** Local organisation metadata only; a label never proves a measured proxy exit. */
internal object CountryProfileGrouping {
    const val UNCLASSIFIED = "ZZ"
    val countries = listOf("US", "GB", "DE", "JP", "SG", "HK", "NL", "KR", "CA", "AU", "FR", "TW")
    private val aliases = mapOf(
        "US" to "\u7f8e\u56fd|United States|USA|US|🇺🇸",
        "GB" to "\u82f1\u56fd|United Kingdom|UK|GB|🇬🇧",
        "DE" to "\u5fb7\u56fd|Germany|DE|🇩🇪",
        "JP" to "\u65e5\u672c|Japan|JP|🇯🇵",
        "SG" to "\u65b0\u52a0\u5761|Singapore|SG|🇸🇬",
        "HK" to "\u9999\u6e2f|Hong Kong|HK|🇭🇰",
        "NL" to "\u8377\u5170|Netherlands|NL|🇳🇱",
        "KR" to "\u97e9\u56fd|South Korea|KR|🇰🇷",
        "CA" to "\u52a0\u62ff\u5927|Canada|CA|🇨🇦",
        "AU" to "\u6fb3\u5927\u5229\u4e9a|Australia|AU|🇦🇺",
        "FR" to "\u6cd5\u56fd|France|FR|🇫🇷",
        "TW" to "\u53f0\u6e7e|Taiwan|TW|🇹🇼",
    ).mapValues { (_, words) ->
        words.split('|').map { word ->
            val bounded = "(?<![A-Za-z])${Regex.escape(word)}(?![A-Za-z])"
            when {
                word.any { it.code >= 128 } -> Regex(Regex.escape(word))
                // Short codes are matched in upper case so words such as "de", "ca" or "us" in
                // a description do not count as Germany, Canada or the United States.
                word.length <= 3 -> Regex(bounded)
                else -> Regex(bounded, RegexOption.IGNORE_CASE)
            }
        }
    }

    fun validKey(key: String): Boolean = key in countries || key == UNCLASSIFIED ||
        (key.startsWith("custom:") && key.removePrefix("custom:").let { it.isNotBlank() && it.length <= 24 && '\n' !in it })

    fun fromName(name: String): String {
        val matches = aliases.filterValues { expressions -> expressions.any { it.containsMatchIn(name) } }.keys
        return matches.singleOrNull() ?: UNCLASSIFIED
    }

    fun group(profiles: List<Profile>, assignments: Map<Long, String>): List<CountryProfileGroup> {
        val grouped = profiles.groupBy { profile ->
            assignments[profile.id]?.takeIf(::validKey) ?: fromName(profile.name)
        }
        // Local nodes include saved entries without a single recognised country.
        // Empty headers remain organising destinations and never create fake nodes.
        val destinations = listOf(UNCLASSIFIED, "GB", "DE")
        val order = destinations + grouped.keys.filterNot { it in destinations }
        return order.map { key -> CountryProfileGroup(key, grouped[key].orEmpty()) }
    }

    /**
     * Display name for a group [key]. [localLabel] is the already-localized name of the
     * local-nodes category; callers resolve it from their own (Compose) resources so the
     * label follows the in-app language and this object stays free of Android context.
     */
    fun label(key: String, localLabel: String, locale: Locale = Locale.getDefault()): String {
        if (key == UNCLASSIFIED) return localLabel
        if (key.startsWith("custom:")) return key.removePrefix("custom:")
        return Locale("", key).getDisplayCountry(locale)
    }
}
