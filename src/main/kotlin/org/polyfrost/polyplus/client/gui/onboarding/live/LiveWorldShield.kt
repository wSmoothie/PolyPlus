package org.polyfrost.polyplus.client.gui.onboarding.live

//? if > 1.8.9 {
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.mojang.blaze3d.vertex.PoseStack
import net.minecraft.client.Minecraft
//? if >= 26.2 {
import net.minecraft.world.entity.EntityTypes
//?} else {
/*import net.minecraft.world.entity.EntityType as EntityTypes
*///?}
import net.minecraft.world.entity.HumanoidArm
//? if < 1.21.11
/*import net.minecraft.world.entity.EquipmentSlot*/
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.item.ItemDisplayContext
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.Level
import org.polyfrost.polyplus.client.features.OnboardingFeatures
import org.slf4j.LoggerFactory
import sun.misc.Unsafe
//? if < 26.3 {
/*import net.minecraft.client.renderer.texture.OverlayTexture
*///?}
//? if < 1.21.11 {
/*import net.minecraft.client.model.ShieldModel
import net.minecraft.client.model.geom.ModelLayers
import net.minecraft.client.renderer.entity.ItemRenderer
import net.minecraft.client.resources.model.ModelBakery
*///?}
//? if < 26.3 && >= 1.21.11 {
/*import net.minecraft.client.renderer.item.ItemStackRenderState
*///?}
//? if >= 26.3 {
import net.minecraft.client.renderer.entity.state.AvatarRenderState
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState.HandRenderSelection
import net.minecraft.client.renderer.state.level.PlayerRenderState
import net.minecraft.world.InteractionHand
//?}

@Composable
internal fun LiveWorldShieldPreview(shieldHeight: Float, modifier: Modifier) {
    val shield = remember { ItemStack(Items.SHIELD) }
    val height = shieldHeight.coerceIn(OnboardingFeatures.SHIELD_HEIGHT_MIN, OnboardingFeatures.SHIELD_HEIGHT_MAX)
    LiveWorldFirstPerson("polyplus_shield_preview", modifier) { collector, aspect ->
        OverlayTweaksShield.neutral {
            val lowered = handPose(HumanoidArm.LEFT, aspect)
            lowered.translate(0f, height, 0f)
            LiveWorldHands.submit(collector, lowered, HumanoidArm.LEFT, shield, FULL_BRIGHT)
        }
    }
}

private const val FULL_BRIGHT = 0xF000F0

/** Draws a held item as the game does in first person: one in the left hand is in use, one in the right is only carried */
internal object LiveWorldHands {
    //? if >= 26.3 {
    private const val USE_TICKS = 72000
    private val player = PlayerRenderState()
    private val avatar = AvatarRenderState()

