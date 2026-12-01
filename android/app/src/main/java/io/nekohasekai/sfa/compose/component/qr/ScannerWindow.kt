package io.nekohasekai.sfa.compose.component.qr

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.theme.KoneSerif
import io.nekohasekai.sfa.compose.theme.LocalBackdrop
import io.nekohasekai.sfa.compose.theme.LocalWallpaperOverlay

internal data class ScannerColors(val paper: Color, val ink: Color) {
    val secondary get() = ink.copy(alpha = 0.74f)
}

@Composable
internal fun ScannerWindow(title: String, camera: Boolean, onDismiss: () -> Unit,
                           content: @Composable (ScannerColors) -> Unit) {
    val dark = camera || isSystemInDarkTheme()
    val colors = if (dark) ScannerColors(Color(0xFF141516), Color(0xFFF5F5F2))
                 else ScannerColors(Color(0xFFF7F6F2), Color(0xFF242526))
    val wallpaper = LocalWallpaperOverlay.current
    DisposableEffect(wallpaper) {
        wallpaper?.let { it.opaqueWindows.intValue++ }
        onDispose { wallpaper?.let { it.opaqueWindows.intValue-- } }
    }
    Dialog(onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val view = LocalView.current
        val window = (view.parent as? DialogWindowProvider)?.window
        SideEffect {
            if (window != null) {
                val bars = WindowCompat.getInsetsController(window, view)
                bars.isAppearanceLightStatusBars = !dark
                bars.isAppearanceLightNavigationBars = !dark
            }
        }
        val scheme = MaterialTheme.colorScheme.copy(
            surface = colors.paper, onSurface = colors.ink, onSurfaceVariant = colors.secondary,
            surfaceContainer = colors.paper, primary = colors.ink,
        )
        CompositionLocalProvider(LocalContentColor provides colors.ink, LocalBackdrop provides null) {
            MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography) {
                Box(Modifier.fillMaxSize().background(colors.paper).windowInsetsPadding(WindowInsets.safeDrawing)
                    .semantics { paneTitle = title }) { content(colors) }
            }
        }
    }
}

@Composable
internal fun ScannerHeading(title: String, colors: ScannerColors, onClose: () -> Unit, shade: Color,
                            trailing: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Brush.verticalGradient(
            listOf(shade, shade.copy(alpha = shade.alpha * 0.45f))))
        .heightIn(min = 54.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClose) {
            Icon(Icons.Default.Close, stringResource(R.string.close), Modifier.size(20.dp), tint = colors.ink)
        }
        Text(title, Modifier.weight(1f).padding(start = 2.dp).semantics { heading() }, fontFamily = KoneSerif,
            color = colors.ink, fontSize = 22.sp, lineHeight = 29.sp)
        trailing()
    }
}
