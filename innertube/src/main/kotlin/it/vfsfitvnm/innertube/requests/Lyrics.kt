package it.vfsfitvnm.innertube.requests

import io.ktor.client.call.body
import io.ktor.client.request.headers
import io.ktor.client.request.headers
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import it.vfsfitvnm.innertube.Innertube
import it.vfsfitvnm.innertube.withCurrentWebClientVersion
import it.vfsfitvnm.innertube.withCurrentWebClientVersion
import it.vfsfitvnm.innertube.models.BrowseResponse
import it.vfsfitvnm.innertube.models.NextResponse
import it.vfsfitvnm.innertube.models.bodies.BrowseBody
import it.vfsfitvnm.innertube.models.bodies.NextBody
import it.vfsfitvnm.innertube.utils.LyricsBrowseIdPrefix
import it.vfsfitvnm.innertube.utils.runCatchingNonCancellable
import it.vfsfitvnm.innertube.utils.watchNextTabBrowseId

suspend fun Innertube.lyrics(body: NextBody): Result<String?>? = runCatchingNonCancellable {
    val requestContext = body.context.withCurrentWebClientVersion()
    val requestBody = body.copy(context = requestContext)
    val nextResponse = client.post(next) {
        headers { identify(requestContext) }
        setBody(requestBody)
        mask("contents.singleColumnMusicWatchNextResultsRenderer.tabbedRenderer.watchNextTabbedResultsRenderer.tabs.tabRenderer(endpoint,title)")
    }.body<NextResponse>()

    val browseId = nextResponse.watchNextTabBrowseId(LyricsBrowseIdPrefix)
        ?: return@runCatchingNonCancellable null

    val browseBody = BrowseBody(browseId = browseId)
    val browseContext = browseBody.context.withCurrentWebClientVersion()
    val response = client.post(browse) {
        headers { identify(browseContext) }
        setBody(browseBody.copy(context = browseContext))
        mask("contents.sectionListRenderer.contents.musicDescriptionShelfRenderer.description")
    }.body<BrowseResponse>()

    response.contents
        ?.sectionListRenderer
        ?.contents
        ?.firstOrNull()
        ?.musicDescriptionShelfRenderer
        ?.description
        ?.text
}
