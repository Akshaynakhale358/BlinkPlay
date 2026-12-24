package it.vfsfitvnm.innertube

import it.vfsfitvnm.innertube.models.Context

/**
 * Keep the request body and identifying headers on the same live WEB_REMIX version.
 * YouTube rotates this version independently of the app release.
 */
suspend fun Context.withCurrentWebClientVersion(): Context {
    if (client.clientName != "WEB_REMIX") return this
    val version = Innertube.currentWebClientVersion()
    return copy(client = client.copy(clientVersion = version))
}
