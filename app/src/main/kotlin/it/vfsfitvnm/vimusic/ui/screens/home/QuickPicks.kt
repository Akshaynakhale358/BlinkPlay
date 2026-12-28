package it.vfsfitvnm.vimusic.ui.screens.home

import androidx.activity.compose.BackHandler

import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyRowItems
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.ui.draw.clip
import androidx.compose.ui.zIndex
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import it.vfsfitvnm.compose.persist.persist
import it.vfsfitvnm.innertube.Innertube
import it.vfsfitvnm.innertube.models.Context
import it.vfsfitvnm.innertube.models.bodies.SearchBody
import it.vfsfitvnm.innertube.models.bodies.BrowseBody
import it.vfsfitvnm.innertube.models.bodies.ContinuationBody
import it.vfsfitvnm.innertube.models.bodies.NextBody
import it.vfsfitvnm.innertube.models.NavigationEndpoint
import it.vfsfitvnm.innertube.requests.indiaChartSongs
import it.vfsfitvnm.innertube.requests.searchPage
import it.vfsfitvnm.innertube.requests.playlistPage
import it.vfsfitvnm.innertube.requests.relatedPage
import it.vfsfitvnm.innertube.requests.musicDiscovery
import it.vfsfitvnm.innertube.requests.MusicBrowseSection
import it.vfsfitvnm.innertube.requests.musicHomePage
import it.vfsfitvnm.innertube.requests.musicExplorePage
import it.vfsfitvnm.innertube.requests.browseSection
import it.vfsfitvnm.innertube.utils.from
import it.vfsfitvnm.vimusic.Database
import it.vfsfitvnm.vimusic.LocalPlayerAwareWindowInsets
import it.vfsfitvnm.vimusic.LocalPlayerServiceBinder
import it.vfsfitvnm.vimusic.R
import it.vfsfitvnm.vimusic.models.Song
import it.vfsfitvnm.vimusic.query
import it.vfsfitvnm.vimusic.ui.components.LocalMenuState
import it.vfsfitvnm.vimusic.ui.components.ShimmerHost
import it.vfsfitvnm.vimusic.ui.components.themed.Header
import it.vfsfitvnm.vimusic.ui.components.themed.NonQueuedMediaItemMenu
import it.vfsfitvnm.vimusic.ui.components.themed.TextPlaceholder
import it.vfsfitvnm.vimusic.ui.items.AlbumItemPlaceholder
import it.vfsfitvnm.vimusic.ui.items.ArtistItemPlaceholder
import it.vfsfitvnm.vimusic.ui.items.PlaylistItemPlaceholder
import it.vfsfitvnm.vimusic.ui.items.SongItem
import it.vfsfitvnm.vimusic.ui.items.SongItemPlaceholder
import it.vfsfitvnm.vimusic.ui.styling.Dimensions
import it.vfsfitvnm.vimusic.ui.styling.LocalAppearance
import it.vfsfitvnm.vimusic.ui.styling.px
import it.vfsfitvnm.vimusic.utils.asMediaItem
import it.vfsfitvnm.vimusic.utils.center
import it.vfsfitvnm.vimusic.utils.forcePlay
import it.vfsfitvnm.vimusic.utils.forcePlayFromBeginning
import it.vfsfitvnm.vimusic.utils.isLandscape
import it.vfsfitvnm.vimusic.utils.secondary
import it.vfsfitvnm.vimusic.utils.semiBold
import it.vfsfitvnm.vimusic.ui.screens.browse.personalizeSongLists
import it.vfsfitvnm.vimusic.ui.screens.browse.personalizeSongItems
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableIntStateOf


