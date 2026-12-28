package com.example.data

import kotlin.math.pow
import kotlin.random.Random

/**
 * Procedural planetary anomaly rolled deterministically from (worldSeed, planetIndex).
 * Every planet feels mechanically distinct in addition to its unique visual biome & ring!
 */
enum class PlanetAnomaly(
    val title: String,
    val shortBadge: String,
    val description: String,
    val accentHex: Long,
    val roverSpeedMult: Double = 1.0,
    val carrotValueMult: Double = 1.0,
    val carrotHpMult: Double = 1.0,
    val feverChargeMult: Float = 1.0f,
    val bonusCritChance: Float = 0f,
    val popArcMult: Float = 1.0f
) {
    LOW_GRAVITY(
        title = "Gravità Bassa",
        shortBadge = "GRAVITÀ -40%",
        description = "Rover +35% più veloci e carote estirpate volano più in alto in orbita!",
        accentHex = 0xFF2CD8FFL,
        roverSpeedMult = 1.35,
        popArcMult = 1.45f
    ),
    MAGNETIC_STORM(
        title = "Tempesta Magnetica",
        shortBadge = "TEMPESTA ⚡",
        description = "Carote Fulmine ×2.5 più frequenti e reazioni elettriche amplificate!",
        accentHex = 0xFFFFEE42L,
        feverChargeMult = 1.25f
    ),
    GOLD_VEIN(
        title = "Vena d'Oro",
        shortBadge = "ORO ×1.75",
        description = "Crediti +75% su tutto il pianeta, ma radici più tenaci (+25% HP).",
        accentHex = 0xFFFFD23FL,
        carrotValueMult = 1.75,
        carrotHpMult = 1.25
    ),
    SOLAR_FLARE(
        title = "Tempesta Solare",
        shortBadge = "FEVER ×1.8",
        description = "La barra Fever & Overdrive si carica 1.8× più velocemente!",
        accentHex = 0xFFFF8C24L,
        feverChargeMult = 1.80f
    ),
    CRYSTAL_CORE(
        title = "Nucleo Cristallino",
        shortBadge = "CRIT +15%",
        description = "+15% probabilità di Colpo Critico su ogni singolo tocco!",
        accentHex = 0xFFB56CFFL,
        bonusCritChance = 0.15f
    ),
    EXOTIC_BLOOM(
        title = "Fioritura Esotica",
        shortBadge = "RARE +45%",
        description = "Vegetazione mutante: +45% probabilità di carote speciali & rare!",
        accentHex = 0xFF1EE882L,
        carrotValueMult = 1.15
    );

    companion object {
        fun forPlanet(worldSeed: Long, planetIndex: Int): PlanetAnomaly {
            val rng = Random(worldSeed * 31337L + planetIndex * 104729L + 7L)
            return entries[rng.nextInt(entries.size)]
        }
    }
}

enum class EvolutionBranch(val title: String, val shortLabel: String) {
    LASER("Albero Laser & Armi", "LASER"),
    FLEET("Albero Flotta & Basi", "FLOTTA"),
    MUTATIONS("Economia & Mutazioni", "MUTAZ."),
    PRESTIGE("Albero Prestigio Cosmico", "PRESTIGIO")
}

enum class NodeCurrency {
    CASH,
    BIT_SHARDS,
    PRESTIGE_PTS
}

/**
 * Interactive Evolution Tree Node laid out on a normalized (row 0..2, col 0..2) skill-tree grid
 * with explicit parent dependencies so players unlock real branches!
 */
data class EvolutionNodeSpec(
    val id: String,
    val branch: EvolutionBranch,
    val currency: NodeCurrency,
    val title: String,
    val shortTitle: String,
    val description: String,
    val row: Int,                // 0 = root, 1 = mid tier, 2 = apex tier
    val col: Float,              // 0.0f .. 1.0f normalized horizontal position in tree
    val parentId: String? = null,
    val parentMinLevel: Int = 0,
    val maxLevel: Int = 15,
    val baseCost: Double = 10.0,
    val costGrowth: Double = 1.6,
    val effectFormatter: (Int) -> String
)

