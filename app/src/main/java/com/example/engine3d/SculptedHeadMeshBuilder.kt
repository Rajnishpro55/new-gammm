package com.example.engine3d

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Generates an anatomically sculpted 3D human head mesh (smooth normals + real depth relief for
 * brow ridge, recessed eye sockets, eyeball curvature, projecting nose bridge/tip/nostrils,
 * cheekbones, upper/lower lips, mouth crease, chin, and tapered jaw) UV-mapped cleanly onto the
 * cleaned portrait texture.
 */
object SculptedHeadMeshBuilder {

    // Normalized proportions of the sculpted head (unit height ~ 1.0)
    private const val STACKS = 38
    private const val SLICES = 46

    fun buildHeadMesh(): MeshData {
        // Compute grid of displaced 3D vertices first so we can derive smooth averaged normals.
        val rows = STACKS + 1
        val cols = SLICES + 1
        val vx = Array(rows) { FloatArray(cols) }
        val vy = Array(rows) { FloatArray(cols) }
        val vz = Array(rows) { FloatArray(cols) }
        val tu = Array(rows) { FloatArray(cols) }
        val tv = Array(rows) { FloatArray(cols) }

        for (i in 0..STACKS) {
            // phi: 0 (top crown) -> PI (bottom chin/neck base)
            val phi = Math.PI * i / STACKS
            val sinPhi = sin(phi).toFloat()
            val cosPhi = cos(phi).toFloat()

            for (j in 0..SLICES) {
                // theta: 0 at +Z (straight forward nose), counter-clockwise around +Y
                val theta = 2.0 * Math.PI * j / SLICES
                val sinTh = sin(theta).toFloat()
                val cosTh = cos(theta).toFloat()

                // Unit sphere direction (+Z is face front)
                val sx = sinPhi * sinTh
                val sy = cosPhi
                val sz = sinPhi * cosTh

                // Base cranial/egg silhouette (narrower chin, wider temples/cranium, rounded occiput)
                val jawTaper = if (sy < 0f) {
                    val t = (-sy).coerceIn(0f, 1f)
                    // Narrow jaw smoothly toward chin, steeper taper on front face side
                    1f - (0.34f * t * t + 0.08f * t)
                } else {
                    val t = sy.coerceIn(0f, 1f)
                    // Slight fullness at temples
                    1f + 0.04f * sin(t * Math.PI.toFloat())
                }

                // Slightly flatten forehead side and deepen back of cranium
                val depthScale = when {
                    sy > 0.15f && sz < 0f -> 0.46f // Fuller back skull
                    sy < -0.25f && sz < 0f -> 0.34f // Taper under back neck base
                    else -> 0.43f
                }

                var x = sx * 0.405f * jawTaper
                var y = sy * 0.505f
                var z = sz * depthScale

                // Slightly elongate chin downward on front face
                if (sy < -0.35f && sz > 0f) {
                    val chinFactor = ((-sy - 0.35f) / 0.65f).coerceIn(0f, 1f) * sz.coerceIn(0f, 1f)
                    y -= chinFactor * 0.032f
                }

                // Slight flattening of cheek planes so side profile reads unmistakably human
                val frontMask = smoothstep(0.05f, 0.55f, sz)
                if (frontMask > 0f) {
                    // Normalized face coordinates in [-1, 1] range matched to cleaned square face photo
                    val fx = x / 0.405f
                    val fy = y / 0.505f

                    var reliefZ = 0f

                    // 1. Forehead slight fullness
                    reliefZ += 0.018f * gauss2D(fx, fy, 0f, 0.56f, 0.58f, 0.24f)

                    // 2. Brow ridge (distinct slight overhang above eyes, gentle dip at glabella)
                    val browL = gauss2D(fx, fy, -0.34f, 0.30f, 0.24f, 0.08f)
                    val browR = gauss2D(fx, fy, 0.34f, 0.30f, 0.24f, 0.08f)
                    val glabella = gauss2D(fx, fy, 0f, 0.29f, 0.14f, 0.09f)
                    reliefZ += 0.030f * (browL + browR) + 0.014f * glabella

                    // 3. Recessed eye sockets (gives real depth under brows!)
                    val socketL = gauss2D(fx, fy, -0.34f, 0.17f, 0.21f, 0.12f)
                    val socketR = gauss2D(fx, fy, 0.34f, 0.17f, 0.21f, 0.12f)
                    reliefZ -= 0.052f * (socketL + socketR)

                    // 4. Rounded eyeballs inside the sockets (subtle convex bulge!)
                    val eyeL = gauss2D(fx, fy, -0.34f, 0.17f, 0.115f, 0.072f)
                    val eyeR = gauss2D(fx, fy, 0.34f, 0.17f, 0.115f, 0.072f)
                    reliefZ += 0.036f * (eyeL + eyeR)

                    // 5. Nose bridge (starts between eyes, projects crisply forward)
                    val bridgeMask = smoothstep(-0.18f, 0.02f, fy) * (1f - smoothstep(0.24f, 0.38f, fy))
                    val bridgeHeight = bridgeMask * (1f - ((fy + 0.16f) / 0.56f).coerceIn(0f, 1f) * 0.45f)
                    reliefZ += 0.075f * bridgeHeight * exp(-((fx / 0.105f) * (fx / 0.105f)))

                    // 6. Nose tip (most prominent forward 3D point on the face!)
                    reliefZ += 0.125f * gauss2D(fx, fy, 0f, -0.14f, 0.105f, 0.095f)

                    // 7. Nostril wings (alae) + underside nostril tuck
                    val alaL = gauss2D(fx, fy, -0.14f, -0.18f, 0.082f, 0.068f)
                    val alaR = gauss2D(fx, fy, 0.14f, -0.18f, 0.082f, 0.068f)
                    reliefZ += 0.056f * (alaL + alaR)
                    val nostrilUnderL = gauss2D(fx, fy, -0.075f, -0.245f, 0.055f, 0.032f)
                    val nostrilUnderR = gauss2D(fx, fy, 0.075f, -0.245f, 0.055f, 0.032f)
                    reliefZ -= 0.024f * (nostrilUnderL + nostrilUnderR)

                    // 8. Cheekbones (zygomatic fullness catching rim/sunlight)
                    val cheekBoneL = gauss2D(fx, fy, -0.44f, -0.04f, 0.23f, 0.15f)
                    val cheekBoneR = gauss2D(fx, fy, 0.44f, -0.04f, 0.23f, 0.15f)
                    reliefZ += 0.034f * (cheekBoneL + cheekBoneR)

                    // 9. Lower cheeks soft roundness
                    val lowerCheekL = gauss2D(fx, fy, -0.40f, -0.34f, 0.24f, 0.20f)
                    val lowerCheekR = gauss2D(fx, fy, 0.40f, -0.34f, 0.24f, 0.20f)
                    reliefZ += 0.018f * (lowerCheekL + lowerCheekR)

                    // 10. Philtrum groove & mouth/lips sculpting
                    reliefZ -= 0.012f * gauss2D(fx, fy, 0f, -0.32f, 0.055f, 0.055f)
                    val upperLip = gauss2D(fx, fy, 0f, -0.40f, 0.18f, 0.048f)
                    val mouthCrease = gauss2D(fx, fy, 0f, -0.445f, 0.21f, 0.025f)
                    val lowerLip = gauss2D(fx, fy, 0f, -0.49f, 0.165f, 0.052f)
                    reliefZ += 0.038f * upperLip - 0.028f * mouthCrease + 0.042f * lowerLip

                    // Slight mouth corner dimples
                    reliefZ -= 0.016f * gauss2D(fx, fy, -0.23f, -0.445f, 0.06f, 0.045f)
                    reliefZ -= 0.016f * gauss2D(fx, fy, 0.23f, -0.445f, 0.06f, 0.045f)

                    // 11. Chin hollow + distinct rounded 3D chin
                    reliefZ -= 0.022f * gauss2D(fx, fy, 0f, -0.58f, 0.17f, 0.065f)
                    reliefZ += 0.050f * gauss2D(fx, fy, 0f, -0.71f, 0.19f, 0.13f)

                    // 12. Subtle jawline push outward for crisp GTA character jaw definition
                    val jawL = gauss2D(fx, fy, -0.54f, -0.52f, 0.18f, 0.18f)
                    val jawR = gauss2D(fx, fy, 0.54f, -0.52f, 0.18f, 0.18f)
                    x += (-0.016f * jawL + 0.016f * jawR) * frontMask

                    z += reliefZ * frontMask
                    // Slight vertical droop on nose tip for realistic profile silhouette
                    y -= 0.014f * gauss2D(fx, fy, 0f, -0.14f, 0.11f, 0.09f) * frontMask
                }

                vx[i][j] = x
                vy[i][j] = y
                vz[i][j] = z

                // Planar-curved UV projection aligned to cleaned 512x512 portrait:
                // Center of face maps directly to (0.5, 0.5); sides wrap smoothly to skin border
                val uRaw = 0.5f + (x / 0.80f)
                val vRaw = 0.5f - (y / 0.96f)
                if (sz >= -0.05f) {
                    tu[i][j] = uRaw.coerceIn(0.02f, 0.98f)
                    tv[i][j] = vRaw.coerceIn(0.02f, 0.98f)
                } else {
                    // Back of head samples clean edge pixels (skin/hair tone) — no mirrored double face!
                    val backU = if (x >= 0f) 0.96f else 0.04f
                    val backV = (0.5f - (y / 0.96f)).coerceIn(0.18f, 0.82f)
                    tu[i][j] = backU
                    tv[i][j] = backV
                }
            }
        }

        // Accumulate smooth averaged normals per grid vertex
        val nx = Array(rows) { FloatArray(cols) }
        val ny = Array(rows) { FloatArray(cols) }
        val nz = Array(rows) { FloatArray(cols) }

        fun accumulateTriNormal(
            r0: Int, c0: Int,
            r1: Int, c1: Int,
            r2: Int, c2: Int
        ) {
            val ux = vx[r1][c1] - vx[r0][c0]
            val uy = vy[r1][c1] - vy[r0][c0]
            val uz = vz[r1][c1] - vz[r0][c0]
            val wx = vx[r2][c2] - vx[r0][c0]
            val wy = vy[r2][c2] - vy[r0][c0]
            val wz = vz[r2][c2] - vz[r0][c0]
            val fnx = uy * wz - uz * wy
            val fny = uz * wx - ux * wz
            val fnz = ux * wy - uy * wx
            nx[r0][c0] += fnx; ny[r0][c0] += fny; nz[r0][c0] += fnz
            nx[r1][c1] += fnx; ny[r1][c1] += fny; nz[r1][c1] += fnz
            nx[r2][c2] += fnx; ny[r2][c2] += fny; nz[r2][c2] += fnz
        }

        for (i in 0 until STACKS) {
            for (j in 0 until SLICES) {
                accumulateTriNormal(i, j, i + 1, j, i + 1, j + 1)
                accumulateTriNormal(i, j, i + 1, j + 1, i, j + 1)
            }
        }

        // Stitch seam normals between col 0 and col SLICES so there's no lighting line at back
        for (i in 0..STACKS) {
            val ax = nx[i][0] + nx[i][SLICES]
            val ay = ny[i][0] + ny[i][SLICES]
            val az = nz[i][0] + nz[i][SLICES]
            nx[i][0] = ax; ny[i][0] = ay; nz[i][0] = az
            nx[i][SLICES] = ax; ny[i][SLICES] = ay; nz[i][SLICES] = az
        }

        // Normalize all normals
        for (i in 0..STACKS) {
            for (j in 0..SLICES) {
                val len = sqrt(nx[i][j] * nx[i][j] + ny[i][j] * ny[i][j] + nz[i][j] * nz[i][j])
                if (len > 1e-6f) {
                    nx[i][j] /= len
                    ny[i][j] /= len
                    nz[i][j] /= len
                } else {
                    nx[i][j] = 0f; ny[i][j] = 1f; nz[i][j] = 0f
                }
            }
        }

        val triCount = STACKS * SLICES * 2
        val positions = FloatArray(triCount * 9)
        val normals = FloatArray(triCount * 9)
        val uvs = FloatArray(triCount * 6)
        var pIdx = 0
        var uIdx = 0

        fun emit(r: Int, c: Int) {
            positions[pIdx] = vx[r][c]
            positions[pIdx + 1] = vy[r][c]
            positions[pIdx + 2] = vz[r][c]
            normals[pIdx] = nx[r][c]
            normals[pIdx + 1] = ny[r][c]
            normals[pIdx + 2] = nz[r][c]
            pIdx += 3
            uvs[uIdx] = tu[r][c]
            uvs[uIdx + 1] = tv[r][c]
            uIdx += 2
        }

        for (i in 0 until STACKS) {
            for (j in 0 until SLICES) {
                // Outward-facing CCW winding
                emit(i, j)
                emit(i + 1, j)
                emit(i + 1, j + 1)

                emit(i, j)
                emit(i + 1, j + 1)
                emit(i, j + 1)
            }
        }

        return MeshData(positions, normals, uvs)
    }

