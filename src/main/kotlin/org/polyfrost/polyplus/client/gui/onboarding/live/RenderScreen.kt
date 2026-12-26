package org.polyfrost.polyplus.client.gui.onboarding.live

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import net.minecraft.client.Minecraft
import org.polyfrost.compose.backend.drawPoly

/** [inWorld] screens are seen over a world; the rest are seen from the title screen, over its panorama */
internal enum class RenderScreenKind(val inWorld: Boolean = false) {
    PAUSE(true),
    OPTIONS,
    INVENTORY(true),
    WORLDS,
    CONNECTING,
    REALMS,
    LOADING,
    BACKDROP,
    TITLE,
}

/**
 * Captured with a see-through background so a live world can show behind it, as it does in game. Only the newest
 * capture path keeps the picture's transparency; older ones draw the title panorama behind instead
 */
internal val RenderScreenKind.overWorld: Boolean
    //? if >= 26.1 {
    get() = this == RenderScreenKind.PAUSE
    //?} else
    /*get() = false*/

@Composable
internal fun RenderScreenPreview(
    kind: RenderScreenKind,
    modifier: Modifier,
    overlay: (@Composable BoxScope.(guiUnit: Dp) -> Unit)? = null,
) {
    val capture = remember { RenderScreenCapture() }
    DisposableEffect(capture) {
        RenderScreenCaptures.add(capture)
        onDispose { capture.close() }
    }
    SideEffect { capture.kind = kind }
    val frameNanos by produceState(0L) { while (true) withFrameNanos { value = it } }
    Box(modifier) {
        Box(
            Modifier.fillMaxSize().drawBehind {
                if (frameNanos == 0L) return@drawBehind
                capture.lastDrawNanos = System.nanoTime()
                val cw = capture.contentWidth.toFloat()
                val ch = capture.contentHeight.toFloat()
                if (cw <= 0f || ch <= 0f) return@drawBehind
                val fit = minOf(size.width / cw, size.height / ch)
                val w = cw * fit
                val h = ch * fit
                val x = (size.width - w) / 2f
                val y = (size.height - h) / 2f
                capture.wantedWidth = w
                drawPoly { capture.draw(it, x, y, w, h) }
            },
        )
        if (overlay != null) GuiOverlay(overlay)
    }
}

@Composable
private fun GuiOverlay(overlay: @Composable BoxScope.(guiUnit: Dp) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val window = Minecraft.getInstance().window
        val windowWidth = window.width.toFloat()
        val windowHeight = window.height.toFloat()
        val guiWidth = window.guiScaledWidth
        if (windowWidth <= 0f || windowHeight <= 0f || guiWidth <= 0) return@BoxWithConstraints
        val fit = minOf(maxWidth.value / windowWidth, maxHeight.value / windowHeight)
        val width = windowWidth * fit
        val height = windowHeight * fit
        Box(Modifier.offset(((maxWidth.value - width) / 2f).dp, ((maxHeight.value - height) / 2f).dp).size(width.dp, height.dp)) {
            overlay((width / guiWidth).dp)
        }
    }
}
