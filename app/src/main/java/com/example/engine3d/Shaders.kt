package com.example.engine3d

import android.opengl.GLES20
import android.util.Log

object Shaders {
    fun compileProgram(vertexSrc: String, fragmentSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vs)
        GLES20.glAttachShader(program, fs)
        GLES20.glLinkProgram(program)
        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            Log.e("Rajnish3D", "Program link failed: ${GLES20.glGetProgramInfoLog(program)}")
            GLES20.glDeleteProgram(program)
            return 0
        }
        return program
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("Rajnish3D", "Shader compile failed: ${GLES20.glGetShaderInfoLog(shader)}")
        }
        return shader
    }

    const val LIT_COLOR_VS = """
        uniform mat4 uMVPMatrix;
        uniform mat4 uModelMatrix;
        attribute vec3 aPosition;
        attribute vec3 aNormal;
        varying vec3 vWorldNormal;
        varying vec3 vWorldPos;
        void main() {
            vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
            vWorldPos = worldPos.xyz;
            vWorldNormal = normalize(mat3(uModelMatrix) * aNormal);
            gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
        }
    """

    const val LIT_COLOR_FS = """
        precision mediump float;
        uniform vec4 uColor;
        uniform vec3 uLightDir;
        uniform vec3 uFogColor;
        uniform float uFogStart;
        uniform float uFogEnd;
        uniform float uEmissive;
        varying vec3 vWorldNormal;
        varying vec3 vWorldPos;
        void main() {
            vec3 n = normalize(vWorldNormal);
            vec3 l = normalize(uLightDir);
            float ndl = max(dot(n, l), 0.0);
            float hemi = 0.5 + 0.5 * n.y;
            float rim = pow(1.0 - max(n.z, 0.0), 2.5) * 0.14;
            float shade = mix(0.48 + 0.24 * hemi + 0.48 * ndl + rim, 1.0, uEmissive);
            vec3 lit = min(uColor.rgb * shade, vec3(1.0));
            float dist = length(vWorldPos.xz);
            float fogFactor = clamp((dist - uFogStart) / (uFogEnd - uFogStart), 0.0, 1.0);
            vec3 finalRgb = mix(lit, uFogColor, fogFactor * (1.0 - uEmissive * 0.42));
            gl_FragColor = vec4(finalRgb, uColor.a);
        }
    """

    const val LIT_TEX_VS = """
        uniform mat4 uMVPMatrix;
        uniform mat4 uModelMatrix;
        attribute vec3 aPosition;
        attribute vec3 aNormal;
        attribute vec2 aTexCoord;
        varying vec3 vWorldNormal;
        varying vec3 vWorldPos;
        varying vec2 vTexCoord;
        void main() {
            vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
            vWorldPos = worldPos.xyz;
            vWorldNormal = normalize(mat3(uModelMatrix) * aNormal);
            vTexCoord = aTexCoord;
            gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
        }
    """

    const val LIT_TEX_FS = """
        precision mediump float;
        uniform sampler2D uTexture;
        uniform vec3 uLightDir;
        uniform vec3 uFogColor;
        uniform float uFogStart;
        uniform float uFogEnd;
        uniform float uEmissive;
        varying vec3 vWorldNormal;
        varying vec3 vWorldPos;
        varying vec2 vTexCoord;
        void main() {
            vec4 tex = texture2D(uTexture, vTexCoord);
            vec3 n = normalize(vWorldNormal);
            vec3 l = normalize(uLightDir);
            float ndl = max(dot(n, l), 0.0);
            float hemi = 0.5 + 0.5 * n.y;
            float rim = pow(1.0 - max(abs(n.z), 0.0), 2.4) * 0.14 * (1.0 - uEmissive);
            float contourShade = 0.44 + 0.24 * hemi + 0.52 * ndl + rim;
            float shade = mix(contourShade, 1.0, uEmissive);
            vec3 lit = min(tex.rgb * shade, vec3(1.0));
            float dist = length(vWorldPos.xz);
            float fogFactor = clamp((dist - uFogStart) / (uFogEnd - uFogStart), 0.0, 1.0);
            vec3 finalRgb = mix(lit, uFogColor, fogFactor * (1.0 - uEmissive * 0.55));
            gl_FragColor = vec4(finalRgb, tex.a);
        }
    """

    const val SKY_VS = """
        attribute vec2 aPosition;
        varying vec2 vUv;
        void main() {
            vUv = aPosition * 0.5 + 0.5;
            gl_Position = vec4(aPosition, 0.999, 1.0);
        }
    """

    const val SKY_FS = """
        precision mediump float;
        uniform vec3 uTopColor;
        uniform vec3 uMidColor;
        uniform vec3 uHorizonColor;
        uniform vec3 uSunColor;
        uniform vec2 uSunPos;
        varying vec2 vUv;
        void main() {
            float y = vUv.y;
            vec3 col;
            if (y < 0.48) {
                col = mix(uHorizonColor * 0.88, uHorizonColor, smoothstep(0.0, 0.48, y));
            } else if (y < 0.74) {
                col = mix(uHorizonColor, uMidColor, smoothstep(0.48, 0.74, y));
            } else {
                col = mix(uMidColor, uTopColor, smoothstep(0.74, 1.0, y));
            }
            float d = length((vUv - uSunPos) * vec2(0.72, 1.0));
            float halo = exp(-d * 5.0) * 0.5;
            float disc = smoothstep(0.095, 0.075, d);
            col = mix(col, uSunColor, clamp(halo, 0.0, 0.72));
            col = mix(col, mix(uSunColor, vec3(1.0), 0.45), disc * 0.92);
            gl_FragColor = vec4(col, 1.0);
        }
    """
}
