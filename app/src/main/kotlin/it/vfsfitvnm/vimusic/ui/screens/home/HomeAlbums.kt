package it.vfsfitvnm.vimusic.ui.screens.home

import androidx.compose.foundation.layout.offset
import androidx.activity.compose.BackHandler
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.unit.dp
import it.vfsfitvnm.innertube.Innertube
import it.vfsfitvnm.innertube.models.Context
import it.vfsfitvnm.innertube.models.bodies.BrowseBody
import it.vfsfitvnm.innertube.models.bodies.ContinuationBody
import it.vfsfitvnm.innertube.models.bodies.SearchBody
import it.vfsfitvnm.innertube.requests.albumPage
import it.vfsfitvnm.innertube.requests.searchPage
import it.vfsfitvnm.innertube.utils.from
import it.vfsfitvnm.vimusic.LocalPlayerServiceBinder
import it.vfsfitvnm.vimusic.R
import it.vfsfitvnm.vimusic.ui.components.themed.Header
import it.vfsfitvnm.vimusic.ui.items.AlbumItem
import it.vfsfitvnm.vimusic.ui.items.AlbumItemPlaceholder
import it.vfsfitvnm.vimusic.ui.screens.searchresult.ItemsPage
import it.vfsfitvnm.vimusic.ui.styling.LocalAppearance
import it.vfsfitvnm.vimusic.ui.styling.px
import it.vfsfitvnm.vimusic.utils.asMediaItem
import it.vfsfitvnm.vimusic.utils.forcePlayFromBeginning
import it.vfsfitvnm.vimusic.utils.semiBold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import androidx.compose.runtime.mutableIntStateOf

private data class AlbumShelf(
    val title: String,
    val query: String,
    val key: String
)

// Keep the home shelves varied: an album shown in an earlier shelf
// is omitted from later shelves (including Trending vs Top Albums).
private fun removeDuplicateAlbumsAcrossShelves(
    shelves: List<AlbumShelf>,
    albumsByShelf: Map<String, List<Innertube.AlbumItem>>
): Map<String, List<Innertube.AlbumItem>> {
    val seenAlbumIds = mutableSetOf<String>()
    return shelves.associate { shelf ->
        val uniqueAlbums = albumsByShelf[shelf.key].orEmpty().filter { album ->
            val identity = album.info?.endpoint?.browseId ?: album.key
            seenAlbumIds.add(identity)
        }
        shelf.key to uniqueAlbums
    }
}