@ExperimentalFoundationApi
@ExperimentalAnimationApi
@Composable
fun QuickPicks(
    homeResetKey: Int = 0,
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    onPlaylistClick: (String) -> Unit,
    onSearchClick: () -> Unit,
) {
    val (colorPalette, typography) = LocalAppearance.current
    val binder = LocalPlayerServiceBinder.current
    val menuState = LocalMenuState.current
    val windowInsets = LocalPlayerAwareWindowInsets.current

    var refreshToken by remember { mutableIntStateOf(0) }
    var isRefreshing by remember { mutableStateOf(false) }
    var completedRefreshTasks by remember { mutableStateOf(emptySet<String>()) }
    fun markRefreshTaskComplete(task: String) {
        val completed = completedRefreshTasks + task
        completedRefreshTasks = completed
        if (completed.containsAll(setOf("long_listen", "songs"))) {
            isRefreshing = false
        }
    }

    var songsForYou by remember { mutableStateOf<List<Innertube.SongItem>>(emptyList()) }
    var isLoadingSongsForYou by remember { mutableStateOf(true) }
    var trendingSongs by remember { mutableStateOf<List<Innertube.SongItem>>(emptyList()) }
    var topSongs by remember { mutableStateOf<List<Innertube.SongItem>>(emptyList()) }
    var newReleases by remember { mutableStateOf<List<Innertube.SongItem>>(emptyList()) }
    var discoverySongs by remember { mutableStateOf<Map<String, List<Innertube.SongItem>>>(emptyMap()) }
    var calmCategorySongs by remember { mutableStateOf<Map<String, List<Innertube.SongItem>>>(emptyMap()) }
    var requestedCategoryCycles by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var completedCategoryCycles by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var longListenSongs by remember { mutableStateOf<List<Innertube.SongItem>>(emptyList()) }
    var isLoadingLongListen by remember { mutableStateOf(true) }
    var selectedDiscoveryCategory by remember { mutableStateOf<DiscoverySubcategory?>(null) }
    var isLoadingMoreDiscovery by remember { mutableStateOf(false) }
    var discoveryBatchIndex by remember { mutableIntStateOf(0) }
    var emptyDiscoveryBatches by remember { mutableIntStateOf(0) }
    var hasMoreDiscoveryResults by remember { mutableStateOf(true) }
    var selectedQuickPicksShelf by remember { mutableStateOf<String?>(null) }
    var pendingShelfLoad by remember { mutableStateOf<String?>(null) }
    var loadingShelfKeys by remember { mutableStateOf(setOf<String>()) }
    var shelfBatchIndexes by remember { mutableStateOf(emptyMap<String, Int>()) }
    var metrolistHomeSections by remember { mutableStateOf<List<MusicBrowseSection>>(emptyList()) }

    // MetroList-style lifecycle revalidation: retry an empty home once when
    // the app returns to foreground. Keep this effect after all shelf states
    // are declared so Compose captures valid state references.
    val lifecycleOwner = LocalLifecycleOwner.current
    val retryEmptyHomeOnStart by rememberUpdatedState {
        val hasPrimaryContent = songsForYou.isNotEmpty() ||
            trendingSongs.isNotEmpty() || topSongs.isNotEmpty() ||
            newReleases.isNotEmpty() || longListenSongs.isNotEmpty()
        if (!isLoadingSongsForYou && !isRefreshing && !hasPrimaryContent) {
            completedRefreshTasks = emptySet()
            isRefreshing = true
            refreshToken += 1
        }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) retryEmptyHomeOnStart()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var discoveryDailyToken by remember { mutableIntStateOf(0) }

    // Refresh only the three discovery bundles at Indian midnight so their songs
    // rotate daily without changing the other Quick Picks shelves.
    LaunchedEffect(Unit) {
        while (true) {
            val dayMillis = 86_400_000L
            val indiaOffsetMillis = 19_800_000L
            val indiaNow = System.currentTimeMillis() + indiaOffsetMillis
            delay(dayMillis - (indiaNow % dayMillis))
            discoveryDailyToken += 1
        }
    }

    // MetroList-style refresh invalidation: discard stale discovery batches and
    // request fresh data as each visible shelf re-enters composition. Keep the
    // already-rendered primary shelves visible while their replacements load.
    LaunchedEffect(refreshToken, discoveryDailyToken) {
        if (refreshToken > 0 || discoveryDailyToken > 0) {
            discoverySongs = emptyMap()
            calmCategorySongs = emptyMap()
            requestedCategoryCycles = emptyMap()
            completedCategoryCycles = emptyMap()
            discoveryBatchIndex = 0
            emptyDiscoveryBatches = 0
            hasMoreDiscoveryResults = true
            isLoadingMoreDiscovery = false
            pendingShelfLoad = null
            shelfBatchIndexes = emptyMap()
        }
    }

    // Load MetroList's live YouTube Music Home + Explore shelves. These titles and
    // destinations come from the upstream feed instead of a BlinkPlay-maintained list.
    // Keep the last good sections visible if one refresh fails.
    LaunchedEffect(refreshToken, discoveryDailyToken) {
        val freshSections = withContext(Dispatchers.IO) {
            runCatching {
                Innertube.musicDiscovery(
                    forceRefresh = refreshToken > 0 || discoveryDailyToken > 0
                )?.getOrNull()?.sections.orEmpty()
            }.getOrDefault(emptyList())
        }
        if (freshSections.isNotEmpty()) {
            metrolistHomeSections = freshSections
        }
    }

    // Long Listen refreshes on pull-to-refresh and automatically at Indian midnight.
    LaunchedEffect(refreshToken, discoveryDailyToken) {
        isLoadingLongListen = true
        var loadedLongListen = emptyList<Innertube.SongItem>()
        try {
            withContext(Dispatchers.IO) {
                for (batch in 0 until 3) {
                    val next = runCatching { fetchLongListenSongs(batch + refreshToken * 2) }.getOrDefault(emptyList())
                    loadedLongListen = (loadedLongListen + next).distinctSongsByIdentity()
                    if (loadedLongListen.size >= 5) break
                }
            }
            longListenSongs = loadedLongListen
        } finally {
            isLoadingLongListen = false
            markRefreshTaskComplete("long_listen")
        }
    }

    // Each top-level shelf paints independently from its own first search/chart
    // response. Related-song enrichment runs afterward without blocking first paint.
    // Network failures keep the last good data visible instead of cancelling the refresh.
    LaunchedEffect(refreshToken) {
        isLoadingSongsForYou = true
        try {
            coroutineScope {
                val forYouJob = launch {
                    try {
                        val firstPaint = withContext(Dispatchers.IO) {
                            fetchPersonalizedSongsForYouFirstPaint(refreshToken)
                        }
                        songsForYou = filterRegularSongDuration(firstPaint).distinctSongsByIdentity()

                        // Continue with the complete history/related/search pipeline after
                        // the first personalized candidates are already visible.
                        val recommendations = withContext(Dispatchers.IO) {
                            fetchPersonalizedSongsForYou(refreshToken)
                        }
                        var finalRecommendations = filterRegularSongDuration(recommendations).distinctSongsByIdentity()
                        if (finalRecommendations.size < 5) {
                            val fallback = fetchSearchAndRelatedBundle(
                                listOf("popular Hindi hit songs India", "popular Marathi hit songs", "popular Indian pop songs")
                            )
                            finalRecommendations = filterRegularSongDuration(
                                (finalRecommendations + fallback).distinctSongsByIdentity()
                            )
                        }
                        songsForYou = finalRecommendations
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // Keep the previously displayed shelf if the source is unavailable.
                    } finally {
                        isLoadingSongsForYou = false
                    }
                }
                val chartShelvesJob = launch {
                    try {
                        withContext(Dispatchers.IO) {
                            fetchIndiaDirectSongShelvesProgressive(refreshToken) { shelfKey, songs ->
                                withContext(Dispatchers.Main.immediate) {
                                    when (shelfKey) {
                                        "trending" -> trendingSongs = filterRegularSongDuration(songs)
                                        "top" -> topSongs = filterRegularSongDuration(songs)
                                        "new" -> newReleases = filterRegularSongDuration(songs)
                                    }
                                }
                            }
                        }
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // Any shelves already delivered remain visible; retry on next refresh.
                    }
                }
                forYouJob.join()
                chartShelvesJob.join()
            }
        } finally {
            markRefreshTaskComplete("songs")
        }
    }

    val songThumbnailSizeDp = Dimensions.thumbnails.song
    val songThumbnailSizePx = songThumbnailSizeDp.px
    val albumThumbnailSizeDp = 108.dp
    val albumThumbnailSizePx = albumThumbnailSizeDp.px
    val artistThumbnailSizeDp = 92.dp
    val artistThumbnailSizePx = artistThumbnailSizeDp.px
    val playlistThumbnailSizeDp = 108.dp
    val playlistThumbnailSizePx = playlistThumbnailSizeDp.px

    val scrollState = rememberScrollState()
    val showScrollToTop by remember { derivedStateOf { scrollState.value > 300 } }
    val scope = rememberCoroutineScope()

    fun requestCategoryLoad(category: DiscoverySubcategory, cycle: Int) {
        if (requestedCategoryCycles[category.key] == cycle) return
        requestedCategoryCycles = requestedCategoryCycles + (category.key to cycle)
        scope.launch {
            val loaded = runCatching {
                withContext(Dispatchers.IO) {
                    fetchQuickPickDiscoveryCategory(category, cycle)
                }
            }.getOrDefault(emptyList())
            completedCategoryCycles = completedCategoryCycles + (category.key to cycle)
            if (category.key.startsWith("calm_")) {
                calmCategorySongs = calmCategorySongs + (category.key to loaded)
            } else {
                discoverySongs = discoverySongs + (category.key to loaded)
            }
        }
    }


    // Built-in shelf detail pages keep loading batches as the vertical list is scrolled.
    LaunchedEffect(selectedQuickPicksShelf) {
        val shelfKey = selectedQuickPicksShelf ?: return@LaunchedEffect
        snapshotFlow {
            scrollState.value >= (scrollState.maxValue - 500).coerceAtLeast(0)
        }.distinctUntilChanged().collect { nearBottom ->
            if (nearBottom && selectedQuickPicksShelf == shelfKey && pendingShelfLoad == null && shelfKey !in loadingShelfKeys) {
                pendingShelfLoad = shelfKey
            }
        }
    }

    // Category detail pages also need continuous pagination, not a fixed first batch.
    // Keep this collector stable while the page is open so scroll events never cancel fetches.
    LaunchedEffect(selectedDiscoveryCategory) {
        val category = selectedDiscoveryCategory ?: return@LaunchedEffect
        discoveryBatchIndex = 0
        emptyDiscoveryBatches = 0
        hasMoreDiscoveryResults = true
        isLoadingMoreDiscovery = false

        snapshotFlow {
            scrollState.value >= (scrollState.maxValue - 500).coerceAtLeast(0)
        }.distinctUntilChanged().collect { nearBottom ->
            if (nearBottom) {
                while (
                    selectedDiscoveryCategory?.key == category.key &&
                    hasMoreDiscoveryResults &&
                    !isLoadingMoreDiscovery &&
                    scrollState.value >= (scrollState.maxValue - 500).coerceAtLeast(0)
                ) {
                    isLoadingMoreDiscovery = true
                    try {
                        val currentSongs = discoverySongs[category.key]
                            ?: calmCategorySongs[category.key].orEmpty()
                        val nextBatch = discoveryBatchIndex + 1
                        val moreSongs = withContext(Dispatchers.IO) {
                            runCatching {
                                fetchDiscoveryCategoryMore(category, currentSongs, nextBatch)
                            }.getOrDefault(emptyList())
                        }
                        val existingIdentities = currentSongs.map(::songDuplicateIdentity).toHashSet()
                        val uniqueMore = moreSongs.filter { songDuplicateIdentity(it) !in existingIdentities }
                            .distinctSongsByIdentity()
                        if (uniqueMore.isNotEmpty()) {
                            if (category.key.startsWith("calm_")) {
                                calmCategorySongs = calmCategorySongs +
                                    (category.key to (currentSongs + uniqueMore))
                            } else {
                                discoverySongs = discoverySongs +
                                    (category.key to (currentSongs + uniqueMore))
                            }
                            emptyDiscoveryBatches = 0
                        } else {
                            emptyDiscoveryBatches += 1
                            // This is an exhaustion guard, not a song-count cap.
                            // Different seed groups and rotated category searches are tried first.
                            if (emptyDiscoveryBatches >= 8) hasMoreDiscoveryResults = false
                        }
                        discoveryBatchIndex = nextBatch
                    } finally {
                        isLoadingMoreDiscovery = false
                    }
                }
            }
        }
    }

    // Fetch another batch when a non-card music shelf reaches its end.
    LaunchedEffect(pendingShelfLoad, shelfBatchIndexes) {
        val shelfKey = pendingShelfLoad ?: return@LaunchedEffect
        loadingShelfKeys = loadingShelfKeys + shelfKey
        var loadedAnotherBatch = false
        try {
            val current = when (shelfKey) {
                "for_you" -> songsForYou
                "trending" -> trendingSongs
                "top" -> topSongs
                "new" -> newReleases
                "long_listen" -> longListenSongs
                else -> emptyList()
            }
            val nextBatch = (shelfBatchIndexes[shelfKey] ?: 0) + 1
            val more = withContext(Dispatchers.IO) { fetchMoreQuickPicksShelf(shelfKey, current, nextBatch) }
            val existingIdentities = current.map(::songDuplicateIdentity).toHashSet()
            val unique = more.filter { songDuplicateIdentity(it) !in existingIdentities }
                .distinctSongsByIdentity()
            if (unique.isNotEmpty()) {
                when (shelfKey) {
                    "for_you" -> songsForYou = filterRegularSongDuration(songsForYou + unique)
                    "trending" -> trendingSongs = filterRegularSongDuration(trendingSongs + unique)
                    "top" -> topSongs = filterRegularSongDuration(topSongs + unique)
                    "new" -> newReleases = filterRegularSongDuration(newReleases + unique)
                    "long_listen" -> longListenSongs = longListenSongs + unique
                }
                shelfBatchIndexes = shelfBatchIndexes + (shelfKey to nextBatch)
                loadedAnotherBatch = true
            }
        } finally {
            loadingShelfKeys = loadingShelfKeys - shelfKey
            val stillNearBottom = scrollState.value >= (scrollState.maxValue - 500).coerceAtLeast(0)
            pendingShelfLoad = if (loadedAnotherBatch && selectedQuickPicksShelf == shelfKey && stillNearBottom) shelfKey else null
        }
    }

    var savedHomeScrollOffset by remember { mutableIntStateOf(0) }
    var restoreHomeScroll by remember { mutableStateOf(false) }

    // Re-selecting Quick Picks in the navigation rail always returns to its home.
    LaunchedEffect(homeResetKey) {
        if (homeResetKey > 0) {
            selectedQuickPicksShelf = null
            selectedDiscoveryCategory = null
            savedHomeScrollOffset = 0
            restoreHomeScroll = false
            scrollState.scrollTo(0)
        }
    }

    // Keep the opened category at the top, then restore the exact Home scroll
    // position when Back returns from that category.
    BackHandler(enabled = selectedDiscoveryCategory != null || selectedQuickPicksShelf != null) {
        if (selectedQuickPicksShelf != null) {
            selectedQuickPicksShelf = null
            restoreHomeScroll = true
        } else {
            restoreHomeScroll = true
            selectedDiscoveryCategory = null
        }
    }
    LaunchedEffect(selectedDiscoveryCategory, selectedQuickPicksShelf) {
        if (selectedDiscoveryCategory != null || selectedQuickPicksShelf != null) {
            scrollState.scrollTo(0)
        } else if (restoreHomeScroll) {
            scrollState.scrollTo(savedHomeScrollOffset)
            restoreHomeScroll = false
        }
    }


    val orderedDiscoveryCategoryKeys = remember {
        discoveryBundles().flatMap { it.categories }.map(DiscoverySubcategory::key)
    }
    val orderedCalmCategoryKeys = remember {
        calmMusicCategories().map(DiscoverySubcategory::key)
    }
    val uniqueQuickPicksSongs = remember(
        songsForYou, trendingSongs, topSongs, newReleases,
        discoverySongs, calmCategorySongs, longListenSongs,
        orderedDiscoveryCategoryKeys, orderedCalmCategoryKeys
    ) {
        makeQuickPicksSongsUnique(
            forYou = songsForYou,
            trending = trendingSongs,
            top = topSongs,
            newReleases = newReleases,
            discovery = discoverySongs,
            calm = calmCategorySongs,
            longListen = longListenSongs,
            discoveryOrder = orderedDiscoveryCategoryKeys,
            calmOrder = orderedCalmCategoryKeys
        )
    }

    // Keep MetroList's server-defined home/explore shelf order and titles.
    // Deduplicate across the whole Quick Picks page so the same track is not
    // repeated in multiple feed categories.
    val metrolistFeedShelves = remember(metrolistHomeSections, uniqueQuickPicksSongs) {
        val alreadyShown = (
            uniqueQuickPicksSongs.forYou +
                uniqueQuickPicksSongs.trending +
                uniqueQuickPicksSongs.top +
                uniqueQuickPicksSongs.newReleases +
                uniqueQuickPicksSongs.discovery.values.flatten() +
                uniqueQuickPicksSongs.calm.values.flatten() +
                uniqueQuickPicksSongs.longListen
            ).map(::songDuplicateIdentity).toMutableSet()
        metrolistHomeSections.mapNotNull { section ->
            val title = section.title.trim()
            if (title.isBlank()) return@mapNotNull null
            val songs = filterRegularSongDuration(
                section.items.filterIsInstance<Innertube.SongItem>()
            ).distinctSongsByIdentity().filter { alreadyShown.add(songDuplicateIdentity(it)) }
            if (songs.isEmpty()) null else section.title to songs
        }
    }

    val endPaddingValues = windowInsets.only(WindowInsetsSides.End).asPaddingValues()

    val sectionTextModifier = Modifier
        .padding(horizontal = 16.dp)
        .padding(top = 20.dp, bottom = 8.dp)
        .padding(endPaddingValues)

    @OptIn(ExperimentalMaterial3Api::class)
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            if (!isRefreshing) {
                completedRefreshTasks = emptySet()
                isRefreshing = true
                refreshToken += 1
                scope.launch { scrollState.animateScrollTo(0) }
            }
        },
        modifier = Modifier.fillMaxSize()
    ) {
    BoxWithConstraints {
        val quickPicksLazyGridItemWidthFactor = if (isLandscape && maxWidth * 0.475f >= 320.dp) {
            0.475f
        } else {
            0.9f
        }

        val itemInHorizontalGridWidth = maxWidth * quickPicksLazyGridItemWidthFactor

        Column(
            modifier = Modifier
                .background(colorPalette.background0)
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(top = 124.dp)
                .padding(
                    windowInsets
                        .only(WindowInsetsSides.Bottom)
                        .asPaddingValues()
                )
        ) {
            if (selectedDiscoveryCategory == null && selectedQuickPicksShelf == null) {
            QuickPicksSongShelf(
                title = "SONGS FOR YOU", // Keep this shelf title consistent with the other category headings.
                songs = uniqueQuickPicksSongs.forYou,
                onPlay = {
                    val items = uniqueQuickPicksSongs.forYou.take(15).map(Innertube.SongItem::asMediaItem)
                    if (items.isNotEmpty()) {
                        binder?.stopRadio()
                        binder?.player?.forcePlayFromBeginning(items)
                    }
                },
                onViewAll = {
                    savedHomeScrollOffset = scrollState.value
                    restoreHomeScroll = false
                    selectedQuickPicksShelf = "for_you"
                },
                thumbnailSizePx = songThumbnailSizePx,
                thumbnailSizeDp = songThumbnailSizeDp,
                itemWidth = itemInHorizontalGridWidth,
                endPaddingValues = endPaddingValues,
                verticalList = false,
                previewLimit = 15,
                onSongClick = { song ->
                    val mediaItem = song.asMediaItem
                    binder?.stopRadio()
                    binder?.player?.forcePlay(mediaItem)
                    binder?.setupRadio(NavigationEndpoint.Endpoint.Watch(videoId = mediaItem.mediaId))
                },
                onSongLongClick = { song ->
                    menuState.display {
                        NonQueuedMediaItemMenu(onDismiss = menuState::hide, mediaItem = song.asMediaItem)
                    }
                }
            )

            QuickPicksSongShelf(
                title = "TRENDING SONGS",
                songs = uniqueQuickPicksSongs.trending,
                onPlay = { val items = uniqueQuickPicksSongs.trending.take(15).map(Innertube.SongItem::asMediaItem); if (items.isNotEmpty()) { binder?.stopRadio(); binder?.player?.forcePlayFromBeginning(items) } },
                onViewAll = { savedHomeScrollOffset = scrollState.value; restoreHomeScroll = false; selectedQuickPicksShelf = "trending" },
                thumbnailSizePx = songThumbnailSizePx,
                thumbnailSizeDp = songThumbnailSizeDp,
                itemWidth = itemInHorizontalGridWidth,
                endPaddingValues = endPaddingValues,
                verticalList = false,
                previewLimit = 15,
                onSongClick = { song ->
                    val mediaItem = song.asMediaItem
                    binder?.stopRadio()
                    binder?.player?.forcePlay(mediaItem)
                    binder?.setupRadio(NavigationEndpoint.Endpoint.Watch(videoId = mediaItem.mediaId))
                },
                onSongLongClick = { song ->
                    menuState.display {
                        NonQueuedMediaItemMenu(onDismiss = menuState::hide, mediaItem = song.asMediaItem)
                    }
                }
            )

            QuickPicksSongShelf(
                title = "TOP SONGS",
                songs = uniqueQuickPicksSongs.top,
                onPlay = { val items = uniqueQuickPicksSongs.top.take(15).map(Innertube.SongItem::asMediaItem); if (items.isNotEmpty()) { binder?.stopRadio(); binder?.player?.forcePlayFromBeginning(items) } },
                onViewAll = { savedHomeScrollOffset = scrollState.value; restoreHomeScroll = false; selectedQuickPicksShelf = "top" },
                thumbnailSizePx = songThumbnailSizePx,
                thumbnailSizeDp = songThumbnailSizeDp,
                itemWidth = itemInHorizontalGridWidth,
                endPaddingValues = endPaddingValues,
                verticalList = false,
                previewLimit = 15,
                onSongClick = { song ->
                    val mediaItem = song.asMediaItem
                    binder?.stopRadio()
                    binder?.player?.forcePlay(mediaItem)
                    binder?.setupRadio(NavigationEndpoint.Endpoint.Watch(videoId = mediaItem.mediaId))
                },
                onSongLongClick = { song ->
                    menuState.display {
                        NonQueuedMediaItemMenu(onDismiss = menuState::hide, mediaItem = song.asMediaItem)
                    }
                }
            )

            QuickPicksSongShelf(
                title = "NEW RELEASES",
                songs = uniqueQuickPicksSongs.newReleases,
                onPlay = { val items = uniqueQuickPicksSongs.newReleases.take(15).map(Innertube.SongItem::asMediaItem); if (items.isNotEmpty()) { binder?.stopRadio(); binder?.player?.forcePlayFromBeginning(items) } },
                onViewAll = { savedHomeScrollOffset = scrollState.value; restoreHomeScroll = false; selectedQuickPicksShelf = "new" },
                thumbnailSizePx = songThumbnailSizePx,
                thumbnailSizeDp = songThumbnailSizeDp,
                itemWidth = itemInHorizontalGridWidth,
                endPaddingValues = endPaddingValues,
                verticalList = false,
                previewLimit = 15,
                onSongClick = { song ->
                    val mediaItem = song.asMediaItem
                    binder?.stopRadio()
                    binder?.player?.forcePlay(mediaItem)
                    binder?.setupRadio(NavigationEndpoint.Endpoint.Watch(videoId = mediaItem.mediaId))
                },
                onSongLongClick = { song ->
                    menuState.display {
                        NonQueuedMediaItemMenu(onDismiss = menuState::hide, mediaItem = song.asMediaItem)
                    }
                }
            )


            // MetroList's actual Home and Explore feed categories.
            // Render with BlinkPlay's existing five-row song shelf layout.
            metrolistFeedShelves.forEach { (sectionTitle, sectionSongs) ->
                QuickPicksSongShelf(
                    title = sectionTitle.uppercase(),
                    songs = sectionSongs,
                    thumbnailSizePx = songThumbnailSizePx,
                    thumbnailSizeDp = songThumbnailSizeDp,
                    itemWidth = itemInHorizontalGridWidth,
                    endPaddingValues = endPaddingValues,
                    verticalList = false,
                    previewLimit = 15,
                    onPlay = {
                        val items = sectionSongs.take(15).map(Innertube.SongItem::asMediaItem)
                        if (items.isNotEmpty()) {
                            binder?.stopRadio()
                            binder?.player?.forcePlayFromBeginning(items)
                        }
                    },
                    onSongClick = { song ->
                        val mediaItem = song.asMediaItem
                        binder?.stopRadio()
                        binder?.player?.forcePlay(mediaItem)
                        binder?.setupRadio(NavigationEndpoint.Endpoint.Watch(videoId = mediaItem.mediaId))
                    },
                    onSongLongClick = { song ->
                        menuState.display {
                            NonQueuedMediaItemMenu(onDismiss = menuState::hide, mediaItem = song.asMediaItem)
                        }
                    }
                )
            }

            discoveryBundles().forEach { bundle ->
                BasicText(
                    text = bundle.title.uppercase(),
                    style = typography.s.semiBold,
                    modifier = sectionTextModifier
                )
                LazyRow(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    lazyRowItems(items = bundle.categories, key = DiscoverySubcategory::key) { category ->
                        QuickPicksDiscoveryShelf(
                            category = category,
                            songs = uniqueQuickPicksSongs.discovery[category.key].orEmpty(),
                            refreshToken = refreshToken + discoveryDailyToken,

                            onLoadCategory = { requestCategoryLoad(category, refreshToken + discoveryDailyToken) },
                            isLoading = completedCategoryCycles[category.key] != refreshToken + discoveryDailyToken,
                            onRetryCategory = {
                                requestedCategoryCycles = requestedCategoryCycles - category.key
                                completedCategoryCycles = completedCategoryCycles - category.key
                                requestCategoryLoad(category, refreshToken + discoveryDailyToken)
                            },
                            onSongClick = { song ->
                                val mediaItem = song.asMediaItem
                                binder?.stopRadio()
                                binder?.player?.forcePlay(mediaItem)
                                binder?.setupRadio(NavigationEndpoint.Endpoint.Watch(videoId = mediaItem.mediaId))
                            },
                            onViewAll = { savedHomeScrollOffset = scrollState.value; restoreHomeScroll = false; selectedDiscoveryCategory = category },
                            onPlayBundle = {
                                val bundleMediaItems = (uniqueQuickPicksSongs.discovery[category.key] ?: uniqueQuickPicksSongs.calm[category.key]).orEmpty()
                                    .map(Innertube.SongItem::asMediaItem)
                                if (bundleMediaItems.isNotEmpty()) {
                                    binder?.stopRadio()
                                    binder?.player?.forcePlayFromBeginning(bundleMediaItems)
                                }
                            },
                            onSongLongClick = { song ->
                                menuState.display {
                                    NonQueuedMediaItemMenu(onDismiss = menuState::hide, mediaItem = song.asMediaItem)
                                }
                            }
                        )
                    }
                }
            }

            BasicText(
                text = "CALM",
                style = typography.s.semiBold,
                modifier = sectionTextModifier
            )
            LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                lazyRowItems(items = calmMusicCategories(), key = DiscoverySubcategory::key) { category ->
                    QuickPicksDiscoveryShelf(
                        category = category,
                        songs = uniqueQuickPicksSongs.calm[category.key].orEmpty(),
                        refreshToken = refreshToken + discoveryDailyToken,

                        onLoadCategory = { requestCategoryLoad(category, refreshToken + discoveryDailyToken) },
                            isLoading = completedCategoryCycles[category.key] != refreshToken + discoveryDailyToken,
                        onRetryCategory = {
                            requestedCategoryCycles = requestedCategoryCycles - category.key
                            completedCategoryCycles = completedCategoryCycles - category.key
                            requestCategoryLoad(category, refreshToken + discoveryDailyToken)
                        },
                        onSongClick = { song ->
                            val mediaItem = song.asMediaItem
                            binder?.stopRadio()
                            binder?.player?.forcePlay(mediaItem)
                            binder?.setupRadio(NavigationEndpoint.Endpoint.Watch(videoId = mediaItem.mediaId))
                        },
                        onViewAll = { savedHomeScrollOffset = scrollState.value; restoreHomeScroll = false; selectedDiscoveryCategory = category },
                        onPlayBundle = {
                            val mediaItems = uniqueQuickPicksSongs.calm[category.key].orEmpty()
                                .map(Innertube.SongItem::asMediaItem)
                            if (mediaItems.isNotEmpty()) {
                                binder?.stopRadio()
                                binder?.player?.forcePlayFromBeginning(mediaItems)
                            }
                        },
                        onSongLongClick = { song ->
                            menuState.display {
                                NonQueuedMediaItemMenu(onDismiss = menuState::hide, mediaItem = song.asMediaItem)
                            }
                        }
                    )
                }
            }


            QuickPicksSongShelf(
                title = "LONG LISTEN",
                songs = uniqueQuickPicksSongs.longListen,
                thumbnailSizePx = songThumbnailSizePx,
                thumbnailSizeDp = songThumbnailSizeDp,
                itemWidth = itemInHorizontalGridWidth,
                endPaddingValues = endPaddingValues,
                verticalList = false,
                previewLimit = 15,
                regularDurationOnly = false,
                onPlay = { val items = uniqueQuickPicksSongs.longListen.take(15).map(Innertube.SongItem::asMediaItem); if (items.isNotEmpty()) { binder?.stopRadio(); binder?.player?.forcePlayFromBeginning(items) } },
                onViewAll = { savedHomeScrollOffset = scrollState.value; restoreHomeScroll = false; selectedQuickPicksShelf = "long_listen" },
                onSongClick = { song ->
                    val mediaItem = song.asMediaItem
                    binder?.stopRadio()
                    binder?.player?.forcePlay(mediaItem)
                    binder?.setupRadio(NavigationEndpoint.Endpoint.Watch(videoId = mediaItem.mediaId))
                },
                onSongLongClick = { song ->
                    menuState.display { NonQueuedMediaItemMenu(onDismiss = menuState::hide, mediaItem = song.asMediaItem) }
                }
            )

            } else if (selectedQuickPicksShelf != null) {
                val shelfKey = selectedQuickPicksShelf!!
                val shelfTitle = when (shelfKey) {
                    "for_you" -> "Songs for You"
                    "trending" -> "Trending Songs"
                    "top" -> "Top Songs"
                    "new" -> "New Releases"
                    else -> "Long Listen"
                }
                val shelfSongs = when (shelfKey) {
                    "for_you" -> uniqueQuickPicksSongs.forYou
                    "trending" -> uniqueQuickPicksSongs.trending
                    "top" -> uniqueQuickPicksSongs.top
                    "new" -> uniqueQuickPicksSongs.newReleases
                    "long_listen" -> uniqueQuickPicksSongs.longListen
                    else -> uniqueQuickPicksSongs.longListen
                }
                QuickPicksSongShelf(
                    title = "All Songs",
                    songs = shelfSongs,
                    thumbnailSizePx = songThumbnailSizePx,
                    thumbnailSizeDp = songThumbnailSizeDp,
                    itemWidth = itemInHorizontalGridWidth,
                    endPaddingValues = endPaddingValues,
                    verticalList = true,
                    regularDurationOnly = shelfKey != "long_listen",
                    onSongClick = { song ->
                        val mediaItem = song.asMediaItem
                        binder?.stopRadio()
                        binder?.player?.forcePlay(mediaItem)
                        binder?.setupRadio(NavigationEndpoint.Endpoint.Watch(videoId = mediaItem.mediaId))
                    },
                    onSongLongClick = { song ->
                        menuState.display { NonQueuedMediaItemMenu(onDismiss = menuState::hide, mediaItem = song.asMediaItem) }
                    }
                )
                if (shelfKey in loadingShelfKeys || pendingShelfLoad == shelfKey) {
                    ShimmerHost { repeat(2) { SongItemPlaceholder(thumbnailSizeDp = songThumbnailSizeDp) } }
                }
            } else {
                val category = selectedDiscoveryCategory!!
                QuickPicksSongShelf(
                    title = "All Songs",
                    songs = uniqueQuickPicksSongs.discovery[category.key] ?: uniqueQuickPicksSongs.calm[category.key].orEmpty(),
                    thumbnailSizePx = songThumbnailSizePx,
                    thumbnailSizeDp = songThumbnailSizeDp,
                    itemWidth = itemInHorizontalGridWidth,
                    endPaddingValues = endPaddingValues,
                    verticalList = true,
                    onSongClick = { song ->
                        val mediaItem = song.asMediaItem
                        binder?.stopRadio()
                        binder?.player?.forcePlay(mediaItem)
                        binder?.setupRadio(NavigationEndpoint.Endpoint.Watch(videoId = mediaItem.mediaId))
                    },
                    onSongLongClick = { song ->
                        menuState.display {
                            NonQueuedMediaItemMenu(onDismiss = menuState::hide, mediaItem = song.asMediaItem)
                        }
                    }
                )
                if (isLoadingMoreDiscovery) {
                    ShimmerHost { repeat(2) { SongItemPlaceholder(thumbnailSizeDp = songThumbnailSizeDp) } }
                }
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                // Keep the fixed page header opaque so scrolling rows never show through it.
                .background(colorPalette.background0)
                .zIndex(1f)
        ) {
            Header(
                title = "Quick Picks",
                modifier = Modifier.padding(endPaddingValues),
                titleScale = 1.404f
            )
            val fixedSubheading = when {
                selectedQuickPicksShelf != null -> when (selectedQuickPicksShelf) {
                    "for_you" -> "Songs for You"
                    "trending" -> "Trending Songs"
                    "top" -> "Top Songs"
                    "new" -> "New Releases"
                    else -> "Long Listen"
                }
                selectedDiscoveryCategory != null -> selectedDiscoveryCategory!!.title.replaceFirstChar { it.uppercase() }
                else -> null
            }
            if (fixedSubheading != null) {
                BasicText(
                    text = fixedSubheading,
                    style = typography.m.semiBold.copy(fontSize = typography.s.fontSize, textAlign = TextAlign.End),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)
                )
                BasicText(
                    text = "All Songs",
                    style = typography.s.semiBold.copy(fontSize = typography.xxl.fontSize * 0.5616f, textAlign = TextAlign.End),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)
                )
            }
        }

        if (showScrollToTop) {
            BasicText(
                text = "↑",
                style = typography.s.semiBold.copy(color = Color.White),
                modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp)
                    .clip(RoundedCornerShape(50)).background(Color(0xFF343434))
                    .clickable { scope.launch { scrollState.animateScrollTo(0) } }
                    .padding(horizontal = 15.dp, vertical = 10.dp)
            )
        }
    }
    }
    }




