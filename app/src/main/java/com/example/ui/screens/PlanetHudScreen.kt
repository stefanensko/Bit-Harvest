package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PrecisionManufacturing
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioSettings
import com.example.data.ActiveSkillType
import com.example.data.BuyQuantity
import com.example.data.ExpeditionDoctrine
import com.example.data.GameCatalog
import com.example.data.NumberFormatter
import com.example.data.PlanetUpgradeSpec
import com.example.data.PlayerSave
import com.example.data.UpgradeGroup
import com.example.engine3d.CarrotSpriteAtlas
import com.example.engine3d.PlanetGLRenderer
import com.example.engine3d.PlanetWorldView
import com.example.game.ActiveBossState
import com.example.game.ActiveSkillsState
import com.example.game.BitHarvestUiState
import com.example.game.CarrotTier
import com.example.game.DailyChallengeState
import com.example.game.GoldenMeteorNode
import com.example.game.SectorCompletionEvent
import com.example.game.TargetInspectInfo
import com.example.ui.components.TactileBevelButton
import com.example.ui.components.TactileGamePlaque
import com.example.ui.components.TactileGameProgressBar
import com.example.ui.components.TactileSquareIconButton
import com.example.ui.components.UpgradeArtEmblem
import com.example.ui.theme.BioEmerald
import com.example.ui.theme.BioEmeraldLip
import com.example.ui.theme.CrispFrost
import com.example.ui.theme.GoldJackpot
import com.example.ui.theme.GoldJackpotLip
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HarvestAmber
import com.example.ui.theme.HarvestAmberLip
import com.example.ui.theme.MutedSage
import com.example.ui.theme.MythicViolet
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.OverclockCrimson
import com.example.ui.theme.OverclockCrimsonLip
import com.example.ui.theme.PlaqueBottomSurface
import com.example.ui.theme.PlaqueInnerSlot
import com.example.ui.theme.PlaqueRimGlow
import com.example.ui.theme.PlaqueTopSurface
import com.example.ui.theme.ShardCyan
import com.example.ui.theme.ShardCyanLip
import com.example.ui.theme.WarmParchmentText
import java.util.Locale

/**
 * Sleek OLED Dark Sci-Fi Game HUD:
 *  - Minimalist floating top currency pill + single-row glass action medallions (gives the 3D planet huge breathing room!)
 *  - Razor-slim orbital planet & active grid cell telemetry strip
 *  - Full-width unmistakable 3-section upgrade switcher ([LASER] [ROVER] [ECONOMIA]) + [x1/x5/x10/Max]
 *  - Bespoke vector/illustrated upgrade cards with instant 1-tap purchasing
 */
