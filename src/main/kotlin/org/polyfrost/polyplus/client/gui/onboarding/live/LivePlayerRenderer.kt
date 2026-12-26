package org.polyfrost.polyplus.client.gui.onboarding.live

import com.mojang.blaze3d.pipeline.RenderTarget
import net.minecraft.client.Minecraft
import net.minecraft.util.Mth
import net.minecraft.world.phys.Vec3
import org.polyfrost.compose.render.RenderContext
import kotlin.math.PI
import kotlin.math.sin
//? if > 1.8.9 {
import net.minecraft.client.renderer.entity.LivingEntityRenderer
import kotlin.math.atan
import kotlin.math.tan
//?}
//? if >= 26.1 {
import net.minecraft.util.LightCoordsUtil
//?} elif > 1.8.9 {
/*import net.minecraft.client.renderer.LightTexture as LightCoordsUtil
*///?}
//? if >= 1.21.11 {
import net.minecraft.client.model.player.PlayerModel
import net.minecraft.client.renderer.entity.state.AvatarRenderState
import net.minecraft.client.renderer.entity.state.EntityRenderState
import net.minecraft.client.renderer.entity.state.HorseRenderState
import net.minecraft.world.entity.animal.equine.Variant
//?} else {
/*import net.minecraft.world.entity.LivingEntity
*///?}
//? if = 1.21.1 {
/*import net.minecraft.client.Camera
import net.minecraft.client.model.PlayerModel
*///?}

//? if >= 1.21.11 {
internal typealias LiveDraw = EntityRenderState
internal typealias LivePlayerModel = PlayerModel
//?} else {
/*internal class LiveDraw(val entity: LivingEntity, val partial: Float)
*///?}
//? if = 1.21.1 {
/*internal typealias LivePlayerModel = PlayerModel<*>
*///?}

