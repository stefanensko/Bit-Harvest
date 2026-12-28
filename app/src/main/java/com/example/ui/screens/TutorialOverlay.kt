package com.example.ui.screens

import android.content.Context
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.TactileBevelButton
import com.example.ui.theme.BioEmerald
import com.example.ui.theme.BioEmeraldLip
import com.example.ui.theme.CrispFrost
import com.example.ui.theme.GoldJackpot
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ShardCyan
import com.example.ui.theme.WarmParchmentText
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class TutorialStep {
    NONE,
    ROTATE_CAMERA,
    HARVEST_FIRST_CARROT,
    EARN_FIRST_UPGRADE,
    OPEN_EVO_TREE,
    BUY_FIRST_NODE,
    EXPLAIN_CONTRACTS,
    CELEBRATE
}

/** Where Prof. Radice physically aims his 3D neon laser wand. */
enum class WandTarget {
    PLANET_UP,
    EVO_DOWN_LEFT,
    BUY_DOWN_RIGHT,
    CONTRACTS_UP_RIGHT,
    CENTER
}

object TutorialPrefs {
    private const val PREFS_NAME = "bitharvest_tutorial_prefs"
    private const val KEY_DONE_V2 = "tutorial_3d_done_v2"

    fun isCompleted(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_DONE_V2, false)

    fun markCompleted(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DONE_V2, true)
            .apply()
    }

    fun reset(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DONE_V2, false)
            .apply()
    }
}

/**
 * Frameless floating 3D Prof. Radice (no square/circle portrait box!) bobbing in 3D space
 * and physically pointing his glowing neon laser wand toward the target element,
 * paired with a compact punk speech bubble.
 */
@Composable
fun ProfRadiceSpeechCard(
    stepBadge: String,
    title: String,
    message: String,
    accent: Color = BioEmerald,
    wandTarget: WandTarget = WandTarget.PLANET_UP,
    ctaLabel: String? = null,
    onCtaClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "radice3D")
    val bobY by infinite.animateFloat(
        initialValue = -5f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(tween(1350), RepeatMode.Reverse),
        label = "bobY"
    )
    val tiltZ by infinite.animateFloat(
        initialValue = -3.5f,
        targetValue = 3.5f,
        animationSpec = infiniteRepeatable(tween(1700), RepeatMode.Reverse),
        label = "tiltZ"
    )
    val laserPulse by infinite.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "laserPulse"
    )

    // Base rotation & flip so his wand physically points at the target!
    // Source sprite holds wand pointing up-right.
    val (baseRotZ, flipX, mascotOnRight) = when (wandTarget) {
        WandTarget.PLANET_UP -> Triple(-14f, 1f, false)
        WandTarget.EVO_DOWN_LEFT -> Triple(42f, -1f, true)
        WandTarget.BUY_DOWN_RIGHT -> Triple(44f, 1f, false)
        WandTarget.CONTRACTS_UP_RIGHT -> Triple(-26f, 1f, true)
        WandTarget.CENTER -> Triple(0f, 1f, false)
    }

    val bubbleShape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = if (mascotOnRight) 18.dp else 4.dp,
        bottomEnd = if (mascotOnRight) 4.dp else 18.dp
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy((-14).dp)
    ) {
        val mascotComposable: @Composable () -> Unit = {
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .graphicsLayer {
                        translationY = bobY * density
                        rotationZ = baseRotZ + tiltZ
                        scaleX = flipX
                    },
                contentAlignment = Alignment.Center
            ) {
                // Soft radial neon aura behind the floating 3D mascot (no box!)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.30f * laserPulse), Color.Transparent),
                            center = Offset(size.width * 0.52f, size.height * 0.58f),
                            radius = size.minDimension * 0.52f
                        )
                    )
                    // Animated laser pointer beam extending from wand tip (top-right of sprite)
                    val tip = Offset(size.width * 0.88f, size.height * 0.16f)
                    val end = Offset(size.width * 1.18f, size.height * (-0.06f))
                    drawLine(
                        color = accent.copy(alpha = 0.85f * laserPulse),
                        start = tip,
                        end = end,
                        strokeWidth = 3.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = laserPulse),
                        radius = 4.dp.toPx(),
                        center = tip
                    )
                    drawCircle(
                        color = accent.copy(alpha = 0.45f * laserPulse),
                        radius = 10.dp.toPx(),
                        center = tip
                    )
                }

                Image(
                    painter = painterResource(id = R.drawable.img_mascot_prof_radice),
                    contentDescription = "Prof. Radice 3D",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        val bubbleComposable: @Composable () -> Unit = {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(bottom = 6.dp)
                    .clip(bubbleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xEB09121C), Color(0xEB0F1928))
                        )
                    )
                    .border(
                        width = 1.5.dp,
                        brush = Brush.horizontalGradient(
                            listOf(accent.copy(alpha = laserPulse), GoldJackpot.copy(alpha = 0.8f), accent.copy(alpha = laserPulse))
                        ),
                        shape = bubbleShape
                    )
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "PROF. RADICE • $stepBadge",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Black,
                        fontSize = 9.5.sp
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = GoldJackpot,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmParchmentText,
                        lineHeight = 16.sp
                    )

                    if (ctaLabel != null && onCtaClick != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        TactileBevelButton(
                            onClick = onCtaClick,
                            topColor = BioEmerald,
                            bottomColor = BioEmeraldLip,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                        ) {
                            Text(
                                text = ctaLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = ObsidianVoid,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }
        }

        if (mascotOnRight) {
            bubbleComposable()
            mascotComposable()
        } else {
            mascotComposable()
            bubbleComposable()
        }
    }
}

