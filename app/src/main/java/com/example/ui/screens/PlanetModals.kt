package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import com.example.ui.components.TactileGameProgressBar
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.example.audio.AudioSettings
import com.example.data.ExpeditionDoctrine
import com.example.data.GameCatalog
import com.example.data.LaserSkin
import com.example.data.LoreCatalog
import com.example.data.LoreChapter
import com.example.data.NumberFormatter
import com.example.engine3d.CarrotSpriteAtlas
import com.example.game.BitHarvestUiState
import com.example.game.CarrotTier
import com.example.game.CloudSyncStatus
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
import java.util.Locale

@Composable
fun PrestigeModalDialog(
    uiState: BitHarvestUiState,
    onPerformPrestige: () -> Unit,
    onPurchaseTalent: (String) -> Unit,
    onOpenDoctrinePicker: () -> Unit,
    onDismiss: () -> Unit
) {
    val save = uiState.save
    val planet = uiState.currentPlanet
    val pendingPts = uiState.pendingPrestigePoints
    val canPrestige = uiState.canPrestigeNow && pendingPts > 0L
    val totalMult = GameCatalog.totalPrestigeMultiplier(save)
    var confirmPrestige by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TerracedCard,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Public, contentDescription = null, tint = BioEmerald)
                Text(
                    text = "Prestigio & Talenti",
                    style = MaterialTheme.typography.titleLarge,
                    color = CrispFrost,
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
                Surface(
                    color = VolcanicSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BioEmerald.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Prestigio #${save.hardForkCount} • ${NumberFormatter.formatCompact(save.quantumCores.toDouble(), 0)} punti disponibili",
                            style = MaterialTheme.typography.labelLarge,
                            color = GoldJackpot,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Moltiplicatore globale attivo: ${NumberFormatter.formatMultiplier(totalMult)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BioEmerald
                        )
                        Text(
                            text = "Su ${planet.name}: +${NumberFormatter.formatCompact(planet.prestigePerPercent.toDouble(), 0)} punti ogni 1% + ${NumberFormatter.formatCompact(planet.fullClearBonus.toDouble(), 0)} al 100%.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSage
                        )
                    }
                }

                Button(
                    onClick = { confirmPrestige = true },
                    enabled = canPrestige,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldJackpot,
                        contentColor = ObsidianVoid,
                        disabledContainerColor = VolcanicSurface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("confirm_prestige_trigger_button")
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (canPrestige) {
                            "PRESTIGIO (+${NumberFormatter.formatCompact(pendingPts.toDouble(), 0)} PT)"
                        } else {
                            "RAGGIUNGI IL 25% SU VIRIDIA"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                // Active Expedition Doctrine Card (Roguelite run modifier!)
                val activeDoc = uiState.activeDoctrine
                val docAccent = Color(activeDoc.accentHex)
                Surface(
                    color = VolcanicSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.2.dp, docAccent.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 11.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "DOTTRINA: ${activeDoc.title}",
                                style = MaterialTheme.typography.labelLarge,
                                color = docAccent,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = activeDoc.pros,
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSage,
                                maxLines = 2
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onOpenDoctrinePicker()
                            },
                            border = BorderStroke(1.dp, docAccent),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("open_doctrine_picker_button")
                        ) {
                            Text(
                                text = if (activeDoc == ExpeditionDoctrine.STANDARD) "Scegli" else "Cambia",
                                style = MaterialTheme.typography.labelMedium,
                                color = docAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Text(
                    text = "Talenti Quantistici Permanenti",
                    style = MaterialTheme.typography.titleMedium,
                    color = CrispFrost
                )

                GameCatalog.prestigeTalents.forEach { talent ->
                    val lvl = save.upgradeLevel(talent.id)
                    val cost = GameCatalog.prestigeTalentCost(talent, lvl)
                    val maxed = lvl >= talent.maxLevel
                    val canAfford = !maxed && save.quantumCores >= cost

                    Surface(
                        color = VolcanicSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (canAfford) GoldJackpot else HairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Bolt, contentDescription = null, tint = GoldJackpot, modifier = Modifier.size(20.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "${talent.title} (Lv $lvl/${talent.maxLevel})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CrispFrost,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = talent.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedSage,
                                    maxLines = 2
                                )
                                Text(
                                    text = talent.effectFormatter(lvl),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BioEmerald,
                                    maxLines = 1
                                )
                            }
                            Button(
                                onClick = { onPurchaseTalent(talent.id) },
                                enabled = canAfford,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GoldJackpot,
                                    contentColor = ObsidianVoid,
                                    disabledContainerColor = TerracedCard
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .defaultMinSize(minWidth = 68.dp)
                            ) {
                                Text(
                                    text = if (maxed) "MAX" else NumberFormatter.formatCompact(cost.toDouble(), 0),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Chiudi", color = BioEmerald, fontWeight = FontWeight.Bold)
            }
        }
    )

    if (confirmPrestige) {
        val nextP = save.hardForkCount + 1L
        val unlock = GameCatalog.prestigeMilestones.firstOrNull { it.requiredPrestige == nextP }
        AlertDialog(
            onDismissRequest = { confirmPrestige = false },
            containerColor = VolcanicSurface,
            title = {
                Text("Avvia Prestigio #$nextP", color = GoldJackpot, style = MaterialTheme.typography.titleLarge)
            },
            text = {
                Text(
                    text = buildString {
                        append("Tornerai su Viridia Prime con crediti e potenziamenti azzerati, incassando +${NumberFormatter.formatCompact(pendingPts.toDouble(), 0)} Punti Prestigio permanenti.\n\n")
                        if (unlock != null) {
                            append("SBLOCCO IMMEDIATO: ${unlock.title} — ${unlock.description}\n\n")
                        }
                        append("Talenti Permanenti e Reliquie Perdute non si perdono mai.")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = CrispFrost
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmPrestige = false
                        onPerformPrestige()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldJackpot, contentColor = ObsidianVoid)
                ) {
                    Text("Conferma", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmPrestige = false }) {
                    Text("Annulla", color = MutedSage)
                }
            }
        )
    }
}

@Composable
fun TrophiesModalDialog(
    uiState: BitHarvestUiState,
    onOpenLoreChapter: (LoreChapter) -> Unit,
    onStartDailyChallenge: () -> Unit,
    onEquipLaserSkin: (LaserSkin) -> Unit,
    onDismiss: () -> Unit
) {
    val save = uiState.save
    val foundKeys = remember(uiState.relics) { uiState.relics.map { it.relicKey }.toSet() }
    val maxPlanetIdx = maxOf(
        uiState.currentPlanet.index,
        save.upgradeLevel(GameCatalog.KEY_MAX_PLANET_INDEX)
    )
    val unlockedLoreCount = LoreCatalog.unlockedChapterCount(maxPlanetIdx, save.storedCrystalRoots.toInt())
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Codex, 1 = Reliquie, 2 = Storia, 3 = Sfida & Skin

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TerracedCard,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Stars, contentDescription = null, tint = GoldJackpot)
                Text(
                    text = when (activeTab) {
                        0 -> "Codex Carote"
                        1 -> "Traguardi & Reliquie"
                        2 -> "Diario Spedizione"
                        else -> "Sfida & Skin Laser"
                    },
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
                    .heightIn(max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 5-Tab Switcher: Codex | Reliquie | Storia | Sfida | Medaglie
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val tabs = listOf(
                        Triple("Codex", HarvestAmber, "modal_tab_codex"),
                        Triple("Reliquie", GoldJackpot, "modal_tab_relics"),
                        Triple("Storia", ShardCyan, "modal_tab_lore"),
                        Triple("Sfida", MythicViolet, "modal_tab_daily"),
                        Triple("Medaglie", BioEmerald, "modal_tab_medals")
                    )
                    tabs.forEachIndexed { idx, (label, accent, tag) ->
                        val selected = activeTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    if (selected) accent.copy(alpha = 0.18f) else VolcanicSurface
                                )
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) accent.copy(alpha = 0.90f) else HairlineBorder,
                                    shape = RoundedCornerShape(11.dp)
                                )
                                .clickable { activeTab = idx }
                                .testTag(tag),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .fillMaxWidth(0.55f)
                                        .height(2.5.dp)
                                        .background(accent, RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp))
                                )
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) CrispFrost else MutedSage,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    if (activeTab == 0) {
                        // TAB 0: ILLUSTRATED CARROT CODEX (All 7 Species + True Rarities + Unique Abilities + Permanent Bonus!)
                        val bonusPct = uiState.discoveredCodexCount * 4
                        TactileGamePlaque(
                            cornerRadius = 14.dp,
                            accentRim = BioEmerald,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(11.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "Bonus Codex Permanente: +$bonusPct% Danno & Crediti",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = BioEmerald,
                                    fontWeight = FontWeight.Black
                                )
                                Text(
                                    text = "Ogni specie ha una rarità reale e un potere unico all'estrazione. Scoprile tutte per +32% permanente!",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedSage
                                )
                            }
                        }

                        CarrotTier.entries.forEach { tier ->
                            val count = uiState.codexHarvestCount(tier)
                            val discovered = count > 0L
                            val bmp = remember(tier) { CarrotSpriteAtlas.hudIconForTier(tier) }
                            val tierAccent = when (tier) {
                                CarrotTier.ROYAL_GOLD -> GoldJackpot
                                CarrotTier.SOLAR_RING -> HarvestAmber
                                CarrotTier.VOID -> Color(0xFFB388FF)
                                CarrotTier.PLASMA -> MythicViolet
                                CarrotTier.CRYO -> ShardCyan
                                CarrotTier.LIGHTNING -> Color(0xFFFFEE42)
                                CarrotTier.TWIN -> Color(0xFFFF7A2F)
                                CarrotTier.CLASSIC -> BioEmerald
                                CarrotTier.MAGMA -> Color(0xFFFF5722)
                                CarrotTier.BIO_SPORE -> Color(0xFF9BFF36)
                                CarrotTier.PRISM -> Color(0xFFFF7AE6)
                                CarrotTier.SUPERNOVA -> Color(0xFFFFF0A6)
                            }
                            val valText = if (tier.valueMultiplier >= 2.0 && tier.valueMultiplier % 1.0 == 0.0) {
                                "×${tier.valueMultiplier.toInt()}"
                            } else {
                                "×${String.format(Locale.US, "%.1f", tier.valueMultiplier)}"
                            }
                            val hpText = if (tier.hpMultiplier % 1f == 0f) {
                                "×${tier.hpMultiplier.toInt()} HP"
                            } else {
                                "×${String.format(Locale.US, "%.1f", tier.hpMultiplier)} HP"
                            }

                            TactileGamePlaque(
                                cornerRadius = 14.dp,
                                accentRim = if (discovered) tierAccent else HairlineBorder,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(50.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(PlaqueInnerSlot)
                                                .border(
                                                    1.5.dp,
                                                    if (discovered) tierAccent.copy(alpha = 0.80f) else HairlineBorder,
                                                    RoundedCornerShape(12.dp)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Image(
                                                bitmap = bmp,
                                                contentDescription = if (discovered) tier.label else "Specie sconosciuta",
                                                colorFilter = if (discovered) null else ColorFilter.tint(Color(0xFF0E1726)),
                                                modifier = Modifier
                                                    .size(42.dp)
                                                    .alpha(if (discovered) 1f else 0.72f)
                                            )
                                        }
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = if (discovered) tier.label else "Specie Sconosciuta",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (discovered) WarmParchmentText else MutedSage,
                                                    fontWeight = FontWeight.Black,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Surface(
                                                    color = tierAccent.copy(alpha = if (discovered) 0.22f else 0.12f),
                                                    shape = CircleShape,
                                                    border = BorderStroke(1.dp, tierAccent.copy(alpha = if (discovered) 0.7f else 0.35f))
                                                ) {
                                                    Text(
                                                        text = tier.rarityLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (discovered) tierAccent else tierAccent.copy(alpha = 0.75f),
                                                        fontWeight = FontWeight.Black,
                                                        maxLines = 1,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            val unlockPlanet = GameCatalog.planetAt(tier.minPlanetIndex)
                                            Text(
                                                text = if (discovered) {
                                                    "Valore $valText • $hpText • Raccolte: ${NumberFormatter.formatCompact(count.toDouble(), 0)} • +4%"
                                                } else {
                                                    "Dal Pianeta #${tier.minPlanetIndex + 1} (${unlockPlanet.name}) • Valore $valText • $hpText"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (discovered) BioEmerald else MutedSage
                                            )
                                        }
                                    }

                                    // Unique Ability Explanation Box
                                    Surface(
                                        color = PlaqueInnerSlot,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (discovered) tierAccent.copy(alpha = 0.42f) else HairlineBorder.copy(alpha = 0.55f)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 9.dp, vertical = 6.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (discovered) Icons.Filled.Bolt else Icons.Filled.Lock,
                                                    contentDescription = null,
                                                    tint = if (discovered) tierAccent else MutedSage,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = if (discovered) {
                                                        "Potere: ${tier.abilityTitle}"
                                                    } else {
                                                        "Potere Segreto (${tier.rarityLabel})"
                                                    },
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (discovered) tierAccent else MutedSage,
                                                    fontWeight = FontWeight.Black,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = if (discovered) {
                                                    tier.abilityDescription
                                                } else {
                                                    "Cerca questa carota ${tier.rarityLabel.lowercase()} vicino alle vene luminose del pianeta per sbloccarne la scheda completa."
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (discovered) WarmParchmentText.copy(alpha = 0.90f) else MutedSage
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else if (activeTab == 1) {
                        // TAB 1: PRESTIGE MILESTONES & LOST BITCOIN RELICS
                        Text(
                            text = "Boss Sconfitti: ${save.bestCombo} • Pianeti: ${save.storedCrystalRoots.toInt()}",
                            style = MaterialTheme.typography.labelLarge,
                            color = ShardCyan,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Traguardi Prestigio (${save.hardForkCount} completati)",
                            style = MaterialTheme.typography.titleMedium,
                            color = GoldJackpot,
                            fontWeight = FontWeight.ExtraBold
                        )

                        GameCatalog.prestigeMilestones.forEach { m ->
                            val unlocked = save.hardForkCount >= m.requiredPrestige
                            val accent = if (unlocked) BioEmerald else if (m.isUniqueWorldUnlock) MythicViolet else GoldJackpot
                            Surface(
                                color = VolcanicSurface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.5.dp, accent.copy(alpha = 0.65f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (unlocked) Icons.Filled.CheckCircle else if (m.isUniqueWorldUnlock) Icons.Filled.Stars else Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = m.title,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (unlocked) BioEmerald else WarmParchmentText,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(color = accent.copy(alpha = 0.2f), shape = CircleShape) {
                                                Text(
                                                    text = if (unlocked) "ATTIVO" else m.badge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = accent,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = m.description,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedSage
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "Reliquie Bitcoin Perdute (${foundKeys.size}/${GameCatalog.relics.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = ShardCyan,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Bonus attivo: +${(uiState.totalRelicBonus * 100).toInt()}% Danno & Valore",
                            style = MaterialTheme.typography.labelSmall,
                            color = BioEmerald,
                            fontWeight = FontWeight.Bold
                        )

                        GameCatalog.relics.forEach { relic ->
                            val unlocked = relic.key in foundKeys
                            val rColor = when (relic.rarity) {
                                "MITICO" -> OverclockCrimson
                                "LEGGENDARIO" -> GoldJackpot
                                "EPICO" -> MythicViolet
                                else -> ShardCyan
                            }
                            Surface(
                                color = VolcanicSurface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.5.dp, if (unlocked) rColor.copy(alpha = 0.65f) else HairlineBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (unlocked) Icons.Filled.AutoAwesome else Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = if (unlocked) rColor else MutedSage,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (unlocked) relic.title else "Segnale Sepolto #${relic.key.take(4).uppercase()}",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (unlocked) WarmParchmentText else MutedSage,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(color = rColor.copy(alpha = 0.18f), shape = CircleShape) {
                                                Text(
                                                    text = relic.rarity,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = rColor,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = if (unlocked) "${relic.flavor} (${relic.bonusLabel})" else "Sradica Carote Reali d'Oro o sconfiggi i Boss Planetari per recuperarla.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (unlocked) BioEmerald else MutedSage
                                        )
                                    }
                                }
                            }
                        }
                    } else if (activeTab == 2) {
                        // TAB 2: ILLUSTRATED 9-PLANET CAMPAIGN LORE DIARY (Prologue + 8 Interludes + Finale!)
                        val conqueredMain = minOf(save.storedCrystalRoots.toInt(), LoreCatalog.CAMPAIGN_PLANET_COUNT)
                        TactileGamePlaque(
                            cornerRadius = 14.dp,
                            accentRim = ShardCyan,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(11.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "Campagna Galattica: $conqueredMain/${LoreCatalog.CAMPAIGN_PLANET_COUNT} Pianeti Liberati",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ShardCyan,
                                    fontWeight = FontWeight.Black
                                )
                                Text(
                                    text = "Tocca qualsiasi capitolo sbloccato per rileggere la storia e rivedere le illustrazioni.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedSage
                                )
                            }
                        }

                        LoreCatalog.chapters.forEach { chapter ->
                            val unlocked = chapter.id < unlockedLoreCount
                            val chAccent = Color(chapter.accentHex)
                            val cardShape = RoundedCornerShape(14.dp)
                            Surface(
                                color = VolcanicSurface,
                                shape = cardShape,
                                border = BorderStroke(
                                    1.2.dp,
                                    if (unlocked) chAccent.copy(alpha = 0.72f) else HairlineBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(cardShape)
                                    .clickable(enabled = unlocked) { onOpenLoreChapter(chapter) }
                                    .testTag("lore_diary_item_${chapter.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(86.dp)
                                            .aspectRatio(16f / 9f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(PlaqueInnerSlot)
                                            .border(1.dp, if (unlocked) chAccent.copy(alpha = 0.6f) else HairlineBorder, RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (unlocked) {
                                            val previewPainter = if (LocalInspectionMode.current) {
                                                painterResource(chapter.imageRes)
                                            } else null
                                            AsyncImage(
                                                model = chapter.imageRes,
                                                contentDescription = chapter.title,
                                                placeholder = previewPainter,
                                                error = previewPainter,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Filled.Lock,
                                                contentDescription = "Capitolo bloccato",
                                                tint = MutedSage,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = chapter.chapterTag,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (unlocked) chAccent else MutedSage,
                                            fontWeight = FontWeight.Black,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (unlocked) chapter.title else "Capitolo Sconosciuto",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (unlocked) WarmParchmentText else MutedSage,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (unlocked) "${chapter.planetName} • Tocca per leggere" else "Raggiungi ${chapter.planetName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (unlocked) BioEmerald else MutedSage,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    } else if (activeTab == 3) {
                        // TAB 3: DAILY PLANET CHALLENGE & 3D LASER SKINS!
                        DailyChallengeAndSkinsTabContent(
                            uiState = uiState,
                            onStartDailyChallenge = {
                                onDismiss()
                                onStartDailyChallenge()
                            },
                            onEquipLaserSkin = onEquipLaserSkin
                        )
                    } else {
                        // TAB 4: MEDAGLIE & RICONOSCIMENTI (Bronze / Silver / Gold / Platinum with permanent bonuses!)
                        val unlockedTotal = com.example.data.MedalsCatalog.unlockedCount(save)
                        val dmgBonusPct = ((com.example.data.MedalsCatalog.totalDamageMultiplier(save) - 1.0) * 100.0).toInt()
                        val cashBonusPct = ((com.example.data.MedalsCatalog.totalCashMultiplier(save) - 1.0) * 100.0).toInt()
                        val critBonusPct = (com.example.data.MedalsCatalog.totalCritBonus(save) * 100f).toInt()

                        Surface(
                            color = PlaqueInnerSlot,
                            shape = RoundedCornerShape(13.dp),
                            border = BorderStroke(1.dp, BioEmerald.copy(alpha = 0.65f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "MEDAGLIE CONQUISTATE: $unlockedTotal / ${com.example.data.MedalsCatalog.medals.size}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = GoldJackpot,
                                    fontWeight = FontWeight.Black
                                )
                                Text(
                                    text = "Bonus attivi permanenti: +$dmgBonusPct% Danno • +$cashBonusPct% Crediti • +$critBonusPct% Critico",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BioEmerald,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        com.example.data.MedalsCatalog.medals.forEach { medal ->
                            val isEarned = medal.isUnlocked(save)
                            val frac = medal.progressFraction(save)
                            val curVal = medal.currentValueProvider(save).coerceAtMost(medal.targetValue)
                            val tierCol = Color(medal.tier.accentHex)
                            val rimCol = Color(medal.tier.rimHex)

                            Surface(
                                color = if (isEarned) Color(0xFF142235) else VolcanicSurface,
                                shape = RoundedCornerShape(13.dp),
                                border = BorderStroke(
                                    width = if (isEarned) 1.5.dp else 1.dp,
                                    color = if (isEarned) rimCol.copy(alpha = 0.85f) else HairlineBorder
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // Glowing Medal Emblem
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(if (isEarned) tierCol.copy(alpha = 0.22f) else PlaqueInnerSlot)
                                            .border(2.dp, if (isEarned) rimCol else HairlineBorder, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isEarned) Icons.Filled.EmojiEvents else Icons.Filled.Lock,
                                            contentDescription = medal.title,
                                            tint = if (isEarned) rimCol else MutedSage,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = medal.title,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (isEarned) WarmParchmentText else CrispFrost.copy(alpha = 0.80f),
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Surface(
                                                color = tierCol.copy(alpha = 0.20f),
                                                shape = CircleShape,
                                                border = BorderStroke(0.8.dp, tierCol)
                                            ) {
                                                Text(
                                                    text = if (isEarned) "${medal.tier.label} ✓" else medal.tier.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = rimCol,
                                                    fontWeight = FontWeight.Black,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${medal.description}  •  Premio: ${medal.bonusLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isEarned) BioEmerald else MutedSage
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            TactileGameProgressBar(
                                                progress = frac,
                                                fillTop = if (isEarned) rimCol else tierCol,
                                                fillBottom = tierCol,
                                                barHeight = 6.dp,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "${NumberFormatter.formatCompact(curVal, 0)}/${NumberFormatter.formatCompact(medal.targetValue, 0)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isEarned) GoldJackpot else MutedSage,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Chiudi", color = BioEmerald, fontWeight = FontWeight.ExtraBold)
            }
        }
    )
}

@Composable
fun SettingsModalDialog(
    uiState: BitHarvestUiState,
    audioSettings: AudioSettings,
    isGuestMode: Boolean,
    isInGame: Boolean,
    onUpdateAudioSettings: (AudioSettings) -> Unit,
    onResetCamera: (() -> Unit)? = null,
    onReturnToStart: (() -> Unit)? = null,
    onAuthAction: () -> Unit,
    onReplayTutorial: (() -> Unit)? = null,
    onResetGame: () -> Unit,
    onDismiss: () -> Unit
) {
    var showResetConfirm by remember { mutableStateOf(false) }
    val (syncIcon, syncLabel, syncColor) = when (uiState.syncStatus) {
        CloudSyncStatus.SYNCED -> Triple(Icons.Filled.CloudDone, "Cloud Google sincronizzato", BioEmerald)
        CloudSyncStatus.SAVING, CloudSyncStatus.LOADING -> Triple(Icons.Filled.CloudUpload, "Sincronizzazione…", HarvestAmber)
        CloudSyncStatus.LOCAL_GUEST -> Triple(Icons.Filled.CloudOff, "Modalità Locale (Ospite)", HarvestAmber)
        CloudSyncStatus.ERROR -> Triple(Icons.Filled.CloudOff, "Errore sincronizzazione cloud", OverclockCrimson)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TerracedCard,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Settings, contentDescription = null, tint = ShardCyan)
                Text("Impostazioni", style = MaterialTheme.typography.titleLarge, color = CrispFrost)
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
                // Audio & Soundtrack Section
                Surface(
                    color = VolcanicSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ShardCyan.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.MusicNote, contentDescription = null, tint = ShardCyan, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Colonna Sonora & Audio",
                                style = MaterialTheme.typography.labelLarge,
                                color = ShardCyan,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (isInGame) {
                            Text(
                                text = "Traccia attiva: Tema ${uiState.currentPlanet.name}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSage
                            )
                        }

                        SettingsToggleRow(
                            label = "Musica Planetaria",
                            checked = audioSettings.musicEnabled,
                            onCheckedChange = { onUpdateAudioSettings(audioSettings.copy(musicEnabled = it)) }
                        )

                        if (audioSettings.musicEnabled) {
                            Column {
                                Text(
                                    text = "Volume Musica: ${(audioSettings.musicVolume * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CrispFrost
                                )
                                Slider(
                                    value = audioSettings.musicVolume,
                                    onValueChange = { onUpdateAudioSettings(audioSettings.copy(musicVolume = it)) },
                                    colors = SliderDefaults.colors(
                                        thumbColor = BioEmerald,
                                        activeTrackColor = BioEmerald
                                    )
                                )
                            }
                        }

                        SettingsToggleRow(
                            label = "Effetti Sonori (SFX)",
                            checked = audioSettings.sfxEnabled,
                            onCheckedChange = { onUpdateAudioSettings(audioSettings.copy(sfxEnabled = it)) }
                        )

                        SettingsToggleRow(
                            label = "Vibrazione Aptica",
                            checked = audioSettings.hapticsEnabled,
                            onCheckedChange = { onUpdateAudioSettings(audioSettings.copy(hapticsEnabled = it)) }
                        )
                    }
                }

                // Controls Guide
                Surface(
                    color = VolcanicSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, HairlineBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Comandi Touch 3D", style = MaterialTheme.typography.labelLarge, color = BioEmerald)
                        Text(
                            text = "• 1 dito (tocca o trascina): Spara e spazza il Laser Orbitale su carote e Boss\n• 2 dita (trascina + pizzica): Ruota il pianeta a 360° e regola lo Zoom",
                            style = MaterialTheme.typography.labelSmall,
                            color = CrispFrost.copy(alpha = 0.88f)
                        )
                    }
                }

                // Cloud / Local Status
                Surface(
                    color = VolcanicSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, syncColor.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(syncIcon, contentDescription = null, tint = syncColor, modifier = Modifier.size(22.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(syncLabel, style = MaterialTheme.typography.labelLarge, color = syncColor)
                            Text(
                                text = "Carote: ${NumberFormatter.formatCompact(uiState.save.totalHarvested, 0)} • Boss: ${uiState.save.bestCombo}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSage
                            )
                        }
                    }
                }

                if (isInGame && onResetCamera != null) {
                    OutlinedButton(
                        onClick = {
                            onResetCamera()
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ShardCyan.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.CenterFocusStrong, contentDescription = null, tint = ShardCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Centra Visuale Pianeta", color = ShardCyan, fontWeight = FontWeight.Bold)
                    }
                }

                if (isInGame && onReturnToStart != null) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onReturnToStart()
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.Home, contentDescription = null, tint = CrispFrost, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Torna alla Pagina Start", color = CrispFrost, fontWeight = FontWeight.Bold)
                    }
                }

                if (onReplayTutorial != null) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onReplayTutorial()
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ShardCyan.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = ShardCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Rivedi Tutorial (Prof. Radice)", color = ShardCyan, fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onAuthAction()
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BioEmerald.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag(if (isGuestMode) "guest_sign_in_button" else "sign_out_button")
                ) {
                    Icon(
                        imageVector = if (isGuestMode) Icons.AutoMirrored.Filled.Login else Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        tint = BioEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isGuestMode) "Accedi con Google (Cloud)" else "Disconnetti Account Google",
                        color = BioEmerald,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = { showResetConfirm = true },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, OverclockCrimson.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("reset_game_button")
                ) {
                    Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = OverclockCrimson, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Azzera Partita da Zero", color = OverclockCrimson, fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Chiudi", color = BioEmerald, fontWeight = FontWeight.Bold)
            }
        }
    )

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = VolcanicSurface,
            title = { Text("Azzera tutto?", color = OverclockCrimson) },
            text = {
                Text(
                    "Ripartirai dal Pianeta 1 (Viridia Prime) con $10 e tutti i livelli e Prestigio azzerati.",
                    color = CrispFrost
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        onResetGame()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = OverclockCrimson, contentColor = Color.White)
                ) {
                    Text("Azzera Partita", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Annulla", color = MutedSage)
                }
            }
        )
    }
}

@Composable
private fun SettingsToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = CrispFrost
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianVoid,
                checkedTrackColor = BioEmerald
            )
        )
    }
}
