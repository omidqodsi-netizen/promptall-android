package ir.promptall.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items as staggeredItems
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.ImageSearch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import ir.promptall.app.data.local.Favorite
import ir.promptall.app.data.remote.PromptCategory
import ir.promptall.app.data.remote.PromptDto
import ir.promptall.app.data.remote.PromptImage
import ir.promptall.app.data.remote.ImageSearchGeneratedPrompt
import ir.promptall.app.ai.AiGenerateScreen
import ir.promptall.app.ai.AiImageViewModel
import ir.promptall.app.ai.AiProfileScreen
import ir.promptall.app.ui.HomeFeedMode
import ir.promptall.app.ui.ImageSearchUiState
import ir.promptall.app.ui.PromptViewModel
import ir.promptall.app.ui.theme.PromptAllTheme
import kotlinx.coroutines.delay

private val Purple = Color(0xFFA85CFF)
private val PurpleSoft = Color(0xFFC084FF)
private val MutedText = Color(0xFF98999F)
private val CardBorder = Color(0xFF282A30)

class MainActivity : ComponentActivity() {
    private val sharedImageUri = mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sharedImageUri.value = extractSharedImage(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        setContent {
            PromptAllTheme {
                PromptAllApp(
                    vm = viewModel(),
                    sharedImageUri = sharedImageUri.value,
                    onSharedImageConsumed = { sharedImageUri.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        sharedImageUri.value = extractSharedImage(intent)
    }

    @Suppress("DEPRECATION")
    private fun extractSharedImage(intent: Intent?): Uri? {
        if (intent?.action != Intent.ACTION_SEND || intent.type?.startsWith("image/") != true) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
    }
}

private data class Tab(
    val title: String,
    val icon: @Composable (Modifier, Color) -> Unit,
)

private data class DetailEntry(
    val prompt: PromptDto,
    val sourceCategory: String?,
)

private enum class HomeContentTab {
    VISUAL,
    VIDEO,
}

@Composable
private fun PromptAllApp(
    vm: PromptViewModel,
    sharedImageUri: Uri?,
    onSharedImageConsumed: () -> Unit,
) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var homeContentTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var searchImageFirst by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showAiProfile by rememberSaveable { mutableStateOf(false) }
    var aiGeneratePrompt by remember { mutableStateOf<PromptDto?>(null) }
    var detailPrompt by remember { mutableStateOf<PromptDto?>(null) }
    var detailSourceCategory by remember { mutableStateOf<String?>(null) }
    var detailHistory by remember { mutableStateOf<List<DetailEntry>>(emptyList()) }
    val context = LocalContext.current
    val aiVm: AiImageViewModel = viewModel()

    fun openAiGenerator(item: PromptDto) {
        if (aiGeneratePrompt != null) return
        aiVm.enterPrompt(item.id)
        aiGeneratePrompt = item
    }

    val unread by aiVm.unread.collectAsStateWithLifecycle()
    val studioOwner = LocalLifecycleOwner.current
    LaunchedEffect(aiVm, studioOwner) {
        // Only poll while visible and a paid request still needs a result.
        studioOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            aiVm.watchPendingHistory()
        }
    }

    val displayPreferences = remember {
        context.getSharedPreferences("promptall_display", Context.MODE_PRIVATE)
    }
    var galleryMode by rememberSaveable {
        mutableStateOf(
            if (displayPreferences.contains("home_gallery_mode")) {
                displayPreferences.getBoolean("home_gallery_mode", true)
            } else {
                true
            }
        )
    }
    val state by vm.state
    val saved by vm.favorites.collectAsStateWithLifecycle()
    val homeListState = rememberLazyListState()
    val homeGalleryState = rememberLazyStaggeredGridState()
    val searchListState = rememberLazyListState()
    val favoriteListState = rememberLazyListState()
    val categoryListState = rememberLazyListState()
    val homeFeed = if (state.homeMode == HomeFeedMode.RANDOM) {
        state.randomHome
    } else {
        state.latestHome
    }
    val visualRootCategory = state.categories.firstOrNull { category ->
        category.slug.equals("visual-prompts", ignoreCase = true) ||
            category.name.contains("تصویری", ignoreCase = true) ||
            category.name.contains("image", ignoreCase = true)
    }
    val videoRootCategory = state.categories.firstOrNull { category ->
        category.name.contains("ویدئو", ignoreCase = true) ||
            category.name.contains("ویدیو", ignoreCase = true) ||
            category.slug.contains("video", ignoreCase = true)
    }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(state.categories, homeContentTabIndex) {
        if (state.categories.isEmpty()) return@LaunchedEffect
        when (HomeContentTab.entries[homeContentTabIndex.coerceIn(0, HomeContentTab.entries.lastIndex)]) {
            HomeContentTab.VISUAL -> {
                val visualSlug = visualRootCategory?.slug
                val videoSlug = videoRootCategory?.slug
                if (
                    visualSlug != null &&
                    (state.selectedCategory == null || state.selectedCategory == videoSlug)
                ) {
                    vm.selectCategory(visualSlug)
                }
            }
            HomeContentTab.VIDEO -> {
                val videoSlug = videoRootCategory?.slug
                if (videoSlug != null && state.selectedCategory != videoSlug) {
                    vm.selectCategory(videoSlug)
                }
            }
        }
    }

    LaunchedEffect(sharedImageUri) {
        val uri = sharedImageUri ?: return@LaunchedEffect
        showAbout = false
        showAiProfile = false
        aiGeneratePrompt = null
        detailPrompt = null
        detailSourceCategory = null
        detailHistory = emptyList()
        searchImageFirst = true
        selected = 1
        vm.setQuery("")
        vm.searchByImage(uri)
        onSharedImageConsumed()
    }

    LaunchedEffect(state.homeMode) {
        if (homeFeed.items.isNotEmpty()) homeListState.scrollToItem(0)
    }

    LaunchedEffect(state.categoryFeedSlug) {
        if (state.categoryFeedSlug != null) categoryListState.scrollToItem(0)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) vm.checkForNewPrompts()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val tabs = listOf(
        Tab("دسته‌بندی") { modifier, color ->
            Icon(Icons.Default.Category, null, modifier, tint = color)
        },
        Tab("علاقه‌مندی‌ها") { modifier, color ->
            Icon(Icons.Default.FavoriteBorder, null, modifier, tint = color)
        },
        Tab("جست‌وجو") { modifier, color ->
            Icon(Icons.Default.Search, null, modifier, tint = color)
        },
        Tab("خانه") { modifier, color ->
            Icon(Icons.Default.Home, null, modifier, tint = color)
        },
    )

    val openPromptDetail: (PromptDto, String?) -> Unit = { item, sourceCategory ->
        detailHistory = emptyList()
        detailPrompt = item
        detailSourceCategory = sourceCategory
        vm.loadSimilarPrompts(item, sourceCategory)
    }

    val openSimilarDetail: (PromptDto) -> Unit = { item ->
        val current = detailPrompt
        if (current != null) {
            detailHistory = detailHistory + DetailEntry(current, detailSourceCategory)
        }
        detailPrompt = item
        vm.loadSimilarPrompts(item, detailSourceCategory)
    }

    val closePromptDetail: () -> Unit = {
        val previous = detailHistory.lastOrNull()
        if (previous != null) {
            detailHistory = detailHistory.dropLast(1)
            detailPrompt = previous.prompt
            detailSourceCategory = previous.sourceCategory
            vm.loadSimilarPrompts(previous.prompt, previous.sourceCategory)
        } else {
            detailPrompt = null
            detailSourceCategory = null
            vm.clearSimilarPrompts()
        }
    }

    Box(
        Modifier.fillMaxSize().background(
            Brush.radialGradient(
                colors = listOf(
                    Color(0xFF21122F),
                    Color(0xFF0D0B12),
                    Color(0xFF07080B),
                ),
                center = Offset(920f, 20f),
                radius = 1_480f,
            )
        )
    ) {
        if (aiGeneratePrompt != null) {
            val prompt = requireNotNull(aiGeneratePrompt)
            BackHandler { aiGeneratePrompt = null }
            AiGenerateScreen(
                prompt = prompt,
                vm = aiVm,
                onBack = { aiGeneratePrompt = null },
                onOpenProfile = { aiGeneratePrompt = null; showAiProfile = true },
                onOpenPrompt = { previous ->
                    aiVm.clearResult(keepReference = true)
                    aiGeneratePrompt = previous
                },
            )
        } else if (showAiProfile) {
            BackHandler { showAiProfile = false }
            AiProfileScreen(vm = aiVm, onBack = { showAiProfile = false })
        } else if (showAbout) {
            BackHandler { showAbout = false }
            AboutScreen(onBack = { showAbout = false })
        } else if (detailPrompt != null) {
            val activePrompt = requireNotNull(detailPrompt)
            val categoryHint = activePrompt.resolvedCategoryHint()
            val hintedSlug = categoryHint?.slug?.trim()?.takeIf { it.isNotEmpty() }
            val directSlug = activePrompt.categorySlug?.trim()?.takeIf { it.isNotEmpty() }
            val knownHintCategory = state.categories.firstOrNull { it.slug == hintedSlug }
            val knownDirectCategory = state.categories.firstOrNull { it.slug == directSlug }
            val detailCategorySlug = knownHintCategory?.slug
                ?: knownDirectCategory?.slug
                ?: detailSourceCategory
                ?: hintedSlug
                ?: directSlug
            val detailCategory = state.categories.firstOrNull { it.slug == detailCategorySlug }
            val detailCategoryLabel = categoryHint?.name
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: activePrompt.categoryName
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                ?: detailCategory?.name
            val detailAiModelLabel = activePrompt.resolvedAiModelLabel()

            BackHandler { closePromptDetail() }
            PromptDetailScreen(
                item = activePrompt,
                sourceCategory = detailSourceCategory,
                aiModelLabel = detailAiModelLabel,
                categoryLabel = detailCategoryLabel,
                categorySlug = detailCategorySlug,
                favorite = activePrompt.id in state.favoriteIds,
                similarItems = state.similarPrompts.items,
                similarLoading = state.similarPrompts.loading,
                similarError = state.similarPrompts.error,
                onBack = closePromptDetail,
                onFavorite = { vm.toggleFavorite(activePrompt) },
                onCategoryClick = { slug ->
                    detailPrompt = null
                    detailSourceCategory = null
                    detailHistory = emptyList()
                    vm.clearSimilarPrompts()
                    vm.openCategory(slug)
                    selected = 3
                },
                onRetrySimilar = { vm.loadSimilarPrompts(activePrompt, detailSourceCategory) },
                onSimilarClick = openSimilarDetail,
                onGenerate = { openAiGenerator(it) },
            )
        } else {
            if (selected == 3 && state.categoryFeedSlug != null) {
                BackHandler { vm.closeCategory() }
            }

            when (selected) {
                0 -> FeedScreen(
                    title = if (homeContentTabIndex == 0) "پرامپت‌های تصویری" else "پرامپت‌های ویدئویی",
                    subtitle = if (homeContentTabIndex == 0) {
                        "ایده‌های آماده برای ساخت تصویر با هوش مصنوعی"
                    } else {
                        "پرامپت‌های آماده برای ساخت ویدئو با هوش مصنوعی"
                    },
                    items = homeFeed.items,
                    favoriteIds = state.favoriteIds,
                    loading = homeFeed.loading,
                    refreshing = homeFeed.refreshing,
                    loadingMore = homeFeed.loadingMore,
                    error = homeFeed.error,
                    listState = homeListState,
                    onRetry = vm::refreshHome,
                    onRefresh = vm::refreshHome,
                    onLoadMore = vm::loadMoreHome,
                    onFavorite = vm::toggleFavorite,
                    onOpenPrompt = { item -> openPromptDetail(item, state.selectedCategory) },
                    onGeneratePrompt = { item -> openAiGenerator(item) },
                    onSearchClick = {
                        searchImageFirst = false
                        selected = 1
                    },
                    onImageSearchClick = {
                        searchImageFirst = true
                        selected = 1
                    },
                    newPromptCount = state.newPromptCount,
                    onShowNewPrompts = vm::showNewPrompts,
                    showLatestSection = true,
                    latestItems = state.latestHome.items.take(8),
                    latestLoading = state.latestHome.loading,
                    homeMode = state.homeMode,
                    onShowLatest = vm::showLatestPrompts,
                    onShowRandom = vm::showRandomPrompts,
                    categories = state.categories.filterNot { category ->
                        category.name.contains("ویدئو", ignoreCase = true) ||
                            category.name.contains("ویدیو", ignoreCase = true) ||
                            category.slug.contains("video", ignoreCase = true)
                    },
                    categoriesLoading = state.categoriesLoading,
                    selectedCategory = state.selectedCategory,
                    onCategorySelected = vm::selectCategory,
                    homeContentTab = HomeContentTab.entries[
                        homeContentTabIndex.coerceIn(0, HomeContentTab.entries.lastIndex)
                    ],
                    onHomeContentTabSelected = { tab ->
                        homeContentTabIndex = tab.ordinal
                        when (tab) {
                            HomeContentTab.VISUAL -> {
                                visualRootCategory?.slug?.let(vm::selectCategory)
                            }
                            HomeContentTab.VIDEO -> {
                                videoRootCategory?.slug?.let(vm::selectCategory)
                            }
                        }
                    },
                    galleryMode = galleryMode,
                    galleryState = homeGalleryState,
                    onGalleryModeToggle = {
                        galleryMode = !galleryMode
                        displayPreferences.edit()
                            .putBoolean("home_gallery_mode", galleryMode)
                            .apply()
                    },
                    onProfileClick = { showAiProfile = true },
                )

                1 -> SearchScreen(
                    initialImageMode = searchImageFirst,
                    query = state.query,
                    onQueryChange = vm::setQuery,
                    items = state.search.items,
                    favoriteIds = state.favoriteIds,
                    loading = state.search.loading,
                    loadingMore = state.search.loadingMore,
                    error = state.search.error,
                    listState = searchListState,
                    onRetry = vm::retrySearch,
                    onLoadMore = vm::loadMoreSearch,
                    onFavorite = vm::toggleFavorite,
                    onOpenPrompt = { item -> openPromptDetail(item, null) },
                    onGeneratePrompt = { item -> openAiGenerator(item) },
                    imageSearch = state.imageSearch,
                    onSearchImage = { uri ->
                        vm.setQuery("")
                        vm.searchByImage(uri)
                    },
                    onClearImageSearch = vm::clearImageSearch,
                    onRefreshImageSearchStatus = vm::refreshImageSearchStatus,
                    onSearchImageWithAi = vm::searchImageWithAi,
                )

                2 -> FeedScreen(
                    title = "علاقه‌مندی‌ها",
                    subtitle = "پرامپت‌هایی که برای بعد ذخیره کرده‌اید",
                    items = saved.map(Favorite::toPrompt),
                    favoriteIds = saved.map { it.id }.toSet(),
                    loading = false,
                    refreshing = false,
                    loadingMore = false,
                    error = null,
                    listState = favoriteListState,
                    onRetry = {},
                    onRefresh = null,
                    onLoadMore = {},
                    onFavorite = vm::toggleFavorite,
                    onOpenPrompt = { item -> openPromptDetail(item, null) },
                    onGeneratePrompt = { item -> openAiGenerator(item) },
                    emptyText = "هنوز پرامپتی ذخیره نکرده‌اید.",
                )

                else -> {
                    val activeSlug = state.categoryFeedSlug
                    if (activeSlug != null) {
                        val activeCategory = state.categories.firstOrNull { it.slug == activeSlug }
                        FeedScreen(
                            title = activeCategory?.name ?: if (activeSlug == PromptViewModel.TRENDING_CATEGORY_SLUG) {
                                "ترند روز"
                            } else {
                                "پرامپت‌های دسته"
                            },
                            subtitle = "پرامپت‌های این دسته",
                            items = state.categoryFeed.items,
                            favoriteIds = state.favoriteIds,
                            loading = state.categoryFeed.loading,
                            refreshing = state.categoryFeed.refreshing,
                            loadingMore = state.categoryFeed.loadingMore,
                            error = state.categoryFeed.error,
                            listState = categoryListState,
                            onRetry = vm::retryCategory,
                            onRefresh = vm::refreshCategory,
                            onLoadMore = vm::loadMoreCategory,
                            onFavorite = vm::toggleFavorite,
                            onOpenPrompt = { item -> openPromptDetail(item, activeSlug) },
                            onGeneratePrompt = { item -> openAiGenerator(item) },
                            onBackClick = vm::closeCategory,
                        )
                    } else {
                        CategoriesScreen(
                            categories = state.categories,
                            categoriesLoading = state.categoriesLoading,
                            trendingItems = state.trending.items,
                            trendingLoading = state.trending.loading,
                            trendingError = state.trending.error,
                            refreshing = state.categoriesLoading || state.trending.refreshing,
                            onRefresh = vm::refreshCategories,
                            onCategoryClick = vm::openCategory,
                            onTrendingClick = { vm.openCategory(PromptViewModel.TRENDING_CATEGORY_SLUG) },
                            onPromptClick = { item -> openPromptDetail(item, PromptViewModel.TRENDING_CATEGORY_SLUG) },
                            onInfoClick = { showAbout = true },
                        )
                    }
                }
            }
        }

        val canShowReady = unread && !showAiProfile && !showAbout && aiGeneratePrompt == null
        var showReady by remember(canShowReady) { mutableStateOf(canShowReady) }
        LaunchedEffect(canShowReady) {
            if (canShowReady) {
                delay(9000L)
                showReady = false
            }
        }
        if (showReady) {
            Surface(
                onClick = { showAiProfile = true },
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                    .padding(bottom = if (detailPrompt == null) 102.dp else 90.dp),
                color = Color(0xFF165943), shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, Color(0xFF58D9A6)),
            ) {
                Text("تصویرت آماده‌ست  •  مشاهده در تصاویر من", color = Color.White,
                    fontWeight = FontWeight.Bold, fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp))
            }
        }

        if (!showAbout && !showAiProfile && aiGeneratePrompt == null && detailPrompt == null) {
            FloatingBottomBar(
                tabs = tabs,
                selected = selected,
                onSelected = { index ->
                    vm.closeCategory()
                    if (index == 2) searchImageFirst = false
                    selected = when (index) {
                        0 -> 3
                        1 -> 2
                        2 -> 1
                        else -> 0
                    }
                },
                onCenterClick = {
                    vm.closeCategory()
                    selected = 0
                    vm.randomizeHome()
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeedScreen(
    title: String,
    subtitle: String,
    items: List<PromptDto>,
    favoriteIds: Set<Long>,
    loading: Boolean,
    refreshing: Boolean,
    loadingMore: Boolean,
    error: String?,
    listState: LazyListState,
    onRetry: () -> Unit,
    onRefresh: (() -> Unit)?,
    onLoadMore: () -> Unit,
    onFavorite: (PromptDto) -> Unit,
    onOpenPrompt: (PromptDto) -> Unit = {},
    onGeneratePrompt: (PromptDto) -> Unit = {},
    onSearchClick: (() -> Unit)? = null,
    onImageSearchClick: (() -> Unit)? = null,
    emptyText: String = "پرامپتی برای نمایش وجود ندارد.",
    newPromptCount: Int = 0,
    onShowNewPrompts: () -> Unit = {},
    showLatestSection: Boolean = false,
    latestItems: List<PromptDto> = emptyList(),
    latestLoading: Boolean = false,
    homeMode: HomeFeedMode = HomeFeedMode.RANDOM,
    onShowLatest: () -> Unit = {},
    onShowRandom: () -> Unit = {},
    categories: List<PromptCategory> = emptyList(),
    categoriesLoading: Boolean = false,
    selectedCategory: String? = null,
    onCategorySelected: (String?) -> Unit = {},
    homeContentTab: HomeContentTab? = null,
    onHomeContentTabSelected: ((HomeContentTab) -> Unit)? = null,
    galleryMode: Boolean = false,
    galleryState: LazyStaggeredGridState? = null,
    onGalleryModeToggle: (() -> Unit)? = null,
    onBackClick: (() -> Unit)? = null,
    onProfileClick: (() -> Unit)? = null,
) {
    val content: @Composable () -> Unit = {
        FeedContent(
            title = title,
            subtitle = subtitle,
            items = items,
            favoriteIds = favoriteIds,
            loading = loading,
            loadingMore = loadingMore,
            error = error,
            listState = listState,
            onRetry = onRetry,
            onLoadMore = onLoadMore,
            onFavorite = onFavorite,
            onOpenPrompt = onOpenPrompt,
            onGeneratePrompt = onGeneratePrompt,
            onSearchClick = onSearchClick,
            onImageSearchClick = onImageSearchClick,
            emptyText = emptyText,
            newPromptCount = newPromptCount,
            onShowNewPrompts = onShowNewPrompts,
            showLatestSection = showLatestSection,
            latestItems = latestItems,
            latestLoading = latestLoading,
            homeMode = homeMode,
            onShowLatest = onShowLatest,
            onShowRandom = onShowRandom,
            categories = categories,
            categoriesLoading = categoriesLoading,
            selectedCategory = selectedCategory,
            onCategorySelected = onCategorySelected,
            homeContentTab = homeContentTab,
            onHomeContentTabSelected = onHomeContentTabSelected,
            galleryMode = galleryMode,
            externalGalleryState = galleryState,
            onGalleryModeToggle = onGalleryModeToggle,
            onBackClick = onBackClick,
            onProfileClick = onProfileClick,
        )
    }
    if (onRefresh != null) {
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) { content() }
    } else {
        content()
    }
}

@Composable
private fun FeedContent(
    title: String,
    subtitle: String,
    items: List<PromptDto>,
    favoriteIds: Set<Long>,
    loading: Boolean,
    loadingMore: Boolean,
    error: String?,
    listState: LazyListState,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onFavorite: (PromptDto) -> Unit,
    onOpenPrompt: (PromptDto) -> Unit,
    onGeneratePrompt: (PromptDto) -> Unit,
    onSearchClick: (() -> Unit)?,
    onImageSearchClick: (() -> Unit)?,
    emptyText: String,
    newPromptCount: Int,
    onShowNewPrompts: () -> Unit,
    showLatestSection: Boolean,
    latestItems: List<PromptDto>,
    latestLoading: Boolean,
    homeMode: HomeFeedMode,
    onShowLatest: () -> Unit,
    onShowRandom: () -> Unit,
    categories: List<PromptCategory>,
    categoriesLoading: Boolean,
    selectedCategory: String?,
    onCategorySelected: (String?) -> Unit,
    homeContentTab: HomeContentTab?,
    onHomeContentTabSelected: ((HomeContentTab) -> Unit)?,
    galleryMode: Boolean,
    externalGalleryState: LazyStaggeredGridState?,
    onGalleryModeToggle: (() -> Unit)?,
    onBackClick: (() -> Unit)?,
    onProfileClick: (() -> Unit)?,
) {
    val rememberedGalleryState = rememberLazyStaggeredGridState()
    val galleryState = externalGalleryState ?: rememberedGalleryState
    val feedHasScrolled = if (galleryMode && onGalleryModeToggle != null) {
        galleryState.canScrollBackward
    } else {
        listState.canScrollBackward
    }
    // The latest strip should get out of the way in both RANDOM and LATEST modes
    // as soon as the main feed starts moving. It comes back when the feed is at top.
    val latestSectionVisible = showLatestSection && !feedHasScrolled

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        AppHeader(
            title = title,
            subtitle = subtitle,
            onSearchClick = onSearchClick,
            onImageSearchClick = onImageSearchClick,
            galleryMode = galleryMode,
            onGalleryModeToggle = onGalleryModeToggle,
            onBackClick = onBackClick,
            onProfileClick = onProfileClick,
        )
        if (onSearchClick != null) {
            if (homeContentTab != null && onHomeContentTabSelected != null) {
                HomeContentTabs(
                    selected = homeContentTab,
                    onSelected = onHomeContentTabSelected,
                )
            }
            if (homeContentTab != HomeContentTab.VIDEO) {
                CategoryBar(
                    categories = categories,
                    loading = categoriesLoading,
                    selectedCategory = selectedCategory,
                    onSelected = onCategorySelected,
                )
            }
        }
        if (newPromptCount > 0) {
            NewPromptsBanner(newPromptCount, onShowNewPrompts)
        }
        AnimatedVisibility(
            visible = latestSectionVisible,
            enter = fadeIn(animationSpec = tween(190)) +
                expandVertically(
                    animationSpec = tween(280),
                    expandFrom = Alignment.Top,
                ) +
                slideInVertically(
                    animationSpec = tween(280),
                    initialOffsetY = { -it / 7 },
                ),
            exit = fadeOut(animationSpec = tween(170)) +
                shrinkVertically(
                    animationSpec = tween(260),
                    shrinkTowards = Alignment.Top,
                ) +
                slideOutVertically(
                    animationSpec = tween(240),
                    targetOffsetY = { -it / 6 },
                ),
        ) {
            Column {
                LatestPromptsSection(
                    latestItems = latestItems,
                    loading = latestLoading,
                    homeMode = homeMode,
                    onShowLatest = onShowLatest,
                    onShowRandom = onShowRandom,
                    onOpenPrompt = onOpenPrompt,
                    onGeneratePrompt = onGeneratePrompt,
                )
                HomeFeedModeLabel(homeMode)
            }
        }

        when {
            loading -> PromptSkeletonList(Modifier.weight(1f))
            error != null && items.isEmpty() -> ErrorState(
                error, onRetry, Modifier.fillMaxWidth().weight(1f)
            )
            items.isEmpty() -> Box(
                Modifier.fillMaxWidth().weight(1f).padding(bottom = 110.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(emptyText, color = MutedText, fontSize = 13.sp)
            }
            else -> {
                if (galleryMode && onGalleryModeToggle != null) {
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(2),
                        state = galleryState,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentPadding = PaddingValues(
                            start = 10.dp,
                            end = 10.dp,
                            top = 2.dp,
                            bottom = 96.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalItemSpacing = 8.dp,
                    ) {
                        staggeredItems(
                            items = items,
                            key = { it.id },
                        ) { item ->
                            val index = items.indexOf(item)
                            GalleryPromptCard(
                                item = item,
                                favorite = item.id in favoriteIds,
                                onFavorite = { onFavorite(item) },
                                onOpen = { onOpenPrompt(item) },
                                onGenerate = { onGeneratePrompt(item) },
                            )
                            if (index == (items.lastIndex - 5).coerceAtLeast(0)) {
                                LaunchedEffect(items.size) { onLoadMore() }
                            }
                        }
                        if (loadingMore) {
                            item(span = StaggeredGridItemSpan.FullLine) {
                                PromptSkeletonCard()
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentPadding = PaddingValues(
                            start = 14.dp,
                            end = 14.dp,
                            top = 4.dp,
                            bottom = 96.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                            PromptCard(
                                item = item,
                                favorite = item.id in favoriteIds,
                                onFavorite = { onFavorite(item) },
                                onOpen = { onOpenPrompt(item) },
                                onGenerate = { onGeneratePrompt(item) },
                            )
                            if (index == (items.lastIndex - 3).coerceAtLeast(0)) {
                                LaunchedEffect(items.size) { onLoadMore() }
                            }
                        }
                        if (loadingMore) item { PromptSkeletonCard() }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeContentTabs(
    selected: HomeContentTab,
    onSelected: (HomeContentTab) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xD90E0F13),
        border = BorderStroke(1.dp, Color(0xFF25272E)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            HomeContentTabButton(
                modifier = Modifier.weight(1f),
                title = "تصویری",
                selected = selected == HomeContentTab.VISUAL,
                icon = {
                    Icon(
                        Icons.Default.ImageSearch,
                        null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                onClick = { onSelected(HomeContentTab.VISUAL) },
            )
            HomeContentTabButton(
                modifier = Modifier.weight(1f),
                title = "ویدئو",
                selected = selected == HomeContentTab.VIDEO,
                icon = {
                    Icon(
                        Icons.Default.Videocam,
                        null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                onClick = { onSelected(HomeContentTab.VIDEO) },
            )
        }
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun HomeContentTabButton(
    modifier: Modifier,
    title: String,
    selected: Boolean,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) Color(0xFF2A173D) else Color.Transparent,
        contentColor = if (selected) Color(0xFFD6A8FF) else Color(0xFF9A9CA4),
        border = if (selected) {
            BorderStroke(1.dp, Color(0xFF70449A))
        } else {
            BorderStroke(1.dp, Color.Transparent)
        },
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon()
            Spacer(Modifier.width(7.dp))
            Text(
                title,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun LatestPromptsSection(
    latestItems: List<PromptDto>,
    loading: Boolean,
    homeMode: HomeFeedMode,
    onShowLatest: () -> Unit,
    onShowRandom: () -> Unit,
    onOpenPrompt: (PromptDto) -> Unit,
    onGeneratePrompt: (PromptDto) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = if (homeMode == HomeFeedMode.RANDOM) onShowLatest else onShowRandom,
            shape = RoundedCornerShape(50),
            color = Color(0xFF171125),
            contentColor = PurpleSoft,
            border = BorderStroke(1.dp, Color(0xFF432A64)),
        ) {
            Text(
                text = if (homeMode == HomeFeedMode.RANDOM) "نمایش بیشتر" else "نمایش تصادفی",
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                "آخرین پرامپت‌ها",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Right,
            )
            Text(
                "جدیدترین موارد منتشرشده در سایت",
                color = MutedText,
                fontSize = 10.sp,
                textAlign = TextAlign.Right,
            )
        }
    }

    LazyRow(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        reverseLayout = true,
    ) {
        if (loading && latestItems.isEmpty()) {
            items(4) {
                LatestPromptSkeleton()
            }
        } else {
            items(latestItems, key = { it.id }) { item ->
                LatestPromptCard(
                    item = item,
                    onOpen = { onOpenPrompt(item) },
                    onGenerate = { onGeneratePrompt(item) },
                )
            }
        }
    }
}

@Composable
private fun LatestPromptCard(
    item: PromptDto,
    onOpen: () -> Unit,
    onGenerate: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    var copied by remember(item.id) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1_100)
            copied = false
        }
    }

    Surface(
        onClick = onOpen,
        modifier = Modifier.width(132.dp).height(158.dp),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF101116),
        border = BorderStroke(1.dp, CardBorder),
    ) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().height(104.dp)) {
                AsyncImage(
                    model = item.image.url,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Surface(
                    onClick = {
                        copyPrompt(context, item.promptText)
                        copied = true
                    },
                    modifier = Modifier.align(Alignment.BottomStart).padding(7.dp),
                    shape = RoundedCornerShape(50),
                    color = Color(0xC915111F),
                    contentColor = PurpleSoft,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                            null,
                            Modifier.size(15.dp),
                        )
                        Text(
                            if (copied) "کپی شد" else "کپی",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (item.supportsImageGeneration() && onGenerate != null) {
                    Surface(
                        onClick = onGenerate,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(7.dp).size(34.dp),
                        shape = CircleShape,
                        color = Color(0xE56E35B5),
                        contentColor = Color.White,
                        border = BorderStroke(1.dp, Color(0xFF9A68D6)),
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.AutoAwesome, "ساخت تصویر", Modifier.size(17.dp))
                        }
                    }
                }
            }
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    item.title,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 9.dp),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Right,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun LatestPromptSkeleton() {
    val transition = rememberInfiniteTransition(label = "latest-prompt-skeleton")
    val progress by transition.animateFloat(
        initialValue = -260f,
        targetValue = 520f,
        animationSpec = infiniteRepeatable(
            tween(1_050, easing = LinearEasing),
            RepeatMode.Restart,
        ),
        label = "latest-prompt-skeleton-progress",
    )
    val brush = Brush.linearGradient(
        colors = listOf(Color(0xFF111216), Color(0xFF25272E), Color(0xFF111216)),
        start = Offset(progress - 180f, 0f),
        end = Offset(progress, 260f),
    )
    Box(
        Modifier.width(132.dp).height(158.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(brush)
    )
}

@Composable
private fun HomeFeedModeLabel(homeMode: HomeFeedMode) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                if (homeMode == HomeFeedMode.RANDOM) "پیشنهادهای تصادفی" else "همهٔ آخرین پرامپت‌ها",
                color = Color(0xFFE2E2E7),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Right,
            )
            Text(
                if (homeMode == HomeFeedMode.RANDOM) {
                    "با هر بار باز شدن اپ، ترکیب تازه‌ای می‌بینید"
                } else {
                    "مرتب‌شده از جدیدترین به قدیمی‌تر"
                },
                color = MutedText,
                fontSize = 10.sp,
                textAlign = TextAlign.Right,
            )
        }
    }
}

@Composable
private fun CategoryBar(
    categories: List<PromptCategory>,
    loading: Boolean,
    selectedCategory: String?,
    onSelected: (String?) -> Unit,
) {
    val visualRootSlug = categories.firstOrNull { category ->
        category.slug.equals("visual-prompts", ignoreCase = true) ||
            category.name.contains("پرامپت‌های تصویری", ignoreCase = true) ||
            category.name.contains("پرامپت های تصویری", ignoreCase = true)
    }?.slug
    val visibleCategories = categories.filterNot { it.slug == visualRootSlug }

    LazyRow(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        reverseLayout = true,
    ) {
        item(key = "all") {
            CategoryChip(
                text = "همه",
                selected = selectedCategory == null || selectedCategory == visualRootSlug,
                onClick = { onSelected(visualRootSlug) },
            )
        }
        items(visibleCategories, key = { it.id }) { category ->
            CategoryChip(
                text = category.name,
                selected = selectedCategory == category.slug,
                onClick = { onSelected(category.slug) },
            )
        }
        if (loading && categories.isEmpty()) {
            items(3) {
                Box(
                    Modifier.width(86.dp).height(39.dp)
                        .clip(RoundedCornerShape(17.dp))
                        .background(Color(0xFF17191D))
                )
            }
        }
    }
}

@Composable
private fun CategoryChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(17.dp),
        color = if (selected) Color(0xFF24172F) else Color(0xFF111317),
        contentColor = if (selected) PurpleSoft else Color(0xFFB0B1B7),
        border = BorderStroke(
            1.dp,
            if (selected) Color(0xFF9B54E8) else Color(0xFF303238),
        ),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 17.dp, vertical = 10.dp),
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoriesScreen(
    categories: List<PromptCategory>,
    categoriesLoading: Boolean,
    trendingItems: List<PromptDto>,
    trendingLoading: Boolean,
    trendingError: String?,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onCategoryClick: (String) -> Unit,
    onTrendingClick: () -> Unit,
    onPromptClick: (PromptDto) -> Unit,
    onInfoClick: () -> Unit,
) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        AppHeader(
            title = "دسته‌بندی پرامپت‌ها",
            subtitle = "موضوع موردنظرتان را سریع پیدا کنید",
            onSearchClick = null,
            onInfoClick = onInfoClick,
        )

        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "trending-title") {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            onClick = onTrendingClick,
                            shape = RoundedCornerShape(50),
                            color = Color(0xFF171125),
                            contentColor = PurpleSoft,
                            border = BorderStroke(1.dp, Color(0xFF432A64)),
                        ) {
                            Text(
                                "همه ترندها",
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Column(horizontalAlignment = Alignment.End) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "ترند روز",
                                    color = Color.White,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Right,
                                )
                                Spacer(Modifier.width(5.dp))
                                Icon(
                                    Icons.Default.LocalFireDepartment,
                                    null,
                                    modifier = Modifier.size(20.dp),
                                    tint = PurpleSoft,
                                )
                            }
                            Text(
                                "پرامپت‌هایی که این روزها بیشتر مورد توجه‌اند",
                                color = MutedText,
                                fontSize = 10.sp,
                                textAlign = TextAlign.Right,
                            )
                        }
                    }
                }

                item(key = "trending-row") {
                    when {
                        trendingLoading && trendingItems.isEmpty() -> {
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(horizontal = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                                reverseLayout = true,
                            ) {
                                items(4) { LatestPromptSkeleton() }
                            }
                        }
                        trendingItems.isNotEmpty() -> {
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(horizontal = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                                reverseLayout = true,
                            ) {
                                items(trendingItems, key = { it.id }) { item ->
                                    LatestPromptCard(item = item, onOpen = { onPromptClick(item) })
                                }
                            }
                        }
                        trendingError != null -> {
                            Surface(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xFF101116),
                                border = BorderStroke(1.dp, CardBorder),
                            ) {
                                Text(
                                    "ترند روز فعلاً دریافت نشد؛ صفحه را به پایین بکشید و دوباره تلاش کنید.",
                                    modifier = Modifier.padding(16.dp),
                                    color = MutedText,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Right,
                                )
                            }
                        }
                    }
                }

