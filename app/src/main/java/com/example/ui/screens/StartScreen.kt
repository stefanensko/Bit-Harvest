package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.audio.AudioSettings
import com.example.data.NumberFormatter
import com.example.engine3d.CarrotSpriteAtlas
import com.example.game.BitHarvestUiState
import com.example.game.CarrotTier
import com.example.ui.components.TactileBevelButton
import com.example.ui.components.TactileGamePlaque
import com.example.ui.components.TactileSquareIconButton
import com.example.ui.theme.BioEmerald
import com.example.ui.theme.CrispFrost
import com.example.ui.theme.GameInkOutline
import com.example.ui.theme.GoldJackpot
import com.example.ui.theme.HarvestAmber
import com.example.ui.theme.MutedSage
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.OverclockCrimson
import com.example.ui.theme.PlaqueBottomSurface
import com.example.ui.theme.PlaqueTopSurface
import com.example.ui.theme.ShardCyan
import com.example.ui.theme.TerracedCard
import com.example.ui.theme.WarmParchmentText

@Composable
fun StartScreen(
    uiState: BitHarvestUiState,
    audioSettings: AudioSettings,
    isGuestMode: Boolean,
    onContinueGame: () -> Unit,
    onStartNewGame: () -> Unit,
    onStartDailyChallenge: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleMute: () -> Unit,
    onGoogleAuthClick: () -> Unit
) {
    var showNewGameConfirm by remember { mutableStateOf(false) }
    val isPreview = LocalInspectionMode.current
    val hasSave = uiState.isInitialized && uiState.hasExistingProgress
    val planet = uiState.currentPlanet
    val pct = (uiState.planetClearedFraction * 100f).toInt().coerceIn(0, 100)

    // Lively bobbing animation for the illustrated carrot parade
    val bobTransition = rememberInfiniteTransition(label = "carrotParadeBob")
    val bobA by bobTransition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(1350), RepeatMode.Reverse),
        label = "bobA"
    )
    val bobB by bobTransition.animateFloat(
        initialValue = 4f,
        targetValue = -4f,
        animationSpec = infiniteRepeatable(tween(1550), RepeatMode.Reverse),
        label = "bobB"
    )

    val paradeIcons = remember {
        listOf(
            CarrotTier.CRYO to 42.dp,
            CarrotTier.PLASMA to 48.dp,
            CarrotTier.CLASSIC to 62.dp,
            CarrotTier.SOLAR_RING to 48.dp,
            CarrotTier.ROYAL_GOLD to 44.dp
        ).map { (tier, sz) -> Triple(tier, sz, CarrotSpriteAtlas.hudIconForTier(tier)) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        // Full-bleed Planet Key Art Background
        AsyncImage(
            model = R.drawable.img_start_planet_1798371322706,
            contentDescription = "Pianeta 3D BitHarvest",
            contentScale = ContentScale.Crop,
            placeholder = if (isPreview) painterResource(R.drawable.img_start_planet_1798371322706) else null,
            error = if (isPreview) painterResource(R.drawable.img_start_planet_1798371322706) else null,
            modifier = Modifier.fillMaxSize()
        )

        // Warm deep-twilight vignette gradient so illustrated carrots & chunky buttons pop effortlessly
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.00f to ObsidianVoid.copy(alpha = 0.72f),
                        0.28f to Color.Transparent,
                        0.50f to ObsidianVoid.copy(alpha = 0.32f),
                        0.76f to ObsidianVoid.copy(alpha = 0.90f),
                        1.00f to ObsidianVoid.copy(alpha = 0.98f)
                    )
                )
        )

        // Top Bar: Handcrafted Cloud Status Plaque + Rounded-Square 3D Audio Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TactileGamePlaque(
                cornerRadius = 50.dp,
                accentRim = if (isGuestMode) HarvestAmber else BioEmerald
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (isGuestMode) Icons.Filled.CloudOff else Icons.Filled.CloudDone,
                        contentDescription = null,
                        tint = if (isGuestMode) HarvestAmber else BioEmerald,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isGuestMode) "Salvataggio Locale" else "Cloud: ${uiState.save.displayName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = WarmParchmentText,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            TactileSquareIconButton(
                icon = if (audioSettings.musicEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                iconTint = if (audioSettings.musicEnabled) BioEmerald else MutedSage,
                accentRim = if (audioSettings.musicEnabled) BioEmerald else Color.Transparent,
                contentDescription = if (audioSettings.musicEnabled) "Disattiva musica" else "Attiva musica",
                testTag = "start_audio_toggle",
                onClick = onToggleMute
            )
        }

        // Bottom-Centered Illustrated Carrot Parade + Title Lockup + Tactile 3D Buttons
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            // Illustrated 5-Carrot Hero Parade!
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                paradeIcons.forEachIndexed { idx, (tier, sz, bmp) ->
                    val yOff = if (idx % 2 == 0) bobA else bobB
                    Image(
                        bitmap = bmp,
                        contentDescription = tier.label,
                        modifier = Modifier
                            .size(sz)
                            .offset(y = yOff.dp)
                    )
                }
            }

            Text(
                text = "BITHARVEST",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.5.sp,
                    shadow = Shadow(GameInkOutline, Offset(0f, 5f), 6f)
                ),
                color = WarmParchmentText,
                textAlign = TextAlign.Center
            )

            Text(
                text = "Sradica 7 specie di carote cosmiche, scatena il Fever Laser e conquista i pianeti 3D.",
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSage,
                textAlign = TextAlign.Center
            )

            // Active saved expedition plaque
            if (hasSave) {
                TactileGamePlaque(
                    cornerRadius = 16.dp,
                    accentRim = BioEmerald,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SPEDIZIONE SALVATA",
                                style = MaterialTheme.typography.labelSmall,
                                color = BioEmerald,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = "Pianeta #${planet.planetNumber} • ${planet.name} ($pct%)",
                                style = MaterialTheme.typography.labelLarge,
                                color = WarmParchmentText,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = NumberFormatter.formatCash(uiState.save.cash),
                            style = MaterialTheme.typography.titleMedium,
                            color = GoldJackpot,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Primary Chunky 3D CTA: CONTINUA or GIOCA
            TactileBevelButton(
                onClick = onContinueGame,
                topColor = BioEmerald,
                bottomColor = Color(0xFF1BB85A),
                cornerRadius = 18.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag(if (hasSave) "start_continue_button" else "start_play_button")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = ObsidianVoid, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (hasSave) "CONTINUA" else "GIOCA",
                    style = MaterialTheme.typography.titleMedium,
                    color = ObsidianVoid,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
            }

            // Secondary Row: SFIDA DEL GIORNO + NUOVA + IMPOSTAZIONI
            val dailyRule = uiState.dailyChallenge.rule
            val dailyAccent = Color(dailyRule.accentHex)
            TactileBevelButton(
                onClick = onStartDailyChallenge,
                topColor = Color(0xFF231A38),
                bottomColor = Color(0xFF140F22),
                cornerRadius = 15.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("start_daily_challenge_button")
            ) {
                Icon(Icons.Filled.Stars, contentDescription = null, tint = dailyAccent, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (uiState.dailyChallenge.completedToday) {
                        "SFIDA DEL GIORNO: ${dailyRule.title} ✓"
                    } else {
                        "SFIDA DEL GIORNO: ${dailyRule.title}"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = WarmParchmentText,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (hasSave) {
                    TactileBevelButton(
                        onClick = { showNewGameConfirm = true },
                        topColor = PlaqueTopSurface,
                        bottomColor = PlaqueBottomSurface,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("start_new_game_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, tint = WarmParchmentText, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Nuova", color = WarmParchmentText, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    }
                }

                TactileBevelButton(
                    onClick = onOpenSettings,
                    topColor = PlaqueTopSurface,
                    bottomColor = PlaqueBottomSurface,
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("start_settings_button")
                ) {
                    Icon(Icons.Filled.Settings, contentDescription = null, tint = ShardCyan, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Impostazioni", color = CrispFrost, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }

            if (isGuestMode) {
                TextButton(
                    onClick = onGoogleAuthClick,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("start_google_signin_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Login,
                        contentDescription = null,
                        tint = GoldJackpot,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Accedi con Google per salvare nel Cloud",
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldJackpot,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showNewGameConfirm) {
        AlertDialog(
            onDismissRequest = { showNewGameConfirm = false },
            containerColor = TerracedCard,
            title = {
                Text("Avviare una nuova partita?", color = OverclockCrimson, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
            },
            text = {
                Text(
                    "I progressi attuali su ${planet.name} verranno azzerati e ripartirai dal Pianeta #1 (Viridia Prime).",
                    color = CrispFrost,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNewGameConfirm = false
                        onStartNewGame()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = OverclockCrimson, contentColor = Color.White)
                ) {
                    Text("Inizia da Zero", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewGameConfirm = false }) {
                    Text("Annulla", color = MutedSage)
                }
            }
        )
    }
}