@Composable
private fun QuickPicksSimpleSongRail(
    title: String,
    songs: List<Innertube.SongItem>,
    thumbnailSizePx: Int,
    thumbnailSizeDp: androidx.compose.ui.unit.Dp,
    onSongClick: (Innertube.SongItem) -> Unit,
    onSongLongClick: (Innertube.SongItem) -> Unit
) {
    val (_, typography) = LocalAppearance.current
    BasicText(text = title, style = typography.s.semiBold,
        modifier = Modifier.padding(horizontal = 16.dp).padding(top = 24.dp, bottom = 8.dp))
    if (songs.isEmpty()) {
        ShimmerHost { repeat(4) { SongItemPlaceholder(thumbnailSizeDp = thumbnailSizeDp) } }
    } else {
        LazyRow(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            lazyRowItems(items = songs.distinctSongsByIdentity(), key = Innertube.SongItem::key) { song ->
                SongItem(
                    song = song,
                    thumbnailSizePx = thumbnailSizePx,
                    thumbnailSizeDp = thumbnailSizeDp,
                    modifier = Modifier.width(260.dp).combinedClickable(
                        onClick = { onSongClick(song) },
                        onLongClick = { onSongLongClick(song) }
                    )
                )
            }
        }
    }
}

@Composable
private fun QuickPicksSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    onPlay: () -> Unit,
    onViewAll: () -> Unit
) {
    val (_, typography) = LocalAppearance.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween
    ) {
        BasicText(text = title, style = typography.s.semiBold.copy(color = Color.White), modifier = Modifier.weight(1f))
        Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(32.dp).clip(CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable(onClick = onPlay)
            ) {
                Image(
                    painter = painterResource(R.drawable.play),
                    contentDescription = "Play",
                    colorFilter = ColorFilter.tint(Color.White),
                    modifier = Modifier.size(15.dp)
                )
            }
            BasicText(text = "VIEW ALL", style = typography.s.semiBold.copy(fontSize = typography.s.fontSize * 0.8f),
                modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.14f))
                    .clickable(onClick = onViewAll).padding(horizontal = 9.dp, vertical = 7.dp))
        }
    }
}

