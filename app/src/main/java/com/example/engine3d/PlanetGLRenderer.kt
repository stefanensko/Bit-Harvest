package com.example.engine3d

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import android.util.Log
import com.example.data.GameCatalog
import com.example.data.PlanetSpec
import com.example.game.ActiveBossState
import com.example.game.CarrotCluster
import com.example.game.CarrotTier
import com.example.game.GoldenMeteorNode
import com.example.game.PlanetRenderSnapshot
import com.example.game.PlanetTopography
import com.example.game.PlanetWorldGenerator
import com.example.game.RoverClass
import com.example.game.UprootedCarrotPop
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * High-Fluidity GPU-VBO OpenGL ES 2.0 3D Planet Renderer:
 *  - 7 Sculpted True-3D Carrot Varieties matching the user's carrot reference sheet:
 *      1. CLASSIC (plump tapered sunlit orange carrot + 3 lush green leaf fronds)
 *      2. TWIN (Y-shaped bifurcated double carrot with twin leafy crowns)
 *      3. CRYO (glowing icy cyan-azure crystal carrot)
 *      4. PLASMA (radiant electric magenta-violet energy carrot)
 *      5. VOID (deep obsidian-indigo core with blazing ultraviolet aura)
 *      6. SOLAR_RING (fiery amber-gold carrot encircled by a tilted glowing 3D golden plasma ring)
 *      7. ROYAL_GOLD (gleaming 24k gold carrot topped with a miniature 3D Golden Crown!)
 *  - 2D Equal-Area Spherical Grid (Spicchi x Fasce) drawn per-pixel in GLSL with a 16x8 GPU lookup texture
 *    highlighting active and 100%-cleared grid cells!
 *  - ALL static & dynamic meshes live in GPU VBOs with partial glBufferSubData & ZERO per-frame GC allocations.
 */
class PlanetGLRenderer : GLSurfaceView.Renderer {

    @Volatile
    private var snapshot: PlanetRenderSnapshot = PlanetRenderSnapshot(
        planetSpec = GameCatalog.planetAt(0),
        planetGenerationId = -1L,
        clustersVersion = -1L,
        clusters = emptyList(),
        bases = emptyList(),
        rovers = emptyList(),
        sparks = emptyList()
    )

    private val rotLock = Any()
    private val planetRotMatrix = FloatArray(16).apply {
        Matrix.setIdentityM(this, 0)
        Matrix.rotateM(this, 0, -14f, 1f, 0f, 0f)
        Matrix.rotateM(this, 0, 18f, 0f, 1f, 0f)
    }
    private var angVelX = 0f
    private var angVelY = 0f
    private var userInteracting = false
    private var cameraDistance = defaultCameraDistForScale(0.62f)
    private var targetCameraDistance = defaultCameraDistForScale(0.62f)
    @Volatile
    private var currentRadiusScale = 0.62f
    private var framedPlanetGenId = -2L

    @Volatile
    private var viewportW = 1
    @Volatile
    private var viewportH = 1

    // Pre-allocated scratch matrices & vectors (ZERO per-frame GC allocations!)
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val tempMatrix = FloatArray(16)
    private val scratchRotCopy = FloatArray(16)
    private val scratchScaledRot = FloatArray(16)
    private val scratchLocal = FloatArray(16)
    private val scratchSpin = FloatArray(16)
    private val scratchCombined = FloatArray(16)
    private val scratchDelta = FloatArray(16)
    private val scratchRotTmp = FloatArray(16)
    private val scratchRaycastRot = FloatArray(16)
    private val scratchProjRot = FloatArray(16)
    private val scratchShieldVec = FloatArray(3)

    // GL Programs
    private var planetProgram = 0
    private var atmosProgram = 0
    private var carrotSpriteProgram = 0
    private var batchProgram = 0
    private var solidProgram = 0

    // Volumetric Outer Atmosphere Halo Shader Locations
    private var aPosHandle = 0
    private var aMvpHandle = 0
    private var aModelHandle = 0
    private var aColorHandle = 0

    // Per-Pixel Planet + 2D Grid Shader Locations
    private var pPosHandle = 0
    private var pMvpHandle = 0
    private var pModelHandle = 0
    private var pLandLowHandle = 0
    private var pLandHighHandle = 0
    private var pOceanDeepHandle = 0
    private var pOceanShallowHandle = 0
    private var pVeinHandle = 0
    private var pAtmosHandle = 0
    private var pOceanLevelHandle = 0
    private var pSeedHandle = 0
    private var pTimeHandle = 0
    private var pSurgeHandle = 0
    private var pBossHandle = 0
    private var pLonSectorsHandle = 0
    private var pLatBandsHandle = 0
    private var pActiveLonHandle = 0
    private var pActiveLatHandle = 0
    private var pGridTexHandle = 0
    private var pBiomeStyleHandle = 0

    // Illustrated 3D Billboard Carrot Sprite Shader Locations (single crisp depth-tested pass + frosty chilled tint!)
    private var cAnchorHandle = 0
    private var cNormalHandle = 0
    private var cCornerUvHandle = 0
    private var cMetaHandle = 0
    private var cProjHandle = 0
    private var cMvHandle = 0
    private var cModelRotHandle = 0
    private var cTimeHandle = 0
    private var cScaleHandle = 0
    private var cCarrotNormHandle = 0
    private var cSpriteTexHandle = 0

    // Unlit Batched Per-Vertex-Color Shader Locations (pinpoint starfield + 1-draw-call sparks!)
    private var bPosHandle = 0
    private var bColHandle = 0
    private var bMvpHandle = 0

    // Solid Uniform-Color Shader Locations (bases, rovers, boss, beams, rings)
    private var sPosHandle = 0
    private var sNormHandle = 0
    private var sMvpHandle = 0
    private var sModelHandle = 0
    private var sColorHandle = 0
    private var sModeHandle = 0

    // 16x8 GPU Data Texture storing 100%-completed 2D grid cells (supports up to 128 cells!)
    private var gridTexId = 0
    private val gridTexBytes = ByteArray(16 * 8)
    private val gridTexBuffer: ByteBuffer = ByteBuffer.allocateDirect(16 * 8).order(ByteOrder.nativeOrder())
    private var syncedGridVersion = -2L
    private var syncedGridPlanetGenId = -2L

    // 1024x512 Mipmapped Illustrated Carrot Sprite Atlas GPU Texture
    private var carrotAtlasTexId = 0
    private val tierUvCache: Array<FloatArray> = Array(CarrotTier.entries.size) { idx ->
        CarrotSpriteAtlas.uvBoundsForTier(CarrotTier.entries[idx])
    }

    // GPU VBO Handles (Static & Dynamic)
    private var unitCubeVbo = 0
    private var unitCubeVertCount = 0

    private var unitPyramidVbo = 0
    private var unitPyramidVertCount = 0

    private var octahedronVbo = 0
    private var octahedronVertCount = 0

    private var ringVbo = 0
    private var ringVertCount = 0

    private var starfieldVbo = 0
    private var starfieldVertCount = 0

    private var planetSphereVbo = 0
    private var planetSphereVertCount = 0
    private var atmosSphereVbo = 0
    private var atmosSphereVertCount = 0
    private var builtReliefPlanetId = -2L

    // Dynamic GPU VBO for 6,200+ HD Illustrated 3D Carrot Billboards (chunked 32-carrot partial glBufferSubData!)
    private var carrotVbo = 0
    private var carrotVboCapacityBytes = 0
    private var carrotDataArray: FloatArray = FloatArray(0)
    private var carrotUploadBuf: FloatBuffer? = null
    private var carrotVertCount = 0
    private var builtPlanetGenId = -2L
    private var syncedClustersVersion = -2L
    private var cachedVisualState: IntArray = IntArray(0)
    private var dirtyChunks: BooleanArray = BooleanArray(0)

    // O(dirty) Carrot VBO queue (eliminates scanning 6,200 clusters on GL thread!)
    private val dirtyQueueLock = Any()
    private val dirtyQueueBuf = IntArray(MAX_DIRTY_QUEUE)
    private var dirtyQueueCount = 0
    private var dirtyQueueOverflow = false
    private val glDirtyScratch = IntArray(MAX_DIRTY_QUEUE)

    // Reusable dynamic GPU VBO for flying UprootedCarrotPop animations
    private var popVbo = 0
    private val popDataArray = FloatArray(MAX_UPROOTED_POPS * VERTS_PER_CARROT * FLOATS_PER_CARROT_VERT)
    private val popUploadBuf: FloatBuffer = ByteBuffer
        .allocateDirect(popDataArray.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()

    // Single-draw-call batched VBO for all harvest sparks (up to 72 sparks in 1 GPU call!)
    private var sparkVbo = 0
    private val sparkDataArray = FloatArray(MAX_SPARKS * 6 * FLOATS_PER_UNLIT_VERT)
    private val sparkUploadBuf: FloatBuffer = ByteBuffer
        .allocateDirect(sparkDataArray.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()

    // Single-draw-call batched VBO for crackling 3D jagged lightning bolts (outer glow + inner white-hot core!)
    private var lightningVbo = 0
    private val lightningDataArray = FloatArray(
        MAX_LIGHTNING_ARCS * SEGMENTS_PER_ARC * 12 * FLOATS_PER_UNLIT_VERT
    )
    private val lightningUploadBuf: FloatBuffer = ByteBuffer
        .allocateDirect(lightningDataArray.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
    private val boltPtsX = FloatArray(SEGMENTS_PER_ARC + 1)
    private val boltPtsY = FloatArray(SEGMENTS_PER_ARC + 1)
    private val boltPtsZ = FloatArray(SEGMENTS_PER_ARC + 1)

    private var lastFrameNanos = 0L
    private var renderTime = 0f

    fun updateSnapshot(next: PlanetRenderSnapshot) {
        snapshot = next
        currentRadiusScale = next.planetSpec.planetRadiusScale
    }

    /** Enqueues exact cluster indices mutated in the simulation tick so GL updates in O(dirty) instead of O(6200). */
    fun markClustersDirty(indices: IntArray, count: Int) {
        if (count <= 0) return
        synchronized(dirtyQueueLock) {
            if (dirtyQueueOverflow) return
            if (dirtyQueueCount + count > MAX_DIRTY_QUEUE) {
                dirtyQueueOverflow = true
                dirtyQueueCount = 0
            } else {
                System.arraycopy(indices, 0, dirtyQueueBuf, dirtyQueueCount, count)
                dirtyQueueCount += count
            }
        }
    }

    fun setUserInteracting(interacting: Boolean) {
        synchronized(rotLock) {
            userInteracting = interacting
            if (interacting) {
                angVelX = 0f
                angVelY = 0f
            }
        }
    }

    fun rotateByScreenDelta(dxPx: Float, dyPx: Float, dtSec: Float = 0.016f) {
        val minDim = minOf(viewportW, viewportH).coerceAtLeast(1).toFloat()
        val safeDt = dtSec.coerceIn(0.006f, 0.05f)
        val rScale = currentRadiusScale
        val defaultDist = defaultCameraDistForScale(rScale).coerceAtLeast(1f)
        synchronized(rotLock) {
            // Surface-clearance trackball sensitivity: micro-precise at macro close-up, responsive from deep orbit!
            val surfaceClearance = (cameraDistance - rScale).coerceAtLeast(0.14f * rScale)
            val defaultClearance = (defaultDist - rScale).coerceAtLeast(1.0f)
            val zoomGain = (surfaceClearance / defaultClearance).coerceIn(0.14f, 2.35f)
            val rotYDeg = (dxPx / minDim) * 142f * zoomGain
            val rotXDeg = (dyPx / minDim) * 142f * zoomGain
            applyScreenRotationLocked(rotXDeg, rotYDeg)

            // dt-normalized EMA angular velocity for silky, jitter-free release inertia
            val instVx = (rotXDeg / safeDt).coerceIn(-340f, 340f)
            val instVy = (rotYDeg / safeDt).coerceIn(-340f, 340f)
            angVelX = angVelX * 0.62f + instVx * 0.38f
            angVelY = angVelY * 0.62f + instVy * 0.38f
        }
    }

    fun zoomByScale(scaleFactor: Float) {
        if (!scaleFactor.isFinite() || scaleFactor <= 0f) return
        val rScale = currentRadiusScale
        // True macro surface close-up (1.18x) all the way out to deep orbital view (9.50x)
        val minDist = 1.18f * rScale
        val maxDist = 9.50f * rScale
        synchronized(rotLock) {
            targetCameraDistance = (targetCameraDistance / scaleFactor).coerceIn(minDist, maxDist)
        }
    }

    fun resetView() {
        val rScale = currentRadiusScale
        synchronized(rotLock) {
            Matrix.setIdentityM(planetRotMatrix, 0)
            Matrix.rotateM(planetRotMatrix, 0, -14f, 1f, 0f, 0f)
            Matrix.rotateM(planetRotMatrix, 0, 18f, 0f, 1f, 0f)
            val defDist = defaultCameraDistForScale(rScale)
            cameraDistance = defDist
            targetCameraDistance = defDist
            angVelX = 0f
            angVelY = 0f
        }
    }

    /** Returns the 2D Grid Cell ID (lon x lat) currently facing the camera center. */
    fun cameraFacingCell(lonSectors: Int, latBands: Int): Int {
        val ox: Float
        val oy: Float
        val oz: Float
        synchronized(rotLock) {
            ox = planetRotMatrix[2]
            oy = planetRotMatrix[6]
            oz = planetRotMatrix[10]
        }
        return PlanetTopography.gridCellIndex(ox, oy, oz, lonSectors, latBands)
    }

    fun raycastSphere(screenX: Float, screenY: Float, unitRadius: Float = 1.035f): Triple<Float, Float, Float>? {
        val w = viewportW.toFloat().coerceAtLeast(1f)
        val h = viewportH.toFloat().coerceAtLeast(1f)
        val ndcX = (2f * screenX / w) - 1f
        val ndcY = 1f - (2f * screenY / h)

        val aspect = w / h
        val rayDirX = ndcX * aspect * TAN_HALF_FOV
        val rayDirY = ndcY * TAN_HALF_FOV
        val rayDirZ = -1f
        val rayLen = sqrt(rayDirX * rayDirX + rayDirY * rayDirY + rayDirZ * rayDirZ)
        val dx = rayDirX / rayLen
        val dy = rayDirY / rayLen
        val dz = rayDirZ / rayLen

        val camZ: Float
        val radius = unitRadius * currentRadiusScale
        synchronized(rotLock) {
            camZ = cameraDistance
            System.arraycopy(planetRotMatrix, 0, scratchRaycastRot, 0, 16)
        }

        val b = camZ * dz
        val c = camZ * camZ - radius * radius
        val disc = b * b - c
        if (disc < 0f) return null

        val t = -b - sqrt(disc)
        if (t <= 0f) return null

        val hx = dx * t
        val hy = dy * t
        val hz = camZ + dz * t
        val hLen = sqrt(hx * hx + hy * hy + hz * hz).coerceAtLeast(0.0001f)
        val wx = hx / hLen
        val wy = hy / hLen
        val wz = hz / hLen

        val ox = scratchRaycastRot[0] * wx + scratchRaycastRot[1] * wy + scratchRaycastRot[2] * wz
        val oy = scratchRaycastRot[4] * wx + scratchRaycastRot[5] * wy + scratchRaycastRot[6] * wz
        val oz = scratchRaycastRot[8] * wx + scratchRaycastRot[9] * wy + scratchRaycastRot[10] * wz
        val oLen = sqrt(ox * ox + oy * oy + oz * oz).coerceAtLeast(0.0001f)
        return Triple(ox / oLen, oy / oLen, oz / oLen)
    }

    fun projectNormalToScreen(nx: Float, ny: Float, nz: Float, unitRadialDist: Float = 1.06f): Pair<Float, Float>? {
        val w = viewportW.toFloat()
        val h = viewportH.toFloat()
        if (w <= 1f || h <= 1f) return null

        val camZ: Float
        val radialDist = unitRadialDist * currentRadiusScale
        synchronized(rotLock) {
            camZ = cameraDistance
            System.arraycopy(planetRotMatrix, 0, scratchProjRot, 0, 16)
        }

        val px = nx * radialDist
        val py = ny * radialDist
        val pz = nz * radialDist
        val wx = scratchProjRot[0] * px + scratchProjRot[4] * py + scratchProjRot[8] * pz
        val wy = scratchProjRot[1] * px + scratchProjRot[5] * py + scratchProjRot[9] * pz
        val wz = scratchProjRot[2] * px + scratchProjRot[6] * py + scratchProjRot[10] * pz

        if (wz < -0.15f * currentRadiusScale) return null
        val vz = wz - camZ
        if (vz >= -0.1f) return null

        val aspect = w / h
        val ndcX = wx / (-vz * aspect * TAN_HALF_FOV)
        val ndcY = wy / (-vz * TAN_HALF_FOV)
        if (ndcX < -1.1f || ndcX > 1.1f || ndcY < -1.1f || ndcY > 1.1f) return null

        return ((ndcX + 1f) * 0.5f) to ((1f - ndcY) * 0.5f)
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.035f, 0.048f, 0.088f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        planetProgram = createProgram(PLANET_VS, PLANET_FS)
        pPosHandle = GLES20.glGetAttribLocation(planetProgram, "aPos")
        pMvpHandle = GLES20.glGetUniformLocation(planetProgram, "uMVP")
        pModelHandle = GLES20.glGetUniformLocation(planetProgram, "uModel")
        pLandLowHandle = GLES20.glGetUniformLocation(planetProgram, "uLandLow")
        pLandHighHandle = GLES20.glGetUniformLocation(planetProgram, "uLandHigh")
        pOceanDeepHandle = GLES20.glGetUniformLocation(planetProgram, "uOceanDeep")
        pOceanShallowHandle = GLES20.glGetUniformLocation(planetProgram, "uOceanShallow")
        pVeinHandle = GLES20.glGetUniformLocation(planetProgram, "uVein")
        pAtmosHandle = GLES20.glGetUniformLocation(planetProgram, "uAtmos")
        pOceanLevelHandle = GLES20.glGetUniformLocation(planetProgram, "uOceanLevel")
        pSeedHandle = GLES20.glGetUniformLocation(planetProgram, "uSeed")
        pTimeHandle = GLES20.glGetUniformLocation(planetProgram, "uTime")
        pSurgeHandle = GLES20.glGetUniformLocation(planetProgram, "uSurge")
        pBossHandle = GLES20.glGetUniformLocation(planetProgram, "uBoss")
        pLonSectorsHandle = GLES20.glGetUniformLocation(planetProgram, "uLonSectors")
        pLatBandsHandle = GLES20.glGetUniformLocation(planetProgram, "uLatBands")
        pActiveLonHandle = GLES20.glGetUniformLocation(planetProgram, "uActiveLon")
        pActiveLatHandle = GLES20.glGetUniformLocation(planetProgram, "uActiveLat")
        pGridTexHandle = GLES20.glGetUniformLocation(planetProgram, "uGridTex")
        pBiomeStyleHandle = GLES20.glGetUniformLocation(planetProgram, "uBiomeStyle")

        carrotSpriteProgram = createProgram(CARROT_SPRITE_VS, CARROT_SPRITE_FS)
        cAnchorHandle = GLES20.glGetAttribLocation(carrotSpriteProgram, "aAnchor")
        cNormalHandle = GLES20.glGetAttribLocation(carrotSpriteProgram, "aNormal")
        cCornerUvHandle = GLES20.glGetAttribLocation(carrotSpriteProgram, "aCornerUv")
        cMetaHandle = GLES20.glGetAttribLocation(carrotSpriteProgram, "aMeta")
        cProjHandle = GLES20.glGetUniformLocation(carrotSpriteProgram, "uProj")
        cMvHandle = GLES20.glGetUniformLocation(carrotSpriteProgram, "uMV")
        cModelRotHandle = GLES20.glGetUniformLocation(carrotSpriteProgram, "uModelRot")
        cTimeHandle = GLES20.glGetUniformLocation(carrotSpriteProgram, "uTime")
        cScaleHandle = GLES20.glGetUniformLocation(carrotSpriteProgram, "uScale")
        cCarrotNormHandle = GLES20.glGetUniformLocation(carrotSpriteProgram, "uCarrotNorm")
        cSpriteTexHandle = GLES20.glGetUniformLocation(carrotSpriteProgram, "uSpriteTex")

        batchProgram = createProgram(BATCH_VERTEX_SHADER, BATCH_FRAGMENT_SHADER)
        bPosHandle = GLES20.glGetAttribLocation(batchProgram, "aPos")
        bColHandle = GLES20.glGetAttribLocation(batchProgram, "aCol")
        bMvpHandle = GLES20.glGetUniformLocation(batchProgram, "uMVP")

        solidProgram = createProgram(SOLID_VERTEX_SHADER, SOLID_FRAGMENT_SHADER)
        sPosHandle = GLES20.glGetAttribLocation(solidProgram, "aPos")
        sNormHandle = GLES20.glGetAttribLocation(solidProgram, "aNorm")
        sMvpHandle = GLES20.glGetUniformLocation(solidProgram, "uMVP")
        sModelHandle = GLES20.glGetUniformLocation(solidProgram, "uModel")
        sColorHandle = GLES20.glGetUniformLocation(solidProgram, "uColor")
        sModeHandle = GLES20.glGetUniformLocation(solidProgram, "uMode")

        atmosProgram = createProgram(ATMOS_VS, ATMOS_FS)
        aPosHandle = GLES20.glGetAttribLocation(atmosProgram, "aPos")
        aMvpHandle = GLES20.glGetUniformLocation(atmosProgram, "uMVP")
        aModelHandle = GLES20.glGetUniformLocation(atmosProgram, "uModel")
        aColorHandle = GLES20.glGetUniformLocation(atmosProgram, "uColor")

        createGridLookupTexture()
        createCarrotAtlasTexture()
        planetSphereVbo = 0
        atmosSphereVbo = 0
        carrotVbo = 0
        popVbo = 0
        sparkVbo = 0
        lightningVbo = 0
        carrotVboCapacityBytes = 0
        buildStaticMeshes()
        builtReliefPlanetId = -2L
        builtPlanetGenId = -2L
        syncedClustersVersion = -2L
        syncedGridVersion = -2L
        syncedGridPlanetGenId = -2L
        lastFrameNanos = System.nanoTime()
    }

    private fun createCarrotAtlasTexture() {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        carrotAtlasTexId = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, carrotAtlasTexId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        val atlasBmp = CarrotSpriteAtlas.createAtlasBitmap()
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 4)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, atlasBmp, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        atlasBmp.recycle()
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
    }

    private fun createGridLookupTexture() {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        gridTexId = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, gridTexId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 1)
        gridTexBytes.fill(0)
        gridTexBuffer.position(0)
        gridTexBuffer.put(gridTexBytes)
        gridTexBuffer.position(0)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES20.GL_LUMINANCE,
            16, 8, 0,
            GLES20.GL_LUMINANCE, GLES20.GL_UNSIGNED_BYTE, gridTexBuffer
        )
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
    }

