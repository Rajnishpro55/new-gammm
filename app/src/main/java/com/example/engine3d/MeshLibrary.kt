package com.example.engine3d

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class MeshData(
    positions: FloatArray,
    normals: FloatArray,
    uvs: FloatArray = FloatArray((positions.size / 3) * 2)
) {
    val vertexCount: Int = positions.size / 3
    val positionBuffer: FloatBuffer = toFloatBuffer(positions)
    val normalBuffer: FloatBuffer = toFloatBuffer(normals)
    val uvBuffer: FloatBuffer = toFloatBuffer(uvs)

    private fun toFloatBuffer(data: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(data)
                position(0)
            }
}

class MeshLibrary {
    val cube: MeshData = buildUnitCube()
    val faceQuad: MeshData = buildFaceQuad()
    val sculptedHead: MeshData = SculptedHeadMeshBuilder.buildHeadMesh()
    val sculptedHair: MeshData = SculptedHeadMeshBuilder.buildHairCapMesh()
    val sphere: MeshData = buildSphere(stacks = 12, slices = 16)
    val cylinder: MeshData = buildCylinder(segments = 20)
    val octahedron: MeshData = buildOctahedron()
    val skyQuadBuffer: FloatBuffer = ByteBuffer.allocateDirect(8 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
            position(0)
        }

    private fun buildUnitCube(): MeshData {
        val pos = mutableListOf<Float>()
        val nor = mutableListOf<Float>()
        val uvs = mutableListOf<Float>()

        fun addQuad(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            nx: Float, ny: Float, nz: Float
        ) {
            val pts = floatArrayOf(
                x0, y0, z0, x1, y1, z1, x2, y2, z2,
                x0, y0, z0, x2, y2, z2, x3, y3, z3
            )
            pos.addAll(pts.toList())
            uvs.addAll(listOf(0f, 1f, 1f, 1f, 1f, 0f, 0f, 1f, 1f, 0f, 0f, 0f))
            repeat(6) {
                nor.add(nx); nor.add(ny); nor.add(nz)
            }
        }

        val s = 0.5f
        // Front (+Z)
        addQuad(-s, -s, s, s, -s, s, s, s, s, -s, s, s, 0f, 0f, 1f)
        // Back (-Z)
        addQuad(s, -s, -s, -s, -s, -s, -s, s, -s, s, s, -s, 0f, 0f, -1f)
        // Left (-X)
        addQuad(-s, -s, -s, -s, -s, s, -s, s, s, -s, s, -s, -1f, 0f, 0f)
        // Right (+X)
        addQuad(s, -s, s, s, -s, -s, s, s, -s, s, s, s, 1f, 0f, 0f)
        // Top (+Y)
        addQuad(-s, s, s, s, s, s, s, s, -s, -s, s, -s, 0f, 1f, 0f)
        // Bottom (-Y)
        addQuad(-s, -s, -s, s, -s, -s, s, -s, s, -s, -s, s, 0f, -1f, 0f)

        return MeshData(pos.toFloatArray(), nor.toFloatArray(), uvs.toFloatArray())
    }

    private fun buildFaceQuad(): MeshData {
        // Front-facing textured quad (+Z normal) with upright UVs (v=0 top in Android Bitmap).
        val s = 0.5f
        val positions = floatArrayOf(
            -s, -s, 0f,
             s, -s, 0f,
             s,  s, 0f,
            -s, -s, 0f,
             s,  s, 0f,
            -s,  s, 0f
        )
        val normals = floatArrayOf(
            0f, 0f, 1f,
            0f, 0f, 1f,
            0f, 0f, 1f,
            0f, 0f, 1f,
            0f, 0f, 1f,
            0f, 0f, 1f
        )
        val uvs = floatArrayOf(
            0f, 1f,
            1f, 1f,
            1f, 0f,
            0f, 1f,
            1f, 0f,
            0f, 0f
        )
        return MeshData(positions, normals, uvs)
    }

