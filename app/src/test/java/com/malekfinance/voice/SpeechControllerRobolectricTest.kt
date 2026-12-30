package com.malekfinance.voice

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.malekfinance.ui.FinanceTheme
import com.malekfinance.ui.TextCommandPanel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

/** Exercises the real permission/result controller, not an external speech service. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ar-rYE-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class SpeechControllerRobolectricTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private class Registry : ActivityResultRegistry(), ActivityResultRegistryOwner {
        override val activityResultRegistry: ActivityResultRegistry get() = this
        var permissionCode: Int? = null
        var speechCode: Int? = null
        var speechIntent: Intent? = null
        override fun <I, O> onLaunch(code: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
            when (input) {
                is Intent -> { speechCode = code; speechIntent = input }
                is String -> { assertEquals(Manifest.permission.RECORD_AUDIO, input); permissionCode = code }
                else -> error("Unexpected activity result input")
            }
        }
        fun permission(granted: Boolean) { dispatchResult(requireNotNull(permissionCode), granted) }
        fun transcript(text: String) {
            val data = Intent().putStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS, arrayListOf(text))
            dispatchResult(requireNotNull(speechCode), Activity.RESULT_OK, data)
        }
    }
    private class Owner : LifecycleOwner {
        val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry
    }
    private fun setPanel(provider: Registry, owner: Owner, enabled: androidx.compose.runtime.MutableState<Boolean>, results: MutableList<String>) {
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides provider, LocalLifecycleOwner provides owner) {
                FinanceTheme { TextCommandPanel(enabled.value, results::add, capabilityProbe = { SpeechCapabilities(34, true) }) }
            }
        }
    }

    @Test fun grantedPermissionLaunchesYemeniIntentAndConsumesResultOnce() {
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.RECORD_AUDIO)
        val provider = Registry(); val owner = Owner(); val results = mutableListOf<String>()
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        setPanel(provider, owner, mutableStateOf(true), results)
        compose.onNodeWithTag("horizon-microphone").performClick()
        compose.waitForIdle()
        assertEquals(RecognizerIntent.ACTION_RECOGNIZE_SPEECH, provider.speechIntent?.action)
        assertEquals("ar-YE", provider.speechIntent?.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE))
        compose.runOnIdle { provider.transcript("صرفت 100 ريال"); provider.transcript("صرفت 999 ريال") }
        assertEquals(listOf("صرفت 100 ريال"), results)
    }

    @Test fun permissionResultWaitsForResumeAndDenialNeverLaunchesSpeech() {
        shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(Manifest.permission.RECORD_AUDIO)
        val provider = Registry(); val owner = Owner(); val results = mutableListOf<String>()
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        setPanel(provider, owner, mutableStateOf(true), results)
        compose.onNodeWithTag("horizon-microphone").performClick()
        compose.waitForIdle()
        assertTrue(provider.permissionCode != null)
        compose.runOnIdle { provider.permission(false) }
        compose.waitForIdle()
        assertNull(provider.speechIntent)
        compose.onNodeWithTag("horizon-microphone").performClick()
        compose.runOnIdle {
            owner.registry.currentState = Lifecycle.State.STARTED
            shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.RECORD_AUDIO)
            provider.permission(true)
        }
        compose.waitForIdle()
        assertNull(provider.speechIntent)
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.waitForIdle()
        assertEquals("ar-YE", provider.speechIntent?.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE))
        assertTrue(results.isEmpty())
    }

    @Test fun resultAfterPanelDisabledIsIgnored() {
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.RECORD_AUDIO)
        val provider = Registry(); val owner = Owner(); val results = mutableListOf<String>(); val enabled = mutableStateOf(true)
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        setPanel(provider, owner, enabled, results)
        compose.onNodeWithTag("horizon-microphone").performClick()
        compose.waitForIdle()
        compose.runOnIdle { enabled.value = false }
        compose.waitForIdle()
        compose.runOnIdle { provider.transcript("صرفت 100 ريال") }
        compose.waitForIdle()
        assertTrue(results.isEmpty())
    }
}
