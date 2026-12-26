package org.polyfrost.polyplus.client.gui.onboarding.live

//? if >= 26.1 {
import net.minecraft.client.Options
import net.minecraft.client.gui.GuiGraphicsExtractor
//? if >= 26.4
import net.minecraft.client.gui.GuiPipeline
import net.minecraft.client.gui.screens.PauseScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.options.OptionsScreen
import net.minecraft.client.model.HumanoidModel
import net.minecraft.client.renderer.Panorama
import net.minecraft.client.renderer.pipeline.RenderPipelines
import net.minecraft.client.renderer.entity.state.AvatarRenderState
import net.minecraft.client.resources.DefaultPlayerSkin
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.world.entity.EntityEquipment
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.entity.player.PlayerSkin
import net.minecraft.world.inventory.InventoryMenu
import net.minecraft.world.inventory.Slot
import org.joml.Quaternionf
import org.joml.Vector3f
import org.polyfrost.polyplus.client.cosmetics.LocalAccountSkin
import org.polyfrost.polyplus.client.cosmetics.access.AvatarEmoteRenderAccess
import org.polyfrost.polyplus.client.emotes.playback.EmoteController
import kotlin.math.PI
import kotlin.math.atan

private const val INVENTORY_WIDTH = 176
private const val INVENTORY_HEIGHT = 166
private const val PLAYER_SIZE = 30f
private const val PLAYER_BB_WIDTH = 0.6f
private const val PLAYER_BB_HEIGHT = 1.8f
private const val FULL_BRIGHT = 0xF000F0
private const val STAND_IN_ENTITY_ID = Int.MIN_VALUE + 7
private const val LOOK_SCALE = 20f
private const val DEGREES_TO_RADIANS = (PI / 180.0).toFloat()

internal fun Panorama.extractInto(graphics: GuiGraphicsExtractor, width: Int, height: Int) {
    //? if >= 26.2 {
    extractRenderState(graphics, width, height)
    //?} else
    /*extractRenderState(graphics, width, height, true)*/
}

internal class RenderScreenPause : PauseScreen(true) {
    override fun init() = pauseWidgets(this).forEach { addRenderableWidget(it) }

    //~ if >= 26.4 'graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float' -> 'graphics: GuiGraphicsExtractor'
    override fun extractBackground(graphics: GuiGraphicsExtractor) {
        // No panorama: the preview lays it over a live world
        Screen.extractMenuBackgroundTexture(graphics, INWORLD_MENU_BACKGROUND, 0, 0, 0f, 0f, width, height)
    }

    override fun triggerImmediateNarration(onlyChanged: Boolean) = Unit
}

//? if < 26.3 {
/*internal class RenderScreenOptions(options: Options, private val panorama: Panorama) : OptionsScreen(absent(), options, false) {
*///?} else {
internal class RenderScreenOptions(options: Options, private val panorama: Panorama) : OptionsScreen(absent(), options) {
//?}
    //~ if >= 26.4 'graphics: GuiGraphicsExtractor, a: Float' -> 'graphics: GuiGraphicsExtractor'
    override fun extractPanorama(graphics: GuiGraphicsExtractor) {
        panorama.extractInto(graphics, width, height)
    }

    override fun extractBlurredBackground(graphics: GuiGraphicsExtractor) = Unit

    override fun triggerImmediateNarration(onlyChanged: Boolean) = Unit
}

internal class RenderScreenTitle(private val panorama: Panorama) : TitleScreen(false) {
    //~ if >= 26.4 'graphics: GuiGraphicsExtractor, a: Float' -> 'graphics: GuiGraphicsExtractor'
    override fun extractPanorama(graphics: GuiGraphicsExtractor) {
        panorama.extractInto(graphics, width, height)
    }

    override fun triggerImmediateNarration(onlyChanged: Boolean) = Unit
}

internal class RenderScreenBackdrop(private val panorama: Panorama) : Screen(Component.empty()) {
    //~ if >= 26.4 'graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float' -> 'graphics: GuiGraphicsExtractor'
    override fun extractBackground(graphics: GuiGraphicsExtractor) {
        panorama.extractInto(graphics, width, height)
    }

    override fun triggerImmediateNarration(onlyChanged: Boolean) = Unit
}

internal class RenderScreenLoading : Screen(Component.empty()) {
    private val overlay = stuckLoading()

    //~ if >= 26.4 'graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float' -> 'graphics: GuiGraphicsExtractor'
    override fun extractBackground(graphics: GuiGraphicsExtractor) = Unit

    //~ if >= 26.4 'graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float' -> 'graphics: GuiGraphicsExtractor'
    override fun extractRenderState(graphics: GuiGraphicsExtractor) {
        //~ if >= 26.4 'overlay.extractRenderState(graphics, mouseX, mouseY, a)' -> 'overlay.extractRenderState(graphics)'
        overlay.extractRenderState(graphics)
    }

    override fun triggerImmediateNarration(onlyChanged: Boolean) = Unit
}

