package org.polyfrost.polyplus.client.gui.onboarding.live

//? if >= 1.21.11 {
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.render.GuiRenderer
import net.minecraft.client.gui.render.pip.GuiBannerResultRenderer
import net.minecraft.client.gui.render.pip.GuiBookModelRenderer
import net.minecraft.client.gui.render.pip.GuiEntityRenderer
import net.minecraft.client.gui.render.pip.GuiProfilerChartRenderer
import net.minecraft.client.gui.render.pip.GuiSkinRenderer
//? if >= 26.1 {
import net.minecraft.client.renderer.state.gui.GuiRenderState
//?} else
/*import net.minecraft.client.gui.render.state.GuiRenderState*/
//? if < 26.2 {
/*import com.mojang.blaze3d.systems.RenderSystem
import net.minecraft.client.gui.render.pip.GuiSignRenderer
import net.minecraft.client.renderer.fog.FogRenderer
*///?}

/** The pictures' own GUI renderer, so taking one leaves the game's alone */
internal class RenderScreenGui {
    val state = GuiRenderState()
    private var renderer: GuiRenderer? = null

    //? if >= 26.2 {
    fun renderer(mc: Minecraft): GuiRenderer = renderer ?: GuiRenderer(
        state,
        mc.gameRenderer.featureRenderDispatcher(),
        listOf(
            GuiEntityRenderer(mc.entityRenderDispatcher),
            GuiSkinRenderer(),
            GuiBookModelRenderer(),
            GuiBannerResultRenderer(mc.atlasManager),
            GuiProfilerChartRenderer(),
        ),
    ).also { renderer = it }
    //?} else {
    /*private var fogs: FogRenderer? = null

    fun fog(): FogRenderer = fogs ?: run {
        val saved = RenderSystem.getShaderFog()
        FogRenderer().also { created ->
            fogs = created
            saved?.let { RenderSystem.setShaderFog(it) }
        }
    }

    fun renderer(mc: Minecraft): GuiRenderer = renderer ?: run {
        val buffers = mc.renderBuffers().bufferSource()
        GuiRenderer(
            state,
            buffers,
            mc.gameRenderer.submitNodeStorage,
            mc.gameRenderer.featureRenderDispatcher,
            listOf(
                GuiEntityRenderer(buffers, mc.entityRenderDispatcher),
                GuiSkinRenderer(buffers),
                GuiBookModelRenderer(buffers),
                GuiBannerResultRenderer(buffers, mc.atlasManager),
                GuiSignRenderer(buffers, mc.atlasManager),
                GuiProfilerChartRenderer(buffers),
            ),
        )
    }.also { renderer = it }
    *///?}

    fun close() = resetRenderer()

    fun resetRenderer() {
        val _ = runCatching { renderer?.close() }
        renderer = null
        //? if < 26.2 {
        /*val _ = runCatching { fogs?.close() }
        fogs = null
        *///?}
    }
}
//?}
