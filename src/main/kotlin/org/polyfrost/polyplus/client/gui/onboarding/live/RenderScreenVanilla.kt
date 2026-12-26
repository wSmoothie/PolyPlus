package org.polyfrost.polyplus.client.gui.onboarding.live

//? if > 1.8.9 {
import com.mojang.realmsclient.RealmsAvailability
import com.mojang.realmsclient.RealmsMainScreen
import com.mojang.realmsclient.dto.RealmsServer
import net.minecraft.SharedConstants
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.ImageButton
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.layouts.FrameLayout
import net.minecraft.client.gui.layouts.GridLayout
import net.minecraft.client.gui.screens.ConnectScreen
import net.minecraft.client.gui.screens.LoadingOverlay
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext
import net.minecraft.commands.Commands
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.server.WorldLoader
import net.minecraft.server.packs.repository.PackRepository
import net.minecraft.server.packs.repository.ServerPacksSource
import net.minecraft.server.packs.resources.ReloadInstance
import net.minecraft.world.level.WorldDataConfiguration
import net.minecraft.world.level.levelgen.WorldGenSettings
import net.minecraft.world.level.levelgen.WorldOptions
import net.minecraft.world.level.levelgen.presets.WorldPresets
import org.polyfrost.polyplus.client.lobby.LobbyScene
import org.polyfrost.polyplus.client.utils.ClientPlatform
import java.lang.ref.SoftReference
import java.util.Optional
import java.util.OptionalLong
import java.util.concurrent.CompletableFuture
import java.util.function.BooleanSupplier
//? if >= 1.21.4
import net.minecraft.client.gui.screens.worldselection.CreateWorldCallback
//? if >= 26.2 {
import net.minecraft.client.gui.components.CommonButtons
import net.minecraft.client.gui.components.SpriteIconButton
import net.minecraft.client.gui.layouts.LinearLayout
//?}
//? if >= 1.21.11 {
import net.minecraft.network.chat.CommonComponents
import net.minecraft.server.permissions.LevelBasedPermissionSet
import net.minecraft.util.Util
//?} else {
/*import net.minecraft.Util
*///?}

// Vanilla's own numbers for the pause menu and the inventory
private const val FULL_WIDTH = 204
private const val HALF_WIDTH = 98
private const val GAME_MENU_PADDING_TOP = 50
private const val GAME_MENU_TITLE_Y = 40
private const val LINE_HEIGHT = 9
private const val VERTICAL_ANCHOR = 0.25f

//? if >= 26.2 {
private const val ICON_SIZE = 20
private const val SPRITE_SIZE = 15

//?}
internal const val INVENTORY_TITLE_X = 97
internal const val LABEL_COLOR = -12566464
internal const val ATLAS_SIZE = 256
private const val RECIPE_BUTTON_X = 104
private const val RECIPE_BUTTON_Y = 22
private const val RECIPE_BUTTON_WIDTH = 20
private const val RECIPE_BUTTON_HEIGHT = 18
internal const val PLAYER_X0 = 26
internal const val PLAYER_Y0 = 8
internal const val PLAYER_X1 = 75
internal const val PLAYER_Y1 = 78
internal const val PLAYER_OFFSET_Y = 0.0625f

internal val INWORLD_MENU_BACKGROUND = Identifier.withDefaultNamespace("textures/gui/inworld_menu_background.png")

