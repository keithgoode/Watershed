package com.watershed.hydration.ui.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.watershed.hydration.R
import com.watershed.hydration.domain.UnlockableCreature

@Composable
fun CreatureUnlockDialog(
    unlockedCreatures: Set<UnlockableCreature>,
    onSelectReward: (UnlockableCreature) -> Unit,
    onDismiss: () -> Unit,
) {
    val rows = UnlockableCreature.entries.chunked(2)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            shape = RoundedCornerShape(26.dp),
            color = Color(0xFF151C24),
            border = BorderStroke(1.dp, Color(0xFFFFD54F).copy(alpha = 0.45f)),
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = Color(0xFFFFD54F),
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = "5-Sip Hydration Streak!",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFFFD54F),
                        fontWeight = FontWeight.Bold,
                    )
                }

                Text(
                    text = "Consistent sips are bringing Texas folklore & Lake Travis to life. Choose a reward to unlock:",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.86f),
                    textAlign = TextAlign.Center,
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            rowItems.forEach { creature ->
                                CreaturePortraitCard(
                                    creature = creature,
                                    isUnlocked = creature in unlockedCreatures,
                                    onClick = { onSelectReward(creature) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (rowItems.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                TextButton(onClick = onDismiss) {
                    Text(
                        text = "Choose Later",
                        color = Color.White.copy(alpha = 0.72f),
                    )
                }
            }
        }
    }
}

@Composable
private fun CreaturePortraitCard(
    creature: UnlockableCreature,
    isUnlocked: Boolean,
    onClick: () -> Unit,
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

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = !isUnlocked, onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF1E2833),
        border = BorderStroke(
            width = if (isUnlocked) 1.dp else 1.5.dp,
            color = if (isUnlocked) Color(0xFF66BB6A).copy(alpha = 0.65f) else Color(0xFFFFD54F).copy(alpha = 0.65f),
        ),
    ) {
        Column(modifier = Modifier.alpha(if (isUnlocked) 0.65f else 1f)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
            ) {
                Image(
                    painter = painterResource(id = portraitRes),
                    contentDescription = creature.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.68f)),
                                startY = 120f,
                            ),
                        ),
                )
                if (isUnlocked) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF2E7D32).copy(alpha = 0.92f),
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
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "Unlocked",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                Text(
                    text = creature.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp),
                )
            }
            if (creature == UnlockableCreature.BAT_COLONY) {
                Text(
                    text = "Note: Will only appear between sunset and sunrise daily.",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (isUnlocked) "Active in cove" else "Tap to Unlock",
                style = MaterialTheme.typography.labelSmall,
                color = if (isUnlocked) Color(0xFFA5D6A7) else Color(0xFFFFD54F),
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
            )
        }
    }
}
