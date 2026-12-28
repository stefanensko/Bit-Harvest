package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Biotech
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.CarrotHybridRecipe
import com.example.data.NumberFormatter
import com.example.data.PlanetContract
import com.example.game.BitHarvestUiState
import com.example.ui.components.TactileBevelButton
import com.example.ui.theme.BioEmerald
import com.example.ui.theme.BioEmeraldLip
import com.example.ui.theme.CrispFrost
import com.example.ui.theme.GoldJackpot
import com.example.ui.theme.GoldJackpotLip
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ShardCyan
import com.example.ui.theme.ShardCyanLip
import com.example.ui.theme.MutedSage
import com.example.ui.theme.WarmParchmentText

@Composable
fun LabAndContractsDialog(
    uiState: BitHarvestUiState,
    onClaimContract: (Long) -> Unit,
    onActivateHybrid: (CarrotHybridRecipe) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val readyContracts = uiState.contracts.count { it.isCompleted }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xF809121E), Color(0xF80D1827), Color(0xF8070E18))
                    )
                )
                .border(1.4.dp, ShardCyan.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
                .padding(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (selectedTab == 0) "CONTRATTI • ${uiState.currentPlanet.name.uppercase()}" else "LAB IBRIDI • PROF. RADICE",
                            style = MaterialTheme.typography.titleMedium,
                            color = GoldJackpot,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = if (selectedTab == 0) {
                                "Lavori sporchi sul pianeta attuale. Più ne chiudi, più diventano tosti."
                            } else {
                                "Fondi 2 specie scoperte nel Codex per mutare l'intero pianeta."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSage,
                            fontSize = 11.5.sp
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Chiudi",
                            tint = CrispFrost
                        )
                    }
                }

                // 2-Tab Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val tab0Selected = selectedTab == 0
                    val tab1Selected = selectedTab == 1
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (tab0Selected) GoldJackpot.copy(alpha = 0.22f) else Color(0xFF101C2C))
                            .border(
                                1.2.dp,
                                if (tab0Selected) GoldJackpot else Color(0xFF283A52),
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { selectedTab = 0 }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Assignment,
                                contentDescription = null,
                                tint = if (tab0Selected) GoldJackpot else MutedSage,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (readyContracts > 0) "CONTRATTI ($readyContracts!)" else "CONTRATTI",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (tab0Selected) GoldJackpot else WarmParchmentText,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (tab1Selected) BioEmerald.copy(alpha = 0.22f) else Color(0xFF101C2C))
                            .border(
                                1.2.dp,
                                if (tab1Selected) BioEmerald else Color(0xFF283A52),
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { selectedTab = 1 }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Biotech,
                                contentDescription = null,
                                tint = if (tab1Selected) BioEmerald else MutedSage,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "LAB IBRIDI (${uiState.save.storedBitShards.toLong()} 💎)",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (tab1Selected) BioEmerald else WarmParchmentText,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }

                if (selectedTab == 0) {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(380.dp)
                    ) {
                        items(uiState.contracts, key = { it.id }) { contract ->
                            ContractCard(
                                contract = contract,
                                onClaim = { onClaimContract(contract.id) }
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(380.dp)
                    ) {
                        items(CarrotHybridRecipe.entries, key = { it.name }) { recipe ->
                            HybridRecipeCard(
                                recipe = recipe,
                                isUnlocked = recipe.isUnlockedInCodex(uiState.save),
                                isActive = uiState.activeHybrid == recipe,
                                canAfford = uiState.save.storedBitShards.toLong() >= recipe.shardCost,
                                onActivate = { onActivateHybrid(recipe) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContractCard(
    contract: PlanetContract,
    onClaim: () -> Unit
) {
    val accent = if (contract.isCompleted) BioEmerald else GoldJackpot
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0xFF0E1A2A))
            .border(1.2.dp, accent.copy(alpha = if (contract.isCompleted) 0.9f else 0.35f), shape)
            .padding(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = contract.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = CrispFrost,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${NumberFormatter.formatCompact(contract.progress, 0)} / ${NumberFormatter.formatCompact(contract.target, 0)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.Black
                )
            }

            // Progress Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF1A2940))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(contract.fraction.coerceIn(0.02f, 1f))
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                listOf(accent.copy(alpha = 0.7f), accent)
                            )
                        )
                )
            }

            // Reward strip + Claim button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "+${NumberFormatter.formatCash(contract.rewardCash)} • +${contract.rewardShards} 💎 • +${contract.rewardPrestige} ⚡",
                    style = MaterialTheme.typography.labelSmall,
                    color = GoldJackpot,
                    fontWeight = FontWeight.Bold
                )
                if (contract.isCompleted) {
                    TactileBevelButton(
                        onClick = onClaim,
                        topColor = BioEmerald,
                        bottomColor = BioEmeraldLip,
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(
                            text = "RISCUOTI",
                            style = MaterialTheme.typography.labelMedium,
                            color = ObsidianVoid,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HybridRecipeCard(
    recipe: CarrotHybridRecipe,
    isUnlocked: Boolean,
    isActive: Boolean,
    canAfford: Boolean,
    onActivate: () -> Unit
) {
    val accent = Color(recipe.accentHex)
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isActive) accent.copy(alpha = 0.14f) else Color(0xFF0E1A2A))
            .border(
                width = if (isActive) 1.8.dp else 1.dp,
                color = if (isActive) accent else accent.copy(alpha = if (isUnlocked) 0.45f else 0.20f),
                shape = shape
            )
            .padding(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = recipe.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isUnlocked) accent else MutedSage,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = "Specie: ${recipe.ingredientA.label} + ${recipe.ingredientB.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSage
                    )
                }

                if (isActive) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(BioEmerald.copy(alpha = 0.20f))
                            .border(1.dp, BioEmerald, RoundedCornerShape(50))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = BioEmerald,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "ATTIVO",
                            style = MaterialTheme.typography.labelSmall,
                            color = BioEmerald,
                            fontWeight = FontWeight.Black
                        )
                    }
                } else if (!isUnlocked) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MutedSage,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "CODEX",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSage,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    TactileBevelButton(
                        onClick = onActivate,
                        enabled = canAfford,
                        topColor = if (canAfford) ShardCyan else Color(0xFF283546),
                        bottomColor = if (canAfford) ShardCyanLip else Color(0xFF182230),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(
                            text = "FONDI ${recipe.shardCost} 💎",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (canAfford) ObsidianVoid else MutedSage,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = recipe.effectSummary,
                style = MaterialTheme.typography.bodySmall,
                color = WarmParchmentText,
                lineHeight = 16.sp
            )
        }
    }
}
