package dev.ars.egsfreebies.widget

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.ars.egsfreebies.data.DataCache
import dev.ars.egsfreebies.data.ExchangeRates
import dev.ars.egsfreebies.data.PriceConverter
import dev.ars.egsfreebies.data.SettingsStore
import dev.ars.egsfreebies.data.StoreRegion
import dev.ars.egsfreebies.data.StoresRepository

class WidgetRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val settings = SettingsStore(applicationContext)
        val region = StoreRegion.resolve(settings.regionOverride)
        val targetCurrency = PriceConverter.normalizeTarget(settings.currencyOverride)
        val rates = if (targetCurrency != null) ExchangeRates.load(applicationContext) else null
        val raw = StoresRepository().fetchAll(region)
        val snapshot = PriceConverter.convertSnapshot(raw, targetCurrency, rates)
        if (snapshot.hasAnySuccess) {
            DataCache.save(applicationContext, snapshot, region, targetCurrency)
        } else {
            FreebiesWidgetProvider.updateAll(applicationContext)
        }
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "nerfprice-widget-refresh"

        fun enqueue(context: Context) {
            val request = OneTimeWorkRequestBuilder<WidgetRefreshWorker>()
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build(),
                )
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
        }
    }
}
