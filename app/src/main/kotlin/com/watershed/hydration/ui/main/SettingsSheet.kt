package com.watershed.hydration.ui.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.watershed.hydration.BuildConfig
import com.watershed.hydration.R
import com.watershed.hydration.domain.DebugClock
import com.watershed.hydration.domain.HydrationSettings
import com.watershed.hydration.domain.NotificationSoundOption
import com.watershed.hydration.domain.UnlockableCreature
import com.watershed.hydration.notifications.ReminderScheduler
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    settings: HydrationSettings,
    onSave: (HydrationSettings) -> Unit,
    onResetDay: () -> Unit,
    onResetDebugClockToStart: () -> Unit,
    onDebugToggleReward: (UnlockableCreature) -> Unit,
    onDebugUnlockAllRewards: () -> Unit,
    onDebugResetRewards: () -> Unit,
    onDebugOpenUnlockDialog: () -> Unit,
    onDebugSeedHistory: (Int) -> Unit,
    onDebugClearHistory: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var startHour by remember(settings) { mutableIntStateOf(settings.workdayStartMinutes / 60) }
    var endHour by remember(settings) { mutableIntStateOf(settings.workdayEndMinutes / 60) }
    var intervalMinutes by remember(settings) { mutableIntStateOf(settings.intervalMinutes) }
    var sipOz by remember(settings) { mutableIntStateOf(settings.sipAmountOz) }
    var workdayOnlyNotifications by remember(settings) { mutableStateOf(settings.workdayOnlyNotifications) }
    var notificationSound by remember(settings) { mutableStateOf(settings.notificationSound) }
    var debugTimeScale by remember(settings) {
        mutableIntStateOf(if (BuildConfig.DEBUG) settings.debugTimeScale else 1)
    }

    val tabs = remember {
        if (BuildConfig.DEBUG) {
            listOf("Timing", "Sounds", "Gallery", "Dev")
        } else {
            listOf("Timing", "Sounds", "Gallery")
        }
    }

    val nowReal = System.currentTimeMillis()
    val currentEffectiveSimMinutes = if (DebugClock.isFastMode(settings)) {
        DebugClock.effectiveMinutesFromMidnight(settings, nowReal)
    } else {
        startHour * 60
    }

    val previewSettings = settings.copy(
        workdayStartMinutes = startHour * 60,
        workdayEndMinutes = endHour.coerceAtLeast(startHour + 1) * 60,
        intervalMinutes = intervalMinutes,
        sipAmountOz = sipOz,
        workdayOnlyNotifications = workdayOnlyNotifications,
        soundEnabled = notificationSound != NotificationSoundOption.SILENT && notificationSound != NotificationSoundOption.VIBRATE_ONLY,
        notificationSound = notificationSound,
        debugTimeScale = if (BuildConfig.DEBUG) debugTimeScale else 1,
        debugSimAnchorRealMillis = if (BuildConfig.DEBUG && debugTimeScale > 1) {
            if (settings.debugTimeScale == debugTimeScale && settings.debugSimAnchorRealMillis > 0L) {
                settings.debugSimAnchorRealMillis
            } else {
                nowReal
            }
        } else {
            0L
        },
        debugSimStartMinutes = if (BuildConfig.DEBUG && debugTimeScale > 1) {
            if (settings.debugTimeScale == debugTimeScale && settings.debugSimAnchorRealMillis > 0L) {
                settings.debugSimStartMinutes
            } else {
                currentEffectiveSimMinutes
            }
        } else {
            startHour * 60
        },
    )

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Watershed Settings",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Region: ${settings.selectedRegion.displayName} (${settings.selectedRegion.landmarkName})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
            )

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = {
                            Text(
                                text = title,
                                maxLines = 1,
                                fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium,
                            )
                        },
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (selectedTab) {
                    // TAB 0: TIMING (Workday schedule & sip intervals)
                    0 -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Workday Notifications Only", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Only send reminders during workday hours. Turn off to receive reminders outside work hours too.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(checked = workdayOnlyNotifications, onCheckedChange = { workdayOnlyNotifications = it })
                        }

                        SettingSliderRow(
                            label = "Workday Start",
                            valueText = formatHour(startHour),
                            value = startHour.toFloat(),
                            range = 5f..11f,
                            steps = 5,
                            onValueChange = {
                                startHour = it.roundToInt()
                                if (endHour <= startHour) endHour = (startHour + 1).coerceAtMost(22)
                            },
                        )

                        SettingSliderRow(
                            label = "Workday End",
                            valueText = formatHour(endHour),
                            value = endHour.toFloat(),
                            range = 12f..22f,
                            steps = 9,
                            onValueChange = { endHour = it.roundToInt().coerceAtLeast(startHour + 1) },
                        )

                        SettingSliderRow(
                            label = "Reminder Interval",
                            valueText = "$intervalMinutes min",
                            value = intervalMinutes.toFloat(),
                            range = 15f..60f,
                            steps = 8,
                            onValueChange = { intervalMinutes = (it / 5f).roundToInt() * 5 },
                        )

                        SettingSliderRow(
                            label = "Sip Amount",
                            valueText = "$sipOz oz",
                            value = sipOz.toFloat(),
                            range = 2f..8f,
                            steps = 5,
                            onValueChange = { sipOz = it.roundToInt() },
                        )

                        Text(
                            text = "Daily Pace: ${previewSettings.totalSlots} sips × $sipOz oz = ${previewSettings.dailyGoalOz} oz/day",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFF1B7FA8),
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    // TAB 1: SOUNDS (Chimes, Vibrate Only, Silent)
                    1 -> {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            "Notification Sound & Alert",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "Choose your reminder chime, switch to vibrate only, or silence alerts. Tap any option to preview it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            NotificationSoundOption.entries.forEach { option ->
                                FilterChip(
                                    selected = notificationSound == option,
                                    onClick = {
                                        notificationSound = option
                                        ReminderScheduler.previewNotificationSound(context, option)
                                    },
                                    label = { Text(option.label) },
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    // TAB 2: GALLERY (User-facing collection of unlocked & locked Central Texas rewards)
                    2 -> {
                        val unlocked = settings.unlockedCreatures
                        val total = UnlockableCreature.entries.size
                        Text(
                            text = "Central Texas Rewards (${unlocked.size} / $total Unlocked)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1B7FA8),
                        )
                        Text(
                            text = "Log 3 consecutive timely sips (1 full hour) to unlock a new Lake Travis or Hill Country surprise.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val rows = UnlockableCreature.entries.chunked(2)
                        rows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                rowItems.forEach { creature ->
                                    GalleryRewardCard(
                                        creature = creature,
                                        isUnlocked = creature in unlocked,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (rowItems.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    // TAB 3: DEVELOPER (Debug-only clock & reward controls, stripped in release builds)
                    3 -> if (BuildConfig.DEBUG) {
                        Text(
                            "Debug Clock & Speed",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFE65100),
                        )
                        Text(
                            "Accelerates the simulated workday clock without changing phone time. Removed in release builds.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val speedOptions = listOf(
                            1 to "Off (1×)",
                            10 to "10× (2m = 20m)",
                            20 to "20× (1m = 20m)",
                            40 to "40× (30s = 20m)",
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            speedOptions.forEach { (scale, label) ->
                                FilterChip(
                                    selected = debugTimeScale == scale,
                                    onClick = { debugTimeScale = scale },
                                    label = { Text(label) },
                                )
                            }
                        }

                        FilledTonalButton(
                            onClick = onResetDebugClockToStart,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Reset Clock & Sips to 8:00 AM")
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        Text(
                            "Reward Testing (Activate / Reset)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFE65100),
                        )
                        Text(
                            "Tap any reward chip below to activate (and immediately preview its cameo) or deactivate it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilledTonalButton(
                                onClick = onDebugUnlockAllRewards,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Unlock All")
                            }
                            OutlinedButton(
                                onClick = onDebugResetRewards,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFC62828)),
                            ) {
                                Text("Reset Rewards")
                            }
                        }

                        OutlinedButton(
                            onClick = onDebugOpenUnlockDialog,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Test 1-Hour Unlock Pop-Up")
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            UnlockableCreature.entries.forEach { creature ->
                                val isActive = creature in settings.unlockedCreatures
                                FilterChip(
                                    selected = isActive,
                                    onClick = { onDebugToggleReward(creature) },
                                    label = { Text(creature.displayName) },
                                )
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        Text(
                            "Multi-Day History Testing",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFE65100),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilledTonalButton(
                                onClick = { onDebugSeedHistory(35) },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Seed 35d")
                            }
                            FilledTonalButton(
                                onClick = { onDebugSeedHistory(90) },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Seed 90d")
                            }
                            OutlinedButton(
                                onClick = onDebugClearHistory,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFC62828)),
                            ) {
                                Text("Clear")
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onResetDay,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFC62828)),
                ) {
                    Text("Reset Today")
                }
                Button(
                    onClick = { onSave(previewSettings) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B7FA8)),
                ) {
                    Text("Save")
                }
            }
        }
    }
}

