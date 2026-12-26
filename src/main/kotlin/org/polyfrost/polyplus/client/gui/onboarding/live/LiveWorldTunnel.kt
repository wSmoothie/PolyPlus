package org.polyfrost.polyplus.client.gui.onboarding.live

//? if > 1.8.9 {
import com.mojang.blaze3d.pipeline.RenderTarget
import com.mojang.math.Axis
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
//? if >= 26.1 {
import net.minecraft.util.LightCoordsUtil
//?} else {
/*import net.minecraft.client.renderer.LightTexture as LightCoordsUtil
*///?}
import net.minecraft.world.entity.HumanoidArm
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.WallTorchBlock
import net.minecraft.world.level.block.state.BlockState
import org.joml.Vector3f
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** [torchLights] is whether the held torch lights the tunnel, as Dynamic Lights makes it */
internal class LiveWorldTunnel(var brightness: Float, var torchLights: Boolean) : RenderBlocksDiorama("polyplus_live_tunnel") {
    override val scene = RenderBlocksScene(tunnelBlocks(), tunnelLight(null))

    private val torch = ItemStack(Items.TORCH)
    private val eyePos = Vector3f()
    private val litPos = Vector3f()
    private var walk = 0f
    private var litTick = Long.MIN_VALUE
    private var litKey: List<Int> = emptyList()

    override fun animate(time: Float) {
        walk = time * WALK_RATE
        val swing = walk * PI_F
        eyePos.set(
            EYE.x + sin(swing) * BOB * HALF,
            EYE.y - abs(cos(swing) * BOB),
            EYE.z + sin(time * DRIFT_SPEED) * DRIFT,
        )
    }

    override fun meshKey(time: Float): Any {
        if (!torchLights) {
            litTick = Long.MIN_VALUE
            litKey = emptyList()
            scene.light = tunnelLight(null)
            return litKey
        }
        val tick = (time / UPDATE_SECONDS).toLong()
        if (tick == litTick) return litKey
        litTick = tick
        litPos.set(eyePos.x, eyePos.y - HELD_DROP, eyePos.z)
        val light = tunnelLight(litPos)
        scene.light = light
        litKey = scene.blocks.keys.flatMap { pos -> Direction.entries.map { light.packed(pos.relative(it)) } }
        return litKey
    }

    override fun view(time: Float, aspect: Float) = RenderBlocksView(
        eyePos,
        0f,
        sin(time * SWAY_SPEED) * SWAY_YAW,
        PITCH + abs(cos(walk * PI_F - BOB_PHASE) * BOB) * BOB_PITCH,
        FOV,
    )

    override fun lighting() = RenderBlocksLighting(brightness = brightness)

    override fun overlay(target: RenderTarget, aspect: Float) {
        val light = if (torchLights) {
            LightCoordsUtil.pack(TORCH_LUMINANCE, 0)
        } else {
            scene.light.packed(BlockPos.containing(eyePos.x.toDouble(), eyePos.y.toDouble(), eyePos.z.toDouble()))
        }
        val swing = walk * PI_F
        val pose = handPose(HumanoidArm.RIGHT, aspect)
        pose.translate(sin(swing) * BOB * HALF, -abs(cos(swing) * BOB), 0f)
        pose.turn(Axis.ZP, sin(swing) * BOB * HAND_ROLL)
        pose.turn(Axis.XP, abs(cos(swing - BOB_PHASE) * BOB) * BOB_PITCH)
        hudPass().render(target, aspect) { LiveWorldHands.submit(it, pose, HumanoidArm.RIGHT, torch, light) }
    }

    private companion object {
        val EYE = Vector3f(0.5f, 2.62f, 1.4f)
        const val UPDATE_SECONDS = 0.25f
        const val PI_F = Math.PI.toFloat()
        const val WALK_RATE = 0.9f
        const val BOB = 0.06f
        const val BOB_PHASE = 0.2f
        const val BOB_PITCH = 5f
        const val HAND_ROLL = 3f
        const val HALF = 0.5f
        const val DRIFT = 0.35f
        const val DRIFT_SPEED = 0.4f
        const val SWAY_SPEED = 0.3f
        const val SWAY_YAW = 4f
        const val PITCH = 8f
        const val FOV = 70f
        const val HELD_DROP = 0.4f
    }
}

private fun tunnelLight(source: Vector3f?) = RenderBlocksLight { pos ->
    val fixed = (WALL_TORCH_LIGHT - pos.distManhattan(WALL_TORCH)).coerceAtLeast(0)
    val held = if (source == null) {
        0
    } else {
        val dx = pos.x + CENTER - source.x
        val dy = pos.y + CENTER - source.y
        val dz = pos.z + CENTER - source.z
        ceil((1f - sqrt(dx * dx + dy * dy + dz * dz) / DYNAMIC_LIGHT_RADIUS) * TORCH_LUMINANCE).toInt()
    }
    LightCoordsUtil.pack(maxOf(fixed, held, FLOOR_LIGHT).coerceAtMost(FULL), 0)
}

private fun tunnelBlocks(): Map<BlockPos, BlockState> {
    val blocks = HashMap<BlockPos, BlockState>()
    for (z in END_Z..START_Z) {
        for (x in -WALL_X..WALL_X) {
            blocks[BlockPos(x, 0, z)] = floor(x, z)
            blocks[BlockPos(x, CEILING_Y, z)] = rock(x, CEILING_Y, z)
        }
        for (y in 1 until CEILING_Y) {
            blocks[BlockPos(-WALL_X, y, z)] = rock(-WALL_X, y, z)
            blocks[BlockPos(WALL_X, y, z)] = rock(WALL_X, y, z)
        }
    }
    for (x in -WALL_X..WALL_X) for (y in 1 until CEILING_Y) blocks[BlockPos(x, y, END_Z)] = rock(x, y, END_Z)
    blocks[BlockPos(-2, 1, -4)] = Blocks.COBBLESTONE.defaultBlockState()
    blocks[BlockPos(-2, 2, -4)] = Blocks.MOSSY_COBBLESTONE.defaultBlockState()
    blocks[BlockPos(2, 1, -7)] = Blocks.GRAVEL.defaultBlockState()
    blocks[BlockPos(3, 1, -2)] = Blocks.ANDESITE.defaultBlockState()
    blocks[WALL_TORCH] = Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.SOUTH)
    return blocks
}

private fun floor(x: Int, z: Int): BlockState = when {
    (x + z * 3) % 7 == 0 -> Blocks.GRAVEL
    (x * 5 + z) % 6 == 0 -> Blocks.ANDESITE
    else -> Blocks.STONE
}.defaultBlockState()

private fun rock(x: Int, y: Int, z: Int): BlockState = when {
    (x * 7 + y * 13 + z * 5) % 23 == 0 -> Blocks.COAL_ORE
    (x * 3 + y * 11 + z * 7) % 41 == 0 -> Blocks.IRON_ORE
    (x + y * 2 + z) % 5 == 0 -> Blocks.TUFF
    (x * 2 + y + z * 3) % 4 == 0 -> Blocks.ANDESITE
    else -> Blocks.STONE
}.defaultBlockState()

private val WALL_TORCH = BlockPos(0, 2, END_Z + 1)
private const val WALL_X = 3
private const val CEILING_Y = 5
private const val START_Z = 3
private const val END_Z = -13
private const val WALL_TORCH_LIGHT = 14
private const val TORCH_LUMINANCE = 14
private const val DYNAMIC_LIGHT_RADIUS = 7.75f
private const val FLOOR_LIGHT = 0
private const val FULL = 15
private const val CENTER = 0.5f
//?}
