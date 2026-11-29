package com.saroswatroy.nudge

import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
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
        val full = instrumentation.uiAutomation.takeScreenshot() ?: return
        val scale = 540f / full.width
        val bitmap = Bitmap.createScaledBitmap(full, 540, (full.height * scale).toInt(), true)
        val dir = File(instrumentation.targetContext.filesDir, "shots").apply { mkdirs() }
        File(dir, "$name.jpg").outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 72, it) }
    }

    @Test
    fun mainFlows() {
        shot("01_today_empty")

        rule.onNodeWithText("New nudge", useUnmergedTree = true).performClick()
        rule.waitForIdle()
        rule.onNode(hasSetTextAction()).performTextInput("Call mum tomorrow at 6pm")
        shot("02_new_nudge_sheet")
        rule.onNode(hasSetTextAction()).performImeAction()
        rule.waitForIdle()

        rule.onNodeWithText("New nudge", useUnmergedTree = true).performClick()
        rule.waitForIdle()
        rule.onNode(hasSetTextAction()).performTextInput("Stand-up every weekday at 9:30")
        rule.onNode(hasSetTextAction()).performImeAction()
        rule.waitForIdle()

        rule.onNodeWithText("New nudge", useUnmergedTree = true).performClick()
        rule.waitForIdle()
        rule.onNode(hasSetTextAction()).performTextInput("Buy oat milk")
        rule.onNode(hasSetTextAction()).performImeAction()
        rule.waitForIdle()

        rule.onNodeWithText("Call mum", useUnmergedTree = true).assertIsDisplayed()
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Buy oat milk"))
        rule.onNodeWithText("Buy oat milk", useUnmergedTree = true).assertIsDisplayed()
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Call mum"))
        shot("03_today_with_items")

        rule.onNodeWithText("Call mum", useUnmergedTree = true).performClick()
        rule.waitForIdle()
        shot("04_edit_sheet")
        rule.onNodeWithText("Cancel", useUnmergedTree = true).performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Edit nudge", useUnmergedTree = true).assertDoesNotExist()

        rule.onNodeWithText("Lists", useUnmergedTree = true).performClick()
        shot("05_lists")

        rule.onNodeWithText("Personal", useUnmergedTree = true).performClick()
        shot("06_list_detail")
        rule.onNodeWithContentDescriptionSafe("Back")

        rule.onNodeWithText("Settings", useUnmergedTree = true).performClick()
        shot("07_settings")

        rule.onNodeWithText("Today", useUnmergedTree = true).performClick()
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
