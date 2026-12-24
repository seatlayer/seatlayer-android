package io.seatlayer.android.compose

import android.view.View
import android.view.ViewGroup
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

/**
 * The same with every window on the screen, for a list that opens in its own.
 *
 * A dialog as high as the screen is first measured one pixel higher, which tells it
 * to fill the screen. Now and then it keeps that height until its next layout.
 */
@OptIn(ExperimentalRoborazziApi::class)
internal fun ComposeTestRule.captureScreenReference(name: String) {
    val path = referencePath(name)
    waitForIdle()
    heights("1-before", name)
    WindowInspector.getGlobalWindowViews().forEach { it.layOutAgain() }
    waitForIdle()
    heights("2-after", name)
    captureScreenRoboImage(path)
}

/** Measures this window and all it holds anew, whatever they answered before. */
private fun View.layOutAgain() {
    forceLayout()
    if (this is ViewGroup) for (index in 0 until childCount) getChildAt(index).layOutAgain()
    if (parent !is View) requestLayout()
}

private fun referencePath(name: String): String {
    val path = "src/test/snapshots/$name.png"
    val recording = System.getProperty("roborazzi.test.record") == "true"
    assumeTrue("$path is not recorded yet", recording || File(path).exists())
    return path
}

private fun heights(moment: String, name: String) {
    var child: View = WindowInspector.getGlobalWindowViews().last()
    var highest = 0
    while (true) {
        highest = maxOf(highest, child.measuredHeight)
        child = (child as? ViewGroup)?.getChildAt(0) ?: break
    }
    File("build/windows.txt").appendText("$name $moment $highest\n")
}
