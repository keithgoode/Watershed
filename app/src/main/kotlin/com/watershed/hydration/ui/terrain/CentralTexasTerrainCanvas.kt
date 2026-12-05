package com.watershed.hydration.ui.terrain

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.watershed.hydration.R
import com.watershed.hydration.domain.DroughtSeverity
import com.watershed.hydration.domain.EcosystemState
import com.watershed.hydration.domain.TexasSeason
import com.watershed.hydration.domain.UnlockableCreature
import com.watershed.hydration.domain.WeatherEventType
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private enum class EasterEggKind {
    BOAT_AND_SKIER,
    HIGH_PLANE,
    UFO,
    CHUPACABRA,
    JACKALOPE,
    THUNDERBIRD,
    BAT_COLONY,
    RATTLESNAKE,
    MOUNTAIN_LION,
    PARTY_BARGE,
}

private data class ActiveEasterEgg(
    val kind: EasterEggKind,
    val goingRight: Boolean,
    val altitudeFrac: Float,
)

/**
 * Layered Illustrated Diorama + Live-Animated Central Texas Hill Country & Lake Travis Canvas.
 *
 * Stacks cleanly chroma-keyed illustrated transparent PNG layers in one locked geometry
 * (zero ghosting, zero shifting landmarks) combined with 100% live-animated sky, sun/moon arcs,
 * dynamic Lake Travis water (ripples, shimmer, receding level exposing terraced limestone,
 * muddy flash-flood surges & whitecaps), GPU seasonal/drought/time-of-day color grading,
 * swaying Texas Live Oaks, seasonal wildflowers, unobstructed deer & fawn, and weather effects.
 */
