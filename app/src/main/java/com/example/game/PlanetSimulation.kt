package com.example.game

import com.example.data.DailyChallengeRule
import com.example.data.ExpeditionDoctrine
import com.example.data.GameCatalog
import com.example.data.PlanetBossSpec
import com.example.data.PlanetSpec
import com.example.data.PlayerSave
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Deterministic continuous trigonometric 3D continent, vein & 2D equal-area Spherical Grid (Spicchi x Fasce)
 * shared identically between CPU and per-pixel GPU fragment shader!
 */
object PlanetTopography {

    fun elevation(nx: Float, ny: Float, nz: Float, seed: Float): Float {
        val s1 = seed * 1.13f
        val s2 = seed * 0.71f
        // Macro continents & winding channels
        val o1 = sin(nx * 2.4f + s1) * cos(ny * 2.2f - s2) +
            cos(nz * 2.5f + s2) * sin(nx * 1.9f - ny * 1.7f)
        val o2 = sin(nx * 5.2f - nz * 4.4f + s2 * 2f) * cos(ny * 4.9f + s1) * 0.44f
        val o3 = cos(nx * 9.4f + ny * 8.6f - s1) * sin(nz * 9.2f + s2) * 0.16f
        // Sculpted craggy mountain ridges (sharp peaks & cliff spines like hero planet artwork!)
        val rWave = sin(nx * 3.8f + nz * 3.1f + s1 * 1.4f) * cos(ny * 3.5f - nx * 2.1f + s2)
        val ridge = (1f - abs(rWave)).let { it * it * it } * 0.34f
        // Winding serpentine rivers / glowing fissures carving cleanly through dense landmasses
        val riverWave = sin(nx * 2.8f + sin(ny * 3.2f + s1) * 1.4f + cos(nz * 2.6f - s2) * 1.2f)
        val riverCut = (1f - (abs(riverWave) / 0.14f).coerceIn(0f, 1f)).let { it * it } * 0.48f
        val base = o1 * 0.50f + o2 * 0.40f + o3 * 0.22f + (ridge - 0.10f) - riverCut
        return base.coerceIn(-1f, 1f)
    }

    fun surfaceRadius(nx: Float, ny: Float, nz: Float, spec: PlanetSpec): Float {
        val elev = elevation(nx, ny, nz, spec.geologySeed)
        return if (elev <= spec.oceanLevel) {
            0.978f
        } else {
            val landH = ((elev - spec.oceanLevel) / (1f - spec.oceanLevel)).coerceIn(0f, 1f)
            val terrace = floor(landH * 5f) / 5f
            val shaped = landH * 0.76f + terrace * 0.24f
            // Dramatic physical 3D relief: coastal cliff step + terraced plateaus + jutting mountain peaks!
            val peakLift = ((landH - 0.62f).coerceAtLeast(0f) * 0.055f)
            1.006f + shaped * 0.052f + peakLift
        }
    }

    fun isOcean(nx: Float, ny: Float, nz: Float, spec: PlanetSpec): Boolean {
        return elevation(nx, ny, nz, spec.geologySeed) <= spec.oceanLevel + 0.032f
    }

    /** Highest sheer rocky crags stay bare so dramatic dark mountain spines emerge cleanly above the dense carrot carpet! */
    fun isRockyPeak(nx: Float, ny: Float, nz: Float, spec: PlanetSpec): Boolean {
        return elevation(nx, ny, nz, spec.geologySeed) >= 0.76f
    }

    fun isGlowingVein(nx: Float, ny: Float, nz: Float, seed: Float): Boolean {
        val v = sin(nx * 4.6f + cos(nz * 3.8f + seed)) * cos(ny * 4.2f - seed * 0.8f)
        return abs(v) < 0.045f
    }

    fun lonIndex(nx: Float, nz: Float, lonSectors: Int): Int {
        val safeLon = lonSectors.coerceAtLeast(1)
        val angle = atan2(nz, nx) // [-PI, PI]
        val norm = ((angle + PI.toFloat()) / (2f * PI.toFloat())).coerceIn(0f, 0.99999f)
        return floor(norm * safeLon).toInt().coerceIn(0, safeLon - 1)
    }

    /** Equal-area latitude band mapping: y in [1..-1] maps linearly to [0..latBands-1]. */
    fun latIndex(ny: Float, latBands: Int): Int {
        val safeLat = latBands.coerceAtLeast(1)
        val norm = ((1f - ny) * 0.5f).coerceIn(0f, 0.99999f)
        return floor(norm * safeLat).toInt().coerceIn(0, safeLat - 1)
    }

    /** Maps any unit normal on the sphere into its 2D Grid Cell ID in [0, lonSectors * latBands - 1]. */
    fun gridCellIndex(nx: Float, ny: Float, nz: Float, lonSectors: Int, latBands: Int): Int {
        val lon = lonIndex(nx, nz, lonSectors)
        val lat = latIndex(ny, latBands)
        return lat * lonSectors.coerceAtLeast(1) + lon
    }

    /** Human-readable tactical coordinate like "A1", "B4", "C6". */
    fun gridCellCode(cellIdx: Int, lonSectors: Int): String {
        val safeLon = lonSectors.coerceAtLeast(1)
        val lat = (cellIdx / safeLon).coerceIn(0, 25)
        val lon = (cellIdx % safeLon)
        val rowChar = ('A'.code + lat).toChar()
        return "$rowChar${lon + 1}"
    }

