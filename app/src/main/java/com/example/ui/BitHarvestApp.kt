package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.audio.AudioSettingsStore
import com.example.audio.AudioTrackMode
import com.example.audio.PlanetAudioEngine
import com.example.auth.AuthScreen
import com.example.auth.signOutUser
import com.example.data.GameRepository
import com.example.data.LocalGuestStore
import com.example.engine3d.PlanetGLRenderer
import com.example.game.BitHarvestViewModel
import com.example.ui.screens.DoctrineSelectionDialog
import com.example.ui.screens.LoreInterludeOverlay
import com.example.ui.screens.OfflineEarningsDialog
import com.example.ui.screens.PlanetHudScreen
import com.example.ui.screens.PrestigeModalDialog
import com.example.ui.screens.SettingsModalDialog
import com.example.ui.screens.StartScreen
import com.example.ui.screens.TrophiesModalDialog
import com.example.ui.theme.BioEmerald
import com.example.ui.theme.GoldJackpot
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TerracedCard
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay

private enum class AppScreen {
    START,
    PLAYING
}

@Composable
fun BitHarvestRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var showGoogleAuthScreen by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                showGoogleAuthScreen = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (showGoogleAuthScreen && currentUser == null) {
        BackHandler { showGoogleAuthScreen = false }
        AuthScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
                showGoogleAuthScreen = false
            },
            onSkipSignIn = { showGoogleAuthScreen = false }
        )
        return
    }

    val user = currentUser
    val uid = user?.uid ?: "guest_local"
    val displayName = user?.displayName?.takeIf { it.isNotBlank() } ?: if (user != null) "Coltivatore" else "Ospite"
    val isGuest = user == null

    key(uid) {
        BitHarvestMainShell(
            currentUserId = uid,
            displayName = displayName,
            isGuestMode = isGuest,
            onRequestSignIn = { showGoogleAuthScreen = true }
        )
    }
    com.example.update.AutoUpdateWatcher()
}