@Composable
fun CentralTexasTerrainCanvas(
    state: EcosystemState,
    modifier: Modifier = Modifier,
) {
    // Load core landscape layers once (always visible)
    val horizonImg = ImageBitmap.imageResource(id = R.drawable.layer_horizon)
    val basinImg = ImageBitmap.imageResource(id = R.drawable.layer_basin)
    val foregroundImg = ImageBitmap.imageResource(id = R.drawable.layer_foreground)
    val oakLeftImg = ImageBitmap.imageResource(id = R.drawable.sprite_oak_left)
    val oakRightImg = ImageBitmap.imageResource(id = R.drawable.sprite_oak_right)

    // Lazy stage-specific deer & seasonal wildflower loading (saves ~4 MB RAM vs. eager loading all variants)
    val activeDeerRes = when (state.droughtSeverity) {
        DroughtSeverity.OPTIMAL,
        DroughtSeverity.D0_ABNORMALLY_DRY -> R.drawable.sprite_deer_pair
        DroughtSeverity.D1_MODERATE,
        DroughtSeverity.D2_SEVERE -> R.drawable.sprite_deer_thin
        DroughtSeverity.D3_EXTREME,
        DroughtSeverity.D4_EXCEPTIONAL -> R.drawable.sprite_deer_sickly
    }
    val activeDeerImg = ImageBitmap.imageResource(id = activeDeerRes)

    val activeFlowerRes = when (state.season) {
        TexasSeason.SPRING -> R.drawable.sprite_bluebonnets
        TexasSeason.LATE_SUMMER_FALL -> R.drawable.sprite_lantana
        else -> null
    }
    val activeFlowerImg = activeFlowerRes?.let { ImageBitmap.imageResource(id = it) }

    // 15-frame calm animated water loop (always visible)
    val calmWaterFrames = listOf(
        ImageBitmap.imageResource(id = R.drawable.water_calm_00),
        ImageBitmap.imageResource(id = R.drawable.water_calm_01),
        ImageBitmap.imageResource(id = R.drawable.water_calm_02),
        ImageBitmap.imageResource(id = R.drawable.water_calm_03),
        ImageBitmap.imageResource(id = R.drawable.water_calm_04),
        ImageBitmap.imageResource(id = R.drawable.water_calm_05),
        ImageBitmap.imageResource(id = R.drawable.water_calm_06),
        ImageBitmap.imageResource(id = R.drawable.water_calm_07),
        ImageBitmap.imageResource(id = R.drawable.water_calm_08),
        ImageBitmap.imageResource(id = R.drawable.water_calm_09),
        ImageBitmap.imageResource(id = R.drawable.water_calm_10),
        ImageBitmap.imageResource(id = R.drawable.water_calm_11),
        ImageBitmap.imageResource(id = R.drawable.water_calm_12),
        ImageBitmap.imageResource(id = R.drawable.water_calm_13),
        ImageBitmap.imageResource(id = R.drawable.water_calm_14),
    )

    val health by animateFloatAsState(
        targetValue = state.hydrationHealth.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 1200),
        label = "health",
    )
    val flood by animateFloatAsState(
        targetValue = state.floodLevel.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 1600),
        label = "flood",
    )
    val lakeLevel by animateFloatAsState(
        targetValue = state.lakeLevel.coerceIn(0.05f, 1.15f),
        animationSpec = tween(durationMillis = 1200),
        label = "lakeLevel",
    )
    val fireIntensity by animateFloatAsState(
        targetValue = state.fireIntensity.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 900),
        label = "fireIntensity",
    )
    val desert by animateFloatAsState(
        targetValue = state.desertification.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 1200),
        label = "desert",
    )
    val sunProgress by animateFloatAsState(
        targetValue = state.sunProgress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 1200),
        label = "sunProgress",
    )
    val moonProgress by animateFloatAsState(
        targetValue = state.moonProgress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 1200),
        label = "moonProgress",
    )
    val nightFactor by animateFloatAsState(
        targetValue = state.nightFactor.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 1400),
        label = "nightFactor",
    )
    val duskBlue by animateFloatAsState(
        targetValue = state.duskBlueWeight.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 1200),
        label = "duskBlue",
    )
    val dawnBlue by animateFloatAsState(
        targetValue = state.dawnBlueWeight.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 1200),
        label = "dawnBlue",
    )
    val showerAmount by animateFloatAsState(
        targetValue = if (state.weatherEvent == WeatherEventType.BRIEF_SHOWER) 1f else 0f,
        animationSpec = tween(durationMillis = 800),
        label = "showerAmount",
    )
    val stormAmount by animateFloatAsState(
        targetValue = if (state.weatherEvent == WeatherEventType.SEVERE_THUNDERSTORM) 1f else 0f,
        animationSpec = tween(durationMillis = 800),
        label = "stormAmount",
    )

    val infinite = rememberInfiniteTransition(label = "dioramaMotion")
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavePhase",
    )
    val surgePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "surgePhase",
    )
    // Seamless ping-pong frame index (0..14) for the 15-frame illustrated animated water loops
    val waterFramePos by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "waterFramePos",
    )
    val cloudDrift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 65000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "cloudDrift",
    )
    val birdCycle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 28000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "birdCycle",
    )
    val emberPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "emberPhase",
    )
    val rainPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "rainPhase",
    )
    val lightningCycle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "lightningCycle",
    )

    // Occasional unpredictable Easter eggs + unlocked Texas folklore creature rewards
    val latestLakeLevel by rememberUpdatedState(lakeLevel)
    val latestFlood by rememberUpdatedState(flood)
    val latestStorm by rememberUpdatedState(stormAmount)
    val latestNight by rememberUpdatedState(nightFactor)
    val latestUnlocked by rememberUpdatedState(state.unlockedCreatures)
    var activeEgg by remember { mutableStateOf<ActiveEasterEgg?>(null) }
    val eggProgress = remember { Animatable(0f) }

    // Immediate celebratory cameo whenever the user unlocks a new creature reward!
    LaunchedEffect(state.forcedEasterEggTriggerId) {
        val unlocked = state.forcedEasterEggCreature ?: return@LaunchedEffect
        if (state.forcedEasterEggTriggerId <= 0) return@LaunchedEffect
        val kind = when (unlocked) {
            UnlockableCreature.CHUPACABRA -> EasterEggKind.CHUPACABRA
            UnlockableCreature.JACKALOPE -> EasterEggKind.JACKALOPE
            UnlockableCreature.THUNDERBIRD -> EasterEggKind.THUNDERBIRD
            UnlockableCreature.BAT_COLONY -> EasterEggKind.BAT_COLONY
            UnlockableCreature.RATTLESNAKE -> EasterEggKind.RATTLESNAKE
            UnlockableCreature.MOUNTAIN_LION -> EasterEggKind.MOUNTAIN_LION
            UnlockableCreature.PARTY_BARGE -> EasterEggKind.PARTY_BARGE
        }
        val egg = ActiveEasterEgg(
            kind = kind,
            goingRight = Random.nextBoolean(),
            altitudeFrac = when (kind) {
                EasterEggKind.THUNDERBIRD -> 0.175f
                EasterEggKind.BAT_COLONY -> 0.21f
                EasterEggKind.CHUPACABRA -> 0.690f
                EasterEggKind.JACKALOPE -> 0.696f
                EasterEggKind.MOUNTAIN_LION -> 0.688f
                EasterEggKind.RATTLESNAKE -> 0.802f
                EasterEggKind.PARTY_BARGE -> 0.525f
                else -> 0.20f
            },
        )
        activeEgg = egg
        eggProgress.snapTo(0f)
        val duration = when (kind) {
            EasterEggKind.CHUPACABRA -> 5_800
            EasterEggKind.JACKALOPE -> 6_200
            EasterEggKind.MOUNTAIN_LION -> 7_400
            EasterEggKind.RATTLESNAKE -> 9_000
            EasterEggKind.THUNDERBIRD -> 9_200
            EasterEggKind.BAT_COLONY -> 11_500
            EasterEggKind.PARTY_BARGE -> 18_500
            else -> 8_000
        }
        eggProgress.animateTo(1f, animationSpec = tween(durationMillis = duration, easing = LinearEasing))
        if (activeEgg == egg) activeEgg = null
    }

    LaunchedEffect(Unit) {
        while (true) {
            // Shorter ambient interval (11–24s) so the world feels lively without getting crowded
            delay(Random.nextLong(11_000L, 24_000L))
            if (activeEgg != null) continue
            if (latestStorm > 0.35f && UnlockableCreature.THUNDERBIRD !in latestUnlocked) continue

            val candidates = buildList {
                if (latestStorm <= 0.35f) {
                    if (latestLakeLevel > 0.42f && latestFlood < 0.48f) {
                        add(EasterEggKind.BOAT_AND_SKIER)
                        add(EasterEggKind.BOAT_AND_SKIER)
                        add(EasterEggKind.BOAT_AND_SKIER)
                        if (UnlockableCreature.PARTY_BARGE in latestUnlocked) {
                            add(EasterEggKind.PARTY_BARGE)
                            add(EasterEggKind.PARTY_BARGE)
                        }
                    }
                    // Keep UFO & high-altitude jet frequent even when all 7 rewards are unlocked
                    add(EasterEggKind.HIGH_PLANE)
                    add(EasterEggKind.HIGH_PLANE)
                    add(EasterEggKind.HIGH_PLANE)
                    add(EasterEggKind.UFO)
                    add(EasterEggKind.UFO)
                    add(EasterEggKind.UFO)
                    if (UnlockableCreature.CHUPACABRA in latestUnlocked) {
                        add(EasterEggKind.CHUPACABRA)
                    }
                    if (UnlockableCreature.JACKALOPE in latestUnlocked) {
                        add(EasterEggKind.JACKALOPE)
                    }
                    if (UnlockableCreature.RATTLESNAKE in latestUnlocked) {
                        add(EasterEggKind.RATTLESNAKE)
                    }
                    if (UnlockableCreature.MOUNTAIN_LION in latestUnlocked) {
                        add(EasterEggKind.MOUNTAIN_LION)
                    }
                    if (UnlockableCreature.BAT_COLONY in latestUnlocked) {
                        add(EasterEggKind.BAT_COLONY)
                        if (latestNight > 0.25f) {
                            add(EasterEggKind.BAT_COLONY)
                        }
                    }
                }
                if (UnlockableCreature.THUNDERBIRD in latestUnlocked) {
                    add(EasterEggKind.THUNDERBIRD)
                }
            }
            if (candidates.isEmpty()) continue
            val chosen = candidates[Random.nextInt(candidates.size)]
            val egg = ActiveEasterEgg(
                kind = chosen,
                goingRight = Random.nextBoolean(),
                altitudeFrac = when (chosen) {
                    EasterEggKind.HIGH_PLANE -> Random.nextFloat() * 0.055f + 0.09f
                    EasterEggKind.UFO -> Random.nextFloat() * 0.065f + 0.145f
                    EasterEggKind.BOAT_AND_SKIER -> 0.535f
                    EasterEggKind.PARTY_BARGE -> 0.525f
                    EasterEggKind.THUNDERBIRD -> Random.nextFloat() * 0.07f + 0.14f
                    EasterEggKind.BAT_COLONY -> Random.nextFloat() * 0.07f + 0.16f
                    EasterEggKind.CHUPACABRA -> 0.690f
                    EasterEggKind.JACKALOPE -> 0.696f
                    EasterEggKind.MOUNTAIN_LION -> 0.688f
                    EasterEggKind.RATTLESNAKE -> 0.802f
                },
            )
            activeEgg = egg
            eggProgress.snapTo(0f)
            val duration = when (chosen) {
                EasterEggKind.BOAT_AND_SKIER -> 14_000
                EasterEggKind.PARTY_BARGE -> 18_500
                EasterEggKind.HIGH_PLANE -> 14_000
                EasterEggKind.UFO -> 5_600
                EasterEggKind.CHUPACABRA -> 5_800
                EasterEggKind.JACKALOPE -> 6_200
                EasterEggKind.MOUNTAIN_LION -> 7_400
                EasterEggKind.RATTLESNAKE -> 9_000
                EasterEggKind.THUNDERBIRD -> 9_200
                EasterEggKind.BAT_COLONY -> 11_500
            }
            eggProgress.animateTo(1f, animationSpec = tween(durationMillis = duration, easing = LinearEasing))
            if (activeEgg == egg) activeEgg = null
        }
    }

    // Lazy on-demand loading for storm water & Easter egg sprites (~15 MB RAM saved when idle!)
    val stormWaterFrames: List<ImageBitmap> = if (flood > 0.01f || stormAmount > 0.01f) {
        listOf(
            ImageBitmap.imageResource(id = R.drawable.water_storm_00),
            ImageBitmap.imageResource(id = R.drawable.water_storm_01),
            ImageBitmap.imageResource(id = R.drawable.water_storm_02),
            ImageBitmap.imageResource(id = R.drawable.water_storm_03),
            ImageBitmap.imageResource(id = R.drawable.water_storm_04),
            ImageBitmap.imageResource(id = R.drawable.water_storm_05),
            ImageBitmap.imageResource(id = R.drawable.water_storm_06),
            ImageBitmap.imageResource(id = R.drawable.water_storm_07),
            ImageBitmap.imageResource(id = R.drawable.water_storm_08),
            ImageBitmap.imageResource(id = R.drawable.water_storm_09),
            ImageBitmap.imageResource(id = R.drawable.water_storm_10),
            ImageBitmap.imageResource(id = R.drawable.water_storm_11),
            ImageBitmap.imageResource(id = R.drawable.water_storm_12),
            ImageBitmap.imageResource(id = R.drawable.water_storm_13),
            ImageBitmap.imageResource(id = R.drawable.water_storm_14),
        )
    } else {
        emptyList()
    }
    val skiBoatImg: ImageBitmap? = if (activeEgg?.kind == EasterEggKind.BOAT_AND_SKIER) {
        ImageBitmap.imageResource(id = R.drawable.sprite_ski_boat)
    } else {
        null
    }
    val ufoImg: ImageBitmap? = if (activeEgg?.kind == EasterEggKind.UFO) {
        ImageBitmap.imageResource(id = R.drawable.sprite_ufo)
    } else {
        null
    }
    val batSwarmFrames: List<ImageBitmap> = if (activeEgg?.kind == EasterEggKind.BAT_COLONY) {
        listOf(
            ImageBitmap.imageResource(id = R.drawable.anim_bats_0),
            ImageBitmap.imageResource(id = R.drawable.anim_bats_1),
            ImageBitmap.imageResource(id = R.drawable.anim_bats_2),
            ImageBitmap.imageResource(id = R.drawable.anim_bats_3),
            ImageBitmap.imageResource(id = R.drawable.anim_bats_4),
            ImageBitmap.imageResource(id = R.drawable.anim_bats_5),
            ImageBitmap.imageResource(id = R.drawable.anim_bats_6),
            ImageBitmap.imageResource(id = R.drawable.anim_bats_7),
            ImageBitmap.imageResource(id = R.drawable.anim_bats_8),
            ImageBitmap.imageResource(id = R.drawable.anim_bats_9),
        )
    } else {
        emptyList()
    }
    val chupaFrames: List<ImageBitmap> = if (activeEgg?.kind == EasterEggKind.CHUPACABRA) {
        listOf(
            ImageBitmap.imageResource(id = R.drawable.anim_chupa_0),
            ImageBitmap.imageResource(id = R.drawable.anim_chupa_1),
            ImageBitmap.imageResource(id = R.drawable.anim_chupa_2),
            ImageBitmap.imageResource(id = R.drawable.anim_chupa_3),
            ImageBitmap.imageResource(id = R.drawable.anim_chupa_4),
            ImageBitmap.imageResource(id = R.drawable.anim_chupa_5),
            ImageBitmap.imageResource(id = R.drawable.anim_chupa_6),
            ImageBitmap.imageResource(id = R.drawable.anim_chupa_7),
        )
    } else {
        emptyList()
    }
    val jackalopeFrames: List<ImageBitmap> = if (activeEgg?.kind == EasterEggKind.JACKALOPE) {
        listOf(
            ImageBitmap.imageResource(id = R.drawable.anim_jack_0),
            ImageBitmap.imageResource(id = R.drawable.anim_jack_1),
            ImageBitmap.imageResource(id = R.drawable.anim_jack_2),
            ImageBitmap.imageResource(id = R.drawable.anim_jack_3),
            ImageBitmap.imageResource(id = R.drawable.anim_jack_4),
            ImageBitmap.imageResource(id = R.drawable.anim_jack_5),
            ImageBitmap.imageResource(id = R.drawable.anim_jack_6),
            ImageBitmap.imageResource(id = R.drawable.anim_jack_7),
        )
    } else {
        emptyList()
    }
    val thunderbirdFrames: List<ImageBitmap> = if (activeEgg?.kind == EasterEggKind.THUNDERBIRD) {
        listOf(
            ImageBitmap.imageResource(id = R.drawable.anim_tbird_0),
            ImageBitmap.imageResource(id = R.drawable.anim_tbird_1),
            ImageBitmap.imageResource(id = R.drawable.anim_tbird_2),
            ImageBitmap.imageResource(id = R.drawable.anim_tbird_3),
            ImageBitmap.imageResource(id = R.drawable.anim_tbird_4),
            ImageBitmap.imageResource(id = R.drawable.anim_tbird_5),
            ImageBitmap.imageResource(id = R.drawable.anim_tbird_6),
            ImageBitmap.imageResource(id = R.drawable.anim_tbird_7),
        )
    } else {
        emptyList()
    }
    val snakeFrames: List<ImageBitmap> = if (activeEgg?.kind == EasterEggKind.RATTLESNAKE) {
        listOf(
            ImageBitmap.imageResource(id = R.drawable.anim_snake_0),
            ImageBitmap.imageResource(id = R.drawable.anim_snake_1),
            ImageBitmap.imageResource(id = R.drawable.anim_snake_2),
            ImageBitmap.imageResource(id = R.drawable.anim_snake_3),
            ImageBitmap.imageResource(id = R.drawable.anim_snake_4),
            ImageBitmap.imageResource(id = R.drawable.anim_snake_5),
            ImageBitmap.imageResource(id = R.drawable.anim_snake_6),
            ImageBitmap.imageResource(id = R.drawable.anim_snake_7),
        )
    } else {
        emptyList()
    }
    val lionFrames: List<ImageBitmap> = if (activeEgg?.kind == EasterEggKind.MOUNTAIN_LION) {
        listOf(
            ImageBitmap.imageResource(id = R.drawable.anim_lion_0),
            ImageBitmap.imageResource(id = R.drawable.anim_lion_1),
            ImageBitmap.imageResource(id = R.drawable.anim_lion_2),
            ImageBitmap.imageResource(id = R.drawable.anim_lion_3),
            ImageBitmap.imageResource(id = R.drawable.anim_lion_4),
            ImageBitmap.imageResource(id = R.drawable.anim_lion_5),
            ImageBitmap.imageResource(id = R.drawable.anim_lion_6),
            ImageBitmap.imageResource(id = R.drawable.anim_lion_7),
        )
    } else {
        emptyList()
    }
    val partyBargeDayImg: ImageBitmap? = if (activeEgg?.kind == EasterEggKind.PARTY_BARGE) {
        ImageBitmap.imageResource(id = R.drawable.sprite_party_barge_day)
    } else {
        null
    }
    val partyBargeNightImg: ImageBitmap? = if (activeEgg?.kind == EasterEggKind.PARTY_BARGE) {
        ImageBitmap.imageResource(id = R.drawable.sprite_party_barge_night)
    } else {
        null
    }

    val lightningFlash = if (stormAmount > 0.35f) {
        when {
            lightningCycle in 0.14f..0.18f -> 1f
            lightningCycle in 0.21f..0.24f -> 0.72f
            lightningCycle in 0.68f..0.72f -> 0.88f
            else -> 0f
        }
    } else {
        0f
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        val drought = (1f - health).coerceIn(0f, 1f)
        val sunriseWeight = ((0.28f - sunProgress) / 0.28f).coerceIn(0f, 1f) * (1f - nightFactor)
        val sunsetWeight = ((sunProgress - 0.68f) / 0.32f).coerceIn(0f, 1f) * (1f - nightFactor)
        val goldenLight = maxOf(sunriseWeight, sunsetWeight)

        // Astronomical sun & moon arcs
        val sunArcX = w * (0.08f + 0.84f * sunProgress)
        val sunArcY = h * (0.375f - 0.245f * sin(sunProgress * PI.toFloat()))
        val moonArcX = w * (0.10f + 0.80f * moonProgress)
        val moonArcY = h * (0.365f - 0.235f * sin(moonProgress * PI.toFloat()))
        val lightDirX = if (nightFactor < 0.6f) ((sunArcX / w) - 0.5f) * 2f else ((moonArcX / w) - 0.5f) * 2f

        // Compute GPU color grading filters:
        // 1) foliageFilter: shifts green grass & trees for Winter, Deep Summer sepia, & Drought + 24h lighting
        // 2) earthFilter: pure 24h lighting + storm/drought warmth for limestone basin & deer
        val foliageDryness = computeFoliageDryness(state.season, drought, desert)
        val foliageFilter = buildAtmosphereColorFilter(
            foliageDryness = foliageDryness,
            sunriseWeight = sunriseWeight,
            sunsetWeight = sunsetWeight,
            nightFactor = nightFactor,
            stormAmount = stormAmount,
            showerAmount = showerAmount,
            fireIntensity = fireIntensity,
            lightningFlash = lightningFlash,
        )
        val neutralFilter = buildAtmosphereColorFilter(
            foliageDryness = 0f,
            sunriseWeight = sunriseWeight,
            sunsetWeight = sunsetWeight,
            nightFactor = nightFactor,
            stormAmount = stormAmount,
            showerAmount = showerAmount,
            fireIntensity = fireIntensity,
            lightningFlash = lightningFlash,
        )

        // =========================================================================
        // LAYER 0: LIVE 24-HOUR ANIMATED SKY (Sun/Moon Arcs, Stars, Clouds, Eggs)
        // =========================================================================
        val skyHorizonColor = drawLiveSky(
            w = w,
            h = h,
            sunArcX = sunArcX,
            sunArcY = sunArcY,
            moonArcX = moonArcX,
            moonArcY = moonArcY,
            state = state,
            sunriseWeight = sunriseWeight,
            sunsetWeight = sunsetWeight,
            nightFactor = nightFactor,
            duskBlue = duskBlue,
            dawnBlue = dawnBlue,
            drought = drought,
            fireIntensity = fireIntensity,
            showerAmount = showerAmount,
            stormAmount = stormAmount,
            lightningFlash = lightningFlash,
            cloudDrift = cloudDrift,
            birdCycle = birdCycle,
            wavePhase = wavePhase,
            activeEgg = activeEgg,
            eggProgress = eggProgress.value,
            ufoImg = ufoImg,
            thunderbirdFrames = thunderbirdFrames,
            batSwarmFrames = batSwarmFrames,
            ufoFilter = neutralFilter,
        )

        // Distant ridge wildfire glow, flickering flames & rising smoke behind Enchanted Rock ridges
        if (fireIntensity > 0.08f) {
            drawDistantWildfireGlowAndSmoke(w, h, fireIntensity, emberPhase, wavePhase)
        }

        // =========================================================================
        // LAYER 1: ILLUSTRATED ENCHANTED ROCK & FAR TREELINE (Anchored y=29.2%..45.2%)
        // =========================================================================
        val horizonTopY = (h * 0.292f).roundToInt()
        val horizonH = (h * 0.160f).roundToInt()
        drawImage(
            image = horizonImg,
            dstOffset = IntOffset(0, horizonTopY),
            dstSize = IntSize(w.roundToInt(), horizonH),
            colorFilter = foliageFilter,
        )

        // =========================================================================
        // LAYER 2: DRY TERRACED LIMESTONE BASIN + LIVE ANIMATED LAKE TRAVIS WATER
        // =========================================================================
        val basinTopY = (h * 0.442f).roundToInt()
        val basinH = (h * 0.258f).roundToInt()
        // Drawn underneath: exposed terraced limestone ledges revealed automatically as lake drops!
        drawImage(
            image = basinImg,
            dstOffset = IntOffset(0, basinTopY),
            dstSize = IntSize(w.roundToInt(), basinH),
            colorFilter = neutralFilter,
        )

        // Live animated Lake Travis water on top of the limestone basin:
        // At lakeLevel >= 0.98f -> covers 100% of the basin (zero exposed limestone!).
        // As lakeLevel drops -> recedes smoothly inward/downward to reveal the illustrated limestone terraces!
        drawLiveLakeTravisWater(
            w = w,
            h = h,
            coveTopY = h * 0.446f,
            coveBottomY = h * 0.680f,
            lakeLevel = lakeLevel,
            flood = flood,
            drought = drought,
            skyHorizonColor = skyHorizonColor,
            sunArcX = sunArcX,
            moonArcX = moonArcX,
            isMoonUp = state.isMoonUp,
            nightFactor = nightFactor,
            goldenLight = goldenLight,
            showerAmount = showerAmount,
            stormAmount = stormAmount,
            lightningFlash = lightningFlash,
            wavePhase = wavePhase,
            surgePhase = surgePhase,
            rainPhase = rainPhase,
            waterFramePos = waterFramePos,
            calmWaterFrames = calmWaterFrames,
            stormWaterFrames = stormWaterFrames,
            activeEgg = activeEgg,
            eggProgress = eggProgress.value,
            skiBoatImg = skiBoatImg,
            partyBargeDayImg = partyBargeDayImg,
            partyBargeNightImg = partyBargeNightImg,
            waterFilter = neutralFilter,
        )

        // =========================================================================
        // LAYER 3: ILLUSTRATED FOREGROUND MEADOW, BOULDERS & WINDING SANDY TRAIL
        // =========================================================================
        val fgTopY = (h * 0.580f).roundToInt()
        val fgH = (h - fgTopY).roundToInt()
        drawImage(
            image = foregroundImg,
            dstOffset = IntOffset(0, fgTopY),
            dstSize = IntSize(w.roundToInt(), fgH),
            colorFilter = foliageFilter,
        )

        // Subtle reflective rain puddles on the sandy dirt trail when raining
        val puddleAlpha = maxOf(showerAmount * 0.42f, stormAmount * 0.68f)
        if (puddleAlpha > 0.08f) {
            val puddles = listOf(
                Triple(0.51f, 0.685f, 16f),
                Triple(0.45f, 0.745f, 22f),
                Triple(0.52f, 0.805f, 20f),
            )
            for ((px, py, pr) in puddles) {
                drawOval(
                    color = Color(0xFFA7C2D9).copy(alpha = puddleAlpha * 0.52f),
                    topLeft = Offset(w * px - pr, h * py - pr * 0.28f),
                    size = Size(pr * 2f, pr * 0.56f),
                )
            }
        }

        // =========================================================================
        // LAYER 4: CUTOUT SPRITES (Swaying Live Oaks, Seasonal Wildflowers, Deer)
        // =========================================================================
        val windStrength = 0.65f + stormAmount * 2.2f + showerAmount * 0.65f
        val leftOakSwayDeg = sin(wavePhase * 0.85f) * 1.15f * windStrength
        val rightOakSwayDeg = sin(wavePhase * 0.85f + 1.3f) * 1.05f * windStrength

        // Left Texas Live Oak anchored on left bank
        val leftOakW = (w * 0.49f).roundToInt()
        val leftOakH = (leftOakW * (oakLeftImg.height.toFloat() / oakLeftImg.width)).roundToInt()
        val leftOakX = (-w * 0.06f).roundToInt()
        val leftOakY = (h * 0.525f).roundToInt()
        // Live sun-angle ground shadow under left Live Oak
        drawOval(
            color = Color.Black.copy(alpha = 0.28f * (1f - nightFactor * 0.45f)),
            topLeft = Offset(leftOakX + leftOakW * 0.14f - lightDirX * 18f, leftOakY + leftOakH * 0.86f),
            size = Size(leftOakW * 0.72f, leftOakH * 0.14f),
        )
        rotate(
            degrees = leftOakSwayDeg,
            pivot = Offset(leftOakX + leftOakW * 0.48f, leftOakY + leftOakH * 0.90f),
        ) {
            drawImage(
                image = oakLeftImg,
                dstOffset = IntOffset(leftOakX, leftOakY),
                dstSize = IntSize(leftOakW, leftOakH),
                colorFilter = foliageFilter,
            )
        }

        // Right Texas Live Oak anchored on right bank
        val rightOakW = (w * 0.47f).roundToInt()
        val rightOakH = (rightOakW * (oakRightImg.height.toFloat() / oakRightImg.width)).roundToInt()
        val rightOakX = (w * 0.59f).roundToInt()
        val rightOakY = (h * 0.545f).roundToInt()
        drawOval(
            color = Color.Black.copy(alpha = 0.28f * (1f - nightFactor * 0.45f)),
            topLeft = Offset(rightOakX + rightOakW * 0.18f - lightDirX * 18f, rightOakY + rightOakH * 0.85f),
            size = Size(rightOakW * 0.70f, rightOakH * 0.14f),
        )
        rotate(
            degrees = rightOakSwayDeg,
            pivot = Offset(rightOakX + rightOakW * 0.62f, rightOakY + rightOakH * 0.90f),
        ) {
            drawImage(
                image = oakRightImg,
                dstOffset = IntOffset(rightOakX, rightOakY),
                dstSize = IntSize(rightOakW, rightOakH),
                colorFilter = foliageFilter,
            )
        }

        // Seasonal Texas Wildflowers (Spring Bluebonnets / Late Summer & Fall Lantana)
        if (health > 0.36f && desert < 0.45f && activeFlowerImg != null) {
            val bloomAlpha = ((health - 0.36f) / 0.50f).coerceIn(0f, 1f)
            val flowerSprite = activeFlowerImg
            run {
                val spots = listOf(
                    Triple(0.05f, 0.725f, 0.16f),
                    Triple(0.18f, 0.768f, 0.14f),
                    Triple(0.74f, 0.735f, 0.15f),
                    Triple(0.83f, 0.775f, 0.16f),
                )
                for ((idx, spot) in spots.withIndex()) {
                    val (fx, fy, fwFrac) = spot
                    val fw = (w * fwFrac).roundToInt()
                    val fh = (fw * (flowerSprite.height.toFloat() / flowerSprite.width)).roundToInt()
                    val sway = sin(wavePhase * 1.1f + idx * 1.5f) * 1.6f * windStrength
                    rotate(
                        degrees = sway,
                        pivot = Offset(w * fx + fw * 0.5f, h * fy + fh * 0.92f),
                    ) {
                        drawImage(
                            image = flowerSprite,
                            dstOffset = IntOffset((w * fx).roundToInt(), (h * fy).roundToInt()),
                            dstSize = IntSize(fw, fh),
                            alpha = bloomAlpha,
                            colorFilter = neutralFilter,
                        )
                    }
                }
            }
        }

        // Foreground Unlockable Cryptids scurrying/hopping BEHIND the deer along the upper trail & meadow!
        if (activeEgg?.kind == EasterEggKind.CHUPACABRA) {
            drawForegroundCreatureLoop(
                w = w,
                h = h,
                egg = activeEgg!!,
                progress = eggProgress.value,
                frames = chupaFrames,
                widthFrac = 0.21f,
                cycleSpeed = 7.5f,
                hopHeightPx = 0f,
                nightFactor = nightFactor,
                filter = neutralFilter,
            )
        } else if (activeEgg?.kind == EasterEggKind.JACKALOPE) {
            drawForegroundCreatureLoop(
                w = w,
                h = h,
                egg = activeEgg!!,
                progress = eggProgress.value,
                frames = jackalopeFrames,
                widthFrac = 0.18f,
                cycleSpeed = 6.5f,
                hopHeightPx = 9f,
                nightFactor = nightFactor,
                filter = neutralFilter,
            )
        } else if (activeEgg?.kind == EasterEggKind.MOUNTAIN_LION) {
            // Mountain Lion prowls behind the deer along the upper Hill Country trail
            drawForegroundCreatureLoop(
                w = w,
                h = h,
                egg = activeEgg!!,
                progress = eggProgress.value,
                frames = lionFrames,
                widthFrac = 0.25f,
                cycleSpeed = 5.5f,
                hopHeightPx = 0f,
                nightFactor = nightFactor,
                filter = neutralFilter,
            )
        }

        // White-Tailed Buck & Fawn — transitions cleanly across 3 health stages as drought worsens!
        val deerW = (w * 0.32f).roundToInt()
        val deerH = (deerW * (activeDeerImg.height.toFloat() / activeDeerImg.width)).roundToInt()
        val deerX = (w * 0.35f).roundToInt()
        val deerY = (h * 0.678f).roundToInt()
        // Live sun-angle ground shadows under buck & fawn hooves
        val shadowShiftX = -lightDirX * 14f
        drawOval(
            color = Color.Black.copy(alpha = 0.28f * (1f - nightFactor * 0.45f)),
            topLeft = Offset(deerX + deerW * 0.04f + shadowShiftX, deerY + deerH * 0.87f),
            size = Size(deerW * 0.52f, deerH * 0.10f),
        )
        drawOval(
            color = Color.Black.copy(alpha = 0.26f * (1f - nightFactor * 0.45f)),
            topLeft = Offset(deerX + deerW * 0.62f + shadowShiftX, deerY + deerH * 0.88f),
            size = Size(deerW * 0.34f, deerH * 0.09f),
        )
        drawImage(
            image = activeDeerImg,
            dstOffset = IntOffset(deerX, deerY),
            dstSize = IntSize(deerW, deerH),
            colorFilter = neutralFilter,
        )

        // Western Diamondback Rattlesnake slithers in the FOREGROUND in front of and below the deer (flat on ground -> no shadow!)
        if (activeEgg?.kind == EasterEggKind.RATTLESNAKE) {
            drawForegroundCreatureLoop(
                w = w,
                h = h,
                egg = activeEgg!!,
                progress = eggProgress.value,
                frames = snakeFrames,
                widthFrac = 0.24f,
                cycleSpeed = 5.5f,
                hopHeightPx = 0f,
                nightFactor = nightFactor,
                filter = neutralFilter,
                drawShadow = false,
                slitherWiggle = true,
            )
        }

        // =========================================================================
        // LAYER 5: FOREGROUND BRUSH FLAMES (EXTREME FIRE), EMBERS, FIREFLIES & WEATHER
        // =========================================================================
        if (fireIntensity > 0.62f) {
            drawForegroundBrushFlames(w, h, fireIntensity, wavePhase, emberPhase)
        }
        if (fireIntensity > 0.10f) {
            drawWildfireEmbers(w, h, fireIntensity, emberPhase)
        }
        if (nightFactor > 0.35f && stormAmount < 0.35f && fireIntensity < 0.35f) {
            drawNightFireflies(w, h, nightFactor, wavePhase, emberPhase)
        }
        if (showerAmount > 0.02f) {
            drawGentleShower(w, h, showerAmount, rainPhase)
        }
        if (stormAmount > 0.02f) {
            drawSevereThunderstorm(w, h, stormAmount, rainPhase, lightningFlash, lightningCycle)
        }
    }
}

