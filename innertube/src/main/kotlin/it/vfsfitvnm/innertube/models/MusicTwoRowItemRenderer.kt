package it.vfsfitvnm.innertube.models

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * MetroList-compatible two-row renderer.
 * YouTube Music uses this renderer for songs, videos, albums, playlists,
 * artists, podcasts, user channels and episodes in Home/Explore shelves.
 */
@Serializable
data class MusicTwoRowItemRenderer(
    val navigationEndpoint: NavigationEndpoint? = null,
    val thumbnailRenderer: ThumbnailRenderer? = null,
    val title: Runs? = null,
    val subtitle: Runs? = null,
    val subtitleBadges: List<JsonElement>? = null,
    val menu: JsonElement? = null,
    val thumbnailOverlay: JsonElement? = null,
) {
    private val pageType: String?
        get() = navigationEndpoint?.browseEndpoint?.type

    val isSong: Boolean
        get() = navigationEndpoint?.watchEndpoint?.videoId?.isNotBlank() == true

    val isPlaylist: Boolean
        get() = pageType == "MUSIC_PAGE_TYPE_PLAYLIST"

    val isAlbum: Boolean
        get() = pageType == "MUSIC_PAGE_TYPE_ALBUM" ||
            pageType == "MUSIC_PAGE_TYPE_AUDIOBOOK"

    val isArtist: Boolean
        get() = pageType == "MUSIC_PAGE_TYPE_ARTIST"

    val isPodcast: Boolean
        get() = pageType == "MUSIC_PAGE_TYPE_PODCAST_SHOW_DETAIL_PAGE"

    val isUserChannel: Boolean
        get() = pageType == "MUSIC_PAGE_TYPE_USER_CHANNEL"

    val isEpisode: Boolean
        get() = pageType == "MUSIC_PAGE_TYPE_NON_MUSIC_AUDIO_TRACK_PAGE"

    val musicVideoType: String?
        get() = navigationEndpoint?.musicVideoType
}
