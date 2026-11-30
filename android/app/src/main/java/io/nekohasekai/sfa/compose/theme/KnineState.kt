package io.nekohasekai.sfa.compose.theme

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import io.nekohasekai.sfa.compose.screen.dashboard.rise
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * Empty, unavailable and filtered states share one quiet hierarchy, set as a card's blank page: the
 * icon in a gilt hairline ring, the line in the serif, a small fleuron, then the few words under it.
 * It rises into place as the page is set down.
 */
@Composable
fun KnineEmptyState(
    title: String,
    description: String? = null,
    icon: ImageVector = Icons.Outlined.Inbox,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    val gilt = io.nekohasekai.sfa.compose.screen.dashboard.giltColor()
    val shown = io.nekohasekai.sfa.compose.screen.dashboard.entrance(120, 620)
    Box(modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        WallpaperGlass(Modifier.widthIn(max = 360.dp)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .rise(shown, 12.dp)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier.size(64.dp).then(if (LocalTransparentUi.current) Modifier else Modifier.border(0.8.dp, gilt.copy(alpha = 0.6f), CircleShape)),
                    contentAlignment = Alignment.Center,
                ) {
                    BackdropIcon(icon, null, Modifier.size(26.dp), tint = MaterialTheme.colorScheme.primary)
                }
                BackdropText(
                    title,
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = KoneSerif,
                        fontSize = androidx.compose.ui.unit.TextUnit(24f, androidx.compose.ui.unit.TextUnitType.Sp),
                        lineHeight = androidx.compose.ui.unit.TextUnit(29f, androidx.compose.ui.unit.TextUnitType.Sp),
                        fontFeatureSettings = "lnum",
                    ),
                    textAlign = TextAlign.Center,
                )
                io.nekohasekai.sfa.compose.screen.dashboard.Fleuron(Modifier.size(width = 56.dp, height = 10.dp), color = gilt)
                description?.takeIf { it.isNotBlank() }?.let {
                    BackdropText(it, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.alpha(0.74f))
                }
                if (action != null) {
                    Spacer(Modifier.height(4.dp))
                    action()
                }
            }
        }
    }
}

@Composable
fun KnineLoadingState(label: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // A fine gilt stroke, as the test ring draws its progress.
            CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 1.5.dp, color = io.nekohasekai.sfa.compose.screen.dashboard.giltColor())
            BackdropText(label, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
    }
}
