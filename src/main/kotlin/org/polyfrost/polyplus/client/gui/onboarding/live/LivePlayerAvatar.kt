package org.polyfrost.polyplus.client.gui.onboarding.live

import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.resources.Identifier
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.cosmetics.CosmeticAssetCache
import org.polyfrost.polyplus.client.cosmetics.CosmeticCatalog
import org.polyfrost.polyplus.client.cosmetics.LocalAccountSkin
import org.polyfrost.polyplus.client.cosmetics.MojangCapeService
import org.slf4j.LoggerFactory
import sun.misc.Unsafe
//? if > 1.8.9 {
import com.mojang.authlib.GameProfile
import com.mojang.blaze3d.platform.NativeImage
import net.minecraft.client.multiplayer.PlayerInfo
import net.minecraft.client.player.RemotePlayer
import net.minecraft.client.resources.DefaultPlayerSkin
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.player.PlayerModelPart
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3
//?} else {
/*import net.minecraft.client.player.LocalPlayer
import net.minecraft.client.resource.skin.DefaultSkinUtils
import java.awt.image.BufferedImage
import javax.imageio.ImageIO
*///?}
//? if >= 1.21.11 {
import net.minecraft.core.ClientAsset
import net.minecraft.world.entity.animal.equine.Horse
import net.minecraft.world.entity.player.PlayerModelType
import net.minecraft.world.entity.player.PlayerSkin
import net.minecraft.world.level.GameType
//?} elif = 1.21.1 {
/*import net.minecraft.client.resources.PlayerSkin
import net.minecraft.world.entity.animal.horse.Horse
import net.minecraft.world.entity.player.Player
*///?}
//? if >= 26.4 {
import org.polyfrost.polyplus.client.utils.DynamicTexture
import org.polyfrost.polyplus.client.utils.register
//?} else {
/*import net.minecraft.client.renderer.texture.DynamicTexture
*///?}
//? if >= 26.2 {
import net.minecraft.world.entity.EntityTypes
//?} elif > 1.8.9 {
/*import net.minecraft.world.entity.EntityType as EntityTypes
*///?}

//? if > 1.8.9 {
internal class LivePlayerAvatar(level: ClientLevel, profile: GameProfile) : RemotePlayer(level, profile) {
    var shownSkin: PlayerSkin? = null
    var driving = false
    var wantSprint = false

    init {
        isSilent = true
    }

    fun walk(input: Float) {
        zza = input
        xxa = 0f
    }

    override fun getSkin(): PlayerSkin = shownSkin ?: DefaultPlayerSkin.get(uuid)

    override fun getPlayerInfo(): PlayerInfo? = null

    //? if >= 1.21.11 {
    override fun gameMode(): GameType? = null
    //?}

    override fun distanceToSqr(pos: Vec3): Double = Double.MAX_VALUE

    override fun isModelPartShown(part: PlayerModelPart): Boolean = true

    //? if >= 1.21.11 {
    override fun isLocalClientAuthoritative(): Boolean = true
    //?} else {
    /*override fun isControlledByLocalInstance(): Boolean = true
    *///?}

    override fun pushEntities() = Unit

    override fun playStepSound(pos: BlockPos, blockState: BlockState) = Unit

    override fun aiStep() {
        super.aiStep()
        if (!driving || isPassenger) return
        if (isSprinting != wantSprint) isSprinting = wantSprint
        speed = getAttributeValue(Attributes.MOVEMENT_SPEED).toFloat()
        travel(Vec3(xxa.toDouble(), 0.0, zza.toDouble()))
    }
}

internal class LivePlayerHorse(level: ClientLevel) : Horse(EntityTypes.HORSE, level) {
    init {
        isSilent = true
    }

    //? if = 1.21.1 {
    /*override fun isControlledByLocalInstance(): Boolean = true

    override fun isInvisibleTo(player: Player): Boolean = false
    *///?}

    override fun pushEntities() = Unit

    override fun playStepSound(pos: BlockPos, blockState: BlockState) = Unit
}
//?}

internal object LivePlayerAvatars {
    private val LOG = LoggerFactory.getLogger("polyplus/live-player")
    private val warned = HashSet<String>()
    private var nextId = FIRST_ID

    fun lobbyLevel(): ClientLevel? = LiveSceneWorld.level()

    fun player(level: ClientLevel): LivePlayerAvatar? =
        runCatching { LivePlayerAvatar(level, LocalAccountSkin.profile()).also { it.id = nextId++ } }.onFailure { warn("player", it) }.getOrNull()

    fun horse(level: ClientLevel): LivePlayerHorse? =
        runCatching { LivePlayerHorse(level).also { it.id = nextId++ } }.onFailure { warn("horse", it) }.getOrNull()

