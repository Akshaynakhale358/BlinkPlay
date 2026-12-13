package it.vfsfitvnm.innertube.requests

import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import it.vfsfitvnm.innertube.Innertube
import it.vfsfitvnm.innertube.models.BrowseResponse
import it.vfsfitvnm.innertube.models.ContinuationResponse
import it.vfsfitvnm.innertube.models.GridRenderer
import it.vfsfitvnm.innertube.models.MusicResponsiveListItemRenderer
import it.vfsfitvnm.innertube.models.MusicShelfRenderer
import it.vfsfitvnm.innertube.models.MusicTwoRowItemRenderer
import it.vfsfitvnm.innertube.models.bodies.BrowseBody
import it.vfsfitvnm.innertube.models.bodies.ContinuationBody
import it.vfsfitvnm.innertube.utils.runCatchingNonCancellable

suspend fun <T : Innertube.Item> Innertube.itemsPage(
    body: BrowseBody,
    fromMusicResponsiveListItemRenderer: (MusicResponsiveListItemRenderer) -> T? = { null },
    fromMusicTwoRowItemRenderer: (MusicTwoRowItemRenderer) -> T? = { null },
) = runCatchingNonCancellable {
    val response = client.post(browse) {
        setBody(body)
        mask(
            "contents.singleColumnBrowseResultsRenderer(" +
                "tabs.tabRenderer(content.sectionListRenderer(contents(" +
                "musicShelfRenderer(continuations,contents.$musicResponsiveListItemRendererMask,contents.continuationItemRenderer(continuationEndpoint))," +
                "gridRenderer(items.$musicTwoRowItemRendererMask)" +
                "))))," +
                "contents.sectionListRenderer(contents.musicShelfRenderer(continuations,contents.$musicResponsiveListItemRendererMask,contents.continuationItemRenderer(continuationEndpoint)))"
        )
    }.body<BrowseResponse>()

    val sectionContents = response
        .contents
        ?.singleColumnBrowseResultsRenderer
        ?.tabs
        ?.firstOrNull()
        ?.tabRenderer
        ?.content
        ?.sectionListRenderer
        ?.contents
        ?: response.contents?.sectionListRenderer?.contents
        ?: emptyList()

    // Artist "View All" browse responses can put a non-song section before the
    // actual songs shelf. Inspect every section and prefer the first one that
    // successfully maps items (or has a continuation), rather than stopping
    // at the first section and incorrectly returning an empty page.
    val pages = sectionContents.mapNotNull { section ->
        itemsPageFromMusicShelRendererOrGridRenderer(
            musicShelfRenderer = section.musicShelfRenderer,
            gridRenderer = section.gridRenderer,
            fromMusicResponsiveListItemRenderer = fromMusicResponsiveListItemRenderer,
            fromMusicTwoRowItemRenderer = fromMusicTwoRowItemRenderer,
        )
    }

    pages.firstOrNull { !it.items.isNullOrEmpty() || it.continuation != null }
        ?: pages.firstOrNull()
}

suspend fun <T : Innertube.Item> Innertube.itemsPage(
    body: ContinuationBody,
    fromMusicResponsiveListItemRenderer: (MusicResponsiveListItemRenderer) -> T? = { null },
    fromMusicTwoRowItemRenderer: (MusicTwoRowItemRenderer) -> T? = { null },
) = runCatchingNonCancellable {
    val response = client.post(browse) {
        setBody(body)
        mask("continuationContents.musicShelfContinuation(continuations,contents.$musicResponsiveListItemRendererMask,contents.continuationItemRenderer(continuationEndpoint))," +
            "onResponseReceivedActions.appendContinuationItemsAction.continuationItems($musicResponsiveListItemRendererMask,continuationItemRenderer(continuationEndpoint))," +
            "onResponseReceivedEndpoints.appendContinuationItemsAction.continuationItems(musicResponsiveListItemRenderer($musicResponsiveListItemRendererMask),continuationItemRenderer(continuationEndpoint))")
    }.body<ContinuationResponse>()

    val shelfPage = itemsPageFromMusicShelRendererOrGridRenderer(
        musicShelfRenderer = response.continuationContents?.musicShelfContinuation,
        gridRenderer = null,
        fromMusicResponsiveListItemRenderer = fromMusicResponsiveListItemRenderer,
        fromMusicTwoRowItemRenderer = fromMusicTwoRowItemRenderer,
    )

    val continuationItems = (response.onResponseReceivedActions.orEmpty() +
        response.onResponseReceivedEndpoints.orEmpty())
        .flatMap { action ->
            (action.appendContinuationItemsAction ?: action.reloadContinuationItemsCommand)
                ?.continuationItems.orEmpty()
        }

    val appendedSongs = continuationItems
        .mapNotNull(ContinuationResponse.ContinuationItem::musicResponsiveListItemRenderer)
        .mapNotNull(fromMusicResponsiveListItemRenderer)
    val appendedContinuation = continuationItems
        .mapNotNull(ContinuationResponse.ContinuationItem::continuationItemRenderer)
        .lastOrNull()
        ?.continuationEndpoint
        ?.token()

    if (!shelfPage?.items.isNullOrEmpty()) {
        shelfPage
    } else if (appendedSongs.isNotEmpty() || appendedContinuation != null) {
        Innertube.ItemsPage(items = appendedSongs, continuation = appendedContinuation)
    } else {
        shelfPage
    }
}

private fun <T : Innertube.Item> itemsPageFromMusicShelRendererOrGridRenderer(
    musicShelfRenderer: MusicShelfRenderer?,
    gridRenderer: GridRenderer?,
    fromMusicResponsiveListItemRenderer: (MusicResponsiveListItemRenderer) -> T?,
    fromMusicTwoRowItemRenderer: (MusicTwoRowItemRenderer) -> T?,
): Innertube.ItemsPage<T>? {
    return if (musicShelfRenderer != null) {
        Innertube.ItemsPage(
            continuation = musicShelfRenderer
                .continuations
                ?.firstOrNull()
                ?.nextContinuationData
                ?.continuation
                ?: musicShelfRenderer.contents
                    ?.mapNotNull(MusicShelfRenderer.Content::continuationItemRenderer)
                    ?.lastOrNull()
                    ?.continuationEndpoint
                    ?.token(),
            items = musicShelfRenderer
                .contents
                ?.mapNotNull(MusicShelfRenderer.Content::musicResponsiveListItemRenderer)
                ?.mapNotNull(fromMusicResponsiveListItemRenderer)
        )
    } else if (gridRenderer != null) {
        Innertube.ItemsPage(
            continuation = null,
            items = gridRenderer
                .items
                ?.mapNotNull(GridRenderer.Item::musicTwoRowItemRenderer)
                ?.mapNotNull(fromMusicTwoRowItemRenderer)
        )
    } else {
        null
    }
}
