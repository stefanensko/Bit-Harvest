package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PlaqueBottomSurface
import com.example.ui.theme.PlaqueInnerSlot
import com.example.ui.theme.PlaqueRimGlow
import com.example.ui.theme.PlaqueTopSurface

/**
 * Sleek OLED Smoked-Glass Sci-Fi Panel with razor-thin luminous rim and subtle gradient depth.
 * Zero muddy bevels or fake white plastic bars — designed to let the glowing 3D planet shine.
 */
@Composable
fun TactileGamePlaque(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    topColor: Color = PlaqueTopSurface,
    bottomColor: Color = PlaqueBottomSurface,
    accentRim: Color = PlaqueRimGlow,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        accentRim.copy(alpha = 0.72f),
                        accentRim.copy(alpha = 0.16f)
                    )
                ),
                shape = shape
            ),
        content = content
    )
}

/**
 * Crisp OLED Sci-Fi Action Button with clean gradient energy fill, luminous edge, and tactile press scale.
 */
@Composable
fun TactileBevelButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    topColor: Color,
    bottomColor: Color = topColor,
    cornerRadius: Dp = 14.dp,
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape = RoundedCornerShape(cornerRadius)

    val activeTop = if (enabled) topColor else PlaqueTopSurface
    val activeBot = if (enabled) bottomColor else PlaqueBottomSurface
    val borderCol = if (enabled) Color.White.copy(alpha = 0.30f) else HairlineBorder.copy(alpha = 0.5f)

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .scale(if (pressed && enabled) 0.97f else 1f)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(activeTop, activeBot)))
            .border(1.dp, borderCol, shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            content = content
        )
    }
}

/**
 * Compact OLED Glass Circular/Squircle Icon Button:
 * Reserves a guaranteed 48.dp touch target while displaying a refined 40.dp smoked-glass medallion!
 */
@Composable
fun TactileSquareIconButton(
    icon: ImageVector,
    iconTint: Color,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    topColor: Color = PlaqueTopSurface,
    bottomColor: Color = PlaqueBottomSurface,
    accentRim: Color = PlaqueRimGlow,
    badgeColor: Color? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val visualShape = RoundedCornerShape(13.dp)

    Box(
        modifier = modifier
            .size(48.dp)
            .testTag(testTag)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .scale(if (pressed) 0.92f else 1f)
                .clip(visualShape)
                .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(accentRim.copy(alpha = 0.85f), accentRim.copy(alpha = 0.22f))
                    ),
                    shape = visualShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }

        if (badgeColor != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 3.dp, end = 3.dp)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(ObsidianVoid)
                    .padding(1.5.dp)
                    .clip(CircleShape)
                    .background(badgeColor)
            )
        }
    }
}

/**
 * Sleek Luminous Plasma Progress Bar with recessed dark track and glowing horizontal gradient fill.
 */
@Composable
fun TactileGameProgressBar(
    progress: Float,
    fillTop: Color,
    fillBottom: Color = fillTop,
    modifier: Modifier = Modifier,
    barHeight: Dp = 6.dp
) {
    val clamped = progress.coerceIn(0f, 1f)
    val shape = RoundedCornerShape(50)

    Box(
        modifier = modifier
            .height(barHeight)
            .clip(shape)
            .background(PlaqueInnerSlot)
            .border(0.8.dp, HairlineBorder.copy(alpha = 0.7f), shape)
    ) {
        if (clamped > 0.004f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(clamped)
                    .clip(shape)
                    .background(Brush.horizontalGradient(listOf(fillBottom, fillTop)))
            )
        }
    }
}
