package org.polyfrost.polyplus.client.gui.onboarding.live

//? if > 1.8.9 {
//? if >= 1.21.11
import com.mojang.blaze3d.ProjectionType
import com.mojang.blaze3d.pipeline.RenderTarget
import com.mojang.blaze3d.platform.Lighting
import com.mojang.blaze3d.systems.RenderSystem
//? if >= 26.4
import net.minecraft.client.renderer.RenderPassLayouts
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import com.mojang.math.Axis
import net.minecraft.client.Minecraft
import net.minecraft.world.entity.HumanoidArm
//? if >= 1.21.11 {
import net.minecraft.util.ARGB
//?} else {
/*import org.polyfrost.polyplus.client.gui.onboarding.live.LiveArgb as ARGB
*///?}
import org.joml.Matrix4f
import kotlin.math.tan
//? if >= 26.1 {
import net.minecraft.client.renderer.Projection
import net.minecraft.client.renderer.ProjectionMatrixBuffer
import net.minecraft.world.level.CardinalLighting
//?} elif >= 1.21.11 {
/*import net.minecraft.client.renderer.CachedPerspectiveProjectionMatrixBuffer
*///?} else {
/*import org.joml.Vector3f
*///?}
//? if < 1.21.11
/*import org.lwjgl.opengl.GL11*/
//? if >= 1.21.11 {
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.world.attribute.EnvironmentAttributes
//?} else {
/*import net.minecraft.client.renderer.RenderType as RenderTypes
*///?}
//? if = 1.21.11
/*import net.minecraft.world.level.dimension.DimensionType*/
//? if >= 1.21.11 {
import net.minecraft.client.renderer.SubmitNodeCollector
//?} else {
/*import net.minecraft.client.renderer.MultiBufferSource
*///?}
//? if >= 26.2
import net.minecraft.client.renderer.SubmitNodeStorage
//? if >= 26.3 {
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher
import java.util.Optional
import java.util.OptionalDouble
//?}

//? if >= 1.21.11 {
internal typealias LiveHudCollector = SubmitNodeCollector
//?} else {
/*internal typealias LiveHudCollector = MultiBufferSource
*///?}

internal class LiveWorldHud(private val label: String) : AutoCloseable {
    //? if >= 26.1 {
    private val projection = Projection()
    private val projectionBuffer = ProjectionMatrixBuffer(label)
    //?} elif >= 1.21.11 {
    /*private val projections = HashMap<Float, CachedPerspectiveProjectionMatrixBuffer>()
    *///?}

    fun backdrop(target: RenderTarget, aspect: Float) {
        val (sky, fog) = skyColors()
        backdrop(target, aspect, sky, fog, 0f, FOV)
    }

    fun backdrop(target: RenderTarget, aspect: Float, sky: Int, fog: Int, pitchDeg: Float, fovDeg: Float) {
        val ground = ARGB.scaleRGB(fog, GROUND_SHADE)
        val tilt = PoseStack()
        tilt.turn(Axis.XP, pitchDeg)
        render(target, aspect, fovDeg) { storage ->
            //? if >= 1.21.11 {
            storage.submitCustomGeometry(tilt, RenderTypes.debugQuads()) { pose, buffer -> gradient(pose.pose(), buffer, sky, fog, ground) }
            //?} else {
            /*gradient(tilt.last().pose(), storage.getBuffer(RenderTypes.debugQuads()), sky, fog, ground)
            *///?}
        }
    }

    private fun gradient(m: Matrix4f, buffer: VertexConsumer, sky: Int, fog: Int, ground: Int) {
        buffer.addVertex(m, -SKY_HALF_WIDTH, SKY_TOP, SKY_DEPTH).setColor(sky)
        buffer.addVertex(m, SKY_HALF_WIDTH, SKY_TOP, SKY_DEPTH).setColor(sky)
        buffer.addVertex(m, SKY_HALF_WIDTH, SKY_HORIZON, SKY_DEPTH).setColor(fog)
        buffer.addVertex(m, -SKY_HALF_WIDTH, SKY_HORIZON, SKY_DEPTH).setColor(fog)
        buffer.addVertex(m, -SKY_HALF_WIDTH, SKY_HORIZON, SKY_DEPTH).setColor(fog)
        buffer.addVertex(m, SKY_HALF_WIDTH, SKY_HORIZON, SKY_DEPTH).setColor(fog)
        buffer.addVertex(m, SKY_HALF_WIDTH, -SKY_TOP, SKY_DEPTH).setColor(ground)
        buffer.addVertex(m, -SKY_HALF_WIDTH, -SKY_TOP, SKY_DEPTH).setColor(ground)
    }

