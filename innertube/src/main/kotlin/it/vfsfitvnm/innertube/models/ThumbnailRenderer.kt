package it.vfsfitvnm.innertube.models

import kotlinx.serialization.Serializable

@Serializable
data class ThumbnailRenderer(
    val musicThumbnailRenderer: MusicThumbnailRenderer? = null,
    val musicAnimatedThumbnailRenderer: MusicAnimatedThumbnailRenderer? = null,
    val croppedSquareThumbnailRenderer: MusicThumbnailRenderer? = null,
) {
    @Serializable
    data class MusicThumbnailRenderer(
        val thumbnail: Thumbnail? = null,
        val thumbnailCrop: String? = null,
        val thumbnailScale: String? = null,
    ) {
        @Serializable
        data class Thumbnail(
            val thumbnails: List<it.vfsfitvnm.innertube.models.Thumbnail>? = null
        )
    }

    @Serializable
    data class MusicAnimatedThumbnailRenderer(
        val animatedThumbnail: MusicThumbnailRenderer.Thumbnail? = null,
        val backupRenderer: MusicThumbnailRenderer? = null,
    )
}
