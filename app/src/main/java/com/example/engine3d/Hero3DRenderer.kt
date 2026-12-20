package com.example.engine3d

import android.opengl.Matrix
import com.example.model.AccessoryStyle
import com.example.model.AvatarConfig
import com.example.model.AvatarPose
import kotlin.math.abs
import kotlin.math.sin

class Hero3DRenderer(
    private val meshes: MeshLibrary,
    private val drawMesh: (MeshData, FloatArray, FloatArray, Float, Float) -> Unit,
    private val drawTextured: (MeshData, FloatArray, Int, Float) -> Unit
) {
    private val rootMat = FloatArray(16)
    private val bodyMat = FloatArray(16)
    private val headMat = FloatArray(16)
    private val partMat = FloatArray(16)
    private val subMat = FloatArray(16)

    private val whiteRgb = floatArrayOf(0.97f, 0.98f, 1.0f)
    private val hairDarkRgb = floatArrayOf(0.11f, 0.10f, 0.16f)
    private val goldRgb = floatArrayOf(1.0f, 0.84f, 0.22f)
    private val cyanGlowRgb = floatArrayOf(0.05f, 0.94f, 1.0f)
    private val shadowRgb = floatArrayOf(0.03f, 0.03f, 0.08f)

    fun drawHero(
        config: AvatarConfig,
        faceTextureId: Int,
        shirtTextureId: Int,
        relX: Float,
        relY: Float,
        relZ: Float,
        yawDeg: Float,
        timeSec: Float,
        pose: AvatarPose,
        moveSpeedFactor: Float = 0f,
        isJumping: Boolean = false,
        sampledSkinRgb: FloatArray? = null,
        sampledHairRgb: FloatArray? = null
    ) {
        val outfit = config.outfit
        val skin = sampledSkinRgb ?: config.skinTone.rgb
        val hair = sampledHairRgb ?: hairDarkRgb
        val earShadowRgb = floatArrayOf(skin[0] * 0.78f, skin[1] * 0.74f, skin[2] * 0.72f)

        // Soft contact shadow on ground below character
        val shadowScale = (1f - (relY * 0.18f)).coerceIn(0.4f, 1f)
        Matrix.setIdentityM(partMat, 0)
        Matrix.translateM(partMat, 0, relX, 0.04f, relZ)
        Matrix.scaleM(partMat, 0, 1.15f * shadowScale, 0.02f, 0.88f * shadowScale)
        drawMesh(meshes.cylinder, partMat, shadowRgb, 0.34f * shadowScale, 1f)

        var bobY = 0f
        var bodyPitch = 0f
        var bodyTwist = 0f
        var leftLeg = 0f
        var rightLeg = 0f
        var leftArm = 0f
        var rightArm = 0f
        var rightArmRoll = 0f
        var leftArmRoll = 0f
        var headPitch = 0f
        var headYaw = 0f

        when {
            isJumping || pose == AvatarPose.JUMP -> {
                val p = if (pose == AvatarPose.JUMP) abs(sin(timeSec * 3.8f)) else 0.7f
                bobY = if (pose == AvatarPose.JUMP) p * 0.58f else 0f
                bodyPitch = 12f
                leftLeg = -44f
                rightLeg = 32f
                leftArm = -112f
                rightArm = -98f
                leftArmRoll = 20f
                rightArmRoll = -20f
            }
            pose == AvatarPose.RUN || moveSpeedFactor > 0.08f -> {
                val amp = if (pose == AvatarPose.RUN) 1f else moveSpeedFactor.coerceIn(0.25f, 1f)
                val freq = 8f + amp * 5.5f
                val s = sin(timeSec * freq)
                bobY = abs(s) * 0.13f * amp
                bodyPitch = 10f * amp
                bodyTwist = s * 8f * amp
                leftLeg = s * 46f * amp
                rightLeg = -s * 46f * amp
                leftArm = -s * 48f * amp
                rightArm = s * 48f * amp
            }
            pose == AvatarPose.WAVE -> {
                bobY = sin(timeSec * 3.0f) * 0.04f
                rightArm = -148f
                rightArmRoll = -18f - sin(timeSec * 9.5f) * 24f
                leftArmRoll = 12f
                headYaw = sin(timeSec * 2.2f) * 10f
            }
            pose == AvatarPose.DANCE -> {
                val d = sin(timeSec * 7.2f)
                bobY = abs(d) * 0.16f
                bodyTwist = d * 18f
                leftLeg = d * 22f
                rightLeg = -d * 22f
                leftArm = -90f + d * 42f
                rightArm = -90f - d * 42f
                leftArmRoll = 28f
                rightArmRoll = -28f
                headYaw = -d * 18f
            }
            else -> {
                bobY = sin(timeSec * 2.5f) * 0.03f
                leftArmRoll = 8f + sin(timeSec * 2.2f) * 2f
                rightArmRoll = -8f - sin(timeSec * 2.2f) * 2f
                headYaw = sin(timeSec * 1.3f) * 6f
            }
        }

        // Root transform
        Matrix.setIdentityM(rootMat, 0)
        Matrix.translateM(rootMat, 0, relX, relY + bobY, relZ)
        Matrix.rotateM(rootMat, 0, yawDeg, 0f, 1f, 0f)

        // Torso pivot
        System.arraycopy(rootMat, 0, bodyMat, 0, 16)
        Matrix.translateM(bodyMat, 0, 0f, 0.92f, 0f)
        Matrix.rotateM(bodyMat, 0, bodyPitch, 1f, 0f, 0f)
        Matrix.rotateM(bodyMat, 0, bodyTwist, 0f, 1f, 0f)

        // Torso base
        Matrix.translateM(partMat, 0, bodyMat, 0, 0f, 0.34f, 0f)
        Matrix.scaleM(partMat, 0, 0.74f, 0.78f, 0.42f)
        drawMesh(meshes.cube, partMat, outfit.jacketRgb, 1f, 0f)

        // FRONT SHIRT PRINT ("RAJNISH JOSHI" + "99" sporty blue-white jersey!)
        if (shirtTextureId != 0) {
            Matrix.translateM(partMat, 0, bodyMat, 0, 0f, 0.34f, 0.218f)
            Matrix.scaleM(partMat, 0, 0.73f, 0.76f, 1f)
            drawTextured(meshes.faceQuad, partMat, shirtTextureId, 0.12f)

            // BACK SHIRT PRINT so you also read "RAJNISH JOSHI" while running in 3rd-person GTA cam!
            Matrix.translateM(partMat, 0, bodyMat, 0, 0f, 0.34f, -0.218f)
            Matrix.rotateM(partMat, 0, 180f, 0f, 1f, 0f)
            Matrix.scaleM(partMat, 0, 0.73f, 0.76f, 1f)
            drawTextured(meshes.faceQuad, partMat, shirtTextureId, 0.12f)
        }

        // Waist belt trim
        Matrix.translateM(partMat, 0, bodyMat, 0, 0f, -0.04f, 0f)
        Matrix.scaleM(partMat, 0, 0.72f, 0.11f, 0.40f)
        drawMesh(meshes.cube, partMat, hairDarkRgb, 1f, 0f)

        // Neck (tapered seamlessly underneath sculpted jaw into shirt collar)
        Matrix.translateM(partMat, 0, bodyMat, 0, 0f, 0.77f, -0.02f)
        Matrix.scaleM(partMat, 0, 0.25f, 0.28f, 0.24f)
        drawMesh(meshes.cylinder, partMat, skin, 1f, 0f)

        // Head pivot (true sculpted 3D human head!)
        System.arraycopy(bodyMat, 0, headMat, 0, 16)
        Matrix.translateM(headMat, 0, 0f, 1.25f, 0.01f)
        Matrix.rotateM(headMat, 0, headYaw, 0f, 1f, 0f)
        Matrix.rotateM(headMat, 0, headPitch, 1f, 0f, 0f)

        // Anatomically sculpted 3D head mesh (brow, eye sockets, eyeballs, nose bridge/tip/nostrils,
        // cheekbones, upper/lower lips, chin, jaw) wrapped seamlessly with the cleaned face texture!
        Matrix.translateM(partMat, 0, headMat, 0, 0f, 0f, 0f)
        Matrix.scaleM(partMat, 0, 1.02f, 1.00f, 1.04f)
        if (faceTextureId != 0) {
            drawTextured(meshes.sculptedHead, partMat, faceTextureId, 0.06f)
        } else {
            drawMesh(meshes.sculptedHead, partMat, skin, 1f, 0f)
        }

        // Sculpted 3D Ears (outer helix shell + recessed inner concha cavity) matched to face skin tone
        for (sideSign in floatArrayOf(-1f, 1f)) {
            // Outer ear shell
            Matrix.translateM(partMat, 0, headMat, 0, sideSign * 0.41f, 0.01f, -0.015f)
            Matrix.rotateM(partMat, 0, sideSign * -12f, 0f, 1f, 0f)
            Matrix.rotateM(partMat, 0, sideSign * 8f, 0f, 0f, 1f)
            Matrix.scaleM(partMat, 0, 0.11f, 0.24f, 0.15f)
            drawMesh(meshes.sphere, partMat, skin, 1f, 0f)

            // Inner ear hollow detail for crisp 3D depth from side/front angles
            Matrix.translateM(partMat, 0, headMat, 0, sideSign * 0.425f, 0.01f, 0.015f)
            Matrix.rotateM(partMat, 0, sideSign * -12f, 0f, 1f, 0f)
            Matrix.scaleM(partMat, 0, 0.065f, 0.145f, 0.08f)
            drawMesh(meshes.sphere, partMat, earShadowRgb, 1f, 0f)
        }

        // Sculpted 3D Hair Volume wrapping crown, temples, sideburns & back skull
        Matrix.translateM(partMat, 0, headMat, 0, 0f, 0f, 0f)
        Matrix.scaleM(partMat, 0, 1.02f, 1.00f, 1.04f)
        drawMesh(meshes.sculptedHair, partMat, hair, 1f, 0f)

        drawAccessory(config.accessory, headMat, outfit.accentRgb, outfit.jacketRgb, hair, timeSec)

        // Arms (white sporty sleeves matching Rajnish's blue-white raglan jersey!)
        val sleeveRgb = if (outfit.previewHex == 0xFF1682DA.toInt()) whiteRgb else outfit.jacketRgb
        drawArm(bodyMat, side = -1f, swingX = leftArm, rollZ = leftArmRoll, sleeveRgb = sleeveRgb, accentRgb = outfit.jacketRgb, skinRgb = skin)
        drawArm(bodyMat, side = 1f, swingX = rightArm, rollZ = rightArmRoll, sleeveRgb = sleeveRgb, accentRgb = outfit.jacketRgb, skinRgb = skin)

        // Legs
        drawLeg(rootMat, side = -1f, swingX = leftLeg, pantsRgb = outfit.pantsRgb, shoeRgb = outfit.shoeRgb, accentRgb = outfit.jacketRgb)
        drawLeg(rootMat, side = 1f, swingX = rightLeg, pantsRgb = outfit.pantsRgb, shoeRgb = outfit.shoeRgb, accentRgb = outfit.jacketRgb)
    }

    fun drawPodium(relX: Float, relZ: Float, accentRgb: FloatArray, timeSec: Float) {
        Matrix.setIdentityM(partMat, 0)
        Matrix.translateM(partMat, 0, relX, -0.10f, relZ)
        Matrix.scaleM(partMat, 0, 2.75f, 0.18f, 2.75f)
        drawMesh(meshes.cylinder, partMat, floatArrayOf(0.11f, 0.13f, 0.25f), 1f, 0.1f)

        val pulse = 0.72f + 0.28f * sin(timeSec * 3.5f)
        Matrix.setIdentityM(partMat, 0)
        Matrix.translateM(partMat, 0, relX, 0.0f, relZ)
        Matrix.scaleM(partMat, 0, 2.48f, 0.05f, 2.48f)
        drawMesh(meshes.cylinder, partMat, accentRgb, 1f, pulse)

        Matrix.setIdentityM(partMat, 0)
        Matrix.translateM(partMat, 0, relX, 0.02f, relZ)
        Matrix.scaleM(partMat, 0, 2.26f, 0.04f, 2.26f)
        drawMesh(meshes.cylinder, partMat, floatArrayOf(0.16f, 0.18f, 0.34f), 1f, 0.15f)
    }

    private fun drawArm(
        parent: FloatArray,
        side: Float,
        swingX: Float,
        rollZ: Float,
        sleeveRgb: FloatArray,
        accentRgb: FloatArray,
        skinRgb: FloatArray
    ) {
        System.arraycopy(parent, 0, partMat, 0, 16)
        Matrix.translateM(partMat, 0, side * 0.49f, 0.62f, 0f)
        Matrix.rotateM(partMat, 0, swingX, 1f, 0f, 0f)
        Matrix.rotateM(partMat, 0, rollZ, 0f, 0f, 1f)

        Matrix.translateM(subMat, 0, partMat, 0, 0f, -0.20f, 0f)
        Matrix.scaleM(subMat, 0, 0.22f, 0.42f, 0.22f)
        drawMesh(meshes.cube, subMat, sleeveRgb, 1f, 0f)

        Matrix.translateM(subMat, 0, partMat, 0, 0f, -0.40f, 0f)
        Matrix.scaleM(subMat, 0, 0.21f, 0.09f, 0.21f)
        drawMesh(meshes.cube, subMat, accentRgb, 1f, 0.15f)

        Matrix.translateM(subMat, 0, partMat, 0, 0f, -0.56f, 0.01f)
        Matrix.scaleM(subMat, 0, 0.18f, 0.22f, 0.18f)
        drawMesh(meshes.sphere, subMat, skinRgb, 1f, 0f)
    }

    private fun drawLeg(
        parent: FloatArray,
        side: Float,
        swingX: Float,
        pantsRgb: FloatArray,
        shoeRgb: FloatArray,
        accentRgb: FloatArray
    ) {
        System.arraycopy(parent, 0, partMat, 0, 16)
        Matrix.translateM(partMat, 0, side * 0.19f, 0.86f, 0f)
        Matrix.rotateM(partMat, 0, swingX, 1f, 0f, 0f)

        Matrix.translateM(subMat, 0, partMat, 0, 0f, -0.34f, 0f)
        Matrix.scaleM(subMat, 0, 0.26f, 0.68f, 0.26f)
        drawMesh(meshes.cube, subMat, pantsRgb, 1f, 0f)

        Matrix.translateM(subMat, 0, partMat, 0, 0f, -0.73f, 0.08f)
        Matrix.scaleM(subMat, 0, 0.28f, 0.18f, 0.44f)
        drawMesh(meshes.cube, subMat, shoeRgb, 1f, 0.05f)

        Matrix.translateM(subMat, 0, partMat, 0, 0f, -0.83f, 0.08f)
        Matrix.scaleM(subMat, 0, 0.30f, 0.07f, 0.46f)
        drawMesh(meshes.cube, subMat, accentRgb, 1f, 0.12f)
    }

    private fun drawAccessory(
        style: AccessoryStyle,
        head: FloatArray,
        accentRgb: FloatArray,
        jacketRgb: FloatArray,
        hairRgb: FloatArray,
        timeSec: Float
    ) {
        when (style) {
            AccessoryStyle.HERO_HAIR -> {
                // Soft textured top hair quiff / volume matching the user's real hairstyle
                Matrix.translateM(partMat, 0, head, 0, 0f, 0.45f, 0.06f)
                Matrix.rotateM(partMat, 0, -14f, 1f, 0f, 0f)
                Matrix.scaleM(partMat, 0, 0.78f, 0.22f, 0.70f)
                drawMesh(meshes.sphere, partMat, hairRgb, 1f, 0f)
            }
            AccessoryStyle.CAP -> {
                Matrix.translateM(partMat, 0, head, 0, 0f, 0.36f, -0.02f)
                Matrix.scaleM(partMat, 0, 0.90f, 0.36f, 0.96f)
                drawMesh(meshes.sphere, partMat, jacketRgb, 1f, 0.05f)
                Matrix.translateM(partMat, 0, head, 0, 0f, 0.28f, 0.50f)
                Matrix.rotateM(partMat, 0, 8f, 1f, 0f, 0f)
                Matrix.scaleM(partMat, 0, 0.76f, 0.065f, 0.42f)
                drawMesh(meshes.cube, partMat, accentRgb, 1f, 0.2f)
            }
            AccessoryStyle.SHADES -> {
                // Fitted forward past the sculpted 3D nose bridge & brow ridge with temple arms
                Matrix.translateM(partMat, 0, head, 0, 0f, 0.09f, 0.475f)
                Matrix.scaleM(partMat, 0, 0.74f, 0.16f, 0.07f)
                drawMesh(meshes.cube, partMat, cyanGlowRgb, 0.84f, 0.85f)
                Matrix.translateM(partMat, 0, head, 0, 0f, 0.165f, 0.48f)
                Matrix.scaleM(partMat, 0, 0.80f, 0.05f, 0.08f)
                drawMesh(meshes.cube, partMat, hairDarkRgb, 1f, 0f)
                for (sideSign in floatArrayOf(-1f, 1f)) {
                    Matrix.translateM(partMat, 0, head, 0, sideSign * 0.40f, 0.14f, 0.24f)
                    Matrix.scaleM(partMat, 0, 0.045f, 0.045f, 0.48f)
                    drawMesh(meshes.cube, partMat, hairDarkRgb, 1f, 0f)
                }
            }
            AccessoryStyle.HEADPHONES -> {
                Matrix.translateM(partMat, 0, head, 0, 0f, 0.54f, -0.02f)
                Matrix.scaleM(partMat, 0, 0.92f, 0.12f, 0.18f)
                drawMesh(meshes.sphere, partMat, hairDarkRgb, 1f, 0.1f)
                for (side in floatArrayOf(-0.46f, 0.46f)) {
                    Matrix.translateM(partMat, 0, head, 0, side, 0.02f, -0.01f)
                    Matrix.rotateM(partMat, 0, 90f, 0f, 0f, 1f)
                    Matrix.scaleM(partMat, 0, 0.30f, 0.14f, 0.30f)
                    drawMesh(meshes.cylinder, partMat, hairDarkRgb, 1f, 0f)
                }
            }
            AccessoryStyle.CROWN -> {
                Matrix.translateM(partMat, 0, head, 0, 0f, 0.48f, -0.02f)
                Matrix.scaleM(partMat, 0, 0.78f, 0.18f, 0.82f)
                drawMesh(meshes.cylinder, partMat, goldRgb, 1f, 0.45f)
                for (i in -1..1) {
                    Matrix.translateM(partMat, 0, head, 0, i * 0.24f, 0.65f, 0.28f)
                    Matrix.scaleM(partMat, 0, 0.18f, 0.28f, 0.18f)
                    drawMesh(meshes.octahedron, partMat, goldRgb, 1f, 0.55f)
                }
                val pulse = 0.7f + 0.3f * sin(timeSec * 5f)
                Matrix.translateM(partMat, 0, head, 0, 0f, 0.49f, 0.40f)
                Matrix.scaleM(partMat, 0, 0.14f, 0.14f, 0.09f)
                drawMesh(meshes.octahedron, partMat, cyanGlowRgb, 1f, pulse)
            }
        }
    }
}
