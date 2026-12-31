package it.vfsfitvnm.vimusic.ui.screens.home

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.vfsfitvnm.innertube.Innertube
import it.vfsfitvnm.innertube.requests.MusicBrowseSection
import it.vfsfitvnm.vimusic.ui.items.AlbumItem as AlbumCard
import it.vfsfitvnm.vimusic.ui.items.ArtistItem as ArtistCard
import it.vfsfitvnm.vimusic.ui.items.PlaylistItem as PlaylistCard
import it.vfsfitvnm.vimusic.ui.items.SongItem as SongCard
import it.vfsfitvnm.vimusic.ui.styling.LocalAppearance
import it.vfsfitvnm.vimusic.utils.semiBold

/**
 * Native renderer for MetroList-style Home shelves.
 * YouTube Music supplies section order and titles; only music cards are rendered.
 */
@Composable
internal fun MetroListHomeFeed(
    sections: List<MusicBrowseSection>,
    songThumbnailSizePx: Int,
    songThumbnailSizeDp: androidx.compose.ui.unit.Dp,
    onSongClick: (Innertube.SongItem) -> Unit,
    onSongLongClick: (Innertube.SongItem) -> Unit,
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    onPlaylistClick: (String) -> Unit,
    onCategoryClick: (String, String?) -> Unit,
    loadingSectionKeys: Set<String>,
    onLoadMore: (MusicBrowseSection) -> Unit,
) {
    val (_, typography) = LocalAppearance.current
    Column(modifier = Modifier.fillMaxWidth()) {
        // MetroList-style Speed Dial: a compact, audio-only shortcut grid sourced
        // from the live Home feed. Shortcuts are removed from later shelves to avoid
        // showing the same recording twice on the first screen.
        val speedDialItems = sections.asSequence()
            .flatMap { it.items.asSequence() }
            .filter {
                it is Innertube.SongItem || it is Innertube.AlbumItem ||
                    it is Innertube.ArtistItem || it is Innertube.PlaylistItem
            }
            .distinctBy(Innertube.Item::key)
            .take(8)
            .toList()
        val displayedItemKeys = mutableSetOf<String>().apply {
            addAll(speedDialItems.map(Innertube.Item::key))
        }
        if (speedDialItems.isNotEmpty()) {
            BasicText(
                text = "Speed Dial",
                style = typography.s.semiBold,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 10.dp)
            )
            LazyHorizontalGrid(
                rows = GridCells.Fixed(2),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().height(songThumbnailSizeDp * 2 + 64.dp)
            ) {
                gridItems(speedDialItems, key = { "speed_dial_" + it.key }) { item ->
                    when (item) {
                        is Innertube.SongItem -> SongCard(
                            song = item,
                            thumbnailSizePx = songThumbnailSizePx,
                            thumbnailSizeDp = songThumbnailSizeDp,
                            modifier = Modifier.width(220.dp).combinedClickable(
                                onClick = { onSongClick(item) },
                                onLongClick = { onSongLongClick(item) }
                            )
                        )
                        is Innertube.AlbumItem -> AlbumCard(
                            album = item,
                            thumbnailSizePx = songThumbnailSizePx,
                            thumbnailSizeDp = songThumbnailSizeDp,
                            modifier = Modifier.width(190.dp).clickable {
                                item.info?.endpoint?.browseId?.let(onAlbumClick)
                            }
                        )
                        is Innertube.ArtistItem -> ArtistCard(
                            artist = item,
                            thumbnailSizePx = songThumbnailSizePx,
                            thumbnailSizeDp = songThumbnailSizeDp,
                            modifier = Modifier.width(150.dp).clickable {
                                item.info?.endpoint?.browseId?.let(onArtistClick)
                            }
                        )
                        is Innertube.PlaylistItem -> PlaylistCard(
                            playlist = item,
                            thumbnailSizePx = songThumbnailSizePx,
                            thumbnailSizeDp = songThumbnailSizeDp,
                            modifier = Modifier.width(190.dp).clickable {
                                item.info?.endpoint?.browseId?.let(onPlaylistClick)
                            }
                        )
                        else -> Unit
                    }
                }
            }
        }

        // Keep MetroList's recommendation order, suppress duplicate audio items,
        // and omit video-only shelves entirely.
        val videoShelfTitle = Regex("video|shorts|watch|music clips", RegexOption.IGNORE_CASE)
        sections.forEachIndexed { index, section ->
            val supportedItems = if (videoShelfTitle.containsMatchIn(section.title)) {
                emptyList()
            } else {
                section.items.asSequence()
                    .filter {
                        it is Innertube.SongItem || it is Innertube.AlbumItem ||
                            it is Innertube.ArtistItem || it is Innertube.PlaylistItem
                    }
                    .distinctBy(Innertube.Item::key)
                    .filter { displayedItemKeys.add(it.key) }
                    .toList()
            }

            if (section.title.isNotBlank() && supportedItems.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    BasicText(
                        text = section.title,
                        style = typography.s.semiBold,
                        modifier = Modifier.weight(1f)
                    )
                    val categoryBrowseId = section.browseId
                    if (!categoryBrowseId.isNullOrBlank()) {
                        BasicText(
                            text = "VIEW ALL",
                            style = typography.s.semiBold,
                            modifier = Modifier
                                .clickable { onCategoryClick(categoryBrowseId, section.params) }
                                .padding(start = 12.dp, top = 3.dp, bottom = 3.dp)
                        )
                    }
                }
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    items(items = supportedItems, key = { item -> index.toString() + "_" + item.key }) { item ->
                        when (item) {
                            is Innertube.SongItem -> SongCard(
                                song = item,
                                thumbnailSizePx = songThumbnailSizePx,
                                thumbnailSizeDp = songThumbnailSizeDp,
                                modifier = Modifier.width(260.dp).combinedClickable(
                                    onClick = { onSongClick(item) },
                                    onLongClick = { onSongLongClick(item) }
                                )
                            )
                            is Innertube.AlbumItem -> AlbumCard(
                                album = item,
                                thumbnailSizePx = songThumbnailSizePx,
                                thumbnailSizeDp = songThumbnailSizeDp,
                                modifier = Modifier.width(190.dp).combinedClickable(
                                    onClick = { item.info?.endpoint?.browseId?.let(onAlbumClick) },
                                    onLongClick = {}
                                )
                            )
                            is Innertube.ArtistItem -> ArtistCard(
                                artist = item,
                                thumbnailSizePx = songThumbnailSizePx,
                                thumbnailSizeDp = songThumbnailSizeDp,
                                modifier = Modifier.width(150.dp).combinedClickable(
                                    onClick = { item.info?.endpoint?.browseId?.let(onArtistClick) },
                                    onLongClick = {}
                                )
                            )
                            is Innertube.PlaylistItem -> PlaylistCard(
                                playlist = item,
                                thumbnailSizePx = songThumbnailSizePx,
                                thumbnailSizeDp = songThumbnailSizeDp,
                                modifier = Modifier.width(190.dp).combinedClickable(
                                    onClick = { item.info?.endpoint?.browseId?.let(onPlaylistClick) },
                                    onLongClick = {}
                                )
                            )
                            else -> Unit
                        }
                    }
                }
                if (!section.continuation.isNullOrBlank()) {
                    val sectionKey = "${section.title}|${section.browseId.orEmpty()}|${section.params.orEmpty()}"
                    BasicText(
                        text = if (sectionKey in loadingSectionKeys) "LOADING…" else "LOAD MORE",
                        style = typography.s.semiBold,
                        modifier = Modifier
                            .clickable(enabled = sectionKey !in loadingSectionKeys) { onLoadMore(section) }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}
