package com.gbastudio.app.ui.showcase3d

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import android.view.GestureDetector
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.gbastudio.app.data.CartridgeShellSpec
import com.gbastudio.app.data.ProceduralArtGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

private const val MAT_COVER = 0f
private const val MAT_SPINE = 1f
private const val MAT_PLASTIC_FRONT = 2f
private const val MAT_BACK = 3f
private const val MAT_PLASTIC_BACK = 4f
private const val MAT_CART_LABEL = 5f
private const val MAT_CART_HEADER = 6f
private const val MAT_GOLD_PINS = 7f
private const val MAT_PCB_INNER = 8f
private const val MAT_SHADOW = 9f
private const val MAT_BOX_FLAP = 10f

private fun addOrientedQuad(
    out: MutableList<Float>,
    p0: FloatArray, u0: Float, v0: Float,
    p1: FloatArray, u1: Float, v1: Float,
    p2: FloatArray, u2: Float, v2: Float,
    p3: FloatArray, u3: Float, v3: Float,
    nx: Float, ny: Float, nz: Float,
    matId: Float
) {
    val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
    val nnx = nx / len
    val nny = ny / len
    val nnz = nz / len

    val e1x = p1[0] - p0[0]
    val e1y = p1[1] - p0[1]
    val e1z = p1[2] - p0[2]
    val e2x = p2[0] - p0[0]
    val e2y = p2[1] - p0[1]
    val e2z = p2[2] - p0[2]
    val cx = e1y * e2z - e1z * e2y
    val cy = e1z * e2x - e1x * e2z
    val cz = e1x * e2y - e1y * e2x
    val flip = (cx * nnx + cy * nny + cz * nnz) < 0f

    fun emit(p: FloatArray, u: Float, v: Float) {
        out.add(p[0]); out.add(p[1]); out.add(p[2])
        out.add(nnx); out.add(nny); out.add(nnz)
        out.add(u); out.add(v); out.add(matId)
    }

    if (!flip) {
        emit(p0, u0, v0); emit(p1, u1, v1); emit(p2, u2, v2)
        emit(p0, u0, v0); emit(p2, u2, v2); emit(p3, u3, v3)
    } else {
        emit(p0, u0, v0); emit(p2, u2, v2); emit(p1, u1, v1)
        emit(p0, u0, v0); emit(p3, u3, v3); emit(p2, u2, v2)
    }
}

private fun addOrientedTri(
    out: MutableList<Float>,
    p0: FloatArray, u0: Float, v0: Float,
    p1: FloatArray, u1: Float, v1: Float,
    p2: FloatArray, u2: Float, v2: Float,
    nx: Float, ny: Float, nz: Float,
    matId: Float
) {
    val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
    val nnx = nx / len
    val nny = ny / len
    val nnz = nz / len
    val e1x = p1[0] - p0[0]; val e1y = p1[1] - p0[1]; val e1z = p1[2] - p0[2]
    val e2x = p2[0] - p0[0]; val e2y = p2[1] - p0[1]; val e2z = p2[2] - p0[2]
    val cx = e1y * e2z - e1z * e2y
    val cy = e1z * e2x - e1x * e2z
    val cz = e1x * e2y - e1y * e2x
    val flip = (cx * nnx + cy * nny + cz * nnz) < 0f

    fun emit(p: FloatArray, u: Float, v: Float) {
        out.add(p[0]); out.add(p[1]); out.add(p[2])
        out.add(nnx); out.add(nny); out.add(nnz)
        out.add(u); out.add(v); out.add(matId)
    }
    if (!flip) {
        emit(p0, u0, v0); emit(p1, u1, v1); emit(p2, u2, v2)
    } else {
        emit(p0, u0, v0); emit(p2, u2, v2); emit(p1, u1, v1)
    }
}

private fun addBoxSegment(
    out: MutableList<Float>,
    x0: Float, x1: Float,
    y0: Float, y1: Float,
    z0: Float, z1: Float,
    matFront: Float,
    matBack: Float,
    matSide: Float,
    matCap: Float
) {
    val flb = floatArrayOf(x0, y0, z1); val frb = floatArrayOf(x1, y0, z1)
    val frt = floatArrayOf(x1, y1, z1); val flt = floatArrayOf(x0, y1, z1)
    val blb = floatArrayOf(x0, y0, z0); val brb = floatArrayOf(x1, y0, z0)
    val brt = floatArrayOf(x1, y1, z0); val blt = floatArrayOf(x0, y1, z0)

    // Front (+Z) & Back (-Z)
    addOrientedQuad(out, flb, 0f, 1f, frb, 1f, 1f, frt, 1f, 0f, flt, 0f, 0f, 0f, 0f, 1f, matFront)
    addOrientedQuad(out, brb, 0f, 1f, blb, 1f, 1f, blt, 1f, 0f, brt, 0f, 0f, 0f, 0f, -1f, matBack)
    // Left (-X) & Right (+X)
    addOrientedQuad(out, blb, 0f, 1f, flb, 1f, 1f, flt, 1f, 0f, blt, 0f, 0f, -1f, 0f, 0f, matSide)
    addOrientedQuad(out, frb, 0f, 1f, brb, 1f, 1f, brt, 1f, 0f, frt, 0f, 0f, 1f, 0f, 0f, matSide)
    // Top (+Y) & Bottom (-Y)
    addOrientedQuad(out, flt, 0f, 1f, frt, 1f, 1f, brt, 1f, 0f, blt, 0f, 0f, 0f, 1f, 0f, matCap)
    addOrientedQuad(out, blb, 0f, 1f, brb, 1f, 1f, frb, 1f, 0f, flb, 0f, 0f, 0f, -1f, 0f, matCap)
}

/**
 * Chamfered folded-cardboard GBA Retail Box mesh (9-float vertex stride: pos, normal, uv, matId).
 */
