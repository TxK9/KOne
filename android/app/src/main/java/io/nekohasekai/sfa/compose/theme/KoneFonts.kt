package io.nekohasekai.sfa.compose.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

/*
 * KOne's serif, the face the city, the node, the places and the titles are set in: Cormorant
 * Garamond (SIL Open Font License, free to bundle and sell with) when its files are in res/font,
 * a classical book face with the bearing of an engraved card; until they are there, the system
 * serif. The files are looked up by name, so the app builds and runs the same without them, and
 * picks them up by itself once they are added:
 *
 *   res/font/cormorant_garamond_regular.ttf
 *   res/font/cormorant_garamond_medium.ttf
 *   res/font/cormorant_garamond_semibold.ttf
 *   res/font/cormorant_garamond_italic.ttf
 *
 * Its Medium stands in for normal text (its Regular is a little light on a screen), its SemiBold
 * for medium and semibold. Chinese has no glyphs in it and falls back to the system serif.
 */
internal val KoneSerif: FontFamily by lazy { bundledSerif() ?: FontFamily.Serif }

private fun bundledSerif(): FontFamily? = runCatching {
    val app = io.nekohasekai.sfa.Application.application
    fun font(name: String): Int? = app.resources.getIdentifier(name, "font", app.packageName).takeIf { it != 0 }
    val regular = font("cormorant_garamond_regular")
    val medium = font("cormorant_garamond_medium") ?: regular
    val semibold = font("cormorant_garamond_semibold") ?: medium
    val italic = font("cormorant_garamond_italic")
    val body = medium ?: return@runCatching null
    FontFamily(
        listOfNotNull(
            Font(body, FontWeight.Normal),
            Font(semibold ?: body, FontWeight.Medium),
            Font(semibold ?: body, FontWeight.SemiBold),
            italic?.let { Font(it, FontWeight.Normal, FontStyle.Italic) },
        ),
    )
}.getOrNull()
