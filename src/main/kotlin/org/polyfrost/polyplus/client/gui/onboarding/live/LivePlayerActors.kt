package org.polyfrost.polyplus.client.gui.onboarding.live

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.util.Mth
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.phys.Vec3
import kotlin.math.cos
import kotlin.math.sin
//? if > 1.8.9 {
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import kotlin.math.min
//?} else {
/*import org.polyfrost.polyplus.client.lobby.setOldPosAndRot
import org.polyfrost.polyplus.client.lobby.yBodyRot
import org.polyfrost.polyplus.client.lobby.yBodyRotO
import org.polyfrost.polyplus.client.lobby.yHeadRot
*///?}
//? if >= 1.21.11 {
import net.minecraft.client.Minecraft
import net.minecraft.client.model.HumanoidModel
import net.minecraft.client.renderer.entity.state.AvatarRenderState
import net.minecraft.client.renderer.entity.state.HorseRenderState
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.HumanoidArm
import net.minecraft.world.entity.animal.equine.Variant
import org.polyfrost.polyplus.client.cosmetics.access.AvatarEmoteRenderAccess
import org.polyfrost.polyplus.client.emotes.playback.EmoteController
//?}
//? if >= 26.2 {
import net.minecraft.world.entity.EntityTypes
//?} elif >= 1.21.11 {
/*import net.minecraft.world.entity.EntityType as EntityTypes
*///?}
//? if = 1.21.1 {
/*import net.minecraft.world.entity.animal.horse.Variant
import kotlin.math.abs
*///?}

internal class LivePlayerActor(val tweak: LiveTweak, private val ours: Boolean) {
    @Volatile
    var place: LiveSpotPlace? = null

    var player: LivePlayerAvatar? = null
        private set
    var horse: LivePlayerHorse? = null
        private set

    private var level: ClientLevel? = null
    private var cyclePhase = 0
    private var placedAt: Vec3? = null
    private val cycle: Int = when (tweak) {
        LiveTweak.SPRINT -> SprintInput.CYCLE
        LiveTweak.CAPES -> CAPES_CYCLE
        LiveTweak.MOUNT -> MOUNT_CYCLE
        else -> 0
    }
    private var input = 0f
    private var horseVelocity = 0.0
    private var fov = 1f
    private var fovO = 1f

    var keyDownState by mutableStateOf(false)
        private set
    var sprintingState by mutableStateOf(false)
        private set

    //? if > 1.8.9 {

    /** False while the picture shows the stand-in scenery: its path isn't in the lobby world, so walking there by the game's rules goes nowhere */
    @Volatile
    var onLobbyGround = true
    var physics = false
        private set
    private var physicsBroken = false
    private var velocity = 0.0
    //?}

    fun tick() {
        runCatching { step() }.onFailure { LivePlayerAvatars.warn("tick", it) }
    }

    private fun step() {
        val place = place ?: return
        val wanted = LivePlayerAvatars.level() ?: return
        if (wanted !== level || player == null) spawn(wanted, place)
        val p = player ?: return
        if (placedAt?.distanceTo(place.feet) != 0.0) restart(place)
        //? if > 1.8.9 {
        val wantPhysics = !physicsBroken && level === LivePlayerAvatars.lobbyLevel() && onLobbyGround
        if (physics != wantPhysics) {
            physics = wantPhysics
            restart(place)
        }
        //?}
        if (cycle > 0) {
            val next = cycleTick()
            val wrapped = next < cyclePhase
            cyclePhase = next
            if (wrapped) restart(place)
        }
        drive(p, place)
        //? if > 1.8.9 {
        runCatching { if (physics) tickPhysics(p, place) else tickKinematic(p, place) }.onFailure {
            LivePlayerAvatars.warn("physics", it)
            physics = false
            physicsBroken = true
        }
        if (physics && p.y < place.feet.y - FALL_LIMIT) {
            physics = false
            physicsBroken = true
            restart(place)
        }
        //?} else {
        /*runCatching { tickPhysics(p, place) }.onFailure { LivePlayerAvatars.warn("physics", it) }
        if (p.y < place.feet.y - FALL_LIMIT) restart(place)
        *///?}
        fovO = fov
        //? if >= 1.21.11 {
        val wantedFov = runCatching { p.getFieldOfViewModifier(false, 1f) }
        //?} elif = 1.21.1 {
        /*val wantedFov = runCatching { p.fieldOfViewModifier }
        *///?} else {
        /*val wantedFov = runCatching { p.fovModifier }
        *///?}
        fov += (wantedFov.getOrDefault(1f) - fov) * FOV_EASE
        sprintingState = p.isSprinting
    }

