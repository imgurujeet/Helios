package ai.achaialabs.helios.heliosApp.ui.videos.reels

import ai.achaialabs.helios.heliosApp.ui.home.components.HeartBurstStyle
import ai.achaialabs.helios.heliosApp.ui.home.components.FloatingHeartsBurst
import androidx.compose.runtime.mutableIntStateOf
import ai.achaialabs.helios.heliosApp.ad.NativeAdCard
import ai.achaialabs.helios.heliosApp.ad.NativeAdState
import ai.achaialabs.helios.heliosApp.ad.RewardedAdState
import ai.achaialabs.helios.heliosApp.domain.model.FeedMedia
import ai.achaialabs.helios.heliosApp.domain.model.Prompt
import ai.achaialabs.helios.heliosApp.ui.media.VideoThumbnail
import ai.achaialabs.helios.heliosApp.ui.media.player.PlatformVideoPlayer
import ai.achaialabs.helios.heliosApp.ui.media.player.VideoFillMode
import ai.achaialabs.helios.heliosApp.ui.media.player.rememberVideoPreloader
import ai.achaialabs.helios.heliosApp.utils.Haptics
import ai.achaialabs.helios.heliosApp.utils.SystemUiController
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import ai.achaialabs.helios.heliosApp.ui.videos.create.CreateVideoSheet
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import org.koin.compose.viewmodel.koinViewModel

private val Accent = Color(0xFFF59E0B)

/** A native ad page after every this many videos (free users only). */
private const val AD_EVERY = 5

private sealed interface ReelPage {
    val key: String

    data class Video(val prompt: Prompt, val videoIndex: Int) : ReelPage {
        override val key get() = prompt.id
    }

    data class Ad(val afterVideo: Int) : ReelPage {
        override val key get() = "ad_$afterVideo"
    }
}

