package it.vfsfitvnm.vimusic.ui.screens.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import it.vfsfitvnm.innertube.Innertube
import it.vfsfitvnm.innertube.models.NavigationEndpoint
import it.vfsfitvnm.innertube.requests.MusicBrowseSection
import it.vfsfitvnm.innertube.requests.musicHomePage
import it.vfsfitvnm.vimusic.LocalPlayerAwareWindowInsets
import it.vfsfitvnm.vimusic.LocalPlayerServiceBinder
import it.vfsfitvnm.vimusic.ui.components.LocalMenuState
import it.vfsfitvnm.vimusic.ui.components.ShimmerHost
import it.vfsfitvnm.vimusic.ui.components.themed.Header
import it.vfsfitvnm.vimusic.ui.components.themed.NonQueuedMediaItemMenu
import it.vfsfitvnm.vimusic.ui.items.SongItem
import it.vfsfitvnm.vimusic.ui.items.SongItemPlaceholder
import it.vfsfitvnm.vimusic.ui.styling.Dimensions
import it.vfsfitvnm.vimusic.ui.styling.LocalAppearance
import it.vfsfitvnm.vimusic.ui.styling.px
import it.vfsfitvnm.vimusic.utils.asMediaItem
import it.vfsfitvnm.vimusic.utils.forcePlay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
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
    val lifecycleOwner = LocalLifecycleOwner.current
    val listState = rememberLazyListState()

    var refreshToken by remember { mutableIntStateOf(0) }
    var isRefreshing by remember { mutableStateOf(true) }
    var isLoading by remember { mutableStateOf(true) }
    var sections by remember { mutableStateOf<List<MusicBrowseSection>>(emptyList()) }
    var loadError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(homeResetKey) {
        listState.animateScrollToItem(0)
    }

    LaunchedEffect(refreshToken) {
        isLoading = sections.isEmpty()
        isRefreshing = true
        loadError = null

        var latestError: String? = null
        for (attempt in 0 until 3) {
            val result = withContext(Dispatchers.IO) {
                Innertube.musicHomePage()
            }
            val freshSections = result.getOrNull()?.sections
                .orEmpty()
                .filter { section -> section.title.isNotBlank() && section.items.isNotEmpty() }

            if (freshSections.isNotEmpty()) {
                sections = freshSections
                latestError = null
                break
            }

            latestError = result.exceptionOrNull()?.localizedMessage
                ?.takeIf(String::isNotBlank)
                ?: "YouTube Music Home returned no sections."
            if (attempt < 2) delay(1_200L * (attempt + 1))
        }

        if (sections.isEmpty() || latestError != null) {
            loadError = latestError
        }
        isLoading = false
        isRefreshing = false
    }

    val retryEmptyHome by rememberUpdatedState {
        if (sections.isEmpty() && !isRefreshing) {
            refreshToken += 1
        }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) retryEmptyHome()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val songThumbnailSizeDp = Dimensions.thumbnails.song
    val songThumbnailSizePx = songThumbnailSizeDp.px
    val endPadding = windowInsets
        .only(androidx.compose.foundation.layout.WindowInsetsSides.End)
        .asPaddingValues()
    val bottomPadding = windowInsets
        .only(androidx.compose.foundation.layout.WindowInsetsSides.Bottom)
        .asPaddingValues()

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            if (!isRefreshing) refreshToken += 1
        },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = 124.dp,
                bottom = bottomPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            if (sections.isEmpty() && isLoading) {
                item(key = "metrolist_home_loading") {
                    ShimmerHost {
                        repeat(6) {
                            SongItemPlaceholder(thumbnailSizeDp = songThumbnailSizeDp)
                        }
                    }
                }
            } else if (sections.isEmpty()) {
                item(key = "metrolist_home_error") {
                    BasicText(
                        text = "Home feed could not load. ${loadError.orEmpty()}\nPull down to retry.",
                        style = typography.s.copy(color = Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { refreshToken += 1 }
                            .padding(24.dp)
                    )
                }
            } else {
                items(
                    items = sections,
                    key = { section ->
                        "${section.title}:${section.browseId.orEmpty()}:${section.params.orEmpty()}"
                    }
                ) { section ->
                    QuickPicksMetroListShelf(
                        section = section,
                        thumbnailSizeDp = songThumbnailSizeDp,
                        thumbnailSizePx = songThumbnailSizePx,
                        onSongClick = { song ->
                            val mediaItem = song.asMediaItem
                            binder?.stopRadio()
                            binder?.player?.forcePlay(mediaItem)
                            binder?.setupRadio(
                                NavigationEndpoint.Endpoint.Watch(videoId = mediaItem.mediaId)
                            )
                        },
                        onSongLongClick = { song ->
                            menuState.display {
                                NonQueuedMediaItemMenu(
                                    onDismiss = menuState::hide,
                                    mediaItem = song.asMediaItem
                                )
                            }
                        },
                        onAlbumClick = onAlbumClick,
                        onArtistClick = onArtistClick,
                        onPlaylistClick = onPlaylistClick
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(androidx.compose.ui.Alignment.TopCenter)
                .fillMaxWidth()
                .background(colorPalette.background0)
        ) {
            Header(
                title = "Quick Picks",
                modifier = Modifier.padding(endPadding),
                titleScale = 1.404f
            )
        }
    }
}

@Composable
private fun QuickPicksMetroListShelf(
    section: MusicBrowseSection,
    thumbnailSizeDp: androidx.compose.ui.unit.Dp,
    thumbnailSizePx: Int,
    onSongClick: (Innertube.SongItem) -> Unit,
    onSongLongClick: (Innertube.SongItem) -> Unit,
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    onPlaylistClick: (String) -> Unit
) {
    val (_, typography) = LocalAppearance.current

    Column(modifier = Modifier.fillMaxWidth()) {
        BasicText(
            text = section.title,
            style = typography.s.semiBold.copy(color = Color.White),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 8.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(
                items = section.items,
                key = { item -> "${section.title}:${item.key}" }
            ) { item ->
                when (item) {
                    is Innertube.SongItem -> SongItem(
                        song = item,
                        thumbnailSizePx = thumbnailSizePx,
                        thumbnailSizeDp = thumbnailSizeDp,
                        modifier = Modifier
                            .width(260.dp)
                            .combinedClickable(
                                onClick = { onSongClick(item) },
                                onLongClick = { onSongLongClick(item) }
                            )
                    )

                    is Innertube.AlbumItem -> QuickPicksBrowseCard(
                        title = item.info?.name.orEmpty(),
                        subtitle = item.authors.orEmpty().joinToString { it.name.orEmpty() },
                        thumbnail = item.thumbnail?.size(320),
                        onClick = {
                            item.info?.endpoint?.browseId?.let(onAlbumClick)
                        }
                    )

                    is Innertube.ArtistItem -> QuickPicksBrowseCard(
                        title = item.info?.name.orEmpty(),
                        subtitle = item.subscribersCountText.orEmpty(),
                        thumbnail = item.thumbnail?.size(320),
                        onClick = {
                            item.info?.endpoint?.browseId?.let(onArtistClick)
                        }
                    )

                    is Innertube.PlaylistItem -> QuickPicksBrowseCard(
                        title = item.info?.name.orEmpty(),
                        subtitle = item.channel?.name.orEmpty(),
                        thumbnail = item.thumbnail?.size(320),
                        onClick = {
                            item.info?.endpoint?.browseId?.let(onPlaylistClick)
                        }
                    )

                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun QuickPicksBrowseCard(
    title: String,
    subtitle: String,
    thumbnail: String?,
    onClick: () -> Unit
) {
    val (_, typography) = LocalAppearance.current

    Column(
        modifier = Modifier
            .width(148.dp)
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = thumbnail,
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(148.dp)
                .clip(RoundedCornerShape(14.dp))
        )
        BasicText(
            text = title,
            style = typography.s.semiBold.copy(color = Color.White),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 7.dp),
            maxLines = 2
        )
        if (subtitle.isNotBlank()) {
            BasicText(
                text = subtitle,
                style = typography.xs.copy(color = Color.LightGray),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                maxLines = 1
            )
        }
    }
}
