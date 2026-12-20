package com.example.engine3d

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.model.AvatarConfig
import com.example.model.AvatarPose
import com.example.model.CameraViewMode
import com.example.model.GameMode
import com.example.model.OutfitPreset
import com.example.model.WorldTheme
import com.example.util.AvatarTextureHelper
import java.io.File
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

class GameGLRenderer(
    private val context: Context,
    private val customFaceFile: File,
    val worldState: OpenWorldState
) : GLSurfaceView.Renderer {

    @Volatile var avatarConfig: AvatarConfig = AvatarConfig()
    @Volatile var worldTheme: WorldTheme = WorldTheme.DAY
    @Volatile var cameraViewMode: CameraViewMode = CameraViewMode.CHASE
    @Volatile var previewPose: AvatarPose = AvatarPose.WAVE

    private var lastFaceVersion = -1
    private var lastSkinKey = ""
    private var lastOutfitKey: OutfitPreset? = null
    private var lastShirtName = ""
    private var lastWindowNight: Boolean? = null

    private var faceTextureId = 0
    private var sampledSkinRgb: FloatArray? = null
    private var sampledHairRgb: FloatArray? = null
    private var shirtTextureId = 0
    private var windowTextureId = 0
    private val signTextureIds = IntArray(4)

    private lateinit var meshes: MeshLibrary
    private lateinit var heroRenderer: Hero3DRenderer
    private lateinit var vehicleRenderer: Vehicle3DRenderer

    // Shaders & uniform handles
    private var skyProgram = 0
    private var skyPosLoc = 0
    private var skyTopLoc = 0
    private var skyMidLoc = 0
    private var skyHorLoc = 0
    private var skySunLoc = 0
    private var skySunPosLoc = 0

    private var colorProgram = 0
    private var cMvpLoc = 0
    private var cModelLoc = 0
    private var cPosLoc = 0
    private var cNorLoc = 0
    private var cColorLoc = 0
    private var cLightLoc = 0
    private var cFogColorLoc = 0
    private var cFogStartLoc = 0
    private var cFogEndLoc = 0
    private var cEmissiveLoc = 0

    private var texProgram = 0
    private var tMvpLoc = 0
    private var tModelLoc = 0
    private var tPosLoc = 0
    private var tNorLoc = 0
    private var tUvLoc = 0
    private var tSamplerLoc = 0
    private var tLightLoc = 0
    private var tFogColorLoc = 0
    private var tFogStartLoc = 0
    private var tFogEndLoc = 0
    private var tEmissiveLoc = 0

    // Matrices (reused every frame for zero-GC 60fps smoothness!)
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val tempMat = FloatArray(16)

    private var lastFrameNs = 0L
    private var timeSec = 0f
    private var aspectRatio = 1f

    // Reusable colors
    private val lightDir = floatArrayOf(0.45f, 0.85f, 0.55f)
    private val goldRgb = floatArrayOf(1.00f, 0.84f, 0.22f)
    private val rampRgb = floatArrayOf(1.00f, 0.54f, 0.16f)
    private val treeTrunkRgb = floatArrayOf(0.40f, 0.26f, 0.16f)
    private val treeLeafRgb = floatArrayOf(0.16f, 0.62f, 0.28f)
    private val rockRgb = floatArrayOf(0.48f, 0.44f, 0.40f)
    private val poleRgb = floatArrayOf(0.24f, 0.26f, 0.34f)
    private val lampRgb = floatArrayOf(1.00f, 0.94f, 0.72f)
    private val sidewalkRgb = floatArrayOf(0.62f, 0.64f, 0.68f)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        meshes = MeshLibrary()
        heroRenderer = Hero3DRenderer(
            meshes = meshes,
            drawMesh = { mesh, model, rgb, alpha, emissive ->
                drawColorMesh(mesh, model, rgb, alpha, emissive)
            },
            drawTextured = { mesh, model, texId, emissive ->
                drawTexturedMesh(mesh, model, texId, emissive)
            }
        )
        vehicleRenderer = Vehicle3DRenderer(
            meshes = meshes,
            drawMesh = { mesh, model, rgb, alpha, emissive ->
                drawColorMesh(mesh, model, rgb, alpha, emissive)
            }
        )

        setupPrograms()
        uploadStaticWorldTextures()
        reloadAvatarTexturesIfNeeded(force = true)
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspectRatio = width.toFloat() / height.coerceAtLeast(1).toFloat()
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now
        timeSec += dt

        reloadAvatarTexturesIfNeeded(force = false)
        if (lastWindowNight != worldTheme.isNight) {
            lastWindowNight = worldTheme.isNight
            if (windowTextureId != 0) GLES20.glDeleteTextures(1, intArrayOf(windowTextureId), 0)
            windowTextureId = WorldTextures.uploadBitmapToTexture(
                WorldTextures.createWindowFacadeTexture(worldTheme.isNight),
                repeat = false
            )
        }

        worldState.update(dt)

        val theme = worldTheme
        GLES20.glClearColor(theme.fogRgb[0], theme.fogRgb[1], theme.fogRgb[2], 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        drawSkyBackdrop(theme)

        val refX = worldState.getCurrentRefX()
        val refZ = worldState.getCurrentRefZ()
        val refY = worldState.getCurrentRefY()

        setupCamera(refY)

        // Upload common lighting & horizon fog uniforms once
        val fogStart = 72f
        val fogEnd = 205f
        GLES20.glUseProgram(colorProgram)
        GLES20.glUniform3f(cLightLoc, lightDir[0], lightDir[1], lightDir[2])
        GLES20.glUniform3fv(cFogColorLoc, 1, theme.fogRgb, 0)
        GLES20.glUniform1f(cFogStartLoc, fogStart)
        GLES20.glUniform1f(cFogEndLoc, fogEnd)

        GLES20.glUseProgram(texProgram)
        GLES20.glUniform3f(tLightLoc, lightDir[0], lightDir[1], lightDir[2])
        GLES20.glUniform3fv(tFogColorLoc, 1, theme.fogRgb, 0)
        GLES20.glUniform1f(tFogStartLoc, fogStart)
        GLES20.glUniform1f(tFogEndLoc, fogEnd)

        drawStreamingWorld(refX, refZ, refY, theme)
        drawVehicles(refX, refZ, refY, theme.isNight)
        drawHeroIfOnFoot(refX, refZ, refY)
        drawCheckpointBeacon(refX, refZ, refY)
        drawParticles(refX, refZ, refY)
    }

    private fun setupCamera(refY: Float) {
        val mode = worldState.mode
        val inCar = worldState.activeVehicle != null
        val speedBoostFov = if (inCar && worldState.nitroPressed) 11f else if (inCar) (abs(worldState.activeVehicle!!.speed) * 0.14f).coerceAtMost(8f) else 0f
        val fov = when (mode) {
            GameMode.STUDIO -> 42f
            GameMode.HOME -> 48f
            else -> 58f + speedBoostFov
        }
        Matrix.perspectiveM(projMatrix, 0, fov, aspectRatio, 0.5f, 260f)

        when (mode) {
            GameMode.HOME -> {
                // Frame Rajnish front-and-center with Rajnish Joshi City towers & cars right behind him!
                Matrix.setLookAtM(
                    viewMatrix, 0,
                    0f, 2.3f, 6.2f,
                    0f, 1.45f, -12f,
                    0f, 1f, 0f
                )
            }
            GameMode.STUDIO -> {
                Matrix.setLookAtM(
                    viewMatrix, 0,
                    0f, 2.05f, 4.45f,
                    0f, 1.15f, 0f,
                    0f, 1f, 0f
                )
            }
            else -> {
                val baseYawDeg = if (inCar) worldState.activeVehicle!!.yawDeg + 180f else worldState.cameraYawOffsetDeg
                val camYawRad = Math.toRadians(baseYawDeg.toDouble())
                val dist = when {
                    inCar && cameraViewMode == CameraViewMode.OVERHEAD -> 18.5f
                    inCar && cameraViewMode == CameraViewMode.ACTION -> 8.2f
                    inCar -> 11.4f
                    cameraViewMode == CameraViewMode.OVERHEAD -> 13.0f
                    cameraViewMode == CameraViewMode.ACTION -> 5.8f
                    else -> 8.4f
                }
                val height = when {
                    inCar && cameraViewMode == CameraViewMode.OVERHEAD -> 9.2f
                    inCar -> 4.35f
                    cameraViewMode == CameraViewMode.OVERHEAD -> 6.8f
                    else -> 3.65f
                }
                val camX = (sin(camYawRad) * dist).toFloat()
                val camZ = (cos(camYawRad) * dist).toFloat()
                Matrix.setLookAtM(
                    viewMatrix, 0,
                    camX, height, camZ,
                    0f, if (inCar) 1.5f else 1.45f, 0f,
                    0f, 1f, 0f
                )
            }
        }
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
    }

    private fun drawHeroIfOnFoot(refX: Double, refZ: Double, refY: Float) {
        if (worldState.activeVehicle != null) return
        val mode = worldState.mode
        if (mode == GameMode.HOME || mode == GameMode.STUDIO) {
            heroRenderer.drawPodium(0f, 0f, avatarConfig.outfit.accentRgb, timeSec)
            val spin = if (mode == GameMode.HOME) sin(timeSec * 0.7f) * 28f else 0f
            heroRenderer.drawHero(
                config = avatarConfig,
                faceTextureId = faceTextureId,
                shirtTextureId = shirtTextureId,
                relX = 0f,
                relY = 0.04f,
                relZ = 0f,
                yawDeg = worldState.homeSpinYawDeg + spin,
                timeSec = timeSec,
                pose = if (mode == GameMode.HOME) AvatarPose.WAVE else previewPose,
                moveSpeedFactor = 0f,
                isJumping = false,
                sampledSkinRgb = sampledSkinRgb,
                sampledHairRgb = sampledHairRgb
            )
            return
        }

        heroRenderer.drawHero(
            config = avatarConfig,
            faceTextureId = faceTextureId,
            shirtTextureId = shirtTextureId,
            relX = 0f,
            relY = 0f,
            relZ = 0f,
            yawDeg = worldState.playerYawDeg,
            timeSec = timeSec,
            pose = if (worldState.actionPulseTimer > 0f) AvatarPose.DANCE else AvatarPose.IDLE,
            moveSpeedFactor = worldState.playerSpeedFactor,
            isJumping = worldState.playerIsJumping,
            sampledSkinRgb = sampledSkinRgb,
            sampledHairRgb = sampledHairRgb
        )
    }

    private fun drawVehicles(refX: Double, refZ: Double, refY: Float, isNight: Boolean) {
        for (v in worldState.vehicles) {
            val rx = (v.x - refX).toFloat()
            val rz = (v.z - refZ).toFloat()
            if (abs(rx) > 195f || abs(rz) > 195f) continue
            val isActive = v.id == worldState.activeVehicle?.id
            vehicleRenderer.drawVehicle(
                kind = v.kind,
                relX = rx,
                relY = v.y - refY,
                relZ = rz,
                yawDeg = v.yawDeg,
                pitchDeg = v.pitchDeg,
                steerAngleDeg = v.steerAngleDeg,
                wheelSpinDeg = v.wheelSpinDeg,
                isBraking = isActive && worldState.brakePressed,
                isNitro = isActive && worldState.nitroPressed && worldState.nitroCharge > 0.03f,
                isNight = isNight,
                timeSec = timeSec,
                bodyOverrideRgb = v.bodyRgbOverride
            )
        }
    }

    private fun drawStreamingWorld(refX: Double, refZ: Double, refY: Float, theme: WorldTheme) {
        val block = OpenWorldState.BLOCK_SIZE
        val baseCellX = floor(refX / block).toLong()
        val baseCellZ = floor(refZ / block).toLong()

        // Smooth 5x5 block streaming window around the player (super fast 60fps everywhere in 1000 km!)
        for (dx in -3..3) {
            for (dz in -3..3) {
                val cx = baseCellX + dx
                val cz = baseCellZ + dz
                val centerX = cx * block + block * 0.5
                val centerZ = cz * block + block * 0.5
                val rx = (centerX - refX).toFloat()
                val rz = (centerZ - refZ).toFloat()
                if (abs(rx) > 195f || abs(rz) > 195f) continue

                val inCity = worldState.isInCityZone(centerX, centerZ)
                val terrainH = worldState.getTerrainHeight(centerX, centerZ).toFloat()

                // Base terrain tile (Green/sidewalk in city, rolling golden desert dunes off-road!)
                Matrix.setIdentityM(tempMat, 0)
                Matrix.translateM(tempMat, 0, rx, terrainH - refY - 0.55f, rz)
                Matrix.scaleM(tempMat, 0, block.toFloat() + 0.6f, 1.0f, block.toFloat() + 0.6f)
                drawColorMesh(meshes.cube, tempMat, if (inCity) theme.groundRgb else theme.desertRgb, 1f, 0f)

                if (inCity) {
                    // Two-way asphalt avenue strips along cell boundaries
                    val roadRx = (cx * block - refX).toFloat()
                    val roadRz = (cz * block - refZ).toFloat()

                    // North-South Road
                    Matrix.setIdentityM(tempMat, 0)
                    Matrix.translateM(tempMat, 0, roadRx, -refY - 0.02f, rz)
                    Matrix.scaleM(tempMat, 0, OpenWorldState.ROAD_WIDTH.toFloat(), 0.08f, block.toFloat() + 1f)
                    drawColorMesh(meshes.cube, tempMat, theme.roadBaseRgb, 1f, 0f)

                    // Center yellow/cyan road dashes
                    Matrix.setIdentityM(tempMat, 0)
                    Matrix.translateM(tempMat, 0, roadRx, -refY + 0.03f, rz)
                    Matrix.scaleM(tempMat, 0, 0.36f, 0.04f, block.toFloat() * 0.48f)
                    drawColorMesh(meshes.cube, tempMat, theme.laneLineRgb, 1f, if (theme.isNight) 0.9f else 0.3f)

                    // East-West Road
                    Matrix.setIdentityM(tempMat, 0)
                    Matrix.translateM(tempMat, 0, rx, -refY - 0.01f, roadRz)
                    Matrix.scaleM(tempMat, 0, block.toFloat() + 1f, 0.08f, OpenWorldState.ROAD_WIDTH.toFloat())
                    drawColorMesh(meshes.cube, tempMat, theme.roadBaseRgb, 1f, 0f)

                    Matrix.setIdentityM(tempMat, 0)
                    Matrix.translateM(tempMat, 0, rx, -refY + 0.04f, roadRz)
                    Matrix.scaleM(tempMat, 0, block.toFloat() * 0.48f, 0.04f, 0.36f)
                    drawColorMesh(meshes.cube, tempMat, theme.laneLineRgb, 1f, if (theme.isNight) 0.9f else 0.3f)

                    // Corner Streetlamp
                    if ((abs(cx + cz) % 2L) == 0L && abs(roadRx) < 120f && abs(roadRz) < 120f) {
                        val lx = roadRx + 8.6f
                        val lz = roadRz + 8.6f
                        Matrix.setIdentityM(tempMat, 0)
                        Matrix.translateM(tempMat, 0, lx, -refY + 3.2f, lz)
                        Matrix.scaleM(tempMat, 0, 0.25f, 6.4f, 0.25f)
                        drawColorMesh(meshes.cube, tempMat, poleRgb, 1f, 0f)

                        Matrix.setIdentityM(tempMat, 0)
                        Matrix.translateM(tempMat, 0, lx, -refY + 6.4f, lz)
                        Matrix.scaleM(tempMat, 0, 0.9f, 0.35f, 0.9f)
                        drawColorMesh(meshes.cube, tempMat, lampRgb, 1f, if (theme.isNight) 1f else 0.55f)
                    }

                    // Stunt Jump Ramp on every 3rd avenue!
                    if (abs(cx) % 3L == 0L && abs(cz) % 3L == 0L) {
                        val rampRx = roadRx
                        val rampRz = (cz * block - 18.0 - refZ).toFloat()
                        Matrix.setIdentityM(tempMat, 0)
                        Matrix.translateM(tempMat, 0, rampRx, -refY + 1.0f, rampRz)
                        Matrix.rotateM(tempMat, 0, -18f, 1f, 0f, 0f)
                        Matrix.scaleM(tempMat, 0, 5.4f, 0.65f, 10.5f)
                        drawColorMesh(meshes.cube, tempMat, rampRgb, 1f, 0.35f)
                    }

                    // RAJNISH JOSHI SKYSCRAPER with lit windows & glowing RAJNISH JOSHI billboards!
                    val b = worldState.getBuildingInCell(cx, cz)
                    if (b != null) {
                        val bx = (b.centerX - refX).toFloat()
                        val bz = (b.centerZ - refZ).toFloat()

                        // Concrete sidewalk plinth
                        Matrix.setIdentityM(tempMat, 0)
                        Matrix.translateM(tempMat, 0, bx, -refY + 0.14f, bz)
                        Matrix.scaleM(tempMat, 0, b.width + 4.5f, 0.28f, b.depth + 4.5f)
                        drawColorMesh(meshes.cube, tempMat, sidewalkRgb, 1f, 0f)

                        // Lit skyscraper main tower
                        Matrix.setIdentityM(tempMat, 0)
                        Matrix.translateM(tempMat, 0, bx, -refY + b.height * 0.5f, bz)
                        Matrix.scaleM(tempMat, 0, b.width, b.height, b.depth)
                        if (windowTextureId != 0) {
                            drawTexturedMesh(meshes.cube, tempMat, windowTextureId, if (theme.isNight) 0.48f else 0.12f)
                        } else {
                            drawColorMesh(meshes.cube, tempMat, if (b.isAltColor) theme.towerRgbB else theme.towerRgbA, 1f, 0f)
                        }

                        // Glowing roof rim cap
                        Matrix.setIdentityM(tempMat, 0)
                        Matrix.translateM(tempMat, 0, bx, -refY + b.height + 0.35f, bz)
                        Matrix.scaleM(tempMat, 0, b.width + 0.6f, 0.7f, b.depth + 0.6f)
                        drawColorMesh(meshes.cube, tempMat, if (b.isAltColor) theme.curbRgb else theme.laneLineRgb, 1f, 0.85f)

                        // RAJNISH JOSHI BILLBOARD SIGNS on BOTH Front (+Z), Back (-Z), AND Rooftop!
                        val signTex = signTextureIds[b.signIndex % signTextureIds.size]
                        if (signTex != 0) {
                            val signW = (b.width * 0.90f).coerceAtLeast(14f)
                            val signH = signW * 0.36f
                            val signY = (b.height * 0.78f).coerceAtLeast(9.5f)

                            // Front face (+Z)
                            Matrix.setIdentityM(tempMat, 0)
                            Matrix.translateM(tempMat, 0, bx, -refY + signY, bz + b.depth * 0.5f + 0.25f)
                            Matrix.scaleM(tempMat, 0, signW, signH, 1f)
                            drawTexturedMesh(meshes.faceQuad, tempMat, signTex, if (theme.isNight) 0.95f else 0.68f)

                            // Back face (-Z)
                            Matrix.setIdentityM(tempMat, 0)
                            Matrix.translateM(tempMat, 0, bx, -refY + signY, bz - b.depth * 0.5f - 0.25f)
                            Matrix.rotateM(tempMat, 0, 180f, 0f, 1f, 0f)
                            Matrix.scaleM(tempMat, 0, signW, signH, 1f)
                            drawTexturedMesh(meshes.faceQuad, tempMat, signTex, if (theme.isNight) 0.95f else 0.68f)

                            // East face (+X)
                            val sideW = (b.depth * 0.90f).coerceAtLeast(14f)
                            Matrix.setIdentityM(tempMat, 0)
                            Matrix.translateM(tempMat, 0, bx + b.width * 0.5f + 0.25f, -refY + signY, bz)
                            Matrix.rotateM(tempMat, 0, 90f, 0f, 1f, 0f)
                            Matrix.scaleM(tempMat, 0, sideW, signH, 1f)
                            drawTexturedMesh(meshes.faceQuad, tempMat, signTex, if (theme.isNight) 0.95f else 0.68f)

                            // West face (-X)
                            Matrix.setIdentityM(tempMat, 0)
                            Matrix.translateM(tempMat, 0, bx - b.width * 0.5f - 0.25f, -refY + signY, bz)
                            Matrix.rotateM(tempMat, 0, -90f, 0f, 1f, 0f)
                            Matrix.scaleM(tempMat, 0, sideW, signH, 1f)
                            drawTexturedMesh(meshes.faceQuad, tempMat, signTex, if (theme.isNight) 0.95f else 0.68f)

                            // Rooftop mega billboard facing player!
                            Matrix.setIdentityM(tempMat, 0)
                            Matrix.translateM(tempMat, 0, bx, -refY + b.height + signH * 0.52f + 0.6f, bz)
                            Matrix.scaleM(tempMat, 0, signW * 1.05f, signH * 1.05f, 1f)
                            drawTexturedMesh(meshes.faceQuad, tempMat, signTex, if (theme.isNight) 1.0f else 0.78f)
                        }
                    }
                } else {
                    // OFF-ROAD HILLS & DESERT DETAILS: rolling boulders, pine/oasis trees, and Highway check!
                    if (worldState.isOnHighway(centerX, centerZ)) {
                        Matrix.setIdentityM(tempMat, 0)
                        Matrix.translateM(tempMat, 0, rx, -refY + 0.05f, rz)
                        Matrix.scaleM(tempMat, 0, if (abs(centerX) < 35.0) 24f else block.toFloat() + 1f, 0.14f, if (abs(centerZ) < 35.0) 24f else block.toFloat() + 1f)
                        drawColorMesh(meshes.cube, tempMat, theme.roadBaseRgb, 1f, 0f)
                    } else {
                        // Sculpted off-road boulder & trees
                        val h = abs(((cx * 73856093L) xor (cz * 19349663L)).toInt())
                        if (h % 2 == 0) {
                            Matrix.setIdentityM(tempMat, 0)
                            Matrix.translateM(tempMat, 0, rx + 9f, terrainH - refY + 1.2f, rz - 8f)
                            Matrix.scaleM(tempMat, 0, 4.6f, 2.8f, 4.2f)
                            drawColorMesh(meshes.sphere, tempMat, rockRgb, 1f, 0f)
                        }
                        if (h % 3 == 0) {
                            // Desert/hill tree
                            val tx = rx - 10f
                            val tz = rz + 7f
                            Matrix.setIdentityM(tempMat, 0)
                            Matrix.translateM(tempMat, 0, tx, terrainH - refY + 2.5f, tz)
                            Matrix.scaleM(tempMat, 0, 0.8f, 5.0f, 0.8f)
                            drawColorMesh(meshes.cylinder, tempMat, treeTrunkRgb, 1f, 0f)

                            Matrix.setIdentityM(tempMat, 0)
                            Matrix.translateM(tempMat, 0, tx, terrainH - refY + 6.2f, tz)
                            Matrix.scaleM(tempMat, 0, 4.2f, 4.2f, 4.2f)
                            drawColorMesh(meshes.sphere, tempMat, treeLeafRgb, 1f, 0f)
                        }
                    }
                }
            }
        }
    }

    private fun drawCheckpointBeacon(refX: Double, refZ: Double, refY: Float) {
        val cx = (worldState.checkpointX - refX).toFloat()
        val cz = (worldState.checkpointZ - refZ).toFloat()
        val cy = worldState.getTerrainHeight(worldState.checkpointX, worldState.checkpointZ).toFloat() - refY
        if (abs(cx) > 210f || abs(cz) > 210f) return

        // Tall glowing golden sky pillar so you can spot your next mission from miles away!
        val pulse = 0.55f + 0.25f * sin(timeSec * 4.5f)
        Matrix.setIdentityM(tempMat, 0)
        Matrix.translateM(tempMat, 0, cx, cy + 28f, cz)
        Matrix.scaleM(tempMat, 0, 3.2f, 56f, 3.2f)
        drawColorMesh(meshes.cylinder, tempMat, goldRgb, 0.26f, pulse)

        // Floating rotating golden pickup ring/crystal
        Matrix.setIdentityM(tempMat, 0)
        Matrix.translateM(tempMat, 0, cx, cy + 2.8f + sin(timeSec * 4f) * 0.4f, cz)
        Matrix.rotateM(tempMat, 0, timeSec * 120f, 0f, 1f, 0f)
        Matrix.scaleM(tempMat, 0, 2.2f, 2.2f, 2.2f)
        drawColorMesh(meshes.octahedron, tempMat, goldRgb, 0.92f, 0.95f)
    }

    private fun drawParticles(refX: Double, refZ: Double, refY: Float) {
        for (p in worldState.particles) {
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            Matrix.setIdentityM(tempMat, 0)
            Matrix.translateM(tempMat, 0, (p.x - refX).toFloat(), p.y - refY, (p.z - refZ).toFloat())
            val s = p.size * (0.5f + alpha)
            Matrix.scaleM(tempMat, 0, s, s, s)
            drawColorMesh(meshes.cube, tempMat, p.rgb, alpha * 0.85f, 0.55f)
        }
    }

    private fun drawSkyBackdrop(theme: WorldTheme) {
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glUseProgram(skyProgram)
        GLES20.glUniform3fv(skyTopLoc, 1, theme.skyTopRgb, 0)
        GLES20.glUniform3fv(skyMidLoc, 1, theme.skyMidRgb, 0)
        GLES20.glUniform3fv(skyHorLoc, 1, theme.skyHorizonRgb, 0)
        GLES20.glUniform3fv(skySunLoc, 1, theme.sunRgb, 0)
        GLES20.glUniform2f(skySunPosLoc, 0.5f, 0.62f)

        GLES20.glEnableVertexAttribArray(skyPosLoc)
        GLES20.glVertexAttribPointer(skyPosLoc, 2, GLES20.GL_FLOAT, false, 0, meshes.skyQuadBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(skyPosLoc)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    }

    private fun drawColorMesh(
        mesh: MeshData,
        modelMatrix: FloatArray,
        rgb: FloatArray,
        alpha: Float,
        emissive: Float
    ) {
        GLES20.glUseProgram(colorProgram)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(cMvpLoc, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(cModelLoc, 1, false, modelMatrix, 0)
        GLES20.glUniform4f(cColorLoc, rgb[0], rgb[1], rgb[2], alpha)
        GLES20.glUniform1f(cEmissiveLoc, emissive)

        GLES20.glEnableVertexAttribArray(cPosLoc)
        GLES20.glVertexAttribPointer(cPosLoc, 3, GLES20.GL_FLOAT, false, 0, mesh.positionBuffer)
        GLES20.glEnableVertexAttribArray(cNorLoc)
        GLES20.glVertexAttribPointer(cNorLoc, 3, GLES20.GL_FLOAT, false, 0, mesh.normalBuffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)

        GLES20.glDisableVertexAttribArray(cPosLoc)
        GLES20.glDisableVertexAttribArray(cNorLoc)
    }

    private fun drawTexturedMesh(
        mesh: MeshData,
        modelMatrix: FloatArray,
        textureId: Int,
        emissive: Float
    ) {
        GLES20.glUseProgram(texProgram)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(tMvpLoc, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(tModelLoc, 1, false, modelMatrix, 0)
        GLES20.glUniform1f(tEmissiveLoc, emissive)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glUniform1i(tSamplerLoc, 0)

        GLES20.glEnableVertexAttribArray(tPosLoc)
        GLES20.glVertexAttribPointer(tPosLoc, 3, GLES20.GL_FLOAT, false, 0, mesh.positionBuffer)
        GLES20.glEnableVertexAttribArray(tNorLoc)
        GLES20.glVertexAttribPointer(tNorLoc, 3, GLES20.GL_FLOAT, false, 0, mesh.normalBuffer)
        GLES20.glEnableVertexAttribArray(tUvLoc)
        GLES20.glVertexAttribPointer(tUvLoc, 2, GLES20.GL_FLOAT, false, 0, mesh.uvBuffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)

        GLES20.glDisableVertexAttribArray(tPosLoc)
        GLES20.glDisableVertexAttribArray(tNorLoc)
        GLES20.glDisableVertexAttribArray(tUvLoc)
    }

    private fun uploadStaticWorldTextures() {
        signTextureIds[0] = WorldTextures.uploadBitmapToTexture(
            WorldTextures.createBuildingSignTexture("RAJNISH JOSHI", "TOWER HQ", "#0D1B3E", "#19376D", "#FFD54F")
        )
        signTextureIds[1] = WorldTextures.uploadBitmapToTexture(
            WorldTextures.createBuildingSignTexture("RAJNISH JOSHI", "MEGA PLAZA", "#3A0CA3", "#7209B7", "#00E5FF")
        )
        signTextureIds[2] = WorldTextures.uploadBitmapToTexture(
            WorldTextures.createBuildingSignTexture("RAJNISH JOSHI", "MOTORS 3D", "#8A1C14", "#D62828", "#FFD166")
        )
        signTextureIds[3] = WorldTextures.uploadBitmapToTexture(
            WorldTextures.createBuildingSignTexture("RAJNISH JOSHI", "CITY MALL", "#0B3B38", "#0F766E", "#2EE6A6")
        )
        lastWindowNight = worldTheme.isNight
        windowTextureId = WorldTextures.uploadBitmapToTexture(
            WorldTextures.createWindowFacadeTexture(worldTheme.isNight)
        )
    }

    private fun reloadAvatarTexturesIfNeeded(force: Boolean) {
        val cfg = avatarConfig
        if (force || cfg.faceVersion != lastFaceVersion || cfg.skinTone.name != lastSkinKey) {
            lastFaceVersion = cfg.faceVersion
            lastSkinKey = cfg.skinTone.name
            val faceBmp = AvatarTextureHelper.loadFaceTextureBitmap(context, customFaceFile, cfg.skinTone)
            val palette = AvatarTextureHelper.sampleFacePalette(faceBmp, cfg.skinTone)
            sampledSkinRgb = palette.skinRgb
            sampledHairRgb = palette.hairRgb
            if (faceTextureId != 0) GLES20.glDeleteTextures(1, intArrayOf(faceTextureId), 0)
            faceTextureId = WorldTextures.uploadBitmapToTexture(faceBmp)
        }
        if (force || cfg.outfit != lastOutfitKey || cfg.playerName != lastShirtName) {
            lastOutfitKey = cfg.outfit
            lastShirtName = cfg.playerName
            val shirtBmp = WorldTextures.createShirtTexture(cfg.outfit, cfg.playerName)
            if (shirtTextureId != 0) GLES20.glDeleteTextures(1, intArrayOf(shirtTextureId), 0)
            shirtTextureId = WorldTextures.uploadBitmapToTexture(shirtBmp)
        }
    }

    private fun setupPrograms() {
        skyProgram = Shaders.compileProgram(Shaders.SKY_VS, Shaders.SKY_FS)
        skyPosLoc = GLES20.glGetAttribLocation(skyProgram, "aPosition")
        skyTopLoc = GLES20.glGetUniformLocation(skyProgram, "uTopColor")
        skyMidLoc = GLES20.glGetUniformLocation(skyProgram, "uMidColor")
        skyHorLoc = GLES20.glGetUniformLocation(skyProgram, "uHorizonColor")
        skySunLoc = GLES20.glGetUniformLocation(skyProgram, "uSunColor")
        skySunPosLoc = GLES20.glGetUniformLocation(skyProgram, "uSunPos")

        colorProgram = Shaders.compileProgram(Shaders.LIT_COLOR_VS, Shaders.LIT_COLOR_FS)
        cMvpLoc = GLES20.glGetUniformLocation(colorProgram, "uMVPMatrix")
        cModelLoc = GLES20.glGetUniformLocation(colorProgram, "uModelMatrix")
        cPosLoc = GLES20.glGetAttribLocation(colorProgram, "aPosition")
        cNorLoc = GLES20.glGetAttribLocation(colorProgram, "aNormal")
        cColorLoc = GLES20.glGetUniformLocation(colorProgram, "uColor")
        cLightLoc = GLES20.glGetUniformLocation(colorProgram, "uLightDir")
        cFogColorLoc = GLES20.glGetUniformLocation(colorProgram, "uFogColor")
        cFogStartLoc = GLES20.glGetUniformLocation(colorProgram, "uFogStart")
        cFogEndLoc = GLES20.glGetUniformLocation(colorProgram, "uFogEnd")
        cEmissiveLoc = GLES20.glGetUniformLocation(colorProgram, "uEmissive")

        texProgram = Shaders.compileProgram(Shaders.LIT_TEX_VS, Shaders.LIT_TEX_FS)
        tMvpLoc = GLES20.glGetUniformLocation(texProgram, "uMVPMatrix")
        tModelLoc = GLES20.glGetUniformLocation(texProgram, "uModelMatrix")
        tPosLoc = GLES20.glGetAttribLocation(texProgram, "aPosition")
        tNorLoc = GLES20.glGetAttribLocation(texProgram, "aNormal")
        tUvLoc = GLES20.glGetAttribLocation(texProgram, "aTexCoord")
        tSamplerLoc = GLES20.glGetUniformLocation(texProgram, "uTexture")
        tLightLoc = GLES20.glGetUniformLocation(texProgram, "uLightDir")
        tFogColorLoc = GLES20.glGetUniformLocation(texProgram, "uFogColor")
        tFogStartLoc = GLES20.glGetUniformLocation(texProgram, "uFogStart")
        tFogEndLoc = GLES20.glGetUniformLocation(texProgram, "uFogEnd")
        tEmissiveLoc = GLES20.glGetUniformLocation(texProgram, "uEmissive")
    }
}
