package com.example.game

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.GameSfx
import com.example.data.ActiveSkillType
import com.example.data.ProceduralWorlds
import com.example.data.BuyQuantity
import com.example.data.DailyChallengeRule
import com.example.data.DiscoveredRelic
import com.example.data.ExpeditionDoctrine
import com.example.data.GameCatalog
import com.example.data.GameRepository
import com.example.data.LaserSkin
import com.example.data.LocalGuestStore
import com.example.data.LoreCatalog
import com.example.data.LoreChapter
import com.example.data.NumberFormatter
import com.example.data.PlanetSpec
import com.example.data.PlayerSave
import com.example.data.RelicSpec
import com.example.engine3d.PlanetGLRenderer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class CloudSyncStatus {
    LOADING,
    SYNCED,
    SAVING,
    LOCAL_GUEST,
    ERROR
}

data class BitHarvestUiState(
    val isInitialized: Boolean = false,
    val syncStatus: CloudSyncStatus = CloudSyncStatus.LOADING,
    val errorMessage: String? = null,
    val save: PlayerSave = PlayerSave(),
    val relics: List<DiscoveredRelic> = emptyList(),
    val buyQuantity: BuyQuantity = BuyQuantity.X1,
    val currentPlanet: PlanetSpec = GameCatalog.planetAt(0),
    val planetClearedFraction: Float = 0f,
    val activeCellIndex: Int = 0,
    val activeCellCode: String = "A1",
    val activeCellClearedFraction: Float = 0f,
    val completedCellsCount: Int = 0,
    val playableCellsCount: Int = 18,
    val sectorCompletionEvent: SectorCompletionEvent? = null,
    val cashPerMinute: Double = 0.0,
    val marketSurge: MarketSurgeState = MarketSurgeState(),
    val comboFever: ComboFeverState = ComboFeverState(),
    val goldenMeteor: GoldenMeteorNode? = null,
    val bossState: ActiveBossState? = null,
    val inspectedTarget: TargetInspectInfo? = null,
    val damagePopups: List<DamagePopup3D> = emptyList(),
    val newlyFoundRelic: RelicSpec? = null,
    val activeLoreChapter: LoreChapter? = null,
    val isLoreReplay: Boolean = false,
    val activeSkills: ActiveSkillsState = ActiveSkillsState(),
    val offlineReport: OfflineEarningsReport? = null,
    val pendingDoctrineChoice: Boolean = false,
    val dailyChallenge: DailyChallengeState = DailyChallengeState(),
    val overdriveRemainingSec: Float = 0f,
    val planetExplosionSec: Float = 0f,
    val activeOrbitalEvent: com.example.data.ActiveOrbitalEvent? = null,
    val activeHybrid: com.example.data.CarrotHybridRecipe? = null,
    val contracts: List<com.example.data.PlanetContract> = emptyList(),
    val prestigeCameoCount: Long = 0L,
    val bannerMessage: String? = null
) {
    val isOverdriveActive: Boolean get() = overdriveRemainingSec > 0.05f
    val totalRelicBonus: Double
        get() = relics.sumOf { it.bonusMultiplier }

    val activeDoctrine: ExpeditionDoctrine
        get() = GameCatalog.activeDoctrine(save)

    val equippedLaserSkin: LaserSkin
        get() = GameCatalog.equippedLaserSkin(save)

    val discoveredCodexCount: Int
        get() = CarrotTier.entries.count { GameCatalog.codexCount(save, it.ordinal) > 0L }

    /** +4% permanent credit & damage bonus per discovered carrot species (up to +48% for all 12!) */
    val codexBonusMultiplier: Double
        get() = 1.0 + discoveredCodexCount * 0.04

    fun codexHarvestCount(tier: CarrotTier): Long =
        GameCatalog.codexCount(save, tier.ordinal)

    val effectiveDamagePerHit: Double
        get() {
            val docMult = if (activeDoctrine == ExpeditionDoctrine.SWARM) 0.80 else 1.0
            val dailyMult = if (dailyChallenge.active && dailyChallenge.rule == DailyChallengeRule.PRECISION_CRIT) 1.40 else 1.0
            return GameCatalog.effectiveGlobalDamage(save, totalRelicBonus) * codexBonusMultiplier * comboFever.multiplier * docMult * dailyMult
        }

    val isPlanetCarrotsCleared: Boolean
        get() = planetClearedFraction >= 0.999f

    val canAdvancePlanet: Boolean
        get() {
            if (dailyChallenge.active) return false
            if (!isPlanetCarrotsCleared) return false
            if (!currentPlanet.hasBoss) return true
            return bossState?.defeated == true
        }

    val canChallengeBossNow: Boolean
        get() = currentPlanet.hasBoss &&
            isPlanetCarrotsCleared &&
            (bossState == null || (!bossState.active && !bossState.defeated))

    val hasExistingProgress: Boolean
        get() = save.totalHarvested > 0.0 ||
            save.hardForkCount > 0L ||
            save.upgradeLevel(GameCatalog.KEY_PLANET_INDEX) > 0 ||
            save.cash > 12.0 ||
            save.upgradeLevel(GameCatalog.UP_DAMAGE) > 0 ||
            save.upgradeLevel(GameCatalog.UP_WORKERS) > 0

    val pendingPrestigePoints: Long
        get() = GameCatalog.pendingPrestigePoints(save, currentPlanet.index, planetClearedFraction)

    val canPrestigeNow: Boolean
        get() = GameCatalog.canPrestigeNow(save, currentPlanet.index, planetClearedFraction)
}