@Composable
private fun QuickPicksSongShelf(
    title: String,
    songs: List<Innertube.SongItem>,
    thumbnailSizePx: Int,
    thumbnailSizeDp: androidx.compose.ui.unit.Dp,
    itemWidth: androidx.compose.ui.unit.Dp,
    endPaddingValues: androidx.compose.foundation.layout.PaddingValues,
    verticalList: Boolean,
    previewLimit: Int? = null,
    regularDurationOnly: Boolean = true,
    onLoadMore: (() -> Unit)? = null,
    onPlay: (() -> Unit)? = null,
    onViewAll: (() -> Unit)? = null,
    onSongClick: (Innertube.SongItem) -> Unit,
    onSongLongClick: (Innertube.SongItem) -> Unit
) {
    val (_, typography) = LocalAppearance.current
    val filteredSongs = if (regularDurationOnly) filterRegularSongDuration(songs) else songs.distinctSongsByIdentity()
    val displaySongs = previewLimit?.let(filteredSongs::take) ?: filteredSongs
    val shelfGridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    LaunchedEffect(shelfGridState, displaySongs.size) {
        snapshotFlow {
            val info = shelfGridState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            info.totalItemsCount > 0 && last >= info.totalItemsCount - 6
        }.distinctUntilChanged().collect { nearEnd ->
            if (nearEnd && displaySongs.isNotEmpty()) onLoadMore?.invoke()
        }
    }

    if (!verticalList) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 24.dp, bottom = 8.dp).padding(endPaddingValues),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween
        ) {
            BasicText(text = title, style = typography.s.semiBold.copy(color = Color.White), modifier = Modifier.weight(1f))
            if (onPlay != null || onViewAll != null) {
                Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    onPlay?.let { action ->
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(32.dp).clip(CircleShape)
                                .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable(onClick = action)
                        ) {
                            Image(
                                painter = painterResource(R.drawable.play),
                                contentDescription = "Play",
                                colorFilter = ColorFilter.tint(Color.White),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    onViewAll?.let { action ->
                        BasicText(text = "VIEW ALL", style = typography.s.semiBold.copy(fontSize = typography.s.fontSize * 0.8f),
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.14f))
                                .clickable(onClick = action).padding(horizontal = 9.dp, vertical = 7.dp))
                    }
                }
            }
        }
    }

    if (displaySongs.isEmpty()) {
        if (verticalList) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
            ) { repeat(5) { SongItemPlaceholder(thumbnailSizeDp = thumbnailSizeDp) } }
        } else {
            LazyHorizontalGrid(
                rows = GridCells.Fixed(5),
                contentPadding = endPaddingValues,
                modifier = Modifier.fillMaxWidth().height((thumbnailSizeDp + Dimensions.itemsVerticalPadding * 2) * 5)
            ) { items(5) { SongItemPlaceholder(thumbnailSizeDp = thumbnailSizeDp) } }
        }
    } else if (verticalList) {
        // Only the opened category detail page uses a vertical song list.
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
        ) {
            displaySongs.distinctSongsByIdentity().forEach { song ->
                SongItem(
                    song = song,
                    thumbnailSizePx = thumbnailSizePx,
                    thumbnailSizeDp = thumbnailSizeDp,
                    modifier = Modifier.fillMaxWidth().combinedClickable(
                        onLongClick = { onSongLongClick(song) },
                        onClick = { onSongClick(song) }
                    )
                )
            }
        }
    } else {
        // Keep the Home screen's original five-row horizontally scrolling shelves.
        LazyHorizontalGrid(
            state = shelfGridState,
            rows = GridCells.Fixed(5),
            contentPadding = endPaddingValues,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().height((thumbnailSizeDp + Dimensions.itemsVerticalPadding * 2) * 5)
        ) {
            items(items = displaySongs.distinctSongsByIdentity().take(if (verticalList) Int.MAX_VALUE else 15), key = Innertube.SongItem::key) { song ->
                SongItem(
                    song = song,
                    thumbnailSizePx = thumbnailSizePx,
                    thumbnailSizeDp = thumbnailSizeDp,
                    modifier = Modifier.width(itemWidth).combinedClickable(
                        onLongClick = { onSongLongClick(song) },
                        onClick = { onSongClick(song) }
                    )
                )
            }
        }
    }
}

private data class DiscoverySubcategory(
    val key: String,
    val parentTitle: String,
    val title: String,
    val kind: String,
    val query: String
)

private data class DiscoveryBundle(
    val title: String,
    val categories: List<DiscoverySubcategory>
)

/** Fixed Calm card order. Daily rotation applies to songs inside each card, not cards. */
private fun calmMusicCategories(): List<DiscoverySubcategory> = listOf(
    DiscoverySubcategory("calm_alpha", "Calm", "Alpha Music", "calm", "alpha waves music 8hz relaxing focus"),
    DiscoverySubcategory("calm_beta", "Calm", "Beta Music", "calm", "beta waves music focus concentration"),
    DiscoverySubcategory("calm_gamma", "Calm", "Gamma Music", "calm", "gamma waves music meditation focus"),
    DiscoverySubcategory("calm_meditation", "Calm", "Meditation Music", "calm", "meditation music peaceful instrumental")
)

private suspend fun fetchCalmMusicCategories(refreshCycle: Int): Map<String, List<Innertube.SongItem>> = coroutineScope {
    calmMusicCategories().map { category ->
        async {
            val categorySongs = fetchCategorySongsWithMinimum(category, discoverySearchQueries(category), minimum = 3)
            category.key to rotateDiscoverySongsDaily(personalizeAndDiversify(prioritizeHindiSongs(categorySongs, category.key)))
        }
    }.awaitAll().toMap()
}

private fun discoveryBundles(): List<DiscoveryBundle> {
    val day = ((System.currentTimeMillis() + 19_800_000L) / 86_400_000L).toInt()
    fun rotate(items: List<DiscoverySubcategory>): List<DiscoverySubcategory> {
        val offset = day % items.size
        return (items.drop(offset) + items.take(offset)).take(5)
    }

    val mix = listOf(
        DiscoverySubcategory("mix_taste", "Mix for You", "For Your Taste", "personal", ""),
        DiscoverySubcategory("mix_hindi", "Mix for You", "Hindi Mix", "mix", "personalized Hindi hit songs India"),
        DiscoverySubcategory("mix_marathi", "Mix for You", "Marathi Mix", "mix", "popular Marathi songs"),
        DiscoverySubcategory("mix_punjabi", "Mix for You", "Punjabi Mix", "mix", "popular Punjabi songs"),
        DiscoverySubcategory("mix_regional", "Mix for You", "Regional Mix", "mix", "popular Tamil Telugu Kannada Malayalam songs"),
        DiscoverySubcategory("mix_romantic", "Mix for You", "Romantic Mix", "mix", "romantic Hindi Marathi songs"),
        DiscoverySubcategory("mix_chill", "Mix for You", "Chill Mix", "mix", "chill relaxing Indian songs")
    )
    val trending = listOf(
        DiscoverySubcategory("trend_india", "Trending Community", "Trending India", "trending", "trending songs India"),
        DiscoverySubcategory("trend_hindi", "Trending Community", "Hindi Viral", "trending", "viral trending Hindi songs"),
        DiscoverySubcategory("trend_marathi", "Trending Community", "Marathi Viral", "trending", "viral trending Marathi songs"),
        DiscoverySubcategory("trend_reels", "Trending Community", "Reels Hits", "trending", "Instagram reels trending songs India"),
        DiscoverySubcategory("trend_pop", "Trending Community", "Pop Trending", "trending", "trending Indian pop songs"),
        DiscoverySubcategory("trend_regional", "Trending Community", "Regional Trending", "trending", "trending Tamil Telugu Punjabi songs"),
        DiscoverySubcategory("trend_new", "Trending Community", "Fresh Trending", "trending", "latest trending new songs India")
    )
    val together = listOf(
        DiscoverySubcategory("together_party", "Listen Together", "Party Mix", "together", "party songs friends India"),
        DiscoverySubcategory("together_duet", "Listen Together", "Duet & Sing Along", "together", "popular duet sing along songs Hindi Marathi"),
        DiscoverySubcategory("together_romance", "Listen Together", "Romantic Duets", "together", "romantic duet songs India"),
        DiscoverySubcategory("together_chill", "Listen Together", "Chill Together", "together", "chill songs to listen with friends"),
        DiscoverySubcategory("together_classics", "Listen Together", "Evergreen Together", "together", "evergreen group sing along songs India"),
        DiscoverySubcategory("together_dance", "Listen Together", "Dance Together", "together", "dance party songs Hindi Punjabi"),
        DiscoverySubcategory("together_friends", "Listen Together", "Friends' Favorites", "together", "popular friendship songs India")
    )
    return listOf(
        DiscoveryBundle("Mix for You", rotate(mix)),
        DiscoveryBundle("Trending Community", rotate(trending)),
        DiscoveryBundle("Listen Together", rotate(together))
    )
}


