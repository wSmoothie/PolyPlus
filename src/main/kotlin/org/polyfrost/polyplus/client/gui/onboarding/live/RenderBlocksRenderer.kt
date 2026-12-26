package org.polyfrost.polyplus.client.gui.onboarding.live

//? if > 1.8.9 {
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import org.joml.Matrix4f
import org.joml.Vector3f
import org.joml.Vector3fc
import kotlin.math.atan
import kotlin.math.sin
import kotlin.math.tan
//? if >= 1.21.11 {
import com.mojang.blaze3d.pipeline.RenderTarget
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.chunk.ChunkSectionLayer
import net.minecraft.client.renderer.pipeline.RenderPipelines
import net.minecraft.client.renderer.texture.TextureAtlas
import org.joml.Vector4f
import java.util.OptionalDouble
//?}
//? if >= 26.4 {
import net.minecraft.client.renderer.RenderPassLayouts
import net.minecraft.client.renderer.pipeline.variant.BlockRenderPipelineVariant
//?}
//? if >= 26.3 {
import com.mojang.renderpearl.api.textures.FilterMode
//?} elif >= 1.21.11 {
/*import com.mojang.blaze3d.textures.FilterMode
*///?}
//? if >= 26.2 {
import java.util.Optional
//?} elif >= 1.21.11 {
/*import java.util.OptionalInt
*///?}
//? if >= 26.1 {
import net.minecraft.client.renderer.Lightmap
import net.minecraft.client.renderer.Projection
import net.minecraft.client.renderer.ProjectionMatrixBuffer
import net.minecraft.client.renderer.state.LightmapRenderState
//?} elif >= 1.21.11 {
/*import net.minecraft.client.renderer.CachedPerspectiveProjectionMatrixBuffer
*///?}

internal fun liveRetire(task: () -> Unit) {
    //? if >= 1.21.11 {
    RenderSystem.queueFencedTask(task)
    //?} else {
    /*task()
    *///?}
}

internal fun PoseStack.turn(axis: Axis, degrees: Float) {
    //? if >= 26.3 {
    rotateDegrees(axis, degrees)
    //?} else {
    /*mulPose(axis.rotationDegrees(degrees))
    *///?}
}

internal class RenderBlocksView(
    val center: Vector3fc,
    val distance: Float,
    val yawDeg: Float,
    val pitchDeg: Float,
    val fovDeg: Float,
) {
    fun modelView(): Matrix4f = Matrix4f()
        .translate(0f, 0f, -distance)
        .rotateX(Math.toRadians(pitchDeg.toDouble()).toFloat())
        .rotateY(Math.toRadians(yawDeg.toDouble()).toFloat())
        .translate(-center.x(), -center.y(), -center.z())

    fun eye(): Vector3f = modelView().invert().transformPosition(Vector3f())

    companion object {
        fun fit(center: Vector3fc, radius: Float, yawDeg: Float, pitchDeg: Float, fovDeg: Float, aspect: Float): RenderBlocksView {
            val halfV = Math.toRadians(fovDeg / 2.0)
            val halfH = atan(tan(halfV) * aspect.coerceAtLeast(MIN_ASPECT))
            val distance = radius / sin(minOf(halfV, halfH)).toFloat()
            return RenderBlocksView(center, distance, yawDeg, pitchDeg, fovDeg)
        }

        private const val MIN_ASPECT = 0.1f
    }
}

internal data class RenderBlocksLighting(
    val brightness: Float,
    val skyFactor: Float = 1f,
    val skyLightColor: Vector3fc = WHITE,
    val blockLightTint: Vector3fc = OVERWORLD_BLOCK_TINT,
    val ambientColor: Vector3fc = DEFAULT_AMBIENT,
) {
    companion object {
        val OVERWORLD_BLOCK_TINT: Vector3fc = Vector3f(1f, 0xD8 / 255f, 0x8C / 255f)
        val BLACK: Vector3fc = Vector3f()
        val WHITE: Vector3fc = Vector3f(1f, 1f, 1f)

        //? if >= 26.1 {
        const val BLOCK_FACTOR = 1.4f
        val DEFAULT_AMBIENT: Vector3fc = BLACK
        //?} else {
        /*const val BLOCK_FACTOR = 1.5f
        val DEFAULT_AMBIENT: Vector3fc = WHITE
        *///?}
    }
}

//? if >= 1.21.11 {
internal class RenderBlocksRenderer(private val label: String) : AutoCloseable {
    private val lightmap = LiveLightmap()

    //? if >= 26.1 {
    private val projection = Projection()
    private val projectionBuffer = ProjectionMatrixBuffer(label)
    //?} else {
    /*private val projectionBuffer = CachedPerspectiveProjectionMatrixBuffer(label, NEAR, FAR)
    *///?}