internal fun buildRetailBoxMesh(): FloatArray {
    val out = mutableListOf<Float>()
    val hw = 0.70f
    val hh = 0.70f
    val hd = 0.142f
    val b = 0.022f
    val iw = hw - b
    val ih = hh - b
    val id = hd - b
    val uvPad = 0.015f

    // Front flat cover
    addOrientedQuad(
        out,
        floatArrayOf(-iw, -ih, hd), uvPad, 1f - uvPad,
        floatArrayOf(iw, -ih, hd), 1f - uvPad, 1f - uvPad,
        floatArrayOf(iw, ih, hd), 1f - uvPad, uvPad,
        floatArrayOf(-iw, ih, hd), uvPad, uvPad,
        0f, 0f, 1f, MAT_COVER
    )
    // Back flat panel
    addOrientedQuad(
        out,
        floatArrayOf(iw, -ih, -hd), uvPad, 1f - uvPad,
        floatArrayOf(-iw, -ih, -hd), 1f - uvPad, 1f - uvPad,
        floatArrayOf(-iw, ih, -hd), 1f - uvPad, uvPad,
        floatArrayOf(iw, ih, -hd), uvPad, uvPad,
        0f, 0f, -1f, MAT_BACK
    )
    // Left & Right Spines
    addOrientedQuad(
        out,
        floatArrayOf(-hw, -ih, -id), 0f, 1f - uvPad,
        floatArrayOf(-hw, -ih, id), 1f, 1f - uvPad,
        floatArrayOf(-hw, ih, id), 1f, uvPad,
        floatArrayOf(-hw, ih, -id), 0f, uvPad,
        -1f, 0f, 0f, MAT_SPINE
    )
    addOrientedQuad(
        out,
        floatArrayOf(hw, -ih, id), 0f, 1f - uvPad,
        floatArrayOf(hw, -ih, -id), 1f, 1f - uvPad,
        floatArrayOf(hw, ih, -id), 1f, uvPad,
        floatArrayOf(hw, ih, id), 0f, uvPad,
        1f, 0f, 0f, MAT_SPINE
    )
    // Top tuck flap (recessed crease detail) & bottom cardboard base
    addOrientedQuad(
        out,
        floatArrayOf(-iw, hh, id), 0f, 1f,
        floatArrayOf(iw, hh, id), 1f, 1f,
        floatArrayOf(iw, hh, 0.01f), 1f, 0.5f,
        floatArrayOf(-iw, hh, 0.01f), 0f, 0.5f,
        0f, 1f, 0f, MAT_BOX_FLAP
    )
    addOrientedQuad(
        out,
        floatArrayOf(-iw, hh - 0.008f, 0.01f), 0f, 0.5f,
        floatArrayOf(iw, hh - 0.008f, 0.01f), 1f, 0.5f,
        floatArrayOf(iw, hh, -id), 1f, 0f,
        floatArrayOf(-iw, hh, -id), 0f, 0f,
        0f, 1f, 0f, MAT_BOX_FLAP
    )
    addOrientedQuad(
        out,
        floatArrayOf(-iw, -hh, -id), 0f, 1f,
        floatArrayOf(iw, -hh, -id), 1f, 1f,
        floatArrayOf(iw, -hh, id), 1f, 0f,
        floatArrayOf(-iw, -hh, id), 0f, 0f,
        0f, -1f, 0f, MAT_BOX_FLAP
    )

    // Front 4 bevel strips (bleed cover art smoothly around chamfer)
    addOrientedQuad(
        out,
        floatArrayOf(-hw, -ih, id), 0f, 1f - uvPad,
        floatArrayOf(-iw, -ih, hd), uvPad, 1f - uvPad,
        floatArrayOf(-iw, ih, hd), uvPad, uvPad,
        floatArrayOf(-hw, ih, id), 0f, uvPad,
        -0.707f, 0f, 0.707f, MAT_COVER
    )
    addOrientedQuad(
        out,
        floatArrayOf(iw, -ih, hd), 1f - uvPad, 1f - uvPad,
        floatArrayOf(hw, -ih, id), 1f, 1f - uvPad,
        floatArrayOf(hw, ih, id), 1f, uvPad,
        floatArrayOf(iw, ih, hd), 1f - uvPad, uvPad,
        0.707f, 0f, 0.707f, MAT_COVER
    )
    addOrientedQuad(
        out,
        floatArrayOf(-iw, ih, hd), uvPad, uvPad,
        floatArrayOf(iw, ih, hd), 1f - uvPad, uvPad,
        floatArrayOf(iw, hh, id), 1f - uvPad, 0f,
        floatArrayOf(-iw, hh, id), uvPad, 0f,
        0f, 0.707f, 0.707f, MAT_COVER
    )
    addOrientedQuad(
        out,
        floatArrayOf(-iw, -hh, id), uvPad, 1f,
        floatArrayOf(iw, -hh, id), 1f - uvPad, 1f,
        floatArrayOf(iw, -ih, hd), 1f - uvPad, 1f - uvPad,
        floatArrayOf(-iw, -ih, hd), uvPad, 1f - uvPad,
        0f, -0.707f, 0.707f, MAT_COVER
    )

    // Back 4 bevel strips
    addOrientedQuad(
        out,
        floatArrayOf(-iw, -ih, -hd), 1f - uvPad, 1f - uvPad,
        floatArrayOf(-hw, -ih, -id), 1f, 1f - uvPad,
        floatArrayOf(-hw, ih, -id), 1f, uvPad,
        floatArrayOf(-iw, ih, -hd), 1f - uvPad, uvPad,
        -0.707f, 0f, -0.707f, MAT_BACK
    )
    addOrientedQuad(
        out,
        floatArrayOf(hw, -ih, -id), 0f, 1f - uvPad,
        floatArrayOf(iw, -ih, -hd), uvPad, 1f - uvPad,
        floatArrayOf(iw, ih, -hd), uvPad, uvPad,
        floatArrayOf(hw, ih, -id), 0f, uvPad,
        0.707f, 0f, -0.707f, MAT_BACK
    )
    addOrientedQuad(
        out,
        floatArrayOf(iw, ih, -hd), uvPad, uvPad,
        floatArrayOf(-iw, ih, -hd), 1f - uvPad, uvPad,
        floatArrayOf(-iw, hh, -id), 1f - uvPad, 0f,
        floatArrayOf(iw, hh, -id), uvPad, 0f,
        0f, 0.707f, -0.707f, MAT_BACK
    )
    addOrientedQuad(
        out,
        floatArrayOf(iw, -hh, -id), uvPad, 1f,
        floatArrayOf(-iw, -hh, -id), 1f - uvPad, 1f,
        floatArrayOf(-iw, -ih, -hd), 1f - uvPad, 1f - uvPad,
        floatArrayOf(iw, -ih, -hd), uvPad, 1f - uvPad,
        0f, -0.707f, -0.707f, MAT_BACK
    )

    // Side-to-cap 4 longitudinal bevel strips
    for (sx in listOf(-1f, 1f)) {
        for (sy in listOf(-1f, 1f)) {
            addOrientedQuad(
                out,
                floatArrayOf(sx * iw, sy * hh, -id), 0f, 1f,
                floatArrayOf(sx * hw, sy * ih, -id), 1f, 1f,
                floatArrayOf(sx * hw, sy * ih, id), 1f, 0f,
                floatArrayOf(sx * iw, sy * hh, id), 0f, 0f,
                sx * 0.707f, sy * 0.707f, 0f, MAT_BOX_FLAP
            )
            // 8 chamfered corner triangles closing front/back vertices tightly
            addOrientedTri(
                out,
                floatArrayOf(sx * iw, sy * ih, hd), 0.5f, 0.5f,
                floatArrayOf(sx * hw, sy * ih, id), 0.5f, 0.5f,
                floatArrayOf(sx * iw, sy * hh, id), 0.5f, 0.5f,
                sx * 0.577f, sy * 0.577f, 0.577f, MAT_COVER
            )
            addOrientedTri(
                out,
                floatArrayOf(sx * iw, sy * ih, -hd), 0.5f, 0.5f,
                floatArrayOf(sx * iw, sy * hh, -id), 0.5f, 0.5f,
                floatArrayOf(sx * hw, sy * ih, -id), 0.5f, 0.5f,
                sx * 0.577f, sy * 0.577f, -0.577f, MAT_BACK
            )
        }
    }
    return out.toFloatArray()
}

/**
 * Authentic AGB-002 GBA Cartridge geometry (9-float vertex stride):
 * rounded bottom corners, lower latch notches, flared brow + 3 side grip ridges per wing,
 * recessed "GAME BOY ADVANCE" pill trough, recessed sticker well + inner walls, glossy vinyl label,
 * bottom guide chevron, bottom connector slot with 32 gold pins, and back tri-wing shell recess.
 */
