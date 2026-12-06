package io.nekohasekai.sfa.compose.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * KOne's type in its roles. The serif only names things: the city on the home page and in the
 * directory ([Display]), a page ([Title]), a node or a place inside a page or a sheet ([Heading]).
 * Jost carries everything that is read: figures that are watched ([Figure]), rows (bodyLarge) and
 * the quiet line beneath or beside them (bodyMedium, labelMedium). Nothing is set in capitals.
 */
internal object KoneType {
    val Display: TextStyle by lazy {
        TextStyle(
            fontFamily = KoneSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 44.sp,
            lineHeight = 52.sp,
            letterSpacing = (-0.4).sp,
            fontFeatureSettings = "lnum",
        )
    }

    /** The display face where the page is short. */
    val DisplayCompact: TextStyle by lazy { Display.copy(fontSize = 34.sp, lineHeight = 42.sp) }

    val Title: TextStyle by lazy {
        TextStyle(
            fontFamily = KoneSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 33.sp,
            lineHeight = 38.sp,
            letterSpacing = (-0.3).sp,
            fontFeatureSettings = "lnum",
        )
    }

    val Heading: TextStyle by lazy {
        TextStyle(
            fontFamily = KoneSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 24.sp,
            lineHeight = 30.sp,
            letterSpacing = (-0.2).sp,
            fontFeatureSettings = "lnum",
        )
    }

    /** Live figures, light and all one width, so a changing speed does not shake the line. */
    val Figure: TextStyle by lazy {
        TextStyle(
            fontFamily = KoneSans,
            fontWeight = FontWeight.Light,
            fontSize = 30.sp,
            lineHeight = 36.sp,
            letterSpacing = (-0.2).sp,
            fontFeatureSettings = "lnum, tnum",
        )
    }
}