/**
 * Computes how strongly green Texas foliage (meadow grass, far treeline, Live Oaks)
 * should shift toward natural dormant golden-brown / sepia based on season & drought.
 */
private fun computeFoliageDryness(
    season: TexasSeason,
    drought: Float,
    desert: Float,
): Float {
    val seasonalBase = when (season) {
        TexasSeason.SPRING -> 0.0f
        TexasSeason.EARLY_SUMMER -> 0.08f
        TexasSeason.DEEP_SUMMER -> 0.46f      // hot summer sepia shift
        TexasSeason.LATE_SUMMER_FALL -> 0.28f
        TexasSeason.WINTER -> 0.72f           // natural Texas winter browning
    }
    val droughtPush = (drought * 0.85f + desert * 0.25f).coerceIn(0f, 0.96f)
    return maxOf(seasonalBase, droughtPush).coerceIn(0f, 0.96f)
}

/**
 * Builds a single GPU ColorMatrix combining:
 * 1) Selective foliage green -> golden-brown/sepia shift (for Winter, Deep Summer, Drought)
 * 2) Smooth 24-hour astronomical lighting (Sunrise, Noon, Sunset, Starry Night)
 * 3) Active weather lighting (Shower overcast, Severe Thunderstorm darkening, Lightning flash)
 */