    fun submit(collector: LiveHudCollector, pose: PoseStack, arm: HumanoidArm, stack: ItemStack, light: Int) {
        val right = arm == HumanoidArm.RIGHT
        val useTicks = if (right) 0 else USE_TICKS
        avatar.mainArm = HumanoidArm.RIGHT
        avatar.isUsingItem = !right
        avatar.useItemHand = InteractionHand.OFF_HAND
        avatar.isInvisible = false
        avatar.isAutoSpinAttack = false
        avatar.currentSwing = null
        avatar.swingAnimation = 0f
        avatar.xRot = 0f
        avatar.lightCoords = light
        player.hasPlayer = true
        player.avatarRenderState = avatar
        val hands = player.firstPersonHandsAndItems
        hands.attackHand = InteractionHand.MAIN_HAND
        hands.isScoping = false
        hands.useItemRemainingTicks = useTicks
        hands.mainHandUseDuration = useTicks
        hands.offHandUseDuration = useTicks
        hands.mainHandSwapScale = 1f
        hands.offHandSwapScale = 1f
        hands.mainHandHeight = 1f
        hands.oldMainHandHeight = 1f
        hands.offHandHeight = 1f
        hands.oldOffHandHeight = 1f
        hands.mainHandItem = if (right) stack else ItemStack.EMPTY
        hands.offHandItem = if (right) ItemStack.EMPTY else stack
        hands.hasMainHandMapData = false
        hands.hasOffHandMapData = false
        hands.handRenderSelection = if (right) HandRenderSelection.RENDER_MAIN_HAND_ONLY else HandRenderSelection.RENDER_OFF_HAND_ONLY
        val mc = Minecraft.getInstance()
        val item = if (right) hands.mainHandRenderState else hands.offHandRenderState
        val context = if (right) ItemDisplayContext.FIRST_PERSON_RIGHT_HAND else ItemDisplayContext.FIRST_PERSON_LEFT_HAND
        val holder = if (right) null else ShieldBearer.holding(stack)
        mc.itemModelResolver.updateForTopItem(item, stack, context, null, holder, 0)
        mc.gameRenderer.firstPersonHandsAndItemsRenderer.submitHandsWithItems(0f, pose, collector, player, hands)
    }
    //?} else {
    /*fun submit(collector: LiveHudCollector, pose: PoseStack, arm: HumanoidArm, stack: ItemStack, light: Int) {
        val right = arm == HumanoidArm.RIGHT
        val holder = ShieldBearer.holding(if (right) ItemStack.EMPTY else stack) ?: return
        pose.translate(if (right) ARM_X else -ARM_X, ARM_Y, ARM_Z)
        val context = if (right) ItemDisplayContext.FIRST_PERSON_RIGHT_HAND else ItemDisplayContext.FIRST_PERSON_LEFT_HAND
        val mc = Minecraft.getInstance()
        //? if >= 1.21.11 {
        val state = ItemStackRenderState()
        mc.itemModelResolver.updateForTopItem(state, stack, context, null, holder, 0)
        state.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0)
        //?} else {
        /^if (stack.`is`(Items.SHIELD) && mc.player == null) {
            shield(mc, pose, collector, stack, context, !right, holder, light)
        } else {
            mc.itemRenderer.renderStatic(holder, stack, context, !right, pose, collector, null, light, OverlayTexture.NO_OVERLAY, 0)
        }
        ^///?}
    }

    //? if < 1.21.11 {
    /^private val shieldModel: ShieldModel by lazy { ShieldModel(Minecraft.getInstance().entityModels.bakeLayer(ModelLayers.SHIELD)) }

    private fun shield(mc: Minecraft, pose: PoseStack, buffers: LiveHudCollector, stack: ItemStack, context: ItemDisplayContext, leftHand: Boolean, holder: LivingEntity, light: Int) {
        val model = mc.itemRenderer.getModel(stack, null, holder, 0)
        pose.pushPose()
        model.transforms.getTransform(context).apply(leftHand, pose)
        pose.translate(-HALF, -HALF, -HALF)
        pose.scale(1f, -1f, -1f)
        val material = ModelBakery.NO_PATTERN_SHIELD
        val buffer = material.sprite().wrap(ItemRenderer.getFoilBufferDirect(buffers, shieldModel.renderType(material.atlasLocation()), true, stack.hasFoil()))
        shieldModel.handle().render(pose, buffer, light, OverlayTexture.NO_OVERLAY)
        shieldModel.plate().render(pose, buffer, light, OverlayTexture.NO_OVERLAY)
        pose.popPose()
    }

    private const val HALF = 0.5f
    ^///?}

    private const val ARM_X = 0.56f
    private const val ARM_Y = -0.52f
    private const val ARM_Z = -0.72f
    *///?}
}

private object OverlayTweaksShield {
    private val LOG = LoggerFactory.getLogger("polyplus/live-shield")
    private var broken = false

    fun neutral(block: () -> Unit) {
        val config = target()
        val saved = config?.let { runCatching { OnboardingFeatures.readFloatingField(it, FIELD) }.getOrNull() }
        if (config == null || saved == null || saved == 0.0 || !write(config, 0.0)) {
            block()
            return
        }
        try {
            block()
        } finally {
            write(config, saved)
        }
    }

    private fun target(): Any? {
        if (broken || !OnboardingFeatures.shieldHeightAvailable) return null
        return runCatching { OnboardingFeatures.overlayTweaksAccess().first }
            .onFailure { broken = true }
            .getOrNull()
    }

    private fun write(config: Any, value: Double): Boolean = runCatching { OnboardingFeatures.writeFloatingField(config, FIELD, value) }
        .onFailure {
            broken = true
            LOG.error("[live-shield] could not override the Overlay Tweaks shield height", it)
        }
        .isSuccess

    private const val FIELD = "customShieldHeight"
}

// Things the game wants a parent, player or level for, though a picture never reaches them
@Suppress("UNCHECKED_CAST")
internal fun <T> absent(): T = null as T

internal class ShieldBearer : LivingEntity(EntityTypes.ARMOR_STAND, absent<Level>()) {
    override fun isUsingItem(): Boolean = true

    override fun getUseItem(): ItemStack = held

    override fun getMainArm(): HumanoidArm = HumanoidArm.RIGHT

    //? if < 1.21.11 {
    /*override fun getArmorSlots(): Iterable<ItemStack> = emptyList()

    override fun getItemBySlot(slot: EquipmentSlot): ItemStack = ItemStack.EMPTY

    override fun setItemSlot(slot: EquipmentSlot, stack: ItemStack) = Unit
    *///?}

    companion object {
        private var held: ItemStack = ItemStack.EMPTY
        private val instance: LivingEntity? by lazy {
            runCatching {
                val field = Unsafe::class.java.getDeclaredField("theUnsafe")
                field.isAccessible = true
                (field.get(null) as Unsafe).allocateInstance(ShieldBearer::class.java) as LivingEntity
            }.onFailure { LoggerFactory.getLogger("polyplus/live-shield").error("[live-shield] could not create the item holder", it) }.getOrNull()
        }

        fun holding(stack: ItemStack): LivingEntity? {
            held = stack
            return instance
        }
    }
}
//?}
