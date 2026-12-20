package it.vfsfitvnm.vimusic.ui.screens.home

import androidx.compose.foundation.layout.offset
import androidx.activity.compose.BackHandler
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import it.vfsfitvnm.innertube.Innertube
import it.vfsfitvnm.innertube.models.Context
import it.vfsfitvnm.innertube.models.bodies.ContinuationBody
import it.vfsfitvnm.innertube.models.bodies.SearchBody
import it.vfsfitvnm.innertube.requests.searchPage
import it.vfsfitvnm.innertube.utils.from
import it.vfsfitvnm.vimusic.LocalPlayerAwareWindowInsets
import it.vfsfitvnm.vimusic.LocalPlayerServiceBinder
import it.vfsfitvnm.vimusic.ui.components.LocalMenuState
import it.vfsfitvnm.vimusic.ui.components.themed.Header
import it.vfsfitvnm.vimusic.ui.components.themed.NonQueuedMediaItemMenu
import it.vfsfitvnm.vimusic.ui.items.SongItem
import it.vfsfitvnm.vimusic.ui.items.SongItemPlaceholder
import it.vfsfitvnm.vimusic.ui.screens.browse.personalizeSongItems
import it.vfsfitvnm.vimusic.ui.screens.searchresult.ItemsPage
import it.vfsfitvnm.vimusic.ui.styling.Dimensions
import it.vfsfitvnm.vimusic.ui.styling.LocalAppearance
import it.vfsfitvnm.vimusic.ui.styling.px
import it.vfsfitvnm.vimusic.utils.asMediaItem
import it.vfsfitvnm.vimusic.utils.forcePlay
import it.vfsfitvnm.vimusic.utils.forcePlayFromBeginning
import it.vfsfitvnm.vimusic.utils.secondary
import it.vfsfitvnm.vimusic.utils.semiBold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.runtime.mutableIntStateOf

private data class HomeSongCategory(val name: String, val query: String)

private val homeSongCategories = listOf(
    HomeSongCategory("Workout", "gym workout running fitness motivation high energy songs"),
    HomeSongCategory("Feel Good", "happy uplifting positive feel good mood songs"),
    HomeSongCategory("Romance", "romantic love songs Bollywood romance"),
    HomeSongCategory("Energetic", "fast beat high energy energetic dance songs"),
    HomeSongCategory("Relax", "calm relaxing chill soft acoustic songs"),
    HomeSongCategory("Commute", "road trip driving travel commute music songs"),
    HomeSongCategory("Sad", "sad heartbreak emotional melancholy songs"),
    HomeSongCategory("Focus", "study focus concentration instrumental background music"),
    HomeSongCategory("Sleep", "sleep peaceful soft ambient lullaby music"),
    HomeSongCategory("Party", "party dance celebration upbeat hit songs")
)

private fun homeSongsDailySeed(): Int {
    val calendar = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Kolkata"))
    return calendar.get(java.util.Calendar.YEAR) * 366 + calendar.get(java.util.Calendar.DAY_OF_YEAR)
}

private fun <T> dailyRotate(items: List<T>, seed: Int): List<T> {
    if (items.size < 2) return items
    val offset = Math.floorMod(seed, items.size)
    return items.drop(offset) + items.take(offset)
}

/** Keeps category matches ahead without deleting valid songs returned by the source. */
private fun prioritizeHomeCategorySongs(
    category: HomeSongCategory,
    songs: List<Innertube.SongItem>,
): List<Innertube.SongItem> {
    val terms = category.query.lowercase()
        .split(Regex("[^a-z0-9]+"))
        .filter { it.length >= 3 && it !in setOf("songs", "song", "music", "indian", "hindi", "bollywood") }
    return songs.withIndex().sortedWith(
        compareByDescending<IndexedValue<Innertube.SongItem>> { indexed ->
            val metadata = (indexed.value.info?.name.orEmpty() + " " +
                indexed.value.authors.orEmpty().joinToString(" ") { it.name.orEmpty() }).lowercase()
            terms.count(metadata::contains)
        }.thenBy { it.index }
    ).map { it.value }
}


private fun String?.toHomeDurationSeconds(): Int {
    if (this.isNullOrBlank()) return 0
    val parts = trim().split(":")
    if (parts.size !in 2..3 || parts.any { it.isBlank() || it.toIntOrNull() == null }) return 0
    val values = parts.map { it.toInt() }
    if (values.drop(1).any { it !in 0..59 } || values.first() < 0) return 0
    return values.fold(0) { total, part -> total * 60 + part }
}

