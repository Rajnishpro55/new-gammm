package com.example.engine3d

import android.opengl.Matrix
import com.example.model.VehicleKind
import kotlin.math.abs
import kotlin.math.sin

class Vehicle3DRenderer(
    private val meshes: MeshLibrary,
    private val drawMesh: (MeshData, FloatArray, FloatArray, Float, Float) -> Unit
) {
    private val rootMat = FloatArray(16)
    private val partMat = FloatArray(16)

    private val tireRgb = floatArrayOf(0.08f, 0.09f, 0.12f)
    private val rimRgb = floatArrayOf(0.84f, 0.88f, 0.94f)
    private val glassRgb = floatArrayOf(0.14f, 0.26f, 0.42f)
    private val headlightRgb = floatArrayOf(1.00f, 0.96f, 0.78f)
    private val taillightRgb = floatArrayOf(1.00f, 0.16f, 0.22f)
    private val nitroFlameRgb = floatArrayOf(0.08f, 0.86f, 1.00f)
    private val shadowRgb = floatArrayOf(0.02f, 0.03f, 0.06f)

    fun drawVehicle(
        kind: VehicleKind,
        relX: Float,
        relY: Float,
        relZ: Float,
        yawDeg: Float,
        pitchDeg: Float,
        steerAngleDeg: Float,
        wheelSpinDeg: Float,
        isBraking: Boolean,
        isNitro: Boolean,
        isNight: Boolean,
        timeSec: Float,
        bodyOverrideRgb: FloatArray? = null
    ) {
        val bodyRgb = bodyOverrideRgb ?: kind.bodyRgb
        val accentRgb = kind.accentRgb
        val isSuv = kind == VehicleKind.OFFROAD_4X4
        val width = if (isSuv) 2.38f else 2.26f
        val length = if (isSuv) 4.95f else 4.65f
        val chassisY = if (isSuv) 0.95f else 0.62f
        val wheelRadius = if (isSuv) 0.60f else 0.44f

        // Ground shadow
        Matrix.setIdentityM(partMat, 0)
        Matrix.translateM(partMat, 0, relX, relY.coerceAtLeast(0f) * 0.1f + 0.04f, relZ)
        Matrix.rotateM(partMat, 0, yawDeg, 0f, 1f, 0f)
        Matrix.scaleM(partMat, 0, width * 1.18f, 0.02f, length * 1.08f)
        drawMesh(meshes.cube, partMat, shadowRgb, 0.36f, 1f)

        // Root car matrix (+Z is forward in local vehicle space)
        Matrix.setIdentityM(rootMat, 0)
        Matrix.translateM(rootMat, 0, relX, relY, relZ)
        Matrix.rotateM(rootMat, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(rootMat, 0, pitchDeg, 1f, 0f, 0f)

        // Lower chassis body
        Matrix.translateM(partMat, 0, rootMat, 0, 0f, chassisY, 0f)
        Matrix.scaleM(partMat, 0, width, if (isSuv) 0.88f else 0.62f, length)
        drawMesh(meshes.cube, partMat, bodyRgb, 1f, 0.05f)

        // Sporty hood stripe
        Matrix.translateM(partMat, 0, rootMat, 0, 0f, chassisY + (if (isSuv) 0.46f else 0.33f), 0.15f)
        Matrix.scaleM(partMat, 0, 0.46f, 0.05f, length * 0.86f)
        drawMesh(meshes.cube, partMat, accentRgb, 1f, 0.35f)

        // Cabin greenhouse
        Matrix.translateM(partMat, 0, rootMat, 0, 0f, chassisY + (if (isSuv) 0.80f else 0.56f), if (isSuv) -0.25f else -0.18f)
        Matrix.scaleM(partMat, 0, width * 0.84f, if (isSuv) 0.82f else 0.56f, if (isSuv) 2.85f else 2.25f)
        drawMesh(meshes.cube, partMat, glassRgb, 0.94f, 0.18f)

        // Roof panel
        Matrix.translateM(partMat, 0, rootMat, 0, 0f, chassisY + (if (isSuv) 1.24f else 0.86f), if (isSuv) -0.25f else -0.18f)
        Matrix.scaleM(partMat, 0, width * 0.80f, 0.10f, if (isSuv) 2.60f else 1.85f)
        drawMesh(meshes.cube, partMat, bodyRgb, 1f, 0.08f)

        // Off-road roof lightbar OR Supercar rear spoiler!
        if (isSuv) {
            Matrix.translateM(partMat, 0, rootMat, 0, 0f, chassisY + 1.38f, 0.85f)
            Matrix.scaleM(partMat, 0, width * 0.72f, 0.14f, 0.18f)
            drawMesh(meshes.cube, partMat, headlightRgb, 1f, if (isNight) 1.0f else 0.65f)
        } else {
            // Sleek rear GT spoiler wing
            for (sx in floatArrayOf(-0.68f, 0.68f)) {
                Matrix.translateM(partMat, 0, rootMat, 0, sx, chassisY + 0.50f, -length * 0.44f)
                Matrix.scaleM(partMat, 0, 0.12f, 0.42f, 0.24f)
                drawMesh(meshes.cube, partMat, tireRgb, 1f, 0f)
            }
            Matrix.translateM(partMat, 0, rootMat, 0, 0f, chassisY + 0.70f, -length * 0.46f)
            Matrix.scaleM(partMat, 0, width * 0.96f, 0.08f, 0.48f)
            drawMesh(meshes.cube, partMat, accentRgb, 1f, 0.42f)
        }

        // Front headlights (+Z)
        for (sx in floatArrayOf(-width * 0.34f, width * 0.34f)) {
            Matrix.translateM(partMat, 0, rootMat, 0, sx, chassisY + 0.05f, length * 0.505f)
            Matrix.scaleM(partMat, 0, 0.46f, 0.18f, 0.08f)
            drawMesh(meshes.cube, partMat, headlightRgb, 1f, if (isNight) 1.0f else 0.78f)
        }

        // Rear taillights (-Z)
        val tailGlow = if (isBraking) 1.0f else 0.62f
        for (sx in floatArrayOf(-width * 0.34f, width * 0.34f)) {
            Matrix.translateM(partMat, 0, rootMat, 0, sx, chassisY + 0.08f, -length * 0.505f)
            Matrix.scaleM(partMat, 0, 0.52f, 0.18f, 0.08f)
            drawMesh(meshes.cube, partMat, taillightRgb, 1f, tailGlow)
        }

        // Neon underglow at night or on Drift GT
        if (isNight || kind == VehicleKind.DRIFT_GT) {
            Matrix.translateM(partMat, 0, rootMat, 0, 0f, 0.12f, 0f)
            Matrix.scaleM(partMat, 0, width * 0.96f, 0.04f, length * 0.84f)
            drawMesh(meshes.cube, partMat, accentRgb, 0.42f, 1.0f)
        }

        // Nitro Boost twin flames!
        if (isNitro) {
            val len = 1.4f + abs(sin(timeSec * 36f)) * 0.85f
            for (sx in floatArrayOf(-0.42f, 0.42f)) {
                Matrix.translateM(partMat, 0, rootMat, 0, sx, chassisY - 0.14f, -length * 0.52f - len * 0.4f)
                Matrix.scaleM(partMat, 0, 0.24f, 0.22f, len)
                drawMesh(meshes.octahedron, partMat, nitroFlameRgb, 0.92f, 1.0f)
            }
        }

        // 4 spinning 3D wheels with steering turn on front pair
        val wx = width * 0.52f
        val wzFront = length * 0.32f
        val wzRear = -length * 0.32f
        val wheelThickness = if (isSuv) 0.42f else 0.32f

        for (isFront in booleanArrayOf(true, false)) {
            val wz = if (isFront) wzFront else wzRear
            for (side in floatArrayOf(-1f, 1f)) {
                Matrix.translateM(partMat, 0, rootMat, 0, side * wx, wheelRadius, wz)
                if (isFront) {
                    Matrix.rotateM(partMat, 0, steerAngleDeg, 0f, 1f, 0f)
                }
                Matrix.rotateM(partMat, 0, wheelSpinDeg, 1f, 0f, 0f)
                Matrix.rotateM(partMat, 0, 90f, 0f, 0f, 1f)
                Matrix.scaleM(partMat, 0, wheelRadius * 2f, wheelThickness, wheelRadius * 2f)
                drawMesh(meshes.cylinder, partMat, tireRgb, 1f, 0f)

                // Alloy rim hub
                Matrix.translateM(partMat, 0, rootMat, 0, side * (wx + wheelThickness * 0.46f), wheelRadius, wz)
                if (isFront) {
                    Matrix.rotateM(partMat, 0, steerAngleDeg, 0f, 1f, 0f)
                }
                Matrix.rotateM(partMat, 0, 90f, 0f, 0f, 1f)
                Matrix.scaleM(partMat, 0, wheelRadius * 1.15f, 0.08f, wheelRadius * 1.15f)
                drawMesh(meshes.cylinder, partMat, rimRgb, 1f, 0.25f)
            }
        }
    }
}