object EvolutionCatalog {
    // 5 new permanent bit-packed Mutation & Prestige nodes stored in KEY_LOADOUT_PACK bits 40..59 (0 extra Firestore keys!)
    const val MUT_CHAIN_DEPTH = "mut_chain_depth"
    const val MUT_AOE_FURY = "mut_aoe_fury"
    const val MUT_SHARD_LUCK = "mut_shard_luck"
    const val PT_OVERDRIVE_CORE = "pt_overdrive_core"
    const val PT_ANOMALY_MASTERY = "pt_anomaly_mastery"

    val bitPackedNodeIds: Set<String> = setOf(
        MUT_CHAIN_DEPTH,
        MUT_AOE_FURY,
        MUT_SHARD_LUCK,
        PT_OVERDRIVE_CORE,
        PT_ANOMALY_MASTERY
    )

    private fun bitShiftFor(id: String): Int = when (id) {
        MUT_CHAIN_DEPTH -> 40
        MUT_AOE_FURY -> 44
        MUT_SHARD_LUCK -> 48
        PT_OVERDRIVE_CORE -> 52
        PT_ANOMALY_MASTERY -> 56
        else -> -1
    }

    fun packedNodeLevel(upgrades: Map<String, Long>, id: String): Int {
        val shift = bitShiftFor(id)
        if (shift < 0) return 0
        val pack = upgrades[GameCatalog.KEY_LOADOUT_PACK] ?: 0L
        return ((pack ushr shift) and 0xFL).toInt()
    }

    fun withPackedNodeLevel(upgrades: Map<String, Long>, id: String, newLevel: Int): Map<String, Long> {
        val shift = bitShiftFor(id)
        if (shift < 0) return upgrades
        val next = upgrades.toMutableMap()
        val pack = next[GameCatalog.KEY_LOADOUT_PACK] ?: 0L
        val clamped = newLevel.coerceIn(0, 15).toLong()
        val mask = 0xFL shl shift
        next[GameCatalog.KEY_LOADOUT_PACK] = (pack and mask.inv()) or (clamped shl shift)
        return next
    }

    /** Milestone multiplier jumps at Lv.10 (×2), Lv.25 (×3), Lv.50 (×5) for real incremental power spikes! */
    fun milestoneMultiplier(level: Int): Double = when {
        level >= 50 -> 5.0
        level >= 25 -> 3.0
        level >= 10 -> 2.0
        else -> 1.0
    }

    fun nextMilestoneText(level: Int): String? = when {
        level < 10 -> "Prossimo Milestone Lv.10: ×2!"
        level < 25 -> "Prossimo Milestone Lv.25: ×3!"
        level < 50 -> "Prossimo Milestone Lv.50: ×5!"
        else -> "Milestone MAX (×5) attivo!"
    }

    // Effective gameplay bonuses from the 5 new packed nodes
    fun maxChainDepth(save: PlayerSave): Int = 1 + packedNodeLevel(save.upgrades, MUT_CHAIN_DEPTH).coerceIn(0, 3)
    fun chainDamageBonus(save: PlayerSave): Double = 1.0 + packedNodeLevel(save.upgrades, MUT_CHAIN_DEPTH) * 0.20
    fun aoeFuryMultiplier(save: PlayerSave): Double = 1.0 + packedNodeLevel(save.upgrades, MUT_AOE_FURY) * 0.25
    fun extraShardChance(save: PlayerSave): Float = (packedNodeLevel(save.upgrades, MUT_SHARD_LUCK) * 0.12f).coerceAtMost(0.85f)
    fun overdriveDurationSec(save: PlayerSave): Float = 7.5f + packedNodeLevel(save.upgrades, PT_OVERDRIVE_CORE) * 1.5f
    fun overdriveMultiplier(save: PlayerSave): Double = 2.4 + packedNodeLevel(save.upgrades, PT_OVERDRIVE_CORE) * 0.35
    fun anomalyMasteryMult(save: PlayerSave): Double = 1.0 + packedNodeLevel(save.upgrades, PT_ANOMALY_MASTERY) * 0.20

