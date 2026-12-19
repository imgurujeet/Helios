package ai.achaialabs.helios.heliosApp.ui.promptDetail

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.derivedStateOf
import ai.achaialabs.helios.heliosApp.ui.promptDetail.components.MakeItMineFab
import ai.achaialabs.helios.heliosApp.ui.promptDetail.components.LockedPromptPreview
import ai.achaialabs.helios.heliosApp.ui.promptDetail.components.PromptAccess
import ai.achaialabs.helios.heliosApp.ui.promptDetail.components.PromptActionPanel
import androidx.compose.runtime.mutableIntStateOf
import ai.achaialabs.helios.heliosApp.ui.promptDetail.components.PromptSetStrip
import ai.achaialabs.helios.heliosApp.ui.promptDetail.components.PersonalizeSetSheet
import ai.achaialabs.helios.heliosApp.domain.model.withVariant
import ai.achaialabs.helios.heliosApp.domain.model.variants
import ai.achaialabs.helios.heliosApp.ui.promptDetail.components.RelatedPromptsRow
import kotlinx.coroutines.launch
import ai.achaialabs.helios.heliosApp.ui.adaptive.LocalAdaptiveInfo
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import ai.achaialabs.helios.heliosApp.ui.media.rememberAmbientColor
import ai.achaialabs.helios.heliosApp.ad.AdManager
import ai.achaialabs.helios.heliosApp.ad.NativeAdCard
import ai.achaialabs.helios.heliosApp.ad.RewardedAdState
import ai.achaialabs.helios.heliosApp.domain.model.FeedMedia
import ai.achaialabs.helios.heliosApp.domain.model.Prompt
import ai.achaialabs.helios.heliosApp.ui.CosmicLottieLoader
import ai.achaialabs.helios.heliosApp.ui.model.FeedMediaUi
import ai.achaialabs.helios.heliosApp.ui.promptDetail.components.HeroImageSection
import ai.achaialabs.helios.heliosApp.ui.promptDetail.components.PromptContentCard
import ai.achaialabs.helios.heliosApp.ui.promptDetail.components.PromptDetailTopBar
import ai.achaialabs.helios.heliosApp.ui.promptDetail.components.PromptInstructionCard
import ai.achaialabs.helios.heliosApp.ui.share.components.PreparingShareDialog
import ai.achaialabs.helios.heliosApp.ui.share.components.PromptShareCard
import ai.achaialabs.helios.heliosApp.ui.share.manager.ShareManager
import ai.achaialabs.helios.heliosApp.ui.share.model.SharePromptUi
import ai.achaialabs.helios.heliosApp.utils.rememberExternalAppLauncher
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf



