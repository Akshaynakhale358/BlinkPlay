package it.vfsfitvnm.innertube.requests

import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.headers
import io.ktor.client.request.setBody
import it.vfsfitvnm.innertube.Innertube
import it.vfsfitvnm.innertube.models.BrowseResponse
import it.vfsfitvnm.innertube.models.Context
import it.vfsfitvnm.innertube.models.ContinuationResponse
import it.vfsfitvnm.innertube.models.bodies.ContinuationBody
import it.vfsfitvnm.innertube.models.GridRenderer
import it.vfsfitvnm.innertube.models.MusicCarouselShelfRenderer
import it.vfsfitvnm.innertube.models.MusicShelfRenderer
import it.vfsfitvnm.innertube.models.MusicTwoRowItemRenderer
import it.vfsfitvnm.innertube.models.MusicResponsiveListItemRenderer
import it.vfsfitvnm.innertube.models.NavigationEndpoint
import it.vfsfitvnm.innertube.models.Thumbnail
import it.vfsfitvnm.innertube.models.bodies.BrowseBody
import it.vfsfitvnm.innertube.models.bodies.SearchBody
import it.vfsfitvnm.innertube.utils.from
import it.vfsfitvnm.innertube.withCurrentWebClientVersion
import it.vfsfitvnm.innertube.utils.runCatchingNonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * A shelf discovered from YouTube Music itself. Category names, order and destinations
 * are deliberately not maintained in BlinkPlay.
 */
data class MusicBrowseSection(
    val title: String,
    val browseId: String?,
    val params: String?,
    val items: List<Innertube.Item>,
    val continuation: String?,
) {
    /**
     * Shelves without a browse endpoint are still distinct server sections.
     * Keying those only by their fallback title ("Music") collapsed unrelated
     * Home categories into a single shelf.
     */
    val identityKey: String
        get() = if (browseId != null || params != null) {
            "endpoint|$title|${browseId.orEmpty()}|${params.orEmpty()}"
        } else {
            // Include the full shelf fingerprint; using only the first card caused
            // separate same-titled recommendations to share a continuation key.
            "content|$title|${items.joinToString("|") { it.key }}|${continuation.orEmpty()}"
        }
}

data class MusicBrowsePage(
    val title: String?,
    val sections: List<MusicBrowseSection>,
    val continuation: String? = null,
)

data class MusicBrowseContinuation(
    val items: List<Innertube.Item>,
    val continuation: String?,
)

data class MusicDiscovery(
    val home: MusicBrowsePage?,
    val explore: MusicBrowsePage?,
) {
    val sections: List<MusicBrowseSection>
        get() = (home?.sections.orEmpty() + explore?.sections.orEmpty())
            .distinctBy(MusicBrowseSection::identityKey)
}

private val browseResponseJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
}

private val discoveryMutex = Mutex()
@Volatile private var cachedMusicDiscovery: MusicDiscovery? = null
@Volatile private var cachedMusicDiscoveryAt: Long = 0L
private const val MUSIC_DISCOVERY_CACHE_MILLIS = 5 * 60 * 1000L
/**
 * YouTube occasionally returns a valid-looking shelf with only one or two songs.
 * Enrich sparse song shelves through the WEB_REMIX song-search route, retaining
 * YouTube's original ranking first and de-duplicating by video ID.
 */
