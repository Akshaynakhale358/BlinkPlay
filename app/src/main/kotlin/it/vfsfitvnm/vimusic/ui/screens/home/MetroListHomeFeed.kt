package it.vfsfitvnm.vimusic.ui.screens.home

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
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
) {
    val (_, typography) = LocalAppearance.current
    Column(modifier = Modifier.fillMaxWidth()) {
        sections.forEachIndexed { index, section ->
            val supportedItems = section.items.filter {
                it is Innertube.SongItem || it is Innertube.AlbumItem ||
                    it is Innertube.ArtistItem || it is Innertube.PlaylistItem
            }.distinctBy(Innertube.Item::key)

            if (section.title.isNotBlank() && supportedItems.isNotEmpty()) {
                BasicText(
                    text = section.title,
                    style = typography.s.semiBold,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 10.dp)
                )
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), modifier = Modifier.fillMaxWidth()) {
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
            }
        }
    }
}
