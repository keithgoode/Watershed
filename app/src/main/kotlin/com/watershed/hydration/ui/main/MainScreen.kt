package com.watershed.hydration.ui.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flood
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.watershed.hydration.domain.DroughtSeverity
import com.watershed.hydration.domain.FloodSeverity
import com.watershed.hydration.ui.terrain.BiomeTerrainCanvas
import com.watershed.hydration.ui.terrain.FireDangerGauge
import com.watershed.hydration.ui.terrain.NoaaDroughtMonitorGauge
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainScreen(
    viewModel: WatershedViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusMessage) {
        val message = state.statusMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearStatusMessage()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Full-bleed procedural terrain animation (Central Texas / Lake Travis cove)
        BiomeTerrainCanvas(
            region = state.settings.selectedRegion,
            state = state.ecosystem,
            modifier = Modifier.fillMaxSize(),
        )

        // Left side graphic: NOAA / U.S. Drought Monitor (None -> D4 Exceptional Drought)
        NoaaDroughtMonitorGauge(
            severity = state.ecosystem.droughtSeverity,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 8.dp, bottom = 110.dp),
        )

        // Right side graphic: Fire Danger Rating (Low -> Extreme)
        FireDangerGauge(
            rating = state.ecosystem.fireDangerRating,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 8.dp, bottom = 110.dp),
        )

        // Top HUD: Region + Drought Monitor badge + Settings button
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Black.copy(alpha = 0.42f),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                        Text(
                            text = state.settings.selectedRegion.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = state.settings.selectedRegion.landmarkName,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = { viewModel.openHistorySheet() },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.42f)),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = "History & Milestones",
                            tint = Color(0xFFFFD54F),
                        )
                    }

                    IconButton(
                        onClick = { viewModel.openPauseDialog() },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (state.isNotificationsPaused) {
                                    Color(0xFFE65100).copy(alpha = 0.90f)
                                } else {
                                    Color.Black.copy(alpha = 0.42f)
                                },
                            ),
                    ) {
                        Icon(
                            imageVector = if (state.isNotificationsPaused) {
                                Icons.Rounded.NotificationsOff
                            } else {
                                Icons.Rounded.NotificationsPaused
                            },
                            contentDescription = if (state.isNotificationsPaused) {
                                "Resume Notifications"
                            } else {
                                "Pause Notifications"
                            },
                            tint = Color.White,
                        )
                    }

                    IconButton(
                        onClick = { viewModel.openSettingsSheet() },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.42f)),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = Color.White,
                        )
                    }
                }
            }

            // US Drought Monitor pill + Debug Speed + Flash Flood alert pills
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val droughtColor = droughtBadgeColor(state.ecosystem.droughtSeverity)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = droughtColor,
                ) {
                    Text(
                        text = "${state.ecosystem.droughtSeverity.code} • ${state.ecosystem.droughtSeverity.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }

                AnimatedVisibility(visible = state.pausedStatusLabel != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF455A64),
                        modifier = Modifier.clickable { viewModel.openPauseDialog() },
                    ) {
                        Text(
                            text = state.pausedStatusLabel.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }

                AnimatedVisibility(visible = state.simulatedClockLabel != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFFE65100),
                    ) {
                        Text(
                            text = state.simulatedClockLabel.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }

                AnimatedVisibility(visible = state.ecosystem.floodSeverity != FloodSeverity.NONE) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = when (state.ecosystem.floodSeverity) {
                            FloodSeverity.SEVERE -> Color(0xFFB71C1C)
                            FloodSeverity.WARNING -> Color(0xFFE65100)
                            else -> Color(0xFFF9A825)
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Flood,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = state.ecosystem.floodSeverity.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        // Compact frosted-glass Bottom HUD Card positioned low to leave room below the deer for foreground creatures
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SnackbarHost(hostState = snackbarHostState)

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF0E141A).copy(alpha = 0.30f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    val resolvedSlots = state.slots.count {
                        it.status == com.watershed.hydration.domain.SlotStatus.COMPLETED ||
                            it.status == com.watershed.hydration.domain.SlotStatus.BACKFILLED ||
                            it.status == com.watershed.hydration.domain.SlotStatus.MISSED
                    }
                    val isLateInWorkday = resolvedSlots >= (state.settings.totalSlots * 0.72f).roundToInt().coerceAtLeast(1)
                    val eco = state.ecosystem
                    val statusSummary = when {
                        eco.floodSeverity != FloodSeverity.NONE ->
                            eco.floodSeverity.description
                        eco.droughtSeverity == DroughtSeverity.D4_EXCEPTIONAL && eco.totalOzToday == 0 && isLateInWorkday ->
                            "You've effectively killed the Lake Travis cove. Shame on you."
                        eco.droughtSeverity == DroughtSeverity.OPTIMAL && eco.consecutiveMissed >= 1 ->
                            "Caution: Without proper rainfall totals, the Hill Country cove's ecosystem could be in danger."
                        eco.droughtSeverity == DroughtSeverity.D0_ABNORMALLY_DRY && eco.hydrationHealth >= 0.81f ->
                            "Caution: Without proper rainfall totals, the Hill Country cove's ecosystem could be in danger."
                        eco.droughtSeverity == DroughtSeverity.D0_ABNORMALLY_DRY ->
                            "Caution: Dry air is settling over Lake Travis — a steady sip will keep drought away."
                        eco.droughtSeverity == DroughtSeverity.D1_MODERATE && eco.hydrationHealth >= 0.63f ->
                            "Shoreline limestone is showing and grass is yellowing. Time for a sip."
                        eco.droughtSeverity == DroughtSeverity.D1_MODERATE ->
                            "Caution: Extended dry spells are starting to stress the cove's vegetation and wildlife."
                        eco.droughtSeverity == DroughtSeverity.D2_SEVERE && eco.hydrationHealth >= 0.45f ->
                            "Lake Travis is dropping and deer forage is thinning. Small brush fires are possible."
                        eco.droughtSeverity == DroughtSeverity.D2_SEVERE ->
                            "Caution: Severe drought conditions are taking hold across the Hill Country cove."
                        else ->
                            eco.droughtSeverity.description
                    }
                    OutlinedHudText(
                        text = statusSummary,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 2,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MetricTile(
                            label = "Today",
                            value = "${state.ecosystem.totalOzToday}/${state.ecosystem.dailyGoalOz} oz",
                        )
                        MetricTile(
                            label = "Lake Travis",
                            value = "${(state.ecosystem.lakeLevel * 100).roundToInt().coerceAtMost(115)}%",
                        )
                        MetricTile(
                            label = "Consistency",
                            value = "${state.ecosystem.consistencyScore}%",
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WaterDrop,
                                contentDescription = null,
                                tint = Color(0xFF6EC6FF),
                                modifier = Modifier.size(13.dp),
                            )
                            OutlinedHudText(
                                text = state.nextReminderLabel
                                    .replace("Next sip at ", "")
                                    .replace("Next sip: ", ""),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { viewModel.openReminderPopup() },
                            modifier = Modifier
                                .weight(1.1f)
                                .height(42.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF1B7FA8).copy(alpha = 0.80f),
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sip Check-In", maxLines = 1, softWrap = false)
                        }

                        OutlinedButton(
                            onClick = { viewModel.openLogMoreSheet() },
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.48f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color(0xFF0E141A).copy(alpha = 0.28f),
                                contentColor = Color.White,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            OutlinedHudText(
                                text = "Log More",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }

    // Pop-up Reminder Dialog (Success / Missed)
    val popupSlot = state.activeReminderSlot
    if (state.showReminderPopup && popupSlot != null) {
        ReminderPopupDialog(
            slot = popupSlot,
            sipAmountOz = state.settings.sipAmountOz,
            ecosystem = state.ecosystem,
            onSuccess = { viewModel.onReminderSuccess() },
            onMissed = { viewModel.onReminderMissed() },
            onDismiss = { viewModel.dismissReminderPopup() },
        )
    }

    // Log More Bottom Sheet (Edit 20-Min Sip Log & Ad-Hoc Drink)
    if (state.showLogMoreSheet) {
        LogMoreSheet(
            slots = state.slots,
            adHocDrinks = state.adHocDrinks,
            settings = state.settings,
            onUpdateSlots = { toLog, toRemove -> viewModel.onUpdatePriorSlots(toLog, toRemove) },
            onLogAdHocDrink = { viewModel.onLogAdHocDrink(it) },
            onUpdateAdHocDrink = { id, oz -> viewModel.onUpdateAdHocDrink(id, oz) },
            onDeleteAdHocDrink = { id -> viewModel.onDeleteAdHocDrink(id) },
            onDismiss = { viewModel.dismissLogMoreSheet() },
        )
    }

    // Pause Notifications Dialog (e.g., going into a meeting)
    if (state.showPauseDialog) {
        PauseNotificationsDialog(
            isPaused = state.isNotificationsPaused,
            pausedLabel = state.pausedStatusLabel,
            onPauseMinutes = { mins -> viewModel.onPauseNotifications(mins) },
            onResume = { viewModel.onResumeNotifications() },
            onDismiss = { viewModel.dismissPauseDialog() },
        )
    }

    // 1-Hour Hydration Streak Creature Reward Unlock Dialog
    if (state.showCreatureUnlockDialog) {
        CreatureUnlockDialog(
            unlockedCreatures = state.settings.unlockedCreatures,
            onSelectReward = { creature -> viewModel.onClaimCreatureReward(creature) },
            onDismiss = { viewModel.dismissCreatureUnlockDialog() },
        )
    }

    // Multi-Day History & 30-60-90-Day Accomplishments Sheet
    if (state.showHistorySheet) {
        HistorySheet(
            summary = state.multiDaySummary,
            onDismiss = { viewModel.dismissHistorySheet() },
        )
    }

    // Settings Bottom Sheet (Timing, Sounds, Gallery, and debug-only Developer tab)
    if (state.showSettingsSheet) {
        SettingsSheet(
            settings = state.settings,
            onSave = { viewModel.onUpdateSettings(it) },
            onResetDay = { viewModel.onResetDay() },
            onResetDebugClockToStart = { viewModel.onResetDebugClockToStart() },
            onDebugToggleReward = { viewModel.onDebugToggleReward(it) },
            onDebugUnlockAllRewards = { viewModel.onDebugUnlockAllRewards() },
            onDebugResetRewards = { viewModel.onDebugResetRewards() },
            onDebugOpenUnlockDialog = { viewModel.onDebugOpenUnlockDialog() },
            onDebugSeedHistory = { days -> viewModel.onDebugSeedHistory(days) },
            onDebugClearHistory = { viewModel.onDebugClearHistory() },
            onDismiss = { viewModel.dismissSettingsSheet() },
        )
    }
}

@Composable
private fun PauseNotificationsDialog(
    isPaused: Boolean,
    pausedLabel: String?,
    onPauseMinutes: (Int?) -> Unit,
    onResume: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Icon(
                imageVector = if (isPaused) Icons.Rounded.NotificationsOff else Icons.Rounded.NotificationsPaused,
                contentDescription = null,
                tint = Color(0xFF1B7FA8),
                modifier = Modifier.size(32.dp),
            )
        },
        title = {
            Text(
                text = if (isPaused) "Notifications Paused" else "Pause Notifications",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isPaused) {
                        "Status: ${pausedLabel ?: "Paused"}. Resume alerts anytime, or backfill missed sips in Log More."
                    } else {
                        "Heading into a meeting? Pause sip alerts temporarily — you can backfill any missed sips later in Log More."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (isPaused) {
                    Button(
                        onClick = onResume,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B7FA8)),
                    ) {
                        Text("Resume Notifications Now")
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onPauseMinutes(30) },
                            modifier = Modifier.weight(1f),
                        ) { Text("30 min") }
                        OutlinedButton(
                            onClick = { onPauseMinutes(60) },
                            modifier = Modifier.weight(1f),
                        ) { Text("1 hour") }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onPauseMinutes(120) },
                            modifier = Modifier.weight(1f),
                        ) { Text("2 hours") }
                        Button(
                            onClick = { onPauseMinutes(null) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF455A64)),
                        ) { Text("Until Resume") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

@Composable
private fun OutlinedHudText(
    text: String,
    style: TextStyle,
    color: Color = Color.White,
    outlineColor: Color = Color(0xDD0B1015),
    strokeWidthDp: Float = 2.4f,
    maxLines: Int = Int.MAX_VALUE,
) {
    val strokePx = with(LocalDensity.current) { strokeWidthDp.dp.toPx() }
    Box {
        Text(
            text = text,
            style = style.copy(
                drawStyle = Stroke(
                    width = strokePx,
                    join = StrokeJoin.Round,
                ),
            ),
            color = outlineColor,
            maxLines = maxLines,
        )
        Text(
            text = text,
            style = style.copy(
                shadow = Shadow(
                    color = Color.Black.copy(alpha = 0.65f),
                    offset = Offset(0f, 1.5f),
                    blurRadius = 3f,
                ),
            ),
            color = color,
            maxLines = maxLines,
        )
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
) {
    Column {
        OutlinedHudText(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White.copy(alpha = 0.90f),
            strokeWidthDp = 2.0f,
            maxLines = 1,
        )
        OutlinedHudText(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = Color.White,
            strokeWidthDp = 2.6f,
            maxLines = 1,
        )
    }
}

private fun droughtBadgeColor(severity: DroughtSeverity): Color = when (severity) {
    DroughtSeverity.OPTIMAL -> Color(0xFF2E7D32)
    DroughtSeverity.D0_ABNORMALLY_DRY -> Color(0xFFD4A017)
    DroughtSeverity.D1_MODERATE -> Color(0xFFEF6C00)
    DroughtSeverity.D2_SEVERE -> Color(0xFFD84315)
    DroughtSeverity.D3_EXTREME -> Color(0xFFC62828)
    DroughtSeverity.D4_EXCEPTIONAL -> Color(0xFF6D1B1B)
}
