package org.polyfrost.polyplus.client.gui.onboarding.live

//? if >= 1.21.11 {
import com.mojang.blaze3d.vertex.BufferBuilder
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.chunk.ChunkSectionLayer
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.core.BlockPos
import org.slf4j.LoggerFactory
//? if >= 26.1 {
import net.fabricmc.fabric.api.client.renderer.v1.Renderer
import net.minecraft.client.renderer.block.BlockAndTintGetter
import net.minecraft.client.renderer.block.dispatch.BlockStateModel
//?} else {
/*import net.fabricmc.fabric.api.renderer.v1.render.BlockVertexConsumerProvider
import net.minecraft.client.renderer.block.model.BlockStateModel
import net.minecraft.world.level.BlockAndTintGetter
*///?}
//? if >= 26.4 || < 26.1
import com.mojang.blaze3d.vertex.PoseStack

internal object RenderBlocksFabric {
    private val LOG = LoggerFactory.getLogger("polyplus/render-blocks")
    private val available: Boolean by lazy { FabricLoader.getInstance().isModLoaded(RENDERER_API) }
    private var failed = false

    fun tesselate(
        scene: BlockAndTintGetter,
        positions: List<BlockPos>,
        origin: BlockPos,
        vanillaGrass: Boolean,
        builder: (ChunkSectionLayer) -> BufferBuilder,
    ): Boolean {
        if (!available || failed) return false
        return runCatching {
            val mc = Minecraft.getInstance()
            //? if >= 26.1 {
            val renderer = Renderer.get() ?: return false
            val blocks = renderer.altModelBlockRenderer(mc.options.ambientOcclusion().get(), true, mc.blockColors)
            //? if >= 26.4
            val pose = PoseStack().last()
            //~ if >= 26.4 'NO_OVERLAY, builder' -> 'NO_OVERLAY, pose, builder'
            val emitter = renderer.quadEmitter { quad -> quad.buffer(OverlayTexture.NO_OVERLAY, pose, builder(quad.chunkLayer())) }
            //?} else {
            /*val output = BlockVertexConsumerProvider { layer -> builder(layer) }
            val pose = PoseStack()
            *///?}
            for (pos in positions) {
                val state = scene.getBlockState(pos)
                //~ if >= 26.1 'blockRenderer.getBlockModel' -> 'modelManager.blockStateModelSet.get'
                val shown = mc.modelManager.blockStateModelSet.get(state)
                val model = if (vanillaGrass) withoutBetterGrass(shown) else shown
                //? if >= 26.1 {
                blocks.tesselateBlock(
                    emitter,
                    (pos.x - origin.x).toFloat(), (pos.y - origin.y).toFloat(), (pos.z - origin.z).toFloat(),
                    scene, pos, state, model, state.getSeed(pos),
                )
                //?} else {
                /*pose.pushPose()
                pose.translate((pos.x - origin.x).toFloat(), (pos.y - origin.y).toFloat(), (pos.z - origin.z).toFloat())
                mc.blockRenderer.modelRenderer.render(scene, model, state, pos, pose, output, true, state.getSeed(pos), OverlayTexture.NO_OVERLAY)
                pose.popPose()
                *///?}
            }
            true
        }.onFailure {
            failed = true
            LOG.error("[render-blocks] Fabric renderer path failed, using the vanilla block renderer", it)
        }.getOrDefault(false)
    }

    /** LambdaBetterGrass draws grass by wrapping its model */
    private fun withoutBetterGrass(model: BlockStateModel): BlockStateModel {
        if (betterGrassModel?.isInstance(model) != true) return model
        return runCatching { wrapped.get(model) as? BlockStateModel }.getOrNull() ?: model
    }

    private val betterGrassModel by lazy { runCatching { Class.forName(LBG_MODEL) }.getOrNull() }
    private val wrapped by lazy { WrapperBlockStateModel::class.java.getDeclaredField("wrapped").apply { isAccessible = true } }

    private const val RENDERER_API = "fabric-renderer-api-v1"
    private const val LBG_MODEL = "dev.lambdaurora.lambdabettergrass.model.LBGBakedModel"
}
//?}