/** Vanilla's pause menu in a singleplayer world, like the OneClient pause picture beside it */
internal fun pauseWidgets(screen: Screen): List<AbstractWidget> = buildList {
    val minecraft = Minecraft.getInstance()
    val grid = GridLayout()
    grid.defaultCellSetting().padding(4, 4, 4, 0)
    val helper = grid.createRowHelper(2)
    helper.addChild(button("menu.returnToGame", FULL_WIDTH), 2, grid.newCellSettings().paddingTop(GAME_MENU_PADDING_TOP))
    helper.addChild(button("gui.advancements", HALF_WIDTH))
    helper.addChild(button("gui.stats", HALF_WIDTH))
    //? if >= 26.2 {
    val icons = LinearLayout.horizontal().spacing(4)
    icons.addChild(icon("menu.reportBugs", "pause_menu/bug"))
    icons.addChild(icon("menu.sendFeedback", "pause_menu/social_interactions"))
    icons.addChild(CommonButtons.friends(ICON_SIZE, {}, !minecraft.isDemo && !minecraft.isOfflineDeveloperMode))
    icons.addChild(icon("menu.playerReporting", "pause_menu/player_reporting"))
    helper.addChild(icons, 2, grid.newCellSettings().alignHorizontallyCenter())
    //?} else {
    /*helper.addChild(button("menu.sendFeedback", HALF_WIDTH))
    helper.addChild(button("menu.reportBugs", HALF_WIDTH))
    *///?}
    helper.addChild(button("menu.options", HALF_WIDTH))
    //? if >= 26.3 {
    helper.addChild(button("options.worldOptions.button", HALF_WIDTH))
    //?} elif >= 26.2 {
    /*helper.addChild(button("menu.multiplayerOptions.button", HALF_WIDTH))
    *///?} else {
    /*helper.addChild(button("menu.shareToLan", HALF_WIDTH))
    *///?}
    //? if >= 1.21.11 {
    val leave = CommonComponents.disconnectButtonLabel(true)
    //?} else
    /*val leave = Component.translatable("menu.returnToMenu")*/
    helper.addChild(Button.builder(leave) {}.width(FULL_WIDTH).build(), 2)
    grid.arrangeElements()
    FrameLayout.alignInRectangle(grid, 0, 0, screen.width, screen.height, 0.5f, VERTICAL_ANCHOR)
    grid.visitWidgets { add(it) }
    //? if >= 1.21.11 {
    val titleWidth = minecraft.font.width(screen.title)
    //?} else
    /*val titleWidth = screen.width*/
    add(StringWidget(screen.width / 2 - titleWidth / 2, GAME_MENU_TITLE_Y, titleWidth, LINE_HEIGHT, screen.title, minecraft.font))
}

private fun button(key: String, width: Int): Button = Button.builder(Component.translatable(key)) {}.width(width).build()

//? if >= 26.2 {
private fun icon(key: String, sprite: String): SpriteIconButton =
    SpriteIconButton.builder(Component.translatable(key), {}, true)
        .width(ICON_SIZE)
        .sprite(Identifier.withDefaultNamespace(sprite), SPRITE_SIZE, SPRITE_SIZE)
        .withTootip()
        .build()
//?}

internal fun recipeButton(leftPos: Int, screenHeight: Int) = ImageButton(
    leftPos + RECIPE_BUTTON_X,
    screenHeight / 2 - RECIPE_BUTTON_Y,
    RECIPE_BUTTON_WIDTH,
    RECIPE_BUTTON_HEIGHT,
    RecipeBookComponent.RECIPE_BUTTON_SPRITES,
) {}

/** Vanilla's loading screen, stopped part of the way */
internal fun stuckLoading() = LoadingOverlay(Minecraft.getInstance(), StuckReload, {}, false).also {
    LobbyScene.noteReload(BooleanSupplier { true })
}

private object StuckReload : ReloadInstance {
    private val never = CompletableFuture<Unit>()

    override fun done(): CompletableFuture<*> = never

    override fun getActualProgress(): Float = 0.6f
}

internal object RenderScreenVanilla {
    // Holds a whole set of world registries, only worth keeping while there is room for it
    private var worldContext: SoftReference<CompletableFuture<WorldCreationContext>>? = null

    /** Starts loading what the create world screen needs, so its picture is ready when it's asked for */
    fun prepareWorlds(mc: Minecraft): CompletableFuture<WorldCreationContext> =
        worldContext?.get() ?: CompletableFuture.supplyAsync({ loadWorldContext(mc) }, Util.backgroundExecutor())
            .thenCompose { it }
            .also { worldContext = SoftReference(it) }

    fun worlds(mc: Minecraft): Screen? {
        val context = prepareWorlds(mc)
        if (!context.isDone || context.isCompletedExceptionally) return null
        val constructor = CreateWorldScreen::class.java.declaredConstructors
            .first { WorldCreationContext::class.java in it.parameterTypes }
            .apply { isAccessible = true }
        val args = constructor.parameterTypes.map { type -> worldArgument(type, mc, context.join()) }
        return constructor.newInstance(*args.toTypedArray()) as Screen
    }

