package com.example.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import kotlin.math.floor
import kotlin.math.pow

@IgnoreExtraProperties
data class PlayerSave(
    val userId: String = "",
    val displayName: String = "Coltivatore",
    val cash: Double = 10.0,
    val lifetimeEarnings: Double = 10.0,
    val totalEarningsAllTime: Double = 10.0,
    val storedCarrots: Double = 0.0,        // Carrots cleared on current planet
    val storedCrystalRoots: Double = 0.0,   // Total planets 100% conquered all-time
    val storedBitShards: Double = 0.0,      // Total Bit-Shards unearthed
    val totalHarvested: Double = 0.0,       // All-time total carrots harvested
    val quantumCores: Long = 0L,            // Spendable Prestige Points
    val hardForkCount: Long = 0L,           // Prestige count
    val currentBiomeTier: Long = 0L,        // 0..3 visual tier
    val bestCombo: Long = 0L,               // Bosses defeated all-time
    val discoveredRelicsCount: Long = 0L,
    val autoSellEnabled: Boolean = true,
    val upgrades: Map<String, Long> = emptyMap(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun upgradeLevel(id: String): Int = when (id) {
        GameCatalog.UP_SKILL_PULSE,
        GameCatalog.UP_SKILL_OVERCLOCK,
        GameCatalog.UP_SKILL_MAGNET -> GameCatalog.skillUpgradeLevel(this, id)
        else -> (upgrades[id] ?: 0L).toInt().coerceAtLeast(0)
    }
    fun upgradeLong(id: String): Long = (upgrades[id] ?: 0L).coerceAtLeast(0L)
}

@IgnoreExtraProperties
data class DiscoveredRelic(
    val id: String = "",
    val relicKey: String = "",
    val title: String = "",
    val rarity: String = "RARO",
    val bonusLabel: String = "",
    val bonusMultiplier: Double = 0.08,
    val foundEpoch: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

enum class BuyQuantity(val label: String) {
    X1("x1"),
    X5("x5"),
    X10("x10"),
    MAX("Max")
}

enum class UpgradeGroup(val label: String) {
    ATTACK("Attacco"),
    AUTOMATION("Rover Auto"),
    ECONOMY("Economia"),
    SKILLS("Abilità")
}

/** Roguelite Run-Defining Doctrines chosen upon Prestige to make every epoch play uniquely! */
enum class ExpeditionDoctrine(
    val id: Int,
    val title: String,
    val badge: String,
    val pros: String,
    val cons: String,
    val accentHex: Long
) {
    STANDARD(
        id = 0,
        title = "Protocollo Bilanciato",
        badge = "STANDARD",
        pros = "Equilibrio classico tra Laser Orbitale, Rover e Resa.",
        cons = "Nessun modificatore estremo.",
        accentHex = 0xFF33E6FF
    ),
    SWARM(
        id = 1,
        title = "Dottrina dello Sciame",
        badge = "AUTOMAZIONE",
        pros = "Rover, Trivelle e Droni +100% velocità e +55% danno.",
        cons = "Il Laser manuale infligge -20% danno.",
        accentHex = 0xFF2CE68B
    ),
    CRYO(
        id = 2,
        title = "Dottrina Criogenica",
        badge = "REAZIONI A CATENA",
        pros = "3x Carote Gelo & Plasma, raggio gelo +60%, fragilità +100%.",
        cons = "Carote Classiche valgono -15%.",
        accentHex = 0xFF38E8FF
    ),
    MIDAS(
        id = 3,
        title = "Dottrina di Mida",
        badge = "ALTO RISCHIO",
        pros = "+140% valore crediti, +25% Critico, Capsule Dorate 2x più frequenti.",
        cons = "Tutte le carote hanno +35% HP.",
        accentHex = 0xFFFFD147
    );

    companion object {
        fun fromId(id: Int): ExpeditionDoctrine = entries.firstOrNull { it.id == id } ?: STANDARD
        val selectableDoctrines: List<ExpeditionDoctrine> = listOf(SWARM, CRYO, MIDAS)
    }
}

/** 3 Active Rechargeable Tactical Abilities (start locked at L0, upgradeable L1..L20)! */
enum class ActiveSkillType(
    val upgradeId: String,
    val shortLabel: String,
    val title: String,
    val description: String,
    val cooldownSec: Float,
    val durationSec: Float,
    val accentHex: Long
) {
    ORBITAL_PULSE(
        upgradeId = "up_skill_pulse",
        shortLabel = "Impulso",
        title = "Impulso Orbitale",
        description = "Onda d'urto nella cella attiva: colpisce gruppi crescenti di carote e scudi Boss con danni scalabili.",
        cooldownSec = 42f,
        durationSec = 0f,
        accentHex = 0xFF33E6FF
    ),
    SWARM_OVERCLOCK(
        upgradeId = "up_skill_overclock",
        shortLabel = "Overclock",
        title = "Overclock Sciame",
        description = "Accelera velocità e potenza di Rover, Trivelle e Droni per una durata crescente col livello.",
        cooldownSec = 48f,
        durationSec = 6f,
        accentHex = 0xFF2CE68B
    ),
    SOLAR_MAGNET(
        upgradeId = "up_skill_magnet",
        shortLabel = "Magnete",
        title = "Magnete Solare",
        description = "Espande il raggio laser, moltiplica i crediti e attira Capsule Dorate dall'orbita.",
        cooldownSec = 44f,
        durationSec = 7f,
        accentHex = 0xFFFFD147
    )
}

/** 5 Unlockable 3D Orbital Laser Beam Skins! */
enum class LaserSkin(
    val id: Int,
    val label: String,
    val unlockHint: String,
    val r: Float,
    val g: Float,
    val b: Float,
    val accentHex: Long
) {
    EMERALD(0, "Smeraldo Bio", "Sbloccata all'avvio", 0.18f, 0.94f, 0.72f, 0xFF2CE68B),
    PLASMA_VIOLET(1, "Plasma Viola", "1 Sfida Giornaliera o Prestigio #1", 0.86f, 0.28f, 1.00f, 0xFFDC48FF),
    SOLAR_GOLD(2, "Oro Solare", "2 Sfide Giornaliere o 3 Pianeti", 1.00f, 0.82f, 0.18f, 0xFFFFD12E),
    CRYO_CYAN(3, "Crio Ciano", "3 Sfide Giornaliere o 1 Boss sconfitto", 0.24f, 0.92f, 1.00f, 0xFF3DEBFF),
    HYPERION_CRIMSON(4, "Cremisi Hyperion", "Completa la Campagna (P#9) o 4 Sfide", 1.00f, 0.26f, 0.42f, 0xFFFF426B);

    companion object {
        fun fromId(id: Int): LaserSkin = entries.firstOrNull { it.id == id } ?: EMERALD
    }
}

/** Daily Planet Challenge Modifiers rotating deterministically every 24h! */
enum class DailyChallengeRule(
    val title: String,
    val badge: String,
    val description: String,
    val accentHex: Long
) {
    PLASMA_STORM(
        title = "Tempesta di Plasma",
        badge = "SOLO PLASMA & VUOTO",
        description = "Solo carote Plasma e Vuoto sul pianeta: scatena esplosioni a catena e vortici continui!",
        accentHex = 0xFFDC48FF
    ),
    CRYO_FREEZE(
        title = "Glaciazione Totale",
        badge = "SOLO GELO & REALI",
        description = "Superficie coperta di Carote Gelo e Reali d'Oro: congela intere regioni in un colpo!",
        accentHex = 0xFF3DEBFF
    ),
    GOLD_RUSH(
        title = "Corsa all'Oro",
        badge = "5x SOLARI & 3x CREDITI",
        description = "Pioggia di Carote Solari e Reali con crediti triplicati per 3 minuti!",
        accentHex = 0xFFFFD12E
    ),
    SWARM_TURBO(
        title = "Sciame Turbo",
        badge = "ROVER 3x VELOCITÀ",
        description = "Tutta la tua flotta di Rover, Trivelle e Droni opera a velocità tripla!",
        accentHex = 0xFF2CE68B
    ),
    PRECISION_CRIT(
        title = "Raggio Chirurgico",
        badge = "CRITICO 5x • ALTA PRECISIONE",
        description = "Raggio laser compatto ma probabilità critica altissima e danni critici 5x!",
        accentHex = 0xFFFF5A36
    )
}

data class PlanetUpgradeSpec(
    val id: String,
    val group: UpgradeGroup,
    val shortTitle: String,
    val title: String,
    val description: String,
    val baseCost: Double,
    val costGrowth: Double,
    val maxLevel: Int,
    val effectFormatter: (Int) -> String
)

data class PlanetBossSpec(
    val name: String,
    val subtitle: String,
    val maxHp: Double,
    val shieldNodeHp: Double,
    val timeLimitSec: Float,
    val rewardCashBonus: Double,
    val rewardPrestigeBonus: Long,
    val coreColor: FloatArray,
    val shieldColor: FloatArray
)

/** Procedural orbital ring (optional) that makes a world instantly recognisable. */
data class PlanetRingSpec(
    val tiltDeg: Float,
    val tiltAxisZ: Float,
    val innerR: Float,
    val outerR: Float,
    val colorA: FloatArray,
    val colorB: FloatArray
)

data class PlanetSpec(
    val index: Int,
    val name: String,
    val subtitle: String,
    val planetRadiusScale: Float,   // Grows smoothly per planet level! (0.88f -> 1.50f)
    val lonSectors: Int,            // Longitudinal slices ("Spicchi"): 6 -> 12
    val latBands: Int,              // Latitudinal equal-area bands ("Fasce"): 3 -> 6
    val totalCarrots: Double,
    val visualClusters: Int,        // Scales up with planet size: 2,400 -> 6,200!
    val baseCarrotHp: Double,
    val baseCarrotValue: Double,
    val prestigePerPercent: Long,
    val fullClearBonus: Long,
    val oceanLevel: Float,
    val landLowColor: FloatArray,
    val landHighColor: FloatArray,
    val oceanDeepColor: FloatArray,
    val oceanShallowColor: FloatArray,
    val veinColor: FloatArray,
    val atmosphereColor: FloatArray,
    val geologySeed: Float,
    val musicThemeId: Int,
    val boss: PlanetBossSpec? = null,
    val ring: PlanetRingSpec? = null,
    val atmosphereScale: Float = 1.13f,
    val anomaly: PlanetAnomaly = PlanetAnomaly.LOW_GRAVITY
) {
    val planetNumber: Int get() = index + 1
    val totalGridCells: Int get() = lonSectors * latBands
    val hasBoss: Boolean get() = boss != null
}

data class PrestigeTalentSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val baseCoreCost: Long,
    val costMultiplier: Double,
    val maxLevel: Int,
    val effectFormatter: (Int) -> String
)

data class PrestigeMilestoneSpec(
    val requiredPrestige: Long,
    val title: String,
    val badge: String,
    val description: String,
    val isUniqueWorldUnlock: Boolean = false
)

data class RelicSpec(
    val key: String,
    val title: String,
    val rarity: String,
    val bonusLabel: String,
    val bonusMultiplier: Double,
    val flavor: String
)

object GameCatalog {
    // 10 Core Upgrades + 3 Active Skill Upgrades (skills packed in KEY_LOADOUT_PACK -> total Firestore map keys <= 28 <= 30!)
    const val UP_DAMAGE = "up_blade"
    const val UP_CRIT = "up_crit"
    const val UP_RADIUS = "up_radius"
    const val UP_WORKERS = "up_workers"
    const val UP_DRILL_ROVERS = "up_drills"
    const val UP_DRONE_ROVERS = "up_drones"
    const val UP_SPEED = "up_speed"
    const val UP_BASES = "up_bases"
    const val UP_VALUE = "up_value"
    const val UP_SECTOR_BONUS = "up_sector_bonus"

    // Virtual IDs for the 3 upgradeable Active Skills (stored bit-packed inside KEY_LOADOUT_PACK!)
    const val UP_SKILL_PULSE = "up_skill_pulse"
    const val UP_SKILL_OVERCLOCK = "up_skill_overclock"
    const val UP_SKILL_MAGNET = "up_skill_magnet"

    // Persistent Planet & Progression Keys
    const val KEY_PLANET_INDEX = "planet_index"
    const val KEY_MAX_PLANET_INDEX = "max_planet_index"
    const val KEY_MAX_PLANET_TENTHS = "max_planet_tenths"
    const val KEY_TOTAL_PRESTIGE_PTS = "total_prestige_pts"
    const val KEY_DAILY_DONE_DAY = "daily_day"

    // Packed 64-bit loadout & skill levels key (keeps total map keys <= 28 <= 30 Firestore limit!):
    // bits 0..3: doctrine | 4..7: laserSkin | 8..15: skinMask | 16..23: pulseLvl | 24..31: overclockLvl | 32..39: magnetLvl
    const val KEY_LOADOUT_PACK = "loadout_pack"
    // Legacy keys read as fallback for pre-existing saves and dropped on write
    const val KEY_DOCTRINE = "run_doctrine"
    const val KEY_LASER_SKIN = "laser_skin"
    const val KEY_SKIN_UNLOCKS = "skin_mask"

    // 4 Permanent Prestige Talents
    const val PT_QUANTUM_YIELD = "pt_quantum_yield"
    const val PT_SWARM_DRIVE = "pt_swarm_drive"
    const val PT_MARKET_SURGE = "pt_market_surge"
    const val PT_HYPER_START = "pt_hyper_start"

    // Permanent Carrot Codex Discovery Keys:
    // Ordinals 0..7 use codex_0..codex_7; ordinals 8..11 are bit-packed (16-bit each) into KEY_CODEX_EXT
    // so Firestore's upgrades.size() <= 30 limit is never exceeded.
    const val KEY_CODEX_EXT = "codex_ext"

    fun codexKeyForOrdinal(ordinal: Int): String = "codex_$ordinal"

    fun codexCount(save: PlayerSave, ordinal: Int): Long {
        if (ordinal < 8) return save.upgradeLong(codexKeyForOrdinal(ordinal))
        val slot = ordinal - 8
        if (slot !in 0..3) return 0L
        val packed = save.upgradeLong(KEY_CODEX_EXT)
        return (packed ushr (slot * 16)) and 0xFFFFL
    }

    fun addCodexCount(upgrades: MutableMap<String, Long>, ordinal: Int, delta: Long) {
        if (delta <= 0L) return
        if (ordinal < 8) {
            val key = codexKeyForOrdinal(ordinal)
            upgrades[key] = (upgrades[key] ?: 0L) + delta
            return
        }
        val slot = ordinal - 8
        if (slot !in 0..3) return
        val shift = slot * 16
        val mask = 0xFFFFL shl shift
        val packed = upgrades[KEY_CODEX_EXT] ?: 0L
        val cur = (packed ushr shift) and 0xFFFFL
        val next = (cur + delta).coerceAtMost(0xFFFFL)
        upgrades[KEY_CODEX_EXT] = (packed and mask.inv()) or (next shl shift)
    }

    val permanentKeys: Set<String> = setOf(
        KEY_MAX_PLANET_INDEX,
        KEY_MAX_PLANET_TENTHS,
        KEY_TOTAL_PRESTIGE_PTS,
        KEY_LOADOUT_PACK,
        KEY_DAILY_DONE_DAY,
        PT_QUANTUM_YIELD,
        PT_SWARM_DRIVE,
        PT_MARKET_SURGE,
        PT_HYPER_START,
        "codex_0", "codex_1", "codex_2", "codex_3", "codex_4", "codex_5", "codex_6", "codex_7",
        KEY_CODEX_EXT,
        EvolutionCatalog.KEY_EVO_B,
        EvolutionCatalog.KEY_EVO_P
    )

    val coreUpgrades: List<PlanetUpgradeSpec> = listOf(
        // SECTION 1: ATTACCO (Laser, Critico, Raggio)
        PlanetUpgradeSpec(
            id = UP_DAMAGE,
            group = UpgradeGroup.ATTACK,
            shortTitle = "Danno",
            title = "Danno Laser",
            description = "Aumenta il danno del raggio orbitale e dei rover su carote e Boss.",
            baseCost = 10.0,
            costGrowth = 1.42,
            maxLevel = 500,
            effectFormatter = { lvl -> "${NumberFormatter.formatCompact(laserDamage(lvl), 1)} DMG" }
        ),
        PlanetUpgradeSpec(
            id = UP_CRIT,
            group = UpgradeGroup.ATTACK,
            shortTitle = "Critico",
            title = "Colpo Critico",
            description = "Probabilità e moltiplicatore di danni critici su carote dure e Boss.",
            baseCost = 32.0,
            costGrowth = 1.50,
            maxLevel = 60,
            effectFormatter = { lvl -> "${(critChance(lvl) * 100).toInt()}% • x${String.format(java.util.Locale.US, "%.1f", critMultiplier(lvl))}" }
        ),
        PlanetUpgradeSpec(
            id = UP_RADIUS,
            group = UpgradeGroup.ATTACK,
            shortTitle = "Larghezza",
            title = "Larghezza Raggio",
            description = "Allarga il diametro del raggio laser e il cono di raccolta sul pianeta.",
            baseCost = 16.0,
            costGrowth = 1.48,
            maxLevel = 45,
            effectFormatter = { lvl -> "Ø ${String.format(java.util.Locale.US, "%.1f", harvestRadiusRadians(lvl) / 0.058f)}x" }
        ),

        // SECTION 2: ROVER AUTO (Scout, Trivelle, Droni Aerei, Propulsione, Avamposti 3D)
        PlanetUpgradeSpec(
            id = UP_WORKERS,
            group = UpgradeGroup.AUTOMATION,
            shortTitle = "Scout",
            title = "Rover Scout",
            description = "Sblocca agili rover terrestri che raccolgono carote autonomamente su tutto il globo.",
            baseCost = 28.0,
            costGrowth = 1.36,
            maxLevel = 500,
            effectFormatter = { lvl -> if (lvl == 0) "Sblocca • 0 scout" else "$lvl scout" }
        ),
        PlanetUpgradeSpec(
            id = UP_DRILL_ROVERS,
            group = UpgradeGroup.AUTOMATION,
            shortTitle = "Trivelle",
            title = "Rover Trivella",
            description = "Mezzi corazzati con trivella dorata: 3x danni su carote rare/corazzate e 2.5x sui Boss!",
            baseCost = 95.0,
            costGrowth = 1.45,
            maxLevel = 250,
            effectFormatter = { lvl -> if (lvl == 0) "Sblocca • 3x Rare" else "$lvl trivelle • 3x" }
        ),
        PlanetUpgradeSpec(
            id = UP_DRONE_ROVERS,
            group = UpgradeGroup.AUTOMATION,
            shortTitle = "Droni",
            title = "Droni Aerei",
            description = "Sorvolano mari e lava a 1.65x velocità raccogliendo fino a 4 carote ad area per impulso!",
            baseCost = 210.0,
            costGrowth = 1.52,
            maxLevel = 180,
            effectFormatter = { lvl -> if (lvl == 0) "Sblocca • AoE ×4" else "$lvl droni • ×4" }
        ),
        PlanetUpgradeSpec(
            id = UP_SPEED,
            group = UpgradeGroup.AUTOMATION,
            shortTitle = "Velocità",
            title = "Propulsione",
            description = "Velocità di movimento e cadenza di raccolta automatica di tutta la flotta.",
            baseCost = 42.0,
            costGrowth = 1.46,
            maxLevel = 250,
            effectFormatter = { lvl -> NumberFormatter.formatMultiplier(workerSpeedMultiplier(lvl)) }
        ),
        PlanetUpgradeSpec(
            id = UP_BASES,
            group = UpgradeGroup.AUTOMATION,
            shortTitle = "Basi 3D",
            title = "Avamposti 3D",
            description = "Costruisce basi sul pianeta: +1 rover scout bonus e +15% efficienza globale.",
            baseCost = 150.0,
            costGrowth = 1.66,
            maxLevel = 80,
            effectFormatter = { lvl -> if (lvl == 0) "Sblocca • +1 scout" else "$lvl basi • ${NumberFormatter.formatMultiplier(baseSynergyMultiplier(lvl))}" }
        ),

        // SECTION 3: ECONOMIA (Valore & Bonus Spicchio)
        PlanetUpgradeSpec(
            id = UP_VALUE,
            group = UpgradeGroup.ECONOMY,
            shortTitle = "Valore",
            title = "Valore Carote",
            description = "Aumenta i crediti ottenuti da ogni carota raccolta.",
            baseCost = 24.0,
            costGrowth = 1.48,
            maxLevel = 500,
            effectFormatter = { lvl -> NumberFormatter.formatMultiplier(valueMultiplier(lvl)) }
        ),
        PlanetUpgradeSpec(
            id = UP_SECTOR_BONUS,
            group = UpgradeGroup.ECONOMY,
            shortTitle = "Premio Cella",
            title = "Bonus Griglia",
            description = "Moltiplica il premio in crediti ottenuto ogni volta che completi una cella della griglia al 100%.",
            baseCost = 65.0,
            costGrowth = 1.56,
            maxLevel = 120,
            effectFormatter = { lvl -> "+${lvl * 22}% premio" }
        ),

        // SECTION 4: ABILITÀ ATTIVE (sbloccabili e potenziabili L0 -> L20!)
        PlanetUpgradeSpec(
            id = UP_SKILL_PULSE,
            group = UpgradeGroup.SKILLS,
            shortTitle = "Impulso",
            title = "Impulso Orbitale",
            description = "Sblocca e potenzia l'onda d'urto orbitale: più carote colpite, più danni e ricarica più rapida.",
            baseCost = 85.0,
            costGrowth = 1.72,
            maxLevel = 20,
            effectFormatter = { lvl ->
                if (lvl <= 0) "Sblocca • 18 carote"
                else "${pulseMaxTargets(lvl)} car. • ${String.format(java.util.Locale.US, "%.1f", pulseDamageMult(lvl))}x"
            }
        ),
        PlanetUpgradeSpec(
            id = UP_SKILL_OVERCLOCK,
            group = UpgradeGroup.SKILLS,
            shortTitle = "Overclock",
            title = "Overclock Sciame",
            description = "Sblocca e potenzia il turbo della flotta Rover/Trivelle/Droni: durata, velocità e potenza.",
            baseCost = 180.0,
            costGrowth = 1.76,
            maxLevel = 20,
            effectFormatter = { lvl ->
                if (lvl <= 0) "Sblocca • 1.55x 6s"
                else "${String.format(java.util.Locale.US, "%.2f", overclockSpeedMult(lvl))}x • ${overclockDurationSec(lvl).toInt()}s"
            }
        ),
        PlanetUpgradeSpec(
            id = UP_SKILL_MAGNET,
            group = UpgradeGroup.SKILLS,
            shortTitle = "Magnete",
            title = "Magnete Solare",
            description = "Sblocca e potenzia il magnete: allarga il laser, moltiplica i crediti e attira Capsule Dorate.",
            baseCost = 260.0,
            costGrowth = 1.78,
            maxLevel = 20,
            effectFormatter = { lvl ->
                if (lvl <= 0) "Sblocca • 1.35x 7s"
                else "${String.format(java.util.Locale.US, "%.2f", magnetCashMult(lvl))}x • ${magnetDurationSec(lvl).toInt()}s"
            }
        )
    )

    val upgradesByGroup: Map<UpgradeGroup, List<PlanetUpgradeSpec>> = coreUpgrades.groupBy { it.group }

    val prestigeMilestones: List<PrestigeMilestoneSpec> = listOf(
        PrestigeMilestoneSpec(
            requiredPrestige = 1L,
            title = "Protocollo Genesi",
            badge = "PRESTIGIO 1",
            description = "Inizi ogni nuova epoca con 2 rover attivi e crediti di avvio raddoppiati."
        ),
        PrestigeMilestoneSpec(
            requiredPrestige = 2L,
            title = "Sovraccarico Plasma",
            badge = "PRESTIGIO 2",
            description = "Il raggio touch infligge +35% danni extra a carote corazzate e scudi Boss."
        ),
        PrestigeMilestoneSpec(
            requiredPrestige = 3L,
            title = "Scansione Bit-Shard",
            badge = "PRESTIGIO 3",
            description = "Raddoppia le probabilità di scoprire Reliquie Bitcoin Perdute sotto la crosta."
        ),
        PrestigeMilestoneSpec(
            requiredPrestige = 5L,
            title = "Anello Orbitale Satoshi",
            badge = "SBLOCCO 3D UNICO",
            description = "Attiva un Anello Orbitale 3D dorato attorno al pianeta che spara un laser automatico!",
            isUniqueWorldUnlock = true
        ),
        PrestigeMilestoneSpec(
            requiredPrestige = 8L,
            title = "Singolarità Quadrilione",
            badge = "PRESTIGIO 8",
            description = "Raddoppia permanentemente i Punti Prestigio ottenuti su tutti i pianeti e dai Boss.",
            isUniqueWorldUnlock = true
        )
    )

    val prestigeTalents: List<PrestigeTalentSpec> = listOf(
        PrestigeTalentSpec(
            id = PT_QUANTUM_YIELD,
            title = "Resa & Danno Quantico",
            subtitle = "+25% valore e +18% danno permanente su ogni pianeta",
            baseCoreCost = 40L,
            costMultiplier = 2.15,
            maxLevel = 25,
            effectFormatter = { lvl -> "+${lvl * 25}% Valore • +${lvl * 18}% DMG" }
        ),
        PrestigeTalentSpec(
            id = PT_SWARM_DRIVE,
            title = "Motore Sciame",
            subtitle = "+15% velocità di movimento e fuoco per tutti i rover",
            baseCoreCost = 55L,
            costMultiplier = 2.2,
            maxLevel = 20,
            effectFormatter = { lvl -> "Velocità +${lvl * 15}% permanente" }
        ),
        PrestigeTalentSpec(
            id = PT_MARKET_SURGE,
            title = "Antenna Mercato",
            subtitle = "Eventi Mercato Caldo più frequenti e +12% bonus extra",
            baseCoreCost = 75L,
            costMultiplier = 2.3,
            maxLevel = 15,
            effectFormatter = { lvl -> "Bonus Bull Run +${lvl * 12}%" }
        ),
        PrestigeTalentSpec(
            id = PT_HYPER_START,
            title = "Avvio Iperluce",
            subtitle = "Inizi ogni Prestigio con più crediti e rover pronti",
            baseCoreCost = 50L,
            costMultiplier = 2.35,
            maxLevel = 12,
            effectFormatter = { lvl -> "+$lvl rover iniziali" }
        )
    )

    val relics: List<RelicSpec> = listOf(
        RelicSpec("usb_2009", "Chiavetta USB del 2009", "RARO", "+8% Valore & Danno", 0.08, "Sepolta sotto una Mega-Carota dorata con 12 blocchi dimenticati."),
        RelicSpec("seed_titanium", "Placca Seed in Titanio", "RARO", "+10% Valore & Danno", 0.10, "12 parole incise al laser, intatte sotto pressione planetaria."),
        RelicSpec("asic_fossil", "Fossile ASIC Criogenico", "EPICO", "+12% Valore & Danno", 0.12, "Un chip di silicio ancora tiepido recuperato da un Boss Planetario."),
        RelicSpec("pizza_voucher", "Scontrino 10.000 BTC", "EPICO", "+14% Valore & Danno", 0.14, "Il reperto leggendario della prima transazione cosmica."),
        RelicSpec("cold_vault", "Cold Wallet di Smeraldo", "LEGGENDARIO", "+18% Valore & Danno", 0.18, "Custodito nelle faglie profonde dei pianeti cristallini."),
        RelicSpec("genesis_block", "Monolite Blocco Genesi", "LEGGENDARIO", "+20% Valore & Danno", 0.20, "Irradia energia crittografica su tutta la crosta del pianeta."),
        RelicSpec("halving_prism", "Prisma dell'Halving", "MITICO", "+22% Valore & Danno", 0.22, "Amplifica ogni colpo critico e ogni picco di mercato."),
        RelicSpec("satoshi_core", "Cuore di Satoshi", "MITICO", "+25% Valore & Danno", 0.25, "Il nucleo originario perduto che alimenta l'intera galassia.")
    )

    // Lush, carpet-dense sculpted worlds: Planet #1 (0.62 radius, 5,800 dense carrots) scaling smoothly to colossal worlds (1.36+, 24,000+ carrots)!
    private val handcraftedPlanets: List<PlanetSpec> = listOf(
        PlanetSpec(
            index = 0,
            name = "Viridia Prime",
            subtitle = "Continenti di Smeraldo & Mari Turchesi",
            planetRadiusScale = 0.62f,
            lonSectors = 8,
            latBands = 4,
            totalCarrots = 5_800.0,
            visualClusters = 5_800,
            baseCarrotHp = 18.0,
            baseCarrotValue = 0.90,
            prestigePerPercent = 1L,
            fullClearBonus = 45L,
            oceanLevel = -0.22f,
            landLowColor = floatArrayOf(0.08f, 0.28f, 0.14f),
            landHighColor = floatArrayOf(0.18f, 0.48f, 0.22f),
            oceanDeepColor = floatArrayOf(0.02f, 0.14f, 0.28f),
            oceanShallowColor = floatArrayOf(0.08f, 0.78f, 0.88f),
            veinColor = floatArrayOf(1.00f, 0.80f, 0.26f),
            atmosphereColor = floatArrayOf(0.28f, 0.88f, 1.00f),
            geologySeed = 1.25f,
            musicThemeId = 0
        ),
        PlanetSpec(
            index = 1,
            name = "Aurelia Dune",
            subtitle = "Altopiani d'Ocra & Fiumi di Lava",
            planetRadiusScale = 0.70f,
            lonSectors = 10,
            latBands = 5,
            totalCarrots = 7_400.0,
            visualClusters = 7_400,
            baseCarrotHp = 58.0,
            baseCarrotValue = 2.4,
            prestigePerPercent = 4L,
            fullClearBonus = 200L,
            oceanLevel = -0.24f,
            landLowColor = floatArrayOf(0.42f, 0.24f, 0.12f),
            landHighColor = floatArrayOf(0.72f, 0.48f, 0.22f),
            oceanDeepColor = floatArrayOf(0.76f, 0.16f, 0.02f),
            oceanShallowColor = floatArrayOf(1.00f, 0.50f, 0.08f),
            veinColor = floatArrayOf(1.00f, 0.62f, 0.20f),
            atmosphereColor = floatArrayOf(1.00f, 0.60f, 0.20f),
            geologySeed = 2.70f,
            musicThemeId = 1
        ),
        PlanetSpec(
            index = 2,
            name = "Glacies-IX",
            subtitle = "Calotte Criogeniche • PIANETA BOSS",
            planetRadiusScale = 0.78f,
            lonSectors = 10,
            latBands = 5,
            totalCarrots = 9_200.0,
            visualClusters = 9_200,
            baseCarrotHp = 185.0,
            baseCarrotValue = 6.8,
            prestigePerPercent = 16L,
            fullClearBonus = 950L,
            oceanLevel = -0.23f,
            landLowColor = floatArrayOf(0.24f, 0.40f, 0.56f),
            landHighColor = floatArrayOf(0.68f, 0.84f, 0.96f),
            oceanDeepColor = floatArrayOf(0.02f, 0.10f, 0.28f),
            oceanShallowColor = floatArrayOf(0.20f, 0.78f, 0.98f),
            veinColor = floatArrayOf(0.48f, 0.94f, 1.00f),
            atmosphereColor = floatArrayOf(0.36f, 0.86f, 1.00f),
            geologySeed = 4.15f,
            musicThemeId = 2,
            boss = PlanetBossSpec(
                name = "CRIOLITO ALFA",
                subtitle = "Sentinella del Nucleo Ghiacciato",
                maxHp = 12_500.0,
                shieldNodeHp = 2_200.0,
                timeLimitSec = 65f,
                rewardCashBonus = 7_500.0,
                rewardPrestigeBonus = 600L,
                coreColor = floatArrayOf(0.28f, 0.88f, 1.00f),
                shieldColor = floatArrayOf(0.72f, 0.96f, 1.00f)
            )
        ),
        PlanetSpec(
            index = 3,
            name = "Pyroclast-IV",
            subtitle = "Placche Basaltiche & Mari di Magma",
            planetRadiusScale = 0.87f,
            lonSectors = 12,
            latBands = 6,
            totalCarrots = 11_200.0,
            visualClusters = 11_200,
            baseCarrotHp = 620.0,
            baseCarrotValue = 21.0,
            prestigePerPercent = 75L,
            fullClearBonus = 4_500L,
            oceanLevel = -0.24f,
            landLowColor = floatArrayOf(0.14f, 0.10f, 0.12f),
            landHighColor = floatArrayOf(0.32f, 0.20f, 0.18f),
            oceanDeepColor = floatArrayOf(0.72f, 0.12f, 0.02f),
            oceanShallowColor = floatArrayOf(1.00f, 0.46f, 0.06f),
            veinColor = floatArrayOf(1.00f, 0.48f, 0.10f),
            atmosphereColor = floatArrayOf(1.00f, 0.36f, 0.14f),
            geologySeed = 5.85f,
            musicThemeId = 3
        ),
        PlanetSpec(
            index = 4,
            name = "Ametista-V",
            subtitle = "Altopiani Cristallini & Anelli Viola",
            planetRadiusScale = 0.96f,
            lonSectors = 12,
            latBands = 6,
            totalCarrots = 13_400.0,
            visualClusters = 13_400,
            baseCarrotHp = 2_100.0,
            baseCarrotValue = 68.0,
            prestigePerPercent = 360L,
            fullClearBonus = 22_000L,
            oceanLevel = -0.23f,
            landLowColor = floatArrayOf(0.22f, 0.14f, 0.38f),
            landHighColor = floatArrayOf(0.50f, 0.34f, 0.72f),
            oceanDeepColor = floatArrayOf(0.08f, 0.04f, 0.24f),
            oceanShallowColor = floatArrayOf(0.66f, 0.42f, 0.98f),
            veinColor = floatArrayOf(0.92f, 0.60f, 1.00f),
            atmosphereColor = floatArrayOf(0.78f, 0.48f, 1.00f),
            geologySeed = 7.40f,
            musicThemeId = 4
        ),
        PlanetSpec(
            index = 5,
            name = "Satoshi Core",
            subtitle = "Matrice Blockchain • PIANETA BOSS",
            planetRadiusScale = 1.06f,
            lonSectors = 14,
            latBands = 6,
            totalCarrots = 15_800.0,
            visualClusters = 15_800,
            baseCarrotHp = 7_500.0,
            baseCarrotValue = 230.0,
            prestigePerPercent = 1_900L,
            fullClearBonus = 115_000L,
            oceanLevel = -0.24f,
            landLowColor = floatArrayOf(0.10f, 0.20f, 0.26f),
            landHighColor = floatArrayOf(0.24f, 0.42f, 0.48f),
            oceanDeepColor = floatArrayOf(0.02f, 0.11f, 0.16f),
            oceanShallowColor = floatArrayOf(0.14f, 0.84f, 0.64f),
            veinColor = floatArrayOf(0.22f, 0.96f, 0.74f),
            atmosphereColor = floatArrayOf(0.96f, 0.82f, 0.28f),
            geologySeed = 9.10f,
            musicThemeId = 5,
            boss = PlanetBossSpec(
                name = "CUSTODE SATOSHI",
                subtitle = "Architetto del Blocco Genesi",
                maxHp = 540_000.0,
                shieldNodeHp = 90_000.0,
                timeLimitSec = 65f,
                rewardCashBonus = 4_800_000.0,
                rewardPrestigeBonus = 75_000L,
                coreColor = floatArrayOf(1.00f, 0.82f, 0.22f),
                shieldColor = floatArrayOf(0.22f, 0.92f, 0.68f)
            )
        ),
        PlanetSpec(
            index = 6,
            name = "Nebula-VII",
            subtitle = "Rift Cosmico & Anelli Bi-Cromatici",
            planetRadiusScale = 1.16f,
            lonSectors = 14,
            latBands = 7,
            totalCarrots = 18_400.0,
            visualClusters = 18_400,
            baseCarrotHp = 27_000.0,
            baseCarrotValue = 820.0,
            prestigePerPercent = 10_000L,
            fullClearBonus = 620_000L,
            oceanLevel = -0.24f,
            landLowColor = floatArrayOf(0.22f, 0.12f, 0.36f),
            landHighColor = floatArrayOf(0.44f, 0.24f, 0.60f),
            oceanDeepColor = floatArrayOf(0.06f, 0.04f, 0.20f),
            oceanShallowColor = floatArrayOf(0.94f, 0.30f, 0.70f),
            veinColor = floatArrayOf(0.28f, 0.94f, 0.84f),
            atmosphereColor = floatArrayOf(0.92f, 0.38f, 0.78f),
            geologySeed = 10.75f,
            musicThemeId = 6
        ),
        PlanetSpec(
            index = 7,
            name = "Aether-VIII",
            subtitle = "Arcipelaghi di Giada & Plasma",
            planetRadiusScale = 1.26f,
            lonSectors = 16,
            latBands = 7,
            totalCarrots = 21_000.0,
            visualClusters = 21_000,
            baseCarrotHp = 98_000.0,
            baseCarrotValue = 3_100.0,
            prestigePerPercent = 56_000L,
            fullClearBonus = 3_500_000L,
            oceanLevel = -0.23f,
            landLowColor = floatArrayOf(0.10f, 0.28f, 0.25f),
            landHighColor = floatArrayOf(0.24f, 0.56f, 0.46f),
            oceanDeepColor = floatArrayOf(0.02f, 0.14f, 0.22f),
            oceanShallowColor = floatArrayOf(0.18f, 0.94f, 0.74f),
            veinColor = floatArrayOf(0.45f, 0.98f, 0.86f),
            atmosphereColor = floatArrayOf(0.24f, 0.94f, 0.78f),
            geologySeed = 12.20f,
            musicThemeId = 7
        ),
        PlanetSpec(
            index = 8,
            name = "Hyperion-IX",
            subtitle = "Corona Solare • PIANETA BOSS",
            planetRadiusScale = 1.36f,
            lonSectors = 16,
            latBands = 8,
            totalCarrots = 24_000.0,
            visualClusters = 24_000,
            baseCarrotHp = 360_000.0,
            baseCarrotValue = 12_500.0,
            prestigePerPercent = 320_000L,
            fullClearBonus = 20_000_000L,
            oceanLevel = -0.24f,
            landLowColor = floatArrayOf(0.32f, 0.17f, 0.10f),
            landHighColor = floatArrayOf(0.60f, 0.38f, 0.20f),
            oceanDeepColor = floatArrayOf(0.72f, 0.16f, 0.02f),
            oceanShallowColor = floatArrayOf(1.00f, 0.58f, 0.10f),
            veinColor = floatArrayOf(1.00f, 0.76f, 0.28f),
            atmosphereColor = floatArrayOf(1.00f, 0.62f, 0.20f),
            geologySeed = 13.85f,
            musicThemeId = 8,
            boss = PlanetBossSpec(
                name = "TITANO HYPERION",
                subtitle = "Divoratore di Stelle",
                maxHp = 28_000_000.0,
                shieldNodeHp = 4_800_000.0,
                timeLimitSec = 65f,
                rewardCashBonus = 3_600_000_000.0,
                rewardPrestigeBonus = 12_000_000L,
                coreColor = floatArrayOf(1.00f, 0.44f, 0.12f),
                shieldColor = floatArrayOf(1.00f, 0.86f, 0.26f)
            )
        )
    )

    /** Seed of the current run's random worlds. Re-rolled on every prestige and stored in the save. */
    const val KEY_WORLD_SEED = "world_seed"

    @Volatile
    var worldSeed: Long = 1L
    private val planetCache = java.util.concurrent.ConcurrentHashMap<Long, PlanetSpec>()

    /**
     * Procedural planet: carrots, size and economy come from the level curve; the look (name, biome,
     * palette, terrain, music) is random from [worldSeed].
     */
    fun planetAt(index: Int): PlanetSpec {
        val safeIdx = index.coerceAtLeast(0)
        val seed = worldSeed
        val key = seed * 4096L + safeIdx
        planetCache[key]?.let { return it }
        if (planetCache.size > 256) planetCache.clear()
        val base = scaledPlanetAt(safeIdx)
        val st = ProceduralWorlds.styleFor(seed, safeIdx)
        val spec = base.copy(
            name = st.name,
            subtitle = if (base.hasBoss) "${st.subtitle} • PIANETA BOSS" else st.subtitle,
            oceanLevel = st.oceanLevel,
            landLowColor = st.landLow,
            landHighColor = st.landHigh,
            oceanDeepColor = st.oceanDeep,
            oceanShallowColor = st.oceanShallow,
            veinColor = st.vein,
            atmosphereColor = st.atmosphere,
            geologySeed = st.geologySeed,
            musicThemeId = st.musicThemeId,
            boss = base.boss?.copy(coreColor = st.vein, shieldColor = st.atmosphere),
            ring = st.ring,
            atmosphereScale = st.atmosphereScale,
            anomaly = PlanetAnomaly.forPlanet(seed, safeIdx)
        )
        planetCache[key] = spec
        return spec
    }

    private fun scaledPlanetAt(index: Int): PlanetSpec {
        val safeIdx = index.coerceAtLeast(0)
        val template = handcraftedPlanets[safeIdx % handcraftedPlanets.size]
        val isBossPlanet = ((safeIdx + 1) % 4 == 0) // Bosses at Planet 4, 8, 12, 16, 20, 24...

        // Smooth 20-planet campaign curve (and infinite scaling beyond P#20):
        // - Planet size grows smoothly from 0.60f (P#1) to 1.58f (P#20+)
        // - Carrots grow steadily with planet level: 5K (P#1) -> ~220K (P#20) -> infinite!
        // - HP grows at 2.45x/planet for genuine incremental walls requiring Evolution Tree & Prestige!
        val radiusScale = (0.60f + safeIdx * 0.052f).coerceAtMost(1.58f)
        val lonSectors = (8 + (safeIdx / 2) * 2).coerceIn(8, 16)
        val latBands = (4 + safeIdx / 4).coerceIn(4, 8)
        val totalCarrots = (5_000.0 * 1.22.pow(safeIdx)).coerceAtMost(1e15)
        val visualClusters = (5_400 + safeIdx * 1_050).coerceIn(5_400, 26_000)
        val baseHp = 28.0 * 2.45.pow(safeIdx)
        val baseValue = 1.0 * 2.70.pow(safeIdx)
        val prestigePerPct = (1.0 * 1.95.pow(safeIdx)).toLong().coerceAtLeast(1L)
        val fullClearBonus = (prestigePerPct * 45L).coerceAtLeast(15L)

        val bossNames = arrayOf(
            "CRIOLITO ALFA",
            "TITANO MAGMA",
            "ARCONTE DEL VUOTO",
            "COLOSSO PRISMATICO",
            "IMPERATORE HYPERION"
        )
        val bossSubtitles = arrayOf(
            "Guardiano del Primo Sigillo",
            "Signore delle Fucine Profonde",
            "Divoratore di Gravità",
            "Custode della Matrice",
            "Divoratore di Stelle"
        )
        val proceduralBoss = if (isBossPlanet) {
            val bossOrdinal = (safeIdx + 1) / 4 - 1
            val bName = if (bossOrdinal < bossNames.size) bossNames[bossOrdinal] else "GUARDIANO Ω-${safeIdx + 1}"
            val bSub = if (bossOrdinal < bossSubtitles.size) bossSubtitles[bossOrdinal] else "Entità del Settore Profondo"
            PlanetBossSpec(
                name = bName,
                subtitle = bSub,
                maxHp = baseHp * 115.0,
                shieldNodeHp = baseHp * 22.0,
                timeLimitSec = 65f,
                rewardCashBonus = baseValue * totalCarrots * 0.45,
                rewardPrestigeBonus = (fullClearBonus * 2L).coerceAtLeast(50L),
                coreColor = template.veinColor,
                shieldColor = template.atmosphereColor
            )
        } else null

        return template.copy(
            index = safeIdx,
            name = "Settore #${safeIdx + 1}",
            subtitle = if (isBossPlanet) "PIANETA BOSS #${safeIdx + 1}" else "Mondo #${safeIdx + 1}",
            planetRadiusScale = radiusScale,
            lonSectors = lonSectors,
            latBands = latBands,
            totalCarrots = totalCarrots,
            visualClusters = visualClusters,
            baseCarrotHp = baseHp,
            baseCarrotValue = baseValue,
            prestigePerPercent = prestigePerPct,
            fullClearBonus = fullClearBonus,
            geologySeed = 1.5f + safeIdx * 1.91f,
            musicThemeId = safeIdx % 9,
            boss = proceduralBoss
        )
    }

    fun laserDamage(level: Int): Double {
        // True weighty incremental start: 0.24 DMG/tick (~7.2 DPS vs 28 HP starter carrots = ~3.8s per carrot at Lv.0!)
        val milestones = level / 25
        return (0.24 + level * 0.14) * 1.35.pow(milestones)
    }

    fun isDailyChampionBuffActive(save: PlayerSave): Boolean =
        save.upgradeLong(KEY_DAILY_DONE_DAY) >= currentEpochDay()

    fun effectiveGlobalDamage(save: PlayerSave, relicBonusSum: Double): Double {
        val dmgLvl = save.upgradeLevel(UP_DAMAGE)
        val baseLvl = effectiveBaseCount(save)
        val tree = EvolutionCatalog.computeStats(save)
        val ptDmg = 1.0 + save.upgradeLevel(PT_QUANTUM_YIELD) * 0.25
        val prestigeMult = totalPrestigeMultiplier(save)
        val medalDmg = MedalsCatalog.totalDamageMultiplier(save)
        val dailyBuff = if (isDailyChampionBuffActive(save)) 1.15 else 1.0
        return laserDamage(dmgLvl) *
            (1.0 + tree.damageAddPct) *
            tree.damageMult *
            baseSynergyMultiplier(baseLvl) *
            ptDmg *
            tree.anomalyMasteryMult *
            medalDmg *
            dailyBuff *
            (1.0 + (prestigeMult - 1.0) * 0.55) *
            (1.0 + relicBonusSum)
    }

    fun critChance(level: Int): Float = (0.03f + level * 0.0075f).coerceAtMost(0.50f)

    fun critMultiplier(level: Int): Double = 2.0 + level * 0.06

    fun valueMultiplier(level: Int): Double {
        val milestones = level / 25
        return (1.0 + level * 0.20) * 1.32.pow(milestones)
    }

    fun sectorBonusMultiplier(level: Int): Double = 1.0 + level * 0.22

    fun harvestRadiusRadians(level: Int): Float {
        return (0.056f + level * 0.0072f).coerceAtMost(0.42f)
    }

    fun workerSpeedMultiplier(level: Int): Double = 1.0 + level * 0.11

    fun baseSynergyMultiplier(baseLevel: Int): Double = 1.0 + baseLevel * 0.15

    fun effectiveWorkerCount(save: PlayerSave): Int {
        val bought = save.upgradeLevel(UP_WORKERS)
        val baseBonus = save.upgradeLevel(UP_BASES)
        val prestigeBonus = if (save.hardForkCount >= 1L) 2 else 0
        val talentBonus = save.upgradeLevel(PT_HYPER_START)
        val treeBonus = EvolutionCatalog.computeStats(save).extraScouts
        return (bought + baseBonus + prestigeBonus + talentBonus + treeBonus).coerceAtLeast(0)
    }

    fun effectiveDrillerCount(save: PlayerSave): Int =
        save.upgradeLevel(UP_DRILL_ROVERS) + EvolutionCatalog.computeStats(save).extraDrillers

    fun effectiveDroneCount(save: PlayerSave): Int =
        save.upgradeLevel(UP_DRONE_ROVERS) + EvolutionCatalog.computeStats(save).extraDrones

    fun effectiveTotalFleetCount(save: PlayerSave): Int =
        effectiveWorkerCount(save) + effectiveDrillerCount(save) + effectiveDroneCount(save)

    fun effectiveBaseCount(save: PlayerSave): Int =
        (save.upgradeLevel(UP_BASES) + EvolutionCatalog.computeStats(save).extraBases).coerceAtLeast(0)

    // ---- Active Skill Scaling Formulas (balanced at L1, awesome at L10..L20!) ----
    fun pulseMaxTargets(level: Int): Int = if (level <= 0) 0 else (12 + level * 6).coerceAtMost(140)
    fun pulseDamageMult(level: Int): Double = if (level <= 0) 0.0 else 2.5 + level * 1.0
    fun pulseCooldownSec(level: Int): Float = (42f - (level - 1).coerceAtLeast(0) * 1.1f).coerceAtLeast(18f)

    fun overclockSpeedMult(level: Int): Double = if (level <= 0) 1.0 else 1.40 + level * 0.15
    fun overclockDamageMult(level: Int): Double = if (level <= 0) 1.0 else 1.20 + level * 0.15
    fun overclockDurationSec(level: Int): Float = if (level <= 0) 0f else (5.5f + level * 0.65f).coerceAtMost(18.5f)
    fun overclockCooldownSec(level: Int): Float = (48f - (level - 1).coerceAtLeast(0) * 1.2f).coerceAtLeast(24f)

    fun magnetRadiusMult(level: Int): Float = if (level <= 0) 1.0f else 1.25f + level * 0.10f
    fun magnetCashMult(level: Int): Double = if (level <= 0) 1.0 else 1.25 + level * 0.10
    fun magnetDurationSec(level: Int): Float = if (level <= 0) 0f else (6.5f + level * 0.65f).coerceAtMost(19.5f)
    fun magnetCooldownSec(level: Int): Float = (44f - (level - 1).coerceAtLeast(0) * 1.1f).coerceAtLeast(22f)

    fun skillLevel(save: PlayerSave, skill: ActiveSkillType): Int {
        val tree = EvolutionCatalog.computeStats(save)
        val treeLvl = when (skill) {
            ActiveSkillType.ORBITAL_PULSE -> tree.pulseLevel
            ActiveSkillType.SWARM_OVERCLOCK -> tree.overclockLevel
            ActiveSkillType.SOLAR_MAGNET -> tree.magnetLevel
        }
        return skillUpgradeLevel(save, skill.upgradeId) + treeLvl
    }

    fun skillCooldownForSave(save: PlayerSave, skill: ActiveSkillType): Float {
        val lvl = skillLevel(save, skill).coerceAtLeast(1)
        return when (skill) {
            ActiveSkillType.ORBITAL_PULSE -> pulseCooldownSec(lvl)
            ActiveSkillType.SWARM_OVERCLOCK -> overclockCooldownSec(lvl)
            ActiveSkillType.SOLAR_MAGNET -> magnetCooldownSec(lvl)
        }
    }

    fun skillDurationForSave(save: PlayerSave, skill: ActiveSkillType): Float {
        val lvl = skillLevel(save, skill).coerceAtLeast(1)
        return when (skill) {
            ActiveSkillType.ORBITAL_PULSE -> 0f
            ActiveSkillType.SWARM_OVERCLOCK -> overclockDurationSec(lvl)
            ActiveSkillType.SOLAR_MAGNET -> magnetDurationSec(lvl)
        }
    }

    private fun readLoadoutPack(upgrades: Map<String, Long>): Long {
        upgrades[KEY_LOADOUT_PACK]?.let { return it }
        val doc = (upgrades[KEY_DOCTRINE] ?: 0L) and 0xFL
        val skin = (upgrades[KEY_LASER_SKIN] ?: 0L) and 0xFL
        val mask = (upgrades[KEY_SKIN_UNLOCKS] ?: 0L) and 0xFFL
        return doc or (skin shl 4) or (mask shl 8)
    }

    fun skillUpgradeLevel(save: PlayerSave, upgradeId: String): Int {
        val pack = readLoadoutPack(save.upgrades)
        return when (upgradeId) {
            UP_SKILL_PULSE -> ((pack ushr 16) and 0xFFL).toInt()
            UP_SKILL_OVERCLOCK -> ((pack ushr 24) and 0xFFL).toInt()
            UP_SKILL_MAGNET -> ((pack ushr 32) and 0xFFL).toInt()
            else -> 0
        }
    }

    fun withUpgradeApplied(upgrades: Map<String, Long>, upgradeId: String, newLevel: Int): Map<String, Long> {
        val next = upgrades.toMutableMap()
        if (upgradeId == UP_SKILL_PULSE || upgradeId == UP_SKILL_OVERCLOCK || upgradeId == UP_SKILL_MAGNET) {
            var pack = readLoadoutPack(upgrades)
            val clamped = newLevel.coerceIn(0, 255).toLong()
            pack = when (upgradeId) {
                UP_SKILL_PULSE -> (pack and (0xFFL shl 16).inv()) or (clamped shl 16)
                UP_SKILL_OVERCLOCK -> (pack and (0xFFL shl 24).inv()) or (clamped shl 24)
                else -> (pack and (0xFFL shl 32).inv()) or (clamped shl 32)
            }
            next[KEY_LOADOUT_PACK] = pack
            next.remove(KEY_DOCTRINE)
            next.remove(KEY_LASER_SKIN)
            next.remove(KEY_SKIN_UNLOCKS)
        } else {
            next[upgradeId] = newLevel.toLong()
        }
        return next
    }

    fun withDoctrine(upgrades: Map<String, Long>, doctrine: ExpeditionDoctrine): Map<String, Long> {
        val next = upgrades.toMutableMap()
        val pack = (readLoadoutPack(upgrades) and 0xFL.inv()) or (doctrine.id.toLong() and 0xFL)
        next[KEY_LOADOUT_PACK] = pack
        next.remove(KEY_DOCTRINE)
        next.remove(KEY_LASER_SKIN)
        next.remove(KEY_SKIN_UNLOCKS)
        return next
    }

    fun withLaserSkin(upgrades: Map<String, Long>, skin: LaserSkin): Map<String, Long> {
        val next = upgrades.toMutableMap()
        val pack = (readLoadoutPack(upgrades) and (0xFL shl 4).inv()) or ((skin.id.toLong() and 0xFL) shl 4)
        next[KEY_LOADOUT_PACK] = pack
        next.remove(KEY_DOCTRINE)
        next.remove(KEY_LASER_SKIN)
        next.remove(KEY_SKIN_UNLOCKS)
        return next
    }

    fun withUnlockedSkin(upgrades: Map<String, Long>, skin: LaserSkin): Map<String, Long> {
        val next = upgrades.toMutableMap()
        val prevPack = readLoadoutPack(upgrades)
        val prevMask = (prevPack ushr 8) and 0xFFL
        val nextMask = (prevMask or (1L shl skin.id)) and 0xFFL
        val pack = (prevPack and (0xFFL shl 8).inv()) or (nextMask shl 8)
        next[KEY_LOADOUT_PACK] = pack
        next.remove(KEY_DOCTRINE)
        next.remove(KEY_LASER_SKIN)
        next.remove(KEY_SKIN_UNLOCKS)
        return next
    }

    fun preservePermanentOnPrestige(upgrades: Map<String, Long>): MutableMap<String, Long> {
        val preserved = upgrades.filterKeys { it in permanentKeys }.toMutableMap()
        // Keep doctrine, laserSkin, skinMask (bits 0..15) and reset active skill levels (bits 16..39) to 0
        val permLoadout = readLoadoutPack(upgrades) and 0x0FFFFF000000FFFFL
        preserved[KEY_LOADOUT_PACK] = permLoadout
        // Reset Cash Evolution Tree nodes while preserving Bit-Shard Mutations & Cosmic Prestige Tree!
        EvolutionCatalog.resetCashNodesOnPrestige(preserved)
        return preserved
    }

    fun activeDoctrine(save: PlayerSave): ExpeditionDoctrine =
        ExpeditionDoctrine.fromId((readLoadoutPack(save.upgrades) and 0xFL).toInt())

    fun equippedLaserSkin(save: PlayerSave): LaserSkin {
        val chosen = LaserSkin.fromId(((readLoadoutPack(save.upgrades) ushr 4) and 0xFL).toInt())
        return if (isLaserSkinUnlocked(save, chosen)) chosen else LaserSkin.EMERALD
    }

    fun isLaserSkinUnlocked(save: PlayerSave, skin: LaserSkin): Boolean {
        if (skin == LaserSkin.EMERALD) return true
        val mask = (readLoadoutPack(save.upgrades) ushr 8) and 0xFFL
        if ((mask and (1L shl skin.id)) != 0L) return true
        return when (skin) {
            LaserSkin.EMERALD -> true
            LaserSkin.PLASMA_VIOLET -> save.hardForkCount >= 1L
            LaserSkin.SOLAR_GOLD -> save.storedCrystalRoots >= 3.0
            LaserSkin.CRYO_CYAN -> save.bestCombo >= 1L
            LaserSkin.HYPERION_CRIMSON -> save.storedCrystalRoots >= 9.0
        }
    }

    fun nextLockedSkin(save: PlayerSave): LaserSkin? =
        LaserSkin.entries.firstOrNull { !isLaserSkinUnlocked(save, it) }

    fun currentEpochDay(): Long = System.currentTimeMillis() / 86_400_000L

    fun dailyRuleForDay(epochDay: Long): DailyChallengeRule {
        val entries = DailyChallengeRule.entries
        val idx = ((epochDay % entries.size) + entries.size).toInt() % entries.size
        return entries[idx]
    }

    fun buildDailyPlanetSpec(epochDay: Long, referencePlanet: PlanetSpec): PlanetSpec {
        val rule = dailyRuleForDay(epochDay)
        val paletteIdx = ((epochDay * 3L) % handcraftedPlanets.size).toInt().coerceIn(0, handcraftedPlanets.lastIndex)
        val template = handcraftedPlanets[paletteIdx]
        val seed = 20.0f + ((epochDay % 997L) * 0.37f)
        return template.copy(
            index = referencePlanet.index,
            name = "Sfida #${epochDay % 1000}",
            subtitle = "${rule.title} • ${rule.badge}",
            planetRadiusScale = 0.76f,
            lonSectors = 10,
            latBands = 5,
            totalCarrots = (referencePlanet.totalCarrots * 0.55).coerceAtLeast(3_000.0),
            visualClusters = 8_600,
            baseCarrotHp = (referencePlanet.baseCarrotHp * 0.78).coerceAtLeast(3.5),
            baseCarrotValue = referencePlanet.baseCarrotValue * (if (rule == DailyChallengeRule.GOLD_RUSH) 3.0 else 1.5),
            prestigePerPercent = referencePlanet.prestigePerPercent,
            fullClearBonus = referencePlanet.fullClearBonus,
            oceanLevel = -0.23f,
            geologySeed = seed,
            musicThemeId = (epochDay % 9L).toInt(),
            boss = null
        )
    }

    fun upgradeCost(spec: PlanetUpgradeSpec, currentLevel: Int): Double {
        return floor(spec.baseCost * spec.costGrowth.pow(currentLevel))
    }

    fun calculateBulkPurchase(
        spec: PlanetUpgradeSpec,
        currentLevel: Int,
        cash: Double,
        quantity: BuyQuantity
    ): Pair<Int, Double> {
        if (currentLevel >= spec.maxLevel) return 0 to 0.0
        val remaining = spec.maxLevel - currentLevel
        val desired = when (quantity) {
            BuyQuantity.X1 -> 1
            BuyQuantity.X5 -> 5
            BuyQuantity.X10 -> 10
            BuyQuantity.MAX -> remaining
        }.coerceAtMost(remaining)

        var totalCost = 0.0
        var bought = 0
        for (i in 0 until desired) {
            val nextCost = upgradeCost(spec, currentLevel + i)
            if (quantity == BuyQuantity.MAX) {
                if (totalCost + nextCost <= cash) {
                    totalCost += nextCost
                    bought++
                } else break
            } else {
                totalCost += nextCost
                bought++
            }
        }
        if (quantity == BuyQuantity.MAX && bought == 0) {
            return 1 to upgradeCost(spec, currentLevel)
        }
        return bought to totalCost
    }

    fun prestigeTalentCost(spec: PrestigeTalentSpec, currentLevel: Int): Long {
        return (spec.baseCoreCost * spec.costMultiplier.pow(currentLevel)).toLong().coerceAtLeast(1L)
    }

    fun pendingPrestigePoints(save: PlayerSave, planetIndex: Int, clearedFraction: Float): Long {
        val arkMult = if (save.hardForkCount >= 8L) 2L else 1L
        var total = 0L
        for (p in 0 until planetIndex.coerceAtLeast(0)) {
            val spec = planetAt(p)
            total += spec.prestigePerPercent * 100L + spec.fullClearBonus
        }
        val currentSpec = planetAt(planetIndex)
        val wholePercent = (clearedFraction.coerceIn(0f, 1f) * 100f).toInt().coerceIn(0, 100)
        total += currentSpec.prestigePerPercent * wholePercent.toLong()
        if (clearedFraction >= 0.999f) {
            total += currentSpec.fullClearBonus
        }
        return total * arkMult
    }

    fun canPrestigeNow(save: PlayerSave, planetIndex: Int, clearedFraction: Float): Boolean {
        return planetIndex >= 1 || clearedFraction >= 0.25f
    }

    fun totalPrestigeMultiplier(save: PlayerSave): Double {
        val totalPts = maxOf(save.upgradeLong(KEY_TOTAL_PRESTIGE_PTS), save.quantumCores)
        val pointsBonus = 1.0 + totalPts.toDouble().pow(0.52) * 0.06
        val forkBonus = 1.22.pow(save.hardForkCount.toInt().coerceAtMost(60))
        val talentBonus = 1.0 + save.upgradeLevel(PT_QUANTUM_YIELD) * 0.25
        return pointsBonus * forkBonus * talentBonus
    }

    fun hasOrbitalSatoshiRing(save: PlayerSave): Boolean = save.hardForkCount >= 5L

    fun marketSurgeMultiplierForPlanet(planetIndex: Int, save: PlayerSave): Double {
        val base = when {
            planetIndex <= 0 -> 1.35
            planetIndex == 1 -> 1.55
            planetIndex in 2..3 -> 1.80
            planetIndex in 4..6 -> 2.15
            else -> 2.60
        }
        val talentBonus = 1.0 + save.upgradeLevel(PT_MARKET_SURGE) * 0.12
        return base * talentBonus
    }
}
