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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PrecisionManufacturing
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.data.NumberFormatter
import com.example.game.BitHarvestUiState
import com.example.ui.components.TactileBevelButton
import com.example.ui.components.TactileGamePlaque
import com.example.ui.theme.BioEmerald
import com.example.ui.theme.BioEmeraldLip
import com.example.ui.theme.CrispFrost
import com.example.ui.theme.GoldJackpot
import com.example.ui.theme.GoldJackpotLip
import com.example.ui.theme.HarvestAmber
import com.example.ui.theme.HarvestAmberLip
import com.example.ui.theme.MutedSage
import com.example.ui.theme.MythicViolet
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PlaqueBottomSurface
import com.example.ui.theme.PlaqueInnerSlot
import com.example.ui.theme.PlaqueTopSurface
import com.example.ui.theme.ShardCyan
import com.example.ui.theme.ShardCyanLip
import com.example.ui.theme.WarmParchmentText

@Composable
fun EvolutionTreeDialog(
    initialBranch: EvolutionBranch,
    uiState: BitHarvestUiState,
    onPurchaseNode: (String) -> Unit,
    onSetBuyQuantity: (BuyQuantity) -> Unit,
    onExecutePrestige: () -> Unit,
    onDismiss: () -> Unit
) {
    var activeBranch by remember(initialBranch) { mutableStateOf(initialBranch) }
    val branchNodes = EvolutionCatalog.nodesByBranch[activeBranch].orEmpty()
    var selectedNodeId by remember(activeBranch) { mutableStateOf(branchNodes.firstOrNull()?.id ?: "") }
    val selectedNode = branchNodes.firstOrNull { it.id == selectedNodeId } ?: branchNodes.firstOrNull()

    val branchAccent = when (activeBranch) {
        EvolutionBranch.LASER -> HarvestAmber
        EvolutionBranch.FLEET -> BioEmerald
        EvolutionBranch.MUTATIONS -> ShardCyan
        EvolutionBranch.PRESTIGE -> GoldJackpot
    }

    val pulse by rememberInfiniteTransition(label = "treePulse").animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(950), RepeatMode.Reverse),
        label = "treeGlow"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        TactileGamePlaque(
            cornerRadius = 22.dp,
            accentRim = branchAccent,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 22.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header: Title + Balances + Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeBranch.title.uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = branchAccent,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = NumberFormatter.formatCash(uiState.save.cash),
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmParchmentText,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "💎 ${NumberFormatter.formatCompact(uiState.save.storedBitShards, 0)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ShardCyan,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "⚡ ${NumberFormatter.formatCompact(uiState.save.quantumCores.toDouble(), 0)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldJackpot,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (activeBranch != EvolutionBranch.PRESTIGE) {
                            val nextQty = when (uiState.buyQuantity) {
                                BuyQuantity.X1 -> BuyQuantity.X5
                                BuyQuantity.X5 -> BuyQuantity.X10
                                BuyQuantity.X10 -> BuyQuantity.MAX
                                BuyQuantity.MAX -> BuyQuantity.X1
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(Color(0xFF0E2738))
                                    .border(1.dp, ShardCyan, RoundedCornerShape(9.dp))
                                    .clickable { onSetBuyQuantity(nextQty) }
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = uiState.buyQuantity.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ShardCyan,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(PlaqueInnerSlot)
                                .border(1.dp, Color(0xFF2F4469), RoundedCornerShape(10.dp))
                                .clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Chiudi",
                                tint = CrispFrost,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // 4-Branch Switcher Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    EvolutionBranch.entries.forEach { branch ->
                        val isSel = branch == activeBranch
                        val accent = when (branch) {
                            EvolutionBranch.LASER -> HarvestAmber
                            EvolutionBranch.FLEET -> BioEmerald
                            EvolutionBranch.MUTATIONS -> ShardCyan
                            EvolutionBranch.PRESTIGE -> GoldJackpot
                        }
                        val icon = when (branch) {
                            EvolutionBranch.LASER -> Icons.Filled.Bolt
                            EvolutionBranch.FLEET -> Icons.Filled.PrecisionManufacturing
                            EvolutionBranch.MUTATIONS -> Icons.Filled.Science
                            EvolutionBranch.PRESTIGE -> Icons.Filled.AutoAwesome
                        }
                        val affordable = EvolutionCatalog.canAffordAnyInBranch(uiState.save, branch) ||
                            (branch == EvolutionBranch.PRESTIGE && uiState.canPrestigeNow)

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSel) accent.copy(alpha = 0.22f) else PlaqueInnerSlot)
                                .border(
                                    width = if (isSel) 1.5.dp else 1.dp,
                                    color = if (isSel) accent else Color(0xFF283856),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { activeBranch = branch },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (isSel) accent else MutedSage,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = branch.shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSel) WarmParchmentText else MutedSage,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 10.sp,
                                    maxLines = 1
                                )
                                if (affordable && !isSel) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                    )
                                }
                            }
                        }
                    }
                }

                // Dedicated Prestige Action Header when on PRESTIGE tree
                if (activeBranch == EvolutionBranch.PRESTIGE) {
                    val pending = uiState.pendingPrestigePoints
                    val curMult = GameCatalog.totalPrestigeMultiplier(uiState.save)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF1A160B))
                            .border(1.dp, GoldJackpot.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Prestigio #${uiState.save.hardForkCount} • Bonus ${NumberFormatter.formatMultiplier(curMult)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = GoldJackpot,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = if (uiState.canPrestigeNow) {
                                    "Pronto: +${NumberFormatter.formatCompact(pending.toDouble(), 0)} ⚡ (genera mondi nuovi!)"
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
                            modifier = Modifier
                                .height(38.dp)
                                .width(116.dp)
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

                // Interactive Visual Skill Tree Graph (Connected Nodes + Glowing Conduits)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(312.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF0A101E), Color(0xFF0E1729), Color(0xFF080D18))
                            )
                        )
                        .border(1.dp, Color(0xFF233352), RoundedCornerShape(16.dp))
                ) {
                    val canvasW = maxWidth
                    val canvasH = maxHeight
                    val nodeW = 104.dp
                    val nodeH = 74.dp

                    fun nodeCenterPx(node: EvolutionNodeSpec, wPx: Float, hPx: Float): Offset {
                        val rowY = when (node.row) {
                            0 -> hPx * 0.17f
                            1 -> hPx * 0.50f
                            else -> hPx * 0.83f
                        }
                        val padX = wPx * 0.17f
                        val x = padX + (wPx - padX * 2f) * node.col
                        return Offset(x, rowY)
                    }

                    // Draw energy conduits connecting parent -> child nodes
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        branchNodes.forEach { child ->
                            val parent = child.parentId?.let { id -> branchNodes.firstOrNull { it.id == id } } ?: return@forEach
                            val p1 = nodeCenterPx(parent, size.width, size.height)
                            val p2 = nodeCenterPx(child, size.width, size.height)
                            val unlocked = EvolutionCatalog.isUnlocked(uiState.save, child)
                            val owned = EvolutionCatalog.nodeLevel(uiState.save, child.id) > 0
                            val lineColor = when {
                                owned -> branchAccent
                                unlocked -> branchAccent.copy(alpha = 0.55f * pulse)
                                else -> Color(0xFF263552)
                            }
                            val strokeW = if (owned) 5.5f else if (unlocked) 4f else 3f
                            val midY = (p1.y + p2.y) * 0.5f
                            val path = androidx.compose.ui.graphics.Path().apply {
                                moveTo(p1.x, p1.y)
                                cubicTo(p1.x, midY, p2.x, midY, p2.x, p2.y)
                            }
                            if (owned || unlocked) {
                                drawPath(
                                    path = path,
                                    color = lineColor.copy(alpha = 0.25f),
                                    style = Stroke(width = strokeW * 2.4f, cap = StrokeCap.Round)
                                )
                            }
                            drawPath(
                                path = path,
                                color = lineColor,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                        }
                    }

                    // Place each interactive Evolution Node Card
                    branchNodes.forEach { node ->
                        val lvl = EvolutionCatalog.nodeLevel(uiState.save, node.id)
                        val unlocked = EvolutionCatalog.isUnlocked(uiState.save, node)
                        val maxed = lvl >= node.maxLevel
                        val cost = EvolutionCatalog.costForNextLevel(node, lvl)
                        val canAfford = unlocked && !maxed && when (node.currency) {
                            NodeCurrency.CASH -> uiState.save.cash >= cost
                            NodeCurrency.BIT_SHARDS -> uiState.save.storedBitShards >= cost
                            NodeCurrency.PRESTIGE_PTS -> uiState.save.quantumCores.toDouble() >= cost
                        }
                        val isSelected = selectedNode?.id == node.id

                        val popScale = remember { Animatable(1f) }
                        var prevLvl by remember { mutableStateOf(lvl) }
                        LaunchedEffect(lvl) {
                            if (lvl > prevLvl) {
                                popScale.snapTo(1.16f)
                                popScale.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 420f))
                            }
                            prevLvl = lvl
                        }

                        val rowFrac = when (node.row) {
                            0 -> 0.17f
                            1 -> 0.50f
                            else -> 0.83f
                        }
                        val xOffset = (canvasW * 0.17f) + (canvasW * 0.66f) * node.col - (nodeW / 2)
                        val yOffset = (canvasH * rowFrac) - (nodeH / 2)

                        val nodeAccent = when (node.currency) {
                            NodeCurrency.BIT_SHARDS -> MythicViolet
                            NodeCurrency.PRESTIGE_PTS -> GoldJackpot
                            NodeCurrency.CASH -> branchAccent
                        }
                        val shape = RoundedCornerShape(13.dp)

                        Box(
                            modifier = Modifier
                                .offset(x = xOffset, y = yOffset)
                                .size(width = nodeW, height = nodeH)
                                .scale(popScale.value)
                                .clip(shape)
                                .background(
                                    when {
                                        !unlocked -> Color(0xFF0C121F)
                                        canAfford -> Color(0xFF16253E)
                                        lvl > 0 -> Color(0xFF121D32)
                                        else -> Color(0xFF0E1626)
                                    }
                                )
                                .border(
                                    width = if (isSelected) 2.dp else if (canAfford) 1.5.dp else 1.dp,
                                    color = when {
                                        isSelected -> Color.White
                                        !unlocked -> Color(0xFF26334D)
                                        canAfford -> nodeAccent.copy(alpha = pulse)
                                        lvl > 0 -> nodeAccent.copy(alpha = 0.65f)
                                        else -> Color(0xFF33476A)
                                    },
                                    shape = shape
                                )
                                .clickable {
                                    if (isSelected && canAfford) {
                                        onPurchaseNode(node.id)
                                    } else {
                                        selectedNodeId = node.id
                                    }
                                }
                                .padding(horizontal = 6.dp, vertical = 5.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = node.shortTitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (unlocked) WarmParchmentText else MutedSage,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (!unlocked) {
                                        Icon(
                                            imageVector = Icons.Filled.Lock,
                                            contentDescription = "Bloccato",
                                            tint = MutedSage,
                                            modifier = Modifier.size(11.dp)
                                        )
                                    } else {
                                        Text(
                                            text = "L$lvl",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = nodeAccent,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 9.5.sp
                                        )
                                    }
                                }

                                Text(
                                    text = if (unlocked) node.effectFormatter(lvl) else "Req. Lv.${node.parentMinLevel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (unlocked) nodeAccent else MutedSage.copy(alpha = 0.8f),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (canAfford) nodeAccent else Color(0xFF090E1A))
                                        .padding(vertical = 2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val costLabel = when {
                                        maxed -> "MAX"
                                        !unlocked -> "BLOCCATO"
                                        node.currency == NodeCurrency.CASH -> NumberFormatter.formatCash(cost)
                                        node.currency == NodeCurrency.BIT_SHARDS -> "💎 ${cost.toLong()}"
                                        else -> "⚡ ${cost.toLong()}"
                                    }
                                    Text(
                                        text = costLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (canAfford) ObsidianVoid else MutedSage,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 9.5.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Node Inspector & Action Bar
                if (selectedNode != null) {
                    val lvl = EvolutionCatalog.nodeLevel(uiState.save, selectedNode.id)
                    val unlocked = EvolutionCatalog.isUnlocked(uiState.save, selectedNode)
                    val maxed = lvl >= selectedNode.maxLevel
                    val parentName = selectedNode.parentId?.let { EvolutionCatalog.nodeById[it]?.shortTitle }
                    val (qty, cost) = if (selectedNode.currency == NodeCurrency.CASH) {
                        val core = GameCatalog.coreUpgrades.firstOrNull { it.id == selectedNode.id }
                        if (core != null) GameCatalog.calculateBulkPurchase(core, lvl, uiState.save.cash, uiState.buyQuantity)
                        else 1 to EvolutionCatalog.costForNextLevel(selectedNode, lvl)
                    } else {
                        1 to EvolutionCatalog.costForNextLevel(selectedNode, lvl)
                    }
                    val canAfford = unlocked && !maxed && qty > 0 && when (selectedNode.currency) {
                        NodeCurrency.CASH -> uiState.save.cash >= cost
                        NodeCurrency.BIT_SHARDS -> uiState.save.storedBitShards >= cost
                        NodeCurrency.PRESTIGE_PTS -> uiState.save.quantumCores.toDouble() >= cost
                    }
                    val btnTop = when (selectedNode.currency) {
                        NodeCurrency.BIT_SHARDS -> MythicViolet
                        NodeCurrency.PRESTIGE_PTS -> GoldJackpot
                        NodeCurrency.CASH -> branchAccent
                    }
                    val btnBot = when (selectedNode.currency) {
                        NodeCurrency.BIT_SHARDS -> Color(0xFF7B38CC)
                        NodeCurrency.PRESTIGE_PTS -> GoldJackpotLip
                        NodeCurrency.CASH -> when (activeBranch) {
                            EvolutionBranch.LASER -> HarvestAmberLip
                            EvolutionBranch.FLEET -> BioEmeraldLip
                            else -> ShardCyanLip
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(PlaqueInnerSlot)
                            .border(1.dp, Color(0xFF283856), RoundedCornerShape(14.dp))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "${selectedNode.title} (Lv.$lvl/${selectedNode.maxLevel})",
                                style = MaterialTheme.typography.labelLarge,
                                color = WarmParchmentText,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (!unlocked && parentName != null) {
                                    "🔒 Richiede $parentName Lv.${selectedNode.parentMinLevel} per sbloccare."
                                } else {
                                    selectedNode.description
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (!unlocked) GoldJackpot else CrispFrost.copy(alpha = 0.85f),
                                fontSize = 10.5.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (selectedNode.id == GameCatalog.UP_DAMAGE) {
                                EvolutionCatalog.nextMilestoneText(lvl)?.let { ms ->
                                    Text(
                                        text = "★ $ms",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GoldJackpot,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }

                        TactileBevelButton(
                            enabled = canAfford,
                            onClick = { onPurchaseNode(selectedNode.id) },
                            topColor = btnTop,
                            bottomColor = btnBot,
                            modifier = Modifier
                                .height(46.dp)
                                .width(126.dp)
                        ) {
                            val btnText = when {
                                maxed -> "MAX"
                                !unlocked -> "BLOCCATO"
                                selectedNode.currency == NodeCurrency.CASH ->
                                    if (qty > 1) "+$qty • ${NumberFormatter.formatCash(cost)}" else NumberFormatter.formatCash(cost)
                                selectedNode.currency == NodeCurrency.BIT_SHARDS -> "💎 ${cost.toLong()}"
                                else -> "⚡ ${cost.toLong()}"
                            }
                            Text(
                                text = btnText,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (canAfford) ObsidianVoid else MutedSage,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
