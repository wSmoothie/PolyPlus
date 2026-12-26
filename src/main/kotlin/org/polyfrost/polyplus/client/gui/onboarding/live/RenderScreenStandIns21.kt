package org.polyfrost.polyplus.client.gui.onboarding.live

//? if > 1.8.9 && < 26.1 {
/*import net.minecraft.client.Options
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.PauseScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.client.gui.screens.options.OptionsScreen
import net.minecraft.network.chat.Component
import net.minecraft.world.inventory.InventoryMenu
//? if >= 1.21.11
import net.minecraft.client.renderer.pipeline.RenderPipelines

private const val PLAYER_SIZE = 30
private const val LOOK_DISTANCE = 40.0

internal class RenderScreenPause : PauseScreen(true) {
    override fun init() = pauseWidgets(this).forEach { addRenderableWidget(it) }

    override fun renderBackground(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        renderPanorama(graphics, partialTick)
        Screen.renderMenuBackgroundTexture(graphics, INWORLD_MENU_BACKGROUND, 0, 0, 0f, 0f, width, height)
    }

    override fun triggerImmediateNarration(onlyChanged: Boolean) = Unit
}

internal class RenderScreenOptions(options: Options) : OptionsScreen(absent(), options) {
    override fun triggerImmediateNarration(onlyChanged: Boolean) = Unit
}

internal class RenderScreenBackdrop : Screen(Component.empty()) {
    override fun renderBackground(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        renderPanorama(graphics, partialTick)
    }

    override fun triggerImmediateNarration(onlyChanged: Boolean) = Unit
}

internal class RenderScreenLoading : Screen(Component.empty()) {
    private val overlay = stuckLoading()

    override fun renderBackground(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) = Unit

    override fun render(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        overlay.render(graphics, mouseX, mouseY, partialTick)
    }

    override fun triggerImmediateNarration(onlyChanged: Boolean) = Unit
}

internal class RenderScreenInventory(private val avatar: LivePlayerAvatar) :
    AbstractContainerScreen<InventoryMenu>(avatar.inventoryMenu, avatar.inventory, Component.translatable("container.crafting")) {
    private val look = IdleLook()

    init {
        titleLabelX = INVENTORY_TITLE_X
    }

    override fun init() {
        super.init()
        addRenderableWidget(recipeButton(leftPos, height))
    }

    override fun renderBackground(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        renderPanorama(graphics, partialTick)
        renderTransparentBackground(graphics)
        renderBg(graphics, partialTick, mouseX, mouseY)
    }

    override fun renderBg(graphics: GuiGraphics, partialTick: Float, mouseX: Int, mouseY: Int) {
        //? if >= 1.21.11 {
        graphics.blit(RenderPipelines.GUI_TEXTURED, INVENTORY_LOCATION, leftPos, topPos, 0f, 0f, imageWidth, imageHeight, ATLAS_SIZE, ATLAS_SIZE)
        //?} else {
        /^graphics.blit(INVENTORY_LOCATION, leftPos, topPos, 0, 0, imageWidth, imageHeight)
        ^///?}
        val centerX = leftPos + (PLAYER_X0 + PLAYER_X1) / 2.0
        val centerY = topPos + (PLAYER_Y0 + PLAYER_Y1) / 2.0
        val lookX = centerX - look.sideways * LOOK_DISTANCE
        val lookY = centerY - look.vertical * LOOK_DISTANCE
        InventoryScreen.renderEntityInInventoryFollowsMouse(
            graphics,
            leftPos + PLAYER_X0,
            topPos + PLAYER_Y0,
            leftPos + PLAYER_X1,
            topPos + PLAYER_Y1,
            PLAYER_SIZE,
            PLAYER_OFFSET_Y,
            lookX.toFloat(),
            lookY.toFloat(),
            avatar,
        )
    }

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, LABEL_COLOR, false)
    }

    override fun triggerImmediateNarration(onlyChanged: Boolean) = Unit
}
*///?}
