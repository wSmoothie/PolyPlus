package org.polyfrost.polyplus.client.gui.onboarding.live

//? if > 1.8.9 && < 26.1 {
/*import com.mojang.blaze3d.pipeline.RenderTarget
import com.mojang.blaze3d.platform.Lighting
import com.mojang.blaze3d.systems.RenderSystem
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.Screen
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL30
import org.polyfrost.compose.minecraft.render.OffscreenTarget
import org.polyfrost.compose.minecraft.render.RenderTargetFbo
import org.polyfrost.compose.minecraft.render.GuiTargetRedirect
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.gui.MainMenuReplacement
//? if >= 1.21.11 {
import net.minecraft.client.renderer.fog.FogRenderer
//?} else {
/^import com.mojang.blaze3d.vertex.VertexSorting
import org.joml.Matrix4f
^///?}

internal class RenderScreenCapture : RenderScreenTile() {
    private var backdrop: Screen? = null

    override fun release() {
        super.release()
        backdrop = null
    }

    override fun captureInto(main: RenderTarget, shared: RenderScreenShared) {
        val mc = Minecraft.getInstance()
        val window = mc.window
        if (main.width <= 0 || main.height <= 0 || window.width != main.width || window.height != main.height) return
        val shown = screenFor(window.guiScaledWidth, window.guiScaledHeight) ?: return
        val scratch = shared.scratch(main.width, main.height) ?: return
        val backdrop = backdropFor(window.guiScaledWidth, window.guiScaledHeight)
        // Vanilla only draws its menu panorama with no world loaded, and the onboarding's live scene loads one
        val level = mc.level
        if (!kind.inWorld) mc.level = null
        MainMenuReplacement.drawingVanillaPreview = true
        val drawn = try {
            shared.renderScreen(mc, backdrop, shown, scratch)
        } finally {
            MainMenuReplacement.drawingVanillaPreview = false
            mc.level = level
        }
        if (drawn) keep(main, scratch)
    }

    override fun create(mc: Minecraft): Screen? = when (kind) {
        RenderScreenKind.PAUSE -> RenderScreenPause()
        RenderScreenKind.OPTIONS -> RenderScreenOptions(mc.options)
        RenderScreenKind.INVENTORY -> inventoryAvatar()?.let(::RenderScreenInventory)
        RenderScreenKind.WORLDS -> RenderScreenVanilla.worlds(mc)
        RenderScreenKind.CONNECTING -> RenderScreenVanilla.connecting()
        RenderScreenKind.REALMS -> RenderScreenVanilla.realms()
        RenderScreenKind.LOADING -> RenderScreenLoading()
        RenderScreenKind.BACKDROP -> RenderScreenBackdrop()
        RenderScreenKind.TITLE -> TitleScreen(false)
    }

    private fun backdropFor(width: Int, height: Int): Screen? {
        if (kind != RenderScreenKind.CONNECTING) return null
        val shown = backdrop ?: RenderScreenBackdrop().also { backdrop = it }
        if (shown.width != width || shown.height != height) shown.initAt(width, height)
        return shown
    }
}

internal class RenderScreenShared {
    private val scratchTarget = OffscreenTarget()
    //? if >= 1.21.11
    private val gui = RenderScreenGui()

    fun scratch(width: Int, height: Int): RenderTarget? =
        if (scratchTarget.resolve(width, height)) scratchTarget.target else null

    fun renderScreen(mc: Minecraft, backdrop: Screen?, shown: Screen, scratch: RenderTarget): Boolean {
        val savedRedirect = GuiTargetRedirect.target
        GuiTargetRedirect.target = null
        val savedMain = mc.mainRenderTarget
        val blur = mc.options.menuBackgroundBlurriness()
        val savedBlur = blur.get()
        val watermark = PolyPlusConfig.watermarkEnabled
        val readBinding = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING)
        val drawBinding = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING)
        val viewport = IntArray(VIEWPORT_SIZE).also { GL11.glGetIntegerv(GL11.GL_VIEWPORT, it) }
        //? if < 1.21.11 {
        /^val bound = RenderTargetFbo.saveBoundTarget()
        val clearColor = FloatArray(VIEWPORT_SIZE).also { GL11.glGetFloatv(GL11.GL_COLOR_CLEAR_VALUE, it) }
        ^///?} else {
        val projection = RenderSystem.getProjectionMatrixBuffer()
        val projectionType = RenderSystem.getProjectionType()
        //?}
        mc.mainRenderTarget = scratch
        blur.set(0)
        PolyPlusConfig.watermarkEnabled = false
        try {
            if (!clear(scratch)) return false
            drawScreen(mc, backdrop, shown)
        } finally {
            PolyPlusConfig.watermarkEnabled = watermark
            blur.set(savedBlur)
            mc.mainRenderTarget = savedMain
            GuiTargetRedirect.target = savedRedirect
            //? if < 1.21.11 {
            /^RenderTargetFbo.restoreBoundTarget(bound)
            RenderSystem.clearColor(clearColor[0], clearColor[1], clearColor[2], clearColor[3])
            ^///?} else {
            projection?.let { RenderSystem.setProjectionMatrix(it, projectionType) }
            //?}
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readBinding)
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawBinding)
            GL11.glViewport(viewport[0], viewport[1], viewport[2], viewport[3])
        }
        return true
    }

    private fun clear(scratch: RenderTarget): Boolean {
        //? if >= 1.21.11 {
        val color = scratch.colorTexture ?: return false
        val depth = scratch.depthTexture ?: return false
        RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(color, OPAQUE_BLACK, depth, 1.0)
        //?} else {
        /^resetState()
        scratch.setClearColor(0f, 0f, 0f, 1f)
        scratch.clear(Minecraft.ON_OSX)
        scratch.bindWrite(true)
        ^///?}
        return true
    }

    //? if < 1.21.11 {
    /^private fun resetState() {
        RenderSystem.disableScissor()
        RenderSystem.colorMask(true, true, true, true)
        RenderSystem.depthMask(true)
        RenderSystem.enableDepthTest()
        RenderSystem.depthFunc(GL11.GL_LEQUAL)
        RenderSystem.enableCull()
        RenderSystem.disableBlend()
        RenderSystem.defaultBlendFunc()
    }
    ^///?}

    private fun drawScreen(mc: Minecraft, backdrop: Screen?, shown: Screen) {
        //? if >= 1.21.11 {
        val partial = mc.deltaTracker.gameTimeDeltaTicks
        gui.state.reset()
        mc.gameRenderer.lighting.setupFor(Lighting.Entry.ITEMS_3D)
        val graphics = GuiGraphics(mc, gui.state, OFF_SCREEN, OFF_SCREEN)
        backdrop?.renderWithTooltipAndSubtitles(graphics, OFF_SCREEN, OFF_SCREEN, partial)
        shown.renderWithTooltipAndSubtitles(graphics, OFF_SCREEN, OFF_SCREEN, partial)
        val renderer = gui.renderer(mc)
        renderer.render(gui.fog().getBuffer(FogRenderer.FogMode.NONE))
        renderer.incrementFrameNumber()
        //?} else {
        /^val partial = mc.timer.gameTimeDeltaTicks
        val window = mc.window
        val projection = Matrix4f().setOrtho(
            0f,
            (window.width / window.guiScale).toFloat(),
            (window.height / window.guiScale).toFloat(),
            0f,
            PROJECTION_NEAR,
            PROJECTION_FAR,
        )
        val savedProjection = Matrix4f(RenderSystem.getProjectionMatrix())
        val savedSorting = RenderSystem.getVertexSorting()
        RenderSystem.setProjectionMatrix(projection, VertexSorting.ORTHOGRAPHIC_Z)
        val modelView = RenderSystem.getModelViewStack()
        modelView.pushMatrix()
        modelView.translation(0f, 0f, GUI_DEPTH)
        RenderSystem.applyModelViewMatrix()
        Lighting.setupFor3DItems()
        try {
            val graphics = GuiGraphics(mc, mc.renderBuffers().bufferSource())
            backdrop?.renderWithTooltip(graphics, OFF_SCREEN, OFF_SCREEN, partial)
            shown.renderWithTooltip(graphics, OFF_SCREEN, OFF_SCREEN, partial)
            graphics.flush()
        } finally {
            modelView.popMatrix()
            RenderSystem.applyModelViewMatrix()
            RenderSystem.setProjectionMatrix(savedProjection, savedSorting)
        }
        ^///?}
    }

    fun resetRenderer() {
        //? if >= 1.21.11
        gui.resetRenderer()
    }

    fun close() {
        resetRenderer()
        scratchTarget.dispose()
    }
}

private const val OFF_SCREEN = -10_000
private const val OPAQUE_BLACK = 0xFF000000.toInt()
private const val PROJECTION_NEAR = 1000f
private const val PROJECTION_FAR = 21000f
private const val GUI_DEPTH = -11000f
private const val VIEWPORT_SIZE = 4
*///?}
