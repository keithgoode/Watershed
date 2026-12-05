package com.watershed.hydration.ui.terrain

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.watershed.hydration.domain.DroughtSeverity
import com.watershed.hydration.domain.FireDangerRating

private data class GaugeTier(
    val code: String,
    val color: Color,
    val darkText: Boolean = false,
)

private val NoaaDroughtTiersTopToBottom = listOf(
    GaugeTier("D4", Color(0xFF730000)),
    GaugeTier("D3", Color(0xFFE60000)),
    GaugeTier("D2", Color(0xFFFFAA00), darkText = true),
    GaugeTier("D1", Color(0xFFFCD37F), darkText = true),
    GaugeTier("D0", Color(0xFFFFFF00), darkText = true),
    GaugeTier("None", Color(0xFF2E7D32)),
)

private val FireDangerTiersTopToBottom = listOf(
    GaugeTier("EXT", Color(0xFFD32F2F)),
    GaugeTier("V.HI", Color(0xFFEF6C00)),
    GaugeTier("HIGH", Color(0xFFFBC02D), darkText = true),
    GaugeTier("MOD", Color(0xFF1976D2)),
    GaugeTier("LOW", Color(0xFF2E7D32)),
)

/**
 * Left-side NOAA / U.S. Drought Monitor vertical gauge graphic (None -> D4 Exceptional Drought).
 */
@Composable
fun NoaaDroughtMonitorGauge(
    severity: DroughtSeverity,
    modifier: Modifier = Modifier,
) {
    // Index in top-to-bottom list (0 = D4, 5 = None)
    val activeIndex = when (severity) {
        DroughtSeverity.D4_EXCEPTIONAL -> 0
        DroughtSeverity.D3_EXTREME -> 1
        DroughtSeverity.D2_SEVERE -> 2
        DroughtSeverity.D1_MODERATE -> 3
        DroughtSeverity.D0_ABNORMALLY_DRY -> 4
        DroughtSeverity.OPTIMAL -> 5
    }

    SideGaugeCard(
        title = "DROUGHT\nMONITOR",
        activeLabel = severity.code,
        tiers = NoaaDroughtTiersTopToBottom,
        activeIndex = activeIndex,
        pointerOnRight = true,
        icon = {
            Icon(
                imageVector = Icons.Rounded.WaterDrop,
                contentDescription = "Drought Monitor",
                tint = Color(0xFF64B5F6),
                modifier = Modifier.size(16.dp),
            )
        },
        modifier = modifier,
    )
}

/**
 * Right-side USFS-style Fire Danger Rating vertical gauge graphic (Low -> Extreme).
 */
@Composable
fun FireDangerGauge(
    rating: FireDangerRating,
    modifier: Modifier = Modifier,
) {
    // Index in top-to-bottom list (0 = Extreme, 4 = Low)
    val activeIndex = when (rating) {
        FireDangerRating.EXTREME -> 0
        FireDangerRating.VERY_HIGH -> 1
        FireDangerRating.HIGH -> 2
        FireDangerRating.MODERATE -> 3
        FireDangerRating.LOW -> 4
    }

    val iconTint = when (rating) {
        FireDangerRating.EXTREME -> Color(0xFFFF5252)
        FireDangerRating.VERY_HIGH -> Color(0xFFFFAB40)
        FireDangerRating.HIGH -> Color(0xFFFFEE58)
        FireDangerRating.MODERATE -> Color(0xFF64B5F6)
        FireDangerRating.LOW -> Color(0xFF81C784)
    }

    SideGaugeCard(
        title = "FIRE\nDANGER",
        activeLabel = rating.shortLabel,
        tiers = FireDangerTiersTopToBottom,
        activeIndex = activeIndex,
        pointerOnRight = false,
        icon = {
            Icon(
                imageVector = Icons.Rounded.LocalFireDepartment,
                contentDescription = "Fire Danger Rating",
                tint = iconTint,
                modifier = Modifier.size(16.dp),
            )
        },
        modifier = modifier,
    )
}

@Composable
private fun SideGaugeCard(
    title: String,
    activeLabel: String,
    tiers: List<GaugeTier>,
    activeIndex: Int,
    pointerOnRight: Boolean,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val animatedIndex by animateFloatAsState(
        targetValue = activeIndex.toFloat(),
        animationSpec = tween(durationMillis = 650),
        label = "gaugePointer",
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xB8141A1F),
        modifier = modifier.width(68.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            icon()
            Spacer(modifier = Modifier.height(2.dp))
            title.split("\n").forEach { line ->
                Text(
                    text = line,
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 7.5.sp,
                    lineHeight = 9.5.sp,
                    letterSpacing = (-0.15).sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))

            // Segmented color scale + animated pointer triangle
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((tiers.size * 24).dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = if (pointerOnRight) 0.dp else 8.dp,
                            end = if (pointerOnRight) 8.dp else 0.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    tiers.forEachIndexed { idx, tier ->
                        val isActive = idx == activeIndex
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    if (isActive) tier.color else tier.color.copy(alpha = 0.42f),
                                )
                                .then(
                                    if (isActive) {
                                        Modifier.border(1.5.dp, Color.White, RoundedCornerShape(4.dp))
                                    } else {
                                        Modifier
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = tier.code,
                                color = if (tier.darkText && isActive) Color(0xFF1A1A1A) else Color.White,
                                fontSize = 8.sp,
                                fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // Animated white pointer chevron pointing at the active tier
                Canvas(
                    modifier = Modifier
                        .matchParentSize(),
                ) {
                    val slotHeight = size.height / tiers.size.toFloat()
                    val pointerY = (animatedIndex + 0.5f) * slotHeight
                    val triSize = 6.dp.toPx()

                    val pointerPath = Path().apply {
                        if (pointerOnRight) {
                            val tipX = size.width - triSize - 1.dp.toPx()
                            val baseX = size.width
                            moveTo(tipX, pointerY)
                            lineTo(baseX, pointerY - triSize * 0.7f)
                            lineTo(baseX, pointerY + triSize * 0.7f)
                            close()
                        } else {
                            val tipX = triSize + 1.dp.toPx()
                            val baseX = 0f
                            moveTo(tipX, pointerY)
                            lineTo(baseX, pointerY - triSize * 0.7f)
                            lineTo(baseX, pointerY + triSize * 0.7f)
                            close()
                        }
                    }
                    drawPath(pointerPath, color = Color.White)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(tiers[activeIndex].color),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = activeLabel,
                    color = if (tiers[activeIndex].darkText) Color(0xFF1A1A1A) else Color.White,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
        }
    }
}
