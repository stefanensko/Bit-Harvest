package com.example.engine3d

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.game.CarrotTier
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Generates a crisp 1024x512 (4x2 cells of 256x256 px) studio-illustrated RGBA8888 Sprite Atlas
 * for all 7 Carrot Varieties matching the user's carrot reference artwork:
 *   0: CLASSIC     - Plump sunlit orange carrot with dark outline, grooves & 3 glossy green leaves
 *   1: TWIN        - Iconic Y-shaped forked twin orange carrot with dual leafy crowns
 *   2: CRYO        - Glowing faceted icy cyan-azure crystal carrot + frost glints
 *   3: PLASMA      - Radiant electric neon magenta-violet carrot + crackling lightning arcs
 *   4: VOID        - Abyssal obsidian-indigo cosmic void carrot + ultraviolet nebula ring & aura
 *   5: SOLAR_RING  - Fiery amber-gold carrot encircled by tilted blazing golden orbital rings
 *   6: ROYAL_GOLD  - Gleaming 24k gold carrot crowned with a gleaming 3-pointed Golden Crown
 *
 * Also caches 128x128 Compose ImageBitmaps per tier so the HUD target pill displays the exact same art!
 */
object CarrotSpriteAtlas {
    const val ATLAS_COLS = 4
    const val ATLAS_ROWS = 4
    const val CELL_SIZE = 256
    const val ATLAS_WIDTH = ATLAS_COLS * CELL_SIZE   // 1024
    const val ATLAS_HEIGHT = ATLAS_ROWS * CELL_SIZE  // 1024 (power-of-two for GLES2 mipmaps)

    private val hudIconsLock = Any()
    private var cachedHudIcons: Map<CarrotTier, ImageBitmap>? = null

    /** Returns UV bounds (u0, v0, u1, v1) inside the 4x4 atlas with safe 2.5px padding against bleeding. */
    fun uvBoundsForTier(tier: CarrotTier): FloatArray {
        val idx = tier.ordinal.coerceIn(0, ATLAS_COLS * ATLAS_ROWS - 1)
        val col = idx % ATLAS_COLS
        val row = idx / ATLAS_COLS
        val padU = 2.5f / ATLAS_WIDTH.toFloat()
        val padV = 2.5f / ATLAS_HEIGHT.toFloat()
        val u0 = col.toFloat() / ATLAS_COLS + padU
        val u1 = (col + 1).toFloat() / ATLAS_COLS - padU
        val v0 = row.toFloat() / ATLAS_ROWS + padV
        val v1 = (row + 1).toFloat() / ATLAS_ROWS - padV
        return floatArrayOf(u0, v0, u1, v1)
    }

    /** Glow strength in [0..1] controlling the Pass 2 additive radiant halo in OpenGL. */
    fun glowStrengthForTier(tier: CarrotTier): Float = when (tier) {
        CarrotTier.CLASSIC -> 0.0f
        CarrotTier.TWIN -> 0.0f
        CarrotTier.CRYO -> 0.86f
        CarrotTier.PLASMA -> 0.94f
        CarrotTier.VOID -> 0.96f
        CarrotTier.SOLAR_RING -> 0.92f
        CarrotTier.ROYAL_GOLD -> 1.00f
        CarrotTier.LIGHTNING -> 0.98f
        CarrotTier.MAGMA -> 0.94f
        CarrotTier.BIO_SPORE -> 0.90f
        CarrotTier.PRISM -> 0.98f
        CarrotTier.SUPERNOVA -> 1.00f
    }

    /** Creates a fresh 1024x1024 RGBA8888 Bitmap for OpenGL texture upload (caller recycles after upload). */
    fun createAtlasBitmap(): Bitmap {
        val bmp = Bitmap.createBitmap(ATLAS_WIDTH, ATLAS_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.TRANSPARENT)

        for (tier in CarrotTier.entries) {
            val idx = tier.ordinal
            val col = idx % ATLAS_COLS
            val row = idx / ATLAS_COLS
            canvas.save()
            canvas.translate(col * CELL_SIZE.toFloat(), row * CELL_SIZE.toFloat())
            canvas.clipRect(0f, 0f, CELL_SIZE.toFloat(), CELL_SIZE.toFloat())
            drawTierCell(canvas, tier, CELL_SIZE.toFloat())
            canvas.restore()
        }
        return bmp
    }

    /** Cached Compose ImageBitmap icons for HUD pills & tooltips (built lazily once). */
    fun hudIconForTier(tier: CarrotTier): ImageBitmap {
        val existing = cachedHudIcons
        if (existing != null) return existing[tier] ?: existing.values.first()
        synchronized(hudIconsLock) {
            cachedHudIcons?.let { return it[tier] ?: it.values.first() }
            val map = HashMap<CarrotTier, ImageBitmap>(CarrotTier.entries.size)
            for (t in CarrotTier.entries) {
                val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
                val c = Canvas(bmp)
                c.scale(0.5f, 0.5f)
                drawTierCell(c, t, CELL_SIZE.toFloat())
                map[t] = bmp.asImageBitmap()
            }
            cachedHudIcons = map
            return map[tier] ?: map.values.first()
        }
    }

    private fun drawTierCell(canvas: Canvas, tier: CarrotTier, s: Float) {
        when (tier) {
            CarrotTier.CLASSIC -> drawClassicCarrot(canvas, s)
            CarrotTier.TWIN -> drawTwinCarrot(canvas, s)
            CarrotTier.CRYO -> drawCryoCarrot(canvas, s)
            CarrotTier.PLASMA -> drawPlasmaCarrot(canvas, s)
            CarrotTier.VOID -> drawVoidCarrot(canvas, s)
            CarrotTier.SOLAR_RING -> drawSolarRingCarrot(canvas, s)
            CarrotTier.ROYAL_GOLD -> drawRoyalGoldCarrot(canvas, s)
            CarrotTier.LIGHTNING -> drawLightningCarrot(canvas, s)
            CarrotTier.MAGMA -> drawMagmaCarrot(canvas, s)
            CarrotTier.BIO_SPORE -> drawBioSporeCarrot(canvas, s)
            CarrotTier.PRISM -> drawPrismCarrot(canvas, s)
            CarrotTier.SUPERNOVA -> drawSupernovaCarrot(canvas, s)
        }
    }

