package io.nekohasekai.sfa.compose.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import io.nekohasekai.sfa.compose.theme.BackdropText
import io.nekohasekai.sfa.compose.theme.KoneType

/** The serif a top-level page is named in, the same voice as the city's name. */
internal val KoneTitleStyle: TextStyle get() = KoneType.Title

/**
 * A top-level page's title (Tools, Settings) in the same voice as the city's name, and nothing
 * more: the serif carries it. It stands on the panes' own edge, the page's one outer line; the
 * rows and the section labels share the second, inner one. ([animateRule] is kept for callers.)
 */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun KonePageTitle(text: String, animateRule: Boolean = true) {
    BackdropText(text, style = KoneTitleStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