    /** Center unit normal of a given 2D spherical grid cell (for sparks/feedback). */
    fun gridCellCenterNormal(cellIdx: Int, lonSectors: Int, latBands: Int): Triple<Float, Float, Float> {
        val safeLon = lonSectors.coerceAtLeast(1)
        val safeLat = latBands.coerceAtLeast(1)
        val lat = (cellIdx / safeLon).coerceIn(0, safeLat - 1)
        val lon = (cellIdx % safeLon).coerceIn(0, safeLon - 1)
        val ny = 1f - ((lat + 0.5f) / safeLat) * 2f
        val rEq = sqrt((1f - ny * ny).coerceAtLeast(0.01f))
        val angle = -PI.toFloat() + ((lon + 0.5f) / safeLon) * (2f * PI.toFloat())
        return Triple(cos(angle) * rEq, ny, sin(angle) * rEq)
    }
}

/**
 * 7 Distinct Carrot Varieties with True Rarity Tiers & Unique On-Harvest Special Abilities:
 *  - CLASSIC (Comune): Radice Solida — ricarica costantemente il Fever Laser
 *  - TWIN (Non Comune): Doppia Raccolta — vale x2 Combo e colpisce una carota adiacente
 *  - CRYO (Rara): Onda Criogenica — congela e indebolisce fino a 6 carote vicine (+50% danni subiti!)
 *  - PLASMA (Epica): Arco Elettrico — scarica un fulmine a catena su 4 carote vicine
 *  - VOID (Leggendaria): Implosione del Vuoto — danneggia fino a 9 carote nell'area tirandole fuori dal suolo
 *  - SOLAR_RING (Mitica): Anello Solare — +25% Fever istantaneo, +1 Bit-Shard e brucia 6 carote vicine
 *  - ROYAL_GOLD (Reale): Decreto Reale — mini-jackpot crediti, +1 Bit-Shard, +35% Fever e chance Reliquia!
 */
enum class CarrotTier(
    val label: String,
    val rarityLabel: String,
    val abilityTitle: String,
    val abilityDescription: String,
    val hpMultiplier: Float,
    val valueMultiplier: Double,
    val baseScale: Float,
    val minPlanetIndex: Int
) {
    CLASSIC(
        label = "Carota Classica",
        rarityLabel = "COMUNE",
        abilityTitle = "Radice Solida",
        abilityDescription = "Raccolta rapida e costante: mantiene stabile la carica del Fever Laser durante lo sweep.",
        hpMultiplier = 1.0f,
        valueMultiplier = 1.0,
        baseScale = 0.96f,
        minPlanetIndex = 0
    ),
    TWIN(
        label = "Carota Gemella",
        rarityLabel = "NON COMUNE",
        abilityTitle = "Doppia Raccolta",
        abilityDescription = "Conta ×2 nella serie Combo e colpisce subito una carota adiacente con un taglio extra.",
        hpMultiplier = 1.8f,
        valueMultiplier = 1.8,
        baseScale = 1.06f,
        minPlanetIndex = 0
    ),
    CRYO(
        label = "Carota Criogenica",
        rarityLabel = "RARA",
        abilityTitle = "Onda Criogenica",
        abilityDescription = "Quando estratta congela fino a 6 carote vicine, togliendo il 25% HP e rendendole fragili (+50% danno subito).",
        hpMultiplier = 3.2f,
        valueMultiplier = 3.2,
        baseScale = 1.12f,
        minPlanetIndex = 1
    ),
    PLASMA(
        label = "Carota al Plasma",
        rarityLabel = "EPICA",
        abilityTitle = "Supernova Plasma",
        abilityDescription = "All'estrazione esplode in un'onda d'urto viola che colpisce 5 carote vicine per il 170% del tuo Danno.",
        hpMultiplier = 5.8f,
        valueMultiplier = 5.5,
        baseScale = 1.18f,
        minPlanetIndex = 2
    ),
    VOID(
        label = "Carota del Vuoto",
        rarityLabel = "LEGGENDARIA",
        abilityTitle = "Implosione Gravitazionale",
        abilityDescription = "Genera un vortice che danneggia fino a 9 carote circostanti, sollevandole parzialmente dal suolo.",
        hpMultiplier = 10.0f,
        valueMultiplier = 9.0,
        baseScale = 1.26f,
        minPlanetIndex = 3
    ),
    SOLAR_RING(
        label = "Carota Solare Orbitale",
        rarityLabel = "MITICA",
        abilityTitle = "Anello Solare",
        abilityDescription = "Rilascia un'onda dorata che ricarica +25% Fever Laser, brucia 6 carote vicine e dona +1 Bit-Shard.",
        hpMultiplier = 15.5f,
        valueMultiplier = 14.0,
        baseScale = 1.34f,
        minPlanetIndex = 4
    ),
    ROYAL_GOLD(
        label = "Carota Reale d'Oro",
        rarityLabel = "REALE",
        abilityTitle = "Decreto del Re",
        abilityDescription = "Elargisce un tesoro extra di crediti, +35% Fever, +1 Bit-Shard e può svelare una Reliquia Perduta.",
        hpMultiplier = 22.0f,
        valueMultiplier = 22.0,
        baseScale = 1.44f,
        minPlanetIndex = 5
    ),
    LIGHTNING(
        label = "Carota Fulmine",
        rarityLabel = "FOLGORE",
        abilityTitle = "Tempesta a Catena",
        abilityDescription = "Una volta estratta scaglia fulmini 3D a catena su 5 carote vicine infliggendo il 185% del Danno!",
        hpMultiplier = 2.6f,
        valueMultiplier = 2.8,
        baseScale = 1.14f,
        minPlanetIndex = 1
    ),
    MAGMA(
        label = "Carota Magmatica",
        rarityLabel = "VULCANICA",
        abilityTitle = "Eruzione Vulcanica",
        abilityDescription = "All'estrazione esplode in un cratere di lava che brucia 7 carote vicine infliggendo il 155% del tuo Danno!",
        hpMultiplier = 4.5f,
        valueMultiplier = 4.4,
        baseScale = 1.16f,
        minPlanetIndex = 2
    ),
    BIO_SPORE(
        label = "Carota Spore Tossiche",
        rarityLabel = "BIO-TOSSICA",
        abilityTitle = "Nube di Spore",
        abilityDescription = "Rilascia spore bioluminescenti su 8 carote circostanti, dissolvendo all'istante il 32% dei loro HP massimi!",
        hpMultiplier = 7.2f,
        valueMultiplier = 6.8,
        baseScale = 1.22f,
        minPlanetIndex = 3
    ),
    PRISM(
        label = "Carota Prismatica",
        rarityLabel = "PRISMATICA",
        abilityTitle = "Rifrazione Arcobaleno",
        abilityDescription = "Spara 6 raggi prismatici a catena sulle carote vicine (210% Danno) generando un bonus immediato di crediti!",
        hpMultiplier = 12.8f,
        valueMultiplier = 11.5,
        baseScale = 1.30f,
        minPlanetIndex = 4
    ),
    SUPERNOVA(
        label = "Carota Supernova",
        rarityLabel = "COSMICA",
        abilityTitle = "Collasso Stellare",
        abilityDescription = "Scatena una doppia onda d'urto stellare su 12 carote vicine (280% Danno), ricarica +45% Fever e dona +2 Bit-Shard!",
        hpMultiplier = 32.0f,
        valueMultiplier = 30.0,
        baseScale = 1.48f,
        minPlanetIndex = 7
    )
}