                item(key = "category-title") {
                    Column(
                        modifier = Modifier.fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 2.dp),
                        horizontalAlignment = Alignment.End,
                    ) {
                        Text(
                            "همه دسته‌بندی‌ها",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Right,
                        )
                        Text(
                            "برای دیدن پرامپت‌های هر موضوع روی آن بزنید",
                            color = MutedText,
                            fontSize = 10.sp,
                            textAlign = TextAlign.Right,
                        )
                    }
                }

                if (categoriesLoading && categories.isEmpty()) {
                    items(4, key = { "category-skeleton-$it" }) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CategorySkeletonCard(Modifier.weight(1f))
                            CategorySkeletonCard(Modifier.weight(1f))
                        }
                    }
                } else if (categories.isEmpty()) {
                    item(key = "category-empty") {
                        Text(
                            "دسته‌بندی‌ای برای نمایش دریافت نشد.",
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            color = MutedText,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    items(categories.chunked(2), key = { row -> row.joinToString("-") { it.id.toString() } }) { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            row.forEach { category ->
                                CategoryGridCard(
                                    category = category,
                                    onClick = { onCategoryClick(category.slug) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryGridCard(
    category: PromptCategory,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isTrending = category.slug == PromptViewModel.TRENDING_CATEGORY_SLUG ||
        category.name.contains("ترند", ignoreCase = true)
    val isVideo = category.name.contains("ویدئو", ignoreCase = true) ||
        category.name.contains("video", ignoreCase = true) ||
        category.slug.contains("video", ignoreCase = true)
    val accent = when {
        isTrending -> Color(0xFFB85CFF)
        isVideo -> Color(0xFF8C6CFF)
        else -> Color(0xFF8B8D95)
    }

    Surface(
        onClick = onClick,
        modifier = modifier.height(112.dp),
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF101116),
        border = BorderStroke(
            1.dp,
            if (isTrending || isVideo) Color(0xFF49305E) else Color(0xFF292B31),
        ),
    ) {
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.linearGradient(
                    listOf(
                        if (isTrending || isVideo) Color(0x332D173E) else Color(0x111F2025),
                        Color.Transparent,
                    )
                )
            )
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(14.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        modifier = Modifier.size(38.dp),
                        shape = RoundedCornerShape(13.dp),
                        color = if (isTrending || isVideo) Color(0xFF24162F) else Color(0xFF191A1F),
                        contentColor = accent,
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                when {
                                    isTrending -> Icons.Default.LocalFireDepartment
                                    isVideo -> Icons.Default.Videocam
                                    else -> Icons.Default.Category
                                },
                                null,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    if (category.count > 0) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFF17181D),
                        ) {
                            Text(
                                "${category.count.toPersianDigits()} پرامپت",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                color = MutedText,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
                Text(
                    category.name,
                    modifier = Modifier.fillMaxWidth(),
                    color = Color.White,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Right,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CategorySkeletonCard(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "category-skeleton")
    val progress by transition.animateFloat(
        initialValue = -220f,
        targetValue = 480f,
        animationSpec = infiniteRepeatable(
            tween(1_050, easing = LinearEasing),
            RepeatMode.Restart,
        ),
        label = "category-skeleton-progress",
    )
    val brush = Brush.linearGradient(
        colors = listOf(Color(0xFF111216), Color(0xFF25272E), Color(0xFF111216)),
        start = Offset(progress - 180f, 0f),
        end = Offset(progress, 220f),
    )
    Box(
        modifier.height(108.dp).clip(RoundedCornerShape(20.dp)).background(brush)
    )
}

@Composable
private fun AppHeader(
    title: String,
    subtitle: String,
    onSearchClick: (() -> Unit)?,
    onImageSearchClick: (() -> Unit)? = null,
    galleryMode: Boolean = false,
    onGalleryModeToggle: (() -> Unit)? = null,
    onBackClick: (() -> Unit)? = null,
    onInfoClick: (() -> Unit)? = null,
    onProfileClick: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 15.dp, end = 15.dp, top = 11.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBackClick != null) {
            HeaderCircleButton(
                onClick = onBackClick,
                contentDescription = "بازگشت",
            ) {
                Icon(Icons.Default.ArrowBack, null, Modifier.size(24.dp), tint = Color.White)
            }
            Spacer(Modifier.width(9.dp))
        }
        if (onInfoClick != null) {
            HeaderCircleButton(
                onClick = onInfoClick,
                contentDescription = "اطلاعات برنامه",
            ) {
                Icon(Icons.Default.Info, null, Modifier.size(22.dp), tint = Color.White)
            }
            Spacer(Modifier.width(9.dp))
        }
        if (onProfileClick != null) {
            val studio: AiImageViewModel = viewModel()
            val hasNewImage by studio.unread.collectAsStateWithLifecycle()
            Box {
                HeaderCircleButton(
                    onClick = onProfileClick,
                    contentDescription = if (hasNewImage) "تصویر جدید آماده است، تصاویر من" else "پروفایل و تصاویر ساخته‌شده",
                    accent = true,
                ) {
                    Icon(Icons.Default.Person, null, Modifier.size(22.dp), tint = PurpleSoft)
                }
                if (hasNewImage) Box(Modifier.align(Alignment.TopEnd).size(12.dp)
                    .background(Color(0xFF56F5AC), CircleShape))
            }
            Spacer(Modifier.width(9.dp))
        }
        if (onImageSearchClick != null) {
            HeaderCircleButton(
                onClick = onImageSearchClick,
                contentDescription = "جستجو با عکس",
                accent = true,
            ) {
                Icon(Icons.Default.ImageSearch, null, Modifier.size(22.dp), tint = PurpleSoft)
            }
            Spacer(Modifier.width(8.dp))
        }
        if (onSearchClick != null) {
            HeaderCircleButton(
                onClick = onSearchClick,
                contentDescription = "جست‌وجو",
            ) {
                Icon(Icons.Default.Search, null, Modifier.size(23.dp), tint = Color.White)
            }
            if (onGalleryModeToggle != null) {
                Spacer(Modifier.width(9.dp))
                HeaderCircleButton(
                    onClick = onGalleryModeToggle,
                    contentDescription = if (galleryMode) "نمای کارت‌ها" else "نمای گالری",
                ) {
                    Icon(
                        if (galleryMode) Icons.Default.ViewAgenda else Icons.Default.GridView,
                        null,
                        Modifier.size(24.dp),
                        tint = if (galleryMode) PurpleSoft else Color.White,
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                title,
                color = Color.White,
                fontSize = 22.sp,
                lineHeight = 29.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Right,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                subtitle,
                color = MutedText,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                textAlign = TextAlign.Right,
            )
        }
    }
}

@Composable
private fun HeaderCircleButton(
    onClick: () -> Unit,
    contentDescription: String,
    accent: Boolean = false,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(43.dp),
        shape = CircleShape,
        color = if (accent) Color(0xFF21152F) else Color(0xFF17191D),
        border = BorderStroke(
            1.dp,
            if (accent) Color(0xFF5A397B) else Color(0xFF24262B),
        ),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier.semantics {
                    this.contentDescription = contentDescription
                },
                contentAlignment = Alignment.Center,
            ) {
                content()
            }
        }
    }
}

@Composable
private fun SearchScreen(
    initialImageMode: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    items: List<PromptDto>,
    favoriteIds: Set<Long>,
    loading: Boolean,
    loadingMore: Boolean,
    error: String?,
    listState: LazyListState,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onFavorite: (PromptDto) -> Unit,
    onOpenPrompt: (PromptDto) -> Unit,
    onGeneratePrompt: (PromptDto) -> Unit,
    imageSearch: ImageSearchUiState,
    onSearchImage: (Uri) -> Unit,
    onClearImageSearch: () -> Unit,
    onRefreshImageSearchStatus: () -> Unit,
    onSearchImageWithAi: () -> Unit,
) {
    val context = LocalContext.current
    var imageMode by rememberSaveable(initialImageMode) { mutableStateOf(initialImageMode) }
    var showGeneratedPrompt by remember(imageSearch.previewUri) { mutableStateOf(false) }
    val imagePageScroll = rememberScrollState()

    LaunchedEffect(imageSearch.generatedPrompt) {
        if (imageSearch.generatedPrompt != null) showGeneratedPrompt = true
    }
    LaunchedEffect(showGeneratedPrompt, imageSearch.generatedPrompt) {
        if (showGeneratedPrompt && imageSearch.generatedPrompt != null) {
            delay(140)
            imagePageScroll.animateScrollTo(imagePageScroll.maxValue)
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onSearchImage(uri)
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        AppHeader(
            title = "جست‌وجوی پرامپت",
            subtitle = "پرامپت مناسب را با متن یا تصویر پیدا کنید",
            onSearchClick = null,
        )

        SearchModeSwitcher(
            imageMode = imageMode,
            onImageMode = { imageMode = true },
            onTextMode = { imageMode = false },
        )

        if (imageMode) {
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f)
                    .verticalScroll(imagePageScroll)
                    .padding(bottom = 96.dp),
            ) {
                ImageSearchPanel(
                    state = imageSearch,
                    onPickImage = { picker.launch("image/*") },
                    onClear = onClearImageSearch,
                    onRefreshStatus = onRefreshImageSearchStatus,
                )

                if (
                    imageSearch.previewUri != null &&
                    imageSearch.aiAvailable &&
                    (!imageSearch.backendAvailable || imageSearch.remaining > 0 || imageSearch.results.isNotEmpty())
                ) {
                    ImageSearchAiPanel(
                        state = imageSearch,
                        favoriteIds = favoriteIds,
                        showGeneratedPrompt = showGeneratedPrompt,
                        onRunAi = {
                            showGeneratedPrompt = false
                            onSearchImageWithAi()
                        },
                        onShowGeneratedPrompt = { showGeneratedPrompt = true },
                        onFavorite = onFavorite,
                        onOpenPrompt = onOpenPrompt,
                        onCopyPrompt = { copyPrompt(context, it) },
                    )
                }

                if (imageSearch.results.isNotEmpty()) {
                    Column(Modifier.fillMaxWidth().padding(top = 5.dp, bottom = 12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xFF171125),
                                contentColor = PurpleSoft,
                            ) {
                                Text(
                                    "${imageSearch.results.size.toPersianDigits()} نتیجه",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                "نتایج مشابه",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                            reverseLayout = true,
                        ) {
                            items(imageSearch.results, key = { it.id }) { result ->
                                ImageSearchResultCard(
                                    item = result.toPrompt(),
                                    similarity = result.similarityPercent,
                                    matchType = result.matchType,
                                    favorite = result.id in favoriteIds,
                                    onFavorite = { onFavorite(result.toPrompt()) },
                                    onOpen = { onOpenPrompt(result.toPrompt()) },
                                )
                            }
                        }
                    }
                } else if (imageSearch.previewUri == null && !imageSearch.searching) {
                    SearchEmptyHint(
                        iconText = "✦",
                        title = "یک عکس انتخاب کنید",
                        subtitle = "اگر تصویر در آرشیو PromptAll باشد، پرامپت مرتبط را پیدا می‌کنیم.",
                    )
                }
            }
        } else {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 12.dp),
                placeholder = { Text("مثلاً پرتره سینمایی...", color = Color(0xFF777980)) },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = PurpleSoft) },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Purple,
                    unfocusedBorderColor = CardBorder,
                    focusedContainerColor = Color(0xFF101116),
                    unfocusedContainerColor = Color(0xFF101116),
                ),
            )

            when {
                query.isBlank() -> Box(
                    Modifier.fillMaxWidth().weight(1f).padding(bottom = 96.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    SearchEmptyHint(
                        iconText = "⌕",
                        title = "چی می‌خواهید بسازید؟",
                        subtitle = "عنوان، سبک، موضوع یا بخشی از پرامپت را بنویسید.",
                    )
                }
                loading -> PromptSkeletonList(Modifier.weight(1f))
                error != null && items.isEmpty() -> ErrorState(
                    error, onRetry, Modifier.fillMaxWidth().weight(1f)
                )
                items.isEmpty() -> Box(
                    Modifier.fillMaxWidth().weight(1f).padding(bottom = 96.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    SearchEmptyHint(
                        iconText = "–",
                        title = "نتیجه‌ای پیدا نشد",
                        subtitle = "عبارت کوتاه‌تر یا کلمه دیگری را امتحان کنید.",
                    )
                }
                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "text-result-count") {
                        Text(
                            "${items.size.toPersianDigits()} نتیجه",
                            modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
                            color = MutedText,
                            fontSize = 10.sp,
                            textAlign = TextAlign.Right,
                        )
                    }
                    itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                        PromptCard(
                            item = item,
                            favorite = item.id in favoriteIds,
                            onFavorite = { onFavorite(item) },
                            onOpen = { onOpenPrompt(item) },
                            onGenerate = { onGeneratePrompt(item) },
                        )
                        if (index == (items.lastIndex - 3).coerceAtLeast(0)) {
                            LaunchedEffect(items.size) { onLoadMore() }
                        }
                    }
                    if (loadingMore) item { PromptSkeletonCard() }
                }
            }
        }
    }
}

