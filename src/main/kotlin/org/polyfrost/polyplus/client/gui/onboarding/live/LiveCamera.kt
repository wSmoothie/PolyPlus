package org.polyfrost.polyplus.client.gui.onboarding.live

import net.minecraft.world.phys.Vec3
//? if > 1.8.9
import org.joml.Vector3f
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Where a picture stands. [HOME] is the lobby home page's view, which looks much further than the small scenes, so its fog starts later */
internal enum class LiveSpot(val fogStart: Float = 30f, val fogEnd: Float = 46f) {
    STANDING,
    RIDING_PATH,

    //? if > 1.8.9
    HOME(96f, 128f),
}

internal class LiveSpotPlace(val feet: Vec3, val yaw: Float, val length: Double) {
    fun ahead(distance: Double): Vec3 {
        val rad = Math.toRadians(yaw.toDouble())
        return feet.add(-sin(rad) * distance, 0.0, cos(rad) * distance)
    }
}

internal class LiveCamera(val position: Vec3, val yaw: Float, val pitch: Float, val fov: Float = DEFAULT_FOV) {
    //? if > 1.8.9 {
    fun view(): RenderBlocksView = RenderBlocksView(
        Vector3f(position.x.toFloat(), position.y.toFloat(), position.z.toFloat()),
        0f,
        yaw + HALF_TURN,
        pitch,
        fov,
    )
    //?}

    companion object {
        const val DEFAULT_FOV = 70f
        const val HALF_TURN = 180f
        private const val PLAYER_CENTER = 1.0

        fun lookingAt(position: Vec3, target: Vec3, fov: Float = DEFAULT_FOV): LiveCamera {
            val d = target.subtract(position)
            val yaw = Math.toDegrees(atan2(-d.x, d.z)).toFloat()
            val pitch = Math.toDegrees(-atan2(d.y, sqrt(d.x * d.x + d.z * d.z))).toFloat()
            return LiveCamera(position, yaw, pitch, fov)
        }

        fun orbit(
            place: LiveSpotPlace,
            angleDeg: Float,
            distance: Double,
            height: Double,
            targetHeight: Double = PLAYER_CENTER,
            fov: Float = DEFAULT_FOV,
        ): LiveCamera {
            val rad = Math.toRadians((place.yaw + angleDeg).toDouble())
            val target = place.feet.add(0.0, targetHeight, 0.0)
            val eye = place.feet.add(-sin(rad) * distance, height, cos(rad) * distance)
            return lookingAt(eye, target, fov)
        }
    }
}
