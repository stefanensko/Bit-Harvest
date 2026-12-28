package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

sealed interface AudioTrackMode {
    data object Menu : AudioTrackMode
    data class Planet(val themeId: Int) : AudioTrackMode
    data object Boss : AudioTrackMode
}

enum class GameSfx {
    LASER_TICK,
    CRIT_HIT,
    CARROT_POP,
    UPGRADE_BUY,
    SHIELD_BREAK,
    BOSS_VICTORY,
    PRESTIGE
}

data class AudioSettings(
    val musicEnabled: Boolean = true,
    val musicVolume: Float = 0.65f,
    val sfxEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true
)

class AudioSettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("bitharvest_audio_prefs", Context.MODE_PRIVATE)

    fun load(): AudioSettings = AudioSettings(
        musicEnabled = prefs.getBoolean("music_enabled", true),
        musicVolume = prefs.getFloat("music_volume", 0.65f).coerceIn(0f, 1f),
        sfxEnabled = prefs.getBoolean("sfx_enabled", true),
        hapticsEnabled = prefs.getBoolean("haptics_enabled", true)
    )

    fun save(settings: AudioSettings) {
        prefs.edit()
            .putBoolean("music_enabled", settings.musicEnabled)
            .putFloat("music_volume", settings.musicVolume.coerceIn(0f, 1f))
            .putBoolean("sfx_enabled", settings.sfxEnabled)
            .putBoolean("haptics_enabled", settings.hapticsEnabled)
            .apply()
    }
}

private data class PlanetMusicTheme(
    val bpm: Float,
    val rootMidi: Int,
    val scale: IntArray,
    val bassPattern: IntArray,
    val arpPattern: IntArray,
    val chordRoots: IntArray,
    val padWarmth: Float,
    val arpBright: Float,
    val bassDrive: Float
)

/** Pre-allocated mutable SFX voice slot — zero heap allocations inside the 24kHz synth loop. */
private class ActiveSfxVoice {
    @Volatile var active: Boolean = false
    var freqStart: Double = 440.0
    var freqDelta: Double = 0.0
    var invDurationSec: Double = 10.0
    var durationSec: Double = 0.1
    var volume: Double = 0.1
    var harmonics: Double = 0.2
    var ageSec: Double = 0.0
    var phase: Double = 0.0
}

/**
 * High-efficiency zero-allocation real-time stereo PCM procedural synth engine:
 *  - Precomputed 2048-sample sine LUT & 128-entry MIDI frequency table (zero pow/sin/exp/tanh in inner loop).
 *  - Chord/bass/arp frequencies computed once per 16th-note step (~8Hz) instead of 24,000 times/sec.
 *  - Fixed 12-voice SFX pool (zero GC churn) and automatic idle sleep when muted.
 */
class PlanetAudioEngine(initialSettings: AudioSettings = AudioSettings()) {

    @Volatile
    private var settings: AudioSettings = initialSettings

    @Volatile
    private var mode: AudioTrackMode = AudioTrackMode.Menu

    @Volatile
    private var appPaused = false

    private val running = AtomicBoolean(false)
    private var audioThread: Thread? = null
    private val sfxLock = Any()
    private val sfxPool = Array(MAX_SFX_VOICES) { ActiveSfxVoice() }
    private var lastLaserSfxMs = 0L

    fun updateSettings(next: AudioSettings) {
        settings = next
    }

    fun setMode(nextMode: AudioTrackMode) {
        mode = nextMode
    }

    private fun spawnVoice(
        freqStart: Double,
        freqEnd: Double,
        durationSec: Double,
        volume: Double,
        harmonics: Double
    ) {
        synchronized(sfxLock) {
            for (i in 0 until MAX_SFX_VOICES) {
                val slot = sfxPool[i]
                if (!slot.active) {
                    slot.freqStart = freqStart
                    slot.freqDelta = freqEnd - freqStart
                    slot.durationSec = durationSec
                    slot.invDurationSec = 1.0 / durationSec
                    slot.volume = volume
                    slot.harmonics = harmonics
                    slot.ageSec = 0.0
                    slot.phase = 0.0
                    slot.active = true
                    return
                }
            }
        }
    }

