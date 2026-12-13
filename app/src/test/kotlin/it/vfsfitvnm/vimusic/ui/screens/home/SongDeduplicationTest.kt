package it.vfsfitvnm.vimusic.ui.screens.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class SongDeduplicationTest {
    @Test
    fun officialAudioAndVideoUploadsShareAnIdentity() {
        val officialAudio = songDuplicateIdentity(
            titleText = "Tum Hi Ho (Official Audio)",
            artistText = "Arijit Singh",
            fallbackKey = "audio-id"
        )
        val officialVideo = songDuplicateIdentity(
            titleText = "Tum Hi Ho [Official Video]",
            artistText = "Arijit Singh",
            fallbackKey = "video-id"
        )

        assertEquals(officialAudio, officialVideo)
    }

    @Test
    fun differentPrimaryArtistsRemainDifferentSongs() {
        val first = songDuplicateIdentity("Hello", "Artist One", "video-one")
        val second = songDuplicateIdentity("Hello", "Artist Two", "video-two")

        assertNotEquals(first, second)
    }

    @Test
    fun missingArtistMetadataFallsBackToVideoIdentity() {
        val first = songDuplicateIdentity("Hello", null, "video-one")
        val second = songDuplicateIdentity("Hello", null, "video-two")

        assertNotEquals(first, second)
        assertEquals("video:video-one", first)
    }
}