@Composable
private fun SearchModeSwitcher(
    imageMode: Boolean,
    onImageMode: () -> Unit,
    onTextMode: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF101116),
        border = BorderStroke(1.dp, CardBorder),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SearchModeButton(
                modifier = Modifier.weight(1f),
                selected = !imageMode,
                title = "جستجو با متن",
                icon = { Icon(Icons.Default.Search, null, Modifier.size(18.dp)) },
                onClick = onTextMode,
            )
            SearchModeButton(
                modifier = Modifier.weight(1f),
                selected = imageMode,
                title = "جستجو با عکس",
                icon = { Icon(Icons.Default.ImageSearch, null, Modifier.size(18.dp)) },
                onClick = onImageMode,
            )
        }
    }
}

@Composable
private fun SearchModeButton(
    modifier: Modifier,
    selected: Boolean,
    title: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) Color(0xFF2A1840) else Color.Transparent,
        contentColor = if (selected) PurpleSoft else Color(0xFF9A9BA2),
        border = if (selected) BorderStroke(1.dp, Color(0xFF5C397E)) else null,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon()
            Spacer(Modifier.width(7.dp))
            Text(title, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SearchEmptyHint(iconText: String, title: String, subtitle: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 34.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            modifier = Modifier.size(48.dp),
            shape = CircleShape,
            color = Color(0xFF17131E),
            contentColor = PurpleSoft,
            border = BorderStroke(1.dp, Color(0xFF30233E)),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(iconText, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(11.dp))
        Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(
            subtitle,
            color = MutedText,
            fontSize = 10.sp,
            lineHeight = 16.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ImageSearchPanel(
    state: ImageSearchUiState,
    onPickImage: () -> Unit,
    onClear: () -> Unit,
    onRefreshStatus: () -> Unit,
) {
    val quotaExhausted = state.statusLoaded && state.backendAvailable && state.enabled && state.remaining <= 0
    val canSearch = !state.searching &&
        (!state.statusLoaded || !state.backendAvailable || state.enabled) &&
        (!state.backendAvailable || state.remaining > 0)

    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
        shape = RoundedCornerShape(24.dp),
        color = Color(0xF2111017),
        border = BorderStroke(1.dp, if (quotaExhausted) Color(0xFF5A4731) else Color(0xFF3A2851)),
    ) {
        Column(Modifier.fillMaxWidth().padding(15.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(13.dp),
            ) {
                Surface(
                    modifier = Modifier.size(82.dp),
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xFF17111F),
                    border = BorderStroke(1.dp, Color(0xFF4B2F68)),
                ) {
                    if (state.previewUri != null) {
                        Box(Modifier.fillMaxSize()) {
                            AsyncImage(
                                model = state.previewUri,
                                contentDescription = "تصویر انتخاب‌شده",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Surface(
                                onClick = onClear,
                                modifier = Modifier.align(Alignment.TopStart).padding(5.dp).size(27.dp),
                                shape = CircleShape,
                                color = Color(0xD9050608),
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Close, null, Modifier.size(18.dp), tint = Color.White)
                                }
                            }
                        }
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.ImageSearch, null, Modifier.size(36.dp), tint = PurpleSoft)
                        }
                    }
                }

                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(
                        "پرامپت این تصویر را پیدا کن",
                        modifier = Modifier.fillMaxWidth(),
                        color = Color.White,
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Right,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "عکس را انتخاب کنید؛ جستجوی عادی بدون هوش مصنوعی انجام می‌شود.",
                        modifier = Modifier.fillMaxWidth(),
                        color = MutedText,
                        fontSize = 10.sp,
                        lineHeight = 15.sp,
                        textAlign = TextAlign.Right,
                    )
                    Spacer(Modifier.height(9.dp))
                    Surface(
                        onClick = onPickImage,
                        enabled = canSearch,
                        shape = RoundedCornerShape(14.dp),
                        color = if (canSearch) Color(0xFF2A1640) else Color(0xFF18181D),
                        contentColor = if (canSearch) PurpleSoft else Color(0xFF6C6D73),
                        border = BorderStroke(1.dp, if (canSearch) Color(0xFF623A88) else CardBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Icon(Icons.Default.ImageSearch, null, Modifier.size(17.dp))
                            Text(
                                if (state.searching) "در حال جستجو..." else "انتخاب تصویر",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Surface(
                modifier = Modifier.fillMaxWidth()
                    .clickable(enabled = !state.searching, onClick = onRefreshStatus),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF0D0E12),
                border = BorderStroke(1.dp, Color(0xFF24262D)),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        when {
                            !state.statusLoaded -> "در حال بررسی سرویس..."
                            state.backendAvailable && state.enabled && !quotaExhausted ->
                                "${state.remaining.toPersianDigits()} از ${state.dailyLimit.toPersianDigits()} جستجو باقی مانده"
                            quotaExhausted -> "سهمیه امروز به پایان رسیده"
                            state.backendAvailable && !state.enabled -> "جستجو با تصویر فعلاً غیرفعال است"
                            else -> "وضعیت سرویس در دسترس نیست"
                        },
                        color = if (!quotaExhausted && state.backendAvailable && state.enabled) PurpleSoft else MutedText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "خصوصی و بدون ذخیره تصویر",
                        color = Color(0xFF777980),
                        fontSize = 9.sp,
                    )
                }
            }

            if (quotaExhausted) {
                Spacer(Modifier.height(10.dp))
                DailyQuotaNotice()
            } else if (state.error != null) {
                Spacer(Modifier.height(9.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF251316),
                    border = BorderStroke(1.dp, Color(0xFF5A2D34)),
                ) {
                    Text(
                        state.error,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        color = Color(0xFFFFA0AA),
                        fontSize = 10.sp,
                        lineHeight = 16.sp,
                        textAlign = TextAlign.Right,
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyQuotaNotice() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF211A12),
        border = BorderStroke(1.dp, Color(0xFF5A4731)),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalAlignment = Alignment.End,
        ) {
            Text(
                "سهمیه روزانه شما به پایان رسیده",
                modifier = Modifier.fillMaxWidth(),
                color = Color(0xFFFFD39A),
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Right,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                "برای اینکه این قابلیت را رایگان و پایدار در اختیار همه کاربران PromptAll قرار دهیم، تعداد جستجوهای روزانه محدود شده است. سهمیه شما فردا به‌صورت خودکار دوباره فعال می‌شود. ممنونیم که همراه ما هستید و شرایط را درک می‌کنید.",
                modifier = Modifier.fillMaxWidth(),
                color = Color(0xFFD4C6B3),
                fontSize = 10.sp,
                lineHeight = 17.sp,
                textAlign = TextAlign.Right,
            )
        }
    }
}

@Composable
private fun ImageSearchAiPanel(
    state: ImageSearchUiState,
    favoriteIds: Set<Long>,
    showGeneratedPrompt: Boolean,
    onRunAi: () -> Unit,
    onShowGeneratedPrompt: () -> Unit,
    onFavorite: (PromptDto) -> Unit,
    onOpenPrompt: (PromptDto) -> Unit,
    onCopyPrompt: (String) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp),
        shape = RoundedCornerShape(24.dp),
        color = Color(0xE6151120),
        border = BorderStroke(1.dp, Color(0xFF4E3272)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.End,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.AutoAwesome, null, Modifier.size(18.dp), tint = PurpleSoft)
                Spacer(Modifier.width(7.dp))
                Text(
                    "بررسی با هوش مصنوعی",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            Spacer(Modifier.height(5.dp))
            Text(
                when {
                    state.aiSearching -> "در حال تحلیل تصویر و بررسی نتایج با Gemini..."
                    state.aiResults.isNotEmpty() -> "نتایج زیر توسط هوش مصنوعی بررسی شده‌اند. اگر مناسب نیستند، پرامپت خود تصویر را بسازید."
                    state.generatedPrompt != null -> "هوش مصنوعی نتیجه مطمئنی در دیتابیس پیدا نکرد؛ پرامپت همین تصویر آماده است و در همین کارت قابل اسکرول است."
                    else -> state.aiRetryMessage.ifBlank { "اگر نتایج جستجوی معمولی دقیق نیست، با هوش مصنوعی دوباره بررسی کنید." }
                },
                modifier = Modifier.fillMaxWidth(),
                color = MutedText,
                fontSize = 10.sp,
                lineHeight = 16.sp,
                textAlign = TextAlign.Right,
            )
            Spacer(Modifier.height(10.dp))

            if (!state.aiSearching) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF261B12),
                    border = BorderStroke(1.dp, Color(0xFF6F542C)),
                ) {
                    Text(
                        "قبل از استفاده از جستجوی هوش مصنوعی، لطفاً فیلترشکن خود را روشن کنید.",
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        color = Color(0xFFFFD39A),
                        fontSize = 10.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Right,
                    )
                }
                Spacer(Modifier.height(9.dp))
            }

            if (state.aiSearching) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("ممکن است چند ثانیه طول بکشد", color = MutedText, fontSize = 10.sp)
                    Spacer(Modifier.width(10.dp))
                    CircularProgressIndicator(Modifier.size(22.dp), color = PurpleSoft, strokeWidth = 2.dp)
                }
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onRunAi),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF2A1640),
                    border = BorderStroke(1.dp, Color(0xFF6D4494)),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.AutoAwesome, null, Modifier.size(18.dp), tint = PurpleSoft)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            state.aiButtonLabel.ifBlank { "بررسی با هوش مصنوعی" },
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }

            if (state.aiVpnNote.isNotBlank()) {
                Spacer(Modifier.height(7.dp))
                Text(
                    "${state.aiVpnNote} درخواست Gemini مستقیماً از گوشی شما ارسال می‌شود.",
                    modifier = Modifier.fillMaxWidth(),
                    color = Color(0xFF9B91AD),
                    fontSize = 9.sp,
                    textAlign = TextAlign.Right,
                )
            }

            if (state.aiError != null) {
                Spacer(Modifier.height(9.dp))
                val quotaLikeError = state.aiError.contains("سهمیه") || state.aiError.contains("ظرفیت")
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = if (quotaLikeError) Color(0xFF211A12) else Color(0xFF241416),
                    border = BorderStroke(
                        1.dp,
                        if (quotaLikeError) Color(0xFF5A4731) else Color(0xFF5A2D34),
                    ),
                ) {
                    Text(
                        state.aiError,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        color = if (quotaLikeError) Color(0xFFFFD39A) else Color(0xFFFFA0AA),
                        fontSize = 10.sp,
                        lineHeight = 16.sp,
                        textAlign = TextAlign.Right,
                    )
                }
            }

            if (state.generatedPrompt != null) {
                Spacer(Modifier.height(11.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onShowGeneratedPrompt),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF15302A),
                    border = BorderStroke(1.dp, Color(0xFF2D6B5A)),
                ) {
                    Text(
                        if (showGeneratedPrompt) "پرامپت این تصویر آماده است" else "ساخت / نمایش پرامپت همین تصویر",
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        color = Color(0xFFB9F7DE),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            if (showGeneratedPrompt && state.generatedPrompt != null) {
                Spacer(Modifier.height(10.dp))
                GeneratedImagePromptCard(state.generatedPrompt, onCopyPrompt)
            }

            if (state.aiResults.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "نتایج تاییدشده هوش مصنوعی",
                    modifier = Modifier.fillMaxWidth(),
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Right,
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    reverseLayout = true,
                ) {
                    items(state.aiResults, key = { "ai-${it.id}" }) { result ->
                        ImageSearchResultCard(
                            item = result.toPrompt(),
                            similarity = result.similarityPercent,
                            matchType = "ai",
                            favorite = result.id in favoriteIds,
                            onFavorite = { onFavorite(result.toPrompt()) },
                            onOpen = { onOpenPrompt(result.toPrompt()) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GeneratedImagePromptCard(
    prompt: ImageSearchGeneratedPrompt,
    onCopyPrompt: (String) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF101A18),
        border = BorderStroke(1.dp, Color(0xFF285548)),
    ) {
        Column(Modifier.fillMaxWidth().padding(13.dp), horizontalAlignment = Alignment.End) {
            Text(
                "پرامپت این تصویر با هوش مصنوعی ساخته شد",
                color = Color(0xFFB9F7DE),
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            if (prompt.persian.isNotBlank()) {
                Spacer(Modifier.height(9.dp))
                Text(prompt.persian, modifier = Modifier.fillMaxWidth(), color = Color.White, fontSize = 11.sp, lineHeight = 18.sp, textAlign = TextAlign.Right)
                Spacer(Modifier.height(8.dp))
                Surface(
                    modifier = Modifier.clickable { onCopyPrompt(prompt.persian) },
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1D2C28),
                ) {
                    Text("کپی پرامپت فارسی", Modifier.padding(horizontal = 11.dp, vertical = 8.dp), color = Color(0xFFB9F7DE), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (prompt.english.isNotBlank()) {
                Spacer(Modifier.height(11.dp))
                Text(prompt.english, modifier = Modifier.fillMaxWidth(), color = Color(0xFFE5E7EB), fontSize = 11.sp, lineHeight = 18.sp, textAlign = TextAlign.Left)
                Spacer(Modifier.height(8.dp))
                Surface(
                    modifier = Modifier.clickable { onCopyPrompt(prompt.english) },
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1D2C28),
                ) {
                    Text("کپی پرامپت انگلیسی", Modifier.padding(horizontal = 11.dp, vertical = 8.dp), color = Color(0xFFB9F7DE), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ImageSearchResultCard(
    item: PromptDto,
    similarity: Int,
    matchType: String,
    favorite: Boolean,
    onFavorite: () -> Unit,
    onOpen: () -> Unit,
) {
    val label = when (matchType) {
        "same" -> "همان تصویر"
        "near" -> "بسیار نزدیک"
        "ai" -> "پیشنهاد هوش مصنوعی"
        else -> "مشابه"
    }
    Surface(
        onClick = onOpen,
        modifier = Modifier.width(154.dp),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF101116),
        border = BorderStroke(1.dp, CardBorder),
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(124.dp)) {
                AsyncImage(
                    model = item.image.url,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Surface(
                    modifier = Modifier.align(Alignment.TopEnd).padding(7.dp),
                    shape = RoundedCornerShape(50),
                    color = Color(0xDE0A0A0D),
                    border = BorderStroke(1.dp, Color(0xFF4E3467)),
                ) {
                    Text(
                        "$similarity%",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        color = PurpleSoft,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                Surface(
                    onClick = onFavorite,
                    modifier = Modifier.align(Alignment.TopStart).padding(7.dp).size(28.dp),
                    shape = CircleShape,
                    color = Color(0xD90A0A0D),
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            null,
                            Modifier.size(18.dp),
                            tint = if (favorite) Color(0xFFFF5872) else Color.White,
                        )
                    }
                }
            }
            Column(Modifier.padding(10.dp)) {
                Text(label, color = PurpleSoft, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    item.title,
                    modifier = Modifier.fillMaxWidth(),
                    color = Color.White,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Right,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun PromptDto.supportsImageGeneration(): Boolean {
    val haystack = "${title} ${categoryName.orEmpty()} ${categorySlug.orEmpty()}".lowercase()
    return !(haystack.contains("video") || haystack.contains("ویدئو") || haystack.contains("ویدیو"))
}

@Composable
private fun PromptCard(
    item: PromptDto,
    favorite: Boolean,
    onFavorite: () -> Unit,
    onOpen: () -> Unit,
    onGenerate: () -> Unit,
) {
    val context = LocalContext.current
    var copied by remember(item.id) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1_250)
            copied = false
        }
    }

    Surface(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().height(174.dp),
        shape = RoundedCornerShape(24.dp),
        color = Color(0xF20D0F13),
        border = BorderStroke(1.dp, Color(0xFF292B32)),
    ) {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(0.44f).fillMaxHeight()) {
                AsyncImage(
                    model = item.image.url,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    Modifier.fillMaxWidth().height(72.dp).align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xA9000000))))
                )
                Surface(
                    onClick = onFavorite,
                    modifier = Modifier.align(Alignment.TopStart).padding(9.dp).size(36.dp),
                    shape = CircleShape,
                    color = Color(0xD516171B),
                    contentColor = if (favorite) Color(0xFFFF5F78) else Color.White,
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = if (favorite) "حذف از علاقه‌مندی" else "افزودن به علاقه‌مندی",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(0.56f).fillMaxHeight()
                    .padding(start = 14.dp, end = 13.dp, top = 13.dp, bottom = 12.dp),
                horizontalAlignment = Alignment.End,
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF1D1429),
                    contentColor = PurpleSoft,
                ) {
                    Text(
                        "پرامپت آماده",
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    item.title,
                    modifier = Modifier.fillMaxWidth(),
                    color = Color(0xFFF7F5FA),
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Right,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    item.promptText,
                    modifier = Modifier.fillMaxWidth(),
                    color = Color(0xFF9D9EA6),
                    fontSize = 10.sp,
                    lineHeight = 15.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Left,
                )
                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Surface(
                        onClick = {
                            copyPrompt(context, item.promptText)
                            copied = true
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(13.dp),
                        color = if (copied) Color(0xFF18251D) else Color(0xFF17191F),
                        contentColor = if (copied) Color(0xFF91D9A1) else Color(0xFFC9C4D0),
                        border = BorderStroke(1.dp, if (copied) Color(0xFF31593A) else Color(0xFF33343B)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(if (copied) Icons.Default.Check else Icons.Default.ContentCopy, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(if (copied) "کپی شد" else "کپی", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (item.supportsImageGeneration()) {
                        Surface(
                            onClick = onGenerate,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(13.dp),
                            color = Color(0xFF6E35B5),
                            contentColor = Color.White,
                            border = BorderStroke(1.dp, Color(0xFF9563D3)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(Icons.Default.AutoAwesome, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("بساز", fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryPromptCard(
    item: PromptDto,
    favorite: Boolean,
    onFavorite: () -> Unit,
    onOpen: () -> Unit,
    onGenerate: () -> Unit,
) {
    val context = LocalContext.current
    var copied by remember(item.id) { mutableStateOf(false) }
    val imageRatio = remember(item.image.width, item.image.height) {
        if (item.image.width > 0 && item.image.height > 0) {
            (item.image.width.toFloat() / item.image.height.toFloat()).coerceIn(0.52f, 1.7f)
        } else {
            0.78f
        }
    }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1_250)
            copied = false
        }
    }

    Surface(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().aspectRatio(imageRatio),
        shape = RoundedCornerShape(19.dp),
        color = Color(0xFF111216),
        border = BorderStroke(1.dp, CardBorder),
    ) {
        Box(Modifier.fillMaxSize()) {
            AsyncImage(
                model = item.image.url,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                Modifier.fillMaxWidth().height(78.dp).align(Alignment.BottomCenter).background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0xC9000000))
                    )
                )
            )
            Box(
                Modifier.align(Alignment.TopStart).padding(8.dp).size(34.dp)
                    .clip(CircleShape)
                    .background(Color(0xA81A1B1F))
                    .clickable(
                        role = Role.Button,
                        onClickLabel = if (favorite) {
                            "حذف از علاقه‌مندی"
                        } else {
                            "افزودن به علاقه‌مندی"
                        },
                        onClick = onFavorite,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    null,
                    Modifier.size(19.dp),
                    tint = if (favorite) Color(0xFFFF5872) else Color.White,
                )
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(8.dp)
                    .fillMaxWidth(0.92f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    onClick = {
                        copyPrompt(context, item.promptText)
                        copied = true
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xE5161720),
                    contentColor = if (copied) Color(0xFF91D9A1) else Color.White,
                    border = BorderStroke(1.dp, Color(0xFF3A3B43)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(if (copied) Icons.Default.Check else Icons.Default.ContentCopy, null, Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (copied) "کپی شد" else "کپی", fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (item.supportsImageGeneration()) {
                    Surface(
                        onClick = onGenerate,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xED6D34B4),
                        contentColor = Color.White,
                        border = BorderStroke(1.dp, Color(0xFF9765D4)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(Icons.Default.AutoAwesome, null, Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("بساز", fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
    }
}

private data class AiDestination(
    val name: String,
    val subtitle: String,
    val packageName: String,
)

private val AiDestinations = listOf(
    AiDestination(
        name = "ChatGPT",
        subtitle = "ارسال مستقیم پرامپت به ChatGPT",
        packageName = "com.openai.chatgpt",
    ),
    AiDestination(
        name = "Gemini",
        subtitle = "ارسال مستقیم پرامپت به Gemini",
        packageName = "com.google.android.apps.bard",
    ),
    AiDestination(
        name = "Grok",
        subtitle = "ارسال مستقیم پرامپت به Grok",
        packageName = "ai.x.grok",
    ),
)

@Composable
private fun PromptDetailScreen(
    item: PromptDto,
    sourceCategory: String?,
    aiModelLabel: String?,
    categoryLabel: String?,
    categorySlug: String?,
    favorite: Boolean,
    similarItems: List<PromptDto>,
    similarLoading: Boolean,
    similarError: String?,
    onBack: () -> Unit,
    onFavorite: () -> Unit,
    onCategoryClick: (String) -> Unit,
    onRetrySimilar: () -> Unit,
    onSimilarClick: (PromptDto) -> Unit,
    onGenerate: (PromptDto) -> Unit,
) {
    val context = LocalContext.current
    var copied by remember(item.id) { mutableStateOf(false) }
    val isVideoPrompt = remember(item.id, sourceCategory) {
        val haystack = "${sourceCategory.orEmpty()} ${item.title}".lowercase()
        haystack.contains("video") || haystack.contains("ویدئو") || haystack.contains("ویدیو")
    }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1_300)
            copied = false
        }
    }

    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f).statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 60.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item(key = "hero-${item.id}") {
                Box(
                    modifier = Modifier.fillMaxWidth().height(410.dp),
                ) {
                    AsyncImage(
                        model = item.image.url,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0x66000000),
                                    Color.Transparent,
                                    Color(0x22000000),
                                    Color(0xF2050608),
                                )
                            )
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HeaderCircleButton(
                            onClick = onBack,
                            contentDescription = "بازگشت",
                        ) {
                            Icon(Icons.Default.ArrowBack, null, Modifier.size(23.dp), tint = Color.White)
                        }
                        Spacer(Modifier.weight(1f))
                        HeaderCircleButton(
                            onClick = { sharePrompt(context, item) },
                            contentDescription = "اشتراک‌گذاری پرامپت",
                        ) {
                            Icon(Icons.Default.Share, null, Modifier.size(21.dp), tint = Color.White)
                        }
                        Spacer(Modifier.width(9.dp))
                        HeaderCircleButton(
                            onClick = onFavorite,
                            contentDescription = if (favorite) "حذف از علاقه‌مندی" else "افزودن به علاقه‌مندی",
                        ) {
                            Icon(
                                if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                null,
                                Modifier.size(22.dp),
                                tint = if (favorite) Color(0xFFFF5872) else Color.White,
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                        horizontalAlignment = Alignment.End,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!aiModelLabel.isNullOrBlank()) {
                                DetailBadge(text = aiModelLabel)
                                if (!categoryLabel.isNullOrBlank() && !categorySlug.isNullOrBlank()) {
                                    Spacer(Modifier.width(7.dp))
                                    DetailBadge(
                                        text = categoryLabel.orEmpty(),
                                        iconCategory = true,
                                        onClick = { onCategoryClick(categorySlug.orEmpty()) },
                                    )
                                }
                            } else if (!categoryLabel.isNullOrBlank() && !categorySlug.isNullOrBlank()) {
                                DetailBadge(
                                    text = categoryLabel.orEmpty(),
                                    iconCategory = true,
                                    onClick = { onCategoryClick(categorySlug.orEmpty()) },
                                )
                            } else if (isVideoPrompt) {
                                DetailBadge(text = "پرامپت ویدئویی", iconVideo = true)
                            } else {
                                DetailBadge(text = "پرامپت")
                            }
                        }
                        Spacer(Modifier.height(9.dp))
                        Text(
                            item.title,
                            modifier = Modifier.fillMaxWidth(),
                            color = Color.White,
                            fontSize = 25.sp,
                            lineHeight = 33.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Right,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            item(key = "prompt-${item.id}") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    DetailSectionTitle(
                        title = "متن پرامپت",
                        subtitle = "متن‌های بلند داخل همین کادر اسکرول می‌شوند",
                    )
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0xE6101116),
                        border = BorderStroke(1.dp, CardBorder),
                    ) {
                        Column(Modifier.fillMaxWidth().padding(17.dp)) {
                            val promptScroll = rememberScrollState()
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 110.dp, max = 220.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFF0B0C10))
                                    .padding(13.dp)
                                    .verticalScroll(promptScroll),
                            ) {
                                Text(
                                    item.promptText,
                                    modifier = Modifier.fillMaxWidth(),
                                    color = Color(0xFFE3E3E7),
                                    fontSize = 13.sp,
                                    lineHeight = 21.sp,
                                    textAlign = TextAlign.Left,
                                )
                            }
                            if (promptScroll.maxValue > 0) {
                                Text(
                                    "برای دیدن ادامه متن داخل کادر بالا اسکرول کنید",
                                    modifier = Modifier.fillMaxWidth().padding(top = 7.dp),
                                    color = MutedText,
                                    fontSize = 8.5.sp,
                                    textAlign = TextAlign.Center,
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            Surface(
                                onClick = {
                                    copyPrompt(context, item.promptText)
                                    copied = true
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(17.dp),
                                color = if (copied) Color(0xFF202A23) else Color(0xFF241735),
                                contentColor = if (copied) Color(0xFF8DDB9D) else PurpleSoft,
                                border = BorderStroke(
                                    1.dp,
                                    if (copied) Color(0xFF3B6444) else Color(0xFF5A397B),
                                ),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                                        null,
                                        Modifier.size(20.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        if (copied) "پرامپت کپی شد" else "کپی پرامپت",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "ai-${item.id}") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 17.dp),
                ) {
                    Column(Modifier.padding(horizontal = 14.dp)) {
                        DetailSectionTitle(
                            title = "باز کردن در AI",
                            subtitle = "پرامپت به اپ انتخابی فرستاده می‌شود؛ بدون باز کردن مرورگر",
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        reverseLayout = true,
                    ) {
                        items(AiDestinations, key = { it.name }) { destination ->
                            AiDestinationCard(
                                destination = destination,
                                onClick = { openInAi(context, destination, item.promptText) },
                            )
                        }
                    }
                }
            }

            item(key = "similar-title-${item.id}") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 25.dp),
                ) {
                    DetailSectionTitle(
                        title = "پرامپت‌های مشابه",
                        subtitle = "چند پیشنهاد نزدیک به همین موضوع",
                    )
                }
            }

            item(key = "similar-${item.id}") {
                when {
                    similarLoading -> {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                            reverseLayout = true,
                        ) {
                            items(4) { LatestPromptSkeleton() }
                        }
                    }
                    similarItems.isNotEmpty() -> {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                            reverseLayout = true,
                        ) {
                            items(similarItems, key = { it.id }) { similar ->
                                SimilarPromptCard(
                                    item = similar,
                                    onClick = { onSimilarClick(similar) },
                                )
                            }
                        }
                    }
                    similarError != null -> {
                        Surface(
                            onClick = onRetrySimilar,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFF101116),
                            border = BorderStroke(1.dp, CardBorder),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    "پرامپت مشابه دریافت نشد",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text("برای تلاش دوباره لمس کنید", color = PurpleSoft, fontSize = 11.sp)
                            }
                        }
                    }
                    else -> {
                        Text(
                            "فعلاً پیشنهاد مشابهی پیدا نشد.",
                            modifier = Modifier.fillMaxWidth().padding(22.dp),
                            color = MutedText,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
        if (!isVideoPrompt && item.supportsImageGeneration()) {
            Surface(
                onClick = { onGenerate(item) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp),
                shape = RoundedCornerShape(21.dp),
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, Color(0xFFC9A7FF)),
            ) {
                Row(
                    Modifier.fillMaxWidth().background(Brush.horizontalGradient(
                        listOf(Color(0xFF6230CC), Color(0xFFA02487))
                    )).padding(horizontal = 12.dp, vertical = 15.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("با چهره خودت بساز", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.width(10.dp))
                    Icon(Icons.Default.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(23.dp))
                }
            }
        }
    }
}

@Composable
private fun DetailBadge(
    text: String,
    iconVideo: Boolean = false,
    iconCategory: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Surface(
        modifier = Modifier.then(
            if (onClick != null) {
                Modifier.clickable(role = Role.Button, onClick = onClick)
            } else {
                Modifier
            }
        ),
        shape = RoundedCornerShape(50),
        color = Color(0xD51A1326),
        contentColor = Color(0xFFD6A8FF),
        border = BorderStroke(1.dp, Color(0x775A397B)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                when {
                    iconVideo -> Icons.Default.Videocam
                    iconCategory -> Icons.Default.Category
                    else -> Icons.Default.AutoAwesome
                },
                null,
                Modifier.size(14.dp),
            )
            Text(text, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun DetailSectionTitle(
    title: String,
    subtitle: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier.size(38.dp),
            shape = CircleShape,
            color = Color(0xFF171125),
            border = BorderStroke(1.dp, Color(0xFF432A64)),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.AutoAwesome, null, Modifier.size(17.dp), tint = PurpleSoft)
            }
        }
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                title,
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Right,
            )
            Text(
                subtitle,
                color = MutedText,
                fontSize = 10.sp,
                lineHeight = 15.sp,
                textAlign = TextAlign.Right,
            )
        }
    }
}

@Composable
private fun AiDestinationCard(
    destination: AiDestination,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.width(152.dp).height(112.dp),
        shape = RoundedCornerShape(21.dp),
        color = Color(0xFF101116),
        border = BorderStroke(1.dp, CardBorder),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(13.dp),
            horizontalAlignment = Alignment.End,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Default.OpenInNew,
                    null,
                    Modifier.size(18.dp),
                    tint = Color(0xFF777980),
                )
                Spacer(Modifier.weight(1f))
                Surface(
                    modifier = Modifier.size(34.dp),
                    shape = CircleShape,
                    color = Color(0xFF21162F),
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.SmartToy, null, Modifier.size(18.dp), tint = PurpleSoft)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                destination.name,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Right,
            )
            Text(
                destination.subtitle,
                color = MutedText,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Right,
            )
        }
    }
}

@Composable
private fun SimilarPromptCard(
    item: PromptDto,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.width(148.dp).height(184.dp),
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF101116),
        border = BorderStroke(1.dp, CardBorder),
    ) {
        Column(Modifier.fillMaxSize()) {
            AsyncImage(
                model = item.image.url,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(128.dp),
            )
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Text(
                    item.title,
                    modifier = Modifier.fillMaxWidth(),
                    color = Color.White,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Right,
                )
            }
        }
    }
}

@Composable
private fun NewPromptsBanner(count: Int, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
        shape = RoundedCornerShape(50),
        color = Color(0xFF171125),
        contentColor = PurpleSoft,
        border = BorderStroke(1.dp, Color(0xFF432A64)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Default.Refresh, null, Modifier.size(16.dp))
            Spacer(Modifier.width(7.dp))
            Text(
                "${count.toPersianDigits()} پرامپت جدید؛ برای نمایش بزنید",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun PromptSkeletonList(modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        userScrollEnabled = false,
    ) {
        items(5) { PromptSkeletonCard() }
    }
}

@Composable
private fun PromptSkeletonCard() {
    val transition = rememberInfiniteTransition(label = "prompt-skeleton")
    val progress by transition.animateFloat(
        initialValue = -500f,
        targetValue = 1_000f,
        animationSpec = infiniteRepeatable(
            tween(1_150, easing = LinearEasing),
            RepeatMode.Restart,
        ),
        label = "prompt-skeleton-progress",
    )
    val brush = Brush.linearGradient(
        colors = listOf(Color(0xFF111216), Color(0xFF25272E), Color(0xFF111216)),
        start = Offset(progress - 260f, 0f),
        end = Offset(progress, 420f),
    )
    Box(
        Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(22.dp)).background(brush)
    )
}

@Composable
private fun FloatingBottomBar(
    tabs: List<Tab>,
    selected: Int,
    onSelected: (Int) -> Unit,
    onCenterClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth(0.86f)
            .widthIn(max = 395.dp)
            .navigationBarsPadding()
            .padding(bottom = 7.dp)
            .height(74.dp),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .align(Alignment.BottomCenter)
                .shadow(16.dp, RoundedCornerShape(24.dp)),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xF3121318),
            border = BorderStroke(1.dp, Color(0xFF2A2C33)),
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BottomTab(tabs[0], selected == 3) { onSelected(0) }
                BottomTab(tabs[1], selected == 2) { onSelected(1) }
                Spacer(Modifier.width(66.dp))
                BottomTab(tabs[2], selected == 1) { onSelected(2) }
                BottomTab(tabs[3], selected == 0) { onSelected(3) }
            }
        }

        Surface(
            onClick = onCenterClick,
            modifier = Modifier
                .size(64.dp)
                .align(Alignment.TopCenter)
                .shadow(22.dp, CircleShape),
            shape = CircleShape,
            color = Purple,
            contentColor = Color.White,
            border = BorderStroke(1.dp, Color(0xFFC48AFF)),
        ) {
            Box(
                Modifier.background(
                    Brush.linearGradient(
                        listOf(Color(0xFFBC66FF), Color(0xFF8A45EC))
                    )
                ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.Refresh,
                    "پیشنهادهای تازه",
                    Modifier.size(29.dp),
                )
            }
        }
    }
}

