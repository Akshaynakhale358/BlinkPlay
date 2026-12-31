package it.vfsfitvnm.vimusic.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.vfsfitvnm.innertube.Innertube
import it.vfsfitvnm.innertube.requests.musicHomePage
import it.vfsfitvnm.innertube.requests.musicExplorePage
import it.vfsfitvnm.vimusic.LocalPlayerServiceBinder
import it.vfsfitvnm.vimusic.ui.components.LocalMenuState
import it.vfsfitvnm.vimusic.ui.components.ShimmerHost
import it.vfsfitvnm.vimusic.ui.components.themed.Header
import it.vfsfitvnm.vimusic.ui.components.themed.NonQueuedMediaItemMenu
import it.vfsfitvnm.vimusic.ui.items.SongItemPlaceholder
import it.vfsfitvnm.vimusic.ui.screens.browse.MusicBrowseShelves
import it.vfsfitvnm.vimusic.ui.styling.Dimensions
import it.vfsfitvnm.vimusic.ui.styling.LocalAppearance
import it.vfsfitvnm.vimusic.utils.asMediaItem
import it.vfsfitvnm.vimusic.utils.forcePlay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalAnimationApi::class)
@Composable
fun HomeSongs(
    homeResetKey: Int = 0,
    onSearchClick: () -> Unit,
    onPlaylistClick: (String) -> Unit,
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    onCategoryClick: (String, String?) -> Unit,
) {
    val (palette, typography) = LocalAppearance.current
    val binder = LocalPlayerServiceBinder.current
    val menuState = LocalMenuState.current
    val songSize = Dimensions.thumbnails.song
    var sections by remember { mutableStateOf<List<it.vfsfitvnm.innertube.requests.MusicBrowseSection>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var refreshToken by remember { mutableIntStateOf(0) }

    LaunchedEffect(refreshToken, homeResetKey) {
        isLoading = sections.isEmpty()
        loadError = null
        try {
            // MetroList Home + Explore feeds supply live category names, order,
            // artwork and browse destinations. Fetch both independently so one
            // unavailable endpoint never suppresses the other.
            val fresh = withContext(Dispatchers.IO) {
                coroutineScope {
                    val home = async { Innertube.musicHomePage()?.getOrNull() }
                    val explore = async { Innertube.musicExplorePage()?.getOrNull() }
                    (home.await()?.sections.orEmpty() + explore.await()?.sections.orEmpty())
                        .filter { section ->
                            section.items.any { item ->
                                item is Innertube.SongItem || item is Innertube.AlbumItem ||
                                    item is Innertube.ArtistItem || item is Innertube.PlaylistItem
                            }
                        }
                        .distinctBy { listOf(it.title, it.browseId, it.params) }
                }
            }
            if (fresh.isNotEmpty()) {
                sections = fresh.distinctBy { listOf(it.title, it.browseId, it.params) }
            } else if (sections.isEmpty()) {
                loadError = "YouTube Music returned no category shelves."
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (sections.isEmpty()) {
                loadError = error.message?.takeIf(String::isNotBlank) ?: "Could not load categories."
            }
        } finally {
            isLoading = false
            isRefreshing = false
        }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            if (!isRefreshing) {
                isRefreshing = true
                refreshToken += 1
            }
        },
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background0)
                .verticalScroll(rememberScrollState())
        ) {
            Header(title = "Songs", titleScale = 1.404f)
            when {
                sections.isNotEmpty() -> MusicBrowseShelves(
                    sections = sections,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    onSongClick = { song ->
                        binder?.stopRadio()
                        binder?.player?.forcePlay(song.asMediaItem)
                        binder?.setupRadio(song.info?.endpoint)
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
                    onPlaylistClick = onPlaylistClick,
                    onCategoryClick = onCategoryClick,
                    onLoadMore = { section ->
                        section.browseId?.let { onCategoryClick(it, section.params) }
                    }
                )
                isLoading -> ShimmerHost {
                    repeat(5) { SongItemPlaceholder(thumbnailSizeDp = songSize) }
                }
                else -> BasicText(
                    text = "Songs categories unavailable: ${loadError ?: "Pull down to retry."}",
                    style = typography.s,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp)
                )
            }
        }
    }
}
