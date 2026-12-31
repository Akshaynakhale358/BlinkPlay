/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.metrolist.music.R

@Immutable
sealed class Screens(
    @StringRes val titleId: Int,
    @DrawableRes val iconIdInactive: Int,
    @DrawableRes val iconIdActive: Int,
    val route: String,
) {
    object Home : Screens(
        titleId = R.string.home,
        iconIdInactive = R.drawable.home_outlined,
        iconIdActive = R.drawable.home_filled,
        route = "home"
    )

    object Search : Screens(
        titleId = R.string.search,
        iconIdInactive = R.drawable.search,
        iconIdActive = R.drawable.search,
        route = "search_input"
    )

    object Songs : Screens(
        titleId = R.string.filter_songs,
        iconIdInactive = R.drawable.music_note,
        iconIdActive = R.drawable.music_note,
        route = "songs"
    )

    object Albums : Screens(
        titleId = R.string.filter_albums,
        iconIdInactive = R.drawable.album,
        iconIdActive = R.drawable.album,
        route = "albums"
    )

    object Artists : Screens(
        titleId = R.string.filter_artists,
        iconIdInactive = R.drawable.artist,
        iconIdActive = R.drawable.artist,
        route = "artists"
    )

    object Playlists : Screens(
        titleId = R.string.filter_playlists,
        iconIdInactive = R.drawable.playlist_play,
        iconIdActive = R.drawable.playlist_play,
        route = "playlists"
    )

    object Podcasts : Screens(
        titleId = R.string.filter_podcasts,
        iconIdInactive = R.drawable.music_note,
        iconIdActive = R.drawable.music_note,
        route = "podcasts"
    )

    object ListenTogether : Screens(
        titleId = R.string.together,
        iconIdInactive = R.drawable.group_outlined,
        iconIdActive = R.drawable.group_filled,
        route = "listen_together"
    )

    object Library : Screens(
        titleId = R.string.filter_library,
        iconIdInactive = R.drawable.library_music_outlined,
        iconIdActive = R.drawable.library_music_filled,
        route = "library"
    )

    companion object {
        val MainScreens = listOf(Home, Search, Songs, Albums, Artists, Playlists, Podcasts)
    }
}