@Composable
private fun RowScope.BottomTab(tab: Tab, selected: Boolean, onClick: () -> Unit) {
    val color = if (selected) Color(0xFFD39EFF) else Color(0xFF8E9098)
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(17.dp))
            .clickable(role = Role.Tab, onClickLabel = tab.title, onClick = onClick),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(if (selected) Color(0xFF24172F) else Color.Transparent)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            tab.icon(Modifier.size(if (selected) 21.dp else 20.dp), color)
        }
        Spacer(Modifier.height(1.dp))
        Text(
            tab.title,
            color = color,
            fontSize = 8.5.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun ErrorState(message: String, retry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.padding(start = 32.dp, end = 32.dp, bottom = 110.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(message, textAlign = TextAlign.Center, color = Color(0xFFD5D6DB))
        Spacer(Modifier.height(16.dp))
        Button(onClick = retry) { Text("تلاش دوباره") }
    }
}

@Composable
private fun AboutScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        AppHeader(
            title = "اطلاعات برنامه",
            subtitle = "درباره PromptAll",
            onSearchClick = null,
            onBackClick = onBack,
        )
        Column(
            Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(12.dp))
            Surface(
                modifier = Modifier.size(82.dp),
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF111217),
                border = BorderStroke(1.dp, Color(0xFF432A64)),
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = "آیکون PromptAll",
                    modifier = Modifier.fillMaxSize().padding(4.dp),
                    contentScale = ContentScale.Fit,
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                "promptAll",
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Text("منبع پرامپت‌های آماده", color = MutedText)
            Spacer(Modifier.height(38.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF101116),
                border = BorderStroke(1.dp, CardBorder),
            ) {
                Column(Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
                    InfoRow("طراح", "سیدامید قدسی‌زاده")
                    InfoRow("نسخه اپلیکیشن", BuildConfig.VERSION_NAME)
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(value, color = Color.White, fontWeight = FontWeight.Bold)
        Text(label, color = MutedText)
    }
}

private fun copyPrompt(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("promptAll prompt", text))
}

