package io.nekohasekai.sfa

import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.nekohasekai.sfa.compose.screen.profile.IconSelectionScreen
import io.nekohasekai.sfa.compose.topbar.LocalScaffoldPadding
import io.nekohasekai.sfa.compose.topbar.LocalTopBarController
import io.nekohasekai.sfa.compose.topbar.TopBarController
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class ChineseIconPickerTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun aChineseSearchSelectsTheExistingProfileIconId() {
        val config = Configuration(compose.activity.resources.configuration).apply { setLocale(Locale.SIMPLIFIED_CHINESE) }
        val context = compose.activity.createConfigurationContext(config)
        var chosen: String? = null
        compose.setContent {
            val bar = remember { TopBarController(mutableStateOf(emptyList())) }
            CompositionLocalProvider(LocalConfiguration provides config, LocalContext provides context,
                LocalTopBarController provides bar) {
                MaterialTheme {
                    Scaffold(topBar = { bar.current?.invoke() }) { padding ->
                        CompositionLocalProvider(LocalScaffoldPadding provides padding) {
                            IconSelectionScreen(null, { chosen = it }, {})
                        }
                    }
                }
            }
        }
        compose.onNodeWithContentDescription(context.getString(R.string.search_icons)).performClick()
        compose.onNode(hasSetTextAction()).performTextInput("扫码")
        compose.onNodeWithText("扫码器").performClick()
        compose.runOnIdle { assertEquals("qr_code_scanner", chosen) }
    }
}
