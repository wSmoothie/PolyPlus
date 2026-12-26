package org.polyfrost.polyplus.client.gui.onboarding.live

//? if = 1.8.9 {
/*import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screen.game.inventory.SurvivalInventoryScreen
import net.minecraft.client.gui.screens.PauseScreen
import net.minecraft.client.gui.screens.ConnectScreen
import net.minecraft.client.gui.screens.options.OptionsScreen
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen
import net.minecraft.client.render.Window
import net.minecraft.client.render.texture.TextureAtlas
import net.minecraft.inventory.slot.InventorySlot
import com.mojang.blaze3d.pipeline.RenderTarget
import com.mojang.blaze3d.platform.GlStateManager
import net.minecraft.client.resources.language.I18n
import net.minecraft.resources.Identifier
import org.lwjgl.opengl.GL11
import org.polyfrost.compose.minecraft.render.OffscreenTarget
import org.polyfrost.compose.minecraft.render.RenderTargetFbo
import org.polyfrost.compose.minecraft.render.GuiTargetRedirect
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.gui.MenuPanorama
import sun.misc.Unsafe
import java.lang.reflect.Modifier

internal class RenderScreenCapture : RenderScreenTile() {
    override fun captureInto(main: RenderTarget, shared: RenderScreenShared) {
        val mc = Minecraft.getInstance()
        if (main.width <= 0 || main.height <= 0 || mc.width != main.width || mc.height != main.height) return
        val window = Window(mc)
        val shown = screenFor(window.width, window.height) ?: return
        val scratch = shared.scratch(main.width, main.height) ?: return
        shared.renderScreen(mc, shown, scratch, window)
        keep(main, scratch)
    }

    override fun create(mc: Minecraft): Screen? = when (kind) {
        RenderScreenKind.PAUSE -> RenderScreenPause()
        RenderScreenKind.OPTIONS -> OptionsScreen(null, mc.options)
        RenderScreenKind.INVENTORY -> inventoryAvatar()?.let(::RenderScreenInventory)
        RenderScreenKind.WORLDS -> CreateWorldScreen(null)
        RenderScreenKind.CONNECTING -> connectingScreen()
        RenderScreenKind.REALMS -> null
        RenderScreenKind.LOADING -> RenderScreenLoading()
        RenderScreenKind.BACKDROP -> RenderScreenBackdrop()
        RenderScreenKind.TITLE -> TitleScreen()
    }
}

internal class RenderScreenShared {
    private val scratchTarget = OffscreenTarget()

    fun scratch(width: Int, height: Int): RenderTarget? =
        if (scratchTarget.resolve(width, height)) scratchTarget.target else null

    fun renderScreen(mc: Minecraft, shown: Screen, scratch: RenderTarget, window: Window) {
        val savedRedirect = GuiTargetRedirect.target
        GuiTargetRedirect.target = null
        val savedMain = mc.renderTarget
        val watermark = PolyPlusConfig.watermarkEnabled
        val bound = RenderTargetFbo.saveBoundTarget()
        mc.renderTarget = scratch
        PolyPlusConfig.watermarkEnabled = false
        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.pushMatrix()
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.pushMatrix()
        try {
            scratch.setClearColor(0f, 0f, 0f, 1f)
            scratch.clear()
            scratch.bindWrite(true)
            GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT)
            GlStateManager.matrixMode(GL11.GL_PROJECTION)
            GlStateManager.loadIdentity()
            GlStateManager.ortho(0.0, window.scaledWidth, window.scaledHeight, 0.0, PROJECTION_NEAR, PROJECTION_FAR)
            GlStateManager.matrixMode(GL11.GL_MODELVIEW)
            GlStateManager.loadIdentity()
            GlStateManager.translatef(0f, 0f, GUI_DEPTH)
            GlStateManager.color4f(1f, 1f, 1f, 1f)
            shown.render(OFF_SCREEN, OFF_SCREEN, 0f)
        } finally {
            GlStateManager.matrixMode(GL11.GL_PROJECTION)
            GlStateManager.popMatrix()
            GlStateManager.matrixMode(GL11.GL_MODELVIEW)
            GlStateManager.popMatrix()
            PolyPlusConfig.watermarkEnabled = watermark
            mc.renderTarget = savedMain
            GuiTargetRedirect.target = savedRedirect
            RenderTargetFbo.restoreBoundTarget(bound)
        }
    }

    fun resetRenderer() = Unit

    fun close() {
        scratchTarget.dispose()
    }
}

private const val OFF_SCREEN = -10_000
private const val PROJECTION_NEAR = 1000.0
private const val PROJECTION_FAR = 3000.0
private const val GUI_DEPTH = -2000f

/** Vanilla's connect screen made without its constructor, which starts connecting right away */
private fun connectingScreen(): Screen {
    val unsafe = Unsafe::class.java.getDeclaredField("theUnsafe").apply { isAccessible = true }.get(null) as Unsafe
    val screen = unsafe.allocateInstance(ConnectScreen::class.java) as ConnectScreen
    val template = object : Screen() {}
    Screen::class.java.declaredFields
        .filter { !Modifier.isStatic(it.modifiers) }
        .forEach { field ->
            field.isAccessible = true
            field.set(screen, field.get(template))
        }
    return screen
}

