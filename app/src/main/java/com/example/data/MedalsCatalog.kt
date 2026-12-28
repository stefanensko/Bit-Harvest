package com.example.data

import android.content.Context
import com.example.game.CarrotTier

enum class MedalTier(val label: String, val accentHex: Long, val rimHex: Long) {
    BRONZE("BRONZO", 0xFFCD7F32L, 0xFFE8A86BL),
    SILVER("ARGENTO", 0xFFB8C7D9L, 0xFFE5EFFAL),
    GOLD("ORO", 0xFFFFD23FL, 0xFFFFEA8AL),
    PLATINUM("PLATINO", 0xFF3CE8FFL, 0xFFB5F7FFL)
}

data class MedalSpec(
    val id: String,
    val title: String,
    val description: String,
    val tier: MedalTier,
    val bonusLabel: String,
    val damageBonus: Double = 0.0,
    val cashBonus: Double = 0.0,
    val critBonus: Float = 0f,
    val targetValue: Double,
    val currentValueProvider: (PlayerSave) -> Double
) {
    fun progressFraction(save: PlayerSave): Float {
        if (targetValue <= 0.0) return 1f
        return (currentValueProvider(save) / targetValue).toFloat().coerceIn(0f, 1f)
    }

    fun isUnlocked(save: PlayerSave): Boolean = currentValueProvider(save) >= targetValue
}

object MedalsCatalog {

    val medals: List<MedalSpec> = listOf(
        MedalSpec(
            id = "m_harvest_100",
            title = "Prima Radice",
            description = "Estirpa 100 carote in totale.",
            tier = MedalTier.BRONZE,
            bonusLabel = "+3% Danno",
            damageBonus = 0.03,
            targetValue = 100.0,
            currentValueProvider = { it.totalHarvested }
        ),
        MedalSpec(
            id = "m_harvest_10k",
            title = "Mietitore Galattico",
            description = "Estirpa 10.000 carote in totale.",
            tier = MedalTier.SILVER,
            bonusLabel = "+6% Danno",
            damageBonus = 0.06,
            targetValue = 10_000.0,
            currentValueProvider = { it.totalHarvested }
        ),
        MedalSpec(
            id = "m_harvest_250k",
            title = "Leggenda del Raccolto",
            description = "Estirpa 250.000 carote in totale.",
            tier = MedalTier.GOLD,
            bonusLabel = "+12% Danno",
            damageBonus = 0.12,
            targetValue = 250_000.0,
            currentValueProvider = { it.totalHarvested }
        ),
        MedalSpec(
            id = "m_planet_1",
            title = "Esploratore Stellare",
            description = "Conquista il tuo primo pianeta al 100%.",
            tier = MedalTier.BRONZE,
            bonusLabel = "+4% Crediti",
            cashBonus = 0.04,
            targetValue = 1.0,
            currentValueProvider = { it.storedCrystalRoots }
        ),
        MedalSpec(
            id = "m_planet_5",
            title = "Conquistatore di Mondi",
            description = "Conquista 5 pianeti al 100%.",
            tier = MedalTier.SILVER,
            bonusLabel = "+8% Crediti",
            cashBonus = 0.08,
            targetValue = 5.0,
            currentValueProvider = { it.storedCrystalRoots }
        ),
        MedalSpec(
            id = "m_planet_20",
            title = "Imperatore dei 20 Mondi",
            description = "Conquista tutti i 20 pianeti della campagna!",
            tier = MedalTier.PLATINUM,
            bonusLabel = "+20% Danno & $",
            damageBonus = 0.20,
            cashBonus = 0.20,
            targetValue = 20.0,
            currentValueProvider = { it.storedCrystalRoots }
        ),
        MedalSpec(
            id = "m_boss_1",
            title = "Cacciatore di Boss",
            description = "Sconfiggi il tuo primo Boss Planetario.",
            tier = MedalTier.SILVER,
            bonusLabel = "+2% Critico",
            critBonus = 0.02f,
            targetValue = 1.0,
            currentValueProvider = { it.bestCombo.toDouble() }
        ),
        MedalSpec(
            id = "m_boss_5",
            title = "Flagello dei Titani",
            description = "Sconfiggi 5 Boss Planetari.",
            tier = MedalTier.GOLD,
            bonusLabel = "+4% Critico",
            critBonus = 0.04f,
            targetValue = 5.0,
            currentValueProvider = { it.bestCombo.toDouble() }
        ),
        MedalSpec(
            id = "m_codex_6",
            title = "Botanico Cosmico",
            description = "Scopri 6 specie diverse di carote nel Codex.",
            tier = MedalTier.SILVER,
            bonusLabel = "+6% Crediti",
            cashBonus = 0.06,
            targetValue = 6.0,
            currentValueProvider = { save ->
                CarrotTier.entries.count { GameCatalog.codexCount(save, it.ordinal) > 0L }.toDouble()
            }
        ),
        MedalSpec(
            id = "m_codex_12",
            title = "Enciclopedia Vivente",
            description = "Scopri tutte le 12 specie di carote nel Codex!",
            tier = MedalTier.PLATINUM,
            bonusLabel = "+15% Danno & $",
            damageBonus = 0.15,
            cashBonus = 0.15,
            targetValue = 12.0,
            currentValueProvider = { save ->
                CarrotTier.entries.count { GameCatalog.codexCount(save, it.ordinal) > 0L }.toDouble()
            }
        ),
        MedalSpec(
            id = "m_prestige_1",
            title = "Rinascita Quantica",
            description = "Esegui il tuo primo Prestigio Cosmico.",
            tier = MedalTier.BRONZE,
            bonusLabel = "+5% Danno & $",
            damageBonus = 0.05,
            cashBonus = 0.05,
            targetValue = 1.0,
            currentValueProvider = { it.hardForkCount.toDouble() }
        ),
        MedalSpec(
            id = "m_daily_champ",
            title = "Campione del Giorno",
            description = "Completa una Sfida Giornaliera entro il tempo limite.",
            tier = MedalTier.GOLD,
            bonusLabel = "+8% Crediti",
            cashBonus = 0.08,
            targetValue = 1.0,
            currentValueProvider = { if (it.upgradeLong(GameCatalog.KEY_DAILY_DONE_DAY) > 0L) 1.0 else 0.0 }
        )
    )

    fun unlockedCount(save: PlayerSave): Int = medals.count { it.isUnlocked(save) }

    fun totalDamageMultiplier(save: PlayerSave): Double =
        1.0 + medals.sumOf { if (it.isUnlocked(save)) it.damageBonus else 0.0 }

    fun totalCashMultiplier(save: PlayerSave): Double =
        1.0 + medals.sumOf { if (it.isUnlocked(save)) it.cashBonus else 0.0 }

    fun totalCritBonus(save: PlayerSave): Float =
        medals.sumOf { if (it.isUnlocked(save)) it.critBonus.toDouble() else 0.0 }.toFloat()
}

/**
 * Tracks the strict 1-attempt-per-day lock for the Daily Planet Challenge.
 * Once started today, the player gets ONE shot until tomorrow (UTC epochDay), even across app restarts.
 */
object DailyAttemptPrefs {
    private const val PREFS = "bitharvest_daily_prefs"
    private const val KEY_ATTEMPT_DAY = "daily_attempt_epoch_day"

    fun hasUsedTodayAttempt(context: Context, today: Long = GameCatalog.currentEpochDay()): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_ATTEMPT_DAY, -1L) >= today

    fun markAttemptUsedToday(context: Context, today: Long = GameCatalog.currentEpochDay()) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_ATTEMPT_DAY, today)
            .apply()
    }
}
