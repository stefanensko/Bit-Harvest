package com.example.data

import kotlin.math.ceil
import kotlin.math.pow
import kotlin.random.Random

/**
 * Procedural planetary anomaly rolled deterministically from (worldSeed, planetIndex).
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
    LASER("Laser", "LASER"),
    FLEET("Flotta", "FLOTTA"),
    MUTATIONS("Economia", "ECON."),
    PRESTIGE("Prestigio", "PRESTIGIO")
}

enum class SkillTreeTab(val label: String) {
    EVOLUTION("Albero Evoluzione"),
    PRESTIGE("Albero Prestigio")
}

enum class NodeCurrency {
    CASH,
    BIT_SHARDS,
    PRESTIGE_PTS
}

enum class NodeIconKind {
    CORE, DAMAGE, CRIT, RADIUS, PULSE, OVERCLOCK,
    ROVER, SPEED, BASE, DRILL, DRONE,
    VALUE, SECTOR, MAGNET, CHAIN, FURY, SHARD,
    PRESTIGE, OVERDRIVE, ANOMALY, START_CASH
}

/**
 * Node in the pannable interconnected Skill Tree constellation.
 * Grid coordinates (gx, gy) are centered around (0, 0) so branches radiate outward in 4 directions!
 */
data class EvolutionNodeSpec(
    val id: String,
    val tab: SkillTreeTab,
    val branch: EvolutionBranch,
    val currency: NodeCurrency,
    val icon: NodeIconKind,
    val title: String,
    val shortTitle: String,
    val description: String,
    val gx: Float,                // Grid X around 0 (center)
    val gy: Float,                // Grid Y around 0 (center)
    val isKeystone: Boolean = false, // Diamond milestone node!
    val parentId: String? = null,
    val parentMinLevel: Int = 1,
    val maxLevel: Int = 5,
    val baseCost: Double = 10.0,
    val costGrowth: Double = 1.65,
    val packKey: String,          // evo_a, evo_b, or evo_p
    val packSlot: Int,            // 0..15 (4 bits each -> 0..15 levels)
    val effectFormatter: (Int) -> String
)

/** Aggregated gameplay modifiers computed cleanly from all 46 interconnected Skill Tree nodes. */
data class EvolutionTreeStats(
    val damageAddPct: Double = 0.0,
    val damageMult: Double = 1.0,
    val critChanceAdd: Float = 0f,
    val critMultAdd: Double = 0.0,
    val radiusLevels: Int = 0,
    val pulseLevel: Int = 0,
    val overclockLevel: Int = 0,
    val magnetLevel: Int = 0,
    val extraScouts: Int = 0,
    val extraDrillers: Int = 0,
    val extraDrones: Int = 0,
    val extraBases: Int = 0,
    val fleetSpeedMult: Double = 1.0,
    val fleetDamageMult: Double = 1.0,
    val valueMult: Double = 1.0,
    val sectorBonusAdd: Double = 0.0,
    val maxChainDepth: Int = 1,
    val aoeFuryMult: Double = 1.0,
    val extraShardChance: Float = 0f,
    val overdriveDurationAddSec: Float = 0f,
    val overdriveMultAdd: Double = 0.0,
    val anomalyMasteryMult: Double = 1.0,
    val startCashMult: Double = 1.0,
    val prestigeGainMult: Double = 1.0
)

object EvolutionCatalog {
    // 4 packed 64-bit keys × 10 slots × 6 bits each (levels 0..63), keeping total Firestore keys <= 23 <= 30!
    const val KEY_EVO_A = "evo_a"   // Cash Laser branch (slots 0..8)
    const val KEY_EVO_B = "evo_b"   // Cash Fleet branch (slots 0..6)
    const val KEY_EVO_C = "evo_c"   // Cash Economy (slots 0..5) + Permanent Bit-Shard Mutations (slots 6..9)
    const val KEY_EVO_P = "evo_p"   // Permanent Prestige Tree (slots 0..8)

    private const val BITS_PER_SLOT = 6
    private const val SLOT_MASK = 0x3FL

