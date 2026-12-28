package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PrecisionManufacturing
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.BuyQuantity
import com.example.data.EvolutionBranch
import com.example.data.EvolutionCatalog
import com.example.data.EvolutionNodeSpec
import com.example.data.GameCatalog
import com.example.data.NodeCurrency
import com.example.data.NodeIconKind
import com.example.data.NumberFormatter
import com.example.data.SkillTreeTab
import com.example.game.BitHarvestUiState
import com.example.ui.components.TactileBevelButton
import com.example.ui.theme.BioEmerald
import com.example.ui.theme.CrispFrost
import com.example.ui.theme.GoldJackpot
import com.example.ui.theme.GoldJackpotLip
import com.example.ui.theme.HarvestAmber
import com.example.ui.theme.HarvestAmberLip
import com.example.ui.theme.MutedSage
import com.example.ui.theme.MythicViolet
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ShardCyan
import com.example.ui.theme.WarmParchmentText
import kotlin.math.roundToInt

private fun iconForKind(kind: NodeIconKind): ImageVector = when (kind) {
    NodeIconKind.CORE -> Icons.Filled.Stars
    NodeIconKind.DAMAGE -> Icons.Filled.Bolt
    NodeIconKind.CRIT -> Icons.Filled.Whatshot
    NodeIconKind.RADIUS -> Icons.Filled.Adjust
    NodeIconKind.PULSE -> Icons.Filled.FlashOn
    NodeIconKind.OVERCLOCK -> Icons.Filled.LocalFireDepartment
    NodeIconKind.ROVER -> Icons.Filled.PrecisionManufacturing
    NodeIconKind.SPEED -> Icons.Filled.Speed
    NodeIconKind.BASE -> Icons.Filled.Home
    NodeIconKind.DRILL -> Icons.Filled.MyLocation
    NodeIconKind.DRONE -> Icons.Filled.Explore
    NodeIconKind.VALUE -> Icons.Filled.MonetizationOn
    NodeIconKind.SECTOR -> Icons.Filled.GridView
    NodeIconKind.MAGNET -> Icons.Filled.AutoAwesome
    NodeIconKind.CHAIN -> Icons.Filled.FlashOn
    NodeIconKind.FURY -> Icons.Filled.Whatshot
    NodeIconKind.SHARD -> Icons.Filled.Diamond
    NodeIconKind.PRESTIGE -> Icons.Filled.Stars
    NodeIconKind.OVERDRIVE -> Icons.Filled.LocalFireDepartment
    NodeIconKind.ANOMALY -> Icons.Filled.Explore
    NodeIconKind.START_CASH -> Icons.Filled.RocketLaunch
}