private fun filterHomeSongCategory(
    category: HomeSongCategory,
    songs: List<Innertube.SongItem>
): List<Innertube.SongItem> {
    val commonBlocked = listOf(
        "shorts", "#shorts", "status video", "whatsapp status", "teaser", "trailer",
        "promo", "highlights", "karaoke", "reaction", "review"
    )
    val categoryBlocked = when (category.name) {
        "Workout" -> listOf("sleep music", "lullaby", "meditation", "sad songs", "heartbreak")
        "Feel Good" -> listOf("sad songs", "heartbreak", "sleep music", "lullaby")
        "Romance" -> listOf("workout", "gym mix", "party mix", "devotional", "bhajan")
        "Energetic" -> listOf("sleep music", "lullaby", "meditation", "sad songs")
        "Relax" -> listOf("party mix", "workout mix", "hardstyle", "heavy metal")
        "Commute" -> listOf("sleep music", "lullaby", "meditation")
        "Sad" -> listOf("party mix", "dance mix", "workout", "celebration")
        "Focus" -> listOf("party mix", "dance mix", "karaoke", "remix")
        "Sleep" -> listOf("party mix", "dance mix", "workout", "energetic mix")
        "Party" -> listOf("sleep music", "lullaby", "meditation", "sad songs", "heartbreak")
        else -> emptyList()
    }
    return songs.distinctSongsByIdentity().filter { song ->
        val metadata = (song.info?.name.orEmpty() + " " +
            song.authors.orEmpty().joinToString(" ") { it.name.orEmpty() }).lowercase()
        val validDuration = song.durationText.toHomeDurationSeconds() > 0
        validDuration && commonBlocked.none(metadata::contains) &&
            listOf("podcast", "episode").none(metadata::contains) &&
            categoryBlocked.none(metadata::contains)
    }
}