val CosmicDarkBg = Color(0xFF05070B)
val CosmicAccent = Color(0xFFF59E0B)
val GlassBorder = Color.White.copy(alpha = 0.12f)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PromptDetailScreen(
    promptId: String, // The ID passed from your navigation arguments
    viewModel: PromptDetailViewModel = koinViewModel(
        key = promptId
    ),
    onBackClick: () -> Unit,
    onSubScribeClick: () -> Unit,
    onPersonalizeClick: (title: String, prompt: String, imageUrl: String?) -> Unit = { _, _, _ -> }
) {
    val uiState by viewModel.uiState.collectAsState()
    val relatedScope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val clipboardManager = LocalClipboardManager.current
    var sharePrompt by remember {
        mutableStateOf<Prompt?>(null)
    }
    // "Personalise all slides" of a carousel.
    var personalizeSetFor by remember { mutableStateOf<Prompt?>(null) }
    var showPreparingShare by remember {
        mutableStateOf(false)
    }
    var shareCardReady by remember {
        mutableStateOf(false)
    }
    val graphicsLayer = rememberGraphicsLayer()
    // 2. Get our custom KMP App Launcher
    val appLauncher = rememberExternalAppLauncher()
    val shareManager = remember {
        ShareManager()
    }
    LaunchedEffect(promptId) {
        viewModel.initializeFeed(clickedPromptId = promptId)
    }

    LaunchedEffect(promptId) {
        viewModel.onPromptDetailOpened()
    }


    LaunchedEffect(
        sharePrompt,
        shareCardReady
    ) {

        if (
            sharePrompt != null &&
            shareCardReady
        ) {
            showPreparingShare = false
            delay(500)

            val imageBitmap =
                graphicsLayer.toImageBitmap()

            shareManager.sharePrompt(

                imageBitmap
            )

            sharePrompt = null

            shareCardReady = false
        }
    }


    if (showPreparingShare) {
        PreparingShareDialog()
    }

    personalizeSetFor?.let { setPrompt ->
        PersonalizeSetSheet(
            setTitle = setPrompt.promptSet?.title ?: setPrompt.content.title,
            variants = remember(setPrompt) { setPrompt.variants() },
            onDismiss = { personalizeSetFor = null }
        )
    }

    // --- Ambient background: tinted by the colour of the prompt on screen, cross-fading as you swipe.
    var ambientImageUrl by remember { mutableStateOf<String?>(null) }
    val background = MaterialTheme.colorScheme.background
    val isDarkTheme = background.luminance() < 0.5f
    val extracted = rememberAmbientColor(ambientImageUrl)
    val ambient by animateColorAsState(
        targetValue = extracted ?: CosmicAccent,
        animationSpec = tween(durationMillis = 900),
        label = "ambient"
    )
    val glowStrength by animateFloatAsState(
        targetValue = if (extracted != null) 1f else 0.4f,
        animationSpec = tween(900),
        label = "ambientStrength"
    )
    val topTint = lerp(background, ambient, (if (isDarkTheme) 0.42f else 0.28f) * glowStrength)
    val midTint = lerp(background, ambient, (if (isDarkTheme) 0.16f else 0.10f) * glowStrength)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to topTint,
                    0.45f to midTint,
                    1f to background
                )
            )
            .drawBehind {
                // Soft halo behind the hero image.
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ambient.copy(alpha = 0.35f * glowStrength), Color.Transparent),
                        center = Offset(size.width / 2f, size.height * 0.22f),
                        radius = size.width * 0.9f
                    ),
                    radius = size.width * 0.9f,
                    center = Offset(size.width / 2f, size.height * 0.22f)
                )
            }
    ) {
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = {
            PromptDetailTopBar(
                onBackClick = onBackClick,
                scrollBehavior = scrollBehavior,
                containerColor = Color.Transparent,
                // Solid (but tinted) once content scrolls under it, so text never overlaps.
                scrolledContainerColor = topTint
            )
        }
    ) { paddingValues ->

        Spacer(modifier = Modifier.padding(10.dp))
        Box(
            modifier = Modifier
                .fillMaxSize()
        ) {
            // 2. Wait for Room to return the prompts before rendering the Pager
            if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularWavyProgressIndicator(color = CosmicAccent)
                }
            } else if (uiState.prompts.isNotEmpty()) {

                // 3. Initialize Pager with the correct starting page
                val pagerState = rememberPagerState(
                    initialPage = uiState.initialPageIndex,
                    pageCount = { uiState.prompts.size + 1 }
                )
                LaunchedEffect(pagerState, uiState.prompts) {
                    snapshotFlow { pagerState.currentPage }.collect { page ->
                        ambientImageUrl = when (val media = uiState.prompts.getOrNull(page)?.media) {
                            is FeedMedia.Image -> media.imageUrl
                            is FeedMedia.Video -> media.thumbnailUrl
                            else -> null
                        } ?: ambientImageUrl
                    }
                }
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 0.dp),
                    pageSpacing = 16.dp
                ) { page ->

                    // Check if we are still looking at real prompts
                    if (page < uiState.prompts.size) {

                        val currentPrompt = uiState.prompts[page]
                        // Carousel slides / design variants: same prompt, the picked one swaps
                        // the image and prompt text in place.
                        val variants = remember(currentPrompt) { currentPrompt.variants() }
                        var selectedVariant by remember(currentPrompt.id) { mutableIntStateOf(0) }
                        val shown = remember(currentPrompt, variants, selectedVariant) {
                            currentPrompt.withVariant(variants[selectedVariant.coerceIn(0, variants.lastIndex)])
                        }
                        val listState = rememberLazyListState()
                        val isFocused = pagerState.currentPage == page
                        val access = when {
                            uiState.isProUser -> PromptAccess.UNLOCKED
                            currentPrompt.isPremium -> PromptAccess.NEEDS_PRO
                            uiState.isAdFreeActive || currentPrompt.id in uiState.revealedPrompts -> PromptAccess.UNLOCKED
                            else -> PromptAccess.NEEDS_AD
                        }
                        val copyShown = {
                            clipboardManager.setText(AnnotatedString(shown.content.promptText))
                        }

                        Box(Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .wrapContentWidth(Alignment.CenterHorizontally)
                                .widthIn(max = LocalAdaptiveInfo.current.maxContentWidth),
                            contentPadding = PaddingValues(
                                top = paddingValues.calculateTopPadding(),
                                bottom = 120.dp,
                                start = 16.dp,
                                end = 16.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            item {
                                Column {
                                    HeroImageSection(
                                        currentPrompt = shown,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                        .heightIn(200.dp, 650.dp),
                                        onLikeClick = { viewModel.onLikeClick(currentPrompt.id) },
                                        onPlayClick = {
                                            viewModel.onPlayClick(currentPrompt.id)
                                        },
                                        isPlaying = isFocused,
                                        onShareClick = {
                                            showPreparingShare = true
                                            sharePrompt = shown

                                        }
                                    )
//                                    Spacer(modifier = Modifier.height(16.dp))
//                                    Text(
//                                        text = currentPrompt.content.title.orEmpty(),
//                                        style = MaterialTheme.typography.titleMedium.copy(
//                                            fontWeight = FontWeight.Bold
//                                        ),
//                                        color = MaterialTheme.colorScheme.onBackground,
//                                        modifier = Modifier.padding(horizontal = 16.dp)
//                                    )
                                }

                            }



                            // The rest of the set, small, right under the image.
                            if (variants.size > 1) {
                                item(key = "set-${currentPrompt.id}") {
                                    PromptSetStrip(
                                        title = currentPrompt.promptSet?.title,
                                        variants = variants,
                                        selected = selectedVariant,
                                        onSelect = { selectedVariant = it }
                                    )
                                }
                            }

                            // The prompt (or its locked shape) and how to use it.
                            item(key = "prompt-${currentPrompt.id}") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    if (access == PromptAccess.UNLOCKED) {
                                        PromptContentCard(prompt = shown.content.promptText)
                                    } else {
                                        LockedPromptPreview(
                                            text = shown.content.promptText,
                                            needsPro = access == PromptAccess.NEEDS_PRO,
                                            isAdLoading = uiState.rewardedAdState is RewardedAdState.Loading,
                                            onReveal = { viewModel.revealPrompt(currentPrompt.id) },
                                            onGetPro = onSubScribeClick
                                        )
                                    }
                                }
                            }

                            // Use it: copy & open the best app (once unlocked), other apps below.
                            item(key = "actions-${currentPrompt.id}") {
                                val sortedTools = remember(uiState.tools, currentPrompt.recommendedTools?.id) {
                                    val bestId = currentPrompt.recommendedTools?.id
                                    uiState.tools.sortedByDescending { it.id == bestId }
                                }
                                val bestTool = sortedTools.firstOrNull { it.id == currentPrompt.recommendedTools?.id }
                                    ?: sortedTools.firstOrNull()
                                PromptActionPanel(
                                    access = access,
                                    isAdLoading = uiState.rewardedAdState is RewardedAdState.Loading,
                                    adFreeMinutes = uiState.adFreeMinutes,
                                    bestTool = bestTool,
                                    otherTools = if (access == PromptAccess.UNLOCKED) sortedTools.filter { it.id != bestTool?.id } else sortedTools,
                                    onUnlockWithAd = { viewModel.revealPrompt(currentPrompt.id) },
                                    onGetPro = onSubScribeClick,
                                    onOpenTool = { tool ->
                                        // Copy the prompt itself, the same text passed to the app,
                                        // so a manual paste matches.
                                        val promptText = shown.content.promptText
                                        clipboardManager.setText(AnnotatedString(promptText))
                                        appLauncher.launch(
                                            packageId = tool.id,
                                            fallbackUrl = "https://google.com/search?q=${tool.name}",
                                            promptText = promptText
                                        )
                                    },
                                    onCopy = copyShown
                                )
                            }

                            // How to use it, after the actions.
                            shown.content.description
                                ?.takeIf { it.isNotBlank() && it != "null" }
                                ?.let { text ->
                                    item(key = "instructions-${currentPrompt.id}") { PromptInstructionCard(text = text) }
                                }

                            // More like this: same category first, then the rest of the feed.
                            item {
                                val related = remember(currentPrompt.id, uiState.prompts) {
                                    val others = uiState.prompts.withIndex().filter { it.value.id != currentPrompt.id }
                                    (others.filter { it.value.category.id == currentPrompt.category.id } +
                                        others.filter { it.value.category.id != currentPrompt.category.id })
                                        .take(10)
                                }
                                if (related.isNotEmpty()) {
                                    RelatedPromptsRow(
                                        related = related.map { it.value },
                                        onClick = { picked ->
                                            val index = related.first { it.value.id == picked.id }.index
                                            relatedScope.launch { pagerState.animateScrollToPage(index) }
                                        }
                                    )
                                }
                            }

                            // Tags after "More like this", folded to the first few.
                            item { TagsSection(currentPrompt = currentPrompt) }
                           // item { HeliosRecommendationCard() }

                            item {
                                if (
                                    uiState.showAds
                                ){
                                    NativeAdCard(
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                            }


                        }

                        // Helios AI, floating: always one tap away, never in the way.
                        val fabExpanded by remember(listState) {
                            derivedStateOf { listState.firstVisibleItemIndex == 0 && !listState.isScrollInProgress }
                        }
                        MakeItMineFab(
                            expanded = fabExpanded,
                            setSize = variants.size,
                            locked = access == PromptAccess.NEEDS_PRO,
                            onLocked = onSubScribeClick,
                            onMakeItMine = {
                                onPersonalizeClick(
                                    shown.content.title,
                                    shown.content.promptText,
                                    when (val m = shown.media) {
                                        is FeedMedia.Image -> m.imageUrl
                                        is FeedMedia.Video -> m.thumbnailUrl
                                    }
                                )
                            },
                            onMakeSetMine = { personalizeSetFor = currentPrompt },
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .navigationBarsPadding()
                                .padding(end = 20.dp, bottom = 20.dp)
                        )
                        }

                    } else {

                        EndOfUniverseCard()
                    }


                }
            }

