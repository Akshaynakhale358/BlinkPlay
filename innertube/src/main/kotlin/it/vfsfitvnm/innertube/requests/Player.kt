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
 * Resolves stream formats using the current WEB_REMIX identity when proof-of-origin data is
 * available, then falls back to anonymous mobile clients if YouTube rejects that request.
 */
suspend fun Innertube.player(body: PlayerBody) = runCatchingNonCancellable {
    // The WEB_REMIX version rotates independently of the app release. Keep the player request
    // body and X-YouTube-Client-Version header synchronized with YouTube's live page config.
    val primaryContext = if (body.context.client.clientName == "WEB_REMIX") {
        body.context.copy(
            client = body.context.client.copy(clientVersion = currentWebClientVersion())
        )
    } else {
        body.context
    }

    val primaryBody = body.copy(context = primaryContext)
    val primaryResponse = requestPlayer(primaryBody, primaryContext)
    if (primaryResponse.isPlayable) return@runCatchingNonCancellable primaryResponse

    // A WEB_REMIX request carries web-only proof-of-origin and signature-timestamp fields.
    // Never leak those fields into the anonymous mobile-client fallback request.
    if (primaryContext.client.clientName == "WEB_REMIX") {
        val androidBody = body.copy(
            context = Context.DefaultAndroidVr,
            serviceIntegrityDimensions = null,
            playbackContext = null
        )
        val androidResponse = requestPlayer(androidBody, Context.DefaultAndroidVr)
        if (androidResponse.isPlayable) return@runCatchingNonCancellable androidResponse
    }

    val iosBody = body.copy(
        context = Context.DefaultIos,
        serviceIntegrityDimensions = null,
        playbackContext = null
    )
    val iosResponse = requestPlayer(iosBody, Context.DefaultIos)
    if (iosResponse.isPlayable) iosResponse else iosResponse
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
