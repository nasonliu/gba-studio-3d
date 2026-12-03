package com.gbastudio.app.ui.showcase3d

import android.content.Context
import android.graphics.PixelFormat
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

private class VoxelMeshRenderer : GLSurfaceView.Renderer {
    private var program = 0
    private var vbo = 0
    private var vertCount = 0

    @Volatile private var pendingModelKey: String? = null
    private var currentModelKey: String = ""

    @Volatile var userYawOffset = 0f
    @Volatile var userPitchOffset = 0f
    @Volatile var stickVelX = 0f
    @Volatile var stickVelY = 0f

    private var autoAngle = -24f
    private var floatPhase = 0f

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val tempMatrix = FloatArray(16)

    fun setModelKey(key: String) {
        pendingModelKey = key
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        program = 0
        vbo = 0
        vertCount = 0
        currentModelKey = ""

        GLES30.glClearColor(0f, 0f, 0f, 0f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)

        val vs = """
            #version 300 es
            precision highp float;
            layout(location = 0) in vec3 aPos;
            layout(location = 1) in vec3 aNormal;
            layout(location = 2) in vec3 aColor;
            layout(location = 3) in vec2 aFaceUv;
            uniform mat4 uMvp;
            uniform mat4 uModel;
            out vec3 vNormal;
            out vec3 vWorldPos;
            out vec3 vColor;
            out vec2 vFaceUv;
            void main() {
                vec4 world = uModel * vec4(aPos, 1.0);
                vWorldPos = world.xyz;
                vNormal = mat3(uModel) * aNormal;
                vColor = aColor;
                vFaceUv = aFaceUv;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """.trimIndent()

        val fs = """
            #version 300 es
            precision highp float;
            in vec3 vNormal;
            in vec3 vWorldPos;
            in vec3 vColor;
            in vec2 vFaceUv;
            layout(location = 0) out vec4 fragColor;
            void main() {
                vec3 N = normalize(vNormal);
                vec3 V = normalize(vec3(0.0, 0.3, 4.4) - vWorldPos);
                vec3 L1 = normalize(vec3(2.4, 3.2, 3.8));
                vec3 L2 = normalize(vec3(-2.6, -1.2, 2.2));

                float diff1 = max(dot(N, L1), 0.0);
                float diff2 = max(dot(N, L2), 0.0) * 0.42;
                vec3 H = normalize(L1 + V);
                float spec = pow(max(dot(N, H), 0.0), 42.0) * 0.34;
                float fresnel = pow(1.0 - max(dot(N, V), 0.0), 2.8) * 0.24;

                // Subtle beveled voxel seam shading so every cube has tactile acrylic depth
                float edgeDist = min(min(vFaceUv.x, 1.0 - vFaceUv.x), min(vFaceUv.y, 1.0 - vFaceUv.y));
                float bevelShade = mix(0.84, 1.03, smoothstep(0.0, 0.16, edgeDist));

                vec3 lit = vColor * bevelShade * (0.44 + 0.68 * diff1 + diff2)
                    + vec3(spec)
                    + vec3(0.45, 0.72, 1.0) * fresnel;
                fragColor = vec4(clamp(lit, 0.0, 1.0), 1.0);
            }
        """.trimIndent()

        program = linkProg(vs, fs)
        val ids = IntArray(1)
        GLES30.glGenBuffers(1, ids, 0)
        vbo = ids[0]
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / maxOf(1, height).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 32f, aspect, 0.4f, 24f)
        Matrix.setLookAtM(viewMatrix, 0, 0f, 0.35f, 4.1f, 0f, 0f, 0f, 0f, 1f, 0f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        if (program == 0 || vbo == 0) return

        val desired = pendingModelKey
        if (desired != null && desired != currentModelKey) {
            uploadVoxelMesh(VoxelModelCatalog.getModel(desired))
            currentModelKey = desired
        }
        if (vertCount == 0) return

        autoAngle = (autoAngle + 0.75f) % 360f
        floatPhase = (floatPhase + 0.045f) % 628.318f

        if (abs(stickVelX) > 0.08f) {
            userYawOffset += stickVelX * 2.2f
        }
        if (abs(stickVelY) > 0.08f) {
            userPitchOffset = (userPitchOffset + stickVelY * 1.6f).coerceIn(-55f, 55f)
        }

        val yaw = autoAngle + userYawOffset
        val pitch = 14f + userPitchOffset + sin(floatPhase * 0.5f) * 3.5f
        val bobY = sin(floatPhase) * 0.045f

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, bobY, 0f)
        Matrix.rotateM(modelMatrix, 0, pitch, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)

        Matrix.multiplyMM(tempMatrix, 0, viewMatrix, 0, modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, tempMatrix, 0)