    fun warn(key: String, error: Throwable) {
        if (warned.add(key)) LOG.warn("[live-player] {} preview failed", key, error)
    }

    //? if > 1.8.9 {
    private var detached: ClientLevel? = null

    fun level(): ClientLevel? = lobbyLevel() ?: detachedLevel()

    fun release() {
        detached = null
    }

    private fun detachedLevel(): ClientLevel? {
        detached?.let { return it }
        return runCatching { unsafe().allocateInstance(ClientLevel::class.java) as ClientLevel }
            .onFailure { warn("detached level", it) }
            .getOrNull()
            .also { detached = it }
    }
    //?} else {
    /*private var guard: LocalPlayer? = null

    fun level(): ClientLevel? = lobbyLevel()

    fun release() = Unit

    fun nameGuard(): LocalPlayer? {
        guard?.let { return it }
        return runCatching { unsafe().allocateInstance(LiveNameGuard::class.java) as LocalPlayer }
            .onFailure { warn("name guard", it) }
            .getOrNull()
            .also { guard = it }
    }
    *///?}

    fun unsafe(): Unsafe {
        val field = Unsafe::class.java.getDeclaredField("theUnsafe")
        field.isAccessible = true
        return field.get(null) as Unsafe
    }

    private const val FIRST_ID = Int.MIN_VALUE + 4096
}

//? if >= 1.21.11 {
internal typealias LiveSkin = PlayerSkin
private typealias LiveCape = ClientAsset.Texture
//?} elif = 1.21.1 {
/*internal typealias LiveSkin = PlayerSkin
private typealias LiveCape = Identifier
*///?} else {
/*internal class LiveSkin(val texture: Identifier, val slim: Boolean, val cape: Identifier?)
private typealias LiveCape = Identifier
*///?}

//? if > 1.8.9 {
private typealias LiveImage = NativeImage
//?} else {
/*private typealias LiveImage = BufferedImage
*///?}

internal object LivePlayerSkins {
    fun layered(skin: LiveSkin): LiveSkin = if (LivePlayerMods.hasOuterLayer(skin) == false) showcase ?: skin else skin

    fun withCape(skin: LiveSkin): LiveSkin {
        //? if >= 1.21.11 {
        val cape = localCape()?.let { ClientAsset.ResourceTexture(it) } ?: skin.cape() ?: fallbackCape ?: return skin
        return PlayerSkin(skin.body(), cape, skin.elytra(), skin.model(), skin.secure())
        //?} elif = 1.21.1 {
        /*val cape = localCape() ?: skin.capeTexture() ?: fallbackCape ?: return skin
        return PlayerSkin(skin.texture(), skin.textureUrl(), cape, skin.elytraTexture(), skin.model(), skin.secure())
        *///?} else {
        /*return LiveSkin(skin.texture, skin.slim, localCape() ?: skin.cape ?: fallbackCape ?: return skin)
        *///?}
    }

    private fun localCape(): Identifier? = runCatching {
        CosmeticCatalog.localEquipped().cape?.let { CosmeticAssetCache.getCapeResource(it) }
            ?: MojangCapeService.localCapeTexture()
    }.getOrNull()

    private val showcase: LiveSkin? by lazy {
        runCatching {
            val picture = readImage(PolyPlusConstants.ID, "onboarding/showcase-skin.png") ?: return@lazy null
            val texture = register("onboarding/showcase_skin", picture)
            //? if >= 1.21.11 {
            PlayerSkin(texture, null, null, PlayerModelType.WIDE, true)
            //?} elif = 1.21.1 {
            /*PlayerSkin(texture, null, null, null, PlayerSkin.Model.WIDE, true)
            *///?} else {
            /*LiveSkin(texture, false, null)
            *///?}
        }.getOrNull()
    }

    private val fallbackCape: LiveCape? by lazy {
        runCatching {
            val cloth = readImage(VANILLA, CLOTH_TEXTURE)
            val trim = readImage(VANILLA, TRIM_TEXTURE)
            val image = newImage(CAPE_WIDTH, CAPE_HEIGHT)
            for (y in 0 until CAPE_HEIGHT) {
                for (x in 0 until CAPE_WIDTH) {
                    val face = y in 1..CAPE_FACE_HEIGHT && (x in 1..CAPE_FACE_WIDTH || x in CAPE_BACK_U until CAPE_BACK_U + CAPE_FACE_WIDTH)
                    val u = if (x <= CAPE_FACE_WIDTH) x else x - CAPE_BACK_U + 1
                    val border = face && (y == 1 || y == CAPE_FACE_HEIGHT || u == 1 || u == CAPE_FACE_WIDTH)
                    val source = if (face && !border) cloth else trim
                    val fallbackColor = if (face && !border) CLOTH_COLOR else TRIM_COLOR
                    val color = source?.let { readPixel(it, x % it.width, y % it.height) } ?: fallbackColor
                    writePixel(image, x, y, color or OPAQUE)
                }
            }
            //? if > 1.8.9 {
            cloth?.close()
            trim?.close()
            //?}
            register("onboarding/live_cape", image)
        }.getOrNull()
    }

