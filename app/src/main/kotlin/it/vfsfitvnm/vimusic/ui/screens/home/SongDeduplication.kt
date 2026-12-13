package it.vfsfitvnm.vimusic.ui.screens.home

import it.vfsfitvnm.innertube.Innertube

private val bracketedMetadataRegex = Regex("\\[[^]]*]")
private val parentheticalMetadataRegex = Regex("\\([^)]*(official|audio|video|lyrics|lyric|4k|hd|remaster)[^)]*\\)")
private val titleMetadataRegex = Regex("\\b(official audio|official video|music video|lyric video|lyrics video|audio|video|lyrics|lyrical|4k|hd|full song|visualizer)\\b")
private val featuredArtistRegex = Regex("\\b(feat|featuring|ft)\\b.*$")
private val nonAlphanumericRegex = Regex("[^\\p{L}\\p{N}]")
private val whitespaceRegex = Regex("\\s+")

/**
 * YouTube Music can return one recording as Official Audio, Official Video,
 * lyric video, or another upload with a different video ID. Compare normalized
 * title + primary artist as well as retaining the first occurrence.
 */
internal fun songDuplicateIdentity(song: Innertube.SongItem): String =
    songDuplicateIdentity(
        titleText = song.info?.name,
        artistText = song.authors.orEmpty().firstOrNull()?.name,
        fallbackKey = song.key
    )

internal fun songDuplicateIdentity(
    titleText: String?,
    artistText: String?,
    fallbackKey: String
): String {
    val title = titleText.orEmpty()
        .lowercase()
        .replace(bracketedMetadataRegex, " ")
        .replace(parentheticalMetadataRegex, " ")
        .replace(titleMetadataRegex, " ")
        .replace(nonAlphanumericRegex, " ")
        .replace(whitespaceRegex, " ")
        .trim()
    val artist = artistText.orEmpty()
        .lowercase()
        .replace(featuredArtistRegex, " ")
        .replace(nonAlphanumericRegex, " ")
        .replace(whitespaceRegex, " ")
        .trim()
    return if (title.isBlank() || artist.isBlank()) "video:" + fallbackKey else title + "|" + artist
}

@PublishedApi
internal fun List<Innertube.SongItem>.distinctSongsByIdentity(): List<Innertube.SongItem> {
    val seen = HashSet<String>()
    return filter { seen.add(songDuplicateIdentity(it)) }
}
