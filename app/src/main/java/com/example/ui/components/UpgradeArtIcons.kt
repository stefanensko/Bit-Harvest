package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.GameCatalog
import com.example.engine3d.CarrotSpriteAtlas
import com.example.game.CarrotTier
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Bespoke multi-layered sci-fi game emblems for every upgrade card, replacing generic Material icons.
 */
@Composable
fun UpgradeArtEmblem(
    upgradeId: String,
    accent: Color,
    active: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp
) {
    val primary = if (active) accent else accent.copy(alpha = 0.45f)
    val glow = if (active) accent.copy(alpha = 0.28f) else Color.Transparent
    val core = if (active) Color(0xFFFFFBF0) else Color(0xFF8C9DB8)

    if (upgradeId == GameCatalog.UP_VALUE) {
        val goldCarrot = remember { CarrotSpriteAtlas.hudIconForTier(CarrotTier.ROYAL_GOLD) }
        Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
            Image(
                bitmap = goldCarrot,
                contentDescription = null,
                alpha = if (active) 1f else 0.55f,
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val r = minOf(w, h) * 0.44f

        if (active) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glow, Color.Transparent),
                    center = Offset(cx, cy),
                    radius = r * 1.35f
                ),
                radius = r * 1.35f,
                center = Offset(cx, cy)
            )
        }

        when (upgradeId) {
            GameCatalog.UP_DAMAGE -> {
                // Orbital Plasma Cannon Emitter + Hot Laser Beam
                val beamPath = Path().apply {
                    moveTo(w * 0.20f, h * 0.80f)
                    lineTo(w * 0.78f, h * 0.22f)
                }
                drawPath(beamPath, primary.copy(alpha = 0.45f), style = Stroke(width = w * 0.22f, cap = StrokeCap.Round))
                drawPath(beamPath, primary, style = Stroke(width = w * 0.11f, cap = StrokeCap.Round))
                drawPath(beamPath, core, style = Stroke(width = w * 0.045f, cap = StrokeCap.Round))
                // Muzzle impact flare
                drawCircle(primary, radius = w * 0.14f, center = Offset(w * 0.78f, h * 0.22f))
                drawCircle(core, radius = w * 0.07f, center = Offset(w * 0.78f, h * 0.22f))
                // Emitter base housing
                drawCircle(Color(0xFF152033), radius = w * 0.15f, center = Offset(w * 0.24f, h * 0.76f))
                drawCircle(primary, radius = w * 0.15f, center = Offset(w * 0.24f, h * 0.76f), style = Stroke(width = w * 0.06f))
            }

            GameCatalog.UP_CRIT -> {
                // Tactical Precision Reticle + 4-Point Star Burst
                drawCircle(primary, radius = r * 0.82f, center = Offset(cx, cy), style = Stroke(width = w * 0.07f))
                val tick = r * 0.34f
                drawLine(primary, Offset(cx, cy - r * 1.08f), Offset(cx, cy - r * 0.56f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
                drawLine(primary, Offset(cx, cy + r * 0.56f), Offset(cx, cy + r * 1.08f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
                drawLine(primary, Offset(cx - r * 1.08f, cy), Offset(cx - r * 0.56f, cy), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
                drawLine(primary, Offset(cx + r * 0.56f, cy), Offset(cx + r * 1.08f, cy), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
                val star = Path().apply {
                    moveTo(cx, cy - tick)
                    lineTo(cx + tick * 0.35f, cy - tick * 0.35f)
                    lineTo(cx + tick, cy)
                    lineTo(cx + tick * 0.35f, cy + tick * 0.35f)
                    lineTo(cx, cy + tick)
                    lineTo(cx - tick * 0.35f, cy + tick * 0.35f)
                    lineTo(cx - tick, cy)
                    lineTo(cx - tick * 0.35f, cy - tick * 0.35f)
                    close()
                }
                drawPath(star, core)
            }

            GameCatalog.UP_RADIUS -> {
                // Expanding Orbital Plasma Wave Rings
                drawCircle(primary.copy(alpha = 0.38f), radius = r * 1.0f, center = Offset(cx, cy), style = Stroke(width = w * 0.06f))
                drawCircle(primary.copy(alpha = 0.72f), radius = r * 0.66f, center = Offset(cx, cy), style = Stroke(width = w * 0.075f))
                drawCircle(primary, radius = r * 0.30f, center = Offset(cx, cy))
                drawCircle(core, radius = r * 0.14f, center = Offset(cx, cy))
            }

            GameCatalog.UP_WORKERS -> {
                // Autonomous Sci-Fi Harvester Drone Rover (chassis + glowing visor + twin treads)
                drawRoundRect(
                    color = primary.copy(alpha = 0.85f),
                    topLeft = Offset(w * 0.12f, h * 0.58f),
                    size = Size(w * 0.76f, h * 0.24f),
                    cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
                )
                val dome = Path().apply {
                    moveTo(w * 0.22f, h * 0.58f)
                    lineTo(w * 0.32f, h * 0.28f)
                    lineTo(w * 0.68f, h * 0.28f)
                    lineTo(w * 0.78f, h * 0.58f)
                    close()
                }
                drawPath(dome, Color(0xFF152236))
                drawPath(dome, primary, style = Stroke(width = w * 0.065f, join = StrokeJoin.Round))
                // Glowing scanner eye visor
                drawRoundRect(
                    color = core,
                    topLeft = Offset(w * 0.36f, h * 0.38f),
                    size = Size(w * 0.28f, h * 0.11f),
                    cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
                )
                // Twin wheel cores
                drawCircle(Color(0xFF060A13), radius = w * 0.08f, center = Offset(w * 0.27f, h * 0.70f))
                drawCircle(Color(0xFF060A13), radius = w * 0.08f, center = Offset(w * 0.73f, h * 0.70f))
            }

            GameCatalog.UP_SPEED -> {
                // Twin Turbo Plasma Chevrons
                val chev1 = Path().apply {
                    moveTo(w * 0.20f, h * 0.24f)
                    lineTo(w * 0.50f, h * 0.50f)
                    lineTo(w * 0.20f, h * 0.76f)
                }
                val chev2 = Path().apply {
                    moveTo(w * 0.52f, h * 0.22f)
                    lineTo(w * 0.84f, h * 0.50f)
                    lineTo(w * 0.52f, h * 0.78f)
                }
                drawPath(chev1, primary.copy(alpha = 0.55f), style = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(chev2, primary, style = Stroke(width = w * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(chev2, core, style = Stroke(width = w * 0.045f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }

            GameCatalog.UP_DRILL_ROVERS -> {
                // Armored Heavy Mining Drill Cone + Twin Tracks
                val drillPath = Path().apply {
                    moveTo(w * 0.26f, h * 0.62f)
                    lineTo(cx, h * 0.14f)
                    lineTo(w * 0.74f, h * 0.62f)
                    close()
                }
                drawPath(drillPath, primary.copy(alpha = 0.28f))
                drawPath(drillPath, primary, style = Stroke(width = w * 0.075f, join = StrokeJoin.Round))
                drawLine(core, Offset(w * 0.36f, h * 0.48f), Offset(w * 0.64f, h * 0.42f), strokeWidth = w * 0.055f, cap = StrokeCap.Round)
                drawLine(core, Offset(w * 0.42f, h * 0.34f), Offset(w * 0.58f, h * 0.28f), strokeWidth = w * 0.05f, cap = StrokeCap.Round)
                drawRoundRect(
                    color = Color(0xFF152033),
                    topLeft = Offset(w * 0.16f, h * 0.64f),
                    size = Size(w * 0.68f, h * 0.20f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
                )
                drawRoundRect(
                    color = primary,
                    topLeft = Offset(w * 0.16f, h * 0.64f),
                    size = Size(w * 0.68f, h * 0.20f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                    style = Stroke(width = w * 0.06f)
                )
            }

            GameCatalog.UP_DRONE_ROVERS -> {
                // Sleek Hovering Quad-Wing Aerial Harvester Drone
                drawLine(primary, Offset(w * 0.14f, h * 0.34f), Offset(w * 0.86f, h * 0.34f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
                drawCircle(primary, radius = w * 0.11f, center = Offset(w * 0.18f, h * 0.34f), style = Stroke(width = w * 0.055f))
                drawCircle(primary, radius = w * 0.11f, center = Offset(w * 0.82f, h * 0.34f), style = Stroke(width = w * 0.055f))
                val pod = Path().apply {
                    moveTo(cx, h * 0.24f)
                    lineTo(w * 0.68f, h * 0.52f)
                    lineTo(cx, h * 0.74f)
                    lineTo(w * 0.32f, h * 0.52f)
                    close()
                }
                drawPath(pod, Color(0xFF141E33))
                drawPath(pod, primary, style = Stroke(width = w * 0.07f, join = StrokeJoin.Round))
                drawCircle(core, radius = w * 0.09f, center = Offset(cx, h * 0.50f))
                // Downward AoE beam cone
                drawLine(primary.copy(alpha = 0.65f), Offset(cx, h * 0.76f), Offset(w * 0.34f, h * 0.90f), strokeWidth = w * 0.05f, cap = StrokeCap.Round)
                drawLine(primary.copy(alpha = 0.65f), Offset(cx, h * 0.76f), Offset(w * 0.66f, h * 0.90f), strokeWidth = w * 0.05f, cap = StrokeCap.Round)
            }

            GameCatalog.UP_BASES -> {
                // Futuristic Planetary Outpost Dome + Beacon Spire
                drawLine(primary, Offset(cx, h * 0.14f), Offset(cx, h * 0.42f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
                drawCircle(core, radius = w * 0.085f, center = Offset(cx, h * 0.16f))
                val base = Path().apply {
                    moveTo(w * 0.14f, h * 0.80f)
                    lineTo(w * 0.24f, h * 0.44f)
                    lineTo(w * 0.76f, h * 0.44f)
                    lineTo(w * 0.86f, h * 0.80f)
                    close()
                }
                drawPath(base, Color(0xFF141E33))
                drawPath(base, primary, style = Stroke(width = w * 0.07f, join = StrokeJoin.Round))
                drawLine(primary, Offset(w * 0.30f, h * 0.64f), Offset(w * 0.70f, h * 0.64f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
            }

            GameCatalog.UP_SKILL_PULSE -> {
                // Orbital Shockwave Pulse Emblem: jagged electric bolt inside pulsing energy ring
                drawCircle(primary.copy(alpha = 0.42f), radius = r * 1.0f, center = Offset(cx, cy), style = Stroke(width = w * 0.065f))
                val bolt = Path().apply {
                    moveTo(w * 0.56f, h * 0.16f)
                    lineTo(w * 0.32f, h * 0.52f)
                    lineTo(w * 0.52f, h * 0.52f)
                    lineTo(w * 0.42f, h * 0.86f)
                    lineTo(w * 0.70f, h * 0.45f)
                    lineTo(w * 0.50f, h * 0.45f)
                    close()
                }
                drawPath(bolt, primary)
                drawPath(bolt, core, style = Stroke(width = w * 0.035f, join = StrokeJoin.Round))
            }

            GameCatalog.UP_SKILL_OVERCLOCK -> {
                // Swarm Overclock Reactor: concentric speed arcs + turbo core
                drawArc(
                    color = primary,
                    startAngle = -140f,
                    sweepAngle = 220f,
                    useCenter = false,
                    topLeft = Offset(cx - r * 0.92f, cy - r * 0.92f),
                    size = Size(r * 1.84f, r * 1.84f),
                    style = Stroke(width = w * 0.085f, cap = StrokeCap.Round)
                )
                drawLine(core, Offset(cx, cy), Offset(cx + r * 0.55f, cy - r * 0.42f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                drawCircle(primary, radius = w * 0.14f, center = Offset(cx, cy))
                drawCircle(core, radius = w * 0.06f, center = Offset(cx, cy))
            }

            GameCatalog.UP_SKILL_MAGNET -> {
                // Solar Magnet Emblem: radiant U-magnet pulling golden energy sparks
                drawArc(
                    color = primary,
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.24f, h * 0.26f),
                    size = Size(w * 0.52f, h * 0.52f),
                    style = Stroke(width = w * 0.12f, cap = StrokeCap.Butt)
                )
                drawLine(primary, Offset(w * 0.24f, h * 0.52f), Offset(w * 0.24f, h * 0.26f), strokeWidth = w * 0.12f, cap = StrokeCap.Round)
                drawLine(primary, Offset(w * 0.76f, h * 0.52f), Offset(w * 0.76f, h * 0.26f), strokeWidth = w * 0.12f, cap = StrokeCap.Round)
                drawCircle(core, radius = w * 0.07f, center = Offset(w * 0.24f, h * 0.24f))
                drawCircle(core, radius = w * 0.07f, center = Offset(w * 0.76f, h * 0.24f))
            }

            else -> {
                // Hexagonal Planetary Sector Grid Emblem (UP_SECTOR_BONUS)
                val hex = Path()
                for (i in 0 until 6) {
                    val ang = (PI / 3.0 * i - PI / 6.0).toFloat()
                    val px = cx + cos(ang) * r * 0.92f
                    val py = cy + sin(ang) * r * 0.92f
                    if (i == 0) hex.moveTo(px, py) else hex.lineTo(px, py)
                }
                hex.close()
                drawPath(hex, primary.copy(alpha = 0.22f))
                drawPath(hex, primary, style = Stroke(width = w * 0.075f, join = StrokeJoin.Round))
                drawCircle(core, radius = r * 0.24f, center = Offset(cx, cy))
            }
        }
    }
}