    val evoTreeNodes: List<EvolutionNodeSpec> = listOf(
        // ==================== CENTER ROOT ====================
        EvolutionNodeSpec(
            id = "e_core", tab = SkillTreeTab.EVOLUTION, branch = EvolutionBranch.LASER,
            currency = NodeCurrency.CASH, icon = NodeIconKind.CORE,
            title = "Innesco Laser", shortTitle = "Innesco",
            description = "Il cuore del tuo raggio estrattore. +14% Danno Laser per livello.",
            gx = 0f, gy = 0f, isKeystone = true,
            parentId = null, parentMinLevel = 0, maxLevel = 30,
            baseCost = 8.0, costGrowth = 1.38, packKey = KEY_EVO_A, packSlot = 0,
            effectFormatter = { l -> "+${l * 14}% DMG" }
        ),

        // ==================== NORTH BRANCH: LASER & CRIT (8 nodes) ====================
        EvolutionNodeSpec(
            id = "e_dmg1", tab = SkillTreeTab.EVOLUTION, branch = EvolutionBranch.LASER,
            currency = NodeCurrency.CASH, icon = NodeIconKind.DAMAGE,
            title = "Lente Focalizzata", shortTitle = "Danno I",
            description = "+16% Danno Laser per livello. Apre i rami di potenza superiore.",
            gx = 0f, gy = -1f, parentId = "e_core", parentMinLevel = 1, maxLevel = 30,
            baseCost = 20.0, costGrowth = 1.40, packKey = KEY_EVO_A, packSlot = 1,
            effectFormatter = { l -> "+${l * 16}% DMG" }
        ),
        EvolutionNodeSpec(
            id = "e_crit1", tab = SkillTreeTab.EVOLUTION, branch = EvolutionBranch.LASER,
            currency = NodeCurrency.CASH, icon = NodeIconKind.CRIT,
            title = "Impulso Critico", shortTitle = "Crit I",
            description = "+2% Probabilità Critico e +18% Danno Critico per livello.",
            gx = -1f, gy = -1.6f, parentId = "e_dmg1", parentMinLevel = 2, maxLevel = 18,
            baseCost = 45.0, costGrowth = 1.48, packKey = KEY_EVO_A, packSlot = 2,
            effectFormatter = { l -> "+${l * 2}% Crit" }
        ),
        EvolutionNodeSpec(
            id = "e_rad1", tab = SkillTreeTab.EVOLUTION, branch = EvolutionBranch.LASER,
            currency = NodeCurrency.CASH, icon = NodeIconKind.RADIUS,
            title = "Fascio Ampio", shortTitle = "Raggio I",
            description = "Allarga il cerchio del laser per colpire più carote insieme.",
            gx = 1f, gy = -1.6f, parentId = "e_dmg1", parentMinLevel = 2, maxLevel = 18,
            baseCost = 55.0, costGrowth = 1.50, packKey = KEY_EVO_A, packSlot = 3,
            effectFormatter = { l -> "+${l * 7}% Raggio" }
        ),
        EvolutionNodeSpec(
            id = "e_dmg_k1", tab = SkillTreeTab.EVOLUTION, branch = EvolutionBranch.LASER,
            currency = NodeCurrency.CASH, icon = NodeIconKind.DAMAGE,
            title = "Sovraccarico Ottico", shortTitle = "DMG ×1.75",
            description = "PIETRA MILIARE: moltiplica ×1.75 il Danno Laser per livello!",
            gx = 0f, gy = -2.4f, isKeystone = true, parentId = "e_dmg1", parentMinLevel = 4, maxLevel = 12,
            baseCost = 280.0, costGrowth = 2.65, packKey = KEY_EVO_A, packSlot = 4,
            effectFormatter = { l -> if (l == 0) "×1.75 DMG" else "×${NumberFormatter.formatCompact(1.75.pow(l), 1)}" }
        ),
        EvolutionNodeSpec(
            id = "e_pulse", tab = SkillTreeTab.EVOLUTION, branch = EvolutionBranch.LASER,
            currency = NodeCurrency.CASH, icon = NodeIconKind.PULSE,
            title = "Impulso Orbitale", shortTitle = "Impulso",
            description = "PIETRA MILIARE: sblocca e potenzia l'abilità attiva Impulso Orbitale!",
            gx = -1.8f, gy = -2.6f, isKeystone = true, parentId = "e_crit1", parentMinLevel = 2, maxLevel = 20,
            baseCost = 240.0, costGrowth = 1.65, packKey = KEY_EVO_A, packSlot = 5,
            effectFormatter = { l -> if (l == 0) "Sblocca" else "Lv.$l Impulso" }
        ),
        EvolutionNodeSpec(
            id = "e_overclock", tab = SkillTreeTab.EVOLUTION, branch = EvolutionBranch.LASER,
            currency = NodeCurrency.CASH, icon = NodeIconKind.OVERCLOCK,
            title = "Overclock Sciame", shortTitle = "Overclock",
            description = "PIETRA MILIARE: sblocca e potenzia l'abilità attiva Overclock!",
            gx = 1.8f, gy = -2.6f, isKeystone = true, parentId = "e_rad1", parentMinLevel = 2, maxLevel = 20,
            baseCost = 320.0, costGrowth = 1.68, packKey = KEY_EVO_A, packSlot = 6,
            effectFormatter = { l -> if (l == 0) "Sblocca" else "Lv.$l Overcl." }
        ),
        EvolutionNodeSpec(
            id = "e_crit2", tab = SkillTreeTab.EVOLUTION, branch = EvolutionBranch.LASER,
            currency = NodeCurrency.CASH, icon = NodeIconKind.CRIT,
            title = "Lama Quantica", shortTitle = "Crit II",
            description = "+2.5% Critico e +35% Moltiplicatore Critico per livello.",
            gx = -0.9f, gy = -3.4f, parentId = "e_dmg_k1", parentMinLevel = 1, maxLevel = 18,
            baseCost = 2_200.0, costGrowth = 1.58, packKey = KEY_EVO_A, packSlot = 7,
            effectFormatter = { l -> "+${String.format("%.1f", l * 2.5f)}% / +${l * 35}%" }
        ),
        EvolutionNodeSpec(
            id = "e_dmg_k2", tab = SkillTreeTab.EVOLUTION, branch = EvolutionBranch.LASER,
            currency = NodeCurrency.CASH, icon = NodeIconKind.DAMAGE,
            title = "Cannone Solare", shortTitle = "DMG ×2.3",
            description = "PIETRA MILIARE: moltiplica ×2.3 tutto il danno per livello!",
            gx = 0.9f, gy = -3.4f, isKeystone = true, parentId = "e_dmg_k1", parentMinLevel = 2, maxLevel = 10,
            baseCost = 14_000.0, costGrowth = 3.20, packKey = KEY_EVO_A, packSlot = 8,
            effectFormatter = { l -> if (l == 0) "×2.3 DMG" else "×${NumberFormatter.formatCompact(2.3.pow(l), 1)}" }
        ),

        // ==================== WEST BRANCH: FLOTTA & BASI (7 nodes in KEY_EVO_B) ====================
        EvolutionNodeSpec(
            id = "e_rover1", tab = SkillTreeTab.EVOLUTION, branch = EvolutionBranch.FLEET,
            currency = NodeCurrency.CASH, icon = NodeIconKind.ROVER,
            title = "Rover Raccoglitore", shortTitle = "Rover I",
            description = "Schiera +1 Rover autonomo 3D sulla superficie per livello.",
            gx = -1.2f, gy = 0f, parentId = "e_core", parentMinLevel = 1, maxLevel = 25,
            baseCost = 24.0, costGrowth = 1.44, packKey = KEY_EVO_B, packSlot = 0,
            effectFormatter = { l -> "+$l Rover" }
        ),
        EvolutionNodeSpec(
            id = "e_speed1", tab = SkillTreeTab.EVOLUTION, branch = EvolutionBranch.FLEET,
            currency = NodeCurrency.CASH, icon = NodeIconKind.SPEED,
            title = "Motori Ioni", shortTitle = "Velocità I",
            description = "+12% velocità di spostamento e scavo di tutta la flotta.",
            gx = -2.2f, gy = -0.7f, parentId = "e_rover1", parentMinLevel = 2, maxLevel = 25,
            baseCost = 65.0, costGrowth = 1.44, packKey = KEY_EVO_B, packSlot = 1,
            effectFormatter = { l -> "+${l * 12}% Vel." }
        ),
        EvolutionNodeSpec(
            id = "e_base1", tab = SkillTreeTab.EVOLUTION, branch = EvolutionBranch.FLEET,
            currency = NodeCurrency.CASH, icon = NodeIconKind.BASE,
            title = "Avamposti 3D", shortTitle = "Basi 3D",
            description = "PIETRA MILIARE: costruisce Basi 3D (+18% sinergia globale ognuna!).",
            gx = -2.2f, gy = 0.8f, isKeystone = true, parentId = "e_rover1", parentMinLevel = 2, maxLevel = 20,
            baseCost = 160.0, costGrowth = 1.62, packKey = KEY_EVO_B, packSlot = 2,
            effectFormatter = { l -> "$l Basi (+${l * 18}%)" }
        ),
        EvolutionNodeSpec(
            id = "e_drill", tab = SkillTreeTab.EVOLUTION, branch = EvolutionBranch.FLEET,
            currency = NodeCurrency.CASH, icon = NodeIconKind.DRILL,
            title = "Rover Trivella", shortTitle = "Trivelle",
            description = "PIETRA MILIARE: unità pesanti ad altissimo danno contro carote rare!",
            gx = -3.3f, gy = -1.1f, isKeystone = true, parentId = "e_speed1", parentMinLevel = 2, maxLevel = 20,
            baseCost = 380.0, costGrowth = 1.60, packKey = KEY_EVO_B, packSlot = 3,
            effectFormatter = { l -> "$l Trivelle" }
        ),
        EvolutionNodeSpec(
            id = "e_drone", tab = SkillTreeTab.EVOLUTION, branch = EvolutionBranch.FLEET,
            currency = NodeCurrency.CASH, icon = NodeIconKind.DRONE,
            title = "Droni Orbitali", shortTitle = "Droni",
            description = "PIETRA MILIARE: droni veloci che sorvolano oceani e colpiscono ad area!",
            gx = -3.3f, gy = 1.1f, isKeystone = true, parentId = "e_base1", parentMinLevel = 1, maxLevel = 20,
            baseCost = 580.0, costGrowth = 1.62, packKey = KEY_EVO_B, packSlot = 4,
            effectFormatter = { l -> "$l Droni" }
        ),
        EvolutionNodeSpec(
            id = "e_fleet_dmg", tab = SkillTreeTab.EVOLUTION, branch = EvolutionBranch.FLEET,
            currency = NodeCurrency.CASH, icon = NodeIconKind.ROVER,
            title = "Armatura Sciame", shortTitle = "Danno Flotta",
            description = "+28% danno inflitto da tutti i Rover, Trivelle e Droni!",
            gx = -3.4f, gy = 0f, parentId = "e_speed1", parentMinLevel = 3, maxLevel = 25,
            baseCost = 1_300.0, costGrowth = 1.52, packKey = KEY_EVO_B, packSlot = 5,
            effectFormatter = { l -> "+${l * 28}% Flotta" }
        ),
        EvolutionNodeSpec(
            id = "e_rover2", tab = SkillTreeTab.EVOLUTION, branch = EvolutionBranch.FLEET,
            currency = NodeCurrency.CASH, icon = NodeIconKind.ROVER,
            title = "Sciame Pesante", shortTitle = "Rover II",
            description = "+2 Rover autonomi extra per livello!",
            gx = -4.3f, gy = 0f, isKeystone = true, parentId = "e_fleet_dmg", parentMinLevel = 2, maxLevel = 15,
            baseCost = 12_000.0, costGrowth = 1.85, packKey = KEY_EVO_B, packSlot = 6,
            effectFormatter = { l -> "+${l * 2} Rover" }
        ),

        // ==================== EAST BRANCH: ECONOMIA & CREDITI (6 nodes in KEY_EVO_C slots 0..5) ====================
        EvolutionNodeSpec(
            id = "e_val1", tab = SkillTreeTab.EVOLUTION, branch = EvolutionBranch.MUTATIONS,
            currency = NodeCurrency.CASH, icon = NodeIconKind.VALUE,
            title = "Raffineria Radici", shortTitle = "Valore I",
            description = "+18% Crediti da ogni carota raccolta per livello.",
            gx = 1.2f, gy = 0f, parentId = "e_core", parentMinLevel = 1, maxLevel = 30,
            baseCost = 22.0, costGrowth = 1.40, packKey = KEY_EVO_C, packSlot = 0,
            effectFormatter = { l -> "+${l * 18}% $" }
        ),
        EvolutionNodeSpec(
            id = "e_sector1", tab = SkillTreeTab.EVOLUTION, branch = EvolutionBranch.MUTATIONS,
            currency = NodeCurrency.CASH, icon = NodeIconKind.SECTOR,
            title = "Premio Spicchi", shortTitle = "Spicchi",
            description = "+30% bonus crediti al completamento al 100% di ogni spicchio!",
            gx = 2.2f, gy = -0.7f, parentId = "e_val1", parentMinLevel = 2, maxLevel = 25,
            baseCost = 85.0, costGrowth = 1.45, packKey = KEY_EVO_C, packSlot = 1,
            effectFormatter = { l -> "+${l * 30}% Spicchio" }
        ),
        EvolutionNodeSpec(
            id = "e_magnet", tab = SkillTreeTab.EVOLUTION, branch = EvolutionBranch.MUTATIONS,
            currency = NodeCurrency.CASH, icon = NodeIconKind.MAGNET,
            title = "Magnete Cosmico", shortTitle = "Magnete",
            description = "PIETRA MILIARE: sblocca e potenzia l'abilità attiva Magnete!",
            gx = 2.2f, gy = 0.8f, isKeystone = true, parentId = "e_val1", parentMinLevel = 2, maxLevel = 20,
            baseCost = 260.0, costGrowth = 1.65, packKey = KEY_EVO_C, packSlot = 2,
            effectFormatter = { l -> if (l == 0) "Sblocca" else "Lv.$l Magnete" }
        ),
        EvolutionNodeSpec(
            id = "e_val_k1", tab = SkillTreeTab.EVOLUTION, branch = EvolutionBranch.MUTATIONS,
            currency = NodeCurrency.CASH, icon = NodeIconKind.VALUE,
            title = "Mercato Quantico", shortTitle = "Crediti ×1.85",
            description = "PIETRA MILIARE: moltiplica ×1.85 tutti i crediti per livello!",
            gx = 3.3f, gy = 0f, isKeystone = true, parentId = "e_val1", parentMinLevel = 4, maxLevel = 12,
            baseCost = 1_100.0, costGrowth = 2.75, packKey = KEY_EVO_C, packSlot = 3,
            effectFormatter = { l -> if (l == 0) "×1.85 $" else "×${NumberFormatter.formatCompact(1.85.pow(l), 1)}" }
        ),
        EvolutionNodeSpec(
            id = "e_val2", tab = SkillTreeTab.EVOLUTION, branch = EvolutionBranch.MUTATIONS,
            currency = NodeCurrency.CASH, icon = NodeIconKind.VALUE,
            title = "Estrazione Aurea", shortTitle = "Valore II",
            description = "+32% Crediti extra su tutte le carote per livello.",
            gx = 4.3f, gy = -0.6f, parentId = "e_val_k1", parentMinLevel = 1, maxLevel = 25,
            baseCost = 14_000.0, costGrowth = 1.54, packKey = KEY_EVO_C, packSlot = 4,
            effectFormatter = { l -> "+${l * 32}% $" }
        ),
        EvolutionNodeSpec(
            id = "e_rad2", tab = SkillTreeTab.EVOLUTION, branch = EvolutionBranch.LASER,
            currency = NodeCurrency.CASH, icon = NodeIconKind.RADIUS,
            title = "Onda Planetaria", shortTitle = "Raggio II",
            description = "Espande ulteriormente il raggio di raccolta del laser (+10%/lv).",
            gx = 4.3f, gy = 0.6f, parentId = "e_val_k1", parentMinLevel = 1, maxLevel = 15,
            baseCost = 22_000.0, costGrowth = 1.72, packKey = KEY_EVO_C, packSlot = 5,
            effectFormatter = { l -> "+${l * 10}% Raggio" }
        ),

        // ==================== SOUTH BRANCH: MUTAZIONI BIT-SHARD (4 permanent nodes in KEY_EVO_C slots 6..9) ====================
        EvolutionNodeSpec(
            id = "e_mut_root", tab = SkillTreeTab.EVOLUTION, branch = EvolutionBranch.MUTATIONS,
            currency = NodeCurrency.BIT_SHARDS, icon = NodeIconKind.FURY,
            title = "Furia Elementale", shortTitle = "Furia AOE",
            description = "PERMANENTE (💎): +25% danno a tutte le esplosioni delle carote speciali!",
            gx = 0f, gy = 1.2f, parentId = "e_core", parentMinLevel = 2, maxLevel = 20,
            baseCost = 2.0, costGrowth = 1.50, packKey = KEY_EVO_C, packSlot = 6,
            effectFormatter = { l -> "+${l * 25}% AOE" }
        ),
        EvolutionNodeSpec(
            id = "e_chain", tab = SkillTreeTab.EVOLUTION, branch = EvolutionBranch.MUTATIONS,
            currency = NodeCurrency.BIT_SHARDS, icon = NodeIconKind.CHAIN,
            title = "Catene Esplosive", shortTitle = "Catene +1",
            description = "PIETRA MILIARE (💎): +1 rimbalzo a catena tra carote speciali e +20% danno!",
            gx = -1.1f, gy = 2.1f, isKeystone = true, parentId = "e_mut_root", parentMinLevel = 1, maxLevel = 6,
            baseCost = 3.0, costGrowth = 2.15, packKey = KEY_EVO_C, packSlot = 7,
            effectFormatter = { l -> "${1 + l} rimbalzi" }
        ),
        EvolutionNodeSpec(
            id = "e_shard_luck", tab = SkillTreeTab.EVOLUTION, branch = EvolutionBranch.MUTATIONS,
            currency = NodeCurrency.BIT_SHARDS, icon = NodeIconKind.SHARD,
            title = "Pioggia Bit-Shard", shortTitle = "Drop 💎",
            description = "PERMANENTE (💎): +8% probabilità di Bit-Shard extra da carote speciali!",
            gx = 1.1f, gy = 2.1f, parentId = "e_mut_root", parentMinLevel = 1, maxLevel = 15,
            baseCost = 3.0, costGrowth = 1.55, packKey = KEY_EVO_C, packSlot = 8,
            effectFormatter = { l -> "+${l * 8}% 💎" }
        ),
        EvolutionNodeSpec(
            id = "e_mut_nova", tab = SkillTreeTab.EVOLUTION, branch = EvolutionBranch.MUTATIONS,
            currency = NodeCurrency.BIT_SHARDS, icon = NodeIconKind.FURY,
            title = "Risonanza Cosmica", shortTitle = "AOE ×1.6",
            description = "PIETRA MILIARE (💎): moltiplica ×1.6 la potenza di tutti i poteri speciali!",
            gx = 0f, gy = 2.9f, isKeystone = true, parentId = "e_mut_root", parentMinLevel = 3, maxLevel = 10,
            baseCost = 8.0, costGrowth = 2.10, packKey = KEY_EVO_C, packSlot = 9,
            effectFormatter = { l -> if (l == 0) "×1.6 AOE" else "×${NumberFormatter.formatCompact(1.6.pow(l), 1)}" }
        )
    )