class CarrotCluster(
    val id: Int,
    val cellIndex: Int,
    val nx: Float,
    val ny: Float,
    val nz: Float,
    val surfaceR: Float,
    val scale: Float,
    val yaw: Float,
    val tier: CarrotTier,
    val maxHp: Float,
    var hp: Float,
    var alive: Boolean = true,
    var hitFlash: Float = 0f,
    var chilled: Boolean = false
) {
    val hpFraction: Float get() = if (maxHp > 0f) (hp / maxHp).coerceIn(0f, 1f) else 0f
}

data class SectorCompletionEvent(
    val id: Long,
    val cellCode: String,
    val completedCount: Int,
    val totalPlayableCells: Int,
    val bonusCash: Double
)

data class PlanetBaseNode(
    val id: Int,
    val nx: Float,
    val ny: Float,
    val nz: Float,
    val surfaceR: Float
)

enum class RoverClass(val label: String) {
    SCOUT("Scout"),
    DRILLER("Trivella"),
    AERIAL_DRONE("Drone")
}

data class SwarmRover(
    val id: Int,
    val nx: Float,
    val ny: Float,
    val nz: Float,
    val surfaceR: Float = 1.015f,
    val targetClusterId: Int = -1,
    val harvestFlash: Float = 0f,
    val roverClass: RoverClass = RoverClass.SCOUT
)

data class ActiveSkillsState(
    val pulseCooldownSec: Float = 0f,
    val overclockCooldownSec: Float = 0f,
    val overclockRemainingSec: Float = 0f,
    val magnetCooldownSec: Float = 0f,
    val magnetRemainingSec: Float = 0f
) {
    val isOverclockActive: Boolean get() = overclockRemainingSec > 0.05f
    val isMagnetActive: Boolean get() = magnetRemainingSec > 0.05f
    val isPulseReady: Boolean get() = pulseCooldownSec <= 0.05f
    val isOverclockReady: Boolean get() = overclockCooldownSec <= 0.05f && !isOverclockActive
    val isMagnetReady: Boolean get() = magnetCooldownSec <= 0.05f && !isMagnetActive
}

data class OfflineEarningsReport(
    val elapsedSeconds: Long,
    val earnedCash: Double,
    val harvestedCarrots: Double,
    val fleetCount: Int
)

data class DailyChallengeState(
    val active: Boolean = false,
    val epochDay: Long = 0L,
    val rule: com.example.data.DailyChallengeRule = com.example.data.DailyChallengeRule.PLASMA_STORM,
    val timeRemainingSec: Float = 180f,
    val durationSec: Float = 180f,
    val goalFraction: Float = 0.50f,
    val completedToday: Boolean = false,
    val rewardClaimedThisRun: Boolean = false,
    val unlockedSkinLabel: String? = null
)

data class PlanetSpark(
    val x: Float,
    val y: Float,
    val z: Float,
    val vx: Float,
    val vy: Float,
    val vz: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    val life: Float
)