/**
 * Full-screen vertical reels, Instagram style. Only the settled page holds a player, so one
 * video decodes at a time; neighbours show their thumbnail and the next video is pre-cached.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VideoReelsScreen(
    startPromptId: String,
    onBackClick: () -> Unit,
    onSubscribeClick: () -> Unit,
    onOpenMyEdits: () -> Unit = {},
    viewModel: VideoReelsViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(startPromptId) { viewModel.start(startPromptId) }

    // Light status-bar icons over the black player; restore the theme's choice on exit.
    val restoreDarkIcons = MaterialTheme.colorScheme.background.luminance() > 0.5f
    DisposableEffect(Unit) {
        SystemUiController.setDarkIcons(false)
        onDispose { SystemUiController.setDarkIcons(restoreDarkIcons) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        val startIndex = uiState.initialIndex
        when {
            startIndex == null && uiState.videos.isEmpty() -> LoadingIndicator(
                modifier = Modifier.align(Alignment.Center).size(56.dp),
                color = Accent
            )

            startIndex != null -> ReelsPager(
                uiState = uiState,
                startVideoIndex = startIndex,
                viewModel = viewModel,
                onSubscribeClick = onSubscribeClick,
                onOpenMyEdits = onOpenMyEdits
            )
        }

        IconButton(
            onClick = onBackClick,
            modifier = Modifier
                .statusBarsPadding()
                .padding(4.dp)
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReelsPager(
    uiState: VideoReelsUiState,
    startVideoIndex: Int,
    viewModel: VideoReelsViewModel,
    onSubscribeClick: () -> Unit,
    onOpenMyEdits: () -> Unit
) {
    val adsOn = uiState.showAds && uiState.nativeAdState is NativeAdState.Loaded
    val pages = remember(uiState.videos, adsOn) {
        buildList {
            uiState.videos.forEachIndexed { index, prompt ->
                add(ReelPage.Video(prompt, index))
                if (adsOn && (index + 1) % AD_EVERY == 0) add(ReelPage.Ad(index + 1))
            }
        }
    }

    val initialPage = remember {
        pages.indexOfFirst { it is ReelPage.Video && it.videoIndex == startVideoIndex }.coerceAtLeast(0)
    }
    // Keys keep the user on the same video when pages are added around it (pagination, ads).
    val pagerState = rememberPagerState(initialPage = initialPage) { pages.size }

    var guideFor by remember { mutableStateOf<Prompt?>(null) }
    // "Create with this style": the sheet, and a free video waiting for its unlock first.
    var createFor by remember { mutableStateOf<Prompt?>(null) }
    var createAfterUnlock by remember { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Once the pending video is unlocked (same unlock as Instructions), go on to the editor.
    LaunchedEffect(uiState.revealedIds, uiState.isAdFreeActive, createAfterUnlock) {
        val pending = createAfterUnlock ?: return@LaunchedEffect
        if (pending in uiState.revealedIds || uiState.isAdFreeActive) {
            createAfterUnlock = null
            guideFor = null
            createFor = uiState.videos.firstOrNull { it.id == pending }
        }
    }
    // One mute switch for the whole session, like Instagram reels.
    var isMuted by rememberSaveable { mutableStateOf(false) }
    val preloader = rememberVideoPreloader()

    LaunchedEffect(pagerState.settledPage, pages) {
        val current = pages.getOrNull(pagerState.settledPage) ?: return@LaunchedEffect
        if (current is ReelPage.Video) viewModel.onVideoVisible(current.videoIndex)

        // Pre-cache the start of the next video so the swipe plays instantly.
        pages.drop(pagerState.settledPage + 1)
            .firstNotNullOfOrNull { (it as? ReelPage.Video)?.prompt?.media as? FeedMedia.Video }
            ?.let { preloader.preload(it.videoUrl) }
    }

    VerticalPager(
        state = pagerState,
        key = { index -> pages.getOrNull(index)?.key ?: index },
        beyondViewportPageCount = 1,
        modifier = Modifier.fillMaxSize()
    ) { pageIndex ->
        when (val page = pages[pageIndex]) {
            is ReelPage.Video -> ReelVideoPage(
                prompt = page.prompt,
                isActive = pageIndex == pagerState.settledPage,
                isSheetOpen = guideFor != null || createFor != null,
                isMuted = isMuted,
                onToggleMute = { isMuted = !isMuted },
                onLike = { viewModel.onLikeClick(page.prompt.id) },
                onInstructions = {
                    viewModel.onInstructionsOpened(page.prompt.id)
                    guideFor = page.prompt
                },
                onCreateWithStyle = if (page.prompt.id in uiState.editableIds) {
                    {
                        viewModel.onCreateWithStyle(page.prompt.id)
                        when (viewModel.editAccess(page.prompt)) {
                            EditAccess.Allowed -> createFor = page.prompt
                            EditAccess.NeedsPro -> onSubscribeClick()
                            EditAccess.NeedsUnlock -> {
                                createAfterUnlock = page.prompt.id
                                guideFor = page.prompt
                            }
                        }
                    }
                } else null
            )

            is ReelPage.Ad -> ReelAdPage()
        }
    }

    if (uiState.isPaginating && pagerState.currentPage >= pages.lastIndex) {
        Box(Modifier.fillMaxSize().navigationBarsPadding(), contentAlignment = Alignment.BottomCenter) {
            LoadingIndicator(modifier = Modifier.padding(bottom = 90.dp).size(32.dp), color = Accent)
        }
    }

    guideFor?.let { prompt ->
        // Read the live version, so a like/realtime update or unlock is reflected immediately.
        val live = uiState.videos.firstOrNull { it.id == prompt.id } ?: prompt
        VideoGuideSheet(
            prompt = live,
            tools = uiState.tools,
            isPro = uiState.isPro,
            isRevealed = live.id in uiState.revealedIds,
            isAdFreeActive = uiState.isAdFreeActive,
            adFreeMinutes = uiState.adFreeMinutes,
            isAdLoading = uiState.rewardedAdState is RewardedAdState.Loading,
            onReveal = { viewModel.revealGuide(live.id) },
            onSubscribe = {
                // The sheet is its own window: close it so the paywall is visible.
                guideFor = null
                onSubscribeClick()
            },
            onDismiss = {
                guideFor = null
                createAfterUnlock = null
            },
            onEditMyVideo = if (live.id in uiState.editableIds) {
                {
                    viewModel.onCreateWithStyle(live.id)
                    guideFor = null
                    when (viewModel.editAccess(live)) {
                        EditAccess.Allowed -> createFor = live
                        EditAccess.NeedsPro -> onSubscribeClick()
                        EditAccess.NeedsUnlock -> {
                            createAfterUnlock = live.id
                            guideFor = live
                        }
                    }
                }
            } else null
        )
    }

    createFor?.let { reel ->
        CreateVideoSheet(
            promptId = reel.id,
            hint = remember(reel) { viewModel.styleHint(reel) },
            onDismiss = { createFor = null },
            onOpenMyEdits = {
                createFor = null
                onOpenMyEdits()
            },
            onStarted = {
                createFor = null
                scope.launch {
                    val result = snackbar.showSnackbar(
                        message = "Uploading your video. We'll notify you when it's ready.",
                        actionLabel = "My edits",
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) onOpenMyEdits()
                }
            }
        )
    }

    SnackbarHost(
        hostState = snackbar,
        modifier = Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 96.dp),
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReelVideoPage(
    prompt: Prompt,
    isActive: Boolean,
    isSheetOpen: Boolean,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onLike: () -> Unit,
    onInstructions: () -> Unit,
    onCreateWithStyle: (() -> Unit)? = null
) {
    val media = prompt.media as? FeedMedia.Video
    // Portrait fills the screen; landscape/square is shown whole.
    val fillMode = if ((media?.aspectRatio ?: (9f / 16f)) < 0.8f) VideoFillMode.Crop else VideoFillMode.Fit
    val contentScale = if (fillMode == VideoFillMode.Crop) ContentScale.Crop else ContentScale.Fit

    var userPaused by remember(prompt.id) { mutableStateOf(false) }
    var isReady by remember(prompt.id, isActive) { mutableStateOf(false) }
    var isBuffering by remember(prompt.id) { mutableStateOf(false) }
    var progress by remember(prompt.id) { mutableFloatStateOf(0f) }
    var showPlayPauseIcon by remember { mutableStateOf(false) }
    var showHeartBurst by remember { mutableStateOf(false) }
    var heartsTrigger by remember { mutableIntStateOf(0) }

    // Every swipe back to a video starts it playing again.
    LaunchedEffect(isActive) { if (isActive) userPaused = false }
    LaunchedEffect(showPlayPauseIcon) { if (showPlayPauseIcon) { delay(700); showPlayPauseIcon = false } }
    LaunchedEffect(showHeartBurst) { if (showHeartBurst) { delay(650); showHeartBurst = false } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(prompt.id) {
                detectTapGestures(
                    onTap = {
                        userPaused = !userPaused
                        showPlayPauseIcon = true
                    },
                    onDoubleTap = {
                        if (!prompt.interactions.isLiked) onLike()
                        Haptics.vibrateClick()
                        showHeartBurst = true
                        heartsTrigger++
                    }
                )
            }
    ) {
        if (media != null) {
            if (isActive) {
                PlatformVideoPlayer(
                    url = media.videoUrl,
                    modifier = Modifier.fillMaxSize(),
                    autoPlay = !userPaused && !isSheetOpen,
                    isPreview = false,
                    muted = isMuted,
                    fillMode = fillMode,
                    onReady = { isReady = true },
                    onProgress = { progress = it },
                    onBuffering = { isBuffering = it }
                )
            }

            // Thumbnail until the first frame renders (also shown on neighbour pages).
            AnimatedVisibility(visible = !isActive || !isReady, enter = fadeIn(), exit = fadeOut()) {
                val thumb = media.thumbnailUrl
                if (thumb != null) {
                    AsyncImage(
                        model = thumb,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = contentScale
                    )
                } else {
                    VideoThumbnail(videoUrl = media.videoUrl, modifier = Modifier.fillMaxSize())
                }
            }
        }

        // Bottom gradient so the text stays readable on bright videos.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.35f),
                        0.15f to Color.Transparent,
                        0.6f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.8f)
                    )
                )
        )

        if (isActive && isBuffering && isReady) {
            LoadingIndicator(modifier = Modifier.align(Alignment.Center).size(48.dp), color = Color.White)
        }

        AnimatedVisibility(
            visible = showPlayPauseIcon,
            modifier = Modifier.align(Alignment.Center),
            enter = scaleIn() + fadeIn(),
            exit = fadeOut()
        ) {
            Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.45f)) {
                Icon(
                    imageVector = if (userPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.padding(16.dp).size(36.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = showHeartBurst,
            modifier = Modifier.align(Alignment.Center),
            enter = scaleIn(initialScale = 0.4f) + fadeIn(),
            exit = scaleOut(targetScale = 1.3f) + fadeOut()
        ) {
            Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Accent, modifier = Modifier.size(96.dp))
        }

        FloatingHeartsBurst(
            trigger = heartsTrigger,
            style = HeartBurstStyle.Radial,
            count = 12,
            heartSize = 26.dp,
            travel = 120.dp,
            modifier = Modifier.align(Alignment.Center).size(96.dp)
        )

        // Right rail: like + mute.
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 12.dp, bottom = 120.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            IconButton(onClick = {
                Haptics.vibrateClick()
                onLike()
            }) {
                Icon(
                    imageVector = if (prompt.interactions.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Like",
                    tint = if (prompt.interactions.isLiked) Accent else Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }
            Text(prompt.stats.likesCount.toString(), color = Color.White, fontSize = 12.sp)

            Spacer(Modifier.height(18.dp))

            IconButton(
                onClick = {
                    Haptics.vibrateClick()
                    onToggleMute()
                },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.35f))
            ) {
                AnimatedContent(
                    targetState = isMuted,
                    transitionSpec = { (scaleIn() + fadeIn()) togetherWith (scaleOut() + fadeOut()) },
                    label = "muteIcon"
                ) { muted ->
                    Icon(
                        imageVector = if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = if (muted) "Unmute" else "Mute",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        // Bottom: title, author, tool, then the centered Instructions button and progress.
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 8.dp)
        ) {
            Column(modifier = Modifier.padding(start = 16.dp, end = 72.dp)) {
                if (prompt.isPremium) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Accent)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.WorkspacePremium, null, tint = Color.Black, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PRO", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(6.dp))
                }
                Text(
                    text = prompt.content.title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                val toolName = prompt.videoGuide?.tools?.firstOrNull()?.name
                    ?: prompt.recommendedTools?.name?.takeIf { it.isNotBlank() }
                Text(
                    text = listOfNotNull("by ${prompt.author.name}", toolName?.let { "made with $it" })
                        .joinToString("  •  "),
                    color = Color.White.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White)
                        .clickable {
                            Haptics.vibrateClick()
                            onInstructions()
                        }
                        .padding(horizontal = 22.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Instructions", color = Color.Black, fontWeight = FontWeight.Bold)
                }
                if (onCreateWithStyle != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Brush.linearGradient(listOf(Accent, Color(0xFFFF6B6B), Color(0xFF8B5CF6))))
                            .clickable {
                                Haptics.vibrateClick()
                                onCreateWithStyle()
                            }
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Create with this style", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            LinearProgressIndicator(
                progress = { if (isActive) progress else 0f },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.2f),
                gapSize = 0.dp,
                drawStopIndicator = {}
            )
        }
    }
}

@Composable
private fun ReelAdPage() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Sponsored", color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(12.dp))
        NativeAdCard(modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(16.dp))
        Text("Swipe up for more videos", color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall)
    }
}
