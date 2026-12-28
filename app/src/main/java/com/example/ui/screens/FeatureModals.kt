package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PrecisionManufacturing
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ExpeditionDoctrine
import com.example.data.GameCatalog
import com.example.data.LaserSkin
import com.example.data.NumberFormatter
import com.example.game.BitHarvestUiState
import com.example.game.OfflineEarningsReport
import com.example.ui.components.TactileBevelButton
import com.example.ui.components.TactileGamePlaque
import com.example.ui.theme.BioEmerald
import com.example.ui.theme.CrispFrost
import com.example.ui.theme.GoldJackpot
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HarvestAmber
import com.example.ui.theme.MutedSage
import com.example.ui.theme.MythicViolet
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.OverclockCrimson
import com.example.ui.theme.PlaqueInnerSlot
import com.example.ui.theme.ShardCyan
import com.example.ui.theme.TerracedCard
import com.example.ui.theme.VolcanicSurface
import com.example.ui.theme.WarmParchmentText

/**
 * Roguelite Prestige Doctrine Selector: pick 1 of 3 run-defining strategies after Prestige (or switch anytime).
 */
@Composable
fun DoctrineSelectionDialog(
    currentDoctrine: ExpeditionDoctrine,
    onSelectDoctrine: (ExpeditionDoctrine) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TerracedCard,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = GoldJackpot)
                Text(
                    text = "Scegli Dottrina Epoca",
                    style = MaterialTheme.typography.titleLarge,
                    color = WarmParchmentText,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 470.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Ogni Dottrina trasforma il ritmo della spedizione con un grande vantaggio e un compromesso tattico:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSage
                )

                ExpeditionDoctrine.selectableDoctrines.forEach { doc ->
                    val accent = Color(doc.accentHex)
                    val isSelected = currentDoctrine == doc
                    val shape = RoundedCornerShape(14.dp)
                    Surface(
                        color = VolcanicSurface,
                        shape = shape,
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.2.dp,
                            color = if (isSelected) accent else accent.copy(alpha = 0.50f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .clickable { onSelectDoctrine(doc) }
                            .testTag("select_doctrine_${doc.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = doc.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = WarmParchmentText,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    color = accent.copy(alpha = 0.20f),
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.7f))
                                ) {
                                    Text(
                                        text = if (isSelected) "ATTIVA" else doc.badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "PRO: ${doc.pros}",
                                style = MaterialTheme.typography.labelMedium,
                                color = BioEmerald,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "CONTRO: ${doc.cons}",
                                style = MaterialTheme.typography.labelSmall,
                                color = OverclockCrimson.copy(alpha = 0.92f)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Mantieni Attuale", color = MutedSage, fontWeight = FontWeight.Bold)
            }
        }
    )
}

/**
 * Welcome-Back Real Offline Expedition Progress Dialog (computed from Rover/Driller/Drone fleet while app was closed!).
 */
