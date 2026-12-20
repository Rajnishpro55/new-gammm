package com.example.engine3d

import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import com.example.model.GameMode

class GameGLSurfaceView(
    context: Context,
    val renderer: GameGLRenderer
) : GLSurfaceView(context) {

    private var lastX = 0f

    init {
        setEGLContextClientVersion(2)
        preserveEGLContextOnPause = true
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val mode = renderer.worldState.mode
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = event.x
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - lastX
                lastX = event.x
                if (mode == GameMode.HOME || mode == GameMode.STUDIO) {
                    renderer.worldState.homeSpinYawDeg += dx * 0.45f
                } else if (mode == GameMode.PLAYING) {
                    renderer.worldState.cameraYawOffsetDeg -= dx * 0.35f
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                performClick()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean = super.performClick()
}
