package io.nekohasekai.sfa.compose.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import io.nekohasekai.sfa.compose.theme.BackdropText

/** The serif the home page names its city in, for the titles of the pages beside it. */
internal val KoneTitleStyle = TextStyle(
    fontFamily = io.nekohasekai.sfa.compose.theme.KoneSerif,
    fontWeight = FontWeight.Normal,
    fontSize = 33.sp,
    lineHeight = 38.sp,
    letterSpacing = (-0.3).sp,
    fontFeatureSettings = "lnum",
)

/**
 * A top-level page's title (Status, Tools, Settings) in the same voice as the city's name, with a
 * short gilt rule under it that draws out as the page is set down, as a letterhead is ruled.
 */
@Composable
internal fun KonePageTitle(text: String, animateRule: Boolean = true) {
    val gilt = io.nekohasekai.sfa.compose.screen.dashboard.giltColor()
    val ruled = if (animateRule) io.nekohasekai.sfa.compose.screen.dashboard.entrance(200, 780) else null
    // Indented to the rows' own margin (group inset plus row inset), so the page reads from one left line.
    Column(Modifier.padding(start = 8.dp)) {
        BackdropText(text, style = KoneTitleStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(
            Modifier
                .padding(top = 5.dp, start = 2.dp)
                .width(30.dp)
                .height(0.8.dp)
                .graphicsLayer {
                    scaleX = ruled?.value ?: 1f
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
                .background(gilt.copy(alpha = 0.85f)),
        )
    }
}
