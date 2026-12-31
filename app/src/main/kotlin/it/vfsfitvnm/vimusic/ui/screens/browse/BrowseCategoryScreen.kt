package it.vfsfitvnm.vimusic.ui.screens.browse

import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.vfsfitvnm.innertube.Innertube
import it.vfsfitvnm.innertube.models.Context
import it.vfsfitvnm.innertube.models.NavigationEndpoint
import it.vfsfitvnm.innertube.models.bodies.BrowseBody
import it.vfsfitvnm.innertube.models.bodies.ContinuationBody
import it.vfsfitvnm.innertube.models.bodies.SearchBody
import it.vfsfitvnm.innertube.requests.MusicBrowsePage
import it.vfsfitvnm.innertube.requests.MusicBrowseSection
import it.vfsfitvnm.innertube.requests.browsePage
import it.vfsfitvnm.innertube.requests.browseContinuation
import it.vfsfitvnm.innertube.requests.searchPage
import it.vfsfitvnm.innertube.utils.from
import it.vfsfitvnm.vimusic.LocalPlayerAwareWindowInsets
import it.vfsfitvnm.vimusic.LocalPlayerServiceBinder
import it.vfsfitvnm.vimusic.ui.components.LocalMenuState
import it.vfsfitvnm.vimusic.ui.components.ShimmerHost
import it.vfsfitvnm.vimusic.ui.components.themed.Header
import it.vfsfitvnm.vimusic.ui.components.themed.NonQueuedMediaItemMenu
import it.vfsfitvnm.vimusic.ui.components.themed.TextPlaceholder
import it.vfsfitvnm.vimusic.ui.items.PlaylistItemPlaceholder
import it.vfsfitvnm.vimusic.ui.styling.LocalAppearance
import it.vfsfitvnm.vimusic.utils.asMediaItem
import it.vfsfitvnm.vimusic.utils.forcePlay
import it.vfsfitvnm.vimusic.utils.secondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableIntStateOf

@OptIn(ExperimentalFoundationApi::class, ExperimentalAnimationApi::class)
@Composable
fun BrowseCategoryScreen(
    browseId: String,
    params: String?,
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    onPlaylistClick: (String) -> Unit,
    onCategoryClick: (String, String?) -> Unit,
) {
    val (colorPalette, typography) = LocalAppearance.current
    val binder = LocalPlayerServiceBinder.current
    val menuState = LocalMenuState.current
    val coroutineScope = rememberCoroutineScope()
    var page by remember(browseId, params) { mutableStateOf<MusicBrowsePage?>(null) }
    var failed by remember(browseId, params) { mutableStateOf(false) }
    var retryKey by remember(browseId, params) { mutableIntStateOf(0) }
    var loading by remember(browseId, params) { mutableStateOf(false) }

    LaunchedEffect(browseId, params, retryKey) {
        loading = true
        val context = Context.DefaultWeb.copy(
            client = Context.DefaultWeb.client.copy(hl = "en", gl = "IN")
        )
        val result = withContext(Dispatchers.IO) {
            Innertube.browsePage(
                BrowseBody(context = context, browseId = browseId, params = params)
            )
        }
        var loadedPage = result?.getOrNull()
        // Category pages stay bound to their own browseId/params response.
        // Do not append generic search results that can belong to a different category.

        // Keep the server-provided category contents and ordering unchanged.

        page = loadedPage ?: page
        failed = page?.sections.isNullOrEmpty()
        loading = false
    }

    @OptIn(ExperimentalMaterial3Api::class)
    PullToRefreshBox(
        isRefreshing = loading,
        onRefresh = { retryKey += 1 },
        modifier = Modifier.fillMaxSize()
    ) {
    Column(
        modifier = Modifier
            .background(colorPalette.background0)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Vertical).asPaddingValues())
    ) {
        Header(title = page?.title ?: "BROWSE")
        if (page?.sections?.isNotEmpty() == true) {
            val browsePage = page!!
            MusicBrowseShelves(
                sections = browsePage.sections,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .padding(top = 24.dp, bottom = 8.dp),
                onSongClick = { song ->
                    val mediaItem = song.asMediaItem
                    binder?.stopRadio()
                    binder?.player?.forcePlay(mediaItem)
                    binder?.setupRadio(NavigationEndpoint.Endpoint.Watch(videoId = mediaItem.mediaId))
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
                onLoadMore = { shelf ->
                    val token = shelf.continuation
                    if (!token.isNullOrBlank()) {
                        coroutineScope.launch {
                            val context = Context.DefaultWeb.copy(
                                client = Context.DefaultWeb.client.copy(hl = "en", gl = "IN")
                            )
                            val nextPage = withContext(Dispatchers.IO) {
                                Innertube.browseContinuation(ContinuationBody(context = context, continuation = token))
                            }?.getOrNull()
                            if (nextPage != null) {
                                val currentPage = page
                                if (currentPage != null) {
                                    page = currentPage.copy(sections = currentPage.sections.map { current ->
                                        if (current.title == shelf.title && current.browseId == shelf.browseId) {
                                            current.copy(
                                                items = (current.items + nextPage.items).distinctBy(Innertube.Item::key),
                                                continuation = nextPage.continuation
                                            )
                                        } else current
                                    })
                                }
                            }
                        }
                    }
                }
            )
        } else if (loading) {
            ShimmerHost {
                repeat(3) { TextPlaceholder(modifier = Modifier.padding(16.dp)) }
                androidx.compose.foundation.layout.Row {
                    repeat(3) {
                        PlaylistItemPlaceholder(
                            thumbnailSizeDp = 108.dp,
                            alternative = true
                        )
                    }
                }
            }
        } else if (failed) {
            BasicText(
                text = "Couldn't load this YouTube Music category. Tap to retry.",
                style = typography.s.secondary,
                modifier = Modifier
                    .clickable { retryKey += 1 }
                    .padding(16.dp)
            )
        }
    }
    }
}
