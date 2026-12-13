@file:Suppress("UnsafeOptInUsageError")

package it.vfsfitvnm.vimusic.utils

import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.format.DateUtils
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import it.vfsfitvnm.innertube.Innertube
import it.vfsfitvnm.innertube.models.bodies.ContinuationBody
import it.vfsfitvnm.innertube.requests.playlistPage
import it.vfsfitvnm.innertube.utils.plus
import it.vfsfitvnm.vimusic.models.Song

val Innertube.SongItem.asMediaItem: MediaItem
    get() = MediaItem.Builder()
        .setMediaId(key)
        .setUri(key)
        .setCustomCacheKey(key)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(info?.name)
                .setArtist(authors?.joinToString("") { it.name ?: "" })
                .setAlbumTitle(album?.name)
                .setArtworkUri(thumbnail?.url?.toUri())
                .setExtras(
                    Bundle().apply {
                        putString("albumId", album?.endpoint?.browseId)
                        putString("durationText", durationText)
                        putStringArrayList("artistNames", authors?.filter { it.endpoint != null }?.mapNotNull { it.name }?.let { ArrayList(it) })
                        putStringArrayList("artistIds", authors?.mapNotNull { it.endpoint?.browseId }?.let { ArrayList(it) })
                    }
                )
                .build()
        )
        .build()

val Innertube.VideoItem.asMediaItem: MediaItem
    get() = MediaItem.Builder()
        .setMediaId(key)
        .setUri(key)
        .setCustomCacheKey(key)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(info?.name)
                .setArtist(authors?.joinToString("") { it.name ?: "" })
                .setArtworkUri(thumbnail?.url?.toUri())
                .setExtras(
                    Bundle().apply {
                        putString("durationText", durationText)
                        putStringArrayList("artistNames", if (isOfficialMusicVideo) authors?.filter { it.endpoint != null }?.mapNotNull { it.name }?.let { ArrayList(it) } else null)
                        putStringArrayList("artistIds", if (isOfficialMusicVideo) authors?.mapNotNull { it.endpoint?.browseId }?.let { ArrayList(it) } else null)
                    }
                )
                .build()
        )
        .build()

val Song.asMediaItem: MediaItem
    get() = MediaItem.Builder()
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artistsText)
                .setArtworkUri(thumbnailUrl?.toUri())
                .setExtras(
                    Bundle().apply { putString("durationText", durationText) }
                )
                .build()
        )
        .setMediaId(id)
        .setUri(id)
        .setCustomCacheKey(id)
        .build()

/**
 * YouTube hands back thumbnails already sized for a phone list -- typically 60 or 120 pixels --
 * with the size baked into directives after the '=' in the URL. Those directives are replaced
 * rather than appended to, so a URL that has been through here before does not accumulate them.
 */
fun String?.thumbnail(size: Int): String? {
    val url = this ?: return null
    return if (GoogleImageHosts.any(url::startsWith)) {
        "${url.substringBefore('=')}=w$size-h$size-l90-rj"
    } else url
}

// yt3.googleusercontent.com is the host YouTube actually returns now; leaving it out meant
// every thumbnail was served at its original 60px and upscaled by whatever displayed it.
private val GoogleImageHosts = listOf(
    "https://lh3.googleusercontent.com",
    "https://yt3.googleusercontent.com",
    "https://yt3.ggpht.com",
    "https://music.youtube.com/image"
)

fun Uri?.thumbnail(size: Int): Uri? {
    return toString().thumbnail(size)?.toUri()
}

fun formatAsDuration(millis: Long) = DateUtils.formatElapsedTime(millis / 1000).removePrefix("0")

suspend fun Result<Innertube.PlaylistOrAlbumPage>.completed(): Result<Innertube.PlaylistOrAlbumPage>? {
    var playlistPage = getOrNull() ?: return null
    val seenContinuations = mutableSetOf<String>()
    var loadedPages = 0

    // Guard against a repeated continuation token or a malformed endless playlist response.
    // A very large playlist can still load, but one request can never trap the player forever.
    while (playlistPage.songsPage?.continuation != null && loadedPages < 100) {
        val continuation = playlistPage.songsPage?.continuation ?: break
        if (!seenContinuations.add(continuation)) break

        val otherPlaylistPageResult =
            Innertube.playlistPage(ContinuationBody(continuation = continuation)) ?: break
        if (otherPlaylistPageResult.isFailure) break

        val otherSongsPage = otherPlaylistPageResult.getOrNull() ?: break
        playlistPage = playlistPage.copy(songsPage = playlistPage.songsPage + otherSongsPage)
        loadedPages += 1
    }

    return Result.success(playlistPage)
}

inline val isAtLeastAndroid8
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O

inline val isAtLeastAndroid12
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

inline val isAtLeastAndroid13
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