    fun playSfx(sfx: GameSfx) {
        if (!settings.sfxEnabled || appPaused) return
        val now = System.currentTimeMillis()
        if (sfx == GameSfx.LASER_TICK) {
            if (now - lastLaserSfxMs < 110L) return
            lastLaserSfxMs = now
        }

        when (sfx) {
            GameSfx.LASER_TICK -> {
                spawnVoice(620.0, 420.0, 0.065, 0.11, 0.35)
            }
            GameSfx.CARROT_POP -> {
                spawnVoice(460.0, 880.0, 0.085, 0.14, 0.25)
            }
            GameSfx.CRIT_HIT -> {
                spawnVoice(920.0, 1480.0, 0.14, 0.20, 0.45)
                spawnVoice(1380.0, 1840.0, 0.12, 0.12, 0.20)
            }
            GameSfx.UPGRADE_BUY -> {
                spawnVoice(523.25, 783.99, 0.16, 0.18, 0.30)
                spawnVoice(659.25, 1046.5, 0.20, 0.14, 0.20)
            }
            GameSfx.SHIELD_BREAK -> {
                spawnVoice(340.0, 110.0, 0.32, 0.28, 0.70)
                spawnVoice(1180.0, 560.0, 0.24, 0.18, 0.40)
            }
            GameSfx.BOSS_VICTORY -> {
                spawnVoice(523.25, 1046.5, 0.48, 0.24, 0.35)
                spawnVoice(659.25, 1318.5, 0.52, 0.18, 0.30)
                spawnVoice(783.99, 1567.98, 0.56, 0.16, 0.25)
            }
            GameSfx.PRESTIGE -> {
                spawnVoice(220.0, 880.0, 0.55, 0.24, 0.45)
                spawnVoice(440.0, 1320.0, 0.62, 0.18, 0.30)
            }
        }
    }