    // ==================== PRESTIGE COSMIC TREE (9 interconnected permanent nodes in KEY_EVO_P) ====================
    val prestigeTreeNodes: List<EvolutionNodeSpec> = listOf(
        EvolutionNodeSpec(
            id = "p_root", tab = SkillTreeTab.PRESTIGE, branch = EvolutionBranch.PRESTIGE,
            currency = NodeCurrency.PRESTIGE_PTS, icon = NodeIconKind.PRESTIGE,
            title = "Nucleo Quantico", shortTitle = "Quantico",
            description = "PERMANENTE (⚡): +35% Danno e +35% Crediti globali per livello!",
            gx = 0f, gy = 0f, isKeystone = true,
            parentId = null, parentMinLevel = 0, maxLevel = 30,
            baseCost = 10.0, costGrowth = 1.48, packKey = KEY_EVO_P, packSlot = 0,
            effectFormatter = { l -> "+${l * 35}% Glob." }
        ),
        EvolutionNodeSpec(
            id = "p_swarm", tab = SkillTreeTab.PRESTIGE, branch = EvolutionBranch.PRESTIGE,
            currency = NodeCurrency.PRESTIGE_PTS, icon = NodeIconKind.ROVER,
            title = "Motore Sciame", shortTitle = "Sciame ⚡",
            description = "PERMANENTE (⚡): +1 Rover iniziale gratis e +20% velocità flotta!",
            gx = -1.4f, gy = -0.8f, parentId = "p_root", parentMinLevel = 1, maxLevel = 25,
            baseCost = 15.0, costGrowth = 1.52, packKey = KEY_EVO_P, packSlot = 1,
            effectFormatter = { l -> "+$l Rover" }
        ),
        EvolutionNodeSpec(
            id = "p_start", tab = SkillTreeTab.PRESTIGE, branch = EvolutionBranch.PRESTIGE,
            currency = NodeCurrency.PRESTIGE_PTS, icon = NodeIconKind.START_CASH,
            title = "Iper-Avvio", shortTitle = "Start $",
            description = "PIETRA MILIARE (⚡): parti con ×2.2 crediti in più dopo ogni Prestigio!",
            gx = -2.4f, gy = -1.6f, isKeystone = true, parentId = "p_swarm", parentMinLevel = 2, maxLevel = 20,
            baseCost = 35.0, costGrowth = 1.75, packKey = KEY_EVO_P, packSlot = 2,
            effectFormatter = { l -> "×${NumberFormatter.formatCompact(2.2.pow(l), 1)} $" }
        ),
        EvolutionNodeSpec(
            id = "p_overdrive", tab = SkillTreeTab.PRESTIGE, branch = EvolutionBranch.PRESTIGE,
            currency = NodeCurrency.PRESTIGE_PTS, icon = NodeIconKind.OVERDRIVE,
            title = "Nucleo Overdrive", shortTitle = "Overdrive",
            description = "PIETRA MILIARE (⚡): +1.5s durata e +0.4× moltiplicatore in Hyper-Overdrive!",
            gx = 0f, gy = -1.5f, isKeystone = true, parentId = "p_root", parentMinLevel = 2, maxLevel = 20,
            baseCost = 22.0, costGrowth = 1.62, packKey = KEY_EVO_P, packSlot = 3,
            effectFormatter = { l -> "+${l * 1.5}s / +${String.format("%.1f", l * 0.4)}×" }
        ),
        EvolutionNodeSpec(
            id = "p_anomaly", tab = SkillTreeTab.PRESTIGE, branch = EvolutionBranch.PRESTIGE,
            currency = NodeCurrency.PRESTIGE_PTS, icon = NodeIconKind.ANOMALY,
            title = "Dominio Anomalie", shortTitle = "Anomalie",
            description = "PERMANENTE (⚡): +25% Danno & Crediti da ogni Anomalia Planetaria!",
            gx = 1.4f, gy = -0.8f, parentId = "p_root", parentMinLevel = 1, maxLevel = 20,
            baseCost = 18.0, costGrowth = 1.58, packKey = KEY_EVO_P, packSlot = 4,
            effectFormatter = { l -> "+${l * 25}% Anom." }
        ),
        EvolutionNodeSpec(
            id = "p_prestige_gain", tab = SkillTreeTab.PRESTIGE, branch = EvolutionBranch.PRESTIGE,
            currency = NodeCurrency.PRESTIGE_PTS, icon = NodeIconKind.PRESTIGE,
            title = "Singolarità ⚡", shortTitle = "Bonus ⚡",
            description = "PIETRA MILIARE (⚡): +35% Punti Prestigio ottenuti ad ogni Prestigio!",
            gx = 2.4f, gy = -1.6f, isKeystone = true, parentId = "p_anomaly", parentMinLevel = 2, maxLevel = 20,
            baseCost = 45.0, costGrowth = 1.72, packKey = KEY_EVO_P, packSlot = 5,
            effectFormatter = { l -> "+${l * 35}% ⚡" }
        ),
        EvolutionNodeSpec(
            id = "p_crit_core", tab = SkillTreeTab.PRESTIGE, branch = EvolutionBranch.PRESTIGE,
            currency = NodeCurrency.PRESTIGE_PTS, icon = NodeIconKind.CRIT,
            title = "Lente Astrale", shortTitle = "Crit ⚡",
            description = "PERMANENTE (⚡): +2.5% Critico e +50% Danno Critico permanenti!",
            gx = -1.2f, gy = 1.1f, parentId = "p_root", parentMinLevel = 2, maxLevel = 20,
            baseCost = 25.0, costGrowth = 1.60, packKey = KEY_EVO_P, packSlot = 6,
            effectFormatter = { l -> "+${String.format("%.1f", l * 2.5f)}% / +${l * 50}%" }
        ),
        EvolutionNodeSpec(
            id = "p_value_core", tab = SkillTreeTab.PRESTIGE, branch = EvolutionBranch.PRESTIGE,
            currency = NodeCurrency.PRESTIGE_PTS, icon = NodeIconKind.VALUE,
            title = "Alchimia Stellare", shortTitle = "Valore ⚡",
            description = "PERMANENTE (⚡): +45% Crediti permanenti da tutte le fonti!",
            gx = 1.2f, gy = 1.1f, parentId = "p_root", parentMinLevel = 2, maxLevel = 25,
            baseCost = 25.0, costGrowth = 1.56, packKey = KEY_EVO_P, packSlot = 7,
            effectFormatter = { l -> "+${l * 45}% $" }
        ),
        EvolutionNodeSpec(
            id = "p_apex", tab = SkillTreeTab.PRESTIGE, branch = EvolutionBranch.PRESTIGE,
            currency = NodeCurrency.PRESTIGE_PTS, icon = NodeIconKind.CORE,
            title = "Ascensione Genesi", shortTitle = "GENESI ×2",
            description = "PIETRA MILIARE SUPREMA (⚡): ×2 Danno, ×2 Crediti e +1 Rimbalzo Catena!",
            gx = 0f, gy = 2.2f, isKeystone = true, parentId = "p_value_core", parentMinLevel = 2, maxLevel = 10,
            baseCost = 120.0, costGrowth = 2.60, packKey = KEY_EVO_P, packSlot = 8,
            effectFormatter = { l -> if (l == 0) "×2 Tutto" else "×${NumberFormatter.formatCompact(2.0.pow(l), 0)} Tutto" }
        )
    )