internal object RenderScreenPanorama {
    private val startNanos = System.nanoTime()

    fun draw(width: Int, height: Int): Boolean {
        val title = MenuPanorama.legacyPanorama() ?: return false
        title.width = width
        title.height = height
        val ticks = ((System.nanoTime() - startNanos) / NANOS_PER_TICK).toFloat()
        GlStateManager.disableAlphaTest()
        try {
            title.drawBackground(0, 0, ticks % TICK_WRAP)
        } finally {
            GlStateManager.enableAlphaTest()
        }
        return true
    }

    fun inWorld(screen: Screen) {
        if (!draw(screen.width, screen.height)) screen.drawBackgroundTexture(0)
        screen.fillGradient(0, 0, screen.width, screen.height, IN_WORLD_TOP, IN_WORLD_BOTTOM)
    }

    private const val NANOS_PER_TICK = 50_000_000.0
    private const val TICK_WRAP = 1_000_000f
    private const val IN_WORLD_TOP = -1072689136
    private const val IN_WORLD_BOTTOM = -804253680
}

internal class RenderScreenPause : PauseScreen() {
    override fun renderBackground() {
        RenderScreenPanorama.inWorld(this)
    }
}

internal class RenderScreenBackdrop : Screen() {
    override fun render(mouseX: Int, mouseY: Int, tickDelta: Float) {
        if (!RenderScreenPanorama.draw(width, height)) drawBackgroundTexture(0)
    }
}

internal class RenderScreenLoading : Screen() {
    override fun render(mouseX: Int, mouseY: Int, tickDelta: Float) {
        fill(0, 0, width, height, WHITE)
        GlStateManager.color4f(1f, 1f, 1f, 1f)
        minecraft.textureManager.bind(MOJANG_LOGO)
        drawTexture((width - LOGO_SIZE) / 2, (height - LOGO_SIZE) / 2, 0, 0, LOGO_SIZE, LOGO_SIZE)
    }

    private companion object {
        val MOJANG_LOGO: Identifier = Identifier.fromNamespaceAndPath("minecraft", "textures/gui/title/mojang.png")
        const val LOGO_SIZE = 256
        const val WHITE = -1
    }
}

internal class RenderScreenInventory(private val avatar: LivePlayerAvatar) : AbstractContainerScreen(avatar.inventoryMenu) {
    private val look = IdleLook()

    override fun init() {
        x = (width - backgroundWidth) / 2
        y = (height - backgroundHeight) / 2
    }

    override fun renderBackground() {
        RenderScreenPanorama.inWorld(this)
    }

    override fun render(mouseX: Int, mouseY: Int, tickDelta: Float) {
        renderBackground()
        renderMenuBackground(tickDelta, mouseX, mouseY)
        GlStateManager.pushMatrix()
        GlStateManager.translatef(x.toFloat(), y.toFloat(), 0f)
        GlStateManager.color4f(1f, 1f, 1f, 1f)
        menu.slots.forEach { renderEmptySlot(it) }
        renderLabels(mouseX, mouseY)
        GlStateManager.popMatrix()
    }

    private fun renderEmptySlot(slot: InventorySlot) {
        if (slot.item != null) return
        val texture = slot.texture ?: return
        val sprite = minecraft.blocksAtlas.getSprite(texture)
        GlStateManager.disableLighting()
        minecraft.textureManager.bind(TextureAtlas.BLOCKS_LOCATION)
        drawSprite(slot.x, slot.y, sprite, SLOT_SIZE, SLOT_SIZE)
        GlStateManager.enableLighting()
    }

    override fun renderLabels(mouseX: Int, mouseY: Int) {
        font.draw(I18n.get("container.crafting"), LABEL_X, LABEL_Y, LABEL_COLOR)
    }

    override fun renderMenuBackground(tickDelta: Float, mouseX: Int, mouseY: Int) {
        GlStateManager.color4f(1f, 1f, 1f, 1f)
        minecraft.textureManager.bind(MENU_LOCATION)
        drawTexture(x, y, 0, 0, backgroundWidth, backgroundHeight)
        val lookX = look.sideways * LOOK_DISTANCE
        val lookY = look.vertical * LOOK_DISTANCE
        val dispatcher = minecraft.entityRenderDispatcher
        val camera = dispatcher.camera
        val world = dispatcher.world
        val player = minecraft.player
        try {
            dispatcher.camera = avatar
            if (world == null) dispatcher.world = avatar.world
            if (player == null) minecraft.player = LivePlayerAvatars.nameGuard()
            SurvivalInventoryScreen.renderEntity(x + PLAYER_X, y + PLAYER_Y, PLAYER_SIZE, lookX.toFloat(), lookY.toFloat(), avatar)
        } finally {
            minecraft.player = player
            dispatcher.camera = camera
            dispatcher.world = world
        }
    }

    private companion object {
        const val LABEL_X = 86
        const val LABEL_Y = 16
        const val LABEL_COLOR = 4210752
        const val SLOT_SIZE = 16
        const val PLAYER_X = 51
        const val PLAYER_Y = 75
        const val PLAYER_SIZE = 30
        const val LOOK_DISTANCE = 40.0
    }
}
*///?}
