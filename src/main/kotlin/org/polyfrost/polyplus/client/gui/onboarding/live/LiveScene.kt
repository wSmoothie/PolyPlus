package org.polyfrost.polyplus.client.gui.onboarding.live

//? if > 1.8.9 {
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.mojang.blaze3d.pipeline.RenderTarget
import com.mojang.blaze3d.pipeline.TextureTarget
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import net.minecraft.core.BlockPos
//? if >= 1.21.11 {
import net.minecraft.util.ARGB
//?} else {
/*import org.polyfrost.polyplus.client.gui.onboarding.live.LiveArgb as ARGB
*///?}
import net.minecraft.world.phys.Vec3
import org.joml.Matrix4f
import org.joml.Quaternionf
import org.joml.Vector4f
//? if >= 26.3 {
import com.mojang.renderpearl.api.GpuFormat
//?} elif = 26.2 {
/*import com.mojang.blaze3d.GpuFormat
*///?}
//? if >= 26.1 {
import net.minecraft.client.renderer.fog.FogData
import net.minecraft.client.renderer.fog.FogRenderer
import net.minecraft.client.renderer.state.level.CameraRenderState
//?} elif >= 1.21.11 {
/*import net.minecraft.client.renderer.state.CameraRenderState
*///?}
//? if < 1.21.11 {
/*import com.mojang.blaze3d.shaders.FogShape
import net.minecraft.client.Minecraft
*///?}

internal class LiveSceneFrame(
    //? if >= 1.21.11 {
    val collector: LiveHudCollector,
    val cameraState: CameraRenderState,
    //?} else
    //val buffers: LiveHudCollector,
    val pose: PoseStack,
    private val camera: LiveCamera,
    private val terrain: LiveSceneTerrain.Built,
) {
    fun relative(pos: Vec3): Vec3 = pos.subtract(camera.position)

    fun light(pos: Vec3): Int = terrain.light(BlockPos.containing(pos))
}

internal class LiveScene(val spot: LiveSpot) : AutoCloseable {
    private var renderer: RenderBlocksRenderer? = null
    private var hud: LiveWorldHud? = null

    //? if >= 26.1 {
    private var fog: FogRenderer? = null
    private val fogData = FogData()

    //?} elif >= 1.21.11 {
    /*private var fog: LiveFogBuffer? = null

    *///?}
    private var terrain: LiveSceneTerrain.Built? = null
    private var sceneTarget: TextureTarget? = null
    private var sky: LiveSceneSky? = null

    //? if >= 1.21.11
    private val cameraState = CameraRenderState()

    val ready: Boolean get() = current() != null

    /** Whether the scenery comes from the lobby world itself rather than the stand-in */
    val onLobbyGround: Boolean get() = current()?.skyLevel != null

    fun place(): LiveSpotPlace = current()?.place ?: LiveSceneFallback.place(spot)