    /**
     * Sculpted 3D hair shell matching the cranial dome, tapering cleanly around the forehead
     * hairline, dipping at the temples & sideburns, and wrapping down the back of the head.
     */
    fun buildHairCapMesh(): MeshData {
        val hStacks = 20
        val hSlices = 36
        val rows = hStacks + 1
        val cols = hSlices + 1
        val vx = Array(rows) { FloatArray(cols) }
        val vy = Array(rows) { FloatArray(cols) }
        val vz = Array(rows) { FloatArray(cols) }
        val nx = Array(rows) { FloatArray(cols) }
        val ny = Array(rows) { FloatArray(cols) }
        val nz = Array(rows) { FloatArray(cols) }
        val includeQuad = Array(hStacks) { BooleanArray(hSlices) }

        for (i in 0..hStacks) {
            val phi = Math.PI * i / hStacks
            val sinPhi = sin(phi).toFloat()
            val cosPhi = cos(phi).toFloat()

            for (j in 0..hSlices) {
                val theta = 2.0 * Math.PI * j / hSlices
                val sinTh = sin(theta).toFloat()
                val cosTh = cos(theta).toFloat()

                val sx = sinPhi * sinTh
                val sy = cosPhi
                val sz = sinPhi * cosTh

                // Subtle organic wave tufts so hair looks sculpted, not a plain plastic helmet
                val tuft = 0.012f * sin(theta * 9.0).toFloat() * smoothstep(0.1f, 0.8f, sinPhi) +
                    0.010f * cos(phi * 7.0 + theta * 5.0).toFloat()

                val rx = 0.432f + tuft + (if (sy > 0.2f) 0.012f else 0f)
                val ry = 0.532f + tuft + (if (sy > 0.4f && sz > 0f) 0.024f else 0f)
                val rz = 0.468f + tuft

                vx[i][j] = sx * rx
                vy[i][j] = sy * ry + 0.018f
                vz[i][j] = sz * rz - 0.024f

                val len = sqrt(sx * sx + sy * sy + sz * sz).coerceAtLeast(1e-5f)
                nx[i][j] = sx / len
                ny[i][j] = sy / len
                nz[i][j] = sz / len
            }
        }

        // Hairline mask: covers full crown, temples, sideburns & back neck; keeps face & ears open!
        var triCount = 0
        for (i in 0 until hStacks) {
            for (j in 0 until hSlices) {
                val cy = (vy[i][j] + vy[i + 1][j] + vy[i][j + 1] + vy[i + 1][j + 1]) * 0.25f
                val cz = (vz[i][j] + vz[i + 1][j] + vz[i][j + 1] + vz[i + 1][j + 1]) * 0.25f
                val cx = abs((vx[i][j] + vx[i + 1][j] + vx[i][j + 1] + vx[i + 1][j + 1]) * 0.25f)

                val minY = when {
                    cz > 0.22f -> 0.305f - 0.045f * smoothstep(0.18f, 0.36f, cx) // Forehead hairline
                    cz > 0.00f -> 0.16f - 0.14f * smoothstep(0.28f, 0.40f, cx) // Temple / sideburn dip
                    else -> -0.24f // Back of head hair coverage down toward nape
                }
                // Carve slight arch right over ears
                val overEar = cz in -0.10f..0.14f && cx > 0.34f && cy < 0.14f
                val keep = cy > minY && !overEar
                includeQuad[i][j] = keep
                if (keep) triCount += 2
            }
        }

        val positions = FloatArray(triCount * 9)
        val normals = FloatArray(triCount * 9)
        var pIdx = 0

        fun emit(r: Int, c: Int) {
            positions[pIdx] = vx[r][c]
            positions[pIdx + 1] = vy[r][c]
            positions[pIdx + 2] = vz[r][c]
            normals[pIdx] = nx[r][c]
            normals[pIdx + 1] = ny[r][c]
            normals[pIdx + 2] = nz[r][c]
            pIdx += 3
        }

        for (i in 0 until hStacks) {
            for (j in 0 until hSlices) {
                if (!includeQuad[i][j]) continue
                emit(i, j)
                emit(i + 1, j)
                emit(i + 1, j + 1)

                emit(i, j)
                emit(i + 1, j + 1)
                emit(i, j + 1)
            }
        }

        return MeshData(positions, normals)
    }

    private fun gauss2D(x: Float, y: Float, cx: Float, cy: Float, sx: Float, sy: Float): Float {
        val dx = (x - cx) / sx
        val dy = (y - cy) / sy
        return exp(-(dx * dx + dy * dy))
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
