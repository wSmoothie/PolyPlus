package org.polyfrost.polyplus.client.gui.onboarding.live

//? if > 1.8.9 {
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import kotlinx.coroutines.delay
import net.minecraft.client.Minecraft
import org.polyfrost.polyplus.client.features.OnboardingFeatures
import org.polyfrost.polyplus.client.lobby.LobbyRegistries

@Composable
internal fun LiveWorldPreview(tweak: LiveTweak, ours: Boolean, modifier: Modifier) {
    val tuning = LocalLiveTuning.current
    when (tweak) {
        LiveTweak.FIRE -> RenderFirePreview(
            if (ours) tuning.fireHeight.toFloat() else OnboardingFeatures.FIRE_OVERLAY_MAX.toFloat(),
            if (ours) tuning.fireOpacity else OnboardingFeatures.FIRE_OPACITY_VANILLA,
            modifier,
        )

        LiveTweak.SHIELD -> WithItems(modifier) { content ->
            LiveWorldShieldPreview(if (ours) tuning.shieldHeight else OnboardingFeatures.SHIELD_HEIGHT_MAX, content)
        }

        LiveTweak.FULLBRIGHT -> {
            val brightness = if (ours) tuning.brightness / PERCENT else vanillaBrightness()
            LiveWorldCanvas(modifier, CaveBackground, create = { LiveWorldCave(brightness) }, configure = { it.brightness = brightness })
        }

        LiveTweak.DYNAMIC_LIGHTS -> WithItems(modifier) { content ->
            val brightness = vanillaBrightness()
            LiveWorldCanvas(
                content,
                CaveBackground,
                create = { LiveWorldTunnel(brightness, ours) },
                configure = {
                    it.brightness = brightness
                    it.torchLights = ours
                },
            )
        }

        else -> Box(modifier)
    }
}

/** Leaves the picture empty until the game can make items */
@Composable
private fun WithItems(modifier: Modifier, content: @Composable (Modifier) -> Unit) {
    val ready by produceState(LobbyRegistries.componentsBound()) {
        while (!value) {
            delay(ITEMS_POLL_MS)
            value = LobbyRegistries.componentsBound()
        }
    }
    if (ready) content(modifier) else Box(modifier)
}

private const val ITEMS_POLL_MS = 50L

@Composable
private fun <T : RenderBlocksDiorama> LiveWorldCanvas(modifier: Modifier, background: Brush, create: () -> T, configure: (T) -> Unit) {
    val diorama = remember { create() }
    val slot = remember(diorama) { RenderBlocksSlot(diorama.label, diorama) }
    SideEffect { configure(diorama) }
    RenderBlocksCanvas(slot, modifier.background(background))
}

@Composable
internal fun LiveWorldFirstPerson(label: String, modifier: Modifier, hud: (LiveHudCollector, Float) -> Unit) =
    LiveWorldCanvas(modifier, HillBackground, create = { LiveWorldHill(label, hud) }, configure = { it.hud = hud })

private fun vanillaBrightness(): Float =
    runCatching { Minecraft.getInstance().options.gamma().get().toFloat() }.getOrDefault(DEFAULT_BRIGHTNESS).coerceIn(0f, 1f)

private val HillBackground = SolidColor(Color(0xFFC0D8FF))
private val CaveBackground = Brush.verticalGradient(listOf(Color(0xFF11161B), Color(0xFF07090B)))
private const val PERCENT = 100f
private const val DEFAULT_BRIGHTNESS = 0.5f
//?} else {
/*import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.remember
import org.polyfrost.compose.backend.drawPoly
import org.polyfrost.compose.render.FilterQuality
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.polyplus.client.features.OnboardingFeatures
import org.polyfrost.polyplus.client.gui.drawCover
import org.polyfrost.polyplus.client.gui.loadOnboardingImage
import org.polyfrost.polyplus.client.gui.preview.VanillaTextures

@Composable
internal fun LiveWorldPreview(tweak: LiveTweak, ours: Boolean, modifier: Modifier) = when (tweak) {
    LiveTweak.FULLBRIGHT -> FullbrightPicture(ours, modifier)
    LiveTweak.FIRE -> FirePicture(ours, modifier)
    else -> Box(modifier)
}

@Composable
private fun FirePicture(ours: Boolean, modifier: Modifier) {
    val scene = remember { loadOnboardingImage("assets/polyplus/onboarding/motion-test.png") }
    val fire = remember { VanillaTextures.load(VanillaTextures.FIRE) }
    val tuning = LocalLiveTuning.current
    val height = if (ours) tuning.fireHeight else OnboardingFeatures.FIRE_OVERLAY_MAX
    val opacity = if (ours) tuning.fireOpacity else OnboardingFeatures.FIRE_OPACITY_VANILLA
    Canvas(modifier.clipToBounds()) {
        scene?.let { drawCover(it, size.width, size.height) }
        val flames = fire ?: return@Canvas
        val color = PolyColor(((opacity / OnboardingFeatures.FIRE_OPACITY_MAX * 255).toInt() shl 24) or 0xFFFFFF)
        // Read before drawPoly, which draws later than this block runs
        val (width, tall) = size
        val top = (FIRE_BASELINE - height.toFloat()) * tall
        val frame = flames.width.toFloat() / flames.height
        // The game draws the first square frame twice, a little to each side
        for (x in floatArrayOf(-FIRE_SIDE * width, FIRE_SIDE * width)) {
            drawPoly { it.image(flames, x, top, width, tall, 0f, 0f, 1f, frame, color, FilterQuality.None) }
        }
    }
}

private const val FIRE_BASELINE = 0.3f
private const val FIRE_SIDE = 0.12f

@Composable
private fun FullbrightPicture(ours: Boolean, modifier: Modifier) {
    val dark = remember { loadOnboardingImage("assets/polyplus/onboarding/gamma/gamma-dark.png") }
    val bright = remember { loadOnboardingImage("assets/polyplus/onboarding/gamma/gamma-bright.png") }
    val fade = if (ours) LocalLiveTuning.current.brightness / OnboardingFeatures.FULLBRIGHT_MAX else 0f
    Canvas(modifier) {
        dark?.let { drawCover(it, size.width, size.height) }
        bright?.let { drawCover(it, size.width, size.height, fade) }
    }
}
*///?}
