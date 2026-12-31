package it.vfsfitvnm.innertube.models

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * MetroList-compatible two-row renderer used by Home and Explore shelves.
 * Unknown optional renderer fields must not cause the entire card to be discarded.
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

    // MetroList treats both watch and watch-playlist endpoints as playable rows.
    val isSong: Boolean
        get() = navigationEndpoint?.let {
            it.watchEndpoint != null || it.watchPlaylistEndpoint != null
        } == true

    val isPlaylist: Boolean
        get() = pageType == "MUSIC_PAGE_TYPE_PLAYLIST"

    val isAlbum: Boolean
        get() = pageType == "MUSIC_PAGE_TYPE_ALBUM" ||
            pageType == "MUSIC_PAGE_TYPE_AUDIOBOOK"

    val isArtist: Boolean
        get() = pageType == "MUSIC_PAGE_TYPE_ARTIST" ||
            pageType == "MUSIC_PAGE_TYPE_LIBRARY_ARTIST"

    val isPodcast: Boolean
        get() = pageType == "MUSIC_PAGE_TYPE_PODCAST_SHOW_DETAIL_PAGE"

    val isUserChannel: Boolean
        get() = pageType == "MUSIC_PAGE_TYPE_USER_CHANNEL"

    val isEpisode: Boolean
        get() = pageType == "MUSIC_PAGE_TYPE_NON_MUSIC_AUDIO_TRACK_PAGE"

    val musicVideoType: String?
        get() = navigationEndpoint?.musicVideoType
}