/**
 * 2.2s Controlled Collapse / Black Hole Singularity animation before Prestige executes.
 */
@Composable
fun BlackHolePrestigeOverlay(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val p = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = (p * 0.92f).coerceIn(0.15f, 0.95f))),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.48f
            val maxR = size.minDimension * 0.52f
            val coreR = (maxR * 0.24f) * (0.25f + p * 0.95f) * if (p > 0.85f) (1f - (p - 0.85f) / 0.15f * 0.7f) else 1f

            // Swirling outer accretion halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF000000),
                        Color(0xFF7B2FF7).copy(alpha = 0.85f * (1f - p * 0.2f)),
                        Color(0xFFFFA726).copy(alpha = 0.55f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = (maxR * (0.35f + p * 0.75f)).coerceAtLeast(10f)
                ),
                center = Offset(cx, cy),
                radius = maxR * (0.35f + p * 0.75f)
            )

            // Gravitational lensing rings
            for (ring in 1..4) {
                val r = coreR * (1.25f + ring * 0.42f)
                drawCircle(
                    color = if (ring % 2 == 0) GoldJackpot.copy(alpha = 0.65f - ring * 0.1f) else Color(0xFFB56CFF).copy(alpha = 0.7f - ring * 0.1f),
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = (3.5f - ring * 0.5f).dp.toPx())
                )
            }

            // Sucked-in star/carrot debris spiraling inward
            val particles = 36
            for (i in 0 until particles) {
                val seed = i * 1.6180339f
                val angle = seed * 6.283f + p * (7.5f + (i % 5) * 1.1f)
                val startDist = maxR * (0.45f + (i % 7) * 0.12f)
                val dist = (startDist * (1f - p * 0.92f)).coerceAtLeast(coreR * 0.4f)
                val px = cx + cos(angle) * dist
                val py = cy + sin(angle) * dist
                val tailAngle = angle - 0.24f
                val tx = cx + cos(tailAngle) * (dist + 18.dp.toPx() * (1f - p * 0.5f))
                val ty = cy + sin(tailAngle) * (dist + 18.dp.toPx() * (1f - p * 0.5f))
                val col = when (i % 3) {
                    0 -> GoldJackpot
                    1 -> ShardCyan
                    else -> Color(0xFFFF7A2E)
                }
                drawLine(
                    color = col.copy(alpha = (1f - p * 0.35f).coerceIn(0.2f, 1f)),
                    start = Offset(px, py),
                    end = Offset(tx, ty),
                    strokeWidth = 2.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Event Horizon pitch-black core
            drawCircle(
                color = Color.Black,
                radius = coreR.coerceAtLeast(4f),
                center = Offset(cx, cy)
            )
            drawCircle(
                color = GoldJackpot.copy(alpha = 0.9f),
                radius = coreR.coerceAtLeast(4f),
                center = Offset(cx, cy),
                style = Stroke(width = 2.4.dp.toPx())
            )

            // Final white flash right before reset
            if (p > 0.88f) {
                val flashAlpha = ((p - 0.88f) / 0.12f).coerceIn(0f, 1f)
                drawRect(color = Color.White.copy(alpha = flashAlpha * 0.85f))
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 78.dp)
        ) {
            Text(
                text = if (p < 0.55f) "COLLASSO GRAVITAZIONALE..." else "SINGOLARITÀ COMPLETATA!",
                style = MaterialTheme.typography.titleMedium,
                color = GoldJackpot,
                fontWeight = FontWeight.Black
            )
            Text(
                text = "Sto risucchiando l'intero sistema solare...",
                style = MaterialTheme.typography.bodySmall,
                color = CrispFrost
            )
        }
    }
}