//            if (showPreparingShare) {
//                Box(
//                    modifier = Modifier
//                        .fillMaxSize()
//                        .background(Color.Black.copy(alpha = 0.35f)),
//                    contentAlignment = Alignment.Center
//                ) {
//                    Surface(
//                        shape = RoundedCornerShape(20.dp)
//                    ) {
//                        Column(
//                            modifier = Modifier.padding(24.dp),
//                            horizontalAlignment = Alignment.CenterHorizontally
//                        ) {
//                            LoadingIndicator(
//                                modifier = Modifier.size(56.dp),
//                                color = Color(0xF0D55900),
//                            )
//
//                            Spacer(Modifier.height(16.dp))
//
//                            Text("Preparing image...")
//                        }
//                    }
//                }
//            }


        }

        sharePrompt?.let { prompt ->
            val mediaUi = remember(prompt.media) {
                when (val media = prompt.media) {
                    is FeedMedia.Image -> FeedMediaUi.Image(media.imageUrl, media.aspectRatio)
                    is FeedMedia.Video -> FeedMediaUi.Video(
                        videoUrl = media.videoUrl,
                        thumbnailUrl = media.thumbnailUrl,
                        durationText = media.durationMs.toString(),
                        aspectRatio = media.aspectRatio
                    )
                    else -> error("Unsupported media type")
                }
            }

            val imageUrl = when (mediaUi) {

                is FeedMediaUi.Image -> {
                    mediaUi.imageUrl
                }

                is FeedMediaUi.Video -> {
                    mediaUi.thumbnailUrl
                }
            }


            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Transparent),
                contentAlignment = Alignment.Center

            ) {

                PromptShareCard(
                    data = SharePromptUi(
                        username = "Gurujeet",
                        promptTitle = prompt.content.title.orEmpty(),
                        imageUrl = imageUrl.orEmpty(),
                        appLink = "https://play.google.com/store/apps/details?id=ai.achaialabs.helios"
                    ),

                    onImageLoaded = {

                        shareCardReady = true
                    },
                    modifier = Modifier
                        // THIS is where the capture magic happens.
                        // Now it only captures the exact dimensions of the square card!
                        .drawWithContent {
                            graphicsLayer.record {
                                this@drawWithContent.drawContent()
                            }
                            drawLayer(graphicsLayer)
                        }
                )
            }
        }



    }
    } // ambient background Box
}