private fun buildAtmosphereColorFilter(
    foliageDryness: Float,
    sunriseWeight: Float,
    sunsetWeight: Float,
    nightFactor: Float,
    stormAmount: Float,
    showerAmount: Float,
    fireIntensity: Float,
    lightningFlash: Float,
): ColorFilter {
    val d = foliageDryness.coerceIn(0f, 1f)

    // Foliage green -> golden-brown/tan shift (leaves neutral gray rocks & sandy trail natural!)
    val rFromR = 1f - 0.14f * d
    val rFromG = 0.34f * d
    val gFromR = 0.18f * d
    val gFromG = 1f - 0.32f * d
    val bFromR = 0.08f * d
    val bFromG = 0.06f * d
    val bFromB = 1f - 0.32f * d

    // Overall atmospheric RGB multipliers for time-of-day & weather
    var mr = 1f
    var mg = 1f
    var mb = 1f

    if (sunriseWeight > 0.01f) {
        mr = lerpFloat(mr, 1.07f, sunriseWeight * 0.70f)
        mg = lerpFloat(mg, 0.96f, sunriseWeight * 0.65f)
        mb = lerpFloat(mb, 0.90f, sunriseWeight * 0.65f)
    }
    if (sunsetWeight > 0.01f) {
        mr = lerpFloat(mr, 1.14f, sunsetWeight * 0.82f)
        mg = lerpFloat(mg, 0.82f, sunsetWeight * 0.82f)
        mb = lerpFloat(mb, 0.74f, sunsetWeight * 0.82f)
    }
    if (nightFactor > 0.01f) {
        mr = lerpFloat(mr, 0.34f, nightFactor)
        mg = lerpFloat(mg, 0.45f, nightFactor)
        mb = lerpFloat(mb, 0.68f, nightFactor)
    }
    if (fireIntensity > 0.10f) {
        mr = lerpFloat(mr, mr * 1.12f, fireIntensity * 0.55f)
        mg = lerpFloat(mg, mg * 0.92f, fireIntensity * 0.55f)
        mb = lerpFloat(mb, mb * 0.78f, fireIntensity * 0.60f)
    }
    if (showerAmount > 0.02f) {
        mr = lerpFloat(mr, mr * 0.82f, showerAmount * 0.65f)
        mg = lerpFloat(mg, mg * 0.86f, showerAmount * 0.65f)
        mb = lerpFloat(mb, mb * 0.92f, showerAmount * 0.60f)
    }
    if (stormAmount > 0.02f) {
        mr = lerpFloat(mr, mr * 0.52f, stormAmount * 0.85f)
        mg = lerpFloat(mg, mg * 0.58f, stormAmount * 0.85f)
        mb = lerpFloat(mb, mb * 0.68f, stormAmount * 0.80f)
    }
    if (lightningFlash > 0.02f) {
        mr = lerpFloat(mr, 1.15f, lightningFlash * 0.55f)
        mg = lerpFloat(mg, 1.18f, lightningFlash * 0.55f)
        mb = lerpFloat(mb, 1.25f, lightningFlash * 0.55f)
    }

    val matrix = ColorMatrix(
        floatArrayOf(
            rFromR * mr, rFromG * mr, 0f, 0f, 0f,
            gFromR * mg, gFromG * mg, 0f, 0f, 0f,
            bFromR * mb, bFromG * mb, bFromB * mb, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
    return ColorFilter.colorMatrix(matrix)
}

private fun lerpFloat(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

private fun DrawScope.drawLiveSky(
    w: Float,
    h: Float,
    sunArcX: Float,
    sunArcY: Float,
    moonArcX: Float,
    moonArcY: Float,
    state: EcosystemState,
    sunriseWeight: Float,
    sunsetWeight: Float,
    nightFactor: Float,
    duskBlue: Float,
    dawnBlue: Float,
    drought: Float,
    fireIntensity: Float,
    showerAmount: Float,
    stormAmount: Float,
    lightningFlash: Float,
    cloudDrift: Float,
    birdCycle: Float,
    wavePhase: Float,
    activeEgg: ActiveEasterEgg?,
    eggProgress: Float,
    ufoImg: ImageBitmap?,
    thunderbirdFrames: List<ImageBitmap>,
    batSwarmFrames: List<ImageBitmap>,
    ufoFilter: ColorFilter,
): Color {
    val skyBottomY = h * 0.46f

    var topColor = Color(0xFF2B76C4)
    var midColor = Color(0xFF6BB1E8)
    var horizonColor = Color(0xFFCDE9FA)

    if (sunriseWeight > 0.01f) {
        topColor = lerp(topColor, Color(0xFF3367A8), sunriseWeight * 0.85f)
        midColor = lerp(midColor, Color(0xFF9FB8DC), sunriseWeight * 0.70f)
        horizonColor = lerp(horizonColor, Color(0xFFFFC29E), sunriseWeight * 0.90f)
    }
    if (sunsetWeight > 0.01f) {
        topColor = lerp(topColor, Color(0xFF3B3670), sunsetWeight * 0.92f)
        midColor = lerp(midColor, Color(0xFFD96F8C), sunsetWeight * 0.88f)
        horizonColor = lerp(horizonColor, Color(0xFFFFAE63), sunsetWeight * 0.95f)
    }
    val twilight = maxOf(duskBlue, dawnBlue)
    if (twilight > 0.01f) {
        topColor = lerp(topColor, Color(0xFF152548), twilight * 0.85f)
        midColor = lerp(midColor, Color(0xFF2E4D7C), twilight * 0.78f)
        horizonColor = lerp(horizonColor, Color(0xFF6C88AE), twilight * 0.72f)
    }
    if (nightFactor > 0.01f) {
        topColor = lerp(topColor, Color(0xFF060E20), nightFactor)
        midColor = lerp(midColor, Color(0xFF10203E), nightFactor)
        horizonColor = lerp(horizonColor, Color(0xFF1F3860), nightFactor)
    }

    val haze = (drought * 0.42f + fireIntensity * 0.58f).coerceIn(0f, 1f) * (1f - nightFactor * 0.65f)
    if (haze > 0.05f) {
        topColor = lerp(topColor, Color(0xFF7B6656), haze * 0.55f)
        midColor = lerp(midColor, Color(0xFFC59668), haze * 0.65f)
        horizonColor = lerp(horizonColor, Color(0xFFE7B87D), haze * 0.75f)
    }
    if (showerAmount > 0.02f) {
        topColor = lerp(topColor, Color(0xFF475C70), showerAmount * 0.65f)
        midColor = lerp(midColor, Color(0xFF71879A), showerAmount * 0.60f)
        horizonColor = lerp(horizonColor, Color(0xFF9EB1BE), showerAmount * 0.55f)
    }
    if (stormAmount > 0.02f) {
        topColor = lerp(topColor, Color(0xFF171E2C), stormAmount * 0.92f)
        midColor = lerp(midColor, Color(0xFF2A3548), stormAmount * 0.90f)
        horizonColor = lerp(horizonColor, Color(0xFF4A586B), stormAmount * 0.85f)
    }
    if (lightningFlash > 0f) {
        topColor = lerp(topColor, Color(0xFFAEBBD4), lightningFlash * 0.35f)
        midColor = lerp(midColor, Color(0xFFD5E2F5), lightningFlash * 0.45f)
    }

    drawRect(
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to topColor,
                0.52f to midColor,
                1.0f to horizonColor,
            ),
            startY = 0f,
            endY = skyBottomY,
        ),
        topLeft = Offset.Zero,
        size = Size(w, skyBottomY),
    )

    // Starry Night: Milky Way glow & twinkling stars
    val starVis = (nightFactor * (1f - stormAmount * 0.92f) * (1f - showerAmount * 0.65f)).coerceIn(0f, 1f)
    if (starVis > 0.05f) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF4A6FA5).copy(alpha = 0.16f * starVis), Color.Transparent),
                center = Offset(w * 0.42f, h * 0.17f),
                radius = w * 0.45f,
            ),
            radius = w * 0.45f,
            center = Offset(w * 0.42f, h * 0.17f),
        )
        for (i in 0 until 82) {
            val sx = ((i * 173 + 37) % 1000) / 1000f * w
            val sy = ((i * 293 + 53) % 1000) / 1000f * (h * 0.35f)
            val twinkle = 0.45f + 0.55f * sin(wavePhase * 1.8f + i * 1.37f)
            val alpha = (starVis * twinkle).coerceIn(0f, 0.95f)
            val r = if (i % 9 == 0) 2.2f else if (i % 3 == 0) 1.5f else 1.0f
            drawCircle(
                color = if (i % 7 == 0) Color(0xFFCDE5FF).copy(alpha = alpha) else Color(0xFFFFF8E8).copy(alpha = alpha),
                radius = r,
                center = Offset(sx, sy),
            )
            if (i % 14 == 0 && alpha > 0.5f) {
                val ray = r * 3.8f
                drawLine(Color.White.copy(alpha = alpha * 0.7f), Offset(sx - ray, sy), Offset(sx + ray, sy), strokeWidth = 0.9f)
                drawLine(Color.White.copy(alpha = alpha * 0.7f), Offset(sx, sy - ray), Offset(sx, sy + ray), strokeWidth = 0.9f)
            }
        }
    }

    // Real-Arc Sun with atmospheric halo & warm low-angle sunbeams
    val sunVis = ((1f - nightFactor * 1.15f) * (1f - stormAmount * 0.85f) * (1f - showerAmount * 0.45f)).coerceIn(0f, 1f)
    if (sunVis > 0.04f) {
        val sunCore = lerp(Color(0xFFFFFBE2), Color(0xFFFFC978), maxOf(sunriseWeight, sunsetWeight))
        val sunHalo = lerp(Color(0xFFFFE7A0), Color(0xFFFF9A56), maxOf(sunriseWeight, sunsetWeight))
        val rayAlpha = (sunVis * (0.12f + 0.16f * maxOf(sunriseWeight, sunsetWeight) + fireIntensity * 0.08f)).coerceIn(0f, 0.30f)
        for (i in 0 until 7) {
            val angle = (-0.85f + i * 0.28f) + PI.toFloat() * 0.5f
            val rayLen = w * (0.42f + (i % 2) * 0.14f)
            val spread = 0.06f
            val rayPath = Path().apply {
                moveTo(sunArcX, sunArcY)
                lineTo(sunArcX + cos(angle - spread) * rayLen, sunArcY + sin(angle - spread) * rayLen)
                lineTo(sunArcX + cos(angle + spread) * rayLen, sunArcY + sin(angle + spread) * rayLen)
                close()
            }
            drawPath(
                path = rayPath,
                brush = Brush.radialGradient(
                    colors = listOf(sunHalo.copy(alpha = rayAlpha), Color.Transparent),
                    center = Offset(sunArcX, sunArcY),
                    radius = rayLen,
                ),
            )
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(sunCore.copy(alpha = 0.60f * sunVis), sunHalo.copy(alpha = 0.22f * sunVis), Color.Transparent),
                center = Offset(sunArcX, sunArcY),
                radius = w * 0.22f,
            ),
            radius = w * 0.22f,
            center = Offset(sunArcX, sunArcY),
        )
        drawCircle(color = sunCore.copy(alpha = 0.96f * sunVis), radius = w * 0.045f, center = Offset(sunArcX, sunArcY))
    }

    // Real-Arc Phased Moon
    val moonVis = if (state.isMoonUp) {
        ((0.28f + 0.72f * nightFactor) * (1f - stormAmount * 0.88f) * (1f - showerAmount * 0.50f)).coerceIn(0f, 1f)
    } else {
        0f
    }
    if (moonVis > 0.05f) {
        val moonR = w * 0.039f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFDCEBFF).copy(alpha = 0.38f * moonVis), Color(0xFF7CA7E0).copy(alpha = 0.12f * moonVis), Color.Transparent),
                center = Offset(moonArcX, moonArcY),
                radius = moonR * 4.2f,
            ),
            radius = moonR * 4.2f,
            center = Offset(moonArcX, moonArcY),
        )
        drawCircle(color = Color(0xFFF3F8FF).copy(alpha = 0.95f * moonVis), radius = moonR, center = Offset(moonArcX, moonArcY))
        if (state.moonIllumination < 0.96f) {
            val isWaxing = state.lunarPhase < 0.5f
            val shadowOffset = (state.moonIllumination.coerceIn(0.05f, 1f) * 2f) * moonR * if (isWaxing) -1f else 1f
            drawCircle(
                color = lerp(midColor, topColor, 0.55f).copy(alpha = 0.94f * moonVis),
                radius = moonR * 0.97f,
                center = Offset(moonArcX + shadowOffset, moonArcY - moonR * 0.06f),
            )
        }
    }

    // Drifting painterly clouds
    drawPainterlyClouds(
        w = w,
        h = h,
        cloudDrift = cloudDrift,
        sunriseWeight = sunriseWeight,
        sunsetWeight = sunsetWeight,
        nightFactor = nightFactor,
        drought = drought,
        fireIntensity = fireIntensity,
        showerAmount = showerAmount,
        stormAmount = stormAmount,
        lightningFlash = lightningFlash,
    )

    // Distant soaring birds flying along seamless edge-to-edge diagonal trajectories (zero mid-screen resets!)
    if (nightFactor < 0.45f && stormAmount < 0.35f) {
        val birdAlpha = (1f - nightFactor * 2f).coerceIn(0f, 0.65f)
        val birdColor = lerp(Color(0xFF2B3A4A), Color(0xFF5D3A34), sunsetWeight).copy(alpha = birdAlpha)

        // Flock 1 (3 birds): enters top-middle, glides diagonally down-left, exits cleanly off the left edge
        val p1 = birdCycle
        val f1x = w * (0.62f - 0.76f * p1)
        val f1y = h * (-0.04f + 0.31f * p1)

        // Flock 2 (2 birds, staggered): enters off left edge, glides diagonally up-right, exits cleanly off the right edge
        val p2 = (birdCycle + 0.52f) % 1f
        val f2x = w * (-0.10f + 1.24f * p2)
        val f2y = h * (0.24f - 0.16f * p2)

        val birds = listOf(
            Offset(f1x, f1y),
            Offset(f1x + w * 0.045f, f1y - h * 0.012f),
            Offset(f1x + w * 0.085f, f1y + h * 0.008f),
            Offset(f2x, f2y),
            Offset(f2x - w * 0.042f, f2y + h * 0.014f),
        )
        birds.forEachIndexed { idx, pos ->
            if (pos.x in -24f..(w + 24f) && pos.y in -24f..(h * 0.40f)) {
                val wing = sin(wavePhase * 1.8f + idx * 1.2f) * 2.2f
                val span = if (idx % 2 == 0) 8.5f else 6.2f
                val p = Path().apply {
                    moveTo(pos.x - span, pos.y + wing)
                    quadraticTo(pos.x - span * 0.45f, pos.y - 3.2f, pos.x, pos.y)
                    quadraticTo(pos.x + span * 0.45f, pos.y - 3.2f, pos.x + span, pos.y + wing)
                }
                drawPath(p, color = birdColor, style = Stroke(width = 1.5f, cap = StrokeCap.Round))
            }
        }
    }

    // Sky Easter eggs (High-altitude plane, illustrated UFO, Thunderbird, or Bat Colony swarm)
    if (activeEgg != null) {
        when (activeEgg.kind) {
            EasterEggKind.HIGH_PLANE -> drawHighAltitudePlane(w, h, activeEgg, eggProgress, nightFactor)
            EasterEggKind.UFO -> if (ufoImg != null) drawUfoEasterEgg(w, h, activeEgg, eggProgress, wavePhase, ufoImg, ufoFilter)
            EasterEggKind.THUNDERBIRD -> if (thunderbirdFrames.isNotEmpty()) drawThunderbirdEasterEgg(w, h, activeEgg, eggProgress, wavePhase, thunderbirdFrames, ufoFilter)
            EasterEggKind.BAT_COLONY -> if (batSwarmFrames.isNotEmpty()) drawBatColonyEasterEgg(w, h, activeEgg, eggProgress, wavePhase, batSwarmFrames, ufoFilter)
            else -> Unit
        }
    }

    return horizonColor
}

