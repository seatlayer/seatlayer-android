package io.seatlayer.android.compose

import android.os.Looper
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import java.time.Duration
import org.junit.Assume.assumeTrue
import org.robolectric.Shadows.shadowOf

/**
 * Compares the whole screen with the reference image [name], or records it.
 *
 * Reference images are recorded on the runner that compares them, so a new test
 * has none until its first recording is committed. It is skipped until then.
 */
internal fun ComposeTestRule.captureReference(name: String) {
    onRoot().captureRoboImage(referencePath(name))
}

/**
 * The same with every window on the screen, for a list that opens in its own.
 *
 * A window that fills the screen finds its size in its second layout, which waits
 * for a frame of the device rather than of the test's clock.
 */
@OptIn(ExperimentalRoborazziApi::class)
internal fun ComposeTestRule.captureScreenReference(name: String) {
    val path = referencePath(name)
    waitForIdle()
    windows("before", name)
    shadowOf(Looper.getMainLooper()).idleFor(WINDOW_FRAMES)
    waitForIdle()
    windows("after", name)
    captureScreenRoboImage(path)
}

private fun referencePath(name: String): String {
    val path = "src/test/snapshots/$name.png"
    val recording = System.getProperty("roborazzi.test.record") == "true"
    assumeTrue("$path is not recorded yet", recording || File(path).exists())
    return path
}

/** Several frames of the device. */
private val WINDOW_FRAMES = Duration.ofMillis(100)

private fun windows(moment: String, name: String) {
    val type = Class.forName("android.view.WindowManagerGlobal")
    val global = type.getMethod("getInstance").invoke(null)
    val views = type.getDeclaredField("mViews").apply { isAccessible = true }.get(global) as List<*>
    val text = views.filterIsInstance<android.view.View>().joinToString(" | ") { root ->
        var child: android.view.View = root
        val heights = mutableListOf("${root.height}/${root.measuredHeight}${if (root.isLayoutRequested) "*" else ""}")
        while (child is android.view.ViewGroup && child.childCount > 0 && heights.size < 7) {
            child = child.getChildAt(0)
            heights += "${child.height}/${child.measuredHeight}${if (child.isLayoutRequested) "*" else ""}"
        }
        heights.joinToString(">")
    }
    File("build/windows.txt").appendText("$name $moment $text\n")
}