internal fun buildCartridgeMesh(): FloatArray {
    val out = mutableListOf<Float>()
    val hw = 0.49f
    val hd = 0.082f
    val yBot = -0.31f
    val yTop = 0.21f
    val seamZ = 0f

    // 1. Extruded main body silhouette (front/back halves for two-tone support) with rounded bottom corners & latch notches
    val btmR = 0.044f
    val notchIn = 0.015f
    val rightHalf = mutableListOf<FloatArray>()
    // Start bottom-center (0, yBot) -> go right to rounded corner -> notches -> yTop
    rightHalf.add(floatArrayOf(0f, yBot))
    rightHalf.add(floatArrayOf(hw - btmR, yBot))
    for (i in 1..4) {
        val ang = -PI / 2.0 + (PI / 2.0) * (i / 4.0)
        val px = (hw - btmR) + (cos(ang) * btmR).toFloat()
        val py = (yBot + btmR) + (sin(ang) * btmR).toFloat()
        rightHalf.add(floatArrayOf(px, py))
    }
    rightHalf.add(floatArrayOf(hw, -0.235f))
    rightHalf.add(floatArrayOf(hw - notchIn, -0.222f))
    rightHalf.add(floatArrayOf(hw - notchIn, -0.148f))
    rightHalf.add(floatArrayOf(hw, -0.135f))
    rightHalf.add(floatArrayOf(hw, 0.145f))
    rightHalf.add(floatArrayOf(hw, yTop))

    // Left perimeter mirrored CCW
    val ring = mutableListOf<FloatArray>()
    ring.addAll(rightHalf)
    ring.add(floatArrayOf(0f, yTop))
    for (i in rightHalf.lastIndex downTo 1) {
        val p = rightHalf[i]
        ring.add(floatArrayOf(-p[0], p[1]))
    }

    // Perimeter ABS side walls + chamfered front/back rims
    val rim = 0.013f
    for (i in ring.indices) {
        val a = ring[i]
        val bPt = ring[(i + 1) % ring.size]
        val dx = bPt[0] - a[0]
        val dy = bPt[1] - a[1]
        val len = sqrt(dx * dx + dy * dy).coerceAtLeast(1e-5f)
        // Outward normal for CCW ring on XY is (+dy, -dx)
        val nx = dy / len
        val ny = -dx / len

        // Front-half side wall (seamZ -> +hd - rim) & bevel (+hd - rim -> +hd)
        addOrientedQuad(
            out,
            floatArrayOf(a[0], a[1], seamZ), 0f, 1f,
            floatArrayOf(bPt[0], bPt[1], seamZ), 1f, 1f,
            floatArrayOf(bPt[0], bPt[1], hd - rim), 1f, 0f,
            floatArrayOf(a[0], a[1], hd - rim), 0f, 0f,
            nx, ny, 0f, MAT_PLASTIC_FRONT
        )
        addOrientedQuad(
            out,
            floatArrayOf(a[0], a[1], hd - rim), 0f, 1f,
            floatArrayOf(bPt[0], bPt[1], hd - rim), 1f, 1f,
            floatArrayOf(bPt[0] - nx * rim, bPt[1] - ny * rim, hd), 1f, 0f,
            floatArrayOf(a[0] - nx * rim, a[1] - ny * rim, hd), 0f, 0f,
            nx * 0.7f, ny * 0.7f, 0.7f, MAT_PLASTIC_FRONT
        )

        // Back-half side wall (-hd + rim -> seamZ) & back bevel (-hd -> -hd + rim)
        addOrientedQuad(
            out,
            floatArrayOf(bPt[0], bPt[1], -hd + rim), 0f, 1f,
            floatArrayOf(a[0], a[1], -hd + rim), 1f, 1f,
            floatArrayOf(a[0], a[1], seamZ), 1f, 0f,
            floatArrayOf(bPt[0], bPt[1], seamZ), 0f, 0f,
            nx, ny, 0f, MAT_PLASTIC_BACK
        )
        addOrientedQuad(
            out,
            floatArrayOf(bPt[0] - nx * rim, bPt[1] - ny * rim, -hd), 0f, 1f,
            floatArrayOf(a[0] - nx * rim, a[1] - ny * rim, -hd), 1f, 1f,
            floatArrayOf(a[0], a[1], -hd + rim), 1f, 0f,
            floatArrayOf(bPt[0], bPt[1], -hd + rim), 0f, 0f,
            nx * 0.7f, ny * 0.7f, -0.7f, MAT_PLASTIC_BACK
        )
    }

    // 2. Front Shell Appron with Physical Recessed Sticker Well (-0.398..0.398, -0.205..0.112)
    val xOuter = hw - rim
    val yOuterBot = yBot + rim
    val wx0 = -0.398f; val wx1 = 0.398f
    val wy0 = -0.205f; val wy1 = 0.112f
    val wellDepth = 0.011f
    val zFront = hd
    val zWell = zFront - wellDepth

    // 4 frame strips surrounding sticker well on front ABS face (carving out bottom ▼ chevron cleanly)
    val cxL = -0.046f; val cxR = 0.046f
    val cyB = -0.284f; val cyT = -0.224f
    // Bottom apron below chevron, sides flanking chevron box, and strip between chevron & sticker well
    addOrientedQuad(out, floatArrayOf(-xOuter, yOuterBot, zFront), 0f, 1f, floatArrayOf(xOuter, yOuterBot, zFront), 1f, 1f, floatArrayOf(xOuter, cyB, zFront), 1f, 0f, floatArrayOf(-xOuter, cyB, zFront), 0f, 0f, 0f, 0f, 1f, MAT_PLASTIC_FRONT)
    addOrientedQuad(out, floatArrayOf(-xOuter, cyB, zFront), 0f, 1f, floatArrayOf(cxL, cyB, zFront), 1f, 1f, floatArrayOf(cxL, cyT, zFront), 1f, 0f, floatArrayOf(-xOuter, cyT, zFront), 0f, 0f, 0f, 0f, 1f, MAT_PLASTIC_FRONT)
    addOrientedQuad(out, floatArrayOf(cxR, cyB, zFront), 0f, 1f, floatArrayOf(xOuter, cyB, zFront), 1f, 1f, floatArrayOf(xOuter, cyT, zFront), 1f, 0f, floatArrayOf(cxR, cyT, zFront), 0f, 0f, 0f, 0f, 1f, MAT_PLASTIC_FRONT)
    addOrientedQuad(out, floatArrayOf(-xOuter, cyT, zFront), 0f, 1f, floatArrayOf(xOuter, cyT, zFront), 1f, 1f, floatArrayOf(xOuter, wy0, zFront), 1f, 0f, floatArrayOf(-xOuter, wy0, zFront), 0f, 0f, 0f, 0f, 1f, MAT_PLASTIC_FRONT)
    // Top, Left, Right apron strips around sticker well
    addOrientedQuad(out, floatArrayOf(-xOuter, wy1, zFront), 0f, 1f, floatArrayOf(xOuter, wy1, zFront), 1f, 1f, floatArrayOf(xOuter, 0.148f, zFront), 1f, 0f, floatArrayOf(-xOuter, 0.148f, zFront), 0f, 0f, 0f, 0f, 1f, MAT_PLASTIC_FRONT)
    addOrientedQuad(out, floatArrayOf(-xOuter, wy0, zFront), 0f, 1f, floatArrayOf(wx0, wy0, zFront), 1f, 1f, floatArrayOf(wx0, wy1, zFront), 1f, 0f, floatArrayOf(-xOuter, wy1, zFront), 0f, 0f, 0f, 0f, 1f, MAT_PLASTIC_FRONT)
    addOrientedQuad(out, floatArrayOf(wx1, wy0, zFront), 0f, 1f, floatArrayOf(xOuter, wy0, zFront), 1f, 1f, floatArrayOf(xOuter, wy1, zFront), 1f, 0f, floatArrayOf(wx1, wy1, zFront), 0f, 0f, 0f, 0f, 1f, MAT_PLASTIC_FRONT)

    // Two apron fill triangles beside ▼ chevron + physical recessed ▼ cavity
    val triApex = floatArrayOf(0f, cyB, zFront)
    val triLeft = floatArrayOf(cxL, cyT, zFront)
    val triRight = floatArrayOf(cxR, cyT, zFront)
    val triCenter = floatArrayOf(0f, (cyB + cyT) * 0.52f, zFront - 0.008f)
    addOrientedTri(out, floatArrayOf(cxL, cyB, zFront), 0f, 1f, triApex, 1f, 1f, triLeft, 0f, 0f, 0f, 0f, 1f, MAT_PLASTIC_FRONT)
    addOrientedTri(out, triApex, 0f, 1f, floatArrayOf(cxR, cyB, zFront), 1f, 1f, triRight, 1f, 0f, 0f, 0f, 1f, MAT_PLASTIC_FRONT)
    addOrientedTri(out, triLeft, 0f, 0f, triRight, 1f, 0f, triCenter, 0.5f, 0.5f, 0f, -0.7f, 0.7f, MAT_PLASTIC_FRONT)
    addOrientedTri(out, triLeft, 0f, 0f, triCenter, 0.5f, 0.5f, triApex, 0.5f, 1f, 0.6f, 0.4f, 0.7f, MAT_PLASTIC_FRONT)
    addOrientedTri(out, triCenter, 0.5f, 0.5f, triRight, 1f, 0f, triApex, 0.5f, 1f, -0.6f, 0.4f, 0.7f, MAT_PLASTIC_FRONT)

    // 4 inner beveled walls of the recessed sticker well
    addOrientedQuad(out, floatArrayOf(wx0, wy0, zFront), 0f, 1f, floatArrayOf(wx0 + 0.008f, wy0 + 0.008f, zWell), 1f, 1f, floatArrayOf(wx0 + 0.008f, wy1 - 0.008f, zWell), 1f, 0f, floatArrayOf(wx0, wy1, zFront), 0f, 0f, 0.7f, 0f, 0.7f, MAT_PLASTIC_FRONT)
    addOrientedQuad(out, floatArrayOf(wx1 - 0.008f, wy0 + 0.008f, zWell), 0f, 1f, floatArrayOf(wx1, wy0, zFront), 1f, 1f, floatArrayOf(wx1, wy1, zFront), 1f, 0f, floatArrayOf(wx1 - 0.008f, wy1 - 0.008f, zWell), 0f, 0f, -0.7f, 0f, 0.7f, MAT_PLASTIC_FRONT)
    addOrientedQuad(out, floatArrayOf(wx0, wy0, zFront), 0f, 1f, floatArrayOf(wx1, wy0, zFront), 1f, 1f, floatArrayOf(wx1 - 0.008f, wy0 + 0.008f, zWell), 1f, 0f, floatArrayOf(wx0 + 0.008f, wy0 + 0.008f, zWell), 0f, 0f, 0f, 0.7f, 0.7f, MAT_PLASTIC_FRONT)
    addOrientedQuad(out, floatArrayOf(wx0 + 0.008f, wy1 - 0.008f, zWell), 0f, 1f, floatArrayOf(wx1 - 0.008f, wy1 - 0.008f, zWell), 1f, 1f, floatArrayOf(wx1, wy1, zFront), 1f, 0f, floatArrayOf(wx0, wy1, zFront), 0f, 0f, 0f, -0.7f, 0.7f, MAT_PLASTIC_FRONT)

    // Glossy Vinyl Sticker Seated Inside Sticker Well
    addOrientedQuad(
        out,
        floatArrayOf(wx0 + 0.009f, wy0 + 0.009f, zWell + 0.002f), 0f, 1f,
        floatArrayOf(wx1 - 0.009f, wy0 + 0.009f, zWell + 0.002f), 1f, 1f,
        floatArrayOf(wx1 - 0.009f, wy1 - 0.009f, zWell + 0.002f), 1f, 0f,
        floatArrayOf(wx0 + 0.009f, wy1 - 0.009f, zWell + 0.002f), 0f, 0f,
        0f, 0f, 1f, MAT_CART_LABEL
    )

    // 3. Flared Upper Grip Brow + Recessed "GAME BOY ADVANCE" Pill Trough + 3 Physical Side Grip Ribs
    val bw = 0.538f
    val bzFront = hd + 0.015f
    val bzBack = -hd - 0.006f
    // Tapered transition lip at y = 0.145 -> 0.175
    addOrientedQuad(
        out,
        floatArrayOf(-hw, 0.145f, zFront), 0f, 1f,
        floatArrayOf(hw, 0.145f, zFront), 1f, 1f,
        floatArrayOf(bw, 0.175f, bzFront), 1f, 0f,
        floatArrayOf(-bw, 0.175f, bzFront), 0f, 0f,
        0f, -0.55f, 0.83f, MAT_PLASTIC_FRONT
    )
    addOrientedQuad(
        out,
        floatArrayOf(hw, 0.145f, -hd), 0f, 1f,
        floatArrayOf(-hw, 0.145f, -hd), 1f, 1f,
        floatArrayOf(-bw, 0.175f, bzBack), 1f, 0f,
        floatArrayOf(bw, 0.175f, bzBack), 0f, 0f,
        0f, -0.55f, -0.83f, MAT_PLASTIC_BACK
    )
    // Underside side taper ramp caps closing flared wings watertightly
    addOrientedQuad(
        out,
        floatArrayOf(-bw, 0.175f, bzBack), 0f, 1f,
        floatArrayOf(-hw, 0.145f, -hd), 1f, 1f,
        floatArrayOf(-hw, 0.145f, zFront), 1f, 0f,
        floatArrayOf(-bw, 0.175f, bzFront), 0f, 0f,
        -0.75f, -0.66f, 0f, MAT_PLASTIC_FRONT
    )
    addOrientedQuad(
        out,
        floatArrayOf(hw, 0.145f, zFront), 0f, 1f,
        floatArrayOf(hw, 0.145f, -hd), 1f, 1f,
        floatArrayOf(bw, 0.175f, bzBack), 1f, 0f,
        floatArrayOf(bw, 0.175f, bzFront), 0f, 0f,
        0.75f, -0.66f, 0f, MAT_PLASTIC_FRONT
    )

    // Arched upper brow crest (8 horizontal segments across X)
    fun browTopY(x: Float): Float = 0.285f + 0.032f * cos((x / bw) * (PI / 2.0)).toFloat()
    val segs = 8
    val hdrX0 = -0.375f; val hdrX1 = 0.375f
    val hdrY0 = 0.186f; val hdrY1 = 0.278f
    val hdrRecessZ = bzFront - 0.012f

    // Frame surrounding header pill recess on front of flared brow
    addOrientedQuad(out, floatArrayOf(-bw, 0.175f, bzFront), 0f, 1f, floatArrayOf(hdrX0, 0.175f, bzFront), 1f, 1f, floatArrayOf(hdrX0, browTopY(hdrX0), bzFront), 1f, 0f, floatArrayOf(-bw, browTopY(-bw), bzFront), 0f, 0f, 0f, 0f, 1f, MAT_PLASTIC_FRONT)
    addOrientedQuad(out, floatArrayOf(hdrX1, 0.175f, bzFront), 0f, 1f, floatArrayOf(bw, 0.175f, bzFront), 1f, 1f, floatArrayOf(bw, browTopY(bw), bzFront), 1f, 0f, floatArrayOf(hdrX1, browTopY(hdrX1), bzFront), 0f, 0f, 0f, 0f, 1f, MAT_PLASTIC_FRONT)
    addOrientedQuad(out, floatArrayOf(hdrX0, 0.175f, bzFront), 0f, 1f, floatArrayOf(hdrX1, 0.175f, bzFront), 1f, 1f, floatArrayOf(hdrX1, hdrY0, bzFront), 1f, 0f, floatArrayOf(hdrX0, hdrY0, bzFront), 0f, 0f, 0f, 0f, 1f, MAT_PLASTIC_FRONT)

    // Smooth arched cap & top bevel above header recess
    for (i in 0 until segs) {
        val xa = -bw + (2f * bw) * (i / segs.toFloat())
        val xb = -bw + (2f * bw) * ((i + 1) / segs.toFloat())
        val ya = browTopY(xa)
        val yb = browTopY(xb)
        // Top arched crown (+Y)
        addOrientedQuad(
            out,
            floatArrayOf(xa, ya, bzFront), 0f, 1f,
            floatArrayOf(xb, yb, bzFront), 1f, 1f,
            floatArrayOf(xb, yb, bzBack), 1f, 0f,
            floatArrayOf(xa, ya, bzBack), 0f, 0f,
            0f, 1f, 0f, MAT_PLASTIC_FRONT
        )
        // Front crown face above header pill where overlapping hdrX0..hdrX1
        val cx0 = maxOf(xa, hdrX0)
        val cx1 = minOf(xb, hdrX1)
        if (cx1 > cx0) {
            addOrientedQuad(
                out,
                floatArrayOf(cx0, hdrY1, bzFront), 0f, 1f,
                floatArrayOf(cx1, hdrY1, bzFront), 1f, 1f,
                floatArrayOf(cx1, browTopY(cx1), bzFront), 1f, 0f,
                floatArrayOf(cx0, browTopY(cx0), bzFront), 0f, 0f,
                0f, 0f, 1f, MAT_PLASTIC_FRONT
            )
        }
        // Back upper brow arch
        addOrientedQuad(
            out,
            floatArrayOf(xb, 0.175f, bzBack), 0f, 1f,
            floatArrayOf(xa, 0.175f, bzBack), 1f, 1f,
            floatArrayOf(xa, ya, bzBack), 1f, 0f,
            floatArrayOf(xb, yb, bzBack), 0f, 0f,
            0f, 0f, -1f, MAT_PLASTIC_BACK
        )
    }

    // Flared left/right wing walls + 3 physical finger-grip ribs per shoulder!
    addBoxSegment(out, -bw, -hw, 0.175f, browTopY(-bw), seamZ, bzFront, MAT_PLASTIC_FRONT, MAT_PLASTIC_FRONT, MAT_PLASTIC_FRONT, MAT_PLASTIC_FRONT)
    addBoxSegment(out, hw, bw, 0.175f, browTopY(bw), seamZ, bzFront, MAT_PLASTIC_FRONT, MAT_PLASTIC_FRONT, MAT_PLASTIC_FRONT, MAT_PLASTIC_FRONT)
    addBoxSegment(out, -bw, -hw, 0.175f, browTopY(-bw), bzBack, seamZ, MAT_PLASTIC_BACK, MAT_PLASTIC_BACK, MAT_PLASTIC_BACK, MAT_PLASTIC_BACK)
    addBoxSegment(out, hw, bw, 0.175f, browTopY(bw), bzBack, seamZ, MAT_PLASTIC_BACK, MAT_PLASTIC_BACK, MAT_PLASTIC_BACK, MAT_PLASTIC_BACK)

    for (g in 0 until 3) {
        val gy0 = 0.194f + g * 0.028f
        val gy1 = gy0 + 0.013f
        addBoxSegment(out, -bw - 0.008f, -bw, gy0, gy1, bzBack + 0.01f, bzFront - 0.01f, MAT_PLASTIC_FRONT, MAT_PLASTIC_BACK, MAT_PLASTIC_FRONT, MAT_PLASTIC_FRONT)
        addBoxSegment(out, bw, bw + 0.008f, gy0, gy1, bzBack + 0.01f, bzFront - 0.01f, MAT_PLASTIC_FRONT, MAT_PLASTIC_BACK, MAT_PLASTIC_FRONT, MAT_PLASTIC_FRONT)
    }

    // Recessed "GAME BOY ADVANCE" pill bed + 4 inner beveled trough walls
    addOrientedQuad(out, floatArrayOf(hdrX0, hdrY0, hdrRecessZ), 0f, 1f, floatArrayOf(hdrX1, hdrY0, hdrRecessZ), 1f, 1f, floatArrayOf(hdrX1, hdrY1, hdrRecessZ), 1f, 0f, floatArrayOf(hdrX0, hdrY1, hdrRecessZ), 0f, 0f, 0f, 0f, 1f, MAT_CART_HEADER)
    addOrientedQuad(out, floatArrayOf(hdrX0, hdrY0, bzFront), 0f, 1f, floatArrayOf(hdrX0, hdrY0, hdrRecessZ), 1f, 1f, floatArrayOf(hdrX0, hdrY1, hdrRecessZ), 1f, 0f, floatArrayOf(hdrX0, hdrY1, bzFront), 0f, 0f, 1f, 0f, 0f, MAT_PLASTIC_FRONT)
    addOrientedQuad(out, floatArrayOf(hdrX1, hdrY0, hdrRecessZ), 0f, 1f, floatArrayOf(hdrX1, hdrY0, bzFront), 1f, 1f, floatArrayOf(hdrX1, hdrY1, bzFront), 1f, 0f, floatArrayOf(hdrX1, hdrY1, hdrRecessZ), 0f, 0f, -1f, 0f, 0f, MAT_PLASTIC_FRONT)
    addOrientedQuad(out, floatArrayOf(hdrX0, hdrY0, bzFront), 0f, 1f, floatArrayOf(hdrX1, hdrY0, bzFront), 1f, 1f, floatArrayOf(hdrX1, hdrY0, hdrRecessZ), 1f, 0f, floatArrayOf(hdrX0, hdrY0, hdrRecessZ), 0f, 0f, 0f, 1f, 0f, MAT_PLASTIC_FRONT)
    addOrientedQuad(out, floatArrayOf(hdrX0, hdrY1, hdrRecessZ), 0f, 1f, floatArrayOf(hdrX1, hdrY1, hdrRecessZ), 1f, 1f, floatArrayOf(hdrX1, hdrY1, bzFront), 1f, 0f, floatArrayOf(hdrX0, hdrY1, bzFront), 0f, 0f, 0f, -1f, 0f, MAT_PLASTIC_FRONT)

    // 4. Back Shell Molding + Recessed Label/Grip Area + Tri-Wing Screw Boss
    val zBack = -hd
    val bx0 = -0.36f; val bx1 = 0.36f
    val by0 = -0.18f; val by1 = 0.13f
    val zBackRecess = zBack + 0.007f
    addOrientedQuad(out, floatArrayOf(xOuter, yOuterBot, zBack), 0f, 1f, floatArrayOf(-xOuter, yOuterBot, zBack), 1f, 1f, floatArrayOf(-xOuter, by0, zBack), 1f, 0f, floatArrayOf(xOuter, by0, zBack), 0f, 0f, 0f, 0f, -1f, MAT_PLASTIC_BACK)
    addOrientedQuad(out, floatArrayOf(xOuter, by1, zBack), 0f, 1f, floatArrayOf(-xOuter, by1, zBack), 1f, 1f, floatArrayOf(-xOuter, 0.175f, zBack), 1f, 0f, floatArrayOf(xOuter, 0.175f, zBack), 0f, 0f, 0f, 0f, -1f, MAT_PLASTIC_BACK)
    addOrientedQuad(out, floatArrayOf(-bx1, by0, zBack), 0f, 1f, floatArrayOf(-xOuter, by0, zBack), 1f, 1f, floatArrayOf(-xOuter, by1, zBack), 1f, 0f, floatArrayOf(-bx1, by1, zBack), 0f, 0f, 0f, 0f, -1f, MAT_PLASTIC_BACK)
    addOrientedQuad(out, floatArrayOf(xOuter, by0, zBack), 0f, 1f, floatArrayOf(bx1, by0, zBack), 1f, 1f, floatArrayOf(bx1, by1, zBack), 1f, 0f, floatArrayOf(xOuter, by1, zBack), 0f, 0f, 0f, 0f, -1f, MAT_PLASTIC_BACK)
    addOrientedQuad(out, floatArrayOf(bx1, by0, zBackRecess), 0f, 1f, floatArrayOf(bx0, by0, zBackRecess), 1f, 1f, floatArrayOf(bx0, by1, zBackRecess), 1f, 0f, floatArrayOf(bx1, by1, zBackRecess), 0f, 0f, 0f, 0f, -1f, MAT_PLASTIC_BACK)

    // Back recessed tri-wing screw boss cavity at (0, 0.085)
    addBoxSegment(out, -0.026f, 0.026f, 0.062f, 0.114f, zBack - 0.002f, zBackRecess, MAT_PLASTIC_BACK, MAT_GOLD_PINS, MAT_PLASTIC_BACK, MAT_PLASTIC_BACK)

    // 5. Recessed Bottom Gold Pin Strip peeking just inside connector opening (y = yBot - 0.004)
    addBoxSegment(out, -0.37f, 0.37f, yBot - 0.003f, yBot + 0.036f, -0.016f, 0.016f, MAT_GOLD_PINS, MAT_GOLD_PINS, MAT_PCB_INNER, MAT_PCB_INNER)

    return out.toFloatArray()
}