private fun openInAi(
    context: Context,
    destination: AiDestination,
    promptText: String,
) {
    // Keep a clipboard copy as a safe fallback, but never redirect to a browser.
    copyPrompt(context, promptText)

    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, promptText)
        setPackage(destination.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    val packageManager = context.packageManager
    if (shareIntent.resolveActivity(packageManager) != null) {
        runCatching { context.startActivity(shareIntent) }
            .onFailure { launchAiAppOnly(context, destination) }
        return
    }

    launchAiAppOnly(context, destination)
}

private fun launchAiAppOnly(context: Context, destination: AiDestination) {
    val launchIntent = context.packageManager
        .getLaunchIntentForPackage(destination.packageName)
        ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

    if (launchIntent != null) {
        runCatching { context.startActivity(launchIntent) }
            .onFailure {
                Toast.makeText(
                    context,
                    "باز کردن ${destination.name} انجام نشد؛ پرامپت کپی شده است.",
                    Toast.LENGTH_SHORT,
                ).show()
            }
    } else {
        Toast.makeText(
            context,
            "${destination.name} روی دستگاه نصب نیست؛ پرامپت کپی شده است.",
            Toast.LENGTH_SHORT,
        ).show()
    }
}

private fun sharePrompt(context: Context, item: PromptDto) {
    val shareText = buildString {
        append(item.title)
        append("\n\n")
        append(item.promptText)
        append("\n\nPromptAll")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, item.title)
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    context.startActivity(Intent.createChooser(intent, "اشتراک‌گذاری پرامپت"))
}

