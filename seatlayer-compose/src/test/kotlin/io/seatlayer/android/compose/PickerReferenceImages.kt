package io.seatlayer.android.compose

import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import org.junit.Assume.assumeTrue

/**
 * Compares the whole screen with the reference image [name], or records it.
 *
 * Reference images are recorded on the runner that compares them, so a new test
 * has none until its first recording is committed. It is skipped until then.
 */
internal fun ComposeTestRule.captureReference(name: String) {
    onRoot().captureRoboImage(referencePath(name))
}

/** The same with every window on the screen, for a list that opens in its own. */
@OptIn(ExperimentalRoborazziApi::class)
internal fun ComposeTestRule.captureScreenReference(name: String) {
    val path = referencePath(name)
    waitForIdle()
    captureScreenRoboImage(path)
}

private fun referencePath(name: String): String {
    val path = "src/test/snapshots/$name.png"
    val recording = System.getProperty("roborazzi.test.record") == "true"
    assumeTrue("$path is not recorded yet", recording || File(path).exists())
    return path
}
