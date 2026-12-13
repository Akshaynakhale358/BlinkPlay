package it.vfsfitvnm.vimusic

import android.app.ActivityManager
import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import it.vfsfitvnm.vimusic.service.PlayerService
import it.vfsfitvnm.vimusic.utils.autoClearCacheEnabledKey
import it.vfsfitvnm.vimusic.utils.preferences

/**
 * Clears transient cache files every 30 minutes while music playback is stopped.
 * Managed Coil image and ExoPlayer audio caches are preserved and use their own
 * configured size limits. User data, downloads, playlists, preferences and the
 * database are not touched.
 */
class DailyCacheCleanupWorker(
    context: Context,
    params: WorkerParameters
) : Worker(context, params) {

    @Suppress("DEPRECATION")
    override fun doWork(): Result {
        if (!applicationContext.preferences.getBoolean(autoClearCacheEnabledKey, true)) {
            return Result.success()
        }

        val activityManager =
            applicationContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager

        val isPlayerServiceRunning = activityManager
            .getRunningServices(Int.MAX_VALUE)
            .any { it.service.className == PlayerService::class.java.name }

        // Never remove cache files while the player service may be using them.
        if (isPlayerServiceRunning) return Result.success()

        // These are managed disk caches with their own LRU/size limits. Keeping
        // them avoids re-downloading artwork and audio every 30-minute cleanup.
        val managedCacheDirectories = setOf("coil", "exoplayer")
        applicationContext.cacheDir.listFiles()?.forEach { file ->
            if (file.name !in managedCacheDirectories) {
                file.deleteRecursively()
            }
        }

        return Result.success()
    }
}