private suspend fun enrichSparseSongSections(
    page: MusicBrowsePage?,
    context: Context,
): MusicBrowsePage? {
    page ?: return null
    val sections = page.sections.map { section ->
        val originalSongs = section.items.filterIsInstance<Innertube.SongItem>()
        val isMixedOrNonSongShelf = section.items.isNotEmpty() &&
            originalSongs.size != section.items.size
        val isNonSongCategory = Regex(
            "album|artist|playlist|video|podcast|radio|audiobook",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(section.title)
        if (isMixedOrNonSongShelf || isNonSongCategory) {
            return@map section
        }

        // Avoid five extra network searches for every small Home shelf.
        // Rank only substantial song shelves; sparse shelves remain immediately usable.
        if (originalSongs.size < 10) return@map section
        val prioritizedSongs = runCatching {
            prioritizeIndianLanguageSongs(originalSongs, section.title, context)
        }.getOrDefault(originalSongs)
        section.copy(items = prioritizedSongs)
    }
    return page.copy(sections = sections)
}


private fun JsonElement.descendants(): Sequence<JsonElement> = sequence {
    yield(this@descendants)
    when (val node = this@descendants) {
        is JsonObject -> node.values.forEach { yieldAll(it.descendants()) }
        is JsonArray -> node.forEach { yieldAll(it.descendants()) }
        else -> Unit
    }
}

private fun readRunsText(element: JsonElement): String? =
    runCatching {
        val runs = element.jsonObject["runs"]?.jsonArray ?: return@runCatching null
        runs.joinToString("") { run ->
            run.jsonObject["text"]?.jsonPrimitive?.contentOrNull.orEmpty()
        }.takeIf(String::isNotBlank)
    }.getOrNull()

private fun readSimpleText(element: JsonElement): String? =
    runCatching { element.jsonObject["simpleText"]?.jsonPrimitive?.contentOrNull }.getOrNull()

private fun readText(element: JsonElement?): String? {
    if (element == null) return null
    return runCatching { element.jsonPrimitive.contentOrNull }.getOrNull()
        ?: readSimpleText(element)
        ?: readRunsText(element)
}

private fun readBrowseEndpoint(element: JsonElement?): Pair<String?, String?> {
    val endpoint = runCatching {
        element?.jsonObject?.get("browseEndpoint")?.jsonObject ?: element?.jsonObject
    }.getOrNull() ?: return null to null
    return readText(endpoint["browseId"]) to readText(endpoint["params"])
}

private fun readShelfContinuation(element: JsonElement): String? =
    element.descendants().firstNotNullOfOrNull { node ->
        runCatching {
            val obj = node.jsonObject
            readText(obj["continuation"])
                ?: obj["nextContinuationData"]?.jsonObject?.let { readText(it["continuation"]) }
        }.getOrNull()
    }

/** Home uses a section-list continuation, separate from each shelf's song continuation.
 * Prefer the exact MetroList response path. A recursive first-match can accidentally
 * select a nested/secondary section list and silently stop Home pagination after 2-3 shelves.
 */
private fun readPageContinuation(root: JsonElement): String? {
    fun continuationFrom(sectionList: JsonObject?): String? {
        val continuations = sectionList?.get("continuations") as? JsonArray ?: return null
        return continuations.firstNotNullOfOrNull { entry ->
            val obj = entry as? JsonObject ?: return@firstNotNullOfOrNull null
            val next = obj["nextContinuationData"] as? JsonObject
            val reload = obj["reloadContinuationData"] as? JsonObject
            readText(next?.get("continuation")) ?: readText(reload?.get("continuation"))
        }
    }

    // Initial Home response: contents.singleColumnBrowseResultsRenderer.tabs[0]
    // .tabRenderer.content.sectionListRenderer (same path as MetroList YouTube.home()).
    val initialSectionList = runCatching {
        val contents = root.jsonObject["contents"]?.jsonObject
        val singleColumn = contents?.get("singleColumnBrowseResultsRenderer")?.jsonObject
        val firstTab = singleColumn?.get("tabs")?.jsonArray?.firstOrNull()?.jsonObject
        val tabRenderer = firstTab?.get("tabRenderer")?.jsonObject
        val content = tabRenderer?.get("content")?.jsonObject
        content?.get("sectionListRenderer")?.jsonObject
    }.getOrNull()
    continuationFrom(initialSectionList)?.let { return it }

    // Continuation response: continuationContents.sectionListContinuation.
    val continuationSectionList = runCatching {
        root.jsonObject["continuationContents"]?.jsonObject
            ?.get("sectionListContinuation")?.jsonObject
    }.getOrNull()
    continuationFrom(continuationSectionList)?.let { return it }

    // Tolerant fallback for alternate YouTube response wrappers.
    val sectionList = root.descendants().mapNotNull { node ->
        val obj = node as? JsonObject ?: return@mapNotNull null
        (obj["sectionListRenderer"] ?: obj["sectionListContinuation"]) as? JsonObject
    }.firstOrNull()
    return continuationFrom(sectionList)
}

/** MetroList reads titles from the shelf's typed header renderers, not only shelf.title. */
private fun readShelfTitle(shelf: JsonObject): String? {
    val header = runCatching { shelf["header"]?.jsonObject }.getOrNull()
    val headerTitle = sequenceOf(
        "musicCarouselShelfBasicHeaderRenderer",
        "musicImmersiveCarouselShelfBasicHeaderRenderer",
        "musicImmersiveCarouselShelfHeaderRenderer",
        "gridHeaderRenderer",
        "musicCardShelfHeaderBasicRenderer"
    ).mapNotNull { key ->
        runCatching { header?.get(key)?.jsonObject?.get("title") }.getOrNull()
    }.firstNotNullOfOrNull(::readText)
    return readText(shelf["title"])
        ?: headerTitle
        ?: readText(shelf["strapline"])
}

/** Read the same shelf destination shapes handled by MetroList's response parser. */
private fun readShelfEndpoint(shelf: JsonObject): Pair<String?, String?> {
    fun endpointFromTitle(value: JsonElement?): JsonElement? = runCatching {
        value?.jsonObject?.get("runs")?.jsonArray?.firstOrNull()
            ?.jsonObject?.get("navigationEndpoint")
    }.getOrNull()

    val header = runCatching { shelf["header"]?.jsonObject }.getOrNull()
    val headerRenderer = sequenceOf(
        "musicCarouselShelfBasicHeaderRenderer",
        "musicImmersiveCarouselShelfBasicHeaderRenderer",
        "musicImmersiveCarouselShelfHeaderRenderer",
        "gridHeaderRenderer",
        "musicCardShelfHeaderBasicRenderer"
    ).mapNotNull { key -> runCatching { header?.get(key)?.jsonObject }.getOrNull() }.firstOrNull()

    val moreButton = runCatching {
        headerRenderer?.get("moreContentButton")?.jsonObject
            ?.get("buttonRenderer")?.jsonObject?.get("navigationEndpoint")
    }.getOrNull()
    val titleEndpoint = endpointFromTitle(headerRenderer?.get("title"))
        ?: endpointFromTitle(shelf["title"])
    return readBrowseEndpoint(moreButton ?: titleEndpoint ?: shelf["navigationEndpoint"])
}

/** Collect item renderers at any depth inside a shelf. YouTube Music can wrap shelf
 * contents in horizontalListRenderer / sectionListRenderer instead of exposing a
 * direct contents or items array. MetroList's renderer walk handles these wrappers.
 */
private fun parseShelfItems(element: JsonElement?): List<Innertube.Item> {
    if (element == null) return emptyList()
    return element.descendants().mapNotNull { node ->
        val obj = node as? JsonObject ?: return@mapNotNull null
        if (obj.containsKey("musicResponsiveListItemRenderer") ||
            obj.containsKey("musicTwoRowItemRenderer") ||
            obj.containsKey("musicMultiRowListItemRenderer")
        ) parseBrowseItem(obj) else null
    }.distinctBy(Innertube.Item::key).toList()
}

private fun parseBrowseItem(element: JsonElement): Innertube.Item? {
    // MetroList unwraps renderer wrappers before parsing. YouTube sometimes inserts
    // additional item wrappers, so search this item subtree for the first supported renderer.
    val obj = element.descendants().mapNotNull { it as? JsonObject }.firstOrNull { candidate ->
        candidate.containsKey("musicResponsiveListItemRenderer") ||
            candidate.containsKey("musicTwoRowItemRenderer") ||
            candidate.containsKey("musicMultiRowListItemRenderer")
    } ?: return null
    val multiRow = obj["musicMultiRowListItemRenderer"] as? JsonObject
    if (multiRow != null) {
        val watchJson = (multiRow["onTap"] as? JsonObject)
            ?.get("watchEndpoint") as? JsonObject
        val watch = watchJson?.let { endpointJson ->
            runCatching {
                browseResponseJson.decodeFromJsonElement(
                    NavigationEndpoint.Endpoint.Watch.serializer(),
                    endpointJson
                )
            }.getOrNull()
        }
        val title = readText(multiRow["title"])
        val videoId = watch?.videoId
        val thumbnailData = multiRow.descendants()
            .mapNotNull { it as? JsonObject }
            .firstNotNullOfOrNull { candidate ->
                val thumbs = candidate["thumbnails"] as? JsonArray
                val first = thumbs?.firstOrNull() as? JsonObject
                val url = readText(first?.get("url"))
                if (url.isNullOrBlank()) null else Triple(
                    url,
                    readText(first?.get("height"))?.toIntOrNull(),
                    readText(first?.get("width"))?.toIntOrNull()
                )
            }
        if (!title.isNullOrBlank() && !videoId.isNullOrBlank()) {
            return Innertube.SongItem(
                info = Innertube.Info(title, watch),
                authors = emptyList(),
                album = null,
                durationText = readText(multiRow["subtitle"]),
                thumbnail = thumbnailData?.let { (url, height, width) ->
                    Thumbnail(url, height, width)
                }
            )
        }
    }

    val responsive = obj["musicResponsiveListItemRenderer"]
    if (responsive != null) {
        val renderer = runCatching {
            browseResponseJson.decodeFromJsonElement(
                MusicResponsiveListItemRenderer.serializer(),
                responsive
            )
        }.getOrNull()
        renderer?.let(Innertube.SongItem::from)?.let { return it }
    }
    val twoRow = obj["musicTwoRowItemRenderer"]
    if (twoRow != null) {
        val renderer = runCatching {
            browseResponseJson.decodeFromJsonElement(MusicTwoRowItemRenderer.serializer(), twoRow)
        }.getOrNull()
        renderer?.let(::toMusicItem)?.let { return it }
    }
    return null
}

/**
 * Parse server shelves independently. This is intentionally more tolerant than decoding the
 * complete response into one Kotlin model: YouTube frequently adds unrelated renderer fields.
 */
private fun parseBrowseSections(root: JsonElement, homeFeed: Boolean = false): List<MusicBrowseSection> {
    // MetroList Home reads only the section-list's direct carousel shelves. A recursive
    // renderer scan also picks up nested/secondary shelves and makes BlinkPlay show
    // categories that are not part of MetroList's Home response.
    val homeContents: List<JsonElement> = if (homeFeed) {
        val sectionList = runCatching {
            val rootObject = root.jsonObject
            rootObject["contents"]?.jsonObject
                ?.get("singleColumnBrowseResultsRenderer")?.jsonObject
                ?.get("tabs")?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("tabRenderer")?.jsonObject?.get("content")?.jsonObject
                ?.get("sectionListRenderer")?.jsonObject
                ?: rootObject["continuationContents"]?.jsonObject
                    ?.get("sectionListContinuation")?.jsonObject
        }.getOrNull()
        sectionList?.get("contents")?.let { runCatching { it.jsonArray.toList() }.getOrNull() }.orEmpty()
    } else emptyList()
    val contents = (if (homeFeed) homeContents.asSequence() else root.descendants()).mapNotNull { node ->
        val obj = node as? JsonObject ?: return@mapNotNull null
        when {
            (homeFeed && obj.containsKey("musicCarouselShelfRenderer")) ||
                (!homeFeed && (obj.containsKey("musicCarouselShelfRenderer") ||
                obj.containsKey("musicImmersiveCarouselShelfRenderer") ||
                obj.containsKey("musicShelfRenderer") ||
                obj.containsKey("musicPlaylistShelfRenderer") ||
                obj.containsKey("musicCardShelfRenderer") ||
                obj.containsKey("gridRenderer"))) -> obj
            else -> null
        }
    }.toList()

    return contents.mapNotNull { element ->
        val content = element as? JsonObject ?: return@mapNotNull null

        val carouselElement = content["musicCarouselShelfRenderer"]
            ?: content["musicImmersiveCarouselShelfRenderer"]
        if (carouselElement != null) {
            val carousel = carouselElement as? JsonObject
            val header = carousel?.get("header") as? JsonObject
            val basicHeader = header?.get("musicCarouselShelfBasicHeaderRenderer") as? JsonObject
                ?: header?.get("musicImmersiveCarouselShelfBasicHeaderRenderer") as? JsonObject
                ?: header?.get("musicImmersiveCarouselShelfHeaderRenderer") as? JsonObject
            val title = readText(basicHeader?.get("title"))
                ?: carousel?.let(::readShelfTitle)
                ?: readText(header?.get("title"))
                ?: readText(carousel?.get("strapline"))
            val moreButtonEndpoint = runCatching {
                basicHeader?.get("moreContentButton")?.jsonObject
                    ?.get("buttonRenderer")?.jsonObject?.get("navigationEndpoint")
            }.getOrNull()
            val titleEndpoint = runCatching {
                basicHeader?.get("title")?.jsonObject?.get("runs")?.jsonArray
                    ?.firstOrNull()?.jsonObject?.get("navigationEndpoint")
            }.getOrNull()
            val (browseId, params) = readBrowseEndpoint(moreButtonEndpoint ?: titleEndpoint)
                .let { pair -> if (pair.first != null || pair.second != null) pair else readShelfEndpoint(carousel ?: content) }
            val items = parseShelfItems(carouselElement)
            if (items.isNotEmpty()) {
                return@mapNotNull MusicBrowseSection(
                    title = title?.takeIf(String::isNotBlank) ?: "Music",
                    browseId = browseId,
                    params = params,
                    items = items,
                    continuation = readShelfContinuation(carouselElement)
                )
            }
        }

        val cardElement = content["musicCardShelfRenderer"] as? JsonObject
        if (cardElement != null) {
            val header = cardElement["header"] as? JsonObject
            val cardHeader = header?.get("musicCardShelfHeaderBasicRenderer") as? JsonObject
            val title = readText(cardHeader?.get("title")) ?: readText(cardElement["title"])
            val endpointElement = cardElement["onTap"] ?: cardHeader?.get("moreContentButton")
            val (browseId, params) = readBrowseEndpoint(endpointElement)
            .let { pair -> if (pair.first != null || pair.second != null) pair else readShelfEndpoint(cardElement) }
            val items = parseShelfItems(cardElement)
            if (items.isNotEmpty()) {
                return@mapNotNull MusicBrowseSection(
                    title = title?.takeIf(String::isNotBlank) ?: "Music",
                    browseId = browseId,
                    params = params,
                    items = items,
                    continuation = readShelfContinuation(cardElement)
                )
            }
        }

        val shelfElement = content["musicShelfRenderer"] ?: content["musicPlaylistShelfRenderer"]
        if (shelfElement != null) {
            val shelf = shelfElement as? JsonObject
            val title = shelf?.let(::readShelfTitle)
            val (browseId, params) = shelf?.let(::readShelfEndpoint) ?: (null to null)
            val items = parseShelfItems(shelfElement)
            // MetroList retains valid untitled shelves; dropping them made the entire feed
            // appear empty whenever YouTube moved a title into a typed header renderer.
            if (items.isNotEmpty()) {
                return@mapNotNull MusicBrowseSection(
                    title = title?.takeIf(String::isNotBlank) ?: "Music",
                    browseId,
                    params,
                    items,
                    readShelfContinuation(shelfElement)
                )
            }
        }

        val gridElement = content["gridRenderer"]
        if (gridElement != null) {
            val grid = gridElement as? JsonObject
            val header = content["header"] as? JsonObject
            val gridHeader = header?.get("gridHeaderRenderer") as? JsonObject
                ?: header?.get("musicCarouselShelfBasicHeaderRenderer") as? JsonObject
            val title = readText(gridHeader?.get("title"))
                ?: readText(grid?.get("title"))
                ?: readText(header?.get("title"))
            val items = parseShelfItems(gridElement)
            if (items.isNotEmpty()) {
                val (browseId, params) = grid?.let(::readShelfEndpoint) ?: (null to null)
                return@mapNotNull MusicBrowseSection(
                    title = title?.takeIf(String::isNotBlank) ?: "Music",
                    browseId = browseId,
                    params = params,
                    items = items,
                    continuation = readShelfContinuation(gridElement)
                )
            }
        }

        null
    }
    // MetroList keeps every parsed Home carousel in the order returned by YouTube.
    // Do not deduplicate shelves here: two different recommendations can share a
    // fallback title and even the same first item, but are still separate sections.
}

/**
 * Re-rank recommendation shelves toward Indian-language music. Language-specific
 * YouTube Music searches are used as ordered preference buckets; original feed
 * results remain as fallback, and English-search results are appended last.
 * Existing browse/search roots and category filters are not modified.
 */
suspend fun prioritizeIndianLanguageSongs(
    songs: List<Innertube.SongItem>,
    categoryTitle: String,
    context: Context,
): List<Innertube.SongItem> {
    if (songs.isEmpty()) return songs
    // Language searches may only reorder items already returned by this category's
    // own YouTube Music feed. They must never inject songs from another category.
    val original = songs.distinctBy(Innertube.SongItem::key)
    val allowedIds = original.map(Innertube.SongItem::key).toSet()
    suspend fun matching(query: String): List<Innertube.SongItem> =
        Innertube.searchPage(
            body = SearchBody(
                context = context,
                query = query,
                params = Innertube.SearchFilter.Song.value
            ),
            fromMusicShelfRendererContent = Innertube.SongItem::from
        )?.getOrNull()?.items.orEmpty().filter { it.key in allowedIds }

    val hindi = matching("$categoryTitle Hindi songs")
    val marathi = matching("$categoryTitle Marathi songs")
    val punjabi = matching("$categoryTitle Punjabi songs")
    val otherIndian = matching("$categoryTitle Tamil Telugu Kannada Malayalam Bengali Gujarati songs")
    val english = matching("$categoryTitle English songs")
    val prioritizedIds = (hindi + marathi + punjabi + otherIndian + english)
        .map(Innertube.SongItem::key).toSet()
    return (hindi + marathi + punjabi + otherIndian +
        original.filterNot { it.key in prioritizedIds } + english)
        .distinctBy(Innertube.SongItem::key)
}

/** Fetch and parse one server-defined browse feed. */
suspend fun Innertube.browsePage(body: BrowseBody) = runCatchingNonCancellable {
    val clientVersion = runCatching { currentWebClientVersion() }
        .getOrDefault(body.context.client.clientVersion)
    val requestBody = body.copy(
        context = body.context.copy(
            client = body.context.client.copy(clientVersion = clientVersion)
        )
    )
    val raw = client.post(browse) {
        // Browse must identify the WEB_REMIX client, not only send its version.
        // Without the client identity YouTube Music can return an unusable/empty feed.
        headers { identify(requestBody.context) }
        setBody(requestBody)
        // Ask for the complete browse tree; nested masks are fragile when YouTube
        // changes renderer fields and can make a valid feed look empty.
        mask("*")
    }.body<String>()
    val root = browseResponseJson.parseToJsonElement(raw)
    val response = runCatching {
        browseResponseJson.decodeFromJsonElement(BrowseResponse.serializer(), root)
    }.getOrNull()

    val parsedSections = parseBrowseSections(root, homeFeed = body.browseId == MUSIC_HOME_BROWSE_ID || body.continuation != null)
    if (parsedSections.isEmpty()) {
        // Keep a compact structural diagnostic so an empty feed can be distinguished
        // from an API response that changed shape or returned a consent/error page.
        val rootKeys = (root as? JsonObject)?.keys.orEmpty().sorted().take(20)
        val rendererKeys = root.descendants()
            .mapNotNull { it as? JsonObject }
            .flatMap { it.keys }
            .filter { it.endsWith("Renderer") || it.endsWith("Response") }
            .distinct()
            .sorted()
            .take(40)
        throw IllegalStateException(
            "YouTube Music response contained no supported shelves. " +
                "Root keys: ${rootKeys.joinToString()}. " +
                "Renderer keys: ${rendererKeys.joinToString()}"
        )
    }

    MusicBrowsePage(
        title = response?.header?.musicDetailHeaderRenderer?.title?.text
            ?: response?.header?.musicImmersiveHeaderRenderer?.title?.text,
        sections = parsedSections,
        continuation = readPageContinuation(root),
    )
}

/** Fetch the next page for a server-provided browse shelf continuation. */
suspend fun Innertube.browseContinuation(body: ContinuationBody) = runCatchingNonCancellable {
    val requestContext = body.context.withCurrentWebClientVersion()
    val response = client.post(next) {
        headers { identify(requestContext) }
        setBody(body.copy(context = requestContext))
        mask("continuationContents.musicShelfContinuation(continuations,contents(musicResponsiveListItemRenderer))")
    }.body<ContinuationResponse>()

    val shelf = response.continuationContents?.musicShelfContinuation
    MusicBrowseContinuation(
        items = shelf?.contents.orEmpty().mapNotNull { content ->
            content.musicResponsiveListItemRenderer?.let(Innertube.SongItem::from)
        }.distinctBy(Innertube.Item::key),
        continuation = shelf?.continuations?.firstOrNull()?.nextContinuationData?.continuation
    )
}

/** India WEB context; this is data localization, not a hard-coded category list. */
private val IndiaMusicBrowseContext = Context.DefaultWeb.copy(
    client = Context.DefaultWeb.client.copy(hl = "en", gl = "IN")
)

suspend fun Innertube.musicHomePage(context: Context = IndiaMusicBrowseContext) =
    browsePage(BrowseBody(context = context, browseId = MUSIC_HOME_BROWSE_ID))

/** Fetch the next batch of Home shelves exactly as MetroList's homeContinuation() does. */
suspend fun Innertube.musicHomeContinuation(
    continuation: String,
    context: Context = IndiaMusicBrowseContext,
) = browsePage(BrowseBody(context = context, continuation = continuation))

suspend fun Innertube.musicExplorePage(context: Context = IndiaMusicBrowseContext) =
    browsePage(BrowseBody(context = context, browseId = MUSIC_EXPLORE_BROWSE_ID))

/**
 * Stable feed adapter with a short cache, serialized refreshes, retry and stale-cache fallback.
 * If one upstream feed fails, the other is still usable; if both fail, the last good feed remains
 * available to the UI instead of leaving the page empty.
 */
suspend fun Innertube.musicDiscovery(
    forceRefresh: Boolean = false,
    context: Context = IndiaMusicBrowseContext,
) = runCatchingNonCancellable {
    discoveryMutex.withLock {
        val cached = cachedMusicDiscovery
        val cacheIsFresh = cached != null &&
            System.currentTimeMillis() - cachedMusicDiscoveryAt < MUSIC_DISCOVERY_CACHE_MILLIS
        if (!forceRefresh && cacheIsFresh) return@withLock cached

        var lastError: Throwable? = null
        repeat(2) { attempt ->
            // MetroList maintains two distinct live feeds: personalized Home shelves
            // and Explore categories. Fetch both through the same WEB_REMIX request
            // pipeline so Quick Picks and Songs never fall back to different APIs.
            val (homeResult, exploreResult) = coroutineScope {
                val homeRequest = async { musicHomePage(context) }
                val exploreRequest = async { musicExplorePage(context) }
                homeRequest.await() to exploreRequest.await()
            }

            // MetroList renders the feed returned by Home and Explore directly.
            // Do not fan out into unrelated search requests here: that delays the
            // first paint and can leave later Home shelves unavailable.
            val home = homeResult?.getOrNull()
            val explore = exploreResult?.getOrNull()
            val supported: (MusicBrowseSection) -> Boolean = { section ->
                section.items.any { item ->
                    item is Innertube.SongItem || item is Innertube.AlbumItem ||
                        item is Innertube.ArtistItem || item is Innertube.PlaylistItem
                }
            }
            val validHome = home?.copy(
                sections = home.sections.filter(supported)
            )?.takeIf { it.sections.isNotEmpty() }
            val validExplore = explore?.copy(
                sections = explore.sections.filter(supported)
            )?.takeIf { it.sections.isNotEmpty() }

            if (validHome != null || validExplore != null) {
                val fresh = MusicDiscovery(
                    home = validHome ?: cachedMusicDiscovery?.home,
                    explore = validExplore ?: cachedMusicDiscovery?.explore,
                )
                cachedMusicDiscovery = fresh
                cachedMusicDiscoveryAt = System.currentTimeMillis()
                return@withLock fresh
            }

            lastError = homeResult?.exceptionOrNull()
                ?: exploreResult?.exceptionOrNull()
                ?: IllegalStateException("YouTube Music returned no supported Home or Explore shelves")
            if (attempt == 0) delay(350L)
        }

        cachedMusicDiscovery?.let { return@withLock it }
        throw lastError ?: IllegalStateException("YouTube Music feeds are unavailable")
    }
}

/** Open a shelf destination exactly as supplied by YouTube Music. */
suspend fun Innertube.browseSection(
    section: MusicBrowseSection,
    context: Context = IndiaMusicBrowseContext,
): Result<MusicBrowsePage?> {
    val browseId = section.browseId ?: return Result.success(null)
    return browsePage(
        BrowseBody(context = context, browseId = browseId, params = section.params)
    )?.map { it } ?: Result.success(null)
}

private fun toMusicItem(renderer: MusicTwoRowItemRenderer): Innertube.Item? {
    // Match MetroList's renderer classification. Do not try generic browse adapters
    // in sequence: each adapter can accept the same browse endpoint and silently
    // turn an Artist/Album into a Playlist.
    return when {
        renderer.isSong -> Innertube.SongItem.from(renderer)
        renderer.isEpisode -> Innertube.SongItem.from(renderer)
        renderer.isPlaylist -> Innertube.PlaylistItem.from(renderer)
        renderer.isAlbum -> Innertube.AlbumItem.from(renderer)
        renderer.isArtist -> Innertube.ArtistItem.from(renderer)
        // MetroList Home also includes podcast-show cards in carousel shelves.
        // BlinkPlay keeps its existing Podcast page, so represent a Home podcast
        // card as a browse-backed collection card instead of dropping its entire shelf.
        renderer.isPodcast -> Innertube.PlaylistItem.from(renderer)
        // Some WEB_REMIX responses omit pageType. Preserve the valid endpoint
        // fallback only after the explicit MetroList page-type checks.
        renderer.navigationEndpoint?.browseEndpoint?.browseId?.startsWith("MPRE") == true ->
            Innertube.AlbumItem.from(renderer)
        else -> null
    }
}

private const val MUSIC_HOME_BROWSE_ID = "FEmusic_home"
private const val MUSIC_EXPLORE_BROWSE_ID = "FEmusic_explore"
