package com.gbastudio.app.ui.emulator

import android.view.MotionEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gbastudio.app.input.RetroButton

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TouchControllerOverlay(
    visible: Boolean,
    onTouchMaskChanged: (Int) -> Unit,
    onOpenMenu: () -> Unit,
    onQuickSave: () -> Unit,
    onQuickLoad: () -> Unit
) {
    var dpadMask by remember { mutableIntStateOf(0) }
    var btnMask by remember { mutableIntStateOf(0) }

    fun emitCombined() {
        onTouchMaskChanged(dpadMask or btnMask)
    }

    Box(modifier = Modifier.fillMaxSize().padding(14.dp)) {
        // Always keep subtle top-right quick menu pill accessible by touch
        Row(
            modifier = Modifier.align(Alignment.TopEnd),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (visible) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x660B1120))
                        .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(14.dp))
                        .clickable(onClick = onQuickSave)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) { Text("存档", color = Color.White, fontSize = 11.sp) }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x660B1120))
                        .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(14.dp))
                        .clickable(onClick = onQuickLoad)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) { Text("读档", color = Color.White, fontSize = 11.sp) }
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color(0x550B1120))
                    .border(1.dp, Color(0x44FFFFFF), CircleShape)
                    .clickable(onClick = onOpenMenu),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Menu, contentDescription = "菜单", tint = Color(0xDDFFFFFF), modifier = Modifier.size(18.dp))
            }
        }

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Shoulder L & R
                TouchButtonPill(
                    label = "L",
                    modifier = Modifier.align(Alignment.TopStart).padding(top = 6.dp),
                    onPressChange = { down ->
                        btnMask = if (down) (btnMask or RetroButton.L) else (btnMask and RetroButton.L.inv())
                        emitCombined()
                    }
                )
                TouchButtonPill(
                    label = "R",
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 44.dp),
                    onPressChange = { down ->
                        btnMask = if (down) (btnMask or RetroButton.R) else (btnMask and RetroButton.R.inv())
                        emitCombined()
                    }
                )

                // Left 8-way sliding D-Pad
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 10.dp, bottom = 18.dp)
                        .size(144.dp)
                        .clip(CircleShape)
                        .background(Color(0x441E293B))
                        .border(1.dp, Color(0x44FFFFFF), CircleShape)
                ) {
                    DpadPad(
                        onMask = { m ->
                            dpadMask = m
                            emitCombined()
                        }
                    )
                }

                // Bottom Center Select / Start
                Row(
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    TouchSmallPill("SELECT") { down ->
                        btnMask = if (down) (btnMask or RetroButton.SELECT) else (btnMask and RetroButton.SELECT.inv())
                        emitCombined()
                    }
                    TouchSmallPill("START") { down ->
                        btnMask = if (down) (btnMask or RetroButton.START) else (btnMask and RetroButton.START.inv())
                        emitCombined()
                    }
                }

                // Right A & B
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 10.dp, bottom = 24.dp)
                        .size(144.dp)
                ) {
                    TouchRoundButton(
                        label = "B",
                        color = Color(0x66EF4444),
                        modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 8.dp),
                        onPressChange = { down ->
                            btnMask = if (down) (btnMask or RetroButton.B) else (btnMask and RetroButton.B.inv())
                            emitCombined()
                        }
                    )
                    TouchRoundButton(
                        label = "A",
                        color = Color(0x6610B981),
                        modifier = Modifier.align(Alignment.TopEnd).padding(top = 8.dp),
                        onPressChange = { down ->
                            btnMask = if (down) (btnMask or RetroButton.A) else (btnMask and RetroButton.A.inv())
                            emitCombined()
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun DpadPad(onMask: (Int) -> Unit) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val sizePx = with(density) { 144.dp.toPx() }
    val center = sizePx / 2f
    val dead = sizePx * 0.14f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInteropFilter { ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                        val dx = ev.x - center
                        val dy = ev.y - center
                        var m = 0
                        if (dx < -dead) m = m or RetroButton.LEFT
                        if (dx > dead) m = m or RetroButton.RIGHT
                        if (dy < -dead) m = m or RetroButton.UP
                        if (dy > dead) m = m or RetroButton.DOWN
                        onMask(m)
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        onMask(0)
                        true
                    }
                    else -> false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Crosshair visual
        Box(modifier = Modifier.width(36.dp).height(104.dp).clip(RoundedCornerShape(8.dp)).background(Color(0x55FFFFFF)))
        Box(modifier = Modifier.width(104.dp).height(36.dp).clip(RoundedCornerShape(8.dp)).background(Color(0x55FFFFFF)))
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun TouchRoundButton(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    onPressChange: (Boolean) -> Unit
) {
    Box(
        modifier = modifier
            .size(62.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.5.dp, Color(0x66FFFFFF), CircleShape)
            .pointerInteropFilter { ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { onPressChange(true); true }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { onPressChange(false); true }
                    else -> true
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontWeight = FontWeight.Black, fontSize = 18.sp)
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun TouchButtonPill(label: String, modifier: Modifier = Modifier, onPressChange: (Boolean) -> Unit) {
    Box(
        modifier = modifier
            .width(72.dp)
            .height(34.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x551E293B))
            .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(14.dp))
            .pointerInteropFilter { ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { onPressChange(true); true }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { onPressChange(false); true }
                    else -> true
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun TouchSmallPill(label: String, onPressChange: (Boolean) -> Unit) {
    Box(
        modifier = Modifier
            .width(72.dp)
            .height(26.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x551E293B))
            .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(12.dp))
            .pointerInteropFilter { ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { onPressChange(true); true }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { onPressChange(false); true }
                    else -> true
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}
