package it.vfsfitvnm.vimusic.ui.screens.home

import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import it.vfsfitvnm.compose.persist.PersistMapCleanup
import it.vfsfitvnm.compose.routing.RouteHandler
import it.vfsfitvnm.compose.routing.defaultStacking
import it.vfsfitvnm.compose.routing.defaultStill
import it.vfsfitvnm.compose.routing.defaultUnstacking
import it.vfsfitvnm.compose.routing.isStacking
import it.vfsfitvnm.compose.routing.isUnknown
import it.vfsfitvnm.compose.routing.isUnstacking
import it.vfsfitvnm.vimusic.Database
import it.vfsfitvnm.vimusic.enums.BuiltInPlaylist
import it.vfsfitvnm.vimusic.R
import it.vfsfitvnm.vimusic.models.SearchQuery
import it.vfsfitvnm.vimusic.query
import it.vfsfitvnm.vimusic.ui.components.themed.Scaffold
import it.vfsfitvnm.vimusic.ui.components.themed.PrimaryButton
import it.vfsfitvnm.vimusic.ui.components.themed.MiniPlayerActionButton
import it.vfsfitvnm.vimusic.ui.screens.albumRoute
import it.vfsfitvnm.vimusic.ui.screens.artistRoute
import it.vfsfitvnm.vimusic.ui.screens.builtInPlaylistRoute
import it.vfsfitvnm.vimusic.ui.screens.builtinplaylist.BuiltInPlaylistScreen
import it.vfsfitvnm.vimusic.ui.screens.globalRoutes
import it.vfsfitvnm.vimusic.ui.screens.localPlaylistRoute
import it.vfsfitvnm.vimusic.ui.screens.localplaylist.LocalPlaylistScreen
import it.vfsfitvnm.vimusic.ui.screens.playlistRoute
import it.vfsfitvnm.vimusic.ui.screens.search.SearchScreen
import it.vfsfitvnm.vimusic.ui.screens.searchResultRoute
import it.vfsfitvnm.vimusic.ui.screens.searchRoute
import it.vfsfitvnm.vimusic.ui.screens.searchresult.SearchResultScreen
import it.vfsfitvnm.vimusic.ui.screens.settings.SettingsScreen
import it.vfsfitvnm.vimusic.ui.screens.settingsRoute
import it.vfsfitvnm.vimusic.utils.homeScreenTabIndexKey
import it.vfsfitvnm.vimusic.utils.pauseSearchHistoryKey
import it.vfsfitvnm.vimusic.utils.preferences
import it.vfsfitvnm.vimusic.utils.rememberPreference

