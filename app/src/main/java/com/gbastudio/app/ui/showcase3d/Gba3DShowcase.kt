package com.gbastudio.app.ui.showcase3d

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.gbastudio.app.data.CartridgeShellSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.sin

private class Box3DRenderer : GLSurfaceView.Renderer {
    private var program = 0
    private var boxVbo = 0
    private var cartVbo = 0
    private var boxVertCount = 0
    private var cartVertCount = 0

    private var coverTexId = 0
    private var backTexId = 0
    private var spineTexId = 0
    private var labelTexId = 0

    @Volatile private var pendingCoverBmp: Bitmap? = null
    @Volatile private var pendingBackBmp: Bitmap? = null
    @Volatile private var pendingSpineBmp: Bitmap? = null
    @Volatile private var pendingLabelBmp: Bitmap? = null
    @Volatile private var texturesDirty = false

    @Volatile var shellFrontRgb = floatArrayOf(0.22f, 0.24f, 0.29f)
    @Volatile var shellBackRgb = floatArrayOf(0.20f, 0.22f, 0.27f)
    @Volatile var isCartridgeTranslucent = false
    @Volatile var userYawOffset = 0f
    @Volatile var userPitchOffset = 0f
    @Volatile var stickVelX = 0f
    @Volatile var stickVelY = 0f

    private var autoAngle = 0f
    private var floatPhase = 0f

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val tempMatrix = FloatArray(16)

    fun setArtwork(
        cover: Bitmap,
        back: Bitmap,
        spine: Bitmap,
        label: Bitmap,
        shellSpec: CartridgeShellSpec
    ) {
        setPreparedArtwork(
            cover = cover.copy(Bitmap.Config.ARGB_8888, false),
            back = back.copy(Bitmap.Config.ARGB_8888, false),
            spine = spine.copy(Bitmap.Config.ARGB_8888, false),
            label = label.copy(Bitmap.Config.ARGB_8888, false),
            shellSpec = shellSpec
        )
    }

