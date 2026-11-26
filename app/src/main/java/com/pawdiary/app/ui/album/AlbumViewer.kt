package com.pawdiary.app.ui.album

import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import android.view.WindowManager
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MotionPhotosOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.pawdiary.app.PawApp
import com.pawdiary.app.data.AlbumItem
import com.pawdiary.app.data.AlbumItemType
import java.io.File
import java.time.format.DateTimeFormatter

private val VIEWER_TIME = DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm")
private const val MAX_ZOOM = 5f

/**
 * 全屏查看：左右滑动切换；照片可以双指 / 双击放大；
 * 实况照片打开时自动播一遍，长按或点「实况」再播；视频直接播放。点一下照片隐藏 / 显示上面的栏。
 */
@Composable
fun AlbumViewer(items: List<AlbumItem>, startIndex: Int, onDismiss: () -> Unit, onDelete: (AlbumItem) -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        FullScreenWindow()
        val pager = rememberPagerState(initialPage = startIndex) { items.size }
        var zoomed by remember { mutableStateOf(false) }
        var showBar by remember { mutableStateOf(true) }
        var livePlays by remember { mutableIntStateOf(0) }
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            HorizontalPager(state = pager, userScrollEnabled = !zoomed, key = { items[it].id }, modifier = Modifier.fillMaxSize()) { page ->
                val item = items[page]
                val active = pager.settledPage == page
                val app = LocalContext.current.applicationContext as PawApp
                if (item.type == AlbumItemType.VIDEO) {
                    VideoPage(app.photos.file(item.file), active)
                } else {
                    PhotoPage(
                        photo = app.photos.file(item.file),
                        motion = item.motionFile?.let(app.photos::file),
                        active = active,
                        replayRequest = livePlays,
                        onTap = { showBar = !showBar },
                        onZoomChange = { if (active) zoomed = it },
                    )
                }
            }
            val current = items.getOrNull(pager.currentPage)
            AnimatedVisibility(visible = showBar && current != null, enter = fadeIn(), exit = fadeOut()) {
                if (current != null) {
                    TopBar(
                        item = current,
                        position = "${pager.currentPage + 1} / ${items.size}",
                        onBack = onDismiss,
                        onPlayLive = { livePlays++ },
                        onDelete = { onDelete(current) },
                    )
                }
            }
        }
    }
}

/** 让弹窗窗口铺满整个屏幕（盖住状态栏和刘海） */
@Composable
private fun FullScreenWindow() {
    val view = LocalView.current
    SideEffect {
        (view.parent as? DialogWindowProvider)?.window?.let { window ->
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
            if (Build.VERSION.SDK_INT >= 28) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
        }
    }
}

@Composable
private fun TopBar(item: AlbumItem, position: String, onBack: () -> Unit, onPlayLive: () -> Unit, onDelete: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent)))
            .statusBarsPadding()
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = Color.White) }
        Column(Modifier.weight(1f)) {
            Text(item.takenAt.format(VIEWER_TIME), color = Color.White, fontWeight = FontWeight.SemiBold)
            Text(position, color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
        }
        if (item.type == AlbumItemType.LIVE) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.2f))
                    .clickable(onClick = onPlayLive)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.MotionPhotosOn, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("实况", color = Color.White, style = MaterialTheme.typography.labelMedium)
            }
        }
        IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "删除", tint = Color.White) }
    }
}

/** 一张照片（或实况照片）：可以缩放；实况会在打开时 / 长按时 / 点「实况」时播放那段小视频 */
@Composable
private fun PhotoPage(
    photo: File,
    motion: File?,
    active: Boolean,
    replayRequest: Int,
    onTap: () -> Unit,
    onZoomChange: (Boolean) -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var playing by remember { mutableStateOf(false) }
    val tap by rememberUpdatedState(onTap)
    val zoomChange by rememberUpdatedState(onZoomChange)

    fun setZoom(newScale: Float, newOffset: Offset) {
        scale = newScale.coerceIn(1f, MAX_ZOOM)
        // 放大后最多拖到图片边缘
        val maxX = size.width * (scale - 1) / 2
        val maxY = size.height * (scale - 1) / 2
        offset = if (scale == 1f) Offset.Zero else Offset(newOffset.x.coerceIn(-maxX, maxX), newOffset.y.coerceIn(-maxY, maxY))
        zoomChange(scale > 1f)
    }

    // 滑到这一页时实况自动播一遍；滑走时恢复原样
    LaunchedEffect(active) {
        if (active) {
            playing = motion != null
        } else {
            playing = false
            setZoom(1f, Offset.Zero)
        }
    }
    LaunchedEffect(replayRequest) { if (active && replayRequest > 0 && motion != null) playing = true }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { size = it }
            .pointerInput(motion) {
                detectTapGestures(
                    onTap = { tap() },
                    onDoubleTap = { point ->
                        if (scale > 1f) setZoom(1f, Offset.Zero)
                        else setZoom(2.5f, (Offset(size.width / 2f, size.height / 2f) - point) * 1.5f)
                    },
                    onLongPress = { if (motion != null) playing = true },
                )
            }
            .pointerInput(Unit) {
                // 两根手指缩放；已经放大时一根手指可以拖动。没放大时单指交给外面左右翻页
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        if (fingers >= 2 || scale > 1f) {
                            setZoom(scale * event.calculateZoom(), offset + event.calculatePan())
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        AsyncImage(
            model = photo,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        )
        if (playing && motion != null && scale == 1f) {
            LiveMotion(motion, onEnded = { playing = false })
        }
    }
}

/** 实况照片里那段小视频：没有控制条，播完自动回到静态图 */
@OptIn(UnstableApi::class)
@Composable
private fun LiveMotion(file: File, onEnded: () -> Unit) {
    val context = LocalContext.current
    val ended by rememberUpdatedState(onEnded)
    val player = remember(file) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_ENDED) ended()
                }
            })
            playWhenReady = true
            prepare()
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    AndroidView(
        factory = {
            PlayerView(it).apply {
                this.player = player
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                // 视频第一帧出来之前透明，露出下面的静态图，不会闪黑
                setShutterBackgroundColor(AndroidColor.TRANSPARENT)
                setBackgroundColor(AndroidColor.TRANSPARENT)
            }
        },
        modifier = Modifier.fillMaxSize(),
    )
}

/** 一段视频：滑到这一页时自动播放，滑走就暂停，带播放 / 暂停和进度条 */
@OptIn(UnstableApi::class)
@Composable
private fun VideoPage(file: File, active: Boolean) {
    val context = LocalContext.current
    val player = remember(file) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            prepare()
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    LaunchedEffect(active) { player.playWhenReady = active }
    AndroidView(
        factory = {
            PlayerView(it).apply {
                this.player = player
                keepScreenOn = true
                setShowNextButton(false)
                setShowPreviousButton(false)
                setShowFastForwardButton(false)
                setShowRewindButton(false)
            }
        },
        // 这种全屏窗口拿不到系统栏高度，上下留出空间，免得被顶部栏和手势条挡住
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 88.dp, bottom = 40.dp),
    )
}