/** Real-time 3D jagged lightning bolt arcing between two points on/above the planet surface! */
data class LightningArc3D(
    val ax: Float,
    val ay: Float,
    val az: Float,
    val ar: Float,
    val bx: Float,
    val by: Float,
    val bz: Float,
    val br: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    val seed: Float,
    val life: Float = 1f
)

/** Real-time 3D expanding (or inward imploding) surface shockwave ring for special carrot & skill VFX! */
data class ShockwaveRing3D(
    val nx: Float,
    val ny: Float,
    val nz: Float,
    val surfaceR: Float,
    val maxRadius: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    val inward: Boolean = false,
    val life: Float = 1f
)

data class DamagePopup3D(
    val id: Long,
    val nx: Float,
    val ny: Float,
    val nz: Float,
    val text: String,
    val isCrit: Boolean,
    val isBoss: Boolean,
    val life: Float = 1f
)

data class BossShieldNode(
    val id: Int,
    val angleOffsetRad: Float,
    val maxHp: Double,
    val hp: Double
) {
    val alive: Boolean get() = hp > 0.01
    val hpFraction: Float get() = if (maxHp > 0.0) (hp / maxHp).toFloat().coerceIn(0f, 1f) else 0f
}

data class ActiveBossState(
    val spec: PlanetBossSpec,
    val active: Boolean = false,
    val defeated: Boolean = false,
    val hp: Double = 0.0,
    val maxHp: Double = 1.0,
    val timeRemainingSec: Float = 65f,
    val orbitAngleRad: Float = 0f,
    val shields: List<BossShieldNode> = emptyList(),
    val coreNx: Float = 0f,
    val coreNy: Float = 0f,
    val coreNz: Float = 1f,
    val hitFlash: Float = 0f,
    val shieldRegenTimer: Float = 14f
) {
    val activeShieldCount: Int get() = shields.count { it.alive }
    val isShielded: Boolean get() = activeShieldCount > 0
    val hpFraction: Float get() = if (maxHp > 0.0) (hp / maxHp).toFloat().coerceIn(0f, 1f) else 0f
}

data class TargetInspectInfo(
    val title: String,
    val tier: CarrotTier,
    val hp: Double,
    val maxHp: Double
)

data class MarketSurgeState(
    val active: Boolean = false,
    val multiplier: Double = 1.0,
    val remainingSec: Float = 0f,
    val durationSec: Float = 15f,
    val nextSurgeInSec: Float = 68f
)

/** Brief flying uprooted carrot sprite bursting skyward out of the soil when fully extracted! */
data class UprootedCarrotPop(
    val nx: Float,
    val ny: Float,
    val nz: Float,
    val surfaceR: Float,
    val tier: CarrotTier,
    val scale: Float,
    val spinSeed: Float,
    val life: Float = 1f // 1.0 -> 0.0 over ~0.38s
)

/** Interactive Golden Supply Capsule / Meteor landing on a random playable planet cell! */
data class GoldenMeteorNode(
    val id: Long,
    val nx: Float,
    val ny: Float,
    val nz: Float,
    val surfaceR: Float,
    val cellCode: String,
    val hp: Double,
    val maxHp: Double,
    val remainingSec: Float,
    val hitFlash: Float = 0f
) {
    val hpFraction: Float get() = if (maxHp > 0.0) (hp / maxHp).toFloat().coerceIn(0f, 1f) else 0f
}

/** Chain-Harvest Fever Combo State rewarding active 1-finger sweeping! */
data class ComboFeverState(
    val streakCount: Int = 0,
    val heat: Float = 0f, // 0..1 smooth gauge
    val multiplier: Double = 1.0,
    val isFever: Boolean = false
)

data class PlanetRenderSnapshot(
    val planetSpec: PlanetSpec,
    val planetGenerationId: Long,
    val clustersVersion: Long,
    val completedGridVersion: Long = 0L,
    val clusters: List<CarrotCluster>,
    val bases: List<PlanetBaseNode>,
    val rovers: List<SwarmRover>,
    val sparks: List<PlanetSpark>,
    val lightningArcs: List<LightningArc3D> = emptyList(),
    val shockwaves: List<ShockwaveRing3D> = emptyList(),
    val uprootedPops: List<UprootedCarrotPop> = emptyList(),
    val goldenMeteor: GoldenMeteorNode? = null,
    val bossState: ActiveBossState? = null,
    val activeCellIndex: Int = 0,
    val completedCellFlags: ByteArray = ByteArray(0), // 1 byte per cell (0 or -1 / 255) uploaded to tiny GPU texture
    val touchBeamX: Float? = null,
    val touchBeamY: Float? = null,
    val touchBeamZ: Float? = null,
    val touchBeamRadiusRad: Float = 0.15f,
    val hasOrbitalSatoshiRing: Boolean = false,
    val orbitalBeamX: Float? = null,
    val orbitalBeamY: Float? = null,
    val orbitalBeamZ: Float? = null,
    val surgeActive: Boolean = false,
    val feverActive: Boolean = false,
    val overclockActive: Boolean = false,
    val magnetActive: Boolean = false,
    val laserR: Float = 0.18f,
    val laserG: Float = 0.94f,
    val laserB: Float = 0.72f,
    val elapsedTime: Float = 0f
)

object PlanetWorldGenerator {