    fun start() {
        if (!running.compareAndSet(false, true)) return
        audioThread = Thread({ runSynthLoop() }, "BitHarvestAudioEngine").apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY
            start()
        }
    }

    fun onAppPause() {
        appPaused = true
    }

    fun onAppResume() {
        appPaused = false
        if (!running.get()) start()
    }

    fun release() {
        running.set(false)
        audioThread?.interrupt()
        audioThread = null
        synchronized(sfxLock) {
            for (i in 0 until MAX_SFX_VOICES) {
                sfxPool[i].active = false
            }
        }
    }

    private fun runSynthLoop() {
        val sampleRate = 24_000
        val minBufBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(minBufBytes * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Throwable) {
            running.set(false)
            return
        }

        try {
            track.play()
        } catch (_: Throwable) {
            runCatching { track.release() }
            running.set(false)
            return
        }

        val framesPerChunk = 600 // 25ms stereo chunks
        val pcm = ShortArray(framesPerChunk * 2)
        val dt = 1.0 / sampleRate
        val phaseScale = SIN_LUT_SIZE.toDouble() / sampleRate // phase in LUT units [0, SIN_LUT_SIZE)
        val lfoInc = 0.18 * phaseScale

        var beatClock = 0.0
        var bassPhase = 0.0
        var arpPhase = 0.0
        var padPhase1 = 0.0
        var padPhase2 = 0.0
        var padPhase3 = 0.0
        var lfoPhase = 0.0
        var smoothGain = 0.0

        // Step-cached oscillator increments & envelopes (recomputed only ~8x/sec!)
        var lastStepIndex = -1
        var lastThemeRef: PlanetMusicTheme? = null
        var padInc1 = 0.0
        var padInc2 = 0.0
        var padInc3 = 0.0
        var bassInc = 0.0
        var arpInc = 0.0
        var bassEnv = 0.0
        var arpEnv = 0.0
        var bassDecay = 0.999
        var arpDecay = 0.999
        var arpPanL = 0.775
        var arpPanR = 0.775

        while (running.get()) {
            if (appPaused) {
                try {
                    Thread.sleep(80)
                } catch (_: InterruptedException) {
                    break
                }
                continue
            }

            val curSettings = settings
            val targetMusicGain = if (curSettings.musicEnabled) curSettings.musicVolume.toDouble() * 0.42 else 0.0
            val sfxEnabled = curSettings.sfxEnabled

            var anySfxActive = false
            if (sfxEnabled) {
                for (i in 0 until MAX_SFX_VOICES) {
                    if (sfxPool[i].active) {
                        anySfxActive = true
                        break
                    }
                }
            }

            // Sleep cleanly when completely silent (zero CPU burn when muted!)
            if (smoothGain <= 0.0008 && targetMusicGain == 0.0 && !anySfxActive) {
                try {
                    Thread.sleep(40)
                } catch (_: InterruptedException) {
                    break
                }
                continue
            }

            val theme = themeForMode(mode)
            val beatsPerSec = theme.bpm / 60.0
            val beatStepDt = beatsPerSec * dt
            if (theme !== lastThemeRef) {
                lastThemeRef = theme
                lastStepIndex = -1
                val stepRate = beatsPerSec * 4.0
                bassDecay = exp(-5.2 * stepRate * dt)
                arpDecay = exp(-8.5 * stepRate * dt)
            }

            val padWarmth = theme.padWarmth * 0.25
            val bassDrive = theme.bassDrive * 0.45
            val arpBright = theme.arpBright * 0.32
            val lut = SIN_LUT

            for (i in 0 until framesPerChunk) {
                smoothGain += (targetMusicGain - smoothGain) * 0.002
                beatClock += beatStepDt

                val stepIndex = (beatClock * 4.0).toInt()
                if (stepIndex != lastStepIndex) {
                    lastStepIndex = stepIndex
                    val barIndex = (stepIndex / 16) % theme.chordRoots.size
                    val chordDegree = theme.chordRoots[barIndex]

                    val rootMidi = theme.rootMidi + scaleOffset(theme.scale, chordDegree)
                    val thirdMidi = theme.rootMidi + scaleOffset(theme.scale, chordDegree + 2)
                    val fifthMidi = theme.rootMidi + scaleOffset(theme.scale, chordDegree + 4)

                    padInc1 = midiToHz(rootMidi) * phaseScale
                    padInc2 = midiToHz(thirdMidi) * phaseScale
                    padInc3 = midiToHz(fifthMidi) * phaseScale

                    val bassDeg = theme.bassPattern[stepIndex % theme.bassPattern.size]
                    if (bassDeg >= 0) {
                        val bassMidi = theme.rootMidi - 12 + scaleOffset(theme.scale, chordDegree + bassDeg)
                        bassInc = midiToHz(bassMidi) * phaseScale
                        bassEnv = 1.0
                    } else {
                        bassEnv = 0.0
                    }

                    val arpDeg = theme.arpPattern[stepIndex % theme.arpPattern.size]
                    if (arpDeg >= 0) {
                        val arpMidi = theme.rootMidi + 12 + scaleOffset(theme.scale, chordDegree + arpDeg)
                        arpInc = midiToHz(arpMidi) * phaseScale
                        arpEnv = 1.0
                    } else {
                        arpEnv = 0.0
                    }

                    val pan = 0.5 + 0.32 * lut[((stepIndex * 0.85 * RAD_TO_LUT).toInt()) and SIN_LUT_MASK]
                    arpPanL = 1.0 - pan * 0.45
                    arpPanR = 0.55 + pan * 0.45
                }

                var mixL = 0.0
                var mixR = 0.0

                if (smoothGain > 0.0008) {
                    padPhase1 += padInc1
                    if (padPhase1 >= SIN_LUT_SIZE) padPhase1 -= SIN_LUT_SIZE
                    padPhase2 += padInc2
                    if (padPhase2 >= SIN_LUT_SIZE) padPhase2 -= SIN_LUT_SIZE
                    padPhase3 += padInc3
                    if (padPhase3 >= SIN_LUT_SIZE) padPhase3 -= SIN_LUT_SIZE
                    lfoPhase += lfoInc
                    if (lfoPhase >= SIN_LUT_SIZE) lfoPhase -= SIN_LUT_SIZE

                    val p1i = padPhase1.toInt()
                    val lfo = (0.72 + 0.28 * lut[lfoPhase.toInt() and SIN_LUT_MASK]) * 0.24
                    val pad1 = lut[p1i and SIN_LUT_MASK] + padWarmth * lut[(p1i shl 1) and SIN_LUT_MASK]
                    val pad2 = lut[(padPhase2.toInt() + 130) and SIN_LUT_MASK]
                    val pad3 = lut[(padPhase3.toInt() + 358) and SIN_LUT_MASK]
                    val padL = (pad1 * 0.55 + pad2 * 0.40 + pad3 * 0.25) * lfo
                    val padR = (pad1 * 0.55 + pad2 * 0.25 + pad3 * 0.40) * lfo

                    var bassSig = 0.0
                    if (bassEnv > 0.002) {
                        bassPhase += bassInc
                        if (bassPhase >= SIN_LUT_SIZE) bassPhase -= SIN_LUT_SIZE
                        val bi = bassPhase.toInt()
                        val bassRaw = (lut[bi and SIN_LUT_MASK] + bassDrive * lut[(bi shl 1) and SIN_LUT_MASK]) * 1.4
                        bassSig = (bassRaw / (1.0 + abs(bassRaw))) * bassEnv * 0.34
                        bassEnv *= bassDecay
                    }

                    var arpSig = 0.0
                    if (arpEnv > 0.002) {
                        arpPhase += arpInc
                        if (arpPhase >= SIN_LUT_SIZE) arpPhase -= SIN_LUT_SIZE
                        val ai = arpPhase.toInt()
                        arpSig = (lut[ai and SIN_LUT_MASK] + arpBright * lut[(ai * 3) and SIN_LUT_MASK]) * arpEnv * 0.21
                        arpEnv *= arpDecay
                    }

                    mixL += (padL + bassSig + arpSig * arpPanL) * smoothGain
                    mixR += (padR + bassSig + arpSig * arpPanR) * smoothGain
                }

                if (anySfxActive && sfxEnabled) {
                    var stillAny = false
                    for (vi in 0 until MAX_SFX_VOICES) {
                        val v = sfxPool[vi]
                        if (!v.active) continue
                        v.ageSec += dt
                        if (v.ageSec >= v.durationSec) {
                            v.active = false
                            continue
                        }
                        stillAny = true
                        val t = v.ageSec * v.invDurationSec
                        val oneMinusT = 1.0 - t
                        val env = oneMinusT * oneMinusT
                        val freq = v.freqStart + v.freqDelta * t
                        v.phase += freq * phaseScale
                        if (v.phase >= SIN_LUT_SIZE) v.phase -= SIN_LUT_SIZE
                        val pi = v.phase.toInt()
                        val sig = (lut[pi and SIN_LUT_MASK] + v.harmonics * lut[(pi shl 1) and SIN_LUT_MASK]) * env * v.volume
                        mixL += sig
                        mixR += sig
                    }
                    anySfxActive = stillAny
                }

                // Fast rational soft-clip limiter: x / (1 + |x|) — warm saturation with zero transcendental calls
                val outL = ((mixL / (1.0 + abs(mixL))) * 32000.0).toInt().coerceIn(-32767, 32767).toShort()
                val outR = ((mixR / (1.0 + abs(mixR))) * 32000.0).toInt().coerceIn(-32767, 32767).toShort()
                pcm[i shl 1] = outL
                pcm[(i shl 1) + 1] = outR
            }

            try {
                track.write(pcm, 0, pcm.size)
            } catch (_: Throwable) {
                break
            }
        }

        runCatching { track.stop() }
        runCatching { track.release() }
    }

    private fun scaleOffset(scale: IntArray, degree: Int): Int {
        val len = scale.size
        val oct = Math.floorDiv(degree, len)
        val idx = Math.floorMod(degree, len)
        return oct * 12 + scale[idx]
    }

    private fun midiToHz(midi: Int): Double = MIDI_HZ_TABLE[midi.coerceIn(0, 127)]

    private fun themeForMode(m: AudioTrackMode): PlanetMusicTheme = when (m) {
        AudioTrackMode.Menu -> MENU_THEME
        AudioTrackMode.Boss -> BOSS_THEME
        is AudioTrackMode.Planet -> PLANET_THEMES[Math.floorMod(m.themeId, PLANET_THEMES.size)]
    }

    companion object {
        private const val MAX_SFX_VOICES = 12
        private const val SIN_LUT_SIZE = 2048
        private const val SIN_LUT_MASK = SIN_LUT_SIZE - 1
        private const val RAD_TO_LUT = SIN_LUT_SIZE / (2.0 * PI)

        private val SIN_LUT = DoubleArray(SIN_LUT_SIZE) { i ->
            sin(2.0 * PI * i / SIN_LUT_SIZE)
        }

        private val MIDI_HZ_TABLE = DoubleArray(128) { midi ->
            440.0 * 2.0.pow((midi - 69) / 12.0)
        }

        private val SCALE_LYDIAN = intArrayOf(0, 2, 4, 6, 7, 9, 11)
        private val SCALE_DORIAN = intArrayOf(0, 2, 3, 5, 7, 9, 10)
        private val SCALE_PHRYGIAN_DOM = intArrayOf(0, 1, 4, 5, 7, 8, 10)
        private val SCALE_AEOLIAN = intArrayOf(0, 2, 3, 5, 7, 8, 10)
        private val SCALE_HARMONIC_MINOR = intArrayOf(0, 2, 3, 5, 7, 8, 11)
        private val SCALE_PENTATONIC = intArrayOf(0, 2, 4, 7, 9)

        private val MENU_THEME = PlanetMusicTheme(
            bpm = 78f,
            rootMidi = 50,
            scale = SCALE_LYDIAN,
            bassPattern = intArrayOf(0, -1, -1, -1, 0, -1, -1, -1, 4, -1, -1, -1, 2, -1, -1, -1),
            arpPattern = intArrayOf(0, -1, 2, -1, 4, -1, 6, -1, 7, -1, 4, -1, 2, -1, 4, -1),
            chordRoots = intArrayOf(0, 4, 5, 3),
            padWarmth = 0.55f,
            arpBright = 0.35f,
            bassDrive = 0.25f
        )

        private val BOSS_THEME = PlanetMusicTheme(
            bpm = 138f,
            rootMidi = 45,
            scale = SCALE_HARMONIC_MINOR,
            bassPattern = intArrayOf(0, 0, -1, 0, 0, -1, 7, 0, 0, 0, -1, 3, 5, -1, 4, -1),
            arpPattern = intArrayOf(0, 4, 7, 6, 4, 7, 9, 7, 0, 3, 7, 6, 4, 2, 1, 0),
            chordRoots = intArrayOf(0, 5, 3, 4),
            padWarmth = 0.70f,
            arpBright = 0.80f,
            bassDrive = 0.90f
        )

        private val PLANET_THEMES = listOf(
            PlanetMusicTheme(
                bpm = 96f,
                rootMidi = 48,
                scale = SCALE_LYDIAN,
                bassPattern = intArrayOf(0, -1, -1, 0, -1, -1, 4, -1, 0, -1, -1, 2, -1, 4, -1, -1),
                arpPattern = intArrayOf(0, 2, 4, 7, 4, 2, 6, 4, 0, 4, 7, 9, 7, 4, 2, -1),
                chordRoots = intArrayOf(0, 4, 5, 2),
                padWarmth = 0.45f, arpBright = 0.38f, bassDrive = 0.30f
            ),
            PlanetMusicTheme(
                bpm = 102f,
                rootMidi = 50,
                scale = SCALE_PHRYGIAN_DOM,
                bassPattern = intArrayOf(0, -1, 0, -1, -1, 0, 4, -1, 0, -1, 1, -1, 0, -1, 4, -1),
                arpPattern = intArrayOf(0, 1, 4, 5, 4, 1, 0, -1, 4, 5, 7, 5, 4, 2, 1, -1),
                chordRoots = intArrayOf(0, 1, 4, 0),
                padWarmth = 0.60f, arpBright = 0.50f, bassDrive = 0.45f
            ),
            PlanetMusicTheme(
                bpm = 88f,
                rootMidi = 54,
                scale = SCALE_DORIAN,
                bassPattern = intArrayOf(0, -1, -1, -1, 0, -1, 4, -1, -1, -1, 2, -1, 4, -1, -1, -1),
                arpPattern = intArrayOf(0, -1, 4, 7, 9, -1, 7, 4, 2, -1, 6, 9, 7, -1, 4, -1),
                chordRoots = intArrayOf(0, 3, 5, 2),
                padWarmth = 0.25f, arpBright = 0.72f, bassDrive = 0.20f
            ),
            PlanetMusicTheme(
                bpm = 116f,
                rootMidi = 40,
                scale = SCALE_AEOLIAN,
                bassPattern = intArrayOf(0, 0, -1, 0, 2, -1, 0, -1, 0, 0, -1, 4, 3, -1, 2, -1),
                arpPattern = intArrayOf(0, 4, 7, 4, 5, 4, 2, 0, 0, 7, 9, 7, 5, 4, 2, 4),
                chordRoots = intArrayOf(0, 5, 6, 4),
                padWarmth = 0.75f, arpBright = 0.62f, bassDrive = 0.75f
            ),
            PlanetMusicTheme(
                bpm = 104f,
                rootMidi = 45,
                scale = SCALE_DORIAN,
                bassPattern = intArrayOf(0, -1, 0, -1, 4, -1, 0, -1, 2, -1, 0, -1, 5, -1, 4, -1),
                arpPattern = intArrayOf(0, 2, 6, 7, 9, 7, 6, 2, 4, 6, 9, 11, 9, 7, 6, 4),
                chordRoots = intArrayOf(0, 2, 3, 5),
                padWarmth = 0.50f, arpBright = 0.58f, bassDrive = 0.42f
            ),
            PlanetMusicTheme(
                bpm = 122f,
                rootMidi = 43,
                scale = SCALE_AEOLIAN,
                bassPattern = intArrayOf(0, 0, 7, 0, 0, -1, 5, 0, 0, 0, 7, 0, 3, 0, 4, -1),
                arpPattern = intArrayOf(0, 7, 4, 7, 2, 7, 5, 7, 0, 9, 7, 4, 5, 4, 2, 0),
                chordRoots = intArrayOf(0, 6, 5, 4),
                padWarmth = 0.55f, arpBright = 0.75f, bassDrive = 0.78f
            ),
            PlanetMusicTheme(
                bpm = 92f,
                rootMidi = 46,
                scale = SCALE_LYDIAN,
                bassPattern = intArrayOf(0, -1, -1, 4, -1, -1, 2, -1, 0, -1, -1, 5, -1, -1, 4, -1),
                arpPattern = intArrayOf(0, 4, 6, 9, -1, 6, 4, 2, 0, 6, 9, 11, -1, 9, 6, 4),
                chordRoots = intArrayOf(0, 1, 4, 5),
                padWarmth = 0.40f, arpBright = 0.52f, bassDrive = 0.28f
            ),
            PlanetMusicTheme(
                bpm = 108f,
                rootMidi = 52,
                scale = SCALE_PENTATONIC,
                bassPattern = intArrayOf(0, -1, 2, -1, 0, -1, 3, -1, 0, -1, 4, -1, 3, -1, 2, -1),
                arpPattern = intArrayOf(0, 1, 2, 4, 3, 2, 1, 0, 2, 3, 4, 5, 4, 3, 2, 1),
                chordRoots = intArrayOf(0, 3, 4, 2),
                padWarmth = 0.35f, arpBright = 0.65f, bassDrive = 0.38f
            ),
            PlanetMusicTheme(
                bpm = 124f,
                rootMidi = 48,
                scale = SCALE_HARMONIC_MINOR,
                bassPattern = intArrayOf(0, 0, -1, 0, 4, -1, 3, -1, 0, 0, -1, 5, 4, -1, 6, -1),
                arpPattern = intArrayOf(0, 2, 4, 7, 6, 4, 2, 0, 4, 6, 7, 9, 7, 6, 4, 2),
                chordRoots = intArrayOf(0, 5, 3, 4),
                padWarmth = 0.68f, arpBright = 0.78f, bassDrive = 0.82f
            )
        )
    }
}
