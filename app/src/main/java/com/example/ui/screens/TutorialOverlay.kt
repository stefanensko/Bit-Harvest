package com.example.ui.screens

import android.content.Context
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.TactileBevelButton
import com.example.ui.theme.BioEmerald
import com.example.ui.theme.BioEmeraldLip
import com.example.ui.theme.CrispFrost
import com.example.ui.theme.GoldJackpot
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ShardCyan
import com.example.ui.theme.WarmParchmentText
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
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

/** Fallback direction when exact pixel target coordinates are not provided. */
enum class WandTarget {
    PLANET_UP,
    EVO_DOWN_LEFT,
    BUY_DOWN_RIGHT,
    CONTRACTS_UP_RIGHT,
    CENTER
}

object TutorialPrefs {
    private const val PREFS_NAME = "bitharvest_tutorial_prefs"
    private const val KEY_DONE_V2 = "tutorial_3d_done_v3"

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
 * Full-screen Spotlight Cutout Overlay:
 *  - Darkens the entire screen EXCEPT [targetRect] (which shines cleanly through a BlendMode.Clear cutout!)
 *  - Surrounds [targetRect] with a pulsing glowing neon halo so the user immediately sees what to tap
 *  - Blocks accidental taps outside [targetRect] while allowing 100% native taps directly on the button
 *  - Optionally draws a crisp neon laser beam from [wandTipRoot] straight to the edge of [targetRect]!
 */
@Composable
fun TutorialSpotlightOverlay(
    targetRect: Rect?,
    accent: Color = BioEmerald,
    wandTipRoot: Offset? = null,
    blockOutsideClicks: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (targetRect == null || targetRect.isEmpty) return

    val density = LocalDensity.current
    val padPx = with(density) { 6.dp.toPx() }
    val cornerPx = with(density) { 16.dp.toPx() }
    val cutout = Rect(
        left = (targetRect.left - padPx).coerceAtLeast(0f),
        top = (targetRect.top - padPx).coerceAtLeast(0f),
        right = targetRect.right + padPx,
        bottom = targetRect.bottom + padPx
    )

    val infinite = rememberInfiniteTransition(label = "spotlightPulse")
    val pulse by infinite.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "glowPulse"
    )
    val dashPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 36f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Restart),
        label = "laserDash"
    )

    var overlayOrigin by remember { mutableStateOf(Offset.Zero) }
    var overlaySize by remember { mutableStateOf(Size.Zero) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                val b = coords.boundsInRoot()
                overlayOrigin = Offset(b.left, b.top)
                overlaySize = Size(b.width, b.height)
            }
    ) {
        val localCutout = Rect(
            left = cutout.left - overlayOrigin.x,
            top = cutout.top - overlayOrigin.y,
            right = cutout.right - overlayOrigin.x,
            bottom = cutout.bottom - overlayOrigin.y
        )

        // 4 invisible touch-eating blockers around the cutout so ONLY the glowing target can be tapped!
        if (blockOutsideClicks && overlaySize.width > 0f && overlaySize.height > 0f) {
            val eatTouches = Modifier.pointerInput(localCutout) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent()
                        ev.changes.forEach { it.consume() }
                    }
                }
            }
            with(density) {
                // Top blocker
                if (localCutout.top > 0f) {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(0, 0) }
                            .width(overlaySize.width.toDp())
                            .height(localCutout.top.coerceAtLeast(0f).toDp())
                            .then(eatTouches)
                    )
                }
                // Bottom blocker
                val botTop = localCutout.bottom.coerceIn(0f, overlaySize.height)
                if (botTop < overlaySize.height) {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(0, botTop.roundToInt()) }
                            .width(overlaySize.width.toDp())
                            .height((overlaySize.height - botTop).coerceAtLeast(0f).toDp())
                            .then(eatTouches)
                    )
                }
                // Left blocker
                if (localCutout.left > 0f) {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(0, localCutout.top.roundToInt().coerceAtLeast(0)) }
                            .width(localCutout.left.coerceAtLeast(0f).toDp())
                            .height(localCutout.height.coerceAtLeast(0f).toDp())
                            .then(eatTouches)
                    )
                }
                // Right blocker
                val rightLeft = localCutout.right.coerceIn(0f, overlaySize.width)
                if (rightLeft < overlaySize.width) {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(rightLeft.roundToInt(), localCutout.top.roundToInt().coerceAtLeast(0)) }
                            .width((overlaySize.width - rightLeft).coerceAtLeast(0f).toDp())
                            .height(localCutout.height.coerceAtLeast(0f).toDp())
                            .then(eatTouches)
                    )
                }
            }
        }

        // Dark spotlight scrim with BlendMode.Clear hole + glowing neon rim + exact laser beam from wand tip
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        ) {
            // 1. Darken everything else
            drawRect(color = Color(0xBD03070E))

            // 2. Cut out the target button so it shines at 100% brightness
            drawRoundRect(
                color = Color.Transparent,
                topLeft = Offset(localCutout.left, localCutout.top),
                size = Size(localCutout.width, localCutout.height),
                cornerRadius = CornerRadius(cornerPx, cornerPx),
                blendMode = BlendMode.Clear
            )

            // 3. Outer glowing neon bloom around the target button
            drawRoundRect(
                color = accent.copy(alpha = 0.28f * pulse),
                topLeft = Offset(localCutout.left - 5.dp.toPx(), localCutout.top - 5.dp.toPx()),
                size = Size(localCutout.width + 10.dp.toPx(), localCutout.height + 10.dp.toPx()),
                cornerRadius = CornerRadius(cornerPx + 5.dp.toPx(), cornerPx + 5.dp.toPx()),
                style = Stroke(width = 8.dp.toPx())
            )
            drawRoundRect(
                color = accent.copy(alpha = 0.95f * pulse),
                topLeft = Offset(localCutout.left, localCutout.top),
                size = Size(localCutout.width, localCutout.height),
                cornerRadius = CornerRadius(cornerPx, cornerPx),
                style = Stroke(width = 2.6.dp.toPx())
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.80f * pulse),
                topLeft = Offset(localCutout.left + 1.dp.toPx(), localCutout.top + 1.dp.toPx()),
                size = Size((localCutout.width - 2.dp.toPx()).coerceAtLeast(1f), (localCutout.height - 2.dp.toPx()).coerceAtLeast(1f)),
                cornerRadius = CornerRadius(cornerPx, cornerPx),
                style = Stroke(width = 1.dp.toPx())
            )

            // 4. Laser beam attached strictly to Prof. Radice's wandTip -> exact nearest point on target cutout!
            if (wandTipRoot != null) {
                val start = Offset(wandTipRoot.x - overlayOrigin.x, wandTipRoot.y - overlayOrigin.y)
                val targetCenter = localCutout.center
                val end = clampToRectEdge(start, targetCenter, localCutout)

                // Outer laser glow
                drawLine(
                    color = accent.copy(alpha = 0.35f * pulse),
                    start = start,
                    end = end,
                    strokeWidth = 9.dp.toPx(),
                    cap = StrokeCap.Round
                )
                // Animated energy core
                drawLine(
                    color = accent.copy(alpha = 0.95f),
                    start = start,
                    end = end,
                    strokeWidth = 3.2.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(22f, 10f), -dashPhase)
                )
                // White-hot inner core
                drawLine(
                    color = Color.White.copy(alpha = 0.85f),
                    start = start,
                    end = end,
                    strokeWidth = 1.3.dp.toPx(),
                    cap = StrokeCap.Round
                )
                // Impact flare right on the target button border
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, accent.copy(alpha = 0.85f), Color.Transparent),
                        center = end,
                        radius = 14.dp.toPx() * pulse
                    ),
                    radius = 14.dp.toPx() * pulse,
                    center = end
                )
            }
        }
    }
}

