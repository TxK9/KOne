package io.nekohasekai.sfa.compose.theme

import android.content.Context
import android.os.Build
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.AndroidFont
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontLoadingStrategy
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight

/*
 * KOne's two faces, all under the SIL Open Font License (free to bundle and sell with):
 *
 * The serif, for the city, the node, the places and the titles: Cormorant Garamond, a classical
 * book face with the bearing of an engraved card, with 思源宋体 (Noto Serif SC) behind it for
 * Chinese, so a name like 英国 伦敦 03 is serif throughout and its Chinese stays upright when the
 * Latin is in italic. Until the files are there, the system serif.
 *
 *   res/font/cormorant_garamond_regular.ttf   res/font/noto_serif_sc_regular.ttf
 *   res/font/cormorant_garamond_medium.ttf    res/font/noto_serif_sc_semibold.ttf
 *   res/font/cormorant_garamond_semibold.ttf
 *   res/font/cormorant_garamond_italic.ttf
 *
 * The sans, for everything read rather than looked at (rows, buttons, labels, small capitals):
 * Jost, a geometric face in the Futura line, crisp beside the serif. Until its files are there,
 * the system sans. Chinese in it falls back to the system's own sans, which suits it.
 *
 *   res/font/jost_regular.ttf  res/font/jost_medium.ttf  res/font/jost_semibold.ttf
 *
 * The files are looked up by name, so the app builds and runs the same without them and takes
 * them up by itself once added. Cormorant's Medium stands in for normal text (its Regular is a
 * little light on a screen), its SemiBold for medium and semibold.
 */
internal val KoneSerif: FontFamily by lazy { serifWithChinese() ?: bundledSerif() ?: FontFamily.Serif }

internal val KoneSans: FontFamily by lazy { bundledSans() ?: FontFamily.Default }

private fun fontId(name: String): Int? {
    val app = io.nekohasekai.sfa.Application.application
    return app.resources.getIdentifier(name, "font", app.packageName).takeIf { it != 0 }
}

private class SerifFiles(val body: Int, val semibold: Int, val italic: Int?)

private fun serifFiles(): SerifFiles? {
    val regular = fontId("cormorant_garamond_regular")
    val medium = fontId("cormorant_garamond_medium") ?: regular
    val body = medium ?: return null
    return SerifFiles(body, fontId("cormorant_garamond_semibold") ?: body, fontId("cormorant_garamond_italic"))
}

private fun bundledSerif(): FontFamily? = runCatching {
    val files = serifFiles() ?: return@runCatching null
    FontFamily(
        listOfNotNull(
            Font(files.body, FontWeight.Normal),
            Font(files.semibold, FontWeight.Medium),
            Font(files.semibold, FontWeight.SemiBold),
            files.italic?.let { Font(it, FontWeight.Normal, FontStyle.Italic) },
        ),
    )
}.getOrNull()

private fun bundledSans(): FontFamily? = runCatching {
    val regular = fontId("jost_regular") ?: return@runCatching null
    val medium = fontId("jost_medium") ?: regular
    val semibold = fontId("jost_semibold") ?: medium
    FontFamily(
        Font(regular, FontWeight.Normal),
        Font(medium, FontWeight.Medium),
        Font(semibold, FontWeight.SemiBold),
        Font(semibold, FontWeight.Bold),
    )
}.getOrNull()

/**
 * Cormorant with 思源宋体 as its fallback, one Android typeface per weight (Android 10 and later,
 * which can chain a bundled face behind another). Compose cannot chain families itself, so each
 * typeface is handed to it as a font that is already loaded.
 */
private fun serifWithChinese(): FontFamily? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
    return runCatching {
        val files = serifFiles() ?: return@runCatching null
        val cjkRegular = fontId("noto_serif_sc_regular") ?: return@runCatching null
        val cjkBold = fontId("noto_serif_sc_semibold") ?: cjkRegular
        val resources = io.nekohasekai.sfa.Application.application.resources
        fun font(id: Int, weight: Int, italic: Boolean = false) =
            android.graphics.fonts.Font.Builder(resources, id)
                .setWeight(weight)
                .setSlant(if (italic) android.graphics.fonts.FontStyle.FONT_SLANT_ITALIC else android.graphics.fonts.FontStyle.FONT_SLANT_UPRIGHT)
                .build()
        fun latin() = android.graphics.fonts.FontFamily.Builder(font(files.body, 400))
            .addFont(font(files.semibold, 600))
            .apply { files.italic?.let { addFont(font(it, 400, italic = true)) } }
            .build()
        fun chinese() = android.graphics.fonts.FontFamily.Builder(font(cjkRegular, 400))
            .apply { if (cjkBold != cjkRegular) addFont(font(cjkBold, 600)) }
            .build()
        fun typeface(weight: Int, italic: Boolean = false): android.graphics.Typeface =
            android.graphics.Typeface.CustomFallbackBuilder(latin())
                .addCustomFallback(chinese())
                .setStyle(
                    android.graphics.fonts.FontStyle(
                        weight,
                        if (italic) android.graphics.fonts.FontStyle.FONT_SLANT_ITALIC else android.graphics.fonts.FontStyle.FONT_SLANT_UPRIGHT,
                    ),
                )
                .build()
        FontFamily(
            listOfNotNull(
                LoadedFont(FontWeight.Normal, FontStyle.Normal, typeface(400)),
                LoadedFont(FontWeight.Medium, FontStyle.Normal, typeface(600)),
                LoadedFont(FontWeight.SemiBold, FontStyle.Normal, typeface(600)),
                files.italic?.let { LoadedFont(FontWeight.Normal, FontStyle.Italic, typeface(400, italic = true)) },
            ),
        )
    }.getOrNull()
}

/** An Android typeface built ahead of time, offered to Compose as a font of the given weight and style. */
@OptIn(ExperimentalTextApi::class)
private class LoadedFont(
    override val weight: FontWeight,
    override val style: FontStyle,
    val typeface: android.graphics.Typeface,
) : AndroidFont(FontLoadingStrategy.Blocking, Loader, FontVariation.Settings()) {
    object Loader : AndroidFont.TypefaceLoader {
        override fun loadBlocking(context: Context, font: AndroidFont): android.graphics.Typeface = (font as LoadedFont).typeface

        override suspend fun awaitLoad(context: Context, font: AndroidFont): android.graphics.Typeface = (font as LoadedFont).typeface
    }
}
