package com.example.data

import kotlin.math.abs
import kotlin.random.Random

/**
 * Procedural look & feel of a planet. Everything that is NOT economy/size is random per world seed:
 * name, biome archetype, palette, ocean level, terrain seed and music theme.
 * Carrot count, planet size and economy numbers stay in [GameCatalog] (they scale with the level).
 */
data class ProceduralPlanetStyle(
    val name: String,
    val subtitle: String,
    val archetype: PlanetArchetype,
    val oceanLevel: Float,
    val landLow: FloatArray,
    val landHigh: FloatArray,
    val oceanDeep: FloatArray,
    val oceanShallow: FloatArray,
    val vein: FloatArray,
    val atmosphere: FloatArray,
    val geologySeed: Float,
    val musicThemeId: Int,
    val ring: PlanetRingSpec?,
    val atmosphereScale: Float
)

enum class PlanetArchetype(
    val label: String,
    val landHue: ClosedFloatingPointRange<Float>,
    val oceanHue: ClosedFloatingPointRange<Float>,
    val landSat: ClosedFloatingPointRange<Float>,
    val oceanLevel: ClosedFloatingPointRange<Float>
) {
    LUSH("Biosfera", 85f..150f, 190f..225f, 0.45f..0.75f, -0.26f..-0.18f),
    DESERT("Dune", 25f..48f, 165f..195f, 0.45f..0.70f, -0.30f..-0.22f),
    FROZEN("Ghiacciaio", 190f..215f, 215f..240f, 0.10f..0.30f, -0.26f..-0.18f),
    VOLCANIC("Magma", 8f..24f, 8f..28f, 0.45f..0.70f, -0.28f..-0.20f),
    CRYSTAL("Cristallo", 260f..300f, 175f..200f, 0.40f..0.65f, -0.26f..-0.18f),
    TOXIC("Tossico", 60f..90f, 270f..310f, 0.50f..0.75f, -0.27f..-0.19f),
    ARCHIPELAGO("Arcipelago", 150f..175f, 180f..205f, 0.40f..0.65f, -0.17f..-0.10f)
}

object ProceduralWorlds {
    private val onsets = arrayOf(
        "Ka", "Zo", "Vi", "Ar", "Ne", "Lu", "Or", "Ty", "Xe", "Mi", "Pro", "Sol", "Cae", "Dra",
        "Eri", "Hel", "Ion", "Kry", "Lyr", "Nyx", "Oph", "Pul", "Qua", "Sel", "Thu", "Ura", "Vex", "Zan"
    )
    private val middles = arrayOf("ra", "lo", "ni", "ta", "xe", "mo", "ri", "sa", "ve", "do", "ku", "ph", "th")
    private val codas = arrayOf("n", "s", "x", "r", "th", "on", "ia", "us", "is", "ax", "um", "or")
    private val roman = arrayOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII")
    private val feature = arrayOf(
        "Oceani di Plasma", "Altopiani Infiniti", "Catene Frastagliate", "Laghi Luminosi",
        "Pianure Vibranti", "Fiumi di Luce", "Isole Fluttuanti", "Canyon Profondi", "Foreste Aliene"
    )

    fun styleFor(worldSeed: Long, planetIndex: Int): ProceduralPlanetStyle {
        val rng = Random(worldSeed * 1_000_003L + planetIndex * 7919L + 17L)
        val arch = PlanetArchetype.entries[rng.nextInt(PlanetArchetype.entries.size)]

        val landHue = rng.range(arch.landHue)
        val oceanHue = rng.range(arch.oceanHue)
        val sat = rng.range(arch.landSat)
        val glowHue = (landHue + 150f + rng.nextFloat() * 60f) % 360f
        val atmoHue = (oceanHue + rng.nextFloat() * 24f - 12f + 360f) % 360f
        val lava = arch == PlanetArchetype.VOLCANIC

        return ProceduralPlanetStyle(
            name = makeName(rng, planetIndex),
            subtitle = "${arch.label} • ${feature[rng.nextInt(feature.size)]}",
            archetype = arch,
            oceanLevel = rng.range(arch.oceanLevel),
            landLow = hsv(landHue, sat, rng.range(0.20f..0.32f)),
            landHigh = hsv((landHue + rng.nextFloat() * 24f - 12f + 360f) % 360f, sat * 0.85f, rng.range(0.50f..0.68f)),
            oceanDeep = hsv(oceanHue, 0.85f, if (lava) rng.range(0.65f..0.80f) else rng.range(0.16f..0.30f)),
            oceanShallow = hsv(oceanHue, if (lava) 0.85f else 0.65f, if (lava) 1f else rng.range(0.80f..0.98f)),
            vein = hsv(glowHue, 0.75f, 1f),
            atmosphere = hsv(atmoHue, 0.60f, 1f),
            geologySeed = 1f + rng.nextFloat() * 60f,
            musicThemeId = rng.nextInt(9),
            ring = if (rng.nextFloat() < 0.55f) {
                val inner = rng.range(1.38f..1.60f)
                PlanetRingSpec(
                    tiltDeg = rng.range(-35f..35f),
                    tiltAxisZ = rng.range(-0.45f..0.45f),
                    innerR = inner,
                    outerR = inner + rng.range(0.10f..0.30f),
                    colorA = hsv(glowHue, rng.range(0.45f..0.85f), 1f),
                    colorB = hsv((glowHue + rng.range(30f..140f)) % 360f, rng.range(0.40f..0.80f), 1f)
                )
            } else null,
            atmosphereScale = rng.range(1.08f..1.20f)
        )
    }

    fun newWorldSeed(): Long = Random.nextLong(1L, Int.MAX_VALUE.toLong())

    private fun makeName(rng: Random, index: Int): String {
        val core = buildString {
            append(onsets[rng.nextInt(onsets.size)])
            if (rng.nextBoolean()) append(middles[rng.nextInt(middles.size)])
            append(codas[rng.nextInt(codas.size)])
        }
        val tail = if (rng.nextInt(3) == 0) "-${10 + rng.nextInt(90)}" else " ${roman[rng.nextInt(roman.size)]}"
        return core + tail
    }

    private fun Random.range(r: ClosedFloatingPointRange<Float>): Float =
        r.start + nextFloat() * (r.endInclusive - r.start)

    private fun hsv(h: Float, s: Float, v: Float): FloatArray {
        val c = v * s
        val hp = (h % 360f) / 60f
        val x = c * (1f - abs(hp % 2f - 1f))
        val (r, g, b) = when (hp.toInt()) {
            0 -> Triple(c, x, 0f)
            1 -> Triple(x, c, 0f)
            2 -> Triple(0f, c, x)
            3 -> Triple(0f, x, c)
            4 -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val m = v - c
        return floatArrayOf(r + m, g + m, b + m)
    }
}
