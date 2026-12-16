package ai.achaialabs.helios.heliosApp.ui.media.player

import ai.achaialabs.helios.heliosApp.data.cache.CachePolicy
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
@Composable
actual fun PlatformVideoPlayer(
    url: String,
    modifier: Modifier,
    autoPlay: Boolean,
    isPreview: Boolean,
    onReady: () -> Unit,
    fillMode: VideoFillMode,
    muted: Boolean,
    onProgress: ((Float) -> Unit)?,
    onBuffering: ((Boolean) -> Unit)?
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val currentOnReady by rememberUpdatedState(onReady)
    val currentOnBuffering by rememberUpdatedState(onBuffering)
    val currentAutoPlay by rememberUpdatedState(autoPlay)

    val exoPlayer = remember(url) {
        // Small start buffer: reels should start fast; the disk cache covers replays.
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 2_500,
                /* maxBufferMs = */ 15_000,
                /* bufferForPlaybackMs = */ 500,
                /* bufferForPlaybackAfterRebufferMs = */ 1_500
            )
            .build()

        ExoPlayer.Builder(context)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(VideoCache.dataSourceFactory(context))
            )
            .setLoadControl(loadControl)
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(url))
                repeatMode = if (isPreview) Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ONE
                prepare()
            }
    }

    LaunchedEffect(exoPlayer, muted) {
        exoPlayer.volume = if (muted) 0f else 1f
    }

    LaunchedEffect(exoPlayer, autoPlay) {
        if (autoPlay) exoPlayer.play() else exoPlayer.pause()
    }

    // Feed-card preview: loop the first 3 seconds.
    LaunchedEffect(exoPlayer, isPreview) {
        while (isPreview && isActive) {
            delay(200)
            if (exoPlayer.currentPosition >= 3000) exoPlayer.seekTo(0)
        }
    }

    if (onProgress != null) {
        val currentOnProgress by rememberUpdatedState(onProgress)
        LaunchedEffect(exoPlayer) {
            while (isActive) {
                val duration = exoPlayer.duration
                if (duration > 0) {
                    currentOnProgress((exoPlayer.currentPosition.toFloat() / duration).coerceIn(0f, 1f))
                }
                delay(100)
            }
        }
    }

    // Pause when the app goes to the background, resume when it returns.
    DisposableEffect(exoPlayer, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> exoPlayer.pause()
                Lifecycle.Event.ON_START -> if (currentAutoPlay) exoPlayer.play()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                currentOnReady()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                currentOnBuffering?.invoke(playbackState == Player.STATE_BUFFERING)
            }
        }
        exoPlayer.addListener(listener)

        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                controllerAutoShow = false
                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
        },
        update = { view ->
            view.player = exoPlayer
            view.resizeMode = when (fillMode) {
                VideoFillMode.Crop -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                VideoFillMode.Fit -> AspectRatioFrameLayout.RESIZE_MODE_FIT
            }
        },
        modifier = modifier
    )
}

@Composable
actual fun rememberVideoPreloader(): VideoPreloader {
    val context = LocalContext.current.applicationContext
    val preloader = remember { CachingVideoPreloader(context) }
    DisposableEffect(preloader) {
        onDispose { preloader.cancelAll() }
    }
    return preloader
}

/** Writes the first [CachePolicy.VIDEO_PRELOAD_BYTES] of each URL into [VideoCache]. */
@OptIn(UnstableApi::class)
private class CachingVideoPreloader(
    private val context: android.content.Context
) : VideoPreloader {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val running = mutableMapOf<String, CacheWriter>()
    private val done = mutableSetOf<String>()

    override fun preload(url: String) {
        if (url.isBlank()) return
        val writer = synchronized(lock) {
            if (url in done || url in running) return
            VideoCache.preloadWriter(context, url, CachePolicy.VIDEO_PRELOAD_BYTES)
                .also { running[url] = it }
        }
        scope.launch {
            val ok = runCatching { writer.cache() }.isSuccess
            synchronized(lock) {
                running.remove(url)
                if (ok) done += url
            }
        }
    }

    fun cancelAll() {
        synchronized(lock) {
            running.values.forEach { it.cancel() }
            running.clear()
        }
        scope.cancel()
    }
}
