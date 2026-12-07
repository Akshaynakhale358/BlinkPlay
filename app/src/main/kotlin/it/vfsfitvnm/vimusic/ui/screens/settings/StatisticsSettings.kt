package it.vfsfitvnm.vimusic.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.vfsfitvnm.vimusic.Database
import it.vfsfitvnm.vimusic.LocalPlayerAwareWindowInsets
import it.vfsfitvnm.vimusic.ui.components.themed.Header
import it.vfsfitvnm.vimusic.ui.styling.LocalAppearance
import java.util.concurrent.TimeUnit

/**
 * A read-only summary of what the local database already records: what has been played, what has
 * been liked, and what has been kept. Everything here is on-device — nothing is reported anywhere.
 */
@Composable
fun StatisticsSettings() {
    val (colorPalette) = LocalAppearance.current

    val songsPlayed by Database.songsPlayedCount().collectAsState(initial = 0)
    val likedSongs by Database.likedSongsCount().collectAsState(initial = 0)
    val totalPlayTimeMs by Database.totalPlayTimeMs().collectAsState(initial = 0L)
    val artists by Database.bookmarkedArtistsCount().collectAsState(initial = 0)
    val albums by Database.bookmarkedAlbumsCount().collectAsState(initial = 0)
    val playlists by Database.playlistsCount().collectAsState(initial = 0)

    Column(
        modifier = Modifier
            .background(colorPalette.background0)
            .fillMaxSize()
            .padding(
                LocalPlayerAwareWindowInsets.current
                    .only(WindowInsetsSides.Vertical + WindowInsetsSides.End)
                    .asPaddingValues()
            )
    ) {
        Header(title = "Statistics")

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
        SettingsEntryGroupText(title = "LISTENING")

        SettingsDescription(text = "Time listened\n${formatPlayTime(totalPlayTimeMs)}")
        SettingsDescription(text = "Songs played\n$songsPlayed")
        SettingsDescription(text = "Songs liked\n$likedSongs")

        SettingsEntryGroupText(title = "LIBRARY")

        SettingsDescription(text = "Artists followed\n$artists")
        SettingsDescription(text = "Albums saved\n$albums")
        SettingsDescription(text = "Playlists\n$playlists")

        SettingsEntryGroupText(title = "PRIVACY")

        SettingsDescription(
            text = "These figures are counted on this device from your own playback history. " +
                "Nothing here is uploaded or shared."
        )
        }
    }
}
private fun formatPlayTime(milliseconds: Long): String {
    val hours = TimeUnit.MILLISECONDS.toHours(milliseconds)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(milliseconds) % 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
}
