package org.polyfrost.polyplus.client.gui.onboarding.flow

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
//? if > 1.8.9 {
import com.mojang.realmsclient.RealmsAvailability
import com.mojang.realmsclient.dto.RealmsServer
//?}
import net.minecraft.network.chat.Component
import org.polyfrost.polyplus.client.PolyPlusPauseConfig
import org.polyfrost.polyplus.client.gui.onboarding.live.LivePauseTag
//? if > 1.8.9
import org.polyfrost.polyplus.client.gui.onboarding.live.placeholderRealms
import org.polyfrost.polyplus.client.gui.pausescreen.PauseEntry
import org.polyfrost.polyplus.client.gui.pausescreen.PauseMenu
import org.polyfrost.polyplus.client.gui.pausescreen.PausePlace
import org.polyfrost.polyplus.client.gui.pausescreen.PauseScene
import org.polyfrost.polyplus.client.gui.pausescreen.PauseState
import org.polyfrost.polyplus.client.gui.pausescreen.PauseScreenStyle
import org.polyfrost.polyplus.client.gui.pausescreen.PauseSlot
import org.polyfrost.polyplus.client.gui.pausescreen.PauseView
//? if > 1.8.9
import org.polyfrost.polyplus.client.gui.screens.realms.RealmsView
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.privacy.PrivacyConsent
import java.util.UUID

private class PreviewPauseMenu : PauseMenu {
    override val entries: List<PauseEntry> = listOf(
        entry(PauseSlot.RESUME, "menu.returnToGame", GAME, "dots-grid"),
        entry(PauseSlot.OPTIONS, "menu.options", GAME, "cog"),
        entry(PauseSlot.WORLD, known("menu.multiplayerOptions.button", "menu.shareToLan"), GAME, "assets/polyplus/mainmenu/globe-01.svg"),
        entry(PauseSlot.ADVANCEMENTS, "gui.advancements", GAME, "star"),
        entry(PauseSlot.STATS, "gui.stats", GAME, "align"),
        entry(PauseSlot.MORE, "menu.sendFeedback", HELP, "dots-grid"),
        entry(PauseSlot.MORE, "menu.reportBugs", HELP, "dots-grid"),
        entry(PauseSlot.QUIT, "menu.returnToMenu", GAME, "assets/polyplus/mainmenu/log-out-04.svg"),
    )

    override val uncaptured: Int = 0

    private fun entry(slot: PauseSlot, key: String, section: String, glyph: String) =
        PauseEntry(key.hashCode(), slot, Component.translatable(key).string, section, true, null, null, glyph) {}

    private companion object {
        const val GAME = "Game"
        const val HELP = "Help"
    }
}

/** The first of [keys] the game has a translation for, as versions rename some of the pause buttons */
private fun known(vararg keys: String): String = keys.firstOrNull { Component.translatable(it).string != it } ?: keys.last()

internal fun previewPauseScene(): PauseScene {
    val world = Component.translatable("selectWorld.newWorld").string
    val detail = "${Component.translatable("gameMode.survival").string} · ${Component.translatable("options.difficulty.normal").string}"
    return PauseScene(PauseState(true, "Game paused", null), PausePlace("SINGLEPLAYER", world, detail))
}

internal class PreviewPause(
    style: PauseScreenStyle,
    // Set when the preview's backdrop shows the player stepped back from, as Spotlight does in game
    private val tag: LivePauseTag?,
) : PauseView {
    override val capture: PauseMenu = PreviewPauseMenu()
    override val stepBack: Boolean = style == PauseScreenStyle.STEP_BACK || style == PauseScreenStyle.STEP_BACK_FLAT
    override val classic: Boolean = style == PauseScreenStyle.CLASSIC
    override val staged: Boolean = tag != null
    override var moreOpen: Boolean = false
    override var moreLinked: Boolean = false
    override var customizeOpen: Boolean = false
    override var playerPreview: Boolean = tag == null && (style != PauseScreenStyle.STEP_BACK_FLAT || PolyPlusPauseConfig.flatPausePlayerPreview)
    override var resumeBounds: Rect = Rect.Zero
    override val online: Boolean get() = PrivacyConsent.allowsOnlineServices()
    override val tagSpot: Offset? get() = tag?.spot
}

//? if > 1.8.9 {
internal class PreviewRealms : RealmsView {
    override val availability = RealmsAvailability.Result(RealmsAvailability.Type.SUCCESS)

    // Two of them belong to friends here
    override val servers: List<RealmsServer> = placeholderRealms().onEach { realm ->
        FRIENDS[realm.id]?.let { friend ->
            realm.owner = friend
            realm.ownerUUID = UUID(0L, realm.id)
        }
    }
    override var leaving: RealmsServer? = null

    override fun isMine(server: RealmsServer): Boolean = server.ownerUUID == ClientPlatform.localPlayerUuid()

    private companion object {
        val FRIENDS = mapOf(2L to "Alex", 3L to "Steve")
    }
}
//?}
