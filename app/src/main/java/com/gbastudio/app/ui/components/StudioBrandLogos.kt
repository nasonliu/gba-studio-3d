package com.gbastudio.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gbastudio.app.ui.theme.LocalLauncherPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Renders authentic, crisp vector manufacturer & publisher logos (zero pixel/voxel blocks)
 * across Layer 1 studio gallery cards, Hero exhibits, and Layer 2 metadata badges.
 */
@Composable
fun StudioBrandLogo(
    studioId: String,
    displayName: String,
    monogram: String,
    accentColor: Color,
    isHero: Boolean = false,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val onLight = palette.isLight
    val neutralInk = if (onLight) Color(0xFF161922) else Color(0xFFF8FAFC)
    val subInk = if (onLight) Color(0xFF525866) else Color(0xFFBAC4DC)

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
    ) {
        val w = maxWidth.value.coerceAtLeast(24f)
        val scale = (w / if (isHero) 128f else 78f).coerceIn(0.32f, 2.2f)

        when (studioId) {
            "nintendo" -> {
                // Classic crimson racetrack pill with white plate & crisp Nintendo lettering
                val boxH = (w * 0.34f).coerceIn(13f, 44f)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .height(boxH.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White)
                        .border((if (isHero) 2.8f else 1.8f).dp, Color(0xFFE60012), RoundedCornerShape(50))
                        .padding(horizontal = (6f * scale).coerceAtLeast(3f).dp)
                ) {
                    Text(
                        text = if (compact && w < 30f) "N" else "Nintendo",
                        color = Color(0xFFE60012),
                        fontSize = (if (compact && w < 30f) 11f else 14f * scale).coerceIn(7f, 24f).sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.SansSerif,
                        letterSpacing = 0.2.sp,
                        maxLines = 1
                    )
                }
            }

            "capcom" -> {
                // Signature Capcom golden-yellow wordmark with bold cobalt-blue frame
                val fs = (if (compact && w < 30f) 9f else 14.5f * scale).coerceIn(7f, 25f)
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                    // Cobalt blue embossed backdrop plate
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth(0.94f)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF003DA5))
                            .border(1.2.dp, Color(0xFFFFD200).copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = (3f * scale).coerceAtLeast(1.5f).dp)
                    ) {
                        val word = if (compact && w < 30f) "CAP" else "CAPCOM"
                        Text(
                            text = word,
                            color = Color(0xFF001C52),
                            fontSize = fs.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.SansSerif,
                            letterSpacing = 0.8.sp,
                            maxLines = 1,
                            modifier = Modifier.offset(x = 1.dp, y = 1.dp)
                        )
                        Text(
                            text = word,
                            color = Color(0xFFFFD200),
                            fontSize = fs.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.SansSerif,
                            letterSpacing = 0.8.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            "konami" -> {
                // Twin orange-red folded Bezier ribbons + bold tracked KONAMI wordmark
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy((3f * scale).coerceAtLeast(1f).dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .size((30f * scale).coerceIn(12f, 52f).dp, (19f * scale).coerceIn(8f, 34f).dp)
                    ) {
                        val cw = size.width
                        val ch = size.height
                        val topWing = Path().apply {
                            moveTo(cw * 0.14f, ch * 0.92f)
                            cubicTo(cw * 0.18f, ch * 0.36f, cw * 0.45f, ch * 0.08f, cw * 0.88f, ch * 0.06f)
                            lineTo(cw * 0.62f, ch * 0.42f)
                            cubicTo(cw * 0.42f, ch * 0.48f, cw * 0.30f, ch * 0.68f, cw * 0.14f, ch * 0.92f)
                            close()
                        }
                        drawPath(topWing, Color(0xFFFF5E1A))
                        val botWing = Path().apply {
                            moveTo(cw * 0.86f, ch * 0.08f)
                            cubicTo(cw * 0.82f, ch * 0.64f, cw * 0.55f, ch * 0.92f, cw * 0.12f, ch * 0.94f)
                            lineTo(cw * 0.38f, ch * 0.58f)
                            cubicTo(cw * 0.58f, ch * 0.52f, cw * 0.70f, ch * 0.32f, cw * 0.86f, ch * 0.08f)
                            close()
                        }
                        drawPath(botWing, Color(0xFFD91E2A))
                    }
                    if (!compact || w >= 34f) {
                        Text(
                            text = "KONAMI",
                            color = neutralInk,
                            fontSize = (11f * scale).coerceIn(7f, 20f).sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.4.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            "square_enix" -> {
                val fs = (10.5f * scale).coerceIn(6.5f, 18f)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = neutralInk)) { append("SQUAR") }
                            withStyle(SpanStyle(color = Color(0xFFD9232E))) { append("E") }
                            if (!compact || w >= 42f) {
                                withStyle(SpanStyle(color = neutralInk)) { append(" ENIX") }
                            }
                        },
                        fontSize = fs.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.SansSerif,
                        letterSpacing = 1.1.sp,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(2.dp))
                    Box(
                        Modifier
                            .fillMaxWidth(0.75f)
                            .height(1.5.dp)
                            .background(Color(0xFFD9232E))
                    )
                }
            }

            "sega" -> {
                // Iconic SEGA cobalt-blue inline speed aesthetic
                val segaBlue = Color(0xFF0089CF)
                val segaLight = if (onLight) Color.White else Color(0xFFE0F4FF)
                val fs = (if (compact && w < 30f) 11f else 17f * scale).coerceIn(8f, 28f)
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (onLight) segaBlue.copy(alpha = 0.08f) else Color(0xFF071B30))
                            .border(1.2.dp, segaBlue, RoundedCornerShape(4.dp))
                            .padding(horizontal = (8f * scale).coerceAtLeast(3f).dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "SEGA",
                            color = segaBlue,
                            fontSize = fs.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.SansSerif,
                            letterSpacing = 2.0.sp,
                            maxLines = 1,
                            modifier = Modifier.offset(x = 0.8.dp, y = 0.8.dp)
                        )
                        Text(
                            text = "SEGA",
                            color = segaLight,
                            fontSize = fs.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.SansSerif,
                            letterSpacing = 2.0.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            "atlus" -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "ATLUS",
                        color = if (onLight) Color(0xFF1D4ED8) else Color(0xFF60A5FA),
                        fontSize = (13.5f * scale).coerceIn(8f, 23f).sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.SansSerif,
                        letterSpacing = 1.4.sp,
                        maxLines = 1
                    )
                    Canvas(modifier = Modifier.fillMaxWidth(0.76f).height((4f * scale).coerceIn(2f, 7f).dp)) {
                        drawRect(Color(0xFF1D4ED8), Offset.Zero, Size(size.width * 0.65f, size.height))
                        drawRect(Color(0xFFEF4444), Offset(size.width * 0.68f, 0f), Size(size.width * 0.32f, size.height))
                    }
                }
            }

            "bandai_namco" -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFFE60012))
                            .padding(horizontal = (4f * scale).coerceAtLeast(2f).dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (compact && w < 30f) "BN" else "BANDAI",
                            color = Color.White,
                            fontSize = (8.5f * scale).coerceIn(6f, 14f).sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                    }
                    if (!compact || w >= 46f) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFFF97316))
                                .padding(horizontal = (5f * scale).coerceAtLeast(3f).dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "namco",
                                color = Color.White,
                                fontSize = (8.5f * scale).coerceIn(6f, 14f).sp,
                                fontWeight = FontWeight.Black,
                                fontStyle = FontStyle.Italic,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            "game_freak" -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Canvas(modifier = Modifier.size((14f * scale).coerceIn(7f, 24f).dp)) {
                            val r = size.minDimension * 0.42f
                            val c = Offset(size.width / 2f, size.height / 2f)
                            drawCircle(Color(0xFF10B981), r, c, style = Stroke(width = size.minDimension * 0.14f))
                            drawCircle(Color(0xFFFACC15), size.minDimension * 0.18f, c)
                        }
                        Text(
                            text = if (compact && w < 34f) "GF" else "GAME FREAK",
                            color = neutralInk,
                            fontSize = (9.5f * scale).coerceIn(6.5f, 17f).sp,
                            fontWeight = FontWeight.Black,
                            fontStyle = FontStyle.Italic,
                            maxLines = 1
                        )
                    }
                }
            }

            "intelligent_systems" -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Canvas(modifier = Modifier.size((18f * scale).coerceIn(9f, 30f).dp)) {
                        val cw = size.width
                        val ch = size.height
                        val p = Path().apply {
                            moveTo(cw * 0.5f, 0f)
                            lineTo(cw, ch * 0.5f)
                            lineTo(cw * 0.5f, ch)
                            lineTo(0f, ch * 0.5f)
                            close()
                        }
                        drawPath(p, Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF14B8A6))))
                    }
                    Text(
                        text = if (compact || w < 64f) "IS" else "INTELLIGENT\nSYSTEMS",
                        color = neutralInk,
                        fontSize = (8.5f * scale).coerceIn(6.5f, 13f).sp,
                        lineHeight = (10f * scale).coerceIn(8f, 15f).sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 2
                    )
                }
            }

            "hal_lab" -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Canvas(modifier = Modifier.size((18f * scale).coerceIn(9f, 28f).dp)) {
                        // Golden nest + trio of white eggs
                        val cw = size.width; val ch = size.height
                        drawOval(Color(0xFFFACC15), Offset(cw * 0.10f, ch * 0.45f), Size(cw * 0.80f, ch * 0.42f))
                        drawOval(Color.White, Offset(cw * 0.22f, ch * 0.22f), Size(cw * 0.25f, ch * 0.34f))
                        drawOval(Color.White, Offset(cw * 0.40f, ch * 0.14f), Size(cw * 0.25f, ch * 0.34f))
                        drawOval(Color.White, Offset(cw * 0.56f, ch * 0.24f), Size(cw * 0.24f, ch * 0.32f))
                    }
                    Text(
                        text = if (compact || w < 64f) "HAL" else "HAL LAB",
                        color = Color(0xFFF43F5E),
                        fontSize = (11.5f * scale).coerceIn(7f, 20f).sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1
                    )
                }
            }

            "camelot" -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(modifier = Modifier.size((24f * scale).coerceIn(10f, 36f).dp, (13f * scale).coerceIn(6f, 20f).dp)) {
                        val cw = size.width; val ch = size.height
                        val crown = Path().apply {
                            moveTo(cw * 0.08f, ch * 0.92f)
                            lineTo(0f, ch * 0.22f)
                            lineTo(cw * 0.28f, ch * 0.54f)
                            lineTo(cw * 0.50f, 0f)
                            lineTo(cw * 0.72f, ch * 0.54f)
                            lineTo(cw, ch * 0.22f)
                            lineTo(cw * 0.92f, ch * 0.92f)
                            close()
                        }
                        drawPath(crown, Color(0xFFF59E0B))
                    }
                    if (!compact || w >= 34f) {
                        Text(
                            text = "CAMELOT",
                            color = neutralInk,
                            fontSize = (10f * scale).coerceIn(7f, 17f).sp,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            "treasure" -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(modifier = Modifier.size((22f * scale).coerceIn(10f, 34f).dp)) {
                        val cw = size.width; val ch = size.height
                        val gem = Path().apply {
                            moveTo(cw * 0.22f, ch * 0.14f)
                            lineTo(cw * 0.78f, ch * 0.14f)
                            lineTo(cw * 0.96f, ch * 0.42f)
                            lineTo(cw * 0.50f, ch * 0.92f)
                            lineTo(cw * 0.04f, ch * 0.42f)
                            close()
                        }
                        drawPath(gem, Brush.linearGradient(listOf(Color(0xFFC084FC), Color(0xFF7C3AED))))
                        drawPath(gem, Color(0xFFFDE68A), style = Stroke(width = 1.6f))
                    }
                    if (!compact || w >= 40f) {
                        Text(
                            text = "TREASURE",
                            color = neutralInk,
                            fontSize = (9f * scale).coerceIn(6.5f, 16f).sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            "thq" -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF334155), Color(0xFF0F172A))))
                        .border(1.2.dp, Color(0xFF38BDF8), RoundedCornerShape(3.dp))
                        .padding(horizontal = (7f * scale).coerceAtLeast(3f).dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "THQ",
                        color = Color.White,
                        fontSize = (14f * scale).coerceIn(8f, 24f).sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        letterSpacing = 1.5.sp,
                        maxLines = 1
                    )
                }
            }

            "ubisoft" -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Canvas(modifier = Modifier.size((22f * scale).coerceIn(10f, 38f).dp)) {
                        val cw = size.width
                        val c = Offset(cw / 2f, cw / 2f)
                        drawCircle(Color(0xFF4F46E5), cw * 0.46f, c, style = Stroke(width = cw * 0.13f))
                        drawArc(
                            color = Color(0xFF818CF8),
                            startAngle = -60f,
                            sweepAngle = 250f,
                            useCenter = false,
                            topLeft = Offset(cw * 0.18f, cw * 0.18f),
                            size = Size(cw * 0.64f, cw * 0.64f),
                            style = Stroke(width = cw * 0.11f, cap = StrokeCap.Round)
                        )
                        drawCircle(Color.White, cw * 0.14f, Offset(cw * 0.48f, cw * 0.54f))
                    }
                    if (!compact || w >= 38f) {
                        Text(
                            text = "UBISOFT",
                            color = neutralInk,
                            fontSize = (9.5f * scale).coerceIn(6.5f, 16f).sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.3.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            "ea" -> {
                val badgeSz = (30f * scale).coerceIn(14f, 48f)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(badgeSz.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFFF43F5E), Color(0xFF9F1239))))
                        .border(1.5.dp, Color.White.copy(alpha = 0.8f), CircleShape)
                ) {
                    Text(
                        text = "EA",
                        color = Color.White,
                        fontSize = (13f * scale).coerceIn(7f, 22f).sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        maxLines = 1
                    )
                }
            }

            "activision" -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth(0.84f).height(2.dp).background(neutralInk))
                    Text(
                        text = if (compact && w < 38f) "ACT" else "ACTIVISION",
                        color = neutralInk,
                        fontSize = (10f * scale).coerceIn(6.5f, 18f).sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        letterSpacing = 0.8.sp,
                        maxLines = 1
                    )
                    Box(Modifier.fillMaxWidth(0.84f).height(2.dp).background(Color(0xFF94A3B8)))
                }
            }

            "atari" -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Canvas(modifier = Modifier.size((24f * scale).coerceIn(10f, 38f).dp, (19f * scale).coerceIn(8f, 30f).dp)) {
                        val cw = size.width; val ch = size.height
                        val stroke = cw * 0.13f
                        // Center Fuji pillar
                        drawLine(Color(0xFFEF4444), Offset(cw * 0.5f, 0f), Offset(cw * 0.5f, ch), strokeWidth = stroke)
                        // Left sweep
                        val left = Path().apply {
                            moveTo(cw * 0.36f, ch * 0.06f)
                            cubicTo(cw * 0.35f, ch * 0.60f, cw * 0.22f, ch * 0.86f, 0f, ch * 0.94f)
                        }
                        drawPath(left, Color(0xFFEF4444), style = Stroke(width = stroke, cap = StrokeCap.Butt))
                        // Right sweep
                        val right = Path().apply {
                            moveTo(cw * 0.64f, ch * 0.06f)
                            cubicTo(cw * 0.65f, ch * 0.60f, cw * 0.78f, ch * 0.86f, cw, ch * 0.94f)
                        }
                        drawPath(right, Color(0xFFEF4444), style = Stroke(width = stroke, cap = StrokeCap.Butt))
                    }
                    if (!compact || w >= 36f) {
                        Text(
                            text = "ATARI",
                            color = neutralInk,
                            fontSize = (10f * scale).coerceIn(6.5f, 17f).sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.6.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            "snk" -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "SNK",
                        color = Color(0xFF0284C7),
                        fontSize = (15f * scale).coerceIn(8f, 26f).sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        letterSpacing = 1.5.sp,
                        maxLines = 1
                    )
                    Box(Modifier.fillMaxWidth(0.65f).height(2.dp).background(Color(0xFF38BDF8)))
                }
            }

            "natsume" -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(modifier = Modifier.size((20f * scale).coerceIn(8f, 30f).dp, (12f * scale).coerceIn(6f, 18f).dp)) {
                        val leaf = Path().apply {
                            moveTo(0f, size.height)
                            quadraticTo(size.width * 0.25f, 0f, size.width, size.height * 0.25f)
                            quadraticTo(size.width * 0.65f, size.height, 0f, size.height)
                            close()
                        }
                        drawPath(leaf, Color(0xFF22C55E))
                    }
                    Text(
                        text = if (compact && w < 38f) "NAT" else "NATSUME",
                        color = neutralInk,
                        fontSize = (10f * scale).coerceIn(6.5f, 17f).sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
            }

            "marvelous" -> {
                Text(
                    text = if (compact && w < 42f) "MRV" else "MARVELOUS",
                    color = Color(0xFF10B981),
                    fontSize = (10f * scale).coerceIn(6.5f, 17f).sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.8.sp,
                    maxLines = 1
                )
            }

            "disney" -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(modifier = Modifier.size((28f * scale).coerceIn(10f, 44f).dp, (10f * scale).coerceIn(4f, 15f).dp)) {
                        drawArc(
                            color = Color(0xFFC4B5FD),
                            startAngle = 195f,
                            sweepAngle = 150f,
                            useCenter = false,
                            topLeft = Offset(0f, size.height * 0.25f),
                            size = Size(size.width, size.height * 1.4f),
                            style = Stroke(width = 1.6f, cap = StrokeCap.Round)
                        )
                    }
                    Text(
                        text = "Disney",
                        color = if (onLight) Color(0xFF5B21B6) else Color(0xFFDDD6FE),
                        fontSize = (13f * scale).coerceIn(7f, 22f).sp,
                        fontFamily = FontFamily.Serif,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            "midway" -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(Modifier.size((8f * scale).coerceIn(4f, 14f).dp).clip(CircleShape).background(Color(0xFFF43F5E)))
                    Text(
                        text = if (compact && w < 36f) "MID" else "MIDWAY",
                        color = neutralInk,
                        fontSize = (11f * scale).coerceIn(7f, 19f).sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        maxLines = 1
                    )
                }
            }

            "hudson" -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFFFACC15))
                        .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(5.dp))
                        .padding(horizontal = (6f * scale).coerceAtLeast(3f).dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (compact && w < 38f) "HUD" else "HUDSON",
                        color = Color(0xFF111827),
                        fontSize = (10f * scale).coerceIn(6.5f, 18f).sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1
                    )
                }
            }

            else -> {
                // Refined museum typographic crest plate for any other publisher
                val cleanWord = displayName.split(" ").firstOrNull()?.take(9).orEmpty().ifBlank { monogram }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(accentColor.copy(alpha = if (onLight) 0.14f else 0.24f))
                            .border(1.2.dp, accentColor.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                            .padding(horizontal = (7f * scale).coerceAtLeast(3f).dp, vertical = (3f * scale).coerceAtLeast(1.5f).dp)
                    ) {
                        Text(
                            text = if (compact && w < 44f) monogram else cleanWord.uppercase(),
                            color = if (onLight) accentColor else Color.White,
                            fontSize = (11f * scale).coerceIn(7f, 19f).sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.SansSerif,
                            letterSpacing = 0.9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isHero && displayName.length > cleanWord.length) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = displayName,
                            color = subInk,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
