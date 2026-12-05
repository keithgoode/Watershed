package com.watershed.hydration.ui.terrain

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.watershed.hydration.domain.BiomeRegion
import com.watershed.hydration.domain.EcosystemState

/**
 * Extensible entry point for regional terrain animations.
 * New regions (e.g., Pacific Northwest, Southwest Desert) can be registered here
 * as dedicated procedural Compose Canvas renderers.
 */
@Composable
fun BiomeTerrainCanvas(
    region: BiomeRegion,
    state: EcosystemState,
    modifier: Modifier = Modifier,
) {
    when (region) {
        BiomeRegion.CENTRAL_TEXAS -> CentralTexasTerrainCanvas(
            state = state,
            modifier = modifier,
        )
    }
}