private fun DrawScope.drawPainterlyClouds(
    w: Float,
    h: Float,
    cloudDrift: Float,
    sunriseWeight: Float,
    sunsetWeight: Float,
    nightFactor: Float,
    drought: Float,
    fireIntensity: Float,
    showerAmount: Float,
    stormAmount: Float,
    lightningFlash: Float,
) {
    val golden = maxOf(sunriseWeight, sunsetWeight)
    var cloudTop = lerp(Color(0xFFFFFFFF), Color(0xFFFFE1C2), golden * 0.85f)
    var cloudBase = lerp(Color(0xFFD0E3F3), Color(0xFFD68D8A), golden * 0.85f)

    if (nightFactor > 0.05f) {
        cloudTop = lerp(cloudTop, Color(0xFF425D88), nightFactor * 0.85f)
        cloudBase = lerp(cloudBase, Color(0xFF1B2B4B), nightFactor * 0.90f)
    }
    if (fireIntensity > 0.1f || drought > 0.45f) {
        val smoke = (fireIntensity * 0.7f + (drought - 0.4f).coerceAtLeast(0f) * 0.4f).coerceIn(0f, 1f)
        cloudTop = lerp(cloudTop, Color(0xFFD5AF86), smoke * 0.60f)
        cloudBase = lerp(cloudBase, Color(0xFF7D6250), smoke * 0.65f)
    }
    if (showerAmount > 0.05f) {
        cloudTop = lerp(cloudTop, Color(0xFFAAB8C4), showerAmount * 0.72f)
        cloudBase = lerp(cloudBase, Color(0xFF5D6F80), showerAmount * 0.78f)
    }
    if (stormAmount > 0.05f) {
        cloudTop = lerp(cloudTop, Color(0xFF3A4659), stormAmount * 0.92f)
        cloudBase = lerp(cloudBase, Color(0xFF1A2230), stormAmount * 0.95f)
    }
    if (lightningFlash > 0f) {
        cloudTop = lerp(cloudTop, Color(0xFFE3EEFF), lightningFlash * 0.45f)
    }

    val cloudAlpha = (0.72f - nightFactor * 0.30f + stormAmount * 0.25f + showerAmount * 0.18f).coerceIn(0.30f, 0.95f)
    // Seamless edge-to-edge cloud loop: every cloud enters completely off the left edge (-0.28w)
    // and exits completely off the right edge (+1.28w) with ZERO mid-screen wrap/reset!
    val cloudDefs = listOf(
        Triple(0.02f, 0.125f, 1.00f),
        Triple(0.24f, 0.225f, 0.82f),
        Triple(0.46f, 0.110f, 0.92f),
        Triple(0.68f, 0.245f, 0.88f),
        Triple(0.86f, 0.175f, 1.10f),
    )
    cloudDefs.forEach { (basePhase, baseY, scale) ->
        val progress = (basePhase + cloudDrift) % 1.0f
        val cx = (-0.28f + progress * 1.56f) * w
        val cy = baseY * h
        val rw = w * 0.135f * scale * (1f + stormAmount * 0.38f)
        val rh = h * 0.026f * scale * (1f + stormAmount * 0.45f)
        // Soft painterly cloud silhouette (soft radial puffs so internal circle seams never show)
        val puffs = listOf(
            Triple(-0.56f, 0.12f, 0.68f),
            Triple(-0.18f, -0.26f, 0.90f),
            Triple(0.24f, -0.14f, 0.80f),
            Triple(0.58f, 0.14f, 0.62f),
            Triple(0.02f, 0.16f, 0.86f),
        )
        for ((px, py, pr) in puffs) {
            val puffCenter = Offset(cx + px * rw, cy + py * rh)
            val puffR = rw * 0.50f * pr
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to cloudTop.copy(alpha = cloudAlpha * 0.92f),
                        0.58f to lerp(cloudTop, cloudBase, 0.45f).copy(alpha = cloudAlpha * 0.68f),
                        1.0f to Color.Transparent,
                    ),
                    center = Offset(puffCenter.x, puffCenter.y - puffR * 0.15f),
                    radius = puffR,
                ),
                radius = puffR,
                center = puffCenter,
            )
        }
    }
}

private fun DrawScope.drawDistantWildfireGlowAndSmoke(
    w: Float,
    h: Float,
    fireIntensity: Float,
    emberPhase: Float,
    wavePhase: Float,
) {
    val flicker = 0.85f + 0.15f * sin(emberPhase * 2f * PI.toFloat() * 3f)
    val fireCenter = Offset(w * 0.72f, h * 0.365f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFF7A1A).copy(alpha = 0.72f * fireIntensity * flicker),
                Color(0xFFE63900).copy(alpha = 0.30f * fireIntensity),
                Color.Transparent,
            ),
            center = fireCenter,
            radius = w * 0.28f * (0.65f + fireIntensity * 0.5f),
        ),
        radius = w * 0.28f * (0.65f + fireIntensity * 0.5f),
        center = fireCenter,
    )

    // Rising atmospheric smoke plumes
    for (i in 0 until 6) {
        val lift = ((emberPhase + i * 0.18f) % 1f)
        val sx = w * (0.60f + i * 0.055f + lift * 0.06f)
        val sy = h * (0.355f - lift * 0.18f)
        val sr = w * (0.075f + lift * 0.095f)
        val smokeAlpha = (1f - lift) * 0.38f * fireIntensity
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF4D3E34).copy(alpha = smokeAlpha),
                    Color(0xFF7D6352).copy(alpha = smokeAlpha * 0.45f),
                    Color.Transparent,
                ),
                center = Offset(sx, sy),
                radius = sr,
            ),
            radius = sr,
            center = Offset(sx, sy),
        )
    }

    // Organic multi-licking wildfire flame clusters cresting low along the distant Hill Country ridges
    if (fireIntensity > 0.22f) {
        val flameStrength = ((fireIntensity - 0.22f) / 0.78f).coerceIn(0f, 1f)
        val ridgeFlames = listOf(
            Triple(0.60f, 0.366f, 0.65f),
            Triple(0.66f, 0.360f, 0.85f),
            Triple(0.72f, 0.355f, 0.95f),
            Triple(0.77f, 0.358f, 0.80f),
            Triple(0.84f, 0.364f, 0.72f),
            Triple(0.91f, 0.368f, 0.60f),
        )
        for ((idx, fl) in ridgeFlames.withIndex()) {
            val (fx, fy, sc) = fl
            val flameH = h * (0.018f + 0.022f * flameStrength) * sc
            val flameW = w * (0.032f + 0.018f * flameStrength) * sc
            drawFlickeringFlame(
                baseX = w * fx,
                baseY = h * fy,
                flameW = flameW,
                flameH = flameH,
                phase = wavePhase * 2.8f + idx * 1.7f,
                alpha = (0.76f + 0.20f * flameStrength).coerceIn(0f, 0.96f),
            )
        }
    }
}