internal class LivePlayerStage(
    private val tweak: LiveTweak,
    private val ours: Boolean,
    //? if > 1.8.9
    private val pause: LivePauseShot? = null,
) : RenderBlocksContent {
    var horseOpacity = LiveOurs.HORSE_OPACITY
    private val mountBackdrop = if (tweak == LiveTweak.MOUNT && ours) LiveMountBackdrop() else null
    val actor = LivePlayerActor(tweak, ours)

    private val scene = LiveScene(if (tweak == LiveTweak.SKIN_LAYERS) LiveSpot.STANDING else LiveSpot.RIDING_PATH)
    private val startNanos = System.nanoTime()

    override fun render(renderer: RenderBlocksRenderer, target: RenderTarget, width: Int, height: Int, aspect: Float, nowNanos: Long): Boolean {
        mountBackdrop?.beginFrame()
        val place = scene.place()
        actor.place = place
        //? if > 1.8.9
        actor.onLobbyGround = scene.onLobbyGround
        val partial = LivePlayerScene.partial()
        val base = LivePlayerSkins.base()
        val player = actor.player ?: return scene.render(target, aspect, LiveCamera.orbit(place, 0f, IDLE_DISTANCE, IDLE_HEIGHT)) { }
        val pos = actor.position(player, partial)
        //? if > 1.8.9 {
        if (pause != null) {
            player.shownSkin = base
            val camera = pauseCamera(aspect, place, pos, pause)
            return if (pause.tag == null) scene.render(target, aspect, camera) { } else renderPlayer(target, aspect, camera, player, pos, partial)
        }
        //?}
        player.shownSkin = when (tweak) {
            LiveTweak.CAPES -> LivePlayerSkins.withCape(base)
            LiveTweak.SKIN_LAYERS -> LivePlayerSkins.layered(base)
            else -> base
        }
        val camera = when (tweak) {
            LiveTweak.CAPES -> {
                val behind = LiveSpotPlace(pos, rotLerp(partial, player.yRotO, player.yRot), 0.0)
                LiveCamera.orbit(behind, CAPE_ORBIT, CAPE_DISTANCE, CAPE_HEIGHT, CAPE_TARGET)
            }

            LiveTweak.SKIN_LAYERS -> {
                val time = ((nowNanos - startNanos) / NANOS_PER_SECOND).toFloat()
                val angle = SKIN_ORBIT + SKIN_SWAY * sin(time * TAU / SKIN_PERIOD)
                LiveCamera.orbit(place, angle, SKIN_DISTANCE, SKIN_HEIGHT, SKIN_TARGET, SKIN_FOV)
            }

            LiveTweak.SPRINT -> {
                val beside = LiveSpotPlace(pos, place.yaw, 0.0)
                LiveCamera.orbit(beside, SIDE_ANGLE, SPRINT_DISTANCE, SPRINT_HEIGHT, SPRINT_TARGET, LiveCamera.DEFAULT_FOV * actor.fovScale(partial))
            }

            LiveTweak.MOUNT -> return renderMount(target, aspect, player, pos, partial)

            else -> return false
        }
        return renderPlayer(target, aspect, camera, player, pos, partial)
    }

    override fun release(): List<AutoCloseable> = listOfNotNull(scene, mountBackdrop)

    override fun drawOverlay(ctx: RenderContext, width: Float, height: Float) {
        mountBackdrop?.draw(ctx, width, height)
    }

    private fun renderPlayer(target: RenderTarget, aspect: Float, camera: LiveCamera, player: LivePlayerAvatar, pos: Vec3, partial: Float): Boolean {
        val draw = actor.extract(player, partial) ?: return scene.render(target, aspect, camera) { }
        //? if >= 1.21.11 {
        if (draw is AvatarRenderState) {
            draw.nameTag = null
            if (tweak == LiveTweak.CAPES) draw.showCape = true
            if (tweak == LiveTweak.SKIN_LAYERS && pause == null) LivePlayerMods.attachEntity(draw, null)
        }
        //?}
        val show = { scene.render(target, aspect, camera) { frame -> submit(frame, draw, pos) } }
        return withSkinLayers(player) {
            if (tweak == LiveTweak.CAPES) LivePlayerMods.withWaveyCapes(ours, show) else show()
        }
    }

    //? if > 1.8.9 {
    private fun withSkinLayers(player: LivePlayerAvatar, block: () -> Boolean): Boolean {
        val renderer = Minecraft.getInstance().entityRenderDispatcher.getRenderer(player)
        //? if >= 1.21.11 {
        val model = (renderer as? LivingEntityRenderer<*, *, *>)?.model as? LivePlayerModel
        //?} else {
        /*val model = (renderer as? LivingEntityRenderer<*, *>)?.model as? LivePlayerModel
        *///?}
        return LivePlayerMods.withSkinLayers(model, if (tweak == LiveTweak.SKIN_LAYERS && ours) player.skin else null, block)
    }

    /**
     * The world behind a pause menu preview. Full keeps the player's own view; Spotlight steps the camera back and
     * round to face the player, who stands left of centre so the menu on the right doesn't cover them
     */
    private fun pauseCamera(aspect: Float, place: LiveSpotPlace, pos: Vec3, shot: LivePauseShot): LiveCamera {
        // Looking back across the lobby, the open side, rather than at the wall the player stands facing
        val tag = shot.tag ?: return LiveCamera(pos.add(0.0, PAUSE_EYES, 0.0), place.yaw + PAUSE_LOOK_TURN, PAUSE_LOOK_PITCH)
        val framed = LiveCamera.orbit(place, PAUSE_ORBIT, PAUSE_DISTANCE, PAUSE_HEIGHT, PAUSE_TARGET, PAUSE_FOV.toFloat())
        val half = tan(Math.toRadians(PAUSE_FOV / 2.0))
        // Turning right by this angle slides the player from the middle to PAUSE_PLAYER_X across the picture
        val turn = Math.toDegrees(atan((0.5 - PAUSE_PLAYER_X) * 2.0 * half * aspect)).toFloat()
        val camera = LiveCamera(framed.position, framed.yaw + turn, framed.pitch, PAUSE_FOV.toFloat())
        tag.place(camera, pos.add(0.0, PAUSE_TAG_HEIGHT, 0.0), aspect)
        return camera
    }
    //?} else {
    /*private fun withSkinLayers(player: LivePlayerAvatar, block: () -> Boolean): Boolean =
        LivePlayerMods.withSkinLayers(tweak == LiveTweak.SKIN_LAYERS && ours, block)
    *///?}

    private fun renderMount(target: RenderTarget, aspect: Float, player: LivePlayerAvatar, pos: Vec3, partial: Float): Boolean {
        //? if > 1.8.9 {
        val fov = Minecraft.getInstance().options.fov().get().toFloat()
        //?} else {
        /*val fov = Minecraft.getInstance().options.fov
        *///?}
        val camera = LiveCamera(
            pos.add(0.0, player.eyeHeight.toDouble(), 0.0),
            rotLerp(partial, player.yRotO, player.yRot),
            Mth.lerp(partial, player.xRotO, player.xRot),
            fov * actor.fovScale(partial),
        )
        val horse = actor.horse ?: return scene.render(target, aspect, camera) { }
        val horsePos = actor.position(horse, partial)
        val opacity = if (ours) (horseOpacity / FULL_OPACITY).coerceIn(0f, 1f) else 1f
        val backdrop = mountBackdrop?.takeIf { opacity > 0f && opacity < 1f }?.also { it.opacity = opacity }
        val draw = actor.extract(horse, partial)
        return scene.render(target, aspect, camera, backdrop) draw@{ frame ->
            if (draw == null || opacity == 0f) return@draw
            //? if >= 1.21.11 {
            draw.nameTag = null
            LivePlayerMods.mountOpacity(draw, FULL_OPACITY)
            if (draw is HorseRenderState) {
                draw.variant = Variant.CHESTNUT
                draw.isInvisible = false
                draw.isInvisibleToPlayer = false
            }
            //?} elif = 1.21.1 {
            /*horse.isInvisible = false
            *///?}
            submit(frame, draw, horsePos)
        }
    }

    //? if > 1.8.9 {
    private fun submit(frame: LiveSceneFrame, draw: LiveDraw, pos: Vec3) {
        val dispatcher = Minecraft.getInstance().entityRenderDispatcher
        val scene = when {
            !actor.physics -> frame.light(pos.add(0.0, LIGHT_PROBE, 0.0))

            //? if >= 1.21.11 {
            else -> draw.lightCoords
            //?} else {
            /*else -> dispatcher.getPackedLightCoords(draw.entity, draw.partial)
            *///?}
        }
        val light = LightCoordsUtil.pack(
            maxOf(LightCoordsUtil.block(scene), MIN_LIGHT),
            maxOf(LightCoordsUtil.sky(scene), MIN_LIGHT),
        )
        val rel = frame.relative(pos)
        //? if >= 1.21.11 {
        draw.lightCoords = light
        dispatcher.submit(draw, frame.cameraState, rel.x, rel.y, rel.z, frame.pose, frame.collector)
        //?} else {
        /*val yaw = rotLerp(draw.partial, draw.entity.yRotO, draw.entity.yRot)
        val camera = dispatcher.camera
        dispatcher.camera = standIn
        try {
            dispatcher.render(draw.entity, rel.x, rel.y, rel.z, yaw, draw.partial, frame.pose, frame.buffers, light)
        } catch (e: Throwable) {
            LivePlayerAvatars.warn("draw", e)
        } finally {
            dispatcher.camera = camera
        }
        *///?}
    }
    //?}

    private companion object {
        const val TAU = (PI * 2.0).toFloat()
        const val NANOS_PER_SECOND = 1_000_000_000.0
        const val FULL_OPACITY = 100f
        const val IDLE_DISTANCE = 3.5
        const val IDLE_HEIGHT = 1.4
        const val CAPE_ORBIT = 150f
        const val CAPE_DISTANCE = 3.4
        const val CAPE_HEIGHT = 1.7
        const val CAPE_TARGET = 1.1
        const val SKIN_ORBIT = -60f
        const val SKIN_SWAY = 18f
        const val SKIN_PERIOD = 12f
        const val SKIN_DISTANCE = 2.0
        const val SKIN_HEIGHT = 1.6
        const val SKIN_TARGET = 1.4
        const val SKIN_FOV = 50f
        const val SIDE_ANGLE = 90f
        const val SPRINT_DISTANCE = 4.2
        const val SPRINT_HEIGHT = 1.3
        const val SPRINT_TARGET = 0.95

        //? if > 1.8.9 {
        const val LIGHT_PROBE = 0.5
        const val MIN_LIGHT = 14
        const val PAUSE_EYES = 1.62
        const val PAUSE_LOOK_PITCH = 8f
        const val PAUSE_LOOK_TURN = 180f
        const val PAUSE_ORBIT = -30f
        const val PAUSE_DISTANCE = 4.6
        const val PAUSE_HEIGHT = 2.0
        const val PAUSE_TARGET = 1.0
        const val PAUSE_FOV = 60.0
        const val PAUSE_PLAYER_X = 0.34
        const val PAUSE_TAG_HEIGHT = 2.05
        //?}

        //? if = 1.21.1 {
        /*const val STAND_IN_HEIGHT = 1.0E9

        val standIn: Camera by lazy {
            (LivePlayerAvatars.unsafe().allocateInstance(Camera::class.java) as Camera).also {
                it.position = Vec3(0.0, STAND_IN_HEIGHT, 0.0)
            }
        }
        *///?}
    }
}

internal fun rotLerp(partial: Float, from: Float, to: Float): Float = from + Mth.wrapDegrees(to - from) * partial