    val allNodes: List<EvolutionNodeSpec> = evoTreeNodes + prestigeTreeNodes
    val nodeById: Map<String, EvolutionNodeSpec> = allNodes.associateBy { it.id }

    fun nodesForTab(tab: SkillTreeTab): List<EvolutionNodeSpec> =
        if (tab == SkillTreeTab.EVOLUTION) evoTreeNodes else prestigeTreeNodes

    fun nodeLevel(save: PlayerSave, nodeId: String): Int {
        val node = nodeById[nodeId] ?: return 0
        val packed = save.upgradeLong(node.packKey)
        return ((packed ushr (node.packSlot * BITS_PER_SLOT)) and SLOT_MASK).toInt().coerceAtMost(node.maxLevel)
    }

    fun withNodeLevel(upgrades: Map<String, Long>, node: EvolutionNodeSpec, newLevel: Int): Map<String, Long> {
        val next = upgrades.toMutableMap()
        val shift = node.packSlot * BITS_PER_SLOT
        val mask = SLOT_MASK shl shift
        val cur = next[node.packKey] ?: 0L
        val clamped = newLevel.coerceIn(0, node.maxLevel.coerceAtMost(63)).toLong()
        next[node.packKey] = (cur and mask.inv()) or (clamped shl shift)
        return next
    }