    fun generatePlanetClusters(
        spec: PlanetSpec,
        initialClearedFraction: Float,
        doctrine: ExpeditionDoctrine = ExpeditionDoctrine.STANDARD,
        dailyRule: DailyChallengeRule? = null
    ): List<CarrotCluster> {
        val rng = Random(spec.index * 9137 + (spec.geologySeed * 100f).toInt() + 1337)
        val goldenAngle = (PI * (3.0 - sqrt(5.0))).toFloat()
        // Uniform 360-degree coverage with full isotropic 2D tangent-disk jitter -> ZERO visible grid or spirals!
        // Accounts for winding rivers & rocky mountain peaks so every continent is densely carpeted shoulder-to-shoulder!
        val rawSamples = (spec.visualClusters / 0.60f).toInt().coerceIn(8_400, 44_000)
        val result = ArrayList<CarrotCluster>((spec.visualClusters * 1.15f).toInt())
        val stepRad = sqrt((4.0 * PI) / rawSamples.toDouble()).toFloat()

        val midasHpMult = if (doctrine == ExpeditionDoctrine.MIDAS && dailyRule == null) 1.35 else 1.0
        val planetIdx = spec.index
        val biomeId = spec.musicThemeId

        var clusterId = 0
        for (i in 0 until rawSamples) {
            val baseY = (1f - ((i + 0.5f) / rawSamples.toFloat()) * 2f).coerceIn(-0.9995f, 0.9995f)
            val radiusAtY = sqrt((1f - baseY * baseY).coerceAtLeast(0f))
            val theta = goldenAngle * i
            val px = cos(theta) * radiusAtY
            val py = baseY
            val pz = sin(theta) * radiusAtY

            // Build orthonormal tangent frame (tx,ty,tz) & (bx,by,bz) and apply random 2D disk jitter up to 0.78*stepRad
            // Tighter isotropic jitter keeps the carrot carpet densely packed & evenly filled without clumpy bare holes!
            val upX = if (abs(py) > 0.9f) 1f else 0f
            val upY = if (abs(py) > 0.9f) 0f else 1f
            var tx = upY * pz - 0f * py
            var ty = 0f * px - upX * pz
            var tz = upX * py - upY * px
            val tLen = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(0.0001f)
            tx /= tLen; ty /= tLen; tz /= tLen

            val bx = py * tz - pz * ty
            val by = pz * tx - px * tz
            val bz = px * ty - py * tx

            val jAngle = rng.nextFloat() * 6.2831853f
            val jRadius = sqrt(rng.nextFloat()) * stepRad * 0.76f
            val jx = cos(jAngle) * jRadius
            val jy = sin(jAngle) * jRadius

            val rx = px + tx * jx + bx * jy
            val ry = py + ty * jx + by * jy
            val rz = pz + tz * jx + bz * jy
            val len = sqrt(rx * rx + ry * ry + rz * rz).coerceAtLeast(0.0001f)
            val nx = rx / len
            val ny = ry / len
            val nz = rz / len

            if (PlanetTopography.isOcean(nx, ny, nz, spec)) continue
            if (PlanetTopography.isRockyPeak(nx, ny, nz, spec)) continue

            val surfR = PlanetTopography.surfaceRadius(nx, ny, nz, spec)
            val roll = rng.nextFloat()

            val anomaly = spec.anomaly
            val adjustedRoll = if (anomaly == com.example.data.PlanetAnomaly.EXOTIC_BLOOM) {
                (roll * 0.68f).coerceIn(0f, 0.999f)
            } else roll

            // Distinct per-planet biome carrot flora + strict progressive rarity unlock per planet!
            val tier = when (dailyRule) {
                DailyChallengeRule.PLASMA_STORM -> when {
                    roll < 0.34f -> CarrotTier.VOID
                    else -> CarrotTier.PLASMA
                }
                DailyChallengeRule.CRYO_FREEZE -> when {
                    roll < 0.14f -> CarrotTier.ROYAL_GOLD
                    else -> CarrotTier.CRYO
                }
                DailyChallengeRule.GOLD_RUSH -> when {
                    roll < 0.12f -> CarrotTier.ROYAL_GOLD
                    roll < 0.36f -> CarrotTier.SOLAR_RING
                    roll < 0.62f -> CarrotTier.TWIN
                    else -> CarrotTier.CLASSIC
                }
                else -> {
                    if (anomaly == com.example.data.PlanetAnomaly.MAGNETIC_STORM &&
                        planetIdx >= CarrotTier.LIGHTNING.minPlanetIndex &&
                        roll < 0.20f
                    ) {
                        CarrotTier.LIGHTNING
                    } else {
                        pickBiomeCarrotTier(planetIdx, biomeId, adjustedRoll, doctrine)
                    }
                }
            }
            val maxHp = (spec.baseCarrotHp * tier.hpMultiplier * midasHpMult * anomaly.carrotHpMult).toFloat().coerceAtLeast(1f)
            val scale = tier.baseScale * (0.90f + rng.nextFloat() * 0.20f)
            val cellIdx = PlanetTopography.gridCellIndex(nx, ny, nz, spec.lonSectors, spec.latBands)

            result.add(
                CarrotCluster(
                    id = clusterId++,
                    cellIndex = cellIdx,
                    nx = nx,
                    ny = ny,
                    nz = nz,
                    surfaceR = surfR,
                    scale = scale,
                    yaw = rng.nextFloat() * 6.28318f,
                    tier = tier,
                    maxHp = maxHp,
                    hp = maxHp,
                    alive = true
                )
            )
        }

        // Restore saved progress cleanly cell-by-cell so completed grid cells stay crisp!
        val clampedFrac = initialClearedFraction.coerceIn(0f, 1f)
        if (clampedFrac > 0.001f && result.isNotEmpty()) {
            val toClear = (result.size * clampedFrac).toInt().coerceIn(0, result.size)
            val sortedByCell = result.indices.sortedBy { result[it].cellIndex * 100_000 + it }
            for (k in 0 until toClear) {
                result[sortedByCell[k]].alive = false
                result[sortedByCell[k]].hp = 0f
            }
        }

        return result
    }