@Composable
fun EndOfUniverseCard() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // You can replace this emoji with an actual Image/Icon if you have a cool rocket SVG!
        CosmicLottieLoader(
            file = "files/astronaut_hello.lottie",
            modifier = Modifier.size(200.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "You've reached the edge.",
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "We are currently exploring the galaxy to find more prompts for you. Check back soon!",
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            lineHeight = 22.sp
        )
    }
}


/** Shows the first [VISIBLE_TAGS] tags; a "+N more" chip expands the rest. */
private const val VISIBLE_TAGS = 6

@Composable
fun TagsSection(currentPrompt: Prompt) {
    val tags = currentPrompt.metadata.tags.filter { it.isNotBlank() }
    if (tags.isEmpty()) return
    var expanded by remember(currentPrompt.id) { mutableStateOf(false) }
    val hidden = tags.size - VISIBLE_TAGS
    val shown = if (expanded || hidden <= 0) tags else tags.take(VISIBLE_TAGS)

    Column(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .animateContentSize()
    ) {
        Text(
            text = "Cosmic Tags",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(14.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            shown.forEach { tag ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = CosmicDarkBg.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, GlassBorder)
                ) {
                    Text(
                        text = "#$tag",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
            }
            if (hidden > 0) {
                Surface(
                    onClick = { expanded = !expanded },
                    shape = RoundedCornerShape(8.dp),
                    color = CosmicAccent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, CosmicAccent.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = if (expanded) "Show less" else "+$hidden more",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = CosmicAccent
                    )
                }
            }
        }
    }
}


@Composable
fun HeliosRecommendationCard() {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CosmicAccent.copy(alpha = 0.3f), RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = CosmicAccent.copy(alpha = 0.05f)
        )
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "HELIOS AI",
                    style = MaterialTheme.typography.labelMedium.copy(
                        letterSpacing = 2.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = CosmicAccent
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Generate a Variant",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Let Helios adapt this prompt for your specific use case.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    lineHeight = 18.sp
                )
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(CosmicAccent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = CosmicDarkBg,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}