    fun isParentMet(save: PlayerSave, node: EvolutionNodeSpec): Boolean {
        val pId = node.parentId ?: return true
        return nodeLevel(save, pId) >= node.parentMinLevel
    }

    fun isVisible(save: PlayerSave, node: EvolutionNodeSpec): Boolean {
        if (node.parentId == null) return true
        if (nodeLevel(save, node.id) > 0) return true
        val parent = nodeById[node.parentId] ?: return true
        return nodeLevel(save, parent.id) > 0 || isParentMet(save, parent)
    }

    fun isUnlocked(save: PlayerSave, node: EvolutionNodeSpec): Boolean {
        if (nodeLevel(save, node.id) > 0) return true
        return isParentMet(save, node)
    }

    fun costForNextLevel(node: EvolutionNodeSpec, currentLevel: Int): Double {
        val raw = node.baseCost * node.costGrowth.pow(currentLevel)
        return when (node.currency) {
            NodeCurrency.CASH -> raw
            NodeCurrency.BIT_SHARDS, NodeCurrency.PRESTIGE_PTS -> ceil(raw)
        }
    }

    fun canAfford(save: PlayerSave, node: EvolutionNodeSpec): Boolean {
        val lvl = nodeLevel(save, node.id)
        if (lvl >= node.maxLevel || !isUnlocked(save, node)) return false
        val cost = costForNextLevel(node, lvl)
        return when (node.currency) {
            NodeCurrency.CASH -> save.cash >= cost
            NodeCurrency.BIT_SHARDS -> save.storedBitShards >= cost
            NodeCurrency.PRESTIGE_PTS -> save.quantumCores.toDouble() >= cost
        }
    }

