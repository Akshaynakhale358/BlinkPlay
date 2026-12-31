package it.vfsfitvnm.innertube.utils

import it.vfsfitvnm.innertube.Innertube
import it.vfsfitvnm.innertube.models.MusicTwoRowItemRenderer
import it.vfsfitvnm.innertube.models.NavigationEndpoint
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject

private fun MusicTwoRowItemRenderer.bestThumbnail() =
    listOfNotNull(
        thumbnailRenderer?.musicThumbnailRenderer?.thumbnail?.thumbnails,
        thumbnailRenderer?.croppedSquareThumbnailRenderer?.thumbnail?.thumbnails,
        thumbnailRenderer?.musicAnimatedThumbnailRenderer?.backupRenderer?.thumbnail?.thumbnails,
    ).flatten().maxByOrNull { (it.width ?: 0) * (it.height ?: 0) }

private fun MusicTwoRowItemRenderer.episodeWatchEndpoint(): NavigationEndpoint.Endpoint.Watch? =
    runCatching {
        val playNavigationEndpoint = thumbnailOverlay?.jsonObject
            ?.get("musicItemThumbnailOverlayRenderer")?.jsonObject
            ?.get("content")?.jsonObject
            ?.get("musicPlayButtonRenderer")?.jsonObject
            ?.get("playNavigationEndpoint")?.jsonObject
        val watchEndpoint = playNavigationEndpoint?.get("watchEndpoint") ?: return null
        Json { ignoreUnknownKeys = true }.decodeFromJsonElement(
            NavigationEndpoint.Endpoint.Watch.serializer(),
            watchEndpoint
        )
    }.getOrNull()

fun Innertube.SongItem.Companion.from(renderer: MusicTwoRowItemRenderer): Innertube.SongItem? {
    // MetroList Home shelves also return songs and podcast episodes as two-row items.
    // The old BlinkPlay adapter only handled this renderer as Album/Artist/Playlist,
    // so valid song shelves were discarded before reaching the UI.
    val titleRun = renderer.title?.runs?.firstOrNull()
    val watchEndpoint = renderer.navigationEndpoint?.watchEndpoint
        ?: titleRun?.navigationEndpoint?.watchEndpoint
        ?: renderer.episodeWatchEndpoint()
    if (watchEndpoint?.videoId.isNullOrBlank()) return null

    val subtitleRuns = renderer.subtitle?.runs.orEmpty()
    val authors = subtitleRuns.mapNotNull { run ->
        run.navigationEndpoint?.browseEndpoint?.let { endpoint ->
            Innertube.Info<it.vfsfitvnm.innertube.models.NavigationEndpoint.Endpoint.Browse>(
                name = run.text,
                endpoint = endpoint
            )
        }
    }.takeIf { it.isNotEmpty() }

    val album = subtitleRuns.firstNotNullOfOrNull { run ->
        run.navigationEndpoint?.browseEndpoint
            ?.takeIf { it.browseId?.startsWith("MPREb_") == true }
            ?.let { endpoint ->
                Innertube.Info<it.vfsfitvnm.innertube.models.NavigationEndpoint.Endpoint.Browse>(
                    name = run.text,
                    endpoint = endpoint
                )
            }
    }

    return Innertube.SongItem(
        info = Innertube.Info(
            name = titleRun?.text,
            endpoint = watchEndpoint
        ),
        authors = authors,
        album = album,
        durationText = null,
        thumbnail = renderer.bestThumbnail()
    ).takeIf { !it.info?.name.isNullOrBlank() && !it.thumbnail?.url.isNullOrBlank() }
}

fun Innertube.AlbumItem.Companion.from(renderer: MusicTwoRowItemRenderer): Innertube.AlbumItem? {
    val titleRun = renderer.title?.runs?.firstOrNull()
    val browseEndpoint = renderer.navigationEndpoint?.browseEndpoint
        ?: titleRun?.navigationEndpoint?.browseEndpoint

    return Innertube.AlbumItem(
        info = Innertube.Info(
            name = titleRun?.text,
            endpoint = browseEndpoint
        ),
        authors = null,
        year = renderer
            .subtitle
            ?.runs
            ?.lastOrNull()
            ?.text,
        thumbnail = renderer.bestThumbnail()
    ).takeIf { it.info?.endpoint?.browseId != null }
}

fun Innertube.ArtistItem.Companion.from(renderer: MusicTwoRowItemRenderer): Innertube.ArtistItem? {
    val titleRun = renderer.title?.runs?.firstOrNull()
    val browseEndpoint = renderer.navigationEndpoint?.browseEndpoint
        ?: titleRun?.navigationEndpoint?.browseEndpoint

    return Innertube.ArtistItem(
        info = Innertube.Info(
            name = titleRun?.text,
            endpoint = browseEndpoint
        ),
        subscribersCountText = renderer
            .subtitle
            ?.runs
            ?.firstOrNull()
            ?.text,
        thumbnail = renderer.bestThumbnail()
    ).takeIf { it.info?.endpoint?.browseId != null }
}

fun Innertube.PlaylistItem.Companion.from(renderer: MusicTwoRowItemRenderer): Innertube.PlaylistItem? {
    // Playlist grid cards expose their browse endpoint on the renderer itself.
    // The title run often has text only; using that run alone discarded valid playlists.
    val titleRun = renderer.title?.runs?.firstOrNull()
    val browseEndpoint = renderer.navigationEndpoint?.browseEndpoint
        ?: titleRun?.navigationEndpoint?.browseEndpoint

    return Innertube.PlaylistItem(
        info = Innertube.Info(
            name = titleRun?.text,
            endpoint = browseEndpoint
        ),
        channel = renderer
            .subtitle
            ?.runs
            ?.getOrNull(2)
            ?.let(Innertube::Info),
        songCount = renderer
            .subtitle
            ?.runs
            ?.getOrNull(4)
            ?.text
            ?.split(' ')
            ?.firstOrNull()
            ?.toIntOrNull(),
        thumbnail = renderer.bestThumbnail()
    ).takeIf { it.info?.endpoint?.browseId != null }
}