    val allNodes: List<EvolutionNodeSpec> = listOf(
        // ==================== 1. ALBERO LASER ====================
        EvolutionNodeSpec(
            id = GameCatalog.UP_DAMAGE,
            branch = EvolutionBranch.LASER,
            currency = NodeCurrency.CASH,
            title = "Nucleo Laser",
            shortTitle = "Danno",
            description = "Potenza base del raggio orbitale. Milestone ×2 a Lv.10, ×3 a Lv.25, ×5 a Lv.50!",
            row = 0, col = 0.50f,
            maxLevel = 200,
            effectFormatter = { lvl ->
                val ms = milestoneMultiplier(lvl)
                val base = NumberFormatter.formatCompact(GameCatalog.laserDamage(lvl) * ms, 1)
                if (ms > 1.0) "$base DMG (×${ms.toInt()})" else "$base DMG"
            }
        ),
        EvolutionNodeSpec(
            id = GameCatalog.UP_CRIT,
            branch = EvolutionBranch.LASER,
            currency = NodeCurrency.CASH,
            title = "Lente Critica",
            shortTitle = "Critico",
            description = "Aumenta probabilità e moltiplicatore dei colpi critici esplosivi.",
            row = 1, col = 0.24f,
            parentId = GameCatalog.UP_DAMAGE, parentMinLevel = 3,
            maxLevel = 60,
            effectFormatter = { lvl -> "${(GameCatalog.critChance(lvl) * 100f).toInt()}% • ×${String.format("%.1f", GameCatalog.critMultiplier(lvl))}" }
        ),
        EvolutionNodeSpec(
            id = GameCatalog.UP_RADIUS,
            branch = EvolutionBranch.LASER,
            currency = NodeCurrency.CASH,
            title = "Ampiezza Fascio",
            shortTitle = "Raggio",
            description = "Allarga il cerchio di estrazione per colpire più carote insieme.",
            row = 1, col = 0.76f,
            parentId = GameCatalog.UP_DAMAGE, parentMinLevel = 3,
            maxLevel = 45,
            effectFormatter = { lvl -> "Raggio +${lvl * 6}%" }
        ),
        EvolutionNodeSpec(
            id = GameCatalog.UP_SKILL_PULSE,
            branch = EvolutionBranch.LASER,
            currency = NodeCurrency.CASH,
            title = "Impulso Orbitale",
            shortTitle = "Impulso",
            description = "Abilità attiva: scarica un'onda d'urto su decine di carote vicine.",
            row = 2, col = 0.24f,
            parentId = GameCatalog.UP_CRIT, parentMinLevel = 3,
            maxLevel = 25,
            effectFormatter = { lvl -> if (lvl == 0) "Sblocca Abilità" else "${GameCatalog.pulseMaxTargets(lvl)} bersagli" }
        ),
        EvolutionNodeSpec(
            id = GameCatalog.UP_SKILL_OVERCLOCK,
            branch = EvolutionBranch.LASER,
            currency = NodeCurrency.CASH,
            title = "Overclock Sciame",
            shortTitle = "Overclock",
            description = "Abilità attiva: accelera laser e rover per secondi di pura furia.",
            row = 2, col = 0.76f,
            parentId = GameCatalog.UP_RADIUS, parentMinLevel = 3,
            maxLevel = 25,
            effectFormatter = { lvl -> if (lvl == 0) "Sblocca Abilità" else "×${String.format("%.1f", GameCatalog.overclockSpeedMult(lvl))} vel." }
        ),

        // ==================== 2. ALBERO FLOTTA ====================
        EvolutionNodeSpec(
            id = GameCatalog.UP_WORKERS,
            branch = EvolutionBranch.FLEET,
            currency = NodeCurrency.CASH,
            title = "Rover Raccoglitori",
            shortTitle = "Rover",
            description = "Unità autonome 3D che raccolgono carote continuamente sul pianeta.",
            row = 0, col = 0.50f,
            maxLevel = 60,
            effectFormatter = { lvl -> "$lvl unità" }
        ),
        EvolutionNodeSpec(
            id = GameCatalog.UP_SPEED,
            branch = EvolutionBranch.FLEET,
            currency = NodeCurrency.CASH,
            title = "Motori Turbo",
            shortTitle = "Velocità",
            description = "Accelera movimento e frequenza di scavo di tutta la flotta.",
            row = 1, col = 0.24f,
            parentId = GameCatalog.UP_WORKERS, parentMinLevel = 2,
            maxLevel = 60,
            effectFormatter = { lvl -> "×${String.format("%.2f", GameCatalog.workerSpeedMultiplier(lvl))}" }
        ),
        EvolutionNodeSpec(
            id = GameCatalog.UP_BASES,
            branch = EvolutionBranch.FLEET,
            currency = NodeCurrency.CASH,
            title = "Basi Planetarie",
            shortTitle = "Basi 3D",
            description = "Costruisce avamposti 3D sul globo che potenziano +15% tutta la flotta.",
            row = 1, col = 0.76f,
            parentId = GameCatalog.UP_WORKERS, parentMinLevel = 3,
            maxLevel = 28,
            effectFormatter = { lvl -> "$lvl basi (+${lvl * 15}%)" }
        ),
        EvolutionNodeSpec(
            id = GameCatalog.UP_DRILL_ROVERS,
            branch = EvolutionBranch.FLEET,
            currency = NodeCurrency.CASH,
            title = "Rover Trivella",
            shortTitle = "Trivelle",
            description = "Unità pesanti con trivella ad alto danno contro carote rare e dure.",
            row = 2, col = 0.24f,
            parentId = GameCatalog.UP_SPEED, parentMinLevel = 3,
            maxLevel = 40,
            effectFormatter = { lvl -> "$lvl trivelle" }
        ),
        EvolutionNodeSpec(
            id = GameCatalog.UP_DRONE_ROVERS,
            branch = EvolutionBranch.FLEET,
            currency = NodeCurrency.CASH,
            title = "Droni Orbitali",
            shortTitle = "Droni",
            description = "Droni veloci che sorvolano gli oceani per completare gli spicchi.",
            row = 2, col = 0.76f,
            parentId = GameCatalog.UP_BASES, parentMinLevel = 1,
            maxLevel = 40,
            effectFormatter = { lvl -> "$lvl droni" }
        ),

        // ==================== 3. ECONOMIA & MUTAZIONI (BIT-SHARD) ====================
        EvolutionNodeSpec(
            id = GameCatalog.UP_VALUE,
            branch = EvolutionBranch.MUTATIONS,
            currency = NodeCurrency.CASH,
            title = "Valore Raccolto",
            shortTitle = "Valore",
            description = "Aumenta i crediti guadagnati da ogni singola carota estirpata.",
            row = 0, col = 0.50f,
            maxLevel = 150,
            effectFormatter = { lvl -> "×${NumberFormatter.formatCompact(GameCatalog.valueMultiplier(lvl), 2)}" }
        ),
        EvolutionNodeSpec(
            id = GameCatalog.UP_SECTOR_BONUS,
            branch = EvolutionBranch.MUTATIONS,
            currency = NodeCurrency.CASH,
            title = "Premio Spicchi",
            shortTitle = "Spicchi",
            description = "Aumenta il premio esplosivo quando completi uno spicchio al 100%.",
            row = 1, col = 0.24f,
            parentId = GameCatalog.UP_VALUE, parentMinLevel = 3,
            maxLevel = 50,
            effectFormatter = { lvl -> "+${lvl * 22}% premio" }
        ),
        EvolutionNodeSpec(
            id = GameCatalog.UP_SKILL_MAGNET,
            branch = EvolutionBranch.MUTATIONS,
            currency = NodeCurrency.CASH,
            title = "Magnete Cosmico",
            shortTitle = "Magnete",
            description = "Abilità attiva: amplia il raggio e moltiplica i crediti raccolti.",
            row = 1, col = 0.76f,
            parentId = GameCatalog.UP_VALUE, parentMinLevel = 4,
            maxLevel = 25,
            effectFormatter = { lvl -> if (lvl == 0) "Sblocca Abilità" else "×${String.format("%.2f", GameCatalog.magnetCashMult(lvl))} $" }
        ),
        EvolutionNodeSpec(
            id = MUT_CHAIN_DEPTH,
            branch = EvolutionBranch.MUTATIONS,
            currency = NodeCurrency.BIT_SHARDS,
            title = "Catene Esplosive",
            shortTitle = "Catene",
            description = "PERMANENTE (💎): le carote speciali innescano altre carote speciali vicine (+1 rimbalzo & +20% danno catena)!",
            row = 2, col = 0.16f,
            parentId = GameCatalog.UP_SECTOR_BONUS, parentMinLevel = 1,
            maxLevel = 3,
            baseCost = 2.0, costGrowth = 2.5,
            effectFormatter = { lvl -> "${1 + lvl} rimbalzi • +${lvl * 20}%" }
        ),
        EvolutionNodeSpec(
            id = MUT_AOE_FURY,
            branch = EvolutionBranch.MUTATIONS,
            currency = NodeCurrency.BIT_SHARDS,
            title = "Furia Elementale",
            shortTitle = "Furia AOE",
            description = "PERMANENTE (💎): +25% danno a tutte le esplosioni di Fulmine, Magma, Plasma, Spore, Prisma e Supernova.",
            row = 2, col = 0.50f,
            parentId = GameCatalog.UP_VALUE, parentMinLevel = 5,
            maxLevel = 10,
            baseCost = 2.0, costGrowth = 1.85,
            effectFormatter = { lvl -> "+${lvl * 25}% AOE" }
        ),
        EvolutionNodeSpec(
            id = MUT_SHARD_LUCK,
            branch = EvolutionBranch.MUTATIONS,
            currency = NodeCurrency.BIT_SHARDS,
            title = "Pioggia Bit-Shard",
            shortTitle = "Fortuna 💎",
            description = "PERMANENTE (💎): +12% probabilità di ottenere Bit-Shard extra dalle carote speciali.",
            row = 2, col = 0.84f,
            parentId = GameCatalog.UP_SKILL_MAGNET, parentMinLevel = 1,
            maxLevel = 7,
            baseCost = 3.0, costGrowth = 2.0,
            effectFormatter = { lvl -> "+${lvl * 12}% drop 💎" }
        ),

        // ==================== 4. ALBERO PRESTIGIO COSMICO (PERMANENTE) ====================
        EvolutionNodeSpec(
            id = GameCatalog.PT_QUANTUM_YIELD,
            branch = EvolutionBranch.PRESTIGE,
            currency = NodeCurrency.PRESTIGE_PTS,
            title = "Nucleo Quantico",
            shortTitle = "Quantico",
            description = "PERMANENTE (⚡): +25% Danno Laser e +25% Crediti globali per ogni livello.",
            row = 0, col = 0.50f,
            maxLevel = 50,
            effectFormatter = { lvl -> "+${lvl * 25}% Globale" }
        ),
        EvolutionNodeSpec(
            id = GameCatalog.PT_SWARM_DRIVE,
            branch = EvolutionBranch.PRESTIGE,
            currency = NodeCurrency.PRESTIGE_PTS,
            title = "Motore Sciame",
            shortTitle = "Sciame ⚡",
            description = "PERMANENTE (⚡): +1 Rover gratis all'inizio di ogni partita e +18% velocità flotta.",
            row = 1, col = 0.24f,
            parentId = GameCatalog.PT_QUANTUM_YIELD, parentMinLevel = 1,
            maxLevel = 30,
            effectFormatter = { lvl -> "+$lvl Rover • +${lvl * 18}%" }
        ),
        EvolutionNodeSpec(
            id = GameCatalog.PT_MARKET_SURGE,
            branch = EvolutionBranch.PRESTIGE,
            currency = NodeCurrency.PRESTIGE_PTS,
            title = "Onda di Mercato",
            shortTitle = "Mercato ⚡",
            description = "PERMANENTE (⚡): aumenta la frequenza e il moltiplicatore del Mercato Caldo.",
            row = 1, col = 0.76f,
            parentId = GameCatalog.PT_QUANTUM_YIELD, parentMinLevel = 1,
            maxLevel = 30,
            effectFormatter = { lvl -> "+${lvl * 25}% Surge" }
        ),
        EvolutionNodeSpec(
            id = GameCatalog.PT_HYPER_START,
            branch = EvolutionBranch.PRESTIGE,
            currency = NodeCurrency.PRESTIGE_PTS,
            title = "Iper-Avvio",
            shortTitle = "Iper-Avvio",
            description = "PERMANENTE (⚡): parti con una montagna di crediti dopo ogni Prestigio!",
            row = 2, col = 0.16f,
            parentId = GameCatalog.PT_SWARM_DRIVE, parentMinLevel = 1,
            maxLevel = 25,
            effectFormatter = { lvl -> "×${NumberFormatter.formatCompact(1.9.pow(lvl), 1)} start $" }
        ),
        EvolutionNodeSpec(
            id = PT_OVERDRIVE_CORE,
            branch = EvolutionBranch.PRESTIGE,
            currency = NodeCurrency.PRESTIGE_PTS,
            title = "Nucleo Overdrive",
            shortTitle = "Overdrive",
            description = "PERMANENTE (⚡): la Frenesia al 100% Combo dura +1.5s e moltiplica +0.35× extra!",
            row = 2, col = 0.50f,
            parentId = GameCatalog.PT_QUANTUM_YIELD, parentMinLevel = 2,
            maxLevel = 10,
            baseCost = 18.0, costGrowth = 2.1,
            effectFormatter = { lvl -> "${String.format("%.1f", 7.5 + lvl * 1.5)}s • ×${String.format("%.1f", 2.4 + lvl * 0.35)}" }
        ),
        EvolutionNodeSpec(
            id = PT_ANOMALY_MASTERY,
            branch = EvolutionBranch.PRESTIGE,
            currency = NodeCurrency.PRESTIGE_PTS,
            title = "Dominio Anomalie",
            shortTitle = "Anomalie",
            description = "PERMANENTE (⚡): +20% Danno & Crediti extra da ogni Anomalia Planetaria!",
            row = 2, col = 0.84f,
            parentId = GameCatalog.PT_MARKET_SURGE, parentMinLevel = 1,
            maxLevel = 10,
            baseCost = 20.0, costGrowth = 2.2,
            effectFormatter = { lvl -> "+${lvl * 20}% Anomalie" }
        )
    )

