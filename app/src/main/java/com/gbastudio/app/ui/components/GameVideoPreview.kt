package com.gbastudio.app.ui.components

import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import android.view.TextureView
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.gbastudio.app.GbaStudioApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private fun applyCenterCrop(view: TextureView, videoW: Int, videoH: Int) {
    val vw = view.width
    val vh = view.height
    if (vw <= 0 || vh <= 0 || videoW <= 0 || videoH <= 0) return
    val videoRatio = videoW.toFloat() / videoH.toFloat()
    val viewRatio = vw.toFloat() / vh.toFloat()
    val scaleX: Float
    val scaleY: Float
    if (videoRatio > viewRatio) {
        scaleX = videoRatio / viewRatio
        scaleY = 1f
    } else {
        scaleX = 1f
        scaleY = viewRatio / videoRatio
    }
    val matrix = Matrix().apply {
        setScale(scaleX, scaleY, vw / 2f, vh / 2f)
    }
    view.setTransform(matrix)
}

@OptIn(UnstableApi::class)
@Composable
fun GameVideoOrSnapPreview(
    videoUri: String,
    externalVideoGameId: Int = 0,
    packRevision: Int = 0,
    snapBitmap: Bitmap?,
    fallbackCover: Bitmap,
    audioEnabled: Boolean = false,
    playbackActive: Boolean = true,
    onToggleAudio: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    showBadge: Boolean = true,
    cornerRadius: Dp = 12.dp,
    showScrim: Boolean = true,
    badgeTextOverride: String? = null
) {
    val context = LocalContext.current
    val app = context.applicationContext as GbaStudioApp
    val lifecycleOwner = context as? LifecycleOwner

    var isLifecycleResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) ?: true)
    }

    DisposableEffect(lifecycleOwner) {
        val lifecycle = lifecycleOwner?.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isLifecycleResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> {
                    isLifecycleResumed = false
                }
                else -> Unit
            }
        }
        lifecycle?.addObserver(observer)
        onDispose { lifecycle?.removeObserver(observer) }
    }

    val shouldPlay = playbackActive && isLifecycleResumed

    // Debounced async video URI resolution (supports local video folder OR mounted Pocket Museum video-data*.zip)
    var readyVideoUri by remember(videoUri, externalVideoGameId, packRevision) {
        mutableStateOf<String?>(null)
    }

    LaunchedEffect(videoUri, externalVideoGameId, packRevision, shouldPlay) {
        if (!shouldPlay) {
            readyVideoUri = null
            return@LaunchedEffect
        }
        readyVideoUri = null
        delay(320) // Smooth debounce while flicking through carousel with D-pad
        if (videoUri.isNotBlank()) {
            readyVideoUri = videoUri
        } else if (externalVideoGameId > 0) {
            val resolved = withContext(Dispatchers.IO) {
                app.externalPacks.resolveExternalVideoFileUri(externalVideoGameId)
            }
            if (!resolved.isNullOrBlank()) {
                readyVideoUri = resolved
            }
        }
    }

    // Reuse a single ExoPlayer instance across game changes to avoid decoder spin-up hitching
    val player = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
        }
    }
    var loadedUri by remember(player) { mutableStateOf<String?>(null) }
    var videoW by remember(player) { mutableIntStateOf(240) }
    var videoH by remember(player) { mutableIntStateOf(160) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    videoW = videoSize.width
                    videoH = videoSize.height
                }
            }
        }
        player.addListener(listener)
        onDispose {
            runCatching {
                player.removeListener(listener)
                player.volume = 0f
                player.playWhenReady = false
                player.stop()
                player.release()
            }
        }
    }

    val activeUri = readyVideoUri
    LaunchedEffect(player, shouldPlay, activeUri, audioEnabled) {
        if (!shouldPlay || activeUri.isNullOrBlank()) {
            player.volume = 0f
            player.playWhenReady = false
            player.pause()
            if (loadedUri != null) {
                player.stop()
                player.clearMediaItems()
                loadedUri = null
            }
        } else {
            if (loadedUri != activeUri) {
                player.setMediaItem(MediaItem.fromUri(Uri.parse(activeUri)))
                player.prepare()
                loadedUri = activeUri
            }
            player.volume = if (audioEnabled) 0.7f else 0f
            player.playWhenReady = true
            player.play()
        }
    }

    val clipShape = RoundedCornerShape(cornerRadius)

    if (shouldPlay && !activeUri.isNullOrBlank()) {
        Box(modifier = modifier.clip(clipShape).background(Color.Black)) {
            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).apply {
                        isOpaque = false
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                            applyCenterCrop(v as TextureView, videoW, videoH)
                        }
                        player.setVideoTextureView(this)
                    }
                },
                update = { view ->
                    player.setVideoTextureView(view)
                    applyCenterCrop(view, videoW, videoH)
                },
                onRelease = { view ->
                    runCatching { player.clearVideoTextureView(view) }
                },
                modifier = Modifier.fillMaxSize()
            )
            if (showBadge) {
                val badgeTxt = badgeTextOverride
                    ?: if (externalVideoGameId > 0 && videoUri.isBlank()) "240×160 实机" else "实机视频"
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xAA000000))
                        .let { if (onToggleAudio != null) it.clickable(onClick = onToggleAudio) else it }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    if (onToggleAudio != null) {
                        Icon(
                            imageVector = if (audioEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                    }
                    Text(
                        text = badgeTxt,
                        color = Color.White,
                        fontSize = 10.sp
                    )
                }
            }
        }
    } else {
        // Ken Burns animated snapshot or cover
        val img = snapBitmap ?: fallbackCover
        val inf = rememberInfiniteTransition(label = "kenburns")
        val scale by inf.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.10f,
            animationSpec = infiniteRepeatable(tween(7000), RepeatMode.Reverse),
            label = "scale"
        )
        Box(modifier = modifier.clip(clipShape).background(Color(0xFF0E121B))) {
            Image(
                bitmap = img.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
            )
            if (showScrim) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0x66060912))
                            )
                        )
                )
            }
            if (showBadge) {
                val badgeTxt = badgeTextOverride ?: if (snapBitmap != null) "实机截图" else "卡带艺术图"
                Text(
                    text = badgeTxt,
                    color = Color(0xFFE6ECFF),
                    fontSize = 10.sp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .background(Color(0x99000000), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}
