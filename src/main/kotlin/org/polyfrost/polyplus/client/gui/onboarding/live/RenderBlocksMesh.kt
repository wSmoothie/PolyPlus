package org.polyfrost.polyplus.client.gui.onboarding.live

//? if > 1.8.9 {
import com.mojang.blaze3d.vertex.BufferBuilder
import com.mojang.blaze3d.vertex.ByteBufferBuilder
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.MeshData
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.RenderShape
//? if >= 1.21.11 {
import com.mojang.blaze3d.systems.RenderSystem
import net.minecraft.client.renderer.chunk.ChunkSectionLayer
//?} else {
/*import com.mojang.blaze3d.vertex.VertexBuffer
import net.minecraft.client.renderer.RenderType as ChunkSectionLayer
import org.joml.Matrix4f
*///?}
//? if >= 26.1 {
import net.minecraft.client.renderer.block.BlockAndTintGetter
import net.minecraft.client.renderer.block.BlockQuadOutput
import net.minecraft.client.renderer.block.FluidRenderer
import net.minecraft.client.renderer.block.ModelBlockRenderer
//?} else {
/*import net.minecraft.client.renderer.ItemBlockRenderTypes
import net.minecraft.util.RandomSource
import net.minecraft.world.level.BlockAndTintGetter
*///?}
//? if = 1.21.11
/*import net.minecraft.client.renderer.block.model.BlockModelPart*/
//? if >= 26.3 {
import com.mojang.renderpearl.api.buffers.GpuBuffer
import com.mojang.renderpearl.api.commands.RenderPass
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology
//?} elif >= 1.21.11 {
/*import com.mojang.blaze3d.buffers.GpuBuffer
import com.mojang.blaze3d.systems.RenderPass
*///?}
//? if = 26.2
/*import com.mojang.blaze3d.PrimitiveTopology*/
//? if < 26.2
/*import com.mojang.blaze3d.vertex.VertexFormat.Mode as PrimitiveTopology*/
//? if >= 26.4 {
import net.minecraft.client.model.geom.builders.UVPair
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.util.ARGB
//?}

/** Blocks turned into vertices: [prepare] may run on any thread, everything else on the render thread */
internal class RenderBlocksMesh(private val label: String) : AutoCloseable {
    private class Layer {
        val bytes = ByteBufferBuilder(INITIAL_BYTES)

        //? if >= 1.21.11 {
        var buffer: GpuBuffer? = null

        //?} else
        //var buffer: VertexBuffer? = null
        var indexCount = 0
        var byteCount = 0L
    }

    private val layers = HashMap<ChunkSectionLayer, Layer>()
    private var prepared: Map<ChunkSectionLayer, MeshData?> = emptyMap()

    fun prepare(scene: BlockAndTintGetter, positions: Iterable<BlockPos>, origin: BlockPos, vanillaGrass: Boolean = false, fluids: Boolean = false) {
        val builders = HashMap<ChunkSectionLayer, BufferBuilder>()
        val builder = { layer: ChunkSectionLayer ->
            builders.getOrPut(layer) {
                BufferBuilder(layers.getOrPut(layer, ::Layer).bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.BLOCK)
            }
        }
        val drawn = positions.filter { pos ->
            val state = scene.getBlockState(pos)
            !state.isAir && state.renderShape == RenderShape.MODEL
        }
        //? if >= 1.21.11 {
        if (!RenderBlocksFabric.tesselate(scene, drawn, origin, vanillaGrass, builder)) tesselate(scene, drawn, origin, builder)
        //?} else
        //tesselate(scene, drawn, origin, builder)
        if (fluids) tesselateFluids(scene, positions, origin, builder)
        prepared = builders.mapValues { (_, buffer) -> buffer.build() }
    }

    private fun tesselate(scene: BlockAndTintGetter, drawn: List<BlockPos>, origin: BlockPos, builder: (ChunkSectionLayer) -> BufferBuilder) {
        val mc = Minecraft.getInstance()
        //? if >= 26.1 {
        val models = mc.modelManager.blockStateModelSet
        val renderer = ModelBlockRenderer(mc.options.ambientOcclusion().get(), true, mc.blockColors)
        //? if >= 26.4
        val pose = PoseStack().last()
        val output = BlockQuadOutput { x, y, z, quad, instance ->
            //? if >= 26.4 {
            pose.pose().translation(x, y, z)
            builder(quad.materialInfo().layer()).putBakedQuad(pose, quad, instance)
            //?} else {
            /*builder(quad.materialInfo().layer()).putBlockBakedQuad(x, y, z, quad, instance)
            *///?}
        }
        for (pos in drawn) {
            val state = scene.getBlockState(pos)
            renderer.tesselateBlock(
                output,
                (pos.x - origin.x).toFloat(), (pos.y - origin.y).toFloat(), (pos.z - origin.z).toFloat(),
                scene, pos, state, models.get(state), state.getSeed(pos),
            )
        }
        //?} else {
        /*val random = RandomSource.create()
        val pose = PoseStack()
        for (pos in drawn) {
            val state = scene.getBlockState(pos)
            val buffer = builder(ItemBlockRenderTypes.getChunkRenderType(state))
            random.setSeed(state.getSeed(pos))
            pose.pushPose()
            pose.translate((pos.x - origin.x).toFloat(), (pos.y - origin.y).toFloat(), (pos.z - origin.z).toFloat())
            //? if >= 1.21.11 {
            val parts = ArrayList<BlockModelPart>()
            mc.blockRenderer.getBlockModel(state).collectParts(random, parts)
            mc.blockRenderer.renderBatched(state, pos, scene, pose, buffer, true, parts)
            //?} else {
            /^mc.blockRenderer.renderBatched(state, pos, scene, pose, buffer, true, random)
            ^///?}
            pose.popPose()
        }
        *///?}
    }