    // -------------------------------------------------------------------------
    // 1. CLASSIC — Plump juicy sunlit orange carrot + dark rim + grooves + 3 glossy green leaves
    // -------------------------------------------------------------------------
    private fun drawClassicCarrot(canvas: Canvas, s: Float) {
        canvas.save()
        canvas.rotate(10f, s * 0.50f, s * 0.62f)
        drawLeafCrown(
            canvas, s * 0.50f, s * 0.36f, s * 0.25f,
            lightCol = Color.rgb(165, 255, 76),
            midCol = Color.rgb(42, 198, 56),
            darkCol = Color.rgb(16, 114, 34),
            outlineCol = Color.rgb(8, 56, 18)
        )
        drawPlumpBody(
            canvas, s,
            topLight = Color.rgb(255, 206, 62),
            midTone = Color.rgb(255, 118, 12),
            deepTone = Color.rgb(198, 52, 2),
            outlineCol = Color.rgb(74, 22, 0),
            grooveCol = Color.argb(175, 152, 42, 0),
            specAlpha = 215
        )
        canvas.restore()
    }

    // -------------------------------------------------------------------------
    // 2. TWIN — Iconic Y-shaped bifurcated double orange carrot with twin leafy crowns!
    // -------------------------------------------------------------------------
    private fun drawTwinCarrot(canvas: Canvas, s: Float) {
        // Left & right leafy tufts first (behind body caps)
        canvas.save()
        canvas.rotate(-22f, s * 0.34f, s * 0.38f)
        drawLeafCrown(
            canvas, s * 0.34f, s * 0.38f, s * 0.19f,
            lightCol = Color.rgb(168, 255, 82),
            midCol = Color.rgb(44, 204, 62),
            darkCol = Color.rgb(14, 118, 36),
            outlineCol = Color.rgb(8, 56, 18)
        )
        canvas.restore()

        canvas.save()
        canvas.rotate(22f, s * 0.66f, s * 0.38f)
        drawLeafCrown(
            canvas, s * 0.66f, s * 0.38f, s * 0.19f,
            lightCol = Color.rgb(168, 255, 82),
            midCol = Color.rgb(44, 204, 62),
            darkCol = Color.rgb(14, 118, 36),
            outlineCol = Color.rgb(8, 56, 18)
        )
        canvas.restore()

        // Sculpted Y-shaped twin carrot silhouette
        val path = Path().apply {
            moveTo(s * 0.50f, s * 0.92f) // shared tapered root tip
            cubicTo(s * 0.34f, s * 0.80f, s * 0.16f, s * 0.56f, s * 0.22f, s * 0.38f)
            cubicTo(s * 0.26f, s * 0.28f, s * 0.43f, s * 0.30f, s * 0.46f, s * 0.42f)
            // Inner V-cleft between the two forks
            cubicTo(s * 0.48f, s * 0.50f, s * 0.52f, s * 0.50f, s * 0.54f, s * 0.42f)
            cubicTo(s * 0.57f, s * 0.30f, s * 0.74f, s * 0.28f, s * 0.78f, s * 0.38f)
            cubicTo(s * 0.84f, s * 0.56f, s * 0.66f, s * 0.80f, s * 0.50f, s * 0.92f)
            close()
        }

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                s * 0.20f, s * 0.32f, s * 0.80f, s * 0.88f,
                intArrayOf(
                    Color.rgb(255, 204, 64),
                    Color.rgb(255, 114, 14),
                    Color.rgb(200, 48, 4)
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(path, fillPaint)

        // Subtle inner shadow at the Y-fork cleft
        val cleftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            strokeCap = Paint.Cap.ROUND
            color = Color.argb(150, 130, 34, 0)
        }
        canvas.drawLine(s * 0.50f, s * 0.49f, s * 0.50f, s * 0.61f, cleftPaint)

        // Horizontal grooves on left & right forks + lower trunk
        val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
            strokeCap = Paint.Cap.ROUND
            color = Color.argb(170, 148, 38, 0)
        }
        canvas.drawArc(RectF(s * 0.23f, s * 0.42f, s * 0.42f, s * 0.50f), 15f, 130f, false, groovePaint)
        canvas.drawArc(RectF(s * 0.58f, s * 0.42f, s * 0.77f, s * 0.50f), 35f, 130f, false, groovePaint)
        canvas.drawArc(RectF(s * 0.36f, s * 0.64f, s * 0.64f, s * 0.72f), 20f, 140f, false, groovePaint)
        canvas.drawArc(RectF(s * 0.41f, s * 0.76f, s * 0.59f, s * 0.82f), 25f, 130f, false, groovePaint)

