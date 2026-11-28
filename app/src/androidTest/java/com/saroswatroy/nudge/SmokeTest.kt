package com.saroswatroy.nudge

import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Walks the main flows and saves a screenshot of each screen for visual review. */
@RunWith(AndroidJUnit4::class)
class SmokeTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private fun shot(name: String) {
        rule.waitForIdle()
        Thread.sleep(600)
        val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: return
        val dir = File(instrumentation.targetContext.filesDir, "shots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun mainFlows() {
        shot("01_today_empty")

        rule.onNodeWithText("New nudge").performClick()
        rule.waitForIdle()
        rule.onNode(hasSetTextAction()).performTextInput("Call mum tomorrow at 6pm")
        shot("02_new_nudge_sheet")
        rule.onNode(hasSetTextAction()).performImeAction()
        rule.waitForIdle()

        rule.onNodeWithText("New nudge").performClick()
        rule.waitForIdle()
        rule.onNode(hasSetTextAction()).performTextInput("Stand-up every weekday at 9:30")
        rule.onNode(hasSetTextAction()).performImeAction()
        rule.waitForIdle()

        rule.onNodeWithText("New nudge").performClick()
        rule.waitForIdle()
        rule.onNode(hasSetTextAction()).performTextInput("Buy oat milk")
        rule.onNode(hasSetTextAction()).performImeAction()
        rule.waitForIdle()

        rule.onNodeWithText("Call mum").assertIsDisplayed()
        rule.onNodeWithText("Buy oat milk").assertIsDisplayed()
        shot("03_today_with_items")

        rule.onNodeWithText("Call mum").performClick()
        rule.waitForIdle()
        shot("04_edit_sheet")
        rule.onNodeWithText("Cancel").performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Lists").performClick()
        shot("05_lists")

        rule.onNodeWithText("Personal").performClick()
        shot("06_list_detail")
        rule.onNodeWithContentDescriptionSafe("Back")

        rule.onNodeWithText("Settings").performClick()
        shot("07_settings")

        rule.onNodeWithText("Today").performClick()
        val device = UiDevice.getInstance(instrumentation)
        device.setOrientationLeft()
        Thread.sleep(1500)
        shot("08_landscape")
        device.setOrientationNatural()
        Thread.sleep(1000)
        device.unfreezeRotation()
    }

    private fun androidx.compose.ui.test.junit4.AndroidComposeTestRule<*, *>.onNodeWithContentDescriptionSafe(desc: String) {
        runCatching {
            onNode(androidx.compose.ui.test.hasContentDescription(desc)).performClick()
            waitForIdle()
        }
    }
}