@Composable
private fun BitHarvestMainShell(
    currentUserId: String,
    displayName: String,
    isGuestMode: Boolean,
    onRequestSignIn: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val renderer = remember { PlanetGLRenderer() }

    val audioStore = remember(context) { AudioSettingsStore(context) }
    var audioSettings by remember { mutableStateOf(audioStore.load()) }
    val audioEngine = remember(context) { PlanetAudioEngine(audioSettings, context) }

    var activeScreen by rememberSaveable { mutableStateOf(AppScreen.START) }
    var showSettingsModal by remember { mutableStateOf(false) }
    var showTrophiesModal by remember { mutableStateOf(false) }
    var showPrestigeModal by remember { mutableStateOf(false) }
    var tutorialResetNonce by remember { mutableStateOf(0) }

    val viewModel: BitHarvestViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY mancante in CreationExtras"
                }
                if (isGuestMode) {
                    BitHarvestViewModel(
                        repository = null,
                        localGuestStore = LocalGuestStore(app),
                        currentUserId = currentUserId,
                        displayName = displayName
                    )
                } else {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    BitHarvestViewModel(
                        repository = GameRepository(db),
                        localGuestStore = null,
                        currentUserId = currentUserId,
                        displayName = displayName
                    )
                }
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Attach OpenGL renderer directly to ViewModel (zero Compose recomposition for 3D simulation ticks!)
    DisposableEffect(viewModel, renderer) {
        viewModel.attachRenderer(renderer)
        onDispose { viewModel.attachRenderer(null) }
    }

    // Start & cleanly release procedural stereo soundtrack engine
    DisposableEffect(audioEngine) {
        audioEngine.start()
        onDispose { audioEngine.release() }
    }

    // Direct zero-recomposition SFX & Haptics callbacks (bypass _uiState completely!)
    val latestAudioSettings by androidx.compose.runtime.rememberUpdatedState(audioSettings)
    DisposableEffect(viewModel, audioEngine, haptic) {
        viewModel.attachFeedbackCallbacks(
            onPlaySfx = audioEngine::playSfx,
            onHaptic = { strong ->
                if (latestAudioSettings.hapticsEnabled) {
                    haptic.performHapticFeedback(
                        if (strong) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
                    )
                }
            }
        )
        onDispose { viewModel.attachFeedbackCallbacks(null, null) }
    }

    // Sync simulation active state with screen navigation (pause while reading Lore, Offline Report, or Doctrine picker!)
    val blockingOverlay = uiState.activeLoreChapter != null || uiState.offlineReport != null || uiState.pendingDoctrineChoice
    LaunchedEffect(activeScreen, blockingOverlay) {
        viewModel.setSimulationActive(activeScreen == AppScreen.PLAYING && !blockingOverlay)
    }

    // Dynamic per-planet & Boss soundtrack switching!
    val bossActive = uiState.bossState?.active == true
    val planetMusicId = uiState.currentPlanet.musicThemeId
    LaunchedEffect(activeScreen, planetMusicId, bossActive) {
        val nextMode = when {
            activeScreen == AppScreen.START -> AudioTrackMode.Menu
            bossActive -> AudioTrackMode.Boss
            else -> AudioTrackMode.Planet(planetMusicId)
        }
        audioEngine.setMode(nextMode)
    }

    // Lifecycle: pause/resume audio & flush cloud/local save
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel, audioEngine) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> audioEngine.onAppPause()
                Lifecycle.Event.ON_RESUME -> audioEngine.onAppResume()
                Lifecycle.Event.ON_STOP -> viewModel.flushCloudSave()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Auto-dismiss transient banner
    LaunchedEffect(uiState.bannerMessage) {
        if (uiState.bannerMessage != null) {
            delay(3600L)
            viewModel.dismissBanner()
        }
    }

    // Auto-dismiss non-invasive 100% sector completion hologram toast
    LaunchedEffect(uiState.sectorCompletionEvent?.id) {
        if (uiState.sectorCompletionEvent != null) {
            delay(2600L)
            viewModel.dismissSectorEvent()
        }
    }

    val updateAudio = remember(audioStore, audioEngine) {
        { next: com.example.audio.AudioSettings ->
            audioSettings = next
            audioStore.save(next)
            audioEngine.updateSettings(next)
        }
    }

    val toggleMute = remember(updateAudio) {
        {
            updateAudio(latestAudioSettings.copy(musicEnabled = !latestAudioSettings.musicEnabled))
        }
    }

    // Hardware Back from Playing screen cleanly returns to Start Screen
    BackHandler(enabled = activeScreen == AppScreen.PLAYING) {
        viewModel.flushCloudSave()
        activeScreen = AppScreen.START
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        when (activeScreen) {
            AppScreen.START -> {
                StartScreen(
                    uiState = uiState,
                    audioSettings = audioSettings,
                    isGuestMode = isGuestMode,
                    onContinueGame = {
                        activeScreen = AppScreen.PLAYING
                        viewModel.maybeShowOpeningPrologue()
                    },
                    onStartNewGame = {
                        com.example.ui.screens.TutorialPrefs.reset(context)
                        tutorialResetNonce++
                        viewModel.resetGameFromScratch()
                        renderer.resetView()
                        activeScreen = AppScreen.PLAYING
                    },
                    onStartDailyChallenge = {
                        activeScreen = AppScreen.PLAYING
                        viewModel.startDailyChallenge()
                    },
                    onOpenSettings = { showSettingsModal = true },
                    onToggleMute = toggleMute,
                    onGoogleAuthClick = {
                        viewModel.flushCloudSave()
                        onRequestSignIn()
                    }
                )
            }

            AppScreen.PLAYING -> {
                if (!uiState.isInitialized) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = BioEmerald)
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Generazione pianeta 3D…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    PlanetHudScreen(
                        uiState = uiState,
                        audioSettings = audioSettings,
                        renderer = renderer,
                        onTouchBeamTarget = viewModel::onTouchBeamTarget,
                        onTouchHarvestPulse = viewModel::onTouchHarvestPulse,
                        onCameraSectorChanged = viewModel::onCameraFacingSector,
                        onSetBuyQuantity = viewModel::setBuyQuantity,
                        onPurchaseUpgrade = viewModel::purchaseEvolutionNode,
                        onExecutePrestige = viewModel::performPrestige,
                        onChallengeBoss = viewModel::startBossChallenge,
                        onAdvancePlanet = viewModel::advanceToNextPlanet,
                        onActivateSkill = viewModel::activateSkill,
                        onExitDailyChallenge = { viewModel.exitDailyChallenge(timedOut = false) },
                        onToggleMute = toggleMute,
                        onOpenSettings = { showSettingsModal = true },
                        onOpenTrophies = { showTrophiesModal = true },
                        onOpenPrestige = { showPrestigeModal = true },
                        onActivateHybrid = viewModel::activateHybrid,
                        onClaimContract = viewModel::claimContract,
                        onDismissPrestigeCameo = viewModel::dismissPrestigeCameo,
                        tutorialResetNonce = tutorialResetNonce,
                        onBackToStart = {
                            if (uiState.dailyChallenge.active) {
                                viewModel.exitDailyChallenge(timedOut = false)
                            }
                            viewModel.flushCloudSave()
                            activeScreen = AppScreen.START
                        }
                    )
                }
            }
        }

        if (showPrestigeModal) {
            PrestigeModalDialog(
                uiState = uiState,
                onPerformPrestige = viewModel::performPrestige,
                onPurchaseTalent = viewModel::purchasePrestigeTalent,
                onOpenDoctrinePicker = viewModel::openDoctrinePicker,
                onDismiss = { showPrestigeModal = false }
            )
        }

        if (showTrophiesModal) {
            TrophiesModalDialog(
                uiState = uiState,
                onOpenLoreChapter = { chapter ->
                    showTrophiesModal = false
                    viewModel.openLoreChapterFromDiary(chapter)
                },
                onStartDailyChallenge = {
                    showTrophiesModal = false
                    viewModel.startDailyChallenge()
                },
                onEquipLaserSkin = viewModel::equipLaserSkin,
                onDismiss = { showTrophiesModal = false }
            )
        }

        if (showSettingsModal) {
            SettingsModalDialog(
                uiState = uiState,
                audioSettings = audioSettings,
                isGuestMode = isGuestMode,
                isInGame = activeScreen == AppScreen.PLAYING,
                onUpdateAudioSettings = updateAudio,
                onResetCamera = if (activeScreen == AppScreen.PLAYING) renderer::resetView else null,
                onReturnToStart = if (activeScreen == AppScreen.PLAYING) {
                    {
                        viewModel.flushCloudSave()
                        activeScreen = AppScreen.START
                    }
                } else null,
                onAuthAction = {
                    viewModel.flushCloudSave()
                    if (isGuestMode) {
                        onRequestSignIn()
                    } else {
                        signOutUser(credentialManager, scope)
                    }
                },
                onReplayTutorial = if (activeScreen == AppScreen.PLAYING) {
                    {
                        com.example.ui.screens.TutorialPrefs.reset(context)
                        tutorialResetNonce++
                    }
                } else null,
                onResetGame = {
                    com.example.ui.screens.TutorialPrefs.reset(context)
                    tutorialResetNonce++
                    viewModel.resetGameFromScratch()
                    renderer.resetView()
                },
                onDismiss = { showSettingsModal = false }
            )
        }

        // Lost Bitcoin Relic Unearthed Celebration Dialog
        uiState.newlyFoundRelic?.let { relic ->
            AlertDialog(
                onDismissRequest = viewModel::dismissRelicDialog,
                containerColor = TerracedCard,
                icon = {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = GoldJackpot,
                        modifier = Modifier.size(34.dp)
                    )
                },
                title = {
                    Text(
                        text = "RELIQUIA DISSOTTERRATA!",
                        style = MaterialTheme.typography.titleLarge,
                        color = GoldJackpot
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${relic.title} (${relic.rarity})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = relic.flavor,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            color = BioEmerald.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, BioEmerald)
                        ) {
                            Text(
                                text = "Bonus permanente: ${relic.bonusLabel}",
                                style = MaterialTheme.typography.labelLarge,
                                color = BioEmerald,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = viewModel::dismissRelicDialog,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldJackpot,
                            contentColor = ObsidianVoid
                        )
                    ) {
                        Text("Archivia nel Vault", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
        // Full-Screen Illustrated Lore Interlude / Prologue / Finale Overlay
        if (activeScreen == AppScreen.PLAYING) {
            uiState.activeLoreChapter?.let { chapter ->
                LoreInterludeOverlay(
                    chapter = chapter,
                    isReplayFromDiary = uiState.isLoreReplay,
                    onContinue = viewModel::dismissLoreChapter
                )
            }

            // Roguelite Expedition Doctrine Picker (triggered after Prestige or via Prestige modal!)
            if (uiState.pendingDoctrineChoice && uiState.activeLoreChapter == null) {
                DoctrineSelectionDialog(
                    currentDoctrine = uiState.activeDoctrine,
                    onSelectDoctrine = viewModel::selectDoctrine,
                    onDismiss = viewModel::dismissDoctrinePicker
                )
            }

            // Real Offline Expedition Earnings Report (Welcome-Back modal!)
            uiState.offlineReport?.let { report ->
                if (uiState.activeLoreChapter == null && !uiState.pendingDoctrineChoice) {
                    OfflineEarningsDialog(
                        report = report,
                        onCollect = viewModel::dismissOfflineReport
                    )
                }
            }
        }
    }
}
