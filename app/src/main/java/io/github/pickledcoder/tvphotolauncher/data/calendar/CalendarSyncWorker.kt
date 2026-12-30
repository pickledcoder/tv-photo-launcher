package io.github.pickledcoder.tvphotolauncher.data.calendar

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

/** Periodic background worker that refreshes family Google Calendar events. */
@HiltWorker
class CalendarSyncWorker
    @AssistedInject
    constructor(
        @Assisted appContext: Context,
        @Assisted workerParams: WorkerParameters,
        private val calendarRepository: CalendarRepository,
    ) : CoroutineWorker(appContext, workerParams) {
        override suspend fun doWork(): Result {
            calendarRepository.syncNow()
            return Result.success()
        }

        companion object {
            private const val WORK_NAME = "calendar_periodic_sync"

            fun schedule(context: Context) {
                val request =
                    PeriodicWorkRequestBuilder<CalendarSyncWorker>(30, TimeUnit.MINUTES)
                        .build()
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request,
                )
            }
        }
    }