/**
 * Internal emerald PCB + ROM/SRAM chips + silver CR1616 RTC battery visible inside translucent cartridges.
 */
internal fun buildCartridgeInternalPcbMesh(): FloatArray {
    val out = mutableListOf<Float>()
    // Emerald fiberglass PCB substrate
    addBoxSegment(out, -0.43f, 0.43f, -0.29f, 0.16f, -0.014f, 0.014f, MAT_PCB_INNER, MAT_PCB_INNER, MAT_PCB_INNER, MAT_PCB_INNER)
    // Lower gold contact finger tongue
    addBoxSegment(out, -0.38f, 0.38f, -0.305f, -0.22f, -0.016f, 0.016f, MAT_GOLD_PINS, MAT_GOLD_PINS, MAT_GOLD_PINS, MAT_GOLD_PINS)
    // Black epoxy ROM IC & SRAM IC packages mounted on PCB front
    addBoxSegment(out, -0.30f, -0.04f, -0.14f, 0.05f, 0.014f, 0.036f, MAT_PLASTIC_BACK, MAT_PLASTIC_BACK, MAT_PLASTIC_BACK, MAT_PLASTIC_BACK)
    addBoxSegment(out, 0.04f, 0.24f, -0.15f, -0.01f, 0.014f, 0.032f, MAT_PLASTIC_BACK, MAT_PLASTIC_BACK, MAT_PLASTIC_BACK, MAT_PLASTIC_BACK)
    // Round silver RTC battery tab at upper-right
    addBoxSegment(out, 0.12f, 0.33f, 0.02f, 0.14f, 0.014f, 0.036f, MAT_GOLD_PINS, MAT_GOLD_PINS, MAT_GOLD_PINS, MAT_GOLD_PINS)
    return out.toFloatArray()
}

