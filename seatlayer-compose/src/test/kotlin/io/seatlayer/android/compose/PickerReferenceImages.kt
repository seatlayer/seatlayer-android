package io.seatlayer.android.compose

import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inspector.WindowInspector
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
    windows("1-before", name)
    WindowInspector.getGlobalWindowViews().forEach { it.requestLayout() }
    waitForIdle()
    windows("2-asked", name)
    WindowInspector.getGlobalWindowViews().forEach { it.askAnew() }
    waitForIdle()
    windows("3-anew", name)
    captureScreenRoboImage(path)
}

private fun referencePath(name: String): String {
    val path = "src/test/snapshots/$name.png"
    val recording = System.getProperty("roborazzi.test.record") == "true"
    assumeTrue("$path is not recorded yet", recording || File(path).exists())
    return path
}

private fun View.askAnew() {
    forceLayout()
    if (this is ViewGroup) for (i in 0 until childCount) getChildAt(i).askAnew()
    if (parent !is View) requestLayout()
}

private fun windows(moment: String, name: String) {
    val text = WindowInspector.getGlobalWindowViews().joinToString(" | ") { root ->
        var child: View = root
        val height = (root.layoutParams as? WindowManager.LayoutParams)?.height
        val heights = mutableListOf("lp$height")
        while (heights.size < 9) {
            heights += child.javaClass.simpleName + child.height + "/" + child.measuredHeight +
                if (child.isLayoutRequested) "*" else ""
            child = (child as? ViewGroup)?.getChildAt(0) ?: break
        }
        heights.joinToString(">")
    }
    File("build/windows.txt").appendText("$name $moment $text\n")
}
