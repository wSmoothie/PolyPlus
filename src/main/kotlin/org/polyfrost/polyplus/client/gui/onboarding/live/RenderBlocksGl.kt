package org.polyfrost.polyplus.client.gui.onboarding.live

//? if = 1.21.1 {
/*import com.mojang.blaze3d.pipeline.RenderTarget
import com.mojang.blaze3d.platform.NativeImage
import com.mojang.blaze3d.shaders.FogShape
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.VertexBuffer
import com.mojang.blaze3d.vertex.VertexFormat
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.client.renderer.texture.TextureAtlas
import org.joml.Matrix4f
import org.joml.Vector3f
import org.joml.Vector3fc
import org.joml.Vector4f
import org.lwjgl.opengl.GL11
import com.mojang.blaze3d.vertex.Tesselator
import com.mojang.blaze3d.vertex.VertexSorting
import net.minecraft.client.renderer.ShaderInstance

internal typealias LiveShader = ShaderInstance

internal fun liveProjection(matrix: Matrix4f) {
    RenderSystem.setProjectionMatrix(matrix, VertexSorting.DISTANCE_TO_ORIGIN)
}

internal fun liveQuad(): VertexBuffer {
    val builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.BLIT_SCREEN)
    builder.addVertex(0f, 0f, 0f)
    builder.addVertex(1f, 0f, 0f)
    builder.addVertex(1f, 1f, 0f)
    builder.addVertex(0f, 1f, 0f)
    val buffer = VertexBuffer(VertexBuffer.Usage.STATIC)
    buffer.bind()
    buffer.upload(builder.buildOrThrow())
    VertexBuffer.unbind()
    return buffer
}

internal object LiveArgb {
    fun alpha(color: Int): Int = color ushr ALPHA_SHIFT

    fun red(color: Int): Int = (color shr RED_SHIFT) and CHANNEL

    fun green(color: Int): Int = (color shr GREEN_SHIFT) and CHANNEL

    fun blue(color: Int): Int = color and CHANNEL

    fun redFloat(color: Int): Float = red(color) / MAX

    fun greenFloat(color: Int): Float = green(color) / MAX

    fun blueFloat(color: Int): Float = blue(color) / MAX

    fun color(alpha: Int, red: Int, green: Int, blue: Int): Int =
        (alpha shl ALPHA_SHIFT) or (red shl RED_SHIFT) or (green shl GREEN_SHIFT) or blue

    fun color(alpha: Int, rgb: Int): Int = (alpha shl ALPHA_SHIFT) or (rgb and RGB)

    fun opaque(color: Int): Int = color or (CHANNEL shl ALPHA_SHIFT)

    fun scaleRGB(color: Int, scale: Float): Int =
        color(alpha(color), (red(color) * scale).toInt().coerceIn(0, CHANNEL), (green(color) * scale).toInt().coerceIn(0, CHANNEL), (blue(color) * scale).toInt().coerceIn(0, CHANNEL))

    private const val ALPHA_SHIFT = 24
    private const val RED_SHIFT = 16
    private const val GREEN_SHIFT = 8
    private const val CHANNEL = 0xFF
    private const val RGB = 0xFFFFFF
    private const val MAX = 255f
}

internal fun liveClear(mask: Int) {
    RenderSystem.clear(mask, Minecraft.ON_OSX)
}

internal class RenderBlocksRenderer(private val label: String) : AutoCloseable {
    private val lightmap = LiveLightmap()

    fun render(
        target: RenderTarget,
        aspect: Float,
        view: RenderBlocksView,
        lighting: RenderBlocksLighting,
        mesh: RenderBlocksMesh,
        origin: Vector3fc? = null,
        clearColor: Boolean = true,
    ): Boolean {
        val light = lightmap.update(lighting)
        val camera = view.modelView()
        if (origin != null) {
            val eye = view.eye()
            camera.translate(eye).translate(origin.x() - eye.x, origin.y() - eye.y, origin.z() - eye.z)
        }
        val projection = Matrix4f().setPerspective(Math.toRadians(view.fovDeg.toDouble()).toFloat(), aspect, NEAR, FAR)
        val mc = Minecraft.getInstance()
        target.bindWrite(true)
        if (clearColor) {
            RenderSystem.clearColor(0f, 0f, 0f, 0f)
            liveClear(GL11.GL_COLOR_BUFFER_BIT or GL11.GL_DEPTH_BUFFER_BIT)
        } else {
            liveClear(GL11.GL_DEPTH_BUFFER_BIT)
        }
        try {
            for (layer in RenderType.chunkBufferLayers()) {
                val shader = shader(mc, layer) ?: continue
                layer.setupRenderState()
                // With Fabulous graphics some layers pick a target of the world's own
                target.bindWrite(false)
                // Mojang marks this API deprecated without a replacement, and vanilla still uses it
                @Suppress("DEPRECATION")
                RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_BLOCKS)
                RenderSystem.setShaderTexture(2, light)
                mesh.draw(layer, camera, projection, shader)
                layer.clearRenderState()
            }
        } finally {
            VertexBuffer.unbind()
            mc.mainRenderTarget.bindWrite(true)
        }
        return true
    }

    private fun shader(mc: Minecraft, layer: RenderType): LiveShader? {
        val name = when (layer) {
            RenderType.solid() -> "rendertype_solid"
            RenderType.cutoutMipped() -> "rendertype_cutout_mipped"
            RenderType.cutout() -> "rendertype_cutout"
            RenderType.translucent() -> "rendertype_translucent"
            RenderType.tripwire() -> "rendertype_tripwire"
            else -> return null
        }
        return mc.gameRenderer.getShader(name)
    }

    override fun close() {
        lightmap.close()
    }

    companion object {
        const val NEAR = 0.05f
        const val FAR = 256f
    }
}

internal class LiveLightmap : AutoCloseable {
    private val texture = DynamicTexture(SIZE, SIZE, false)
    private var shown: RenderBlocksLighting? = null

    fun update(lighting: RenderBlocksLighting): Int {
        if (lighting == shown) return texture.id
        val pixels = texture.pixels ?: return texture.id
        fillPixels(pixels, lighting)
        texture.upload()
        shown = lighting
        return texture.id
    }

    private fun fillPixels(pixels: NativeImage, lighting: RenderBlocksLighting) {
        val color = Vector3f()
        val gray = Vector3f(GRAY, GRAY, GRAY)
        for (sky in 0 until SIZE) for (block in 0 until SIZE) {
            val skyLight = curve(sky) * lighting.skyFactor
            val blockLight = curve(block) * RenderBlocksLighting.BLOCK_FACTOR
            color.set(blockLight, blockLight * ((blockLight * 0.6f + 0.4f) * 0.6f + 0.4f), blockLight * (blockLight * blockLight * 0.6f + 0.4f))
            color.add(Vector3f(lighting.skyLightColor).mul(skyLight))
            color.lerp(gray, GRAY_BLEND)
            clamp(color)
            color.lerp(Vector3f(notGamma(color.x), notGamma(color.y), notGamma(color.z)), lighting.brightness.coerceAtLeast(0f))
            color.lerp(gray, GRAY_BLEND)
            clamp(color)
            color.mul(CHANNEL)
            pixels.setPixelRGBA(block, sky, OPAQUE or (color.z.toInt() shl BLUE) or (color.y.toInt() shl GREEN) or color.x.toInt())
        }
    }

    private fun curve(level: Int): Float {
        val ratio = level / MAX_LEVEL
        return ratio / (CURVE_A - CURVE_B * ratio)
    }

    private fun notGamma(value: Float): Float {
        val inverted = 1f - value
        return 1f - inverted * inverted * inverted * inverted
    }

    private fun clamp(color: Vector3f) {
        color.set(color.x.coerceIn(0f, 1f), color.y.coerceIn(0f, 1f), color.z.coerceIn(0f, 1f))
    }

    override fun close() {
        texture.close()
    }

    private companion object {
        const val SIZE = 16
        const val GRAY = 0.75f
        const val GRAY_BLEND = 0.04f
        const val CHANNEL = 255f
        const val MAX_LEVEL = 15f
        const val CURVE_A = 4f
        const val CURVE_B = 3f
        const val OPAQUE = 0xFF shl 24
        const val BLUE = 16
        const val GREEN = 8
    }
}

internal class LiveFog(val start: Float, val end: Float, val color: Vector4f, val shape: FogShape) {
    fun apply() {
        RenderSystem.setShaderFogStart(start)
        RenderSystem.setShaderFogEnd(end)
        RenderSystem.setShaderFogColor(color.x, color.y, color.z, color.w)
        RenderSystem.setShaderFogShape(shape)
    }

    companion object {
        fun current() = LiveFog(RenderSystem.getShaderFogStart(), RenderSystem.getShaderFogEnd(), Vector4f(RenderSystem.getShaderFogColor()), RenderSystem.getShaderFogShape())
    }
}
*///?}