@Composable
private fun GalleryRewardCard(
    creature: UnlockableCreature,
    isUnlocked: Boolean,
    modifier: Modifier = Modifier,
) {
    val portraitRes = when (creature) {
        UnlockableCreature.CHUPACABRA -> R.drawable.portrait_chupacabra
        UnlockableCreature.JACKALOPE -> R.drawable.portrait_jackalope
        UnlockableCreature.THUNDERBIRD -> R.drawable.portrait_thunderbird
        UnlockableCreature.BAT_COLONY -> R.drawable.portrait_bat_colony
        UnlockableCreature.RATTLESNAKE -> R.drawable.portrait_rattlesnake
        UnlockableCreature.MOUNTAIN_LION -> R.drawable.portrait_mountain_lion
        UnlockableCreature.PARTY_BARGE -> R.drawable.portrait_party_barge
    }
    val grayscaleFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.15f) })
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(
            width = if (isUnlocked) 1.5.dp else 1.dp,
            color = if (isUnlocked) Color(0xFF2E7D32).copy(alpha = 0.70f) else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
            ) {
                Image(
                    painter = painterResource(id = portraitRes),
                    contentDescription = creature.displayName,
                    contentScale = ContentScale.Crop,
                    colorFilter = if (isUnlocked) null else grayscaleFilter,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(if (isUnlocked) 1f else 0.55f),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
                                startY = 110f,
                            ),
                        ),
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isUnlocked) {
                        Color(0xFF2E7D32).copy(alpha = 0.92f)
                    } else {
                        Color.Black.copy(alpha = 0.68f)
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = if (isUnlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = if (isUnlocked) "Unlocked" else "Locked",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp),
                ) {
                    Text(
                        text = creature.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = creature.habitatTag,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUnlocked) Color(0xFFFFE082) else Color.White.copy(alpha = 0.72f),
                    )
                }
            }
            Text(
                text = creature.folkloreBlurb,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun SettingSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(valueText, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            steps = steps,
        )
    }
}

private fun formatHour(hour24: Int): String {
    val amPm = if (hour24 < 12) "AM" else "PM"
    val h12 = when {
        hour24 == 0 -> 12
        hour24 > 12 -> hour24 - 12
        else -> hour24
    }
    return "$h12:00 $amPm"
}