private data class PromptCategoryHint(
    val name: String? = null,
    val slug: String? = null,
)

private fun PromptDto.resolvedCategoryHint(): PromptCategoryHint? {
    val directName = categoryName?.trim()?.takeIf { it.isNotEmpty() }
    val directSlug = categorySlug?.trim()?.takeIf { it.isNotEmpty() }
    if (directName != null || directSlug != null) {
        return PromptCategoryHint(name = directName, slug = directSlug)
    }

    val hints = buildList {
        fun collect(element: com.google.gson.JsonElement?) {
            if (element == null || element.isJsonNull) return
            when {
                element.isJsonPrimitive -> {
                    runCatching { element.asString }
                        .getOrNull()
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?.let { add(PromptCategoryHint(slug = it)) }
                }
                element.isJsonArray -> {
                    element.asJsonArray.forEach(::collect)
                }
                element.isJsonObject -> {
                    val obj = element.asJsonObject
                    val name = sequenceOf("name", "title", "label")
                        .mapNotNull { key ->
                            obj.get(key)
                                ?.takeIf { it.isJsonPrimitive }
                                ?.let { runCatching { it.asString }.getOrNull() }
                                ?.trim()
                                ?.takeIf { it.isNotEmpty() }
                        }
                        .firstOrNull()
                    val slug = sequenceOf("slug", "key", "value")
                        .mapNotNull { key ->
                            obj.get(key)
                                ?.takeIf { it.isJsonPrimitive }
                                ?.let { runCatching { it.asString }.getOrNull() }
                                ?.trim()
                                ?.takeIf { it.isNotEmpty() }
                        }
                        .firstOrNull()
                    if (name != null || slug != null) {
                        add(PromptCategoryHint(name = name, slug = slug))
                    } else {
                        obj.entrySet().forEach { (_, value) -> collect(value) }
                    }
                }
            }
        }

        collect(categoryRaw)
        collect(categoriesRaw)
    }

    return hints.lastOrNull { hint ->
        val slug = hint.slug.orEmpty()
        slug.isNotBlank() && !slug.equals("visual-prompts", ignoreCase = true)
    } ?: hints.lastOrNull()
}

