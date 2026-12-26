package org.polyfrost.polyplus.client.gui.onboarding.live

//? if > 1.8.9 {
import com.mojang.blaze3d.pipeline.RenderTarget
import net.minecraft.core.BlockPos

internal abstract class RenderBlocksDiorama(val label: String) : RenderBlocksContent {
    protected abstract val scene: RenderBlocksScene

    private var mesh: RenderBlocksMesh? = null
    private var hudPass: LiveWorldHud? = null
    private var builtKey: Any? = null
    private val startNanos = System.nanoTime()

    /** The mesh is rebuilt whenever this changes */
    protected open fun meshKey(time: Float): Any = Unit

    protected open fun animate(time: Float) = Unit

    protected abstract fun view(time: Float, aspect: Float): RenderBlocksView

    protected open fun lighting() = RenderBlocksLighting(brightness = 1f)

    protected open fun backdrop(target: RenderTarget, aspect: Float): Boolean = false

    protected open fun overlay(target: RenderTarget, aspect: Float) = Unit

    protected fun hudPass(): LiveWorldHud = hudPass ?: LiveWorldHud("$label hud").also { hudPass = it }

    final override fun render(
        renderer: RenderBlocksRenderer,
        target: RenderTarget,
        width: Int,
        height: Int,
        aspect: Float,
        nowNanos: Long,
    ): Boolean {
        val time = ((nowNanos - startNanos) / NANOS_PER_SECOND).toFloat()
        animate(time)

        val main = mesh ?: RenderBlocksMesh("$label terrain").also { mesh = it }
        val key = meshKey(time)
        if (key != builtKey) {
            // Vanilla grass even with Better Grass installed: the cards compare one tweak against vanilla
            main.prepare(scene, scene.blocks.keys, BlockPos.ZERO, vanillaGrass = true)
            main.upload()
            builtKey = key
        }

        val view = view(time, aspect)
        val backed = backdrop(target, aspect)
        if (!renderer.render(target, aspect, view, lighting(), main, clearColor = !backed)) return false
        overlay(target, aspect)
        return true
    }

    final override fun release(): List<AutoCloseable> {
        val owned = listOfNotNull(mesh, hudPass)
        mesh = null
        hudPass = null
        builtKey = null
        return owned
    }

    private companion object {
        const val NANOS_PER_SECOND = 1_000_000_000.0
    }
}
//?}
