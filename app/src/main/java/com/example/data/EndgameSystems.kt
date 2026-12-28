package com.example.data

import com.example.game.CarrotTier
import kotlin.random.Random

/**
 * 5 High-Impact Random Orbital Events that sweep across the planet every ~90-135s.
 */
enum class OrbitalEventType(
    val title: String,
    val badge: String,
    val description: String,
    val durationSec: Float,
    val accentHex: Long
) {
    QUANTUM_ECLIPSE(
        title = "ECLISSI QUANTICA",
        badge = "ECLISSI ×2.5 $",
        description = "Carote classiche ×2.5 crediti e poteri speciali +50% danno!",
        durationSec = 16f,
        accentHex = 0xFFB56CFFL
    ),
    METEOR_SWARM(
        title = "SCIAME DI METEORE",
        badge = "METEORE ×2",
        description = "Pioggia di capsule dorate ad alto jackpot sul pianeta!",
        durationSec = 18f,
        accentHex = 0xFFFFD23FL
    ),
    ION_STORM(
        title = "TEMPESTA IONICA",
        badge = "FULMINI +25% CRIT",
        description = "Fulmini orbitali colpiscono il suolo ogni secondo e +25% Critico!",
        durationSec = 15f,
        accentHex = 0xFF2CD8FFL
    ),
    ZERO_GRAVITY(
        title = "GRAVITÀ ZERO",
        badge = "ROVER +80% • +60% $",
        description = "Gravità azzerata: rover +80% velocità e +60% crediti!",
        durationSec = 16f,
        accentHex = 0xFF1EE882L
    ),
    CORE_FURY(
        title = "FURIA DEL NUCLEO",
        badge = "FEVER ×3 • +40% DMG",
        description = "La barra Fever si carica 3× più veloce e +40% Danno globale!",
        durationSec = 14f,
        accentHex = 0xFFFF5722L
    )
}

data class ActiveOrbitalEvent(
    val type: OrbitalEventType,
    val remainingSec: Float,
    val durationSec: Float
)

/**
 * Prof. Radice's Hybridization Lab: fuse 2 discovered Codex species using Bit-Shards
 * to activate a planet-wide experimental Carrot Hybrid!
 */
enum class CarrotHybridRecipe(
    val title: String,
    val ingredientA: CarrotTier,
    val ingredientB: CarrotTier,
    val shardCost: Int,
    val effectSummary: String,
    val accentHex: Long
) {
    VOLCANIC_STORM(
        title = "Tempesta Vulcanica",
        ingredientA = CarrotTier.MAGMA,
        ingredientB = CarrotTier.LIGHTNING,
        shardCost = 3,
        effectSummary = "Le esplosioni Magma scagliano anche fulmini su 3 carote vicine (+30% AOE)!",
        accentHex = 0xFFFF6B2BL
    ),
    CORROSIVE_FROST(
        title = "Gelo Corrosivo",
        ingredientA = CarrotTier.CRYO,
        ingredientB = CarrotTier.BIO_SPORE,
        shardCost = 3,
        effectSummary = "Le carote congelate subiscono ×2.2 danno e +25% danno da spore!",
        accentHex = 0xFF36F0B8L
    ),
    PLASMA_SINGULARITY(
        title = "Singolarità al Plasma",
        ingredientA = CarrotTier.PLASMA,
        ingredientB = CarrotTier.VOID,
        shardCost = 4,
        effectSummary = "+40% potenza a tutti i poteri speciali ad area e catene più letali!",
        accentHex = 0xFFC46BFFL
    ),
    GOLDEN_RAIN(
        title = "Pioggia Aurea",
        ingredientA = CarrotTier.SOLAR_RING,
        ingredientB = CarrotTier.ROYAL_GOLD,
        shardCost = 4,
        effectSummary = "+40% crediti da tutte le carote speciali e Fever +25% più veloce!",
        accentHex = 0xFFFFD23FL
    ),
    STELLAR_FISSION(
        title = "Fissione Stellare",
        ingredientA = CarrotTier.PRISM,
        ingredientB = CarrotTier.SUPERNOVA,
        shardCost = 5,
        effectSummary = "+1 Rimbalzo extra alle Reazioni a Catena e +20% probabilità Bit-Shard!",
        accentHex = 0xFFFF86E6L
    );

    fun isUnlockedInCodex(save: PlayerSave): Boolean =
        GameCatalog.codexCount(save, ingredientA.ordinal) > 0L &&
            GameCatalog.codexCount(save, ingredientB.ordinal) > 0L
}

enum class ContractKind {
    HARVEST_CARROTS,
    SPECIAL_CARROTS,
    COMPLETE_SECTORS,
    CHAIN_DETONATIONS,
    TRIGGER_OVERDRIVE
}