    private fun cycleTick(): Int = ((LivePlayerScene.ticks - LivePlayerScene.groupStart(tweak)) % cycle).toInt()

    fun release() {
        //? if > 1.8.9 {
        // Not stopRiding: that looks for ground to step off onto, which the level behind a menu doesn't have
        horse?.let { h -> player?.let { if (it.vehicle === h) it.removeVehicle() } }
        physicsBroken = false
        //?} else {
        /*player?.let { if (it.vehicle != null) it.startRiding(null) }
        *///?}
        player = null
        horse = null
        level = null
    }

    fun fadeAlpha(partial: Float): Float {
        if (cycle <= 0) return 0f
        val f = cyclePhase + partial
        return when {
            f >= cycle - FADE_IN -> ((f - (cycle - FADE_IN)) / FADE_IN).coerceIn(0f, 1f)
            f < FADE_OUT -> (1f - f / FADE_OUT).coerceIn(0f, 1f)
            else -> 0f
        }
    }

    fun fovScale(partial: Float): Float = Mth.lerp(partial, fovO, fov)

    fun position(entity: LivingEntity, partial: Float): Vec3 = Vec3(
        Mth.lerp(partial.toDouble(), entity.xo, entity.x),
        Mth.lerp(partial.toDouble(), entity.yo, entity.y),
        Mth.lerp(partial.toDouble(), entity.zo, entity.z),
    )

    private fun spawn(target: ClientLevel, place: LiveSpotPlace) {
        release()
        level = target
        player = LivePlayerAvatars.player(target)
        if (tweak == LiveTweak.MOUNT) horse = LivePlayerAvatars.horse(target)
        cyclePhase = if (cycle > 0) cycleTick() else 0
        horse?.let { h ->
            runCatching {
                //? if >= 1.21.11 {
                h.setTamed(true)
                h.setItemSlot(EquipmentSlot.SADDLE, ItemStack(Items.SADDLE))
                //?} elif = 1.21.1 {
                /*h.setTamed(true)
                h.equipSaddle(ItemStack(Items.SADDLE), null)
                h.setVariant(Variant.CHESTNUT)
                *///?} else {
                /*h.setType(0)
                h.setVariant(CHESTNUT_VARIANT)
                h.setTame(true)
                h.setSaddled(true)
                *///?}
            }.onFailure { LivePlayerAvatars.warn("saddle", it) }
        }
        restart(place)
    }

    private fun restart(place: LiveSpotPlace) {
        val p = player ?: return
        val start = if (tweak == LiveTweak.SKIN_LAYERS) place.feet else place.ahead(PATH_MARGIN)
        placedAt = place.feet
        //? if > 1.8.9
        velocity = 0.0
        horseVelocity = 0.0
        p.isSprinting = false
        val h = horse
        if (h != null) {
            runCatching {
                if (p.vehicle !== h) {
                    //? if >= 1.21.11 {
                    p.startRiding(h, true, false)
                    //?} elif = 1.21.1 {
                    /*p.startRiding(h, true)
                    *///?} else {
                    /*p.startRiding(h)
                    *///?}
                }
            }.onFailure { LivePlayerAvatars.warn("riding", it) }
            place(h, start, place.yaw)
        }
        place(p, start, place.yaw)
        if (h != null) {
            //? if > 1.8.9 {
            h.positionRider(p)
            //?} else {
            /*h.updateRiderPositon()
            *///?}
            p.setOldPosAndRot()
        }
        p.xRot = 0f
        p.xRotO = 0f
    }

