package com.example.engine3d

import android.opengl.GLSurfaceView
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.game.DamagePopup3D
import com.example.ui.theme.CrispFrost
import com.example.ui.theme.GoldJackpot
import com.example.ui.theme.OverclockCrimson
import kotlin.math.hypot

/**
 * Full-screen interactive 3D Planet viewport with buttery-smooth dual-finger controls:
 *  - 1 FINGER (tap, hold, or drag): ALWAYS fires & sweeps the Orbital Harvest Laser across carrots, Golden Capsules & Boss!
 *  - 2 FINGERS (locked pointer-pair midpoint + pinch span): Ultra-smooth, jitter-free 360° planet rotation + deep zoom-out!
 *  - GPU-composited 3D-projected floating Damage Numbers (-18, -64 CRIT!) via graphicsLayer (zero layout thrash).
 */
@Composable
fun PlanetWorldView(
    bossActive: Boolean,
    lonSectors: Int,
    latBands: Int,
    damagePopups: List<DamagePopup3D>,
    renderer: PlanetGLRenderer,
    onTouchBeamTarget: (Float?, Float?, Float?) -> Unit,
    onTouchHarvestPulse: (Float, Float, Float) -> Unit,
    onCameraSectorChanged: (Int) -> Unit = {},
    onUserRotatedCamera: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val latestBeamTarget by rememberUpdatedState(onTouchBeamTarget)
    val latestHarvestPulse by rememberUpdatedState(onTouchHarvestPulse)
    val latestSectorChanged by rememberUpdatedState(onCameraSectorChanged)
    val latestCameraRotated by rememberUpdatedState(onUserRotatedCamera)
    val latestBossActive by rememberUpdatedState(bossActive)
    val latestLonSectors by rememberUpdatedState(lonSectors)
    val latestLatBands by rememberUpdatedState(latBands)

    val glViewRef = remember { arrayOfNulls<GLSurfaceView>(1) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glViewRef[0]?.onResume()
                Lifecycle.Event.ON_PAUSE -> glViewRef[0]?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glViewRef[0]?.onPause()
        }
    }

    val critPopupStyle = remember {
        TextStyle(
            color = GoldJackpot,
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
            shadow = Shadow(color = Color(0xDD000000), offset = Offset(1.5f, 1.5f), blurRadius = 4f)
        )
    }
    val bossPopupStyle = remember {
        TextStyle(
            color = OverclockCrimson,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            shadow = Shadow(color = Color(0xDD000000), offset = Offset(1.5f, 1.5f), blurRadius = 4f)
        )
    }
    val normalPopupStyle = remember {
        TextStyle(
            color = CrispFrost,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            shadow = Shadow(color = Color(0xDD000000), offset = Offset(1.5f, 1.5f), blurRadius = 4f)
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val floatRisePx = with(density) { 42.dp.toPx() }

        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(2)
                    setEGLConfigChooser(8, 8, 8, 8, 16, 0)
                    preserveEGLContextOnPause = true
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    glViewRef[0] = this
                }
            },
            update = { view ->
                glViewRef[0] = view
            },
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(renderer) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var prevSinglePos = down.position
                        var usedMultiTouch = false

                        // Locked 2-finger pointer IDs & previous frame geometry (prevents centroid jump/jitter!)
                        var trackedId0: PointerId? = null
                        var trackedId1: PointerId? = null
                        var prevMid: Offset? = null
                        var prevSpan = 0f
                        var prevEventTimeMs = down.uptimeMillis
                        var lastReportedCell = -1

                        // 1-Finger immediate Orbital Laser Lock & Pulse
                        val hitRadius = if (latestBossActive) 1.24f else 1.055f
                        val initialHit = renderer.raycastSphere(down.position.x, down.position.y, hitRadius)
                        if (initialHit != null) {
                            latestBeamTarget(initialHit.first, initialHit.second, initialHit.third)
                            latestHarvestPulse(initialHit.first, initialHit.second, initialHit.third)
                        }

                        while (true) {
                            val event = awaitPointerEvent()
                            val active = event.changes.filter { it.pressed }
                            if (active.isEmpty()) break

                            if (active.size >= 2) {
                                // 2-FINGER MODE: Turn off laser immediately, silky 1:1 trackball rotate + deep pinch zoom
                                if (!usedMultiTouch) {
                                    usedMultiTouch = true
                                    latestBeamTarget(null, null, null)
                                    renderer.setUserInteracting(true)
                                }

                                val p0 = active.firstOrNull { it.id == trackedId0 } ?: active[0]
                                val p1 = active.firstOrNull { it.id == trackedId1 && it.id != p0.id }
                                    ?: active.first { it.id != p0.id }

                                val mid = Offset(
                                    (p0.position.x + p1.position.x) * 0.5f,
                                    (p0.position.y + p1.position.y) * 0.5f
                                )
                                val span = hypot(p1.position.x - p0.position.x, p1.position.y - p0.position.y)
                                val nowMs = maxOf(p0.uptimeMillis, p1.uptimeMillis)

                                val pairChanged = (trackedId0 != p0.id || trackedId1 != p1.id)
                                if (pairChanged || prevMid == null) {
                                    trackedId0 = p0.id
                                    trackedId1 = p1.id
                                    prevMid = mid
                                    prevSpan = span
                                    prevEventTimeMs = nowMs
                                } else {
                                    val dtSec = ((nowMs - prevEventTimeMs) / 1000f).coerceIn(0.004f, 0.05f)
                                    val dx = mid.x - prevMid!!.x
                                    val dy = mid.y - prevMid!!.y
                                    if (dx.isFinite() && dy.isFinite() && (dx * dx + dy * dy) > 0.04f) {
                                        renderer.rotateByScreenDelta(dx, dy, dtSec)
                                        if (dx * dx + dy * dy > 16f) {
                                            latestCameraRotated()
                                        }
                                        val cell = renderer.cameraFacingCell(latestLonSectors, latestLatBands)
                                        if (cell != lastReportedCell) {
                                            lastReportedCell = cell
                                            latestSectorChanged(cell)
                                        }
                                    }

                                    if (prevSpan > 18f && span > 18f) {
                                        val zoom = (span / prevSpan).coerceIn(0.84f, 1.18f)
                                        if (zoom != 1f && zoom.isFinite()) {
                                            renderer.zoomByScale(zoom)
                                            if (kotlin.math.abs(zoom - 1f) > 0.025f) {
                                                latestCameraRotated()
                                            }
                                        }
                                    }

                                    prevMid = mid
                                    prevSpan = span
                                    prevEventTimeMs = nowMs
                                }

                                active.forEach { if (it.positionChanged()) it.consume() }
                                continue
                            }

                            if (usedMultiTouch) {
                                trackedId0 = null
                                trackedId1 = null
                                prevMid = null
                                prevSpan = 0f
                                active.forEach { if (it.positionChanged()) it.consume() }
                                continue
                            }

                            val change = active.first()
                            val curPos = change.position
                            val moved = hypot(curPos.x - prevSinglePos.x, curPos.y - prevSinglePos.y)
                            val activeHitRadius = if (latestBossActive) 1.24f else 1.055f
                            val hit = renderer.raycastSphere(curPos.x, curPos.y, activeHitRadius)
                            if (hit != null) {
                                latestBeamTarget(hit.first, hit.second, hit.third)
                                if (moved > 12f) {
                                    latestHarvestPulse(hit.first, hit.second, hit.third)
                                    prevSinglePos = curPos
                                }
                            } else {
                                latestBeamTarget(null, null, null)
                                prevSinglePos = curPos
                            }
                            if (change.positionChanged()) change.consume()
                        }

                        if (usedMultiTouch) {
                            renderer.setUserInteracting(false)
                            val finalCell = renderer.cameraFacingCell(latestLonSectors, latestLatBands)
                            if (finalCell != lastReportedCell) {
                                latestSectorChanged(finalCell)
                            }
                        }
                        latestBeamTarget(null, null, null)
                    }
                }
        )

        // GPU-composited 3D-Projected Floating Damage Numbers (-18, -72 CRIT!)
        if (damagePopups.isNotEmpty()) {
            Box(modifier = Modifier.fillMaxSize()) {
                damagePopups.forEach { popup ->
                    key(popup.id) {
                        val proj = renderer.projectNormalToScreen(
                            nx = popup.nx,
                            ny = popup.ny,
                            nz = popup.nz,
                            unitRadialDist = if (popup.isBoss) 1.30f else 1.09f
                        )
                        if (proj != null) {
                            val progress = (1f - popup.life).coerceIn(0f, 1f)
                            val tx = proj.first * widthPx - 36f
                            val ty = proj.second * heightPx - progress * floatRisePx - 18f
                            val alphaVal = (popup.life * 1.4f).coerceIn(0f, 1f)
                            val style = when {
                                popup.isCrit -> critPopupStyle
                                popup.isBoss -> bossPopupStyle
                                else -> normalPopupStyle
                            }
                            Text(
                                text = popup.text,
                                style = style,
                                modifier = Modifier.graphicsLayer {
                                    translationX = tx
                                    translationY = ty
                                    alpha = alphaVal
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