private fun PromptDto.resolvedAiModelLabel(): String? {
    val candidates = mutableListOf<String>()
    aiModel?.trim()?.takeIf { it.isNotEmpty() }?.let(candidates::add)

    aiPrompt?.let { raw ->
        when {
            raw.isJsonPrimitive -> {
                runCatching { raw.asString }
                    .getOrNull()
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.let(candidates::add)
            }
            raw.isJsonArray -> {
                raw.asJsonArray.forEach { element ->
                    when {
                        element.isJsonPrimitive -> {
                            runCatching { element.asString }
                                .getOrNull()
                                ?.trim()
                                ?.takeIf { it.isNotEmpty() }
                                ?.let(candidates::add)
                        }
                        element.isJsonObject -> {
                            element.asJsonObject.entrySet().forEach { (key, value) ->
                                val enabled = value.isJsonPrimitive &&
                                    runCatching { value.asBoolean }.getOrDefault(false)
                                if (enabled) candidates.add(key)
                            }
                        }
                    }
                }
            }
            raw.isJsonObject -> {
                raw.asJsonObject.entrySet().forEach { (key, value) ->
                    val enabled = when {
                        value.isJsonPrimitive && value.asJsonPrimitive.isBoolean ->
                            runCatching { value.asBoolean }.getOrDefault(false)
                        value.isJsonPrimitive && value.asJsonPrimitive.isString ->
                            runCatching { value.asString }.getOrDefault("").isNotBlank()
                        else -> false
                    }
                    if (enabled) candidates.add(key)
                }
            }
        }
    }

    return candidates
        .flatMap { it.split(',', '|', ';') }
        .map { normalizeAiModelName(it) }
        .firstOrNull { it.isNotBlank() }
}

private fun normalizeAiModelName(raw: String): String {
    val cleaned = raw.trim()
    val key = cleaned.lowercase()
        .replace("_", "")
        .replace("-", "")
        .replace(" ", "")
    return when {
        "chatgpt" in key || key == "gpt" -> "ChatGPT"
        "gemini" in key -> "Gemini"
        "grok" in key || "grock" in key -> "Grok"
        "sora" in key -> "Sora"
        "midjourney" in key || "midjourney" in cleaned.lowercase() -> "Midjourney"
        "flux" in key -> "FLUX"
        "ideogram" in key -> "Ideogram"
        else -> cleaned
    }
}

private fun Favorite.toPrompt() = PromptDto(
    id = id,
    title = title,
    promptText = promptText,
    image = PromptImage(imageUrl, imageWidth, imageHeight),
)

private fun Int.toPersianDigits(): String = toString()
    .map { char -> if (char in '0'..'9') "۰۱۲۳۴۵۶۷۸۹"[char - '0'] else char }
    .joinToString("")