    fun setPreparedArtwork(
        cover: Bitmap,
        back: Bitmap,
        spine: Bitmap,
        label: Bitmap,
        shellSpec: CartridgeShellSpec
    ) {
        pendingCoverBmp = cover
        pendingBackBmp = back
        pendingSpineBmp = spine
        pendingLabelBmp = label
        shellFrontRgb = shellSpec.frontRgb
        shellBackRgb = shellSpec.backRgb
        isCartridgeTranslucent = shellSpec.translucent
        texturesDirty = true
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        // Zero stale GL handles before recreating in a fresh EGL context
        program = 0
        boxVbo = 0
        cartVbo = 0
        coverTexId = 0
        backTexId = 0
        spineTexId = 0
        labelTexId = 0

        GLES30.glClearColor(0f, 0f, 0f, 0f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)

        val vs = """
            #version 300 es
            precision highp float;
            layout(location = 0) in vec3 aPos;
            layout(location = 1) in vec3 aNormal;
            layout(location = 2) in vec2 aUv;
            layout(location = 3) in float aMatId;
            uniform mat4 uMvp;
            uniform mat4 uModel;
            out vec3 vNormal;
            out vec3 vWorldPos;
            out vec3 vLocalPos;
            out vec2 vUv;
            out float vMatId;
            void main() {
                vec4 world = uModel * vec4(aPos, 1.0);
                vWorldPos = world.xyz;
                vLocalPos = aPos;
                vNormal = mat3(uModel) * aNormal;
                vUv = aUv;
                vMatId = aMatId;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """.trimIndent()

        val fs = """
            #version 300 es
            precision highp float;
            in vec3 vNormal;
            in vec3 vWorldPos;
            in vec3 vLocalPos;
            in vec2 vUv;
            in float vMatId;
            uniform sampler2D uMainTex;
            uniform sampler2D uSpineTex;
            uniform sampler2D uBackTex;
            uniform vec3 uPlasticColor;
            uniform vec3 uPlasticBackColor;
            uniform float uTranslucent;
            layout(location = 0) out vec4 fragColor;
            void main() {
                vec3 N = normalize(vNormal);
                vec3 V = normalize(vec3(0.0, 0.2, 4.5) - vWorldPos);
                vec3 L1 = normalize(vec3(2.2, 3.0, 3.5));
                vec3 L2 = normalize(vec3(-2.5, -1.0, 2.0));

                float diff1 = max(dot(N, L1), 0.0);
                float diff2 = max(dot(N, L2), 0.0) * 0.35;
                vec3 H = normalize(L1 + V);
                float specPow = (vMatId > 1.5 && vMatId != 3.0) ? 56.0 : 38.0;
                float spec = pow(max(dot(N, H), 0.0), specPow) * 0.36;
                float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.0) * 0.28;

                vec3 baseCol;
                if (vMatId < 0.5) {
                    baseCol = texture(uMainTex, vUv).rgb;
                } else if (vMatId < 1.5) {
                    baseCol = texture(uSpineTex, vUv).rgb;
                } else if (vMatId > 2.5 && vMatId < 3.5) {
                    baseCol = texture(uBackTex, vUv).rgb;
                } else {
                    bool isBackPlastic = (vMatId > 3.5);
                    baseCol = isBackPlastic ? uPlasticBackColor : uPlasticColor;
                    if (uTranslucent > 0.5) {
                        // Subtle translucent internal PCB board & gold contact fingers silhouette
                        float viewRim = 1.0 - abs(dot(N, V));
                        baseCol += vec3(0.08, 0.11, 0.14) * viewRim;
                        float pcbShadow = smoothstep(-0.08, 0.18, vLocalPos.y) * smoothstep(0.46, 0.30, abs(vLocalPos.x));
                        baseCol = mix(baseCol, baseCol * 0.62, pcbShadow * 0.45);
                        if (vLocalPos.y < -0.22 && abs(vLocalPos.x) < 0.42) {
                            float pin = step(0.45, fract(vLocalPos.x * 26.0));
                            baseCol = mix(baseCol, vec3(0.75, 0.62, 0.24), pin * 0.32);
                        }
                    }
                    // Molded top cartridge grip lines
                    float rib = smoothstep(0.4, 0.9, sin(vLocalPos.y * 55.0)) * 0.045;
                    baseCol -= vec3(rib * step(0.24, vLocalPos.y));
                }

                vec3 lit = baseCol * (0.40 + 0.70 * diff1 + diff2) + vec3(spec) + vec3(0.35, 0.55, 0.95) * fresnel;
                fragColor = vec4(clamp(lit, 0.0, 1.0), 1.0);
            }
        """.trimIndent()

        program = linkProg(vs, fs)

        val boxMesh = buildRetailBoxMesh()
        boxVertCount = boxMesh.size / 9
        boxVbo = createVbo(boxMesh)

        val cartMesh = buildCartridgeMesh()
        cartVertCount = cartMesh.size / 9
        cartVbo = createVbo(cartMesh)

        coverTexId = createEmptyTex()
        backTexId = createEmptyTex()
        spineTexId = createEmptyTex()
        labelTexId = createEmptyTex()
        texturesDirty = true
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / maxOf(1, height).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 34f, aspect, 0.5f, 30f)
        Matrix.setLookAtM(viewMatrix, 0, 0f, 0.25f, 4.4f, 0f, -0.05f, 0f, 0f, 1f, 0f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        if (program == 0) return

        if (texturesDirty) {
            texturesDirty = false
            pendingCoverBmp?.let { bmp ->
                uploadBitmap(coverTexId, bmp)
                if (!bmp.isRecycled) bmp.recycle()
                pendingCoverBmp = null
            }
            pendingBackBmp?.let { bmp ->
                uploadBitmap(backTexId, bmp)
                if (!bmp.isRecycled) bmp.recycle()
                pendingBackBmp = null
            }
            pendingSpineBmp?.let { bmp ->
                uploadBitmap(spineTexId, bmp)
                if (!bmp.isRecycled) bmp.recycle()
                pendingSpineBmp = null
            }
            pendingLabelBmp?.let { bmp ->
                uploadBitmap(labelTexId, bmp)
                if (!bmp.isRecycled) bmp.recycle()
                pendingLabelBmp = null
            }
        }

        if (abs(stickVelX) > 0.05f || abs(stickVelY) > 0.05f) {
            userYawOffset += stickVelX * 2.4f
            userPitchOffset = (userPitchOffset + stickVelY * 1.6f).coerceIn(-45f, 45f)
        } else {
            autoAngle = (autoAngle + 0.38f) % 360f
        }
        floatPhase += 0.032f
        val bobY = sin(floatPhase) * 0.045f

        GLES30.glUseProgram(program)
        val locMvp = GLES30.glGetUniformLocation(program, "uMvp")
        val locModel = GLES30.glGetUniformLocation(program, "uModel")
        val locMainTex = GLES30.glGetUniformLocation(program, "uMainTex")
        val locSpineTex = GLES30.glGetUniformLocation(program, "uSpineTex")
        val locBackTex = GLES30.glGetUniformLocation(program, "uBackTex")
        val locPlastic = GLES30.glGetUniformLocation(program, "uPlasticColor")
        val locPlasticBack = GLES30.glGetUniformLocation(program, "uPlasticBackColor")
        val locTrans = GLES30.glGetUniformLocation(program, "uTranslucent")

        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, spineTexId)
        GLES30.glUniform1i(locSpineTex, 1)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, backTexId)
        GLES30.glUniform1i(locBackTex, 2)

        // 1. Draw Retail Box (Front, Real/Procedural Back & Spine)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, -0.42f, bobY, -0.18f)
        Matrix.rotateM(modelMatrix, 0, userPitchOffset * 0.6f + 6f, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, sin(floatPhase * 0.6f) * 22f - 18f + userYawOffset * 0.65f, 0f, 1f, 0f)
        val boxTrim = floatArrayOf(0.13f, 0.14f, 0.20f)
        drawMesh(boxVbo, boxVertCount, coverTexId, locMvp, locModel, locMainTex, locPlastic, locPlasticBack, locTrans, boxTrim, boxTrim, 0f)

        // 2. Draw 3D GBA Cartridge (Front/Back shell colors + translucent PCB feel + Label sticker)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0.56f, -0.12f - bobY * 0.8f, 0.55f)
        Matrix.rotateM(modelMatrix, 0, userPitchOffset + 12f, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, autoAngle + userYawOffset + 16f, 0f, 1f, 0f)
        drawMesh(cartVbo, cartVertCount, labelTexId, locMvp, locModel, locMainTex, locPlastic, locPlasticBack, locTrans, shellFrontRgb, shellBackRgb, if (isCartridgeTranslucent) 1f else 0f)
    }

    private fun drawMesh(
        vbo: Int,
        vertCount: Int,
        texId: Int,
        locMvp: Int,
        locModel: Int,
        locMainTex: Int,
        locPlastic: Int,
        locPlasticBack: Int,
        locTrans: Int,
        plasticFrontColor: FloatArray,
        plasticBackColor: FloatArray,
        translucent: Float
    ) {
        Matrix.multiplyMM(tempMatrix, 0, viewMatrix, 0, modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, tempMatrix, 0)

        GLES30.glUniformMatrix4fv(locMvp, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(locModel, 1, false, modelMatrix, 0)
        GLES30.glUniform3fv(locPlastic, 1, plasticFrontColor, 0)
        GLES30.glUniform3fv(locPlasticBack, 1, plasticBackColor, 0)
        GLES30.glUniform1f(locTrans, translucent)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glUniform1i(locMainTex, 0)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        val stride = 9 * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 6 * 4)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, stride, 8 * 4)

        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vertCount)
    }

    private fun addQuad(
        out: MutableList<Float>,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        nx: Float, ny: Float, nz: Float,
        matId: Float
    ) {
        fun v(x: Float, y: Float, z: Float, u: Float, v: Float) {
            out.add(x); out.add(y); out.add(z)
            out.add(nx); out.add(ny); out.add(nz)
            out.add(u); out.add(v); out.add(matId)
        }
        v(x0, y0, z0, 0f, 1f)
        v(x1, y1, z1, 1f, 1f)
        v(x2, y2, z2, 1f, 0f)
        v(x0, y0, z0, 0f, 1f)
        v(x2, y2, z2, 1f, 0f)
        v(x3, y3, z3, 0f, 0f)
    }

    private fun addSolidBox(
        out: MutableList<Float>,
        hw: Float,
        hh: Float,
        hd: Float,
        oy: Float = 0f,
        matFront: Float,
        matSide: Float,
        matBack: Float,
        matCap: Float = 2f
    ) {
        // Front (+Z)
        addQuad(out, -hw, -hh + oy, hd, hw, -hh + oy, hd, hw, hh + oy, hd, -hw, hh + oy, hd, 0f, 0f, 1f, matFront)
        // Back (-Z)
        addQuad(out, hw, -hh + oy, -hd, -hw, -hh + oy, -hd, -hw, hh + oy, -hd, hw, hh + oy, -hd, 0f, 0f, -1f, matBack)
        // Left (-X)
        addQuad(out, -hw, -hh + oy, -hd, -hw, -hh + oy, hd, -hw, hh + oy, hd, -hw, hh + oy, -hd, -1f, 0f, 0f, matSide)
        // Right (+X)
        addQuad(out, hw, -hh + oy, hd, hw, -hh + oy, -hd, hw, hh + oy, -hd, hw, hh + oy, hd, 1f, 0f, 0f, matSide)
        // Top (+Y)
        addQuad(out, -hw, hh + oy, hd, hw, hh + oy, hd, hw, hh + oy, -hd, -hw, hh + oy, -hd, 0f, 1f, 0f, matCap)
        // Bottom (-Y)
        addQuad(out, -hw, -hh + oy, -hd, hw, -hh + oy, -hd, hw, -hh + oy, hd, -hw, -hh + oy, hd, 0f, -1f, 0f, matCap)
    }

    private fun buildRetailBoxMesh(): FloatArray {
        val out = mutableListOf<Float>()
        // Mat 0 = Front cover, Mat 1 = Left/Right spines, Mat 3 = Retail back
        addSolidBox(out, hw = 0.71f, hh = 0.71f, hd = 0.14f, oy = 0f, matFront = 0f, matSide = 1f, matBack = 3f, matCap = 2f)
        return out.toFloatArray()
    }

    private fun buildCartridgeMesh(): FloatArray {
        val out = mutableListOf<Float>()
        // Main body: Mat 2 = front/sides plastic, Mat 4 = back plastic (two-tone support)
        addSolidBox(out, hw = 0.54f, hh = 0.30f, hd = 0.085f, oy = 0f, matFront = 2f, matSide = 2f, matBack = 4f, matCap = 2f)
        // Top grip wings
        addSolidBox(out, hw = 0.59f, hh = 0.055f, hd = 0.095f, oy = 0.29f, matFront = 2f, matSide = 2f, matBack = 4f, matCap = 2f)
        // Recessed cartridge label sticker on front
        val lw = 0.42f
        val lh = 0.21f
        val lz = 0.089f
        addQuad(out, -lw, -lh - 0.02f, lz, lw, -lh - 0.02f, lz, lw, lh - 0.02f, lz, -lw, lh - 0.02f, lz, 0f, 0f, 1f, 0f)
        return out.toFloatArray()
    }

    private fun createVbo(data: FloatArray): Int {
        val ids = IntArray(1)
        GLES30.glGenBuffers(1, ids, 0)
        val buf: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        buf.put(data).position(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, ids[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.size * 4, buf, GLES30.GL_STATIC_DRAW)
        return ids[0]
    }

    private fun createEmptyTex(): Int {
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, ids[0])
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        return ids[0]
    }

    private fun uploadBitmap(texId: Int, bmp: Bitmap) {
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
    }

    private fun compile(type: Int, src: String): Int {
        val s = GLES30.glCreateShader(type)
        GLES30.glShaderSource(s, src)
        GLES30.glCompileShader(s)
        return s
    }

    private fun linkProg(vs: String, fs: String): Int {
        val v = compile(GLES30.GL_VERTEX_SHADER, vs)
        val f = compile(GLES30.GL_FRAGMENT_SHADER, fs)
        val p = GLES30.glCreateProgram()
        GLES30.glAttachShader(p, v)
        GLES30.glAttachShader(p, f)
        GLES30.glLinkProgram(p)
        GLES30.glDeleteShader(v)
        GLES30.glDeleteShader(f)
        return p
    }
}

