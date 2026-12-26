package org.polyfrost.polyplus.client.gui.onboarding.live

import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.Entity
import org.polyfrost.polyplus.api.lobby.LobbyListener
import org.polyfrost.polyplus.client.lobby.LobbyEvents
import org.polyfrost.polyplus.client.lobby.LobbyScene
import java.lang.ref.WeakReference

internal object LiveSceneWorld : LobbyListener {
    private var seen = WeakReference<ClientLevel>(null)
    private var listening = false

    override fun onSceneBuilt(level: ClientLevel) {
        seen = WeakReference(level)
    }

    override fun onSwapIn(level: ClientLevel) {
        seen = WeakReference(level)
    }

    override fun onSceneEnded() {
        seen = WeakReference(null)
    }

    fun level(): ClientLevel? {
        if (!listening) {
            LobbyEvents.add(this)
            listening = true
        }
        val current = Minecraft.getInstance().level?.takeIf { LobbyScene.isSceneLevel(it) }
        if (current != null) seen = WeakReference(current)
        return seen.get()?.takeIf { LobbyScene.isSceneLevel(it) }
    }

    fun center(level: ClientLevel): BlockPos? {
        //? if > 1.8.9 {
        val around: List<Entity> = level.players().ifEmpty { level.entitiesForRendering().toList() }
        //?} else
        //val around: List<Entity> = level.players.ifEmpty { level.entities.toList() }
        if (around.isEmpty()) return null
        val x = around.sumOf { it.x } / around.size
        val y = around.sumOf { it.y } / around.size
        val z = around.sumOf { it.z } / around.size
        //? if > 1.8.9 {
        return BlockPos.containing(x, y, z)
        //?} else
        //return BlockPos(x, y, z)
    }
}