    fun render(
        target: RenderTarget,
        aspect: Float,
        fovDeg: Float = FOV,
        far: Float = FAR,
        clearDepth: Boolean = true,
        submit: (LiveHudCollector) -> Unit,
    ) {
        val mc = Minecraft.getInstance()
        //? if >= 1.21.11 {
        val depthTexture = target.depthTexture ?: return
        val colorView = target.colorTextureView ?: return
        val depthView = target.depthTextureView ?: return
        //~ if >= 26.2 '1.0' -> '0.0'
        if (clearDepth) RenderSystem.getDevice().createCommandEncoder().clearDepthTexture(depthTexture, 0.0)
        //?} else {
        /*target.bindWrite(true)
        RenderSystem.depthMask(true)
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f)
        if (clearDepth) liveClear(GL11.GL_DEPTH_BUFFER_BIT)
        *///?}

        RenderSystem.backupProjectionMatrix()
        //? if >= 26.1 {
        projection.setupPerspective(NEAR, far, fovDeg, aspect, 1f)
        RenderSystem.setProjectionMatrix(projectionBuffer.getBuffer(projection), ProjectionType.PERSPECTIVE)
        //?} elif >= 1.21.11 {
        /*val projection = projections.getOrPut(far) { CachedPerspectiveProjectionMatrixBuffer(label, NEAR, far) }
        RenderSystem.setProjectionMatrix(projection.getBuffer(target.width, target.height, fovDeg), ProjectionType.PERSPECTIVE)
        *///?} else {
        /*liveProjection(Matrix4f().setPerspective(Math.toRadians(fovDeg.toDouble()).toFloat(), aspect, NEAR, far))
        *///?}
        //? if >= 1.21.11 && < 26.4 {
        /*val scissor = RenderSystem.getScissorStateForRenderTypeDraws()
        val hadScissor = scissor.enabled()
        val scX = scissor.x()
        val scY = scissor.y()
        val scW = scissor.width()
        val scH = scissor.height()
        RenderSystem.disableScissorForRenderTypeDraws()
        *///?}
        //? if >= 1.21.11 {
        val savedLights = RenderSystem.getShaderLights()
        //~ if >= 26.2 'gameRenderer.lighting' -> 'gameRenderer.lighting()'
        val lighting = mc.gameRenderer.lighting()
        //~ if >= 26.1 'DimensionType.CardinalLightType' -> 'CardinalLighting.Type'
        if (mc.level == null) lighting.updateLevel(CardinalLighting.Type.DEFAULT)
        lighting.setupFor(Lighting.Entry.LEVEL)
        //?} else {
        /*Lighting.setupLevel()
        *///?}
        val modelView = RenderSystem.getModelViewStack()
        modelView.pushMatrix()
        modelView.identity()
        //? if < 1.21.11
        /*RenderSystem.applyModelViewMatrix()*/
        //? if < 26.3 && >= 1.21.11 {
        /*val previousColor = RenderSystem.outputColorTextureOverride
        val previousDepth = RenderSystem.outputDepthTextureOverride
        RenderSystem.outputColorTextureOverride = colorView
        RenderSystem.outputDepthTextureOverride = depthView
        *///?} elif < 1.21.11 {
        /*val main = mc.mainRenderTarget
        mc.mainRenderTarget = target
        *///?}
        try {
            //? if >= 26.3 {
            val storage = SubmitNodeStorage()
            submit(storage)
            mc.gameRenderer.featureRenderDispatcher().prepareFrame(storage).use { prepared ->
                if (prepared.isEmpty()) return
                RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                    //~ if >= 26.4 '{ label },' -> '{ label }, RenderPassLayouts.COLOR_DEPTH,'
                    { label }, RenderPassLayouts.COLOR_DEPTH,
                    colorView,
                    Optional.empty(),
                    depthView,
                    OptionalDouble.empty(),
                ).use { pass ->
                    RenderSystem.bindDefaultUniforms(pass)
                    FeatureRenderDispatcher.renderAllFeatures(pass, prepared)
                }
            }
            //?} elif >= 26.2 {
            /*val storage = SubmitNodeStorage()
            submit(storage)
            mc.gameRenderer.featureRenderDispatcher().renderAllFeatures(storage)
            *///?} elif >= 1.21.11 {
            /*val features = mc.gameRenderer.featureRenderDispatcher
            submit(features.submitNodeStorage)
            features.renderAllFeatures()
            mc.renderBuffers().bufferSource().endBatch()
            *///?} else {
            /*val buffers = mc.renderBuffers().bufferSource()
            submit(buffers)
            buffers.endBatch()
            *///?}
        } finally {
            //? if < 26.3 && >= 1.21.11 {
            /*RenderSystem.outputColorTextureOverride = previousColor
            RenderSystem.outputDepthTextureOverride = previousDepth
            *///?} elif < 1.21.11 {
            /*mc.mainRenderTarget = main
            main.bindWrite(true)
            *///?}
            modelView.popMatrix()
            //? if < 1.21.11
            /*RenderSystem.applyModelViewMatrix()*/
            RenderSystem.restoreProjectionMatrix()
            //? if >= 1.21.11
            savedLights?.let(RenderSystem::setShaderLights)
            //? if >= 1.21.11 && < 26.4
            /*if (hadScissor) RenderSystem.enableScissorForRenderTypeDraws(scX, scY, scW, scH)*/
        }
    }

    override fun close() {
        //? if >= 26.1 {
        projectionBuffer.close()
        //?} elif >= 1.21.11 {
        /*projections.values.forEach { it.close() }
        projections.clear()
        *///?}
    }

    private fun skyColors(): Pair<Int, Int> {
        val mc = Minecraft.getInstance()
        val live = runCatching {
            if (mc.level == null) return@runCatching null
            //? if >= 1.21.11 {
            //~ if >= 26.2 'mainCamera.' -> 'mainCamera().'
            val probe = mc.gameRenderer.mainCamera().attributeProbe()
            liveOpaque(probe.getValue(EnvironmentAttributes.SKY_COLOR, 0f)) to liveOpaque(probe.getValue(EnvironmentAttributes.FOG_COLOR, 0f))
            //?} else {
            /*LiveSceneTerrain.lobbyAtmosphere(checkNotNull(mc.level), mc.gameRenderer.mainCamera.position, 1f).let { it.sky to it.fog }
            *///?}
        }.getOrNull()
        return live ?: (LiveSceneTerrain.overworldSky() to LiveSceneTerrain.OVERWORLD_FOG)
    }

    private companion object {
        const val NEAR = 0.05f
        const val FAR = 100f
        const val FOV = 70f
        const val SKY_HALF_WIDTH = 60f
        const val SKY_TOP = 30f
        const val SKY_HORIZON = -1f
        const val SKY_DEPTH = -10f
        const val GROUND_SHADE = 0.72f
    }
}

