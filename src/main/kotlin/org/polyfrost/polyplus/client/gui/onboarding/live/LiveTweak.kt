package org.polyfrost.polyplus.client.gui.onboarding.live

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import org.polyfrost.polyplus.client.features.OnboardingFeatures

internal enum class LiveTweak {
    CAPES,
    SKIN_LAYERS,
    SPRINT,
    MOUNT,
    FIRE,
    SHIELD,
    FULLBRIGHT,
    DYNAMIC_LIGHTS,
}

internal object LiveOurs {
    const val FIRE_HEIGHT = -0.3
    const val FIRE_OPACITY = 55f
    const val SHIELD_HEIGHT = -0.25f
    const val HORSE_OPACITY = 30f
    const val DYNAMIC_LIGHTS_MODE = 2
}

/** The sliders, on OneClient's values */
internal class LiveTuning(fullbright: OnboardingFeatures.Fullbright? = null) {
    var brightness by mutableFloatStateOf(fullbright?.brightness ?: OnboardingFeatures.FULLBRIGHT_MAX)
    var smoothFade by mutableStateOf(fullbright?.smooth ?: true)
    var fireHeight by mutableDoubleStateOf(LiveOurs.FIRE_HEIGHT)
    var fireOpacity by mutableFloatStateOf(LiveOurs.FIRE_OPACITY)
    var shieldHeight by mutableFloatStateOf(LiveOurs.SHIELD_HEIGHT)
    var horseOpacity by mutableFloatStateOf(LiveOurs.HORSE_OPACITY)
}

internal val LocalLiveTuning = staticCompositionLocalOf { LiveTuning() }
