package org.polyfrost.polyplus.client.gui.onboarding.live

//? if >= 26.1 {
import com.mojang.blaze3d.pipeline.RenderTarget
import com.mojang.blaze3d.pipeline.TextureTarget
import com.mojang.blaze3d.platform.Lighting
import com.mojang.blaze3d.systems.RenderSystem
//? if >= 26.4
import net.minecraft.client.renderer.RenderPassLayouts
//? if >= 26.3 {
import com.mojang.renderpearl.api.GpuFormat
import com.mojang.renderpearl.api.textures.FilterMode
//?} elif >= 26.2 {
/*import com.mojang.blaze3d.GpuFormat
import com.mojang.blaze3d.textures.FilterMode
*///?} else {
/*import com.mojang.blaze3d.textures.FilterMode
*///?}
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
//? if < 26.2
/*import net.minecraft.client.renderer.fog.FogRenderer*/
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.renderer.Panorama
import net.minecraft.client.renderer.pipeline.RenderPipelines
import net.minecraft.client.renderer.state.gui.GuiRenderState
import org.joml.Vector4f
import org.polyfrost.compose.minecraft.render.GuiTargetRedirect
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.gui.MainMenuReplacement
import java.util.Optional
import java.util.OptionalDouble
//? if < 26.2
/*import java.util.OptionalInt*/

internal class RenderScreenCapture : RenderScreenTile() {
    private val panorama = Panorama()
    private var tile: TextureTarget? = null
    override val target: RenderTarget? get() = tile

    override fun release() {
        super.release()
        tile?.destroyBuffers()
        tile = null
    }

    override fun captureInto(main: RenderTarget, shared: RenderScreenShared) {
        val mc = Minecraft.getInstance()
        //? if >= 26.2 {
        val window = mc.gameRenderer.gameRenderState().windowRenderState
        //?} else
        /*val window = mc.gameRenderer.gameRenderState.windowRenderState*/
        if (main.width <= 0 || main.height <= 0 || window.width != main.width || window.height != main.height) return
        val shown = screenFor(mc.window.guiScaledWidth, mc.window.guiScaledHeight) ?: return
        extract(mc, shown, shared.state)
        if (!drawGui(mc, main, shared)) return
        val width = tileWidthFor(main.width)
        val height = tileHeightFor(width, main)
        val target = tile?.takeIf { it.width == width && it.height == height } ?: run {
            tile?.destroyBuffers()
            //? if >= 26.3 {
            TextureTarget(TILE_LABEL, width, height, GpuFormat.RGBA8_UNORM, GpuFormat.D32_FLOAT).also { tile = it }
            //?} elif >= 26.2 {
            /*TextureTarget(TILE_LABEL, width, height, true, GpuFormat.RGBA8_UNORM).also { tile = it }
            *///?} else {
            /*TextureTarget(TILE_LABEL, width, height, true).also { tile = it }
            *///?}
        }
        downsample(main, target)
        captured(main)
    }

