package io.nekohasekai.sfa

import android.content.Context
import android.util.Log
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.printToLog
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.nekohasekai.sfa.compose.MainActivity
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketTimeoutException
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith

/** Exercises the standard unbound share App; never replaces its Application, Activity or content. */
@RunWith(AndroidJUnit4::class)
class FullAppFlowTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    private val targetContext get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val managementPreferences get() = targetContext.getSharedPreferences("kone_managed", Context.MODE_PRIVATE)

    private val unboundOnly = object : ExternalResource() {
        override fun before() {
            assertTrue("Run the standard share variant, not the owner variant", BuildConfig.KONE_ACTIVATION)
            assertEquals("Run the standard share package, without the preview flag", "cc.txwd.kone", targetContext.packageName)
            assertEquals("The production Application must run", Application::class.java, targetContext.applicationContext.javaClass)
            assertTrue("These local-input cases require a build without a built-in console", BuildConfig.KONE_CONSOLE.isBlank())
            // Inspect key presence only. Do not read/decrypt credentials, unbind or clear existing data.
            assertFalse("Refusing to run against an existing binding", managementPreferences.contains("credential"))
            assertFalse("Refusing to inspect a previously saved management endpoint", managementPreferences.contains("endpoint"))
        }
    }

    private val report = object : TestWatcher() {
        override fun succeeded(description: Description) {
            Log.i(TAG, JSONObject().put("test", description.methodName).put("outcome", "passed").toString())
        }

        override fun failed(error: Throwable, description: Description) {
            Log.e(TAG, JSONObject().put("test", description.methodName).put("outcome", "failed")
                .put("type", error.javaClass.simpleName).toString())
            // This watcher is inside the Compose rule, so the real Activity still exists here.
            runCatching { Log.e(TAG, rootState().put("event", "failure_root_state").toString()) }
                .onFailure { Log.e(TAG, "View probe unavailable: ${it.javaClass.simpleName}") }
            runCatching { compose.onRoot(useUnmergedTree = true).printToLog(TAG) }
                .onFailure { Log.e(TAG, "Semantics unavailable: ${it.javaClass.simpleName}") }
        }
    }

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(unboundOnly).around(compose).around(report)

    private fun text(id: Int) = compose.activity.getString(id)
    private fun keyField() = compose.onNodeWithText(text(R.string.kone_activation_key))
    private fun serviceField() = compose.onNodeWithText(text(R.string.kone_activation_service))
    private fun startAction() = compose.onNodeWithText(text(R.string.kone_activation_start))

    private fun rootState(): JSONObject {
        val activity = compose.activity
        return compose.runOnUiThread {
            var composeViews = 0
            fun visit(view: View) {
                if (view.isAttachedToWindow && view.javaClass.name == "androidx.compose.ui.platform.AndroidComposeView") composeViews++
                if (view is ViewGroup) for (index in 0 until view.childCount) visit(view.getChildAt(index))
            }
            visit(activity.window.decorView)
            JSONObject().put("attached_compose_views", composeViews)
                .put("activity_state", activity.lifecycle.currentState.name)
                .put("activity_finishing", activity.isFinishing)
                .put("test_clock_ms", compose.mainClock.currentTime)
        }
    }

    private fun settleUi(milliseconds: Long = 960L) {
        // Advance finite entrance/error transitions without waiting for every decorative frame.
        // This controls functional-test time; it does not measure real animation performance.
        repeat(2) {
            compose.mainClock.advanceTimeBy(milliseconds / 2)
            compose.waitForIdle()
        }
    }

    private fun awaitActivation() {
        // The real Theme schedules frames and asynchronous wallpaper work. Automatic clock
        // advancement must not turn finding a field into waiting for all background motion.
        compose.mainClock.autoAdvance = false
        val keyLabel = text(R.string.kone_activation_key)
        var sawComposeView = false
        compose.waitUntil(20_000) {
            compose.mainClock.advanceTimeByFrame()
            val root = rootState()
            if (root.getInt("attached_compose_views") == 0) {
                false
            } else {
                if (!sawComposeView) {
                    sawComposeView = true
                    Log.i(TAG, root.put("event", "compose_view_attached").toString())
                }
                // Do not swallow an idling failure as though the activation root were missing.
                compose.onAllNodes(hasText(keyLabel)).fetchSemanticsNodes().isNotEmpty()
            }
        }
        settleUi()
        Log.i(TAG, rootState().put("event", "activation_fields_found").toString())
        keyField().assertIsDisplayed()
        serviceField().assertIsDisplayed()
    }

    private fun assertStillUnbound() {
        assertFalse("No binding may be created by an input-only flow", managementPreferences.contains("credential"))
        assertFalse("Unsubmitted input must not become a saved management endpoint", managementPreferences.contains("endpoint"))
    }

    @Test
    fun unboundLaunchShowsTheRealActivationGate() {
        awaitActivation()
        assertEquals(Lifecycle.State.RESUMED, compose.activityRule.scenario.state)
        assertFalse(compose.activity.isFinishing)
        assertFalse(compose.activity.isDestroyed)
        assertEquals("", keyField().fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        assertEquals("", serviceField().fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        startAction().assertIsNotEnabled()
        compose.onAllNodes(hasText(text(R.string.title_dashboard))).assertCountEquals(0)
        assertStillUnbound()
    }

    @Test
    fun incompleteInviteIsRejectedLocallyWithoutAClaimConnection() {
        awaitActivation()
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { endpoint ->
            serviceField().performTextInput("http://127.0.0.1:${endpoint.localPort}")
            settleUi(320)
            keyField().performTextInput("short")
            settleUi(320)
            startAction().assertIsEnabled().performClick()
            settleUi()
            compose.onNodeWithText(text(R.string.kone_activation_incomplete_key)).assertIsDisplayed()
            startAction().assertIsEnabled()
            assertEquals("short", keyField().fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
            compose.onAllNodes(hasText(text(R.string.endpoint_verifying))).assertCountEquals(0)
            endpoint.soTimeout = 750
            val unexpected = try { endpoint.accept() } catch (_: SocketTimeoutException) { null }
            unexpected?.close()
            assertNull("Incomplete input must not open even a loopback claim connection", unexpected)
        }
        assertStillUnbound()
    }

    @Test
    fun recreatingTheActivityDropsUnsavedInputAndTransientErrors() {
        awaitActivation()
        serviceField().performTextInput("https://")
        settleUi(320)
        keyField().performTextInput("short")
        settleUi(320)
        startAction().assertIsEnabled().performClick()
        settleUi()
        compose.onNodeWithText(text(R.string.kone_activation_invalid_url)).performScrollTo().assertIsDisplayed()
        val previousActivity = compose.activity
        compose.activityRule.scenario.recreate()
        awaitActivation()
        assertNotSame(previousActivity, compose.activity)
        // Production fields/errors use remember, not rememberSaveable. No invite is persisted.
        assertEquals("", keyField().fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        assertEquals("", serviceField().fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        compose.onAllNodes(hasText(text(R.string.kone_activation_invalid_url))).assertCountEquals(0)
        startAction().assertIsNotEnabled()
        assertStillUnbound()
    }

    private companion object {
        const val TAG = "KOneFullAppFlow"
    }
}
