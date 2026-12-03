package com.gbastudio.app.ui.emulator

import android.content.Context
import android.opengl.GLSurfaceView
import com.gbastudio.app.engine.NativeEngine
import com.gbastudio.app.engine.ScalingMode
import com.gbastudio.app.engine.ViewportCalculator
import com.gbastudio.app.engine.ViewportRect
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class GbaGLSurfaceView(
    context: Context,
    initialScalingMode: ScalingMode,
    private val onViewportUpdated: (ViewportRect) -> Unit
) : GLSurfaceView(context) {

    private var surfaceW = 1280
    private var surfaceH = 720
    @Volatile private var scalingMode = initialScalingMode
    @Volatile var viewportRect: ViewportRect = ViewportCalculator.calculate(1280, 720, initialScalingMode)
        private set

    init {
        setEGLContextClientVersion(3)
        preserveEGLContextOnPause = true
        setRenderer(object : Renderer {
            override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
                NativeEngine.nativeOnSurfaceCreated()
            }

            override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
                surfaceW = width
                surfaceH = height
                NativeEngine.nativeOnSurfaceChanged(width, height)
                recomputeViewport()
            }

            override fun onDrawFrame(gl: GL10?) {
                val vp = viewportRect
                NativeEngine.nativeRenderFrame(
                    vp.x,
                    vp.y,
                    vp.width,
                    vp.height,
                    vp.surfaceWidth,
                    vp.surfaceHeight
                )
            }
        })
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    fun requestFrameRender() {
        requestRender()
    }

    fun updateScalingMode(mode: ScalingMode) {
        scalingMode = mode
        recomputeViewport()
        requestRender()
    }

    private fun recomputeViewport() {
        val vp = ViewportCalculator.calculate(surfaceW, surfaceH, scalingMode)
        viewportRect = vp
        post { onViewportUpdated(vp) }
    }
}