/**
 * Ironic, transgressive post-Prestige cameo by 3D Prof. Radice!
 * Appears right after the Black Hole resets the run.
 */
@Composable
fun ProfRadicePrestigeCameoOverlay(
    prestigeCount: Long,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val jokeTitle = when {
        prestigeCount <= 1L -> "Complimenti genio, hai rotto tutto."
        prestigeCount == 2L -> "Di nuovo?! Hai il dito pesante eh."
        else -> "Prestigio #$prestigeCount... sei ufficialmente un piromane."
    }
    val jokeMessage = when {
        prestigeCount <= 1L ->
            "Hai appena risucchiato un intero sistema solare in un buco nero solo per due carote in più. Rispetto.\n\n" +
                "Da qui in poi i pianeti si rigenerano con una mappa tutta nuova: i Crediti ripartono da zero, ma ti tieni stretti Punti Prestigio, Mutazioni, Codex, Reliquie e Medaglie. Adesso spingi più forte di prima."
        else ->
            "Un altro sistema polverizzato. Il sindacato delle carote ti ha messo una taglia sulla testa.\n\n" +
                "Mondi procedurali nuovi di zecca, moltiplicatori permanenti più sporchi che mai. Rimetti mano all'albero Prestigio e spacca tutto."
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xAA040810))
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        ProfRadiceSpeechCard(
            stepBadge = "PRESTIGIO #$prestigeCount",
            title = jokeTitle,
            message = jokeMessage,
            accent = Color(0xFFB56CFF),
            wandTarget = WandTarget.CENTER,
            ctaLabel = "OK, RICOMINCIO A SPACCARE",
            onCtaClick = onDismiss
        )
    }
}

/** Animated bouncing neon pointer arrow used to highlight the Evolution Tree & first upgrade node! */
@Composable
fun BouncingTutorialArrow(
    pointDown: Boolean = true,
    label: String,
    accent: Color = BioEmerald,
    modifier: Modifier = Modifier
) {
    val bounce by rememberInfiniteTransition(label = "arrowBounce").animateFloat(
        initialValue = -6f,
        targetValue = 7f,
        animationSpec = infiniteRepeatable(tween(480), RepeatMode.Reverse),
        label = "arrowY"
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.offset(y = bounce.dp)
    ) {
        if (!pointDown) {
            Icon(
                imageVector = Icons.Filled.ArrowUpward,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(30.dp)
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color(0xEE081410))
                .border(1.4.dp, accent, RoundedCornerShape(50))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.TouchApp,
                contentDescription = null,
                tint = GoldJackpot,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = CrispFrost,
                fontWeight = FontWeight.Black,
                fontSize = 10.5.sp
            )
        }
        if (pointDown) {
            Spacer(modifier = Modifier.height(2.dp))
            Icon(
                imageVector = Icons.Filled.ArrowDownward,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(32.dp)
            )
        }
    }
}
