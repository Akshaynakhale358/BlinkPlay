package it.vfsfitvnm.vimusic.ui.screens.searchresult

import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.vfsfitvnm.compose.persist.persist
import it.vfsfitvnm.innertube.Innertube
import it.vfsfitvnm.innertube.utils.plus
import it.vfsfitvnm.vimusic.LocalPlayerAwareWindowInsets
import it.vfsfitvnm.vimusic.ui.components.ShimmerHost
import it.vfsfitvnm.vimusic.ui.components.themed.FloatingActionsContainerWithScrollToTop
import it.vfsfitvnm.vimusic.ui.screens.browse.personalizeSongItems
import it.vfsfitvnm.vimusic.ui.screens.home.distinctSongsByIdentity
import it.vfsfitvnm.vimusic.ui.styling.LocalAppearance
import it.vfsfitvnm.vimusic.utils.center
import it.vfsfitvnm.vimusic.utils.secondary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.mutableIntStateOf

@ExperimentalAnimationApi
@ExperimentalFoundationApi
@Composable
inline fun <T : Innertube.Item> ItemsPage(
    tag: String,
    crossinline headerContent: @Composable (textButton: (@Composable () -> Unit)?) -> Unit,
    crossinline itemContent: @Composable LazyItemScope.(T) -> Unit,
    noinline itemPlaceholderContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    initialPlaceholderCount: Int = 8,
    continuationPlaceholderCount: Int = 3,
    emptyItemsText: String = "No items found",
    refreshOnEnter: Boolean = false,
    noinline itemsPageProvider: (suspend (String?) -> Result<Innertube.ItemsPage<T>?>?)? = null,
    noinline onRefresh: (() -> Unit)? = null,
) {
    val (colorPalette, typography) = LocalAppearance.current

    val updatedItemsPageProvider by rememberUpdatedState(itemsPageProvider)

    val lazyListState = rememberLazyListState()

    var itemsPage by persist<Innertube.ItemsPage<T>?>(tag)
    var isRefreshing by remember { mutableStateOf(false) }
    var hasLoadError by remember { mutableStateOf(false) }
    var retryKey by remember { mutableIntStateOf(0) }

    // A refresh can be requested while the list is scrolled deep enough that the
    // loading sentinel is no longer laid out. Return to the first page so the
    // existing loading observer sees the first-page placeholder immediately.
    LaunchedEffect(retryKey) {
        if (retryKey > 0) lazyListState.scrollToItem(0)
    }

    // Re-start loading when the artist page provider becomes available asynchronously.
    LaunchedEffect(lazyListState, itemsPageProvider != null) {
        if (refreshOnEnter) itemsPage = null

        snapshotFlow {
            Triple(
                lazyListState.layoutInfo.visibleItemsInfo.any { it.key == "loading" },
                retryKey,
                itemsPage?.continuation
            ) to (itemsPage?.items?.size ?: 0)
        }
            .collect { (loadState, _) ->
                val (shouldLoadMore, _, _) = loadState
                if (!shouldLoadMore || hasLoadError) return@collect

                val currentItemsPageProvider = updatedItemsPageProvider
                if (currentItemsPageProvider == null) {
                    isRefreshing = false
                    return@collect
                }

                val result: Result<Innertube.ItemsPage<T>?>? = try {
                    withContext(Dispatchers.IO) {
                        currentItemsPageProvider(itemsPage?.continuation)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (exception: Exception) {
                    Result.failure(exception)
                }

                if (result == null) {
                    // Keep the current page and continuation intact so the failed request can be retried.
                    hasLoadError = true
                } else {
                    result
                        .onSuccess { page ->
                            if (page == null) {
                                itemsPage = itemsPage?.copy(continuation = null)
                                    ?: Innertube.ItemsPage(null, null)
                            } else {
                                val previousContinuation = itemsPage?.continuation
                                val safePage = if (
                                    previousContinuation != null &&
                                    page.continuation == previousContinuation
                                ) page.copy(continuation = null) else page
                                val mergedPage = itemsPage?.plus(safePage) ?: safePage
                                val pageItems = mergedPage.items.orEmpty()
                                if (pageItems.isNotEmpty() && pageItems.all { it is Innertube.SongItem }) {
                                    @Suppress("UNCHECKED_CAST")
                                    val uniqueSongs = pageItems
                                        .filterIsInstance<Innertube.SongItem>()
                                        .distinctSongsByIdentity()
                                    @Suppress("UNCHECKED_CAST")
                                    val rankedSongs = personalizeSongItems(uniqueSongs) as List<T>
                                    itemsPage = mergedPage.copy(items = rankedSongs)
                                } else {
                                    itemsPage = mergedPage
                                }
                            }
                            hasLoadError = false
                        }
                        .onFailure {
                            // Preserve loaded items and the failed continuation for retry.
                            hasLoadError = true
                        }
                }
                isRefreshing = false
            }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            if (!isRefreshing) {
                isRefreshing = true
                hasLoadError = false
                itemsPage = null
                retryKey += 1
                onRefresh?.invoke()
            }
        },
        modifier = Modifier.fillMaxSize()
    ) {
        Box {
        LazyColumn(
            state = lazyListState,
            contentPadding = LocalPlayerAwareWindowInsets.current
                .only(WindowInsetsSides.Vertical + WindowInsetsSides.End).asPaddingValues(),
            modifier = modifier
                .fillMaxSize()
        ) {
            stickyHeader(
                key = "header",
                contentType = "header",
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colorPalette.background0)
                ) {
                    headerContent(null)
                }
            }

            items(
                items = itemsPage?.items ?: emptyList(),
                key = Innertube.Item::key,
                itemContent = itemContent
            )

            if (itemsPage != null && itemsPage?.items.isNullOrEmpty()) {
                item(key = "empty") {
                    BasicText(
                        text = emptyItemsText,
                        style = typography.xs.secondary.center,
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 32.dp)
                            .fillMaxWidth()
                    )
                }
            }

            if (!(itemsPage != null && itemsPage?.continuation == null)) {
                item(key = "loading") {
                    if (hasLoadError) {
                        BasicText(
                            text = "Loading failed. Tap to retry.",
                            style = typography.xs.secondary.center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    hasLoadError = false
                                    isRefreshing = true
                                    retryKey += 1
                                }
                                .padding(horizontal = 16.dp, vertical = 24.dp)
                        )
                    } else {
                        val isFirstLoad = itemsPage?.items.isNullOrEmpty()
                        ShimmerHost(
                            modifier = Modifier
                                .run {
                                    if (isFirstLoad) fillParentMaxSize() else this
                                }
                        ) {
                            repeat(if (isFirstLoad) initialPlaceholderCount else continuationPlaceholderCount) {
                                itemPlaceholderContent()
                            }
                        }
                    }
                }
            }
        }

        FloatingActionsContainerWithScrollToTop(lazyListState = lazyListState)
        }
    }
}