internal class RenderScreenInventory private constructor(
    menu: InventoryMenu,
    inventory: Inventory,
    private val panorama: Panorama,
) : AbstractContainerScreen<InventoryMenu>(menu, inventory, Component.translatable("container.crafting"), INVENTORY_WIDTH, INVENTORY_HEIGHT) {
    private val emotes = EmoteController()
    private val look = IdleLook()

    init {
        titleLabelX = INVENTORY_TITLE_X
    }

    override fun init() {
        super.init()
        addRenderableWidget(recipeButton(leftPos, height))
    }

    //~ if >= 26.4 'graphics: GuiGraphicsExtractor, xm: Int, ym: Int' -> 'graphics: GuiGraphicsExtractor'
    override fun extractLabels(graphics: GuiGraphicsExtractor) {
        graphics.text(font, title, titleLabelX, titleLabelY, LABEL_COLOR, false)
    }

    //~ if >= 26.4 'graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float' -> 'graphics: GuiGraphicsExtractor'
    override fun extractBackground(graphics: GuiGraphicsExtractor) {
        panorama.extractInto(graphics, width, height)
        extractTransparentBackground(graphics)
        //~ if >= 26.4 'RenderPipelines.GUI_TEXTURED' -> 'GuiPipeline.TEXTURED'
        graphics.blit(GuiPipeline.TEXTURED, INVENTORY_LOCATION, leftPos, topPos, 0f, 0f, imageWidth, imageHeight, ATLAS_SIZE, ATLAS_SIZE)
        extractAvatar(graphics)
    }

    private fun extractAvatar(graphics: GuiGraphicsExtractor) {
        val state = avatarState() ?: return
        if (minecraft.entityRenderDispatcher.getRenderer(state) == null) return
        val xAngle = atan(look.sideways).toFloat()
        val yAngle = atan(look.vertical).toFloat()
        val rotation = Quaternionf().rotateZ(PI.toFloat())
        val xRotation = Quaternionf().rotateX(yAngle * LOOK_SCALE * DEGREES_TO_RADIANS)
        rotation.mul(xRotation)
        state.bodyRot = 180f + xAngle * LOOK_SCALE
        state.yRot = xAngle * LOOK_SCALE
        state.xRot = -yAngle * LOOK_SCALE
        val translation = Vector3f(0f, state.boundingBoxHeight / 2f + PLAYER_OFFSET_Y, 0f)
        graphics.entity(
            state,
            PLAYER_SIZE,
            translation,
            rotation,
            xRotation,
            leftPos + PLAYER_X0,
            topPos + PLAYER_Y0,
            leftPos + PLAYER_X1,
            topPos + PLAYER_Y1,
        )
    }

    private fun avatarState(): AvatarRenderState? {
        val skin = localSkin() ?: return null
        return AvatarRenderState().apply {
            (this as? AvatarEmoteRenderAccess)?.`polyplus$bindEmoteController`(emotes)
            this.skin = skin
            id = STAND_IN_ENTITY_ID
            mainArm = minecraft.options.mainHand().get()
            leftArmPose = HumanoidModel.ArmPose.EMPTY
            rightArmPose = HumanoidModel.ArmPose.EMPTY
            showHat = true
            showJacket = true
            showLeftSleeve = true
            showRightSleeve = true
            showLeftPants = true
            showRightPants = true
            showCape = true
            lightCoords = FULL_BRIGHT
            boundingBoxWidth = PLAYER_BB_WIDTH
            boundingBoxHeight = PLAYER_BB_HEIGHT
            scale = 1f
            ageInTicks = (look.seconds * TICKS_PER_SECOND).toFloat()
        }
    }

    private fun localSkin(): PlayerSkin? =
        runCatching { LocalAccountSkin.skin() }.getOrNull()
            ?: runCatching { DefaultPlayerSkin.get(LocalAccountSkin.profile()) }.getOrNull()

    override fun triggerImmediateNarration(onlyChanged: Boolean) = Unit

    companion object {
        private const val TICKS_PER_SECOND = 20.0

        fun create(panorama: Panorama): RenderScreenInventory {
            val inventory = Inventory(absent<Player>(), EntityEquipment())
            val menu = InventoryMenu(inventory, true, absent())
            menu.slots.replaceAll { slot ->
                if (slot.index in InventoryMenu.ARMOR_SLOT_START until InventoryMenu.ARMOR_SLOT_END) RenderScreenArmorSlot(slot) else slot
            }
            return RenderScreenInventory(menu, inventory, panorama)
        }
    }
}

private class RenderScreenArmorSlot(private val source: Slot) :
    //~ if >= 26.4 'source.x, source.y)' -> 'source.x, source.y, source.section)'
    Slot(source.container, source.containerSlot, source.x, source.y, source.section) {
    init {
        index = source.index
    }

    override fun isActive(): Boolean = true

    override fun getNoItemIcon(): Identifier? = source.noItemIcon
}
//?}