private fun DrawScope.drawForegroundBrushFlames(
    w: Float,
    h: Float,
    fireIntensity: Float,
    wavePhase: Float,
    emberPhase: Float,
) {
    val strength = ((fireIntensity - 0.62f) / 0.38f).coerceIn(0f, 1f)
    val brushSpots = listOf(
        Triple(0.13f, 0.698f, 0.72f),
        Triple(0.24f, 0.672f, 0.58f),
        Triple(0.84f, 0.684f, 0.76f),
    )
    for ((idx, spot) in brushSpots.withIndex()) {
        val (bx, by, sc) = spot
        val flameH = h * (0.020f + 0.018f * strength) * sc
        val flameW = w * (0.030f + 0.015f * strength) * sc
        // Warm glow on parched ground around flame base
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFF6F00).copy(alpha = 0.45f * strength), Color.Transparent),
                center = Offset(w * bx, h * by - flameH * 0.30f),
                radius = flameW * 2.0f,
            ),
            radius = flameW * 2.0f,
            center = Offset(w * bx, h * by - flameH * 0.30f),
        )
        drawFlickeringFlame(
            baseX = w * bx,
            baseY = h * by,
            flameW = flameW,
            flameH = flameH,
            phase = wavePhase * 3.4f + idx * 2.3f + emberPhase * 6f,
            alpha = (0.75f + 0.22f * strength).coerceIn(0f, 0.95f),
        )
    }
}

private fun DrawScope.drawFlickeringFlame(
    baseX: Float,
    baseY: Float,
    flameW: Float,
    flameH: Float,
    phase: Float,
    alpha: Float,
) {
    // Draw a soft glowing halo + 3 organic overlapping wavy flame licks (not a single tall triangle)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFF7043).copy(alpha = alpha * 0.42f), Color.Transparent),
            center = Offset(baseX, baseY - flameH * 0.35f),
            radius = flameW * 1.45f,
        ),
        radius = flameW * 1.45f,
        center = Offset(baseX, baseY - flameH * 0.35f),
    )

    val licks = listOf(
        Triple(-0.28f, 0.72f, 0.62f),
        Triple(0.0f, 1.0f, 0.78f),
        Triple(0.26f, 0.68f, 0.58f),
    )
    for ((idx, lick) in licks.withIndex()) {
        val (offX, hScale, wScale) = lick
        val lx = baseX + flameW * offX
        val lw = flameW * wScale
        val p = phase + idx * 1.4f
        val sway = sin(p) * lw * 0.38f
        val lh = flameH * hScale * (0.86f + 0.18f * sin(p * 1.5f + 0.6f))

        val outer = Path().apply {
            moveTo(lx - lw * 0.50f, baseY)
            cubicTo(
                lx - lw * 0.58f, baseY - lh * 0.42f,
                lx - lw * 0.10f + sway * 0.6f, baseY - lh * 0.74f,
                lx + sway, baseY - lh,
            )
            cubicTo(
                lx + lw * 0.18f + sway * 0.5f, baseY - lh * 0.72f,
                lx + lw * 0.56f, baseY - lh * 0.40f,
                lx + lw * 0.48f, baseY,
            )
            close()
        }
        drawPath(
            outer,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFFF6D00).copy(alpha = alpha * 0.92f),
                    Color(0xFFD84315).copy(alpha = alpha * 0.85f),
                ),
                startY = baseY - lh,
                endY = baseY,
            ),
        )

        val coreH = lh * 0.55f
        val core = Path().apply {
            moveTo(lx - lw * 0.24f, baseY)
            quadraticTo(lx + sway * 0.45f, baseY - coreH, lx + lw * 0.24f, baseY)
            close()
        }
        drawPath(core, color = Color(0xFFFFD54F).copy(alpha = alpha * 0.92f))
    }
}

private fun DrawScope.drawLiveLakeTravisWater(
    w: Float,
    h: Float,
    coveTopY: Float,
    coveBottomY: Float,
    lakeLevel: Float,
    flood: Float,
    drought: Float,
    skyHorizonColor: Color,
    sunArcX: Float,
    moonArcX: Float,
    isMoonUp: Boolean,
    nightFactor: Float,
    goldenLight: Float,
    showerAmount: Float,
    stormAmount: Float,
    lightningFlash: Float,
    wavePhase: Float,
    surgePhase: Float,
    rainPhase: Float,
    waterFramePos: Float,
    calmWaterFrames: List<ImageBitmap>,
    stormWaterFrames: List<ImageBitmap>,
    activeEgg: ActiveEasterEgg?,
    eggProgress: Float,
    skiBoatImg: ImageBitmap?,
    partyBargeDayImg: ImageBitmap?,
    partyBargeNightImg: ImageBitmap?,
    waterFilter: ColorFilter,
) {
    // Exposed limestone factor: 0.0 when full (>= 0.98), exposes illustrated terraces smoothly as lake drops!
    val exposure = ((0.98f - lakeLevel) / 0.92f).coerceIn(0f, 1f)
    // Subtle, physically realistic storm-surge waterline motion (~70% reduced vs. previous bobbing)
    val surgeLift = (flood * 0.005f + stormAmount * 0.003f) * sin(surgePhase)

    // Smooth morph from full edge-to-edge cove (exposure = 0) into a rounded, organic
    // oval/cove pool nestled naturally inside the center of the terraced limestone basin!
    val waterTopY = coveTopY + (coveBottomY - coveTopY) * (exposure * 0.48f) - h * surgeLift
    val waterBottomY = coveBottomY - (coveBottomY - coveTopY) * (exposure * 0.08f)
    val leftX = w * (exposure * 0.26f)
    val rightX = w - w * (exposure * 0.26f)
    val midX = w * 0.50f
    val poolH = (waterBottomY - waterTopY).coerceAtLeast(h * 0.055f)
    val roundness = (exposure * 1.15f).coerceIn(0f, 1f)

    val waterPath = Path().apply {
        val topCornerDrop = poolH * 0.42f * roundness
        val botCornerLift = poolH * 0.36f * roundness
        moveTo(leftX, waterTopY + topCornerDrop)
        // Rounded upper shoreline hugging the central limestone contour
        cubicTo(
            leftX + (midX - leftX) * 0.22f, waterTopY - poolH * 0.04f * roundness,
            rightX - (rightX - midX) * 0.22f, waterTopY - poolH * 0.02f * roundness,
            rightX, waterTopY + topCornerDrop,
        )
        // Rounded right cove edge curving inward around the terraced ledges
        cubicTo(
            rightX + w * 0.04f * roundness, waterTopY + poolH * 0.55f,
            rightX + w * 0.02f * roundness, waterBottomY - botCornerLift * 0.45f,
            rightX - (rightX - midX) * 0.18f * roundness, waterBottomY - botCornerLift * 0.15f,
        )
        // Rounded lower cove edge meeting the trail inlet
        cubicTo(
            midX + (rightX - midX) * 0.45f, waterBottomY + poolH * 0.08f * roundness,
            midX - (midX - leftX) * 0.45f, waterBottomY + poolH * 0.08f * roundness,
            leftX + (midX - leftX) * 0.18f * roundness, waterBottomY - botCornerLift * 0.15f,
        )
        // Rounded left cove edge
        cubicTo(
            leftX - w * 0.02f * roundness, waterBottomY - botCornerLift * 0.45f,
            leftX - w * 0.04f * roundness, waterTopY + poolH * 0.55f,
            leftX, waterTopY + topCornerDrop,
        )
        close()
    }

    // Soft damp shoreline rim on the limestone right around the pool edge when recessed
    if (exposure > 0.06f) {
        drawPath(
            waterPath,
            color = Color(0xFF4B3D2C).copy(alpha = (0.28f * exposure).coerceIn(0f, 0.30f)),
            style = Stroke(width = 7f, join = StrokeJoin.Round),
        )
    }

    var waterTopCol = lerp(Color(0xFF2874AE), skyHorizonColor, 0.34f)
    var waterDeepCol = Color(0xFF1B5A91)
    if (nightFactor > 0.05f) {
        waterTopCol = lerp(waterTopCol, Color(0xFF1A355E), nightFactor * 0.88f)
        waterDeepCol = lerp(waterDeepCol, Color(0xFF0E2140), nightFactor * 0.90f)
    }
    if (goldenLight > 0.05f) {
        waterTopCol = lerp(waterTopCol, Color(0xFFE09F7E), goldenLight * 0.46f)
    }
    if (drought > 0.45f) {
        val murk = ((drought - 0.45f) / 0.55f).coerceIn(0f, 1f)
        waterTopCol = lerp(waterTopCol, Color(0xFF6B776C), murk * 0.62f)
        waterDeepCol = lerp(waterDeepCol, Color(0xFF515B50), murk * 0.68f)
    }
    // Flash-flood muddy brown sediment surge!
    if (flood > 0.04f) {
        waterTopCol = lerp(waterTopCol, Color(0xFF83623F), flood * 0.88f)
        waterDeepCol = lerp(waterDeepCol, Color(0xFF5E4328), flood * 0.92f)
    }
    if (stormAmount > 0.05f) {
        waterTopCol = lerp(waterTopCol, Color(0xFF36495B), stormAmount * 0.74f)
        waterDeepCol = lerp(waterDeepCol, Color(0xFF21303E), stormAmount * 0.80f)
    }
    if (lightningFlash > 0f) {
        waterTopCol = lerp(waterTopCol, Color(0xFFC8DBF2), lightningFlash * 0.35f)
    }

    clipPath(waterPath) {
        // 1. Illustrated 15-frame Animated Calm Blue Water Loop (zero-flicker complementary frame blend!)
        val frameIdxA = waterFramePos.toInt().coerceIn(0, calmWaterFrames.lastIndex)
        val frameIdxB = (frameIdxA + 1).coerceAtMost(calmWaterFrames.lastIndex)
        val frameBlend = (waterFramePos - frameIdxA).coerceIn(0f, 1f)
        val dstOffset = IntOffset(0, waterTopY.roundToInt())
        val dstSize = IntSize(w.roundToInt(), (waterBottomY - waterTopY + h * 0.02f).roundToInt().coerceAtLeast(1))

        drawImage(
            image = calmWaterFrames[frameIdxA],
            dstOffset = dstOffset,
            dstSize = dstSize,
            alpha = 1f,
            colorFilter = waterFilter,
        )
        if (frameBlend > 0.02f && frameIdxB != frameIdxA) {
            drawImage(
                image = calmWaterFrames[frameIdxB],
                dstOffset = dstOffset,
                dstSize = dstSize,
                alpha = frameBlend,
                colorFilter = waterFilter,
            )
        }

        // Subtle atmospheric sky-reflection & drought-murk glaze over calm water
        if (goldenLight > 0.08f) {
            drawRect(
                color = Color(0xFFE09F7E).copy(alpha = goldenLight * 0.22f),
                topLeft = Offset(0f, waterTopY),
                size = Size(w, waterBottomY - waterTopY),
            )
        }
        if (drought > 0.50f) {
            val murk = ((drought - 0.50f) / 0.50f).coerceIn(0f, 1f)
            drawRect(
                color = Color(0xFF6B776C).copy(alpha = murk * 0.28f),
                topLeft = Offset(0f, waterTopY),
                size = Size(w, waterBottomY - waterTopY),
            )
        }

        // 2. Smooth, ZERO-FLICKER cross-fade into Illustrated 15-frame Murky Turbulent Storm / Flash-Flood Water!
        // Drawing a single crisp frame at constant alpha = turbulentBlend eliminates double-alpha pulsing when settling.
        val turbulentBlend = maxOf(flood, stormAmount * 0.92f).coerceIn(0f, 1f)
        if (turbulentBlend > 0.02f && stormWaterFrames.isNotEmpty()) {
            val stormIdx = waterFramePos.roundToInt().coerceIn(0, stormWaterFrames.lastIndex)
            drawImage(
                image = stormWaterFrames[stormIdx],
                dstOffset = dstOffset,
                dstSize = dstSize,
                alpha = turbulentBlend,
                colorFilter = waterFilter,
            )
        }

        if (lightningFlash > 0f) {
            drawRect(
                color = Color(0xFFD8E8FA).copy(alpha = lightningFlash * 0.28f),
                topLeft = Offset(0f, waterTopY),
                size = Size(w, waterBottomY - waterTopY),
            )
        }

        // Soft inverted reflection of Enchanted Rock on calm Lake Travis water
        val reflAlpha = ((1f - turbulentBlend * 0.9f) * (1f - exposure * 0.75f) * 0.20f).coerceIn(0f, 0.22f)
        if (reflAlpha > 0.02f) {
            val reflPath = Path().apply {
                moveTo(w * 0.11f, waterTopY)
                cubicTo(w * 0.20f, waterTopY + h * 0.080f, w * 0.46f, waterTopY + h * 0.080f, w * 0.56f, waterTopY)
                close()
            }
            drawPath(
                reflPath,
                color = lerp(Color(0xFF6B5350), Color(0xFF1A2842), nightFactor).copy(alpha = reflAlpha),
            )
        }

        // Subtle animated Sun / Moon Shimmer Glints aligned dynamically with sunArcX / moonArcX
        val activeLightX = if (nightFactor > 0.55f && isMoonUp) moonArcX else sunArcX
        val shimmerVis = ((1f - stormAmount * 0.85f) * (1f - showerAmount * 0.50f) * (1f - flood * 0.80f)).coerceIn(0f, 1f)
        if (shimmerVis > 0.05f) {
            val shimmerCol = when {
                nightFactor > 0.55f -> Color(0xFFD6EAFF)
                goldenLight > 0.25f -> Color(0xFFFFE29E)
                else -> Color(0xFFFFFDF0)
            }
            for (r in 0 until 12) {
                val frac = r / 12f
                val ry = waterTopY + (waterBottomY - waterTopY) * (0.08f + frac * 0.80f)
                val drift = sin(wavePhase * 1.5f + r * 1.15f) * (10f + frac * 14f)
                val rx = activeLightX + drift
                val rw = w * (0.040f + frac * 0.095f) * (0.72f + 0.28f * cos(wavePhase + r * 1.4f))
                val rh = 3.0f + frac * 4.5f
                val alpha = (shimmerVis * (0.34f - frac * 0.14f)).coerceIn(0f, 0.38f)
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(shimmerCol.copy(alpha = alpha), Color.Transparent),
                        center = Offset(rx, ry),
                        radius = rw * 0.55f,
                    ),
                    topLeft = Offset(rx - rw * 0.5f, ry - rh * 0.5f),
                    size = Size(rw, rh),
                )
            }
        }

        // Raindrop splash rings on the lake surface
        val rainVis = maxOf(showerAmount, stormAmount)
        if (rainVis > 0.08f) {
            for (s in 0 until 18) {
                val phase = (rainPhase + s * 0.19f) % 1f
                val rx = ((s * 211 + 41) % 1000) / 1000f * w
                val ry = waterTopY + ((s * 317 + 29) % 1000) / 1000f * (waterBottomY - waterTopY) * 0.85f
                val radius = 2f + phase * (10f + stormAmount * 7f)
                drawOval(
                    color = Color.White.copy(alpha = (1f - phase) * 0.48f * rainVis),
                    topLeft = Offset(rx - radius, ry - radius * 0.34f),
                    size = Size(radius * 2f, radius * 0.68f),
                    style = Stroke(width = 1.2f),
                )
            }
        }

        // Cove-clipped Illustrated Ski Boat & Waterskier OR Lake Travis Double-Decker Party Barge!
        if (activeEgg?.kind == EasterEggKind.BOAT_AND_SKIER && skiBoatImg != null) {
            drawIllustratedSkiBoat(
                w = w,
                waterTopY = waterTopY,
                waterBottomY = waterBottomY,
                egg = activeEgg,
                progress = eggProgress,
                wavePhase = wavePhase,
                nightFactor = nightFactor,
                skiBoatImg = skiBoatImg,
                boatFilter = waterFilter,
            )
        } else if (activeEgg?.kind == EasterEggKind.PARTY_BARGE && partyBargeDayImg != null && partyBargeNightImg != null) {
            drawLakeTravisPartyBarge(
                w = w,
                waterTopY = waterTopY,
                waterBottomY = waterBottomY,
                egg = activeEgg,
                progress = eggProgress,
                wavePhase = wavePhase,
                nightFactor = nightFactor,
                dayImg = partyBargeDayImg,
                nightImg = partyBargeNightImg,
                waterFilter = waterFilter,
            )
        }
    }

    // Soft foam shoreline rim along the water's edge
    drawPath(
        waterPath,
        color = Color.White.copy(alpha = (0.18f + flood * 0.22f + stormAmount * 0.18f).coerceIn(0f, 0.44f)),
        style = Stroke(width = 1.6f),
    )
}

