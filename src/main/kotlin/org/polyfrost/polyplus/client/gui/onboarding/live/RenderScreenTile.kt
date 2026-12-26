package org.polyfrost.polyplus.client.gui.onboarding.live

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import org.polyfrost.compose.minecraft.render.TextureRenderer
import org.polyfrost.compose.render.RenderContext
import org.slf4j.LoggerFactory
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import com.mojang.blaze3d.pipeline.RenderTarget
//? if < 26.1 {
/*import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL30
import org.polyfrost.compose.minecraft.render.OffscreenTarget
import org.polyfrost.compose.minecraft.render.RenderTargetFbo
*///?}

internal val RENDER_SCREEN_LOG = LoggerFactory.getLogger("polyplus/render-screen")

/** When a picture of a screen is taken again; each version draws and keeps it its own way */
internal abstract class RenderScreenTile {
    var kind: RenderScreenKind = RenderScreenKind.PAUSE

    @Volatile
    var lastDrawNanos = 0L

    @Volatile
    var wantedWidth = 0f

    var contentWidth = 0
        private set
    var contentHeight = 0
        private set
    private var hasContent = false

    @Volatile
    var closed = false
        private set

    private var screen: Screen? = null
    protected var screenKind: RenderScreenKind? = null
        private set
    private var failures = 0
    private var retryAtNanos = 0L
    var capturedNanos = 0L
        private set

    //? if >= 26.1 {
    protected abstract val target: RenderTarget?
    //?} else {
    /*private var tile: OffscreenTarget? = null
    private val target: RenderTarget? get() = tile?.target
    *///?}

    protected abstract fun create(mc: Minecraft): Screen?

    protected abstract fun captureInto(main: RenderTarget, shared: RenderScreenShared)

    fun close() {
        closed = true
    }

    open fun release() {
        hasContent = false
        screen = null
        screenKind = null
        //? if < 26.1 {
        /*tile?.dispose()
        tile = null
        *///?}
    }

    fun due(now: Long): Boolean {
        if (closed || now < retryAtNanos || now - lastDrawNanos > IDLE_NANOS) return false
        return !hasContent || screenKind != kind || now - capturedNanos >= REFRESH_NANOS || tileWidthFor(contentWidth) != target?.width
    }

    fun capture(main: RenderTarget, shared: RenderScreenShared) {
        val now = System.nanoTime()
        capturedNanos = now
        runCatching { captureInto(main, shared) }
            .onSuccess { failures = 0 }
            .onFailure { fail(now, it, shared) }
    }

    fun draw(ctx: RenderContext, x: Float, y: Float, width: Float, height: Float) {
        if (!hasContent || width <= 0f || height <= 0f) return
        val target = target ?: return
        val textures = ctx.renderer as? TextureRenderer ?: return
        textures.texture(target, x, y, width, height, 0f, 1f, 1f, 0f, 1f)
    }

    private fun fail(now: Long, error: Throwable, shared: RenderScreenShared) {
        if (failures == 0) RENDER_SCREEN_LOG.warn("[render-screen] capture of {} failed, retrying shortly", kind, error)
        else RENDER_SCREEN_LOG.debug("[render-screen] capture of {} failed again", kind, error)
        failures++
        retryAtNanos = now + (RETRY_NANOS shl (failures - 1).coerceAtMost(RETRY_MAX_SHIFT))
        shared.resetRenderer()
    }

    /** The screen to picture, made once and kept until another kind is asked for */
    protected fun screenFor(width: Int, height: Int): Screen? {
        val kept = screen?.takeIf { screenKind == kind }
        if (kept != null && kept.width == width && kept.height == height) return kept
        val shown = kept ?: create(Minecraft.getInstance()) ?: return null
        shown.initAt(width, height)
        screen = shown
        screenKind = kind
        return shown
    }

    protected fun tileWidthFor(full: Int): Int = ceil(wantedWidth * TILE_OVERSAMPLE).toInt().coerceIn(1, full)