private suspend fun fetchHomeSongCategory(
    category: HomeSongCategory,
    continuation: String?,
    dailySeed: Int,
    refreshToken: Int = 0,
    excludedIdentities: Set<String> = emptySet()
): Result<Innertube.ItemsPage<Innertube.SongItem>?>? {
    val context = Context.DefaultWeb.copy(client = Context.DefaultWeb.client.copy(hl = "hi", gl = "IN"))
    val songRefreshTerms = listOf("latest", "new songs", "popular hits", "trending songs")
    val query = "Hindi Bollywood songs ${category.query} ${songRefreshTerms[Math.floorMod(refreshToken, songRefreshTerms.size)]}"
    val filter = Innertube.SearchFilter.Song.value
    val result = if (continuation == null) {
        Innertube.searchPage(
            body = SearchBody(context = context, query = query, params = filter),
            fromMusicShelfRendererContent = { content -> Innertube.SongItem.from(content) }
        )
    } else {
        Innertube.searchPage(
            body = ContinuationBody(context = context, continuation = continuation),
            fromMusicShelfRendererContent = { content -> Innertube.SongItem.from(content) }
        )
    }
    return result?.map { page ->
        if (page != null) {
            val uniqueSongs = filterHomeSongCategory(category, page.items.orEmpty())
                .filter { songDuplicateIdentity(it) !in excludedIdentities }
                .distinctSongsByIdentity()
            val categoryRanked = prioritizeHomeCategorySongs(category, uniqueSongs)
            val personalized = personalizeSongItems(categoryRanked)
            page.copy(
                items = if (continuation == null) dailyRotate(personalized, dailySeed)
                else personalized
            )
        } else page
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalAnimationApi::class)
@Composable
fun HomeSongs(homeResetKey: Int = 0, onSearchClick: () -> Unit, onPlaylistClick: (String) -> Unit) {
    val (palette, typography) = LocalAppearance.current
    val binder = LocalPlayerServiceBinder.current
    val menuState = LocalMenuState.current
    val thumbnailSizeDp = Dimensions.thumbnails.song
    val thumbnailSizePx = thumbnailSizeDp.px
    var dailySeed by remember { mutableIntStateOf(homeSongsDailySeed()) }

    // Refresh the category cards automatically at midnight in India time.
    LaunchedEffect(Unit) {
        while (true) {
            val dayMillis = 86_400_000L
            val indiaOffsetMillis = 19_800_000L
            val indiaNow = System.currentTimeMillis() + indiaOffsetMillis
            delay(dayMillis - (indiaNow % dayMillis))
            dailySeed = homeSongsDailySeed()
        }
    }
    var selectedCategory by remember { mutableStateOf<HomeSongCategory?>(null) }
    LaunchedEffect(homeResetKey) { if (homeResetKey > 0) selectedCategory = null }
    var refreshToken by remember { mutableIntStateOf(0) }
    var isRefreshing by remember { mutableStateOf(false) }
    var loadedCategorySongs by remember { mutableStateOf<Map<String, List<Innertube.SongItem>>>(emptyMap()) }

    // One song identity can belong to only the first matching Songs category.
    // Keep the category priority in the same order as the page.
    val uniqueCategorySongs = remember(loadedCategorySongs) {
        val claimed = mutableSetOf<String>()
        homeSongCategories.mapNotNull { category ->
            loadedCategorySongs[category.name]?.let { songs ->
                category.name to songs.filter { claimed.add(songDuplicateIdentity(it)) }
            }
        }.toMap()
    }

    LaunchedEffect(refreshToken) {
        if (refreshToken > 0) {
            // Let visible cards finish their fresh search requests before ending the indicator.
            delay(1400)
            isRefreshing = false
        }
    }

    BackHandler(enabled = selectedCategory != null) { selectedCategory = null }

    fun playSong(song: Innertube.SongItem) {
        binder?.stopRadio()
        binder?.player?.forcePlay(song.asMediaItem)
        binder?.setupRadio(song.info?.endpoint)
    }

    fun playBundle(songs: List<Innertube.SongItem>) {
        val mediaItems = songs.map { it.asMediaItem }
        if (mediaItems.isNotEmpty()) {
            binder?.stopRadio()
            binder?.player?.forcePlayFromBeginning(mediaItems)
        }
    }

    if (selectedCategory != null) {
        val category = selectedCategory!!
        ItemsPage(
            tag = "home/category-songs-${category.name}",
            itemsPageProvider = { continuation ->
                val excluded = loadedCategorySongs
                    .filterKeys { it != category.name }
                    .values.flatten()
                    .map(::songDuplicateIdentity).toSet()
                fetchHomeSongCategory(category, continuation, dailySeed, refreshToken, excluded)
            },
            emptyItemsText = "No songs found for this category. Pull down to retry.",
            // Keep the last loaded category page when navigating away and back.
            // Pull-to-refresh remains available for an explicit fresh request.
            refreshOnEnter = false,
            headerContent = {
                Column {
                    Header(title = "Songs", titleScale = 1.404f)
                    BasicText(
                        text = category.name,
                        style = typography.m.semiBold.copy(
                            fontSize = typography.s.fontSize,
                            textAlign = TextAlign.End
                        ),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp).offset(y = (-4).dp)
                    )
                    BasicText(
                        text = "All Songs",
                        style = typography.s.semiBold.copy(
                            fontSize = typography.xxl.fontSize * 0.5616f,
                            textAlign = TextAlign.End
                        ),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp).offset(y = (-4).dp)
                    )
                }
            },
            itemContent = { song ->
                SongItem(
                    song = song,
                    thumbnailSizePx = thumbnailSizePx,
                    thumbnailSizeDp = thumbnailSizeDp,
                    modifier = Modifier.combinedClickable(
                        onLongClick = {
                            menuState.display {
                                NonQueuedMediaItemMenu(onDismiss = menuState::hide, mediaItem = song.asMediaItem)
                            }
                        },
                        onClick = { playSong(song) }
                    )
                )
            },
            itemPlaceholderContent = { SongItemPlaceholder(thumbnailSizeDp = thumbnailSizeDp) }
        )
        return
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
      Column(modifier = Modifier.fillMaxSize().background(palette.background0)) {
        Header(title = "Songs", titleScale = 1.404f)
        LazyColumn(
            contentPadding = LocalPlayerAwareWindowInsets.current
                .only(WindowInsetsSides.Bottom)
                .asPaddingValues()
        ) {
            items(homeSongCategories, key = { it.name }) { category ->
                HomeSongCategoryCard(
                    category = category,
                    dailySeed = dailySeed,
                    refreshToken = refreshToken,
                    songsOverride = uniqueCategorySongs[category.name],
                    onSongsLoaded = { name, songs ->
                        loadedCategorySongs = loadedCategorySongs + (name to songs)
                    },
                    thumbnailSizeDp = thumbnailSizeDp,
                    thumbnailSizePx = thumbnailSizePx,
                    onViewAll = { selectedCategory = category },
                    onSongClick = ::playSong,
                    onPlayBundle = ::playBundle,
                    onSongLongClick = { song ->
                        menuState.display {
                            NonQueuedMediaItemMenu(onDismiss = menuState::hide, mediaItem = song.asMediaItem)
                        }
                    }
                )
            }
        }
      }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeSongCategoryCard(
    category: HomeSongCategory,
    dailySeed: Int,
    refreshToken: Int,
    songsOverride: List<Innertube.SongItem>?,
    onSongsLoaded: (String, List<Innertube.SongItem>) -> Unit,
    thumbnailSizeDp: androidx.compose.ui.unit.Dp,
    thumbnailSizePx: Int,
    onViewAll: () -> Unit,
    onSongClick: (Innertube.SongItem) -> Unit,
    onPlayBundle: (List<Innertube.SongItem>) -> Unit,
    onSongLongClick: (Innertube.SongItem) -> Unit
) {
    val (_, typography) = LocalAppearance.current
    var songs by remember(category.name, dailySeed) { mutableStateOf<List<Innertube.SongItem>?>(null) }
    var failed by remember(category.name, dailySeed) { mutableStateOf(false) }
    var retryKey by remember(category.name, dailySeed) { mutableIntStateOf(0) }

    LaunchedEffect(category, dailySeed, refreshToken, retryKey) {
        failed = false

        // Paint the first useful response immediately. Do not make the user wait
        // for several sequential search requests before showing any songs.
        val firstPage = withContext(Dispatchers.IO) {
            runCatching {
                fetchHomeSongCategory(category, null, dailySeed, refreshToken)
            }.getOrNull()
        }
        val firstSongs = firstPage?.getOrNull()?.items.orEmpty()
            .distinctSongsByIdentity()
            .take(20)
        songs = firstSongs
        onSongsLoaded(category.name, firstSongs)

        // Enrich a short first response in the background; the first songs remain
        // visible while the additional request is running.
        if (firstSongs.size < 8) {
            val collected = firstSongs.toMutableList()
            for (attempt in 1 until 3) {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        fetchHomeSongCategory(category, null, dailySeed, refreshToken + attempt)
                    }.getOrNull()
                }
                collected += result?.getOrNull()?.items.orEmpty()
                val merged = collected.distinctSongsByIdentity().take(20)
                songs = merged
                onSongsLoaded(category.name, merged)
                if (merged.size >= 8) break
            }
        }
        failed = songs.isNullOrEmpty()
    }

    val visibleSongs = songsOverride ?: songs
    val categoryArtwork = visibleSongs.orEmpty().takeIf { it.isNotEmpty() }?.let { available ->
        // Rotate the category banner on each refresh; never reuse the first visible song artwork by default.
        val artworkIndex = Math.floorMod(dailySeed + category.name.hashCode() + refreshToken, available.size)
        available[artworkIndex].thumbnail?.size(320)
    }

    BasicText(
        text = category.name.uppercase(),
        style = typography.s.semiBold,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 8.dp, bottom = 4.dp)
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 7.dp)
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
                .clickable { visibleSongs?.firstOrNull()?.let(onSongClick) }
        ) {
            AsyncImage(
                model = categoryArtwork,
                contentDescription = category.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.48f))
                    .padding(14.dp),
                verticalArrangement = Arrangement.Bottom
            ) {
                BasicText(text = "UPDATED DAILY", style = typography.xs.secondary,
                    modifier = Modifier.padding(top = 4.dp))
                BasicText(
                    text = "▶  PLAY BUNDLE",
                    style = typography.xs.semiBold,
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.18f))
                        .clickable { onPlayBundle(visibleSongs.orEmpty()) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }

        when {
            visibleSongs == null -> repeat(3) { SongItemPlaceholder(thumbnailSizeDp = 64.dp) }
            failed || visibleSongs.isNullOrEmpty() -> BasicText(
                text = "Could not load. Tap to retry.",
                style = typography.xs.secondary,
                modifier = Modifier.fillMaxWidth().clickable { retryKey += 1 }.padding(vertical = 18.dp)
            )
            else -> visibleSongs.orEmpty().take(3).forEach { song ->
                SongItem(
                    song = song,
                    thumbnailSizePx = 64.dp.px,
                    thumbnailSizeDp = 64.dp,
                    modifier = Modifier.fillMaxWidth().combinedClickable(
                        onLongClick = { onSongLongClick(song) },
                        onClick = { onSongClick(song) }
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
