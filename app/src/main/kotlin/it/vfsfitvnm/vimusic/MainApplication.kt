package it.vfsfitvnm.vimusic

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import it.vfsfitvnm.vimusic.enums.CoilDiskCacheMaxSize
import it.vfsfitvnm.vimusic.utils.coilDiskCacheMaxSizeKey
import it.vfsfitvnm.vimusic.utils.getEnum
import it.vfsfitvnm.vimusic.utils.preferences

class MainApplication : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        DatabaseInitializer(this)

        val cacheCleanup = PeriodicWorkRequestBuilder<DailyCacheCleanupWorker>(
            30, TimeUnit.MINUTES
        ).setInitialDelay(30, TimeUnit.MINUTES).build()

        val workManager = WorkManager.getInstance(this)
        // Remove the previous 24-hour schedule so both periodic workers do not run.
        workManager.cancelUniqueWork("blinkplay_daily_cache_cleanup")
        workManager.enqueueUniquePeriodicWork(
            "blinkplay_cache_cleanup_30m",
            ExistingPeriodicWorkPolicy.UPDATE,
            cacheCleanup
        )
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .crossfade(true)
            .respectCacheHeaders(false)
            .diskCache(
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil"))
                    .maxSizeBytes(
                        preferences.getEnum(
                            coilDiskCacheMaxSizeKey,
                            CoilDiskCacheMaxSize.`128MB`
                        ).bytes
                    )
                    .build()
            )
            .build()
    }
}
