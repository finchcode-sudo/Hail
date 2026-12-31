package com.aistra.hail.work

import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.aistra.hail.HailApp.Companion.app
import com.aistra.hail.app.HailApi
import com.aistra.hail.app.HailData
import java.util.concurrent.TimeUnit

object HWork {
    fun cancelWork(name: String) =
        WorkManager.getInstance(app).cancelUniqueWork(name)

    private fun endWorkName(packageName: String) = "$packageName:end"

    fun hasDeferred(packageName: String): Boolean =
        listOf(packageName, endWorkName(packageName)).any { name ->
            WorkManager.getInstance(app).getWorkInfosForUniqueWork(name).get().any { !it.state.isFinished }
        }

    fun cancelDeferred(packageName: String) {
        cancelWork(packageName)
        cancelWork(endWorkName(packageName))
    }

    fun setDeferredFrozen(packageName: String, frozen: Boolean = true, minutes: Long) {
        cancelWork(endWorkName(packageName))
        enqueueFrozen(packageName, packageName, frozen, minutes, TimeUnit.MINUTES)
    }

    /** Set [frozen] at the start of the range and revert it at the end */
    fun setRangeFrozen(packageName: String, frozen: Boolean, startDelay: Long, endDelay: Long) {
        enqueueFrozen(packageName, packageName, frozen, startDelay, TimeUnit.MILLISECONDS)
        enqueueFrozen(endWorkName(packageName), packageName, !frozen, endDelay, TimeUnit.MILLISECONDS)
    }

    private fun enqueueFrozen(name: String, packageName: String, frozen: Boolean, delay: Long, unit: TimeUnit) {
        WorkManager.getInstance(app).enqueueUniqueWork(
            name,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<FrozenWorker>().setInputData(
                workDataOf(
                    HailData.KEY_PACKAGE to packageName,
                    HailData.KEY_FROZEN to frozen
                )
            ).setInitialDelay(delay, unit).build()
        )
    }

    fun setAutoFreeze(screenOff: Boolean) {
        WorkManager.getInstance(app).enqueueUniqueWork(
            HailApi.ACTION_FREEZE_ALL,
            ExistingWorkPolicy.REPLACE,  // in case the old task has not been executed...
            OneTimeWorkRequestBuilder<AutoFreezeWorker>().run {
                if (screenOff) setInitialDelay(HailData.autoFreezeDelay, TimeUnit.MINUTES)
                setInputData(workDataOf(HailData.ACTION_LOCK to screenOff))
                build()
            }
        )
    }
}