/**
 * Challenging dynamic contract tied to the current planet.
 * Completing & claiming generates a harder contract on the same planet!
 */
data class PlanetContract(
    val id: Long,
    val kind: ContractKind,
    val planetIndex: Int,
    val title: String,
    val target: Double,
    val progress: Double = 0.0,
    val rewardCash: Double,
    val rewardShards: Int,
    val rewardPrestige: Long
) {
    val isCompleted: Boolean get() = progress >= target
    val fraction: Float get() = if (target <= 0.0) 1f else (progress / target).toFloat().coerceIn(0f, 1f)
}

object ContractFactory {
    private var nextId = 1L

    fun generateSetForPlanet(planet: PlanetSpec, tierBoost: Int = 0): List<PlanetContract> {
        val kinds = listOf(
            ContractKind.HARVEST_CARROTS,
            ContractKind.COMPLETE_SECTORS,
            if (planet.index == 0) ContractKind.TRIGGER_OVERDRIVE else ContractKind.SPECIAL_CARROTS
        )
        return kinds.map { createOne(planet, it, tierBoost) }
    }

    fun generateNextForPlanet(planet: PlanetSpec, existingKinds: Set<ContractKind>, tierBoost: Int): PlanetContract {
        val pool = ContractKind.entries.filter {
            it !in existingKinds && (planet.index > 0 || it != ContractKind.CHAIN_DETONATIONS)
        }.ifEmpty { ContractKind.entries.toList() }
        val chosen = pool[Random.nextInt(pool.size)]
        return createOne(planet, chosen, tierBoost)
    }

    private fun createOne(planet: PlanetSpec, kind: ContractKind, boost: Int): PlanetContract {
        val mult = 1.0 + boost * 0.45
        val baseCash = planet.baseCarrotValue * planet.totalCarrots * 0.14 * mult
        val pName = planet.name
        return when (kind) {
            ContractKind.HARVEST_CARROTS -> {
                val target = (planet.totalCarrots * 0.22 * mult).coerceIn(650.0, planet.totalCarrots * 0.75)
                PlanetContract(
                    id = nextId++,
                    kind = kind,
                    planetIndex = planet.index,
                    title = "Estirpa ${NumberFormatter.formatCompact(target, 0)} carote su $pName",
                    target = target,
                    rewardCash = baseCash,
                    rewardShards = 2 + (boost / 2),
                    rewardPrestige = (planet.prestigePerPercent * 8L).coerceAtLeast(8L)
                )
            }
            ContractKind.SPECIAL_CARROTS -> {
                val target = ((55 + planet.index * 20) * mult).toInt().toDouble()
                PlanetContract(
                    id = nextId++,
                    kind = kind,
                    planetIndex = planet.index,
                    title = "Sradica ${target.toInt()} carote speciali su $pName",
                    target = target,
                    rewardCash = baseCash * 1.15,
                    rewardShards = 3 + (boost / 2),
                    rewardPrestige = (planet.prestigePerPercent * 10L).coerceAtLeast(10L)
                )
            }
            ContractKind.COMPLETE_SECTORS -> {
                val target = (3 + planet.index / 3 + boost).coerceAtMost(planet.totalGridCells - 1).toDouble()
                PlanetContract(
                    id = nextId++,
                    kind = kind,
                    planetIndex = planet.index,
                    title = "Conquista ${target.toInt()} spicchi al 100% su $pName",
                    target = target,
                    rewardCash = baseCash * 1.30,
                    rewardShards = 3 + (boost / 2),
                    rewardPrestige = (planet.prestigePerPercent * 12L).coerceAtLeast(12L)
                )
            }
            ContractKind.CHAIN_DETONATIONS -> {
                val target = ((14 + planet.index * 4) * mult).toInt().toDouble()
                PlanetContract(
                    id = nextId++,
                    kind = kind,
                    planetIndex = planet.index,
                    title = "Innesca ${target.toInt()} Reazioni a Catena su $pName",
                    target = target,
                    rewardCash = baseCash * 1.25,
                    rewardShards = 4 + (boost / 2),
                    rewardPrestige = (planet.prestigePerPercent * 14L).coerceAtLeast(14L)
                )
            }
            ContractKind.TRIGGER_OVERDRIVE -> {
                val target = (2 + boost).coerceAtMost(6).toDouble()
                PlanetContract(
                    id = nextId++,
                    kind = kind,
                    planetIndex = planet.index,
                    title = "Attiva Hyper-Overdrive ${target.toInt()} volte su $pName",
                    target = target,
                    rewardCash = baseCash * 1.20,
                    rewardShards = 3 + (boost / 2),
                    rewardPrestige = (planet.prestigePerPercent * 10L).coerceAtLeast(10L)
                )
            }
        }
    }
}