    /** [origin] is where in the world a mesh built around its own 0, 0, 0 belongs */
    fun render(
        target: RenderTarget,
        aspect: Float,
        view: RenderBlocksView,
        lighting: RenderBlocksLighting,
        mesh: RenderBlocksMesh,
        origin: Vector3fc? = null,
        clearColor: Boolean = true,
    ): Boolean {
        val colorView = target.colorTextureView ?: return false
        val depthView = target.depthTextureView ?: return false
        RenderSystem.getShaderFog() ?: return false
        lightmap.update(lighting)
        //? if >= 26.1 {
        projection.setupPerspective(NEAR, FAR, view.fovDeg, aspect, 1f)
        val projectionSlice = projectionBuffer.getBuffer(projection)
        //?} else {
        /*val projectionSlice = projectionBuffer.getBuffer(target.width, target.height, view.fovDeg)
        *///?}
        val camera = view.modelView()
        val offset = Vector3f()
        if (origin != null) {
            val eye = view.eye()
            camera.translate(eye)
            offset.set(origin).sub(eye)
        }
        val transform = RenderSystem.getDynamicUniforms().writeTransform(camera, WHITE, offset, Matrix4f())

        // Mojang marks this API deprecated without a replacement, and vanilla still uses it
        @Suppress("DEPRECATION")
        val atlas = Minecraft.getInstance().textureManager.getTexture(TextureAtlas.LOCATION_BLOCKS)
        val lightSampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)
        RenderSystem.getDevice().createCommandEncoder().createRenderPass(
            //~ if >= 26.4 '{ label },' -> '{ label }, RenderPassLayouts.COLOR_DEPTH,'
            { label }, RenderPassLayouts.COLOR_DEPTH,
            colorView,
            //? if >= 26.2 {
            if (clearColor) Optional.of(Vector4f()) else Optional.empty(),
            depthView,
            OptionalDouble.of(0.0),
            //?} else {
            /*if (clearColor) OptionalInt.of(0) else OptionalInt.empty(),
            depthView,
            OptionalDouble.of(1.0),
            *///?}
        ).use { pass ->
            RenderSystem.bindDefaultUniforms(pass)
            pass.setUniform("Projection", projectionSlice)
            //? if >= 26.3 {
            //~ if >= 26.4 'atlas.textureView, atlas.sampler)' -> 'atlas.textureView(), atlas.sampler())'
            pass.setUniform("Sampler0", atlas.textureView(), atlas.sampler())
            pass.setUniform("Sampler2", lightmap.textureView, lightSampler)
            //?} else {
            /*pass.bindTexture("Sampler0", atlas.textureView, atlas.sampler)
            pass.bindTexture("Sampler2", lightmap.textureView, lightSampler)
            *///?}
            for ((layer, pipeline) in LAYER_PIPELINES) {
                //? if >= 26.3 {
                //~ if >= 26.4 '(pipeline))' -> '(pipeline, RenderPassLayouts.COLOR_DEPTH.subpass(0)))'
                pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, RenderPassLayouts.COLOR_DEPTH.subpass(0)))
                //?} else {
                /*pass.setPipeline(pipeline)
                *///?}
                pass.setUniform("DynamicTransforms", transform)
                mesh.draw(pass, layer)
            }
        }
        return true
    }

    override fun close() {
        lightmap.close()
        projectionBuffer.close()
    }

    companion object {
        const val NEAR = 0.05f
        const val FAR = 256f
        private val WHITE = Vector4f(1f, 1f, 1f, 1f)

        //? if >= 26.4 {
        private val LAYER_PIPELINES = listOf(
            ChunkSectionLayer.SOLID to BlockRenderPipelineVariant.SOLID,
            ChunkSectionLayer.CUTOUT to BlockRenderPipelineVariant.CUTOUT,
            ChunkSectionLayer.TRANSLUCENT to BlockRenderPipelineVariant.TRANSLUCENT,
        ).map { (layer, variant) -> layer to RenderPipelines.block(RenderPipelines.BlockParameters(variant, null)) }
        //?} else {
        /*private val LAYER_PIPELINES = listOf(
            ChunkSectionLayer.SOLID to RenderPipelines.SOLID_BLOCK,
            ChunkSectionLayer.CUTOUT to RenderPipelines.CUTOUT_BLOCK,
            //? if >= 26.1 {
            ChunkSectionLayer.TRANSLUCENT to RenderPipelines.TRANSLUCENT_BLOCK,
            //?} else {
            /^ChunkSectionLayer.TRANSLUCENT to RenderPipelines.TRANSLUCENT_MOVING_BLOCK,
            ChunkSectionLayer.TRIPWIRE to RenderPipelines.TRIPWIRE_BLOCK,
            ^///?}
        )
        *///?}
    }
}
//?}

//? if >= 26.1 {
internal class LiveLightmap : AutoCloseable {
    private val lightmap = Lightmap()
    private val state = LightmapRenderState()
    private var shown: RenderBlocksLighting? = null

    val textureView get() = lightmap.textureView

    fun update(lighting: RenderBlocksLighting) {
        if (lighting == shown) return
        shown = lighting
        state.needsUpdate = true
        state.brightness = lighting.brightness
        state.blockFactor = RenderBlocksLighting.BLOCK_FACTOR
        state.skyFactor = lighting.skyFactor
        state.skyLightColor = lighting.skyLightColor
        state.blockLightTint = lighting.blockLightTint
        state.ambientColor = lighting.ambientColor
        state.nightVisionEffectIntensity = 0f
        state.darknessEffectScale = 0f
        state.bossOverlayWorldDarkening = 0f
        lightmap.render(state)
    }

    override fun close() = lightmap.close()
}
//?}
//?}