    private fun place(entity: LivingEntity, pos: Vec3, yaw: Float) {
        //? if >= 1.21.11 {
        entity.snapTo(pos.x, pos.y, pos.z, yaw, entity.xRot)
        entity.deltaMovement = Vec3.ZERO
        entity.walkAnimation.stop()
        //?} elif = 1.21.1 {
        /*entity.moveTo(pos.x, pos.y, pos.z, yaw, entity.xRot)
        entity.deltaMovement = Vec3.ZERO
        entity.walkAnimation.setSpeed(0f)
        *///?} else {
        /*entity.setPositionAndAngles(pos.x, pos.y, pos.z, yaw, entity.xRot)
        entity.velocityX = 0.0
        entity.velocityY = 0.0
        entity.velocityZ = 0.0
        entity.lastWalkAnimationSpeed = 0f
        entity.walkAnimationSpeed = 0f
        entity.walkAnimationProgress = 0f
        *///?}
        entity.setOldPosAndRot()
        entity.yBodyRot = yaw
        entity.yBodyRotO = yaw
        entity.yHeadRot = yaw
        entity.yHeadRotO = yaw
    }

    private fun drive(p: LivePlayerAvatar, place: LiveSpotPlace) {
        val still = tweak == LiveTweak.SKIN_LAYERS
        p.driving = !still && horse == null
        input = when {
            still || progress(place) > runLength(place) -> 0f
            horse != null -> RIDE_INPUT
            else -> FORWARD_INPUT
        }
        p.walk(input)
        p.yRot = place.yaw
        p.yHeadRot = place.yaw
        if (tweak != LiveTweak.SPRINT) return
        val keys = SprintInput.at(cyclePhase, ours)
        keyDownState = keys.down
        p.wantSprint = keys.sprinting
        p.isSprinting = p.wantSprint
    }

    // Only the 1.8.9 horse needs to know where it stands
    private fun tickPhysics(p: LivePlayerAvatar, @Suppress("UnusedParameter") place: LiveSpotPlace) {
        val h = horse
        if (h != null) {
            //? if > 1.8.9 {
            h.setOldPosAndRot()
            h.tickCount++
            h.tick()
            //?} else {
            /*stepHorse(h, place)
            *///?}
        }
        p.setOldPosAndRot()
        p.tickCount++
        when {
            h != null -> p.rideTick()
            tweak == LiveTweak.CAPES -> LivePlayerMods.withWaveyCapes(true) { p.tick() }
            else -> p.tick()
        }
    }

    private fun stepHorse(h: LivePlayerHorse, place: LiveSpotPlace) {
        h.setOldPosAndRot()
        h.tickCount++
        horseVelocity = glide(horseVelocity, HORSE_SPEED * input / FORWARD_INPUT)
        val to = place.ahead(horseVelocity).subtract(place.feet)
        h.setPos(h.x + to.x, place.feet.y, h.z + to.z)
        //? if > 1.8.9 {
        h.calculateEntityAnimation(false)
        //?} else {
        /*h.yRot = place.yaw
        h.yBodyRot = place.yaw
        h.yHeadRot = place.yaw
        h.lastWalkAnimationSpeed = h.walkAnimationSpeed
        val stride = (horseVelocity * WALK_STRIDE).toFloat().coerceAtMost(1f)
        h.walkAnimationSpeed += (stride - h.walkAnimationSpeed) * WALK_EASE
        h.walkAnimationProgress += h.walkAnimationSpeed
        *///?}
    }

    private fun glide(current: Double, speed: Double): Double = (current + speed * FORWARD_INPUT) * GROUND_DRAG

    private fun progress(place: LiveSpotPlace): Double {
        val p: LivingEntity = horse ?: player ?: return 0.0
        val rad = Math.toRadians(place.yaw.toDouble())
        val start = place.ahead(PATH_MARGIN)
        return (p.x - start.x) * -sin(rad) + (p.z - start.z) * cos(rad)
    }

    private fun runLength(place: LiveSpotPlace): Double = (place.length - PATH_MARGIN * 2).coerceAtLeast(1.0)