@Composable
fun OfflineEarningsDialog(
    report: OfflineEarningsReport,
    onCollect: () -> Unit
) {
    val hours = report.elapsedSeconds / 3600L
    val minutes = (report.elapsedSeconds % 3600L) / 60L
    val timeText = when {
        hours > 0L -> "${hours}h ${minutes}m"
        else -> "${minutes.coerceAtLeast(1L)} min"
    }

    AlertDialog(
        onDismissRequest = onCollect,
        containerColor = TerracedCard,
        icon = {
            Icon(
                imageVector = Icons.Filled.Schedule,
                contentDescription = null,
                tint = GoldJackpot,
                modifier = Modifier.size(34.dp)
            )
        },
        title = {
            Text(
                text = "RAPPORTO SPEDIZIONE OFFLINE",
                style = MaterialTheme.typography.titleMedium,
                color = GoldJackpot,
                fontWeight = FontWeight.Black
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Mentre eri assente ($timeText), la tua flotta di ${report.fleetCount} unità autonome ha continuato a estrarre sul pianeta!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CrispFrost
                )
                TactileGamePlaque(
                    cornerRadius = 14.dp,
                    accentRim = BioEmerald,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Crediti Raccolti", style = MaterialTheme.typography.labelLarge, color = MutedSage)
                            Text(
                                text = "+${NumberFormatter.formatCash(report.earnedCash)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = GoldJackpot,
                                fontWeight = FontWeight.Black
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Carote Estratte", style = MaterialTheme.typography.labelLarge, color = MutedSage)
                            Text(
                                text = "+${NumberFormatter.formatCompact(report.harvestedCarrots, 0)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = BioEmerald,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onCollect,
                colors = ButtonDefaults.buttonColors(containerColor = BioEmerald, contentColor = ObsidianVoid),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("collect_offline_earnings_button")
            ) {
                Text("Riscuoti Bottino", fontWeight = FontWeight.Black)
            }
        }
    )
}

/**
 * Tab 3 inside TrophiesModalDialog: Today's Daily Planet Challenge launcher + 5 Unlockable 3D Laser Skins!
 */
@Composable
fun DailyChallengeAndSkinsTabContent(
    uiState: BitHarvestUiState,
    onStartDailyChallenge: () -> Unit,
    onEquipLaserSkin: (LaserSkin) -> Unit
) {
    val daily = uiState.dailyChallenge
    val rule = daily.rule
    val ruleAccent = Color(rule.accentHex)
    val save = uiState.save
    val equippedSkin = uiState.equippedLaserSkin

    val ctx = androidx.compose.ui.platform.LocalContext.current
    val today = GameCatalog.currentEpochDay()
    val usedAttemptToday = com.example.data.DailyAttemptPrefs.hasUsedTodayAttempt(ctx, today)
    val canStartToday = !daily.active && !daily.completedToday && !usedAttemptToday

    // 1. Daily Planet Challenge Card
    TactileGamePlaque(
        cornerRadius = 15.dp,
        accentRim = ruleAccent,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Stars, contentDescription = null, tint = ruleAccent, modifier = Modifier.size(18.dp))
                    Text(
                        text = "SFIDA DEL GIORNO (1/GIORNO)",
                        style = MaterialTheme.typography.labelLarge,
                        color = ruleAccent,
                        fontWeight = FontWeight.Black,
                        maxLines = 1
                    )
                }
                Surface(
                    color = when {
                        daily.completedToday -> BioEmerald.copy(alpha = 0.22f)
                        usedAttemptToday -> Color(0xFF3A1A1F)
                        else -> ruleAccent.copy(alpha = 0.20f)
                    },
                    shape = CircleShape,
                    border = BorderStroke(
                        1.dp,
                        when {
                            daily.completedToday -> BioEmerald
                            usedAttemptToday -> Color(0xFFFF436B)
                            else -> ruleAccent
                        }
                    )
                ) {
                    Text(
                        text = when {
                            daily.completedToday -> "COMPLETATA ✓"
                            usedAttemptToday -> "ESAURITA"
                            else -> rule.badge
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            daily.completedToday -> BioEmerald
                            usedAttemptToday -> Color(0xFFFF436B)
                            else -> ruleAccent
                        },
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                text = rule.title,
                style = MaterialTheme.typography.titleMedium,
                color = WarmParchmentText,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = rule.description,
                style = MaterialTheme.typography.bodySmall,
                color = CrispFrost.copy(alpha = 0.88f)
            )
            Text(
                text = "Obiettivo: 65% in 90s (calibrata sul tuo DPS, 1 sola possibilità oggi!) • Premi: +5 💎 Bit-Shard, +35+ ⚡ Prestigio, 1 Skin Laser & Buff Campione 24h (+25% $, +15% DMG)!",
                style = MaterialTheme.typography.labelSmall,
                color = GoldJackpot,
                fontWeight = FontWeight.SemiBold
            )

            TactileBevelButton(
                enabled = canStartToday,
                onClick = {
                    com.example.data.DailyAttemptPrefs.markAttemptUsedToday(ctx, today)
                    onStartDailyChallenge()
                },
                topColor = ruleAccent,
                bottomColor = ruleAccent.copy(alpha = 0.72f),
                cornerRadius = 13.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("launch_daily_challenge_button")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = if (canStartToday) ObsidianVoid else MutedSage, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when {
                        daily.active -> "SFIDA GIÀ IN CORSO"
                        daily.completedToday -> "VINTA OGGI ✓ • BUFF 24H ATTIVO"
                        usedAttemptToday -> "TENTATIVO ESAURITO • TORNA DOMANI"
                        else -> "AVVIA SFIDA (1 TENTATIVO OGGI)"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (canStartToday) ObsidianVoid else MutedSage,
                    fontWeight = FontWeight.Black,
                    maxLines = 1
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(4.dp))

    // 2. 5 Unlockable 3D Orbital Laser Beam Skins
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Skin Raggio Laser 3D",
            style = MaterialTheme.typography.titleMedium,
            color = WarmParchmentText,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = "${LaserSkin.entries.count { GameCatalog.isLaserSkinUnlocked(save, it) }}/${LaserSkin.entries.size}",
            style = MaterialTheme.typography.labelLarge,
            color = ShardCyan,
            fontWeight = FontWeight.Bold
        )
    }

    LaserSkin.entries.forEach { skin ->
        val unlocked = GameCatalog.isLaserSkinUnlocked(save, skin)
        val equipped = equippedSkin == skin
        val skinColor = Color(skin.accentHex)
        val cardShape = RoundedCornerShape(14.dp)

        Surface(
            color = VolcanicSurface,
            shape = cardShape,
            border = BorderStroke(
                width = if (equipped) 1.8.dp else 1.dp,
                color = when {
                    equipped -> skinColor
                    unlocked -> skinColor.copy(alpha = 0.45f)
                    else -> HairlineBorder
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .clickable(enabled = unlocked && !equipped) { onEquipLaserSkin(skin) }
                .testTag("equip_skin_${skin.name.lowercase()}")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Live glowing laser beam swatch
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    if (unlocked) skinColor else MutedSage.copy(alpha = 0.35f),
                                    PlaqueInnerSlot
                                )
                            )
                        )
                        .border(1.5.dp, if (unlocked) skinColor else HairlineBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (unlocked) Icons.Filled.Bolt else Icons.Filled.Lock,
                        contentDescription = null,
                        tint = if (unlocked) Color.White else MutedSage,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = skin.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (unlocked) WarmParchmentText else MutedSage,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (unlocked) "Raggio orbitale & anello 3D personalizzati" else "Sblocco: ${skin.unlockHint}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (unlocked) skinColor.copy(alpha = 0.90f) else MutedSage,
                        maxLines = 2
                    )
                }

                Surface(
                    color = when {
                        equipped -> skinColor
                        unlocked -> skinColor.copy(alpha = 0.18f)
                        else -> PlaqueInnerSlot
                    },
                    shape = CircleShape,
                    border = BorderStroke(1.dp, if (unlocked) skinColor.copy(alpha = 0.75f) else HairlineBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (equipped) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = ObsidianVoid, modifier = Modifier.size(13.dp))
                        }
                        Text(
                            text = when {
                                equipped -> "ATTIVA"
                                unlocked -> "USA"
                                else -> "BLOCCATA"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                equipped -> ObsidianVoid
                                unlocked -> skinColor
                                else -> MutedSage
                            },
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
