package org.polyfrost.polyplus.client.gui.pausescreen

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import net.minecraft.client.gui.screens.Screen

internal interface PauseMenu {
    val entries: List<PauseEntry>
    val uncaptured: Int
    val more: List<PauseEntry> get() = entries.filter { it.slot == PauseSlot.MORE }

    fun entry(slot: PauseSlot): PauseEntry? = entries.firstOrNull { it.slot == slot }
}

/** What the pause screen shows. The defaults suit setup's picture of it, where no button acts */
internal interface PauseView {
    val host: Screen? get() = null
    val capture: PauseMenu
    val stepBack: Boolean
    val classic: Boolean
    val staged: Boolean
    var moreOpen: Boolean
    var moreLinked: Boolean
    var customizeOpen: Boolean
    val settingsOpen: Boolean get() = false
    var playerPreview: Boolean
    var resumeBounds: Rect
    val fromVanilla: Boolean get() = false
    val online: Boolean
    val canHost: Boolean get() = false
    val canWorldOptions: Boolean get() = false

    /** Where a staged player's name tag goes, as shares of the screen; null follows the real camera */
    val tagSpot: Offset? get() = null

    fun quitPositioned(coords: LayoutCoordinates) = Unit
    fun resume() = Unit
    fun closeIfCurrent() = Unit
    fun resyncMenu() = Unit
    fun toggleCustomize() = Unit
    fun closeCustomize() = Unit
    fun openClassic() = Unit
    fun restyle(next: PauseScreenStyle) = Unit
    fun openSocial() = Unit
    fun openHost() = Unit
    fun openWorldOptions() = Unit
    fun openWardrobe() = Unit
    fun openSettings() = Unit
    fun openMods() = Unit
    fun closeGameSettings() = Unit
}