    //? if > 1.8.9 {
    private fun tickKinematic(p: LivePlayerAvatar, place: LiveSpotPlace) {
        p.setOldPosAndRot()
        p.tickCount++
        val h = horse
        if (h != null) {
            stepHorse(h, place)
            h.positionRider(p)
            return
        }
        velocity = glide(velocity, if (input <= 0f) 0.0 else if (p.isSprinting) SPRINT_SPEED else WALK_SPEED)
        val delta = place.ahead(velocity).subtract(place.feet)
        //? if >= 1.21.11 {
        p.avatarState().tick(p.position(), delta)
        //?} else {
        /*p.walkDistO = p.walkDist
        moveCloak(p)
        *///?}
        p.setPos(p.x + delta.x, place.feet.y, p.z + delta.z)
        p.deltaMovement = delta
        //? if >= 1.21.11 {
        p.avatarState().addWalkDistance((velocity * WALK_DISTANCE_SCALE).toFloat())
        p.avatarState().updateBob(min(MAX_BOB, velocity.toFloat()))
        //?} else {
        /*p.walkDist += (velocity * WALK_DISTANCE_SCALE).toFloat()
        p.oBob = p.bob
        p.bob += (min(MAX_BOB, velocity.toFloat()) - p.bob) * BOB_EASE
        *///?}
        p.calculateEntityAnimation(false)
        if (tweak == LiveTweak.CAPES) LivePlayerMods.stepCape(p)
    }
    //?}

    //? if >= 1.21.11 {
    fun extract(entity: LivingEntity, partial: Float): LiveDraw? {
        if (!physics) return if (entity is LivePlayerAvatar) manualAvatar(entity, partial) else manualHorse(entity, partial)
        val dispatcher = Minecraft.getInstance().entityRenderDispatcher
        val camera = dispatcher.camera
        dispatcher.camera = null
        return try {
            runCatching { dispatcher.extractEntity(entity, partial) }
                .onFailure { LivePlayerAvatars.warn("extract", it) }
                .getOrNull()
        } finally {
            dispatcher.camera = camera
        }
    }

    private fun manualAvatar(p: LivePlayerAvatar, partial: Float): AvatarRenderState = AvatarRenderState().apply {
        (this as? AvatarEmoteRenderAccess)?.`polyplus$bindEmoteController`(EmoteController())
        LivePlayerMods.mountOpacity(this, FULL_OPACITY)
        entityType = EntityTypes.PLAYER
        mainArm = HumanoidArm.RIGHT
        leftArmPose = HumanoidModel.ArmPose.EMPTY
        rightArmPose = HumanoidModel.ArmPose.EMPTY
        id = STATE_ID
        boundingBoxWidth = PLAYER_WIDTH
        boundingBoxHeight = PLAYER_HEIGHT
        eyeHeight = PLAYER_EYES
        skin = p.skin
        ageInTicks = p.tickCount + partial
        bodyRot = rotLerp(partial, p.yBodyRotO, p.yBodyRot)
        walkAnimationPos = p.walkAnimation.position(partial)
        walkAnimationSpeed = p.walkAnimation.speed(partial)
        isPassenger = p.isPassenger
        val cloak = p.avatarState()
        val pos = position(p, partial)
        val deltaX = cloak.getInterpolatedCloakX(partial) - pos.x
        val deltaY = cloak.getInterpolatedCloakY(partial) - pos.y
        val deltaZ = cloak.getInterpolatedCloakZ(partial) - pos.z
        val body = Math.toRadians(bodyRot.toDouble())
        val forwardX = sin(body)
        val forwardZ = -cos(body)
        capeFlap = (deltaY.toFloat() * CAPE_FLAP_SCALE).coerceIn(CAPE_FLAP_MIN, CAPE_FLAP_MAX)
        capeLean = ((deltaX * forwardX + deltaZ * forwardZ).toFloat() * CAPE_LEAN_SCALE).coerceIn(0f, CAPE_LEAN_MAX)
        capeLean2 = ((deltaX * forwardZ - deltaZ * forwardX).toFloat() * CAPE_LEAN_SCALE).coerceIn(-CAPE_SIDE_MAX, CAPE_SIDE_MAX)
        val walked = cloak.getInterpolatedWalkDistance(partial)
        capeFlap += sin(walked * CAPE_WALK_FREQUENCY).toFloat() * CAPE_WALK_FLAP * cloak.getInterpolatedBob(partial)
        LivePlayerMods.attachEntity(this, p)
    }