private fun DrawScope.drawIllustratedSkiBoat(
    w: Float,
    waterTopY: Float,
    waterBottomY: Float,
    egg: ActiveEasterEgg,
    progress: Float,
    wavePhase: Float,
    nightFactor: Float,
    skiBoatImg: ImageBitmap,
    boatFilter: ColorFilter,
) {
    // Runs smoothly from one edge of the screen all the way to the other (behind foreground trees & banks!),
    // strictly clipped to Lake Travis water so it never crosses dry land.
    val startX = if (egg.goingRight) -w * 0.14f else w * 1.14f
    val endX = if (egg.goingRight) w * 1.14f else -w * 0.14f
    val cx = startX + (endX - startX) * progress
    val cy = waterTopY + (waterBottomY - waterTopY) * 0.44f + sin(wavePhase * 3.0f) * 1.6f

    // ~22% larger ski boat & waterskier so they read clearly on Lake Travis (0.160f -> 0.195f)
    val drawW = (w * 0.195f).roundToInt()
    val drawH = (drawW * (skiBoatImg.height.toFloat() / skiBoatImg.width)).roundToInt()

    // Trailing white V-wake shimmer behind the boat
    val dir = if (egg.goingRight) 1f else -1f
    val wakeAlpha = 0.50f * (1f - nightFactor * 0.45f)
    drawLine(
        color = Color.White.copy(alpha = wakeAlpha),
        start = Offset(cx - dir * drawW * 0.15f, cy + drawH * 0.36f),
        end = Offset(cx - dir * drawW * 0.95f, cy + drawH * 0.52f),
        strokeWidth = 2.2f,
        cap = StrokeCap.Round,
    )

    // Sprite faces LEFT natively (boat on left, skier on right) -> flip X when goingRight
    scale(
        scaleX = if (egg.goingRight) -1f else 1f,
        scaleY = 1f,
        pivot = Offset(cx, cy),
    ) {
        drawImage(
            image = skiBoatImg,
            dstOffset = IntOffset((cx - drawW * 0.5f).roundToInt(), (cy - drawH * 0.5f).roundToInt()),
            dstSize = IntSize(drawW, drawH),
            colorFilter = boatFilter,
        )
    }
}

private fun DrawScope.drawLakeTravisPartyBarge(
    w: Float,
    waterTopY: Float,
    waterBottomY: Float,
    egg: ActiveEasterEgg,
    progress: Float,
    wavePhase: Float,
    nightFactor: Float,
    dayImg: ImageBitmap,
    nightImg: ImageBitmap,
    waterFilter: ColorFilter,
) {
    // Cruises leisurely from one edge of Lake Travis to the other behind the foreground Live Oaks!
    val startX = if (egg.goingRight) -w * 0.18f else w * 1.18f
    val endX = if (egg.goingRight) w * 1.18f else -w * 0.18f
    val cx = startX + (endX - startX) * progress
    val cy = waterTopY + (waterBottomY - waterTopY) * 0.42f + sin(wavePhase * 1.8f) * 1.4f

    // Scaled up proportionally (~16% larger: 0.25f -> 0.29f) to tower nicely as a 2-story party barge
    val drawW = (w * 0.29f).roundToInt()
    val drawH = (drawW * (dayImg.height.toFloat() / dayImg.width)).roundToInt()

    // Gentle pontoon wake trail behind the barge
    val dir = if (egg.goingRight) 1f else -1f
    drawLine(
        color = Color.White.copy(alpha = 0.36f * (1f - nightFactor * 0.40f)),
        start = Offset(cx - dir * drawW * 0.35f, cy + drawH * 0.40f),
        end = Offset(cx - dir * drawW * 0.85f, cy + drawH * 0.46f),
        strokeWidth = 2.4f,
        cap = StrokeCap.Round,
    )

    // After sunset / at night: pulsing multicolor neon party-light reflections shimmering on Lake Travis!
    val partyGlow = ((nightFactor - 0.25f) / 0.45f).coerceIn(0f, 1f)
    if (partyGlow > 0.05f) {
        val neonColors = listOf(
            Color(0xFF00E5FF), // electric cyan
            Color(0xFFFFD54F), // warm gold
            Color(0xFFFF7043), // hot orange
            Color(0xFF76FF03), // lime green
        )
        for (i in neonColors.indices) {
            val pulse = 0.55f + 0.45f * sin(wavePhase * 3.8f + i * 1.6f)
            val gx = cx + (i - 1.5f) * drawW * 0.20f
            val gy = cy + drawH * 0.44f
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        neonColors[i].copy(alpha = 0.42f * partyGlow * pulse),
                        Color.Transparent,
                    ),
                    center = Offset(gx, gy),
                    radius = drawW * 0.18f,
                ),
                topLeft = Offset(gx - drawW * 0.18f, gy - drawH * 0.12f),
                size = Size(drawW * 0.36f, drawH * 0.24f),
            )
        }
    }

    // Native Party Barge faces RIGHT -> flip X when cruising LEFT
    scale(
        scaleX = if (egg.goingRight) 1f else -1f,
        scaleY = 1f,
        pivot = Offset(cx, cy),
    ) {
        val dstOff = IntOffset((cx - drawW * 0.5f).roundToInt(), (cy - drawH * 0.5f).roundToInt())
        val dstSz = IntSize(drawW, drawH)
        if (partyGlow < 0.98f) {
            drawImage(
                image = dayImg,
                dstOffset = dstOff,
                dstSize = dstSz,
                alpha = 1f - partyGlow,
                colorFilter = waterFilter,
            )
        }
        if (partyGlow > 0.02f) {
            // Night barge keeps its own bright glowing neon lights without dark night filter muting them!
            drawImage(
                image = nightImg,
                dstOffset = dstOff,
                dstSize = dstSz,
                alpha = partyGlow,
            )
        }
    }
}

private fun DrawScope.drawHighAltitudePlane(
    w: Float,
    h: Float,
    egg: ActiveEasterEgg,
    progress: Float,
    nightFactor: Float,
) {
    val dir = if (egg.goingRight) 1f else -1f
    val px = if (egg.goingRight) w * (-0.08f + 1.16f * progress) else w * (1.08f - 1.16f * progress)
    val py = h * egg.altitudeFrac
    val trailLen = w * 0.24f

    drawLine(
        brush = Brush.horizontalGradient(
            colors = if (egg.goingRight) {
                listOf(Color.Transparent, Color.White.copy(alpha = 0.50f * (1f - nightFactor * 0.45f)))
            } else {
                listOf(Color.White.copy(alpha = 0.50f * (1f - nightFactor * 0.45f)), Color.Transparent)
            },
            startX = if (egg.goingRight) px - trailLen else px,
            endX = if (egg.goingRight) px else px + trailLen,
        ),
        start = Offset(px - dir * trailLen, py),
        end = Offset(px, py),
        strokeWidth = 2.2f,
        cap = StrokeCap.Round,
    )
    val bodyCol = lerp(Color(0xFFF5F8FA), Color(0xFFBBD2EE), nightFactor)
    drawLine(bodyCol, Offset(px - dir * 6f, py), Offset(px + dir * 6f, py), strokeWidth = 2.2f, cap = StrokeCap.Round)
    drawLine(bodyCol, Offset(px - dir * 1f, py - 5f), Offset(px + dir * 2f, py + 5f), strokeWidth = 1.6f, cap = StrokeCap.Round)
}

private fun DrawScope.drawUfoEasterEgg(
    w: Float,
    h: Float,
    egg: ActiveEasterEgg,
    progress: Float,
    wavePhase: Float,
    ufoImg: ImageBitmap,
    ufoFilter: ColorFilter,
) {
    val ux = if (egg.goingRight) w * (-0.12f + 1.24f * progress) else w * (1.12f - 1.24f * progress)
    val uy = h * egg.altitudeFrac + sin(progress * 4f * PI.toFloat()) * h * 0.022f

    // Illustrated high-fidelity UFO sprite matching the hand-painted Hill Country aesthetic
    val drawW = (w * 0.145f).roundToInt()
    val drawH = (drawW * (ufoImg.height.toFloat() / ufoImg.width)).roundToInt()

    // Live shimmering cyan tractor beam underneath the craft
    val beamPulse = 0.28f + 0.16f * sin(wavePhase * 4.5f)
    val beamTopY = uy + drawH * 0.36f
    val beamBotY = beamTopY + drawH * 1.45f
    val beamPath = Path().apply {
        moveTo(ux - drawW * 0.14f, beamTopY)
        lineTo(ux + drawW * 0.14f, beamTopY)
        lineTo(ux + drawW * 0.42f, beamBotY)
        lineTo(ux - drawW * 0.42f, beamBotY)
        close()
    }
    drawPath(
        beamPath,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF7CFFE8).copy(alpha = beamPulse), Color.Transparent),
            startY = beamTopY,
            endY = beamBotY,
        ),
    )

    // Subtle tilt in direction of flight
    val tiltDeg = if (egg.goingRight) 5f else -5f
    rotate(degrees = tiltDeg, pivot = Offset(ux, uy)) {
        drawImage(
            image = ufoImg,
            dstOffset = IntOffset((ux - drawW * 0.5f).roundToInt(), (uy - drawH * 0.5f).roundToInt()),
            dstSize = IntSize(drawW, drawH),
            colorFilter = ufoFilter,
        )
    }
}