@ExperimentalFoundationApi
@ExperimentalAnimationApi
@Composable
fun HomeAlbums(
    homeResetKey: Int = 0,
    onAlbumClick: (String) -> Unit,
    onSearchClick: () -> Unit,
) {
    val (colorPalette, typography) = LocalAppearance.current
    val binder = LocalPlayerServiceBinder.current
    val thumbnailSizeDp = 108.dp
    val thumbnailSizePx = thumbnailSizeDp.px
    val releasePeriod = LocalDate.now().month.name.lowercase().replaceFirstChar { it.uppercase() } +
        " " + LocalDate.now().year
    val shelves = listOf(
        AlbumShelf("ALBUMS", "popular music albums", "popular"),
        AlbumShelf("NEW RELEASES", "newly released music albums $releasePeriod", "new"),
        AlbumShelf("TRENDING ALBUMS", "trending music albums this week", "trending"),
        AlbumShelf("TOP ALBUMS", "top chart most popular music albums", "top")
    )
    var refreshKey by remember { mutableIntStateOf(0) }
    var shelfAlbums by remember { mutableStateOf<Map<String, List<Innertube.AlbumItem>>>(emptyMap()) }
    var previouslyShownAlbumIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val refreshSearchPhrases = listOf("latest newly released", "new albums released this month", "recent popular new")
    val refreshSearchPhrase = refreshSearchPhrases[refreshKey.mod(refreshSearchPhrases.size)]
    var loading by remember { mutableStateOf(true) }
    var selectedShelf by remember { mutableStateOf<AlbumShelf?>(null) }
    LaunchedEffect(homeResetKey) {
        if (homeResetKey > 0) {
            selectedShelf = null
            previouslyShownAlbumIds = emptySet()
            refreshKey++
        }
    }
    val scope = rememberCoroutineScope()

    LaunchedEffect(refreshKey) {
        loading = true
        val context = Context.DefaultWeb.copy(
            client = Context.DefaultWeb.client.copy(hl = "hi", gl = "IN")
        )
        val languageQueries = listOf(
            "Hindi Bollywood music albums",
            "Marathi music albums",
            "Punjabi Tamil Telugu Bengali Kannada Malayalam Indian regional music albums",
            "English international music albums"
        )
        // Show the album shelves as soon as the first regional query returns.
        // Fetch the remaining language mixes in the background so the page does not
        // wait for all 16 network requests before displaying anything.
        val firstPaint = withContext(Dispatchers.IO) {
            coroutineScope {
                shelves.map { shelf ->
                    async {
                        val results = runCatching {
                            Innertube.searchPage(
                                body = SearchBody(
                                    context = context,
                                    query = "${languageQueries.first()} $refreshSearchPhrase ${shelf.query}",
                                    params = Innertube.SearchFilter.Album.value
                                ),
                                fromMusicShelfRendererContent = Innertube.AlbumItem::from
                            )?.getOrNull()?.items.orEmpty()
                        }.getOrDefault(emptyList())
                        shelf.key to results.distinctBy { it.key }.take(15)
                    }
                }.awaitAll().toMap()
            }
        }
        val freshFirstPaint = firstPaint.mapValues { (_, albums) ->
            albums.filterNot { (it.info?.endpoint?.browseId ?: it.key) in previouslyShownAlbumIds }
        }
        previouslyShownAlbumIds = previouslyShownAlbumIds + freshFirstPaint.values.flatten().map { it.info?.endpoint?.browseId ?: it.key }
        shelfAlbums = removeDuplicateAlbumsAcrossShelves(shelves, freshFirstPaint)
        loading = false

        // Keep the first four Hindi shelves responsive. Regional/English enrichment
        // runs one request at a time and stops as soon as a shelf has enough unique albums,
        // so background work cannot flood YouTube Music while the user opens another page.
        val mergedShelves = firstPaint.toMutableMap()
        for (shelf in shelves) {
            val initial = mergedShelves[shelf.key].orEmpty()
            if (initial.size >= 15) continue

            val additional = mutableListOf<Innertube.AlbumItem>()
            for (languageQuery in languageQueries.drop(1)) {
                val next = withContext(Dispatchers.IO) {
                    runCatching {
                        Innertube.searchPage(
                            body = SearchBody(
                                context = context,
                                query = "$languageQuery $refreshSearchPhrase ${shelf.query}",
                                params = Innertube.SearchFilter.Album.value
                            ),
                            fromMusicShelfRendererContent = Innertube.AlbumItem::from
                        )?.getOrNull()?.items.orEmpty()
                    }.getOrDefault(emptyList())
                }
                additional += next.filterNot { (it.info?.endpoint?.browseId ?: it.key) in previouslyShownAlbumIds }
                previouslyShownAlbumIds = previouslyShownAlbumIds + additional.map { it.info?.endpoint?.browseId ?: it.key }
                val combined = (initial + additional)
                    .distinctBy { it.info?.endpoint?.browseId ?: it.key }
                    .take(15)
                mergedShelves[shelf.key] = combined
                shelfAlbums = removeDuplicateAlbumsAcrossShelves(shelves, mergedShelves)
                if (combined.size >= 15) break
            }
        }
        shelfAlbums = removeDuplicateAlbumsAcrossShelves(shelves, mergedShelves)
    }

    BackHandler(enabled = selectedShelf != null) { selectedShelf = null }

    if (selectedShelf != null) {
        val shelf = selectedShelf!!
        ItemsPage(
            tag = "home/online-albums-${shelf.key}",
            itemsPageProvider = { continuation ->
                val context = Context.DefaultWeb.copy(
                    client = Context.DefaultWeb.client.copy(hl = "hi", gl = "IN")
                )
                val languageQueries = listOf(
                    "Hindi Bollywood music albums",
                    "Marathi music albums",
                    "Punjabi Tamil Telugu Bengali Kannada Malayalam Indian regional music albums",
                    "English international music albums"
                )
                val previousTokens = continuation?.split("\\u001F")
                val nextTokens = mutableListOf<String?>()
                val combined = mutableListOf<Innertube.AlbumItem>()
                val pages = coroutineScope {
                    languageQueries.mapIndexed { index, languageQuery ->
                        async {
                            val token = previousTokens?.getOrNull(index)?.takeIf { it.isNotBlank() }
                            if (continuation != null && token == null) {
                                null
                            } else if (token == null) {
                                Innertube.searchPage(
                                    body = SearchBody(
                                        context = context,
                                        query = "$languageQuery ${shelf.query}",
                                        params = Innertube.SearchFilter.Album.value
                                    ),
                                    fromMusicShelfRendererContent = Innertube.AlbumItem::from
                                )?.getOrNull()
                            } else {
                                Innertube.searchPage(
                                    body = ContinuationBody(context = context, continuation = token),
                                    fromMusicShelfRendererContent = Innertube.AlbumItem::from
                                )?.getOrNull()
                            }
                        }
                    }.awaitAll()
                }
                pages.forEach { page ->
                    combined += page?.items.orEmpty()
                    nextTokens += page?.continuation
                }
                val next = nextTokens.takeIf { it.any { token -> token != null } }
                    ?.joinToString("\\u001F") { it.orEmpty() }
                Result.success(Innertube.ItemsPage(combined.distinctBy { it.key }, next))
            },
            emptyItemsText = "No online albums found. Try Search.",
            refreshOnEnter = false,
            headerContent = {
                Column {
                    Header(title = "Albums", titleScale = 1.404f) {}
                    BasicText(
                        text = shelf.title.replaceFirstChar { it.uppercase() },
                        style = typography.m.semiBold.copy(
                            fontSize = typography.s.fontSize,
                            textAlign = TextAlign.End
                        ),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp).offset(y = (-4).dp)
                    )
                    BasicText(
                        text = "All Albums",
                        style = typography.s.semiBold.copy(
                            fontSize = typography.xxl.fontSize * 0.5616f,
                            textAlign = TextAlign.End
                        ),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp).offset(y = (-4).dp)
                    )
                }
            },
            itemContent = { album ->
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AlbumItem(
                        album = album,
                        thumbnailSizePx = 108.dp.px,
                        thumbnailSizeDp = 108.dp,
                        modifier = Modifier.weight(1f).clickable {
                            album.info?.endpoint?.browseId?.let(onAlbumClick)
                        }
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(end = 16.dp).size(38.dp)
                            .clip(CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable {
                                val albumId = album.info?.endpoint?.browseId
                                if (albumId != null) {
                                    scope.launch {
                                        val songs = withContext(Dispatchers.IO) {
                                            Innertube.albumPage(BrowseBody(browseId = albumId))
                                                ?.getOrNull()?.songsPage?.items.orEmpty()
                                        }
                                        val mediaItems = songs.map(Innertube.SongItem::asMediaItem)
                                        if (mediaItems.isNotEmpty()) {
                                            binder?.stopRadio()
                                            binder?.player?.forcePlayFromBeginning(mediaItems)
                                        }
                                    }
                                }
                            }
                    ) {
                        Image(
                            painter = painterResource(R.drawable.play),
                            contentDescription = "Play album",
                            colorFilter = ColorFilter.tint(Color.White),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            },
            itemPlaceholderContent = { AlbumItemPlaceholder(thumbnailSizeDp = 108.dp) }
        )
        return
    }

    @OptIn(ExperimentalMaterial3Api::class)
    PullToRefreshBox(
        isRefreshing = loading,
        onRefresh = {
            // Allow the refreshed response to replace the previous album set,
            // rather than filtering every already-seen album out of the new result.
            previouslyShownAlbumIds = emptySet()
            refreshKey++
        },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            stickyHeader(key = "albums-header") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colorPalette.background0)
                ) {
                    Header(title = "Albums", titleScale = 1.404f) {}
                }
            }
            items(shelves, key = { it.key }) { shelf ->
                val albums = shelfAlbums[shelf.key].orEmpty()
                Column(modifier = Modifier.fillMaxWidth()) {
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        BasicText(
                            text = shelf.title,
                            style = typography.s.semiBold,
                            modifier = Modifier.weight(1f)
                        )
                        BasicText(
                            text = "VIEW ALL",
                            style = typography.s.semiBold.copy(fontSize = typography.s.fontSize * 0.8f),
                            modifier = Modifier.clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable {
                                    selectedShelf = shelf
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                    if (albums.isEmpty() && loading) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            repeat(5) {
                                AlbumItemPlaceholder(
                                    thumbnailSizeDp = 72.dp,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            albums.take(5).forEach { album ->
                                AlbumItem(
                                    album = album,
                                    thumbnailSizePx = 72.dp.px,
                                    thumbnailSizeDp = 72.dp,
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        album.info?.endpoint?.browseId?.let(onAlbumClick)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