@Composable
private fun QuickPicksDiscoveryShelf(
    category: DiscoverySubcategory,
    songs: List<Innertube.SongItem>,
    refreshToken: Int,
    onLoadCategory: () -> Unit,
    isLoading: Boolean,
    onRetryCategory: () -> Unit,
    onSongClick: (Innertube.SongItem) -> Unit,
    onViewAll: () -> Unit,
    onPlayBundle: () -> Unit,
    onSongLongClick: (Innertube.SongItem) -> Unit
) {
    val (_, typography) = LocalAppearance.current
    LaunchedEffect(category.key, refreshToken) { onLoadCategory() }
    val displaySongs = filterRegularSongDuration(songs)
    val artworkSong = displaySongs.getOrNull(if (displaySongs.isEmpty()) 0 else Math.floorMod(category.title.hashCode() + refreshToken + displaySongs.size / 2, displaySongs.size))

    Column(modifier = Modifier.width(276.dp)) {
        BasicText(
            text = category.title.uppercase(),
            style = typography.s.semiBold,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
        Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Color(0xFF29231B))
            .padding(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(128.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF40372C))
                .clickable { artworkSong?.let(onSongClick) }
        ) {
            AsyncImage(
                model = artworkSong?.thumbnail?.size(320),
                contentDescription = category.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.48f))
                    .padding(14.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Bottom
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .size(38.dp)
                        .clip(CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                        .background(Color.White.copy(alpha = 0.2f))
                        .clickable(onClick = onPlayBundle)
                ) {
                    Image(
                        painter = painterResource(R.drawable.play),
                        contentDescription = "Play bundle",
                        colorFilter = ColorFilter.tint(Color.White),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        if (displaySongs.isEmpty()) {
            if (isLoading) {
                ShimmerHost { repeat(3) { SongItemPlaceholder(thumbnailSizeDp = 64.dp) } }
            } else {
                BasicText(
                    text = "No songs found. Tap to retry.",
                    style = typography.xs.secondary,
                    modifier = Modifier.clickable(onClick = onRetryCategory).padding(vertical = 12.dp)
                )
            }
        } else {
            displaySongs.take(3).forEach { song ->
                SongItem(
                    song = song,
                    thumbnailSizePx = 64.dp.px,
                    thumbnailSizeDp = 64.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = { onSongClick(song) },
                            onLongClick = { onSongLongClick(song) }
                        )
                )
            }
        }

        BasicText(
            text = "VIEW ALL  ›",
            style = typography.s.semiBold.copy(fontSize = typography.s.fontSize * 0.8f),
            modifier = Modifier
                .align(Alignment.End)
                .padding(top = 8.dp, end = 4.dp, bottom = 2.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.14f))
                .clickable(onClick = onViewAll)
                .padding(horizontal = 14.dp, vertical = 9.dp)
        )
        }
    }
}

/**
 * Standard music shelves/cards: strictly under 10 minutes.
 * Tracks from 10:00 through 15:00 are intentionally excluded from both
 * standard shelves and Long Listen.
 */
private fun filterRegularSongDuration(
    songs: List<Innertube.SongItem>
): List<Innertube.SongItem> = songs
    .distinctSongsByIdentity()
    .filter { duration ->
        val seconds = duration.durationText.toDurationSeconds()
        seconds in 1 until (10 * 60)
    }

private fun String?.toDurationSeconds(): Int {
    if (this.isNullOrBlank()) return 0
    val parts = trim().split(":")
    if (parts.size !in 2..3 || parts.any { it.isBlank() || it.toIntOrNull() == null }) return 0
    val values = parts.map { it.toInt() }
    if (values.drop(1).any { it !in 0..59 } || values.first() < 0) return 0
    return values.fold(0) { total, part -> total * 60 + part }
}

private suspend fun fetchTopTenSongs(): List<Innertube.SongItem> {
    val chartQuery =
        "chart_params_type=WEEK&perspective=CHART&flags=viral_video_chart&selected_chart=TRACKS&chart_params_id=weekly:0:0:IN"
    val chartSongs = Innertube.indiaChartSongs(chartQuery, "trackTypes", 0, "trackViews")
        .distinctSongsByIdentity()
        .sortedByDescending { it.durationText.toDurationSeconds() }

    // Rotate ten long tracks each day in India time; the source remains the India Top Songs chart.
    val indiaDay = (System.currentTimeMillis() + 19_800_000L) / 86_400_000L
    if (chartSongs.isEmpty()) return emptyList()
    val offset = ((indiaDay * 10L) % chartSongs.size).toInt()
    val dailyOrder = chartSongs.drop(offset) + chartSongs.take(offset)
    return dailyOrder
}

private suspend fun fetchIndiaDirectSongShelvesProgressive(
    refreshCycle: Int,
    onShelfLoaded: suspend (String, List<Innertube.SongItem>) -> Unit
) = coroutineScope {
    val chartQuery =
        "chart_params_type=WEEK&perspective=CHART&flags=viral_video_chart&selected_chart=TRACKS&chart_params_id=weekly:0:0:IN"
    val trendingQueries = cycleCategoryQueries(
        listOf("India trending viral songs this week Hindi Marathi", "latest trending Indian hit songs chart", "viral Hindi Marathi songs India this week", "trending Indian music videos songs"),
        refreshCycle, 1
    )
    val topQueries = cycleCategoryQueries(
        listOf("India top chart songs Hindi Marathi", "most popular Indian songs chart", "top Hindi Bollywood songs India chart", "India top Punjabi Tamil Telugu songs"),
        refreshCycle, 2
    )
    val releaseQueries = cycleCategoryQueries(
        listOf("latest new release songs India 2026 Hindi Marathi", "new Bollywood songs official release this week", "latest Punjabi Tamil Telugu Kannada Malayalam songs", "new Hindi Marathi music releases official audio", "fresh Indian songs released recently"),
        refreshCycle, 2
    )

    suspend fun loadShelf(
        key: String,
        category: DiscoverySubcategory,
        queries: List<String>,
        chart: suspend () -> List<Innertube.SongItem>
    ) {
        val chartSongs = chart()
        val searchSongs = fetchSearchOnlyBundle(queries)
        val firstPage = (chartSongs + searchSongs).distinctSongsByIdentity()
        val firstFiltered = filterDiscoverySongs(category, firstPage)
        onShelfLoaded(
            key,
            prioritizeHindiSongs(personalizeAndDiversify(firstFiltered), category.key)
        )

        val related = searchSongs.take(10).map { seed ->
            async(Dispatchers.IO) {
                runCatching {
                    Innertube.relatedPage(
                        NextBody(context = IndiaExploreContext, videoId = seed.key)
                    )?.getOrNull()?.songs.orEmpty()
                }.getOrDefault(emptyList())
            }
        }.awaitAll().flatten()
        val complete = (firstPage + related).distinctSongsByIdentity()
        val ensured = fetchCategorySongsWithMinimum(category, queries, minimum = 5)
        val filtered = filterRegularSongDuration(
            filterDiscoverySongs(category, (complete + ensured).distinctSongsByIdentity())
        )
        onShelfLoaded(
            key,
            prioritizeHindiSongs(personalizeAndDiversify(filtered), category.key)
        )
    }

    awaitAll(
        async {
            loadShelf(
                "trending",
                DiscoverySubcategory("trend_india", "Trending", "Trending India", "trending", ""),
                trendingQueries
            ) { Innertube.indiaChartSongs(chartQuery, "videos", 1, "videoViews") }
        },
        async {
            loadShelf(
                "top",
                DiscoverySubcategory("top_india", "Top Songs", "Top Songs", "top", ""),
                topQueries
            ) { Innertube.indiaChartSongs(chartQuery, "trackTypes", 0, "trackViews") }
        },
        async {
            loadShelf(
                "new",
                DiscoverySubcategory("trend_new", "New Releases", "New Releases", "trending", ""),
                releaseQueries
            ) { emptyList() }
        }
    )
}


private suspend fun fetchLongListenSongs(batchIndex: Int = 0): List<Innertube.SongItem> = coroutineScope {
    // Long Listen uses long-form video search, not the regular Song Search shelf.
    // Four independent queries per batch prevent one sparse query limiting results.
    val queries = listOf(
        "30 minute extended music full performance",
        "45 minute live music concert full performance",
        "one hour instrumental music long play",
        "extended rock electronic jazz live session",
        "one hour Indian classical instrumental performance",
        "long live acoustic music performance",
        "60 minute ambient music full mix",
        "long form jazz live session full performance",
        "30 minutes Bollywood unplugged live songs",
        "45 minute Indian music concert",
        "one hour relaxing instrumental music",
        "long form world music live session"
    )
    val batchSize = 4
    val start = Math.floorMod(batchIndex * batchSize, queries.size)
    val batchQueries = (0 until batchSize).map { queries[(start + it) % queries.size] }
    val context = Context.DefaultWeb.copy(client = Context.DefaultWeb.client.copy(hl = "hi", gl = "IN"))
    val videoResults = batchQueries.map { query ->
        async(Dispatchers.IO) {
            runCatching {
                Innertube.searchPage(
                    body = SearchBody(context = context, query = query, params = Innertube.SearchFilter.Video.value),
                    fromMusicShelfRendererContent = { content ->
                        Innertube.VideoItem.from(content)?.let { video ->
                            Innertube.SongItem(
                                info = video.info,
                                authors = video.authors,
                                album = null,
                                durationText = video.durationText,
                                thumbnail = video.thumbnail
                            )
                        }
                    }
                )?.getOrNull()?.items.orEmpty()
            }.getOrDefault(emptyList())
        }
    }.awaitAll().flatten().distinctSongsByIdentity()

    val longVideos = videoResults.filter { it.durationText.toDurationSeconds() > 30 * 60 }
    val relevant = filterDiscoverySongs(
        DiscoverySubcategory("long_listen", "Long Listen", "Long Listen", "long", ""),
        longVideos
    )
    rotateDiscoverySongsDaily(personalizeAndDiversify(relevant))
}


private data class QuickPicksUniqueSongs(
    val forYou: List<Innertube.SongItem>,
    val trending: List<Innertube.SongItem>,
    val top: List<Innertube.SongItem>,
    val newReleases: List<Innertube.SongItem>,
    val discovery: Map<String, List<Innertube.SongItem>>,
    val calm: Map<String, List<Innertube.SongItem>>,
    val longListen: List<Innertube.SongItem>
)

/**
 * A song belongs to the first Quick Picks category in this fixed priority order only.
 * The same rule is applied to preview shelves, View All pages and newly loaded batches.
 */
