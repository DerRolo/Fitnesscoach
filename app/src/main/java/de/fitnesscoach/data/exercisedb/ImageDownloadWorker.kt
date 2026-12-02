package de.fitnesscoach.data.exercisedb

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import de.fitnesscoach.FitnessApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/** Lädt alle Übungsbilder einmalig aufs Handy (nicht im öffentlichen Repo enthalten). */
class ImageDownloadWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val container = (applicationContext as FitnessApp).container
        val catalog = container.catalog
        // warten, bis der Katalog geladen ist
        var tries = 0
        while (catalog.allImagePaths().isEmpty() && tries++ < 50) delay(100)
        val paths = catalog.allImagePaths()
        if (paths.isEmpty()) return@withContext Result.retry()

        val total = paths.size
        val done = AtomicInteger(paths.count { catalog.imageFile(it).exists() })
        val failed = AtomicInteger(0)
        setProgress(workDataOf(KEY_DONE to done.get(), KEY_TOTAL to total))

        val sem = Semaphore(PARALLEL)
        paths.filterNot { catalog.imageFile(it).exists() }.map { rel ->
            async {
                sem.withPermit {
                    val ok = download(container.http, ExerciseCatalog.IMAGE_BASE_URL + rel, catalog.imageFile(rel))
                    if (ok) done.incrementAndGet() else failed.incrementAndGet()
                    setProgress(workDataOf(KEY_DONE to done.get(), KEY_TOTAL to total))
                }
            }
        }.awaitAll()

        if (failed.get() > 0) Result.retry() else Result.success(workDataOf(KEY_DONE to done.get(), KEY_TOTAL to total))
    }

    private fun download(http: okhttp3.OkHttpClient, url: String, target: File): Boolean = runCatching {
        target.parentFile?.mkdirs()
        val tmp = File(target.path + ".part")
        http.newCall(Request.Builder().url(url).build()).execute().use { resp ->
            if (!resp.isSuccessful) return false
            resp.body?.byteStream()?.use { input -> tmp.outputStream().use { input.copyTo(it) } } ?: return false
        }
        tmp.renameTo(target)
    }.getOrDefault(false)

    companion object {
        const val WORK_NAME = "exercise_images"
        const val KEY_DONE = "done"
        const val KEY_TOTAL = "total"
        private const val PARALLEL = 6

        fun start(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                WORK_NAME, ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<ImageDownloadWorker>().build(),
            )
        }
    }
}
