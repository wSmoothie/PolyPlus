package org.polyfrost.polyplus.client.gui.onboarding.live

//? if = 1.8.9 {
/*import net.minecraft.client.Minecraft
import net.minecraft.client.render.block.BlockLayer
import com.mojang.blaze3d.pipeline.RenderTarget
import com.mojang.blaze3d.platform.GlStateManager
import com.mojang.blaze3d.platform.Lighting
import net.minecraft.client.render.texture.TextureAtlas
import com.mojang.blaze3d.vertex.BufferBuilder
import net.minecraft.client.render.vertex.BufferUploader
import net.minecraft.client.render.vertex.DefaultVertexFormat
import net.minecraft.client.render.vertex.Tesselator
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.Vec3
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL13
import org.lwjgl.opengl.GL20
import org.lwjgl.util.glu.Project
import org.polyfrost.polyplus.client.lobby.LobbySky
import org.polyfrost.polyplus.client.lobby.LobbyUtil
import org.slf4j.LoggerFactory
import java.util.EnumMap
import java.util.concurrent.CompletableFuture

internal class LiveSceneFrame(val camera: LiveCamera, private val terrain: LiveLegacyTerrain.Built) {
    fun relative(pos: Vec3): Vec3 = pos.subtract(camera.position)

    fun light(pos: Vec3): Int = terrain.light(BlockPos(pos))
}

internal class RenderBlocksRenderer(private val label: String) : AutoCloseable {
    override fun close() = Unit

    override fun toString(): String = label
}

internal fun liveRetire(task: () -> Unit) = task()

private object LiveLegacyState {
    fun reset(depth: Boolean) {
        GL20.glUseProgram(0)
        GL13.glActiveTexture(GL13.GL_TEXTURE0)
        GlStateManager.activeTexture(GL13.GL_TEXTURE0)
        GlStateManager.enableBlend()
        GlStateManager.disableBlend()
        GlStateManager.enableLighting()
        GlStateManager.disableLighting()
        GlStateManager.enableFog()
        GlStateManager.disableFog()
        GlStateManager.disableTexture()
        GlStateManager.enableTexture()
        GlStateManager.colorMask(false, false, false, false)
        GlStateManager.colorMask(true, true, true, true)
        if (depth) {
            GlStateManager.disableDepthTest()
            GlStateManager.enableDepthTest()
        } else {
            GlStateManager.enableDepthTest()
            GlStateManager.disableDepthTest()
        }
        GlStateManager.depthMask(!depth)
        GlStateManager.depthMask(depth)
        GlStateManager.depthFunc(GL11.GL_ALWAYS)
        GlStateManager.depthFunc(GL11.GL_LEQUAL)
        GlStateManager.color4f(0f, 0f, 0f, 0f)
        GlStateManager.color4f(1f, 1f, 1f, 1f)
    }
}

internal class LiveScene(val spot: LiveSpot) : AutoCloseable {
    private var terrain: LiveLegacyTerrain.Built? = null
    private var sceneTarget: RenderTarget? = null
    private val fogColor = BufferUtils.createFloatBuffer(FOG_COLOR_SIZE)

    fun place(): LiveSpotPlace = current()?.place ?: LiveSpotPlace(Vec3(0.0, 0.0, 0.0), 0f, 0.0)

    fun render(target: RenderTarget, aspect: Float, camera: LiveCamera, backdrop: LiveMountBackdrop? = null, drawEntities: (LiveSceneFrame) -> Unit): Boolean {
        val built = current() ?: return false
        val mc = Minecraft.getInstance()
        val scene = sceneTarget(target) ?: return false
        val fog = built.level.getFogColor(1f)
        LiveLegacyState.reset(true)
        scene.setClearColor(fog.x.toFloat(), fog.y.toFloat(), fog.z.toFloat(), 1f)
        scene.clear()
        scene.bindWrite(true)
        LiveLegacyState.reset(true)
        GlStateManager.colorMask(true, true, true, false)
        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.pushMatrix()
        GlStateManager.loadIdentity()
        Project.gluPerspective(camera.fov, aspect, NEAR, FAR)
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.pushMatrix()
        GlStateManager.loadIdentity()
        GlStateManager.rotatef(camera.pitch, 1f, 0f, 0f)
        GlStateManager.rotatef(camera.yaw + LiveCamera.HALF_TURN, 0f, 1f, 0f)
        val terrainCopy: RenderTarget?
        try {
            setupFog(fog)
            if (mc.level === built.level && mc.cameraEntity != null) {
                GlStateManager.disableAlphaTest()
                mc.levelRenderer.renderSky(1f, SKY_PASS)
            }
            Lighting.turnOff()
            GlStateManager.enableDepthTest()
            GlStateManager.depthMask(true)
            setupFog(fog)
            GlStateManager.pushMatrix()
            GlStateManager.translated(
                built.origin.x - camera.position.x,
                built.origin.y - camera.position.y,
                built.origin.z - camera.position.z,
            )
            drawTerrain(mc, built)
            terrainCopy = backdrop?.capture(scene)
            GlStateManager.popMatrix()
            resetTextures()
            drawEntities(LiveSceneFrame(camera, built))
            resetTextures()
            Lighting.turnOff()
            GlStateManager.disableFog()
        } finally {
            GlStateManager.colorMask(true, true, true, true)
            GlStateManager.matrixMode(GL11.GL_PROJECTION)
            GlStateManager.popMatrix()
            GlStateManager.matrixMode(GL11.GL_MODELVIEW)
            GlStateManager.popMatrix()
            GlStateManager.color4f(1f, 1f, 1f, 1f)
        }
        val fade = built.fade(System.nanoTime())
        val graded = LiveLegacyGrade.apply(scene, target, fade)
        if (graded && terrainCopy != null && LiveLegacyGrade.apply(terrainCopy, scene, fade)) backdrop.ready(scene)
        mc.renderTarget.bindWrite(true)
        return graded
    }

    private fun resetTextures() {
        GL13.glActiveTexture(GL13.GL_TEXTURE0)
        GlStateManager.activeTexture(GL13.GL_TEXTURE0)
        GlStateManager.enableTexture()
        GL11.glEnable(GL11.GL_TEXTURE_2D)
        GlStateManager.color4f(1f, 1f, 1f, 1f)
    }

    private fun setupFog(color: Vec3) {
        fogColor.clear()
        fogColor.put(color.x.toFloat()).put(color.y.toFloat()).put(color.z.toFloat()).put(1f)
        fogColor.flip()
        GlStateManager.enableFog()
        GlStateManager.fogMode(GL11.GL_LINEAR)
        GlStateManager.fogStart(spot.fogStart)
        GlStateManager.fogEnd(spot.fogEnd)
        GL11.glFog(GL11.GL_FOG_COLOR, fogColor)
    }

    private fun drawTerrain(mc: Minecraft, built: LiveLegacyTerrain.Built) {
        mc.gameRenderer.enableLightMap()
        resetTextures()
        mc.textureManager.bind(TextureAtlas.BLOCKS_LOCATION)
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, mc.textureManager.getTexture(TextureAtlas.BLOCKS_LOCATION).glId)
        GlStateManager.shadeModel(GL11.GL_SMOOTH)
        GlStateManager.disableAlphaTest()
        built.call(BlockLayer.SOLID)
        GlStateManager.enableAlphaTest()
        GlStateManager.alphaFunc(GL11.GL_GREATER, ALPHA_CUTOUT)
        built.call(BlockLayer.CUTOUT_MIPPED)
        built.call(BlockLayer.CUTOUT)
        GlStateManager.enableBlend()
        GlStateManager.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO)
        GlStateManager.depthMask(false)
        built.call(BlockLayer.TRANSLUCENT)
        GlStateManager.depthMask(true)
        GlStateManager.disableBlend()
        GlStateManager.shadeModel(GL11.GL_FLAT)
        mc.gameRenderer.disableLightMap()
    }

    private fun sceneTarget(target: RenderTarget): RenderTarget? {
        val width = target.width
        val height = target.height
        if (width <= 0 || height <= 0) return null
        val current = sceneTarget
        if (current != null && current.width == width && current.height == height) return current
        current?.destroyBuffers()
        return RenderTarget(width, height, true).also { sceneTarget = it }
    }

    private fun current(): LiveLegacyTerrain.Built? {
        val wanted = LiveLegacyTerrain.current(spot) ?: return null
        val held = terrain
        if (held === wanted) return wanted
        held?.let(LiveLegacyTerrain::release)
        LiveLegacyTerrain.retain(wanted)
        terrain = wanted
        return wanted
    }

    override fun close() {
        terrain?.let(LiveLegacyTerrain::release)
        terrain = null
        sceneTarget?.destroyBuffers()
        sceneTarget = null
    }

    private companion object {
        const val NEAR = 0.05f
        const val FAR = 512f
        const val FOG_COLOR_SIZE = 16
        const val SKY_PASS = 2
        const val ALPHA_CUTOUT = 0.1f
    }
}

internal object LiveLegacyTerrain {
    private val LOG = LoggerFactory.getLogger("polyplus/live-scene")

    class Built(val level: ClientLevel, val origin: BlockPos, val place: LiveSpotPlace, private val lists: Map<BlockLayer, Int>) {
        var refs = 0
        var idleSince = System.nanoTime()
        private val readyAt = System.nanoTime()

        fun fade(now: Long): Float = ((now - readyAt) / FADE_NANOS.toFloat()).coerceIn(0f, 1f)

        fun light(pos: BlockPos): Int = level.getLightColor(pos, 0)

        fun call(layer: BlockLayer) {
            lists[layer]?.let(GlStateManager::callList)
        }

        fun close() {
            lists.values.forEach { GL11.glDeleteLists(it, 1) }
        }
    }

    private class Pending(val level: ClientLevel, val origin: BlockPos, val place: LiveSpotPlace, val buffers: Map<BlockLayer, BufferBuilder>)

    private class Job(val level: ClientLevel, val future: CompletableFuture<Pending?>)

    private val built = HashMap<LiveSpot, Built>()
    private val jobs = HashMap<LiveSpot, Job>()
    private val sweeper = LivePreviewFrame { sweep() }
    private var sweeping = false

    fun prepareAll() {
        LiveSpot.values().forEach(::current)
    }

    fun releaseAll() {
        jobs.clear()
        built.entries.removeIf { (_, terrain) ->
            val idle = terrain.refs <= 0
            if (idle) terrain.close()
            idle
        }
    }

    fun current(spot: LiveSpot): Built? {
        startSweeping()
        val level = LiveSceneWorld.level() ?: return null
        val existing = built[spot]
        if (existing != null && existing.level === level) return existing
        val job = jobs[spot]?.takeIf { it.level === level } ?: start(spot, level)
        if (!job.future.isDone) return existing
        jobs.remove(spot)
        val pending = runCatching { job.future.join() }.getOrNull() ?: return existing
        val next = Built(pending.level, pending.origin, pending.place, upload(pending.buffers))
        existing?.let { if (it.refs <= 0) it.close() }
        built[spot] = next
        return next
    }

    fun retain(terrain: Built) {
        terrain.refs++
    }

    fun release(terrain: Built) {
        terrain.refs--
        if (terrain.refs <= 0) terrain.idleSince = System.nanoTime()
    }

    private fun start(spot: LiveSpot, level: ClientLevel): Job {
        val future = CompletableFuture.supplyAsync({ build(spot, level) }, LobbyUtil.ioPool())
        return Job(level, future).also { jobs[spot] = it }
    }

    private fun build(spot: LiveSpot, level: ClientLevel): Pending? = runCatching {
        val center = LiveSceneWorld.center(level) ?: return null
        val found = LiveSceneSpots(level).find(spot, center) ?: return null
        val origin = BlockPos(found.place.feet)
        val dispatcher = Minecraft.getInstance().blockRenderDispatcher
        val buffers = EnumMap<BlockLayer, BufferBuilder>(BlockLayer::class.java)
        for (layer in BlockLayer.values()) {
            buffers[layer] = BufferBuilder(BUFFER_BYTES).apply {
                begin(GL11.GL_QUADS, DefaultVertexFormat.BLOCK)
                offset(-origin.x.toDouble(), -origin.y.toDouble(), -origin.z.toDouble())
            }
        }
        for (x in found.min.x..found.max.x) for (y in found.min.y..found.max.y) for (z in found.min.z..found.max.z) {
            val pos = BlockPos(x, y, z)
            val state = level.getBlockState(pos)
            val block = state.block
            if (block.renderType == -1) continue
            val buffer = buffers[block.renderLayer] ?: continue
            dispatcher.render(state, pos, level, buffer)
        }
        buffers.values.forEach { it.end() }
        Pending(level, origin, found.place, buffers)
    }.onFailure {
        LOG.warn("[live-scene] could not build the lobby scene", it)
    }.getOrNull()

    private fun upload(buffers: Map<BlockLayer, BufferBuilder>): Map<BlockLayer, Int> {
        val uploader = BufferUploader()
        val lists = EnumMap<BlockLayer, Int>(BlockLayer::class.java)
        for ((layer, buffer) in buffers) {
            if (buffer.vertexCount == 0) continue
            val list = GL11.glGenLists(1)
            GL11.glNewList(list, GL11.GL_COMPILE)
            uploader.end(buffer)
            GL11.glEndList()
            lists[layer] = list
        }
        return lists
    }

    private fun startSweeping() {
        if (sweeping) return
        LivePreviewFrames.register(sweeper)
        sweeping = true
    }

    private fun sweep() {
        val now = System.nanoTime()
        val level = LiveSceneWorld.level()
        built.entries.removeIf { (_, terrain) ->
            val idle = terrain.refs <= 0 && (terrain.level !== level || now - terrain.idleSince > IDLE_NANOS)
            if (idle) terrain.close()
            idle
        }
        if (built.isEmpty() && jobs.isEmpty()) {
            LivePreviewFrames.unregister(sweeper)
            sweeping = false
        }
    }

    private const val BUFFER_BYTES = 2 * 1024 * 1024
    private const val IDLE_NANOS = 30_000_000_000L
    private const val FADE_NANOS = 300_000_000L
}

private object LiveLegacyGrade {
    private val LOG = LoggerFactory.getLogger("polyplus/live-scene")
    private var program = 0
    private var failed = false

    fun apply(source: RenderTarget, destination: RenderTarget, fade: Float): Boolean {
        val shader = shader()
        destination.bindWrite(true)
        LiveLegacyState.reset(false)
        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.pushMatrix()
        GlStateManager.loadIdentity()
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.pushMatrix()
        GlStateManager.loadIdentity()
        GlStateManager.disableDepthTest()
        GlStateManager.depthMask(false)
        GlStateManager.disableBlend()
        GlStateManager.disableAlphaTest()
        GlStateManager.disableFog()
        GL13.glActiveTexture(GL13.GL_TEXTURE0)
        GlStateManager.activeTexture(GL13.GL_TEXTURE0)
        GlStateManager.enableTexture()
        GlStateManager.color4f(1f, 1f, 1f, 1f)
        GlStateManager.bindTexture(source.colorTextureId)
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, source.colorTextureId)
        if (shader != 0) {
            val mood = LobbySky.mood
            GL20.glUseProgram(shader)
            GL20.glUniform1i(GL20.glGetUniformLocation(shader, "InSampler"), 0)
            GL20.glUniform4f(GL20.glGetUniformLocation(shader, "ColorModulator"), mood.night, mood.exposure, mood.golden, fade)
        }
        try {
            val tesselator = Tesselator.getInstance()
            val buffer = tesselator.buffer
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormat.POSITION_TEX)
            buffer.vertex(-1.0, -1.0, 0.0).texture(0.0, 0.0).nextVertex()
            buffer.vertex(1.0, -1.0, 0.0).texture(1.0, 0.0).nextVertex()
            buffer.vertex(1.0, 1.0, 0.0).texture(1.0, 1.0).nextVertex()
            buffer.vertex(-1.0, 1.0, 0.0).texture(0.0, 1.0).nextVertex()
            tesselator.end()
        } finally {
            if (shader != 0) GL20.glUseProgram(0)
            GlStateManager.depthMask(true)
            GlStateManager.enableDepthTest()
            GlStateManager.enableAlphaTest()
            GlStateManager.matrixMode(GL11.GL_PROJECTION)
            GlStateManager.popMatrix()
            GlStateManager.matrixMode(GL11.GL_MODELVIEW)
            GlStateManager.popMatrix()
        }
        return true
    }

    private fun shader(): Int {
        if (failed || program != 0) return program
        program = runCatching { build() }.onFailure {
            failed = true
            LOG.warn("[live-scene] grade shader unavailable, showing the ungraded scene", it)
        }.getOrDefault(0)
        return program
    }

    private fun build(): Int {
        val id = GL20.glCreateProgram()
        GL20.glAttachShader(id, compile(GL20.GL_VERTEX_SHADER, "live_scene_grade.vsh"))
        GL20.glAttachShader(id, compile(GL20.GL_FRAGMENT_SHADER, "live_scene_grade.fsh"))
        GL20.glLinkProgram(id)
        check(GL20.glGetProgrami(id, GL20.GL_LINK_STATUS) == GL11.GL_TRUE) { GL20.glGetProgramInfoLog(id, LOG_LENGTH) }
        return id
    }

    private fun compile(type: Int, name: String): Int {
        val source = checkNotNull(LiveLegacyGrade::class.java.getResourceAsStream("/assets/polyplus/shaders/legacy/$name")).use { it.readBytes().decodeToString() }
        val id = GL20.glCreateShader(type)
        GL20.glShaderSource(id, source)
        GL20.glCompileShader(id)
        check(GL20.glGetShaderi(id, GL20.GL_COMPILE_STATUS) == GL11.GL_TRUE) { GL20.glGetShaderInfoLog(id, LOG_LENGTH) }
        return id
    }

    private const val LOG_LENGTH = 4096
}

internal fun prepareLiveScenes() = LiveLegacyTerrain.prepareAll()

internal fun releaseLiveScenes() = LiveLegacyTerrain.releaseAll()
*///?}