    /**
     * Gives every planet #1..#9 (and rotating #10+) its own distinct carrot flora while strictly
     * enforcing progressive species unlocks (`planetIdx >= tier.minPlanetIndex`).
     */
    private fun pickBiomeCarrotTier(
        planetIdx: Int,
        biomeId: Int,
        roll: Float,
        doctrine: ExpeditionDoctrine
    ): CarrotTier {
        // Optional doctrine bias (only shifts into tiers already unlocked for this planet!)
        if (doctrine == ExpeditionDoctrine.CRYO && planetIdx >= CarrotTier.CRYO.minPlanetIndex && roll < 0.22f) {
            return CarrotTier.CRYO
        }
        if (doctrine == ExpeditionDoctrine.MIDAS) {
            if (planetIdx >= CarrotTier.ROYAL_GOLD.minPlanetIndex && roll < 0.045f) return CarrotTier.ROYAL_GOLD
            if (planetIdx >= CarrotTier.SOLAR_RING.minPlanetIndex && roll < 0.11f) return CarrotTier.SOLAR_RING
        }

        val candidate = when (planetIdx) {
            0 -> when { // Planet #1: Classic + Twin shoots (clean, punchy start!)
                roll < 0.18f -> CarrotTier.TWIN
                else -> CarrotTier.CLASSIC
            }
            1 -> when { // Planet #2: Unlocks Lightning + Cryo!
                roll < 0.08f -> CarrotTier.LIGHTNING
                roll < 0.24f -> CarrotTier.CRYO
                roll < 0.46f -> CarrotTier.TWIN
                else -> CarrotTier.CLASSIC
            }
            2 -> when { // Planet #3: Unlocks Magma + Plasma!
                roll < 0.09f -> CarrotTier.MAGMA
                roll < 0.18f -> CarrotTier.PLASMA
                roll < 0.27f -> CarrotTier.LIGHTNING
                roll < 0.48f -> CarrotTier.CRYO
                roll < 0.68f -> CarrotTier.TWIN
                else -> CarrotTier.CLASSIC
            }
            3 -> when { // Planet #4: Unlocks Bio-Spore + Void!
                roll < 0.09f -> CarrotTier.BIO_SPORE
                roll < 0.19f -> CarrotTier.VOID
                roll < 0.31f -> CarrotTier.MAGMA
                roll < 0.48f -> CarrotTier.PLASMA
                roll < 0.58f -> CarrotTier.LIGHTNING
                roll < 0.70f -> CarrotTier.CRYO
                roll < 0.82f -> CarrotTier.TWIN
                else -> CarrotTier.CLASSIC
            }
            4 -> when { // Planet #5: Unlocks Prism + Solar Ring!
                roll < 0.07f -> CarrotTier.PRISM
                roll < 0.15f -> CarrotTier.SOLAR_RING
                roll < 0.26f -> CarrotTier.BIO_SPORE
                roll < 0.39f -> CarrotTier.VOID
                roll < 0.51f -> CarrotTier.MAGMA
                roll < 0.64f -> CarrotTier.PLASMA
                roll < 0.74f -> CarrotTier.LIGHTNING
                roll < 0.83f -> CarrotTier.CRYO
                roll < 0.91f -> CarrotTier.TWIN
                else -> CarrotTier.CLASSIC
            }
            5 -> when { // Planet #6: Unlocks Royal Gold!
                roll < 0.055f -> CarrotTier.ROYAL_GOLD
                roll < 0.13f -> CarrotTier.PRISM
                roll < 0.23f -> CarrotTier.SOLAR_RING
                roll < 0.34f -> CarrotTier.BIO_SPORE
                roll < 0.46f -> CarrotTier.VOID
                roll < 0.57f -> CarrotTier.MAGMA
                roll < 0.69f -> CarrotTier.PLASMA
                roll < 0.78f -> CarrotTier.LIGHTNING
                roll < 0.86f -> CarrotTier.CRYO
                roll < 0.93f -> CarrotTier.TWIN
                else -> CarrotTier.CLASSIC
            }
            6 -> when { // Planet #7: Dense high-tier cosmic storms
                roll < 0.065f -> CarrotTier.ROYAL_GOLD
                roll < 0.15f -> CarrotTier.PRISM
                roll < 0.25f -> CarrotTier.SOLAR_RING
                roll < 0.37f -> CarrotTier.BIO_SPORE
                roll < 0.50f -> CarrotTier.VOID
                roll < 0.62f -> CarrotTier.MAGMA
                roll < 0.74f -> CarrotTier.PLASMA
                roll < 0.82f -> CarrotTier.LIGHTNING
                roll < 0.89f -> CarrotTier.CRYO
                roll < 0.95f -> CarrotTier.TWIN
                else -> CarrotTier.CLASSIC
            }
            7 -> when { // Planet #8: Unlocks Supernova!
                roll < 0.045f -> CarrotTier.SUPERNOVA
                roll < 0.11f -> CarrotTier.ROYAL_GOLD
                roll < 0.20f -> CarrotTier.PRISM
                roll < 0.31f -> CarrotTier.SOLAR_RING
                roll < 0.42f -> CarrotTier.BIO_SPORE
                roll < 0.54f -> CarrotTier.VOID
                roll < 0.66f -> CarrotTier.MAGMA
                roll < 0.77f -> CarrotTier.PLASMA
                roll < 0.85f -> CarrotTier.LIGHTNING
                roll < 0.92f -> CarrotTier.CRYO
                else -> CarrotTier.TWIN
            }
            else -> when (biomeId % 9) { // Deep Sectors P#9+: Full exotic rotations with Supernova!
                2, 7 -> when {
                    roll < 0.06f -> CarrotTier.SUPERNOVA
                    roll < 0.13f -> CarrotTier.ROYAL_GOLD
                    roll < 0.23f -> CarrotTier.PRISM
                    roll < 0.34f -> CarrotTier.SOLAR_RING
                    roll < 0.47f -> CarrotTier.BIO_SPORE
                    roll < 0.60f -> CarrotTier.VOID
                    roll < 0.73f -> CarrotTier.PLASMA
                    roll < 0.86f -> CarrotTier.CRYO
                    else -> CarrotTier.LIGHTNING
                }
                1, 3, 8 -> when {
                    roll < 0.07f -> CarrotTier.SUPERNOVA
                    roll < 0.15f -> CarrotTier.ROYAL_GOLD
                    roll < 0.26f -> CarrotTier.PRISM
                    roll < 0.40f -> CarrotTier.SOLAR_RING
                    roll < 0.56f -> CarrotTier.MAGMA
                    roll < 0.70f -> CarrotTier.VOID
                    roll < 0.84f -> CarrotTier.PLASMA
                    else -> CarrotTier.LIGHTNING
                }
                4, 6 -> when {
                    roll < 0.065f -> CarrotTier.SUPERNOVA
                    roll < 0.14f -> CarrotTier.ROYAL_GOLD
                    roll < 0.26f -> CarrotTier.PRISM
                    roll < 0.38f -> CarrotTier.BIO_SPORE
                    roll < 0.54f -> CarrotTier.VOID
                    roll < 0.70f -> CarrotTier.PLASMA
                    roll < 0.85f -> CarrotTier.MAGMA
                    else -> CarrotTier.CRYO
                }
                else -> when {
                    roll < 0.06f -> CarrotTier.SUPERNOVA
                    roll < 0.13f -> CarrotTier.ROYAL_GOLD
                    roll < 0.22f -> CarrotTier.PRISM
                    roll < 0.33f -> CarrotTier.SOLAR_RING
                    roll < 0.45f -> CarrotTier.BIO_SPORE
                    roll < 0.57f -> CarrotTier.MAGMA
                    roll < 0.69f -> CarrotTier.VOID
                    roll < 0.80f -> CarrotTier.PLASMA
                    roll < 0.90f -> CarrotTier.LIGHTNING
                    else -> CarrotTier.CRYO
                }
            }
        }
        return if (planetIdx >= candidate.minPlanetIndex) candidate else CarrotTier.CLASSIC
    }

