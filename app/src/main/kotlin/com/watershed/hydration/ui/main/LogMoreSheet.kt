package com.watershed.hydration.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flood
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.watershed.hydration.domain.AdHocDrink
import com.watershed.hydration.domain.FloodSeverity
import com.watershed.hydration.domain.HydrationSettings
import com.watershed.hydration.domain.ReminderSlot
import com.watershed.hydration.domain.SlotStatus
import com.watershed.hydration.domain.WatershedEngine
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LogMoreSheet(
    slots: List<ReminderSlot>,
    adHocDrinks: List<AdHocDrink>,
    settings: HydrationSettings,
    onUpdateSlots: (toLog: Set<Int>, toRemove: Set<Int>) -> Unit,
    onLogAdHocDrink: (Int) -> Unit,
    onUpdateAdHocDrink: (drinkId: String, newAmountOz: Int) -> Unit,
    onDeleteAdHocDrink: (drinkId: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val initiallyLogged = remember(slots) {
        slots.filter { it.status == SlotStatus.COMPLETED || it.status == SlotStatus.BACKFILLED }
            .map { it.index }
            .toSet()
    }
    var checkedIndices by remember(slots) { mutableStateOf(initiallyLogged) }
    var adHocOz by remember { mutableIntStateOf(16) }
    var editingDrinkId by remember { mutableStateOf<String?>(null) }

    val toLog = checkedIndices - initiallyLogged
    val toRemove = initiallyLogged - checkedIndices
    val hasChanges = toLog.isNotEmpty() || toRemove.isNotEmpty()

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
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = "Log More Water",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Add missed 20-minute sips, uncheck accidentally logged sips, or log an ad-hoc drink.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(14.dp))

            SecondaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("20-Min Sip Log") },
                    icon = { Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Ad-Hoc Drink") },
                    icon = { Icon(Icons.Rounded.WaterDrop, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (selectedTab == 0) {
                Text(
                    text = "Check missed ${settings.intervalMinutes}-min sips to backfill (+${settings.sipAmountOz} oz, no flood risk), or uncheck any logged sip to mark it missed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(slots, key = { it.index }) { slot ->
                        val checked = slot.index in checkedIndices
                        val wasInitiallyLogged = slot.index in initiallyLogged
                        val willBeRemoved = wasInitiallyLogged && !checked
                        val willBeAdded = !wasInitiallyLogged && checked

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = when {
                                willBeRemoved -> Color(0xFFFFEBEE)
                                checked -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    checkedIndices = if (checked) {
                                        checkedIndices - slot.index
                                    } else {
                                        checkedIndices + slot.index
                                    }
                                },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        checkedIndices = if (isChecked) {
                                            checkedIndices + slot.index
                                        } else {
                                            checkedIndices - slot.index
                                        }
                                    },
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = slot.formattedTime(),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = when {
                                            willBeRemoved -> "Will be marked missed"
                                            willBeAdded -> "Will backfill (+${settings.sipAmountOz} oz)"
                                            slot.status == SlotStatus.COMPLETED -> "Logged on time"
                                            slot.status == SlotStatus.BACKFILLED -> "Backfilled"
                                            slot.status == SlotStatus.MISSED -> "Missed interval"
                                            slot.status == SlotStatus.DUE -> "Currently due"
                                            else -> "Scheduled today"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when {
                                            willBeRemoved || slot.status == SlotStatus.MISSED -> Color(0xFFC62828)
                                            checked -> Color(0xFF2E7D32)
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                                Text(
                                    text = when {
                                        willBeRemoved -> "-${settings.sipAmountOz} oz"
                                        checked -> "${settings.sipAmountOz} oz"
                                        else -> "+${settings.sipAmountOz} oz"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (willBeRemoved) Color(0xFFC62828) else Color(0xFF1B7FA8),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = { onUpdateSlots(toLog, toRemove) },
                    enabled = hasChanges,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (toLog.isEmpty() && toRemove.isNotEmpty()) {
                            Color(0xFFC62828)
                        } else {
                            Color(0xFF1B7FA8)
                        },
                    ),
                ) {
                    val buttonText = when {
                        !hasChanges -> "Check or uncheck sips to update"
                        toLog.isNotEmpty() && toRemove.isNotEmpty() ->
                            "Save Changes (+${toLog.size} logged, -${toRemove.size} removed)"
                        toLog.isNotEmpty() ->
                            "Log ${toLog.size} Prior Sip(s) (+${toLog.size * settings.sipAmountOz} oz)"
                        else ->
                            "Remove ${toRemove.size} Logged Sip(s)"
                    }
                    Text(buttonText)
                }
            } else {
                // Ad-Hoc Drink Tab with live Flash Flood warning + Editable Today's Ad-Hoc Drinks list
                val previewImpact = WatershedEngine.calculateAdHocFloodImpact(adHocOz, settings.floodThresholdOz)
                val previewSeverity = WatershedEngine.classifyFlood(previewImpact)
                val timeFormatter = remember { DateTimeFormatter.ofPattern("h:mm a") }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (editingDrinkId != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Editing Logged Drink",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFE65100),
                            )
                            TextButton(onClick = { editingDrinkId = null }) {
                                Text("Cancel Edit")
                            }
                        }
                    }

                    Text(
                        text = "Quick Select Volume",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(4, 8, 12, 16, 20, 24, 32).forEach { oz ->
                            FilterChip(
                                selected = adHocOz == oz,
                                onClick = { adHocOz = oz },
                                label = { Text("$oz oz") },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Custom amount", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "$adHocOz oz",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1B7FA8),
                        )
                    }
                    Slider(
                        value = adHocOz.toFloat(),
                        onValueChange = { adHocOz = it.roundToInt() },
                        valueRange = 2f..32f,
                        steps = 29,
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    val bannerBg = when (previewSeverity) {
                        FloodSeverity.NONE -> Color(0xFFE8F5E9)
                        FloodSeverity.WATCH -> Color(0xFFFFF8E1)
                        FloodSeverity.WARNING -> Color(0xFFFFF3E0)
                        FloodSeverity.SEVERE -> Color(0xFFFFEBEE)
                    }
                    val bannerFg = when (previewSeverity) {
                        FloodSeverity.NONE -> Color(0xFF2E7D32)
                        FloodSeverity.WATCH -> Color(0xFFF57F17)
                        FloodSeverity.WARNING -> Color(0xFFE65100)
                        FloodSeverity.SEVERE -> Color(0xFFC62828)
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(bannerBg)
                            .padding(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Flood,
                                contentDescription = null,
                                tint = bannerFg,
                                modifier = Modifier.size(24.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Watershed Impact: ${previewSeverity.label}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = bannerFg,
                                )
                                Text(
                                    text = when (previewSeverity) {
                                        FloodSeverity.NONE -> "Absorbs cleanly into the Hill Country soil."
                                        FloodSeverity.WATCH -> "Moderate gulp — triggers thunderstorm & slight runoff."
                                        FloodSeverity.WARNING -> "Large gulp — severe thunderstorm & bank runoff."
                                        FloodSeverity.SEVERE -> "24 oz+ at once triggers Severe Thunderstorm & Flash Flood!"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = bannerFg,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = {
                            val currentEditId = editingDrinkId
                            if (currentEditId != null) {
                                onUpdateAdHocDrink(currentEditId, adHocOz)
                                editingDrinkId = null
                            } else {
                                onLogAdHocDrink(adHocOz)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (editingDrinkId != null) {
                                Color(0xFFE65100)
                            } else if (previewSeverity == FloodSeverity.SEVERE) {
                                Color(0xFFC62828)
                            } else {
                                Color(0xFF1B7FA8)
                            },
                        ),
                    ) {
                        Text(
                            if (editingDrinkId != null) {
                                "Save Updated Drink ($adHocOz oz)"
                            } else {
                                "Log $adHocOz oz Ad-Hoc Drink"
                            },
                        )
                    }

                    if (adHocDrinks.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Today's Ad-Hoc Drinks (${adHocDrinks.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            adHocDrinks.reversed().forEach { drink ->
                                val isBeingEdited = editingDrinkId == drink.id
                                val formattedTime = runCatching {
                                    Instant.ofEpochMilli(drink.timestampEpochMillis)
                                        .atZone(ZoneId.systemDefault())
                                        .format(timeFormatter)
                                }.getOrDefault("Today")

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isBeingEdited) {
                                        Color(0xFFFFF3E0)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${drink.amountOz} oz",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF1B7FA8),
                                            )
                                            Text(
                                                text = "Logged at $formattedTime",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                editingDrinkId = drink.id
                                                adHocOz = drink.amountOz.coerceIn(2, 32)
                                            },
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "Edit drink",
                                                tint = Color(0xFF1B7FA8),
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                if (editingDrinkId == drink.id) editingDrinkId = null
                                                onDeleteAdHocDrink(drink.id)
                                            },
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Delete,
                                                contentDescription = "Delete drink",
                                                tint = Color(0xFFC62828),
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