    fun render(target: RenderTarget, aspect: Float, camera: LiveCamera, backdrop: LiveMountBackdrop? = null, drawEntities: (LiveSceneFrame) -> Unit): Boolean {
        val built = current() ?: return false
        val gpu = renderer ?: RenderBlocksRenderer("polyplus_live_scene").also { renderer = it }
        val pass = hud ?: LiveWorldHud("polyplus_live_scene_hud").also { hud = it }
        //? if >= 26.1 {
        val fogs = fog ?: createFog().also { fog = it }
        //?} elif >= 1.21.11 {
        /*val fogs = fog ?: LiveFogBuffer().also { fog = it }
        *///?}
        val atmosphere = built.atmosphere(camera.position)
        val fogColor = Vector4f(ARGB.redFloat(atmosphere.fog), ARGB.greenFloat(atmosphere.fog), ARGB.blueFloat(atmosphere.fog), 1f)
        val scene = sceneTarget(target) ?: return false
        //? if >= 1.21.11 {
        val sceneColor = scene.colorTexture ?: return false
        val sceneDepth = scene.depthTexture ?: return false
        //?}

        //? if >= 26.1 {
        fogs.endFrame()
        fogData.color.set(fogColor)
        fogData.environmentalStart = Float.MAX_VALUE
        fogData.environmentalEnd = Float.MAX_VALUE
        fogData.renderDistanceStart = spot.fogStart
        fogData.renderDistanceEnd = spot.fogEnd
        fogData.skyEnd = SKY_END
        fogData.cloudEnd = SKY_END
        fogs.updateBuffer(fogData)
        val fogBuffer = fogs.getBuffer(FogRenderer.FogMode.WORLD)
        //?} elif >= 1.21.11 {
        /*val fogBuffer = fogs.write(fogColor, spot.fogStart, spot.fogEnd, SKY_END)
        *///?} else {
        /*val fogBuffer = LiveFog(spot.fogStart, spot.fogEnd, fogColor, FogShape.CYLINDER)
        *///?}
        //? if >= 26.2 {
        RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(sceneColor, fogColor, sceneDepth, 0.0)
        //?} elif >= 1.21.11 {
        /*RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(sceneColor, atmosphere.fog, sceneDepth, 1.0)
        *///?} else {
        /*scene.setClearColor(fogColor.x, fogColor.y, fogColor.z, 1f)
        scene.clear(Minecraft.ON_OSX)
        *///?}
        val rotation = Matrix4f().rotateX(Math.toRadians(camera.pitch.toDouble()).toFloat())
            .rotateY(Math.toRadians((camera.yaw + LiveCamera.HALF_TURN).toDouble()).toFloat())
        //? if >= 1.21.11 {
        val skyLevel = built.skyLevel
        //?} else {
        /*val skyLevel = built.skyLevel?.takeIf { Minecraft.getInstance().level === it && Minecraft.getInstance().player != null }
        *///?}
        if (skyLevel != null) {
            val skies = sky?.takeIf { it.owns(scene) } ?: LiveSceneSky(scene).also {
                sky?.close()
                sky = it
            }
            //~ if >= 26.4 'fogBuffer)' -> 'fogBuffer, fogColor)'
            skies.render(skyLevel, camera.position, rotation, aspect, camera.fov, fogBuffer, fogColor)
        } else {
            pass.backdrop(scene, aspect, atmosphere.sky, atmosphere.fog, camera.pitch, camera.fov)
        }
        //? if >= 1.21.11 {
        val savedFog = RenderSystem.getShaderFog()
        RenderSystem.setShaderFog(fogBuffer)
        //?} else {
        /*val savedFog = LiveFog.current()
        fogBuffer.apply()
        *///?}
        val terrainCopy: RenderTarget?
        try {
            val drawn = gpu.render(scene, aspect, camera.view(), atmosphere.lighting, built.mesh, built.origin, clearColor = false)
            if (!drawn) return false
            terrainCopy = backdrop?.capture(scene)
            val pose = PoseStack()
            pose.turn(Axis.XP, camera.pitch)
            pose.turn(Axis.YP, camera.yaw + LiveCamera.HALF_TURN)
            //? if >= 1.21.11
            prepareCamera(camera)
            pass.render(scene, aspect, camera.fov, RenderBlocksRenderer.FAR, clearDepth = false) { collector ->
                //? if >= 1.21.11 {
                drawEntities(LiveSceneFrame(collector, cameraState, pose, camera, built))
                //?} else
                //drawEntities(LiveSceneFrame(collector, pose, camera, built))
            }
        } finally {
            //? if >= 1.21.11 {
            savedFog?.let(RenderSystem::setShaderFog)
            //?} else {
            /*savedFog.apply()
            *///?}
        }
        val fade = built.fade(System.nanoTime())
        val graded = LiveSceneGrade.apply(scene, target, fade)
        if (graded && terrainCopy != null && LiveSceneGrade.apply(terrainCopy, scene, fade)) backdrop.ready(scene)
        return graded
    }

