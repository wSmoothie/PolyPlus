package org.polyfrost.polyplus.client.gui.onboarding.live

//? if = 1.21.11 {
/*import com.mojang.blaze3d.buffers.GpuBuffer
import com.mojang.blaze3d.buffers.GpuBufferSlice
import com.mojang.blaze3d.buffers.Std140Builder
import com.mojang.blaze3d.buffers.Std140SizeCalculator
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.textures.GpuTexture
import com.mojang.blaze3d.textures.TextureFormat
import net.minecraft.client.renderer.pipeline.RenderPipelines
import org.joml.Vector4f
import org.lwjgl.system.MemoryStack
import java.util.OptionalInt

internal class LiveLightmap : AutoCloseable {
    private val texture = RenderSystem.getDevice().createTexture({ "polyplus_live lightmap" }, USAGE, TextureFormat.RGBA8, SIZE, SIZE, 1, 1)
    val textureView = RenderSystem.getDevice().createTextureView(texture)
    private val ubo = RenderSystem.getDevice().createBuffer({ "polyplus_live lightmap info" }, GpuBuffer.USAGE_UNIFORM or GpuBuffer.USAGE_COPY_DST, UBO_SIZE.toLong())
    private var shown: RenderBlocksLighting? = null

    init {
        RenderSystem.getDevice().createCommandEncoder().clearColorTexture(texture, -1)
    }

    fun update(lighting: RenderBlocksLighting) {
        if (lighting == shown) return
        val encoder = RenderSystem.getDevice().createCommandEncoder()
        MemoryStack.stackPush().use { stack ->
            val data = Std140Builder.onStack(stack, UBO_SIZE)
                .putFloat(0f)
                .putFloat(lighting.skyFactor)
                .putFloat(RenderBlocksLighting.BLOCK_FACTOR)
                .putFloat(0f)
                .putFloat(0f)
                .putFloat(0f)
                .putFloat(lighting.brightness)
                .putVec3(lighting.skyLightColor.x(), lighting.skyLightColor.y(), lighting.skyLightColor.z())
                .putVec3(lighting.ambientColor.x(), lighting.ambientColor.y(), lighting.ambientColor.z())
            encoder.writeToBuffer(ubo.slice(), data.get())
        }
        encoder.createRenderPass({ "polyplus_live lightmap" }, textureView, OptionalInt.empty()).use { pass ->
            pass.setPipeline(RenderPipelines.LIGHTMAP)
            RenderSystem.bindDefaultUniforms(pass)
            pass.setUniform("LightmapInfo", ubo)
            pass.draw(0, FULLSCREEN_VERTICES)
        }
        shown = lighting
    }

    override fun close() {
        textureView.close()
        texture.close()
        ubo.close()
    }

    private companion object {
        const val SIZE = 16
        const val USAGE = GpuTexture.USAGE_RENDER_ATTACHMENT or GpuTexture.USAGE_TEXTURE_BINDING or GpuTexture.USAGE_COPY_DST
        const val FULLSCREEN_VERTICES = 3
        val UBO_SIZE = Std140SizeCalculator().putFloat().putFloat().putFloat().putFloat().putFloat().putFloat().putFloat().putVec3().putVec3().get()
    }
}

internal class LiveFogBuffer : AutoCloseable {
    private val buffer = RenderSystem.getDevice().createBuffer({ "polyplus_live_scene fog" }, GpuBuffer.USAGE_UNIFORM or GpuBuffer.USAGE_COPY_DST, SIZE.toLong())

    fun write(color: Vector4f, renderStart: Float, renderEnd: Float, skyEnd: Float): GpuBufferSlice {
        MemoryStack.stackPush().use { stack ->
            val data = Std140Builder.onStack(stack, SIZE)
                .putVec4(color)
                .putFloat(Float.MAX_VALUE)
                .putFloat(Float.MAX_VALUE)
                .putFloat(renderStart)
                .putFloat(renderEnd)
                .putFloat(skyEnd)
                .putFloat(skyEnd)
                .get()
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(), data)
        }
        return buffer.slice()
    }

    override fun close() {
        buffer.close()
    }

    private companion object {
        val SIZE = Std140SizeCalculator().putVec4().putFloat().putFloat().putFloat().putFloat().putFloat().putFloat().get()
    }
}
*///?}