        // Twin glossy specular highlights
        val specPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 7f
            strokeCap = Paint.Cap.ROUND
            color = Color.argb(200, 255, 246, 200)
        }
        canvas.drawLine(s * 0.28f, s * 0.42f, s * 0.34f, s * 0.58f, specPaint)
        canvas.drawLine(s * 0.63f, s * 0.41f, s * 0.61f, s * 0.55f, specPaint)

        // Crisp dark outline
        val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 7.5f
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            color = Color.rgb(74, 22, 0)
        }
        canvas.drawPath(path, outlinePaint)
    }

    // -------------------------------------------------------------------------
    // 3. CRYO — Glowing Faceted Icy Cyan-Azure Crystal Carrot + Snowflake Glints!
    // -------------------------------------------------------------------------
    private fun drawCryoCarrot(canvas: Canvas, s: Float) {
        // Soft luminous outer halo (alpha <= 105 so Pass 2 renders it additively!)
        drawRadialHalo(canvas, s * 0.50f, s * 0.55f, s * 0.46f, Color.argb(102, 56, 224, 255))

        canvas.save()
        canvas.rotate(10f, s * 0.50f, s * 0.62f)
        drawLeafCrown(
            canvas, s * 0.50f, s * 0.36f, s * 0.25f,
            lightCol = Color.rgb(225, 255, 255),
            midCol = Color.rgb(74, 232, 255),
            darkCol = Color.rgb(18, 138, 224),
            outlineCol = Color.rgb(8, 66, 128)
        )
        val bodyPath = drawPlumpBody(
            canvas, s,
            topLight = Color.rgb(224, 255, 255),
            midTone = Color.rgb(46, 208, 255),
            deepTone = Color.rgb(12, 92, 220),
            outlineCol = Color.rgb(10, 56, 138),
            grooveCol = Color.argb(0, 0, 0, 0),
            specAlpha = 235
        )

        // Geometric diamond crystal facets clipped inside the cryo carrot body!
        canvas.save()
        canvas.clipPath(bodyPath)
        val facetFillLight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(105, 228, 255, 255)
        }
        val facetFillDark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(85, 0, 72, 196)
        }
        val facet1 = Path().apply {
            moveTo(s * 0.34f, s * 0.36f); lineTo(s * 0.53f, s * 0.44f); lineTo(s * 0.42f, s * 0.62f); close()
        }
        val facet2 = Path().apply {
            moveTo(s * 0.53f, s * 0.44f); lineTo(s * 0.69f, s * 0.50f); lineTo(s * 0.56f, s * 0.72f); close()
        }
        val facet3 = Path().apply {
            moveTo(s * 0.42f, s * 0.62f); lineTo(s * 0.56f, s * 0.72f); lineTo(s * 0.48f, s * 0.90f); close()
        }
        canvas.drawPath(facet1, facetFillLight)
        canvas.drawPath(facet2, facetFillDark)
        canvas.drawPath(facet3, facetFillLight)

        val bevelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
            color = Color.argb(210, 232, 255, 255)
        }
        canvas.drawLine(s * 0.32f, s * 0.44f, s * 0.53f, s * 0.44f, bevelPaint)
        canvas.drawLine(s * 0.53f, s * 0.44f, s * 0.42f, s * 0.62f, bevelPaint)
        canvas.drawLine(s * 0.53f, s * 0.44f, s * 0.67f, s * 0.52f, bevelPaint)
        canvas.drawLine(s * 0.42f, s * 0.62f, s * 0.60f, s * 0.68f, bevelPaint)
        canvas.drawLine(s * 0.42f, s * 0.62f, s * 0.50f, s * 0.88f, bevelPaint)
        canvas.restore()

        // Crisp ice-white inner rim shimmer
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4.2f
            color = Color.argb(220, 210, 250, 255)
        }
        canvas.drawPath(bodyPath, rimPaint)
        canvas.restore()

        // Sparkling ice crystal star glints
        drawSparkleStar(canvas, s * 0.24f, s * 0.50f, 14f, Color.rgb(225, 255, 255))
        drawSparkleStar(canvas, s * 0.78f, s * 0.44f, 11f, Color.rgb(175, 244, 255))
        drawSparkleStar(canvas, s * 0.68f, s * 0.78f, 10f, Color.rgb(210, 250, 255))
    }

    // -------------------------------------------------------------------------
    // 4. PLASMA — Radiant Electric Magenta-Violet Carrot + Crackling Lightning Arcs!
    // -------------------------------------------------------------------------
    private fun drawPlasmaCarrot(canvas: Canvas, s: Float) {
        drawRadialHalo(canvas, s * 0.50f, s * 0.55f, s * 0.46f, Color.argb(106, 224, 48, 255))

        canvas.save()
        canvas.rotate(10f, s * 0.50f, s * 0.62f)
        drawLeafCrown(
            canvas, s * 0.50f, s * 0.36f, s * 0.25f,
            lightCol = Color.rgb(154, 255, 198),
            midCol = Color.rgb(34, 224, 142),
            darkCol = Color.rgb(14, 128, 96),
            outlineCol = Color.rgb(24, 12, 68)
        )
        drawPlumpBody(
            canvas, s,
            topLight = Color.rgb(255, 186, 255),
            midTone = Color.rgb(226, 36, 255),
            deepTone = Color.rgb(104, 0, 196),
            outlineCol = Color.rgb(46, 0, 88),
            grooveCol = Color.argb(175, 255, 172, 255),
            specAlpha = 240
        )
        canvas.restore()

        // Crackling electric plasma lightning arcs around both flanks!
        drawLightningArc(
            canvas,
            floatArrayOf(
                s * 0.27f, s * 0.40f,
                s * 0.17f, s * 0.50f,
                s * 0.26f, s * 0.58f,
                s * 0.19f, s * 0.70f,
                s * 0.34f, s * 0.80f
            ),
            glowCol = Color.rgb(248, 86, 255),
            coreCol = Color.rgb(255, 240, 255)
        )
        drawLightningArc(
            canvas,
            floatArrayOf(
                s * 0.72f, s * 0.38f,
                s * 0.82f, s * 0.48f,
                s * 0.74f, s * 0.58f,
                s * 0.80f, s * 0.69f,
                s * 0.65f, s * 0.80f
            ),
            glowCol = Color.rgb(218, 72, 255),
            coreCol = Color.rgb(255, 236, 255)
        )
        drawSparkleStar(canvas, s * 0.22f, s * 0.34f, 11f, Color.rgb(255, 190, 255))
        drawSparkleStar(canvas, s * 0.78f, s * 0.74f, 12f, Color.rgb(255, 210, 255))
    }

    // -------------------------------------------------------------------------
    // 5. VOID — Deep Pitch-Obsidian Dark Matter Carrot + Blazing Ultraviolet Ring & Aura!
    // -------------------------------------------------------------------------
    private fun drawVoidCarrot(canvas: Canvas, s: Float) {
        drawRadialHalo(canvas, s * 0.50f, s * 0.56f, s * 0.47f, Color.argb(110, 174, 42, 255))

        // Back half of tilted dark-violet cosmic ring
        drawOrbitalRingHalf(
            canvas, s * 0.50f, s * 0.61f, s * 0.34f, s * 0.11f, -24f,
            startDeg = 180f, sweepDeg = 180f,
            outerCol = Color.rgb(164, 48, 255),
            coreCol = Color.rgb(236, 176, 255)
        )

        canvas.save()
        canvas.rotate(8f, s * 0.50f, s * 0.62f)
        drawLeafCrown(
            canvas, s * 0.50f, s * 0.36f, s * 0.25f,
            lightCol = Color.rgb(228, 134, 255),
            midCol = Color.rgb(122, 24, 214),
            darkCol = Color.rgb(42, 8, 86),
            outlineCol = Color.rgb(198, 92, 255)
        )
        val bodyPath = drawPlumpBody(
            canvas, s,
            topLight = Color.rgb(74, 20, 132),
            midTone = Color.rgb(24, 6, 48),
            deepTone = Color.rgb(8, 2, 18),
            outlineCol = Color.rgb(196, 76, 255),
            grooveCol = Color.argb(190, 176, 68, 255),
            specAlpha = 110
        )

        // Blazing ultraviolet inner cosmic core glow
        val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                s * 0.49f, s * 0.58f, s * 0.17f,
                intArrayOf(
                    Color.argb(235, 255, 190, 255),
                    Color.argb(195, 168, 36, 255),
                    Color.argb(0, 42, 0, 92)
                ),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.save()
        canvas.clipPath(bodyPath)
        canvas.drawCircle(s * 0.49f, s * 0.58f, s * 0.17f, corePaint)
        canvas.restore()
        canvas.restore()

        // Front half of tilted ultraviolet cosmic ring sweeping across the carrot!
        drawOrbitalRingHalf(
            canvas, s * 0.50f, s * 0.61f, s * 0.34f, s * 0.11f, -24f,
            startDeg = 0f, sweepDeg = 180f,
            outerCol = Color.rgb(196, 76, 255),
            coreCol = Color.rgb(255, 224, 255)
        )
        drawSparkleStar(canvas, s * 0.22f, s * 0.44f, 12f, Color.rgb(232, 148, 255))
        drawSparkleStar(canvas, s * 0.78f, s * 0.72f, 11f, Color.rgb(212, 120, 255))
    }

    // -------------------------------------------------------------------------
    // 6. SOLAR_RING — Fiery Golden-Amber Carrot Encircled by Blazing Orbital Rings!
    // -------------------------------------------------------------------------
    private fun drawSolarRingCarrot(canvas: Canvas, s: Float) {
        drawRadialHalo(canvas, s * 0.50f, s * 0.56f, s * 0.47f, Color.argb(106, 255, 178, 36))

        // Back halves of dual golden orbital rings
        drawOrbitalRingHalf(
            canvas, s * 0.50f, s * 0.61f, s * 0.36f, s * 0.12f, -22f,
            startDeg = 180f, sweepDeg = 180f,
            outerCol = Color.rgb(255, 152, 12),
            coreCol = Color.rgb(255, 246, 184)
        )
        drawOrbitalRingHalf(
            canvas, s * 0.50f, s * 0.59f, s * 0.32f, s * 0.10f, 18f,
            startDeg = 180f, sweepDeg = 180f,
            outerCol = Color.rgb(255, 186, 28),
            coreCol = Color.rgb(255, 250, 206)
        )

        canvas.save()
        canvas.rotate(9f, s * 0.50f, s * 0.62f)
        drawLeafCrown(
            canvas, s * 0.50f, s * 0.36f, s * 0.25f,
            lightCol = Color.rgb(192, 255, 92),
            midCol = Color.rgb(52, 212, 62),
            darkCol = Color.rgb(18, 124, 34),
            outlineCol = Color.rgb(20, 62, 10)
        )
        drawPlumpBody(
            canvas, s,
            topLight = Color.rgb(255, 242, 146),
            midTone = Color.rgb(255, 146, 16),
            deepTone = Color.rgb(208, 56, 0),
            outlineCol = Color.rgb(92, 28, 0),
            grooveCol = Color.argb(170, 168, 52, 0),
            specAlpha = 235
        )
        canvas.restore()

        // Front halves of dual blazing golden orbital plasma rings wrapping right around the carrot!
        drawOrbitalRingHalf(
            canvas, s * 0.50f, s * 0.61f, s * 0.36f, s * 0.12f, -22f,
            startDeg = 0f, sweepDeg = 180f,
            outerCol = Color.rgb(255, 174, 24),
            coreCol = Color.rgb(255, 252, 214)
        )
        drawOrbitalRingHalf(
            canvas, s * 0.50f, s * 0.59f, s * 0.32f, s * 0.10f, 18f,
            startDeg = 0f, sweepDeg = 180f,
            outerCol = Color.rgb(255, 204, 48),
            coreCol = Color.rgb(255, 255, 228)
        )
        drawSparkleStar(canvas, s * 0.19f, s * 0.62f, 13f, Color.rgb(255, 244, 172))
        drawSparkleStar(canvas, s * 0.81f, s * 0.52f, 13f, Color.rgb(255, 236, 144))
    }

    // -------------------------------------------------------------------------
    // 7. ROYAL_GOLD — Gleaming 24k Metallic Gold Carrot + Jeweled 3-Point Golden Crown!
    // -------------------------------------------------------------------------
    private fun drawRoyalGoldCarrot(canvas: Canvas, s: Float) {
        drawRadialHalo(canvas, s * 0.50f, s * 0.54f, s * 0.48f, Color.argb(112, 255, 216, 56))

        canvas.save()
        canvas.rotate(8f, s * 0.50f, s * 0.64f)

        // Subtle emerald collar peeking beneath the golden crown
        drawLeafCrown(
            canvas, s * 0.50f, s * 0.40f, s * 0.18f,
            lightCol = Color.rgb(162, 255, 114),
            midCol = Color.rgb(42, 198, 72),
            darkCol = Color.rgb(16, 118, 42),
            outlineCol = Color.rgb(12, 58, 22)
        )

        // Gleaming 24k gold carrot body (shifted slightly down to give majesty to the Royal Crown!)
        canvas.save()
        canvas.translate(0f, s * 0.04f)
        drawPlumpBody(
            canvas, s,
            topLight = Color.rgb(255, 252, 202),
            midTone = Color.rgb(255, 206, 32),
            deepTone = Color.rgb(198, 114, 0),
            outlineCol = Color.rgb(92, 48, 0),
            grooveCol = Color.argb(175, 168, 94, 0),
            specAlpha = 248
        )
        canvas.restore()

        // Gleaming 3-pointed Golden Royal Crown right on top!
        drawGoldenCrown(canvas, s * 0.50f, s * 0.31f, s * 0.34f, s * 0.24f)
        canvas.restore()

        // Dazzling white-gold sparkles around the Royal Carrot
        drawSparkleStar(canvas, s * 0.22f, s * 0.32f, 15f, Color.rgb(255, 252, 214))
        drawSparkleStar(canvas, s * 0.79f, s * 0.28f, 14f, Color.rgb(255, 244, 178))
        drawSparkleStar(canvas, s * 0.75f, s * 0.72f, 12f, Color.rgb(255, 240, 158))
        drawSparkleStar(canvas, s * 0.26f, s * 0.76f, 11f, Color.rgb(255, 248, 194))
    }

    // -------------------------------------------------------------------------
    // 8. LIGHTNING — Electric Volt-Yellow & Storm-Cyan Bolt Carrot + Dual Arcing Bolts!
    // -------------------------------------------------------------------------
    private fun drawLightningCarrot(canvas: Canvas, s: Float) {
        // High-voltage electric yellow-cyan radial aura
        drawRadialHalo(canvas, s * 0.50f, s * 0.55f, s * 0.47f, Color.argb(110, 255, 238, 66))

        canvas.save()
        canvas.rotate(10f, s * 0.50f, s * 0.62f)
        // Electric storm-cyan crystalline leaves crackling upward
        drawLeafCrown(
            canvas, s * 0.50f, s * 0.35f, s * 0.26f,
            lightCol = Color.rgb(230, 255, 255),
            midCol = Color.rgb(52, 236, 255),
            darkCol = Color.rgb(12, 134, 218),
            outlineCol = Color.rgb(10, 48, 108)
        )
        val bodyPath = drawPlumpBody(
            canvas, s,
            topLight = Color.rgb(255, 255, 190),
            midTone = Color.rgb(255, 224, 32),
            deepTone = Color.rgb(232, 136, 0),
            outlineCol = Color.rgb(42, 48, 96),
            grooveCol = Color.argb(150, 255, 255, 220),
            specAlpha = 250
        )

        // Glowing electric bolt rune etched right down the center of the carrot!
        canvas.save()
        canvas.clipPath(bodyPath)
        val runePath = Path().apply {
            moveTo(s * 0.54f, s * 0.42f)
            lineTo(s * 0.43f, s * 0.58f)
            lineTo(s * 0.52f, s * 0.58f)
            lineTo(s * 0.45f, s * 0.78f)
            lineTo(s * 0.59f, s * 0.54f)
            lineTo(s * 0.50f, s * 0.54f)
            close()
        }
        val runeGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.rgb(72, 242, 255)
        }
        val runeCore = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
            strokeJoin = Paint.Join.MITER
            color = Color.rgb(255, 255, 255)
        }
        canvas.drawPath(runePath, runeGlow)
        canvas.drawPath(runePath, runeCore)
        canvas.restore()
        canvas.restore()

        // Fierce crackling yellow-white & cyan lightning arcs snapping from both flanks!
        drawLightningArc(
            canvas,
            floatArrayOf(
                s * 0.30f, s * 0.34f,
                s * 0.14f, s * 0.46f,
                s * 0.25f, s * 0.56f,
                s * 0.14f, s * 0.69f,
                s * 0.32f, s * 0.82f
            ),
            glowCol = Color.rgb(54, 232, 255),
            coreCol = Color.rgb(255, 255, 240)
        )
        drawLightningArc(
            canvas,
            floatArrayOf(
                s * 0.70f, s * 0.32f,
                s * 0.86f, s * 0.45f,
                s * 0.73f, s * 0.55f,
                s * 0.84f, s * 0.68f,
                s * 0.66f, s * 0.83f
            ),
            glowCol = Color.rgb(255, 230, 48),
            coreCol = Color.rgb(255, 255, 255)
        )
        drawSparkleStar(canvas, s * 0.20f, s * 0.28f, 14f, Color.rgb(255, 252, 160))
        drawSparkleStar(canvas, s * 0.82f, s * 0.30f, 13f, Color.rgb(120, 248, 255))
        drawSparkleStar(canvas, s * 0.80f, s * 0.78f, 12f, Color.rgb(255, 245, 132))
    }

    // -------------------------------------------------------------------------
    // 9. MAGMA — Volcanic Obsidian-Crust Carrot with Glowing Molten Lava Fissures!
    // -------------------------------------------------------------------------
    private fun drawMagmaCarrot(canvas: Canvas, s: Float) {
        drawRadialHalo(canvas, s * 0.50f, s * 0.58f, s * 0.46f, Color.argb(112, 255, 76, 18))

        canvas.save()
        canvas.rotate(8f, s * 0.50f, s * 0.62f)
        drawLeafCrown(
            canvas, s * 0.50f, s * 0.36f, s * 0.26f,
            lightCol = Color.rgb(255, 224, 92),
            midCol = Color.rgb(255, 96, 22),
            darkCol = Color.rgb(142, 24, 8),
            outlineCol = Color.rgb(72, 12, 6)
        )
        val bodyPath = drawPlumpBody(
            canvas, s,
            topLight = Color.rgb(92, 38, 30),
            midTone = Color.rgb(42, 18, 16),
            deepTone = Color.rgb(18, 8, 10),
            outlineCol = Color.rgb(255, 114, 28),
            grooveCol = Color.argb(230, 255, 168, 38),
            specAlpha = 90
        )

        // Glowing molten lava cracks running through the dark basalt shell
        val lavaGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 7.5f
            strokeCap = Paint.Cap.ROUND
            color = Color.argb(220, 255, 92, 18)
        }
        val lavaCore = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.2f
            strokeCap = Paint.Cap.ROUND
            color = Color.rgb(255, 244, 148)
        }
        val crack = Path().apply {
            moveTo(s * 0.46f, s * 0.37f)
            lineTo(s * 0.54f, s * 0.50f)
            lineTo(s * 0.43f, s * 0.64f)
            lineTo(s * 0.52f, s * 0.78f)
            moveTo(s * 0.54f, s * 0.50f)
            lineTo(s * 0.65f, s * 0.55f)
            moveTo(s * 0.43f, s * 0.64f)
            lineTo(s * 0.35f, s * 0.59f)
        }
        canvas.save()
        canvas.clipPath(bodyPath)
        canvas.drawPath(crack, lavaGlow)
        canvas.drawPath(crack, lavaCore)
        canvas.restore()
        canvas.restore()

        // Rising incandescent embers
        val ember = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        ember.color = Color.rgb(255, 198, 56)
        canvas.drawCircle(s * 0.24f, s * 0.34f, 6.5f, ember)
        ember.color = Color.rgb(255, 108, 28)
        canvas.drawCircle(s * 0.79f, s * 0.44f, 7.5f, ember)
        drawSparkleStar(canvas, s * 0.22f, s * 0.66f, 11f, Color.rgb(255, 224, 96))
    }

    // -------------------------------------------------------------------------
    // 10. BIO_SPORE — Bioluminescent Toxic-Lime Carrot with Glowing Spore Bubbles!
    // -------------------------------------------------------------------------
    private fun drawBioSporeCarrot(canvas: Canvas, s: Float) {
        drawRadialHalo(canvas, s * 0.50f, s * 0.56f, s * 0.46f, Color.argb(108, 128, 255, 42))

        canvas.save()
        canvas.rotate(-8f, s * 0.50f, s * 0.62f)
        drawLeafCrown(
            canvas, s * 0.50f, s * 0.36f, s * 0.27f,
            lightCol = Color.rgb(218, 255, 118),
            midCol = Color.rgb(112, 232, 34),
            darkCol = Color.rgb(28, 96, 18),
            outlineCol = Color.rgb(16, 48, 12)
        )
        val bodyPath = drawPlumpBody(
            canvas, s,
            topLight = Color.rgb(186, 255, 78),
            midTone = Color.rgb(72, 214, 48),
            deepTone = Color.rgb(22, 92, 34),
            outlineCol = Color.rgb(18, 58, 20),
            grooveCol = Color.argb(180, 210, 255, 120),
            specAlpha = 165
        )

        // Bioluminescent spore spots inside body
        val spot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(215, 236, 255, 152)
        }
        canvas.save()
        canvas.clipPath(bodyPath)
        canvas.drawCircle(s * 0.44f, s * 0.48f, 9f, spot)
        canvas.drawCircle(s * 0.58f, s * 0.58f, 11f, spot)
        canvas.drawCircle(s * 0.47f, s * 0.72f, 7.5f, spot)
        canvas.restore()
        canvas.restore()

        // Floating glowing spore bubbles around the carrot
        val bubbleFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(210, 168, 255, 64)
        }
        val bubbleRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.rgb(238, 255, 178)
        }
        val coords = arrayOf(
            floatArrayOf(0.21f, 0.44f, 11f),
            floatArrayOf(0.80f, 0.38f, 12f),
            floatArrayOf(0.77f, 0.72f, 9f),
            floatArrayOf(0.25f, 0.70f, 8f)
        )
        for (c in coords) {
            canvas.drawCircle(s * c[0], s * c[1], c[2], bubbleFill)
            canvas.drawCircle(s * c[0], s * c[1], c[2], bubbleRim)
        }
    }

    // -------------------------------------------------------------------------
    // 11. PRISM — Iridescent Rainbow Crystal Carrot with Refracted Light Rays!
    // -------------------------------------------------------------------------
    private fun drawPrismCarrot(canvas: Canvas, s: Float) {
        drawRadialHalo(canvas, s * 0.50f, s * 0.56f, s * 0.48f, Color.argb(112, 132, 238, 255))

        canvas.save()
        canvas.rotate(10f, s * 0.50f, s * 0.62f)
        drawLeafCrown(
            canvas, s * 0.50f, s * 0.36f, s * 0.27f,
            lightCol = Color.rgb(255, 255, 255),
            midCol = Color.rgb(120, 232, 255),
            darkCol = Color.rgb(164, 92, 255),
            outlineCol = Color.rgb(255, 148, 236)
        )
        val bodyPath = drawPlumpBody(
            canvas, s,
            topLight = Color.rgb(255, 134, 214),
            midTone = Color.rgb(92, 236, 255),
            deepTone = Color.rgb(142, 108, 255),
            outlineCol = Color.rgb(255, 255, 255),
            grooveCol = Color.argb(0, 0, 0, 0),
            specAlpha = 210
        )

        // Diagonal rainbow prism facet band
        val prismBand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                s * 0.30f, s * 0.38f, s * 0.70f, s * 0.84f,
                intArrayOf(
                    Color.argb(185, 255, 86, 168),
                    Color.argb(185, 255, 230, 88),
                    Color.argb(185, 76, 248, 214),
                    Color.argb(185, 152, 108, 255)
                ),
                floatArrayOf(0f, 0.34f, 0.68f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val facet = Path().apply {
            moveTo(s * 0.50f, s * 0.34f)
            lineTo(s * 0.66f, s * 0.54f)
            lineTo(s * 0.50f, s * 0.86f)
            lineTo(s * 0.36f, s * 0.54f)
            close()
        }
        canvas.save()
        canvas.clipPath(bodyPath)
        canvas.drawPath(facet, prismBand)
        val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = Color.argb(230, 255, 255, 255)
        }
        canvas.drawPath(facet, edge)
        canvas.restore()
        canvas.restore()

        drawSparkleStar(canvas, s * 0.20f, s * 0.36f, 14f, Color.rgb(255, 138, 224))
        drawSparkleStar(canvas, s * 0.81f, s * 0.34f, 14f, Color.rgb(112, 248, 255))
        drawSparkleStar(canvas, s * 0.79f, s * 0.74f, 12f, Color.rgb(255, 242, 120))
    }

    // -------------------------------------------------------------------------
    // 12. SUPERNOVA — Blazing Cosmic Star-Core Carrot with Crossed Stellar Rings!
    // -------------------------------------------------------------------------
    private fun drawSupernovaCarrot(canvas: Canvas, s: Float) {
        drawRadialHalo(canvas, s * 0.50f, s * 0.56f, s * 0.49f, Color.argb(112, 255, 214, 108))

        // Back halves of crossed twin stellar rings
        drawOrbitalRingHalf(
            canvas, s * 0.50f, s * 0.58f, s * 0.38f, s * 0.12f, -28f,
            startDeg = 180f, sweepDeg = 180f,
            outerCol = Color.rgb(255, 92, 168),
            coreCol = Color.rgb(255, 246, 200)
        )
        drawOrbitalRingHalf(
            canvas, s * 0.50f, s * 0.58f, s * 0.38f, s * 0.12f, 28f,
            startDeg = 180f, sweepDeg = 180f,
            outerCol = Color.rgb(72, 228, 255),
            coreCol = Color.rgb(255, 255, 255)
        )

        canvas.save()
        canvas.rotate(6f, s * 0.50f, s * 0.62f)
        drawGoldenCrown(canvas, s * 0.50f, s * 0.36f, s * 0.34f, s * 0.21f)
        val bodyPath = drawPlumpBody(
            canvas, s,
            topLight = Color.rgb(255, 255, 232),
            midTone = Color.rgb(255, 198, 72),
            deepTone = Color.rgb(255, 72, 134),
            outlineCol = Color.rgb(255, 255, 255),
            grooveCol = Color.argb(180, 255, 248, 204),
            specAlpha = 235
        )

        // Blazing white star core
        val core = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                s * 0.50f, s * 0.57f, s * 0.18f,
                intArrayOf(
                    Color.argb(255, 255, 255, 255),
                    Color.argb(220, 255, 236, 132),
                    Color.argb(0, 255, 120, 180)
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.save()
        canvas.clipPath(bodyPath)
        canvas.drawCircle(s * 0.50f, s * 0.57f, s * 0.18f, core)
        canvas.restore()
        canvas.restore()

        // Front halves of crossed twin stellar rings
        drawOrbitalRingHalf(
            canvas, s * 0.50f, s * 0.58f, s * 0.38f, s * 0.12f, -28f,
            startDeg = 0f, sweepDeg = 180f,
            outerCol = Color.rgb(255, 92, 168),
            coreCol = Color.rgb(255, 246, 200)
        )
        drawOrbitalRingHalf(
            canvas, s * 0.50f, s * 0.58f, s * 0.38f, s * 0.12f, 28f,
            startDeg = 0f, sweepDeg = 180f,
            outerCol = Color.rgb(72, 228, 255),
            coreCol = Color.rgb(255, 255, 255)
        )
        drawSparkleStar(canvas, s * 0.18f, s * 0.28f, 15f, Color.rgb(255, 255, 210))
        drawSparkleStar(canvas, s * 0.82f, s * 0.28f, 15f, Color.rgb(128, 246, 255))
        drawSparkleStar(canvas, s * 0.82f, s * 0.78f, 13f, Color.rgb(255, 150, 218))
    }

    // -------------------------------------------------------------------------
    // Shared Painterly Helpers
    // -------------------------------------------------------------------------

    private fun drawPlumpBody(
        canvas: Canvas,
        s: Float,
        topLight: Int,
        midTone: Int,
        deepTone: Int,
        outlineCol: Int,
        grooveCol: Int,
        specAlpha: Int
    ): Path {
        // Juicy sculpted plump-shouldered carrot contour (wider rounded shoulders, gently tapered pointed root!)
        val path = Path().apply {
            moveTo(s * 0.50f, s * 0.91f) // pointed bottom root tip
            cubicTo(s * 0.37f, s * 0.78f, s * 0.27f, s * 0.55f, s * 0.30f, s * 0.41f)
            cubicTo(s * 0.33f, s * 0.31f, s * 0.67f, s * 0.31f, s * 0.70f, s * 0.41f)
            cubicTo(s * 0.73f, s * 0.55f, s * 0.63f, s * 0.78f, s * 0.50f, s * 0.91f)
            close()
        }

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                s * 0.30f, s * 0.34f, s * 0.72f, s * 0.84f,
                intArrayOf(topLight, midTone, deepTone),
                floatArrayOf(0f, 0.50f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(path, fillPaint)

        // Glossy curved specular highlight on the sunlit upper-left flank
        val specPath = Path().apply {
            moveTo(s * 0.37f, s * 0.42f)
            cubicTo(s * 0.36f, s * 0.52f, s * 0.39f, s * 0.63f, s * 0.43f, s * 0.71f)
        }
        val specPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 9.5f
            strokeCap = Paint.Cap.ROUND
            color = Color.argb(specAlpha, 255, 252, 232)
        }
        canvas.drawPath(specPath, specPaint)

        // Small bright glossy dot on the top-left shoulder
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb((specAlpha * 0.92f).toInt().coerceIn(0, 255), 255, 255, 245)
        }
        canvas.drawCircle(s * 0.42f, s * 0.38f, 5.2f, dotPaint)

        // Authentic curved horizontal carrot ridges/grooves
        if (Color.alpha(grooveCol) > 0) {
            val gPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 5.2f
                strokeCap = Paint.Cap.ROUND
                color = grooveCol
            }
            canvas.drawArc(RectF(s * 0.34f, s * 0.44f, s * 0.61f, s * 0.51f), 12f, 118f, false, gPaint)
            canvas.drawArc(RectF(s * 0.40f, s * 0.56f, s * 0.65f, s * 0.63f), 38f, 122f, false, gPaint)
            canvas.drawArc(RectF(s * 0.37f, s * 0.68f, s * 0.59f, s * 0.74f), 15f, 115f, false, gPaint)
            canvas.drawArc(RectF(s * 0.43f, s * 0.78f, s * 0.57f, s * 0.83f), 30f, 115f, false, gPaint)
        }

        // Crisp dark outline so every carrot reads sharply against the planet & neighbors
        val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 7.5f
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            color = outlineCol
        }
        canvas.drawPath(path, outlinePaint)
        return path
    }

    private fun drawLeafCrown(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        leafLen: Float,
        lightCol: Int,
        midCol: Int,
        darkCol: Int,
        outlineCol: Int
    ) {
        val angles = floatArrayOf(-38f, 38f, 0f)
        val lengths = floatArrayOf(leafLen * 0.88f, leafLen * 0.88f, leafLen * 1.06f)
        val widths = floatArrayOf(leafLen * 0.38f, leafLen * 0.38f, leafLen * 0.42f)

        for (i in angles.indices) {
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(angles[i])
            val len = lengths[i]
            val w = widths[i]
            val leaf = Path().apply {
                moveTo(0f, 4f)
                cubicTo(-w, -len * 0.35f, -w * 0.75f, -len * 0.92f, 0f, -len)
                cubicTo(w * 0.75f, -len * 0.92f, w, -len * 0.35f, 0f, 4f)
                close()
            }
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                shader = LinearGradient(
                    -w * 0.4f, -len, w * 0.4f, 0f,
                    intArrayOf(lightCol, midCol, darkCol),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawPath(leaf, fill)

            val vein = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3.5f
                strokeCap = Paint.Cap.ROUND
                color = Color.argb(170, 236, 255, 224)
            }
            canvas.drawLine(0f, -len * 0.18f, 0f, -len * 0.78f, vein)

            val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 6f
                strokeJoin = Paint.Join.ROUND
                color = outlineCol
            }
            canvas.drawPath(leaf, outline)
            canvas.restore()
        }
    }

    private fun drawGoldenCrown(canvas: Canvas, cx: Float, bottomY: Float, width: Float, height: Float) {
        val hw = width * 0.5f
        val path = Path().apply {
            moveTo(cx - hw * 0.76f, bottomY)
            lineTo(cx - hw, bottomY - height * 0.88f)
            lineTo(cx - hw * 0.36f, bottomY - height * 0.42f)
            lineTo(cx, bottomY - height * 1.06f)
            lineTo(cx + hw * 0.36f, bottomY - height * 0.42f)
            lineTo(cx + hw, bottomY - height * 0.88f)
            lineTo(cx + hw * 0.76f, bottomY)
            close()
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                cx - hw, bottomY - height, cx + hw, bottomY,
                intArrayOf(
                    Color.rgb(255, 252, 214),
                    Color.rgb(255, 210, 38),
                    Color.rgb(206, 128, 0)
                ),
                floatArrayOf(0f, 0.50f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(path, fill)

        val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6.2f
            strokeJoin = Paint.Join.ROUND
            color = Color.rgb(92, 46, 0)
        }
        canvas.drawPath(path, outline)

        // Bright golden crown tip pearls
        val pearlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.rgb(255, 250, 206)
        }
        canvas.drawCircle(cx - hw, bottomY - height * 0.88f, 6.2f, pearlPaint)
        canvas.drawCircle(cx, bottomY - height * 1.06f, 7.5f, pearlPaint)
        canvas.drawCircle(cx + hw, bottomY - height * 0.88f, 6.2f, pearlPaint)

        // Sparkling ruby-gold jewel in the crown center
        val gemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.rgb(255, 64, 96)
        }
        canvas.drawCircle(cx, bottomY - height * 0.26f, 7.2f, gemPaint)
        val gemGlint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.rgb(255, 240, 245)
        }
        canvas.drawCircle(cx - 2f, bottomY - height * 0.29f, 2.5f, gemGlint)
    }

    private fun drawOrbitalRingHalf(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
        tiltDeg: Float,
        startDeg: Float,
        sweepDeg: Float,
        outerCol: Int,
        coreCol: Int
    ) {
        canvas.save()
        canvas.rotate(tiltDeg, cx, cy)
        val oval = RectF(cx - rx, cy - ry, cx + rx, cy + ry)

        val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 13f
            strokeCap = Paint.Cap.ROUND
            color = outerCol
        }
        canvas.drawArc(oval, startDeg, sweepDeg, false, outerPaint)

        val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5.5f
            strokeCap = Paint.Cap.ROUND
            color = coreCol
        }
        canvas.drawArc(oval, startDeg, sweepDeg, false, corePaint)
        canvas.restore()
    }

    private fun drawLightningArc(canvas: Canvas, pts: FloatArray, glowCol: Int, coreCol: Int) {
        if (pts.size < 4) return
        val path = Path().apply {
            moveTo(pts[0], pts[1])
            var i = 2
            while (i + 1 < pts.size) {
                lineTo(pts[i], pts[i + 1])
                i += 2
            }
        }
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 10.5f
            strokeJoin = Paint.Join.MITER
            strokeCap = Paint.Cap.ROUND
            color = glowCol
        }
        val core = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4.2f
            strokeJoin = Paint.Join.MITER
            strokeCap = Paint.Cap.ROUND
            color = coreCol
        }
        canvas.drawPath(path, glow)
        canvas.drawPath(path, core)
    }

    private fun drawRadialHalo(canvas: Canvas, cx: Float, cy: Float, radius: Float, centerArgb: Int) {
        val r = Color.red(centerArgb)
        val g = Color.green(centerArgb)
        val b = Color.blue(centerArgb)
        val a = Color.alpha(centerArgb).coerceAtMost(112) // strictly < 0.48 alpha -> pure Pass 2 additive glow!
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = RadialGradient(
                cx, cy, radius,
                intArrayOf(
                    Color.argb(a, r, g, b),
                    Color.argb((a * 0.52f).toInt(), r, g, b),
                    Color.argb(0, r, g, b)
                ),
                floatArrayOf(0.18f, 0.62f, 1.0f),
                Shader.TileMode.CLAMP
            )
            maskFilter = BlurMaskFilter(8f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawCircle(cx, cy, radius, paint)
    }

    private fun drawSparkleStar(canvas: Canvas, cx: Float, cy: Float, radius: Float, color: Int) {
        val path = Path()
        val inner = radius * 0.24f
        for (i in 0 until 8) {
            val ang = (i * PI / 4.0).toFloat()
            val rr = if (i % 2 == 0) radius else inner
            val px = cx + cos(ang) * rr
            val py = cy + sin(ang) * rr
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            this.color = color
        }
        canvas.drawPath(path, paint)
    }
}
