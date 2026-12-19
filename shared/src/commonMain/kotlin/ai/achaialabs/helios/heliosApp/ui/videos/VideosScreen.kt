package ai.achaialabs.helios.heliosApp.ui.videos

import ai.achaialabs.helios.heliosApp.ui.adaptive.LocalAdaptiveInfo
import ai.achaialabs.helios.heliosApp.ui.adaptive.adaptiveGridCells
import ai.achaialabs.helios.heliosApp.ad.NativeAdCard
import ai.achaialabs.helios.heliosApp.ad.NativeAdState
import ai.achaialabs.helios.heliosApp.firebase.analytics.AnalyticsService
import ai.achaialabs.helios.heliosApp.ui.model.PromptUi
import ai.achaialabs.helios.heliosApp.ui.navigation.ChromeState
import ai.achaialabs.helios.heliosApp.ui.videos.components.VideoCard
import ai.achaialabs.helios.heliosApp.utils.ObserveScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

private val Accent = Color(0xF0D55900)

private sealed interface VideoGridItem {
    data class Video(val video: PromptUi) : VideoGridItem
    data class Ad(val afterIndex: Int) : VideoGridItem
}

/** Videos tab: grid of video prompts. Tapping one opens the reels player at that video. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VideosScreen(
    chromeState: ChromeState,
    onVideoClick: (promptId: String) -> Unit,
    viewModel: VideosViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val gridState = rememberLazyStaggeredGridState()
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val pullState = rememberPullToRefreshState()
    val analytics: AnalyticsService = koinInject()

    ObserveScroll(staggeredGridState = gridState, chromeState = chromeState)

    LaunchedEffect(Unit) {
        analytics.logEvent("screen_view", mapOf("screen_name" to "Videos"))
    }

    // Infinite scroll: load the next page when 4 items from the end.
    val shouldLoadMore by remember {
        derivedStateOf {
            val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf false
            last >= gridState.layoutInfo.totalItemsCount - 4
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) viewModel.loadMore()
    }

    val items = remember(uiState.videos, uiState.adPositions, uiState.showAds, uiState.nativeAdState) {
        buildList {
            uiState.videos.forEachIndexed { index, video ->
                add(VideoGridItem.Video(video))
                if (uiState.showAds &&
                    uiState.nativeAdState is NativeAdState.Loaded &&
                    (index + 1) in uiState.adPositions
                ) {
                    add(VideoGridItem.Ad(index + 1))
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Videos", fontWeight = FontWeight.Bold)
                        Text(
                            text = "Watch the result, then follow the guide",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { padding ->
        when {
            uiState.isLoading -> Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                LoadingIndicator(modifier = Modifier.size(56.dp), color = Accent)
            }

            else -> PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = { viewModel.refresh(force = true) },
                state = pullState,
                indicator = {
                    PullToRefreshDefaults.Indicator(
                        state = pullState,
                        isRefreshing = uiState.isRefreshing,
                        modifier = Modifier.align(Alignment.TopCenter),
                        containerColor = MaterialTheme.colorScheme.surface,
                        color = Accent
                    )
                },
                modifier = Modifier.fillMaxSize().padding(padding)
            ) {
                if (uiState.videos.isEmpty()) {
                    EmptyVideos(isOffline = uiState.isOffline)
                } else {
                    LazyVerticalStaggeredGrid(
                        columns = adaptiveGridCells(),
                        state = gridState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = LocalAdaptiveInfo.current.bottomBarPadding),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalItemSpacing = 8.dp
                    ) {
                        if (uiState.isOffline) {
                            item(span = StaggeredGridItemSpan.FullLine) { OfflineBanner() }
                        }

                        items(
                            items = items,
                            key = {
                                when (it) {
                                    is VideoGridItem.Video -> it.video.id
                                    is VideoGridItem.Ad -> "ad_${it.afterIndex}"
                                }
                            },
                            span = {
                                when (it) {
                                    is VideoGridItem.Video -> StaggeredGridItemSpan.SingleLane
                                    is VideoGridItem.Ad -> StaggeredGridItemSpan.FullLine
                                }
                            }
                        ) { item ->
                            when (item) {
                                is VideoGridItem.Video -> VideoCard(
                                    video = item.video,
                                    onClick = {
                                        viewModel.onVideoOpened(item.video.id)
                                        onVideoClick(item.video.id)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )

                                is VideoGridItem.Ad -> NativeAdCard(modifier = Modifier.fillMaxWidth())
                            }
                        }

                        if (uiState.isPaginating) {
                            item(span = StaggeredGridItemSpan.FullLine) {
                                Box(
                                    Modifier.fillMaxWidth().padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    LoadingIndicator(modifier = Modifier.size(32.dp), color = Accent)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineBanner() {
    Text(
        text = "You're offline — showing saved videos",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
    )
}

@Composable
private fun EmptyVideos(isOffline: Boolean) {
    // Scrollable so pull-to-refresh also works on the empty state.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Spacer(Modifier.height(120.dp))
        Icon(
            imageVector = if (isOffline) Icons.Rounded.CloudOff else Icons.Rounded.VideoLibrary,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(48.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = if (isOffline) "You're offline and no videos are saved yet."
            else "No videos yet. Pull down to refresh.",
            color = MaterialTheme.colorScheme.outline,
            textAlign = TextAlign.Center
        )
    }
}