private fun DrawScope.drawThunderbirdEasterEgg(
    w: Float,
    h: Float,
    egg: ActiveEasterEgg,
    progress: Float,
    wavePhase: Float,
    frames: List<ImageBitmap>,
    filter: ColorFilter,
) {
    if (frames.isEmpty()) return
    val dir = if (egg.goingRight) 1f else -1f
    val cx = if (egg.goingRight) w * (-0.18f + 1.36f * progress) else w * (1.18f - 1.36f * progress)
    val cy = h * egg.altitudeFrac + sin(progress * 3f * PI.toFloat()) * h * 0.025f

    // Cycle smoothly through 8 wingbeat frames (~4.5 full wingbeats across the sky)
    val frameIdx = ((progress * 4.5f * frames.size).toInt()) % frames.size
    val img = frames[frameIdx]
    val drawW = (w * 0.34f).roundToInt()
    val drawH = (drawW * (img.height.toFloat() / img.width)).roundToInt()

    // Subtle golden static-electricity sparks trailing the Thunderbird's wings
    for (i in 0 until 5) {
        val sx = cx - dir * (drawW * (0.28f + i * 0.08f))
        val sy = cy + sin(wavePhase * 4f + i * 1.7f) * 14f
        val sparkAlpha = (0.35f + 0.55f * sin(wavePhase * 6f + i * 2.1f).coerceAtLeast(0f))
        drawCircle(
            color = Color(0xFFFFD54F).copy(alpha = sparkAlpha),
            radius = 2.6f,
            center = Offset(sx, sy),
        )
    }

    // Native sprite faces RIGHT -> flip X only when flying LEFT
    scale(
        scaleX = if (egg.goingRight) 1f else -1f,
        scaleY = 1f,
        pivot = Offset(cx, cy),
    ) {
        drawImage(
            image = img,
            dstOffset = IntOffset((cx - drawW * 0.5f).roundToInt(), (cy - drawH * 0.5f).roundToInt()),
            dstSize = IntSize(drawW, drawH),
            colorFilter = filter,
        )
    }
}

private fun DrawScope.drawBatColonyEasterEgg(
    w: Float,
    h: Float,
    egg: ActiveEasterEgg,
    progress: Float,
    wavePhase: Float,
    frames: List<ImageBitmap>,
    filter: ColorFilter,
) {
    if (frames.isEmpty()) return
    val cx = if (egg.goingRight) w * (-0.30f + 1.60f * progress) else w * (1.30f - 1.60f * progress)
    // Flowing Austin-style ribbon undulation across the sky combined with 10-frame animated wingbeat loop
    val cy = h * egg.altitudeFrac + sin(progress * 4f * PI.toFloat() + wavePhase * 0.5f) * h * 0.024f
    val frameIdx = ((progress * 5.0f * frames.size).toInt()) % frames.size
    val img = frames[frameIdx]
    val drawW = (w * 0.58f).roundToInt()
    val drawH = (drawW * (img.height.toFloat() / img.width)).roundToInt()
    val tiltDeg = cos(progress * 4f * PI.toFloat()) * 4.5f * (if (egg.goingRight) 1f else -1f)

    // Native swarm flows RIGHT -> flip X when flying LEFT
    scale(
        scaleX = if (egg.goingRight) 1f else -1f,
        scaleY = 1f,
        pivot = Offset(cx, cy),
    ) {
        rotate(degrees = tiltDeg, pivot = Offset(cx, cy)) {
            drawImage(
                image = img,
                dstOffset = IntOffset((cx - drawW * 0.5f).roundToInt(), (cy - drawH * 0.5f).roundToInt()),
                dstSize = IntSize(drawW, drawH),
                colorFilter = filter,
            )
        }
    }
}

private fun DrawScope.drawForegroundCreatureLoop(
    w: Float,
    h: Float,
    egg: ActiveEasterEgg,
    progress: Float,
    frames: List<ImageBitmap>,
    widthFrac: Float,
    cycleSpeed: Float,
    hopHeightPx: Float,
    nightFactor: Float,
    filter: ColorFilter,
    drawShadow: Boolean = true,
    slitherWiggle: Boolean = false,
) {
    if (frames.isEmpty()) return
    val cx = if (egg.goingRight) w * (-0.16f + 1.32f * progress) else w * (1.16f - 1.32f * progress)
    val groundY = h * egg.altitudeFrac
    val cyclePhase = progress * cycleSpeed * 2f * PI.toFloat()
    val hopOffset = if (hopHeightPx > 0f) -kotlin.math.abs(sin(cyclePhase * 0.5f)) * hopHeightPx else 0f
    val slitherBob = if (slitherWiggle) sin(cyclePhase * 1.4f) * 4.5f else 0f
    val cy = groundY + hopOffset + slitherBob

    val frameIdx = ((progress * cycleSpeed * frames.size).toInt()) % frames.size
    val img = frames[frameIdx]
    val stretchX = if (slitherWiggle) 1f + 0.06f * sin(cyclePhase * 1.8f) else 1f
    val drawW = (w * widthFrac * stretchX).roundToInt()
    val drawH = ((w * widthFrac) * (img.height.toFloat() / img.width)).roundToInt()
    val wiggleDeg = if (slitherWiggle) sin(cyclePhase * 1.4f) * 3.8f else 0f

    // Soft ground shadow beneath scurrying/prowling creatures (omitted for snakes flat on the ground)
    if (drawShadow) {
        drawOval(
            color = Color.Black.copy(alpha = 0.28f * (1f - nightFactor * 0.45f)),
            topLeft = Offset(cx - drawW * 0.34f, groundY + drawH * 0.34f),
            size = Size(drawW * 0.68f, drawH * 0.14f),
        )
    }

    // Native sprites face RIGHT -> flip X when moving LEFT
    scale(
        scaleX = if (egg.goingRight) 1f else -1f,
        scaleY = 1f,
        pivot = Offset(cx, cy),
    ) {
        rotate(degrees = wiggleDeg, pivot = Offset(cx, cy)) {
            drawImage(
                image = img,
                dstOffset = IntOffset((cx - drawW * 0.5f).roundToInt(), (cy - drawH * 0.5f).roundToInt()),
                dstSize = IntSize(drawW, drawH),
                colorFilter = filter,
            )
        }
    }
}

private fun DrawScope.drawWildfireEmbers(
    w: Float,
    h: Float,
    fireIntensity: Float,
    emberPhase: Float,
) {
    val count = (12 + fireIntensity * 22).toInt()
    for (i in 0 until count) {
        val p = (emberPhase + i * 0.13f) % 1f
        val ex = w * ((0.55f + ((i * 73) % 45) / 100f) - p * 0.16f + sin(p * 6f + i) * 0.02f)
        val ey = h * (0.43f - p * 0.32f)
        val alpha = ((1f - p) * fireIntensity * 0.88f).coerceIn(0f, 0.92f)
        drawCircle(
            color = if (i % 2 == 0) Color(0xFFFFB74D).copy(alpha = alpha) else Color(0xFFFF5722).copy(alpha = alpha),
            radius = 1.6f + (i % 3) * 0.8f,
            center = Offset(ex, ey),
        )
    }
}

private fun DrawScope.drawNightFireflies(
    w: Float,
    h: Float,
    nightFactor: Float,
    wavePhase: Float,
    emberPhase: Float,
) {
    val vis = ((nightFactor - 0.35f) / 0.65f).coerceIn(0f, 1f)
    for (i in 0 until 18) {
        val fx = w * (0.06f + ((i * 197) % 88) / 100f) + sin(wavePhase + i * 1.4f) * 14f
        val fy = h * (0.64f + ((i * 131) % 21) / 100f) + cos(emberPhase * 2f * PI.toFloat() + i) * 8f
        val glow = (0.30f + 0.70f * sin(wavePhase * 1.6f + i * 2.1f).coerceAtLeast(0f)) * vis
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFE6FF8A).copy(alpha = glow * 0.85f), Color.Transparent),
                center = Offset(fx, fy),
                radius = 9f,
            ),
            radius = 9f,
            center = Offset(fx, fy),
        )
        drawCircle(Color(0xFFFFFFC2).copy(alpha = glow), radius = 1.8f, center = Offset(fx, fy))
    }
}

private fun DrawScope.drawGentleShower(
    w: Float,
    h: Float,
    showerAmount: Float,
    rainPhase: Float,
) {
    // Soft passing rain-shower atmospheric veil from the upper clouds
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF6A8399).copy(alpha = 0.24f * showerAmount),
                Color(0xFF9EB9CE).copy(alpha = 0.10f * showerAmount),
                Color.Transparent,
            ),
            startY = 0f,
            endY = h * 0.65f,
        ),
        topLeft = Offset.Zero,
        size = Size(w, h * 0.65f),
    )
    // Clearly visible gentle Hill Country rain shower streaks
    val dropColor = Color(0xFFE5F4FF).copy(alpha = 0.72f * showerAmount)
    for (i in 0 until 115) {
        val rx = ((i * 179 + 23) % 1000) / 1000f * (w * 1.06f)
        val speed = if (i % 2 == 0) 1.0f else 1.25f
        val ry = ((((i * 313 + 71) % 1000) / 1000f + rainPhase * speed) % 1f) * h
        val len = if (i % 3 == 0) 26f else 20f
        drawLine(
            color = dropColor,
            start = Offset(rx, ry),
            end = Offset(rx - 7f, ry + len),
            strokeWidth = if (i % 3 == 0) 2.1f else 1.6f,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawSevereThunderstorm(
    w: Float,
    h: Float,
    stormAmount: Float,
    rainPhase: Float,
    lightningFlash: Float,
    lightningCycle: Float,
) {
    val rainColor = Color(0xFFCDE2F7).copy(alpha = 0.56f * stormAmount)
    for (i in 0 until 115) {
        val rx = ((i * 157 + 19) % 1000) / 1000f * (w * 1.15f)
        val ry = ((((i * 277 + 43) % 1000) / 1000f + rainPhase * 1.35f) % 1f) * h
        drawLine(
            color = rainColor,
            start = Offset(rx, ry),
            end = Offset(rx - 14f, ry + 32f),
            strokeWidth = 1.6f + (i % 2) * 0.5f,
            cap = StrokeCap.Round,
        )
    }
    if (lightningFlash > 0.1f) {
        val boltX = if (lightningCycle < 0.5f) w * 0.72f else w * 0.28f
        val boltPath = Path().apply {
            moveTo(boltX, h * 0.08f)
            lineTo(boltX - 18f, h * 0.17f)
            lineTo(boltX + 12f, h * 0.24f)
            lineTo(boltX - 24f, h * 0.34f)
            lineTo(boltX - 6f, h * 0.41f)
        }
        val branchPath = Path().apply {
            moveTo(boltX + 12f, h * 0.24f)
            lineTo(boltX + 38f, h * 0.32f)
            lineTo(boltX + 28f, h * 0.37f)
        }
        drawPath(
            boltPath,
            color = Color(0xFF90CAF9).copy(alpha = lightningFlash * 0.65f),
            style = Stroke(width = 9f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawPath(
            boltPath,
            color = Color.White.copy(alpha = lightningFlash * 0.98f),
            style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawPath(
            branchPath,
            color = Color.White.copy(alpha = lightningFlash * 0.80f),
            style = Stroke(width = 2.0f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawRect(
            color = Color(0xFFE3F2FD).copy(alpha = lightningFlash * 0.14f),
            topLeft = Offset.Zero,
            size = Size(w, h),
        )
    }
}
