package com.saroswatroy.nudge

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.saroswatroy.nudge.data.Settings
import com.saroswatroy.nudge.ui.SkyIllustration
import com.saroswatroy.nudge.ui.theme.NudgeTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Renders the empty-state sky at six times of day for visual review. */
@RunWith(AndroidJUnit4::class)
class SkyGalleryTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun skyThroughTheDay() {
        val times = listOf(6 * 60 + 30, 9 * 60, 13 * 60, 17 * 60 + 30, 19 * 60 + 40, 23 * 60 + 30)
        rule.setContent {
            NudgeTheme(Settings(theme = 2)) {
                Column(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(28.dp)
                ) {
                    times.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                            pair.forEach { m ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    SkyIllustration(m, Modifier.size(150.dp))
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        "%02d:%02d".format(m / 60, m % 60),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(2_000)
        Thread.sleep(800)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: return
        val dir = File(instrumentation.targetContext.filesDir, "showcase").apply { mkdirs() }
        File(dir, "10_sky_gallery.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