    protected fun tileHeightFor(width: Int, main: RenderTarget): Int = (width.toLong() * main.height / main.width).toInt().coerceAtLeast(1)

    protected fun captured(main: RenderTarget) {
        contentWidth = main.width
        contentHeight = main.height
        hasContent = true
    }

    //? if < 26.1 {
    /*protected fun keep(main: RenderTarget, picture: RenderTarget) {
        val width = tileWidthFor(main.width)
        val offscreen = tile ?: OffscreenTarget().also { tile = it }
        if (!offscreen.resolve(width, tileHeightFor(width, main))) return
        if (downsample(picture, offscreen.target ?: return)) captured(main)
    }

    private fun downsample(source: RenderTarget, target: RenderTarget): Boolean {
        val from = RenderTargetFbo.getFboId(source)
        val to = RenderTargetFbo.getFboId(target)
        if (from <= 0 || to <= 0) return false
        val read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING)
        val drawn = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING)
        val scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST)
        if (scissor) GL11.glDisable(GL11.GL_SCISSOR_TEST)
        try {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from)
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, to)
            GL30.glBlitFramebuffer(0, 0, source.width, source.height, 0, 0, target.width, target.height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR)
        } finally {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read)
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawn)
            if (scissor) GL11.glEnable(GL11.GL_SCISSOR_TEST)
        }
        return true
    }
    *///?}

    private companion object {
        const val IDLE_NANOS = 250_000_000L
        const val REFRESH_NANOS = 1_000_000_000L
        const val RETRY_NANOS = 500_000_000L
        const val RETRY_MAX_SHIFT = 4
        const val TILE_OVERSAMPLE = 1.5f
    }
}

internal fun Screen.initAt(width: Int, height: Int) {
    //? if >= 1.21.11 {
    init(width, height)
    //?} else
    /*init(Minecraft.getInstance(), width, height)*/
}

/** Where the player in the inventory picture looks, as their head sways slowly */
internal class IdleLook {
    private val startNanos = System.nanoTime()
    val seconds: Double get() = (System.nanoTime() - startNanos) / NANOS_PER_SECOND
    val sideways: Double get() = sin(seconds * SWAY_SPEED) * SWAY_REACH
    val vertical: Double get() = NOD_BASE + cos(seconds * NOD_SPEED) * NOD_REACH

    private companion object {
        const val NANOS_PER_SECOND = 1_000_000_000.0
        const val SWAY_SPEED = 0.9
        const val SWAY_REACH = 1.2
        const val NOD_SPEED = 0.6
        const val NOD_BASE = -0.35
        const val NOD_REACH = 0.25
    }
}

//? if < 26.1 {
/*private val notedSkips = HashSet<String>()

private fun skipInventory(reason: String): LivePlayerAvatar? {
    if (notedSkips.add(reason)) RENDER_SCREEN_LOG.info("[render-screen] inventory capture skipped: {}", reason)
    return null
}

internal fun inventoryAvatar(): LivePlayerAvatar? {
    val level = LivePlayerAvatars.level() ?: return skipInventory("no lobby level")
    val avatar = LivePlayerAvatars.player(level) ?: return skipInventory("no avatar")
    avatar.shownSkin = LivePlayerSkins.base()
    return avatar
}
*///?}

internal object RenderScreenCaptures : LivePreviewFrame {
    private val tiles = mutableListOf<RenderScreenCapture>()
    private var shared: RenderScreenShared? = null

    fun add(capture: RenderScreenCapture) {
        if (tiles.isEmpty()) LivePreviewFrames.register(this)
        tiles += capture
    }

    override fun render(main: RenderTarget) {
        tiles.filter { it.closed }.forEach {
            it.release()
            tiles -= it
        }
        if (tiles.isEmpty()) {
            shared?.close()
            shared = null
            LivePreviewFrames.unregister(this)
            return
        }
        val now = System.nanoTime()
        val next = tiles.filter { it.due(now) }.minByOrNull { it.capturedNanos } ?: return
        next.capture(main, shared ?: RenderScreenShared().also { shared = it })
    }
}