class BitHarvestViewModel(
    private val repository: GameRepository?,
    private val localGuestStore: LocalGuestStore?,
    private val currentUserId: String,
    private val displayName: String
) : ViewModel() {

    private val isGuestMode: Boolean = repository == null
    private val _uiState = MutableStateFlow(BitHarvestUiState())
    val uiState: StateFlow<BitHarvestUiState> = _uiState.asStateFlow()

    private var remoteDocumentExists = false
    private var hasUnsavedChanges = false
    private var lastAutoSaveMs = 0L

    // High-performance 2D spherical grid spatial acceleration & O(1) incremental counters
    private var activeClusters: List<CarrotCluster> = emptyList()
    private var clustersByCell: Array<IntArray> = emptyArray()
    private var cellTotalWeight: DoubleArray = DoubleArray(0)
    private var cellRemainingWeight: DoubleArray = DoubleArray(0)
    private var cellAliveCount: IntArray = IntArray(0)
    private var cellIsPlayable: BooleanArray = BooleanArray(0)
    private var cellClearedNotified: BooleanArray = BooleanArray(0)
    private var completedCellFlags: ByteArray = ByteArray(0)
    private val flashingClusterIndices = ArrayList<Int>(64)

    private var totalPlanetWeight: Double = 1.0
    private var totalRemainingWeight: Double = 0.0
    private var totalAliveClusters: Int = 0
    private var totalPlayableCells: Int = 1

    private var planetGenCounter = 1L
    private var clustersVersionCounter = 1L
    private var completedGridVersionCounter = 1L
    private var popupIdCounter = 1L
    private var planetImplosionFiredGenId = -1L
    private var nextOrbitalEventInSec = 78f
    private var ionStormStrikeAccumSec = 0f
    private var contractsClaimedOnPlanet = 0
    private var sectorEventIdCounter = 1L
    private var meteorIdCounter = 1L

    // Rolling rate trackers
    private var rateWindowCash = 0.0
    private var rateAccumulatorSec = 0f

    // Continuous 1-finger laser & Chain Fever Combo state
    @Volatile
    private var touchBeamTarget: Triple<Float, Float, Float>? = null
    private var touchBeamCooldown = 0f
    private var comboIdleSec = 0f

    // Golden Supply Capsule / Meteor Event timer (first lands early ~32s, then every 50..72s)
    private var nextMeteorInSec = 30f + Random.nextFloat() * 10f

    // Prestige 5 Orbital Satoshi Ring auto-laser state
    private var orbitalLaserTarget: Triple<Float, Float, Float>? = null
    private var orbitalLaserCooldown = 0f

    // Pause simulation while on Start Screen
    @Volatile
    private var simulationRunning = false

    // Direct zero-recomposition bridge to PlanetGLRenderer, Audio & Haptics + Compose UI throttle
    @Volatile
    private var attachedRenderer: PlanetGLRenderer? = null
    @Volatile
    private var sfxCallback: ((GameSfx) -> Unit)? = null
    @Volatile
    private var hapticCallback: ((Boolean) -> Unit)? = null
    private var lastLightHapticMs = 0L

    private var workingState: BitHarvestUiState = _uiState.value
    private var latestRenderSnapshot: PlanetRenderSnapshot = PlanetRenderSnapshot(
        planetSpec = GameCatalog.planetAt(0),
        planetGenerationId = 0L,
        clustersVersion = 0L,
        clusters = emptyList(),
        bases = emptyList(),
        rovers = emptyList(),
        sparks = emptyList()
    )
    private var uiPublishAccumSec = 0f

    // Reusable zero-allocation simulation scratch buffers
    private val scratchVec3 = FloatArray(3)
    private val codexDelta = LongArray(CarrotTier.entries.size)
    private val lonOffsets = intArrayOf(0, -1, 1)
    private val tickDirtyIds = IntArray(512)
    private var tickDirtyCount = 0
    private var cachedRelicBonusSum = 0.0

    // Strict Lost Bitcoin Relic pacing: truly rare! (4 min cooldown + max 1 random drop per planet)
    private var lastRandomRelicDropMs = 0L
    private var randomRelicsFoundOnPlanet = 0
    private var prologueShownThisSession = false

    // Campaign snapshot backup while playing Daily Planet Challenge (so campaign planet is 100% untouched!)
    private var savedCampaignStoredCarrots: Double = 0.0
    private var savedCampaignPlanetIdx: Int = 0

    init {
        if (isGuestMode) {
            bootstrapGuestLocalSave()
        } else {
            observeCloudState()
        }
        startSimulationLoop()
    }

    private inline fun mutateState(
        publishNow: Boolean = true,
        transform: (BitHarvestUiState) -> BitHarvestUiState
    ) {
        workingState = transform(workingState)
        if (publishNow) {
            _uiState.value = workingState
        }
    }

    private fun pushRenderSnapshot(snapshot: PlanetRenderSnapshot) {
        latestRenderSnapshot = snapshot
        attachedRenderer?.updateSnapshot(snapshot)
    }

    private fun recordDirtyCluster(id: Int) {
        val count = tickDirtyCount
        if (count < tickDirtyIds.size) {
            tickDirtyIds[count] = id
            tickDirtyCount = count + 1
        }
    }

    fun attachRenderer(renderer: PlanetGLRenderer?) {
        attachedRenderer = renderer
        if (renderer != null && workingState.isInitialized) {
            renderer.updateSnapshot(latestRenderSnapshot)
        }
    }

    fun attachFeedbackCallbacks(
        onPlaySfx: ((GameSfx) -> Unit)?,
        onHaptic: ((Boolean) -> Unit)?
    ) {
        sfxCallback = onPlaySfx
        hapticCallback = onHaptic
    }

    private fun emitSfx(sfx: GameSfx) {
        sfxCallback?.invoke(sfx)
    }

    private fun emitHaptic(strong: Boolean) {
        if (!strong) {
            val now = System.currentTimeMillis()
            if (now - lastLightHapticMs < 150L) return
            lastLightHapticMs = now
        }
        hapticCallback?.invoke(strong)
    }

    fun setSimulationActive(active: Boolean) {
        simulationRunning = active
        if (!active) {
            touchBeamTarget = null
        }
    }

    private fun initialPlayerSave(): PlayerSave {
        return PlayerSave(
            userId = currentUserId,
            displayName = displayName.ifBlank { "Coltivatore" },
            cash = 10.0,
            lifetimeEarnings = 10.0,
            totalEarningsAllTime = 10.0,
            storedCarrots = 0.0,
            storedCrystalRoots = 0.0,
            storedBitShards = 0.0,
            totalHarvested = 0.0,
            quantumCores = 0L,
            hardForkCount = 0L,
            currentBiomeTier = 0L,
            bestCombo = 0L,
            discoveredRelicsCount = 0L,
            autoSellEnabled = true,
            upgrades = mapOf(
                GameCatalog.KEY_WORLD_SEED to ProceduralWorlds.newWorldSeed().also { GameCatalog.worldSeed = it },
                GameCatalog.KEY_PLANET_INDEX to 0L,
                GameCatalog.KEY_MAX_PLANET_INDEX to 0L,
                GameCatalog.KEY_MAX_PLANET_TENTHS to 0L,
                GameCatalog.KEY_TOTAL_PRESTIGE_PTS to 0L
            )
        )
    }

    private fun sanitizeLoadedSave(raw: PlayerSave): PlayerSave {
        val hasPlanetKey = raw.upgrades.containsKey(GameCatalog.KEY_PLANET_INDEX)
        if (!hasPlanetKey && raw.upgrades.keys.any { it.startsWith("zone_") || it == "blade_power" }) {
            return initialPlayerSave().copy(
                displayName = raw.displayName.ifBlank { displayName },
                discoveredRelicsCount = raw.discoveredRelicsCount
            )
        }
        val seed = raw.upgradeLong(GameCatalog.KEY_WORLD_SEED).takeIf { it > 0L } ?: ProceduralWorlds.newWorldSeed()
        GameCatalog.worldSeed = seed
        val planetIdx = raw.upgradeLevel(GameCatalog.KEY_PLANET_INDEX).coerceAtLeast(0)
        val spec = GameCatalog.planetAt(planetIdx)
        return raw.copy(
            storedCarrots = raw.storedCarrots.coerceIn(0.0, spec.totalCarrots),
            upgrades = raw.upgrades + (GameCatalog.KEY_WORLD_SEED to seed)
        )
    }

    private fun bootstrapGuestLocalSave() {
        val loadedRaw = localGuestStore?.loadSave()
        val lastSavedMs = if (loadedRaw != null) (localGuestStore?.loadLastSavedMs() ?: 0L) else 0L
        val save = if (loadedRaw != null) sanitizeLoadedSave(loadedRaw) else initialPlayerSave()
        val relics = localGuestStore?.loadRelics().orEmpty()
        if (loadedRaw == null) {
            localGuestStore?.saveProgress(save)
        }
        applyInitializedSave(save, relics, CloudSyncStatus.LOCAL_GUEST, lastSavedMs)
    }

    private fun observeCloudState() {
        val repo = repository ?: return
        viewModelScope.launch {
            repo.observePlayerSave(currentUserId)
                .catch { error ->
                    Log.e(TAG, "Cloud save observation error", error)
                    mutateState { state ->
                        if (!state.isInitialized) {
                            val fallback = initialPlayerSave()
                            buildPlanetStateForSave(fallback, state.relics, CloudSyncStatus.ERROR, error.localizedMessage)
                        } else {
                            state.copy(syncStatus = CloudSyncStatus.ERROR, errorMessage = error.localizedMessage)
                        }
                    }
                }
                .collect { remote ->
                    if (remote == null) {
                        remoteDocumentExists = false
                        if (!workingState.isInitialized) {
                            val fresh = initialPlayerSave()
                            applyInitializedSave(fresh, workingState.relics, CloudSyncStatus.SYNCED, 0L)
                            persistNow(forceCreate = true)
                        }
                    } else {
                        remoteDocumentExists = true
                        if (!workingState.isInitialized) {
                            val clean = sanitizeLoadedSave(remote)
                            val lastSavedMs = remote.updatedAt?.toDate()?.time ?: 0L
                            applyInitializedSave(clean, workingState.relics, CloudSyncStatus.SYNCED, lastSavedMs)
                        } else if (!hasUnsavedChanges) {
                            mutateState { it.copy(syncStatus = CloudSyncStatus.SYNCED) }
                        }
                    }
                }
        }

        viewModelScope.launch {
            repo.observeRelics(currentUserId)
                .catch { error -> Log.e(TAG, "Relics observation error", error) }
                .collect { relics ->
                    cachedRelicBonusSum = relics.sumOf { it.bonusMultiplier }
                    mutateState { it.copy(relics = relics) }
                }
        }
    }

    private fun applyInitializedSave(
        save: PlayerSave,
        relics: List<DiscoveredRelic>,
        status: CloudSyncStatus,
        lastSavedMs: Long = 0L
    ) {
        val (adjustedSave, report) = computeOfflineExpeditionProgress(save, relics, lastSavedMs)
        val next = buildPlanetStateForSave(adjustedSave, relics, status, null).copy(
            offlineReport = report
        )
        workingState = next
        _uiState.value = next
        if (report != null) {
            hasUnsavedChanges = true
        }
    }

    /** Computes real Rover/Driller/Drone offline harvest progress (min 60s, max 12h, 55% offline efficiency). */
    private fun computeOfflineExpeditionProgress(
        save: PlayerSave,
        relics: List<DiscoveredRelic>,
        lastSavedMs: Long
    ): Pair<PlayerSave, OfflineEarningsReport?> {
        if (lastSavedMs <= 0L) return save to null
        val hasPlayedBefore = save.totalHarvested > 0.0 || save.hardForkCount > 0L || save.cash > 12.0
        if (!hasPlayedBefore) return save to null

        val elapsedSec = ((System.currentTimeMillis() - lastSavedMs) / 1000L).coerceAtMost(12L * 3600L)
        if (elapsedSec < 60L) return save to null

        val planetIdx = save.upgradeLevel(GameCatalog.KEY_PLANET_INDEX).coerceAtLeast(0)
        val planet = GameCatalog.planetAt(planetIdx)
        val relicBonus = relics.sumOf { it.bonusMultiplier }
        val doctrine = GameCatalog.activeDoctrine(save)

        val scouts = GameCatalog.effectiveWorkerCount(save)
        val drillers = GameCatalog.effectiveDrillerCount(save)
        val drones = GameCatalog.effectiveDroneCount(save)
        val totalFleet = scouts + drillers + drones
        if (totalFleet <= 0) return save to null

        val baseDmg = GameCatalog.effectiveGlobalDamage(save, relicBonus)
        val speedMult = GameCatalog.workerSpeedMultiplier(save.upgradeLevel(GameCatalog.UP_SPEED)) *
            (1.0 + save.upgradeLevel(GameCatalog.PT_SWARM_DRIVE) * 0.20) *
            (if (doctrine == ExpeditionDoctrine.SWARM) 2.0 else 1.0)
        val docDmgMult = if (doctrine == ExpeditionDoctrine.SWARM) 1.55 else 1.0
        val fleetPower = (scouts * 0.72 + drillers * 1.65 + drones * 2.15) * docDmgMult
        val offlineDps = baseDmg * fleetPower * speedMult * 0.55

        val avgHp = planet.baseCarrotHp * (if (doctrine == ExpeditionDoctrine.MIDAS) 1.35 else 1.0) * 1.15
        val rawCarrots = (offlineDps * elapsedSec.toDouble()) / avgHp.coerceAtLeast(1.0)

        // Cap planet progress at 95% remaining so the player always finishes the planet & awakens Bosses live!
        val remainingOnPlanet = (planet.totalCarrots - save.storedCarrots).coerceAtLeast(0.0)
        val planetProgressGain = (rawCarrots * 0.85).coerceAtMost(remainingOnPlanet * 0.95)
        val harvestedCarrots = rawCarrots.coerceAtLeast(planetProgressGain).coerceAtMost(planet.totalCarrots * 1.6)
        if (harvestedCarrots < 1.0) return save to null

        val midasMult = if (doctrine == ExpeditionDoctrine.MIDAS) 2.40 else 1.0
        val valuePerCarrot = PlanetWorldGenerator.carrotCashValue(save, planet, relicBonus, 1.0) * midasMult
        val earnedCash = harvestedCarrots * valuePerCarrot
        if (earnedCash < 1.0) return save to null

        val updatedSave = save.copy(
            cash = save.cash + earnedCash,
            lifetimeEarnings = save.lifetimeEarnings + earnedCash,
            totalEarningsAllTime = save.totalEarningsAllTime + earnedCash,
            storedCarrots = (save.storedCarrots + planetProgressGain).coerceAtMost(planet.totalCarrots * 0.995),
            totalHarvested = save.totalHarvested + harvestedCarrots
        )
        val report = OfflineEarningsReport(
            elapsedSeconds = elapsedSec,
            earnedCash = earnedCash,
            harvestedCarrots = harvestedCarrots,
            fleetCount = totalFleet
        )
        return updatedSave to report
    }

    private data class GridInitSummary(
        val completedCount: Int,
        val playableCount: Int,
        val activeCell: Int,
        val activeCellCode: String,
        val activeCellFrac: Float
    )

    private fun rebuildSpatialIndex(planet: PlanetSpec): GridInitSummary {
        val totalCells = planet.totalGridCells.coerceAtLeast(1)
        val buckets = Array(totalCells) { ArrayList<Int>(activeClusters.size / totalCells + 32) }
        cellTotalWeight = DoubleArray(totalCells)
        cellRemainingWeight = DoubleArray(totalCells)
        cellAliveCount = IntArray(totalCells)
        cellIsPlayable = BooleanArray(totalCells)
        cellClearedNotified = BooleanArray(totalCells)
        completedCellFlags = ByteArray(totalCells)
        flashingClusterIndices.clear()

        var totW = 0.0
        var remW = 0.0
        var aliveCnt = 0

        for (i in activeClusters.indices) {
            val c = activeClusters[i]
            val cell = c.cellIndex.coerceIn(0, totalCells - 1)
            buckets[cell].add(i)
            totW += 1.0
            cellTotalWeight[cell] += 1.0
            cellIsPlayable[cell] = true
            if (c.alive) {
                val rw = c.hpFraction.toDouble()
                remW += rw
                cellRemainingWeight[cell] += rw
                cellAliveCount[cell]++
                aliveCnt++
            }
        }

        clustersByCell = Array(totalCells) { cell -> buckets[cell].toIntArray() }
        totalPlanetWeight = totW.coerceAtLeast(1.0)
        totalRemainingWeight = remW
        totalAliveClusters = aliveCnt

        var playable = 0
        var completed = 0
        var firstIncomplete = -1
        for (cell in 0 until totalCells) {
            if (!cellIsPlayable[cell]) {
                cellClearedNotified[cell] = true
                continue
            }
            playable++
            if (cellAliveCount[cell] == 0) {
                cellClearedNotified[cell] = true
                completedCellFlags[cell] = 0xFF.toByte()
                completed++
            } else if (firstIncomplete < 0) {
                firstIncomplete = cell
            }
        }
        totalPlayableCells = playable.coerceAtLeast(1)
        completedGridVersionCounter++

        val activeCell = if (firstIncomplete >= 0) firstIncomplete else 0
        return GridInitSummary(
            completedCount = completed,
            playableCount = totalPlayableCells,
            activeCell = activeCell,
            activeCellCode = PlanetTopography.gridCellCode(activeCell, planet.lonSectors),
            activeCellFrac = cellClearedFraction(activeCell)
        )
    }

    private fun cellClearedFraction(cellIdx: Int): Float {
        if (cellIdx !in cellAliveCount.indices) return 0f
        if (!cellIsPlayable[cellIdx]) return 1f
        if (cellAliveCount[cellIdx] <= 0) return 1f
        val tot = cellTotalWeight[cellIdx].coerceAtLeast(1.0)
        return (1.0 - (cellRemainingWeight[cellIdx] / tot)).toFloat().coerceIn(0f, 0.999f)
    }

    private fun buildPlanetStateForSave(
        save: PlayerSave,
        relics: List<DiscoveredRelic>,
        status: CloudSyncStatus,
        errMsg: String?
    ): BitHarvestUiState {
        cachedRelicBonusSum = relics.sumOf { it.bonusMultiplier }
        val planetIdx = save.upgradeLevel(GameCatalog.KEY_PLANET_INDEX).coerceAtLeast(0)
        val planet = GameCatalog.planetAt(planetIdx)
        val harvested = save.storedCarrots.coerceIn(0.0, planet.totalCarrots)
        val frac = (harvested / planet.totalCarrots.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
        val doctrine = GameCatalog.activeDoctrine(save)
        val skin = GameCatalog.equippedLaserSkin(save)
        val today = GameCatalog.currentEpochDay()

        activeClusters = PlanetWorldGenerator.generatePlanetClusters(planet, frac, doctrine = doctrine)
        val gridInit = rebuildSpatialIndex(planet)
        planetGenCounter++
        clustersVersionCounter++

        val bases = PlanetWorldGenerator.generateBases(GameCatalog.effectiveBaseCount(save), planet)
        val rovers = PlanetWorldGenerator.syncRovers(
            emptyList(),
            GameCatalog.effectiveWorkerCount(save),
            GameCatalog.effectiveDrillerCount(save),
            GameCatalog.effectiveDroneCount(save),
            bases,
            planet
        )

        val initialBoss: ActiveBossState? = if (planet.hasBoss && frac >= 0.999f) {
            ActiveBossState(spec = planet.boss!!, active = false, defeated = false, hp = planet.boss.maxHp, maxHp = planet.boss.maxHp)
        } else null

        val snap = PlanetRenderSnapshot(
            planetSpec = planet,
            planetGenerationId = planetGenCounter,
            clustersVersion = clustersVersionCounter,
            completedGridVersion = completedGridVersionCounter,
            clusters = activeClusters,
            bases = bases,
            rovers = rovers,
            sparks = emptyList(),
            bossState = initialBoss,
            activeCellIndex = gridInit.activeCell,
            completedCellFlags = completedCellFlags.copyOf(),
            touchBeamRadiusRad = GameCatalog.harvestRadiusRadians(save.upgradeLevel(GameCatalog.UP_RADIUS)),
            hasOrbitalSatoshiRing = GameCatalog.hasOrbitalSatoshiRing(save),
            laserR = skin.r,
            laserG = skin.g,
            laserB = skin.b
        )
        pushRenderSnapshot(snap)

        return BitHarvestUiState(
            isInitialized = true,
            syncStatus = status,
            errorMessage = errMsg,
            save = save,
            relics = relics,
            buyQuantity = workingState.buyQuantity,
            currentPlanet = planet,
            planetClearedFraction = frac,
            activeCellIndex = gridInit.activeCell,
            activeCellCode = gridInit.activeCellCode,
            activeCellClearedFraction = gridInit.activeCellFrac,
            completedCellsCount = gridInit.completedCount,
            playableCellsCount = gridInit.playableCount,
            sectorCompletionEvent = null,
            cashPerMinute = 0.0,
            marketSurge = MarketSurgeState(nextSurgeInSec = 52f + Random.nextFloat() * 28f),
            bossState = initialBoss,
            inspectedTarget = null,
            damagePopups = emptyList(),
            dailyChallenge = DailyChallengeState(
                active = false,
                epochDay = today,
                rule = GameCatalog.dailyRuleForDay(today),
                completedToday = save.upgradeLong(GameCatalog.KEY_DAILY_DONE_DAY) >= today
            )
        )
    }

    private fun startSimulationLoop() {
        viewModelScope.launch {
            var lastTimeMs = System.currentTimeMillis()
            while (isActive) {
                delay(33L) // ~30Hz crisp simulation with O(1) 2D grid math
                val now = System.currentTimeMillis()
                val dt = ((now - lastTimeMs) / 1000f).coerceIn(0.01f, 0.1f)
                lastTimeMs = now
                if (simulationRunning) {
                    tickSimulation(dt, now)
                }
            }
        }
    }

    private fun tickSimulation(dt: Float, nowMs: Long) {
        val current = workingState
        if (!current.isInitialized) return

        var foundRelicSpec: RelicSpec? = null
        var earnedCash = 0.0
        var harvestedCarrots = 0.0
        var clustersChanged = false
        var gridFlagsChanged = false
        var triggerRareHaptic = false
        var tickSfx: GameSfx? = null
        var forceUiPublish = false
        tickDirtyCount = 0
        codexDelta.fill(0L)

        // Mutable working state derived from current UI + high-frequency render snapshot
        var save = current.save
        val planet = current.currentPlanet
        val snap = latestRenderSnapshot
        val clusters = activeClusters
        val lonSectors = planet.lonSectors.coerceAtLeast(1)
        val latBands = planet.latBands.coerceAtLeast(1)
        val totalCells = (lonSectors * latBands).coerceAtLeast(1)
        val relicBonusSum = cachedRelicBonusSum

        // Fast O(flashing) hit-flash decay
        var fi = flashingClusterIndices.size - 1
        while (fi >= 0) {
            val idx = flashingClusterIndices[fi]
            if (idx in clusters.indices) {
                val c = clusters[idx]
                val prev = c.hitFlash > 0.06f
                c.hitFlash = (c.hitFlash - dt * 4.5f).coerceAtLeast(0f)
                if (prev && c.hitFlash <= 0.06f) {
                    clustersChanged = true
                    recordDirtyCluster(idx)
                }
                if (c.hitFlash <= 0f) {
                    flashingClusterIndices.removeAt(fi)
                }
            } else {
                flashingClusterIndices.removeAt(fi)
            }
            fi--
        }

            // 1. Update Rare Random Market Surge Event
            var surge = current.marketSurge
            var banner = current.bannerMessage
            var sectorEvent = current.sectorCompletionEvent
            var activeCellIdx = current.activeCellIndex.coerceIn(0, totalCells - 1)
            var completedCount = current.completedCellsCount

            if (surge.active) {
                val rem = surge.remainingSec - dt
                if (rem <= 0f) {
                    val talentLvl = save.upgradeLevel(GameCatalog.PT_MARKET_SURGE)
                    val cooldownBase = (68f - talentLvl * 2.2f).coerceAtLeast(36f)
                    surge = MarketSurgeState(
                        active = false,
                        multiplier = 1.0,
                        remainingSec = 0f,
                        nextSurgeInSec = cooldownBase + Random.nextFloat() * 26f
                    )
                    forceUiPublish = true
                } else {
                    surge = surge.copy(remainingSec = rem)
                }
            } else {
                val nextIn = surge.nextSurgeInSec - dt
                if (nextIn <= 0f) {
                    val mult = GameCatalog.marketSurgeMultiplierForPlanet(planet.index, save)
                    val dur = 14f + Random.nextFloat() * 4f
                    surge = MarketSurgeState(
                        active = true,
                        multiplier = mult,
                        remainingSec = dur,
                        durationSec = dur,
                        nextSurgeInSec = 0f
                    )
                    banner = "MERCATO CALDO ${NumberFormatter.formatMultiplier(mult)} per ${dur.toInt()}s!"
                    triggerRareHaptic = true
                    forceUiPublish = true
                } else {
                    surge = surge.copy(nextSurgeInSec = nextIn)
                }
            }

            val surgeMult = if (surge.active) surge.multiplier else 1.0
            val codexMult = current.codexBonusMultiplier
            val doctrine = GameCatalog.activeDoctrine(save)
            val daily = current.dailyChallenge
            val dailyActiveRule = if (daily.active) daily.rule else null

            // 1a. Tick Active Tactical Skills cooldowns & active buff timers
            val prevSkills = current.activeSkills
            val skills = ActiveSkillsState(
                pulseCooldownSec = (prevSkills.pulseCooldownSec - dt).coerceAtLeast(0f),
                overclockCooldownSec = (prevSkills.overclockCooldownSec - dt).coerceAtLeast(0f),
                overclockRemainingSec = (prevSkills.overclockRemainingSec - dt).coerceAtLeast(0f),
                magnetCooldownSec = (prevSkills.magnetCooldownSec - dt).coerceAtLeast(0f),
                magnetRemainingSec = (prevSkills.magnetRemainingSec - dt).coerceAtLeast(0f)
            )

            // 1b. Update Chain Fever Combo gauge (rewards continuous 1-finger laser harvesting!)
            var combo = current.comboFever
            comboIdleSec += dt
            if (comboIdleSec > 0.95f && (combo.heat > 0f || combo.streakCount > 0)) {
                val decayRate = if (combo.isFever) 0.24f else 0.34f
                val nextHeat = (combo.heat - dt * decayRate).coerceAtLeast(0f)
                val nextStreak = if (nextHeat <= 0.01f) 0 else combo.streakCount
                val nextFever = nextHeat >= 0.72f
                val nextMult = 1.0 + nextHeat * 1.15 + (if (nextFever) 0.25 else 0.0)
                combo = ComboFeverState(
                    streakCount = nextStreak,
                    heat = nextHeat,
                    multiplier = nextMult,
                    isFever = nextFever
                )
            }

            val anomaly = planet.anomaly
            val treeStats = com.example.data.EvolutionCatalog.computeStats(save)
            var overdriveSec = (current.overdriveRemainingSec - dt).coerceAtLeast(0f)
            var explosionSec = (current.planetExplosionSec - dt).coerceAtLeast(0f)

            // 5 Random High-Impact Orbital Events (~every 85-130s on campaign planets)
            var orbitalEvent = current.activeOrbitalEvent
            if (orbitalEvent != null) {
                val rem = orbitalEvent.remainingSec - dt
                orbitalEvent = if (rem <= 0f) null else orbitalEvent.copy(remainingSec = rem)
            } else if (!daily.active && current.bossState?.active != true && current.planetClearedFraction < 0.98f) {
                nextOrbitalEventInSec -= dt
                if (nextOrbitalEventInSec <= 0f) {
                    val chosen = com.example.data.OrbitalEventType.entries[Random.nextInt(com.example.data.OrbitalEventType.entries.size)]
                    orbitalEvent = com.example.data.ActiveOrbitalEvent(chosen, chosen.durationSec, chosen.durationSec)
                    nextOrbitalEventInSec = 95f + Random.nextFloat() * 45f
                    banner = "🌠 EVENTO ORBITALE: ${chosen.title}! ${chosen.description}"
                    tickSfx = GameSfx.POWER_PRISM
                    triggerRareHaptic = true
                    forceUiPublish = true
                }
            }
            val evType = orbitalEvent?.type
            val hybrid = current.activeHybrid

            // Contract progress delta counters for this tick
            var tickSpecialKills = 0
            var tickChains = 0
            var tickSectorsDone = 0
            var tickOverdrives = 0

            val overdriveMult = if (overdriveSec > 0.05f) com.example.data.EvolutionCatalog.overdriveMultiplier(save) else 1.0
            val hybridAoeMult = when (hybrid) {
                com.example.data.CarrotHybridRecipe.PLASMA_SINGULARITY -> 1.40
                com.example.data.CarrotHybridRecipe.VOLCANIC_STORM -> 1.30
                else -> 1.0
            }
            val eventAoeMult = if (evType == com.example.data.OrbitalEventType.QUANTUM_ECLIPSE) 1.50 else 1.0
            val aoeFuryMult = treeStats.aoeFuryMult * hybridAoeMult * eventAoeMult
            val maxChainDepth = treeStats.maxChainDepth +
                (if (hybrid == com.example.data.CarrotHybridRecipe.STELLAR_FISSION) 1 else 0)
            val chainDmgBonus = com.example.data.EvolutionCatalog.chainDamageBonus(save)
            val anomalyMastery = treeStats.anomalyMasteryMult

            val midasCashMult = if (doctrine == ExpeditionDoctrine.MIDAS) 2.40 else 1.0
            val magnetLvl = GameCatalog.skillLevel(save, ActiveSkillType.SOLAR_MAGNET)
            val overclockLvl = GameCatalog.skillLevel(save, ActiveSkillType.SWARM_OVERCLOCK)
            val magnetCashMult = if (skills.isMagnetActive) GameCatalog.magnetCashMult(magnetLvl) else 1.0
            val medalCashMult = com.example.data.MedalsCatalog.totalCashMultiplier(save)
            val dailyChampCashBuff = if (GameCatalog.isDailyChampionBuffActive(save)) 1.25 else 1.0
            val eventCashMult = when (evType) {
                com.example.data.OrbitalEventType.QUANTUM_ECLIPSE -> 2.0
                com.example.data.OrbitalEventType.ZERO_GRAVITY -> 1.60
                else -> 1.0
            }
            val eventDmgMult = if (evType == com.example.data.OrbitalEventType.CORE_FURY) 1.40 else 1.0
            val valuePerCarrot = PlanetWorldGenerator.carrotCashValue(save, planet, relicBonusSum, surgeMult) *
                treeStats.valueMult *
                medalCashMult * dailyChampCashBuff * eventCashMult *
                codexMult * (1.0 + (combo.multiplier - 1.0) * 0.65) * midasCashMult * magnetCashMult *
                anomaly.carrotValueMult * anomalyMastery * overdriveMult
            val cellBonusMult = GameCatalog.sectorBonusMultiplier(save.upgradeLevel(GameCatalog.UP_SECTOR_BONUS)) + treeStats.sectorBonusAdd
            val baseDamage = GameCatalog.effectiveGlobalDamage(save, relicBonusSum) * codexMult * combo.multiplier * overdriveMult * eventDmgMult
            val manualLaserDamage = baseDamage *
                (if (doctrine == ExpeditionDoctrine.SWARM) 0.80 else 1.0) *
                (if (dailyActiveRule == DailyChallengeRule.PRECISION_CRIT) 1.40 else 1.0)
            val critChance = (GameCatalog.critChance(save.upgradeLevel(GameCatalog.UP_CRIT)) +
                treeStats.critChanceAdd +
                com.example.data.MedalsCatalog.totalCritBonus(save) +
                (if (evType == com.example.data.OrbitalEventType.ION_STORM) 0.25f else 0f) +
                anomaly.bonusCritChance +
                (if (doctrine == ExpeditionDoctrine.MIDAS) 0.25f else 0f) +
                (if (dailyActiveRule == DailyChallengeRule.PRECISION_CRIT) 0.50f else 0f)).coerceAtMost(0.95f)
            val critMult = maxOf(
                GameCatalog.critMultiplier(save.upgradeLevel(GameCatalog.UP_CRIT)) + treeStats.critMultAdd,
                if (dailyActiveRule == DailyChallengeRule.PRECISION_CRIT) 5.0 else 1.0
            )
            val baseRadiusRad = GameCatalog.harvestRadiusRadians(save.upgradeLevel(GameCatalog.UP_RADIUS) + treeStats.radiusLevels)
            val magnetRadMult = if (skills.isMagnetActive) GameCatalog.magnetRadiusMult(magnetLvl) else 1.0f
            val overdriveRadMult = if (overdriveSec > 0.05f) 1.25f else 1.0f
            val radiusRad = (baseRadiusRad *
                magnetRadMult * overdriveRadMult *
                (if (dailyActiveRule == DailyChallengeRule.PRECISION_CRIT) 0.58f else 1.0f)).coerceIn(0.045f, 0.55f)

            val doctrineFleetSpeed = if (doctrine == ExpeditionDoctrine.SWARM) 2.0 else 1.0
            val dailyFleetSpeed = if (dailyActiveRule == DailyChallengeRule.SWARM_TURBO) 2.5 else 1.0
            val overclockSpeedMult = if (skills.isOverclockActive) GameCatalog.overclockSpeedMult(overclockLvl) else 1.0
            val zeroGravSpeed = if (evType == com.example.data.OrbitalEventType.ZERO_GRAVITY) 1.80 else 1.0
            val workerSpeed = GameCatalog.workerSpeedMultiplier(save.upgradeLevel(GameCatalog.UP_SPEED)) *
                treeStats.fleetSpeedMult * zeroGravSpeed *
                (1.0 + save.upgradeLevel(GameCatalog.PT_SWARM_DRIVE) * 0.18) *
                anomaly.roverSpeedMult *
                doctrineFleetSpeed * dailyFleetSpeed * overclockSpeedMult

            val doctrineFleetDmg = if (doctrine == ExpeditionDoctrine.SWARM) 1.55 else 1.0
            val dailyFleetDmg = if (dailyActiveRule == DailyChallengeRule.SWARM_TURBO) 1.80 else 1.0
            val overclockDmgMult = if (skills.isOverclockActive) GameCatalog.overclockDamageMult(overclockLvl) else 1.0
            val fleetDmgMultiplier = doctrineFleetDmg * dailyFleetDmg * overclockDmgMult * treeStats.fleetDamageMult

            val desiredScouts = GameCatalog.effectiveWorkerCount(save)
            val desiredDrillers = GameCatalog.effectiveDrillerCount(save)
            val desiredDrones = GameCatalog.effectiveDroneCount(save)
            val carrotsPerWeightUnit = planet.totalCarrots / totalPlanetWeight

            val sparks = snap.sparks.mapNotNull { sp ->
                val nl = sp.life - dt * 2.1f
                if (nl <= 0f) null
                else sp.copy(
                    x = sp.x + sp.vx * dt,
                    y = sp.y + sp.vy * dt,
                    z = sp.z + sp.vz * dt,
                    life = nl
                )
            }.toMutableList()

            val lightningArcs = snap.lightningArcs.mapNotNull { arc ->
                val nl = arc.life - dt * 2.35f
                if (nl <= 0f) null else arc.copy(life = nl)
            }.toMutableList()

            val shockwaves = snap.shockwaves.mapNotNull { sw ->
                val nl = sw.life - dt * 2.05f
                if (nl <= 0f) null else sw.copy(life = nl)
            }.toMutableList()

            val uprootedPops = snap.uprootedPops.mapNotNull { pop ->
                val nl = pop.life - dt * 2.65f
                if (nl <= 0f) null else pop.copy(life = nl)
            }.toMutableList()

            val popups = current.damagePopups.mapNotNull { pop ->
                val nl = pop.life - dt * 1.40f
                if (nl <= 0f) null else pop.copy(life = nl)
            }.toMutableList()

            fun addPopup(nx: Float, ny: Float, nz: Float, dmg: Double, isCrit: Boolean, isBoss: Boolean, customText: String? = null) {
                if (popups.size >= 10) return
                val text = customText ?: buildString {
                    append("-")
                    append(NumberFormatter.formatCompact(dmg, if (dmg < 100.0) 1 else 0))
                    if (isCrit) append(" CRIT!")
                }
                popups.add(
                    DamagePopup3D(
                        id = popupIdCounter++,
                        nx = nx, ny = ny, nz = nz,
                        text = text,
                        isCrit = isCrit,
                        isBoss = isBoss,
                        life = if (isCrit) 1.0f else 0.75f
                    )
                )
            }

            fun addSparksAt(nx: Float, ny: Float, nz: Float, rDist: Float, r: Float, g: Float, b: Float, count: Int) {
                repeat(count) {
                    if (sparks.size >= 72) return
                    val spSpeed = 0.35f + Random.nextFloat() * 0.52f
                    sparks.add(
                        PlanetSpark(
                            x = nx * rDist, y = ny * rDist, z = nz * rDist,
                            vx = nx * spSpeed + (Random.nextFloat() - 0.5f) * 0.38f,
                            vy = ny * spSpeed + (Random.nextFloat() - 0.5f) * 0.38f,
                            vz = nz * spSpeed + (Random.nextFloat() - 0.5f) * 0.38f,
                            r = r, g = g, b = b,
                            life = 0.62f + Random.nextFloat() * 0.35f
                        )
                    )
                }
            }

            fun addLightningArc(
                ax: Float, ay: Float, az: Float, ar: Float,
                bx: Float, by: Float, bz: Float, br: Float,
                r: Float, g: Float, b: Float,
                life: Float = 1.0f
            ) {
                if (lightningArcs.size >= 28) lightningArcs.removeAt(0)
                lightningArcs.add(
                    LightningArc3D(
                        ax = ax, ay = ay, az = az, ar = ar,
                        bx = bx, by = by, bz = bz, br = br,
                        r = r, g = g, b = b,
                        seed = Random.nextFloat() * 100f,
                        life = life
                    )
                )
            }

            fun addShockwave(
                nx: Float, ny: Float, nz: Float, surfaceR: Float,
                maxRadius: Float, r: Float, g: Float, b: Float,
                inward: Boolean = false
            ) {
                if (shockwaves.size >= 16) shockwaves.removeAt(0)
                shockwaves.add(
                    ShockwaveRing3D(
                        nx = nx, ny = ny, nz = nz,
                        surfaceR = surfaceR,
                        maxRadius = maxRadius,
                        r = r, g = g, b = b,
                        inward = inward,
                        life = 1.0f
                    )
                )
            }

            /** Fast 2D grid-bucketed neighborhood query for special carrot AoE powers (Cryo/Plasma/Void/Solar/Twin). */
            fun forEachNearbyAlive(center: CarrotCluster, radiusRadLocal: Float, maxTargets: Int, action: (CarrotCluster) -> Unit) {
                if (clustersByCell.isEmpty()) return
                val cosMin = cos(radiusRadLocal.toDouble()).toFloat()
                val cLat = (center.cellIndex / lonSectors).coerceIn(0, latBands - 1)
                val cLon = (center.cellIndex % lonSectors).coerceIn(0, lonSectors - 1)
                val minLat = (cLat - 1).coerceAtLeast(0)
                val maxLat = (cLat + 1).coerceAtMost(latBands - 1)
                var hit = 0
                outer@ for (lat in minLat..maxLat) {
                    for (dLon in lonOffsets) {
                        val lon = (cLon + dLon + lonSectors) % lonSectors
                        val cell = lat * lonSectors + lon
                        if (cellAliveCount[cell] <= 0) continue
                        val bucket = clustersByCell[cell]
                        for (bi in bucket.indices) {
                            val cand = clusters[bucket[bi]]
                            if (!cand.alive || cand.id == center.id) continue
                            val dot = cand.nx * center.nx + cand.ny * center.ny + cand.nz * center.nz
                            if (dot >= cosMin) {
                                action(cand)
                                hit++
                                if (hit >= maxTargets) break@outer
                            }
                        }
                    }
                }
            }

            var inspected: TargetInspectInfo? = null

            // Helper to deal real HP damage + Chilled fragility + Unique On-Harvest Species Powers & Chain Detonations!
            fun damageCluster(
                c: CarrotCluster,
                rawDmg: Double,
                isPlayerLaser: Boolean,
                allowPopup: Boolean,
                triggerAbility: Boolean = true,
                chainDepth: Int = 0
            ) {
                if (!c.alive || rawDmg <= 0.0) return
                val isCrit = Random.nextFloat() < critChance
                val prestige2Bonus = if (isPlayerLaser && save.hardForkCount >= 2L && c.tier != CarrotTier.CLASSIC) 1.5 else 1.0
                val chilledFragileBonus = if (c.chilled) (if (doctrine == ExpeditionDoctrine.CRYO) 2.00 else 1.50) else 1.0
                val chainMult = if (chainDepth > 0) aoeFuryMult * chainDmgBonus else 1.0
                val finalDmg = rawDmg * (if (isCrit) critMult else 1.0) * prestige2Bonus * chilledFragileBonus * chainMult
                val prevFrac = c.hpFraction

                c.hp = (c.hp - finalDmg.toFloat()).coerceAtLeast(0f)
                if (c.hitFlash <= 0f) {
                    flashingClusterIndices.add(c.id)
                }
                c.hitFlash = 0.22f
                clustersChanged = true
                recordDirtyCluster(c.id)

                if (isPlayerLaser && c.alive) {
                    val curBest = inspected
                    if (curBest == null || c.maxHp > curBest.maxHp) {
                        inspected = TargetInspectInfo(
                            title = if (c.chilled) "${c.tier.label} (Congelata)" else c.tier.label,
                            tier = c.tier,
                            hp = c.hp.toDouble(),
                            maxHp = c.maxHp.toDouble()
                        )
                    }
                }

                if (allowPopup && (isPlayerLaser || isCrit)) {
                    addPopup(c.nx, c.ny, c.nz, finalDmg, isCrit, isBoss = false)
                }
                if (isCrit && isPlayerLaser) {
                    tickSfx = GameSfx.CRIT_HIT
                } else if (isPlayerLaser && tickSfx == null) {
                    tickSfx = GameSfx.LASER_TICK
                }

                val dmgFrac = (prevFrac - c.hpFraction).coerceAtLeast(0f).toDouble()
                val cellIdx = c.cellIndex.coerceIn(0, totalCells - 1)
                totalRemainingWeight = (totalRemainingWeight - dmgFrac).coerceAtLeast(0.0)
                cellRemainingWeight[cellIdx] = (cellRemainingWeight[cellIdx] - dmgFrac).coerceAtLeast(0.0)

                val partialCarrots = dmgFrac * carrotsPerWeightUnit
                val cryoClassicPenalty = if (doctrine == ExpeditionDoctrine.CRYO && c.tier == CarrotTier.CLASSIC) 0.85 else 1.0
                harvestedCarrots += partialCarrots
                earnedCash += partialCarrots * valuePerCarrot * c.tier.valueMultiplier * cryoClassicPenalty

                if (c.hp <= 0.01f) {
                    c.alive = false
                    c.hp = 0f
                    c.chilled = false
                    totalAliveClusters = (totalAliveClusters - 1).coerceAtLeast(0)
                    cellAliveCount[cellIdx] = (cellAliveCount[cellIdx] - 1).coerceAtLeast(0)
                    codexDelta[c.tier.ordinal]++

                    // Launch illustrated flying uprooted carrot pop-out animation (capped for 60fps!)
                    if (uprootedPops.size < 36) {
                        uprootedPops.add(
                            UprootedCarrotPop(
                                nx = c.nx,
                                ny = c.ny,
                                nz = c.nz,
                                surfaceR = c.surfaceR,
                                tier = c.tier,
                                scale = c.scale * (if (overdriveSec > 0.05f) 1.18f else 1f),
                                spinSeed = c.yaw,
                                life = 1f
                            )
                        )
                    }

                    if (c.tier != CarrotTier.CLASSIC) {
                        tickSpecialKills++
                        if (hybrid == com.example.data.CarrotHybridRecipe.GOLDEN_RAIN) {
                            earnedCash += valuePerCarrot * c.tier.valueMultiplier * 0.40
                        }
                    }

                    // Build Chain Fever Combo & Hyper-Overdrive at 100% heat!
                    if (isPlayerLaser) {
                        comboIdleSec = 0f
                        val wasFever = combo.isFever
                        val streakStep = if (c.tier == CarrotTier.TWIN) 2 else 1
                        val nextStreak = (combo.streakCount + streakStep).coerceAtMost(999)
                        val eventFeverMult = if (evType == com.example.data.OrbitalEventType.CORE_FURY) 3.0f else 1.0f
                        val hybridFeverMult = if (hybrid == com.example.data.CarrotHybridRecipe.GOLDEN_RAIN) 1.25f else 1.0f
                        val treeFever = com.example.data.EvolutionCatalog.computeStats(save)
                        val heatGain = when (c.tier) {
                            CarrotTier.SUPERNOVA -> 0.45f
                            CarrotTier.ROYAL_GOLD -> 0.35f
                            CarrotTier.SOLAR_RING -> 0.25f
                            CarrotTier.PRISM -> 0.20f
                            CarrotTier.LIGHTNING, CarrotTier.MAGMA, CarrotTier.BIO_SPORE -> 0.12f
                            CarrotTier.VOID, CarrotTier.PLASMA -> 0.10f
                            CarrotTier.TWIN -> 0.075f
                            else -> 0.052f
                        } * anomaly.feverChargeMult * eventFeverMult * hybridFeverMult * (1.0f + treeFever.feverChargeMultAdd)
                        val nextHeat = (combo.heat + heatGain).coerceIn(0f, 1f)
                        val nowFever = nextHeat >= 0.72f
                        val nextMult = 1.0 + nextHeat * (1.15 + treeFever.comboCashBonus) + (if (nowFever) 0.25 + treeFever.feverDamageBonus else 0.0)
                        combo = ComboFeverState(
                            streakCount = nextStreak,
                            heat = nextHeat,
                            multiplier = nextMult,
                            isFever = nowFever
                        )
                        if (nextHeat >= 0.999f && overdriveSec <= 0.05f) {
                            tickOverdrives++
                            overdriveSec = com.example.data.EvolutionCatalog.overdriveDurationSec(save)
                            val odMult = com.example.data.EvolutionCatalog.overdriveMultiplier(save)
                            addShockwave(c.nx, c.ny, c.nz, c.surfaceR, maxRadius = 0.50f, r = 1.0f, g = 0.85f, b = 0.20f)
                            triggerRareHaptic = true
                            forceUiPublish = true
                            tickSfx = GameSfx.UPGRADE_BUY
                            banner = "🔥 HYPER-OVERDRIVE! ${NumberFormatter.formatMultiplier(odMult)} DANNO & CREDITI (${overdriveSec.toInt()}s)!"
                        } else if (!wasFever && nowFever) {
                            triggerRareHaptic = true
                            forceUiPublish = true
                            banner = "FEVER LASER ATTIVO! ${NumberFormatter.formatMultiplier(nextMult)} Danno & Crediti!"
                        }
                    }

                    // Bonus Bit-Shard drop chance from MUT_SHARD_LUCK & STELLAR_FISSION hybrid on any special carrot!
                    if (c.tier != CarrotTier.CLASSIC && c.tier != CarrotTier.TWIN) {
                        val hybridShardBonus = if (hybrid == com.example.data.CarrotHybridRecipe.STELLAR_FISSION) 0.20f else 0f
                        val shardLuck = (com.example.data.EvolutionCatalog.extraShardChance(save) + hybridShardBonus).coerceAtMost(0.95f)
                        if (shardLuck > 0f && Random.nextFloat() < shardLuck) {
                            save = save.copy(storedBitShards = save.storedBitShards + 1.0)
                            if (isPlayerLaser) {
                                addPopup(c.nx, c.ny, c.nz, 0.0, isCrit = true, isBoss = false, customText = "+1 💎 SHARD!")
                            }
                        }
                    }

                    // UNIQUE ON-HARVEST SPECIAL ABILITY + CHAIN DETONATIONS!
                    val canTriggerChain = (triggerAbility || (chainDepth > 0 && chainDepth <= maxChainDepth))
                    val nextChainDepth = chainDepth + 1
                    val allowNextChain = nextChainDepth <= maxChainDepth
                    if (canTriggerChain && c.tier != CarrotTier.CLASSIC) {
                        if (chainDepth > 0) {
                            tickChains++
                            addPopup(c.nx, c.ny, c.nz, 0.0, isCrit = true, isBoss = false, customText = "CATENA ×${chainDepth + 1}!")
                        }
                        if (isPlayerLaser || chainDepth > 0) {
                            val powerSfx = when (c.tier) {
                                CarrotTier.CRYO -> GameSfx.POWER_CRYO
                                CarrotTier.LIGHTNING -> GameSfx.POWER_LIGHTNING
                                CarrotTier.MAGMA -> GameSfx.POWER_MAGMA
                                CarrotTier.BIO_SPORE -> GameSfx.POWER_SPORE
                                CarrotTier.PLASMA -> GameSfx.POWER_PLASMA
                                CarrotTier.VOID -> GameSfx.POWER_VOID
                                CarrotTier.PRISM -> GameSfx.POWER_PRISM
                                CarrotTier.SOLAR_RING -> GameSfx.POWER_SOLAR
                                CarrotTier.ROYAL_GOLD -> GameSfx.POWER_ROYAL
                                CarrotTier.SUPERNOVA -> GameSfx.POWER_SUPERNOVA
                                else -> null
                            }
                            if (powerSfx != null) tickSfx = powerSfx
                        }
                        when (c.tier) {
                            CarrotTier.TWIN -> {
                                // Non Comune: strikes 1 adjacent carrot with a quick golden-orange twin slash
                                forEachNearbyAlive(c, radiusRadLocal = 0.22f, maxTargets = 1) { nb ->
                                    addLightningArc(
                                        c.nx, c.ny, c.nz, c.surfaceR,
                                        nb.nx, nb.ny, nb.nz, nb.surfaceR,
                                        1.0f, 0.54f, 0.14f, life = 0.65f
                                    )
                                    addSparksAt(nb.nx, nb.ny, nb.nz, nb.surfaceR + 0.03f, 1.0f, 0.58f, 0.18f, 2)
                                    damageCluster(nb, baseDamage * 1.15, isPlayerLaser = false, allowPopup = false, triggerAbility = allowNextChain, chainDepth = nextChainDepth)
                                }
                            }
                            CarrotTier.LIGHTNING -> {
                                // FOLGORE: Tempesta a Catena — shoots real 3D chaining jagged lightning bolts at 5 nearby carrots!
                                val chainDmg = maxOf(baseDamage * 1.85, c.maxHp * 0.45)
                                var zapped = 0
                                var prevX = c.nx; var prevY = c.ny; var prevZ = c.nz; var prevR = c.surfaceR
                                addShockwave(c.nx, c.ny, c.nz, c.surfaceR, maxRadius = 0.24f, r = 1.0f, g = 0.92f, b = 0.22f)
                                forEachNearbyAlive(c, radiusRadLocal = 0.38f, maxTargets = 5) { nb ->
                                    val isCyan = (zapped % 2 == 1)
                                    // Direct bolt from extracted carrot + chain jump between targets!
                                    addLightningArc(
                                        prevX, prevY, prevZ, prevR,
                                        nb.nx, nb.ny, nb.nz, nb.surfaceR,
                                        if (isCyan) 0.24f else 1.0f,
                                        if (isCyan) 0.92f else 0.90f,
                                        if (isCyan) 1.0f else 0.20f,
                                        life = 1.0f
                                    )
                                    if (zapped > 0) {
                                        addLightningArc(
                                            c.nx, c.ny, c.nz, c.surfaceR,
                                            nb.nx, nb.ny, nb.nz, nb.surfaceR,
                                            0.30f, 0.92f, 1.0f,
                                            life = 0.72f
                                        )
                                    }
                                    prevX = nb.nx; prevY = nb.ny; prevZ = nb.nz; prevR = nb.surfaceR
                                    zapped++
                                    damageCluster(nb, chainDmg, isPlayerLaser = false, allowPopup = false, triggerAbility = allowNextChain, chainDepth = nextChainDepth)
                                    addSparksAt(nb.nx, nb.ny, nb.nz, nb.surfaceR + 0.04f, 1.0f, 0.94f, 0.28f, 3)
                                    addSparksAt(nb.nx, nb.ny, nb.nz, nb.surfaceR + 0.03f, 0.28f, 0.92f, 1.0f, 2)
                                }
                                if (zapped > 0) {
                                    if (isPlayerLaser) {
                                        addPopup(c.nx, c.ny, c.nz, 0.0, isCrit = true, isBoss = false, customText = "FULMINE ×$zapped!")
                                        tickSfx = GameSfx.CRIT_HIT
                                    }
                                }
                            }
                            CarrotTier.CRYO -> {
                                // Rara: Onda Criogenica — icy blast shockwave freezes & weakens nearby carrots!
                                val cryoRadius = if (doctrine == ExpeditionDoctrine.CRYO) 0.45f else 0.28f
                                val cryoTargets = if (doctrine == ExpeditionDoctrine.CRYO) 11 else 6
                                addShockwave(c.nx, c.ny, c.nz, c.surfaceR, maxRadius = cryoRadius * 0.75f, r = 0.24f, g = 0.92f, b = 1.0f)
                                var chilledCount = 0
                                forEachNearbyAlive(c, radiusRadLocal = cryoRadius, maxTargets = cryoTargets) { nb ->
                                    nb.chilled = true
                                    chilledCount++
                                    damageCluster(nb, nb.maxHp * 0.25, isPlayerLaser = false, allowPopup = false, triggerAbility = allowNextChain, chainDepth = nextChainDepth)
                                    addSparksAt(nb.nx, nb.ny, nb.nz, nb.surfaceR + 0.03f, 0.26f, 0.94f, 1.0f, 2)
                                }
                                if (chilledCount > 0 && isPlayerLaser) {
                                    addPopup(c.nx, c.ny, c.nz, 0.0, isCrit = false, isBoss = false, customText = "GELO ×$chilledCount!")
                                }
                            }
                            CarrotTier.PLASMA -> {
                                // Epica: Supernova Plasma — blazing magenta shockwave + plasma discharges across 5 carrots!
                                addShockwave(c.nx, c.ny, c.nz, c.surfaceR, maxRadius = 0.28f, r = 0.96f, g = 0.28f, b = 1.0f)
                                var zapped = 0
                                forEachNearbyAlive(c, radiusRadLocal = 0.36f, maxTargets = 5) { nb ->
                                    zapped++
                                    addLightningArc(
                                        c.nx, c.ny, c.nz, c.surfaceR,
                                        nb.nx, nb.ny, nb.nz, nb.surfaceR,
                                        0.96f, 0.26f, 1.0f, life = 0.92f
                                    )
                                    damageCluster(nb, baseDamage * 1.70, isPlayerLaser = false, allowPopup = false, triggerAbility = allowNextChain, chainDepth = nextChainDepth)
                                    addSparksAt(nb.nx, nb.ny, nb.nz, nb.surfaceR + 0.04f, 0.96f, 0.30f, 1.0f, 3)
                                }
                                if (zapped > 0 && isPlayerLaser) {
                                    addPopup(c.nx, c.ny, c.nz, 0.0, isCrit = true, isBoss = false, customText = "PLASMA ×$zapped!")
                                    tickSfx = GameSfx.CRIT_HIT
                                }
                            }
                            CarrotTier.VOID -> {
                                // Leggendaria: Implosione Gravitazionale — inward imploding shockwave + gravity tendrils!
                                addShockwave(c.nx, c.ny, c.nz, c.surfaceR, maxRadius = 0.34f, r = 0.66f, g = 0.22f, b = 1.0f, inward = true)
                                var pulled = 0
                                forEachNearbyAlive(c, radiusRadLocal = 0.38f, maxTargets = 9) { nb ->
                                    pulled++
                                    if (pulled <= 5) {
                                        addLightningArc(
                                            nb.nx, nb.ny, nb.nz, nb.surfaceR,
                                            c.nx, c.ny, c.nz, c.surfaceR + 0.03f,
                                            0.64f, 0.22f, 1.0f, life = 0.85f
                                        )
                                    }
                                    val voidDmg = maxOf(baseDamage * 1.35, nb.maxHp * 0.22)
                                    damageCluster(nb, voidDmg, isPlayerLaser = false, allowPopup = false, triggerAbility = allowNextChain, chainDepth = nextChainDepth)
                                    addSparksAt(nb.nx, nb.ny, nb.nz, nb.surfaceR + 0.03f, 0.72f, 0.30f, 1.0f, 2)
                                }
                                if (pulled > 0 && isPlayerLaser) {
                                    addPopup(c.nx, c.ny, c.nz, 0.0, isCrit = true, isBoss = false, customText = "VORTICE ×$pulled!")
                                }
                            }
                            CarrotTier.SOLAR_RING -> {
                                // Mitica: Anello Solare — radiant golden solar blast wave + burns 6 nearby carrots!
                                addShockwave(c.nx, c.ny, c.nz, c.surfaceR, maxRadius = 0.32f, r = 1.0f, g = 0.72f, b = 0.16f)
                                forEachNearbyAlive(c, radiusRadLocal = 0.36f, maxTargets = 6) { nb ->
                                    damageCluster(nb, baseDamage * 1.50, isPlayerLaser = false, allowPopup = false, triggerAbility = allowNextChain, chainDepth = nextChainDepth)
                                    addSparksAt(nb.nx, nb.ny, nb.nz, nb.surfaceR + 0.04f, 1.0f, 0.74f, 0.18f, 3)
                                }
                                if (isPlayerLaser) {
                                    addPopup(c.nx, c.ny, c.nz, 0.0, isCrit = true, isBoss = false, customText = "SOLARE +25%!")
                                }
                            }
                            CarrotTier.ROYAL_GOLD -> {
                                // Reale: Decreto del Re — 24k golden shockwave + instant treasure bonus!
                                addShockwave(c.nx, c.ny, c.nz, c.surfaceR, maxRadius = 0.30f, r = 1.0f, g = 0.88f, b = 0.24f)
                                val royalBonus = valuePerCarrot * 18.0
                                earnedCash += royalBonus
                                if (isPlayerLaser) {
                                    addPopup(c.nx, c.ny, c.nz, royalBonus, isCrit = true, isBoss = false, customText = "+${NumberFormatter.formatCash(royalBonus)} RE!")
                                }
                            }
                            CarrotTier.MAGMA -> {
                                // Vulcanica: Eruzione Vulcanica — fiery shockwave + molten burns on 7 nearby carrots!
                                val isVolcanicStorm = workingState.activeHybrid == com.example.data.CarrotHybridRecipe.VOLCANIC_STORM
                                addShockwave(c.nx, c.ny, c.nz, c.surfaceR, maxRadius = if (isVolcanicStorm) 0.38f else 0.31f, r = 1.0f, g = 0.36f, b = 0.08f)
                                var burned = 0
                                val magmaDmg = maxOf(baseDamage * 1.55, c.maxHp * 0.35) * if (isVolcanicStorm) 1.30 else 1.0
                                forEachNearbyAlive(c, radiusRadLocal = 0.36f, maxTargets = 7) { nb ->
                                    burned++
                                    damageCluster(nb, magmaDmg, isPlayerLaser = false, allowPopup = false, triggerAbility = allowNextChain, chainDepth = nextChainDepth)
                                    addSparksAt(nb.nx, nb.ny, nb.nz, nb.surfaceR + 0.04f, 1.0f, 0.38f, 0.10f, 3)
                                    if (isVolcanicStorm && burned <= 3) {
                                        addLightningArc(c.nx, c.ny, c.nz, c.surfaceR + 0.03f, nb.nx, nb.ny, nb.nz, nb.surfaceR + 0.03f, 0.40f, 0.92f, 1.0f)
                                    }
                                }
                                if (burned > 0 && isPlayerLaser) {
                                    addPopup(c.nx, c.ny, c.nz, 0.0, isCrit = true, isBoss = false, customText = if (isVolcanicStorm) "TEMPESTA MAGMA ×$burned!" else "MAGMA ×$burned!")
                                    tickSfx = GameSfx.CRIT_HIT
                                }
                            }
                            CarrotTier.BIO_SPORE -> {
                                // Bio-Tossica: Nube di Spore — corrodes 32% max HP off 8 nearby carrots!
                                val sporeMult = if (workingState.activeHybrid == com.example.data.CarrotHybridRecipe.CORROSIVE_FROST) 1.25 else 1.0
                                addShockwave(c.nx, c.ny, c.nz, c.surfaceR, maxRadius = 0.35f, r = 0.56f, g = 1.0f, b = 0.20f)
                                var corroded = 0
                                forEachNearbyAlive(c, radiusRadLocal = 0.40f, maxTargets = 8) { nb ->
                                    corroded++
                                    damageCluster(nb, nb.maxHp * 0.32 * sporeMult, isPlayerLaser = false, allowPopup = false, triggerAbility = allowNextChain, chainDepth = nextChainDepth)
                                    addSparksAt(nb.nx, nb.ny, nb.nz, nb.surfaceR + 0.035f, 0.62f, 1.0f, 0.24f, 2)
                                }
                                if (corroded > 0 && isPlayerLaser) {
                                    addPopup(c.nx, c.ny, c.nz, 0.0, isCrit = true, isBoss = false, customText = "SPORE ×$corroded!")
                                }
                            }
                            CarrotTier.PRISM -> {
                                // Prismatica: Rifrazione Arcobaleno — 6 rainbow rays + instant cash shimmer!
                                addShockwave(c.nx, c.ny, c.nz, c.surfaceR, maxRadius = 0.34f, r = 1.0f, g = 0.48f, b = 0.90f)
                                val prismDmg = maxOf(baseDamage * 2.10, c.maxHp * 0.40)
                                val prismBonus = valuePerCarrot * 9.0
                                earnedCash += prismBonus
                                var hitCount = 0
                                forEachNearbyAlive(c, radiusRadLocal = 0.40f, maxTargets = 6) { nb ->
                                    val rc = when (hitCount % 3) {
                                        0 -> Triple(1.0f, 0.42f, 0.84f)
                                        1 -> Triple(0.32f, 0.96f, 1.0f)
                                        else -> Triple(1.0f, 0.94f, 0.36f)
                                    }
                                    addLightningArc(
                                        c.nx, c.ny, c.nz, c.surfaceR,
                                        nb.nx, nb.ny, nb.nz, nb.surfaceR,
                                        rc.first, rc.second, rc.third, life = 0.95f
                                    )
                                    damageCluster(nb, prismDmg, isPlayerLaser = false, allowPopup = false, triggerAbility = allowNextChain, chainDepth = nextChainDepth)
                                    addSparksAt(nb.nx, nb.ny, nb.nz, nb.surfaceR + 0.04f, rc.first, rc.second, rc.third, 3)
                                    hitCount++
                                }
                                if (hitCount > 0 && isPlayerLaser) {
                                    addPopup(c.nx, c.ny, c.nz, prismBonus, isCrit = true, isBoss = false, customText = "PRISMA ×$hitCount!")
                                    tickSfx = GameSfx.CRIT_HIT
                                }
                            }
                            CarrotTier.SUPERNOVA -> {
                                // Cosmica: Collasso Stellare — twin shockwaves hitting 12 neighbors for 280% damage + massive Fever!
                                addShockwave(c.nx, c.ny, c.nz, c.surfaceR, maxRadius = 0.46f, r = 1.0f, g = 0.88f, b = 0.44f)
                                addShockwave(c.nx, c.ny, c.nz, c.surfaceR, maxRadius = 0.34f, r = 0.32f, g = 0.94f, b = 1.0f, inward = true)
                                val novaDmg = maxOf(baseDamage * 2.80, c.maxHp * 0.45)
                                var blasted = 0
                                forEachNearbyAlive(c, radiusRadLocal = 0.46f, maxTargets = 12) { nb ->
                                    blasted++
                                    addLightningArc(
                                        c.nx, c.ny, c.nz, c.surfaceR,
                                        nb.nx, nb.ny, nb.nz, nb.surfaceR,
                                        1.0f, 0.82f, 0.36f, life = 1.0f
                                    )
                                    damageCluster(nb, novaDmg, isPlayerLaser = false, allowPopup = false, triggerAbility = allowNextChain, chainDepth = nextChainDepth)
                                    addSparksAt(nb.nx, nb.ny, nb.nz, nb.surfaceR + 0.045f, 1.0f, 0.90f, 0.50f, 3)
                                }
                                if (isPlayerLaser) {
                                    addPopup(c.nx, c.ny, c.nz, 0.0, isCrit = true, isBoss = false, customText = "SUPERNOVA ×$blasted!")
                                    tickSfx = GameSfx.CRIT_HIT
                                    triggerRareHaptic = true
                                }
                            }
                            CarrotTier.CLASSIC -> Unit
                        }
                    }

                    if (isPlayerLaser && tickSfx != GameSfx.CRIT_HIT) {
                        tickSfx = GameSfx.CARROT_POP
                    }
                    var sr = 1.0f; var sg = 0.56f; var sb = 0.14f
                    when (c.tier) {
                        CarrotTier.ROYAL_GOLD -> { sr = 1.0f; sg = 0.88f; sb = 0.22f }
                        CarrotTier.SOLAR_RING -> { sr = 1.0f; sg = 0.64f; sb = 0.14f }
                        CarrotTier.VOID -> { sr = 0.68f; sg = 0.22f; sb = 1.0f }
                        CarrotTier.PLASMA -> { sr = 0.95f; sg = 0.28f; sb = 1.0f }
                        CarrotTier.CRYO -> { sr = 0.24f; sg = 0.90f; sb = 1.0f }
                        CarrotTier.LIGHTNING -> { sr = 1.0f; sg = 0.92f; sb = 0.24f }
                        CarrotTier.TWIN -> { sr = 1.0f; sg = 0.44f; sb = 0.12f }
                        CarrotTier.MAGMA -> { sr = 1.0f; sg = 0.36f; sb = 0.08f }
                        CarrotTier.BIO_SPORE -> { sr = 0.56f; sg = 1.0f; sb = 0.22f }
                        CarrotTier.PRISM -> { sr = 1.0f; sg = 0.54f; sb = 0.92f }
                        CarrotTier.SUPERNOVA -> { sr = 1.0f; sg = 0.95f; sb = 0.62f }
                        CarrotTier.CLASSIC -> Unit
                    }
                    val sparkCount = when (c.tier) {
                        CarrotTier.SUPERNOVA -> 8
                        CarrotTier.ROYAL_GOLD, CarrotTier.PRISM -> 6
                        CarrotTier.LIGHTNING, CarrotTier.SOLAR_RING, CarrotTier.VOID, CarrotTier.PLASMA, CarrotTier.MAGMA, CarrotTier.BIO_SPORE -> 4
                        CarrotTier.CRYO -> 3
                        else -> 2
                    }
                    addSparksAt(c.nx, c.ny, c.nz, c.surfaceR + 0.035f, sr, sg, sb, sparkCount)
                    // Visible soil clod burst right at the ground socket so uprooting reads unmistakably!
                    addSparksAt(c.nx, c.ny, c.nz, c.surfaceR + 0.014f, 0.48f, 0.34f, 0.19f, 3)

                    // Check 100% Grid Cell completion with strictly proportional, balanced reward!
                    if (cellAliveCount[cellIdx] == 0 && cellIsPlayable[cellIdx] && !cellClearedNotified[cellIdx]) {
                        cellClearedNotified[cellIdx] = true
                        cellRemainingWeight[cellIdx] = 0.0
                        completedCellFlags[cellIdx] = 0xFF.toByte()
                        gridFlagsChanged = true
                        completedCount++
                        tickSectorsDone++
                        forceUiPublish = true

                        val cellCarrots = cellTotalWeight[cellIdx] * carrotsPerWeightUnit
                        val cellCashBonus = cellCarrots * valuePerCarrot * 0.18 * cellBonusMult
                        earnedCash += cellCashBonus

                        val code = PlanetTopography.gridCellCode(cellIdx, lonSectors)
                        sectorEvent = SectorCompletionEvent(
                            id = sectorEventIdCounter++,
                            cellCode = code,
                            completedCount = completedCount,
                            totalPlayableCells = totalPlayableCells,
                            bonusCash = cellCashBonus
                        )
                        val (cx, cy, cz) = PlanetTopography.gridCellCenterNormal(cellIdx, lonSectors, latBands)
                        addShockwave(cx, cy, cz, 1.04f, maxRadius = 0.30f, r = 0.20f, g = 0.96f, b = 0.62f)
                        addSparksAt(cx, cy, cz, 1.06f, 0.20f, 0.96f, 0.62f, 8)
                        triggerRareHaptic = true
                        tickSfx = GameSfx.UPGRADE_BUY
                    }

                    // Rare Crowned Royal Gold, Solar Ring & Supernova carrots yield Bit-Shards; Royal Gold / Supernova carry Relic roll
                    if (c.tier == CarrotTier.SUPERNOVA) {
                        save = save.copy(storedBitShards = save.storedBitShards + 2.0)
                    } else if (c.tier == CarrotTier.ROYAL_GOLD || c.tier == CarrotTier.SOLAR_RING) {
                        save = save.copy(storedBitShards = save.storedBitShards + 1.0)
                    }
                    if (c.tier == CarrotTier.ROYAL_GOLD || c.tier == CarrotTier.SUPERNOVA) {
                        val cooldownElapsed = (nowMs - lastRandomRelicDropMs) >= 240_000L
                        if (foundRelicSpec == null && cooldownElapsed && randomRelicsFoundOnPlanet < 1) {
                            val undiscovered = GameCatalog.relics.filter { spec ->
                                current.relics.none { it.relicKey == spec.key }
                            }
                            val relicChance = if (save.hardForkCount >= 3L) 0.016f else 0.009f
                            if (undiscovered.isNotEmpty() && Random.nextFloat() < relicChance) {
                                foundRelicSpec = undiscovered.random()
                                lastRandomRelicDropMs = nowMs
                                randomRelicsFoundOnPlanet++
                            }
                        }
                    }
                }
            }

            // 2. Boss Fight Tick
            var boss = current.bossState
            if (boss != null && boss.active && !boss.defeated) {
                val nextAngle = boss.orbitAngleRad + dt * 0.58f
                val coreX = sin(nextAngle * 0.42f) * 0.96f
                val coreY = sin(nextAngle * 0.28f) * 0.26f
                val coreZ = cos(nextAngle * 0.42f) * 0.96f
                val cl = sqrt(coreX * coreX + coreY * coreY + coreZ * coreZ).coerceAtLeast(0.0001f)
                var nextShields = boss.shields
                var nextRegen = boss.shieldRegenTimer
                if (nextShields.none { it.alive }) {
                    nextRegen -= dt
                    if (nextRegen <= 0f) {
                        val brokenIdx = nextShields.indexOfFirst { !it.alive }
                        if (brokenIdx >= 0) {
                            nextShields = nextShields.mapIndexed { idx, s ->
                                if (idx == brokenIdx) s.copy(hp = s.maxHp * 0.65) else s
                            }
                            banner = "${boss.spec.name} rigenera uno Scudo Energetico!"
                        }
                        nextRegen = 15f
                    }
                }
                boss = boss.copy(
                    timeRemainingSec = (boss.timeRemainingSec - dt).coerceAtLeast(0f),
                    orbitAngleRad = nextAngle,
                    coreNx = coreX / cl,
                    coreNy = coreY / cl,
                    coreNz = coreZ / cl,
                    hitFlash = (boss.hitFlash - dt * 5f).coerceAtLeast(0f),
                    shields = nextShields,
                    shieldRegenTimer = nextRegen
                )

                fun applyBossAttack(ax: Float, ay: Float, az: Float, rawDmg: Double, isPlayer: Boolean, hitConeRad: Float) {
                    val b = boss ?: return
                    if (!b.active || b.defeated) return
                    val isCrit = Random.nextFloat() < critChance
                    val p2Bonus = if (isPlayer && save.hardForkCount >= 2L) 1.5 else 1.0
                    val hitDmg = rawDmg * (if (isCrit) critMult else 1.0) * p2Bonus
                    val coneCos = cos(hitConeRad.toDouble()).toFloat()

                    var hitShieldIdx = -1
                    var shX = b.coreNx; var shY = b.coreNy; var shZ = b.coreNz
                    for (idx in b.shields.indices) {
                        val sh = b.shields[idx]
                        if (!sh.alive) continue
                        PlanetWorldGenerator.bossShieldNormalInto(scratchVec3, b, sh)
                        val dot = ax * scratchVec3[0] + ay * scratchVec3[1] + az * scratchVec3[2]
                        if (dot >= coneCos) {
                            hitShieldIdx = idx
                            shX = scratchVec3[0]; shY = scratchVec3[1]; shZ = scratchVec3[2]
                            break
                        }
                    }

                    if (hitShieldIdx >= 0) {
                        val sh = b.shields[hitShieldIdx]
                        val newHp = (sh.hp - hitDmg).coerceAtLeast(0.0)
                        val updatedShields = b.shields.mapIndexed { idx, node ->
                            if (idx == hitShieldIdx) node.copy(hp = newHp) else node
                        }
                        boss = b.copy(shields = updatedShields, hitFlash = 0.16f)
                        if (isPlayer) {
                            addPopup(shX, shY, shZ, hitDmg, isCrit, isBoss = true)
                            addSparksAt(shX, shY, shZ, 1.25f, 0.35f, 0.95f, 1.0f, 3)
                        }
                        if (newHp <= 0.01) {
                            tickSfx = GameSfx.SHIELD_BREAK
                            triggerRareHaptic = true
                            forceUiPublish = true
                            addSparksAt(shX, shY, shZ, 1.25f, 1.0f, 0.95f, 0.45f, 10)
                            val rem = updatedShields.count { it.alive }
                            banner = if (rem == 0) {
                                "TUTTI GLI SCUDI DISTRUTTI! Attacca il Nucleo di ${b.spec.name}!"
                            } else {
                                "Scudo energetico distrutto! Rimasti: $rem"
                            }
                        } else if (isPlayer && tickSfx == null) {
                            tickSfx = if (isCrit) GameSfx.CRIT_HIT else GameSfx.LASER_TICK
                        }
                        return
                    }

                    val coreDot = ax * b.coreNx + ay * b.coreNy + az * b.coreNz
                    if (coreDot >= cos((hitConeRad + 0.12f).toDouble()).toFloat()) {
                        val shieldScale = if (b.isShielded) 0.25 else 1.25
                        val coreDmg = hitDmg * shieldScale
                        val nextHp = (b.hp - coreDmg).coerceAtLeast(0.0)
                        boss = b.copy(hp = nextHp, hitFlash = 0.20f)
                        if (isPlayer) {
                            val label = if (b.isShielded) {
                                "-${NumberFormatter.formatCompact(coreDmg, 0)} SCUDO"
                            } else null
                            addPopup(b.coreNx, b.coreNy, b.coreNz, coreDmg, isCrit && !b.isShielded, isBoss = true, customText = label)
                            addSparksAt(b.coreNx, b.coreNy, b.coreNz, 1.26f, 1.0f, 0.38f, 0.22f, 3)
                            if (tickSfx == null) tickSfx = if (isCrit) GameSfx.CRIT_HIT else GameSfx.LASER_TICK
                        }
                        if (nextHp <= 0.01) {
                            val arkMult = if (save.hardForkCount >= 8L) 2L else 1L
                            val bonusPrestige = b.spec.rewardPrestigeBonus * arkMult
                            val bonusCash = b.spec.rewardCashBonus * GameCatalog.totalPrestigeMultiplier(save) * (1.0 + relicBonusSum)
                            val nextUpgrades = save.upgrades.toMutableMap()
                            val prevTotalPts = maxOf(save.upgradeLong(GameCatalog.KEY_TOTAL_PRESTIGE_PTS), save.quantumCores)
                            nextUpgrades[GameCatalog.KEY_TOTAL_PRESTIGE_PTS] = prevTotalPts + bonusPrestige
                            save = save.copy(
                                cash = save.cash + bonusCash,
                                lifetimeEarnings = save.lifetimeEarnings + bonusCash,
                                totalEarningsAllTime = save.totalEarningsAllTime + bonusCash,
                                quantumCores = save.quantumCores + bonusPrestige,
                                bestCombo = save.bestCombo + 1L,
                                upgrades = nextUpgrades
                            )
                            hasUnsavedChanges = true
                            boss = b.copy(active = false, defeated = true, hp = 0.0)
                            tickSfx = GameSfx.BOSS_VICTORY
                            triggerRareHaptic = true
                            forceUiPublish = true
                            addSparksAt(b.coreNx, b.coreNy, b.coreNz, 1.26f, 1.0f, 0.86f, 0.22f, 14)
                            banner = "BOSS ${b.spec.name} SCONFITTO! +${NumberFormatter.formatCash(bonusCash)} e +${NumberFormatter.formatCompact(bonusPrestige.toDouble(), 0)} pt Prestigio!"
                            if (foundRelicSpec == null) {
                                val undiscovered = GameCatalog.relics.filter { spec ->
                                    current.relics.none { it.relicKey == spec.key }
                                }
                                if (undiscovered.isNotEmpty()) {
                                    foundRelicSpec = undiscovered.first()
                                }
                            }
                        }
                    }
                }

                val beam = touchBeamTarget
                touchBeamCooldown = (touchBeamCooldown - dt).coerceAtLeast(0f)
                if (beam != null && touchBeamCooldown <= 0f) {
                    touchBeamCooldown = 0.11f
                    applyBossAttack(beam.first, beam.second, beam.third, manualLaserDamage * 1.45, isPlayer = true, hitConeRad = (radiusRad + 0.12f).coerceAtLeast(0.24f))
                }

                val totalFleetNow = desiredScouts + desiredDrillers + desiredDrones
                if (totalFleetNow > 0 && boss?.active == true) {
                    // Drillers deal 2.5x anti-armor damage to Boss & Shields!
                    val bossFleetWeight = desiredScouts * 0.42 + desiredDrillers * 1.05 + desiredDrones * 0.65
                    val swarmDps = baseDamage * bossFleetWeight * workerSpeed * fleetDmgMultiplier
                    val activeBoss = boss!!
                    val aliveShield = activeBoss.shields.firstOrNull { it.alive }
                    val tx: Float; val ty: Float; val tz: Float
                    if (aliveShield != null) {
                        PlanetWorldGenerator.bossShieldNormalInto(scratchVec3, activeBoss, aliveShield)
                        tx = scratchVec3[0]; ty = scratchVec3[1]; tz = scratchVec3[2]
                    } else {
                        tx = activeBoss.coreNx; ty = activeBoss.coreNy; tz = activeBoss.coreNz
                    }
                    applyBossAttack(tx, ty, tz, swarmDps * dt, isPlayer = false, hitConeRad = 0.25f)
                }

                if (boss?.active == true && boss!!.timeRemainingSec <= 0f) {
                    boss = boss!!.copy(active = false, defeated = false)
                    banner = "${boss!!.spec.name} si è ritirato! Potenzia Danno & Critico e premi SFIDA IL BOSS!"
                    triggerRareHaptic = true
                }
            }

            // 2b. Golden Supply Capsule / Meteor Event Spawn & Laser Interaction!
            var meteor = current.goldenMeteor
            val meteorRateMult = if (doctrine == ExpeditionDoctrine.MIDAS) 2.0f else 1.0f
            if (boss?.active == true) {
                meteor = null
            } else if (meteor != null) {
                val remSec = meteor.remainingSec - dt
                val nextFlash = (meteor.hitFlash - dt * 5.5f).coerceAtLeast(0f)
                meteor = if (remSec <= 0f) {
                    nextMeteorInSec = (50f + Random.nextFloat() * 22f) / meteorRateMult
                    null
                } else {
                    meteor.copy(remainingSec = remSec, hitFlash = nextFlash)
                }
            } else if (totalAliveClusters > 12) {
                nextMeteorInSec -= dt * meteorRateMult
                if (nextMeteorInSec <= 0f) {
                    // Pick an alive cluster on land so the Golden Capsule lands on a visible, reachable continent!
                    val startIdx = Random.nextInt(clusters.size.coerceAtLeast(1))
                    var chosen: CarrotCluster? = null
                    for (step in 0 until minOf(clusters.size, 220)) {
                        val cand = clusters[(startIdx + step) % clusters.size]
                        if (cand.alive) {
                            chosen = cand
                            break
                        }
                    }
                    if (chosen != null) {
                        val code = PlanetTopography.gridCellCode(chosen.cellIndex, lonSectors)
                        // Balanced to ~1.8s of focused 1-finger laser fire!
                        val meteorHp = (baseDamage * 14.0).coerceAtLeast(planet.baseCarrotHp * 6.0)
                        meteor = GoldenMeteorNode(
                            id = meteorIdCounter++,
                            nx = chosen.nx,
                            ny = chosen.ny,
                            nz = chosen.nz,
                            surfaceR = chosen.surfaceR,
                            cellCode = code,
                            hp = meteorHp,
                            maxHp = meteorHp,
                            remainingSec = 32f
                        )
                        banner = "CAPSULA DORATA atterrata in Cella $code! Colpiscila col laser!"
                        triggerRareHaptic = true
                        tickSfx = GameSfx.UPGRADE_BUY
                    } else {
                        nextMeteorInSec = 25f
                    }
                }
            }

            // 3. Ultra-Fast 3x3 2D-Grid Neighborhood 1-Finger Laser Scan (+ Golden Capsule Hit!)
            val beam = touchBeamTarget
            if (boss?.active != true && beam != null) {
                val beamLon = PlanetTopography.lonIndex(beam.first, beam.third, lonSectors)
                val beamLat = PlanetTopography.latIndex(beam.second, latBands)
                activeCellIdx = beamLat * lonSectors + beamLon

                touchBeamCooldown = (touchBeamCooldown - dt).coerceAtLeast(0f)
                if (touchBeamCooldown <= 0f) {
                    touchBeamCooldown = 0.11f

                    // Check Golden Capsule hit first!
                    val activeMeteor = meteor
                    if (activeMeteor != null) {
                        val mDot = activeMeteor.nx * beam.first + activeMeteor.ny * beam.second + activeMeteor.nz * beam.third
                        if (mDot >= cos((radiusRad + 0.10f).toDouble()).toFloat()) {
                            val isCrit = Random.nextFloat() < critChance
                            val hitDmg = baseDamage * 1.45 * (if (isCrit) critMult else 1.0)
                            val remHp = (activeMeteor.hp - hitDmg).coerceAtLeast(0.0)
                            comboIdleSec = 0f
                            addPopup(activeMeteor.nx, activeMeteor.ny, activeMeteor.nz, hitDmg, isCrit, isBoss = false)
                            addSparksAt(activeMeteor.nx, activeMeteor.ny, activeMeteor.nz, activeMeteor.surfaceR + 0.08f, 1.0f, 0.88f, 0.22f, 4)
                            if (remHp <= 0.01) {
                                // Jackpot scaled cleanly to current economy (~15s of production, never economy-breaking!)
                                val floorJackpot = valuePerCarrot * 38.0
                                val rateJackpot = (current.cashPerMinute / 60.0) * 16.0
                                val jackpot = maxOf(floorJackpot, rateJackpot)
                                earnedCash += jackpot
                                save = save.copy(storedBitShards = save.storedBitShards + 1.0)
                                val nextHeat = (combo.heat + 0.45f).coerceIn(0f, 1f)
                                val nowFever = nextHeat >= 0.72f
                                combo = ComboFeverState(
                                    streakCount = combo.streakCount + 5,
                                    heat = nextHeat,
                                    multiplier = 1.0 + nextHeat * 1.15 + (if (nowFever) 0.25 else 0.0),
                                    isFever = nowFever
                                )
                                addShockwave(activeMeteor.nx, activeMeteor.ny, activeMeteor.nz, activeMeteor.surfaceR, maxRadius = 0.36f, r = 1.0f, g = 0.88f, b = 0.22f)
                                addSparksAt(activeMeteor.nx, activeMeteor.ny, activeMeteor.nz, activeMeteor.surfaceR + 0.08f, 1.0f, 0.92f, 0.30f, 14)
                                addPopup(
                                    activeMeteor.nx, activeMeteor.ny, activeMeteor.nz,
                                    jackpot, isCrit = true, isBoss = false,
                                    customText = "+${NumberFormatter.formatCash(jackpot)}!"
                                )
                                banner = "CAPSULA DORATA APERTA! +${NumberFormatter.formatCash(jackpot)} & +1 Bit-Shard!"
                                triggerRareHaptic = true
                                forceUiPublish = true
                                tickSfx = GameSfx.BOSS_VICTORY
                                meteor = null
                                nextMeteorInSec = 52f + Random.nextFloat() * 22f
                            } else {
                                meteor = activeMeteor.copy(hp = remHp, hitFlash = 0.20f)
                                tickSfx = if (isCrit) GameSfx.CRIT_HIT else GameSfx.LASER_TICK
                            }
                        }
                    }

                    val cosThreshold = cos(radiusRad.toDouble()).toFloat()
                    var hits = 0
                    val nearPole = abs(beam.second) > 0.85f
                    val maxBeamHits = if (skills.isMagnetActive) 48 else 32

                    if (nearPole) {
                        for (i in clusters.indices) {
                            val c = clusters[i]
                            if (!c.alive) continue
                            val dot = c.nx * beam.first + c.ny * beam.second + c.nz * beam.third
                            if (dot >= cosThreshold) {
                                damageCluster(c, manualLaserDamage, isPlayerLaser = true, allowPopup = hits < 2)
                                hits++
                                if (hits >= maxBeamHits) break
                            }
                        }
                    } else if (clustersByCell.isNotEmpty()) {
                        val minLat = (beamLat - 1).coerceAtLeast(0)
                        val maxLat = (beamLat + 1).coerceAtMost(latBands - 1)
                        outer@ for (lat in minLat..maxLat) {
                            for (dLon in lonOffsets) {
                                val lon = (beamLon + dLon + lonSectors) % lonSectors
                                val cell = lat * lonSectors + lon
                                if (cellAliveCount[cell] <= 0) continue
                                val bucket = clustersByCell[cell]
                                for (bi in bucket.indices) {
                                    val c = clusters[bucket[bi]]
                                    if (!c.alive) continue
                                    val dot = c.nx * beam.first + c.ny * beam.second + c.nz * beam.third
                                    if (dot >= cosThreshold) {
                                        damageCluster(c, manualLaserDamage, isPlayerLaser = true, allowPopup = hits < 2)
                                        hits++
                                        if (hits >= maxBeamHits) break@outer
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Autonomous 3-Class 3D Swarm Fleet (Scout, Armored Driller, Hovering Aerial Drone!)
            val bases = snap.bases
            val rovers = PlanetWorldGenerator.syncRovers(
                snap.rovers, desiredScouts, desiredDrillers, desiredDrones, bases, planet
            ).toMutableList()
            val visScouts = rovers.count { it.roverClass == RoverClass.SCOUT }.coerceAtLeast(1)
            val visDrillers = rovers.count { it.roverClass == RoverClass.DRILLER }.coerceAtLeast(1)
            val visDrones = rovers.count { it.roverClass == RoverClass.AERIAL_DRONE }.coerceAtLeast(1)

            val scoutScale = (desiredScouts.toDouble() / visScouts.toDouble()).coerceAtLeast(1.0)
            val drillerScale = (desiredDrillers.toDouble() / visDrillers.toDouble()).coerceAtLeast(1.0)
            val droneScale = (desiredDrones.toDouble() / visDrones.toDouble()).coerceAtLeast(1.0)

            val baseMoveStepRad = (0.42f * workerSpeed.toFloat() * dt).coerceAtMost(0.32f)
            val scoutDpsTick = baseDamage * 0.72 * workerSpeed * fleetDmgMultiplier * scoutScale * dt
            val drillerDpsTick = baseDamage * 1.15 * workerSpeed * fleetDmgMultiplier * drillerScale * dt
            val droneDpsTick = baseDamage * 0.88 * workerSpeed * fleetDmgMultiplier * droneScale * dt

            for (rIdx in rovers.indices) {
                val rover = rovers[rIdx]
                val classStepRad = when (rover.roverClass) {
                    RoverClass.SCOUT -> baseMoveStepRad
                    RoverClass.DRILLER -> baseMoveStepRad * 0.82f
                    RoverClass.AERIAL_DRONE -> (baseMoveStepRad * 1.65f).coerceAtMost(0.45f)
                }
                if (boss?.active == true) {
                    val b = boss!!
                    PlanetWorldGenerator.stepOnSphereInto(
                        scratchVec3,
                        rover.nx, rover.ny, rover.nz,
                        b.coreNx, b.coreNy, b.coreNz,
                        classStepRad
                    )
                    val nx = scratchVec3[0]; val ny = scratchVec3[1]; val nz = scratchVec3[2]
                    rovers[rIdx] = rover.copy(
                        nx = nx, ny = ny, nz = nz,
                        surfaceR = PlanetTopography.surfaceRadius(nx, ny, nz, planet),
                        harvestFlash = if (rIdx % 3 == 0) 0.22f else (rover.harvestFlash - dt).coerceAtLeast(0f)
                    )
                    continue
                }

                var targetId = rover.targetClusterId
                var target = if (targetId in clusters.indices && clusters[targetId].alive) clusters[targetId] else null

                if (target == null && totalAliveClusters > 0 && clustersByCell.isNotEmpty()) {
                    var bestIdx = -1
                    var bestScore = -10f
                    val myCell = PlanetTopography.gridCellIndex(rover.nx, rover.ny, rover.nz, lonSectors, latBands)
                    var searchCell = myCell
                    for (offset in 0 until totalCells) {
                        val cIdx = (myCell + offset) % totalCells
                        if (cellAliveCount[cIdx] > 0) {
                            searchCell = cIdx
                            break
                        }
                    }
                    val bucket = clustersByCell[searchCell]
                    if (bucket.isNotEmpty()) {
                        val stride = if (bucket.size > 70) 3 else 1
                        val startOffset = (rIdx * 13 + (snap.elapsedTime * 19f).toInt()) % bucket.size
                        var checked = 0
                        var k = startOffset
                        val maxChecks = minOf(bucket.size, 36)
                        while (checked < maxChecks) {
                            val candIdx = bucket[k]
                            val cand = clusters[candIdx]
                            if (cand.alive) {
                                val d = rover.nx * cand.nx + rover.ny * cand.ny + rover.nz * cand.nz
                                // Drillers actively prioritize rare/armored carrots!
                                val score = if (rover.roverClass == RoverClass.DRILLER && cand.tier != CarrotTier.CLASSIC) {
                                    d + 0.35f
                                } else d
                                if (score > bestScore) {
                                    bestScore = score
                                    bestIdx = candIdx
                                }
                            }
                            k = (k + stride) % bucket.size
                            checked++
                        }
                        if (bestIdx < 0) {
                            for (bi in bucket.indices) {
                                val candIdx = bucket[bi]
                                if (clusters[candIdx].alive) {
                                    bestIdx = candIdx
                                    break
                                }
                            }
                        }
                    }
                    targetId = bestIdx
                    target = if (bestIdx >= 0) clusters[bestIdx] else null
                }

                if (target != null) {
                    val dot = rover.nx * target.nx + rover.ny * target.ny + rover.nz * target.nz
                    val reachDot = if (rover.roverClass == RoverClass.AERIAL_DRONE) 0.9965f else 0.9982f
                    if (dot >= reachDot) {
                        when (rover.roverClass) {
                            RoverClass.SCOUT -> {
                                damageCluster(target, scoutDpsTick, isPlayerLaser = false, allowPopup = false)
                            }
                            RoverClass.DRILLER -> {
                                val rareMult = if (target.tier != CarrotTier.CLASSIC) 3.0 else 1.0
                                damageCluster(target, drillerDpsTick * rareMult, isPlayerLaser = false, allowPopup = false)
                            }
                            RoverClass.AERIAL_DRONE -> {
                                // Aerial Drone harvests primary carrot + AoE plasma splash onto 3 nearby carrots!
                                damageCluster(target, droneDpsTick, isPlayerLaser = false, allowPopup = false)
                                forEachNearbyAlive(target, radiusRadLocal = 0.14f, maxTargets = 3) { splash ->
                                    damageCluster(splash, droneDpsTick * 0.72, isPlayerLaser = false, allowPopup = false, triggerAbility = false)
                                }
                            }
                        }
                        rovers[rIdx] = rover.copy(
                            targetClusterId = if (target.alive) targetId else -1,
                            harvestFlash = 0.26f
                        )
                    } else {
                        PlanetWorldGenerator.stepOnSphereInto(
                            scratchVec3,
                            rover.nx, rover.ny, rover.nz,
                            target.nx, target.ny, target.nz,
                            classStepRad
                        )
                        val nx = scratchVec3[0]; val ny = scratchVec3[1]; val nz = scratchVec3[2]
                        rovers[rIdx] = rover.copy(
                            nx = nx, ny = ny, nz = nz,
                            surfaceR = PlanetTopography.surfaceRadius(nx, ny, nz, planet),
                            targetClusterId = targetId,
                            harvestFlash = (rover.harvestFlash - dt).coerceAtLeast(0f)
                        )
                    }
                } else {
                    rovers[rIdx] = rover.copy(
                        targetClusterId = -1,
                        harvestFlash = (rover.harvestFlash - dt).coerceAtLeast(0f)
                    )
                }
            }

            // 5. Prestige 5 Unique 3D Unlock: Orbital Satoshi Ring Auto-Laser
            var orbX: Float? = null; var orbY: Float? = null; var orbZ: Float? = null
            if (GameCatalog.hasOrbitalSatoshiRing(save) && totalAliveClusters > 0) {
                orbitalLaserCooldown -= dt
                if (orbitalLaserCooldown <= 0f) {
                    orbitalLaserCooldown = 0.22f
                    val aliveTarget = clusters.firstOrNull { it.alive }
                    if (aliveTarget != null) {
                        orbitalLaserTarget = Triple(aliveTarget.nx, aliveTarget.ny, aliveTarget.nz)
                        val orbDmg = baseDamage * 2.4
                        val orbCos = cos(0.15)
                        var orbHits = 0
                        val tCell = aliveTarget.cellIndex.coerceIn(0, totalCells - 1)
                        val bucket = clustersByCell[tCell]
                        for (bi in bucket.indices) {
                            val c = clusters[bucket[bi]]
                            if (!c.alive) continue
                            val d = c.nx * aliveTarget.nx + c.ny * aliveTarget.ny + c.nz * aliveTarget.nz
                            if (d >= orbCos) {
                                damageCluster(c, orbDmg, isPlayerLaser = false, allowPopup = orbHits == 0)
                                orbHits++
                                if (orbHits >= 8) break
                            }
                        }
                    } else {
                        orbitalLaserTarget = null
                    }
                }
                orbitalLaserTarget?.let { orbX = it.first; orbY = it.second; orbZ = it.third }
            }

            // 6. O(1) Planet & Active Cell Cleared Fractions + Boss Auto-Awaken
            val clearedFrac = if (totalAliveClusters <= 0) {
                1f
            } else {
                (1.0 - (totalRemainingWeight / totalPlanetWeight)).toFloat().coerceIn(0f, 0.999f)
            }
            val activeCellFrac = cellClearedFraction(activeCellIdx)
            val activeCellCode = PlanetTopography.gridCellCode(activeCellIdx, lonSectors)
            val clearedNow = planet.totalCarrots * clearedFrac.toDouble()

        // 6b. Daily Planet Challenge timer & goal completion check
        var nextDaily = daily
        var dailyExpiredExit = false
        if (daily.active) {
            val remTime = (daily.timeRemainingSec - dt).coerceAtLeast(0f)
            nextDaily = daily.copy(timeRemainingSec = remTime)
            if (clearedFrac >= daily.goalFraction && !daily.rewardClaimedThisRun) {
                val today = daily.epochDay
                val unlockedSkin = GameCatalog.nextLockedSkin(save)
                val baseUpgrades = if (unlockedSkin != null) {
                    GameCatalog.withUnlockedSkin(save.upgrades, unlockedSkin)
                } else {
                    save.upgrades
                }
                val nextUpgrades = baseUpgrades.toMutableMap()
                nextUpgrades[GameCatalog.KEY_DAILY_DONE_DAY] = today
                val bonusPrestige = maxOf(35L, planet.prestigePerPercent * 35L)
                val prevTotalPts = maxOf(save.upgradeLong(GameCatalog.KEY_TOTAL_PRESTIGE_PTS), save.quantumCores)
                nextUpgrades[GameCatalog.KEY_TOTAL_PRESTIGE_PTS] = prevTotalPts + bonusPrestige
                save = save.copy(
                    storedBitShards = save.storedBitShards + 5.0,
                    quantumCores = save.quantumCores + bonusPrestige,
                    upgrades = nextUpgrades
                )
                nextDaily = nextDaily.copy(
                    completedToday = true,
                    rewardClaimedThisRun = true,
                    unlockedSkinLabel = unlockedSkin?.label
                )
                hasUnsavedChanges = true
                triggerRareHaptic = true
                tickSfx = GameSfx.PLANET_EXPLOSION
                forceUiPublish = true
                banner = if (unlockedSkin != null) {
                    "🏆 SFIDA VINTA! +5 💎, +${NumberFormatter.formatCompact(bonusPrestige.toDouble(), 0)} ⚡, Skin ${unlockedSkin.label} & Buff 24h (+25% $, +15% DMG)!"
                } else {
                    "🏆 SFIDA VINTA! +5 💎, +${NumberFormatter.formatCompact(bonusPrestige.toDouble(), 0)} ⚡ & Buff Campione 24h (+25% $, +15% DMG)!"
                }
            }
            if (remTime <= 0f) {
                dailyExpiredExit = true
            }
        }

        val justCompletedCarrots = clearedFrac >= 0.999f && current.planetClearedFraction < 0.999f
        if (justCompletedCarrots) {
            forceUiPublish = true
            if (daily.active) {
                banner = "SFIDA GIORNALIERA 100% COMPLETATA! Premi ESCI per tornare alla campagna!"
                triggerRareHaptic = true
            } else if (planet.hasBoss && boss == null) {
                boss = PlanetWorldGenerator.createActiveBoss(planet.boss!!)
                banner = "ALLARME BOSS! ${planet.boss.name} È EMERSO! Distruggi i 3 Scudi Orbitanti!"
                triggerRareHaptic = true
            } else if (!planet.hasBoss) {
                banner = "${planet.name.uppercase()} RIPULITO AL 100%! Viaggia al prossimo pianeta!"
                triggerRareHaptic = true
            }
        }

        var hasCodexGain = false
        for (ord in codexDelta.indices) {
            if (codexDelta[ord] > 0L) {
                hasCodexGain = true
                break
            }
        }
        if (harvestedCarrots > 0.0 || earnedCash > 0.0 || justCompletedCarrots || hasCodexGain) {
            val curTenths = (clearedFrac * 1000f).toInt().coerceIn(0, 1000)
            val maxIdx = save.upgradeLevel(GameCatalog.KEY_MAX_PLANET_INDEX)
            val maxTenths = save.upgradeLevel(GameCatalog.KEY_MAX_PLANET_TENTHS)
            val recordImproved = !daily.active && (planet.index > maxIdx || (planet.index == maxIdx && curTenths > maxTenths))

            val updatedUpgrades = if (recordImproved || hasCodexGain) {
                val nextUpgrades = save.upgrades.toMutableMap()
                if (recordImproved) {
                    nextUpgrades[GameCatalog.KEY_MAX_PLANET_INDEX] = planet.index.toLong()
                    nextUpgrades[GameCatalog.KEY_MAX_PLANET_TENTHS] = curTenths.toLong()
                }
                if (hasCodexGain) {
                    for (ord in codexDelta.indices) {
                        val delta = codexDelta[ord]
                        if (delta > 0L) {
                            val prev = GameCatalog.codexCount(save, ord)
                            GameCatalog.addCodexCount(nextUpgrades, ord, delta)
                            if (prev == 0L) {
                                val tier = CarrotTier.entries[ord]
                                banner = "CODEX SBLOCCATO: ${tier.label} (${tier.rarityLabel})! Potere: ${tier.abilityTitle}"
                                triggerRareHaptic = true
                                forceUiPublish = true
                            }
                        }
                    }
                }
                nextUpgrades
            } else {
                save.upgrades
            }
            save = save.copy(
                cash = save.cash + earnedCash,
                lifetimeEarnings = save.lifetimeEarnings + earnedCash,
                totalEarningsAllTime = save.totalEarningsAllTime + earnedCash,
                storedCarrots = if (daily.active) save.storedCarrots else clearedNow,
                totalHarvested = save.totalHarvested + harvestedCarrots,
                upgrades = updatedUpgrades
            )
            hasUnsavedChanges = true
        }

        if (clustersChanged) {
            clustersVersionCounter++
        }
        if (gridFlagsChanged) {
            completedGridVersionCounter++
        }

        rateWindowCash += earnedCash
        rateAccumulatorSec += dt
        var nextCashPerMin = current.cashPerMinute
        if (rateAccumulatorSec >= 0.55f) {
            val sampleCashMin = (rateWindowCash / rateAccumulatorSec.toDouble()) * 60.0
            nextCashPerMin = if (nextCashPerMin <= 0.01) sampleCashMin else nextCashPerMin * 0.68 + sampleCashMin * 0.32
            rateWindowCash = 0.0
            rateAccumulatorSec = 0f
        }

        // Unmistakable 3D + Full-Screen Planet Explosion the moment a planet hits 100% cleared!
        if (!daily.active && clearedFrac >= 0.999f && planetImplosionFiredGenId != planetGenCounter) {
            planetImplosionFiredGenId = planetGenCounter
            explosionSec = 2.6f
            addShockwave(0f, 0f, 1f, 1.05f, maxRadius = 1.25f, r = 1.0f, g = 0.88f, b = 0.24f)
            addShockwave(0f, 0f, -1f, 1.05f, maxRadius = 1.25f, r = 1.0f, g = 0.88f, b = 0.24f)
            addShockwave(0f, 1f, 0f, 1.05f, maxRadius = 1.15f, r = 0.18f, g = 0.98f, b = 0.64f)
            addShockwave(0f, -1f, 0f, 1.05f, maxRadius = 1.15f, r = 0.24f, g = 0.88f, b = 1.0f)
            addShockwave(1f, 0f, 0f, 1.05f, maxRadius = 1.15f, r = 1.0f, g = 0.56f, b = 0.18f)
            addShockwave(-1f, 0f, 0f, 1.05f, maxRadius = 1.15f, r = 1.0f, g = 0.56f, b = 0.18f)
            addSparksAt(0f, 0f, 1f, 1.14f, 1.0f, 0.90f, 0.30f, 14)
            addSparksAt(0f, 0.7f, 0.7f, 1.14f, 0.24f, 0.98f, 0.72f, 12)
            addSparksAt(0.7f, -0.5f, 0.5f, 1.14f, 1.0f, 0.62f, 0.20f, 12)
            tickSfx = GameSfx.PLANET_EXPLOSION
            triggerRareHaptic = true
            forceUiPublish = true
            banner = "💥 ${planet.name.uppercase()} CONQUISTATO AL 100%! ESPLOSIONE DEL NUCLEO!"
        }

        // Push O(dirty) cluster indices & 30Hz 3D simulation directly to OpenGL renderer (zero Compose recomposition!)
        if (tickDirtyCount > 0) {
            attachedRenderer?.markClustersDirty(tickDirtyIds, tickDirtyCount)
        }
        val skin = GameCatalog.equippedLaserSkin(save)
        val nextSnap = snap.copy(
            clustersVersion = clustersVersionCounter,
            completedGridVersion = completedGridVersionCounter,
            rovers = rovers,
            sparks = sparks,
            lightningArcs = lightningArcs,
            shockwaves = shockwaves,
            uprootedPops = uprootedPops,
            goldenMeteor = meteor,
            bossState = boss,
            activeCellIndex = activeCellIdx,
            completedCellFlags = if (gridFlagsChanged) completedCellFlags.copyOf() else snap.completedCellFlags,
            touchBeamX = beam?.first,
            touchBeamY = beam?.second,
            touchBeamZ = beam?.third,
            touchBeamRadiusRad = radiusRad,
            hasOrbitalSatoshiRing = GameCatalog.hasOrbitalSatoshiRing(save),
            orbitalBeamX = orbX,
            orbitalBeamY = orbY,
            orbitalBeamZ = orbZ,
            surgeActive = surge.active,
            feverActive = combo.isFever || overdriveSec > 0.05f,
            overclockActive = skills.isOverclockActive,
            magnetActive = skills.isMagnetActive,
            laserR = skin.r,
            laserG = skin.g,
            laserB = skin.b,
            elapsedTime = snap.elapsedTime + dt
        )
        pushRenderSnapshot(nextSnap)

        // Fire SFX & Haptics directly via callbacks (zero Compose recomposition!)
        if (tickSfx != null) emitSfx(tickSfx!!)
        if (triggerRareHaptic) emitHaptic(strong = true)

        // ION_STORM orbital event: automatic lightning bolts strike random alive carrots every 1.15s!
        if (evType == com.example.data.OrbitalEventType.ION_STORM && totalAliveClusters > 0) {
            ionStormStrikeAccumSec += dt
            if (ionStormStrikeAccumSec >= 1.15f) {
                ionStormStrikeAccumSec = 0f
                val target = clusters.firstOrNull { it.alive && Random.nextFloat() < 0.08f } ?: clusters.firstOrNull { it.alive }
                if (target != null) {
                    addShockwave(target.nx, target.ny, target.nz, target.surfaceR, maxRadius = 0.28f, r = 0.24f, g = 0.90f, b = 1.0f)
                    addSparksAt(target.nx, target.ny, target.nz, target.surfaceR + 0.05f, 0.30f, 0.95f, 1.0f, 6)
                    damageCluster(target, baseDamage * 3.5, isPlayerLaser = false, allowPopup = true, triggerAbility = true)
                    tickSfx = GameSfx.POWER_LIGHTNING
                }
            }
        }

        // Keep 3 challenging Contracts always active for the current planet & update progress live!
        val currentContracts = if (current.contracts.isEmpty() || current.contracts.first().planetIndex != planet.index) {
            contractsClaimedOnPlanet = 0
            com.example.data.ContractFactory.generateSetForPlanet(planet, 0)
        } else {
            current.contracts
        }
        val updatedContracts = if (!daily.active && (harvestedCarrots > 0.0 || tickSpecialKills > 0 || tickChains > 0 || tickSectorsDone > 0 || tickOverdrives > 0)) {
            currentContracts.map { c ->
                val add = when (c.kind) {
                    com.example.data.ContractKind.HARVEST_CARROTS -> harvestedCarrots
                    com.example.data.ContractKind.SPECIAL_CARROTS -> tickSpecialKills.toDouble()
                    com.example.data.ContractKind.COMPLETE_SECTORS -> tickSectorsDone.toDouble()
                    com.example.data.ContractKind.CHAIN_DETONATIONS -> tickChains.toDouble()
                    com.example.data.ContractKind.TRIGGER_OVERDRIVE -> tickOverdrives.toDouble()
                }
                if (add > 0.0) c.copy(progress = (c.progress + add).coerceAtMost(c.target)) else c
            }
        } else currentContracts

        // Update authoritative workingState every tick, calmly throttle Compose HUD to ~10-16Hz
        uiPublishAccumSec += dt
        val popupThrottle = if (popups.isNotEmpty() || current.damagePopups.isNotEmpty()) 0.060f else 0.100f
        val shouldPublishUi = forceUiPublish || uiPublishAccumSec >= popupThrottle
        if (shouldPublishUi) {
            uiPublishAccumSec = 0f
        }

        mutateState(publishNow = shouldPublishUi) { st ->
            st.copy(
                save = save,
                planetClearedFraction = clearedFrac,
                activeCellIndex = activeCellIdx,
                activeCellCode = activeCellCode,
                activeCellClearedFraction = activeCellFrac,
                completedCellsCount = completedCount,
                playableCellsCount = totalPlayableCells,
                sectorCompletionEvent = sectorEvent,
                cashPerMinute = nextCashPerMin,
                marketSurge = surge,
                comboFever = combo,
                goldenMeteor = meteor,
                bossState = boss,
                inspectedTarget = if (beam != null) (inspected ?: st.inspectedTarget) else null,
                damagePopups = popups,
                activeSkills = skills,
                dailyChallenge = nextDaily,
                overdriveRemainingSec = overdriveSec,
                planetExplosionSec = explosionSec,
                activeOrbitalEvent = orbitalEvent,
                contracts = updatedContracts,
                bannerMessage = banner
            )
        }

        if (dailyExpiredExit) {
            exitDailyChallenge(timedOut = true)
            return
        }

        foundRelicSpec?.let { persistRelicDiscovery(it) }

        if (hasUnsavedChanges && nowMs - lastAutoSaveMs >= 8_000L) {
            persistNow(forceCreate = !remoteDocumentExists)
        }
    }

    fun onCameraFacingSector(cellIdx: Int) {
        if (touchBeamTarget != null) return
        mutateState { state ->
            val maxCells = state.currentPlanet.totalGridCells.coerceAtLeast(1)
            val clamped = cellIdx.coerceIn(0, maxCells - 1)
            if (clamped == state.activeCellIndex) return@mutateState state
            val nextSnap = latestRenderSnapshot.copy(activeCellIndex = clamped)
            pushRenderSnapshot(nextSnap)
            state.copy(
                activeCellIndex = clamped,
                activeCellCode = PlanetTopography.gridCellCode(clamped, state.currentPlanet.lonSectors),
                activeCellClearedFraction = cellClearedFraction(clamped)
            )
        }
    }

    fun dismissSectorEvent() {
        mutateState { it.copy(sectorCompletionEvent = null) }
    }

    fun startBossChallenge() {
        var started = false
        mutateState { state ->
            val bossSpec = state.currentPlanet.boss ?: return@mutateState state
            if (!state.canChallengeBossNow) return@mutateState state
            started = true
            val activeBoss = PlanetWorldGenerator.createActiveBoss(bossSpec)
            val nextSnap = latestRenderSnapshot.copy(bossState = activeBoss)
            pushRenderSnapshot(nextSnap)
            state.copy(
                bossState = activeBoss,
                bannerMessage = "SCONTRO BOSS AVVIATO: ${bossSpec.name}! Distruggi prima i 3 Scudi!"
            )
        }
        if (started) emitHaptic(strong = true)
    }

    fun onTouchBeamTarget(nx: Float?, ny: Float?, nz: Float?) {
        val wasInactive = (touchBeamTarget == null)
        touchBeamTarget = if (nx != null && ny != null && nz != null) Triple(nx, ny, nz) else null
        if (wasInactive && touchBeamTarget != null) {
            touchBeamCooldown = 0f
            emitHaptic(strong = false)
        }
    }

    fun onTouchHarvestPulse(nx: Float, ny: Float, nz: Float) {
        if (touchBeamTarget == null) {
            touchBeamTarget = Triple(nx, ny, nz)
            touchBeamCooldown = 0f
            emitHaptic(strong = false)
        } else {
            touchBeamTarget = Triple(nx, ny, nz)
        }
    }

    fun setBuyQuantity(qty: BuyQuantity) {
        mutateState { it.copy(buyQuantity = qty) }
    }

    fun purchaseCoreUpgrade(upgradeId: String) {
        val spec = GameCatalog.coreUpgrades.firstOrNull { it.id == upgradeId } ?: return
        var boughtNow = false
        var hitMilestoneNow = false

        mutateState { state ->
            val save = state.save
            val currentLvl = save.upgradeLevel(upgradeId)
            val (levelsToBuy, cost) = GameCatalog.calculateBulkPurchase(spec, currentLvl, save.cash, state.buyQuantity)
            if (levelsToBuy <= 0 || save.cash < cost) return@mutateState state
            boughtNow = true

            val newLvl = currentLvl + levelsToBuy
            val nextUpgrades = GameCatalog.withUpgradeApplied(save.upgrades, upgradeId, newLvl)
            val updatedSave = save.copy(
                cash = (save.cash - cost).coerceAtLeast(0.0),
                upgrades = nextUpgrades
            )
            hasUnsavedChanges = true

            val nextBases = PlanetWorldGenerator.generateBases(
                GameCatalog.effectiveBaseCount(updatedSave),
                state.currentPlanet
            )
            val nextRovers = PlanetWorldGenerator.syncRovers(
                latestRenderSnapshot.rovers,
                GameCatalog.effectiveWorkerCount(updatedSave),
                GameCatalog.effectiveDrillerCount(updatedSave),
                GameCatalog.effectiveDroneCount(updatedSave),
                nextBases,
                state.currentPlanet
            )
            val nextSnap = latestRenderSnapshot.copy(
                bases = nextBases,
                rovers = nextRovers,
                touchBeamRadiusRad = GameCatalog.harvestRadiusRadians(updatedSave.upgradeLevel(GameCatalog.UP_RADIUS))
            )
            pushRenderSnapshot(nextSnap)

            val isSkillUnlock = currentLvl == 0 && (
                upgradeId == GameCatalog.UP_SKILL_PULSE ||
                    upgradeId == GameCatalog.UP_SKILL_OVERCLOCK ||
                    upgradeId == GameCatalog.UP_SKILL_MAGNET
                )
            hitMilestoneNow = isSkillUnlock || (
                (newLvl / 25) > (currentLvl / 25) && (upgradeId == GameCatalog.UP_DAMAGE || upgradeId == GameCatalog.UP_VALUE)
                )
            state.copy(
                save = updatedSave,
                bannerMessage = when {
                    isSkillUnlock -> "ABILITÀ SBLOCCATA: ${spec.title} LV 1! Attivala dalla barra tattica!"
                    hitMilestoneNow -> "TRAGUARDO LV $newLvl! ${spec.title} potenziato!"
                    else -> state.bannerMessage
                }
            )
        }

        if (boughtNow) {
            emitSfx(GameSfx.UPGRADE_BUY)
            emitHaptic(strong = hitMilestoneNow)
            persistNow(forceCreate = !remoteDocumentExists)
        }
    }

    fun advanceToNextPlanet() {
        var advanced = false
        mutateState { state ->
            if (!state.canAdvancePlanet) return@mutateState state
            advanced = true
            val nextIdx = state.currentPlanet.index + 1
            val nextPlanet = GameCatalog.planetAt(nextIdx)
            val nextUpgrades = state.save.upgrades.toMutableMap()
            nextUpgrades[GameCatalog.KEY_PLANET_INDEX] = nextIdx.toLong()
            val maxIdx = state.save.upgradeLevel(GameCatalog.KEY_MAX_PLANET_INDEX)
            if (nextIdx > maxIdx) {
                nextUpgrades[GameCatalog.KEY_MAX_PLANET_INDEX] = nextIdx.toLong()
                nextUpgrades[GameCatalog.KEY_MAX_PLANET_TENTHS] = 0L
            }

            val updatedSave = state.save.copy(
                storedCarrots = 0.0,
                storedCrystalRoots = state.save.storedCrystalRoots + 1.0,
                currentBiomeTier = (nextIdx % 4).toLong(),
                upgrades = nextUpgrades
            )

            activeClusters = PlanetWorldGenerator.generatePlanetClusters(
                nextPlanet, 0f, doctrine = GameCatalog.activeDoctrine(updatedSave)
            )
            val gridInit = rebuildSpatialIndex(nextPlanet)
            randomRelicsFoundOnPlanet = 0
            planetGenCounter++
            clustersVersionCounter++

            val bases = PlanetWorldGenerator.generateBases(GameCatalog.effectiveBaseCount(updatedSave), nextPlanet)
            val rovers = PlanetWorldGenerator.syncRovers(
                emptyList(),
                GameCatalog.effectiveWorkerCount(updatedSave),
                GameCatalog.effectiveDrillerCount(updatedSave),
                GameCatalog.effectiveDroneCount(updatedSave),
                bases,
                nextPlanet
            )
            hasUnsavedChanges = true

            val nextSnap = latestRenderSnapshot.copy(
                planetSpec = nextPlanet,
                planetGenerationId = planetGenCounter,
                clustersVersion = clustersVersionCounter,
                completedGridVersion = completedGridVersionCounter,
                clusters = activeClusters,
                bases = bases,
                rovers = rovers,
                sparks = emptyList(),
                lightningArcs = emptyList(),
                shockwaves = emptyList(),
                uprootedPops = emptyList(),
                goldenMeteor = null,
                feverActive = false,
                bossState = null,
                activeCellIndex = gridInit.activeCell,
                completedCellFlags = completedCellFlags.copyOf()
            )
            pushRenderSnapshot(nextSnap)

            val arrivalLore = LoreCatalog.chapterForPlanetArrival(nextIdx)
            contractsClaimedOnPlanet = 0
            val nextContracts = com.example.data.ContractFactory.generateSetForPlanet(nextPlanet, tierBoost = 0)
            state.copy(
                save = updatedSave,
                currentPlanet = nextPlanet,
                planetClearedFraction = 0f,
                activeCellIndex = gridInit.activeCell,
                activeCellCode = gridInit.activeCellCode,
                activeCellClearedFraction = gridInit.activeCellFrac,
                completedCellsCount = gridInit.completedCount,
                playableCellsCount = gridInit.playableCount,
                sectorCompletionEvent = null,
                goldenMeteor = null,
                activeOrbitalEvent = null,
                activeHybrid = null,
                contracts = nextContracts,
                comboFever = ComboFeverState(),
                bossState = null,
                inspectedTarget = null,
                damagePopups = emptyList(),
                activeLoreChapter = arrivalLore,
                isLoreReplay = false,
                bannerMessage = if (nextIdx == LoreCatalog.CAMPAIGN_PLANET_COUNT) {
                    "CAMPAGNA COMPLETATA! Benvenuto nel Settore Ω Infinito!"
                } else if (nextPlanet.hasBoss) {
                    "BENVENUTO SU ${nextPlanet.name.uppercase()} • PIANETA BOSS #${nextPlanet.planetNumber} (${nextPlanet.lonSectors}×${nextPlanet.latBands} Griglia)!"
                } else {
                    "NUOVO MONDO: ${nextPlanet.name.uppercase()} • ${nextPlanet.subtitle} • #${nextPlanet.planetNumber}"
                }
            )
        }
        if (advanced) {
            emitSfx(GameSfx.UPGRADE_BUY)
            emitHaptic(strong = true)
            persistNow(forceCreate = !remoteDocumentExists)
        }
    }

    fun performPrestige() {
        var executed = false
        mutateState { state ->
            if (state.dailyChallenge.active) return@mutateState state
            if (!state.canPrestigeNow) return@mutateState state
            val earnedPts = state.pendingPrestigePoints
            if (earnedPts <= 0L) return@mutateState state
            executed = true

            val save = state.save
            val nextPrestigeCount = save.hardForkCount + 1L
            val preserved = GameCatalog.preservePermanentOnPrestige(save.upgrades)
            val prevTotalPts = maxOf(save.upgradeLong(GameCatalog.KEY_TOTAL_PRESTIGE_PTS), save.quantumCores)
            val nextTotalPts = prevTotalPts + earnedPts
            preserved[GameCatalog.KEY_TOTAL_PRESTIGE_PTS] = nextTotalPts
            preserved[GameCatalog.KEY_PLANET_INDEX] = 0L
            // New run -> brand new random worlds
            preserved[GameCatalog.KEY_WORLD_SEED] = ProceduralWorlds.newWorldSeed().also { GameCatalog.worldSeed = it }

            val hyperStartLvl = (preserved[GameCatalog.PT_HYPER_START] ?: 0L).toInt()
            val startCash = 15.0 * 1.9.pow(hyperStartLvl) * (if (nextPrestigeCount >= 1L) 2.0 else 1.0)

            val firstPlanet = GameCatalog.planetAt(0)
            val nextSave = PlayerSave(
                userId = currentUserId,
                displayName = save.displayName,
                cash = startCash,
                lifetimeEarnings = startCash,
                totalEarningsAllTime = save.totalEarningsAllTime,
                storedCarrots = 0.0,
                storedCrystalRoots = save.storedCrystalRoots,
                storedBitShards = save.storedBitShards,
                totalHarvested = save.totalHarvested,
                quantumCores = save.quantumCores + earnedPts,
                hardForkCount = nextPrestigeCount,
                currentBiomeTier = 0L,
                bestCombo = save.bestCombo,
                discoveredRelicsCount = state.relics.size.toLong(),
                autoSellEnabled = true,
                upgrades = preserved
            )

            activeClusters = PlanetWorldGenerator.generatePlanetClusters(
                firstPlanet, 0f, doctrine = GameCatalog.activeDoctrine(nextSave)
            )
            val gridInit = rebuildSpatialIndex(firstPlanet)
            randomRelicsFoundOnPlanet = 0
            planetGenCounter++
            clustersVersionCounter++

            val bases = PlanetWorldGenerator.generateBases(GameCatalog.effectiveBaseCount(nextSave), firstPlanet)
            val rovers = PlanetWorldGenerator.syncRovers(
                emptyList(),
                GameCatalog.effectiveWorkerCount(nextSave),
                GameCatalog.effectiveDrillerCount(nextSave),
                GameCatalog.effectiveDroneCount(nextSave),
                bases,
                firstPlanet
            )
            val unlockedMilestone = GameCatalog.prestigeMilestones.firstOrNull { it.requiredPrestige == nextPrestigeCount }
            val banner = when {
                nextPrestigeCount == 5L -> "ANELLO ORBITALE SATOSHI 3D SBLOCCATO INTORNO AL PIANETA!"
                unlockedMilestone != null -> "PRESTIGIO #$nextPrestigeCount! Sbloccato: ${unlockedMilestone.title} (+${NumberFormatter.formatCompact(earnedPts.toDouble(), 0)} pt)!"
                else -> "PRESTIGIO #$nextPrestigeCount! +${NumberFormatter.formatCompact(earnedPts.toDouble(), 0)} Punti Prestigio!"
            }

            val skin = GameCatalog.equippedLaserSkin(nextSave)
            val nextSnap = latestRenderSnapshot.copy(
                planetSpec = firstPlanet,
                planetGenerationId = planetGenCounter,
                clustersVersion = clustersVersionCounter,
                completedGridVersion = completedGridVersionCounter,
                clusters = activeClusters,
                bases = bases,
                rovers = rovers,
                sparks = emptyList(),
                lightningArcs = emptyList(),
                shockwaves = emptyList(),
                uprootedPops = emptyList(),
                goldenMeteor = null,
                feverActive = false,
                overclockActive = false,
                magnetActive = false,
                laserR = skin.r,
                laserG = skin.g,
                laserB = skin.b,
                bossState = null,
                activeCellIndex = gridInit.activeCell,
                completedCellFlags = completedCellFlags.copyOf(),
                touchBeamRadiusRad = GameCatalog.harvestRadiusRadians(nextSave.upgradeLevel(GameCatalog.UP_RADIUS)),
                hasOrbitalSatoshiRing = GameCatalog.hasOrbitalSatoshiRing(nextSave)
            )
            pushRenderSnapshot(nextSnap)

            hasUnsavedChanges = true
            contractsClaimedOnPlanet = 0
            state.copy(
                save = nextSave,
                currentPlanet = firstPlanet,
                planetClearedFraction = 0f,
                activeHybrid = null,
                contracts = emptyList(),
                activeOrbitalEvent = null,
                prestigeCameoCount = nextPrestigeCount,
                activeCellIndex = gridInit.activeCell,
                activeCellCode = gridInit.activeCellCode,
                activeCellClearedFraction = gridInit.activeCellFrac,
                completedCellsCount = gridInit.completedCount,
                playableCellsCount = gridInit.playableCount,
                sectorCompletionEvent = null,
                goldenMeteor = null,
                comboFever = ComboFeverState(),
                activeSkills = ActiveSkillsState(),
                cashPerMinute = 0.0,
                bossState = null,
                inspectedTarget = null,
                damagePopups = emptyList(),
                pendingDoctrineChoice = true,
                bannerMessage = banner
            )
        }
        if (executed) {
            emitSfx(GameSfx.PRESTIGE)
            emitHaptic(strong = true)
            persistNow(forceCreate = !remoteDocumentExists)
        }
    }

    fun purchasePrestigeTalent(talentId: String) {
        val spec = GameCatalog.prestigeTalents.firstOrNull { it.id == talentId } ?: return
        var bought = false
        mutateState { state ->
            val currentLvl = state.save.upgradeLevel(talentId)
            if (currentLvl >= spec.maxLevel) return@mutateState state
            val cost = GameCatalog.prestigeTalentCost(spec, currentLvl)
            if (state.save.quantumCores < cost) return@mutateState state
            bought = true

            val nextUpgrades = state.save.upgrades.toMutableMap()
            nextUpgrades[talentId] = (currentLvl + 1).toLong()
            val updatedSave = state.save.copy(
                quantumCores = (state.save.quantumCores - cost).coerceAtLeast(0L),
                upgrades = nextUpgrades
            )
            hasUnsavedChanges = true
            val nextBases = PlanetWorldGenerator.generateBases(GameCatalog.effectiveBaseCount(updatedSave), state.currentPlanet)
            val nextRovers = PlanetWorldGenerator.syncRovers(
                latestRenderSnapshot.rovers,
                GameCatalog.effectiveWorkerCount(updatedSave),
                GameCatalog.effectiveDrillerCount(updatedSave),
                GameCatalog.effectiveDroneCount(updatedSave),
                nextBases,
                state.currentPlanet
            )
            val nextSnap = latestRenderSnapshot.copy(bases = nextBases, rovers = nextRovers)
            pushRenderSnapshot(nextSnap)
            state.copy(
                save = updatedSave,
                bannerMessage = "TALENTO PERMANENTE: ${spec.title} LV ${currentLvl + 1}!"
            )
        }
        if (bought) {
            emitSfx(GameSfx.UPGRADE_BUY)
            emitHaptic(strong = true)
            persistNow(forceCreate = !remoteDocumentExists)
        }
    }

    /** Unified Evolution & Prestige Skill Tree node purchase with strict parent prerequisites & live 3D sync. */
    fun purchaseEvolutionNode(nodeId: String) {
        val node = com.example.data.EvolutionCatalog.nodeById[nodeId] ?: run {
            purchaseCoreUpgrade(nodeId)
            return
        }
        val curSave = workingState.save
        if (!com.example.data.EvolutionCatalog.isUnlocked(curSave, node)) {
            val parentTitle = node.parentId?.let { com.example.data.EvolutionCatalog.nodeById[it]?.shortTitle } ?: ""
            mutateState { it.copy(bannerMessage = "Richiede $parentTitle Lv.${node.parentMinLevel}!") }
            return
        }
        var bought = false
        mutateState { state ->
            val lvl = com.example.data.EvolutionCatalog.nodeLevel(state.save, nodeId)
            if (lvl >= node.maxLevel) return@mutateState state
            val cost = com.example.data.EvolutionCatalog.costForNextLevel(node, lvl)
            val updatedSave = when (node.currency) {
                com.example.data.NodeCurrency.CASH -> {
                    if (state.save.cash < cost) return@mutateState state
                    val nextUpgrades = com.example.data.EvolutionCatalog.withNodeLevel(state.save.upgrades, node, lvl + 1)
                    state.save.copy(cash = (state.save.cash - cost).coerceAtLeast(0.0), upgrades = nextUpgrades)
                }
                com.example.data.NodeCurrency.BIT_SHARDS -> {
                    if (state.save.storedBitShards < cost) return@mutateState state
                    val nextUpgrades = com.example.data.EvolutionCatalog.withNodeLevel(state.save.upgrades, node, lvl + 1)
                    state.save.copy(storedBitShards = (state.save.storedBitShards - cost).coerceAtLeast(0.0), upgrades = nextUpgrades)
                }
                com.example.data.NodeCurrency.PRESTIGE_PTS -> {
                    val longCost = cost.toLong()
                    if (state.save.quantumCores < longCost) return@mutateState state
                    val nextUpgrades = com.example.data.EvolutionCatalog.withNodeLevel(state.save.upgrades, node, lvl + 1)
                    state.save.copy(quantumCores = (state.save.quantumCores - longCost).coerceAtLeast(0L), upgrades = nextUpgrades)
                }
            }
            bought = true
            hasUnsavedChanges = true

            val nextBases = PlanetWorldGenerator.generateBases(GameCatalog.effectiveBaseCount(updatedSave), state.currentPlanet)
            val nextRovers = PlanetWorldGenerator.syncRovers(
                latestRenderSnapshot.rovers,
                GameCatalog.effectiveWorkerCount(updatedSave),
                GameCatalog.effectiveDrillerCount(updatedSave),
                GameCatalog.effectiveDroneCount(updatedSave),
                nextBases,
                state.currentPlanet
            )
            val treeStats = com.example.data.EvolutionCatalog.computeStats(updatedSave)
            val nextSnap = latestRenderSnapshot.copy(
                bases = nextBases,
                rovers = nextRovers,
                touchBeamRadiusRad = GameCatalog.harvestRadiusRadians(updatedSave.upgradeLevel(GameCatalog.UP_RADIUS) + treeStats.radiusLevels)
            )
            pushRenderSnapshot(nextSnap)

            val prefix = when (node.currency) {
                com.example.data.NodeCurrency.CASH -> "EVOLUZIONE"
                com.example.data.NodeCurrency.BIT_SHARDS -> "💎 MUTAZIONE"
                com.example.data.NodeCurrency.PRESTIGE_PTS -> "⚡ PRESTIGIO"
            }
            state.copy(
                save = updatedSave,
                bannerMessage = "$prefix: ${node.title} Lv.${lvl + 1} (${node.effectFormatter(lvl + 1)})!"
            )
        }
        if (bought) {
            emitSfx(GameSfx.UPGRADE_BUY)
            emitHaptic(strong = true)
            persistNow(forceCreate = !remoteDocumentExists)
        }
    }

    /** Prof. Radice's Hybrid Lab: fuse 2 discovered Codex species with Bit-Shards for a planet-wide hybrid effect. */
    fun activateHybrid(recipe: com.example.data.CarrotHybridRecipe) {
        var fused = false
        mutateState { state ->
            if (!state.isInitialized) return@mutateState state
            if (state.activeHybrid == recipe) return@mutateState state
            if (!recipe.isUnlockedInCodex(state.save)) {
                return@mutateState state.copy(
                    bannerMessage = "Scopri prima ${recipe.ingredientA.label} e ${recipe.ingredientB.label} nel Codex!"
                )
            }
            val currentShards = state.save.storedBitShards.toLong()
            if (currentShards < recipe.shardCost) {
                return@mutateState state.copy(
                    bannerMessage = "Servono ${recipe.shardCost} 💎 Bit-Shard per fondere ${recipe.title}!"
                )
            }
            fused = true
            hasUnsavedChanges = true
            val updatedSave = state.save.copy(
                storedBitShards = (state.save.storedBitShards - recipe.shardCost.toDouble()).coerceAtLeast(0.0)
            )
            state.copy(
                save = updatedSave,
                activeHybrid = recipe,
                bannerMessage = "🧬 IBRIDO ATTIVO SU ${state.currentPlanet.name.uppercase()}: ${recipe.title}!"
            )
        }
        if (fused) {
            emitSfx(GameSfx.POWER_PRISM)
            emitHaptic(strong = true)
            persistNow(forceCreate = !remoteDocumentExists)
        }
    }

    /** Claim a completed Planet Contract and immediately spawn a tougher replacement on the same planet. */
    fun claimContract(contractId: Long) {
        var claimed = false
        mutateState { state ->
            if (!state.isInitialized) return@mutateState state
            val target = state.contracts.firstOrNull { it.id == contractId && it.isCompleted }
                ?: return@mutateState state
            claimed = true
            contractsClaimedOnPlanet++
            hasUnsavedChanges = true
            val contractMult = com.example.data.EvolutionCatalog.computeStats(state.save).contractCashMult
            val finalCash = target.rewardCash * contractMult
            val updatedSave = state.save.copy(
                cash = state.save.cash + finalCash,
                lifetimeEarnings = state.save.lifetimeEarnings + finalCash,
                totalEarningsAllTime = state.save.totalEarningsAllTime + finalCash,
                storedBitShards = state.save.storedBitShards + target.rewardShards.toDouble(),
                quantumCores = state.save.quantumCores + target.rewardPrestige
            )
            val remaining = state.contracts.filterNot { it.id == contractId }
            val replacement = com.example.data.ContractFactory.generateNextForPlanet(
                planet = state.currentPlanet,
                existingKinds = remaining.map { it.kind }.toSet(),
                tierBoost = contractsClaimedOnPlanet
            )
            state.copy(
                save = updatedSave,
                contracts = remaining + replacement,
                bannerMessage = "📜 CONTRATTO RISCOSSO! +${NumberFormatter.formatCash(finalCash)} • +${target.rewardShards} 💎 • +${target.rewardPrestige} ⚡"
            )
        }
        if (claimed) {
            emitSfx(GameSfx.BOSS_VICTORY)
            emitHaptic(strong = true)
            persistNow(forceCreate = !remoteDocumentExists)
        }
    }

    /** Dismisses Prof. Radice's ironic post-Prestige cameo. */
    fun dismissPrestigeCameo() {
        mutateState { it.copy(prestigeCameoCount = 0L) }
    }

    /** Activates one of the 3 unlockable & upgradeable tactical skills: Orbital Pulse, Swarm Overclock, or Solar Magnet! */
    fun activateSkill(skill: ActiveSkillType) {
        val st = workingState
        if (!st.isInitialized) return
        val sk = st.activeSkills
        val skillLvl = GameCatalog.skillLevel(st.save, skill)

        if (skillLvl <= 0) {
            val spec = GameCatalog.coreUpgrades.firstOrNull { it.id == skill.upgradeId }
            if (spec != null && st.save.cash >= GameCatalog.upgradeCost(spec, 0)) {
                purchaseCoreUpgrade(skill.upgradeId)
            } else {
                val costStr = spec?.let { NumberFormatter.formatCash(GameCatalog.upgradeCost(it, 0)) } ?: ""
                mutateState {
                    it.copy(bannerMessage = "Sblocca ${skill.title} nella scheda Abilità ($costStr)!")
                }
            }
            return
        }

        when (skill) {
            ActiveSkillType.ORBITAL_PULSE -> {
                if (!sk.isPulseReady) return
                val planet = st.currentPlanet
                val save = st.save
                val doctrine = GameCatalog.activeDoctrine(save)
                val baseDmg = GameCatalog.effectiveGlobalDamage(save, cachedRelicBonusSum) * st.codexBonusMultiplier * st.comboFever.multiplier
                val pulseDmg = baseDmg * GameCatalog.pulseDamageMult(skillLvl)
                val maxTargets = GameCatalog.pulseMaxTargets(skillLvl)
                val cdSec = GameCatalog.pulseCooldownSec(skillLvl)

                val activeBoss = st.bossState
                if (activeBoss != null && activeBoss.active && !activeBoss.defeated) {
                    val damagedShields = activeBoss.shields.map { sh ->
                        if (sh.alive) sh.copy(hp = (sh.hp - pulseDmg).coerceAtLeast(0.0)) else sh
                    }
                    val coreDmg = if (activeBoss.isShielded) pulseDmg * 0.45 else pulseDmg * 1.25
                    val nextBoss = activeBoss.copy(
                        shields = damagedShields,
                        hp = (activeBoss.hp - coreDmg).coerceAtLeast(0.0),
                        hitFlash = 0.25f
                    )
                    val newWaves = latestRenderSnapshot.shockwaves.toMutableList()
                    if (newWaves.size >= 16) newWaves.removeAt(0)
                    newWaves.add(
                        ShockwaveRing3D(
                            activeBoss.coreNx, activeBoss.coreNy, activeBoss.coreNz,
                            surfaceR = 1.24f, maxRadius = 0.42f, r = 0.26f, g = 0.92f, b = 1.0f
                        )
                    )
                    val nextSnap = latestRenderSnapshot.copy(bossState = nextBoss, shockwaves = newWaves)
                    pushRenderSnapshot(nextSnap)
                    mutateState {
                        it.copy(
                            bossState = nextBoss,
                            activeSkills = sk.copy(pulseCooldownSec = cdSec),
                            bannerMessage = "IMPULSO L$skillLvl! Boss colpito per ${NumberFormatter.formatCompact(pulseDmg, 0)} DMG!"
                        )
                    }
                } else {
                    val clusters = activeClusters
                    val lonSectors = planet.lonSectors.coerceAtLeast(1)
                    val latBands = planet.latBands.coerceAtLeast(1)
                    val totalCells = (lonSectors * latBands).coerceAtLeast(1)
                    var targetCell = st.activeCellIndex.coerceIn(0, totalCells - 1)
                    if (targetCell in cellAliveCount.indices && cellAliveCount[targetCell] <= 0) {
                        val fallback = cellAliveCount.indexOfFirst { it > 0 }
                        if (fallback >= 0) targetCell = fallback
                    }

                    val surgeMult = if (st.marketSurge.active) st.marketSurge.multiplier else 1.0
                    val midasMult = if (doctrine == ExpeditionDoctrine.MIDAS) 2.40 else 1.0
                    val magnetLvl = GameCatalog.skillLevel(save, ActiveSkillType.SOLAR_MAGNET)
                    val magnetMult = if (sk.isMagnetActive) GameCatalog.magnetCashMult(magnetLvl) else 1.0
                    val valPerCarrot = PlanetWorldGenerator.carrotCashValue(save, planet, cachedRelicBonusSum, surgeMult) *
                        st.codexBonusMultiplier * midasMult * magnetMult
                    val carrotsPerUnit = planet.totalCarrots / totalPlanetWeight.coerceAtLeast(1.0)

                    var struck = 0
                    var wiped = 0
                    var pulseCash = 0.0
                    var pulseCarrots = 0.0
                    val newPops = latestRenderSnapshot.uprootedPops.toMutableList()
                    val newSparks = latestRenderSnapshot.sparks.toMutableList()
                    val newArcs = latestRenderSnapshot.lightningArcs.toMutableList()
                    val newWaves = latestRenderSnapshot.shockwaves.toMutableList()
                    val dirtyIds = IntArray(maxTargets + 8)
                    var dirtyCnt = 0

                    val (centerNx, centerNy, centerNz) = PlanetTopography.gridCellCenterNormal(targetCell, lonSectors, latBands)
                    val centerR = PlanetTopography.surfaceRadius(centerNx, centerNy, centerNz, planet)
                    if (newWaves.size >= 16) newWaves.removeAt(0)
                    newWaves.add(
                        ShockwaveRing3D(
                            nx = centerNx, ny = centerNy, nz = centerNz,
                            surfaceR = centerR,
                            maxRadius = (0.28f + skillLvl * 0.012f).coerceAtMost(0.48f),
                            r = 0.24f, g = 0.92f, b = 1.0f
                        )
                    )

                    if (targetCell in clustersByCell.indices) {
                        val bucket = clustersByCell[targetCell]
                        var prevArcX = centerNx; var prevArcY = centerNy; var prevArcZ = centerNz; var prevArcR = centerR + 0.06f
                        for (bi in bucket.indices) {
                            if (struck >= maxTargets) break
                            val c = clusters[bucket[bi]]
                            if (!c.alive) continue
                            struck++
                            val prevFrac = c.hpFraction.toDouble()
                            // Honest balanced scaling: deals pulseDmg (no instant-kill floor!)
                            c.hp = (c.hp - pulseDmg.toFloat()).coerceAtLeast(0f)
                            c.hitFlash = 0.24f
                            if (dirtyCnt < dirtyIds.size) dirtyIds[dirtyCnt++] = c.id

                            val dmgFrac = (prevFrac - c.hpFraction.toDouble()).coerceAtLeast(0.0)
                            totalRemainingWeight = (totalRemainingWeight - dmgFrac).coerceAtLeast(0.0)
                            cellRemainingWeight[targetCell] = (cellRemainingWeight[targetCell] - dmgFrac).coerceAtLeast(0.0)
                            val partCarrots = dmgFrac * carrotsPerUnit
                            pulseCarrots += partCarrots
                            pulseCash += partCarrots * valPerCarrot * c.tier.valueMultiplier

                            if (struck <= 10 || struck % 4 == 0) {
                                if (newArcs.size < 28) {
                                    newArcs.add(
                                        LightningArc3D(
                                            ax = prevArcX, ay = prevArcY, az = prevArcZ, ar = prevArcR,
                                            bx = c.nx, by = c.ny, bz = c.nz, br = c.surfaceR,
                                            r = 0.24f, g = 0.92f, b = 1.0f,
                                            seed = Random.nextFloat() * 100f,
                                            life = 1.0f
                                        )
                                    )
                                    prevArcX = c.nx; prevArcY = c.ny; prevArcZ = c.nz; prevArcR = c.surfaceR
                                }
                            }

                            if (c.hp <= 0.01f) {
                                c.alive = false
                                c.hp = 0f
                                c.chilled = false
                                totalAliveClusters = (totalAliveClusters - 1).coerceAtLeast(0)
                                cellAliveCount[targetCell] = (cellAliveCount[targetCell] - 1).coerceAtLeast(0)
                                wiped++
                                if (newPops.size < 34) {
                                    newPops.add(UprootedCarrotPop(c.nx, c.ny, c.nz, c.surfaceR, c.tier, c.scale, c.yaw, 1f))
                                }
                                if (newSparks.size < 72 && wiped % 2 == 0) {
                                    newSparks.add(PlanetSpark(c.nx * (c.surfaceR + 0.04f), c.ny * (c.surfaceR + 0.04f), c.nz * (c.surfaceR + 0.04f), c.nx * 0.55f, c.ny * 0.55f, c.nz * 0.55f, 0.24f, 0.94f, 1.0f, 0.85f))
                                }
                            }
                        }
                    }

                    clustersVersionCounter++
                    if (dirtyCnt > 0) attachedRenderer?.markClustersDirty(dirtyIds, dirtyCnt)
                    val nextSnap = latestRenderSnapshot.copy(
                        clustersVersion = clustersVersionCounter,
                        uprootedPops = newPops,
                        sparks = newSparks,
                        lightningArcs = newArcs,
                        shockwaves = newWaves
                    )
                    pushRenderSnapshot(nextSnap)

                    val updatedSave = save.copy(
                        cash = save.cash + pulseCash,
                        lifetimeEarnings = save.lifetimeEarnings + pulseCash,
                        totalEarningsAllTime = save.totalEarningsAllTime + pulseCash,
                        totalHarvested = save.totalHarvested + pulseCarrots
                    )
                    hasUnsavedChanges = true
                    mutateState {
                        it.copy(
                            save = updatedSave,
                            activeSkills = sk.copy(pulseCooldownSec = cdSec),
                            bannerMessage = "IMPULSO L$skillLvl! Colpite $struck carote ($wiped estratte, +${NumberFormatter.formatCash(pulseCash)})!"
                        )
                    }
                }
                emitSfx(GameSfx.SHIELD_BREAK)
                emitHaptic(strong = true)
            }

            ActiveSkillType.SWARM_OVERCLOCK -> {
                if (!sk.isOverclockReady) return
                val dur = GameCatalog.overclockDurationSec(skillLvl)
                val cd = GameCatalog.overclockCooldownSec(skillLvl)
                val spdStr = String.format(java.util.Locale.US, "%.1f", GameCatalog.overclockSpeedMult(skillLvl))
                val dmgStr = String.format(java.util.Locale.US, "%.1f", GameCatalog.overclockDamageMult(skillLvl))
                val (cx, cy, cz) = PlanetTopography.gridCellCenterNormal(
                    st.activeCellIndex,
                    st.currentPlanet.lonSectors,
                    st.currentPlanet.latBands
                )
                val newWaves = latestRenderSnapshot.shockwaves.toMutableList()
                if (newWaves.size >= 16) newWaves.removeAt(0)
                newWaves.add(
                    ShockwaveRing3D(cx, cy, cz, surfaceR = 1.04f, maxRadius = 0.34f, r = 0.18f, g = 0.96f, b = 0.62f)
                )
                val nextSnap = latestRenderSnapshot.copy(overclockActive = true, shockwaves = newWaves)
                pushRenderSnapshot(nextSnap)
                mutateState {
                    it.copy(
                        activeSkills = sk.copy(
                            overclockCooldownSec = cd,
                            overclockRemainingSec = dur
                        ),
                        bannerMessage = "OVERCLOCK L$skillLvl! Flotta ${spdStr}x vel. & ${dmgStr}x potenza per ${dur.toInt()}s!"
                    )
                }
                emitSfx(GameSfx.UPGRADE_BUY)
                emitHaptic(strong = true)
            }

            ActiveSkillType.SOLAR_MAGNET -> {
                if (!sk.isMagnetReady) return
                val dur = GameCatalog.magnetDurationSec(skillLvl)
                val cd = GameCatalog.magnetCooldownSec(skillLvl)
                val radPct = ((GameCatalog.magnetRadiusMult(skillLvl) - 1f) * 100f).toInt()
                val cashStr = String.format(java.util.Locale.US, "%.2f", GameCatalog.magnetCashMult(skillLvl))

                var updatedSave = st.save
                var nextMeteor = st.goldenMeteor
                var msg = "MAGNETE L$skillLvl! Raggio +$radPct% & Crediti ${cashStr}x per ${dur.toInt()}s!"
                val newWaves = latestRenderSnapshot.shockwaves.toMutableList()

                if (nextMeteor != null) {
                    if (newWaves.size >= 16) newWaves.removeAt(0)
                    newWaves.add(
                        ShockwaveRing3D(
                            nextMeteor.nx, nextMeteor.ny, nextMeteor.nz,
                            surfaceR = nextMeteor.surfaceR, maxRadius = 0.36f,
                            r = 1.0f, g = 0.86f, b = 0.22f
                        )
                    )
                    // Balanced: below L5 Magnet deals heavy damage to the Capsule; at L5+ it cracks & collects instantly!
                    val instantCrack = skillLvl >= 5
                    val meteorDmg = if (instantCrack) nextMeteor.maxHp * 2.0 else nextMeteor.maxHp * (0.28 + skillLvl * 0.14)
                    val remHp = (nextMeteor.hp - meteorDmg).coerceAtLeast(0.0)
                    if (remHp <= 0.01) {
                        val valPerCarrot = PlanetWorldGenerator.carrotCashValue(updatedSave, st.currentPlanet, cachedRelicBonusSum, 1.0)
                        val jackpot = maxOf(valPerCarrot * 38.0, (st.cashPerMinute / 60.0) * 16.0)
                        updatedSave = updatedSave.copy(
                            cash = updatedSave.cash + jackpot,
                            lifetimeEarnings = updatedSave.lifetimeEarnings + jackpot,
                            totalEarningsAllTime = updatedSave.totalEarningsAllTime + jackpot,
                            storedBitShards = updatedSave.storedBitShards + 1.0
                        )
                        nextMeteor = null
                        hasUnsavedChanges = true
                        msg = "MAGNETE L$skillLvl! Capsula Dorata aperta: +${NumberFormatter.formatCash(jackpot)} & +1 Bit-Shard!"
                    } else {
                        nextMeteor = nextMeteor.copy(hp = remHp, hitFlash = 0.28f)
                        msg = "MAGNETE L$skillLvl! Capsula indebolita (-${((meteorDmg / nextMeteor.maxHp) * 100).toInt()}% HP) + Raggio +$radPct%!"
                    }
                } else if (st.bossState?.active != true && totalAliveClusters > 10) {
                    val chosen = activeClusters.firstOrNull { it.alive }
                    if (chosen != null) {
                        val code = PlanetTopography.gridCellCode(chosen.cellIndex, st.currentPlanet.lonSectors)
                        val meteorHp = (st.effectiveDamagePerHit * 12.0).coerceAtLeast(st.currentPlanet.baseCarrotHp * 6.0)
                        nextMeteor = GoldenMeteorNode(
                            id = meteorIdCounter++,
                            nx = chosen.nx, ny = chosen.ny, nz = chosen.nz,
                            surfaceR = chosen.surfaceR,
                            cellCode = code,
                            hp = meteorHp, maxHp = meteorHp,
                            remainingSec = 32f
                        )
                        if (newWaves.size >= 16) newWaves.removeAt(0)
                        newWaves.add(
                            ShockwaveRing3D(chosen.nx, chosen.ny, chosen.nz, chosen.surfaceR, maxRadius = 0.34f, r = 1.0f, g = 0.86f, b = 0.22f)
                        )
                        msg = "MAGNETE L$skillLvl! Capsula in Cella $code • Raggio +$radPct% & ${cashStr}x Crediti!"
                    }
                }

                val nextSnap = latestRenderSnapshot.copy(magnetActive = true, goldenMeteor = nextMeteor, shockwaves = newWaves)
                pushRenderSnapshot(nextSnap)
                mutateState {
                    it.copy(
                        save = updatedSave,
                        goldenMeteor = nextMeteor,
                        activeSkills = sk.copy(
                            magnetCooldownSec = cd,
                            magnetRemainingSec = dur
                        ),
                        bannerMessage = msg
                    )
                }
                emitSfx(GameSfx.BOSS_VICTORY)
                emitHaptic(strong = true)
            }
        }
    }

    /** Selects a Roguelite Expedition Doctrine for the current run! */
    fun selectDoctrine(doctrine: ExpeditionDoctrine) {
        mutateState { state ->
            val nextUpgrades = GameCatalog.withDoctrine(state.save.upgrades, doctrine)
            val updatedSave = state.save.copy(upgrades = nextUpgrades)
            hasUnsavedChanges = true

            // If still near 0% on Planet 1 (just prestiged), immediately regenerate carrot distribution for Cryo/Midas!
            if (!state.dailyChallenge.active && state.planetClearedFraction < 0.03f) {
                activeClusters = PlanetWorldGenerator.generatePlanetClusters(state.currentPlanet, 0f, doctrine = doctrine)
                val gridInit = rebuildSpatialIndex(state.currentPlanet)
                planetGenCounter++
                clustersVersionCounter++
                val nextSnap = latestRenderSnapshot.copy(
                    planetGenerationId = planetGenCounter,
                    clustersVersion = clustersVersionCounter,
                    completedGridVersion = completedGridVersionCounter,
                    clusters = activeClusters,
                    activeCellIndex = gridInit.activeCell,
                    completedCellFlags = completedCellFlags.copyOf()
                )
                pushRenderSnapshot(nextSnap)
            }

            state.copy(
                save = updatedSave,
                pendingDoctrineChoice = false,
                bannerMessage = "DOTTRINA ATTIVA: ${doctrine.title} (${doctrine.badge})!"
            )
        }
        emitSfx(GameSfx.UPGRADE_BUY)
        emitHaptic(strong = true)
        persistNow(forceCreate = !remoteDocumentExists)
    }

    fun openDoctrinePicker() {
        mutateState { it.copy(pendingDoctrineChoice = true) }
    }

    fun dismissDoctrinePicker() {
        mutateState { it.copy(pendingDoctrineChoice = false) }
    }

    fun dismissOfflineReport() {
        mutateState { it.copy(offlineReport = null) }
    }

    fun equipLaserSkin(skin: LaserSkin) {
        val st = workingState
        if (!GameCatalog.isLaserSkinUnlocked(st.save, skin)) return
        mutateState { state ->
            val nextUpgrades = GameCatalog.withLaserSkin(state.save.upgrades, skin)
            val updatedSave = state.save.copy(upgrades = nextUpgrades)
            hasUnsavedChanges = true
            val nextSnap = latestRenderSnapshot.copy(laserR = skin.r, laserG = skin.g, laserB = skin.b)
            pushRenderSnapshot(nextSnap)
            state.copy(
                save = updatedSave,
                bannerMessage = "SKIN LASER EQUIPAGGIATA: ${skin.label}!"
            )
        }
        emitSfx(GameSfx.UPGRADE_BUY)
        emitHaptic(strong = false)
        persistNow(forceCreate = !remoteDocumentExists)
    }

    /** Launches Today's Daily Planet Challenge (3-minute timed run, campaign progress 100% preserved!). */
    fun startDailyChallenge() {
        val st = workingState
        if (!st.isInitialized || st.dailyChallenge.active) return
        val today = GameCatalog.currentEpochDay()
        val rule = GameCatalog.dailyRuleForDay(today)
        savedCampaignPlanetIdx = st.save.upgradeLevel(GameCatalog.KEY_PLANET_INDEX).coerceAtLeast(0)
        savedCampaignStoredCarrots = st.save.storedCarrots

        val refPlanet = GameCatalog.planetAt(savedCampaignPlanetIdx)
        val rawDaily = GameCatalog.buildDailyPlanetSpec(today, refPlanet)

        // Calibrate Daily Challenge HP dynamically against the player's actual live DPS so it is
        // 100% mathematically beatable at ANY stage of the game, yet requires ~66-74s of active
        // sweeping + Fever + chain combos inside the 90s clock (challenging, never impossible, never free!).
        val baseDmgTick = GameCatalog.effectiveGlobalDamage(st.save, cachedRelicBonusSum) * st.codexBonusMultiplier
        val treeStats = com.example.data.EvolutionCatalog.computeStats(st.save)
        val estCritC = (GameCatalog.critChance(st.save.upgradeLevel(GameCatalog.UP_CRIT)) + treeStats.critChanceAdd).coerceAtMost(0.95f)
        val estCritM = GameCatalog.critMultiplier(st.save.upgradeLevel(GameCatalog.UP_CRIT)) + treeStats.critMultAdd
        val estFleet = (GameCatalog.effectiveTotalFleetCount(st.save) * 0.14).coerceAtMost(2.5)
        val estPlayerDps = (baseDmgTick * 26.0 * (1.0 + estCritC * (estCritM - 1.0)) * (1.0 + estFleet)).coerceAtLeast(6.0)
        // Target: 65% of 2,200 carrots (~1,430 carrots) takes ~68s of sustained active play with multi-hit beam (~3.5 targets)
        val calibratedHp = ((estPlayerDps * 3.2 * 68.0) / 1_430.0).coerceAtLeast(8.0)

        val dailyPlanet = rawDaily.copy(
            planetRadiusScale = 0.72f,
            totalCarrots = 2_200.0,
            visualClusters = 2_200,
            baseCarrotHp = calibratedHp
        )
        val doctrine = GameCatalog.activeDoctrine(st.save)

        activeClusters = PlanetWorldGenerator.generatePlanetClusters(
            dailyPlanet, 0f, doctrine = doctrine, dailyRule = rule
        )
        val gridInit = rebuildSpatialIndex(dailyPlanet)
        planetGenCounter++
        clustersVersionCounter++

        val bases = PlanetWorldGenerator.generateBases(GameCatalog.effectiveBaseCount(st.save), dailyPlanet)
        val rovers = PlanetWorldGenerator.syncRovers(
            emptyList(),
            GameCatalog.effectiveWorkerCount(st.save),
            GameCatalog.effectiveDrillerCount(st.save),
            GameCatalog.effectiveDroneCount(st.save),
            bases,
            dailyPlanet
        )
        val skin = GameCatalog.equippedLaserSkin(st.save)
        val nextSnap = latestRenderSnapshot.copy(
            planetSpec = dailyPlanet,
            planetGenerationId = planetGenCounter,
            clustersVersion = clustersVersionCounter,
            completedGridVersion = completedGridVersionCounter,
            clusters = activeClusters,
            bases = bases,
            rovers = rovers,
            sparks = emptyList(),
            lightningArcs = emptyList(),
            shockwaves = emptyList(),
            uprootedPops = emptyList(),
            goldenMeteor = null,
            bossState = null,
            activeCellIndex = gridInit.activeCell,
            completedCellFlags = completedCellFlags.copyOf(),
            laserR = skin.r,
            laserG = skin.g,
            laserB = skin.b
        )
        pushRenderSnapshot(nextSnap)

        val alreadyDone = st.save.upgradeLong(GameCatalog.KEY_DAILY_DONE_DAY) >= today
        mutateState { state ->
            state.copy(
                currentPlanet = dailyPlanet,
                planetClearedFraction = 0f,
                activeCellIndex = gridInit.activeCell,
                activeCellCode = gridInit.activeCellCode,
                activeCellClearedFraction = gridInit.activeCellFrac,
                completedCellsCount = gridInit.completedCount,
                playableCellsCount = gridInit.playableCount,
                sectorCompletionEvent = null,
                goldenMeteor = null,
                bossState = null,
                inspectedTarget = null,
                damagePopups = emptyList(),
                dailyChallenge = DailyChallengeState(
                    active = true,
                    epochDay = today,
                    rule = rule,
                    timeRemainingSec = 90f,
                    durationSec = 90f,
                    goalFraction = 0.65f,
                    completedToday = alreadyDone,
                    rewardClaimedThisRun = alreadyDone
                ),
                bannerMessage = "⚡ SFIDA UNICA DEL GIORNO: ${rule.title}! Raggiungi il 65% in 90s (1 solo tentativo)!"
            )
        }
        emitSfx(GameSfx.UPGRADE_BUY)
        emitHaptic(strong = true)
    }

    /** Exits Daily Planet Challenge and restores the exact campaign planet & progress! */
    fun exitDailyChallenge(timedOut: Boolean = false) {
        val st = workingState
        if (!st.dailyChallenge.active) return
        val restoredSave = st.save.copy(storedCarrots = savedCampaignStoredCarrots)
        val restored = buildPlanetStateForSave(
            save = restoredSave,
            relics = st.relics,
            status = st.syncStatus,
            errMsg = st.errorMessage
        ).copy(
            activeSkills = st.activeSkills,
            bannerMessage = if (timedOut) {
                if (st.dailyChallenge.rewardClaimedThisRun) {
                    "🏆 Sfida Giornaliera vinta! Buff Campione 24h attivo!"
                } else {
                    "⏳ Tempo scaduto! Tentativo di oggi esaurito — riprova domani!"
                }
            } else if (!st.dailyChallenge.rewardClaimedThisRun) {
                "Sfida abbandonata: tentativo di oggi esaurito, riprova domani!"
            } else {
                "Rientrato in campagna su ${GameCatalog.planetAt(savedCampaignPlanetIdx).name}!"
            }
        )
        workingState = restored
        _uiState.value = restored
        emitHaptic(strong = false)
        if (hasUnsavedChanges) {
            persistNow(forceCreate = !remoteDocumentExists)
        }
    }

    fun resetGameFromScratch() {
        rateWindowCash = 0.0
        touchBeamTarget = null
        orbitalLaserTarget = null
        lastRandomRelicDropMs = 0L
        randomRelicsFoundOnPlanet = 0
        val freshSave = initialPlayerSave().copy(
            displayName = workingState.save.displayName.ifBlank { displayName },
            discoveredRelicsCount = if (isGuestMode) 0L else workingState.relics.size.toLong()
        )
        val nextRelics = if (isGuestMode) emptyList() else workingState.relics
        val nextState = buildPlanetStateForSave(
            save = freshSave,
            relics = nextRelics,
            status = if (isGuestMode) CloudSyncStatus.LOCAL_GUEST else workingState.syncStatus,
            errMsg = null
        ).copy(
            activeLoreChapter = LoreCatalog.chapterForPlanetArrival(0),
            isLoreReplay = false,
            bannerMessage = "Nuova spedizione avviata su Viridia Prime!"
        )
        prologueShownThisSession = true
        workingState = nextState
        _uiState.value = nextState
        emitHaptic(strong = true)
        hasUnsavedChanges = true
        if (isGuestMode) {
            localGuestStore?.saveRelics(emptyList())
        }
        persistNow(forceCreate = !remoteDocumentExists)
    }

    fun maybeShowOpeningPrologue() {
        val st = workingState
        if (prologueShownThisSession || !st.isInitialized) return
        if (!st.hasExistingProgress && st.currentPlanet.index == 0 && st.activeLoreChapter == null) {
            prologueShownThisSession = true
            mutateState {
                it.copy(
                    activeLoreChapter = LoreCatalog.chapterForPlanetArrival(0),
                    isLoreReplay = false
                )
            }
        }
    }

    fun openLoreChapterFromDiary(chapter: LoreChapter) {
        touchBeamTarget = null
        mutateState {
            it.copy(
                activeLoreChapter = chapter,
                isLoreReplay = true
            )
        }
    }

    fun dismissLoreChapter() {
        mutateState { it.copy(activeLoreChapter = null, isLoreReplay = false) }
    }

    fun dismissBanner() {
        mutateState { it.copy(bannerMessage = null) }
    }

    fun dismissRelicDialog() {
        mutateState { it.copy(newlyFoundRelic = null) }
    }

    fun flushCloudSave() {
        if (hasUnsavedChanges) {
            persistNow(forceCreate = !remoteDocumentExists)
        }
    }

    private fun persistNow(forceCreate: Boolean) {
        val currentSave = workingState.save.copy(
            userId = currentUserId,
            discoveredRelicsCount = workingState.relics.size.toLong()
        )
        lastAutoSaveMs = System.currentTimeMillis()
        hasUnsavedChanges = false

        if (isGuestMode) {
            localGuestStore?.saveProgress(currentSave)
            mutateState { it.copy(syncStatus = CloudSyncStatus.LOCAL_GUEST) }
            return
        }

        val repo = repository ?: return
        mutateState { it.copy(syncStatus = CloudSyncStatus.SAVING) }

        viewModelScope.launch {
            val result = repo.savePlayerProgress(
                userId = currentUserId,
                save = currentSave,
                createNewDocument = forceCreate
            )
            if (result.isSuccess) {
                remoteDocumentExists = true
                mutateState { it.copy(syncStatus = CloudSyncStatus.SYNCED, errorMessage = null) }
            } else {
                hasUnsavedChanges = true
                mutateState {
                    it.copy(
                        syncStatus = CloudSyncStatus.ERROR,
                        errorMessage = result.exceptionOrNull()?.localizedMessage ?: "Salvataggio cloud non riuscito"
                    )
                }
            }
        }
    }

    private fun persistRelicDiscovery(spec: RelicSpec) {
        val epoch = workingState.save.hardForkCount
        val relic = DiscoveredRelic(
            id = spec.key,
            relicKey = spec.key,
            title = spec.title,
            rarity = spec.rarity,
            bonusLabel = spec.bonusLabel,
            bonusMultiplier = spec.bonusMultiplier,
            foundEpoch = epoch
        )
        var discoveredNow = false
        mutateState { state ->
            if (state.relics.any { it.relicKey == spec.key }) return@mutateState state
            discoveredNow = true
            val updatedRelics = state.relics + relic
            cachedRelicBonusSum = updatedRelics.sumOf { it.bonusMultiplier }
            hasUnsavedChanges = true
            state.copy(
                relics = updatedRelics,
                save = state.save.copy(discoveredRelicsCount = updatedRelics.size.toLong()),
                newlyFoundRelic = spec
            )
        }
        if (discoveredNow) emitHaptic(strong = true)
        if (isGuestMode) {
            localGuestStore?.saveRelics(workingState.relics)
            persistNow(forceCreate = false)
            return
        }
        val repo = repository ?: return
        viewModelScope.launch {
            repo.saveDiscoveredRelic(currentUserId, relic)
            persistNow(forceCreate = !remoteDocumentExists)
        }
    }

    companion object {
        private const val TAG = "BitHarvestViewModel"
    }
}