@Composable
fun PlanetHudScreen(
    uiState: BitHarvestUiState,
    audioSettings: AudioSettings,
    renderer: PlanetGLRenderer,
    onTouchBeamTarget: (Float?, Float?, Float?) -> Unit,
    onTouchHarvestPulse: (Float, Float, Float) -> Unit,
    onCameraSectorChanged: (Int) -> Unit,
    onSetBuyQuantity: (BuyQuantity) -> Unit,
    onPurchaseUpgrade: (String) -> Unit,
    onExecutePrestige: () -> Unit = {},
    onChallengeBoss: () -> Unit,
    onAdvancePlanet: () -> Unit,
    onActivateSkill: (ActiveSkillType) -> Unit,
    onExitDailyChallenge: () -> Unit,
    onToggleMute: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTrophies: () -> Unit,
    onOpenPrestige: () -> Unit,
    onActivateHybrid: (com.example.data.CarrotHybridRecipe) -> Unit = {},
    onClaimContract: (Long) -> Unit = {},
    onDismissPrestigeCameo: () -> Unit = {},
    tutorialResetNonce: Int = 0,
    onBackToStart: () -> Unit
) {
    var openTreeTab by remember { mutableStateOf<com.example.data.SkillTreeTab?>(null) }
    var showLabContractsDialog by remember { mutableStateOf(false) }
    var blackHoleRunning by remember { mutableStateOf(false) }
    val blackHoleProgress = remember { Animatable(0f) }
    LaunchedEffect(blackHoleRunning) {
        if (blackHoleRunning) {
            blackHoleProgress.snapTo(0f)
            blackHoleProgress.animateTo(1f, animationSpec = tween(2200))
            onExecutePrestige()
            blackHoleRunning = false
        }
    }
    val hudContext = androidx.compose.ui.platform.LocalContext.current
    var tutorialStep by remember(tutorialResetNonce) {
        mutableStateOf(
            if (!TutorialPrefs.isCompleted(hudContext)) {
                TutorialStep.ROTATE_CAMERA
            } else {
                TutorialStep.NONE
            }
        )
    }
    var carrotsAtHarvestStart by remember { mutableDoubleStateOf(uiState.save.storedCarrots) }
    var evoLevelsAtTreeStart by remember { mutableStateOf(0) }
    val totalEvoLevels = com.example.data.EvolutionCatalog.evoTreeNodes.sumOf {
        com.example.data.EvolutionCatalog.nodeLevel(uiState.save, it.id)
    }
    val firstUpgradeCost = remember(uiState.save) {
        com.example.data.EvolutionCatalog.evoTreeNodes
            .filter { com.example.data.EvolutionCatalog.isUnlocked(uiState.save, it) }
            .minOfOrNull { node ->
                com.example.data.EvolutionCatalog.costForNextLevel(
                    node,
                    com.example.data.EvolutionCatalog.nodeLevel(uiState.save, node.id)
                )
            } ?: 12.4
    }
    var planetCenterRoot by remember { mutableStateOf<androidx.compose.ui.geometry.Offset?>(null) }
    var evoButtonBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var contractsButtonBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var wandTipRoot by remember { mutableStateOf<androidx.compose.ui.geometry.Offset?>(null) }

    // Automatic blocking progression through Tutorial Steps 1 -> 2 -> 3 -> 4 (Contracts) -> 5 (Celebrate)
    LaunchedEffect(uiState.save.storedCarrots, uiState.save.cash, totalEvoLevels, tutorialStep) {
        when (tutorialStep) {
            TutorialStep.HARVEST_FIRST_CARROT -> {
                if (uiState.save.storedCarrots > carrotsAtHarvestStart + 0.45) {
                    val canAffordFirst = com.example.data.EvolutionCatalog.canAffordAnyInTab(
                        uiState.save, com.example.data.SkillTreeTab.EVOLUTION
                    )
                    tutorialStep = if (canAffordFirst) TutorialStep.OPEN_EVO_TREE else TutorialStep.EARN_FIRST_UPGRADE
                }
            }
            TutorialStep.EARN_FIRST_UPGRADE -> {
                if (com.example.data.EvolutionCatalog.canAffordAnyInTab(
                        uiState.save, com.example.data.SkillTreeTab.EVOLUTION
                    )
                ) {
                    tutorialStep = TutorialStep.OPEN_EVO_TREE
                }
            }
            TutorialStep.BUY_FIRST_NODE -> {
                if (totalEvoLevels > evoLevelsAtTreeStart) {
                    openTreeTab = null
                    tutorialStep = TutorialStep.EXPLAIN_CONTRACTS
                }
            }
            else -> Unit
        }
    }

    val laserBlockedByTutorial = tutorialStep == TutorialStep.ROTATE_CAMERA ||
        tutorialStep == TutorialStep.OPEN_EVO_TREE ||
        tutorialStep == TutorialStep.EXPLAIN_CONTRACTS ||
        tutorialStep == TutorialStep.CELEBRATE

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .onGloballyPositioned { coords ->
                val b = coords.boundsInRoot()
                planetCenterRoot = androidx.compose.ui.geometry.Offset(
                    x = b.left + b.width * 0.50f,
                    y = b.top + b.height * 0.44f
                )
            }
    ) {
        // 1. Full-Screen 60 FPS 3D Planet Viewport + 3D Floating Damage Numbers
        PlanetWorldView(
            bossActive = uiState.bossState?.active == true,
            lonSectors = uiState.currentPlanet.lonSectors,
            latBands = uiState.currentPlanet.latBands,
            damagePopups = uiState.damagePopups,
            renderer = renderer,
            onTouchBeamTarget = { x, y, z ->
                if (laserBlockedByTutorial) onTouchBeamTarget(null, null, null)
                else onTouchBeamTarget(x, y, z)
            },
            onTouchHarvestPulse = { x, y, z ->
                if (!laserBlockedByTutorial) onTouchHarvestPulse(x, y, z)
            },
            onCameraSectorChanged = onCameraSectorChanged,
            onUserRotatedCamera = {
                if (tutorialStep == TutorialStep.ROTATE_CAMERA) {
                    carrotsAtHarvestStart = uiState.save.storedCarrots
                    tutorialStep = TutorialStep.HARVEST_FIRST_CARROT
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Top Minimalist OLED Floating HUD
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Row 1: Compact Currency Pill (Left) + Single-Row Glass Action Medallions (Right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CurrencyHudPill(
                    uiState = uiState,
                    modifier = Modifier.weight(1f, fill = false)
                )

                Spacer(modifier = Modifier.width(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    TactileSquareIconButton(
                        icon = Icons.Filled.EmojiEvents,
                        iconTint = GoldJackpot,
                        accentRim = GoldJackpot.copy(alpha = 0.65f),
                        badgeColor = if (uiState.discoveredCodexCount > 0) HarvestAmber else null,
                        contentDescription = "Codex Carote e Reliquie",
                        testTag = "hud_trophies_button",
                        onClick = onOpenTrophies
                    )
                    TactileSquareIconButton(
                        icon = Icons.Filled.RestartAlt,
                        iconTint = if (uiState.canPrestigeNow) ObsidianVoid else MutedSage,
                        topColor = if (uiState.canPrestigeNow) GoldJackpot else PlaqueTopSurface,
                        bottomColor = if (uiState.canPrestigeNow) HarvestAmber else PlaqueBottomSurface,
                        accentRim = if (uiState.canPrestigeNow) GoldJackpot else PlaqueRimGlow,
                        contentDescription = "Prestigio",
                        testTag = "hud_prestige_button",
                        onClick = onOpenPrestige
                    )
                    TactileSquareIconButton(
                        icon = if (audioSettings.musicEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        iconTint = if (audioSettings.musicEnabled) ShardCyan else MutedSage,
                        accentRim = if (audioSettings.musicEnabled) ShardCyan.copy(alpha = 0.55f) else PlaqueRimGlow,
                        contentDescription = "Musica",
                        testTag = "hud_audio_button",
                        onClick = onToggleMute
                    )
                    TactileSquareIconButton(
                        icon = Icons.Filled.Settings,
                        iconTint = CrispFrost,
                        contentDescription = "Impostazioni",
                        testTag = "hud_settings_button",
                        onClick = onOpenSettings
                    )
                }
            }

            // Row 2: Slim Orbital Planet & Active Grid Cell Telemetry Bar (+ compact Home & Lab/Contracts buttons)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TactileSquareIconButton(
                    icon = Icons.Filled.Home,
                    iconTint = MutedSage,
                    contentDescription = "Torna a Start",
                    testTag = "hud_home_button",
                    onClick = onBackToStart
                )
                OrbitalTelemetryStrip(
                    uiState = uiState,
                    modifier = Modifier.weight(1f)
                )
                val readyContractsCount = uiState.contracts.count { it.isCompleted }
                Box(
                    modifier = Modifier.onGloballyPositioned { coords ->
                        contractsButtonBounds = coords.boundsInRoot()
                    }
                ) {
                    TactileSquareIconButton(
                        icon = Icons.Filled.AutoAwesome,
                        iconTint = if (readyContractsCount > 0) BioEmerald else if (uiState.activeHybrid != null) GoldJackpot else ShardCyan,
                        contentDescription = "Contratti e Lab Ibridi",
                        testTag = "hud_lab_contracts_button",
                        onClick = { showLabContractsDialog = true }
                    )
                    if (readyContractsCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(BioEmerald)
                                .border(1.2.dp, Color(0xFF06110B), CircleShape)
                        )
                    }
                }
            }

            // Live Daily Planet Challenge Countdown Banner (when active)
            if (uiState.dailyChallenge.active) {
                DailyChallengeLiveBanner(
                    daily = uiState.dailyChallenge,
                    clearedFraction = uiState.planetClearedFraction,
                    onExit = onExitDailyChallenge
                )
            }

            // Single-Slot Priority Contextual Status Bar (max ONE pill at a time — keeps the 3D planet 85%+ clear!)
            val activeBoss = uiState.bossState?.takeIf { it.active && !it.defeated }
            val activeEvent = uiState.activeOrbitalEvent
            when {
                activeBoss != null -> {
                    BossBattlePlaque(boss = activeBoss)
                }
                activeEvent != null -> {
                    val eventAccent = Color(activeEvent.type.accentHex)
                    Box(modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        TactileGamePlaque(
                            cornerRadius = 50.dp,
                            topColor = Color(0xFF1A102B),
                            bottomColor = Color(0xFF0D0817),
                            accentRim = eventAccent
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.Bolt, contentDescription = null, tint = eventAccent, modifier = Modifier.size(15.dp))
                                Text(
                                    text = "${activeEvent.type.title} (${activeEvent.type.badge}) • ${activeEvent.remainingSec.toInt()}s",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = eventAccent,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                uiState.isOverdriveActive -> {
                    Box(modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        TactileGamePlaque(
                            cornerRadius = 50.dp,
                            topColor = Color(0xFF472504),
                            bottomColor = Color(0xFF241102),
                            accentRim = GoldJackpot
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = GoldJackpot, modifier = Modifier.size(15.dp))
                                Text(
                                    text = "HYPER-OVERDRIVE ${NumberFormatter.formatMultiplier(com.example.data.EvolutionCatalog.overdriveMultiplier(uiState.save))} • ${uiState.overdriveRemainingSec.toInt()}s",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = GoldJackpot,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                uiState.goldenMeteor != null -> {
                    Box(modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        GoldenMeteorAlertPlaque(meteor = uiState.goldenMeteor)
                    }
                }
                uiState.marketSurge.active -> {
                    Box(modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        TactileGamePlaque(
                            cornerRadius = 50.dp,
                            topColor = Color(0xFF332106),
                            bottomColor = Color(0xFF1C1203),
                            accentRim = GoldJackpot
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.TrendingUp, contentDescription = null, tint = GoldJackpot, modifier = Modifier.size(14.dp))
                                Text(
                                    text = "MERCATO CALDO ${NumberFormatter.formatMultiplier(uiState.marketSurge.multiplier)} • ${uiState.marketSurge.remainingSec.toInt()}s",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = GoldJackpot,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                uiState.sectorCompletionEvent != null -> {
                    Box(modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        SectorClearedPlaque(event = uiState.sectorCompletionEvent)
                    }
                }
                uiState.bannerMessage != null -> {
                    Box(modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        TactileGamePlaque(
                            cornerRadius = 12.dp,
                            accentRim = BioEmerald
                        ) {
                            Text(
                                text = uiState.bannerMessage,
                                style = MaterialTheme.typography.labelMedium,
                                color = CrispFrost,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }

        // 3. Bottom Compact Solid Opaque Command Cockpit (100% readable over any bright planet!)
        val dockShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .clip(dockShape)
                .background(Color(0xFF0A0F1B))
                .border(1.dp, Color(0xFF283A5A), dockShape)
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Contextual Boss Challenge OR Next Planet Travel CTA
            if (uiState.canChallengeBossNow && uiState.currentPlanet.boss != null) {
                TactileBevelButton(
                    onClick = onChallengeBoss,
                    topColor = OverclockCrimson,
                    bottomColor = Color(0xFFBF1D44),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("challenge_boss_button")
                ) {
                    Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = "SFIDA IL BOSS: ${uiState.currentPlanet.boss.name}",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else if (uiState.canAdvancePlanet) {
                val isCampaignFinale = uiState.currentPlanet.index == com.example.data.LoreCatalog.CAMPAIGN_PLANET_COUNT - 1
                val nextSpec = GameCatalog.planetAt(uiState.currentPlanet.index + 1)
                TactileBevelButton(
                    onClick = onAdvancePlanet,
                    topColor = if (isCampaignFinale) GoldJackpot else BioEmerald,
                    bottomColor = if (isCampaignFinale) HarvestAmber else Color(0xFF10AD5C),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("advance_planet_button")
                ) {
                    Icon(
                        imageVector = if (isCampaignFinale) Icons.Filled.Stars else Icons.Filled.RocketLaunch,
                        contentDescription = null,
                        tint = ObsidianVoid,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = if (isCampaignFinale) {
                            "EPILOGO FINALE • SBLOCCA SETTORE Ω"
                        } else {
                            "WARP A ${nextSpec.name.uppercase()} (P#${nextSpec.planetNumber})"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = ObsidianVoid,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 3 Active Rechargeable Tactical Skills Bar (Impulso / Overclock / Magnete)
            ActiveSkillsBar(
                save = uiState.save,
                skills = uiState.activeSkills,
                onActivateSkill = onActivateSkill,
                onSelectSkillsTab = { openTreeTab = com.example.data.SkillTreeTab.EVOLUTION }
            )

            // Ultra-clean 2-Button Skill Tree Dock: [ALBERO EVOLUZIONE] & [ALBERO PRESTIGIO]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("direct_upgrade_strip"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val evoAff = com.example.data.EvolutionCatalog.canAffordAnyInTab(uiState.save, com.example.data.SkillTreeTab.EVOLUTION)
                val presAff = com.example.data.EvolutionCatalog.canAffordAnyInTab(uiState.save, com.example.data.SkillTreeTab.PRESTIGE) || uiState.canPrestigeNow

                val evoShape = RoundedCornerShape(14.dp)
                Box(
                    modifier = Modifier
                        .weight(1.35f)
                        .height(56.dp)
                        .onGloballyPositioned { coords ->
                            evoButtonBounds = coords.boundsInRoot()
                        }
                        .clip(evoShape)
                        .background(if (evoAff) Color(0xFF2B1C0E) else Color(0xFF121A2A))
                        .border(
                            width = if (evoAff) 1.6.dp else 1.dp,
                            color = if (evoAff) HarvestAmber else Color(0xFF2E3F61),
                            shape = evoShape
                        )
                        .clickable {
                            if (tutorialStep == TutorialStep.OPEN_EVO_TREE) {
                                evoLevelsAtTreeStart = totalEvoLevels
                                tutorialStep = TutorialStep.BUY_FIRST_NODE
                            }
                            openTreeTab = com.example.data.SkillTreeTab.EVOLUTION
                        }
                        .testTag("tree_evolution"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.padding(horizontal = 10.dp)
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = HarvestAmber, modifier = Modifier.size(18.dp))
                        Column {
                            Text(
                                text = "ALBERO EVOLUZIONE",
                                style = MaterialTheme.typography.labelMedium,
                                color = WarmParchmentText,
                                fontWeight = FontWeight.Black,
                                maxLines = 1
                            )
                            Text(
                                text = "💎 ${NumberFormatter.formatCompact(uiState.save.storedBitShards, 0)} Shard • Rami & Poteri",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (evoAff) HarvestAmber else MutedSage,
                                fontSize = 9.5.sp,
                                maxLines = 1
                            )
                        }
                    }
                    if (evoAff) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 6.dp, end = 6.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(BioEmerald)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .clip(evoShape)
                        .background(if (presAff) Color(0xFF2B2108) else Color(0xFF121A2A))
                        .border(
                            width = if (presAff) 1.6.dp else 1.dp,
                            color = if (presAff) GoldJackpot else Color(0xFF2E3F61),
                            shape = evoShape
                        )
                        .clickable { openTreeTab = com.example.data.SkillTreeTab.PRESTIGE }
                        .testTag("tree_prestige"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        Icon(Icons.Filled.Stars, contentDescription = null, tint = GoldJackpot, modifier = Modifier.size(18.dp))
                        Column {
                            Text(
                                text = "PRESTIGIO",
                                style = MaterialTheme.typography.labelMedium,
                                color = WarmParchmentText,
                                fontWeight = FontWeight.Black,
                                maxLines = 1
                            )
                            Text(
                                text = if (uiState.canPrestigeNow) {
                                    "+${NumberFormatter.formatCompact(uiState.pendingPrestigePoints.toDouble(), 0)} ⚡ Pronto!"
                                } else {
                                    "⚡ ${NumberFormatter.formatCompact(uiState.save.quantumCores.toDouble(), 0)} Punti"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (presAff) GoldJackpot else MutedSage,
                                fontSize = 9.5.sp,
                                maxLines = 1
                            )
                        }
                    }
                    if (presAff) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 6.dp, end = 6.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(GoldJackpot)
                        )
                    }
                }
            }
        }

        // Unmistakable Full-Screen 100% Planet Explosion Celebration Overlay!
        if (uiState.planetExplosionSec > 0.02f) {
            val prog = (1f - (uiState.planetExplosionSec / 2.6f)).coerceIn(0f, 1f)
            val flashAlpha = ((1f - prog * 2.6f).coerceIn(0f, 1f)) * 0.72f
            val ringAlpha = (1f - prog).coerceIn(0f, 1f)
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = androidx.compose.ui.geometry.Offset(size.width * 0.5f, size.height * 0.48f)
                    val maxR = size.maxDimension * 0.85f
                    if (flashAlpha > 0.01f) {
                        drawRect(color = Color(0xFFFFF4C2).copy(alpha = flashAlpha))
                    }
                    // 3 Expanding Supernova Shockwave Rings!
                    drawCircle(
                        color = GoldJackpot.copy(alpha = ringAlpha * 0.88f),
                        radius = maxR * (0.12f + prog * 0.95f),
                        center = center,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = (26f * ringAlpha).coerceAtLeast(3f))
                    )
                    drawCircle(
                        color = BioEmerald.copy(alpha = ringAlpha * 0.78f),
                        radius = maxR * (0.06f + prog * 0.72f),
                        center = center,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = (18f * ringAlpha).coerceAtLeast(2f))
                    )
                    drawCircle(
                        color = ShardCyan.copy(alpha = ringAlpha * 0.70f),
                        radius = maxR * (0.02f + prog * 0.50f),
                        center = center,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = (12f * ringAlpha).coerceAtLeast(2f))
                    )
                }
                TactileGamePlaque(
                    cornerRadius = 18.dp,
                    topColor = Color(0xEE2B1B05),
                    bottomColor = Color(0xEE140C02),
                    accentRim = GoldJackpot
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "💥 PIANETA CONQUISTATO AL 100%! 💥",
                            style = MaterialTheme.typography.titleMedium,
                            color = GoldJackpot,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = "${uiState.currentPlanet.name.uppercase()} LIBERATO!",
                            style = MaterialTheme.typography.labelMedium,
                            color = BioEmerald,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }

        // ==================== INTERACTIVE TUTORIAL (3D PROF. RADICE + SPOTLIGHT) ====================
        if (tutorialStep != TutorialStep.NONE && openTreeTab == null && !showLabContractsDialog && uiState.activeLoreChapter == null && !blackHoleRunning) {
            // 1. Darken the rest of the screen & make the target tab/button glow when an action must be tapped!
            when (tutorialStep) {
                TutorialStep.OPEN_EVO_TREE -> {
                    TutorialSpotlightOverlay(
                        targetRect = evoButtonBounds,
                        accent = BioEmerald,
                        wandTipRoot = wandTipRoot,
                        blockOutsideClicks = true
                    )
                }
                TutorialStep.EXPLAIN_CONTRACTS -> {
                    TutorialSpotlightOverlay(
                        targetRect = contractsButtonBounds,
                        accent = GoldJackpot,
                        wandTipRoot = wandTipRoot,
                        blockOutsideClicks = true
                    )
                }
                else -> Unit
            }

            // 2. Real-time 3D articulated Prof. Radice pointing mathematically at the exact target!
            when (tutorialStep) {
                TutorialStep.ROTATE_CAMERA -> {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 10.dp, vertical = 142.dp)
                    ) {
                        ProfRadiceSpeechCard(
                            stepBadge = "1/5",
                            title = "Oh, guarda che è rotondo.",
                            message = "Sono il Prof. Radice. Prima di fare danni, appoggia 2 DITA sul pianeta e giralo un po'. No, finché non lo muovi resto qui a fissarti.",
                            accent = ShardCyan,
                            wandTarget = WandTarget.PLANET_UP,
                            targetPointRoot = planetCenterRoot
                        )
                    }
                }
                TutorialStep.HARVEST_FIRST_CARROT -> {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 10.dp, vertical = 142.dp)
                    ) {
                        ProfRadiceSpeechCard(
                            stepBadge = "2/5",
                            title = "Strappa via quella roba.",
                            message = "Bravo, sai usare due dita. Adesso tieni premuto con 1 DITO su una carota lassù e guarda la barretta crollare finché non salta fuori dal terreno.",
                            accent = BioEmerald,
                            wandTarget = WandTarget.PLANET_UP,
                            targetPointRoot = planetCenterRoot
                        )
                    }
                }
                TutorialStep.EARN_FIRST_UPGRADE -> {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 10.dp, vertical = 142.dp)
                    ) {
                        ProfRadiceSpeechCard(
                            stepBadge = "3/5",
                            title = "Serve grana, mica chiacchiere.",
                            message = "Così ti voglio. Raccogli ancora un po' di carote finché non arrivi a ${NumberFormatter.formatCash(firstUpgradeCost)} (sei a ${NumberFormatter.formatCash(uiState.save.cash)}), poi ci divertiamo sul serio.",
                            accent = GoldJackpot,
                            wandTarget = WandTarget.PLANET_UP,
                            targetPointRoot = planetCenterRoot
                        )
                    }
                }
                TutorialStep.OPEN_EVO_TREE -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 10.dp, end = 10.dp, bottom = 92.dp),
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ProfRadiceSpeechCard(
                            stepBadge = "3/5",
                            title = "Finalmente due spicci in tasca.",
                            message = "Apri l'ALBERO EVOLUZIONE illuminato qui sotto. Senza potenziamenti fai il solletico a questo sasso.",
                            accent = BioEmerald,
                            wandTarget = WandTarget.EVO_DOWN_LEFT,
                            targetPointRoot = evoButtonBounds?.center,
                            onWandTipPositioned = { wandTipRoot = it }
                        )
                        BouncingTutorialArrow(
                            pointDown = true,
                            label = "TOCCA ALBERO EVOLUZIONE",
                            accent = BioEmerald,
                            modifier = Modifier.padding(start = 24.dp)
                        )
                    }
                }
                TutorialStep.EXPLAIN_CONTRACTS -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(top = 112.dp, start = 10.dp, end = 10.dp),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        BouncingTutorialArrow(
                            pointDown = false,
                            label = "TOCCA CONTRATTI & LAB",
                            accent = GoldJackpot,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        ProfRadiceSpeechCard(
                            stepBadge = "4/5",
                            title = "Lavori sporchi: i Contratti.",
                            message = "Vedi quel tasto illuminato lassù? Lì dentro hai sempre 3 Contratti tosti legati al pianeta attuale (più il mio Lab Ibridi). Chiudili per incassare Crediti, Bit-Shard e Prestigio extra: ogni volta che ne riscuoti uno te ne appioppo uno più cattivo. Toccalo ora!",
                            accent = GoldJackpot,
                            wandTarget = WandTarget.CONTRACTS_UP_RIGHT,
                            targetPointRoot = contractsButtonBounds?.center,
                            onWandTipPositioned = { wandTipRoot = it }
                        )
                    }
                }
                TutorialStep.CELEBRATE -> {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 14.dp)
                    ) {
                        ProfRadiceSpeechCard(
                            stepBadge = "5/5 • FATTO",
                            title = "Ok, te la cavi. Più o meno.",
                            message = "Ora spacca ogni spicchio al 100%, chiudi i Contratti, fai saltare in aria il pianeta e passa al prossimo. Quando poi farai il Prestigio... beh, ci rivediamo. Non rompere nulla.",
                            accent = GoldJackpot,
                            wandTarget = WandTarget.CENTER,
                            ctaLabel = "SPARIAMO!",
                            onCtaClick = {
                                TutorialPrefs.markCompleted(hudContext)
                                tutorialStep = TutorialStep.NONE
                            }
                        )
                    }
                }
                else -> Unit
            }
        }

        openTreeTab?.let { tab ->
            EvolutionTreeDialog(
                initialTab = tab,
                uiState = uiState,
                tutorialBuyGuide = (tutorialStep == TutorialStep.BUY_FIRST_NODE),
                onPurchaseNode = onPurchaseUpgrade,
                onSetBuyQuantity = onSetBuyQuantity,
                onExecutePrestige = {
                    openTreeTab = null
                    blackHoleRunning = true
                },
                onDismiss = {
                    openTreeTab = null
                    if (tutorialStep == TutorialStep.BUY_FIRST_NODE) {
                        tutorialStep = TutorialStep.OPEN_EVO_TREE
                    }
                }
            )
        }

        if (showLabContractsDialog) {
            LabAndContractsDialog(
                uiState = uiState,
                onClaimContract = onClaimContract,
                onActivateHybrid = onActivateHybrid,
                onDismiss = {
                    showLabContractsDialog = false
                    if (tutorialStep == TutorialStep.EXPLAIN_CONTRACTS) {
                        tutorialStep = TutorialStep.CELEBRATE
                    }
                }
            )
        }

        if (blackHoleRunning) {
            BlackHolePrestigeOverlay(progress = blackHoleProgress.value)
        }

        if (uiState.prestigeCameoCount > 0L && !blackHoleRunning) {
            ProfRadicePrestigeCameoOverlay(
                prestigeCount = uiState.prestigeCameoCount,
                onDismiss = onDismissPrestigeCameo
            )
        }
    }
}

@Composable
private fun CurrencyHudPill(
    uiState: BitHarvestUiState,
    modifier: Modifier = Modifier
) {
    val combo = uiState.comboFever
    val showHeat = combo.heat > 0.05f
    val emblemTier = when {
        uiState.marketSurge.active || combo.isFever -> CarrotTier.ROYAL_GOLD
        uiState.currentPlanet.hasBoss -> CarrotTier.SOLAR_RING
        else -> CarrotTier.CLASSIC
    }
    val emblemBmp = remember(emblemTier) { CarrotSpriteAtlas.hudIconForTier(emblemTier) }

    TactileGamePlaque(
        cornerRadius = 15.dp,
        accentRim = if (combo.isFever || uiState.marketSurge.active) GoldJackpot else HarvestAmber.copy(alpha = 0.72f),
        modifier = modifier.testTag("orbital_telemetry_capsule")
    ) {
        Column {
            Row(
                modifier = Modifier.padding(start = 7.dp, end = 11.dp, top = 5.dp, bottom = if (showHeat) 4.dp else 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(PlaqueInnerSlot)
                        .border(1.dp, HarvestAmber.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = emblemBmp,
                        contentDescription = "Crediti BitHarvest",
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    val smoothCash = rememberSmoothedDouble(uiState.save.cash)
                    val pulse = remember { Animatable(1f) }
                    LaunchedEffect(uiState.save.cash) {
                        // Soft "juice" bump whenever the balance jumps up noticeably
                        if (uiState.save.cash > smoothCash * 1.004 + 1.0) {
                            pulse.snapTo(1.09f)
                            pulse.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 380f))
                        }
                    }
                    Text(
                        text = NumberFormatter.formatCash(smoothCash),
                        style = MaterialTheme.typography.titleLarge,
                        color = WarmParchmentText,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.graphicsLayer {
                            scaleX = pulse.value
                            scaleY = pulse.value
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                        }
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        val subText = if (uiState.cashPerMinute > 0.5) {
                            "+${NumberFormatter.formatCash(uiState.cashPerMinute / 60.0)}/s"
                        } else {
                            "DMG ${NumberFormatter.formatCompact(uiState.effectiveDamagePerHit, 1)}"
                        }
                        Text(
                            text = subText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.cashPerMinute > 0.5) BioEmerald else HarvestAmber,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        if (showHeat) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(if (combo.isFever) GoldJackpot else Color(0xFF331D08))
                                    .padding(horizontal = 4.dp, vertical = 0.5.dp)
                                    .testTag("combo_fever_bar")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = if (combo.isFever) ObsidianVoid else HarvestAmber,
                                    modifier = Modifier.size(10.dp)
                                )
                                Text(
                                    text = NumberFormatter.formatMultiplier(combo.multiplier),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (combo.isFever) ObsidianVoid else GoldJackpot,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 9.5.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
            // Slim integrated Fever heat gauge along the bottom edge of the currency pill!
            if (showHeat) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(PlaqueInnerSlot)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(combo.heat.coerceIn(0.02f, 1f))
                            .height(3.dp)
                            .background(if (combo.isFever) GoldJackpot else HarvestAmber)
                    )
                }
            }
        }
    }
}