    private fun buildSphere(stacks: Int, slices: Int): MeshData {
        val pos = mutableListOf<Float>()
        val nor = mutableListOf<Float>()
        val r = 0.5f

        for (i in 0 until stacks) {
            val phi0 = PI * i / stacks
            val phi1 = PI * (i + 1) / stacks
            for (j in 0 until slices) {
                val th0 = 2.0 * PI * j / slices
                val th1 = 2.0 * PI * (j + 1) / slices

                fun addVert(phi: Double, th: Double) {
                    val nx = (sin(phi) * cos(th)).toFloat()
                    val ny = cos(phi).toFloat()
                    val nz = (sin(phi) * sin(th)).toFloat()
                    nor.add(nx); nor.add(ny); nor.add(nz)
                    pos.add(nx * r); pos.add(ny * r); pos.add(nz * r)
                }

                addVert(phi0, th0)
                addVert(phi1, th0)
                addVert(phi1, th1)

                addVert(phi0, th0)
                addVert(phi1, th1)
                addVert(phi0, th1)
            }
        }
        return MeshData(pos.toFloatArray(), nor.toFloatArray())
    }

    private fun buildCylinder(segments: Int): MeshData {
        val pos = mutableListOf<Float>()
        val nor = mutableListOf<Float>()
        val r = 0.5f
        val hy = 0.5f

        for (i in 0 until segments) {
            val a0 = 2.0 * PI * i / segments
            val a1 = 2.0 * PI * (i + 1) / segments
            val c0 = cos(a0).toFloat()
            val s0 = sin(a0).toFloat()
            val c1 = cos(a1).toFloat()
            val s1 = sin(a1).toFloat()

            // Side wall
            pos.addAll(listOf(c0 * r, -hy, s0 * r, c1 * r, -hy, s1 * r, c1 * r, hy, s1 * r))
            nor.addAll(listOf(c0, 0f, s0, c1, 0f, s1, c1, 0f, s1))
            pos.addAll(listOf(c0 * r, -hy, s0 * r, c1 * r, hy, s1 * r, c0 * r, hy, s0 * r))
            nor.addAll(listOf(c0, 0f, s0, c1, 0f, s1, c0, 0f, s0))

            // Top cap
            pos.addAll(listOf(0f, hy, 0f, c0 * r, hy, s0 * r, c1 * r, hy, s1 * r))
            nor.addAll(listOf(0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f))

            // Bottom cap
            pos.addAll(listOf(0f, -hy, 0f, c1 * r, -hy, s1 * r, c0 * r, -hy, s0 * r))
            nor.addAll(listOf(0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f))
        }
        return MeshData(pos.toFloatArray(), nor.toFloatArray())
    }

    private fun buildOctahedron(): MeshData {
        val t = floatArrayOf(0f, 0.55f, 0f)
        val b = floatArrayOf(0f, -0.55f, 0f)
        val p = arrayOf(
            floatArrayOf(0.45f, 0f, 0f),
            floatArrayOf(0f, 0f, 0.45f),
            floatArrayOf(-0.45f, 0f, 0f),
            floatArrayOf(0f, 0f, -0.45f)
        )
        val pos = mutableListOf<Float>()
        val nor = mutableListOf<Float>()

        fun addTri(a: FloatArray, c: FloatArray, d: FloatArray) {
            val ux = c[0] - a[0]; val uy = c[1] - a[1]; val uz = c[2] - a[2]
            val vx = d[0] - a[0]; val vy = d[1] - a[1]; val vz = d[2] - a[2]
            val nx = uy * vz - uz * vy
            val ny = uz * vx - ux * vz
            val nz = ux * vy - uy * vx
            pos.addAll(a.toList()); pos.addAll(c.toList()); pos.addAll(d.toList())
            repeat(3) { nor.add(nx); nor.add(ny); nor.add(nz) }
        }

        for (i in 0..3) {
            val next = (i + 1) % 4
            addTri(t, p[next], p[i])
            addTri(b, p[i], p[next])
        }
        return MeshData(pos.toFloatArray(), nor.toFloatArray())
    }
}