@Composable
fun EvolutionTreeDialog(
    initialTab: SkillTreeTab = SkillTreeTab.EVOLUTION,
    uiState: BitHarvestUiState,
    tutorialBuyGuide: Boolean = false,
    onPurchaseNode: (String) -> Unit,
    onSetBuyQuantity: (BuyQuantity) -> Unit,
    onExecutePrestige: () -> Unit,
    onDismiss: () -> Unit
) {
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    val nodes = EvolutionCatalog.nodesForTab(activeTab)
    var selectedNodeId by remember(activeTab) { mutableStateOf(nodes.firstOrNull()?.id ?: "") }
    val selectedNode = nodes.firstOrNull { it.id == selectedNodeId } ?: nodes.firstOrNull()

    // Interactive pan & zoom state for the constellation canvas
    var panX by remember(activeTab) { mutableFloatStateOf(0f) }
    var panY by remember(activeTab) { mutableFloatStateOf(0f) }
    var zoom by remember(activeTab) { mutableFloatStateOf(0.92f) }
    var buyButtonBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var wandTipRoot by remember { mutableStateOf<androidx.compose.ui.geometry.Offset?>(null) }

    val pulse by rememberInfiniteTransition(label = "constellationPulse").animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(880), RepeatMode.Reverse),
        label = "constellationGlow"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        listOf(Color(0xFF1A120D), Color(0xFF100B08), Color(0xFF080605))
                    )
                )
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // ==================== TOP BAR (Reference Style: Tabs + Currency Pill) ====================
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xE60B0907))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SkillTreeTab.entries.forEach { tab ->
                            val isSel = tab == activeTab
                            val hasAff = EvolutionCatalog.canAffordAnyInTab(uiState.save, tab) ||
                                (tab == SkillTreeTab.PRESTIGE && uiState.canPrestigeNow)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clickable { activeTab = tab }
                                    .padding(vertical = 2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isSel) WarmParchmentText else MutedSage,
                                        fontWeight = if (isSel) FontWeight.Black else FontWeight.SemiBold
                                    )
                                    if (hasAff && !isSel) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(GoldJackpot)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Box(
                                    modifier = Modifier
                                        .width(if (isSel) 96.dp else 0.dp)
                                        .height(2.5.dp)
                                        .background(GoldJackpot)
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Sleek Currency Pill matching screenshot top-right
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFF231B14))
                                .border(1.dp, Color(0xFF4D3B28), RoundedCornerShape(50))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = NumberFormatter.formatCash(uiState.save.cash),
                                style = MaterialTheme.typography.labelMedium,
                                color = WarmParchmentText,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "💎${NumberFormatter.formatCompact(uiState.save.storedBitShards, 0)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ShardCyan,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "⚡${NumberFormatter.formatCompact(uiState.save.quantumCores.toDouble(), 0)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldJackpot,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF231B14))
                                .border(1.dp, Color(0xFF4D3B28), CircleShape)
                                .clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Chiudi", tint = CrispFrost, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Prestige Action Banner on Prestige Tab
                if (activeTab == SkillTreeTab.PRESTIGE) {
                    val pending = uiState.pendingPrestigePoints
                    val curMult = GameCatalog.totalPrestigeMultiplier(uiState.save)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF1C140A))
                            .border(0.8.dp, GoldJackpot.copy(alpha = 0.45f))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Prestigio #${uiState.save.hardForkCount} • Moltiplicatore ${NumberFormatter.formatMultiplier(curMult)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = GoldJackpot,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = if (uiState.canPrestigeNow) {
                                    "Pronto: +${NumberFormatter.formatCompact(pending.toDouble(), 0)} ⚡ (genera 20 nuovi mondi!)"
                                } else {
                                    "Avanza sui pianeti per accumulare Punti Prestigio ⚡"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = CrispFrost.copy(alpha = 0.85f),
                                fontSize = 10.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        TactileBevelButton(
                            enabled = uiState.canPrestigeNow,
                            onClick = onExecutePrestige,
                            topColor = GoldJackpot,
                            bottomColor = GoldJackpotLip,
                            modifier = Modifier.height(38.dp).width(118.dp)
                        ) {
                            Text(
                                text = if (uiState.canPrestigeNow) "PRESTIGIO" else "BLOCCATO",
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianVoid,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }

                // ==================== PANNABLE & ZOOMABLE CONSTELLATION CANVAS ====================
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds()
                        .pointerInput(activeTab) {
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                val nextZoom = (zoom * gestureZoom).coerceIn(0.58f, 1.45f)
                                zoom = nextZoom
                                val maxPan = 420f * nextZoom
                                panX = (panX + pan.x).coerceIn(-maxPan, maxPan)
                                panY = (panY + pan.y).coerceIn(-maxPan, maxPan)
                            }
                        }
                ) {
                    val density = LocalDensity.current
                    val wPx = with(density) { maxWidth.toPx() }
                    val hPx = with(density) { maxHeight.toPx() }
                    val cx = wPx * 0.5f + panX
                    val cy = hPx * 0.5f + panY
                    val gridStepPx = with(density) { 86.dp.toPx() } * zoom

                    fun nodePos(node: EvolutionNodeSpec): Offset =
                        Offset(cx + node.gx * gridStepPx, cy + node.gy * gridStepPx)

                    // Background dot-grid + glowing constellation connector lines
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Subtle constellation dots
                        val dotSpacing = gridStepPx * 0.5f
                        if (dotSpacing >= 24f) {
                            val startX = (cx % dotSpacing)
                            val startY = (cy % dotSpacing)
                            var x = startX
                            while (x < size.width) {
                                var y = startY
                                while (y < size.height) {
                                    drawCircle(Color(0x18D4A86A), radius = 1.6f, center = Offset(x, y))
                                    y += dotSpacing
                                }
                                x += dotSpacing
                            }
                        }

                        // Connector lines between parent -> child nodes (golden/amber like screenshot!)
                        nodes.forEach { child ->
                            val parent = child.parentId?.let { id -> nodes.firstOrNull { it.id == id } } ?: return@forEach
                            val childVis = EvolutionCatalog.isVisible(uiState.save, child)
                            if (!childVis && EvolutionCatalog.nodeLevel(uiState.save, parent.id) == 0) return@forEach

                            val p1 = nodePos(parent)
                            val p2 = nodePos(child)
                            val childLvl = EvolutionCatalog.nodeLevel(uiState.save, child.id)
                            val childUnlocked = EvolutionCatalog.isUnlocked(uiState.save, child)

                            val lineCol = when {
                                childLvl > 0 -> Color(0xFFFFC145)
                                childUnlocked -> Color(0xFFD99536).copy(alpha = 0.72f * pulse)
                                else -> Color(0xFF3E3024).copy(alpha = 0.65f)
                            }
                            val strokeW = (if (childLvl > 0) 4.2f else 2.8f) * zoom
                            if (childLvl > 0) {
                                drawLine(
                                    color = Color(0x44FFC145),
                                    start = p1,
                                    end = p2,
                                    strokeWidth = strokeW * 2.5f,
                                    cap = StrokeCap.Round
                                )
                            }
                            drawLine(
                                color = lineCol,
                                start = p1,
                                end = p2,
                                strokeWidth = strokeW,
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    // Render Square & Diamond Keystone Nodes
                    nodes.forEach { node ->
                        val lvl = EvolutionCatalog.nodeLevel(uiState.save, node.id)
                        val visible = EvolutionCatalog.isVisible(uiState.save, node)
                        val parentLvl = node.parentId?.let { EvolutionCatalog.nodeLevel(uiState.save, it) } ?: 1
                        // Hide nodes more than 1 step beyond unlocked frontier (clean progressive discovery!)
                        if (!visible && parentLvl == 0) return@forEach

                        val unlocked = EvolutionCatalog.isUnlocked(uiState.save, node)
                        val maxed = lvl >= node.maxLevel
                        val affordable = EvolutionCatalog.canAfford(uiState.save, node)
                        val isSel = selectedNode?.id == node.id

                        val popScale = remember { Animatable(1f) }
                        var prevLvl by remember { mutableStateOf(lvl) }
                        LaunchedEffect(lvl) {
                            if (lvl > prevLvl) {
                                popScale.snapTo(1.22f)
                                popScale.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 420f))
                            }
                            prevLvl = lvl
                        }

                        val baseDp = if (node.isKeystone) 58.dp else 50.dp
                        val sizeDp = baseDp * zoom
                        val sizePx = with(density) { sizeDp.toPx() }
                        val pos = nodePos(node)

                        // Branch color tinting matching screenshot (crimson/red, slate-blue, emerald, gold/violet)
                        val (fillCol, rimCol, iconTint) = when {
                            !visible -> Triple(Color(0xFF1A1715), Color(0xFF3A322C), MutedSage)
                            !unlocked -> Triple(Color(0xFF211A16), Color(0xFF47372B), Color(0xFF8C745D))
                            node.currency == NodeCurrency.BIT_SHARDS -> Triple(
                                if (lvl > 0) Color(0xFF2B1442) else Color(0xFF1C102B),
                                if (affordable) MythicViolet else Color(0xFF8C4CD9),
                                Color(0xFFE0B8FF)
                            )
                            node.currency == NodeCurrency.PRESTIGE_PTS -> Triple(
                                if (lvl > 0) Color(0xFF38270B) else Color(0xFF211709),
                                if (affordable) GoldJackpot else Color(0xFFB88628),
                                GoldJackpot
                            )
                            node.branch == EvolutionBranch.LASER -> Triple(
                                if (lvl > 0) Color(0xFF3E1918) else Color(0xFF261211),
                                if (affordable) GoldJackpot else Color(0xFFB5493E),
                                if (affordable) WarmParchmentText else Color(0xFFFFB499)
                            )
                            node.branch == EvolutionBranch.FLEET -> Triple(
                                if (lvl > 0) Color(0xFF153226) else Color(0xFF10211B),
                                if (affordable) BioEmerald else Color(0xFF2D8A62),
                                if (affordable) WarmParchmentText else Color(0xFFA2F5CC)
                            )
                            else -> Triple(
                                if (lvl > 0) Color(0xFF202A3D) else Color(0xFF151C2B),
                                if (affordable) GoldJackpot else Color(0xFF5674A8),
                                if (affordable) WarmParchmentText else Color(0xFFC2DAFF)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        (pos.x - sizePx * 0.5f).roundToInt(),
                                        (pos.y - sizePx * 0.5f).roundToInt()
                                    )
                                }
                                .size(sizeDp)
                                .scale(popScale.value),
                            contentAlignment = Alignment.Center
                        ) {
                            val shape = RoundedCornerShape((if (node.isKeystone) 10.dp else 9.dp) * zoom)
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .rotate(if (node.isKeystone) 45f else 0f)
                                    .clip(shape)
                                    .background(if (affordable) Color(0xFF12100E) else fillCol)
                                    .border(
                                        width = (if (isSel) 2.5.dp else if (affordable) 2.dp else 1.2.dp),
                                        color = when {
                                            isSel -> Color.White
                                            affordable -> GoldJackpot.copy(alpha = pulse)
                                            else -> rimCol
                                        },
                                        shape = shape
                                    )
                                    .clickable {
                                        if (isSel && affordable) {
                                            onPurchaseNode(node.id)
                                        } else {
                                            selectedNodeId = node.id
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier.rotate(if (node.isKeystone) -45f else 0f),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!visible) {
                                        Text(
                                            text = "?",
                                            color = MutedSage,
                                            fontWeight = FontWeight.Black,
                                            fontSize = (18 * zoom).sp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = iconForKind(node.icon),
                                            contentDescription = node.title,
                                            tint = if (affordable) Color.White else iconTint,
                                            modifier = Modifier.size((if (node.isKeystone) 24.dp else 21.dp) * zoom)
                                        )
                                    }
                                }
                            }

                            // Tiny rank badge at bottom-right of visible node
                            if (visible) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(if (maxed) GoldJackpot else Color(0xDD0B0907))
                                        .border(0.8.dp, if (maxed) GoldJackpot else rimCol, RoundedCornerShape(5.dp))
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = if (maxed) "MAX" else "$lvl/${node.maxLevel}",
                                        color = if (maxed) ObsidianVoid else CrispFrost,
                                        fontWeight = FontWeight.Black,
                                        fontSize = (8.5f * zoom.coerceAtLeast(0.8f)).sp
                                    )
                                }
                            }
                        }
                    }

                    // Floating "Centra" button + drag hint
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xCC1A130E))
                            .border(1.dp, Color(0xFF4D3B28), RoundedCornerShape(10.dp))
                            .clickable {
                                panX = 0f
                                panY = 0f
                                zoom = 0.92f
                            }
                            .padding(horizontal = 9.dp, vertical = 6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.CenterFocusStrong, contentDescription = "Centra", tint = GoldJackpot, modifier = Modifier.size(14.dp))
                            Text("Centra", color = CrispFrost, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Text(
                        text = "Trascina per esplorare • Pizzica per zoom",
                        color = MutedSage.copy(alpha = 0.72f),
                        fontSize = 10.sp,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                    )
                }

                // ==================== BOTTOM NODE INSPECTOR BAR ====================
                if (selectedNode != null) {
                    val lvl = EvolutionCatalog.nodeLevel(uiState.save, selectedNode.id)
                    val visible = EvolutionCatalog.isVisible(uiState.save, selectedNode)
                    val unlocked = EvolutionCatalog.isUnlocked(uiState.save, selectedNode)
                    val maxed = lvl >= selectedNode.maxLevel
                    val cost = EvolutionCatalog.costForNextLevel(selectedNode, lvl)
                    val affordable = EvolutionCatalog.canAfford(uiState.save, selectedNode)
                    val parentTitle = selectedNode.parentId?.let { EvolutionCatalog.nodeById[it]?.shortTitle }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xF5120D09))
                            .border(1.dp, Color(0xFF473625))
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (!visible) "Nodo Misterioso (?)" else selectedNode.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = WarmParchmentText,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (visible) {
                                    Text(
                                        text = "Lv.$lvl/${selectedNode.maxLevel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GoldJackpot,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                            Text(
                                text = when {
                                    !visible && parentTitle != null -> "Sblocca prima $parentTitle per scoprire questo ramo."
                                    !unlocked && parentTitle != null -> "🔒 Richiede $parentTitle Lv.${selectedNode.parentMinLevel} • ${selectedNode.description}"
                                    else -> "${selectedNode.description} (${selectedNode.effectFormatter(lvl)})"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (!unlocked) GoldJackpot.copy(alpha = 0.88f) else CrispFrost.copy(alpha = 0.88f),
                                fontSize = 10.5.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        val (btnTop, btnBot) = when (selectedNode.currency) {
                            NodeCurrency.BIT_SHARDS -> MythicViolet to Color(0xFF7B38CC)
                            NodeCurrency.PRESTIGE_PTS -> GoldJackpot to GoldJackpotLip
                            NodeCurrency.CASH -> HarvestAmber to HarvestAmberLip
                        }
                        TactileBevelButton(
                            enabled = affordable,
                            onClick = { onPurchaseNode(selectedNode.id) },
                            topColor = btnTop,
                            bottomColor = btnBot,
                            modifier = Modifier
                                .height(46.dp)
                                .width(124.dp)
                                .onGloballyPositioned { coords ->
                                    buyButtonBounds = coords.boundsInRoot()
                                }
                        ) {
                            val txt = when {
                                maxed -> "MAX"
                                !unlocked -> "BLOCCATO"
                                selectedNode.currency == NodeCurrency.CASH -> NumberFormatter.formatCash(cost)
                                selectedNode.currency == NodeCurrency.BIT_SHARDS -> "💎 ${cost.toLong()}"
                                else -> "⚡ ${cost.toLong()}"
                            }
                            Text(
                                text = txt,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (affordable) ObsidianVoid else MutedSage,
                                fontWeight = FontWeight.Black,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Full-modal Spotlight Cutout + 3D Prof. Radice aiming directly at the glowing Buy button!
            if (tutorialBuyGuide) {
                TutorialSpotlightOverlay(
                    targetRect = buyButtonBounds,
                    accent = BioEmerald,
                    wandTipRoot = wandTipRoot,
                    blockOutsideClicks = true
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = 10.dp, end = 10.dp, bottom = 82.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ProfRadiceSpeechCard(
                        stepBadge = "3/5",
                        title = "Sborsa quei crediti, su.",
                        message = "Ogni nodo sblocca quelli vicini: roba buona, mica la solita fuffa. Schiaccia il tasto illuminato qui sotto e prenditi il primo upgrade.",
                        accent = BioEmerald,
                        wandTarget = WandTarget.BUY_DOWN_RIGHT,
                        targetPointRoot = buyButtonBounds?.center,
                        onWandTipPositioned = { wandTipRoot = it }
                    )
                    BouncingTutorialArrow(
                        pointDown = true,
                        label = "CLICCA QUI!",
                        accent = BioEmerald,
                        modifier = Modifier.padding(end = 10.dp)
                    )
                }
            }
        }
    }
}