    private fun tesselateFluids(scene: BlockAndTintGetter, positions: Iterable<BlockPos>, origin: BlockPos, builder: (ChunkSectionLayer) -> BufferBuilder) {
        //? if >= 26.1 {
        val renderer = FluidRenderer(Minecraft.getInstance().modelManager.fluidStateModelSet)
        //?} else
        //val renderer = Minecraft.getInstance().blockRenderer
        for (pos in positions) {
            val state = scene.getBlockState(pos)
            val fluid = state.fluidState
            if (fluid.isEmpty) continue
            // The game places fluids inside their own 16 block section
            val dx = ((pos.x and SECTION_MASK.inv()) - origin.x).toFloat()
            val dy = ((pos.y and SECTION_MASK.inv()) - origin.y).toFloat()
            val dz = ((pos.z and SECTION_MASK.inv()) - origin.z).toFloat()
            //? if >= 26.4 {
            val output = FluidRenderer.Output { layer, x, y, z, quad, color, brightness, light ->
                // Not putBakedQuad: it reads the quad's material, and fluid quads have none
                val shade = ARGB.scaleRGB(color, brightness)
                val normal = quad.direction().unitVec3f
                for (corner in 0 until QUAD_CORNERS) {
                    val at = quad.position(corner)
                    val uv = quad.packedUV(corner)
                    builder(layer).addVertex(
                        at.x() + x + dx, at.y() + y + dy, at.z() + z + dz,
                        shade, UVPair.unpackU(uv), UVPair.unpackV(uv), OverlayTexture.NO_OVERLAY, light,
                        normal.x(), normal.y(), normal.z(),
                    )
                }
            }
            //?} elif >= 26.1 {
            /*val output = FluidRenderer.Output { layer -> ShiftedConsumer(builder(layer), dx, dy, dz) }
            *///?}
            //? if >= 26.1 {
            renderer.tesselate(scene, pos, output, state, fluid)
            //?} else
            //renderer.renderLiquid(pos, scene, ShiftedConsumer(builder(ItemBlockRenderTypes.getRenderLayer(fluid)), dx, dy, dz), state, fluid)
        }
    }

    //? if < 26.4 {
    /*private class ShiftedConsumer(private val inner: VertexConsumer, private val dx: Float, private val dy: Float, private val dz: Float) :
        VertexConsumer by inner {
        override fun addVertex(x: Float, y: Float, z: Float): VertexConsumer = also { inner.addVertex(x + dx, y + dy, z + dz) }
    }

    *///?}
    fun upload() {
        layers.forEach { (layer, slot) -> upload(layer, slot, prepared[layer]) }
        prepared = emptyMap()
    }

    private fun upload(layer: ChunkSectionLayer, slot: Layer, mesh: MeshData?) {
        slot.indexCount = 0
        if (mesh == null) return
        //? if >= 1.21.11 {
        mesh.use {
            val data = it.vertexBuffer()
            val size = data.remaining().toLong()
            var buffer = slot.buffer
            if (buffer == null || buffer.isClosed || buffer.size() < size) {
                buffer?.close()
                buffer = RenderSystem.getDevice().createBuffer(
                    { "$label ${layer.label()}" },
                    GpuBuffer.USAGE_VERTEX or GpuBuffer.USAGE_COPY_DST,
                    maxOf(size, INITIAL_BYTES.toLong()) * 2,
                )
                slot.buffer = buffer
            }
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(0L, size), data)
            slot.byteCount = size
            slot.indexCount = it.drawState().indexCount()
        }
        //?} else {
        /*val count = mesh.drawState().indexCount()
        val buffer = slot.buffer ?: VertexBuffer(VertexBuffer.Usage.STATIC).also { slot.buffer = it }
        buffer.bind()
        buffer.upload(mesh)
        VertexBuffer.unbind()
        slot.indexCount = count
        *///?}
    }

    //? if >= 1.21.11 {
    fun draw(pass: RenderPass, layer: ChunkSectionLayer) {
        val slot = layers[layer] ?: return
        val buffer = slot.buffer ?: return
        if (slot.indexCount == 0) return
        val indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS)
        //~ if >= 26.2 '(0, buffer)' -> '(0, buffer.slice(0L, slot.byteCount))'
        pass.setVertexBuffer(0, buffer.slice(0L, slot.byteCount))
        pass.setIndexBuffer(indices.getBuffer(slot.indexCount), indices.type())
        //~ if >= 26.2 '(0, 0, slot.indexCount, 1)' -> '(slot.indexCount, 1, 0, 0, 0)'
        pass.drawIndexed(slot.indexCount, 1, 0, 0, 0)
    }
    //?} else {
    /*fun draw(layer: ChunkSectionLayer, modelView: Matrix4f, projection: Matrix4f, shader: LiveShader) {
        val slot = layers[layer] ?: return
        val buffer = slot.buffer ?: return
        if (slot.indexCount == 0) return
        buffer.bind()
        buffer.drawWithShader(modelView, projection, shader)
    }
    *///?}

    override fun close() {
        prepared.values.forEach { it?.close() }
        prepared = emptyMap()
        layers.values.forEach {
            it.buffer?.close()
            it.bytes.close()
        }
        layers.clear()
    }

    private companion object {
        const val INITIAL_BYTES = 64 * 1024
        const val SECTION_MASK = 15
        const val QUAD_CORNERS = 4
    }
}
//?}
