package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.model.SonicConfigCodec
import com.example.system.PermissionManager
import com.example.system.ResourceModeEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `app name matches SONIC branding`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("SONIC", context.getString(R.string.app_name))
    }

    @Test
    fun `versioned JSON config round-trip and security validation`() {
        val defaultBundle = SonicConfigCodec.defaultBundle()
        val encoded = SonicConfigCodec.encodeBundle(defaultBundle)
        val decoded = SonicConfigCodec.decodeAndValidateBundle(encoded)
        assertTrue(decoded.isSuccess)
        assertEquals(28, decoded.getOrThrow().tiles.size)
        assertEquals(defaultBundle.tiles.size, decoded.getOrThrow().tiles.size)
        assertEquals(defaultBundle.widgets.size, decoded.getOrThrow().widgets.size)
        assertEquals("top_full", decoded.getOrThrow().theme.edgeTriggerSideId)
        assertEquals(6, SonicConfigCodec.presetThemes().size)

        val unsafeThemeJson = """
            {"schemaVersion": 1, "name": "Bad", "accentHex": "not_a_color", "secondaryHex": "#2979FF"}
        """.trimIndent()
        assertTrue(SonicConfigCodec.decodeAndValidateTheme(unsafeThemeJson).isFailure)

        assertFalse(SonicConfigCodec.isSafeUrl("javascript:alert(1)"))
        assertTrue(SonicConfigCodec.isSafeUrl("https://example.com/path"))
    }

    @Test
    fun `automatic resource mode activates on selected game and restores on exit`() {
        val selected = setOf("com.dts.freefireth", "com.pubg.imobile")

        val activeState = ResourceModeEvaluator.evaluate(
            foregroundPackage = "com.dts.freefireth",
            selectedPackages = selected,
            autoDetectEnabled = true,
            manualOverride = false,
            appLabelResolver = { if (it == "com.dts.freefireth") "Free Fire" else it }
        )
        assertTrue(activeState.isActive)
        assertEquals("Free Fire", activeState.activeAppName)

        val restoredState = ResourceModeEvaluator.evaluate(
            foregroundPackage = "com.android.launcher",
            selectedPackages = selected,
            autoDetectEnabled = true,
            manualOverride = false,
            appLabelResolver = { it }
        )
        assertFalse(restoredState.isActive)
    }

    @Test
    fun `permission manager reports all required permission entries`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = PermissionManager(context)
        val statuses = pm.getAllStatuses()
        assertEquals(7, statuses.size)
    }

    @Test
    fun `flagship control centre shade preview opens cleanly`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_shade_preview_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("flagship_control_centre_shade").assertIsDisplayed()
        composeRule.onNodeWithText("Mobile Data").assertIsDisplayed()
        composeRule.onNodeWithText("Share Internet").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Obsidian Gold").fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun `control centre navigation across core tabs works cleanly`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("control_centre_list").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_widgets").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("One UI Widget Engine").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_eco").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Smart Resource Mode").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_studio").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Customization Studio").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_system").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Permission & OS Hub").assertIsDisplayed()
    }
}
