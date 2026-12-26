package org.polyfrost.polyplus.client.gui.onboarding.live

//? if = 1.8.9 {
/*import com.mojang.authlib.GameProfile
import com.mojang.blaze3d.platform.NativeImage
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.multiplayer.ClientPacketListener
import net.minecraft.client.multiplayer.PlayerInfo
import net.minecraft.client.player.LocalPlayer
import net.minecraft.client.player.RemotePlayer
import net.minecraft.client.render.model.PlayerModelPart
import net.minecraft.client.render.platform.GLX
import com.mojang.blaze3d.platform.GlStateManager
import com.mojang.blaze3d.platform.Lighting
import net.minecraft.client.resource.skin.DefaultSkinUtils
import net.minecraft.core.BlockPos
import net.minecraft.entity.living.attribute.EntityAttributes
import net.minecraft.entity.living.mob.passive.animal.HorseBaseEntity
import net.minecraft.resources.Identifier
import net.minecraft.scoreboard.team.AbstractTeam
import net.minecraft.stat.PlayerStats
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.phys.Vec3
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL15
import org.lwjgl.opengl.GL20
import org.polyfrost.polyplus.client.lobby.isPassenger

internal class LivePlayerAvatar(level: ClientLevel, profile: GameProfile) : RemotePlayer(level, profile) {
    var shownSkin: LiveSkin? = null
    var driving = false
    var wantSprint = false

    init {
        isSilent = true
        noClip = false
        stepHeight = STEP_HEIGHT
    }

    fun walk(input: Float) {
        forwardSpeed = input
        sidewaysSpeed = 0f
    }

    override fun getSkinTextureLocation(): Identifier = shownSkin?.texture ?: DefaultSkinUtils.getDefaultSkin(uuid)

    override fun getCapeTextureLocation(): Identifier? = shownSkin?.cape

    override fun getModelType(): String = if (shownSkin?.slim == true) SLIM_MODEL else WIDE_MODEL

    override fun getInfo(): PlayerInfo? = null

    override fun hasInfo(): Boolean = true

    override fun hasSkinTexture(): Boolean = true

    override fun isSpectator(): Boolean = false

    override fun getTeam(): AbstractTeam? = null

    override fun isModelPartVisible(part: PlayerModelPart): Boolean = true

    override fun isLocallyControlled(): Boolean = true

    override fun pushAwayCollidingEntities() = Unit

    override fun playStepSound(pos: BlockPos, block: Block) = Unit

    override fun aiStep() {
        super.aiStep()
        if (!driving || isPassenger) return
        if (isSprinting != wantSprint) isSprinting = wantSprint
        speed = getAttribute(EntityAttributes.MOVEMENT_SPEED).get().toFloat()
        val walkSpeedO = lastWalkAnimationSpeed
        val walkSpeed = walkAnimationSpeed
        val walkProgress = walkAnimationProgress
        moveRelative(sidewaysSpeed, forwardSpeed)
        lastWalkAnimationSpeed = walkSpeedO
        walkAnimationSpeed = walkSpeed
        walkAnimationProgress = walkProgress
    }

    private companion object {
        const val STEP_HEIGHT = 0.6f
        const val SLIM_MODEL = "slim"
        const val WIDE_MODEL = "default"
    }
}

internal class LivePlayerHorse(level: ClientLevel) : HorseBaseEntity(level) {
    init {
        isSilent = true
    }

    override fun pushAwayCollidingEntities() = Unit

    override fun playStepSound(pos: BlockPos, block: Block) = Unit
}

internal class LiveNameGuard(
    mc: Minecraft,
    level: Level,
    connection: ClientPacketListener,
    stats: PlayerStats,
) : LocalPlayer(mc, level, connection, stats) {
    override fun getTeam(): AbstractTeam? = null
}

internal object LivePlayerMods : LiveModSupport() {
    private fun config(name: String): Any? = runCatching {
        Class.forName(name, false, LivePlayerMods::class.java.classLoader).getField("INSTANCE").get(null)
    }.getOrNull()

    private val waveyMovement: Any? by lazy {
        runCatching { config(WAVEY_CONFIG)?.let { it.javaClass.getMethod("getCapeMovement").invoke(it) } }
            .onFailure { warnOnce("wavey-capes", it) }
            .getOrNull()
    }

    private val skinLayerOptions: List<Any>? by lazy {
        runCatching {
            val config = config(SKIN_LAYERS_CONFIG) ?: return@runCatching null
            SKIN_LAYER_OPTIONS.map { config.javaClass.getMethod("get" + it.replaceFirstChar(Char::uppercaseChar)).invoke(config) }
        }.onFailure { warnOnce("skin-layers", it) }.getOrNull()
    }

    fun <T> withWaveyCapes(simulated: Boolean, block: () -> T): T {
        val option = waveyMovement ?: return block()
        val saved = runCatching { (option.javaClass.getMethod("get").invoke(option) as Enum<*>).name }.getOrNull() ?: return block()
        val wanted = if (!simulated) MOVEMENT_VANILLA else if (saved == MOVEMENT_VANILLA) MOVEMENT_WAVEY else saved
        val setter = runCatching { option.javaClass.getMethod("setByName", String::class.java) }.getOrNull() ?: return block()
        runCatching { setter.invoke(option, wanted) }.onFailure { warnOnce("wavey-capes-set", it) }
        try {
            return if (simulated) withModEnabled(WAVEY_ID, block) else block()
        } finally {
            val _ = runCatching { setter.invoke(option, saved) }
        }
    }

    fun <T> withSkinLayers(enabled: Boolean, block: () -> T): T {
        val options = skinLayerOptions ?: return block()
        val saved = runCatching { options.map { it.javaClass.getMethod("get").invoke(it) } }.getOrNull() ?: return block()
        runCatching { options.forEach { it.javaClass.getMethod("set", Any::class.java).invoke(it, enabled) } }
            .onFailure { warnOnce("skin-layers-set", it) }
        try {
            return if (enabled) withModEnabled(SKIN_LAYERS_ID, block) else block()
        } finally {
            val _ = runCatching { options.forEachIndexed { i, option -> option.javaClass.getMethod("set", Any::class.java).invoke(option, saved[i]) } }
        }
    }

    fun hasOuterLayer(skin: LiveSkin): Boolean? = if (skinLayerOptions == null) null else outerLayer(skin.texture, ::readLayered)

    private fun readLayered(id: Identifier): Boolean? {
        val texture = Minecraft.getInstance().textureManager.getTexture(id) ?: return null
        val image = runCatching {
            GlStateManager.bindTexture(texture.glId)
            val width = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH)
            val height = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT)
            if (width != SKIN_SIZE || height != SKIN_SIZE) return@runCatching null
            NativeImage(SKIN_SIZE, SKIN_SIZE, false).also { it.downloadTexture(0, false) }
        }.onFailure { warnOnce("skin-readback", it) }.getOrNull()
        return image?.use(::layered)
    }

    private const val WAVEY_CONFIG = "org.polyfrost.waveycapes.config.WaveyCapesConfig"
    private const val WAVEY_ID = "legacy-waveycapes"
    private const val MOVEMENT_VANILLA = "VANILLA"
    private const val MOVEMENT_WAVEY = "BASIC_SIMULATION_3D"
    private const val SKIN_LAYERS_CONFIG = "org.polyfrost.skinlayers.config.SkinLayersConfig"
    private const val SKIN_LAYERS_ID = "legacy-skin-layers"
    private val SKIN_LAYER_OPTIONS = listOf("enableHat", "enableJacket", "enableLeftSleeve", "enableRightSleeve", "enableLeftPants", "enableRightPants")
}

/** The 1.8.9 side of what [LivePlayerStage] draws in the scene, leaving the game's own render state as it was */
internal fun submit(frame: LiveSceneFrame, draw: LiveDraw, pos: Vec3) {
    val entity = draw.entity
    val partial = draw.partial
    val eye = frame.camera.position
    val mc = Minecraft.getInstance()
    val dispatcher = mc.entityRenderDispatcher
    val packed = entity.getLightLevel(partial)
    val block = maxOf((packed shr BLOCK_SHIFT) and LIGHT_MASK, MIN_LIGHT)
    val sky = maxOf((packed shr SKY_SHIFT) and LIGHT_MASK, MIN_LIGHT)
    val light = (block shl BLOCK_SHIFT) or (sky shl SKY_SHIFT)
    val rel = frame.relative(pos)
    val yaw = rotLerp(partial, entity.yRotO, entity.yRot)
    val camera = dispatcher.camera
    val world = dispatcher.world
    val cameraX = dispatcher.cameraX
    val cameraY = dispatcher.cameraY
    val cameraZ = dispatcher.cameraZ
    val localPlayer = mc.player
    val arrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING)
    val elementBuffer = GL11.glGetInteger(GL15.GL_ELEMENT_ARRAY_BUFFER_BINDING)
    val program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
    GL11.glPushClientAttrib(GL11.GL_CLIENT_ALL_ATTRIB_BITS)
    try {
        dispatcher.camera = entity
        dispatcher.world = entity.world
        dispatcher.cameraX = eye.x
        dispatcher.cameraY = eye.y
        dispatcher.cameraZ = eye.z
        if (localPlayer == null) mc.player = LivePlayerAvatars.nameGuard()
        GLX.multiTexCoord2f(GLX.GL_TEXTURE1, (light % LIGHTMAP_SPLIT).toFloat(), (light / LIGHTMAP_SPLIT).toFloat())
        GlStateManager.color4f(1f, 1f, 1f, 1f)
        Lighting.turnOn()
        mc.gameRenderer.enableLightMap()
        runCatching { dispatcher.render(entity, rel.x, rel.y, rel.z, yaw, partial) }
            .onFailure { LivePlayerAvatars.warn("draw", it) }
    } finally {
        mc.gameRenderer.disableLightMap()
        Lighting.turnOff()
        GL11.glPopClientAttrib()
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, arrayBuffer)
        GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, elementBuffer)
        GL20.glUseProgram(program)
        GlStateManager.activeTexture(GLX.GL_TEXTURE0)
        GlStateManager.color4f(1f, 1f, 1f, 1f)
        mc.player = localPlayer
        dispatcher.camera = camera
        dispatcher.world = world
        dispatcher.cameraX = cameraX
        dispatcher.cameraY = cameraY
        dispatcher.cameraZ = cameraZ
    }
}

private const val MIN_LIGHT = 14
private const val BLOCK_SHIFT = 4
private const val SKY_SHIFT = 20
private const val LIGHT_MASK = 0xF
private const val LIGHTMAP_SPLIT = 65536
*///?}