    private fun syncGridLookupTexture(snap: PlanetRenderSnapshot) {
        if (gridTexId == 0) return
        if (syncedGridVersion == snap.completedGridVersion && syncedGridPlanetGenId == snap.planetGenerationId) return
        syncedGridVersion = snap.completedGridVersion
        syncedGridPlanetGenId = snap.planetGenerationId

        gridTexBytes.fill(0)
        val flags = snap.completedCellFlags
        val lonSectors = snap.planetSpec.lonSectors.coerceIn(1, 16)
        val latBands = snap.planetSpec.latBands.coerceIn(1, 8)
        for (lat in 0 until latBands) {
            for (lon in 0 until lonSectors) {
                val cellIdx = lat * lonSectors + lon
                if (cellIdx < flags.size && flags[cellIdx] != 0.toByte()) {
                    gridTexBytes[lat * 16 + lon] = 0xFF.toByte()
                }
            }
        }
        gridTexBuffer.position(0)
        gridTexBuffer.put(gridTexBytes)
        gridTexBuffer.position(0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, gridTexId)
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 1)
        GLES20.glTexSubImage2D(
            GLES20.GL_TEXTURE_2D, 0, 0, 0, 16, 8,
            GLES20.GL_LUMINANCE, GLES20.GL_UNSIGNED_BYTE, gridTexBuffer
        )
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportW = width.coerceAtLeast(1)
        viewportH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewportW, viewportH)
        val aspect = viewportW.toFloat() / viewportH.toFloat()
        // Ultra-close 0.03f near plane prevents any clipping during macro zoom onto the planet soil!
        Matrix.perspectiveM(projMatrix, 0, 42f, aspect, 0.03f, 60f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNanos = now
        renderTime = (renderTime + dt) % 6283.185f

        val snap = snapshot
        val rScale = snap.planetSpec.planetRadiusScale
        currentRadiusScale = rScale

        if (framedPlanetGenId != snap.planetGenerationId && snap.planetGenerationId > 0L) {
            framedPlanetGenId = snap.planetGenerationId
            synchronized(rotLock) {
                val defDist = defaultCameraDistForScale(rScale)
                cameraDistance = defDist
                targetCameraDistance = defDist
            }
        }

        syncDisplacedSphereVbo(snap)
        syncGridLookupTexture(snap)
        syncCarrotBatchVbo(snap)

        val camZ: Float
        synchronized(rotLock) {
            // Smooth 60fps interpolated zoom (eliminates steppy pinch feel)
            val zoomLerp = (1f - exp((-16f * dt).toDouble()).toFloat()).coerceIn(0f, 1f)
            cameraDistance += (targetCameraDistance - cameraDistance) * zoomLerp

            if (!userInteracting && (abs(angVelX) > 0.06f || abs(angVelY) > 0.06f)) {
                applyScreenRotationLocked(angVelX * dt, angVelY * dt)
                val damp = exp((-5.2f * dt).toDouble()).toFloat()
                angVelX *= damp
                angVelY *= damp
                if (abs(angVelX) < 0.06f) angVelX = 0f
                if (abs(angVelY) < 0.06f) angVelY = 0f
            }
            camZ = cameraDistance
            System.arraycopy(planetRotMatrix, 0, scratchRotCopy, 0, 16)
        }

        System.arraycopy(scratchRotCopy, 0, scratchScaledRot, 0, 16)
        Matrix.scaleM(scratchScaledRot, 0, rScale, rScale, rScale)

        Matrix.setLookAtM(viewMatrix, 0, 0f, 0f, camZ, 0f, 0f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // 1. Subtle Crisp Pinpoint Starfield (GPU VBO)
        drawStarfield(renderTime)

        // 2. Razor-Sharp Per-Pixel 3D Planet Sphere + 2D Tactical Spherical Grid (GPU VBO + 16x8 Grid Tex)
        drawPlanetSphere(snap, scratchScaledRot, renderTime)

        // 3. Single-Pass HD Illustrated 7-Type Soil-Planted 3D Carrot Billboards (soil-line burial + frosty chilled glaze!)
        drawCarrotBatch(scratchScaledRot, scratchRotCopy, rScale, renderTime)

        // 3b. Uprooted Flying Carrot Pop-Out Animations!
        if (snap.uprootedPops.isNotEmpty()) {
            drawUprootedCarrotPops(snap.uprootedPops, scratchScaledRot, scratchRotCopy, rScale, renderTime)
        }

        // 4. 3D Sci-Fi Harvester Bases (batched VBO binds)
        drawPlanetBases(snap, scratchScaledRot, renderTime)

        // 5. Autonomous 3D Swarm Rovers (batched VBO binds)
        drawSwarmRovers(snap, scratchScaledRot, renderTime)

        // 5b. Interactive Golden Supply Capsule / Meteor Event Beacon!
        snap.goldenMeteor?.let { meteor ->
            drawGoldenMeteor(meteor, scratchScaledRot, renderTime)
        }

        // 6. 3D Planetary Boss + 3 Orbiting Energy Shield Nodes
        snap.bossState?.takeIf { it.active && !it.defeated }?.let { boss ->
            drawPlanetaryBoss(boss, scratchScaledRot, renderTime)
        }

        // 7. 3D Harvest Sparks, Expanding Shockwave Rings & Crackling 3D Lightning Bolts!
        drawSparks(snap, scratchScaledRot)
        drawCarrotHpBars(snap, scratchScaledRot, rScale)
        if (snap.shockwaves.isNotEmpty()) {
            drawShockwaveRings(snap, scratchScaledRot)
        }
        if (snap.lightningArcs.isNotEmpty()) {
            drawLightningArcs(snap, scratchScaledRot, renderTime)
        }

        // 8. Active 1-Finger Orbital Harvest Laser Beam & Plasma Ring (uses equipped LaserSkin RGB + Fever/Magnet boost!)
        if (snap.touchBeamX != null && snap.touchBeamY != null && snap.touchBeamZ != null) {
            val bossMode = snap.bossState?.active == true
            val goldenBoost = snap.feverActive || snap.magnetActive
            val beamR = when {
                bossMode -> 1.00f
                goldenBoost -> (snap.laserR * 0.45f + 1.00f * 0.55f).coerceIn(0f, 1f)
                else -> snap.laserR
            }
            val beamG = when {
                bossMode -> 0.36f
                goldenBoost -> (snap.laserG * 0.45f + 0.84f * 0.55f).coerceIn(0f, 1f)
                else -> snap.laserG
            }
            val beamB = when {
                bossMode -> 0.48f
                goldenBoost -> (snap.laserB * 0.45f + 0.20f * 0.55f).coerceIn(0f, 1f)
                else -> snap.laserB
            }
            drawOrbitalBeamAndRing(
                nx = snap.touchBeamX,
                ny = snap.touchBeamY,
                nz = snap.touchBeamZ,
                radiusRad = snap.touchBeamRadiusRad,
                rotCopy = scratchScaledRot,
                r = beamR,
                g = beamG,
                b = beamB,
                time = renderTime,
                elevatedForBoss = bossMode
            )
        }

        // 8b. Iconic Biome Planetary Rings (Viridia Prime, Ametista-V, Satoshi Core, Nebula-VII, Hyperion-IX)
        drawBiomePlanetaryRing(snap.planetSpec, scratchScaledRot, renderTime)

        // 8c. Volumetric Outer Atmospheric Corona Halo (soft radiant glow wrapping the 3D globe!)
        drawAtmosphereHalo(snap, scratchScaledRot)

        // 9. Prestige 5 Unique 3D Unlock: Rotating Satoshi Orbital Ring
        if (snap.hasOrbitalSatoshiRing) {
            drawOrbitalSatoshiRing(snap, scratchScaledRot, renderTime)
        }
    }

    private fun applyScreenRotationLocked(rotXDeg: Float, rotYDeg: Float) {
        if (abs(rotXDeg) < 0.0001f && abs(rotYDeg) < 0.0001f) return
        Matrix.setIdentityM(scratchDelta, 0)
        if (abs(rotYDeg) > 0.0001f) Matrix.rotateM(scratchDelta, 0, rotYDeg, 0f, 1f, 0f)
        if (abs(rotXDeg) > 0.0001f) Matrix.rotateM(scratchDelta, 0, rotXDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(scratchRotTmp, 0, scratchDelta, 0, planetRotMatrix, 0)
        orthonormalize3x3(scratchRotTmp)
        System.arraycopy(scratchRotTmp, 0, planetRotMatrix, 0, 16)
    }

    private fun orthonormalize3x3(m: FloatArray) {
        var x0 = m[0]; var y0 = m[1]; var z0 = m[2]
        val l0 = sqrt(x0 * x0 + y0 * y0 + z0 * z0).coerceAtLeast(0.0001f)
        x0 /= l0; y0 /= l0; z0 /= l0
        m[0] = x0; m[1] = y0; m[2] = z0

        val dot01 = m[4] * x0 + m[5] * y0 + m[6] * z0
        var x1 = m[4] - dot01 * x0
        var y1 = m[5] - dot01 * y0
        var z1 = m[6] - dot01 * z0
        val l1 = sqrt(x1 * x1 + y1 * y1 + z1 * z1).coerceAtLeast(0.0001f)
        x1 /= l1; y1 /= l1; z1 /= l1
        m[4] = x1; m[5] = y1; m[6] = z1

        m[8] = y0 * z1 - z0 * y1
        m[9] = z0 * x1 - x0 * z1
        m[10] = x0 * y1 - y0 * x1
    }

    private fun syncDisplacedSphereVbo(snap: PlanetRenderSnapshot) {
        if (builtReliefPlanetId == snap.planetGenerationId && planetSphereVbo != 0) return
        builtReliefPlanetId = snap.planetGenerationId

        val spec = snap.planetSpec
        val stacks = 60
        val slices = 90
        val cols = slices + 1
        val grid = FloatArray((stacks + 1) * cols * 3)

        for (i in 0..stacks) {
            val phi = (PI * i / stacks).toFloat()
            val sp = sin(phi)
            val cp = cos(phi)
            for (j in 0..slices) {
                val th = (2.0 * PI * j / slices).toFloat()
                val nx = sp * cos(th)
                val ny = cp
                val nz = sp * sin(th)
                val r = PlanetTopography.surfaceRadius(nx, ny, nz, spec)
                val idx = (i * cols + j) * 3
                grid[idx] = nx * r
                grid[idx + 1] = ny * r
                grid[idx + 2] = nz * r
            }
        }

        val triFloats = stacks * slices * 6 * 3
        val flat = FloatArray(triFloats)
        var out = 0
        fun emit(r: Int, c: Int) {
            val src = (r * cols + c) * 3
            flat[out++] = grid[src]
            flat[out++] = grid[src + 1]
            flat[out++] = grid[src + 2]
        }
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                // CCW winding when viewed from outside sphere -> enables GL_BACK face culling (2x faster shading!)
                emit(i, j); emit(i + 1, j + 1); emit(i + 1, j)
                emit(i, j); emit(i, j + 1); emit(i + 1, j + 1)
            }
        }
        planetSphereVertCount = stacks * slices * 6
        val buf = ByteBuffer.allocateDirect(triFloats * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        buf.put(flat)
        buf.position(0)

        if (planetSphereVbo == 0) {
            planetSphereVbo = genVbo()
        }
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, planetSphereVbo)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, triFloats * 4, buf, GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    private fun packClusterVisualState(c: CarrotCluster): Int {
        if (!c.alive) return 0
        // 32 smooth extraction steps as HP drops from 100% -> 0% so carrots slide fluidly out of the soil!
        val hpBucket = (c.hpFraction * 32f).roundToInt().coerceIn(1, 32)
        val flashBit = if (c.hitFlash > 0.06f) 64 else 0
        val chilledBit = if (c.chilled) 128 else 0
        return hpBucket or flashBit or chilledBit
    }

    private fun syncCarrotBatchVbo(snap: PlanetRenderSnapshot) {
        val clusters = snap.clusters
        if (clusters.isEmpty()) {
            carrotVertCount = 0
            return
        }
        val strideFloats = VERTS_PER_CARROT * FLOATS_PER_CARROT_VERT
        // Normalize carrot size in true world-space across all planet radii (0.58 -> 1.78) so late worlds stay lush & crisp!
        val worldNorm = carrotWorldNorm(snap.planetSpec.planetRadiusScale)

        if (builtPlanetGenId != snap.planetGenerationId || cachedVisualState.size != clusters.size || carrotVbo == 0) {
            builtPlanetGenId = snap.planetGenerationId
            syncedClustersVersion = snap.clustersVersion
            val totalFloats = clusters.size * strideFloats
            val totalBytes = totalFloats * 4

            if (carrotDataArray.size < totalFloats) {
                carrotDataArray = FloatArray(totalFloats)
                carrotUploadBuf = ByteBuffer.allocateDirect(totalBytes)
                    .order(ByteOrder.nativeOrder())
                    .asFloatBuffer()
            }
            cachedVisualState = IntArray(clusters.size)
            val chunkCount = (clusters.size + VBO_CHUNK_CARROTS - 1) / VBO_CHUNK_CARROTS
            if (dirtyChunks.size < chunkCount) {
                dirtyChunks = BooleanArray(chunkCount)
            }
            for (i in clusters.indices) {
                val c = clusters[i]
                val st = packClusterVisualState(c)
                cachedVisualState[i] = st
                if (st != 0) writeCarrotBillboardQuad(carrotDataArray, i * strideFloats, c, worldNorm)
                else zeroClusterGeometry(carrotDataArray, i * strideFloats)
            }
            carrotVertCount = clusters.size * VERTS_PER_CARROT

            if (carrotVbo == 0) {
                carrotVbo = genVbo()
            }
            val buf = carrotUploadBuf ?: return
            buf.position(0)
            buf.put(carrotDataArray, 0, totalFloats)
            buf.position(0)

            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, carrotVbo)
            if (carrotVboCapacityBytes < totalBytes) {
                GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, totalBytes, buf, GLES20.GL_DYNAMIC_DRAW)
                carrotVboCapacityBytes = totalBytes
            } else {
                GLES20.glBufferSubData(GLES20.GL_ARRAY_BUFFER, 0, totalBytes, buf)
            }
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            synchronized(dirtyQueueLock) {
                dirtyQueueCount = 0
                dirtyQueueOverflow = false
            }
            return
        }

        var localDirtyCount: Int
        var doFullScan: Boolean
        synchronized(dirtyQueueLock) {
            doFullScan = dirtyQueueOverflow
            localDirtyCount = dirtyQueueCount
            if (!doFullScan && localDirtyCount > 0) {
                System.arraycopy(dirtyQueueBuf, 0, glDirtyScratch, 0, localDirtyCount)
            }
            dirtyQueueCount = 0
            dirtyQueueOverflow = false
        }

        if (!doFullScan && localDirtyCount == 0 && syncedClustersVersion == snap.clustersVersion) {
            return
        }
        val versionChangedWithoutQueue = !doFullScan && localDirtyCount == 0 && syncedClustersVersion != snap.clustersVersion
        if (versionChangedWithoutQueue) {
            doFullScan = true
        }
        syncedClustersVersion = snap.clustersVersion

        val chunkCount = (clusters.size + VBO_CHUNK_CARROTS - 1) / VBO_CHUNK_CARROTS
        if (dirtyChunks.size < chunkCount) {
            dirtyChunks = BooleanArray(chunkCount)
        }
        for (ch in 0 until chunkCount) dirtyChunks[ch] = false

        var anyDirty = false
        if (doFullScan) {
            for (i in clusters.indices) {
                val c = clusters[i]
                val st = packClusterVisualState(c)
                if (st != cachedVisualState[i]) {
                    cachedVisualState[i] = st
                    val offset = i * strideFloats
                    if (st != 0) writeCarrotBillboardQuad(carrotDataArray, offset, c, worldNorm)
                    else zeroClusterGeometry(carrotDataArray, offset)
                    dirtyChunks[i / VBO_CHUNK_CARROTS] = true
                    anyDirty = true
                }
            }
        } else {
            for (d in 0 until localDirtyCount) {
                val i = glDirtyScratch[d]
                if (i !in clusters.indices) continue
                val c = clusters[i]
                val st = packClusterVisualState(c)
                if (st != cachedVisualState[i]) {
                    cachedVisualState[i] = st
                    val offset = i * strideFloats
                    if (st != 0) writeCarrotBillboardQuad(carrotDataArray, offset, c, worldNorm)
                    else zeroClusterGeometry(carrotDataArray, offset)
                    dirtyChunks[i / VBO_CHUNK_CARROTS] = true
                    anyDirty = true
                }
            }
        }
        if (anyDirty) {
            val buf = carrotUploadBuf ?: return
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, carrotVbo)
            var ch = 0
            while (ch < chunkCount) {
                if (!dirtyChunks[ch]) {
                    ch++
                    continue
                }
                val runStartChunk = ch
                while (ch < chunkCount && dirtyChunks[ch]) {
                    ch++
                }
                val startCluster = runStartChunk * VBO_CHUNK_CARROTS
                val endCluster = minOf(ch * VBO_CHUNK_CARROTS, clusters.size)
                val startFloat = startCluster * strideFloats
                val countFloats = (endCluster - startCluster) * strideFloats
                buf.position(0)
                buf.put(carrotDataArray, startFloat, countFloats)
                buf.position(0)
                GLES20.glBufferSubData(GLES20.GL_ARRAY_BUFFER, startFloat * 4, countFloats * 4, buf)
            }
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        }
    }

    private fun zeroClusterGeometry(arr: FloatArray, offset: Int) {
        val end = offset + VERTS_PER_CARROT * FLOATS_PER_CARROT_VERT
        for (k in offset until end) arr[k] = 0f
    }

    /**
     * Emits a 6-vertex (2-triangle) camera-aligned 3D billboard quad embedded IN the planet soil:
     *  - Untouched (`pull = 0`): lower ~36% root sits beneath the ground line with an earthy socket shadow collar.
     *  - Under laser (`pull: 0 -> 1` & `hit`): wiggles rapidly, stretches elastically, and slides UP out of the soil!
     *  - Chilled by a nearby Cryo Carrot (`chilled = true`): encoded in bit +2 of `flash` for icy cyan glaze!
     */
    private fun writeCarrotBillboardQuad(
        arr: FloatArray,
        offset: Int,
        c: CarrotCluster,
        worldNorm: Float
    ) {
        val nx = c.nx; val ny = c.ny; val nz = c.nz
        val rootR = c.surfaceR - 0.001f * worldNorm
        val ax = nx * rootR
        val ay = ny * rootR
        val az = nz * rootR

        // Lush, compact shoulder-to-shoulder world-scale carrots embedded in the planet soil (identical crisp size across P#1..P#15+!)
        val spriteSize = 0.056f * c.scale * worldNorm
        val halfW = spriteSize * 0.49f
        val botY = -spriteSize * 0.44f
        val topY = spriteSize * 0.56f

        val uv = tierUvCache[c.tier.ordinal.coerceIn(0, tierUvCache.lastIndex)]
        // Mirror horizontally on half the carrots for organic, natural variety across continents
        val flipH = (c.id and 1) == 1
        val uL = if (flipH) uv[2] else uv[0]
        val uR = if (flipH) uv[0] else uv[2]
        val vTop = uv[1] // Bitmap top = green leaves / crown
        val vBot = uv[3] // Bitmap bottom = tapered root tip

        val glow = CarrotSpriteAtlas.glowStrengthForTier(c.tier)
        val flash = (if (c.hitFlash > 0.06f) 1f else 0f) + (if (c.chilled) 2f else 0f)
        val phase = c.yaw
        val pull = (1f - c.hpFraction).coerceIn(0f, 1f)

        var o = offset
        // Tri 1: BL -> BR -> TR
        o = putBillboardVert(arr, o, ax, ay, az, nx, ny, nz, -halfW, botY, uL, vBot, glow, flash, phase, pull)
        o = putBillboardVert(arr, o, ax, ay, az, nx, ny, nz, +halfW, botY, uR, vBot, glow, flash, phase, pull)
        o = putBillboardVert(arr, o, ax, ay, az, nx, ny, nz, +halfW, topY, uR, vTop, glow, flash, phase, pull)
        // Tri 2: BL -> TR -> TL
        o = putBillboardVert(arr, o, ax, ay, az, nx, ny, nz, -halfW, botY, uL, vBot, glow, flash, phase, pull)
        o = putBillboardVert(arr, o, ax, ay, az, nx, ny, nz, +halfW, topY, uR, vTop, glow, flash, phase, pull)
        putBillboardVert(arr, o, ax, ay, az, nx, ny, nz, -halfW, topY, uL, vTop, glow, flash, phase, pull)
    }

    private fun putBillboardVert(
        arr: FloatArray,
        offset: Int,
        ax: Float, ay: Float, az: Float,
        nx: Float, ny: Float, nz: Float,
        ox: Float, oy: Float, u: Float, v: Float,
        glow: Float, flash: Float, phase: Float, pull: Float
    ): Int {
        var o = offset
        arr[o++] = ax; arr[o++] = ay; arr[o++] = az
        arr[o++] = nx; arr[o++] = ny; arr[o++] = nz
        arr[o++] = ox; arr[o++] = oy; arr[o++] = u; arr[o++] = v
        arr[o++] = glow; arr[o++] = flash; arr[o++] = phase; arr[o++] = pull
        return o
    }

    private fun drawStarfield(time: Float) {
        if (starfieldVbo == 0) return
        GLES20.glUseProgram(batchProgram)
        GLES20.glDepthMask(false)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.rotateM(modelMatrix, 0, time * 0.12f, 0.1f, 1f, 0.05f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(bMvpHandle, 1, false, mvpMatrix, 0)

        val strideBytes = FLOATS_PER_UNLIT_VERT * 4
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, starfieldVbo)
        GLES20.glEnableVertexAttribArray(bPosHandle)
        GLES20.glVertexAttribPointer(bPosHandle, 3, GLES20.GL_FLOAT, false, strideBytes, 0)
        GLES20.glEnableVertexAttribArray(bColHandle)
        GLES20.glVertexAttribPointer(bColHandle, 4, GLES20.GL_FLOAT, false, strideBytes, 3 * 4)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, starfieldVertCount)

        GLES20.glDisableVertexAttribArray(bPosHandle)
        GLES20.glDisableVertexAttribArray(bColHandle)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glDepthMask(true)
    }

    private fun drawPlanetSphere(snap: PlanetRenderSnapshot, scaledRot: FloatArray, time: Float) {
        if (planetSphereVbo == 0 || planetSphereVertCount <= 0) return
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glUseProgram(planetProgram)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, scaledRot, 0)

        val spec = snap.planetSpec
        val lonSectors = spec.lonSectors.coerceAtLeast(1)
        val activeCell = snap.activeCellIndex.coerceAtLeast(0)
        val activeLat = (activeCell / lonSectors).coerceIn(0, spec.latBands - 1)
        val activeLon = (activeCell % lonSectors).coerceIn(0, lonSectors - 1)

        GLES20.glUniformMatrix4fv(pMvpHandle, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(pModelHandle, 1, false, scaledRot, 0)
        GLES20.glUniform3fv(pLandLowHandle, 1, spec.landLowColor, 0)
        GLES20.glUniform3fv(pLandHighHandle, 1, spec.landHighColor, 0)
        GLES20.glUniform3fv(pOceanDeepHandle, 1, spec.oceanDeepColor, 0)
        GLES20.glUniform3fv(pOceanShallowHandle, 1, spec.oceanShallowColor, 0)
        if (pVeinHandle >= 0) GLES20.glUniform3fv(pVeinHandle, 1, spec.veinColor, 0)
        GLES20.glUniform3fv(pAtmosHandle, 1, spec.atmosphereColor, 0)
        GLES20.glUniform1f(pOceanLevelHandle, spec.oceanLevel)
        GLES20.glUniform1f(pSeedHandle, spec.geologySeed)
        GLES20.glUniform1f(pTimeHandle, time)
        GLES20.glUniform1f(pSurgeHandle, if (snap.surgeActive) 1f else 0f)
        GLES20.glUniform1f(pBossHandle, if (snap.bossState?.active == true) 1f else 0f)
        GLES20.glUniform1f(pLonSectorsHandle, lonSectors.toFloat())
        GLES20.glUniform1f(pLatBandsHandle, spec.latBands.toFloat())
        GLES20.glUniform1f(pActiveLonHandle, activeLon.toFloat())
        GLES20.glUniform1f(pActiveLatHandle, activeLat.toFloat())
        if (pBiomeStyleHandle >= 0) GLES20.glUniform1f(pBiomeStyleHandle, (spec.musicThemeId % 9).toFloat())

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, gridTexId)
        GLES20.glUniform1i(pGridTexHandle, 0)

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, planetSphereVbo)
        GLES20.glEnableVertexAttribArray(pPosHandle)
        GLES20.glVertexAttribPointer(pPosHandle, 3, GLES20.GL_FLOAT, false, 3 * 4, 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, planetSphereVertCount)
        GLES20.glDisableVertexAttribArray(pPosHandle)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
    }

    /** Renders a soft volumetric outer atmospheric halo shell hugging the 3D planet rim (additive back-face pass). */
    private fun drawAtmosphereHalo(snap: PlanetRenderSnapshot, scaledRot: FloatArray) {
        if (atmosSphereVbo == 0 || atmosSphereVertCount <= 0 || atmosProgram == 0) return
        val spec = snap.planetSpec
        val ar: Float
        val ag: Float
        val ab: Float
        when {
            snap.bossState?.active == true -> {
                ar = 1.00f; ag = 0.30f; ab = 0.38f
            }
            snap.surgeActive -> {
                ar = (spec.atmosphereColor[0] * 0.45f + 1.00f * 0.55f).coerceIn(0f, 1f)
                ag = (spec.atmosphereColor[1] * 0.45f + 0.84f * 0.55f).coerceIn(0f, 1f)
                ab = (spec.atmosphereColor[2] * 0.45f + 0.24f * 0.55f).coerceIn(0f, 1f)
            }
            else -> {
                ar = spec.atmosphereColor[0]
                ag = spec.atmosphereColor[1]
                ab = spec.atmosphereColor[2]
            }
        }

        System.arraycopy(scaledRot, 0, modelMatrix, 0, 16)
        val atmoScale = spec.atmosphereScale
        Matrix.scaleM(modelMatrix, 0, atmoScale, atmoScale, atmoScale)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUseProgram(atmosProgram)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_FRONT)
        GLES20.glDepthMask(false)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)

        GLES20.glUniformMatrix4fv(aMvpHandle, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(aModelHandle, 1, false, modelMatrix, 0)
        GLES20.glUniform3f(aColorHandle, ar, ag, ab)

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, atmosSphereVbo)
        GLES20.glEnableVertexAttribArray(aPosHandle)
        GLES20.glVertexAttribPointer(aPosHandle, 3, GLES20.GL_FLOAT, false, 3 * 4, 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, atmosSphereVertCount)
        GLES20.glDisableVertexAttribArray(aPosHandle)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)

        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(true)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
    }

    private fun drawCarrotBatch(scaledRot: FloatArray, pureRot: FloatArray, radiusScale: Float, time: Float) {
        if (carrotVbo == 0 || carrotVertCount <= 0 || carrotAtlasTexId == 0 || carrotSpriteProgram == 0) return
        if (cAnchorHandle < 0 || cNormalHandle < 0 || cCornerUvHandle < 0 || cMetaHandle < 0) return
        GLES20.glUseProgram(carrotSpriteProgram)
        Matrix.multiplyMM(tempMatrix, 0, viewMatrix, 0, scaledRot, 0)

        GLES20.glUniformMatrix4fv(cProjHandle, 1, false, projMatrix, 0)
        GLES20.glUniformMatrix4fv(cMvHandle, 1, false, tempMatrix, 0)
        GLES20.glUniformMatrix4fv(cModelRotHandle, 1, false, pureRot, 0)
        GLES20.glUniform1f(cTimeHandle, time % 628.3185f)
        GLES20.glUniform1f(cScaleHandle, radiusScale)
        if (cCarrotNormHandle >= 0) GLES20.glUniform1f(cCarrotNormHandle, carrotWorldNorm(radiusScale))

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, carrotAtlasTexId)
        GLES20.glUniform1i(cSpriteTexHandle, 0)

        val strideBytes = FLOATS_PER_CARROT_VERT * 4
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, carrotVbo)
        GLES20.glEnableVertexAttribArray(cAnchorHandle)
        GLES20.glVertexAttribPointer(cAnchorHandle, 3, GLES20.GL_FLOAT, false, strideBytes, 0)
        GLES20.glEnableVertexAttribArray(cNormalHandle)
        GLES20.glVertexAttribPointer(cNormalHandle, 3, GLES20.GL_FLOAT, false, strideBytes, 3 * 4)
        GLES20.glEnableVertexAttribArray(cCornerUvHandle)
        GLES20.glVertexAttribPointer(cCornerUvHandle, 4, GLES20.GL_FLOAT, false, strideBytes, 6 * 4)
        GLES20.glEnableVertexAttribArray(cMetaHandle)
        GLES20.glVertexAttribPointer(cMetaHandle, 4, GLES20.GL_FLOAT, false, strideBytes, 10 * 4)

        // Single ultra-fast depth-written pass (cuts GPU fillrate & vertex work in HALF vs 2-pass!)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glDepthMask(true)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, carrotVertCount)

        // Restore default alpha blending
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        GLES20.glDisableVertexAttribArray(cAnchorHandle)
        GLES20.glDisableVertexAttribArray(cNormalHandle)
        GLES20.glDisableVertexAttribArray(cCornerUvHandle)
        GLES20.glDisableVertexAttribArray(cMetaHandle)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
    }

    /**
     * Renders freshly uprooted illustrated carrots launching radially skyward out of the soil with a juicy pop & spin!
     */
    private fun drawUprootedCarrotPops(
        pops: List<UprootedCarrotPop>,
        scaledRot: FloatArray,
        pureRot: FloatArray,
        radiusScale: Float,
        time: Float
    ) {
        if (carrotAtlasTexId == 0 || carrotSpriteProgram == 0) return
        val count = minOf(pops.size, MAX_UPROOTED_POPS)
        if (count <= 0) return

        val worldNorm = carrotWorldNorm(radiusScale)
        var o = 0
        for (i in 0 until count) {
            val p = pops[i]
            val progress = (1f - p.life).coerceIn(0f, 1f)
            // Fluid cubic ease-out launch skyward out of the soil + elastic pop bounce + smooth taper
            val inv = 1f - progress
            val easeOut = 1f - inv * inv * inv
            val arcLift = (0.022f + easeOut * 0.135f * snapshot.planetSpec.anomaly.popArcMult) * worldNorm
            val r = p.surfaceR + arcLift
            val ax = p.nx * r
            val ay = p.ny * r
            val az = p.nz * r

            val popScale = if (progress < 0.22f) {
                1.0f + (progress / 0.22f) * 0.36f
            } else {
                val tail = ((progress - 0.22f) / 0.78f).coerceIn(0f, 1f)
                (1.36f * (1f - tail * tail * 0.86f)).coerceAtLeast(0.14f)
            }
            val spriteSize = 0.054f * p.scale * popScale * worldNorm
            val halfW = spriteSize * 0.49f
            val botY = -spriteSize * 0.44f
            val topY = spriteSize * 0.56f

            val uv = tierUvCache[p.tier.ordinal.coerceIn(0, tierUvCache.lastIndex)]
            val uL = uv[0]; val uR = uv[2]; val vTop = uv[1]; val vBot = uv[3]
            val glow = (CarrotSpriteAtlas.glowStrengthForTier(p.tier) + 0.35f).coerceAtMost(1.25f)
            // pull = 2.0 + progress signals Uprooted Pop mode in vertex/fragment shaders (zero soil clipping + 2D spin!)
            val pullMeta = 2.0f + progress
            val flash = if (progress < 0.22f) 1f else 0f

            o = putBillboardVert(popDataArray, o, ax, ay, az, p.nx, p.ny, p.nz, -halfW, botY, uL, vBot, glow, flash, p.spinSeed, pullMeta)
            o = putBillboardVert(popDataArray, o, ax, ay, az, p.nx, p.ny, p.nz, +halfW, botY, uR, vBot, glow, flash, p.spinSeed, pullMeta)
            o = putBillboardVert(popDataArray, o, ax, ay, az, p.nx, p.ny, p.nz, +halfW, topY, uR, vTop, glow, flash, p.spinSeed, pullMeta)
            o = putBillboardVert(popDataArray, o, ax, ay, az, p.nx, p.ny, p.nz, -halfW, botY, uL, vBot, glow, flash, p.spinSeed, pullMeta)
            o = putBillboardVert(popDataArray, o, ax, ay, az, p.nx, p.ny, p.nz, +halfW, topY, uR, vTop, glow, flash, p.spinSeed, pullMeta)
            o = putBillboardVert(popDataArray, o, ax, ay, az, p.nx, p.ny, p.nz, -halfW, topY, uL, vTop, glow, flash, p.spinSeed, pullMeta)
        }

        if (popVbo == 0) {
            popVbo = genVbo()
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, popVbo)
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, popDataArray.size * 4, null, GLES20.GL_DYNAMIC_DRAW)
        } else {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, popVbo)
        }
        popUploadBuf.position(0)
        popUploadBuf.put(popDataArray, 0, o)
        popUploadBuf.position(0)
        GLES20.glBufferSubData(GLES20.GL_ARRAY_BUFFER, 0, o * 4, popUploadBuf)

        GLES20.glUseProgram(carrotSpriteProgram)
        Matrix.multiplyMM(tempMatrix, 0, viewMatrix, 0, scaledRot, 0)
        GLES20.glUniformMatrix4fv(cProjHandle, 1, false, projMatrix, 0)
        GLES20.glUniformMatrix4fv(cMvHandle, 1, false, tempMatrix, 0)
        GLES20.glUniformMatrix4fv(cModelRotHandle, 1, false, pureRot, 0)
        GLES20.glUniform1f(cTimeHandle, time % 628.3185f)
        GLES20.glUniform1f(cScaleHandle, radiusScale)
        if (cCarrotNormHandle >= 0) GLES20.glUniform1f(cCarrotNormHandle, worldNorm)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, carrotAtlasTexId)
        GLES20.glUniform1i(cSpriteTexHandle, 0)

        val strideBytes = FLOATS_PER_CARROT_VERT * 4
        GLES20.glEnableVertexAttribArray(cAnchorHandle)
        GLES20.glVertexAttribPointer(cAnchorHandle, 3, GLES20.GL_FLOAT, false, strideBytes, 0)
        GLES20.glEnableVertexAttribArray(cNormalHandle)
        GLES20.glVertexAttribPointer(cNormalHandle, 3, GLES20.GL_FLOAT, false, strideBytes, 3 * 4)
        GLES20.glEnableVertexAttribArray(cCornerUvHandle)
        GLES20.glVertexAttribPointer(cCornerUvHandle, 4, GLES20.GL_FLOAT, false, strideBytes, 6 * 4)
        GLES20.glEnableVertexAttribArray(cMetaHandle)
        GLES20.glVertexAttribPointer(cMetaHandle, 4, GLES20.GL_FLOAT, false, strideBytes, 10 * 4)

        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glDepthMask(true)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count * VERTS_PER_CARROT)

        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDisableVertexAttribArray(cAnchorHandle)
        GLES20.glDisableVertexAttribArray(cNormalHandle)
        GLES20.glDisableVertexAttribArray(cCornerUvHandle)
        GLES20.glDisableVertexAttribArray(cMetaHandle)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
    }

    /** Renders the gleaming 3D Golden Capsule / Meteor Event beacon on the planet surface! */
    private fun drawGoldenMeteor(meteor: GoldenMeteorNode, scaledRot: FloatArray, time: Float) {
        GLES20.glUseProgram(solidProgram)
        val bob = 0.015f * sin(time * 5.2f)
        val hoverR = meteor.surfaceR + 0.072f + bob
        val flash = meteor.hitFlash > 0.06f

        // Rotating 24k gold crystal capsule
        buildSurfaceTransform(scratchLocal, meteor.nx, meteor.ny, meteor.nz, hoverR, 0.064f, 0.094f, 0.064f)
        Matrix.setIdentityM(scratchSpin, 0)
        Matrix.rotateM(scratchSpin, 0, time * 115f, 0f, 1f, 0f)
        Matrix.multiplyMM(scratchCombined, 0, scratchLocal, 0, scratchSpin, 0)
        Matrix.multiplyMM(modelMatrix, 0, scaledRot, 0, scratchCombined, 0)
        drawSolidVbo(
            octahedronVbo, octahedronVertCount, modelMatrix,
            if (flash) 1.0f else 1.0f,
            if (flash) 1.0f else 0.84f,
            if (flash) 0.92f else 0.18f,
            1f,
            if (flash) 1f else 0f
        )

        // Pulsing golden landing ring + tall radar beacon ray so players spot it easily as they spin the globe
        GLES20.glDepthMask(false)
        val pulse = 0.11f + 0.025f * sin(time * 7.5f)
        buildSurfaceTransform(scratchLocal, meteor.nx, meteor.ny, meteor.nz, meteor.surfaceR + 0.014f, pulse, 1f, pulse)
        Matrix.multiplyMM(modelMatrix, 0, scaledRot, 0, scratchLocal, 0)
        drawSolidVbo(ringVbo, ringVertCount, modelMatrix, 1.0f, 0.88f, 0.25f, 0.90f, 1f)

        buildSurfaceTransform(scratchLocal, meteor.nx, meteor.ny, meteor.nz, meteor.surfaceR + 0.22f, 0.008f, 0.32f, 0.008f)
        Matrix.multiplyMM(modelMatrix, 0, scaledRot, 0, scratchLocal, 0)
        drawSolidVbo(unitCubeVbo, unitCubeVertCount, modelMatrix, 1.0f, 0.90f, 0.30f, 0.42f, 1f)
        GLES20.glDepthMask(true)
    }

    private fun drawPlanetBases(snap: PlanetRenderSnapshot, scaledRot: FloatArray, time: Float) {
        val bases = snap.bases
        if (bases.isEmpty()) return
        GLES20.glUseProgram(solidProgram)

        // Pass A: armored titanium base pads + central comms spire (1 VBO bind total!)
        if (bindSolidVbo(unitCubeVbo)) {
            for (i in bases.indices) {
                val base = bases[i]
                val r = base.surfaceR + 0.008f
                buildSurfaceTransform(scratchLocal, base.nx, base.ny, base.nz, r, 0.048f, 0.018f, 0.048f)
                Matrix.multiplyMM(modelMatrix, 0, scaledRot, 0, scratchLocal, 0)
                drawBoundSolid(unitCubeVertCount, modelMatrix, 0.30f, 0.38f, 0.50f, 1f, 0f)

                buildSurfaceTransform(scratchLocal, base.nx, base.ny, base.nz, r + 0.022f, 0.014f, 0.028f, 0.014f)
                Matrix.multiplyMM(modelMatrix, 0, scaledRot, 0, scratchLocal, 0)
                drawBoundSolid(unitCubeVertCount, modelMatrix, 0.72f, 0.84f, 0.96f, 1f, 0f)
            }
            unbindSolidVbo()
        }

        // Pass B: luminous emerald-cyan reactor crystal dome (unlit beacon, 1 VBO bind!)
        if (bindSolidVbo(octahedronVbo)) {
            val bob = 0.004f * sin(time * 4.5f)
            for (i in bases.indices) {
                val base = bases[i]
                val r = base.surfaceR + 0.044f + bob
                buildSurfaceTransform(scratchLocal, base.nx, base.ny, base.nz, r, 0.020f, 0.026f, 0.020f)
                Matrix.multiplyMM(modelMatrix, 0, scaledRot, 0, scratchLocal, 0)
                drawBoundSolid(octahedronVertCount, modelMatrix, 0.18f, 0.96f, 0.70f, 1f, 1f)
            }
            unbindSolidVbo()
        }

        // Pass C: pulsing holographic outpost perimeter rings (1 VBO bind!)
        if (bindSolidVbo(ringVbo)) {
            GLES20.glDepthMask(false)
            val ringScale = 0.056f + 0.005f * sin(time * 3.8f)
            for (i in bases.indices) {
                val base = bases[i]
                buildSurfaceTransform(scratchLocal, base.nx, base.ny, base.nz, base.surfaceR + 0.006f, ringScale, 1f, ringScale)
                Matrix.multiplyMM(modelMatrix, 0, scaledRot, 0, scratchLocal, 0)
                drawBoundSolid(ringVertCount, modelMatrix, 0.22f, 0.95f, 0.78f, 0.78f, 1f)
            }
            GLES20.glDepthMask(true)
            unbindSolidVbo()
        }
    }

    private fun drawSwarmRovers(snap: PlanetRenderSnapshot, scaledRot: FloatArray, time: Float) {
        val rovers = snap.rovers
        if (rovers.isEmpty()) return
        GLES20.glUseProgram(solidProgram)
        val overclock = snap.overclockActive

        // Pass A: distinct chassis / wings per RoverClass (1 VBO bind for all 64 visible units!)
        if (bindSolidVbo(unitCubeVbo)) {
            for (i in rovers.indices) {
                val rover = rovers[i]
                val harvesting = rover.harvestFlash > 0.05f
                when (rover.roverClass) {
                    RoverClass.SCOUT -> {
                        val lift = rover.surfaceR + (if (harvesting) 0.017f else 0.014f)
                        val sz = if (harvesting) 0.022f else 0.019f
                        buildSurfaceTransform(scratchLocal, rover.nx, rover.ny, rover.nz, lift, sz, sz * 0.56f, sz)
                        Matrix.multiplyMM(modelMatrix, 0, scaledRot, 0, scratchLocal, 0)
                        drawBoundSolid(unitCubeVertCount, modelMatrix, 0.88f, 0.95f, 1.0f, 1f, 0f)
                    }
                    RoverClass.DRILLER -> {
                        // Heavy armored basalt-amber mining rig!
                        val lift = rover.surfaceR + (if (harvesting) 0.020f else 0.017f)
                        val sz = if (harvesting) 0.028f else 0.025f
                        buildSurfaceTransform(scratchLocal, rover.nx, rover.ny, rover.nz, lift, sz, sz * 0.62f, sz)
                        Matrix.multiplyMM(modelMatrix, 0, scaledRot, 0, scratchLocal, 0)
                        drawBoundSolid(unitCubeVertCount, modelMatrix, 0.28f, 0.24f, 0.22f, 1f, 0f)
                    }
                    RoverClass.AERIAL_DRONE -> {
                        // High-altitude hovering wing drone gliding over terrain & oceans!
                        val bob = 0.008f * sin(time * 7.2f + rover.id * 1.1f)
                        val lift = rover.surfaceR + 0.072f + bob
                        buildSurfaceTransform(scratchLocal, rover.nx, rover.ny, rover.nz, lift, 0.036f, 0.007f, 0.016f)
                        Matrix.multiplyMM(modelMatrix, 0, scaledRot, 0, scratchLocal, 0)
                        drawBoundSolid(unitCubeVertCount, modelMatrix, 0.22f, 0.82f, 0.98f, 1f, if (overclock) 1f else 0f)
                    }
                }
            }
            unbindSolidVbo()
        }

        // Pass A2: Golden heavy mining drill pyramids on DRILLER rovers (1 VBO bind!)
        if (bindSolidVbo(unitPyramidVbo)) {
            for (i in rovers.indices) {
                val rover = rovers[i]
                if (rover.roverClass != RoverClass.DRILLER) continue
                val harvesting = rover.harvestFlash > 0.05f
                val lift = rover.surfaceR + (if (harvesting) 0.036f else 0.032f)
                val sz = if (harvesting) 0.023f else 0.019f
                buildSurfaceTransform(scratchLocal, rover.nx, rover.ny, rover.nz, lift, sz, sz * 1.55f, sz)
                Matrix.multiplyMM(modelMatrix, 0, scaledRot, 0, scratchLocal, 0)
                if (overclock || harvesting) {
                    drawBoundSolid(unitPyramidVertCount, modelMatrix, 1.0f, 0.72f, 0.14f, 1f, 1f)
                } else {
                    drawBoundSolid(unitPyramidVertCount, modelMatrix, 0.96f, 0.54f, 0.16f, 1f, 0f)
                }
            }
            unbindSolidVbo()
        }

        // Pass B: unmistakable unlit glowing turret/core beacons for SCOUT & AERIAL_DRONE (1 VBO bind!)
        if (bindSolidVbo(octahedronVbo)) {
            for (i in rovers.indices) {
                val rover = rovers[i]
                if (rover.roverClass == RoverClass.DRILLER) continue
                val harvesting = rover.harvestFlash > 0.05f
                if (rover.roverClass == RoverClass.AERIAL_DRONE) {
                    val bob = 0.008f * sin(time * 7.2f + rover.id * 1.1f)
                    val lift = rover.surfaceR + 0.074f + bob
                    val sz = if (harvesting || overclock) 0.018f else 0.015f
                    buildSurfaceTransform(scratchLocal, rover.nx, rover.ny, rover.nz, lift, sz, sz * 1.15f, sz)
                    Matrix.multiplyMM(modelMatrix, 0, scaledRot, 0, scratchLocal, 0)
                    if (harvesting || overclock) {
                        drawBoundSolid(octahedronVertCount, modelMatrix, 0.96f, 0.44f, 1.0f, 1f, 1f)
                    } else {
                        drawBoundSolid(octahedronVertCount, modelMatrix, 0.24f, 0.94f, 1.0f, 1f, 1f)
                    }
                } else {
                    val lift = rover.surfaceR + (if (harvesting) 0.030f else 0.025f)
                    val sz = if (harvesting) 0.016f else 0.013f
                    buildSurfaceTransform(scratchLocal, rover.nx, rover.ny, rover.nz, lift, sz, sz * 1.25f, sz)
                    Matrix.multiplyMM(modelMatrix, 0, scaledRot, 0, scratchLocal, 0)
                    if (overclock) {
                        drawBoundSolid(octahedronVertCount, modelMatrix, 0.30f, 0.98f, 1.0f, 1f, 1f)
                    } else if (harvesting) {
                        drawBoundSolid(octahedronVertCount, modelMatrix, 1.0f, 0.88f, 0.20f, 1f, 1f)
                    } else {
                        drawBoundSolid(octahedronVertCount, modelMatrix, 0.18f, 0.98f, 0.72f, 1f, 1f)
                    }
                }
            }
            unbindSolidVbo()
        }

        // Pass C: active plasma harvest rings (+ permanent Overclock pulse aura on fleet!)
        if (bindSolidVbo(ringVbo)) {
            GLES20.glDepthMask(false)
            val pulse = 0.026f + 0.006f * sin(time * 14f)
            for (i in rovers.indices) {
                val rover = rovers[i]
                val harvesting = rover.harvestFlash > 0.05f
                if (!harvesting && !overclock) continue
                val ringScale = when (rover.roverClass) {
                    RoverClass.DRILLER -> pulse * 1.30f
                    RoverClass.AERIAL_DRONE -> pulse * 1.55f
                    RoverClass.SCOUT -> pulse
                }
                buildSurfaceTransform(scratchLocal, rover.nx, rover.ny, rover.nz, rover.surfaceR + 0.008f, ringScale, 1f, ringScale)
                Matrix.multiplyMM(modelMatrix, 0, scaledRot, 0, scratchLocal, 0)
                when {
                    overclock -> drawBoundSolid(ringVertCount, modelMatrix, 0.24f, 0.96f, 1.0f, 0.90f, 1f)
                    rover.roverClass == RoverClass.DRILLER -> drawBoundSolid(ringVertCount, modelMatrix, 1.0f, 0.56f, 0.14f, 0.90f, 1f)
                    rover.roverClass == RoverClass.AERIAL_DRONE -> drawBoundSolid(ringVertCount, modelMatrix, 0.76f, 0.42f, 1.0f, 0.88f, 1f)
                    else -> drawBoundSolid(ringVertCount, modelMatrix, 1.0f, 0.86f, 0.22f, 0.88f, 1f)
                }
            }
            GLES20.glDepthMask(true)
            unbindSolidVbo()
        }
    }

    private fun drawPlanetaryBoss(boss: ActiveBossState, scaledRot: FloatArray, time: Float) {
        GLES20.glUseProgram(solidProgram)

        val hoverR = 1.22f + 0.022f * sin(time * 3.5f)
        val flash = boss.hitFlash > 0.06f
        val cr = if (flash) 1.0f else boss.spec.coreColor[0]
        val cg = if (flash) 1.0f else boss.spec.coreColor[1]
        val cb = if (flash) 0.94f else boss.spec.coreColor[2]

        buildSurfaceTransform(scratchLocal, boss.coreNx, boss.coreNy, boss.coreNz, hoverR, 0.14f, 0.20f, 0.14f)
        Matrix.setIdentityM(scratchSpin, 0)
        Matrix.rotateM(scratchSpin, 0, time * 55f, 0f, 1f, 0f)
        Matrix.multiplyMM(scratchCombined, 0, scratchLocal, 0, scratchSpin, 0)
        Matrix.multiplyMM(modelMatrix, 0, scaledRot, 0, scratchCombined, 0)
        drawSolidVbo(octahedronVbo, octahedronVertCount, modelMatrix, cr, cg, cb, 1f, if (flash) 1f else 0f)

        GLES20.glDepthMask(false)
        buildSurfaceTransform(scratchLocal, boss.coreNx, boss.coreNy, boss.coreNz, hoverR, 0.24f, 1f, 0.24f)
        Matrix.setIdentityM(scratchSpin, 0)
        Matrix.rotateM(scratchSpin, 0, -time * 42f, 0f, 1f, 0f)
        Matrix.multiplyMM(scratchCombined, 0, scratchLocal, 0, scratchSpin, 0)
        Matrix.multiplyMM(modelMatrix, 0, scaledRot, 0, scratchCombined, 0)
        val ringR = if (boss.isShielded) boss.spec.shieldColor[0] else 1.0f
        val ringG = if (boss.isShielded) boss.spec.shieldColor[1] else 0.30f
        val ringB = if (boss.isShielded) boss.spec.shieldColor[2] else 0.36f
        drawSolidVbo(ringVbo, ringVertCount, modelMatrix, ringR, ringG, ringB, 0.85f, 1f)
        GLES20.glDepthMask(true)

        val shields = boss.shields
        for (i in shields.indices) {
            val sh = shields[i]
            if (!sh.alive) continue
            PlanetWorldGenerator.bossShieldNormalInto(scratchShieldVec, boss, sh)
            val snx = scratchShieldVec[0]
            val sny = scratchShieldVec[1]
            val snz = scratchShieldVec[2]
            val sScale = 0.058f + 0.022f * sh.hpFraction
            buildSurfaceTransform(scratchLocal, snx, sny, snz, 1.22f, sScale, sScale * 1.3f, sScale)
            Matrix.setIdentityM(scratchSpin, 0)
            Matrix.rotateM(scratchSpin, 0, time * 95f + sh.id * 45f, 0f, 1f, 0f)
            Matrix.multiplyMM(scratchCombined, 0, scratchLocal, 0, scratchSpin, 0)
            Matrix.multiplyMM(modelMatrix, 0, scaledRot, 0, scratchCombined, 0)
            drawSolidVbo(
                octahedronVbo,
                octahedronVertCount,
                modelMatrix,
                boss.spec.shieldColor[0],
                boss.spec.shieldColor[1],
                boss.spec.shieldColor[2],
                1f,
                1f
            )

            GLES20.glDepthMask(false)
            buildSurfaceTransform(scratchLocal, snx, sny, snz, 1.22f, 0.10f, 1f, 0.10f)
            Matrix.multiplyMM(modelMatrix, 0, scaledRot, 0, scratchLocal, 0)
            drawSolidVbo(ringVbo, ringVertCount, modelMatrix, 1f, 1f, 1f, 0.65f, 1f)
            GLES20.glDepthMask(true)
        }
    }

    /** Renders all active harvest sparks in ONE batched GPU draw call instead of 36 draw calls! */
    private fun drawSparks(snap: PlanetRenderSnapshot, scaledRot: FloatArray) {
        val sparks = snap.sparks
        val count = minOf(sparks.size, MAX_SPARKS)
        if (count <= 0) return

        // Camera right & up axes in object space (transposed upper-left 3x3 of scratchRotCopy)
        val rx = scratchRotCopy[0]; val ry = scratchRotCopy[4]; val rz = scratchRotCopy[8]
        val ux = scratchRotCopy[1]; val uy = scratchRotCopy[5]; val uz = scratchRotCopy[9]

        var o = 0
        for (i in 0 until count) {
            val sp = sparks[i]
            val sz = (0.014f * sp.life).coerceAtLeast(0.004f)
            val a = sp.life.coerceIn(0f, 1f)
            val r = sp.r; val g = sp.g; val b = sp.b
            val cx = sp.x; val cy = sp.y; val cz = sp.z

            val tx = cx + ux * sz; val ty = cy + uy * sz; val tz = cz + uz * sz
            val bx = cx - ux * sz; val by = cy - uy * sz; val bz = cz - uz * sz
            val lx = cx - rx * sz; val ly = cy - ry * sz; val lz = cz - rz * sz
            val rrx = cx + rx * sz; val rry = cy + ry * sz; val rrz = cz + rz * sz

            // Diamond quad (2 triangles = 6 verts)
            o = putUnlitVert(sparkDataArray, o, tx, ty, tz, r, g, b, a)
            o = putUnlitVert(sparkDataArray, o, lx, ly, lz, r, g, b, a)
            o = putUnlitVert(sparkDataArray, o, rrx, rry, rrz, r, g, b, a)
            o = putUnlitVert(sparkDataArray, o, bx, by, bz, r, g, b, a)
            o = putUnlitVert(sparkDataArray, o, rrx, rry, rrz, r, g, b, a)
            o = putUnlitVert(sparkDataArray, o, lx, ly, lz, r, g, b, a)
        }

        if (sparkVbo == 0) {
            sparkVbo = genVbo()
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, sparkVbo)
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, sparkDataArray.size * 4, null, GLES20.GL_DYNAMIC_DRAW)
        } else {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, sparkVbo)
        }
        sparkUploadBuf.position(0)
        sparkUploadBuf.put(sparkDataArray, 0, o)
        sparkUploadBuf.position(0)
        GLES20.glBufferSubData(GLES20.GL_ARRAY_BUFFER, 0, o * 4, sparkUploadBuf)

        GLES20.glUseProgram(batchProgram)
        GLES20.glDepthMask(false)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, scaledRot, 0)
        GLES20.glUniformMatrix4fv(bMvpHandle, 1, false, mvpMatrix, 0)

        val strideBytes = FLOATS_PER_UNLIT_VERT * 4
        GLES20.glEnableVertexAttribArray(bPosHandle)
        GLES20.glVertexAttribPointer(bPosHandle, 3, GLES20.GL_FLOAT, false, strideBytes, 0)
        GLES20.glEnableVertexAttribArray(bColHandle)
        GLES20.glVertexAttribPointer(bColHandle, 4, GLES20.GL_FLOAT, false, strideBytes, 3 * 4)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count * 6)

        GLES20.glDisableVertexAttribArray(bPosHandle)
        GLES20.glDisableVertexAttribArray(bColHandle)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(true)
    }

    // Tiny health bars floating above every carrot that has been damaged (one batched draw call).
    private var hpBarVbo = 0
    private val hpBarData = FloatArray(MAX_HP_BARS * 12 * FLOATS_PER_UNLIT_VERT)
    private val hpBarUploadBuf: FloatBuffer = ByteBuffer
        .allocateDirect(hpBarData.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()

    private fun drawCarrotHpBars(snap: PlanetRenderSnapshot, scaledRot: FloatArray, rScale: Float) {
        val clusters = snap.clusters
        if (clusters.isEmpty() || snap.bossState?.active == true) return
        val rx = scratchRotCopy[0]; val ry = scratchRotCopy[4]; val rz = scratchRotCopy[8]
        val ux = scratchRotCopy[1]; val uy = scratchRotCopy[5]; val uz = scratchRotCopy[9]
        val m2 = scratchRotCopy[2]; val m6 = scratchRotCopy[6]; val m10 = scratchRotCopy[10]
        val wn = carrotWorldNorm(rScale)

        var o = 0
        var bars = 0
        var i = 0
        val n = clusters.size
        while (i < n && bars < MAX_HP_BARS) {
            val c = clusters[i++]
            if (!c.alive || c.hp >= c.maxHp * 0.999f) continue
            if (m2 * c.nx + m6 * c.ny + m10 * c.nz < 0.14f) continue

            val size = 0.056f * c.scale * wn
            val rootR = c.surfaceR - 0.001f * wn
            val pull = (1f - c.hpFraction).coerceIn(0f, 1f)
            val lift = size * (0.58f + pull * 0.22f) + (0.012f + pull * 0.050f) * wn
            val cx = c.nx * rootR + ux * lift
            val cy = c.ny * rootR + uy * lift
            val cz = c.nz * rootR + uz * lift
            val halfW = size * 0.46f
            val halfH = 0.0055f * wn
            val frac = c.hpFraction.coerceIn(0f, 1f)

            // dark backing plate
            o = putBarQuad(o, cx, cy, cz, rx, ry, rz, ux, uy, uz, -halfW - halfH * 0.5f, halfW + halfH * 0.5f, halfH * 1.5f, 0.02f, 0.03f, 0.06f, 0.85f)
            // fill: green -> amber -> red
            val fr = if (frac > 0.5f) (1f - frac) * 2f else 1f
            val fg = if (frac > 0.5f) 1f else frac * 2f
            val right = -halfW + 2f * halfW * frac
            o = putBarQuad(o, cx, cy, cz, rx, ry, rz, ux, uy, uz, -halfW, right, halfH, fr.coerceIn(0.15f, 1f), (fg * 0.9f + 0.1f).coerceIn(0f, 1f), 0.15f, 1f)
            bars++
        }
        if (bars == 0) return

        if (hpBarVbo == 0) {
            hpBarVbo = genVbo()
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, hpBarVbo)
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, hpBarData.size * 4, null, GLES20.GL_DYNAMIC_DRAW)
        } else {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, hpBarVbo)
        }
        hpBarUploadBuf.position(0)
        hpBarUploadBuf.put(hpBarData, 0, o)
        hpBarUploadBuf.position(0)
        GLES20.glBufferSubData(GLES20.GL_ARRAY_BUFFER, 0, o * 4, hpBarUploadBuf)

        GLES20.glUseProgram(batchProgram)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthMask(false)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, scaledRot, 0)
        GLES20.glUniformMatrix4fv(bMvpHandle, 1, false, mvpMatrix, 0)
        val strideBytes = FLOATS_PER_UNLIT_VERT * 4
        GLES20.glEnableVertexAttribArray(bPosHandle)
        GLES20.glVertexAttribPointer(bPosHandle, 3, GLES20.GL_FLOAT, false, strideBytes, 0)
        GLES20.glEnableVertexAttribArray(bColHandle)
        GLES20.glVertexAttribPointer(bColHandle, 4, GLES20.GL_FLOAT, false, strideBytes, 3 * 4)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, bars * 12)
        GLES20.glDisableVertexAttribArray(bPosHandle)
        GLES20.glDisableVertexAttribArray(bColHandle)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glDepthMask(true)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    }

    private fun putBarQuad(
        start: Int,
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        ux: Float, uy: Float, uz: Float,
        xl: Float, xr: Float, h: Float,
        r: Float, g: Float, b: Float, a: Float
    ): Int {
        var o = start
        val d = hpBarData
        val blx = cx + rx * xl - ux * h; val bly = cy + ry * xl - uy * h; val blz = cz + rz * xl - uz * h
        val brx = cx + rx * xr - ux * h; val bry = cy + ry * xr - uy * h; val brz = cz + rz * xr - uz * h
        val tlx = cx + rx * xl + ux * h; val tly = cy + ry * xl + uy * h; val tlz = cz + rz * xl + uz * h
        val trx = cx + rx * xr + ux * h; val try_ = cy + ry * xr + uy * h; val trz = cz + rz * xr + uz * h
        o = putUnlitVert(d, o, blx, bly, blz, r, g, b, a)
        o = putUnlitVert(d, o, brx, bry, brz, r, g, b, a)
        o = putUnlitVert(d, o, trx, try_, trz, r, g, b, a)
        o = putUnlitVert(d, o, blx, bly, blz, r, g, b, a)
        o = putUnlitVert(d, o, trx, try_, trz, r, g, b, a)
        o = putUnlitVert(d, o, tlx, tly, tlz, r, g, b, a)
        return o
    }

    /** Renders expanding or imploding 3D concentric shockwave rings across the planet surface! */
    private fun drawShockwaveRings(snap: PlanetRenderSnapshot, scaledRot: FloatArray) {
        val waves = snap.shockwaves
        if (waves.isEmpty()) return
        GLES20.glUseProgram(solidProgram)
        GLES20.glDepthMask(false)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)

        if (bindSolidVbo(ringVbo)) {
            val count = minOf(waves.size, MAX_SHOCKWAVES)
            for (i in 0 until count) {
                val w = waves[i]
                val life = w.life.coerceIn(0f, 1f)
                val prog = 1f - life
                val eased = if (w.inward) {
                    (1f - prog * prog).coerceIn(0.06f, 1f)
                } else {
                    (1f - (1f - prog) * (1f - prog)).coerceIn(0.06f, 1f)
                }
                val outerRad = (w.maxRadius * eased).coerceAtLeast(0.025f)
                val innerRad = (outerRad * 0.72f).coerceAtLeast(0.018f)
                val lift = w.surfaceR + 0.016f
                val alpha = (life * life * 0.92f).coerceIn(0f, 0.95f)

                // Primary outer colored blast ring
                buildSurfaceTransform(scratchLocal, w.nx, w.ny, w.nz, lift, outerRad, 1f, outerRad)
                Matrix.multiplyMM(modelMatrix, 0, scaledRot, 0, scratchLocal, 0)
                drawBoundSolid(ringVertCount, modelMatrix, w.r, w.g, w.b, alpha, 1f)

                // Secondary inner hot-white core pulse ring
                buildSurfaceTransform(scratchLocal, w.nx, w.ny, w.nz, lift + 0.004f, innerRad, 1f, innerRad)
                Matrix.multiplyMM(modelMatrix, 0, scaledRot, 0, scratchLocal, 0)
                drawBoundSolid(
                    ringVertCount,
                    modelMatrix,
                    (w.r * 0.45f + 0.55f).coerceIn(0f, 1f),
                    (w.g * 0.45f + 0.55f).coerceIn(0f, 1f),
                    (w.b * 0.45f + 0.55f).coerceIn(0f, 1f),
                    (alpha * 0.72f).coerceIn(0f, 0.85f),
                    1f
                )
            }
            unbindSolidVbo()
        }

        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(true)
    }

    /** Renders all active 3D jagged chain-lightning bolts in ONE additive batched GPU draw call! */
    private fun drawLightningArcs(snap: PlanetRenderSnapshot, scaledRot: FloatArray, time: Float) {
        val arcs = snap.lightningArcs
        val count = minOf(arcs.size, MAX_LIGHTNING_ARCS)
        if (count <= 0) return

        // Camera forward direction in planet object space (row 2 of scratchRotCopy)
        val camX = scratchRotCopy[2]
        val camY = scratchRotCopy[6]
        val camZ = scratchRotCopy[10]
        val wNorm = carrotWorldNorm(snap.planetSpec.planetRadiusScale)

        var o = 0
        var totalVerts = 0

        for (i in 0 until count) {
            val arc = arcs[i]
            val life = arc.life.coerceIn(0f, 1f)
            if (life <= 0.02f) continue

            // Build orthonormal tangent basis orthogonal to the chord to displace midpoints jaggedly
            val dx = arc.bx - arc.ax
            val dy = arc.by - arc.ay
            val dz = arc.bz - arc.az
            val chordLen = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.001f)
            val midNx = (arc.ax + arc.bx) * 0.5f
            val midNy = (arc.ay + arc.by) * 0.5f
            val midNz = (arc.az + arc.bz) * 0.5f
            // Perpendicular sideways vector on planet tangent plane: midN x chordDir
            var sx = midNy * dz - midNz * dy
            var sy = midNz * dx - midNx * dz
            var sz = midNx * dy - midNy * dx
            val sLen = sqrt(sx * sx + sy * sy + sz * sz).coerceAtLeast(0.0001f)
            sx /= sLen; sy /= sLen; sz /= sLen

            // High-frequency crackle flickers smoothly every ~30ms for live electric voltage look!
            val flickerStep = kotlin.math.floor(time * 32f)
            val jitterAmp = (0.042f * wNorm).coerceAtMost(chordLen * 0.24f)
            val archLift = (0.055f * wNorm).coerceAtLeast(0.024f)

            for (s in 0..SEGMENTS_PER_ARC) {
                val t = s.toFloat() / SEGMENTS_PER_ARC.toFloat()
                var px = arc.ax + dx * t
                var py = arc.ay + dy * t
                var pz = arc.az + dz * t
                val pLen = sqrt(px * px + py * py + pz * pz).coerceAtLeast(0.0001f)
                px /= pLen; py /= pLen; pz /= pLen

                val env = sin(t * PI.toFloat())
                val baseR = arc.ar + (arc.br - arc.ar) * t + 0.020f * wNorm + env * archLift
                val sideJit = if (s == 0 || s == SEGMENTS_PER_ARC) 0f else {
                    sin(flickerStep * 3.7f + arc.seed * 13.1f + s * 6.9f) * jitterAmp * env
                }
                val radJit = if (s == 0 || s == SEGMENTS_PER_ARC) 0f else {
                    cos(flickerStep * 4.3f + arc.seed * 9.7f + s * 5.1f) * (jitterAmp * 0.45f) * env
                }
                val finalR = baseR + radJit
                boltPtsX[s] = px * finalR + sx * sideJit
                boltPtsY[s] = py * finalR + sy * sideJit
                boltPtsZ[s] = pz * finalR + sz * sideJit
            }

            val outerHalfW = (0.0155f * wNorm * (0.45f + 0.55f * life)).coerceAtLeast(0.0045f)
            val innerHalfW = outerHalfW * 0.42f
            val outerA = (life * 0.88f).coerceIn(0f, 0.95f)
            val coreA = (life * 1.0f).coerceIn(0f, 1.0f)

            for (s in 0 until SEGMENTS_PER_ARC) {
                val ax = boltPtsX[s]; val ay = boltPtsY[s]; val az = boltPtsZ[s]
                val bx = boltPtsX[s + 1]; val by = boltPtsY[s + 1]; val bz = boltPtsZ[s + 1]
                val segX = bx - ax; val segY = by - ay; val segZ = bz - az
                // Ribbon width vector perpendicular to segment and camera view ray
                var wx = segY * camZ - segZ * camY
                var wy = segZ * camX - segX * camZ
                var wz = segX * camY - segY * camX
                val wLen = sqrt(wx * wx + wy * wy + wz * wz).coerceAtLeast(0.0001f)
                wx /= wLen; wy /= wLen; wz /= wLen

                // Pass A: Colored electric outer glow ribbon
                val ox = wx * outerHalfW; val oy = wy * outerHalfW; val oz = wz * outerHalfW
                o = putUnlitVert(lightningDataArray, o, ax - ox, ay - oy, az - oz, arc.r, arc.g, arc.b, outerA)
                o = putUnlitVert(lightningDataArray, o, ax + ox, ay + oy, az + oz, arc.r, arc.g, arc.b, outerA)
                o = putUnlitVert(lightningDataArray, o, bx + ox, by + oy, bz + oz, arc.r, arc.g, arc.b, outerA)
                o = putUnlitVert(lightningDataArray, o, ax - ox, ay - oy, az - oz, arc.r, arc.g, arc.b, outerA)
                o = putUnlitVert(lightningDataArray, o, bx + ox, by + oy, bz + oz, arc.r, arc.g, arc.b, outerA)
                o = putUnlitVert(lightningDataArray, o, bx - ox, by - oy, bz - oz, arc.r, arc.g, arc.b, outerA)

                // Pass B: White-hot electric core ribbon
                val ix = wx * innerHalfW; val iy = wy * innerHalfW; val iz = wz * innerHalfW
                o = putUnlitVert(lightningDataArray, o, ax - ix, ay - iy, az - iz, 1f, 1f, 0.96f, coreA)
                o = putUnlitVert(lightningDataArray, o, ax + ix, ay + iy, az + iz, 1f, 1f, 0.96f, coreA)
                o = putUnlitVert(lightningDataArray, o, bx + ix, by + iy, bz + iz, 1f, 1f, 0.96f, coreA)
                o = putUnlitVert(lightningDataArray, o, ax - ix, ay - iy, az - iz, 1f, 1f, 0.96f, coreA)
                o = putUnlitVert(lightningDataArray, o, bx + ix, by + iy, bz + iz, 1f, 1f, 0.96f, coreA)
                o = putUnlitVert(lightningDataArray, o, bx - ix, by - iy, bz - iz, 1f, 1f, 0.96f, coreA)
                totalVerts += 12
            }
        }

        if (totalVerts <= 0) return
        if (lightningVbo == 0) {
            lightningVbo = genVbo()
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, lightningVbo)
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, lightningDataArray.size * 4, null, GLES20.GL_DYNAMIC_DRAW)
        } else {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, lightningVbo)
        }
        lightningUploadBuf.position(0)
        lightningUploadBuf.put(lightningDataArray, 0, o)
        lightningUploadBuf.position(0)
        GLES20.glBufferSubData(GLES20.GL_ARRAY_BUFFER, 0, o * 4, lightningUploadBuf)

        GLES20.glUseProgram(batchProgram)
        GLES20.glDepthMask(false)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, scaledRot, 0)
        GLES20.glUniformMatrix4fv(bMvpHandle, 1, false, mvpMatrix, 0)

        val strideBytes = FLOATS_PER_UNLIT_VERT * 4
        GLES20.glEnableVertexAttribArray(bPosHandle)
        GLES20.glVertexAttribPointer(bPosHandle, 3, GLES20.GL_FLOAT, false, strideBytes, 0)
        GLES20.glEnableVertexAttribArray(bColHandle)
        GLES20.glVertexAttribPointer(bColHandle, 4, GLES20.GL_FLOAT, false, strideBytes, 3 * 4)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, totalVerts)

        GLES20.glDisableVertexAttribArray(bPosHandle)
        GLES20.glDisableVertexAttribArray(bColHandle)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(true)
    }

    private fun putUnlitVert(
        arr: FloatArray,
        offset: Int,
        x: Float, y: Float, z: Float,
        r: Float, g: Float, b: Float, a: Float
    ): Int {
        var o = offset
        arr[o++] = x; arr[o++] = y; arr[o++] = z
        arr[o++] = r; arr[o++] = g; arr[o++] = b; arr[o++] = a
        return o
    }

    private fun drawOrbitalBeamAndRing(
        nx: Float, ny: Float, nz: Float,
        radiusRad: Float,
        rotCopy: FloatArray,
        r: Float, g: Float, b: Float,
        time: Float,
        elevatedForBoss: Boolean = false
    ) {
        GLES20.glUseProgram(solidProgram)
        GLES20.glDepthMask(false)

        val pulse = 1f + 0.06f * sin(time * 14f)
        val clampedRad = radiusRad.coerceIn(0.045f, 0.50f)
        val ringRadius = sin(clampedRad) * pulse
        val surfBase = if (elevatedForBoss) 1.22f else 1.032f
        val ringLift = cos(clampedRad) * surfBase
        buildSurfaceTransform(scratchLocal, nx, ny, nz, ringLift, ringRadius, 1f, ringRadius)
        Matrix.multiplyMM(modelMatrix, 0, rotCopy, 0, scratchLocal, 0)
        drawSolidVbo(ringVbo, ringVertCount, modelMatrix, r, g, b, 0.88f, 1f)

        // Beam thickness starts razor-thin and visibly widens as the player upgrades Larghezza Raggio!
        val baseWidth = (0.0045f + (clampedRad - 0.052f).coerceAtLeast(0f) * 0.072f).coerceIn(0.0045f, 0.028f)
        val beamThickness = baseWidth + (baseWidth * 0.16f) * sin(time * 22f)
        buildSurfaceTransform(scratchLocal, nx, ny, nz, surfBase + 0.35f, beamThickness, 0.70f, beamThickness)
        Matrix.multiplyMM(modelMatrix, 0, rotCopy, 0, scratchLocal, 0)
        drawSolidVbo(unitCubeVbo, unitCubeVertCount, modelMatrix, r, g, b, 0.58f, 1f)

        GLES20.glDepthMask(true)
    }

    /**
     * Draws signature translucent dual-band planetary rings around iconic worlds
     * (Ametista-V, Satoshi Core, Nebula-VII, Hyperion-IX) using the pre-built ringVbo with zero extra allocations.
     */
    private fun drawBiomePlanetaryRing(spec: PlanetSpec, scaledRot: FloatArray, time: Float) {
        val ring = spec.ring ?: return
        val tiltDeg = ring.tiltDeg
        val tiltAxisZ = ring.tiltAxisZ
        val innerR = ring.innerR
        val outerR = ring.outerR
        val r1 = ring.colorA[0]; val g1 = ring.colorA[1]; val b1 = ring.colorA[2]
        val r2 = ring.colorB[0]; val g2 = ring.colorB[1]; val b2 = ring.colorB[2]

        GLES20.glUseProgram(solidProgram)
        GLES20.glDepthMask(false)
        if (bindSolidVbo(ringVbo)) {
            // Inner bright band
            Matrix.setIdentityM(scratchLocal, 0)
            Matrix.rotateM(scratchLocal, 0, tiltDeg, 1f, 0f, tiltAxisZ)
            Matrix.rotateM(scratchLocal, 0, time * 5.5f, 0f, 1f, 0f)
            Matrix.scaleM(scratchLocal, 0, innerR, 1f, innerR)
            Matrix.multiplyMM(modelMatrix, 0, scaledRot, 0, scratchLocal, 0)
            drawBoundSolid(ringVertCount, modelMatrix, r1, g1, b1, 0.36f, 1f)

            // Outer translucent companion band
            Matrix.setIdentityM(scratchLocal, 0)
            Matrix.rotateM(scratchLocal, 0, tiltDeg, 1f, 0f, tiltAxisZ)
            Matrix.rotateM(scratchLocal, 0, -time * 3.8f, 0f, 1f, 0f)
            Matrix.scaleM(scratchLocal, 0, outerR, 1f, outerR)
            Matrix.multiplyMM(modelMatrix, 0, scaledRot, 0, scratchLocal, 0)
            drawBoundSolid(ringVertCount, modelMatrix, r2, g2, b2, 0.24f, 1f)
            unbindSolidVbo()
        }
        GLES20.glDepthMask(true)
    }

    private fun drawOrbitalSatoshiRing(snap: PlanetRenderSnapshot, scaledRot: FloatArray, time: Float) {
        GLES20.glUseProgram(solidProgram)
        GLES20.glDepthMask(false)
        Matrix.setIdentityM(scratchLocal, 0)
        Matrix.rotateM(scratchLocal, 0, 26f, 1f, 0f, 0.35f)
        Matrix.rotateM(scratchLocal, 0, time * 18f, 0f, 1f, 0f)
        Matrix.scaleM(scratchLocal, 0, 1.34f, 1f, 1.34f)
        Matrix.multiplyMM(modelMatrix, 0, scaledRot, 0, scratchLocal, 0)
        drawSolidVbo(ringVbo, ringVertCount, modelMatrix, 1.0f, 0.84f, 0.24f, 0.82f, 1f)

        if (snap.orbitalBeamX != null && snap.orbitalBeamY != null && snap.orbitalBeamZ != null) {
            drawOrbitalBeamAndRing(
                nx = snap.orbitalBeamX,
                ny = snap.orbitalBeamY,
                nz = snap.orbitalBeamZ,
                radiusRad = 0.13f,
                rotCopy = scaledRot,
                r = 1.0f,
                g = 0.82f,
                b = 0.22f,
                time = time * 1.4f
            )
        }
        GLES20.glDepthMask(true)
    }

    private fun bindSolidVbo(vbo: Int): Boolean {
        if (vbo == 0) return false
        val strideBytes = 6 * 4
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        GLES20.glEnableVertexAttribArray(sPosHandle)
        GLES20.glVertexAttribPointer(sPosHandle, 3, GLES20.GL_FLOAT, false, strideBytes, 0)
        GLES20.glEnableVertexAttribArray(sNormHandle)
        GLES20.glVertexAttribPointer(sNormHandle, 3, GLES20.GL_FLOAT, false, strideBytes, 3 * 4)
        return true
    }

    private fun drawBoundSolid(
        vertCount: Int,
        model: FloatArray,
        r: Float, g: Float, b: Float, a: Float,
        mode: Float
    ) {
        if (vertCount <= 0) return
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(sMvpHandle, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(sModelHandle, 1, false, model, 0)
        GLES20.glUniform4f(sColorHandle, r, g, b, a)
        GLES20.glUniform1f(sModeHandle, mode)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertCount)
    }

    private fun unbindSolidVbo() {
        GLES20.glDisableVertexAttribArray(sPosHandle)
        GLES20.glDisableVertexAttribArray(sNormHandle)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    private fun drawSolidVbo(
        vbo: Int,
        vertCount: Int,
        model: FloatArray,
        r: Float, g: Float, b: Float, a: Float,
        mode: Float
    ) {
        if (vertCount <= 0 || !bindSolidVbo(vbo)) return
        drawBoundSolid(vertCount, model, r, g, b, a, mode)
        unbindSolidVbo()
    }

    private fun buildSurfaceTransform(
        out: FloatArray,
        nx: Float, ny: Float, nz: Float,
        radialDist: Float,
        sx: Float, sy: Float, sz: Float
    ) {
        val refX = if (abs(ny) < 0.9f) 0f else 1f
        val refY = if (abs(ny) < 0.9f) 1f else 0f
        var tx = refY * nz
        var ty = -refX * nz
        var tz = refX * ny - refY * nx
        val tl = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(0.0001f)
        tx /= tl; ty /= tl; tz /= tl
        val bx = ny * tz - nz * ty
        val by = nz * tx - nx * tz
        val bz = nx * ty - ny * tx

        out[0] = tx * sx; out[1] = ty * sx; out[2] = tz * sx; out[3] = 0f
        out[4] = nx * sy; out[5] = ny * sy; out[6] = nz * sy; out[7] = 0f
        out[8] = bx * sz; out[9] = by * sz; out[10] = bz * sz; out[11] = 0f
        out[12] = nx * radialDist; out[13] = ny * radialDist; out[14] = nz * radialDist; out[15] = 1f
    }

    private fun buildStaticMeshes() {
        val cube = ArrayList<Float>()
        fun quad(
            ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float,
            cx: Float, cy: Float, cz: Float, dx: Float, dy: Float, dz: Float,
            nx: Float, ny: Float, nz: Float
        ) {
            cube.addAll(listOf(ax, ay, az, nx, ny, nz, bx, by, bz, nx, ny, nz, cx, cy, cz, nx, ny, nz))
            cube.addAll(listOf(ax, ay, az, nx, ny, nz, cx, cy, cz, nx, ny, nz, dx, dy, dz, nx, ny, nz))
        }
        val h = 0.5f
        quad(-h, -h, h, h, -h, h, h, h, h, -h, h, h, 0f, 0f, 1f)
        quad(h, -h, -h, -h, -h, -h, -h, h, -h, h, h, -h, 0f, 0f, -1f)
        quad(-h, h, h, h, h, h, h, h, -h, -h, h, -h, 0f, 1f, 0f)
        quad(-h, -h, -h, h, -h, -h, h, -h, h, -h, -h, h, 0f, -1f, 0f)
        quad(h, -h, h, h, -h, -h, h, h, -h, h, h, h, 1f, 0f, 0f)
        quad(-h, -h, -h, -h, -h, h, -h, h, h, -h, h, -h, -1f, 0f, 0f)
        unitCubeVertCount = cube.size / 6
        unitCubeVbo = uploadStaticVbo(cube)

        val pyr = ArrayList<Float>()
        val pts = arrayOf(
            floatArrayOf(-h, -h, h), floatArrayOf(h, -h, h),
            floatArrayOf(h, -h, -h), floatArrayOf(-h, -h, -h)
        )
        for (i in 0 until 4) {
            val a = pts[i]; val b = pts[(i + 1) % 4]
            val nx = (a[0] + b[0]) * 0.5f; val nz = (a[2] + b[2]) * 0.5f
            pyr.addAll(listOf(a[0], a[1], a[2], nx, 0.5f, nz, b[0], b[1], b[2], nx, 0.5f, nz, 0f, h, 0f, nx, 0.5f, nz))
        }
        unitPyramidVertCount = pyr.size / 6
        unitPyramidVbo = uploadStaticVbo(pyr)

        val oct = ArrayList<Float>()
        val ringPts = arrayOf(
            floatArrayOf(0f, 0f, h), floatArrayOf(h, 0f, 0f),
            floatArrayOf(0f, 0f, -h), floatArrayOf(-h, 0f, 0f)
        )
        for (i in 0 until 4) {
            val a = ringPts[i]; val b = ringPts[(i + 1) % 4]
            val nx = (a[0] + b[0]) * 0.7f; val nz = (a[2] + b[2]) * 0.7f
            oct.addAll(listOf(a[0], a[1], a[2], nx, 0.6f, nz, b[0], b[1], b[2], nx, 0.6f, nz, 0f, h * 1.15f, 0f, nx, 0.6f, nz))
            oct.addAll(listOf(b[0], b[1], b[2], nx, -0.6f, nz, a[0], a[1], a[2], nx, -0.6f, nz, 0f, -h * 1.15f, 0f, nx, -0.6f, nz))
        }
        octahedronVertCount = oct.size / 6
        octahedronVbo = uploadStaticVbo(oct)

        val ring = ArrayList<Float>()
        val segs = 44
        for (i in 0 until segs) {
            val a0 = (2.0 * PI * i / segs).toFloat()
            val a1 = (2.0 * PI * (i + 1) / segs).toFloat()
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val ir = 0.91f; val or = 1.0f
            ring.addAll(listOf(c0 * ir, 0f, s0 * ir, 0f, 1f, 0f, c0 * or, 0f, s0 * or, 0f, 1f, 0f, c1 * or, 0f, s1 * or, 0f, 1f, 0f))
            ring.addAll(listOf(c0 * ir, 0f, s0 * ir, 0f, 1f, 0f, c1 * or, 0f, s1 * or, 0f, 1f, 0f, c1 * ir, 0f, s1 * ir, 0f, 1f, 0f))
        }
        ringVertCount = ring.size / 6
        ringVbo = uploadStaticVbo(ring)

        val stars = ArrayList<Float>(340 * 6 * FLOATS_PER_UNLIT_VERT)
        val rng = Random(2026)
        repeat(340) { idx ->
            val u = rng.nextFloat() * 2f - 1f
            val th = rng.nextFloat() * 6.28318f
            val rr = sqrt((1f - u * u).coerceAtLeast(0f))
            val dist = 16f + rng.nextFloat() * 14f
            val cx = cos(th) * rr * dist
            val cy = u * dist
            val cz = sin(th) * rr * dist
            val sz = 0.012f + rng.nextFloat() * 0.026f
            val bright = 0.38f + rng.nextFloat() * 0.56f
            val warm = (idx % 5 == 0)
            val r = bright * (if (warm) 1.0f else 0.82f)
            val g = bright * (if (warm) 0.90f else 0.93f)
            val b = bright * (if (warm) 0.72f else 1.00f)
            stars.addAll(listOf(cx, cy + sz, cz, r, g, b, 1f))
            stars.addAll(listOf(cx - sz, cy, cz, r, g, b, 1f))
            stars.addAll(listOf(cx + sz, cy, cz, r, g, b, 1f))
            stars.addAll(listOf(cx, cy - sz, cz, r, g, b, 1f))
            stars.addAll(listOf(cx + sz, cy, cz, r, g, b, 1f))
            stars.addAll(listOf(cx - sz, cy, cz, r, g, b, 1f))
        }
        starfieldVertCount = stars.size / FLOATS_PER_UNLIT_VERT
        starfieldVbo = uploadStaticVbo(stars)

        // Smooth unit-sphere VBO for the volumetric outer atmospheric corona shell (28 x 40)
        val aStacks = 28
        val aSlices = 40
        val aCols = aSlices + 1
        val aGrid = FloatArray((aStacks + 1) * aCols * 3)
        for (i in 0..aStacks) {
            val phi = (PI * i / aStacks).toFloat()
            val sp = sin(phi)
            val cp = cos(phi)
            for (j in 0..aSlices) {
                val th = (2.0 * PI * j / aSlices).toFloat()
                val idx = (i * aCols + j) * 3
                aGrid[idx] = sp * cos(th)
                aGrid[idx + 1] = cp
                aGrid[idx + 2] = sp * sin(th)
            }
        }
        val aFlat = ArrayList<Float>(aStacks * aSlices * 6 * 3)
        fun emitA(r: Int, c: Int) {
            val src = (r * aCols + c) * 3
            aFlat.add(aGrid[src]); aFlat.add(aGrid[src + 1]); aFlat.add(aGrid[src + 2])
        }
        for (i in 0 until aStacks) {
            for (j in 0 until aSlices) {
                emitA(i, j); emitA(i + 1, j + 1); emitA(i + 1, j)
                emitA(i, j); emitA(i, j + 1); emitA(i + 1, j + 1)
            }
        }
        atmosSphereVertCount = aStacks * aSlices * 6
        atmosSphereVbo = uploadStaticVbo(aFlat)
    }

    private fun genVbo(): Int {
        val ids = IntArray(1)
        GLES20.glGenBuffers(1, ids, 0)
        return ids[0]
    }

    private fun uploadStaticVbo(list: List<Float>): Int {
        val buf = ByteBuffer.allocateDirect(list.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        for (i in list.indices) buf.put(list[i])
        buf.position(0)
        val vbo = genVbo()
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, list.size * 4, buf, GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        return vbo
    }

    private fun carrotWorldNorm(rScale: Float): Float {
        // Keeps illustrated carrots & soil pull identical in world size from Planet #1 (0.62) up to colossal Planet #15+ (1.56)
        return (0.62f / rScale.coerceAtLeast(0.50f)).coerceIn(0.36f, 1.04f)
    }

    private fun defaultCameraDistForScale(rScale: Float): Float {
        // Bold hero-style framing so Planet #1 fills the viewport richly while larger worlds still feel progressively grander!
        return (2.06f + (rScale - 0.62f) * 1.45f).coerceIn(2.00f, 3.60f)
    }

    private fun createProgram(vSrc: String, fSrc: String): Int {
        val v = compileShader(GLES20.GL_VERTEX_SHADER, vSrc)
        val f = compileShader(GLES20.GL_FRAGMENT_SHADER, fSrc)
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, v)
        GLES20.glAttachShader(p, f)
        GLES20.glLinkProgram(p)
        val status = IntArray(1)
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("PlanetGLRenderer", "Program link failed: ${GLES20.glGetProgramInfoLog(p)}")
        }
        return p
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        val status = IntArray(1)
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("PlanetGLRenderer", "Shader compile failed ($type): ${GLES20.glGetShaderInfoLog(s)}")
        }
        return s
    }

    companion object {
        private const val VERTS_PER_CARROT = 6          // 2 triangles = 1 crisp camera-facing 3D billboard quad!
        private const val FLOATS_PER_CARROT_VERT = 14   // anchor(3) + normal(3) + cornerUv(4) + meta(4: glow, flash+chilled, phase, pull)
        private const val FLOATS_PER_UNLIT_VERT = 7     // pos(3) + rgba(4) for starfield & batched sparks
        private const val VBO_CHUNK_CARROTS = 32        // 32-carrot dirty VBO chunks (~10 KB per chunk) -> zero stutter!
        private const val MAX_DIRTY_QUEUE = 512
        private const val MAX_UPROOTED_POPS = 36
        private const val MAX_SPARKS = 72
        private const val MAX_HP_BARS = 360
        private const val MAX_LIGHTNING_ARCS = 28
        private const val SEGMENTS_PER_ARC = 6
        private const val MAX_SHOCKWAVES = 16
        private val TAN_HALF_FOV = kotlin.math.tan(Math.toRadians(21.0)).toFloat()

        private const val CARROT_SPRITE_VS = """
            precision highp float;
            uniform mat4 uProj;
            uniform mat4 uMV;
            uniform mat4 uModelRot;
            uniform mediump float uTime;
            uniform float uScale;
            uniform float uCarrotNorm;

            attribute vec3 aAnchor;
            attribute vec3 aNormal;
            attribute vec4 aCornerUv;
            attribute vec4 aMeta;

            varying mediump vec2 vUv;
            varying mediump float vLight;
            varying mediump float vFlash;
            varying mediump float vLocalY;
            varying mediump float vPull;

            void main() {
                // Harvested/dead carrots have zero anchor -> clip immediately
                if (dot(aAnchor, aAnchor) < 0.01) {
                    gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
                    vUv = vec2(0.0);
                    vLight = 1.0;
                    vFlash = 0.0;
                    vLocalY = 0.0;
                    vPull = 0.0;
                    return;
                }

                vec4 viewAnchor = uMV * vec4(aAnchor, 1.0);
                vec3 rawNorm = (uModelRot * vec4(aNormal, 0.0)).xyz;
                float nLen = max(length(rawNorm), 0.0001);
                vec3 viewNorm = rawNorm / nLen;

                // Cull carrots well behind the sphere horizon
                if (viewNorm.z < -0.24) {
                    gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
                    vUv = vec2(0.0);
                    vLight = 1.0;
                    vFlash = 0.0;
                    vLocalY = 0.0;
                    vPull = 0.0;
                    return;
                }

                // True Surface-Normal Radial Upright Billboarding (sticks firmly out of the curved planet soil!)
                vec2 radXY = viewNorm.xy;
                float rLen = length(radXY);
                vec2 radDir = (rLen > 0.001) ? (radXY / rLen) : vec2(0.0, 1.0);
                float rimBlend = smoothstep(0.08, 0.72, rLen) * 0.78;
                vec2 rawUp = mix(vec2(0.0, 1.0), radDir, rimBlend);
                vec2 up2D = rawUp / max(length(rawUp), 0.001);
                vec2 right2D = vec2(up2D.y, -up2D.x);

                // Exact bottom-to-top sprite coordinate (0.0 at root tip -> 1.0 at top of leaves!)
                float localY = step(0.0, aCornerUv.y);
                float pullVal = aMeta.w;
                float hitActive = step(0.5, mod(aMeta.y, 2.0));

                float xOff;
                float yOff;
                if (pullVal > 1.5) {
                    float popProg = clamp(pullVal - 2.0, 0.0, 1.0);
                    float spinDir = (aMeta.z > 3.14) ? 1.0 : -1.0;
                    float ang = popProg * 3.8 * spinDir;
                    float ca = cos(ang);
                    float sa = sin(ang);
                    float rx = aCornerUv.x * ca - aCornerUv.y * sa;
                    float ry = aCornerUv.x * sa + aCornerUv.y * ca;
                    xOff = rx * uScale;
                    yOff = ry * uScale;
                } else {
                    // Subtle organic breeze on leaves + unmistakable elastic uprooting extraction out of the soil!
                    float sway = sin(uTime * 2.2 + aMeta.z) * 0.016 * max(aCornerUv.y, 0.0);
                    float tugAmp = (hitActive * 0.0052 + pullVal * 0.0028) * uCarrotNorm;
                    float buzz = sin(uTime * 54.0 + aMeta.z * 9.0) * tugAmp * (0.20 + 0.80 * localY);
                    float tilt = sin(uTime * 26.0 + aMeta.z * 5.0) * pullVal * 0.08 * localY;
                    float stretch = 1.0 + pullVal * 0.28 + hitActive * 0.09;
                    float squeeze = 1.0 - (pullVal * 0.09 + hitActive * 0.04);
                    float pullLift = (pullVal * 0.056 + hitActive * 0.0062) * uCarrotNorm;
                    xOff = (aCornerUv.x * squeeze + sway + buzz + tilt * aCornerUv.y) * uScale;
                    yOff = (aCornerUv.y * stretch + pullLift) * uScale;
                }

                vec3 viewPos = viewAnchor.xyz + vec3(right2D * xOff + up2D * yOff, 0.0);
                viewPos.z += (0.008 * uCarrotNorm + max(aCornerUv.y, 0.0) * 0.26 + clamp(pullVal, 0.0, 1.0) * 0.018 * uCarrotNorm) * uScale;

                gl_Position = uProj * vec4(viewPos, 1.0);
                vUv = aCornerUv.zw;

                // Dramatic spherical key/rim lighting so densely packed carrots curve convincingly around the globe!
                vec3 keyLight = vec3(0.450, 0.520, 0.726);
                float ndl = max(dot(viewNorm, keyLight), 0.0);
                float baseLight = 0.52 + ndl * 0.62;
                float glow = aMeta.x;
                float selfLit = clamp(glow * 0.88, 0.0, 0.94);
                float rarePulse = (glow > 0.05) ? (1.0 + glow * 0.12 * sin(uTime * 3.8)) : 1.0;
                vLight = mix(baseLight, 1.20 * rarePulse, selfLit);
                vFlash = aMeta.y;
                vLocalY = localY;
                vPull = pullVal;
            }
        """

        private const val CARROT_SPRITE_FS = """
            precision mediump float;
            uniform sampler2D uSpriteTex;

            varying mediump vec2 vUv;
            varying mediump float vLight;
            varying mediump float vFlash;
            varying mediump float vLocalY;
            varying mediump float vPull;

            void main() {
                // Grounded soil burial: bottom 42% starts underground and slides all the way out to 0% as HP drains!
                mediump float p = clamp(vPull, 0.0, 1.0);
                mediump float soilCut = (vPull > 1.5) ? 0.0 : mix(0.42, 0.0, p);
                if (vLocalY < soilCut) discard;

                vec4 tex = texture2D(uSpriteTex, vUv);
                if (tex.a < 0.44) discard;
                vec3 rgb = tex.rgb / tex.a;

                // Subtle top-to-bottom 3D canopy shading + crisp rim separation so shoulder-to-shoulder carrots read individually!
                mediump float verticalShade = mix(0.84, 1.13, smoothstep(soilCut, 0.94, vLocalY));
                mediump float edgeDef = mix(0.76, 1.0, smoothstep(0.44, 0.76, tex.a));
                vec3 col = rgb * vLight * verticalShade * edgeDef;

                // Grounded dark soil contact-shadow socket right where each carrot emerges from the terrain!
                if (vPull < 0.96) {
                    mediump float collar = 1.0 - smoothstep(soilCut, soilCut + 0.16, vLocalY);
                    mediump float lip = 1.0 - smoothstep(soilCut, soilCut + 0.055, vLocalY);
                    vec3 dirtShadow = vec3(0.10, 0.09, 0.06);
                    col = mix(col, col * vec3(0.28, 0.26, 0.22), collar * 0.92 * (1.0 - p * 0.65));
                    col = mix(col, dirtShadow, lip * 0.78 * (1.0 - p * 0.78));
                }

                // Frosty Cryo-Chilled crystalline tint when frozen by a nearby Cryo Carrot!
                if (vFlash >= 1.5) {
                    col = mix(col, vec3(0.42, 0.94, 1.0), 0.44);
                }

                // Bright extraction laser flash
                if (mod(vFlash, 2.0) >= 0.5) {
                    col = mix(col, vec3(1.0, 0.97, 0.88), 0.52);
                }
                gl_FragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
            }
        """

        private const val ATMOS_VS = """
            precision mediump float;
            uniform mat4 uMVP;
            uniform mat4 uModel;
            attribute vec3 aPos;
            varying vec3 vWorldNorm;
            void main() {
                vec3 unitP = normalize(aPos);
                vWorldNorm = normalize((uModel * vec4(unitP, 0.0)).xyz);
                gl_Position = uMVP * vec4(aPos, 1.0);
            }
        """

        private const val ATMOS_FS = """
            precision mediump float;
            uniform vec3 uColor;
            varying vec3 vWorldNorm;
            void main() {
                vec3 n = normalize(vWorldNorm);
                // On a 1.13x back-face sphere, the visible limb spans -n.z in [0.0 .. 0.47]
                float facing = clamp(-n.z, 0.0, 1.0);
                float edge = clamp(facing / 0.47, 0.0, 1.0);
                float halo = edge * edge * edge;
                vec3 keyLight = vec3(0.450, 0.520, 0.726);
                float sunBias = 0.42 + 0.58 * clamp(dot(n, keyLight) * 0.55 + 0.55, 0.0, 1.0);
                float alpha = clamp(halo * 0.82 * sunBias, 0.0, 0.86);
                gl_FragColor = vec4(uColor * (0.95 + 0.30 * sunBias), alpha);
            }
        """

        private const val PLANET_VS = """
            precision mediump float;
            uniform mat4 uMVP;
            uniform mat4 uModel;
            attribute vec3 aPos;
            varying vec3 vObjPos;
            varying vec3 vWorldNorm;
            void main() {
                vec3 unitP = normalize(aPos);
                vObjPos = unitP;
                vWorldNorm = normalize((uModel * vec4(unitP, 0.0)).xyz);
                gl_Position = uMVP * vec4(aPos, 1.0);
            }
        """

        // Hero-Quality Per-Pixel 3D Sculpted Ridged-Mountain & Luminous Lagoon Planet Shader (9 Distinct Biomes!)
        private const val PLANET_FS = """
            precision mediump float;
            uniform mat4 uModel;
            uniform vec3 uLandLow;
            uniform vec3 uLandHigh;
            uniform vec3 uOceanDeep;
            uniform vec3 uOceanShallow;
            uniform vec3 uVein;
            uniform vec3 uAtmos;
            uniform float uOceanLevel;
            uniform float uSeed;
            uniform float uTime;
            uniform float uSurge;
            uniform float uBoss;
            uniform float uLonSectors;
            uniform float uLatBands;
            uniform float uActiveLon;
            uniform float uActiveLat;
            uniform float uBiomeStyle;
            uniform sampler2D uGridTex;
            varying vec3 vObjPos;
            varying vec3 vWorldNorm;

            float calcElev(vec3 p, float seed) {
                float s1 = seed * 1.13;
                float s2 = seed * 0.71;
                float o1 = sin(p.x * 2.4 + s1) * cos(p.y * 2.2 - s2) +
                           cos(p.z * 2.5 + s2) * sin(p.x * 1.9 - p.y * 1.7);
                float o2 = sin(p.x * 5.2 - p.z * 4.4 + s2 * 2.0) * cos(p.y * 4.9 + s1) * 0.44;
                float o3 = cos(p.x * 9.4 + p.y * 8.6 - s1) * sin(p.z * 9.2 + s2) * 0.16;
                float rWave = sin(p.x * 3.8 + p.z * 3.1 + s1 * 1.4) * cos(p.y * 3.5 - p.x * 2.1 + s2);
                float rBase = 1.0 - abs(rWave);
                float ridge = rBase * rBase * rBase * 0.34;
                float riverWave = sin(p.x * 2.8 + sin(p.y * 3.2 + s1) * 1.4 + cos(p.z * 2.6 - s2) * 1.2);
                float rDist = 1.0 - clamp(abs(riverWave) / 0.14, 0.0, 1.0);
                float riverCut = rDist * rDist * 0.48;
                return clamp(o1 * 0.50 + o2 * 0.40 + o3 * 0.22 + (ridge - 0.10) - riverCut, -1.0, 1.0);
            }

            float microRock(vec3 p, float seed) {
                float a = sin(p.x * 24.0 + p.y * 19.0 + seed) * cos(p.z * 23.0 - seed * 1.3);
                float b = cos(p.x * 46.0 - p.z * 42.0) * sin(p.y * 44.0 + seed);
                return (1.0 - abs(a)) * 0.06 + b * 0.025;
            }

            void main() {
                vec3 p = normalize(vObjPos);
                vec3 sphereN = normalize(vWorldNorm);
                float elev = calcElev(p, uSeed);
                float micro = microRock(p, uSeed);

                // Dual-scale 3D Procedural Bump-Mapped Surface Normal for razor-sharp crags, cliffs & canyons!
                float eps = 0.015;
                float eX = calcElev(normalize(p + vec3(eps, 0.0, 0.0)), uSeed) + microRock(normalize(p + vec3(eps, 0.0, 0.0)), uSeed);
                float eY = calcElev(normalize(p + vec3(0.0, eps, 0.0)), uSeed) + microRock(normalize(p + vec3(0.0, eps, 0.0)), uSeed);
                float eZ = calcElev(normalize(p + vec3(0.0, 0.0, eps)), uSeed) + microRock(normalize(p + vec3(0.0, 0.0, eps)), uSeed);
                float eCenter = elev + micro;
                vec3 rawGrad = vec3(eX - eCenter, eY - eCenter, eZ - eCenter) / eps;
                vec3 tanGrad = rawGrad - p * dot(rawGrad, p);
                float slope = clamp(length(tanGrad) * 0.42, 0.0, 1.0);

                float landMask = smoothstep(uOceanLevel - 0.012, uOceanLevel + 0.012, elev);
                float bumpStrength = (uBiomeStyle > 3.5 && uBiomeStyle < 5.5) ? 0.74 : 0.62;
                vec3 bumpedObjN = normalize(p - tanGrad * (bumpStrength * landMask + 0.03));
                vec3 n = normalize((uModel * vec4(bumpedObjN, 0.0)).xyz);

                // Identify specialized biome styles
                float isMolten = step(0.5, uBiomeStyle) * step(uBiomeStyle, 1.5)
                               + step(2.5, uBiomeStyle) * step(uBiomeStyle, 3.5)
                               + step(7.5, uBiomeStyle);
                float isIce = step(1.5, uBiomeStyle) * step(uBiomeStyle, 2.5);
                float isCrystal = step(3.5, uBiomeStyle) * step(uBiomeStyle, 4.5);
                float isAlloy = step(4.5, uBiomeStyle) * step(uBiomeStyle, 5.5);
                float isNebula = step(5.5, uBiomeStyle) * step(uBiomeStyle, 6.5);
                float isJade = step(6.5, uBiomeStyle) * step(uBiomeStyle, 7.5);
                float isSolar = step(7.5, uBiomeStyle);

                // Luminous sculpted oceans & winding rivers: glowing turquoise lagoons, molten lava, or glacial seas!
                float oceanDepth = clamp((elev + 0.85) / max(uOceanLevel + 0.85, 0.08), 0.0, 1.0);
                float waveRipple = sin(p.x * 28.0 + uTime * 1.2) * cos(p.z * 26.0 - uTime * 1.0) * 0.045;
                float caustic = pow(clamp(sin(p.x * 38.0 + p.y * 32.0 + uTime * 1.1) * cos(p.z * 36.0 - uTime * 0.9) * 0.5 + 0.5, 0.0, 1.0), 3.0);
                float lavaPulse = sin(p.x * 16.0 - uTime * 1.6 + p.y * 12.0) * cos(p.z * 15.0 + uTime * 1.2);
                vec3 oceanCol = mix(uOceanDeep, uOceanShallow, clamp(oceanDepth * oceanDepth + waveRipple, 0.0, 1.0));
                float coastBand = 1.0 - smoothstep(0.0, 0.042, abs(elev - uOceanLevel));
                float oceanEmissive = 0.0;

                if (isMolten > 0.5) {
                    float magmaVein = smoothstep(0.22, 0.92, lavaPulse * 0.5 + 0.5);
                    vec3 hotCore = (isSolar > 0.5) ? vec3(1.0, 0.94, 0.58) : vec3(1.0, 0.72, 0.16);
                    oceanCol = mix(oceanCol, hotCore, magmaVein * 0.52 + coastBand * 0.40);
                    oceanEmissive = (isSolar > 0.5) ? 0.90 : 0.76;
                } else if (isIce > 0.5) {
                    oceanCol = mix(oceanCol, vec3(0.88, 0.98, 1.0), coastBand * 0.72 + caustic * 0.14);
                    oceanEmissive = 0.18;
                } else if (isJade > 0.5 || isNebula > 0.5 || isAlloy > 0.5) {
                    float energyFlow = smoothstep(0.32, 0.94, lavaPulse * 0.5 + 0.5);
                    oceanCol = mix(oceanCol, uAtmos, energyFlow * 0.30 + coastBand * 0.52);
                    oceanEmissive = 0.42;
                } else {
                    // Viridia Prime hero turquoise bays with luminous cyan shoreline foam & underwater caustics!
                    oceanCol += vec3(0.14, 0.72, 0.82) * caustic * oceanDepth * 0.42;
                    oceanCol = mix(oceanCol, vec3(0.68, 0.98, 1.0), coastBand * 0.62);
                    oceanEmissive = 0.28 + coastBand * 0.26;
                }

                // Rich multi-layer continent geology + craggy dark obsidian-slate mountain spines!
                float landT = clamp((elev - uOceanLevel) / max(0.88 - uOceanLevel, 0.12), 0.0, 1.0);
                float terraceSteps = (isCrystal > 0.5 || isAlloy > 0.5) ? 6.0 : 5.0;
                float terraceBlend = (isCrystal > 0.5 || isAlloy > 0.5) ? 0.45 : 0.24;
                float terrace = floor(landT * terraceSteps) / terraceSteps;
                float smoothTerrace = mix(landT, terrace, terraceBlend);
                vec3 landCol = mix(uLandLow, uLandHigh, smoothTerrace);

                // Lush dark-emerald to mossy micro-foliage variation on fertile lowlands
                float foliageNoise = sin(p.x * 48.0 + uSeed) * cos(p.y * 46.0 - uSeed) * sin(p.z * 48.0);
                landCol *= (0.90 + 0.12 * foliageNoise);

                // Biome-specific surface geology details
                if (uBiomeStyle < 0.5) {
                    // Viridia Prime: lush emerald forests + dramatic dark slate mountain crags (matches start hero art!)
                    float cragMask = smoothstep(0.64, 0.84, landT) + smoothstep(0.46, 0.82, slope) * 0.75;
                    vec3 slateRock = vec3(0.08, 0.11, 0.13) * (0.85 + 0.30 * micro * 10.0);
                    landCol = mix(landCol, slateRock, clamp(cragMask, 0.0, 0.92));
                    // Bright coastal sand/emerald rim right above turquoise bays
                    float coastalFoamLand = (1.0 - smoothstep(0.0, 0.065, landT));
                    landCol = mix(landCol, vec3(0.14, 0.54, 0.42), coastalFoamLand * 0.42);
                } else if (uBiomeStyle > 0.5 && uBiomeStyle < 1.5) {
                    float duneWave = sin((p.x * 32.0 + p.z * 26.0) + sin(p.y * 12.0) * 2.2) * 0.5 + 0.5;
                    landCol *= mix(0.84, 1.14, duneWave);
                    landCol = mix(landCol, vec3(0.20, 0.12, 0.09), smoothstep(0.66, 0.88, landT) * 0.75);
                } else if (isIce > 0.5) {
                    landCol = mix(landCol, vec3(0.92, 0.97, 1.0), smoothstep(0.42, 0.88, landT) * 0.72);
                } else if (uBiomeStyle > 2.5 && uBiomeStyle < 3.5) {
                    landCol = mix(landCol, vec3(0.07, 0.05, 0.06), slope * 0.65);
                    landCol += vec3(1.0, 0.36, 0.06) * (1.0 - smoothstep(0.0, 0.11, landT)) * 0.52;
                } else if (isCrystal > 0.5) {
                    float facet = abs(sin(p.x * 24.0 + p.y * 20.0) * cos(p.z * 22.0));
                    landCol = mix(landCol, vec3(0.90, 0.66, 1.0), facet * 0.30 * landT);
                } else if (isAlloy > 0.5) {
                    float seam = smoothstep(0.93, 0.99, abs(sin(p.x * 28.0)) * abs(cos(p.z * 28.0)));
                    landCol = mix(landCol, vec3(0.20, 0.95, 0.76), seam * 0.36);
                } else if (isNebula > 0.5) {
                    float swirl = sin(p.x * 10.0 + p.y * 14.0 + cos(p.z * 9.0) * 2.0) * 0.5 + 0.5;
                    landCol = mix(landCol, vec3(0.16, 0.56, 0.68), swirl * 0.42);
                } else if (isJade > 0.5) {
                    landCol += vec3(0.14, 0.76, 0.58) * (1.0 - smoothstep(0.0, 0.12, landT)) * 0.38;
                } else if (isSolar > 0.5) {
                    landCol += vec3(1.0, 0.58, 0.12) * (1.0 - smoothstep(0.0, 0.12, landT)) * 0.52;
                }

                // Deep cliff ambient occlusion for bold sculptural relief
                vec3 cliffShadow = landCol * 0.46;
                landCol = mix(landCol, cliffShadow, slope * 0.52);

                vec3 surfCol = mix(oceanCol, landCol, landMask);

                // Subtle 2D Equal-Area Spherical Grid (Spicchi x Fasce) matching PlanetTopography.gridCellIndex()
                float safeLon = max(uLonSectors, 1.0);
                float safeLat = max(uLatBands, 1.0);
                float ang = atan(p.z, p.x);
                float normLon = clamp((ang + 3.14159265) / 6.2831853, 0.0, 0.99999);
                float lonCoord = normLon * safeLon;
                float lonIdx = floor(lonCoord);
                float lonFrac = fract(lonCoord);
                float lonEdge = min(lonFrac, 1.0 - lonFrac);

                float normLat = clamp((1.0 - p.y) * 0.5, 0.0, 0.99999);
                float latCoord = normLat * safeLat;
                float latIdx = floor(latCoord);
                float latFrac = fract(latCoord);
                float latEdge = min(latFrac, 1.0 - latFrac);

                float eqRadius = max(sqrt(max(1.0 - p.y * p.y, 0.0)), 0.22);
                float poleFade = smoothstep(0.96, 0.74, abs(p.y));
                float lonHalfW = 0.0038 / eqRadius;
                float lonLine = (1.0 - smoothstep(lonHalfW * 0.35, lonHalfW, lonEdge)) * poleFade;

                float latHalfW = 0.0034 * safeLat / max(eqRadius, 0.38);
                float innerLatMask = step(0.018, normLat) * step(normLat, 0.982);
                float latLine = (1.0 - smoothstep(latHalfW * 0.35, latHalfW, latEdge)) * innerLatMask;

                float gridLine = max(lonLine, latLine);

                float isActiveCell = step(abs(lonIdx - uActiveLon), 0.25) * step(abs(latIdx - uActiveLat), 0.25);
                vec2 cellUv = vec2((lonIdx + 0.5) / 16.0, (latIdx + 0.5) / 8.0);
                float isCompletedCell = step(0.5, texture2D(uGridTex, cellUv).r);

                // Cinematic directional 3D planetary lighting with crisp sunlit terminator & deep rich night-side!
                vec3 keyLight = vec3(0.450, 0.520, 0.726);
                vec3 fillLight = vec3(-0.732, -0.282, 0.620);

                float diffKey = max(dot(n, keyLight), 0.0);
                float diffFill = max(dot(n, fillLight), 0.0);
                float sphereTerm = smoothstep(-0.22, 0.45, dot(sphereN, keyLight));
                float ambientOccl = mix(0.80, 1.08, landT * landMask + (1.0 - landMask));
                float lighting = (0.17 + diffKey * 0.98 + diffFill * 0.16) * mix(0.66, 1.04, sphereTerm) * ambientOccl;

                // Emissive turquoise bays, molten magma & bioluminescent seas stay luminous across the terminator!
                float finalLight = mix(lighting, max(lighting, 0.96), (1.0 - landMask) * oceanEmissive);

                vec3 halfVec = vec3(0.240, 0.275, 0.930);
                float nh = max(dot(n, halfVec), 0.0);
                float nh2 = nh * nh;
                float nh4 = nh2 * nh2;
                float nh8 = nh4 * nh4;
                float nh16 = nh8 * nh8;
                float specBase = nh16 * nh16;
                float landGloss = (isIce * 0.38 + isCrystal * 0.36 + isAlloy * 0.46 + slope * 0.16) * landMask;
                float oceanGloss = (1.0 - landMask) * mix(0.62, 0.18, isMolten);
                float spec = specBase * (oceanGloss + landGloss);
                vec3 specCol = mix(vec3(0.82, 0.97, 1.0), uAtmos, (isCrystal + isAlloy) * 0.55);

                vec3 litCol = surfCol * mix(finalLight, 1.18, coastBand * 0.28) + specCol * spec;

                // Permanent 100% Completed Sector Visual: radiant emerald-gold holographic terraforming sheen + animated energy weave!
                if (isCompletedCell > 0.5) {
                    float weaveA = smoothstep(0.74, 0.96, sin((ang * 18.0 + p.y * 22.0) - uTime * 2.2));
                    float weaveB = smoothstep(0.78, 0.98, sin((ang * 18.0 - p.y * 22.0) + uTime * 1.6));
                    float holoPulse = 0.55 + 0.45 * sin(uTime * 2.1 + ang * 2.0);
                    vec3 conqueredTint = mix(vec3(0.08, 0.92, 0.56), vec3(1.0, 0.84, 0.24), 0.28 * holoPulse);
                    litCol = mix(litCol, conqueredTint, 0.24 + 0.14 * max(weaveA, weaveB));
                    litCol += conqueredTint * (0.16 * weaveA + 0.12 * weaveB);
                } else {
                    litCol += vec3(0.014, 0.042, 0.056) * isActiveCell;
                }

                // Crisp topographic border: bright glowing gold-emerald frame around 100% completed sectors!
                vec3 doneBorderCol = mix(vec3(0.18, 0.98, 0.64), vec3(1.0, 0.88, 0.30), 0.35 + 0.25 * sin(uTime * 2.4));
                vec3 lineCol = mix(vec3(0.28, 0.74, 0.94), doneBorderCol, isCompletedCell);
                if (isActiveCell > 0.5 && isCompletedCell < 0.5) {
                    lineCol = vec3(0.58, 0.96, 1.0);
                }
                float lineAlpha = isCompletedCell > 0.5 ? 0.90 : mix(0.08, 0.32, isActiveCell);
                litCol = mix(litCol, lineCol, gridLine * lineAlpha);

                // Radiant celestial atmospheric Fresnel rim (mirrors hero start planet's electric cyan-blue edge!)
                float rimBase = 1.0 - clamp(sphereN.z, 0.0, 1.0);
                float rim2 = rimBase * rimBase;
                float rim = rim2 * rim2;
                float rimSoft = rim2 * rimBase;
                vec3 rimTint = uAtmos;
                if (uBoss > 0.5) rimTint = vec3(1.0, 0.32, 0.40);
                else if (uSurge > 0.5) rimTint = mix(uAtmos, vec3(1.0, 0.84, 0.32), 0.55);
                litCol += rimTint * (rim * 0.72 + rimSoft * 0.22) * (0.75 + 0.35 * sphereTerm + isSolar * 0.22);

                gl_FragColor = vec4(clamp(litCol, 0.0, 1.0), 1.0);
            }
        """

        private const val BATCH_VERTEX_SHADER = """
            uniform mat4 uMVP;
            attribute vec3 aPos;
            attribute vec4 aCol;
            varying mediump vec4 vCol;
            void main() {
                vCol = aCol;
                gl_Position = uMVP * vec4(aPos, 1.0);
            }
        """

        private const val BATCH_FRAGMENT_SHADER = """
            precision mediump float;
            varying mediump vec4 vCol;
            void main() {
                gl_FragColor = vCol;
            }
        """

        private const val SOLID_VERTEX_SHADER = """
            uniform mat4 uMVP;
            uniform mat4 uModel;
            attribute vec3 aPos;
            attribute vec3 aNorm;
            varying vec3 vWorldNorm;
            void main() {
                vWorldNorm = normalize((uModel * vec4(aNorm, 0.0)).xyz);
                gl_Position = uMVP * vec4(aPos, 1.0);
            }
        """

        private const val SOLID_FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec4 uColor;
            uniform float uMode;
            varying vec3 vWorldNorm;
            void main() {
                if (uMode > 0.5) {
                    gl_FragColor = uColor;
                    return;
                }
                vec3 n = normalize(vWorldNorm);
                vec3 keyLight = normalize(vec3(0.45, 0.58, 0.74));
                float light = 0.42 + max(dot(n, keyLight), 0.0) * 0.68;
                gl_FragColor = vec4(clamp(uColor.rgb * light, 0.0, 1.0), uColor.a);
            }
        """
    }
}