    private fun worldArgument(type: Class<*>, mc: Minecraft, context: WorldCreationContext): Any? = when (type) {
        Minecraft::class.java -> mc

        WorldCreationContext::class.java -> context

        Optional::class.java -> Optional.of(WorldPresets.NORMAL)

        OptionalLong::class.java -> OptionalLong.empty()

        Runnable::class.java -> Runnable {}

        //? if >= 26.1 {
        CreateWorldCallback::class.java -> CreateWorldCallback { _, _, _, _, _ -> false }

        //?} elif >= 1.21.4 {
        /*CreateWorldCallback::class.java -> CreateWorldCallback { _, _, _, _ -> false }
        *///?}
        else -> null
    }

    private fun loadWorldContext(mc: Minecraft): CompletableFuture<WorldCreationContext> {
        val repository = PackRepository(ServerPacksSource(mc.directoryValidator()))
        val packs = WorldLoader.PackConfig(repository, WorldDataConfiguration.DEFAULT, false, true)
        //? if >= 1.21.11 {
        val config = WorldLoader.InitConfig(packs, Commands.CommandSelection.INTEGRATED, LevelBasedPermissionSet.GAMEMASTER)
        //?} else {
        /*val config = WorldLoader.InitConfig(packs, Commands.CommandSelection.INTEGRATED, 2)
        *///?}
        return WorldLoader.load(
            config,
            { context ->
                //? if >= 26.3 {
                val dimensions = WorldPresets.createNormalWorldDimensions(context.datapackWorldRegistries())
                //?} else
                /*val dimensions = WorldPresets.createNormalWorldDimensions(context.datapackWorldgen())*/
                val settings = WorldGenSettings(WorldOptions.defaultWithRandomSeed(), dimensions)
                WorldLoader.DataLoadOutput(settings to context.dataConfiguration(), context.datapackDimensions())
            },
            { resources, reloadable, registries, cookie: Pair<WorldGenSettings, WorldDataConfiguration> ->
                resources.close()
                WorldCreationContext(cookie.first, registries, reloadable, cookie.second)
            },
            Util.backgroundExecutor(),
            mc,
        )
    }

    // Never old enough to be read out by the narrator
    fun connecting(): Screen = ConnectScreen(absent(), Component.translatable("connect.failed")).apply { lastNarration = Long.MAX_VALUE }

    /** Built with no answer from the Realms service yet, so it doesn't ask for one or show an error */
    fun realms(): Screen {
        val saved = RealmsAvailability.future
        RealmsAvailability.future = CompletableFuture()
        return try {
            RenderScreenRealms()
        } finally {
            RealmsAvailability.future = saved
        }
    }
}

private class RenderScreenRealms : RealmsMainScreen(object : Screen(Component.empty()) {}) {
    override fun init() {
        super.init()
        serverList.updateServersList(placeholderRealms())
        refreshListAndLayout()
    }

    override fun triggerImmediateNarration(onlyChanged: Boolean) = Unit
}

internal fun placeholderRealms(): List<RealmsServer> = listOf(
    realm(1L, "Weekend survival", "Back at the base by nine", RealmsServer.State.OPEN),
    realm(2L, "Skyblock with friends", "New islands every season", RealmsServer.State.OPEN),
    realm(3L, "Creative builds", "City project, plot 14", RealmsServer.State.CLOSED),
)

private fun realm(id: Long, name: String, motd: String, state: RealmsServer.State) = RealmsServer().apply {
    this.id = id
    this.name = name
    this.motd = motd
    owner = ClientPlatform.localPlayerName()
    ownerUUID = ClientPlatform.localPlayerUuid()
    this.state = state
    players = emptyList()
    slots = emptyMap()
    worldType = RealmsServer.WorldType.NORMAL
    compatibility = RealmsServer.Compatibility.COMPATIBLE
    //? if >= 1.21.8 {
    activeVersion = SharedConstants.getCurrentVersion().name()
    //?} else {
    /*activeVersion = SharedConstants.getCurrentVersion().name
    *///?}
    daysLeft = 24
}
//?}
