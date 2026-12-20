@file:Suppress("UnsafeOptInUsageError")

package it.vfsfitvnm.vimusic.service

import android.os.Binder as AndroidBinder
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.res.Configuration
import android.database.SQLException
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.Icon
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaDescription
import android.media.MediaMetadata
import android.media.audiofx.AudioEffect
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.BassBoost
import android.media.session.MediaSession
import android.media.Rating
import android.os.Bundle
import android.os.Build
import android.media.session.PlaybackState
import android.net.Uri
import android.util.Log
import android.os.Handler
import android.text.format.DateUtils
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat.startForegroundService
import androidx.core.content.getSystemService
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.text.isDigitsOnly
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.analytics.PlaybackStats
import androidx.media3.exoplayer.analytics.PlaybackStatsListener
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink.DefaultAudioProcessorChain
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.audio.SilenceSkippingAudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.mp4.FragmentedMp4Extractor
import it.vfsfitvnm.innertube.Innertube
import it.vfsfitvnm.innertube.models.NavigationEndpoint
import it.vfsfitvnm.innertube.VisitorData
import it.vfsfitvnm.vimusic.service.cipher.Cipher
import it.vfsfitvnm.vimusic.service.potoken.PoTokenGenerator
import it.vfsfitvnm.innertube.models.Context as InnertubeContext
import it.vfsfitvnm.innertube.models.bodies.PlayerBody
import it.vfsfitvnm.innertube.requests.player
import it.vfsfitvnm.vimusic.Database
import it.vfsfitvnm.vimusic.MainActivity
import it.vfsfitvnm.vimusic.R
import it.vfsfitvnm.vimusic.enums.ExoPlayerDiskCacheMaxSize
import it.vfsfitvnm.vimusic.models.Event
import it.vfsfitvnm.vimusic.models.QueuedMediaItem
import it.vfsfitvnm.vimusic.query
import it.vfsfitvnm.vimusic.utils.InvincibleService
import it.vfsfitvnm.vimusic.utils.RingBuffer
import it.vfsfitvnm.vimusic.utils.TimerJob
import it.vfsfitvnm.vimusic.utils.YouTubeRadio
import it.vfsfitvnm.vimusic.utils.activityPendingIntent
import it.vfsfitvnm.vimusic.utils.broadCastPendingIntent
import it.vfsfitvnm.vimusic.utils.exoPlayerDiskCacheMaxSizeKey
import it.vfsfitvnm.vimusic.utils.findNextMediaItemById
import it.vfsfitvnm.vimusic.utils.forcePlayFromBeginning
import it.vfsfitvnm.vimusic.utils.forceSeekToNext
import it.vfsfitvnm.vimusic.utils.thumbnail
import it.vfsfitvnm.vimusic.utils.forceSeekToPrevious
import it.vfsfitvnm.vimusic.utils.getEnum
import it.vfsfitvnm.vimusic.utils.intent
import it.vfsfitvnm.vimusic.utils.isAtLeastAndroid13
import it.vfsfitvnm.vimusic.utils.isAtLeastAndroid8
import it.vfsfitvnm.vimusic.utils.isInvincibilityEnabledKey
import it.vfsfitvnm.vimusic.utils.isShowingThumbnailInLockscreenKey
import it.vfsfitvnm.vimusic.utils.mediaItems
import it.vfsfitvnm.vimusic.utils.persistentQueueKey
import it.vfsfitvnm.vimusic.utils.prefer320KbpsKey
import it.vfsfitvnm.vimusic.utils.preferences
import it.vfsfitvnm.vimusic.utils.queueLoopEnabledKey
import it.vfsfitvnm.vimusic.utils.resumePlaybackWhenDeviceConnectedKey
import it.vfsfitvnm.vimusic.utils.shouldBePlaying
import it.vfsfitvnm.vimusic.utils.skipSilenceKey
import it.vfsfitvnm.vimusic.utils.timer
import it.vfsfitvnm.vimusic.utils.trackLoopEnabledKey
import it.vfsfitvnm.vimusic.utils.volumeNormalizationKey
import it.vfsfitvnm.vimusic.utils.deepBassKey
import it.vfsfitvnm.vimusic.utils.speakerSurroundKey
import kotlin.math.roundToInt
import kotlin.system.exitProcess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.cancellable
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

@Suppress("DEPRECATION")
/** Custom transport action surfaced on the Android Auto now-playing screen. */
internal const val ACTION_START_RADIO = "net.m4j.ViMusic.START_RADIO"
internal const val ACTION_SHUFFLE = "net.m4j.ViMusic.SHUFFLE"
internal const val ACTION_REPEAT = "net.m4j.ViMusic.REPEAT"

// Big enough for a car display without being wasteful on a phone notification.
private const val NowPlayingArtworkSize = 1024

private const val BaseActions = PlaybackState.ACTION_PLAY or
    PlaybackState.ACTION_PAUSE or
    PlaybackState.ACTION_PLAY_PAUSE or
    PlaybackState.ACTION_STOP or
    PlaybackState.ACTION_SKIP_TO_PREVIOUS or
    PlaybackState.ACTION_SKIP_TO_NEXT or
    PlaybackState.ACTION_SKIP_TO_QUEUE_ITEM or
    PlaybackState.ACTION_SEEK_TO or
    PlaybackState.ACTION_REWIND or
    // Android Auto only draws a control if the session advertises it. Rating is what gets us
    // the heart on the car's now-playing screen.
    PlaybackState.ACTION_SET_RATING or
    PlaybackState.ACTION_PLAY_FROM_MEDIA_ID or
    PlaybackState.ACTION_PLAY_FROM_SEARCH