@Composable
private fun OrbitalTelemetryStrip(
    uiState: BitHarvestUiState,
    modifier: Modifier = Modifier
) {
    val planet = uiState.currentPlanet
    val planetFrac = uiState.planetClearedFraction.coerceIn(0f, 1f)
    val planetPctText = String.format(Locale.US, "%.0f%%", planetFrac * 100f)
    val cellFrac = uiState.activeCellClearedFraction.coerceIn(0f, 1f)
    val cellPctText = String.format(Locale.US, "%.0f%%", cellFrac * 100f)
    val cellDone = cellFrac >= 0.999f
    val totalFleet = GameCatalog.effectiveTotalFleetCount(uiState.save)
    val bases = GameCatalog.effectiveBaseCount(uiState.save)
    val doctrine = uiState.activeDoctrine

    TactileGamePlaque(
        cornerRadius = 13.dp,
        accentRim = if (cellDone) BioEmerald else PlaqueRimGlow,
        modifier = modifier.testTag("active_sector_progress")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "P${planet.planetNumber}",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldJackpot,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "${planet.name} $planetPctText",
                        style = MaterialTheme.typography.labelMedium,
                        color = CrispFrost,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    // Always-visible Rover & 3D Base automation telemetry badges
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(BioEmerald.copy(alpha = 0.16f))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                            .testTag("hud_rover_counter")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PrecisionManufacturing,
                            contentDescription = "Rover attivi",
                            tint = BioEmerald,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "$totalFleet",
                            style = MaterialTheme.typography.labelSmall,
                            color = BioEmerald,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(MythicViolet.copy(alpha = 0.18f))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                            .testTag("hud_base_counter")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Home,
                            contentDescription = "Basi 3D attive",
                            tint = MythicViolet,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "$bases",
                            style = MaterialTheme.typography.labelSmall,
                            color = MythicViolet,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }
                    if (doctrine != ExpeditionDoctrine.STANDARD) {
                        val docColor = Color(doctrine.accentHex)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(docColor.copy(alpha = 0.18f))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = doctrine.badge.take(4),
                                style = MaterialTheme.typography.labelSmall,
                                color = docColor,
                                fontWeight = FontWeight.Black,
                                fontSize = 9.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (cellDone) {
                        "Cella ${uiState.activeCellCode} 100% ✓"
                    } else {
                        "Cella ${uiState.activeCellCode} $cellPctText (${uiState.completedCellsCount}/${uiState.playableCellsCount})"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (cellDone) BioEmerald else ShardCyan,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            // Carrot counter + Procedural Planet Anomaly badge
            val totalCarrots = planet.totalCarrots
            val uprooted = uiState.save.storedCarrots.coerceIn(0.0, totalCarrots)
            val anom = planet.anomaly
            val anomColor = Color(anom.accentHex)
            Row(
                modifier = Modifier.fillMaxWidth().testTag("hud_carrot_counter"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "🥕 ${NumberFormatter.formatCompact(uprooted, 1)} / ${NumberFormatter.formatCompact(totalCarrots, 1)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = HarvestAmber,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(anomColor.copy(alpha = 0.16f))
                        .border(0.8.dp, anomColor.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = anom.shortBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = anomColor,
                        fontWeight = FontWeight.Black,
                        fontSize = 9.5.sp,
                        maxLines = 1
                    )
                }
                Text(
                    text = "Rim. ${NumberFormatter.formatCompact((totalCarrots - uprooted).coerceAtLeast(0.0), 1)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CrispFrost,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            TactileGameProgressBar(
                progress = cellFrac,
                fillTop = if (cellDone) BioEmerald else ShardCyan,
                fillBottom = if (cellDone) BioEmeraldLip else ShardCyanLip,
                barHeight = 5.dp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SciFiUpgradeCard(
    spec: PlanetUpgradeSpec,
    uiState: BitHarvestUiState,
    onBuy: () -> Unit,
    modifier: Modifier = Modifier
) {
    val save = uiState.save
    val level = save.upgradeLevel(spec.id)
    val isMaxed = level >= spec.maxLevel
    val (qtyToBuy, cost) = GameCatalog.calculateBulkPurchase(spec, level, save.cash, uiState.buyQuantity)
    val canAfford = !isMaxed && qtyToBuy > 0 && save.cash >= cost

    val accent = when (spec.id) {
        GameCatalog.UP_DAMAGE -> HarvestAmber
        GameCatalog.UP_CRIT -> OverclockCrimson
        GameCatalog.UP_RADIUS -> ShardCyan
        GameCatalog.UP_WORKERS -> BioEmerald
        GameCatalog.UP_DRILL_ROVERS -> HarvestAmber
        GameCatalog.UP_DRONE_ROVERS -> ShardCyan
        GameCatalog.UP_SPEED -> BioEmerald
        GameCatalog.UP_BASES -> MythicViolet
        GameCatalog.UP_VALUE -> GoldJackpot
        GameCatalog.UP_SKILL_PULSE -> ShardCyan
        GameCatalog.UP_SKILL_OVERCLOCK -> BioEmerald
        GameCatalog.UP_SKILL_MAGNET -> GoldJackpot
        else -> BioEmerald
    }

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val cardShape = RoundedCornerShape(12.dp)

    // Incremental feedback: affordable cards breathe, and a purchase makes the card "pop".
    val glow by rememberInfiniteTransition(label = "afford").animateFloat(
        initialValue = 0.45f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "affordGlow"
    )
    val buyPop = remember { Animatable(1f) }
    var lastLevel by remember { mutableStateOf(level) }
    LaunchedEffect(level) {
        if (level > lastLevel) {
            buyPop.snapTo(1.12f)
            buyPop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 420f))
        }
        lastLevel = level
    }

    Box(
        modifier = modifier
            .height(74.dp)
            .scale((if (pressed && canAfford) 0.96f else 1f) * buyPop.value)
            .clip(cardShape)
            .background(
                if (canAfford) Color(0xFF17243A) else Color(0xFF0F1727)
            )
            .border(
                width = if (canAfford) 1.6.dp else 1.dp,
                color = if (canAfford) accent.copy(alpha = glow) else Color(0xFF283856),
                shape = cardShape
            )
            .clickable(
                enabled = canAfford,
                interactionSource = interactionSource,
                indication = null,
                onClick = onBuy
            )
            .testTag("buy_${spec.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 7.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Row: Compact Emblem + Title + Level Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    UpgradeArtEmblem(
                        upgradeId = spec.id,
                        accent = accent,
                        active = canAfford || level > 0,
                        size = 20.dp
                    )
                    Text(
                        text = spec.shortTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (canAfford) WarmParchmentText else CrispFrost.copy(alpha = 0.80f),
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = "L$level",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (canAfford) accent else MutedSage,
                    fontWeight = FontWeight.Black,
                    fontSize = 9.5.sp,
                    maxLines = 1
                )
            }

            // Middle: Crisp Live Stat
            Text(
                text = spec.effectFormatter(level),
                style = MaterialTheme.typography.labelSmall,
                color = if (canAfford) accent else MutedSage,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 10.sp
            )

            // Bottom: 100% Solid High-Contrast Price Bar
            val pillShape = RoundedCornerShape(7.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(pillShape)
                    .background(if (canAfford) accent else Color(0xFF090E1A))
                    .border(
                        width = if (canAfford) 0.dp else 1.dp,
                        color = if (canAfford) Color.Transparent else Color(0xFF283856),
                        shape = pillShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when {
                        isMaxed -> "MAX"
                        level == 0 && qtyToBuy == 1 && (spec.group == UpgradeGroup.SKILLS || spec.group == UpgradeGroup.AUTOMATION) ->
                            "SBLOCCA ${NumberFormatter.formatCash(cost)}"
                        qtyToBuy > 1 -> "+$qtyToBuy • ${NumberFormatter.formatCash(cost)}"
                        else -> NumberFormatter.formatCash(cost)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (canAfford) ObsidianVoid else MutedSage,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(vertical = 2.5.dp, horizontal = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun GoldenMeteorAlertPlaque(meteor: GoldenMeteorNode) {
    val pulse = rememberInfiniteTransition(label = "meteorPulse")
    val glowAlpha by pulse.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "meteorAlpha"
    )
    TactileGamePlaque(
        cornerRadius = 13.dp,
        topColor = Color(0xFF342307),
        bottomColor = Color(0xFF1A1103),
        accentRim = GoldJackpot.copy(alpha = glowAlpha),
        modifier = Modifier
            .fillMaxWidth(0.80f)
            .testTag("golden_meteor_alert")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Filled.Stars, contentDescription = null, tint = GoldJackpot, modifier = Modifier.size(15.dp))
                    Text(
                        text = "CAPSULA DORATA • Cella ${meteor.cellCode}",
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldJackpot,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
                Text(
                    text = "${meteor.remainingSec.toInt()}s",
                    style = MaterialTheme.typography.labelMedium,
                    color = CrispFrost,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            TactileGameProgressBar(
                progress = meteor.hpFraction,
                fillTop = GoldJackpot,
                fillBottom = HarvestAmberLip,
                barHeight = 5.dp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SectorClearedPlaque(event: SectorCompletionEvent) {
    val pulseTransition = rememberInfiniteTransition(label = "sectorPulse")
    val borderAlpha by pulseTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(480), RepeatMode.Reverse),
        label = "sectorBorderAlpha"
    )
    TactileGamePlaque(
        cornerRadius = 50.dp,
        topColor = Color(0xFF0C2B1D),
        bottomColor = Color(0xFF06170F),
        accentRim = BioEmerald.copy(alpha = borderAlpha),
        modifier = Modifier.testTag("sector_cleared_toast")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = BioEmerald, modifier = Modifier.size(16.dp))
            Text(
                text = "CELLA ${event.cellCode} 100% (${event.completedCount}/${event.totalPlayableCells})",
                style = MaterialTheme.typography.labelMedium,
                color = CrispFrost,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(GoldJackpot)
                    .padding(horizontal = 7.dp, vertical = 1.5.dp)
            ) {
                Text(
                    text = "+${NumberFormatter.formatCash(event.bonusCash)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianVoid,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun BossBattlePlaque(boss: ActiveBossState) {
    TactileGamePlaque(
        cornerRadius = 14.dp,
        topColor = Color(0xFF2E0D19),
        bottomColor = Color(0xFF16060C),
        accentRim = OverclockCrimson,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("boss_battle_hud")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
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
                    Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = OverclockCrimson, modifier = Modifier.size(17.dp))
                    Text(
                        text = boss.spec.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = CrispFrost,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    boss.shields.forEach { sh ->
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = if (sh.alive) ShardCyan else HairlineBorder,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${boss.timeRemainingSec.toInt()}s",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (boss.timeRemainingSec < 15f) OverclockCrimson else GoldJackpot,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            TactileGameProgressBar(
                progress = boss.hpFraction,
                fillTop = if (boss.isShielded) ShardCyan else OverclockCrimson,
                fillBottom = if (boss.isShielded) ShardCyanLip else OverclockCrimsonLip,
                barHeight = 8.dp,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (boss.isShielded) {
                        "Distruggi i ${boss.activeShieldCount} Scudi Orbitanti!"
                    } else {
                        "SCUDI ROTTI — ATTACCA IL NUCLEO!"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (boss.isShielded) ShardCyan else GoldJackpot,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${NumberFormatter.formatCompact(boss.hp, 0)} / ${NumberFormatter.formatCompact(boss.maxHp, 0)} HP",
                    style = MaterialTheme.typography.labelSmall,
                    color = CrispFrost,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun TargetCarrotPlaque(target: TargetInspectInfo) {
    val (tierColor, tierLip) = when (target.tier) {
        CarrotTier.ROYAL_GOLD -> GoldJackpot to GoldJackpotLip
        CarrotTier.SOLAR_RING -> HarvestAmber to HarvestAmberLip
        CarrotTier.VOID -> Color(0xFFB388FF) to MythicViolet
        CarrotTier.PLASMA -> MythicViolet to MythicViolet
        CarrotTier.CRYO -> ShardCyan to ShardCyanLip
        CarrotTier.LIGHTNING -> Color(0xFFFFEE42) to HarvestAmberLip
        CarrotTier.TWIN -> Color(0xFFFF7A2F) to HarvestAmberLip
        CarrotTier.CLASSIC -> BioEmerald to BioEmeraldLip
        CarrotTier.MAGMA -> Color(0xFFFF5722) to OverclockCrimsonLip
        CarrotTier.BIO_SPORE -> Color(0xFF9BFF36) to BioEmeraldLip
        CarrotTier.PRISM -> Color(0xFFFF7AE6) to MythicViolet
        CarrotTier.SUPERNOVA -> Color(0xFFFFF0A6) to GoldJackpotLip
    }
    val frac = (target.hp / target.maxHp.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
    val spriteBmp = remember(target.tier) { CarrotSpriteAtlas.hudIconForTier(target.tier) }

    TactileGamePlaque(
        cornerRadius = 13.dp,
        accentRim = tierColor.copy(alpha = 0.78f),
        modifier = Modifier.fillMaxWidth(0.76f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Image(
                bitmap = spriteBmp,
                contentDescription = target.title,
                modifier = Modifier.size(28.dp)
            )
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
                        text = "${target.title} • ${target.tier.rarityLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tierColor,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${NumberFormatter.formatCompact(target.hp, 0)}/${NumberFormatter.formatCompact(target.maxHp, 0)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CrispFrost,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
                TactileGameProgressBar(
                    progress = frac,
                    fillTop = tierColor,
                    fillBottom = tierLip,
                    barHeight = 5.dp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ActiveSkillsBar(
    save: PlayerSave,
    skills: ActiveSkillsState,
    onActivateSkill: (ActiveSkillType) -> Unit,
    onSelectSkillsTab: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_skills_bar"),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ActiveSkillType.entries.forEach { skill ->
            val accent = Color(skill.accentHex)
            val lvl = GameCatalog.skillLevel(save, skill)
            val isUnlocked = lvl > 0
            val unlockSpec = GameCatalog.coreUpgrades.firstOrNull { it.id == skill.upgradeId }
            val unlockCost = if (unlockSpec != null) GameCatalog.upgradeCost(unlockSpec, 0) else 0.0
            val canAffordUnlock = !isUnlocked && save.cash >= unlockCost
            val totalDuration = GameCatalog.skillDurationForSave(save, skill)
            val totalCooldown = GameCatalog.skillCooldownForSave(save, skill).coerceAtLeast(1f)

            val isActive = isUnlocked && when (skill) {
                ActiveSkillType.ORBITAL_PULSE -> false
                ActiveSkillType.SWARM_OVERCLOCK -> skills.isOverclockActive
                ActiveSkillType.SOLAR_MAGNET -> skills.isMagnetActive
            }
            val activeRem = when (skill) {
                ActiveSkillType.ORBITAL_PULSE -> 0f
                ActiveSkillType.SWARM_OVERCLOCK -> skills.overclockRemainingSec
                ActiveSkillType.SOLAR_MAGNET -> skills.magnetRemainingSec
            }
            val cooldownRem = when (skill) {
                ActiveSkillType.ORBITAL_PULSE -> skills.pulseCooldownSec
                ActiveSkillType.SWARM_OVERCLOCK -> skills.overclockCooldownSec
                ActiveSkillType.SOLAR_MAGNET -> skills.magnetCooldownSec
            }
            val isReady = isUnlocked && when (skill) {
                ActiveSkillType.ORBITAL_PULSE -> skills.isPulseReady
                ActiveSkillType.SWARM_OVERCLOCK -> skills.isOverclockReady
                ActiveSkillType.SOLAR_MAGNET -> skills.isMagnetReady
            }
            val icon = when {
                !isUnlocked -> Icons.Filled.Lock
                skill == ActiveSkillType.ORBITAL_PULSE -> Icons.Filled.Bolt
                skill == ActiveSkillType.SWARM_OVERCLOCK -> Icons.Filled.PrecisionManufacturing
                else -> Icons.Filled.Stars
            }
            val fillFrac = when {
                !isUnlocked -> if (canAffordUnlock) 1f else 0f
                isActive && totalDuration > 0f -> (activeRem / totalDuration).coerceIn(0f, 1f)
                isReady -> 1f
                else -> (1f - cooldownRem / totalCooldown).coerceIn(0f, 1f)
            }
            val solidBg = when {
                !isUnlocked -> if (canAffordUnlock) Color(0xFF142636) else Color(0xFF0C1220)
                isActive -> when (skill) {
                    ActiveSkillType.ORBITAL_PULSE -> Color(0xFF0E2C3E)
                    ActiveSkillType.SWARM_OVERCLOCK -> Color(0xFF0D2E20)
                    ActiveSkillType.SOLAR_MAGNET -> Color(0xFF332709)
                }
                isReady -> Color(0xFF17243A)
                else -> Color(0xFF101727)
            }
            val shape = RoundedCornerShape(10.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(shape)
                    .background(solidBg)
                    .border(
                        width = if (isActive || isReady || canAffordUnlock) 1.4.dp else 1.dp,
                        color = when {
                            !isUnlocked && canAffordUnlock -> BioEmerald
                            !isUnlocked -> Color(0xFF22304A)
                            isActive -> accent
                            isReady -> accent
                            else -> Color(0xFF283856)
                        },
                        shape = shape
                    )
                    .clickable(enabled = !isUnlocked || isReady) {
                        if (!isUnlocked) {
                            if (canAffordUnlock) onActivateSkill(skill) else onSelectSkillsTab()
                        } else {
                            onActivateSkill(skill)
                        }
                    }
                    .testTag("skill_${skill.name.lowercase()}")
            ) {
                // Bottom charge/active progress bar
                if (fillFrac > 0f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth(fillFrac)
                            .height(3.dp)
                            .background(
                                when {
                                    !isUnlocked -> BioEmerald
                                    isActive || isReady -> accent
                                    else -> accent.copy(alpha = 0.55f)
                                }
                            )
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = skill.title,
                        tint = when {
                            !isUnlocked && canAffordUnlock -> BioEmerald
                            !isUnlocked -> MutedSage.copy(alpha = 0.72f)
                            isActive || isReady -> accent
                            else -> MutedSage
                        },
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        Text(
                            text = if (isUnlocked) "${skill.shortLabel} L$lvl" else skill.shortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isActive || isReady || canAffordUnlock) WarmParchmentText else CrispFrost.copy(alpha = 0.65f),
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                !isUnlocked -> NumberFormatter.formatCash(unlockCost)
                                isActive -> "ATTIVO ${activeRem.toInt()}s"
                                isReady -> "PRONTO"
                                else -> "${cooldownRem.toInt()}s"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                !isUnlocked && canAffordUnlock -> BioEmerald
                                !isUnlocked -> MutedSage
                                isActive -> GoldJackpot
                                isReady -> accent
                                else -> MutedSage
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyChallengeLiveBanner(
    daily: DailyChallengeState,
    clearedFraction: Float,
    onExit: () -> Unit
) {
    val accent = Color(daily.rule.accentHex)
    val totalSec = daily.timeRemainingSec.toInt().coerceAtLeast(0)
    val mins = totalSec / 60
    val secs = totalSec % 60
    val timeLabel = String.format(Locale.US, "%d:%02d", mins, secs)
    val pct = (clearedFraction * 100f).toInt().coerceIn(0, 100)
    val goalPct = (daily.goalFraction * 100f).toInt()
    val goalProgress = (clearedFraction / daily.goalFraction.coerceAtLeast(0.01f)).coerceIn(0f, 1f)

    TactileGamePlaque(
        cornerRadius = 13.dp,
        topColor = Color(0xFF1D122E),
        bottomColor = Color(0xFF0F091A),
        accentRim = if (daily.rewardClaimedThisRun) BioEmerald else accent,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_challenge_live_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                        text = if (daily.rewardClaimedThisRun) {
                            "SFIDA VINTA ✓ • ${daily.rule.title}"
                        } else {
                            "SFIDA: ${daily.rule.title} ($pct%/$goalPct%)"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (daily.rewardClaimedThisRun) BioEmerald else accent,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (totalSec <= 25) OverclockCrimson else GoldJackpot,
                        fontWeight = FontWeight.Black,
                        maxLines = 1
                    )
                }
                TactileGameProgressBar(
                    progress = goalProgress,
                    fillTop = if (daily.rewardClaimedThisRun) BioEmerald else accent,
                    fillBottom = if (daily.rewardClaimedThisRun) BioEmeraldLip else MythicViolet,
                    barHeight = 5.dp,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF3A101D))
                    .border(1.2.dp, OverclockCrimson, RoundedCornerShape(10.dp))
                    .clickable(onClick = onExit)
                    .padding(horizontal = 12.dp)
                    .testTag("exit_daily_challenge_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "ESCI",
                    style = MaterialTheme.typography.labelMedium,
                    color = CrispFrost,
                    fontWeight = FontWeight.Black,
                    maxLines = 1
                )
            }
        }
    }
}


/** Eases a fast-changing Double toward its target so counters roll up instead of snapping. */
@Composable
private fun rememberSmoothedDouble(target: Double): Double {
    var shown by remember { mutableDoubleStateOf(target) }
    val latest by rememberUpdatedState(target)
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { }
            val t = latest
            val diff = t - shown
            shown = if (kotlin.math.abs(diff) <= kotlin.math.max(0.5, kotlin.math.abs(t) * 1e-4)) t else shown + diff * 0.22
        }
    }
    return shown
}
