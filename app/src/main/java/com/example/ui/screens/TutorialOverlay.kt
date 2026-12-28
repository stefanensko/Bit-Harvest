package com.example.ui.screens

import android.content.Context
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

enum class TutorialStep {
    NONE,
    ROTATE_CAMERA,
    HARVEST_FIRST_CARROT,
    EARN_FIRST_UPGRADE,
    OPEN_EVO_TREE,
    BUY_FIRST_NODE,
    CELEBRATE
}

object TutorialPrefs {
    private const val PREFS_NAME = "bitharvest_tutorial_prefs"
    private const val KEY_DONE_V1 = "planet1_tutorial_done_v1"

    fun isCompleted(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_DONE_V1, false)

    fun markCompleted(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DONE_V1, true)
            .apply()
    }
}

/**
 * Bio-Punk Neon Speech Bubble featuring Prof. Radice (goggles + neon laser pointer wand!)
 * guiding the player step-by-step across Planet 1.
 */
@Composable
fun ProfRadiceSpeechCard(
    stepBadge: String,
    title: String,
    message: String,
    accent: Color = BioEmerald,
    ctaLabel: String? = null,
    onCtaClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(18.dp)
    val pulse by rememberInfiniteTransition(label = "radiceGlow").animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "radiceRim"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xF20D1A16), Color(0xF2101A2B), Color(0xF2141E2E))
                )
            )
            .border(
                width = 1.8.dp,
                brush = Brush.horizontalGradient(
                    listOf(accent.copy(alpha = pulse), GoldJackpot.copy(alpha = 0.85f * pulse), accent.copy(alpha = pulse))
                ),
                shape = shape
            )
            .padding(10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Prof. Radice Bio-Punk Glowing Portrait Medallion
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF07110E))
                        .border(2.2.dp, accent.copy(alpha = pulse), CircleShape)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_mascot_prof_radice),
                        contentDescription = "Prof. Radice",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(66.dp)
                            .clip(CircleShape)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(accent.copy(alpha = 0.22f))
                                .border(0.8.dp, accent, RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 1.5.dp)
                        ) {
                            Text(
                                text = "PROF. RADICE • $stepBadge",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                fontWeight = FontWeight.Black,
                                fontSize = 9.5.sp
                            )
                        }
                    }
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
                }
            }

            if (ctaLabel != null && onCtaClick != null) {
                TactileBevelButton(
                    onClick = onCtaClick,
                    topColor = BioEmerald,
                    bottomColor = BioEmeraldLip,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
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
