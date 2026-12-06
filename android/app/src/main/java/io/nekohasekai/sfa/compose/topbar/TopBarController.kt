package io.nekohasekai.sfa.compose.topbar

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue

internal data class TopBarEntry(val key: Any, val content: @Composable () -> Unit)

class TopBarController internal constructor(private val state: MutableState<List<TopBarEntry>>) {
    val current: (@Composable () -> Unit)? get() = state.value.lastOrNull()?.content

    /** How much of the bar shows, read as it is drawn: a sheet rising over the bar's place fades it. */
    var veil: () -> Float by mutableStateOf({ 1f })

    fun set(key: Any, content: @Composable () -> Unit) {
        state.value = state.value.filterNot { it.key == key } + TopBarEntry(key, content)
    }

    fun clear(key: Any) {
        state.value = state.value.filterNot { it.key == key }
    }
}

val LocalTopBarController = compositionLocalOf<TopBarController> {
    error("TopBarController not provided")
}

val LocalScaffoldPadding = compositionLocalOf { PaddingValues() }

@Composable
fun OverrideTopBar(content: @Composable () -> Unit) {
    val controller = LocalTopBarController.current
    val token = remember { Any() }
    val currentContent = rememberUpdatedState(content)
    DisposableEffect(controller, token) {
        controller.set(token) { currentContent.value() }
        onDispose { controller.clear(token) }
    }
}
