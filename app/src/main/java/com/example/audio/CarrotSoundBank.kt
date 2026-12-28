package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import com.example.R
import kotlin.random.Random

/**
 * Polyphonic zero-latency SoundPool player backed by the seamless loop OGG pack + crisp pop accents.
 * Uses a true looping SoundPool stream (loop = -1) for continuous harvesting so rapid laser sweeping
 * sounds lush, seamless, and never choppy.
 */
class CarrotSoundBank(context: Context) {
    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(12)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val mainHandler = Handler(Looper.getMainLooper())

    private val continuousLoopId: Int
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

    private var activeHarvestLoopStreamId: Int = 0
    private var lastPopMs = 0L
    private var lastPowerMs = 0L

    private val stopHarvestLoopRunnable = Runnable {
        val sid = activeHarvestLoopStreamId
        if (sid != 0) {
            runCatching { pool.stop(sid) }
            activeHarvestLoopStreamId = 0
        }
    }

    init {
        val ctx = context.applicationContext
        continuousLoopId = pool.load(ctx, R.raw.sfx_loop_raccolta_continua_loop, 1)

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

        // New seamless loop-ready special carrot power OGGs!
        powerCryoId = pool.load(ctx, R.raw.sfx_loop_onda_criogenica_loop, 1)
        powerLightningId = pool.load(ctx, R.raw.sfx_loop_carota_fulmine_loop, 1)
        powerMagmaId = pool.load(ctx, R.raw.sfx_loop_carota_magmatica_loop, 1)
        powerSporeId = pool.load(ctx, R.raw.sfx_loop_carota_spore_tossiche_loop, 1)
        powerPlasmaId = pool.load(ctx, R.raw.sfx_loop_carota_al_plasma_loop, 1)
        powerVoidId = pool.load(ctx, R.raw.sfx_loop_carota_del_vuoto_loop, 1)
        powerPrismId = pool.load(ctx, R.raw.sfx_loop_carota_prismatica_loop, 1)
        powerSolarId = pool.load(ctx, R.raw.sfx_loop_carota_solare_orbitale_loop, 1)
        powerRoyalId = pool.load(ctx, R.raw.sfx_loop_carota_reale_doro_loop, 1)
        powerSupernovaId = pool.load(ctx, R.raw.sfx_loop_carota_supernova_loop, 1)
    }

    private fun keepHarvestLoopAlive() {
        mainHandler.removeCallbacks(stopHarvestLoopRunnable)
        if (activeHarvestLoopStreamId == 0) {
            val sid = pool.play(continuousLoopId, 0.56f, 0.56f, 2, -1, 1.0f)
            if (sid != 0) activeHarvestLoopStreamId = sid
        }
        mainHandler.postDelayed(stopHarvestLoopRunnable, 240L)
    }

    fun play(sfx: GameSfx): Boolean {
        val now = System.currentTimeMillis()
        return when (sfx) {
            GameSfx.LASER_TICK -> {
                keepHarvestLoopAlive()
                true
            }
            GameSfx.CARROT_POP -> {
                keepHarvestLoopAlive()
                if (now - lastPopMs < 135L) return true
                lastPopMs = now
                val id = harvestIds[Random.nextInt(harvestIds.size)]
                val rate = 0.95f + Random.nextFloat() * 0.14f
                pool.play(id, 0.44f, 0.44f, 1, 0, rate)
                true
            }
            GameSfx.CRIT_HIT -> {
                keepHarvestLoopAlive()
                if (now - lastPopMs < 110L) return true
                lastPopMs = now
                val id = if (Random.nextBoolean()) comboId else giantIds[Random.nextInt(giantIds.size)]
                val rate = 0.98f + Random.nextFloat() * 0.12f
                pool.play(id, 0.62f, 0.62f, 2, 0, rate)
                true
            }
            GameSfx.POWER_CRYO -> playPower(now, powerCryoId, 0.78f)
            GameSfx.POWER_LIGHTNING -> playPower(now, powerLightningId, 0.76f)
            GameSfx.POWER_MAGMA -> playPower(now, powerMagmaId, 0.80f)
            GameSfx.POWER_SPORE -> playPower(now, powerSporeId, 0.76f)
            GameSfx.POWER_PLASMA -> playPower(now, powerPlasmaId, 0.78f)
            GameSfx.POWER_VOID -> playPower(now, powerVoidId, 0.82f)
            GameSfx.POWER_PRISM -> playPower(now, powerPrismId, 0.78f)
            GameSfx.POWER_SOLAR -> playPower(now, powerSolarId, 0.80f)
            GameSfx.POWER_ROYAL -> playPower(now, powerRoyalId, 0.85f)
            GameSfx.POWER_SUPERNOVA -> playPower(now, powerSupernovaId, 0.92f)
            GameSfx.PLANET_EXPLOSION -> {
                pool.play(powerSupernovaId, 1.0f, 1.0f, 4, 0, 0.92f)
                pool.play(powerRoyalId, 0.82f, 0.82f, 3, 0, 1.0f)
                true
            }
            else -> false
        }
    }

    fun release() {
        mainHandler.removeCallbacks(stopHarvestLoopRunnable)
        val sid = activeHarvestLoopStreamId
        if (sid != 0) {
            runCatching { pool.stop(sid) }
            activeHarvestLoopStreamId = 0
        }
        runCatching { pool.release() }
    }

    private fun playPower(now: Long, soundId: Int, volume: Float): Boolean {
        if (now - lastPowerMs < 220L) return true
        lastPowerMs = now
        val rate = 0.96f + Random.nextFloat() * 0.08f
        pool.play(soundId, volume, volume, 3, 0, rate)
        return true
    }
}