private fun makeQuickPicksSongsUnique(
    forYou: List<Innertube.SongItem>,
    trending: List<Innertube.SongItem>,
    top: List<Innertube.SongItem>,
    newReleases: List<Innertube.SongItem>,
    discovery: Map<String, List<Innertube.SongItem>>,
    calm: Map<String, List<Innertube.SongItem>>,
    longListen: List<Innertube.SongItem>,
    discoveryOrder: List<String>,
    calmOrder: List<String>
): QuickPicksUniqueSongs {
    val claimedSongIdentities = mutableSetOf<String>()
    fun takeUnclaimed(songs: List<Innertube.SongItem>): List<Innertube.SongItem> =
        songs.distinctSongsByIdentity().filter { claimedSongIdentities.add(songDuplicateIdentity(it)) }

    val uniqueForYou = takeUnclaimed(forYou)
    val uniqueTrending = takeUnclaimed(trending)
    val uniqueTop = takeUnclaimed(top)
    val uniqueNewReleases = takeUnclaimed(newReleases)
    val uniqueDiscovery = discoveryOrder.mapNotNull { key ->
        discovery[key]?.let { key to takeUnclaimed(it) }
    }.toMap()
    val uniqueCalm = calmOrder.mapNotNull { key ->
        calm[key]?.let { key to takeUnclaimed(it) }
    }.toMap()
    val uniqueLongListen = takeUnclaimed(longListen)

    return QuickPicksUniqueSongs(
        forYou = uniqueForYou,
        trending = uniqueTrending,
        top = uniqueTop,
        newReleases = uniqueNewReleases,
        discovery = uniqueDiscovery,
        calm = uniqueCalm,
        longListen = uniqueLongListen
    )
}

private suspend fun fetchMoreQuickPicksShelf(
    shelfKey: String,
    currentSongs: List<Innertube.SongItem>,
    batchIndex: Int
): List<Innertube.SongItem> {
    if (shelfKey == "long_listen") return fetchLongListenSongs(batchIndex)
    if (shelfKey == "for_you") {
        val seeds = currentSongs.takeLast(10)
        val related = coroutineScope {
            seeds.map { seed ->
                async {
                    runCatching {
                        Innertube.relatedPage(NextBody(context = IndiaExploreContext, videoId = seed.key))
                            ?.getOrNull()?.songs.orEmpty()
                    }.getOrDefault(emptyList())
                }
            }.awaitAll().flatten()
        }
        val searches = seeds.take(5).map { seed ->
            listOf(seed.info?.name.orEmpty(), seed.authors?.firstOrNull()?.name.orEmpty(), "similar songs")
                .filter { it.isNotBlank() }.joinToString(" ")
        }.filter { it.isNotBlank() }
        val searched = searches.map { fetchSongsByCategoryWithFallback(it) }.flatten()
        // Rotate broader Indian music searches across batches so a small initial
        // recommendation set can grow beyond its first related-song page.
        val expansionQueries = listOf(
            "popular Hindi Bollywood hit songs India",
            "latest Hindi songs India official audio",
            "popular Marathi hit songs India",
            "trending Punjabi songs India",
            "Indian indie pop hit songs",
            "evergreen Hindi film songs",
            "latest Indian music releases",
            "popular Hindi romantic songs",
            "Marathi film songs popular",
            "Indian pop songs chart hits",
            "popular Bollywood dance songs",
            "Hindi acoustic hit songs"
        )
        val expansionStart = Math.floorMod((batchIndex - 1) * 3, expansionQueries.size)
        val expansion = fetchSearchAndRelatedBundle(
            (0 until 3).map { expansionQueries[(expansionStart + it) % expansionQueries.size] }
        )
        return personalizeAndDiversify((related + searched + expansion).distinctSongsByIdentity())
    }
    val queries = when (shelfKey) {
        "trending" -> listOf(
            "India trending viral songs this week Hindi",
            "latest trending Indian hit songs chart",
            "viral Hindi Marathi songs India",
            "trending Indian music videos songs"
        )
        "top" -> listOf(
            "India top chart songs Hindi Marathi",
            "most popular Indian songs all time chart",
            "top Hindi Bollywood songs India chart",
            "India top Punjabi Tamil Telugu songs"
        )
        "new" -> listOf(
            "new Hindi Marathi song releases this week",
            "latest Indian music releases new songs",
            "new Bollywood songs official release",
            "new Punjabi and regional Indian songs"
        )
        else -> emptyList()
    }
    if (queries.isEmpty()) return emptyList()
    val query = queries[Math.floorMod(batchIndex - 1, queries.size)]
    val category = when (shelfKey) {
        "trending" -> DiscoverySubcategory("trend_india", "Trending", "Trending India", "trending", query)
        "new" -> DiscoverySubcategory("trend_new", "New Releases", "New Releases", "trending", query)
        else -> DiscoverySubcategory("top_india", "Top Songs", "Top Songs", "top", query)
    }
    val candidates = fetchSearchAndRelatedBundle(listOf(query))
    // The query itself is category-targeted. Avoid a second title-keyword gate:
    // legitimate songs often omit words such as "trending", "top" or "new".
    val relevant = filterDiscoverySongs(category, candidates)
    return personalizeAndDiversify(prioritizeHindiSongs(relevant, category.key))
}

private suspend fun fetchCategorySongsWithMinimum(
    category: DiscoverySubcategory,
    queries: List<String>,
    minimum: Int
): List<Innertube.SongItem> = coroutineScope {
    val candidates = fetchSearchOnlyBundle(queries).toMutableList()
    fun validSongs(): List<Innertube.SongItem> =
        filterRegularSongDuration(filterDiscoverySongs(category, candidates))
    var valid = validSongs()
    if (valid.size < minimum && candidates.isNotEmpty()) {
        val related = candidates.take(3).map { seed ->
            async(Dispatchers.IO) {
                runCatching {
                    Innertube.relatedPage(
                        NextBody(context = IndiaExploreContext, videoId = seed.key)
                    )?.getOrNull()?.songs.orEmpty()
                }.getOrDefault(emptyList())
            }
        }.awaitAll().flatten()
        candidates += related
        valid = validSongs()
    }
    if (valid.size < minimum) {
        val extraQueries = when (category.key) {
            "calm_alpha" -> listOf("alpha waves ambient instrumental focus music", "8hz alpha waves relaxing music")
            "calm_beta" -> listOf("beta waves concentration ambient instrumental", "beta frequency focus music")
            "calm_gamma" -> listOf("gamma waves ambient instrumental focus music", "gamma frequency meditation music")
            "calm_meditation" -> listOf("peaceful meditation instrumental ambient music", "mindfulness meditation background music")
            else -> queries.flatMap { listOf("$it official audio", "$it full song") }.distinct()
        }
        for (query in extraQueries) {
            candidates += fetchSongsByCategoryWithFallback(query)
            valid = validSongs()
            if (valid.size >= minimum) break
        }
    }
    valid.distinctSongsByIdentity()
}

private suspend fun fetchQuickPickDiscoveryCategory(
    category: DiscoverySubcategory,
    refreshCycle: Int
): List<Innertube.SongItem> {
    val categorySongs = when {
        category.kind == "personal" -> {
            var personal = filterRegularSongDuration(
                filterDiscoverySongs(category, fetchPersonalizedSongsForYou(refreshCycle))
            )
            if (personal.size < 3) {
                val fallback = fetchSearchAndRelatedBundle(
                    listOf("popular Indian hit songs", "popular Hindi Marathi songs", "popular Indian pop music")
                )
                personal = filterRegularSongDuration(
                    filterDiscoverySongs(category, (personal + fallback).distinctSongsByIdentity())
                )
            }
            personal
        }
        else -> fetchCategorySongsWithMinimum(
            category,
            discoverySearchQueries(category),
            minimum = 3
        )
    }
    return rotateDiscoverySongsDaily(
        personalizeAndDiversify(prioritizeHindiSongs(categorySongs, category.key))
    )
}

private suspend fun fetchQuickPickDiscoveryCategories(
    refreshCycle: Int,
    onCategoryLoaded: suspend (String, List<Innertube.SongItem>) -> Unit
): Map<String, List<Innertube.SongItem>> = coroutineScope {
    discoveryBundles().flatMap { it.categories }.map { category ->
        async {
            val isPersonal = category.kind == "personal"
            val queries = if (isPersonal) emptyList() else discoverySearchQueries(category)
            val categorySongs = if (isPersonal) {
                var personal = filterRegularSongDuration(fetchPersonalizedSongsForYou(refreshCycle))
                if (personal.size < 3) {
                    val fallback = fetchSearchAndRelatedBundle(
                        listOf("popular Indian hit songs", "popular Hindi Marathi songs", "popular Indian pop music")
                    )
                    personal = filterRegularSongDuration((personal + fallback).distinctSongsByIdentity())
                }
                personal
            } else {
                fetchCategorySongsWithMinimum(category, queries, minimum = 3)
            }
            val finalSongs = rotateDiscoverySongsDaily(
                personalizeAndDiversify(prioritizeHindiSongs(categorySongs, category.key))
            )
            if (finalSongs.isNotEmpty()) onCategoryLoaded(category.key, finalSongs)
            category.key to finalSongs
        }
    }.awaitAll().toMap()
}

/**
 * YouTube Music-inspired Mix for You:
 * 1) Song Search first limits candidates to the requested language/mood/genre.
 * 2) Existing listening history and favourites personalize the ordering.
 * 3) Related Songs expands only category-search seeds, so the shelf stays on-topic.
 * No third fetch root is introduced.
 */
private suspend fun fetchPersonalizedMixCategory(query: String): List<Innertube.SongItem> {
    val categoryCandidates = fetchSearchAndRelatedBundle(listOf(query))
    val historyCandidates = fetchPersonalizedSongsForYou()
    return personalizeAndDiversify((categoryCandidates + historyCandidates).distinctSongsByIdentity())
}

/**
 * Apply language boundaries after both Song Search and Related Songs have been merged.
 * Related Songs can drift into another language even when the seed query is correct.
 * Use title + artist metadata so transliterated tracks remain eligible while scripts
 * that clearly belong to another language are excluded.
 */
/**
 * Category-specific search expansion plus a shared relevance guard.
 * Related Songs can drift far from the requested shelf, so filter after merging.
 */
private fun discoverySearchQueries(category: DiscoverySubcategory): List<String> {
    val targeted = when (category.key) {
        "mix_hindi" -> listOf("popular Hindi hit songs Bollywood", "latest Hindi film songs")
        "mix_marathi" -> listOf("popular Marathi film songs", "latest Marathi hit songs", "Marathi romantic songs")
        "mix_punjabi" -> listOf("popular Punjabi pop songs", "latest Punjabi hit songs")
        "mix_regional" -> listOf(
            "popular Tamil film songs",
            "popular Telugu film songs",
            "popular Kannada film songs",
            "popular Malayalam film songs"
        )
        "mix_romantic" -> listOf("romantic Hindi love songs", "romantic Marathi film songs", "Bollywood love duets")
        "mix_chill" -> listOf("chill Hindi acoustic songs", "soft Marathi songs", "relaxing Indian indie music")
        "trend_india" -> listOf("India trending popular film songs", "viral Indian music hits")
        "trend_hindi" -> listOf("viral trending Hindi film songs", "Hindi chart hits")
        "trend_marathi" -> listOf("trending Marathi film songs", "viral Marathi songs")
        "trend_reels" -> listOf("viral Instagram reels songs India", "trending reels Hindi Marathi songs")
        "trend_pop" -> listOf("trending Indian pop songs", "latest Hindi indie pop hits")
        "trend_regional" -> listOf("trending Tamil Telugu Punjabi songs", "viral South Indian songs")
        "trend_new" -> listOf("latest new Hindi songs 2026", "new Marathi songs 2026", "latest Indian music releases")
        "together_party" -> listOf("Hindi Bollywood party dance hits", "Punjabi party songs")
        "together_duet" -> listOf("Hindi male female duet songs", "popular Bollywood duet songs", "Marathi duet songs")
        "together_romance" -> listOf("romantic duet songs Hindi Bollywood male female", "best romantic Bollywood duets", "romantic Marathi duet songs")
        "together_chill" -> listOf("chill Hindi songs", "relaxing Indian indie acoustic songs", "soft Marathi songs")
        "together_classics" -> listOf("evergreen Hindi film songs", "classic Bollywood duets", "old Hindi hit songs")
        "together_dance" -> listOf("Hindi Bollywood dance hits", "Punjabi dance party songs")
        "together_friends" -> listOf("Hindi friendship songs", "Bollywood friendship songs", "popular friends songs India")
        "calm_alpha" -> listOf("alpha waves focus instrumental music", "8hz alpha relaxation instrumental")
        "calm_beta" -> listOf("beta waves focus instrumental music", "concentration instrumental music")
        "calm_gamma" -> listOf("gamma waves meditation instrumental music", "gamma focus ambient music")
        "calm_meditation" -> listOf("peaceful meditation instrumental music", "calm mindfulness music")
        else -> listOf(category.query).filter { it.isNotBlank() }
    }
    return targeted.distinct()
}