    fun generateBases(count: Int, spec: PlanetSpec): List<PlanetBaseNode> {
        val visibleCount = count.coerceIn(0, 28)
        if (visibleCount <= 0) return emptyList()
        return List(visibleCount) { idx ->
            val (nx, ny, nz) = baseNormalForIndex(idx, spec)
            val r = PlanetTopography.surfaceRadius(nx, ny, nz, spec)
            PlanetBaseNode(id = idx, nx = nx, ny = ny, nz = nz, surfaceR = r)
        }
    }

    fun baseNormalForIndex(idx: Int, spec: PlanetSpec): Triple<Float, Float, Float> {
        val goldenAngle = 2.3999632f
        for (attempt in 0 until 24) {
            val k = idx + attempt * 7
            val t = ((k % 36).toFloat() + 0.5f) / 36f
            val y = if (idx == 0 && attempt == 0) -0.22f else 1f - 2f * t
            val r = sqrt((1f - y * y).coerceAtLeast(0.02f))
            val theta = if (idx == 0 && attempt == 0) 0.52f else k * goldenAngle + spec.geologySeed * 0.7f
            val x = cos(theta) * r
            val z = sin(theta) * r
            val l = sqrt(x * x + y * y + z * z).coerceAtLeast(0.0001f)
            val nx = x / l; val ny = y / l; val nz = z / l
            if (!PlanetTopography.isOcean(nx, ny, nz, spec)) {
                return Triple(nx, ny, nz)
            }
        }
        return Triple(0f, 0f, 1f)
    }