    val nodesByBranch: Map<EvolutionBranch, List<EvolutionNodeSpec>> = allNodes.groupBy { it.branch }
    val nodeById: Map<String, EvolutionNodeSpec> = allNodes.associateBy { it.id }

    fun nodeLevel(save: PlayerSave, nodeId: String): Int {
        if (nodeId in bitPackedNodeIds) return packedNodeLevel(save.upgrades, nodeId)
        return save.upgradeLevel(nodeId)
    }

    fun isUnlocked(save: PlayerSave, node: EvolutionNodeSpec): Boolean {
        if (nodeLevel(save, node.id) > 0) return true
        val pId = node.parentId ?: return true
        return nodeLevel(save, pId) >= node.parentMinLevel
    }

    fun costForNextLevel(node: EvolutionNodeSpec, currentLevel: Int): Double {
        return when (node.currency) {
            NodeCurrency.CASH -> {
                val core = GameCatalog.coreUpgrades.firstOrNull { it.id == node.id }
                if (core != null) GameCatalog.upgradeCost(core, currentLevel)
                else node.baseCost * node.costGrowth.pow(currentLevel)
            }
            NodeCurrency.BIT_SHARDS -> kotlin.math.ceil(node.baseCost * node.costGrowth.pow(currentLevel))
            NodeCurrency.PRESTIGE_PTS -> {
                val pt = GameCatalog.prestigeTalents.firstOrNull { it.id == node.id }
                if (pt != null) GameCatalog.prestigeTalentCost(pt, currentLevel).toDouble()
                else kotlin.math.ceil(node.baseCost * node.costGrowth.pow(currentLevel))
            }
        }
    }

    fun canAffordAnyInBranch(save: PlayerSave, branch: EvolutionBranch): Boolean {
        return nodesByBranch[branch].orEmpty().any { node ->
            val lvl = nodeLevel(save, node.id)
            if (lvl >= node.maxLevel || !isUnlocked(save, node)) return@any false
            val cost = costForNextLevel(node, lvl)
            when (node.currency) {
                NodeCurrency.CASH -> save.cash >= cost
                NodeCurrency.BIT_SHARDS -> save.storedBitShards >= cost
                NodeCurrency.PRESTIGE_PTS -> save.quantumCores.toDouble() >= cost
            }
        }
    }
}