    private fun sceneTarget(target: RenderTarget): TextureTarget? {
        val width = target.width
        val height = target.height
        if (width <= 0 || height <= 0) return null
        val current = sceneTarget
        if (current != null && current.width == width && current.height == height) return current
        //? if >= 26.3 {
        val next = TextureTarget("polyplus_live_scene", width, height, GpuFormat.RGBA8_UNORM, GpuFormat.D32_FLOAT)
        //?} elif >= 26.2 {
        /*val next = TextureTarget("polyplus_live_scene", width, height, true, GpuFormat.RGBA8_UNORM)
        *///?} elif >= 1.21.11 {
        /*val next = TextureTarget("polyplus_live_scene", width, height, true)
        *///?} else {
        /*val next = TextureTarget(width, height, true, Minecraft.ON_OSX)
        *///?}
        sceneTarget = next
        val oldSky = sky
        sky = null
        if (current != null || oldSky != null) {
            liveRetire {
                oldSky?.close()
                current?.destroyBuffers()
            }
        }
        return next
    }

    //? if >= 1.21.11 {
    private fun prepareCamera(camera: LiveCamera) {
        cameraState.pos = camera.position
        cameraState.blockPos = BlockPos.containing(camera.position)
        //? if >= 26.1 {
        cameraState.xRot = camera.pitch
        cameraState.yRot = camera.yaw
        //?} else {
        /*cameraState.entityPos = camera.position
        *///?}
        cameraState.initialized = true
        //? if >= 26.3
        cameraState.isFirstPerson = false
        cameraState.orientation = Quaternionf().rotationYXZ(
            Math.PI.toFloat() - Math.toRadians(camera.yaw.toDouble()).toFloat(),
            -Math.toRadians(camera.pitch.toDouble()).toFloat(),
            0f,
        )
        //? if >= 26.1 {
        cameraState.hudFov = camera.fov
        cameraState.depthFar = RenderBlocksRenderer.FAR
        //?}
    }
    //?}

    private fun current(): LiveSceneTerrain.Built? {
        val wanted = LiveSceneTerrain.current(spot) ?: return null
        val held = terrain
        if (held === wanted) return wanted
        held?.let(LiveSceneTerrain::release)
        LiveSceneTerrain.retain(wanted)
        terrain = wanted
        return wanted
    }

    override fun close() {
        terrain?.let(LiveSceneTerrain::release)
        terrain = null
        //? if >= 1.21.11 {
        fog?.close()
        fog = null
        //?}
        listOfNotNull(renderer, hud, sky).forEach { it.close() }
        sky = null
        sceneTarget?.destroyBuffers()
        sceneTarget = null
        renderer = null
        hud = null
    }

    //? if >= 26.1 {
    private fun createFog(): FogRenderer {
        val saved = RenderSystem.getShaderFog()
        return FogRenderer().also { saved?.let(RenderSystem::setShaderFog) }
    }
    //?}

    private companion object {
        const val SKY_END = 192f
    }
}

@Composable
internal fun LiveSceneCanvas(
    spot: LiveSpot,
    modifier: Modifier,
    camera: (place: LiveSpotPlace, time: Float) -> LiveCamera,
    drawEntities: (frame: LiveSceneFrame, time: Float) -> Unit,
) {
    val content = remember(spot) { LiveSceneContent(LiveScene(spot), camera, drawEntities) }
    val slot = remember(content) { RenderBlocksSlot("polyplus_live_scene", content) }
    SideEffect {
        content.camera = camera
        content.drawEntities = drawEntities
    }
    RenderBlocksCanvas(slot, modifier)
}

private class LiveSceneContent(
    private val scene: LiveScene,
    var camera: (LiveSpotPlace, Float) -> LiveCamera,
    var drawEntities: (LiveSceneFrame, Float) -> Unit,
) : RenderBlocksContent {
    private val startNanos = System.nanoTime()

    override fun render(renderer: RenderBlocksRenderer, target: RenderTarget, width: Int, height: Int, aspect: Float, nowNanos: Long): Boolean {
        val time = ((nowNanos - startNanos) / NANOS_PER_SECOND).toFloat()
        if (!scene.ready) return false
        val view = camera(scene.place(), time)
        return scene.render(target, aspect, view) { drawEntities(it, time) }
    }

    override fun release(): List<AutoCloseable> = listOf(scene)

    private companion object {
        const val NANOS_PER_SECOND = 1_000_000_000.0
    }
}

internal fun prepareLiveScenes() = LiveSceneTerrain.prepareAll()

internal fun releaseLiveScenes() = LiveSceneTerrain.releaseAll()
//?}