    fun syncRovers(
        existing: List<SwarmRover>,
        desiredScouts: Int,
        desiredDrillers: Int,
        desiredDrones: Int,
        bases: List<PlanetBaseNode>,
        spec: PlanetSpec
    ): List<SwarmRover> {
        val targetScouts = desiredScouts.coerceIn(0, 34)
        val targetDrillers = desiredDrillers.coerceIn(0, 16)
        val targetDrones = desiredDrones.coerceIn(0, 14)

        val curScouts = existing.count { it.roverClass == RoverClass.SCOUT }
        val curDrillers = existing.count { it.roverClass == RoverClass.DRILLER }
        val curDrones = existing.count { it.roverClass == RoverClass.AERIAL_DRONE }
        if (curScouts == targetScouts && curDrillers == targetDrillers && curDrones == targetDrones) {
            return existing
        }

        val next = ArrayList<SwarmRover>(targetScouts + targetDrillers + targetDrones)
        fun syncClass(rClass: RoverClass, targetCount: Int, idBase: Int) {
            val kept = existing.filter { it.roverClass == rClass }.take(targetCount)
            next.addAll(kept)
            for (i in kept.size until targetCount) {
                val (hx, hy, hz) = if (bases.isNotEmpty()) {
                    val home = bases[(idBase + i) % bases.size]
                    Triple(home.nx, home.ny, home.nz)
                } else {
                    baseNormalForIndex(idBase + i, spec)
                }
                val spread = if (rClass == RoverClass.AERIAL_DRONE) 0.24f else 0.14f
                val jx = hx + (Random.nextFloat() - 0.5f) * spread
                val jy = hy + (Random.nextFloat() - 0.5f) * spread
                val jz = hz + (Random.nextFloat() - 0.5f) * spread
                val l = sqrt(jx * jx + jy * jy + jz * jz).coerceAtLeast(0.0001f)
                val nx = jx / l; val ny = jy / l; val nz = jz / l
                next.add(
                    SwarmRover(
                        id = idBase + i,
                        nx = nx, ny = ny, nz = nz,
                        surfaceR = PlanetTopography.surfaceRadius(nx, ny, nz, spec),
                        roverClass = rClass
                    )
                )
            }
        }
        syncClass(RoverClass.SCOUT, targetScouts, 0)
        syncClass(RoverClass.DRILLER, targetDrillers, 100)
        syncClass(RoverClass.AERIAL_DRONE, targetDrones, 200)
        return next
    }

    fun stepOnSphereInto(
        out: FloatArray,
        ax: Float, ay: Float, az: Float,
        tx: Float, ty: Float, tz: Float,
        maxStepRad: Float
    ) {
        val dot = (ax * tx + ay * ty + az * tz).coerceIn(-1f, 1f)
        val angle = acos(dot)
        if (angle <= maxStepRad || angle < 0.001f) {
            out[0] = tx; out[1] = ty; out[2] = tz
            return
        }
        val t = (maxStepRad / angle).coerceIn(0f, 1f)
        val x = ax + (tx - ax) * t
        val y = ay + (ty - ay) * t
        val z = az + (tz - az) * t
        val len = sqrt(x * x + y * y + z * z).coerceAtLeast(0.0001f)
        out[0] = x / len; out[1] = y / len; out[2] = z / len
    }

    fun carrotCashValue(
        save: PlayerSave,
        planet: PlanetSpec,
        relicBonusSum: Double,
        surgeMult: Double
    ): Double {
        val valLvl = save.upgradeLevel(GameCatalog.UP_VALUE)
        val baseLvl = save.upgradeLevel(GameCatalog.UP_BASES)
        return planet.baseCarrotValue *
            GameCatalog.valueMultiplier(valLvl) *
            GameCatalog.baseSynergyMultiplier(baseLvl) *
            GameCatalog.totalPrestigeMultiplier(save) *
            (1.0 + relicBonusSum) *
            surgeMult
    }

    fun createActiveBoss(bossSpec: PlanetBossSpec): ActiveBossState {
        val shields = List(3) { i ->
            BossShieldNode(
                id = i,
                angleOffsetRad = i * (2.0 * PI / 3.0).toFloat(),
                maxHp = bossSpec.shieldNodeHp,
                hp = bossSpec.shieldNodeHp
            )
        }
        return ActiveBossState(
            spec = bossSpec,
            active = true,
            defeated = false,
            hp = bossSpec.maxHp,
            maxHp = bossSpec.maxHp,
            timeRemainingSec = bossSpec.timeLimitSec,
            orbitAngleRad = 0f,
            shields = shields,
            coreNx = 0f,
            coreNy = 0.15f,
            coreNz = 0.988f
        )
    }

    fun bossShieldNormalInto(out: FloatArray, boss: ActiveBossState, shield: BossShieldNode) {
        val nx = boss.coreNx; val ny = boss.coreNy; val nz = boss.coreNz
        val refX = if (abs(ny) < 0.9f) 0f else 1f
        val refY = if (abs(ny) < 0.9f) 1f else 0f
        var tx = refY * nz
        var ty = -refX * nz
        var tz = refX * ny - refY * nx
        val tl = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(0.0001f)
        tx /= tl; ty /= tl; tz /= tl
        val bx = ny * tz - nz * ty
        val by = nz * tx - nx * tz
        val bz = nx * ty - ny * tx

        val ang = boss.orbitAngleRad * 2.1f + shield.angleOffsetRad
        val spread = 0.34f
        val x = nx + (tx * cos(ang) + bx * sin(ang)) * spread
        val y = ny + (ty * cos(ang) + by * sin(ang)) * spread
        val z = nz + (tz * cos(ang) + bz * sin(ang)) * spread
        val l = sqrt(x * x + y * y + z * z).coerceAtLeast(0.0001f)
        out[0] = x / l; out[1] = y / l; out[2] = z / l
    }
}
