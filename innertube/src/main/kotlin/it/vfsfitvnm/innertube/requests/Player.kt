package it.vfsfitvnm.innertube.requests

import io.ktor.client.call.body
import io.ktor.client.request.headers
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import it.vfsfitvnm.innertube.Innertube
import it.vfsfitvnm.innertube.models.Context
import it.vfsfitvnm.innertube.models.PlayerResponse
import it.vfsfitvnm.innertube.models.bodies.PlayerBody
import it.vfsfitvnm.innertube.utils.runCatchingNonCancellable

private const val PlayerFieldMask =
    "playabilityStatus.status,playabilityStatus.reason,playerConfig.audioConfig," +
        "streamingData.adaptiveFormats,videoDetails.videoId"

/**
 * Resolves stream formats using WEB_REMIX when available, then tries anonymous mobile
 * clients whenever a response is refused OR a request itself fails.
 */
suspend fun Innertube.player(body: PlayerBody) = runCatchingNonCancellable {
    // The web client version rotates independently of the app release. A failed page-config
    // lookup must not prevent playback; retain the bundled version and continue to mobile fallbacks.
    val primaryContext = if (body.context.client.clientName == "WEB_REMIX") {
        val version = runCatching { currentWebClientVersion() }
            .getOrDefault(body.context.client.clientVersion)
        body.context.copy(client = body.context.client.copy(clientVersion = version))
    } else {
        body.context
    }

    var lastFailure: Throwable? = null

    // HTTP errors, timeouts and deserialization errors are also fallback conditions. Previously
    // they escaped the outer Result immediately, so Android/iOS were never attempted.
    val primaryResponse = runCatching {
        requestPlayer(body.copy(context = primaryContext), primaryContext)
    }.onFailure { lastFailure = it }.getOrNull()

    if (primaryResponse?.isPlayable == true) return@runCatchingNonCancellable primaryResponse

    if (primaryContext.client.clientName == "WEB_REMIX") {
        val androidContext = Context.DefaultAndroidVr
        val androidBody = body.copy(
            context = androidContext,
            serviceIntegrityDimensions = null,
            playbackContext = null
        )
        val androidResponse = runCatching {
            requestPlayer(androidBody, androidContext)
        }.onFailure { lastFailure = it }.getOrNull()

        if (androidResponse?.isPlayable == true) return@runCatchingNonCancellable androidResponse
    }

    val iosContext = Context.DefaultIos
    val iosBody = body.copy(
        context = iosContext,
        serviceIntegrityDimensions = null,
        playbackContext = null
    )
    val iosResponse = runCatching {
        requestPlayer(iosBody, iosContext)
    }.onFailure { lastFailure = it }.getOrNull()

    iosResponse ?: throw (lastFailure ?: IllegalStateException("All YouTube player clients failed"))
}

private suspend fun Innertube.requestPlayer(body: PlayerBody, context: Context): PlayerResponse =
    client.post(player) {
        setBody(body.copy(context = context))
        headers { identify(context) }
        mask(PlayerFieldMask)
    }.body()

private val PlayerResponse.isPlayable: Boolean
    get() = playabilityStatus?.status == "OK" &&
        streamingData?.adaptiveFormats?.any {
            !it.url.isNullOrEmpty() || !it.signatureCipher.isNullOrEmpty()
        } == true
