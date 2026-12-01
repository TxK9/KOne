package io.nekohasekai.sfa

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.nekohasekai.sfa.compose.screen.dashboard.KnineImportActions
import io.nekohasekai.sfa.compose.screen.dashboard.ImportBloom
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImportActionsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun eachStopIsOneAccessibleActionAndOnlyTheChosenActionRuns() {
        val calls = mutableListOf<String>()
        val actions = KnineImportActions({ calls.add("paste") }, { calls.add("scan") },
            { calls.add("file") }, { calls.add("manual") }, { calls.add("image") })
        compose.setContent {
            MaterialTheme { ImportBloom(Offset(550f, 100f), actions) { calls.add("dismiss") } }
        }
        listOf(R.string.kone_fan_scan, R.string.kone_fan_paste, R.string.knine_qr_image, R.string.kone_fan_file, R.string.kone_fan_manual).forEach { id ->
            compose.onNodeWithContentDescription(compose.activity.getString(id)).assertIsDisplayed()
        }
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.kone_fan_scan)).performClick()
        compose.runOnIdle { assertEquals(listOf("dismiss", "scan"), calls) }
    }
}