    private fun readImage(namespace: String, path: String): LiveImage? = runCatching {
        val file = Minecraft.getInstance().resourceManager.getResource(Identifier.fromNamespaceAndPath(namespace, path))
        //? if > 1.8.9 {
        file.orElse(null)?.open()?.use { NativeImage.read(it) }
        //?} else {
        /*file.asStream().use { ImageIO.read(it) }
        *///?}
    }.getOrNull()

    private fun register(path: String, image: LiveImage): LiveCape {
        val id = Identifier.fromNamespaceAndPath(PolyPlusConstants.ID, path)
        val textures = Minecraft.getInstance().textureManager
        //? if >= 1.21.11 {
        val asset = ClientAsset.ResourceTexture(id)
        textures.register(asset.texturePath(), DynamicTexture({ id.toString() }, image))
        return asset
        //?} else {
        /*textures.register(id, DynamicTexture(image))
        return id
        *///?}
    }

    //? if > 1.8.9 {
    fun base(): PlayerSkin = runCatching { LocalAccountSkin.skin() }.getOrNull() ?: DefaultPlayerSkin.get(LocalAccountSkin.profile())

    private fun newImage(width: Int, height: Int) = NativeImage(width, height, true)

    private const val CLOTH_TEXTURE = "textures/block/red_wool.png"
    private const val TRIM_TEXTURE = "textures/block/white_wool.png"
    //?} else {
    /*fun base(): LiveSkin {
        val profile = LocalAccountSkin.profile()
        val textures = runCatching { LocalAccountSkin.textures() }.getOrNull()
        val texture = textures?.texture
        if (texture != null) return LiveSkin(texture, textures.slim == true, textures.cape)
        return LiveSkin(DefaultSkinUtils.getDefaultSkin(profile.id), DefaultSkinUtils.getDefaultModelType(profile.id) == "slim", null)
    }

    private fun newImage(width: Int, height: Int) = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)

    private fun readPixel(image: BufferedImage, x: Int, y: Int): Int = image.getRGB(x, y)

    private fun writePixel(image: BufferedImage, x: Int, y: Int, argb: Int) = image.setRGB(x, y, argb)

    private const val CLOTH_TEXTURE = "textures/blocks/wool_colored_red.png"
    private const val TRIM_TEXTURE = "textures/blocks/wool_colored_white.png"
    *///?}

    //? if >= 1.21.11 {
    fun texture(skin: PlayerSkin): Identifier = skin.body().texturePath()

    fun slim(skin: PlayerSkin): Boolean = skin.model() == PlayerModelType.SLIM

    private fun readPixel(image: NativeImage, x: Int, y: Int): Int = image.getPixel(x, y)

    private fun writePixel(image: NativeImage, x: Int, y: Int, argb: Int) = image.setPixel(x, y, argb)
    //?} elif = 1.21.1 {
    /*fun texture(skin: PlayerSkin): Identifier = skin.texture()

    fun slim(skin: PlayerSkin): Boolean = skin.model() == PlayerSkin.Model.SLIM

    private fun readPixel(image: NativeImage, x: Int, y: Int): Int = swapRedBlue(image.getPixelRGBA(x, y))

    private fun writePixel(image: NativeImage, x: Int, y: Int, argb: Int) = image.setPixelRGBA(x, y, swapRedBlue(argb))

    private fun swapRedBlue(color: Int): Int =
        (color and GREEN_ALPHA) or ((color shr RED_SHIFT) and CHANNEL) or ((color and CHANNEL) shl RED_SHIFT)

    private const val GREEN_ALPHA = 0xFF00FF00.toInt()
    private const val CHANNEL = 0xFF
    private const val RED_SHIFT = 16
    *///?}

    private const val VANILLA = "minecraft"
    private const val CAPE_WIDTH = 64
    private const val CAPE_HEIGHT = 32
    private const val CAPE_BACK_U = 12
    private const val CAPE_FACE_WIDTH = 10
    private const val CAPE_FACE_HEIGHT = 16
    private const val CLOTH_COLOR = 0xFFA12722.toInt()
    private const val TRIM_COLOR = 0xFFE9ECEC.toInt()
    private const val OPAQUE = 0xFF000000.toInt()
}