private fun clampToRectEdge(start: Offset, center: Offset, rect: Rect): Offset {
    val clampedX = start.x.coerceIn(rect.left, rect.right)
    val clampedY = start.y.coerceIn(rect.top, rect.bottom)
    // If start is somehow inside rect, aim at center
    if (start.x in rect.left..rect.right && start.y in rect.top..rect.bottom) return center
    return Offset(clampedX, clampedY)
}

/**
 * True real-time 3D-shaded, articulated Prof. Radice + compact punk speech bubble!
 * - Volumetric 3D carrot body with specular ridges, rim lighting, swaying 3D punk leaf hair,
 *   3D cyberpunk goggles with tracking pupils, and an articulated 3D arm + neon wand.
 * - Computes exact aim angle via atan2(targetRoot - shoulderRoot) so his wand ALWAYS points
 *   mathematically at the exact target (Planet, Albero Evoluzione, Buy Button, or Contratti & Lab)!
 * - Reports exact [onWandTipPositioned] in root coordinates so [TutorialSpotlightOverlay]
 *   attaches the laser beam directly to the wand tip with ZERO detachment!
 */
@Composable
fun ProfRadiceSpeechCard(
    stepBadge: String,
    title: String,
    message: String,
    accent: Color = BioEmerald,
    wandTarget: WandTarget = WandTarget.PLANET_UP,
    targetPointRoot: Offset? = null,
    onWandTipPositioned: ((Offset) -> Unit)? = null,
    ctaLabel: String? = null,
    onCtaClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "radice3DRig")
    val bobY by infinite.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(tween(1250), RepeatMode.Reverse),
        label = "bobY"
    )
    val leafSway by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(950), RepeatMode.Reverse),
        label = "leafSway"
    )
    val laserPulse by infinite.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
        label = "laserPulse"
    )
    val blinkCycle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3400), RepeatMode.Restart),
        label = "blink"
    )
    val eyeOpen = if (blinkCycle > 0.94f) 0.12f else 1f

    val mascotOnRight = wandTarget == WandTarget.EVO_DOWN_LEFT || wandTarget == WandTarget.CONTRACTS_UP_RIGHT
    val bubbleShape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = if (mascotOnRight) 18.dp else 4.dp,
        bottomEnd = if (mascotOnRight) 4.dp else 18.dp
    )

    var mascotBoundsRoot by remember { mutableStateOf<Rect?>(null) }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy((-4).dp)
    ) {
        val mascotComposable: @Composable () -> Unit = {
            // Compute exact shoulder & aim angle in root coordinates!
            val bounds = mascotBoundsRoot
            val fallbackAngleRad = when (wandTarget) {
                WandTarget.PLANET_UP -> -1.10f
                WandTarget.EVO_DOWN_LEFT -> 2.35f
                WandTarget.BUY_DOWN_RIGHT -> 0.72f
                WandTarget.CONTRACTS_UP_RIGHT -> -0.78f
                WandTarget.CENTER -> -0.35f
            }

            val aimAngleRad = if (bounds != null && targetPointRoot != null) {
                val shoulderRoot = Offset(
                    x = bounds.left + bounds.width * 0.50f,
                    y = bounds.top + bounds.height * 0.60f
                )
                atan2(targetPointRoot.y - shoulderRoot.y, targetPointRoot.x - shoulderRoot.x)
            } else {
                fallbackAngleRad
            }

            // 3D perspective turn toward the aim direction!
            val turnY = (cos(aimAngleRad) * 18f).coerceIn(-20f, 20f)
            val tiltX = (-sin(aimAngleRad) * 10f).coerceIn(-12f, 12f)

            Box(
                modifier = Modifier
                    .size(112.dp)
                    .onGloballyPositioned { coords ->
                        val b = coords.boundsInRoot()
                        mascotBoundsRoot = b
                        // Compute exact wand tip in root coordinates and notify spotlight overlay!
                        val shoulderRoot = Offset(
                            x = b.left + b.width * 0.50f,
                            y = b.top + b.height * 0.60f + bobY * coords.size.height / 112f
                        )
                        val wandLenPx = b.width * 0.56f
                        val tipRoot = Offset(
                            x = shoulderRoot.x + cos(aimAngleRad) * wandLenPx,
                            y = shoulderRoot.y + sin(aimAngleRad) * wandLenPx
                        )
                        onWandTipPositioned?.invoke(tipRoot)
                    }
                    .graphicsLayer {
                        cameraDistance = 14f * density
                        translationY = bobY * density
                        rotationY = turnY
                        rotationX = tiltX
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val cx = w * 0.50f
                    val cy = h * 0.56f

                    // 1. Soft floating 3D ground/ambient neon aura
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.28f * laserPulse), Color.Transparent),
                            center = Offset(cx, cy + h * 0.08f),
                            radius = w * 0.48f
                        ),
                        radius = w * 0.48f,
                        center = Offset(cx, cy + h * 0.08f)
                    )

                    // 2. 3D Punk Leafy Mohawk (5 volumetric shaded leaves swaying independently)
                    val leafAngles = floatArrayOf(-0.62f, -0.30f, 0.02f, 0.34f, 0.64f)
                    val leafLengths = floatArrayOf(0.24f, 0.30f, 0.34f, 0.28f, 0.22f)
                    for (i in leafAngles.indices) {
                        val a = -PI.toFloat() / 2f + leafAngles[i] + leafSway * 0.07f * (if (i % 2 == 0) 1f else -0.8f)
                        val len = h * leafLengths[i]
                        val base = Offset(cx + (i - 2) * w * 0.032f, h * 0.28f)
                        val tip = Offset(base.x + cos(a) * len, base.y + sin(a) * len)
                        val perp = Offset(-sin(a), cos(a)) * (w * 0.065f)
                        val leafPath = Path().apply {
                            moveTo(base.x - perp.x * 0.45f, base.y - perp.y * 0.45f)
                            quadraticTo(
                                (base.x + tip.x) * 0.5f - perp.x,
                                (base.y + tip.y) * 0.5f - perp.y,
                                tip.x,
                                tip.y
                            )
                            quadraticTo(
                                (base.x + tip.x) * 0.5f + perp.x,
                                (base.y + tip.y) * 0.5f + perp.y,
                                base.x + perp.x * 0.45f,
                                base.y + perp.y * 0.45f
                            )
                            close()
                        }
                        drawPath(
                            path = leafPath,
                            brush = Brush.linearGradient(
                                colors = listOf(Color(0xFF0A6B3B), Color(0xFF1EE882), Color(0xFFA8FFCE)),
                                start = base,
                                end = tip
                            )
                        )
                        drawPath(
                            path = leafPath,
                            color = Color(0xFF042616),
                            style = Stroke(width = 1.2.dp.toPx())
                        )
                    }

                    // 3. 3D Volumetric Tapered Carrot Body
                    val topY = h * 0.26f
                    val botY = h * 0.90f
                    val topHalfW = w * 0.24f
                    val bodyPath = Path().apply {
                        moveTo(cx - topHalfW, topY + h * 0.06f)
                        cubicTo(
                            cx - topHalfW * 0.95f, topY - h * 0.03f,
                            cx + topHalfW * 0.95f, topY - h * 0.03f,
                            cx + topHalfW, topY + h * 0.06f
                        )
                        cubicTo(
                            cx + topHalfW * 0.98f, h * 0.58f,
                            cx + topHalfW * 0.34f, h * 0.84f,
                            cx, botY
                        )
                        cubicTo(
                            cx - topHalfW * 0.34f, h * 0.84f,
                            cx - topHalfW * 0.98f, h * 0.58f,
                            cx - topHalfW, topY + h * 0.06f
                        )
                        close()
                    }
                    // 3D cylindrical directional shading (bright left-front specular -> rich orange -> deep shadow rim)
                    drawPath(
                        path = bodyPath,
                        brush = Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.00f to Color(0xFFFFB74D),
                                0.25f to Color(0xFFFF7A1A),
                                0.65f to Color(0xFFD84315),
                                1.00f to Color(0xFF6E1A08)
                            ),
                            startX = cx - topHalfW,
                            endX = cx + topHalfW
                        )
                    )
                    // 3D glossy vertical specular highlight strip
                    drawLine(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.0f)),
                            startY = topY + h * 0.05f,
                            endY = botY - h * 0.12f
                        ),
                        start = Offset(cx - topHalfW * 0.46f, topY + h * 0.09f),
                        end = Offset(cx - topHalfW * 0.16f, botY - h * 0.16f),
                        strokeWidth = 4.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    // Organic 3D carrot horizontal ridges
                    for (rIdx in 0..2) {
                        val ry = h * (0.64f + rIdx * 0.085f)
                        val rw = topHalfW * (0.62f - rIdx * 0.16f)
                        drawLine(
                            color = Color(0xFF7A2008).copy(alpha = 0.65f),
                            start = Offset(cx - rw * 0.5f, ry),
                            end = Offset(cx + rw * 0.8f, ry + 1.5.dp.toPx()),
                            strokeWidth = 1.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    // Neon rim light on silhouette
                    drawPath(
                        path = bodyPath,
                        color = Color(0xFFFFCA6B).copy(alpha = 0.7f),
                        style = Stroke(width = 1.4.dp.toPx())
                    )

                    // 4. 3D Cyberpunk Goggles (strap + metallic bevel rings + cyan glass + tracking pupils!)
                    val eyeY = h * 0.44f
                    val eyeSpan = w * 0.115f
                    val goggleR = w * 0.105f
                    // Dark cyber strap wrapping around the 3D body
                    drawLine(
                        color = Color(0xFF1A2233),
                        start = Offset(cx - topHalfW * 0.96f, eyeY),
                        end = Offset(cx + topHalfW * 0.96f, eyeY),
                        strokeWidth = 5.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    val pupilLook = Offset(cos(aimAngleRad) * goggleR * 0.30f, sin(aimAngleRad) * goggleR * 0.25f)
                    for (side in listOf(-1f, 1f)) {
                        val ex = cx + side * eyeSpan
                        val ec = Offset(ex, eyeY)
                        // 3D metallic goggle bezel
                        drawCircle(
                            brush = Brush.linearGradient(
                                colors = listOf(Color(0xFF90A4AE), Color(0xFF263238)),
                                start = Offset(ex - goggleR, eyeY - goggleR),
                                end = Offset(ex + goggleR, eyeY + goggleR)
                            ),
                            radius = goggleR + 2.2.dp.toPx(),
                            center = ec
                        )
                        // Glowing cyan glass lens
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF84FFFF), Color(0xFF00ACC1), Color(0xFF003647)),
                                center = Offset(ex - goggleR * 0.25f, eyeY - goggleR * 0.25f),
                                radius = goggleR * 1.15f
                            ),
                            radius = goggleR,
                            center = ec
                        )
                        // Expressive tracking pupil (with blink!)
                        val pCenter = ec + pupilLook
                        drawOval(
                            color = Color(0xFF07131B),
                            topLeft = Offset(pCenter.x - goggleR * 0.34f, pCenter.y - goggleR * 0.36f * eyeOpen),
                            size = Size(goggleR * 0.68f, (goggleR * 0.72f * eyeOpen).coerceAtLeast(1.5f))
                        )
                        // Lens specular highlight dot
                        drawCircle(
                            color = Color.White.copy(alpha = 0.85f),
                            radius = goggleR * 0.22f,
                            center = Offset(ex - goggleR * 0.32f, eyeY - goggleR * 0.34f)
                        )
                    }

                    // 5. Cheeky ironic punk smirk
                    val mouthPath = Path().apply {
                        moveTo(cx - w * 0.08f, h * 0.565f)
                        quadraticTo(cx + w * 0.02f, h * 0.61f, cx + w * 0.11f, h * 0.548f)
                    }
                    drawPath(
                        path = mouthPath,
                        color = Color(0xFF3E1004),
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                    )

                    // 6. Articulated 3D Arm + Gloved Hand + Neon Laser Wand pointing EXACTLY along aimAngleRad!
                    val shoulder = Offset(cx, h * 0.60f)
                    val dir = Offset(cos(aimAngleRad), sin(aimAngleRad))
                    val handPos = shoulder + dir * (w * 0.26f)
                    val wandTip = shoulder + dir * (w * 0.56f)

                    // 3D arm
                    drawLine(
                        color = Color(0xFFD84315),
                        start = shoulder,
                        end = handPos,
                        strokeWidth = 6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color(0xFFFFAB40),
                        start = shoulder,
                        end = handPos,
                        strokeWidth = 2.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    // Cyber glove
                    drawCircle(
                        color = Color(0xFF1E293B),
                        radius = 5.2.dp.toPx(),
                        center = handPos
                    )
                    drawCircle(
                        color = ShardCyan,
                        radius = 5.2.dp.toPx(),
                        center = handPos,
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                    // Wand metallic shaft
                    drawLine(
                        color = Color(0xFF263238),
                        start = handPos,
                        end = wandTip,
                        strokeWidth = 4.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = accent,
                        start = handPos + dir * (w * 0.06f),
                        end = wandTip,
                        strokeWidth = 2.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    // Glowing emitter crystal right at the exact wand tip!
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White, accent, Color.Transparent),
                            center = wandTip,
                            radius = 10.dp.toPx() * laserPulse
                        ),
                        radius = 10.dp.toPx() * laserPulse,
                        center = wandTip
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 3.2.dp.toPx(),
                        center = wandTip
                    )

                    // If no external spotlight overlay is drawing the full laser beam, draw a short attached pointer beam right from wandTip!
                    if (onWandTipPositioned == null) {
                        val shortEnd = wandTip + dir * (w * 0.26f)
                        drawLine(
                            color = accent.copy(alpha = 0.85f * laserPulse),
                            start = wandTip,
                            end = shortEnd,
                            strokeWidth = 2.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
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
                            listOf(Color(0xF209121C), Color(0xF20F1928))
                        )
                    )
                    .border(
                        width = 1.6.dp,
                        brush = Brush.horizontalGradient(
                            listOf(accent.copy(alpha = laserPulse), GoldJackpot.copy(alpha = 0.85f), accent.copy(alpha = laserPulse))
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

            for (ring in 1..4) {
                val r = coreR * (1.25f + ring * 0.42f)
                drawCircle(
                    color = if (ring % 2 == 0) GoldJackpot.copy(alpha = 0.65f - ring * 0.1f) else Color(0xFFB56CFF).copy(alpha = 0.7f - ring * 0.1f),
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = (3.5f - ring * 0.5f).dp.toPx())
                )
            }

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

/** Animated bouncing neon pointer arrow used to highlight interactive targets. */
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