        GLES30.glUseProgram(program)
        val uMvp = GLES30.glGetUniformLocation(program, "uMvp")
        val uModel = GLES30.glGetUniformLocation(program, "uModel")
        GLES30.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        val stride = 11 * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 3, GLES30.GL_FLOAT, false, stride, 6 * 4)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 2, GLES30.GL_FLOAT, false, stride, 9 * 4)

        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vertCount)
    }

    private fun uploadVoxelMesh(model: VoxelModel) {
        val data = buildCulledVoxelMesh(model)
        vertCount = data.size / 11
        if (vertCount == 0) return
        val buf: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        buf.put(data).position(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.size * 4, buf, GLES30.GL_DYNAMIC_DRAW)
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

/**
 * 构建带相邻遮挡剔除的体素网格数据，仅生成外露立方体表面（11 floats / vertex）。
 */
internal fun buildCulledVoxelMesh(model: VoxelModel): FloatArray {
    if (model.cells.isEmpty()) return FloatArray(0)

    val occupied = HashSet<Long>(model.cells.size * 2)
    fun pack(x: Int, y: Int, z: Int): Long {
        return ((x + 64).toLong() shl 20) or ((y + 64).toLong() shl 10) or (z + 64).toLong()
    }
    for (c in model.cells) {
        occupied.add(pack(c.x, c.y, c.z))
    }

    val maxDim = max(1, max(model.width, max(model.height, model.depth)))
    val unit = 1.48f / maxDim.toFloat()
    val h = unit * 0.5f

    val out = ArrayList<Float>(model.cells.size * 6 * 11)

    fun pushVert(px: Float, py: Float, pz: Float, nx: Float, ny: Float, nz: Float, r: Float, g: Float, b: Float, u: Float, v: Float) {
        out.add(px); out.add(py); out.add(pz)
        out.add(nx); out.add(ny); out.add(nz)
        out.add(r); out.add(g); out.add(b)
        out.add(u); out.add(v)
    }

    fun pushQuad(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float
    ) {
        pushVert(x0, y0, z0, nx, ny, nz, r, g, b, 0f, 1f)
        pushVert(x1, y1, z1, nx, ny, nz, r, g, b, 1f, 1f)
        pushVert(x2, y2, z2, nx, ny, nz, r, g, b, 1f, 0f)
        pushVert(x0, y0, z0, nx, ny, nz, r, g, b, 0f, 1f)
        pushVert(x2, y2, z2, nx, ny, nz, r, g, b, 1f, 0f)
        pushVert(x3, y3, z3, nx, ny, nz, r, g, b, 0f, 0f)
    }

    for (cell in model.cells) {
        val cx = cell.x * unit
        val cy = cell.y * unit
        val cz = cell.z * unit
        val r = ((cell.colorArgb shr 16) and 0xFF) / 255f
        val g = ((cell.colorArgb shr 8) and 0xFF) / 255f
        val b = (cell.colorArgb and 0xFF) / 255f

        // +Z Front
        if (!occupied.contains(pack(cell.x, cell.y, cell.z + 1))) {
            pushQuad(
                cx - h, cy - h, cz + h, cx + h, cy - h, cz + h,
                cx + h, cy + h, cz + h, cx - h, cy + h, cz + h,
                0f, 0f, 1f, r, g, b
            )
        }
        // -Z Back
        if (!occupied.contains(pack(cell.x, cell.y, cell.z - 1))) {
            pushQuad(
                cx + h, cy - h, cz - h, cx - h, cy - h, cz - h,
                cx - h, cy + h, cz - h, cx + h, cy + h, cz - h,
                0f, 0f, -1f, r, g, b
            )
        }
        // -X Left
        if (!occupied.contains(pack(cell.x - 1, cell.y, cell.z))) {
            pushQuad(
                cx - h, cy - h, cz - h, cx - h, cy - h, cz + h,
                cx - h, cy + h, cz + h, cx - h, cy + h, cz - h,
                -1f, 0f, 0f, r, g, b
            )
        }
        // +X Right
        if (!occupied.contains(pack(cell.x + 1, cell.y, cell.z))) {
            pushQuad(
                cx + h, cy - h, cz + h, cx + h, cy - h, cz - h,
                cx + h, cy + h, cz - h, cx + h, cy + h, cz + h,
                1f, 0f, 0f, r, g, b
            )
        }
        // +Y Top
        if (!occupied.contains(pack(cell.x, cell.y + 1, cell.z))) {
            pushQuad(
                cx - h, cy + h, cz + h, cx + h, cy + h, cz + h,
                cx + h, cy + h, cz - h, cx - h, cy + h, cz - h,
                0f, 1f, 0f, r, g, b
            )
        }
        // -Y Bottom
        if (!occupied.contains(pack(cell.x, cell.y - 1, cell.z))) {
            pushQuad(
                cx - h, cy - h, cz - h, cx + h, cy - h, cz - h,
                cx + h, cy - h, cz + h, cx - h, cy - h, cz + h,
                0f, -1f, 0f, r, g, b
            )
        }
    }

    return out.toFloatArray()
}

private class VoxelGLSurfaceView(context: Context) : GLSurfaceView(context) {
    val renderer = VoxelMeshRenderer()
    private var prevX = 0f
    private var prevY = 0f

    init {
        setEGLContextClientVersion(3)
        setZOrderOnTop(true)
        holder.setFormat(PixelFormat.TRANSLUCENT)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                prevX = event.x
                prevY = event.y
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - prevX
                val dy = event.y - prevY
                prevX = event.x
                prevY = event.y
                renderer.userYawOffset += dx * 0.55f
                renderer.userPitchOffset = (renderer.userPitchOffset + dy * 0.4f).coerceIn(-55f, 55f)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return super.onTouchEvent(event)
    }
}

@Composable
fun Voxel3DShowcase(
    voxelKey: String,
    stickVelX: Float = 0f,
    stickVelY: Float = 0f,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val glView = remember { VoxelGLSurfaceView(context) }

    LaunchedEffect(voxelKey) {
        glView.renderer.setModelKey(voxelKey)
    }
    LaunchedEffect(stickVelX, stickVelY) {
        glView.renderer.stickVelX = stickVelX
        glView.renderer.stickVelY = stickVelY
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