/**
 * Starts a first-person hand pose for a narrow preview, so the preview shows exactly what that side of a normal
 * 16:9 window shows: the hand at the same size, angle and place against the window's edge. The game lays held items
 * out for the wide window, so a narrow preview with the same view would cut them off or squeeze them toward the middle.
 * Shearing the view sideways by depth slides the picture over without turning or resizing anything, the same as
 * cropping the wide window down to the preview's width at the hand's edge.
 */
internal fun handPose(arm: HumanoidArm, aspect: Float): PoseStack {
    val pose = PoseStack()
    if (aspect <= 0f || aspect >= WIDE_ASPECT) return pose
    val focal = 1.0 / tan(Math.toRadians(HAND_FOV / 2.0))
    // How far the wide window's edge sits past the preview's edge, in the preview's screen widths (-1..1 = 2)
    val shift = WIDE_ASPECT / aspect - 1.0
    val side = if (arm == HumanoidArm.RIGHT) 1.0 else -1.0
    // x on screen is focal / aspect * x / -z; moving it by side * shift needs x += side * shift * aspect / focal * z
    val shear = (side * shift * aspect / focal).toFloat()
    pose.last().pose().mul(Matrix4f().m20(shear))
    return pose
}

private const val WIDE_ASPECT = 16.0 / 9.0

// The game draws held items with a fixed 70 degree view, whatever the player's FOV setting
private const val HAND_FOV = 70.0
//?}