private fun filterDiscoverySongs(
    category: DiscoverySubcategory,
    candidates: List<Innertube.SongItem>
): List<Innertube.SongItem> {
    // Devotional content is valid only for the personal taste shelf if the listener
    // actually listens to it. All named entertainment/mood shelves exclude it.
    val devotionalTerms = listOf(
        "hanuman chalisa", "hanuman", "chalisa", "bhajan", "bhakti", "aarti", "arti",
        "abhang", "abhanga", "kirtan", "kirtana", "haripath", "gondhal", "bharud",
        "vitthal", "vithal", "pandurang", "mauli", "wari", "pandharpur", "ganpati",
        "ganesh aarti", "bappa", "sukhkarta", "dukhharta", "jogwa", "jagar",
        "tulja bhavani", "sai baba", "sai ram", "ram dhun", "ram raksha",
        "shiv bhajan", "shankar", "mahadev", "krishna bhajan", "mata bhajan",
        "durga", "stotra", "mantra", "devotional", "sankirtan", "namdev",
        "तुकाराम", "ज्ञानेश्वर", "माऊली", "वारी", "पंढरपूर", "साईबाबा",
        "भजन", "अभंग", "आरती", "कीर्तन", "हरिपाठ", "गोंधळ", "भारूड",
        "विठ्ठल", "पांडुरंग", "गणपती", "गणेश", "चालीसा", "स्तोत्र", "मंत्र",
        "सुखकर्ता", "दुःखहर्ता", "जोगवा", "जागर", "तुळजाभवानी", "रामरक्षा"
    )
    fun containsScript(value: String, first: Int, last: Int): Boolean =
        value.any { it.code in first..last }

    val filtered = candidates.distinctSongsByIdentity().filter { song ->
        val title = song.info?.name.orEmpty().lowercase()
        val metadata = (title + " " +
            song.authors.orEmpty().joinToString(" ") { it.name.orEmpty() }).lowercase()
        val blockedFormats = listOf(
            "podcast", "episode", "shorts", "#shorts", "status video", "whatsapp status",
            "teaser", "trailer", "promo", "highlights", "karaoke", "reaction", "review"
        )
        if (blockedFormats.any(metadata::contains)) return@filter false
        val isPersonalTaste = category.kind == "personal"
        val isCalmCategory = category.key.startsWith("calm_")
        val blockedDevotionalTerms = if (category.key == "calm_meditation") {
            devotionalTerms - setOf("mantra")
        } else if (isCalmCategory) {
            devotionalTerms - setOf("mantra", "devotional")
        } else devotionalTerms
        if (!isPersonalTaste && blockedDevotionalTerms.any(metadata::contains)) return@filter false

        val hasTamil = containsScript(metadata, 0x0B80, 0x0BFF)
        val hasTelugu = containsScript(metadata, 0x0C00, 0x0C7F)
        val hasKannada = containsScript(metadata, 0x0C80, 0x0CFF)
        val hasMalayalam = containsScript(metadata, 0x0D00, 0x0D7F)
        val hasGurmukhi = containsScript(metadata, 0x0A00, 0x0A7F)
        val hasDevanagari = containsScript(metadata, 0x0900, 0x097F)

        val languageMatches = when (category.key) {
            "mix_hindi", "trend_hindi" ->
                !hasTamil && !hasTelugu && !hasKannada && !hasMalayalam && !hasGurmukhi
            "mix_marathi", "trend_marathi" ->
                !hasTamil && !hasTelugu && !hasKannada && !hasMalayalam && !hasGurmukhi
            "mix_punjabi" ->
                !hasTamil && !hasTelugu && !hasKannada && !hasMalayalam && !hasDevanagari
            "mix_regional" ->
                // The four searches above already target these languages. Many valid
                // regional tracks use Latin transliteration, so don't discard them
                // merely because the title/artist has no native-script characters.
                !hasDevanagari && !hasGurmukhi
            "trend_regional" ->
                hasTamil || hasTelugu || hasKannada || hasMalayalam || metadata.contains("tamil") ||
                    metadata.contains("telugu") || metadata.contains("kannada") || metadata.contains("malayalam")
            else -> true
        }

        // Search roots already target the requested category. Do not require
        // category words in every song title: many valid tracks have no mood/language
        // keywords in metadata. Keep only clear negative exclusions below.
        val categoryMatches = when (category.key) {
            "mix_romantic", "together_romance" ->
                listOf("party", "remix", "dj mix", "devotional", "qawwali").none(metadata::contains)
            "mix_chill", "together_chill" ->
                listOf("dj remix", "party mix", "hardstyle", "devotional").none(metadata::contains)
            "together_party", "together_dance" ->
                listOf("bhajan", "aarti", "sad songs", "sleep music", "meditation").none(metadata::contains)
            "together_classics" ->
                listOf("new release", "latest 2026", "remix").none(metadata::contains)
            "together_friends" ->
                listOf("bhajan", "aarti", "devotional", "sad songs").none(metadata::contains)
            else -> true
        }
        languageMatches && categoryMatches
    }

    // Keep every valid fetched song, but put stronger category matches first.
    // This is ranking only: it does not impose a result-count limit.
    val affinityTerms = when (category.key) {
        "mix_hindi", "trend_hindi" -> listOf("hindi", "bollywood", "हिंदी", "हिन्दी")
        "trend_india" -> listOf("india", "indian", "hindi", "bollywood", "marathi", "punjabi", "viral", "trending")
        "trend_regional" -> listOf("tamil", "telugu", "kannada", "malayalam", "punjabi", "regional")
        "mix_marathi", "trend_marathi" -> listOf("marathi", "मराठी")
        "mix_punjabi" -> listOf("punjabi", "ਪੰਜਾਬੀ")
        "mix_regional" -> listOf("tamil", "telugu", "kannada", "malayalam")
        "mix_romantic", "together_romance" -> listOf("romantic", "love", "ishq", "pyaar", "प्रेम", "प्यार", "लव")
        "mix_chill", "together_chill" -> listOf("chill", "acoustic", "soft", "relax", "lofi", "lo-fi", "calm")
        "trend_reels" -> listOf("reels", "viral", "instagram", "shorts", "trending")
        "trend_pop" -> listOf("pop", "indie", "viral", "trending")
        "trend_new" -> listOf("2026", "latest", "new", "new release")
        "together_party", "together_dance" -> listOf("party", "dance", "club", "dj", "bhangra", "remix")
        "together_duet" -> listOf("duet", "male female", "singer", "duo")
        "together_classics" -> listOf("classic", "evergreen", "old", "retro", "90s", "80s")
        "together_friends" -> listOf("friend", "friendship", "yaari", "dosti")
        "calm_alpha" -> listOf("alpha", "8hz", "focus", "brain waves")
        "calm_beta" -> listOf("beta", "focus", "concentration")
        "calm_gamma" -> listOf("gamma", "focus", "ambient")
        "calm_meditation" -> listOf("meditation", "mindfulness", "peaceful", "mantra")
        else -> emptyList()
    }
    return filtered.sortedByDescending { song ->
        val metadata = (song.info?.name.orEmpty() + " " +
            song.authors.orEmpty().joinToString(" ") { it.name.orEmpty() }).lowercase()
        affinityTerms.count(metadata::contains)
    }
}

private suspend fun fetchDiscoveryCategoryMore(
    category: DiscoverySubcategory,
    currentSongs: List<Innertube.SongItem>,
    batchIndex: Int
): List<Innertube.SongItem> = coroutineScope {
    val queries = discoverySearchQueries(category)
    if (queries.isEmpty()) return@coroutineScope emptyList()

    // Rotate category-specific Song Search queries for every page of results.
    val query = queries[Math.floorMod(batchIndex - 1, queries.size)]
    val searchSeeds = fetchSongsByCategoryWithFallback(query)
    if (category.key in strictLanguageCategoryKeys) {
        val relevant = filterDiscoverySongs(category, searchSeeds)
        return@coroutineScope personalizeAndDiversify(prioritizeHindiSongs(relevant, category.key))
    }

    // Other mixed shelves may expand from related tracks, then re-apply their filters.
    val freshSeeds = currentSongs.takeLast(10).ifEmpty { searchSeeds.take(10) }
    val related = freshSeeds.map { seed ->
        async {
            runCatching {
                Innertube.relatedPage(
                    NextBody(context = IndiaExploreContext, videoId = seed.key)
                )?.getOrNull()?.songs.orEmpty()
            }.getOrDefault(emptyList())
        }
    }.awaitAll().flatten()

    val candidates = (searchSeeds + related).distinctSongsByIdentity()
    val relevant = filterDiscoverySongs(category, candidates)
    val prioritized = prioritizeHindiSongs(relevant, category.key)
    personalizeAndDiversify(prioritized)
}

private val strictLanguageCategoryKeys = setOf(
    "mix_hindi", "mix_marathi", "mix_punjabi", "mix_regional",
    "trend_hindi", "trend_marathi", "trend_regional"
)

private suspend fun fetchSearchOnlyBundle(queries: List<String>): List<Innertube.SongItem> = coroutineScope {
    queries.map { query ->
        async { fetchSongsByCategoryWithFallback(query) }
    }.awaitAll().flatten().distinctSongsByIdentity()
}

private suspend fun fetchSearchAndRelatedBundle(queries: List<String>): List<Innertube.SongItem> = coroutineScope {
    // Retry empty shelves with a simpler query using the same Song Search root.
    val searchResults = queries.map { query ->
        async { fetchSongsByCategoryWithFallback(query) }
    }.awaitAll().flatten().distinctSongsByIdentity()

    val relatedResults = searchResults.take(10).map { seed ->
        async {
            runCatching {
                Innertube.relatedPage(
                    NextBody(context = IndiaExploreContext, videoId = seed.key)
                )?.getOrNull()?.songs.orEmpty()
            }.getOrDefault(emptyList())
        }
    }.awaitAll().flatten()

    (searchResults + relatedResults).distinctSongsByIdentity()
}

/** Hindi-first ordering for mixed shelves; language-specific shelves keep their own language. */
private fun prioritizeHindiSongs(songs: List<Innertube.SongItem>, categoryKey: String? = null): List<Innertube.SongItem> {
    val languageSpecific = categoryKey in setOf("mix_marathi", "trend_marathi", "mix_punjabi", "mix_regional", "trend_regional")
    if (languageSpecific || songs.isEmpty()) return songs
    fun isHindiCandidate(song: Innertube.SongItem): Boolean {
        val metadata = (song.info?.name.orEmpty() + " " + song.authors.orEmpty().joinToString(" ") { it.name.orEmpty() }).lowercase()
        val explicitHindi = listOf("hindi", "bollywood", "हिंदी", "हिन्दी", "बॉलीवुड").any(metadata::contains)
        val hasDevanagari = metadata.any { it.code in 0x0900..0x097F }
        return explicitHindi || hasDevanagari
    }
    return songs.withIndex().sortedWith(compareByDescending<IndexedValue<Innertube.SongItem>> { isHindiCandidate(it.value) }.thenBy { it.index }).map { it.value }
}
private suspend fun personalizeAndDiversify(
    candidates: List<Innertube.SongItem>
): List<Innertube.SongItem> {
    if (candidates.isEmpty()) return emptyList()
    val personalized = runCatching {
        personalizeSongLists(listOf(candidates)).firstOrNull().orEmpty()
    }.getOrDefault(candidates)
    val rank = personalized.distinctSongsByIdentity()
        .mapIndexed { index, song -> song.key to index }.toMap()
    val ranked = candidates.distinctSongsByIdentity()
        .sortedBy { rank[it.key] ?: Int.MAX_VALUE }

    val selected = mutableListOf<Innertube.SongItem>()
    val remaining = ranked.toMutableList()
    val artists = mutableSetOf<String>()
    while (remaining.isNotEmpty()) {
        val index = remaining.indexOfFirst { song ->
            val artist = song.authors?.firstOrNull()?.name?.trim()?.lowercase().orEmpty()
            artist.isBlank() || artist !in artists
        }.let { if (it < 0) 0 else it }
        val song = remaining.removeAt(index)
        selected += song
        song.authors?.firstOrNull()?.name?.trim()?.lowercase()
            ?.takeIf { it.isNotBlank() }?.let(artists::add)
    }
    return selected
}

