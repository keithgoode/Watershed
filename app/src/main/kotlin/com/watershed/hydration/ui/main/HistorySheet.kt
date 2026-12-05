package com.watershed.hydration.ui.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.watershed.hydration.domain.AccomplishmentProgress
import com.watershed.hydration.domain.DailyHistoryEntry
import com.watershed.hydration.domain.MultiDaySummary
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistorySheet(
    summary: MultiDaySummary,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val today = remember { LocalDate.now() }
    val historyByDate = remember(summary.recentHistory) {
        summary.recentHistory.associateBy { it.dateIso }
    }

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = Color(0xFFD98A1C),
                        modifier = Modifier.size(26.dp),
                    )
                    Column {
                        Text(
                            text = "History & Milestones",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Multi-day consistency & 30-60-90 accomplishments",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(
                        text = "Done",
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Top 4-stat summary row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HistoryStatChip(
                        label = "Streak",
                        value = "${summary.currentStreakDays}d",
                        accent = Color(0xFFE65100),
                        modifier = Modifier.weight(1f),
                    )
                    HistoryStatChip(
                        label = "Best",
                        value = "${summary.longestStreakDays}d",
                        accent = Color(0xFFD98A1C),
                        modifier = Modifier.weight(1f),
                    )
                    HistoryStatChip(
                        label = "Hydrated",
                        value = "${summary.totalHydratedDays}d",
                        accent = Color(0xFF1B7FA8),
                        modifier = Modifier.weight(1f),
                    )
                    HistoryStatChip(
                        label = "All-Time",
                        value = String.format(Locale.US, "%.1fg", summary.totalGallonsAllTime),
                        accent = Color(0xFF2E7D32),
                        modifier = Modifier.weight(1f),
                    )
                }

                // 30 / 60 / 90-Day Accomplishments
                Text(
                    text = "30 • 60 • 90-Day Accomplishments",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    summary.accomplishments.forEach { progress ->
                        AccomplishmentCard(progress = progress)
                    }
                }

                HorizontalDivider()

                // Last 30 Days Activity Grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Last 30 Days",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${summary.rolling30DayHydratedDays}/30 hydrated • ${summary.rolling30DayAvgConsistency}% avg",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                ThirtyDayActivityGrid(
                    today = today,
                    historyByDate = historyByDate,
                )

                // Compact legend
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LegendDot(color = Color(0xFF1B7FA8), label = "Hydrated (≥80%)")
                    LegendDot(color = Color(0xFFF0A500), label = "Partial")
                    LegendDot(color = Color(0xFFE0E4E8), label = "No log")
                }

                HorizontalDivider()

                // Recent Daily Log
                Text(
                    text = "Daily Log",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )

                if (summary.recentHistory.isEmpty()) {
                    Text(
                        text = "Your daily hydration summaries will appear here as you log sips.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        summary.recentHistory.take(30).forEach { entry ->
                            DailyHistoryRow(entry = entry, today = today)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryStatChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AccomplishmentCard(
    progress: AccomplishmentProgress,
) {
    val accent = if (progress.achieved) Color(0xFF2E7D32) else Color(0xFF1B7FA8)
    val bgColor = if (progress.achieved) Color(0xFF2E7D32).copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(
            width = if (progress.achieved) 1.5.dp else 1.dp,
            color = if (progress.achieved) Color(0xFF2E7D32).copy(alpha = 0.50f) else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = if (progress.achieved) Icons.Rounded.CheckCircle else Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = if (progress.achieved) Color(0xFF2E7D32) else Color(0xFFD98A1C),
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text(
                            text = progress.tier.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = progress.tier.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (progress.achieved) "Earned" else "${progress.currentDays}/${progress.targetDays}d",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
            }

            LinearProgressIndicator(
                progress = { progress.fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = accent,
                trackColor = accent.copy(alpha = 0.16f),
            )
        }
    }
}

@Composable
private fun ThirtyDayActivityGrid(
    today: LocalDate,
    historyByDate: Map<String, DailyHistoryEntry>,
) {
    // 30 days oldest -> newest arranged in 3 rows of 10 compact tiles
    val days = remember(today) { (29 downTo 0).map { today.minusDays(it.toLong()) } }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        days.chunked(10).forEach { rowDates ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                rowDates.forEach { date ->
                    val entry = historyByDate[date.toString()]
                    val tileColor = when {
                        entry == null || entry.totalOz == 0 -> Color(0xFFE0E4E8)
                        entry.goalMet -> Color(0xFF1B7FA8)
                        else -> Color(0xFFF0A500)
                    }
                    val textColor = if (entry == null || entry.totalOz == 0) {
                        Color(0xFF5A6570)
                    } else {
                        Color.White
                    }
                    val isToday = date == today
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(tileColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = date.dayOfMonth.toString(),
                            fontSize = 10.sp,
                            fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = textColor,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(
    color: Color,
    label: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DailyHistoryRow(
    entry: DailyHistoryEntry,
    today: LocalDate,
) {
    val dateLabel = remember(entry.dateIso, today) {
        val parsed = runCatching { LocalDate.parse(entry.dateIso) }.getOrNull()
        when (parsed) {
            null -> entry.dateIso
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            else -> parsed.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US))
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.40f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (entry.goalMet) Icons.Rounded.CheckCircle else Icons.Rounded.WaterDrop,
                    contentDescription = null,
                    tint = if (entry.goalMet) Color(0xFF2E7D32) else Color(0xFF1B7FA8).copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp),
                )
                Column {
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${entry.sipsCompleted}/${entry.sipsScheduled} sips • ${entry.consistencyScore}% consistency • ${entry.endingDroughtCode}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = "${entry.totalOz}/${entry.dailyGoalOz} oz",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (entry.goalMet) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
