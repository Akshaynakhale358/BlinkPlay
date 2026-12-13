package it.vfsfitvnm.vimusic.ui.screens.home

import it.vfsfitvnm.innertube.Innertube

/**
 * YouTube Music can return one recording as Official Audio, Official Video,
 * lyric video, or another upload with a different video ID. Compare normalized
 * title + primary artist as well as retaining the first occurrence.
 */
internal fun songDuplicateIdentity(song: Innertube.SongItem): String {
    val title = song.info?.name.orEmpty()
        .lowercase()
        .replace(Regex("\\[[^]]*]"), " ")
        .replace(Regex("\\([^)]*(official|audio|video|lyrics|lyric|4k|hd|remaster)[^)]*\\)"), " ")
        .replace(
            Regex("\\b(official audio|official video|music video|lyric video|lyrics video|audio|video|lyrics|lyrical|4k|hd|full song|visualizer)\\b"),
            " "
        )
        .replace(Regex("[^\\p{L}\\p{N}]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
    val artist = song.authors.orEmpty().firstOrNull()?.name.orEmpty()
        .lowercase()
        .replace(Regex("\\b(feat|featuring|ft)\\b.*$"), " ")
        .replace(Regex("[^\\p{L}\\p{N}]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
    return if (title.isBlank() || artist.isBlank()) "video:" + song.key else title + "|" + artist
}

@PublishedApi
internal fun List<Innertube.SongItem>.distinctSongsByIdentity(): List<Innertube.SongItem> {
    val seen = HashSet<String>()
    return filter { seen.add(songDuplicateIdentity(it)) }
}
