package com.example.gl

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.Matrix
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * True real-time OpenGL ES 2.0 3D Bio-Punk Prof. Radice model rendered on a translucent TextureView
 * (zero SurfaceView Z-order issues inside Compose overlays & Dialogs!).
 *
 * Matches the agreed Bio-Punk Scientist Carrot design:
 *  - Sculpted 3D carrot body with organic ridges & wide confident grin
 *  - Tattered off-white lab coat with popped neon-green collar, brass harness, shoulder pipes & Biohazard badge
 *  - Brass & gunmetal cyberpunk goggles with glowing emerald reticle lenses, side ear-pods & forehead bio-tubes
 *  - Layered 3D lush leafy crown + glowing neon-green spore-antenna filaments
 *  - Articulated 3D arm + gunmetal/neon laser wand rotating mathematically toward [aimAngleRad]
 */
@Composable
fun ProfRadice3DView(
    aimAngleRad: Float,
    accent: Color,
    onLocalWandTip: (Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    val controller = remember { ProfRadice3DController() }

    LaunchedEffect(aimAngleRad, accent) {
        controller.targetAimAngleRad = aimAngleRad
        controller.accentR = accent.red
        controller.accentG = accent.green
        controller.accentB = accent.blue
    }
    LaunchedEffect(onLocalWandTip) {
        controller.onLocalWandTip = onLocalWandTip
    }

    DisposableEffect(controller) {
        onDispose { controller.stop() }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx: Context ->
            TextureView(ctx).apply {
                isOpaque = false
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                        controller.start(surface, width, height)
                    }

                    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
                        controller.resize(width, height)
                    }

                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        controller.stop()
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                }
            }
        }
    )
}

private class ProfRadice3DController {
    @Volatile var targetAimAngleRad: Float = -0.8f
    @Volatile var accentR: Float = 0.12f
    @Volatile var accentG: Float = 0.91f
    @Volatile var accentB: Float = 0.51f
    @Volatile var onLocalWandTip: ((Offset) -> Unit)? = null

    @Volatile private var running = false
    @Volatile private var viewW = 1
    @Volatile private var viewH = 1
    private var renderThread: Thread? = null

    fun start(surface: SurfaceTexture, width: Int, height: Int) {
        stop()
        viewW = width.coerceAtLeast(1)
        viewH = height.coerceAtLeast(1)
        running = true
        renderThread = Thread({
            runGlLoop(surface)
        }, "ProfRadice3D-GL").apply { start() }
    }

    fun resize(width: Int, height: Int) {
        viewW = width.coerceAtLeast(1)
        viewH = height.coerceAtLeast(1)
    }

    fun stop() {
        running = false
        val t = renderThread
        renderThread = null
        if (t != null && t != Thread.currentThread()) {
            try {
                t.join(250)
            } catch (_: InterruptedException) {
            }
        }
    }

    private fun runGlLoop(surfaceTexture: SurfaceTexture) {
        var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
        var context: EGLContext = EGL14.EGL_NO_CONTEXT
        var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
        try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (display == EGL14.EGL_NO_DISPLAY) return
            val version = IntArray(2)
            if (!EGL14.eglInitialize(display, version, 0, version, 1)) return

            val configAttribs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 16,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            if (!EGL14.eglChooseConfig(display, configAttribs, 0, configs, 0, 1, numConfigs, 0) || numConfigs[0] == 0) {
                return
            }
            val config = configs[0] ?: return

            val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
            if (context == EGL14.EGL_NO_CONTEXT) return

            eglSurface = EGL14.eglCreateWindowSurface(display, config, surfaceTexture, intArrayOf(EGL14.EGL_NONE), 0)
            if (eglSurface == EGL14.EGL_NO_SURFACE) return

            if (!EGL14.eglMakeCurrent(display, eglSurface, eglSurface, context)) return

            val renderer = ProfRadiceGLScene()
            renderer.init()

            val startNs = System.nanoTime()
            var lastTipReportMs = 0L
            while (running) {
                val nowNs = System.nanoTime()
                val timeSec = (nowNs - startNs) / 1_000_000_000f
                val w = viewW
                val h = viewH

                val tipLocal = renderer.drawFrame(
                    width = w,
                    height = h,
                    timeSec = timeSec,
                    aimAngleRad = targetAimAngleRad,
                    accentR = accentR,
                    accentG = accentG,
                    accentB = accentB
                )

                EGL14.eglSwapBuffers(display, eglSurface)

                val nowMs = nowNs / 1_000_000L
                if (nowMs - lastTipReportMs >= 32L) {
                    lastTipReportMs = nowMs
                    onLocalWandTip?.invoke(tipLocal)
                }

                try {
                    Thread.sleep(16L)
                } catch (_: InterruptedException) {
                    break
                }
            }
            renderer.release()
        } catch (_: Throwable) {
            // Gracefully ignore EGL teardown races on dialog dismiss
        } finally {
            if (display != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, eglSurface)
                if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
                EGL14.eglTerminate(display)
            }
        }
    }
}