@ExperimentalFoundationApi
@ExperimentalAnimationApi
@Composable
fun HomeScreen(onPlaylistUrl: (String) -> Unit) {
    val saveableStateHolder = rememberSaveableStateHolder()

    PersistMapCleanup("home/")

    RouteHandler(
        listenToGlobalEmitter = true,
        transitionSpec = {
            when {
                isStacking -> defaultStacking
                isUnstacking -> defaultUnstacking
                isUnknown -> when {
                    initialState.route == searchRoute && targetState.route == searchResultRoute -> defaultStacking
                    initialState.route == searchResultRoute && targetState.route == searchRoute -> defaultUnstacking
                    else -> defaultStill
                }

                else -> defaultStill
            }
        }
    ) {
        globalRoutes()

        settingsRoute {
            SettingsScreen()
        }

        localPlaylistRoute { playlistId ->
            LocalPlaylistScreen(
                playlistId = playlistId ?: error("playlistId cannot be null")
            )
        }

        builtInPlaylistRoute { builtInPlaylist ->
            BuiltInPlaylistScreen(
                builtInPlaylist = builtInPlaylist
            )
        }

        searchResultRoute { query ->
            SearchResultScreen(
                query = query,
                onSearchAgain = {
                    searchRoute(query)
                }
            )
        }

        searchRoute { initialTextInput ->
            val context = LocalContext.current

            SearchScreen(
                initialTextInput = initialTextInput,
                onSearch = { query ->
                    pop()
                    searchResultRoute(query)

                    if (!context.preferences.getBoolean(pauseSearchHistoryKey, false)) {
                        query {
                            Database.insert(SearchQuery(query = query))
                        }
                    }
                },
                onViewPlaylist = onPlaylistUrl,
                onViewArtist = { browseId -> pop(); artistRoute(browseId) },
                onViewAlbum = { browseId -> pop(); albumRoute(browseId) },
                onViewPlaylistId = { browseId -> pop(); playlistRoute(browseId) }
            )
        }

        host {
            val quickPicksHomeResetKey = remember { mutableStateOf(0) }
            val songsHomeResetKey = remember { mutableStateOf(0) }
            val albumsHomeResetKey = remember { mutableStateOf(0) }
            val artistsHomeResetKey = remember { mutableStateOf(0) }
            val podcastHomeResetKey = remember { mutableStateOf(0) }
            val (tabIndex, saveTabChanged) = rememberPreference(
                homeScreenTabIndexKey,
                defaultValue = 0
            )

            // Keep already-open non-podcast tabs composed so their loaded data and
            // scroll positions stay in memory when switching navigation tabs.
            // Podcast remains lifecycle-identical and is composed only while selected.
            val visitedHomeTabs = remember { mutableStateOf(setOf(tabIndex).filter { it != 5 }.toSet()) }

            Scaffold(
                topIconButtonId = R.drawable.equalizer,
                onTopIconButtonClick = { settingsRoute() },
                tabIndex = tabIndex,
                onTabChanged = { newIndex ->
                    if (newIndex == tabIndex) {
                        when (newIndex) {
                            0 -> quickPicksHomeResetKey.value += 1
                            1 -> songsHomeResetKey.value += 1
                            3 -> albumsHomeResetKey.value += 1
                            4 -> artistsHomeResetKey.value += 1
                            5 -> podcastHomeResetKey.value += 1
                        }
                    } else {
                        if (newIndex == 5) podcastHomeResetKey.value += 1
                        else visitedHomeTabs.value = visitedHomeTabs.value + newIndex
                        saveTabChanged(newIndex)
                    }
                },
                tabColumnContent = { Item ->
                    Item(0, "Quick Picks", R.drawable.sparkles)
                    Item(1, "Songs", R.drawable.musical_notes)
                    Item(3, "Albums", R.drawable.disc)
                    Item(4, "Artists", R.drawable.person)
                    Item(5, "Podcast", R.drawable.disc)
                    Item(2, "Playlists", R.drawable.playlist)
                },
                bottomContent = {
                    Spacer(modifier = Modifier.height(12.dp))
                    PrimaryButton(
                        modifier = Modifier.size(48.dp),
                        iconId = R.drawable.search,
                        onClick = { searchRoute("") },
                        transparentBackground = true,
                        circle = true
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    MiniPlayerActionButton(modifier = Modifier.size(48.dp), circle = true)
                    Spacer(modifier = Modifier.height(8.dp))
                }
            ) { currentTabIndex ->
                Box(modifier = Modifier.fillMaxSize()) {
                    visitedHomeTabs.value.forEach { tab ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = if (currentTabIndex == tab) 1f else 0f }
                                .zIndex(if (currentTabIndex == tab) 1f else 0f)
                        ) {
                            saveableStateHolder.SaveableStateProvider(key = tab) {
                                when (tab) {
                                    0 -> QuickPicks(
                                        homeResetKey = quickPicksHomeResetKey.value,
                                        onAlbumClick = { albumRoute(it) },
                                        onArtistClick = { artistRoute(it) },
                                        onPlaylistClick = { playlistRoute(it) },
                                        onSearchClick = { searchRoute("") }
                                    )

                                    1 -> HomeSongs(
                                        homeResetKey = songsHomeResetKey.value,
                                        onSearchClick = { searchRoute("") },
                                        onPlaylistClick = { playlistRoute(it) }
                                    )

                                    2 -> HomePlaylists(
                                        onBuiltInPlaylist = { builtInPlaylistRoute(it) },
                                        onPlaylistClick = { localPlaylistRoute(it.id) },
                                        onSearchClick = { searchRoute("") }
                                    )

                                    3 -> HomeAlbums(
                                        homeResetKey = albumsHomeResetKey.value,
                                        onAlbumClick = { albumRoute(it) },
                                        onSearchClick = { searchRoute("") }
                                    )

                                    4 -> HomeArtistList(
                                        homeResetKey = artistsHomeResetKey.value,
                                        onArtistClick = { artistRoute(it) },
                                        onSearchClick = { searchRoute("") }
                                    )
                                }
                            }
                        }
                    }

                    if (currentTabIndex == 5) {
                        key(podcastHomeResetKey.value) {
                            PodcastScreen(homeResetKey = podcastHomeResetKey.value)
                        }
                    }
                }
            }
        }
    }
}