/**
 * Grounded studio shadow quad lying flush at y = -0.715f beneath Box and Cartridge.
 */
internal fun buildContactShadowMesh(): FloatArray {
    val out = mutableListOf<Float>()
    val y = -0.715f
    addOrientedQuad(
        out,
        floatArrayOf(-1.55f, y, 1.25f), 0f, 1f,
        floatArrayOf(1.55f, y, 1.25f), 1f, 1f,
        floatArrayOf(1.55f, y, -1.15f), 1f, 0f,
        floatArrayOf(-1.55f, y, -1.15f), 0f, 0f,
        0f, 1f, 0f, MAT_SHADOW
    )
    return out.toFloatArray()
}

private class Box3DRenderer : GLSurfaceView.Renderer {
    private var program = 0
    private var boxVbo = 0
    private var cartVbo = 0
    private var cartPcbVbo = 0
    private var shadowVbo = 0
    private var boxVertCount = 0
    private var cartVertCount = 0
    private var cartPcbVertCount = 0
    private var shadowVertCount = 0

    private var coverTexId = 0
    private var backTexId = 0
    private var spineTexId = 0
    private var labelTexId = 0
    private var headerTexId = 0

    @Volatile private var pendingCoverBmp: Bitmap? = null
    @Volatile private var pendingBackBmp: Bitmap? = null
    @Volatile private var pendingSpineBmp: Bitmap? = null
    @Volatile private var pendingLabelBmp: Bitmap? = null
    @Volatile private var pendingHeaderBmp: Bitmap? = null
    @Volatile private var texturesDirty = false

