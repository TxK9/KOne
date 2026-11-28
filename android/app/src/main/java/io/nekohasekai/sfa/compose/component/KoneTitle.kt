package io.nekohasekai.sfa.compose.component

import androidx.compose.foundation.layout.padding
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
    fontFamily = FontFamily.Serif,
    fontWeight = FontWeight.Normal,
    fontSize = 30.sp,
    lineHeight = 34.sp,
    letterSpacing = (-0.3).sp,
)

/** A top-level page's title (Status, Tools, Settings) in the same voice as the city's name. */
@Composable
internal fun KonePageTitle(text: String) {
    // Indented to the rows' own margin (group inset plus row inset), so the page reads from one left line.
    BackdropText(text, style = KoneTitleStyle, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 16.dp))
}
