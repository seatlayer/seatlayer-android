package io.seatlayer.android.compose

import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import org.junit.Assume.assumeTrue

/**
 * Compares the whole screen with the reference image [name], or records it.
 *
 * Reference images are recorded on the runner that compares them, so a new test
 * has none until its first recording is committed. It is skipped until then.
 */
internal fun ComposeTestRule.captureReference(name: String) {
    val path = "src/test/snapshots/$name.png"
    val recording = System.getProperty("roborazzi.test.record") == "true"
    assumeTrue("$path is not recorded yet", recording || File(path).exists())
    onRoot().captureRoboImage(path)
}