    @Volatile var shellFrontRgb = floatArrayOf(0.22f, 0.24f, 0.29f)
    @Volatile var shellBackRgb = floatArrayOf(0.20f, 0.22f, 0.27f)
    @Volatile var boxTrimRgb = floatArrayOf(0.14f, 0.16f, 0.24f)
    @Volatile var isCartridgeTranslucent = false

    // Default resting state is strictly stationary, front-facing, upright (0f, 0f)
    @Volatile var userYawOffset = 0f
    @Volatile var userPitchOffset = 0f
    @Volatile var targetYawOffset: Float? = null
    @Volatile var targetPitchOffset: Float? = null
    @Volatile var stickVelX = 0f
    @Volatile var stickVelY = 0f

    private var maxAnisotropy = 1f

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val tempMatrix = FloatArray(16)

    fun resetPose(animated: Boolean = false) {
        if (animated) {
            targetYawOffset = 0f
            targetPitchOffset = 0f
        } else {
            userYawOffset = 0f
            userPitchOffset = 0f
            targetYawOffset = null
            targetPitchOffset = null
        }
    }

    fun setPreparedArtwork(
        cover: Bitmap,
        back: Bitmap,
        spine: Bitmap,
        label: Bitmap,
        headerEmboss: Bitmap,
        shellSpec: CartridgeShellSpec,
        trimRgb: FloatArray,
        resetAngle: Boolean
    ) {
        pendingCoverBmp = cover
        pendingBackBmp = back
        pendingSpineBmp = spine
        pendingLabelBmp = label
        pendingHeaderBmp = headerEmboss
        shellFrontRgb = shellSpec.frontRgb
        shellBackRgb = shellSpec.backRgb
        boxTrimRgb = trimRgb
        isCartridgeTranslucent = shellSpec.translucent
        texturesDirty = true
        if (resetAngle) {
            resetPose(animated = false)
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        program = 0
        boxVbo = 0
        cartVbo = 0
        cartPcbVbo = 0
        shadowVbo = 0
        coverTexId = 0
        backTexId = 0
        spineTexId = 0
        labelTexId = 0
        headerTexId = 0

        val exts = GLES30.glGetString(GLES30.GL_EXTENSIONS).orEmpty()
        if (exts.contains("GL_EXT_texture_filter_anisotropic")) {
            val buf = FloatArray(1)
            GLES30.glGetFloatv(0x84FF, buf, 0)
            maxAnisotropy = buf[0].coerceIn(1f, 4f)
        }

        GLES30.glClearColor(0f, 0f, 0f, 0f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)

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
            uniform sampler2D uHeaderTex;
            uniform vec3 uPlasticColor;
            uniform vec3 uPlasticBackColor;
            uniform vec3 uBoxTrimColor;
            uniform float uTranslucent;
            uniform float uForceAlpha;
            layout(location = 0) out vec4 fragColor;

            float sdRoundBox2D(vec2 p, vec2 b, float r) {
                vec2 q = abs(p) - b + vec2(r);
                return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
            }

            void main() {
                if (vMatId > 8.5 && vMatId < 9.5) {
                    // Ground contact shadow plane in world space (box footprint + cartridge footprint)
                    vec2 boxRel = vWorldPos.xz - vec2(-0.33, -0.14);
                    float dBox = sdRoundBox2D(boxRel, vec2(0.73, 0.16), 0.05);
                    vec2 cartRel = vWorldPos.xz - vec2(0.49, 0.46);
                    float dCart = sdRoundBox2D(cartRel, vec2(0.51, 0.10), 0.04);
                    float sBox = smoothstep(0.24, -0.02, dBox) * 0.42;
                    float sCart = smoothstep(0.20, -0.02, dCart) * 0.44;
                    float shadowA = clamp(max(sBox, sCart), 0.0, 0.48);
                    fragColor = vec4(0.0, 0.0, 0.0, shadowA);
                    return;
                }

                vec3 N = normalize(vNormal);
                if (!gl_FrontFacing) N = -N;
                vec3 V = normalize(vec3(0.0, 0.10, 4.75) - vWorldPos);
                vec3 Lkey = normalize(vec3(2.4, 3.2, 4.2));
                vec3 Lfill = normalize(vec3(-2.6, 0.9, 3.2));
                vec3 Lrim = normalize(vec3(0.2, 2.6, -2.5));

                float outAlpha = uForceAlpha;
                vec3 baseCol = vec3(0.2);
                float roughness = 0.45;
                float metallic = 0.0;

                if (vMatId < 0.5) {
                    // Retail box front cover (satin printed cardstock)
                    baseCol = texture(uMainTex, vUv).rgb;
                    roughness = 0.42;
                } else if (vMatId < 1.5) {
                    // Retail box spine
                    baseCol = texture(uSpineTex, vUv).rgb;
                    roughness = 0.44;
                } else if (vMatId > 2.5 && vMatId < 3.5) {
                    // Retail box back
                    baseCol = texture(uBackTex, vUv).rgb;
                    roughness = 0.44;
                } else if (vMatId > 9.5) {
                    // Retail box tuck flaps
                    baseCol = uBoxTrimColor;
                    roughness = 0.58;
                } else if (vMatId > 4.5 && vMatId < 5.5) {
                    // Glossy vinyl AGB-002 cartridge label (always opaque paper/vinyl even on translucent shells)
                    baseCol = texture(uMainTex, vUv).rgb;
                    float edgeV = min(min(vUv.x, 1.0 - vUv.x), min(vUv.y, 1.0 - vUv.y));
                    float ao = smoothstep(0.0, 0.045, edgeV);
                    baseCol *= mix(0.76, 1.0, ao);
                    outAlpha = 1.0;
                    roughness = 0.18;
                } else if (vMatId > 5.5 && vMatId < 6.5) {
                    // Molded "GAME BOY ADVANCE" embossed pill recess
                    vec3 hData = texture(uHeaderTex, vUv).rgb;
                    vec2 grad = (hData.rg - 0.5) * 1.45;
                    N = normalize(N + vec3(-grad.x, grad.y, 0.0));
                    baseCol = uPlasticColor * mix(0.84, 1.08, hData.b);
                    roughness = 0.50;
                    if (uTranslucent > 0.5 && uForceAlpha < 0.99) {
                        float edgeTint = 1.0 - max(dot(N, V), 0.0);
                        outAlpha = clamp(mix(uForceAlpha * 0.92, 0.96, edgeTint), 0.68, 0.96);
                        roughness = 0.22;
                    }
                } else if (vMatId > 6.5 && vMatId < 7.5) {
                    // 32 metallic gold connector pins + green divider
                    float pinGrid = fract(vLocalPos.x * 42.0);
                    bool isGoldPin = step(0.32, pinGrid) > 0.5 && vLocalPos.y < -0.22;
                    baseCol = isGoldPin ? vec3(0.86, 0.69, 0.24) : vec3(0.78, 0.80, 0.84);
                    metallic = isGoldPin ? 0.85 : 0.70;
                    outAlpha = 1.0;
                    roughness = 0.22;
                } else if (vMatId > 7.5 && vMatId < 8.5) {
                    // Translucent internal emerald PCB & copper traces
                    float trace = step(0.72, fract(vLocalPos.x * 24.0 + vLocalPos.y * 10.0));
                    baseCol = mix(vec3(0.06, 0.30, 0.16), vec3(0.16, 0.52, 0.26), trace);
                    outAlpha = 1.0;
                    roughness = 0.32;
                } else {
                    // Nintendo ABS injection-molded plastic with fine pebble micro-grain
                    bool isBackPlastic = (vMatId > 3.5 && vMatId < 4.5);
                    baseCol = isBackPlastic ? uPlasticBackColor : uPlasticColor;
                    float grain = fract(sin(dot(floor(vLocalPos.xy * 180.0), vec2(12.9898, 78.233))) * 43758.5453);
                    baseCol *= (0.97 + grain * 0.055);
                    roughness = 0.56;
                    if (uTranslucent > 0.5 && uForceAlpha < 0.99) {
                        float edgeTint = 1.0 - max(dot(N, V), 0.0);
                        outAlpha = clamp(mix(uForceAlpha * 0.88, 0.95, edgeTint), 0.64, 0.96);
                        roughness = 0.20;
                    }
                }

                float diffKey = max(dot(N, Lkey), 0.0);
                float diffFill = max(dot(N, Lfill), 0.0);
                float diffRim = max(dot(N, Lrim), 0.0);
                float hemi = 0.5 + 0.5 * N.y;

                vec3 ambient = baseCol * mix(vec3(0.30, 0.32, 0.36), vec3(0.42, 0.44, 0.48), hemi);
                vec3 keyLight = baseCol * vec3(1.02, 0.99, 0.95) * diffKey * 0.66;
                vec3 fillLight = baseCol * vec3(0.86, 0.92, 1.0) * diffFill * 0.24;

                vec3 H = normalize(Lkey + V);
                float shininess = mix(18.0, 92.0, 1.0 - roughness);
                float specStrength = mix(0.08, 0.42, 1.0 - roughness);
                vec3 specCol = mix(vec3(1.0), baseCol * 1.4, metallic);
                vec3 spec = specCol * pow(max(dot(N, H), 0.0), shininess) * specStrength;

                float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.6);
                vec3 rim = mix(vec3(0.92), baseCol, 0.35) * (fresnel * (0.14 + 0.16 * diffRim));

                vec3 lit = ambient + keyLight + fillLight + spec + rim;
                fragColor = vec4(clamp(lit, 0.0, 1.0), outAlpha);
            }
        """.trimIndent()

        program = linkProg(vs, fs)

        val boxMesh = buildRetailBoxMesh()
        boxVertCount = boxMesh.size / 9
        boxVbo = createVbo(boxMesh)

        val cartMesh = buildCartridgeMesh()
        cartVertCount = cartMesh.size / 9
        cartVbo = createVbo(cartMesh)

        val pcbMesh = buildCartridgeInternalPcbMesh()
        cartPcbVertCount = pcbMesh.size / 9
        cartPcbVbo = createVbo(pcbMesh)

        val shadowMesh = buildContactShadowMesh()
        shadowVertCount = shadowMesh.size / 9
        shadowVbo = createVbo(shadowMesh)

        coverTexId = createEmptyTex()
        backTexId = createEmptyTex()
        spineTexId = createEmptyTex()
        labelTexId = createEmptyTex()
        headerTexId = createEmptyTex()
        texturesDirty = true
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / max(1, height).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 29f, aspect, 0.5f, 30f)
        Matrix.setLookAtM(viewMatrix, 0, 0f, 0.06f, 4.75f, 0.05f, -0.02f, 0f, 0f, 1f, 0f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        if (program == 0) return

        if (texturesDirty) {
            texturesDirty = false
            pendingCoverBmp?.let { bmp -> uploadBitmap(coverTexId, bmp); if (!bmp.isRecycled) bmp.recycle(); pendingCoverBmp = null }
            pendingBackBmp?.let { bmp -> uploadBitmap(backTexId, bmp); if (!bmp.isRecycled) bmp.recycle(); pendingBackBmp = null }
            pendingSpineBmp?.let { bmp -> uploadBitmap(spineTexId, bmp); if (!bmp.isRecycled) bmp.recycle(); pendingSpineBmp = null }
            pendingLabelBmp?.let { bmp -> uploadBitmap(labelTexId, bmp); if (!bmp.isRecycled) bmp.recycle(); pendingLabelBmp = null }
            pendingHeaderBmp?.let { bmp -> uploadBitmap(headerTexId, bmp); if (!bmp.isRecycled) bmp.recycle(); pendingHeaderBmp = null }
        }

        // Manual inspection only — NO automatic idle rotation or vertical bobbing!
        if (abs(stickVelX) > 0.05f || abs(stickVelY) > 0.05f) {
            targetYawOffset = null
            targetPitchOffset = null
            userYawOffset += stickVelX * 2.4f
            userPitchOffset = (userPitchOffset + stickVelY * 1.6f).coerceIn(-45f, 45f)
        } else {
            val ty = targetYawOffset
            val tp = targetPitchOffset
            if (ty != null && tp != null) {
                userYawOffset += (ty - userYawOffset) * 0.20f
                userPitchOffset += (tp - userPitchOffset) * 0.20f
                if (abs(ty - userYawOffset) < 0.25f && abs(tp - userPitchOffset) < 0.25f) {
                    userYawOffset = ty
                    userPitchOffset = tp
                    targetYawOffset = null
                    targetPitchOffset = null
                }
            }
        }

        GLES30.glUseProgram(program)
        val locMvp = GLES30.glGetUniformLocation(program, "uMvp")
        val locModel = GLES30.glGetUniformLocation(program, "uModel")
        val locMainTex = GLES30.glGetUniformLocation(program, "uMainTex")
        val locSpineTex = GLES30.glGetUniformLocation(program, "uSpineTex")
        val locBackTex = GLES30.glGetUniformLocation(program, "uBackTex")
        val locHeaderTex = GLES30.glGetUniformLocation(program, "uHeaderTex")
        val locPlastic = GLES30.glGetUniformLocation(program, "uPlasticColor")
        val locPlasticBack = GLES30.glGetUniformLocation(program, "uPlasticBackColor")
        val locBoxTrim = GLES30.glGetUniformLocation(program, "uBoxTrimColor")
        val locTrans = GLES30.glGetUniformLocation(program, "uTranslucent")
        val locForceAlpha = GLES30.glGetUniformLocation(program, "uForceAlpha")

        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, spineTexId)
        GLES30.glUniform1i(locSpineTex, 1)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, backTexId)
        GLES30.glUniform1i(locBackTex, 2)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE3)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, headerTexId)
        GLES30.glUniform1i(locHeaderTex, 3)

        // 0. Draw Grounded Contact Shadow Plane (blended gently onto clear background)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDepthMask(false)
        Matrix.setIdentityM(modelMatrix, 0)
        drawMesh(shadowVbo, shadowVertCount, coverTexId, locMvp, locModel, locMainTex, locPlastic, locPlasticBack, locBoxTrim, locTrans, locForceAlpha, shellFrontRgb, shellBackRgb, boxTrimRgb, 0f, 1f)
        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)

        // 1. Draw Retail Box (upright, stationary, slightly angled +11° so left spine thickness reads clearly while cover faces front)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, -0.33f, 0.00f, -0.14f)
        Matrix.rotateM(modelMatrix, 0, userPitchOffset * 0.65f, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, 11f + userYawOffset * 0.72f, 0f, 1f, 0f)
        drawMesh(boxVbo, boxVertCount, coverTexId, locMvp, locModel, locMainTex, locPlastic, locPlasticBack, locBoxTrim, locTrans, locForceAlpha, shellFrontRgb, shellBackRgb, boxTrimRgb, 0f, 1f)

        // 2. Draw Upright, Stationary, Straight Front-Facing AGB-002 GBA Cartridge
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0.49f, -0.38f, 0.46f)
        Matrix.rotateM(modelMatrix, 0, userPitchOffset, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, userYawOffset, 0f, 1f, 0f)

        if (isCartridgeTranslucent) {
            // Pass 2a: far plastic shell interior wall
            GLES30.glCullFace(GLES30.GL_FRONT)
            drawMesh(cartVbo, cartVertCount, labelTexId, locMvp, locModel, locMainTex, locPlastic, locPlasticBack, locBoxTrim, locTrans, locForceAlpha, shellFrontRgb, shellBackRgb, boxTrimRgb, 1f, 1f)
            // Pass 2b: opaque inner emerald PCB, chips & RTC battery
            GLES30.glCullFace(GLES30.GL_BACK)
            drawMesh(cartPcbVbo, cartPcbVertCount, labelTexId, locMvp, locModel, locMainTex, locPlastic, locPlasticBack, locBoxTrim, locTrans, locForceAlpha, shellFrontRgb, shellBackRgb, boxTrimRgb, 1f, 1f)
            // Pass 2c: translucent outer shell over PCB keeping SurfaceFlinger alpha = 1.0
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFuncSeparate(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA, GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            drawMesh(cartVbo, cartVertCount, labelTexId, locMvp, locModel, locMainTex, locPlastic, locPlasticBack, locBoxTrim, locTrans, locForceAlpha, shellFrontRgb, shellBackRgb, boxTrimRgb, 1f, 0.78f)
            GLES30.glDisable(GLES30.GL_BLEND)
        } else {
            GLES30.glCullFace(GLES30.GL_BACK)
            drawMesh(cartVbo, cartVertCount, labelTexId, locMvp, locModel, locMainTex, locPlastic, locPlasticBack, locBoxTrim, locTrans, locForceAlpha, shellFrontRgb, shellBackRgb, boxTrimRgb, 0f, 1f)
        }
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
        locBoxTrim: Int,
        locTrans: Int,
        locForceAlpha: Int,
        plasticFrontColor: FloatArray,
        plasticBackColor: FloatArray,
        trimColor: FloatArray,
        translucent: Float,
        forceAlpha: Float
    ) {
        Matrix.multiplyMM(tempMatrix, 0, viewMatrix, 0, modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, tempMatrix, 0)

        GLES30.glUniformMatrix4fv(locMvp, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(locModel, 1, false, modelMatrix, 0)
        GLES30.glUniform3fv(locPlastic, 1, plasticFrontColor, 0)
        GLES30.glUniform3fv(locPlasticBack, 1, plasticBackColor, 0)
        GLES30.glUniform3fv(locBoxTrim, 1, trimColor, 0)
        GLES30.glUniform1f(locTrans, translucent)
        GLES30.glUniform1f(locForceAlpha, forceAlpha)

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
        if (maxAnisotropy > 1f) {
            GLES30.glTexParameterf(GLES30.GL_TEXTURE_2D, 0x84FE, maxAnisotropy)
        }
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
    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                renderer3d.resetPose(animated = true)
                return true
            }
        }
    )

    init {
        setEGLContextClientVersion(3)
        setZOrderOnTop(true)
        holder.setFormat(PixelFormat.TRANSLUCENT)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        setRenderer(renderer3d)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(event)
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
                renderer3d.targetYawOffset = null
                renderer3d.targetPitchOffset = null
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
    val headerEmbossBmp = remember { ProceduralArtGenerator.generateCartHeaderEmbossTexture() }

    LaunchedEffect(coverBitmap, backBitmap, spineBitmap, labelBitmap, shellSpec) {
        val prepared = withContext(Dispatchers.Default) {
            val dominant = ProceduralArtGenerator.extractDominantAccent(coverBitmap, 0xFF283254.toInt())
            val trimRgb = floatArrayOf(
                ((dominant ushr 16) and 0xFF) / 255f * 0.42f,
                ((dominant ushr 8) and 0xFF) / 255f * 0.42f,
                (dominant and 0xFF) / 255f * 0.42f
            )
            Pair(
                arrayOf(
                    coverBitmap.copy(Bitmap.Config.ARGB_8888, false),
                    backBitmap.copy(Bitmap.Config.ARGB_8888, false),
                    spineBitmap.copy(Bitmap.Config.ARGB_8888, false),
                    labelBitmap.copy(Bitmap.Config.ARGB_8888, false),
                    headerEmbossBmp.copy(Bitmap.Config.ARGB_8888, false)
                ),
                trimRgb
            )
        }
        val arr = prepared.first
        glView.renderer3d.setPreparedArtwork(
            cover = arr[0],
            back = arr[1],
            spine = arr[2],
            label = arr[3],
            headerEmboss = arr[4],
            shellSpec = shellSpec,
            trimRgb = prepared.second,
            resetAngle = true
        )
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