private fun rotateDiscoverySongsDaily(
    songs: List<Innertube.SongItem>
): List<Innertube.SongItem> {
    if (songs.size < 2) return songs
    val indiaDay = (System.currentTimeMillis() + 19_800_000L) / 86_400_000L
    val offset = (indiaDay % songs.size).toInt()
    return songs.drop(offset) + songs.take(offset)
}

// Rotate category-specific searches on each refresh; keep every query on-topic.
private fun cycleCategoryQueries(
    queries: List<String>,
    refreshCycle: Int,
    count: Int
): List<String> {
    if (queries.isEmpty()) return emptyList()
    val start = Math.floorMod(refreshCycle * count, queries.size)
    val picked = (0 until minOf(count, queries.size)).map { queries[(start + it) % queries.size] }
    val freshness = when (Math.floorMod(refreshCycle, 4)) {
        1 -> "latest uploads"
        2 -> "official audio"
        3 -> "recent popular"
        else -> "new songs"
    }
    return picked.map { "$it $freshness" }.distinct()
}

private suspend fun fetchSongsByCategoryWithFallback(query: String): List<Innertube.SongItem> {
    val cleaned = query
        .replace(Regex("\\b(popular|trending|viral|latest|new|India|Indian|songs|song)\\b", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
    val attempts = listOf(query, cleaned.takeIf { it.isNotBlank() }?.let { "$it songs" })
        .filterNotNull().distinct()
    val collected = mutableListOf<Innertube.SongItem>()
    for (attempt in attempts) {
        collected += runCatching { fetchSongsByCategory(attempt) }.getOrDefault(emptyList())
        // The primary Song search already checks the Video tab when its result is
        // sparse. Avoid a second, near-duplicate network search when enough songs
        // have already arrived; retry only genuinely sparse results.
        if (collected.distinctSongsByIdentity().size >= 5) break
    }
    return collected.distinctSongsByIdentity()
}

private suspend fun fetchSongsByCategory(query: String): List<Innertube.SongItem> = coroutineScope {
    // Primary source: YouTube Music's dedicated Song filter.
    val songResults = runCatching {
        Innertube.searchPage(
            body = SearchBody(
                context = IndiaExploreContext,
                query = query,
                params = Innertube.SearchFilter.Song.value
            ),
            fromMusicShelfRendererContent = Innertube.SongItem::from
        )?.getOrNull()?.items.orEmpty()
    }.getOrDefault(emptyList())

    // YouTube Music sometimes returns an empty/incomplete Song tab while its
    // Video tab still contains the official music results. Long Listen already
    // uses this endpoint successfully, so use it as a bounded fallback for the
    // normal song shelves instead of silently leaving every card empty.
    val videoResults = if (songResults.size < 8) {
        runCatching {
            Innertube.searchPage(
                body = SearchBody(
                    context = IndiaExploreContext,
                    query = query,
                    params = Innertube.SearchFilter.Video.value
                ),
                fromMusicShelfRendererContent = { content ->
                    Innertube.VideoItem.from(content)?.let { video ->
                        val title = video.info?.name.orEmpty().lowercase()
                        val excluded = listOf(
                            "podcast", "episode", "shorts", "#shorts", "status video",
                            "whatsapp status", "teaser", "trailer", "promo", "highlights",
                            "lyrics", "lyric video", "karaoke", "reaction", "review"
                        ).any(title::contains)
                        val duration = video.durationText.toDurationSeconds()
                        if (excluded || duration < 45L) null
                        else Innertube.SongItem(
                            info = video.info,
                            authors = video.authors,
                            album = null,
                            durationText = video.durationText,
                            thumbnail = video.thumbnail
                        )
                    }
                }
            )?.getOrNull()?.items.orEmpty()
        }.getOrDefault(emptyList())
    } else emptyList()

    (songResults + videoResults)
        .distinctSongsByIdentity()
}

/**
 * Personal recommendations use the listener's most-played and liked tracks.
 * Four distinct history seeds are queried together so one song or artist cannot dominate.
 * YouTube Music's related feed matches language, artist, genre and musical style.
 */
private suspend fun fetchPersonalizedSongsForYouFirstPaint(
    refreshCycle: Int
): List<Innertube.SongItem> = coroutineScope {
    val weightedHistory = Database.trending(30).first()
    val playTimeHistory = Database.songsByPlayTimeDesc().first()
    val favorites = Database.favorites().first()
    val seedPool = (weightedHistory + playTimeHistory + favorites).distinctBy { it.id }
    val offset = if (seedPool.isEmpty()) 0 else Math.floorMod(refreshCycle * 2, seedPool.size)
    val seeds = (seedPool.drop(offset) + seedPool.take(offset)).take(2)
    val listenedIdentities = seedPool.map {
        songDuplicateIdentity(it.title, it.artistsText.orEmpty().substringBefore(","), it.id)
    }.toSet()

    val queries = if (seeds.isEmpty()) {
        cycleCategoryQueries(
            listOf("popular Hindi songs India", "popular Marathi songs India", "latest Hindi hit songs India"),
            refreshCycle, 1
        )
    } else {
        seeds.map { seed ->
            listOf(seed.title, seed.artistsText.orEmpty(), "similar songs")
                .filter { it.isNotBlank() }.joinToString(" ")
        }
    }

    // First paint uses only the direct search response. Related-feed enrichment
    // is handled by the full recommendation pass after this shelf is visible.
    val candidates = fetchSearchOnlyBundle(queries)
        .filter { song ->
            songDuplicateIdentity(song) !in listenedIdentities
        }
        .distinctSongsByIdentity()
    personalizeAndDiversify(candidates)
}


private suspend fun fetchPersonalizedSongsForYou(refreshCycle: Int = 0): List<Innertube.SongItem> = coroutineScope {
    val weightedHistory = Database.trending(30).first()
    val playTimeHistory = Database.songsByPlayTimeDesc().first()
    val history = (weightedHistory + playTimeHistory).distinctBy { it.id }
    val favorites = Database.favorites().first()
    val seedPool = (history + favorites).distinctBy { it.id }
    val seedOffset = if (seedPool.isEmpty()) 0 else Math.floorMod(refreshCycle * 3, seedPool.size)
    val rotatedSeedPool = seedPool.drop(seedOffset) + seedPool.take(seedOffset)
    val seeds = rotatedSeedPool.take(4)
    val listenedIdentities = seedPool.map {
        songDuplicateIdentity(it.title, it.artistsText.orEmpty().substringBefore(","), it.id)
    }.toSet()

    // With no listening history yet, populate from Indian discovery; taste ranking
    // will become personal automatically after the listener starts playing tracks.
    if (seeds.isEmpty()) {
        return@coroutineScope fetchSearchAndRelatedBundle(
            cycleCategoryQueries(
                listOf("popular Hindi songs India", "popular Marathi songs India", "latest Hindi hit songs India", "popular Indian indie songs", "viral Bollywood songs India", "new Marathi hit songs"),
                refreshCycle, 1
            )
        ).distinctSongsByIdentity()
    }

    val relatedFeeds = seeds.map { seed ->
        async {
            runCatching {
                Innertube.relatedPage(NextBody(context = IndiaExploreContext, videoId = seed.id))
                    ?.getOrNull()?.songs.orEmpty()
            }.getOrDefault(emptyList())
        }
    }.awaitAll()

    val related = relatedFeeds.flatten()
        .filter { songDuplicateIdentity(it) !in listenedIdentities }
        .distinctSongsByIdentity()

    // When related feeds are sparse, search from the actual listened-to songs, not generic hits.
    val candidates = if (related.size >= 15) related else {
        val seedSearches = seeds.map { seed ->
            async {
                val artist = seed.artistsText.orEmpty().takeIf { it.isNotBlank() }.orEmpty()
                val query = listOf(seed.title, artist, "similar songs")
                    .filter { it.isNotBlank() }.joinToString(" ")
                fetchSongsByCategoryWithFallback(query)
            }
        }.awaitAll().flatten()
        val personalizedCandidates = (related + seedSearches)
            .filter { songDuplicateIdentity(it) !in listenedIdentities }
            .distinctSongsByIdentity()
        if (personalizedCandidates.size >= 15) personalizedCandidates else {
            val broadFallback = fetchSearchAndRelatedBundle(
                cycleCategoryQueries(
                    listOf("popular Hindi songs India", "popular Marathi songs India", "latest Bollywood hits India", "viral Indian songs this week", "popular Punjabi songs India", "new Hindi indie songs"),
                    refreshCycle, 3
                )
            ).filter { songDuplicateIdentity(it) !in listenedIdentities }
            (personalizedCandidates + broadFallback).distinctSongsByIdentity()
        }
    }

    // Interleave artist buckets to prevent one singer filling the shelf.
    val artistBuckets = candidates.groupBy { song ->
        song.authors?.firstOrNull()?.name?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: song.key
    }.values.toList()
    val diversified = mutableListOf<Innertube.SongItem>()
    val maximumArtistBucketSize = artistBuckets.maxOfOrNull { it.size } ?: 0
    for (round in 0 until maximumArtistBucketSize) {
        artistBuckets.forEach { bucket -> bucket.getOrNull(round)?.let(diversified::add) }
    }
    diversified.distinctSongsByIdentity()
}
private val IndiaExploreContext = Context.DefaultWeb.copy(
    client = Context.DefaultWeb.client.copy(hl = "en", gl = "IN")
)

private suspend fun fetchIndiaDirectSongShelves(refreshCycle: Int): Triple<
    List<Innertube.SongItem>,
    List<Innertube.SongItem>,
    List<Innertube.SongItem>
> = coroutineScope {
    // YouTube Charts WEB_MUSIC_ANALYTICS query used for India's weekly chart.
    // The response contains both Top Videos and Trending Videos groups, plus Top Songs.
    val chartQuery =
        "chart_params_type=WEEK&perspective=CHART&flags=viral_video_chart&selected_chart=TRACKS&chart_params_id=weekly:0:0:IN"

    // Prefer official direct chart roots, but treat a tiny partial response as an
    // incomplete feed too. The chart endpoint sometimes returns only one row.
    // Merge search results to fill the shelf, while keeping chart ranking first.
    val trendingQueries = cycleCategoryQueries(
        listOf("India trending viral songs this week Hindi Marathi", "latest trending Indian hit songs chart", "viral Hindi Marathi songs India this week", "trending Indian music videos songs"),
        refreshCycle, 1
    )
    val topQueries = cycleCategoryQueries(
        listOf("India top chart songs Hindi Marathi", "most popular Indian songs chart", "top Hindi Bollywood songs India chart", "India top Punjabi Tamil Telugu songs"),
        refreshCycle, 2
    )
    val releaseQueries = cycleCategoryQueries(
        listOf("latest new release songs India 2026 Hindi Marathi", "new Bollywood songs official release this week", "latest Punjabi Tamil Telugu Kannada Malayalam songs", "new Hindi Marathi music releases official audio", "fresh Indian songs released recently"),
        refreshCycle, 2
    )

    val trendingDeferred = async {
        val chart = Innertube.indiaChartSongs(chartQuery, "videos", 1, "videoViews")
        (chart + fetchSearchAndRelatedBundle(trendingQueries)).distinctSongsByIdentity()
    }
    val topDeferred = async {
        val chart = Innertube.indiaChartSongs(chartQuery, "trackTypes", 0, "trackViews")
        (chart + fetchSearchAndRelatedBundle(topQueries)).distinctSongsByIdentity()
    }
    val releasesDeferred = async { fetchSearchAndRelatedBundle(releaseQueries) }

    Triple(trendingDeferred.await(), topDeferred.await(), releasesDeferred.await())
}