    private fun downsample(source: RenderTarget, target: TextureTarget) {
        val color = target.colorTexture ?: return
        val depth = target.depthTexture ?: return
        val colorView = target.colorTextureView ?: return
        val sourceView = source.colorTextureView ?: return
        val encoder = RenderSystem.getDevice().createCommandEncoder()
        //? if >= 26.2 {
        encoder.clearColorAndDepthTextures(color, Vector4f(0f, 0f, 0f, 0f), depth, 1.0)
        //~ if >= 26.4 '}, colorView' -> '}, RenderPassLayouts.COLOR_DEPTH, colorView'
        encoder.createRenderPass({ TILE_LABEL }, RenderPassLayouts.COLOR_DEPTH, colorView, Optional.empty(), target.depthTextureView, OptionalDouble.empty()).use { pass ->
        //?} else {
        /*encoder.clearColorAndDepthTextures(color, 0, depth, 1.0)
        encoder.createRenderPass({ TILE_LABEL }, colorView, OptionalInt.empty(), target.depthTextureView, OptionalDouble.empty()).use { pass ->
        *///?}
            //? if >= 26.3 {
            //~ if >= 26.4 'pass.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.TRACY_BLIT))' -> 'pass.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.TRACY_BLIT, RenderPassLayouts.COLOR_DEPTH.subpass(0)))'
            pass.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.TRACY_BLIT, RenderPassLayouts.COLOR_DEPTH.subpass(0)))
            RenderSystem.bindDefaultUniforms(pass)
            pass.setUniform(SAMPLER, sourceView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR))
            //?} else {
            /*pass.setPipeline(RenderPipelines.TRACY_BLIT)
            RenderSystem.bindDefaultUniforms(pass)
            pass.bindTexture(SAMPLER, sourceView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR))
            *///?}
            //? if >= 26.2 {
            pass.draw(BLIT_VERTICES, 1, 0, 0)
            //?} else
            /*pass.draw(0, BLIT_VERTICES)*/
        }
    }

    override fun create(mc: Minecraft): Screen? = when (kind) {
        RenderScreenKind.PAUSE -> RenderScreenPause()
        RenderScreenKind.OPTIONS -> RenderScreenOptions(mc.options, panorama)
        RenderScreenKind.INVENTORY -> RenderScreenInventory.create(panorama)
        RenderScreenKind.WORLDS -> RenderScreenVanilla.worlds(mc)
        RenderScreenKind.CONNECTING -> RenderScreenVanilla.connecting()
        RenderScreenKind.REALMS -> RenderScreenVanilla.realms()
        RenderScreenKind.LOADING -> RenderScreenLoading()
        RenderScreenKind.BACKDROP -> RenderScreenBackdrop(panorama)
        RenderScreenKind.TITLE -> RenderScreenTitle(panorama)
    }

    private fun extract(mc: Minecraft, shown: Screen, state: GuiRenderState) {
        //? if >= 26.2 {
        val mainGui = mc.gameRenderer.gameRenderState().guiRenderState
        //?} else
        /*val mainGui = mc.gameRenderer.gameRenderState.guiRenderState*/
        val mainPanorama = mainGui.panoramaRenderState
        state.reset()
        val noBlur = state.firstStratumAfterBlur
        val graphics = GuiGraphicsExtractor(mc, state, OFF_SCREEN, OFF_SCREEN)
        val watermark = PolyPlusConfig.watermarkEnabled
        PolyPlusConfig.watermarkEnabled = false
        // Vanilla only draws its menu panorama with no world loaded, and the onboarding's live scene loads one
        val level = mc.level
        if (screenKind?.inWorld == false) mc.level = null
        val vanilla = screenKind in OWN_PANORAMA
        MainMenuReplacement.drawingVanillaPreview = vanilla
        try {
            // Vanilla draws its own panorama outside the GUI pass these pictures capture, so the menus built straight from vanilla get the preview's instead
            if (vanilla) panorama.extractInto(graphics, shown.width, shown.height)
            //~ if >= 26.4 'shown.extractRenderStateWithTooltipAndSubtitles(graphics, OFF_SCREEN, OFF_SCREEN, mc.deltaTracker.gameTimeDeltaTicks)' -> 'shown.extractRenderStateWithTooltipAndSubtitles(graphics)'
            shown.extractRenderStateWithTooltipAndSubtitles(graphics)
        } finally {
            MainMenuReplacement.drawingVanillaPreview = false
            mc.level = level
            PolyPlusConfig.watermarkEnabled = watermark
            state.firstStratumAfterBlur = noBlur
            val written = mainGui.panoramaRenderState
            if (written !== mainPanorama) state.panoramaRenderState = written
            mainGui.panoramaRenderState = mainPanorama
        }
    }

    private fun drawGui(mc: Minecraft, main: RenderTarget, shared: RenderScreenShared): Boolean {
        val gui = shared.renderer(mc)
        val seeThrough = screenKind?.overWorld == true
        val color = main.colorTexture ?: return false
        val depth = main.depthTexture ?: return false
        //? if >= 26.2 {
        RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(color, Vector4f(0f, 0f, 0f, if (seeThrough) 0f else 1f), depth, 0.0)
        //?} else
        /*RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(color, if (seeThrough) 0 else OPAQUE_BLACK, depth, 1.0)*/
        val savedLights = RenderSystem.getShaderLights()
        val savedRedirect = GuiTargetRedirect.target
        val savedUiLightmap = mc.gameRenderer.useUiLightmap
        RenderSystem.backupProjectionMatrix()
        GuiTargetRedirect.target = main
        try {
            //? if >= 26.2 {
            mc.gameRenderer.lighting().setupFor(Lighting.Entry.ITEMS_3D)
            mc.gameRenderer.useUiLightmap = true
            gui.render()
            //?} else {
            /*mc.gameRenderer.lighting.setupFor(Lighting.Entry.ITEMS_3D)
            mc.gameRenderer.useUiLightmap = true
            gui.render(shared.fog().getBuffer(FogRenderer.FogMode.NONE))
            *///?}
            gui.endFrame()
        } finally {
            mc.gameRenderer.useUiLightmap = savedUiLightmap
            GuiTargetRedirect.target = savedRedirect
            RenderSystem.restoreProjectionMatrix()
            savedLights?.let { RenderSystem.setShaderLights(it) }
        }
        return true
    }

    private companion object {
        const val TILE_LABEL = "PolyPlus screen tile"
        const val SAMPLER = "InSampler"
        const val BLIT_VERTICES = 3
        const val OFF_SCREEN = -10_000
        val OWN_PANORAMA = setOf(RenderScreenKind.WORLDS, RenderScreenKind.CONNECTING, RenderScreenKind.REALMS)
        //? if < 26.2
        /*const val OPAQUE_BLACK = 0xFF000000.toInt()*/
    }
}

internal typealias RenderScreenShared = RenderScreenGui
//?}
