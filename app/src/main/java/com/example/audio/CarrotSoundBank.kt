package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.example.R
import kotlin.random.Random

/**
 * Polyphonic zero-latency SoundPool player backed by the real studio OGG carrot sound pack.
 * Adds subtle pitch variation and rate-limiting so rapid harvesting feels lush, crisp, and never harsh.
 */
class CarrotSoundBank(context: Context) {
    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(10)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val harvestIds: IntArray
    private val giantIds: IntArray
    private val comboId: Int
    private val powerCryoId: Int
    private val powerLightningId: Int
    private val powerMagmaId: Int
    private val powerSporeId: Int
    private val powerPlasmaId: Int
    private val powerVoidId: Int
    private val powerPrismId: Int
    private val powerSolarId: Int
    private val powerRoyalId: Int
    private val powerSupernovaId: Int

    private var lastPopMs = 0L
    private var lastPowerMs = 0L

    init {
        val ctx = context.applicationContext
        harvestIds = intArrayOf(
            pool.load(ctx, R.raw.sfx_classica_1, 1),
            pool.load(ctx, R.raw.sfx_classica_2, 1),
            pool.load(ctx, R.raw.sfx_classica_3, 1),
            pool.load(ctx, R.raw.sfx_classica_4, 1),
            pool.load(ctx, R.raw.sfx_succosa_1, 1),
            pool.load(ctx, R.raw.sfx_succosa_2, 1),
            pool.load(ctx, R.raw.sfx_succosa_3, 1),
            pool.load(ctx, R.raw.sfx_piccola_1, 1),
            pool.load(ctx, R.raw.sfx_piccola_2, 1),
            pool.load(ctx, R.raw.sfx_piccola_3, 1),
            pool.load(ctx, R.raw.sfx_cartoon_1, 1),
            pool.load(ctx, R.raw.sfx_cartoon_2, 1),
            pool.load(ctx, R.raw.sfx_cartoon_3, 1)
        )
        giantIds = intArrayOf(
            pool.load(ctx, R.raw.sfx_gigante_1, 1),
            pool.load(ctx, R.raw.sfx_gigante_2, 1),
            pool.load(ctx, R.raw.sfx_gigante_3, 1)
        )
        comboId = pool.load(ctx, R.raw.sfx_combo_multipla, 1)
        powerCryoId = pool.load(ctx, R.raw.sfx_onda_criogenica, 1)
        powerLightningId = pool.load(ctx, R.raw.sfx_carota_fulmine, 1)
        powerMagmaId = pool.load(ctx, R.raw.sfx_carota_magmatica, 1)
        powerSporeId = pool.load(ctx, R.raw.sfx_carota_spore_tossiche, 1)
        powerPlasmaId = pool.load(ctx, R.raw.sfx_carota_al_plasma, 1)
        powerVoidId = pool.load(ctx, R.raw.sfx_carota_del_vuoto, 1)
        powerPrismId = pool.load(ctx, R.raw.sfx_carota_prismatica, 1)
        powerSolarId = pool.load(ctx, R.raw.sfx_carota_solare_orbitale, 1)
        powerRoyalId = pool.load(ctx, R.raw.sfx_carota_reale_doro, 1)
        powerSupernovaId = pool.load(ctx, R.raw.sfx_carota_supernova, 1)
    }

    fun play(sfx: GameSfx): Boolean {
        val now = System.currentTimeMillis()
        return when (sfx) {
            GameSfx.CARROT_POP -> {
                if (now - lastPopMs < 55L) return true
                lastPopMs = now
                val id = harvestIds[Random.nextInt(harvestIds.size)]
                val rate = 0.94f + Random.nextFloat() * 0.16f
                pool.play(id, 0.72f, 0.72f, 1, 0, rate)
                true
            }
            GameSfx.CRIT_HIT -> {
                if (now - lastPopMs < 65L) return true
                lastPopMs = now
                val id = if (Random.nextBoolean()) comboId else giantIds[Random.nextInt(giantIds.size)]
                val rate = 0.98f + Random.nextFloat() * 0.14f
                pool.play(id, 0.78f, 0.78f, 2, 0, rate)
                true
            }
            GameSfx.POWER_CRYO -> playPower(now, powerCryoId, 0.82f)
            GameSfx.POWER_LIGHTNING -> playPower(now, powerLightningId, 0.80f)
            GameSfx.POWER_MAGMA -> playPower(now, powerMagmaId, 0.85f)
            GameSfx.POWER_SPORE -> playPower(now, powerSporeId, 0.80f)
            GameSfx.POWER_PLASMA -> playPower(now, powerPlasmaId, 0.82f)
            GameSfx.POWER_VOID -> playPower(now, powerVoidId, 0.85f)
            GameSfx.POWER_PRISM -> playPower(now, powerPrismId, 0.82f)
            GameSfx.POWER_SOLAR -> playPower(now, powerSolarId, 0.85f)
            GameSfx.POWER_ROYAL -> playPower(now, powerRoyalId, 0.90f)
            GameSfx.POWER_SUPERNOVA -> playPower(now, powerSupernovaId, 0.95f)
            GameSfx.PLANET_EXPLOSION -> {
                pool.play(powerSupernovaId, 1.0f, 1.0f, 4, 0, 0.92f)
                pool.play(powerRoyalId, 0.85f, 0.85f, 3, 0, 1.0f)
                true
            }
            else -> false
        }
    }

    private fun playPower(now: Long, soundId: Int, volume: Float): Boolean {
        if (now - lastPowerMs < 120L) return true
        lastPowerMs = now
        val rate = 0.95f + Random.nextFloat() * 0.10f
        pool.play(soundId, volume, volume, 3, 0, rate)
        return true
    }

    fun release() {
        runCatching { pool.release() }
    }
}
