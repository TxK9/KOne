package io.nekohasekai.sfa.compose.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/*
 * Two faces: the serif (KoneSerif) for what is looked at, titles and names, and the sans (KoneSans,
 * Jost) for everything read: rows, buttons, labels and small capitals. Jost's lowercase sits a
 * little lower than Roboto's, so body and label sizes are half a step up from Material's, and the
 * small sizes are tracked out a touch, as fine print is on a printed card.
 */
val Typography =
    Typography(
        // Display styles
        displayLarge =
        TextStyle(
            fontFamily = KoneSans,
            fontWeight = FontWeight.Normal,
            fontSize = 57.sp,
            lineHeight = 64.sp,
            letterSpacing = (-0.2).sp,
        ),
        displayMedium =
        TextStyle(
            fontFamily = KoneSans,
            fontWeight = FontWeight.Normal,
            fontSize = 45.sp,
            lineHeight = 52.sp,
            letterSpacing = 0.sp,
        ),
        displaySmall =
        TextStyle(
            fontFamily = KoneSans,
            fontWeight = FontWeight.Normal,
            fontSize = 36.sp,
            lineHeight = 44.sp,
            letterSpacing = 0.sp,
        ),
        // Headline styles
        headlineLarge =
        TextStyle(
            fontFamily = KoneSans,
            fontWeight = FontWeight.Normal,
            fontSize = 32.sp,
            lineHeight = 40.sp,
            letterSpacing = 0.sp,
        ),
        headlineMedium =
        TextStyle(
            fontFamily = KoneSans,
            fontWeight = FontWeight.Normal,
            fontSize = 28.sp,
            lineHeight = 36.sp,
            letterSpacing = 0.sp,
        ),
        headlineSmall =
        TextStyle(
            fontFamily = KoneSans,
            fontWeight = FontWeight.Medium,
            fontSize = 24.sp,
            lineHeight = 32.sp,
            letterSpacing = 0.sp,
        ),
        // Title styles
        // The sub-pages' titles (their top bars use titleLarge) in the serif the city, the node and
        // the top-level pages are named in, a size below those pages' own titles.
        titleLarge =
        TextStyle(
            fontFamily = KoneSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 26.sp,
            lineHeight = 32.sp,
            letterSpacing = (-0.2).sp,
            fontFeatureSettings = "lnum",
        ),
        titleMedium =
        TextStyle(
            fontFamily = KoneSans,
            fontWeight = FontWeight.Medium,
            fontSize = 16.5.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.1.sp,
        ),
        titleSmall =
        TextStyle(
            fontFamily = KoneSans,
            fontWeight = FontWeight.Medium,
            fontSize = 14.5.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.15.sp,
        ),
        // Body styles
        bodyLarge =
        TextStyle(
            fontFamily = KoneSans,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 23.sp,
            letterSpacing = 0.1.sp,
        ),
        bodyMedium =
        TextStyle(
            fontFamily = KoneSans,
            fontWeight = FontWeight.Normal,
            fontSize = 14.5.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.15.sp,
        ),
        bodySmall =
        TextStyle(
            fontFamily = KoneSans,
            fontWeight = FontWeight.Normal,
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
            letterSpacing = 0.2.sp,
        ),
        // Label styles
        labelLarge =
        TextStyle(
            fontFamily = KoneSans,
            fontWeight = FontWeight.Medium,
            fontSize = 14.5.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.2.sp,
        ),
        labelMedium =
        TextStyle(
            fontFamily = KoneSans,
            fontWeight = FontWeight.Medium,
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.3.sp,
        ),
        labelSmall =
        TextStyle(
            fontFamily = KoneSans,
            fontWeight = FontWeight.Medium,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.3.sp,
        ),
    )
