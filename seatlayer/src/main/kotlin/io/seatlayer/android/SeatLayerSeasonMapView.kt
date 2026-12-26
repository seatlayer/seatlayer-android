package io.seatlayer.android

import android.content.Context
import android.graphics.Color
import android.util.AttributeSet
import android.widget.FrameLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

/**
 * View host for the Season page.
 *
 * The page draws the Season: its package, dates, map and cart. Place your own
 * bar around it, or use `SeatLayerSeasonPicker` for the ready one.
 */
public class SeatLayerSeasonMapView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {
    private val host = SeatLayerAppShellHost(this, SeatLayerAppShellSurface.Season) { loadAgain?.invoke() }
    private var boundController: SeatLayerSeasonController? = null
    private var loadAgain: (suspend () -> Unit)? = null

    init {
        setBackgroundColor(Color.TRANSPARENT)
    }

    /** The controller the last [load] bound. */
    public val controller: SeatLayerSeasonController?
        get() = boundController

    /**
     * Starts the Season page and awaits its handshake.
     *
     * @param themeMode The side the page opens on. [SeatLayerPickerThemeMode.Auto]
     *   leaves it to the page. Follow a later change with
     *   [SeatLayerSeasonController.setThemeMode].
     * @param resumeLastHold The page takes the place of one that was up: it
     *   opens on the buyer's last hold, or on none, instead of the hold the
     *   configuration opens on.
     */
    public suspend fun load(
        configuration: SeatLayerSeasonConfiguration,
        controller: SeatLayerSeasonController,
        themeMode: SeatLayerPickerThemeMode = SeatLayerPickerThemeMode.Auto,
        resumeLastHold: Boolean = false,
    ): ReadyInfo {
        boundController = controller
        loadAgain = { load(configuration, controller, themeMode, resumeLastHold = true) }
        val pageConfig = buildMap<String, JsonElement> {
            val side = controller.paintedSide?.takeIf { resumeLastHold } ?: themeMode
            if (side != SeatLayerPickerThemeMode.Auto) put("theme", JsonPrimitive(side.raw))
            if (resumeLastHold) {
                put(
                    "initialOperationId",
                    controller.lastHold?.operationId?.let(::JsonPrimitive) ?: JsonNull,
                )
            }
        }
        return host.load(configuration.appShellSpec(), controller.shellTarget, pageConfig)
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        host.replaceLostPage(shown = visibility == VISIBLE)
    }

    /**
     * Lets the page go without asking it: what the buyer holds stays held until
     * the hold runs out. A screen that goes away without a close does this.
     */
    public fun release() {
        host.release()
    }

    /**
     * Tears the page down: a plain, unfinished hold is released first. The
     * controller's commands fail after it.
     */
    public suspend fun destroy() {
        boundController?.destroy()
        withContext(Dispatchers.Main.immediate) { host.release() }
    }
}