private class ShowcaseGLSurfaceView(context: Context) : GLSurfaceView(context) {
    val renderer3d = Box3DRenderer()
    private var prevX = 0f
    private var prevY = 0f

    init {
        setEGLContextClientVersion(3)
        setZOrderOnTop(true)
        holder.setFormat(PixelFormat.TRANSLUCENT)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        setRenderer(renderer3d)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                prevX = event.x
                prevY = event.y
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - prevX
                val dy = event.y - prevY
                prevX = event.x
                prevY = event.y
                renderer3d.userYawOffset += dx * 0.45f
                renderer3d.userPitchOffset = (renderer3d.userPitchOffset + dy * 0.35f).coerceIn(-45f, 45f)
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}

@Composable
fun Gba3DShowcase(
    coverBitmap: Bitmap,
    backBitmap: Bitmap,
    spineBitmap: Bitmap,
    labelBitmap: Bitmap,
    shellSpec: CartridgeShellSpec,
    stickVelX: Float,
    stickVelY: Float,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val glView = remember { ShowcaseGLSurfaceView(context) }

    LaunchedEffect(coverBitmap, backBitmap, spineBitmap, labelBitmap, shellSpec) {
        val copies = withContext(Dispatchers.Default) {
            arrayOf(
                coverBitmap.copy(Bitmap.Config.ARGB_8888, false),
                backBitmap.copy(Bitmap.Config.ARGB_8888, false),
                spineBitmap.copy(Bitmap.Config.ARGB_8888, false),
                labelBitmap.copy(Bitmap.Config.ARGB_8888, false)
            )
        }
        glView.renderer3d.setPreparedArtwork(copies[0], copies[1], copies[2], copies[3], shellSpec)
    }
    LaunchedEffect(stickVelX, stickVelY) {
        glView.renderer3d.stickVelX = stickVelX
        glView.renderer3d.stickVelY = stickVelY
    }

    DisposableEffect(glView) {
        glView.onResume()
        onDispose {
            glView.onPause()
        }
    }

    AndroidView(
        factory = { glView },
        modifier = modifier
    )
}