    fun canAffordAnyInTab(save: PlayerSave, tab: SkillTreeTab): Boolean =
        nodesForTab(tab).any { canAfford(save, it) }

    /** Reset only non-permanent (Cash) Evolution Tree nodes on Prestige, preserving Bit-Shard Mutations & Prestige Tree! */
    fun resetCashNodesOnPrestige(upgrades: MutableMap<String, Long>) {
        // Clear KEY_EVO_A and KEY_EVO_B completely; in KEY_EVO_C keep slots 6..9 (Bit-Shard Mutations, 6 bits each = 24 bits)
        upgrades.remove(KEY_EVO_A)
        upgrades.remove(KEY_EVO_B)
        val curC = upgrades[KEY_EVO_C] ?: 0L
        val keepMutationsMask = 0xFFFFFFL shl (6 * BITS_PER_SLOT) // slots 6,7,8,9 (24 bits)
        val preservedC = curC and keepMutationsMask
        if (preservedC != 0L) upgrades[KEY_EVO_C] = preservedC else upgrades.remove(KEY_EVO_C)
    }

    fun computeStats(save: PlayerSave): EvolutionTreeStats {
        fun lv(id: String): Int = nodeLevel(save, id)
        val core = lv("e_core")
        val dmg1 = lv("e_dmg1")
        val crit1 = lv("e_crit1")
        val rad1 = lv("e_rad1")
        val dmgK1 = lv("e_dmg_k1")
        val pulse = lv("e_pulse")
        val overclock = lv("e_overclock")
        val crit2 = lv("e_crit2")
        val dmgK2 = lv("e_dmg_k2")

        val rover1 = lv("e_rover1")
        val speed1 = lv("e_speed1")
        val base1 = lv("e_base1")
        val drill = lv("e_drill")
        val drone = lv("e_drone")
        val fleetDmg = lv("e_fleet_dmg")
        val rover2 = lv("e_rover2")

        val val1 = lv("e_val1")
        val sector1 = lv("e_sector1")
        val magnet = lv("e_magnet")
        val valK1 = lv("e_val_k1")
        val val2 = lv("e_val2")
        val rad2 = lv("e_rad2")

        val mutFury = lv("e_mut_root")
        val mutChain = lv("e_chain")
        val mutShard = lv("e_shard_luck")
        val mutNova = lv("e_mut_nova")

        val pRoot = lv("p_root")
        val pSwarm = lv("p_swarm")
        val pStart = lv("p_start")
        val pOverdrive = lv("p_overdrive")
        val pAnomaly = lv("p_anomaly")
        val pGain = lv("p_prestige_gain")
        val pCrit = lv("p_crit_core")
        val pVal = lv("p_value_core")
        val pApex = lv("p_apex")

        val dmgAdd = core * 0.14 + dmg1 * 0.16
        val dmgMult = 1.75.pow(dmgK1) * 2.30.pow(dmgK2) * (1.0 + pRoot * 0.35) * 2.0.pow(pApex)
        val valMult = (1.0 + val1 * 0.18 + val2 * 0.32) * 1.85.pow(valK1) *
            (1.0 + pRoot * 0.35) * (1.0 + pVal * 0.45) * 2.0.pow(pApex)

        return EvolutionTreeStats(
            damageAddPct = dmgAdd,
            damageMult = dmgMult,
            critChanceAdd = (crit1 * 0.02f + crit2 * 0.025f + pCrit * 0.025f).coerceAtMost(0.85f),
            critMultAdd = crit1 * 0.18 + crit2 * 0.35 + pCrit * 0.50,
            radiusLevels = rad1 + rad2 * 2,
            pulseLevel = pulse,
            overclockLevel = overclock,
            magnetLevel = magnet,
            extraScouts = rover1 + rover2 * 2 + pSwarm,
            extraDrillers = drill,
            extraDrones = drone,
            extraBases = base1,
            fleetSpeedMult = (1.0 + speed1 * 0.12) * (1.0 + pSwarm * 0.20),
            fleetDamageMult = (1.0 + fleetDmg * 0.28) * (1.0 + base1 * 0.18),
            valueMult = valMult,
            sectorBonusAdd = sector1 * 0.30,
            maxChainDepth = 1 + mutChain + (if (pApex > 0) 1 else 0),
            aoeFuryMult = (1.0 + mutFury * 0.25) * 1.6.pow(mutNova),
            extraShardChance = (mutShard * 0.08f).coerceAtMost(0.85f),
            overdriveDurationAddSec = pOverdrive * 1.5f,
            overdriveMultAdd = pOverdrive * 0.40,
            anomalyMasteryMult = 1.0 + pAnomaly * 0.25,
            startCashMult = 2.2.pow(pStart),
            prestigeGainMult = 1.0 + pGain * 0.35
        )
    }

    // Convenience wrappers used across ViewModel / HUD
    fun maxChainDepth(save: PlayerSave): Int = computeStats(save).maxChainDepth
    fun chainDamageBonus(save: PlayerSave): Double = 1.0 + nodeLevel(save, "e_chain") * 0.20
    fun aoeFuryMultiplier(save: PlayerSave): Double = computeStats(save).aoeFuryMult
    fun extraShardChance(save: PlayerSave): Float = computeStats(save).extraShardChance
    fun overdriveDurationSec(save: PlayerSave): Float = 7.5f + computeStats(save).overdriveDurationAddSec
    fun overdriveMultiplier(save: PlayerSave): Double = 2.2 + computeStats(save).overdriveMultAdd
    fun anomalyMasteryMult(save: PlayerSave): Double = computeStats(save).anomalyMasteryMult
}