    private fun manualHorse(h: LivingEntity, partial: Float): HorseRenderState = HorseRenderState().apply {
        LivePlayerMods.mountOpacity(this, FULL_OPACITY)
        entityType = EntityTypes.HORSE
        variant = Variant.CHESTNUT
        isRidden = true
        animateTail = true
        boundingBoxWidth = HORSE_WIDTH
        boundingBoxHeight = HORSE_HEIGHT
        ageInTicks = h.tickCount + partial
        bodyRot = rotLerp(partial, h.yBodyRotO, h.yBodyRot)
        walkAnimationPos = h.walkAnimation.position(partial)
        walkAnimationSpeed = h.walkAnimation.speed(partial)
        saddle = runCatching { h.getItemBySlot(EquipmentSlot.SADDLE).copy() }.getOrDefault(ItemStack.EMPTY)
    }
    //?} else {
    /*fun extract(entity: LivingEntity, partial: Float): LiveDraw? = LiveDraw(entity, partial)
    *///?}

    //? if = 1.21.1 {
    /*private fun moveCloak(p: LivePlayerAvatar) {
        val x = trail(p.xCloak, p.x)
        val y = trail(p.yCloak, p.y)
        val z = trail(p.zCloak, p.z)
        p.xCloakO = if (x == p.x) x else p.xCloak
        p.yCloakO = if (y == p.y) y else p.yCloak
        p.zCloakO = if (z == p.z) z else p.zCloak
        p.xCloak = x
        p.yCloak = y
        p.zCloak = z
    }

    private fun trail(from: Double, to: Double): Double = if (abs(to - from) > CLOAK_SNAP) to else from + (to - from) * CLOAK_EASE
    *///?}

    private companion object {
        const val FADE_IN = 4
        const val FADE_OUT = 6
        const val CAPES_CYCLE = 100
        const val MOUNT_CYCLE = 180
        const val PATH_MARGIN = 3.0
        const val FALL_LIMIT = 4.0
        const val FORWARD_INPUT = 0.98f
        const val RIDE_INPUT = 0.26f
        const val FOV_EASE = 0.5f
        const val HORSE_SPEED = 0.225
        const val GROUND_DRAG = 0.546

        //? if > 1.8.9 {
        const val WALK_SPEED = 0.1
        const val SPRINT_SPEED = 0.13
        const val WALK_DISTANCE_SCALE = 0.6
        const val MAX_BOB = 0.1f

        //?} else {
        /*const val WALK_STRIDE = 4.0
        const val WALK_EASE = 0.4f
        const val CHESTNUT_VARIANT = 2
        *///?}
        //? if = 1.21.1 {
        /*const val BOB_EASE = 0.4f
        const val CLOAK_SNAP = 10.0
        const val CLOAK_EASE = 0.25
        *///?}
        //? if >= 1.21.11 {
        const val STATE_ID = Int.MIN_VALUE + 7
        const val FULL_OPACITY = 100f
        const val PLAYER_WIDTH = 0.6f
        const val PLAYER_HEIGHT = 1.8f
        const val PLAYER_EYES = 1.62f
        const val HORSE_WIDTH = 1.3964844f
        const val HORSE_HEIGHT = 1.6f
        const val CAPE_FLAP_SCALE = 10f
        const val CAPE_FLAP_MIN = -6f
        const val CAPE_FLAP_MAX = 32f
        const val CAPE_LEAN_SCALE = 100f
        const val CAPE_LEAN_MAX = 150f
        const val CAPE_SIDE_MAX = 20f
        const val CAPE_WALK_FREQUENCY = 6.0
        const val CAPE_WALK_FLAP = 32f
        //?}
    }
}
