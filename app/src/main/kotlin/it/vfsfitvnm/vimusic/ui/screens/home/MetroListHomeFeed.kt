package it.vfsfitvnm.vimusic.ui.screens.home

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import it.vfsfitvnm.vimusic.utils.rememberPreference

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
    val hiddenSectionsPreference = rememberPreference("metroListHomeHiddenSections", "")
    val sectionOrderPreference = rememberPreference("metroListHomeSectionOrder", "")
    val hiddenSectionKeys = remember(hiddenSectionsPreference.value) {
        hiddenSectionsPreference.value.split("|||").filter(String::isNotBlank).toSet()
    }
    val savedSectionOrder = remember(sectionOrderPreference.value) {
        sectionOrderPreference.value.split("|||").filter(String::isNotBlank)
    }
    var editingHomeSections by remember { mutableStateOf(false) }
    val sectionKey: (MusicBrowseSection) -> String = { section ->
        "${section.title}|${section.browseId.orEmpty()}|${section.params.orEmpty()}"
    }
    val visibleSections = remember(sections, hiddenSectionKeys, savedSectionOrder) {
        sections.filterNot { sectionKey(it) in hiddenSectionKeys }
            .sortedBy { section ->
                val position = savedSectionOrder.indexOf(sectionKey(section))
                if (position < 0) Int.MAX_VALUE else position
            }
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.End
        ) {
            BasicText(
                text = if (editingHomeSections) "DONE" else "CUSTOMIZE HOME",
                style = typography.s.semiBold,
                modifier = Modifier.clickable { editingHomeSections = !editingHomeSections }
                    .padding(vertical = 6.dp)
            )
        }
        // MetroList-inspired persistent Speed Dial. Users can pin/unpin up to 27
        // audio items; the ordered selection survives app restarts in preferences.
        val pinnedKeysPreference = rememberPreference("metroListSpeedDialPinnedKeys", "")
        val pinnedKeys = remember(pinnedKeysPreference.value) {
            pinnedKeysPreference.value.split("|||").filter(String::isNotBlank).distinct()
        }
        var editingSpeedDial by remember { mutableStateOf(false) }
        var recentSurpriseKeys by remember { mutableStateOf(emptyList<String>()) }
        val allSpeedDialCandidates = remember(sections) {
            sections.asSequence()
                .flatMap { it.items.asSequence() }
                .filter {
                    it is Innertube.SongItem || it is Innertube.AlbumItem ||
                        it is Innertube.ArtistItem || it is Innertube.PlaylistItem
                }
                .distinctBy(Innertube.Item::key)
                .toList()
        }
        val candidatesByKey = remember(allSpeedDialCandidates) {
            allSpeedDialCandidates.associateBy(Innertube.Item::key)
        }
        val speedDialItems = if (editingSpeedDial) {
            allSpeedDialCandidates.take(27)
        } else if (pinnedKeys.isNotEmpty()) {
            pinnedKeys.mapNotNull(candidatesByKey::get)
        } else {
            allSpeedDialCandidates.take(8)
        }
        fun toggleSpeedDialPin(item: Innertube.Item) {
            val key = item.key
            val updated = if (key in pinnedKeys) {
                pinnedKeys - key
            } else if (pinnedKeys.size < 27) {
                pinnedKeys + key
            } else {
                pinnedKeys
            }
            pinnedKeysPreference.value = updated.joinToString("|||")
        }
        if (speedDialItems.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                BasicText(text = "Speed Dial", style = typography.s.semiBold)
                BasicText(
                    text = "SURPRISE",
                    style = typography.s.semiBold,
                    modifier = Modifier.clickable(enabled = !editingSpeedDial) {
                        val songs = allSpeedDialCandidates.filterIsInstance<Innertube.SongItem>()
                        val freshSongs = songs.filterNot { it.key in recentSurpriseKeys }
                        val selected = (freshSongs.ifEmpty { songs }).randomOrNull()
                        if (selected != null) {
                            recentSurpriseKeys = (recentSurpriseKeys + selected.key).takeLast(3)
                            onSongClick(selected)
                        }
                    }
                )
                BasicText(
                    text = if (editingSpeedDial) "DONE" else "EDIT",
                    style = typography.s.semiBold,
                    modifier = Modifier.clickable { editingSpeedDial = !editingSpeedDial }
                )
            }
            if (editingSpeedDial) {
                BasicText(
                    text = "Tap an item to pin or unpin it (maximum 27).",
                    style = typography.s.semiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
            LazyHorizontalGrid(
                rows = GridCells.Fixed(2),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().height(songThumbnailSizeDp * 2 + 64.dp)
            ) {
                itemsIndexed(speedDialItems, key = { _, item -> "speed_dial_" + item.key }) { itemIndex, item ->
                    Column {
                    when (item) {
                        is Innertube.SongItem -> SongCard(
                            song = item,
                            thumbnailSizePx = songThumbnailSizePx,
                            thumbnailSizeDp = songThumbnailSizeDp,
                            modifier = Modifier.width(220.dp).combinedClickable(
                                onClick = { if (editingSpeedDial) toggleSpeedDialPin(item) else onSongClick(item) },
                                onLongClick = { if (editingSpeedDial) toggleSpeedDialPin(item) else onSongLongClick(item) }
                            )
                        )
                        is Innertube.AlbumItem -> AlbumCard(
                            album = item,
                            thumbnailSizePx = songThumbnailSizePx,
                            thumbnailSizeDp = songThumbnailSizeDp,
                            modifier = Modifier.width(190.dp).clickable {
                                if (editingSpeedDial) toggleSpeedDialPin(item)
                                else item.info?.endpoint?.browseId?.let(onAlbumClick)
                            }
                        )
                        is Innertube.ArtistItem -> ArtistCard(
                            artist = item,
                            thumbnailSizePx = songThumbnailSizePx,
                            thumbnailSizeDp = songThumbnailSizeDp,
                            modifier = Modifier.width(150.dp).clickable {
                                if (editingSpeedDial) toggleSpeedDialPin(item)
                                else item.info?.endpoint?.browseId?.let(onArtistClick)
                            }
                        )
                        is Innertube.PlaylistItem -> PlaylistCard(
                            playlist = item,
                            thumbnailSizePx = songThumbnailSizePx,
                            thumbnailSizeDp = songThumbnailSizeDp,
                            modifier = Modifier.width(190.dp).clickable {
                                if (editingSpeedDial) toggleSpeedDialPin(item)
                                else item.info?.endpoint?.browseId?.let(onPlaylistClick)
                            }
                        )
                        else -> Unit
                    }
                    if (editingSpeedDial && item.key in pinnedKeys) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            BasicText(
                                text = "MOVE LEFT",
                                style = typography.s.semiBold,
                                modifier = Modifier.clickable {
                                    val position = pinnedKeys.indexOf(item.key)
                                    if (position > 0) {
                                        val reordered = pinnedKeys.toMutableList()
                                        val previous = reordered[position - 1]
                                        reordered[position - 1] = reordered[position]
                                        reordered[position] = previous
                                        pinnedKeysPreference.value = reordered.joinToString("|||")
                                    }
                                }.padding(vertical = 6.dp)
                            )
                            BasicText(
                                text = "MOVE RIGHT",
                                style = typography.s.semiBold,
                                modifier = Modifier.clickable {
                                    val position = pinnedKeys.indexOf(item.key)
                                    if (position >= 0 && position < pinnedKeys.lastIndex) {
                                        val reordered = pinnedKeys.toMutableList()
                                        val next = reordered[position + 1]
                                        reordered[position + 1] = reordered[position]
                                        reordered[position] = next
                                        pinnedKeysPreference.value = reordered.joinToString("|||")
                                    }
                                }.padding(vertical = 6.dp)
                            )
                        }
                    }
                    }
                }
            }
        }

        // Keep MetroList's recommendation order, suppress duplicate audio items,
        // and omit video-only shelves entirely.
        val videoShelfTitle = Regex("video|shorts|watch|music clips", RegexOption.IGNORE_CASE)
        visibleSections.forEachIndexed { index, section ->
            val supportedItems = if (videoShelfTitle.containsMatchIn(section.title)) {
                emptyList()
            } else {
                section.items.asSequence()
                    .filter {
                        it is Innertube.SongItem || it is Innertube.AlbumItem ||
                            it is Innertube.ArtistItem || it is Innertube.PlaylistItem
                    }
                    // Keep de-duplication local to this shelf only. MetroList
                    // intentionally allows the same song to appear in multiple Home
                    // categories; a global set caused Speed Dial to consume items and
                    // made later shelves appear blank.
                    .distinctBy(Innertube.Item::key)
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
                    if (!categoryBrowseId.isNullOrBlank() && !editingHomeSections) {
                        BasicText(
                            text = "VIEW ALL",
                            style = typography.s.semiBold,
                            modifier = Modifier
                                .clickable { onCategoryClick(categoryBrowseId, section.params) }
                                .padding(start = 12.dp, top = 3.dp, bottom = 3.dp)
                        )
                    }
                    if (editingHomeSections) {
                        BasicText(
                            text = "HIDE",
                            style = typography.s.semiBold,
                            modifier = Modifier.clickable {
                                hiddenSectionsPreference.value =
                                    (hiddenSectionKeys + sectionKey(section)).joinToString("|||")
                            }.padding(start = 10.dp, top = 3.dp, bottom = 3.dp)
                        )
                        BasicText(
                            text = "↑",
                            style = typography.s.semiBold,
                            modifier = Modifier.clickable {
                                val current = visibleSections.map(sectionKey).toMutableList()
                                val position = current.indexOf(sectionKey(section))
                                if (position > 0) {
                                    val previous = current[position - 1]
                                    current[position - 1] = current[position]
                                    current[position] = previous
                                    sectionOrderPreference.value = current.joinToString("|||")
                                }
                            }.padding(start = 8.dp, top = 3.dp, bottom = 3.dp)
                        )
                        BasicText(
                            text = "↓",
                            style = typography.s.semiBold,
                            modifier = Modifier.clickable {
                                val current = visibleSections.map(sectionKey).toMutableList()
                                val position = current.indexOf(sectionKey(section))
                                if (position >= 0 && position < current.lastIndex) {
                                    val next = current[position + 1]
                                    current[position + 1] = current[position]
                                    current[position] = next
                                    sectionOrderPreference.value = current.joinToString("|||")
                                }
                            }.padding(start = 8.dp, top = 3.dp, bottom = 3.dp)
                        )
                    }
                }
                val isCollectionGrid = supportedItems.all {
                    it is Innertube.AlbumItem || it is Innertube.ArtistItem || it is Innertube.PlaylistItem
                }
                if (isCollectionGrid) {
                    LazyHorizontalGrid(
                        rows = GridCells.Fixed(2),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().height(songThumbnailSizeDp * 2 + 64.dp)
                    ) {
                        gridItems(supportedItems, key = { item -> index.toString() + "_grid_" + item.key }) { item ->
                            when (item) {
                                is Innertube.AlbumItem -> AlbumCard(
                                    album = item,
                                    thumbnailSizePx = songThumbnailSizePx,
                                    thumbnailSizeDp = songThumbnailSizeDp,
                                    modifier = Modifier.width(170.dp).clickable { item.info?.endpoint?.browseId?.let(onAlbumClick) }
                                )
                                is Innertube.ArtistItem -> ArtistCard(
                                    artist = item,
                                    thumbnailSizePx = songThumbnailSizePx,
                                    thumbnailSizeDp = songThumbnailSizeDp,
                                    modifier = Modifier.width(150.dp).clickable { item.info?.endpoint?.browseId?.let(onArtistClick) }
                                )
                                is Innertube.PlaylistItem -> PlaylistCard(
                                    playlist = item,
                                    thumbnailSizePx = songThumbnailSizePx,
                                    thumbnailSizeDp = songThumbnailSizeDp,
                                    modifier = Modifier.width(170.dp).clickable { item.info?.endpoint?.browseId?.let(onPlaylistClick) }
                                )
                                else -> Unit
                            }
                        }
                    }
                } else {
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
                                    modifier = Modifier.width(190.dp).clickable { item.info?.endpoint?.browseId?.let(onAlbumClick) }
                                )
                                is Innertube.ArtistItem -> ArtistCard(
                                    artist = item,
                                    thumbnailSizePx = songThumbnailSizePx,
                                    thumbnailSizeDp = songThumbnailSizeDp,
                                    modifier = Modifier.width(150.dp).clickable { item.info?.endpoint?.browseId?.let(onArtistClick) }
                                )
                                is Innertube.PlaylistItem -> PlaylistCard(
                                    playlist = item,
                                    thumbnailSizePx = songThumbnailSizePx,
                                    thumbnailSizeDp = songThumbnailSizeDp,
                                    modifier = Modifier.width(190.dp).clickable { item.info?.endpoint?.browseId?.let(onPlaylistClick) }
                                )
                                else -> Unit
                            }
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
