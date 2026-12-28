package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.LoreChapter
import com.example.ui.components.TactileBevelButton
import com.example.ui.theme.CrispFrost
import com.example.ui.theme.GoldJackpot
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.WarmParchmentText
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class ParallaxMote(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val depth: Float,      // 0.65 (far) .. 2.6 (near foreground)
    val speedY: Float,
    val phase: Float,
    val isAccent: Boolean
)

/**
 * Full-Bleed 2.5D Parallax Animated "Video"-Style Lore Cutscene:
 *  - Multi-layer depth stack: Ken Burns camera-panned artwork (1.0x), volumetric light beams (1.55x),
 *    foreground stardust/ember motes (2.4x), and interactive finger-drag 2.5D parallax tilt!
 *  - Story-reel top progress timeline with automatic beat-by-beat narrative captions directly over the art,
 *    plus tap-left/tap-right scrubbing and instant Skip/Continue CTA.
 */
@Composable
fun LoreInterludeOverlay(
    chapter: LoreChapter,
    isReplayFromDiary: Boolean = false,
    onContinue: () -> Unit
) {
    val accent = Color(chapter.accentHex)
    val totalBeats = 1 + chapter.paragraphs.size // Beat 0 = Cinematic Title Shot, Beats 1..N = Story Captions
    var currentBeat by remember(chapter.id) { mutableIntStateOf(0) }
    val beatProgress = remember(chapter.id) { Animatable(0f) }

    // Interactive finger-drag parallax offset (springs gently back to center on release)
    var rawDragX by remember(chapter.id) { mutableFloatStateOf(0f) }
    var rawDragY by remember(chapter.id) { mutableFloatStateOf(0f) }
    val dragX by animateFloatAsState(
        targetValue = rawDragX,
        animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = 0.78f),
        label = "parallaxDragX"
    )
    val dragY by animateFloatAsState(
        targetValue = rawDragY,
        animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = 0.78f),
        label = "parallaxDragY"
    )

    // Continuous Ken Burns ambient camera motion + particle drift clock
    val infinite = rememberInfiniteTransition(label = "loreCinemaMotion")
    val ambientPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ambientPhase"
    )
    val ctaPulse by infinite.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.032f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ctaPulse"
    )

    // Per-beat camera framing (shifts focal area smoothly on every narrative beat!)
    val targetCamZoom = when (currentBeat % 4) {
        0 -> 1.18f
        1 -> 1.25f
        2 -> 1.30f
        else -> 1.22f
    }
    val targetCamPanX = when (currentBeat % 4) {
        0 -> -26f
        1 -> 28f
        2 -> -18f
        else -> 14f
    }
    val targetCamPanY = when (currentBeat % 4) {
        0 -> -18f
        1 -> 10f
        2 -> -12f
        else -> 16f
    }
    val camZoom by animateFloatAsState(
        targetValue = targetCamZoom,
        animationSpec = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
        label = "camZoom"
    )
    val camPanX by animateFloatAsState(
        targetValue = targetCamPanX,
        animationSpec = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
        label = "camPanX"
    )
    val camPanY by animateFloatAsState(
        targetValue = targetCamPanY,
        animationSpec = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
        label = "camPanY"
    )

    // Auto-advance story-reel timeline per beat
    LaunchedEffect(chapter.id, currentBeat) {
        beatProgress.snapTo(0f)
        val durationMs = if (currentBeat == 0) 3800 else 5600
        beatProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
        )
        if (currentBeat < totalBeats - 1) {
            currentBeat += 1
        }
    }

    // Deterministic foreground/midground atmospheric motes seeded by chapter.id
    val motes = remember(chapter.id) {
        List(30) { idx ->
            val seed = (chapter.id * 97 + idx * 31 + 13)
            val rx = ((seed * 1103515245L + 12345L) and 0xFFFFL) / 65535f
            val ry = (((seed + 17) * 1103515245L + 54321L) and 0xFFFFL) / 65535f
            val depth = when (idx % 3) {
                0 -> 0.85f
                1 -> 1.55f
                else -> 2.45f
            }
            ParallaxMote(
                xFrac = rx,
                yFrac = ry,
                radiusDp = 1.4f + (idx % 4) * 0.95f * (depth * 0.55f),
                depth = depth,
                speedY = 0.035f + (idx % 5) * 0.014f,
                phase = idx * 0.62f,
                isAccent = idx % 2 == 0
            )
        }
    }

    BackHandler(onBack = onContinue)

    val driftX = sin(ambientPhase) * 18f
    val driftY = cos(ambientPhase * 0.7f) * 12f
    val bgOffsetX = camPanX + driftX + dragX * 0.35f
    val bgOffsetY = camPanY + driftY + dragY * 0.35f
    val subtleRotZ = (sin(ambientPhase * 0.5f) * 0.75f) + (dragX * 0.012f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .pointerInput(chapter.id, totalBeats) {
                detectTapGestures { offset ->
                    val width = size.width.coerceAtLeast(1)
                    if (offset.x < width * 0.32f) {
                        if (currentBeat > 0) currentBeat -= 1
                    } else {
                        if (currentBeat < totalBeats - 1) currentBeat += 1
                    }
                }
            }
            .pointerInput(chapter.id) {
                detectDragGestures(
                    onDragEnd = {
                        rawDragX = 0f
                        rawDragY = 0f
                    },
                    onDragCancel = {
                        rawDragX = 0f
                        rawDragY = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        rawDragX = (rawDragX + dragAmount.x * 0.35f).coerceIn(-68f, 68f)
                        rawDragY = (rawDragY + dragAmount.y * 0.35f).coerceIn(-46f, 46f)
                    }
                )
            }
            .testTag("lore_interlude_overlay")
    ) {
        // LAYER 1 (1.0x Depth): Full-Bleed Animated Ken Burns + 2.5D Parallax Artwork
        val previewPainter = if (LocalInspectionMode.current) {
            painterResource(chapter.imageRes)
        } else {
            null
        }
        AsyncImage(
            model = chapter.imageRes,
            contentDescription = chapter.title,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val zoomBreath = sin(ambientPhase * 0.5f) * 0.025f
                    scaleX = camZoom + zoomBreath
                    scaleY = camZoom + zoomBreath
                    translationX = bgOffsetX
                    translationY = bgOffsetY
                    rotationZ = subtleRotZ
                }
        )

        // LAYER 2 (1.55x Depth) & LAYER 3 (2.4x Depth): Volumetric Light Beams + Floating Parallax Particles
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Mid-depth drifting atmospheric aura glow (moves faster than backdrop for 2.5D parallax)
            val beamCenterX = w * 0.52f + bgOffsetX * 1.55f + sin(ambientPhase) * w * 0.08f
            val beamCenterY = h * 0.36f + bgOffsetY * 1.55f + cos(ambientPhase) * h * 0.04f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.24f),
                        accent.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(beamCenterX, beamCenterY),
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = Offset(beamCenterX, beamCenterY)
            )

            // Secondary lower accent light sweep
            val sweepX = w * 0.28f - bgOffsetX * 1.3f
            val sweepY = h * 0.72f + bgOffsetY * 1.3f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (chapter.isFinale) GoldJackpot else accent).copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(sweepX, sweepY),
                    radius = w * 0.55f
                ),
                radius = w * 0.55f,
                center = Offset(sweepX, sweepY)
            )

            // Foreground & midground glowing stardust / ember particles
            val timeNorm = ambientPhase / (2.0 * PI).toFloat()
            motes.forEach { mote ->
                val yProgress = (mote.yFrac - timeNorm * mote.speedY * 2.5f + 2f) % 1f
                val swayX = sin(ambientPhase * 1.3f + mote.phase) * 14f * mote.depth
                val px = ((mote.xFrac * w + bgOffsetX * mote.depth * 1.35f + swayX) % w + w) % w
                val py = ((yProgress * h + bgOffsetY * mote.depth * 1.15f) % h + h) % h
                val twinkle = 0.42f + 0.58f * ((sin(ambientPhase * 2.2f + mote.phase) + 1f) * 0.5f)
                val baseColor = if (mote.isAccent) accent else WarmParchmentText
                val radPx = mote.radiusDp.dp.toPx()

                // Soft halo
                drawCircle(
                    color = baseColor.copy(alpha = 0.18f * twinkle),
                    radius = radPx * 2.8f,
                    center = Offset(px, py)
                )
                // Bright core
                drawCircle(
                    color = baseColor.copy(alpha = 0.78f * twinkle),
                    radius = radPx,
                    center = Offset(px, py)
                )
            }
        }

        // LAYER 4: Cinematic Letterbox Gradient Scrims (High readability over any bright art!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.00f to Color(0xCC04070E),
                        0.20f to Color(0x2804070E),
                        0.46f to Color(0x1404070E),
                        0.68f to Color(0xB8040812),
                        0.86f to Color(0xEB04070F),
                        1.00f to Color(0xFA03060C)
                    )
                )
        )

        // LAYER 5: Foreground HUD — Video Story Timeline, Floating Captions & Action Controls
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // TOP SECTION: Story-Reel Progress Bars + Act Pill + Skip Button
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Multi-segment video timeline bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    repeat(totalBeats) { idx ->
                        val segFill = when {
                            idx < currentBeat -> 1f
                            idx == currentBeat -> beatProgress.value.coerceIn(0f, 1f)
                            else -> 0f
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.5.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.22f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(segFill)
                                    .clip(CircleShape)
                                    .background(if (chapter.isFinale) GoldJackpot else accent)
                            )
                        }
                    }
                }

                // Header row: Act + Planet badge (left) and SALTA button (right, 48dp touch target)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        color = Color(0xAA060B15),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.72f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${chapter.actLabel} • ${chapter.planetName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = WarmParchmentText,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(CircleShape)
                            .background(Color(0x99060B15))
                            .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                            .clickable(onClick = onContinue)
                            .padding(horizontal = 14.dp)
                            .testTag("lore_close_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "SALTA",
                                style = MaterialTheme.typography.labelMedium,
                                color = CrispFrost,
                                fontWeight = FontWeight.Bold
                            )
                            Icon(
                                imageVector = Icons.Filled.FastForward,
                                contentDescription = "Salta filmato",
                                tint = CrispFrost,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            // BOTTOM SECTION: Floating Animated Subtitles Directly Over Parallax Art + CTA
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val cinematicShadow = remember {
                    Shadow(
                        color = Color(0xE6000000),
                        offset = Offset(0f, 3f),
                        blurRadius = 10f
                    )
                }

                // Animated Story Captions (fade + subtle upward cinema slide on each beat)
                AnimatedContent(
                    targetState = currentBeat,
                    transitionSpec = {
                        (fadeIn(tween(420)) + slideInVertically(tween(420)) { it / 6 })
                            .togetherWith(fadeOut(tween(260)) + slideOutVertically(tween(260)) { -it / 10 })
                    },
                    label = "loreBeatCaption",
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            // Subtle opposite parallax shift for foreground typography!
                            translationX = -dragX * 0.14f
                            translationY = -dragY * 0.10f
                        }
                ) { beat ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Chapter Tag Pill
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(2.5.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                            Text(
                                text = chapter.chapterTag.uppercase(),
                                style = MaterialTheme.typography.labelMedium.copy(shadow = cinematicShadow),
                                color = accent,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.4.sp
                            )
                        }

                        if (beat == 0) {
                            // Beat 0: Dramatic Opening Title Card Floating Over the Moving Artwork
                            Text(
                                text = chapter.title,
                                style = MaterialTheme.typography.headlineMedium.copy(shadow = cinematicShadow),
                                color = if (chapter.isFinale) GoldJackpot else WarmParchmentText,
                                fontWeight = FontWeight.Black,
                                lineHeight = 34.sp
                            )
                            Text(
                                text = if (chapter.isFinale) {
                                    "EPILOGO DELLA SPEDIZIONE • ${chapter.planetName.uppercase()}"
                                } else {
                                    "DESTINAZIONE ORBITALE • ${chapter.planetName.uppercase()}"
                                },
                                style = MaterialTheme.typography.labelLarge.copy(shadow = cinematicShadow),
                                color = CrispFrost.copy(alpha = 0.86f),
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.9.sp
                            )
                        } else {
                            // Beats 1..N: Subtitle-style Narrative Captions Directly Over the Art
                            Text(
                                text = chapter.title,
                                style = MaterialTheme.typography.titleMedium.copy(shadow = cinematicShadow),
                                color = if (chapter.isFinale) GoldJackpot else accent,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            val paraIndex = (beat - 1).coerceIn(0, (chapter.paragraphs.size - 1).coerceAtLeast(0))
                            val paragraphText = chapter.paragraphs.getOrNull(paraIndex).orEmpty()
                            Text(
                                text = paragraphText,
                                style = MaterialTheme.typography.bodyLarge.copy(shadow = cinematicShadow),
                                color = Color(0xFFF6F9FF),
                                fontWeight = FontWeight.Medium,
                                lineHeight = 25.sp
                            )

                            // Final Beat also reveals the glowing Ship Transmission Quote
                            if (beat == totalBeats - 1) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0x99060C18))
                                        .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(32.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                    )
                                    Text(
                                        text = chapter.transmissionQuote,
                                        style = MaterialTheme.typography.bodySmall.copy(shadow = cinematicShadow),
                                        fontStyle = FontStyle.Italic,
                                        color = accent,
                                        lineHeight = 18.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // Subtle Tap-Scrub Hint Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (currentBeat < totalBeats - 1) {
                            "Tocca per avanzare • Trascina per 2.5D"
                        } else {
                            "Trasmissione completata • Trascina per 2.5D"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = CrispFrost.copy(alpha = 0.65f)
                    )
                    Text(
                        text = "${currentBeat + 1}/$totalBeats",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Black
                    )
                }

                // Primary Action CTA (pulses gently on final beat)
                val isFinalBeat = currentBeat >= totalBeats - 1
                TactileBevelButton(
                    onClick = onContinue,
                    topColor = if (chapter.isFinale) GoldJackpot else accent,
                    bottomColor = (if (chapter.isFinale) GoldJackpot else accent).copy(alpha = 0.72f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .graphicsLayer {
                            val s = if (isFinalBeat) ctaPulse else 1f
                            scaleX = s
                            scaleY = s
                        }
                        .testTag("lore_continue_button")
                ) {
                    Icon(
                        imageVector = if (chapter.isFinale) Icons.Filled.AutoAwesome else Icons.Filled.RocketLaunch,
                        contentDescription = null,
                        tint = ObsidianVoid,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isReplayFromDiary) "TORNA AL DIARIO" else chapter.ctaLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = ObsidianVoid,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