class PlayerService : InvincibleService(), Player.Listener, PlaybackStatsListener.Callback,
    SharedPreferences.OnSharedPreferenceChangeListener {
    private val cipher = Cipher()

    private lateinit var mediaSession: MediaSession
    private lateinit var cache: SimpleCache
    private lateinit var player: ExoPlayer

    private val metadataBuilder = MediaMetadata.Builder()

    private var notificationManager: NotificationManager? = null

    private var timerJob: TimerJob? = null

    private var radio: YouTubeRadio? = null
    private var likeStatusJob: Job? = null
    private var isCurrentSongLiked = false

    private lateinit var bitmapProvider: BitmapProvider
    private val poTokenGenerator by lazy { PoTokenGenerator(this) }

    private val coroutineScope = CoroutineScope(Dispatchers.IO) + Job()

    private var volumeNormalizationJob: Job? = null

    private var isPersistentQueueEnabled = false
    private var isQueueRestored = false
    private var isShowingThumbnailInLockscreen = true
    override var isInvincibilityEnabled = false

    private var playbackRecoveryAttempts = 0
    // Stream URLs can expire while a track is playing. Mark the current video so the
    // resolving data source fetches a fresh URL instead of reusing the stale ring-buffer URL.
    private val forceStreamRefresh = ConcurrentHashMap.newKeySet<String>()

    private var audioManager: AudioManager? = null
    private var audioDeviceCallback: AudioDeviceCallback? = null

    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var bassBoost: BassBoost? = null
    @Suppress("DEPRECATION") // Android exposes no non-deprecated replacement for the session Virtualizer effect.
    private var speakerVirtualizer: android.media.audiofx.Virtualizer? = null
    private var audioEffectsSessionId: Int? = null

    private val binder = Binder()

    private var isNotificationStarted = false

    override val notificationId: Int
        get() = NotificationId

    private lateinit var notificationActionReceiver: NotificationActionReceiver

    override fun onBind(intent: Intent?): AndroidBinder {
        super.onBind(intent)
        return binder
    }

    override fun onCreate() {
        super.onCreate()

        bitmapProvider = BitmapProvider(
            context = this,
            bitmapSize = (256 * resources.displayMetrics.density).roundToInt(),
            colorProvider = { isSystemInDarkMode ->
                if (isSystemInDarkMode) Color.BLACK else Color.WHITE
            }
        )

        warmUpPlaybackPipeline()

        createNotificationChannel()

        preferences.registerOnSharedPreferenceChangeListener(this)

        val preferences = preferences
        isPersistentQueueEnabled = preferences.getBoolean(persistentQueueKey, false)
        isInvincibilityEnabled = preferences.getBoolean(isInvincibilityEnabledKey, false)
        isShowingThumbnailInLockscreen =
            preferences.getBoolean(isShowingThumbnailInLockscreenKey, false)

        val cacheEvictor = when (val size =
            preferences.getEnum(exoPlayerDiskCacheMaxSizeKey, ExoPlayerDiskCacheMaxSize.`2GB`)) {
            ExoPlayerDiskCacheMaxSize.Unlimited -> NoOpCacheEvictor()
            else -> LeastRecentlyUsedCacheEvictor(size.bytes)
        }

        // TODO: Remove in a future release
        val directory = cacheDir.resolve("exoplayer").also { directory ->
            if (directory.exists()) return@also

            directory.mkdir()

            cacheDir.listFiles()?.forEach { file ->
                if (file.isDirectory && file.name.length == 1 && file.name.isDigitsOnly() || file.extension == "uid") {
                    if (!file.renameTo(directory.resolve(file.name))) {
                        file.deleteRecursively()
                    }
                }
            }

            filesDir.resolve("coil").deleteRecursively()
        }
        cache = SimpleCache(directory, cacheEvictor, StandaloneDatabaseProvider(this))

        player = ExoPlayer.Builder(this, createRendersFactory(), createMediaSourceFactory())
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true
            )
            .setUsePlatformDiagnostics(false)
            .build()

        player.repeatMode = when {
            preferences.getBoolean(trackLoopEnabledKey, false) -> Player.REPEAT_MODE_ONE
            preferences.getBoolean(queueLoopEnabledKey, true) -> Player.REPEAT_MODE_ALL
            else -> Player.REPEAT_MODE_OFF
        }

        player.skipSilenceEnabled = preferences.getBoolean(skipSilenceKey, false)
        applyAudioEnhancements()
        player.addListener(this)
        player.addAnalyticsListener(PlaybackStatsListener(false, this))

        mediaSession = MediaSession(baseContext, "PlayerService")
        mediaSession.setCallback(SessionCallback(player))
        mediaSession.setRatingType(Rating.RATING_HEART)
        mediaSession.setPlaybackState(playbackState)
        mediaSession.isActive = true

        // Queue restoration can publish a notification and trigger player callbacks; the
        // MediaSession must exist before either path reads its session token or playback state.
        maybeRestorePlayerQueue()

        notificationActionReceiver = NotificationActionReceiver(player)

        val filter = IntentFilter().apply {
            addAction(Action.play.value)
            addAction(Action.pause.value)
            addAction(Action.next.value)
            addAction(Action.previous.value)
        }

        // From Android 13 the export flag is mandatory. These are the app's own playback
        // actions, so the receiver must not be reachable by other apps.
        ContextCompat.registerReceiver(
            this,
            notificationActionReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        maybeResumePlaybackWhenDeviceConnected()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.shouldBePlaying) {
            // The user dismissed the app while playback is stopped. Disable the paused
            // keep-alive and deactivate the MediaSession as well: cancelling only the
            // foreground notification can leave Android's media controls in the shade.
            isInvincibilityEnabled = false
            makeInvincible(false)
            mediaSession.setPlaybackState(
                PlaybackState.Builder()
                    .setState(PlaybackState.STATE_STOPPED, 0L, 0f)
                    .setActions(0L)
                    .build()
            )
            mediaSession.isActive = false
            stopForegroundAndRemoveNotification()
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        // A detached notification otherwise survives after the service and MediaSession end.
        makeInvincible(false)
        stopForegroundAndRemoveNotification()
        maybeSavePlayerQueue()
        // Stop warm-up, radio, timer, and metadata jobs before releasing player resources.
        coroutineScope.cancel()
        poTokenGenerator.close()
        cipher.release()

        preferences.unregisterOnSharedPreferenceChangeListener(this)

        player.removeListener(this)
        player.stop()
        player.release()

        unregisterReceiver(notificationActionReceiver)
        audioDeviceCallback?.let { callback ->
            audioManager?.unregisterAudioDeviceCallback(callback)
        }
        audioDeviceCallback = null

        mediaSession.isActive = false
        mediaSession.release()
        runBlocking(Dispatchers.IO) { cache.release() }

        loudnessEnhancer?.release()
        bassBoost?.release()
        speakerVirtualizer?.release()

        super.onDestroy()
    }

    override fun shouldBeInvincible(): Boolean {
        return !player.shouldBePlaying
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        if (bitmapProvider.setDefaultBitmap() && player.currentMediaItem != null) {
            notificationManager?.notify(NotificationId, notification())
        }
        super.onConfigurationChanged(newConfig)
    }

    override fun onPlaybackStatsReady(
        eventTime: AnalyticsListener.EventTime,
        playbackStats: PlaybackStats
    ) {
        val mediaItem =
            eventTime.timeline.getWindow(eventTime.windowIndex, Timeline.Window()).mediaItem

        val totalPlayTimeMs = playbackStats.totalPlayTimeMs

        if (totalPlayTimeMs > 5000) {
            query {
                Database.incrementTotalPlayTimeMs(mediaItem.mediaId, totalPlayTimeMs)
            }
        }

        if (totalPlayTimeMs > 30000) {
            query {
                try {
                    Database.insert(
                        Event(
                            songId = mediaItem.mediaId,
                            timestamp = System.currentTimeMillis(),
                            playTime = totalPlayTimeMs
                        )
                    )
                } catch (_: SQLException) {
                }
            }
        }
    }

    override fun onPlayerError(error: PlaybackException) {
        val mediaId = player.currentMediaItem?.mediaId
        Log.e(
            TAG,
            "playback failed: code=${error.errorCode} message=${error.message}",
            error
        )

        if (mediaId == null) return

        // Refresh expired YouTube stream URLs before retrying. Calling prepare() alone can
        // reuse the old signed URL from the resolver ring buffer, so explicitly invalidate it.
        if (error.errorCode in 2000..2999 && playbackRecoveryAttempts < 4) {
            playbackRecoveryAttempts += 1
            val attempt = playbackRecoveryAttempts
            forceStreamRefresh.add(mediaId)
            Handler(mainLooper).postDelayed({
                if (
                    player.currentMediaItem?.mediaId == mediaId &&
                    player.playbackState == Player.STATE_IDLE
                ) {
                    Log.w(TAG, "refreshing stream and retrying playback (attempt $attempt)")
                    player.prepare()
                    player.play()
                }
            }, 1500L * attempt)
            return
        }

        // A track that still cannot play must not leave the rest of the queue stalled.
        Handler(mainLooper).postDelayed({
            if (
                player.currentMediaItem?.mediaId == mediaId &&
                player.playbackState == Player.STATE_IDLE
            ) {
                when {
                    player.hasNextMediaItem() -> player.seekToNextMediaItem()
                    player.mediaItemCount > 1 -> player.seekTo(0, 0)
                    else -> return@postDelayed
                }
                player.prepare()
                player.play()
                Log.w(TAG, "skipped failed track and resumed the queue")
            }
        }, 700L)
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        playbackRecoveryAttempts = 0
        maybeRecoverPlaybackError()
        maybeNormalizeVolume()
        maybeProcessRadio()

        if (mediaItem == null) {
            bitmapProvider.listener?.invoke(null)
        } else if (mediaItem.mediaMetadata.artworkUri == bitmapProvider.lastUri) {
            bitmapProvider.listener?.invoke(bitmapProvider.lastBitmap)
        }

        if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO || reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK) {
            updateMediaSessionQueue(player.currentTimeline)
        }
    }

    override fun onAudioSessionIdChanged(audioSessionId: Int) {
        applyAudioEnhancements()
        maybeNormalizeVolume()
    }

    override fun onTimelineChanged(timeline: Timeline, reason: Int) {
        if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) {
            updateMediaSessionQueue(timeline)
        }
    }

    private fun updateMediaSessionQueue(timeline: Timeline) {
        val builder = MediaDescription.Builder()

        val currentMediaItemIndex = player.currentMediaItemIndex
        val lastIndex = timeline.windowCount - 1
        var startIndex = currentMediaItemIndex - 7
        var endIndex = currentMediaItemIndex + 7

        if (startIndex < 0) {
            endIndex -= startIndex
        }

        if (endIndex > lastIndex) {
            startIndex -= (endIndex - lastIndex)
            endIndex = lastIndex
        }

        startIndex = startIndex.coerceAtLeast(0)

        mediaSession.setQueue(
            List(endIndex - startIndex + 1) { index ->
                val mediaItem = timeline.getWindow(index + startIndex, Timeline.Window()).mediaItem
                MediaSession.QueueItem(
                    builder
                        .setMediaId(mediaItem.mediaId)
                        .setTitle(mediaItem.mediaMetadata.title)
                        .setSubtitle(mediaItem.mediaMetadata.artist)
                        .setIconUri(mediaItem.mediaMetadata.artworkUri)
                        .build(),
                    (index + startIndex).toLong()
                )
            }
        )
    }

    private fun maybeRecoverPlaybackError() {
        if (player.playerError != null) {
            player.prepare()
        }
    }

    private fun maybeProcessRadio() {
        radio?.let { radio ->
            if (player.mediaItemCount - player.currentMediaItemIndex <= 3) {
                coroutineScope.launch(Dispatchers.Main) {
                    player.addMediaItems(radio.process())
                }
            }
        }
    }

    private fun maybeSavePlayerQueue() {
        if (!isPersistentQueueEnabled) return

        val mediaItems = player.currentTimeline.mediaItems
        // If restoration has not completed and the player is still empty, preserve the
        // saved database queue. If the user has already started a new queue, save that instead.
        if (!isQueueRestored && mediaItems.isEmpty()) return

        val mediaItemIndex = player.currentMediaItemIndex
        val mediaItemPosition = player.currentPosition

        mediaItems.mapIndexed { index, mediaItem ->
            QueuedMediaItem(
                mediaItem = mediaItem,
                position = if (index == mediaItemIndex) mediaItemPosition else null
            )
        }.let { queuedMediaItems ->
            query {
                Database.clearQueue()
                Database.insert(queuedMediaItems)
            }
        }
    }

    private fun maybeRestorePlayerQueue() {
        if (!isPersistentQueueEnabled) return

        coroutineScope.launch {
            val queuedSong = withContext(Dispatchers.IO) { Database.queue() }
            if (queuedSong.isEmpty()) {
                withContext(Dispatchers.Main) { isQueueRestored = true }
                return@launch
            }

            val index = queuedSong.indexOfFirst { it.position != null }.coerceAtLeast(0)

            withContext(Dispatchers.Main) {
                player.setMediaItems(
                    queuedSong.map { mediaItem ->
                        mediaItem.mediaItem.buildUpon()
                            .setUri(mediaItem.mediaItem.mediaId)
                            .setCustomCacheKey(mediaItem.mediaItem.mediaId)
                            .build().apply {
                                mediaMetadata.extras?.putBoolean("isFromPersistentQueue", true)
                            }
                    },
                    index,
                    queuedSong[index].position ?: C.TIME_UNSET
                )
                player.prepare()
                isQueueRestored = true

                isNotificationStarted = true
                startForegroundService(this@PlayerService, intent<PlayerService>())
                startForeground(NotificationId, notification())
            }

            // Keep the saved queue intact if the service is cancelled before player restoration.
            withContext(Dispatchers.IO) { Database.clearQueue() }
        }
    }

    private fun maybeNormalizeVolume() {
        if (!preferences.getBoolean(volumeNormalizationKey, false)) {
            loudnessEnhancer?.enabled = false
            loudnessEnhancer?.release()
            loudnessEnhancer = null
            volumeNormalizationJob?.cancel()
            player.volume = 1f
            return
        }

        if (loudnessEnhancer == null) {
            loudnessEnhancer = LoudnessEnhancer(player.audioSessionId)
        }

        player.currentMediaItem?.mediaId?.let { songId ->
            volumeNormalizationJob?.cancel()
            volumeNormalizationJob = coroutineScope.launch(Dispatchers.Main) {
                Database.loudnessDb(songId).cancellable().collectLatest { loudnessDb ->
                    try {
                        loudnessEnhancer?.setTargetGain(-((loudnessDb ?: 0f) * 100).toInt() + 500)
                        loudnessEnhancer?.enabled = true
                    } catch (_: Exception) { }
                }
            }
        }
    }

    /**
     * Shuffle and repeat are not transport actions on the framework session -- only on the
     * compat one -- so they ride along as custom actions, which is also what lets each icon
     * reflect the current mode instead of being a static glyph.
     */
    @Suppress("DEPRECATION") // Keep the existing surround effect on Android versions that still provide it.
    private fun applyAudioEnhancements() {
        val sessionId = player.audioSessionId

        // Audio effects are attached to an audio session. Recreate them if ExoPlayer
        // changes that session so toggles continue to affect the active output.
        if (audioEffectsSessionId != sessionId) {
            runCatching { loudnessEnhancer?.release() }
            runCatching { bassBoost?.release() }
            runCatching { speakerVirtualizer?.release() }
            loudnessEnhancer = null
            bassBoost = null
            speakerVirtualizer = null
            audioEffectsSessionId = sessionId
        }

        runCatching {
            if (preferences.getBoolean(deepBassKey, false)) {
                if (bassBoost == null) bassBoost = BassBoost(0, sessionId)
                bassBoost?.let { effect ->
                    if (effect.strengthSupported) effect.setStrength(600)
                    effect.enabled = true
                }
            } else {
                bassBoost?.enabled = false
                bassBoost?.release()
                bassBoost = null
            }
        }
        runCatching {
            if (preferences.getBoolean(speakerSurroundKey, false)) {
                if (speakerVirtualizer == null) speakerVirtualizer = android.media.audiofx.Virtualizer(0, sessionId)
                speakerVirtualizer?.let { effect ->
                    if (effect.strengthSupported) effect.setStrength(500)
                    effect.enabled = true
                }
            } else {
                speakerVirtualizer?.enabled = false
                speakerVirtualizer?.release()
                speakerVirtualizer = null
            }
        }
    }

    private val playbackState: PlaybackState
        get() = PlaybackState.Builder()
            .setActions(BaseActions)
            .setState(player.androidPlaybackState, player.currentPosition, 1f)
            .setBufferedPosition(player.bufferedPosition)
            .addCustomAction(
                PlaybackState.CustomAction.Builder(
                    ACTION_SHUFFLE,
                    if (player.shuffleModeEnabled) "Shuffle on" else "Shuffle",
                    if (player.shuffleModeEnabled) R.drawable.shuffle else R.drawable.shuffle_off
                ).build()
            )
            .addCustomAction(
                PlaybackState.CustomAction.Builder(
                    ACTION_REPEAT,
                    when (player.repeatMode) {
                        Player.REPEAT_MODE_ONE -> "Repeat one"
                        Player.REPEAT_MODE_ALL -> "Repeat all"
                        else -> "Repeat"
                    },
                    when (player.repeatMode) {
                        Player.REPEAT_MODE_ONE -> R.drawable.repeat_one
                        Player.REPEAT_MODE_ALL -> R.drawable.repeat
                        else -> R.drawable.repeat_off
                    }
                ).build()
            )
            .addCustomAction(
                PlaybackState.CustomAction
                    .Builder(ACTION_START_RADIO, "Start radio", R.drawable.radio)
                    .build()
            )
            .build()

    /**
     * Keeps [isCurrentSongLiked] in step with the database so the heart in the car reflects a
     * like made on the phone, and vice versa, without either side polling.
     */
    private fun watchLikeStatus() {
        likeStatusJob?.cancel()
        val songId = player.currentMediaItem?.mediaId ?: run {
            isCurrentSongLiked = false
            return
        }

        likeStatusJob = coroutineScope.launch(Dispatchers.Main) {
            Database.likedAt(songId).cancellable().collectLatest { likedAt ->
                isCurrentSongLiked = likedAt != null
                if (player.duration != C.TIME_UNSET) mediaSession.setMetadata(
                    metadataBuilder
                        .putRating(
                            MediaMetadata.METADATA_KEY_USER_RATING,
                            Rating.newHeartRating(isCurrentSongLiked)
                        )
                        .build()
                )
            }
        }
    }

    private fun maybeShowSongCoverInLockScreen() {
        val bitmap =
            if (isAtLeastAndroid13 || isShowingThumbnailInLockscreen) bitmapProvider.bitmap else null

        metadataBuilder.putBitmap(MediaMetadata.METADATA_KEY_ART, bitmap)

        if (isAtLeastAndroid13 && player.currentMediaItemIndex == 0) {
            metadataBuilder.putText(
                MediaMetadata.METADATA_KEY_TITLE,
                "${player.mediaMetadata.title} "
            )
        }

        mediaSession.setMetadata(metadataBuilder.build())
    }

    @SuppressLint("NewApi")
    private fun maybeResumePlaybackWhenDeviceConnected() {
        if (preferences.getBoolean(resumePlaybackWhenDeviceConnectedKey, false)) {
            if (audioManager == null) {
                audioManager = getSystemService(AUDIO_SERVICE) as AudioManager?
            }

            audioDeviceCallback = object : AudioDeviceCallback() {
                private fun canPlayMusic(audioDeviceInfo: AudioDeviceInfo): Boolean {
                    if (!audioDeviceInfo.isSink) return false

                    return audioDeviceInfo.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                            audioDeviceInfo.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                            audioDeviceInfo.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                            audioDeviceInfo.type == AudioDeviceInfo.TYPE_USB_HEADSET
                }

                override fun onAudioDevicesAdded(addedDevices: Array<AudioDeviceInfo>) {
                    if (!player.isPlaying && addedDevices.any(::canPlayMusic)) {
                        player.play()
                    }
                }

                override fun onAudioDevicesRemoved(removedDevices: Array<AudioDeviceInfo>) = Unit
            }

            audioManager?.registerAudioDeviceCallback(audioDeviceCallback, handler)

        } else {
            audioManager?.unregisterAudioDeviceCallback(audioDeviceCallback)
            audioDeviceCallback = null
        }
    }

    private fun sendOpenEqualizerIntent() {
        sendBroadcast(
            Intent(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION).apply {
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, player.audioSessionId)
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
                putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
            }
        )
    }

    private fun sendCloseEqualizerIntent() {
        sendBroadcast(
            Intent(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION).apply {
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, player.audioSessionId)
            }
        )
    }

    private val Player.androidPlaybackState: Int
        get() = when (playbackState) {
            Player.STATE_BUFFERING -> if (playWhenReady) PlaybackState.STATE_BUFFERING else PlaybackState.STATE_PAUSED
            Player.STATE_READY -> if (playWhenReady) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
            Player.STATE_ENDED -> PlaybackState.STATE_STOPPED
            Player.STATE_IDLE -> PlaybackState.STATE_NONE
            else -> PlaybackState.STATE_NONE
        }

    override fun onEvents(player: Player, events: Player.Events) {
        if (events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)) watchLikeStatus()

        if (player.duration != C.TIME_UNSET) {
            mediaSession.setMetadata(
                metadataBuilder
                    .putText(MediaMetadata.METADATA_KEY_TITLE, player.mediaMetadata.title)
                    .putText(MediaMetadata.METADATA_KEY_ARTIST, player.mediaMetadata.artist)
                    .putText(MediaMetadata.METADATA_KEY_ALBUM, player.mediaMetadata.albumTitle)
                    .putLong(MediaMetadata.METADATA_KEY_DURATION, player.duration)
                    // The notification bitmap is sized for a phone; giving the car a URI instead
                    // lets it fetch artwork at whatever size its own screen wants.
                    .putString(
                        MediaMetadata.METADATA_KEY_ALBUM_ART_URI,
                        player.mediaMetadata.artworkUri?.toString().thumbnail(NowPlayingArtworkSize)
                    )
                    .putString(
                        MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI,
                        player.mediaMetadata.artworkUri?.toString().thumbnail(NowPlayingArtworkSize)
                    )
                    .putRating(
                        MediaMetadata.METADATA_KEY_USER_RATING,
                        Rating.newHeartRating(isCurrentSongLiked)
                    )
                    .build()
            )
        }


        mediaSession.setPlaybackState(playbackState)

        if (events.containsAny(
                Player.EVENT_PLAYBACK_STATE_CHANGED,
                Player.EVENT_PLAY_WHEN_READY_CHANGED,
                Player.EVENT_IS_PLAYING_CHANGED,
                Player.EVENT_POSITION_DISCONTINUITY
            )
        ) {
            val notification = notification()

            if (notification == null) {
                isNotificationStarted = false
                makeInvincible(false)
                stopForegroundKeepingNotification()
                sendCloseEqualizerIntent()
                notificationManager?.cancel(NotificationId)
                return
            }

            if (player.shouldBePlaying && !isNotificationStarted) {
                isNotificationStarted = true
                mediaSession.isActive = true
                startForegroundService(this@PlayerService, intent<PlayerService>())
                startForeground(NotificationId, notification)
                makeInvincible(false)
                sendOpenEqualizerIntent()
            } else {
                if (!player.shouldBePlaying) {
                    isNotificationStarted = false
                    stopForegroundKeepingNotification()
                    makeInvincible(true)
                    sendCloseEqualizerIntent()
                }
                notificationManager?.notify(NotificationId, notification)
            }
        }
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences, key: String?) {
        when (key) {
            persistentQueueKey -> {
                isPersistentQueueEnabled =
                    sharedPreferences.getBoolean(key, isPersistentQueueEnabled)
                if (isPersistentQueueEnabled && !isQueueRestored) {
                    if (player.mediaItemCount > 0) {
                        isQueueRestored = true
                    } else {
                        maybeRestorePlayerQueue()
                    }
                }
            }

            volumeNormalizationKey -> maybeNormalizeVolume()
            deepBassKey, speakerSurroundKey -> applyAudioEnhancements()

            resumePlaybackWhenDeviceConnectedKey -> maybeResumePlaybackWhenDeviceConnected()

            isInvincibilityEnabledKey -> isInvincibilityEnabled =
                sharedPreferences.getBoolean(key, isInvincibilityEnabled)

            skipSilenceKey -> player.skipSilenceEnabled = sharedPreferences.getBoolean(key, false)
            isShowingThumbnailInLockscreenKey -> {
                isShowingThumbnailInLockscreen = sharedPreferences.getBoolean(key, true)
                maybeShowSongCoverInLockScreen()
            }

            trackLoopEnabledKey, queueLoopEnabledKey -> {
                player.repeatMode = when {
                    preferences.getBoolean(trackLoopEnabledKey, false) -> Player.REPEAT_MODE_ONE
                    preferences.getBoolean(queueLoopEnabledKey, true) -> Player.REPEAT_MODE_ALL
                    else -> Player.REPEAT_MODE_OFF
                }
            }
        }
    }

    override fun notification(): Notification? {
        if (player.currentMediaItem == null) return null

        val playIntent = Action.play.pendingIntent(this)
        val pauseIntent = Action.pause.pendingIntent(this)
        val nextIntent = Action.next.pendingIntent(this)
        val prevIntent = Action.previous.pendingIntent(this)

        val mediaMetadata = player.mediaMetadata

        val builder = notificationBuilder()
            .setContentTitle(mediaMetadata.title)
            .setContentText(mediaMetadata.artist)
            .setSubText(player.playerError?.message)
            .setLargeIcon(bitmapProvider.bitmap)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setSmallIcon(player.playerError?.let { R.drawable.alert_circle }
                ?: R.drawable.app_icon)
            .setOngoing(false)
            .setContentIntent(activityPendingIntent<MainActivity>(
                flags = PendingIntent.FLAG_UPDATE_CURRENT
            ) {
                putExtra("expandPlayerBottomSheet", true)
            })
            .setDeleteIntent(broadCastPendingIntent<NotificationDismissReceiver>())
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setStyle(
                Notification.MediaStyle()
                    .setShowActionsInCompactView(0, 1, 2)
                    .setMediaSession(mediaSession.sessionToken)
            )
            .addAction(Notification.Action.Builder(Icon.createWithResource(applicationContext, R.drawable.play_skip_back), "Skip back", prevIntent).build())
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(applicationContext, if (player.shouldBePlaying) R.drawable.pause else R.drawable.play),
                    if (player.shouldBePlaying) "Pause" else "Play",
                    if (player.shouldBePlaying) pauseIntent else playIntent
                ).build()
            )
            .addAction(Notification.Action.Builder(Icon.createWithResource(applicationContext, R.drawable.play_skip_forward), "Skip forward", nextIntent).build())

        bitmapProvider.load(mediaMetadata.artworkUri) { bitmap ->
            maybeShowSongCoverInLockScreen()
            notificationManager?.notify(NotificationId, builder.setLargeIcon(bitmap).build())
        }

        return builder.build()
    }

    private fun createNotificationChannel() {
        notificationManager = getSystemService()

        if (!isAtLeastAndroid8) return

        notificationManager?.run {
            if (getNotificationChannel(NotificationChannelId) == null) {
                createNotificationChannel(
                    NotificationChannel(
                        NotificationChannelId,
                        "Now playing",
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        setSound(null, null)
                        enableLights(false)
                        enableVibration(false)
                    }
                )
            }

            if (getNotificationChannel(SleepTimerNotificationChannelId) == null) {
                createNotificationChannel(
                    NotificationChannel(
                        SleepTimerNotificationChannelId,
                        "Sleep timer",
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        setSound(null, null)
                        enableLights(false)
                        enableVibration(false)
                    }
                )
            }
        }
    }

    /**
     * Prepares everything playback needs before a track is ever requested.
     *
     * Resolving a stream is a synchronous callback on an ExoPlayer loader thread, so anything not
     * ready by then has to be waited for inline: a visitor-id round trip, a ~2.9 MB player script
     * download, two WebViews and a BotGuard cold start. Doing that lazily made the first play of a
     * session stall for several seconds and put WebView construction on the main thread while the
     * UI was still settling. Warming up here means the resolver usually finds a cached answer, and
     * a cold start only ever costs the warm-up coroutine.
     */
    private fun warmUpPlaybackPipeline() {
        coroutineScope.launch {
            // Logged before anything can fail, and offline too: these five numbers say exactly
            // which browse tabs the car will be able to fill, which is otherwise only knowable
            // by plugging into a car and looking.
            runCatching {
                Log.i(
                    TAG,
                    "library: songs=${Database.songsByPlayTimeDesc().first().size} " +
                        "artists=${Database.artistsInLibrary().first().size} " +
                        "albums=${Database.albumsInLibrary().first().size} " +
                        "playlists=${Database.playlistPreviewsByDateAddedDesc().first().size} " +
                        "liked=${Database.likedSongsCount().first()}"
                )
            }

            val session = runCatching { VisitorData.get() }.getOrNull()
            if (session == null) {
                // Warn, not debug: this survives into release, where it is the only clue that
                // the pipeline degraded rather than failed outright.
                Log.w(TAG, "warm-up: no visitor id (${VisitorData.lastFailure}), playback will retry")
                return@launch
            }

            val cipherReady = runCatching { cipher.ensureReady(this@PlayerService) }.getOrDefault(false)

            // Minting against a throwaway id is enough to pay for the BotGuard cold start; the
            // session-bound half of the result is what later calls reuse.
            val token = runCatching {
                poTokenGenerator.awaitWebClientPoToken(WarmUpVideoId, session)
            }.onFailure {
                Log.w(TAG, "warm-up: poToken threw ${it.javaClass.simpleName}: ${it.message}")
            }.getOrNull()

            Log.i(TAG, "warm-up done: cipher=$cipherReady token=${token != null}")
        }
    }

    private fun createCacheDataSource(): DataSource.Factory {
        return CacheDataSource.Factory().setCache(cache).apply {
            setUpstreamDataSourceFactory(
                DefaultHttpDataSource.Factory()
                    .setConnectTimeoutMs(20000)
                    .setReadTimeoutMs(30000)
                    .setUserAgent("Mozilla/5.0 (Windows NT 10.0; rv:91.0) Gecko/20100101 Firefox/91.0")
            )
        }
    }

    private fun createDataSourceFactory(): DataSource.Factory {
        val chunkLength = 512 * 1024L
        val ringBuffer = RingBuffer<Pair<String, Uri>?>(2) { null }

        return ResolvingDataSource.Factory(createCacheDataSource()) { dataSpec ->
            val videoId = dataSpec.key ?: error("A key must be set")

            // Podcast media items carry their direct RSS enclosure URL in the cache key.
            // Bypass the YouTube resolver and stream directly from the RSS audio URL.
            if (videoId.startsWith("podcast:")) {
                dataSpec
            } else if (cache.isCached(videoId, dataSpec.position, chunkLength)) {
                dataSpec
            } else if (
                !forceStreamRefresh.contains(videoId) &&
                videoId == ringBuffer.getOrNull(0)?.first
            ) {
                dataSpec.withUri(ringBuffer.getOrNull(0)!!.second)
            } else if (
                !forceStreamRefresh.contains(videoId) &&
                videoId == ringBuffer.getOrNull(1)?.first
            ) {
                dataSpec.withUri(ringBuffer.getOrNull(1)!!.second)
            } else {
                when (videoId) {
                    else -> {
                        // A proof-of-origin token is what lifts YouTube's ~1 MB cap. One is
                        // bound to the session and travels with the /player request; the other is
                        // bound to the video and is appended to the stream URL further down.
                        // Full-length playback needs three things together: the web client, a
                        // proof-of-origin token bound to the session, and the signature timestamp
                        // taken from YouTube's player script. Any one missing and the response is
                        // either UNPLAYABLE or capped at roughly a megabyte.
                        val session = runBlocking(Dispatchers.IO) { VisitorData.get() }
                        val cipherReady = runBlocking(Dispatchers.IO) {
                            cipher.ensureReady(this@PlayerService)
                        }
                        val poToken = session?.let { poTokenGenerator.getWebClientPoToken(videoId, it) }

                        val useWebClient = cipherReady && poToken != null
                        // Kept at info: this one line is what identifies a broken playback
                        // pipeline in the field, and it carries no values, only whether each
                        // piece resolved.
                        Log.i(
                            TAG,
                            "resolver: webClient=$useWebClient cipher=$cipherReady " +
                                "sts=${cipher.signatureTimestamp} poToken=${poToken != null}"
                        )

                        val playerContext =
                            if (useWebClient) InnertubeContext.DefaultWeb.withVisitorData(session)
                            else InnertubeContext.DefaultAndroidVr

                        val urlResult = runBlocking(Dispatchers.IO) {
                            Innertube.player(
                                PlayerBody(
                                    videoId = videoId,
                                    context = playerContext,
                                    serviceIntegrityDimensions = poToken?.playerRequestPoToken
                                        ?.takeIf { useWebClient }
                                        ?.let { PlayerBody.ServiceIntegrityDimensions(it) },
                                    playbackContext = cipher.signatureTimestamp
                                        ?.takeIf { useWebClient }
                                        ?.let {
                                            PlayerBody.PlaybackContext(
                                                PlayerBody.PlaybackContext.ContentPlaybackContext(it)
                                            )
                                        }
                                )
                            )
                        }?.mapCatching { body ->
                            val status = body.playabilityStatus?.status
                            val returnedVideoId = body.videoDetails?.videoId

                            // Logged before anything can throw. A track that will not play leaves
                            // no other trace, and the reason is YouTube's own wording.
                            if (status != "OK") Log.i(
                                TAG,
                                "player refused $videoId: status=$status " +
                                    "reason=${body.playabilityStatus?.reason} webClient=$useWebClient"
                            )

                            // Only compare ids when a video actually came back. A refusal carries
                            // no videoDetails at all, so the old unconditional check turned every
                            // failure -- deleted, region-locked, bot-checked -- into "the returned
                            // video id doesn't match the requested one", and threw before the
                            // status below could give the real reason.
                            if (returnedVideoId != null && returnedVideoId != videoId) {
                                throw VideoIdMismatchException()
                            }

                            when (status) {
                                "OK" -> body.streamingData?.let { streaming ->
                                    if (preferences.getBoolean(prefer320KbpsKey, true)) {
                                        streaming.preferred320KbpsFormat
                                    } else {
                                        streaming.highestQualityFormat
                                    }
                                }?.let { format ->
                                    val mediaItem = runBlocking(Dispatchers.Main) {
                                        player.findNextMediaItemById(videoId)
                                    }

                                    if (mediaItem?.mediaMetadata?.extras?.getString("durationText") == null) {
                                        format.approxDurationMs?.div(1000)
                                            ?.let(DateUtils::formatElapsedTime)?.removePrefix("0")
                                            ?.let { durationText ->
                                                mediaItem?.mediaMetadata?.extras?.putString(
                                                    "durationText",
                                                    durationText
                                                )
                                                Database.updateDurationText(videoId, durationText)
                                            }
                                    }

                                    query {
                                        mediaItem?.let(Database::insert)

                                        Database.insert(
                                            it.vfsfitvnm.vimusic.models.Format(
                                                songId = videoId,
                                                itag = format.itag,
                                                mimeType = format.mimeType,
                                                bitrate = format.bitrate,
                                                loudnessDb = body.playerConfig?.audioConfig?.normalizedLoudnessDb,
                                                contentLength = format.contentLength,
                                                lastModified = format.lastModified
                                            )
                                        )
                                    }

                                    // Decipher the signature and de-throttle `n`, then append the
                                    // video-bound token; the stream stays capped without it.
                                    val resolved = runBlocking(Dispatchers.IO) {
                                        cipher.resolve(format.url, format.signatureCipher)
                                    } ?: format.url

                                    resolved?.let { plain ->
                                        poToken?.streamingDataPoToken
                                            ?.takeIf { useWebClient }
                                            ?.let { pot ->
                                                plain + (if ('?' in plain) "&" else "?") +
                                                    "pot=" + Uri.encode(pot)
                                            } ?: plain
                                    }
                                } ?: throw PlayableFormatNotFoundException()

                                "UNPLAYABLE" -> throw UnplayableException()
                                "LOGIN_REQUIRED" -> throw LoginRequiredException()
                                else -> throw PlaybackException(
                                    status,
                                    null,
                                    PlaybackException.ERROR_CODE_REMOTE_ERROR
                                )
                            }
                        }

                        urlResult?.getOrThrow()?.let { url ->
                            ringBuffer.append(videoId to url.toUri())
                            forceStreamRefresh.remove(videoId)
                            dataSpec.withUri(url.toUri())
                                .subrange(dataSpec.uriPositionOffset, chunkLength)
                        } ?: throw PlaybackException(
                            null,
                            urlResult?.exceptionOrNull(),
                            PlaybackException.ERROR_CODE_REMOTE_ERROR
                        )
                    }
                }
            }
        }
    }

    private fun createMediaSourceFactory(): MediaSource.Factory {
        return DefaultMediaSourceFactory(createDataSourceFactory(), createExtractorsFactory())
    }

    private fun stopForegroundAndRemoveNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        notificationManager?.cancel(NotificationId)
    }

    private fun stopForegroundKeepingNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_DETACH)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(false)
        }
    }

    @Suppress("DEPRECATION")
    private fun notificationBuilder(): Notification.Builder = if (isAtLeastAndroid8) {
        Notification.Builder(applicationContext, NotificationChannelId)
    } else {
        Notification.Builder(applicationContext)
    }

    private fun createExtractorsFactory(): ExtractorsFactory {
        // Podcasts commonly use MP3, AAC/ADTS, Ogg and MP4 formats.
        return DefaultExtractorsFactory()
    }

    private fun createRendersFactory(): RenderersFactory {
        val audioSink = DefaultAudioSink.Builder(applicationContext)
            .setEnableFloatOutput(false)
            .setAudioProcessorChain(
                DefaultAudioProcessorChain(
                    emptyArray(),
                    SilenceSkippingAudioProcessor(2_000_000, 0.01f, 2_000_000, 0, 256),
                    SonicAudioProcessor()
                )
            )
            .build()

        return RenderersFactory { handler: Handler?, _, audioListener: AudioRendererEventListener?, _, _ ->
            arrayOf(
                MediaCodecAudioRenderer(
                    this,
                    MediaCodecSelector.DEFAULT,
                    handler,
                    audioListener,
                    audioSink
                )
            )
        }
    }

    inner class Binder : AndroidBinder() {
        val player: ExoPlayer
            get() = this@PlayerService.player

        val cache: Cache
            get() = this@PlayerService.cache

        val mediaSession
            get() = this@PlayerService.mediaSession

        val sleepTimerMillisLeft: StateFlow<Long?>?
            get() = timerJob?.millisLeft

        private var radioJob: Job? = null

        var isLoadingRadio by mutableStateOf(false)
            private set

        fun setBitmapListener(listener: ((Bitmap?) -> Unit)?) {
            bitmapProvider.listener = listener
        }

        fun startSleepTimer(delayMillis: Long) {
            timerJob?.cancel()

            timerJob = coroutineScope.timer(delayMillis) {
                val notification = NotificationCompat
                    .Builder(this@PlayerService, SleepTimerNotificationChannelId)
                    .setContentTitle("Sleep timer ended")
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .setOnlyAlertOnce(true)
                    .setShowWhen(true)
                    .setSmallIcon(R.drawable.app_icon)
                    .build()

                notificationManager?.notify(SleepTimerNotificationId, notification)

                stopSelf()
                exitProcess(0)
            }
        }

        fun cancelSleepTimer() {
            timerJob?.cancel()
            timerJob = null
        }

        fun setupRadio(endpoint: NavigationEndpoint.Endpoint.Watch?) =
            startRadio(endpoint = endpoint, justAdd = true)

        fun playRadio(endpoint: NavigationEndpoint.Endpoint.Watch?) =
            startRadio(endpoint = endpoint, justAdd = false)

        private fun startRadio(endpoint: NavigationEndpoint.Endpoint.Watch?, justAdd: Boolean) {
            radioJob?.cancel()
            radio = null
            YouTubeRadio(
                endpoint?.videoId,
                endpoint?.playlistId,
                endpoint?.playlistSetVideoId,
                endpoint?.params
            ).let {
                isLoadingRadio = true
                radioJob = coroutineScope.launch(Dispatchers.Main) {
                    if (justAdd) {
                        player.addMediaItems(it.process().drop(1))
                    } else {
                        player.forcePlayFromBeginning(it.process())
                    }
                    radio = it
                    isLoadingRadio = false
                }
            }
        }

        fun stopRadio() {
            isLoadingRadio = false
            radioJob?.cancel()
            radio = null
        }
    }

    /**
     * Open so that [PlayerMediaBrowserService] can extend it: Android Auto replaces the session
     * callback when it binds, and the transport controls below have to keep working when it does.
     */
    internal open class SessionCallback(private val player: Player) : MediaSession.Callback() {
        override fun onSetRating(rating: Rating) {
            // Guard hard. hasHeart() is false for every rating that is not a *set* heart --
            // thumbs, stars, or an unrated placeholder -- and the old code turned all of those
            // into "clear the like", so an unrelated controller could silently wipe a favourite.
            if (rating.ratingStyle != Rating.RATING_HEART || !rating.isRated) {
                Log.i(TAG, "ignoring non-heart rating (style=${rating.ratingStyle} rated=${rating.isRated})")
                return
            }

            val songId = player.currentMediaItem?.mediaId ?: return
            val likedAt = if (rating.hasHeart()) System.currentTimeMillis() else null
            Log.i(TAG, "like via media session: song=$songId liked=${likedAt != null}")
            query { Database.like(songId, likedAt) }
        }

        override fun onCustomAction(action: String, extras: Bundle?) = when (action) {
            ACTION_SHUFFLE -> player.shuffleModeEnabled = !player.shuffleModeEnabled

            // Cycles off -> all -> one, the order a driver expects from a single button.
            ACTION_REPEAT -> player.repeatMode = when (player.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }

            else -> Unit
        }

        // Android Auto's browser callback overrides this with local-library voice search.
        override fun onPlayFromSearch(query: String?, extras: Bundle?) = Unit

        override fun onPlay() = player.play()
        override fun onPause() = player.pause()
        override fun onSkipToPrevious() = runCatching(player::forceSeekToPrevious).let { }
        override fun onSkipToNext() = runCatching(player::forceSeekToNext).let { }
        override fun onSeekTo(pos: Long) = player.seekTo(pos)
        override fun onStop() = player.pause()
        override fun onRewind() = player.seekToDefaultPosition()
        override fun onSkipToQueueItem(id: Long) = runCatching { player.seekToDefaultPosition(id.toInt()) }.let { }
    }

    private class NotificationActionReceiver(private val player: Player) : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Action.pause.value -> player.pause()
                Action.play.value -> player.play()
                Action.next.value -> player.forceSeekToNext()
                Action.previous.value -> player.forceSeekToPrevious()
            }
        }
    }

    class NotificationDismissReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // Dismissing the media notification is a UI action, not a playback-stop
            // command. Keep the media service and active queue alive while audio plays.
            // When playback is paused, onTaskRemoved/service lifecycle handles cleanup.
        }
    }

    @JvmInline
    private value class Action(val value: String) {
        fun pendingIntent(context: Context): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                100,
                Intent(value).setPackage(context.packageName),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

        companion object {
            val pause = Action("net.m4j.ViMusic.pause")
            val play = Action("net.m4j.ViMusic.play")
            val next = Action("net.m4j.ViMusic.next")
            val previous = Action("net.m4j.ViMusic.previous")
        }
    }

    private companion object {
        const val TAG = "PlayerService"

        /**
         * Any stable id works; the token minted for it is discarded. It exists only so the
         * BotGuard cold start happens during warm-up rather than on the first play.
         */
        const val WarmUpVideoId = "jNQXAC9IVRw"

        const val NotificationId = 1001
        const val NotificationChannelId = "default_channel_id"

        const val SleepTimerNotificationId = 1002
        const val SleepTimerNotificationChannelId = "sleep_timer_channel_id"
    }
}