/**
 * OpenGL ES 2.0 3D Scene & Phong/Rim/Emissive shader for Bio-Punk Prof. Radice.
 */
private class ProfRadiceGLScene {
    private var program = 0
    private var aPos = 0
    private var aNorm = 0
    private var aCol = 0
    private var aEmissive = 0
    private var uMvp = 0
    private var uModel = 0
    private var uPulse = 0

    private lateinit var bodyMesh: GlMesh
    private lateinit var leavesMesh: GlMesh
    private lateinit var wandArmMesh: GlMesh

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val armMatrix = FloatArray(16)
    private val armMvp = FloatArray(16)

    private var smoothAimRad = -0.8f

    companion object {
        // Local wand tip in arm mesh space (arm + wand extends along +X)
        private const val WAND_TIP_LOCAL_X = 0.88f

        private const val VERTEX_SHADER = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            attribute vec3 aPos;
            attribute vec3 aNorm;
            attribute vec3 aCol;
            attribute float aEmissive;
            varying vec3 vNorm;
            varying vec3 vWorldPos;
            varying vec3 vCol;
            varying float vEmissive;
            void main() {
                vec4 world = uModel * vec4(aPos, 1.0);
                vWorldPos = world.xyz;
                vNorm = normalize(mat3(uModel) * aNorm);
                vCol = aCol;
                vEmissive = aEmissive;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform float uPulse;
            varying vec3 vNorm;
            varying vec3 vWorldPos;
            varying vec3 vCol;
            varying float vEmissive;
            void main() {
                vec3 N = normalize(vNorm);
                vec3 V = normalize(vec3(0.0, 0.12, 4.1) - vWorldPos);
                vec3 Lkey = normalize(vec3(-0.55, 0.72, 0.85));
                vec3 Lfill = normalize(vec3(0.75, -0.25, 0.45));

                float diffKey = max(dot(N, Lkey), 0.0);
                float diffFill = max(dot(N, Lfill), 0.0) * 0.32;
                vec3 H = normalize(Lkey + V);
                float spec = pow(max(dot(N, H), 0.0), 28.0) * 0.42;
                float rim = pow(1.0 - max(dot(N, V), 0.0), 2.4);

                vec3 lit = vCol * (0.34 + diffKey * 0.78 + diffFill)
                         + vec3(1.0, 0.96, 0.88) * spec
                         + vec3(0.24, 1.0, 0.62) * (rim * 0.34);

                vec3 emissiveGlow = vCol * (vEmissive * (0.85 + 0.35 * uPulse));
                vec3 finalRgb = clamp(mix(lit, emissiveGlow, clamp(vEmissive, 0.0, 0.92)) + emissiveGlow * 0.35, 0.0, 1.0);
                gl_FragColor = vec4(finalRgb, 1.0);
            }
        """
    }

    fun init() {
        program = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        aPos = GLES20.glGetAttribLocation(program, "aPos")
        aNorm = GLES20.glGetAttribLocation(program, "aNorm")
        aCol = GLES20.glGetAttribLocation(program, "aCol")
        aEmissive = GLES20.glGetAttribLocation(program, "aEmissive")
        uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        uModel = GLES20.glGetUniformLocation(program, "uModel")
        uPulse = GLES20.glGetUniformLocation(program, "uPulse")

        bodyMesh = ProfRadiceMeshBuilder.buildBodyAndCoatMesh()
        leavesMesh = ProfRadiceMeshBuilder.buildLeavesAndSporesMesh()
        wandArmMesh = ProfRadiceMeshBuilder.buildArticulatedWandArmMesh()

        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glClearColor(0f, 0f, 0f, 0f)
    }

    fun drawFrame(
        width: Int,
        height: Int,
        timeSec: Float,
        aimAngleRad: Float,
        accentR: Float,
        accentG: Float,
        accentB: Float
    ): Offset {
        // Smooth angular interpolation (shortest path)
        var delta = aimAngleRad - smoothAimRad
        while (delta > PI) delta -= (2.0 * PI).toFloat()
        while (delta < -PI) delta += (2.0 * PI).toFloat()
        smoothAimRad += delta * 0.22f

        GLES20.glViewport(0, 0, width, height)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(program)

        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 36f, aspect, 0.5f, 20f)
        Matrix.setLookAtM(viewMatrix, 0, 0f, 0.08f, 4.1f, 0f, 0.05f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        val pulse = 0.5f + 0.5f * sin(timeSec * 5.2f)
        GLES20.glUniform1f(uPulse, pulse)

        val bobY = sin(timeSec * 2.6f) * 0.055f
        val aimCos = cos(smoothAimRad)
        val aimSin = sin(smoothAimRad)
        // Body turns subtly in 3D toward the target!
        val yawDeg = (aimCos * 20f).coerceIn(-24f, 24f) + sin(timeSec * 1.3f) * 4f
        val pitchDeg = (aimSin * 9f).coerceIn(-12f, 12f)

        // 1. Draw Main 3D Bio-Punk Body + Lab Coat + Goggles + Grin
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, bobY - 0.04f, 0f)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        drawMesh(bodyMesh, modelMatrix, mvpMatrix)

        // 2. Draw Swaying 3D Lush Leafy Hair + Glowing Neural Spores
        val leafMatrix = modelMatrix.copyOf()
        Matrix.translateM(leafMatrix, 0, 0f, 0.62f, 0f)
        Matrix.rotateM(leafMatrix, 0, sin(timeSec * 2.8f) * 4.5f, 0f, 0f, 1f)
        Matrix.rotateM(leafMatrix, 0, cos(timeSec * 2.1f) * 3.5f, 1f, 0f, 0f)
        Matrix.translateM(leafMatrix, 0, 0f, -0.62f, 0f)
        val leafMvp = FloatArray(16)
        Matrix.multiplyMM(leafMvp, 0, vpMatrix, 0, leafMatrix, 0)
        drawMesh(leavesMesh, leafMatrix, leafMvp)

        // 3. Draw Articulated 3D Wand Arm aiming strictly at screen-space aimAngleRad!
        // Choose shoulder side matching target horizontal direction so the arm never crosses awkwardly over his face
        val shoulderX = if (aimCos >= 0f) 0.34f else -0.34f
        val shoulderY = -0.18f + bobY
        val shoulderZ = 0.24f
        // Convert screen angle (+X right, +Y down) to OpenGL angle (+X right, +Y up)
        val glAngleDeg = (-smoothAimRad * 180f / PI.toFloat())

        Matrix.setIdentityM(armMatrix, 0)
        Matrix.translateM(armMatrix, 0, shoulderX, shoulderY, shoulderZ)
        Matrix.rotateM(armMatrix, 0, glAngleDeg, 0f, 0f, 1f)
        Matrix.rotateM(armMatrix, 0, 14f, 0f, -1f, 0f) // slight forward 3D thrust toward camera
        Matrix.multiplyMM(armMvp, 0, vpMatrix, 0, armMatrix, 0)
        drawMesh(wandArmMesh, armMatrix, armMvp)

        // Project exact 3D wand tip through armMvp -> local TextureView pixels!
        val tipLocal4 = floatArrayOf(WAND_TIP_LOCAL_X, 0f, 0f, 1f)
        val tipClip = FloatArray(4)
        Matrix.multiplyMV(tipClip, 0, armMvp, 0, tipLocal4, 0)
        val invW = if (tipClip[3] != 0f) 1f / tipClip[3] else 1f
        val ndcX = tipClip[0] * invW
        val ndcY = tipClip[1] * invW
        val px = (ndcX * 0.5f + 0.5f) * width
        val py = (0.5f - ndcY * 0.5f) * height
        return Offset(px, py)
    }

    private fun drawMesh(mesh: GlMesh, model: FloatArray, mvp: FloatArray) {
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0)

        val stride = 10 * 4 // 10 floats: pos(3) + norm(3) + col(3) + emissive(1)
        mesh.buffer.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, mesh.buffer)

        mesh.buffer.position(3)
        GLES20.glEnableVertexAttribArray(aNorm)
        GLES20.glVertexAttribPointer(aNorm, 3, GLES20.GL_FLOAT, false, stride, mesh.buffer)

        mesh.buffer.position(6)
        GLES20.glEnableVertexAttribArray(aCol)
        GLES20.glVertexAttribPointer(aCol, 3, GLES20.GL_FLOAT, false, stride, mesh.buffer)

        mesh.buffer.position(9)
        GLES20.glEnableVertexAttribArray(aEmissive)
        GLES20.glVertexAttribPointer(aEmissive, 1, GLES20.GL_FLOAT, false, stride, mesh.buffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    fun release() {
        if (program != 0) {
            GLES20.glDeleteProgram(program)
            program = 0
        }
    }

    private fun createProgram(vs: String, fs: String): Int {
        val vShader = compileShader(GLES20.GL_VERTEX_SHADER, vs)
        val fShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fs)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vShader)
        GLES20.glAttachShader(prog, fShader)
        GLES20.glLinkProgram(prog)
        GLES20.glDeleteShader(vShader)
        GLES20.glDeleteShader(fShader)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        return s
    }
}

private class GlMesh(val buffer: FloatBuffer, val vertexCount: Int)

/**
 * Procedural 3D Mesh Sculptor for Bio-Punk Prof. Radice matching the approved Bio-Punk Scientist Carrot aesthetic.
 */
private object ProfRadiceMeshBuilder {

    private class Builder {
        private val data = ArrayList<Float>(16384)

        fun tri(
            x1: Float, y1: Float, z1: Float, nx1: Float, ny1: Float, nz1: Float,
            x2: Float, y2: Float, z2: Float, nx2: Float, ny2: Float, nz2: Float,
            x3: Float, y3: Float, z3: Float, nx3: Float, ny3: Float, nz3: Float,
            r: Float, g: Float, b: Float, em: Float = 0f
        ) {
            addV(x1, y1, z1, nx1, ny1, nz1, r, g, b, em)
            addV(x2, y2, z2, nx2, ny2, nz2, r, g, b, em)
            addV(x3, y3, z3, nx3, ny3, nz3, r, g, b, em)
        }

        private fun addV(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, r: Float, g: Float, b: Float, em: Float) {
            data.add(x); data.add(y); data.add(z)
            data.add(nx); data.add(ny); data.add(nz)
            data.add(r); data.add(g); data.add(b)
            data.add(em)
        }

        fun sphere(cx: Float, cy: Float, cz: Float, rx: Float, ry: Float, rz: Float, r: Float, g: Float, b: Float, em: Float = 0f, stacks: Int = 10, slices: Int = 14) {
            for (i in 0 until stacks) {
                val p0 = -PI.toFloat() / 2f + i * PI.toFloat() / stacks
                val p1 = -PI.toFloat() / 2f + (i + 1) * PI.toFloat() / stacks
                for (j in 0 until slices) {
                    val t0 = j * 2f * PI.toFloat() / slices
                    val t1 = (j + 1) * 2f * PI.toFloat() / slices
                    val v00 = spherePt(p0, t0); val v10 = spherePt(p1, t0)
                    val v01 = spherePt(p0, t1); val v11 = spherePt(p1, t1)
                    tri(
                        cx + v00[0] * rx, cy + v00[1] * ry, cz + v00[2] * rz, v00[0], v00[1], v00[2],
                        cx + v10[0] * rx, cy + v10[1] * ry, cz + v10[2] * rz, v10[0], v10[1], v10[2],
                        cx + v11[0] * rx, cy + v11[1] * ry, cz + v11[2] * rz, v11[0], v11[1], v11[2],
                        r, g, b, em
                    )
                    tri(
                        cx + v00[0] * rx, cy + v00[1] * ry, cz + v00[2] * rz, v00[0], v00[1], v00[2],
                        cx + v11[0] * rx, cy + v11[1] * ry, cz + v11[2] * rz, v11[0], v11[1], v11[2],
                        cx + v01[0] * rx, cy + v01[1] * ry, cz + v01[2] * rz, v01[0], v01[1], v01[2],
                        r, g, b, em
                    )
                }
            }
        }

        private fun spherePt(phi: Float, theta: Float): FloatArray {
            val cp = cos(phi)
            return floatArrayOf(cp * cos(theta), sin(phi), cp * sin(theta))
        }

        /** Oriented 3D cylinder / tapered cone segment from A to B. */
        fun tube(
            ax: Float, ay: Float, az: Float,
            bx: Float, by: Float, bz: Float,
            radA: Float, radB: Float,
            r: Float, g: Float, b: Float, em: Float = 0f,
            slices: Int = 12
        ) {
            val dx = bx - ax; val dy = by - ay; val dz = bz - az
            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-5f)
            val ux = dx / len; val uy = dy / len; val uz = dz / len
            // Build orthonormal basis (px,py,pz) and (qx,qy,qz) perpendicular to u
            val refX = if (kotlin.math.abs(uy) < 0.9f) 0f else 1f
            val refY = if (kotlin.math.abs(uy) < 0.9f) 1f else 0f
            val refZ = 0f
            var px = uy * refZ - uz * refY
            var py = uz * refX - ux * refZ
            var pz = ux * refY - uy * refX
            val plen = sqrt(px * px + py * py + pz * pz).coerceAtLeast(1e-5f)
            px /= plen; py /= plen; pz /= plen
            val qx = uy * pz - uz * py
            val qy = uz * px - ux * pz
            val qz = ux * py - uy * px

            for (i in 0 until slices) {
                val a0 = i * 2f * PI.toFloat() / slices
                val a1 = (i + 1) * 2f * PI.toFloat() / slices
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val n0x = px * c0 + qx * s0; val n0y = py * c0 + qy * s0; val n0z = pz * c0 + qz * s0
                val n1x = px * c1 + qx * s1; val n1y = py * c1 + qy * s1; val n1z = pz * c1 + qz * s1

                val a0x = ax + n0x * radA; val a0y = ay + n0y * radA; val a0z = az + n0z * radA
                val a1x = ax + n1x * radA; val a1y = ay + n1y * radA; val a1z = az + n1z * radA
                val b0x = bx + n0x * radB; val b0y = by + n0y * radB; val b0z = bz + n0z * radB
                val b1x = bx + n1x * radB; val b1y = by + n1y * radB; val b1z = bz + n1z * radB

                tri(a0x, a0y, a0z, n0x, n0y, n0z, b0x, b0y, b0z, n0x, n0y, n0z, b1x, b1y, b1z, n1x, n1y, n1z, r, g, b, em)
                tri(a0x, a0y, a0z, n0x, n0y, n0z, b1x, b1y, b1z, n1x, n1y, n1z, a1x, a1y, a1z, n1x, n1y, n1z, r, g, b, em)
            }
        }

        /** 3D Torus facing +Z (used for brass cyberpunk goggle bezels & glowing ear-pods). */
        fun torusZ(
            cx: Float, cy: Float, cz: Float,
            majorR: Float, minorR: Float,
            r: Float, g: Float, b: Float, em: Float = 0f,
            segs: Int = 20, ringSegs: Int = 10
        ) {
            for (i in 0 until segs) {
                val u0 = i * 2f * PI.toFloat() / segs
                val u1 = (i + 1) * 2f * PI.toFloat() / segs
                for (j in 0 until ringSegs) {
                    val v0 = j * 2f * PI.toFloat() / ringSegs
                    val v1 = (j + 1) * 2f * PI.toFloat() / ringSegs
                    val p00 = torusPt(cx, cy, cz, majorR, minorR, u0, v0)
                    val p10 = torusPt(cx, cy, cz, majorR, minorR, u1, v0)
                    val p01 = torusPt(cx, cy, cz, majorR, minorR, u0, v1)
                    val p11 = torusPt(cx, cy, cz, majorR, minorR, u1, v1)
                    tri(
                        p00[0], p00[1], p00[2], p00[3], p00[4], p00[5],
                        p10[0], p10[1], p10[2], p10[3], p10[4], p10[5],
                        p11[0], p11[1], p11[2], p11[3], p11[4], p11[5],
                        r, g, b, em
                    )
                    tri(
                        p00[0], p00[1], p00[2], p00[3], p00[4], p00[5],
                        p11[0], p11[1], p11[2], p11[3], p11[4], p11[5],
                        p01[0], p01[1], p01[2], p01[3], p01[4], p01[5],
                        r, g, b, em
                    )
                }
            }
        }

        private fun torusPt(cx: Float, cy: Float, cz: Float, majorR: Float, minorR: Float, u: Float, v: Float): FloatArray {
            val cu = cos(u); val su = sin(u)
            val cv = cos(v); val sv = sin(v)
            val rr = majorR + minorR * cv
            val x = cx + rr * cu
            val y = cy + rr * su
            val z = cz + minorR * sv
            return floatArrayOf(x, y, z, cv * cu, cv * su, sv)
        }

        fun build(): GlMesh {
            val arr = FloatArray(data.size) { data[it] }
            val buf = ByteBuffer.allocateDirect(arr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            buf.put(arr)
            buf.position(0)
            return GlMesh(buf, arr.size / 10)
        }
    }

    fun buildBodyAndCoatMesh(): GlMesh {
        val b = Builder()

        // 1. 3D Sculpted Tapered Bio-Punk Carrot Body (lathe with organic horizontal carrot ridges!)
        val rings = 20
        val slices = 24
        for (i in 0 until rings) {
            val t0 = i.toFloat() / rings
            val t1 = (i + 1).toFloat() / rings
            val y0 = -0.96f + t0 * 1.62f
            val y1 = -0.96f + t1 * 1.62f
            val r0 = carrotRadius(t0)
            val r1 = carrotRadius(t1)
            for (j in 0 until slices) {
                val a0 = j * 2f * PI.toFloat() / slices
                val a1 = (j + 1) * 2f * PI.toFloat() / slices
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                // Slight warm orange gradient darker toward root tip
                val shade = 0.86f + 0.14f * t0
                val cr = 1.0f * shade; val cg = 0.48f * shade; val cb = 0.09f * shade
                b.tri(
                    r0 * c0, y0, r0 * s0, c0, 0.15f, s0,
                    r1 * c0, y1, r1 * s0, c0, 0.15f, s0,
                    r1 * c1, y1, r1 * s1, c1, 0.15f, s1,
                    cr, cg, cb
                )
                b.tri(
                    r0 * c0, y0, r0 * s0, c0, 0.15f, s0,
                    r1 * c1, y1, r1 * s1, c1, 0.15f, s1,
                    r0 * c1, y0, r0 * s1, c1, 0.15f, s1,
                    cr, cg, cb
                )
            }
        }
        // Top dome cap of carrot head
        b.sphere(0f, 0.56f, 0f, 0.34f, 0.16f, 0.34f, 0.98f, 0.46f, 0.09f)

        // 2. Bio-Punk Tattered Off-White Lab Coat (wraps back & sides, open at front to show carrot belly!)
        val coatRings = 10
        val coatSlices = 20
        for (i in 0 until coatRings) {
            val t0 = i.toFloat() / coatRings
            val t1 = (i + 1).toFloat() / coatRings
            val y0 = -0.82f + t0 * 0.78f
            val y1 = -0.82f + t1 * 0.78f
            val r0 = 0.34f + (1f - t0) * 0.11f
            val r1 = 0.34f + (1f - t1) * 0.11f
            // Wrap from angle +32° around the back (+180°) to +328° (leaving front open!)
            val startDeg = 32f
            val endDeg = 328f
            for (j in 0 until coatSlices) {
                val u0 = (startDeg + (endDeg - startDeg) * j / coatSlices) * PI.toFloat() / 180f
                val u1 = (startDeg + (endDeg - startDeg) * (j + 1) / coatSlices) * PI.toFloat() / 180f
                // Note: front is +Z (sin=1, cos=0), so shift by +PI/2
                val a0 = u0 + PI.toFloat() / 2f
                val a1 = u1 + PI.toFloat() / 2f
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                // Weathered off-white lab coat color
                val coatR = 0.86f; val coatG = 0.84f; val coatB = 0.77f
                b.tri(
                    r0 * c0, y0, r0 * s0, c0, 0f, s0,
                    r1 * c0, y1, r1 * s0, c0, 0f, s0,
                    r1 * c1, y1, r1 * s1, c1, 0f, s1,
                    coatR, coatG, coatB
                )
                b.tri(
                    r0 * c0, y0, r0 * s0, c0, 0f, s0,
                    r1 * c1, y1, r1 * s1, c1, 0f, s1,
                    r0 * c1, y0, r0 * s1, c1, 0f, s1,
                    coatR, coatG, coatB
                )
            }
        }

        // Popped Lab Coat Collar + Neon-Green Glowing Circuit Trim!
        for (side in listOf(-1f, 1f)) {
            b.tube(side * 0.24f, -0.04f, 0.28f, side * 0.44f, 0.10f, 0.08f, 0.055f, 0.065f, 0.88f, 0.86f, 0.80f)
            b.tube(side * 0.23f, -0.01f, 0.30f, side * 0.43f, 0.13f, 0.10f, 0.016f, 0.016f, 0.16f, 1.0f, 0.56f, em = 0.95f)
            // Brass lapel armor plates + glowing green status strips
            b.tube(side * 0.22f, -0.10f, 0.33f, side * 0.19f, -0.34f, 0.34f, 0.055f, 0.048f, 0.72f, 0.58f, 0.24f)
            b.tube(side * 0.22f, -0.16f, 0.38f, side * 0.20f, -0.26f, 0.385f, 0.015f, 0.015f, 0.18f, 1.0f, 0.54f, em = 0.95f)
            // Corrugated brass shoulder hose pipe
            b.tube(side * 0.30f, -0.04f, 0.24f, side * 0.42f, -0.12f, 0.14f, 0.036f, 0.036f, 0.76f, 0.60f, 0.22f)
            b.tube(side * 0.42f, -0.12f, 0.14f, side * 0.46f, -0.28f, 0.06f, 0.034f, 0.034f, 0.70f, 0.54f, 0.20f)
        }
        // Golden Biohazard badge on left lapel
        b.sphere(-0.27f, -0.30f, 0.32f, 0.068f, 0.068f, 0.028f, 0.95f, 0.78f, 0.20f)
        b.sphere(-0.27f, -0.30f, 0.348f, 0.022f, 0.022f, 0.012f, 0.14f, 0.12f, 0.06f)

        // 3. Brass & Gunmetal Cyberpunk Goggles with Glowing Emerald Reticle Lenses!
        val eyeY = 0.32f
        val eyeZ = 0.34f
        val eyeX = 0.155f
        // Dark metallic goggle strap wrapping around head
        b.torusZ(0f, eyeY, 0.02f, 0.37f, 0.032f, 0.18f, 0.22f, 0.26f)
        // Metallic bridge between lenses + green bridge LED
        b.tube(-0.06f, eyeY + 0.01f, eyeZ + 0.02f, 0.06f, eyeY + 0.01f, eyeZ + 0.02f, 0.036f, 0.036f, 0.30f, 0.35f, 0.40f)
        b.sphere(0f, eyeY + 0.01f, eyeZ + 0.055f, 0.030f, 0.018f, 0.018f, 0.18f, 1.0f, 0.56f, em = 0.95f)

        for (side in listOf(-1f, 1f)) {
            val ex = side * eyeX
            // Outer brass 3D bezel ring
            b.torusZ(ex, eyeY, eyeZ + 0.02f, 0.128f, 0.028f, 0.82f, 0.68f, 0.26f)
            // Inner gunmetal rim
            b.torusZ(ex, eyeY, eyeZ + 0.025f, 0.105f, 0.014f, 0.22f, 0.28f, 0.32f)
            // Glowing emerald reticle glass lens
            b.sphere(ex, eyeY, eyeZ - 0.005f, 0.106f, 0.106f, 0.035f, 0.24f, 0.92f, 0.54f, em = 0.55f)
            // Warm bright golden eye iris + dark pupil visible through the green lens!
            b.sphere(ex, eyeY, eyeZ + 0.022f, 0.048f, 0.052f, 0.022f, 0.98f, 0.85f, 0.38f, em = 0.40f)
            b.sphere(ex, eyeY, eyeZ + 0.038f, 0.022f, 0.024f, 0.014f, 0.08f, 0.14f, 0.10f)
            // Side glowing green ear-cup pods on goggles!
            b.sphere(side * 0.38f, eyeY - 0.02f, 0.08f, 0.075f, 0.095f, 0.085f, 0.78f, 0.64f, 0.24f)
            b.sphere(side * 0.43f, eyeY - 0.02f, 0.08f, 0.042f, 0.055f, 0.055f, 0.20f, 1.0f, 0.55f, em = 0.95f)
            // Expressive bushy dark-brown eyebrows above goggles
            b.tube(ex - 0.085f * side, eyeY + 0.155f, eyeZ - 0.02f, ex + 0.085f * side, eyeY + 0.175f, eyeZ - 0.04f, 0.028f, 0.022f, 0.34f, 0.16f, 0.05f)
        }

        // Forehead neon-green bio-tubes plugged into top of carrot!
        b.tube(0.14f, 0.56f, 0.16f, 0.22f, 0.74f, 0.10f, 0.018f, 0.018f, 0.20f, 1.0f, 0.55f, em = 0.90f)
        b.tube(-0.18f, 0.54f, 0.12f, -0.28f, 0.66f, 0.06f, 0.016f, 0.016f, 0.20f, 1.0f, 0.55f, em = 0.90f)

        // 4. Confident Wide Bio-Punk Grinning Mouth (white teeth + warm dark smile border)
        val mouthY = 0.08f
        val mouthZ = 0.345f
        b.sphere(0f, mouthY, mouthZ - 0.01f, 0.165f, 0.068f, 0.045f, 0.30f, 0.10f, 0.04f)
        b.sphere(0f, mouthY + 0.008f, mouthZ + 0.015f, 0.140f, 0.046f, 0.036f, 0.98f, 0.98f, 0.96f, em = 0.15f)

        return b.build()
    }

    fun buildLeavesAndSporesMesh(): GlMesh {
        val b = Builder()
        // 9 Lush layered 3D carrot leaves fanning out from the crown (y ~ 0.62)
        val leafSpecs = arrayOf(
            floatArrayOf(0.00f, 1.18f, 0.04f, 0.11f),
            floatArrayOf(-0.22f, 1.12f, 0.08f, 0.10f),
            floatArrayOf(0.24f, 1.12f, 0.06f, 0.10f),
            floatArrayOf(-0.42f, 0.98f, -0.06f, 0.095f),
            floatArrayOf(0.44f, 0.98f, -0.08f, 0.095f),
            floatArrayOf(-0.16f, 1.06f, -0.18f, 0.095f),
            floatArrayOf(0.18f, 1.04f, -0.20f, 0.095f),
            floatArrayOf(-0.52f, 0.80f, 0.02f, 0.085f),
            floatArrayOf(0.54f, 0.82f, -0.02f, 0.085f)
        )
        for (ls in leafSpecs) {
            val tx = ls[0]; val ty = ls[1]; val tz = ls[2]; val w = ls[3]
            // Sculpted curved 3D leaf blade (base -> mid -> tip)
            val mx = tx * 0.56f; val my = 0.62f + (ty - 0.62f) * 0.56f; val mz = tz * 0.56f + 0.04f
            b.tube(0f, 0.60f, 0f, mx, my, mz, 0.045f, w, 0.14f, 0.62f, 0.24f)
            b.tube(mx, my, mz, tx, ty, tz, w, 0.015f, 0.28f, 0.88f, 0.34f, em = 0.18f)
        }

        // 7 Glowing Neon-Green Bio-Punk Spore Filaments & Orbs around the leafy crown!
        val spores = arrayOf(
            floatArrayOf(-0.34f, 1.14f, 0.12f),
            floatArrayOf(0.06f, 1.26f, 0.10f),
            floatArrayOf(0.36f, 1.16f, 0.08f),
            floatArrayOf(0.56f, 0.96f, 0.06f),
            floatArrayOf(-0.52f, 0.96f, 0.08f),
            floatArrayOf(0.24f, 0.98f, 0.20f),
            floatArrayOf(-0.18f, 0.92f, 0.20f)
        )
        for (sp in spores) {
            b.tube(sp[0] * 0.35f, 0.66f, sp[2] * 0.35f, sp[0], sp[1], sp[2], 0.010f, 0.008f, 0.24f, 1.0f, 0.58f, em = 0.85f, slices = 6)
            b.sphere(sp[0], sp[1], sp[2], 0.036f, 0.036f, 0.036f, 0.42f, 1.0f, 0.68f, em = 1.0f, stacks = 6, slices = 8)
        }
        return b.build()
    }

    /**
     * Articulated 3D right arm + lab coat cuff + carrot hand + metallic/neon laser wand
     * extending cleanly along +X from (0,0,0) to (WAND_TIP_LOCAL_X, 0, 0).
     */
    fun buildArticulatedWandArmMesh(): GlMesh {
        val b = Builder()
        // Off-white lab coat sleeve with neon cuff ring
        b.tube(0.00f, 0f, 0f, 0.24f, 0f, 0f, 0.090f, 0.082f, 0.86f, 0.84f, 0.77f)
        b.tube(0.22f, 0f, 0f, 0.25f, 0f, 0f, 0.088f, 0.088f, 0.18f, 1.0f, 0.56f, em = 0.95f)
        // Orange carrot forearm + sculpted hand gripping wand
        b.tube(0.24f, 0f, 0f, 0.38f, 0f, 0f, 0.062f, 0.055f, 0.98f, 0.48f, 0.10f)
        b.sphere(0.41f, 0f, 0f, 0.072f, 0.068f, 0.068f, 1.0f, 0.52f, 0.12f)
        // Gunmetal & brass cyberpunk laser wand handle
        b.tube(0.38f, 0f, 0f, 0.78f, 0f, 0f, 0.036f, 0.032f, 0.22f, 0.26f, 0.30f)
        // Brass collar rings on wand
        b.tube(0.46f, 0f, 0f, 0.49f, 0f, 0f, 0.042f, 0.042f, 0.82f, 0.68f, 0.26f)
        b.tube(0.72f, 0f, 0f, 0.76f, 0f, 0f, 0.040f, 0.040f, 0.82f, 0.68f, 0.26f)
        // Neon energy core strip along wand handle
        b.tube(0.52f, 0.032f, 0.015f, 0.68f, 0.032f, 0.015f, 0.014f, 0.014f, 0.24f, 1.0f, 0.58f, em = 1.0f, slices = 8)
        // Bright glowing emerald laser emitter crystal right at WAND_TIP_LOCAL_X (0.88f)!
        b.tube(0.76f, 0f, 0f, 0.86f, 0f, 0f, 0.028f, 0.018f, 0.28f, 1.0f, 0.62f, em = 1.0f)
        b.sphere(0.88f, 0f, 0f, 0.044f, 0.044f, 0.044f, 0.78f, 1.0f, 0.86f, em = 1.0f, stacks = 8, slices = 10)
        return b.build()
    }

    private fun carrotRadius(t: Float): Float {
        // Tapered carrot profile with subtle organic ridges
        val base = when {
            t < 0.15f -> 0.06f + (t / 0.15f) * 0.13f
            t < 0.85f -> 0.19f + ((t - 0.15f) / 0.70f) * 0.18f
            else -> 0.37f * (1f - ((t - 0.85f) / 0.15f) * 0.24f)
        }
        val ridge = sin(t * 28f) * 0.008f
        return base + ridge
    }
}
