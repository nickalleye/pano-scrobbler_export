package com.arn.scrobble.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import co.touchlab.kermit.Logger
import com.arn.scrobble.BuildKonfig
import com.arn.scrobble.R
import com.arn.scrobble.api.Scrobblables
import com.arn.scrobble.api.lastfm.Album
import com.arn.scrobble.api.lastfm.Track
import com.arn.scrobble.charts.TimePeriod
import com.arn.scrobble.pref.WidgetPrefs
import com.arn.scrobble.utils.AndroidStuff
import com.arn.scrobble.utils.PanoNotifications
import com.arn.scrobble.utils.PlatformStuff
import com.arn.scrobble.utils.Stuff
import com.arn.scrobble.utils.Stuff.setMidnight
import com.arn.scrobble.utils.redactedMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.File
import java.text.DateFormat
import java.util.Calendar
import java.util.concurrent.TimeUnit


class ChartsWidgetUpdaterWorker(appContext: Context, workerParams: WorkerParameters) :
    CoroutineWorker(appContext, workerParams) {

    private val specificWidgetIds = inputData.getInt(WIDGET_ID, -1)
        .let { if (it != -1) setOf(it) else null }

    private val workName = inputData.getString(WORK_NAME_KEY)!!

    override suspend fun getForegroundInfo() = PanoNotifications.createForegroundInfo(
        applicationContext.getString(R.string.charts)
    )

    // runs in Dispatchers.DEFAULT
    override suspend fun doWork(): Result {
        Stuff.initializeMainPrefsCache()

        // not logged in
        if (Scrobblables.all.isEmpty())
            return Result.failure(
                Data.Builder()
                    .putString("reason", "Not logged in")
                    .build()
            )

        logTimestampToFile("started $workName")

        val appWidgetManager = AppWidgetManager.getInstance(applicationContext)
        val allWidgetIds = appWidgetManager.getAppWidgetIds(
            ComponentName(
                applicationContext,
                ChartsWidgetProvider::class.java
            )
        ).toSet()

        val appWidgetIds = specificWidgetIds ?: allWidgetIds

        val widgetPrefs = AndroidStuff.widgetPrefs.updateData {
            prunedWidgetPrefs(it, allWidgetIds) ?: it
        }
        val firstDayOfWeek = PlatformStuff.mainPrefs.data.map { it.firstDayOfWeek }.first()

        if (appWidgetIds.isEmpty()) {
            logTimestampToFile("skipped")
            return Result.failure(
                Data.Builder()
                    .putString("reason", "No widgets to update")
                    .build()
            )
        }

        var errorData: Data? = null

        val dataKeyToIds = mutableMapOf<WidgetPrefs.ChartsDataKey, MutableList<Int>>()
        widgetPrefs.widgets
            .filterKeys { id -> id in appWidgetIds }
            .forEach { (id, pref) ->
                dataKeyToIds.getOrPut(pref.dataKey) { mutableListOf() }.add(id)
            }

        // support a max of n periods
        dataKeyToIds
            .asSequence()
            .take(6)
            .forEach { (dataKey, ids) ->
                val timePeriod = dataKey.period?.toTimePeriod(firstDayOfWeek) ?: return@forEach
                val cal = Calendar.getInstance()
                cal.setMidnight()
                if (firstDayOfWeek in Calendar.SUNDAY..Calendar.SATURDAY)
                    cal.firstDayOfWeek = firstDayOfWeek

                val prevTimeLastfmPeriod =
                    if (timePeriod.lastfmPeriod == null) {
                        cal.timeInMillis = timePeriod.start

                        when (dataKey.period) {
                            WidgetPeriod.THIS_WEEK -> cal.add(Calendar.WEEK_OF_YEAR, -1)
                            WidgetPeriod.THIS_MONTH -> cal.add(Calendar.MONTH, -1)
                            WidgetPeriod.THIS_YEAR -> cal.add(Calendar.YEAR, -1)
                            else -> null
                        }?.let {
                            TimePeriod(cal.timeInMillis, timePeriod.start)
                        }
                    } else
                        null

                if (specificWidgetIds == null && widgetPrefs.chartsData[dataKey]?.canFetchAgain == false)
                    return@forEach

                val scrobblable =
                    Scrobblables.all.first { it.userAccount.type == dataKey.accountType }

                val res = scrobblable.getChartsWithStonks(
                    dataKey.tab ?: return@forEach,
                    timePeriod,
                    prevTimeLastfmPeriod,
                    1,
                    limit = 50
                )
                    .onSuccess {
//                            if (dataKey.tab != Stuff.TYPE_ALBUMS && it.entries.isEmpty()) {
//                                noData = true
//                            }
                    }.onFailure {
                        it.printStackTrace()

                        logTimestampToFile("errored " + it.redactedMessage)
                        errorData = Data.Builder()
                            .putString("reason", it.redactedMessage)
                            .build()
                    }
                    .map { pr ->
                        pr.entries.map { entry ->
                            val subtitle = when (entry) {
                                is Album -> entry.artist!!.name
                                is Track -> entry.artist.name
                                else -> null
                            }

                            WidgetPrefs.ChartsWidgetListItem(
                                entry.name,
                                subtitle,
                                entry.playcount?.toInt() ?: 0,
                                null,
                                null,
                                entry.stonksDelta
                            )
                        }
                    }

                AndroidStuff.widgetPrefs.updateData {
                    val chartsData = it.chartsData.toMutableMap()
                    val fetchTime = System.currentTimeMillis()
                    val chartsDataForKey = chartsData[dataKey]
                    chartsData[dataKey] = WidgetPrefs.ChartsData(
                        data = res.getOrNull() ?: chartsDataForKey?.data.orEmpty(),
                        fetchTime = fetchTime,
                        timePeriodString = timePeriod.name,
                    )

                    it.copy(chartsData = chartsData)
                }

                ChartsListUtils.updateWidgets(ids.toIntArray())
                logTimestampToFile("updated for period $dataKey")
            }

        logTimestampToFile("finished")

        return if (errorData != null)
            Result.failure(errorData)
        else
            Result.success()
    }

    private fun prunedWidgetPrefs(existingPrefs: WidgetPrefs, widgetIds: Set<Int>): WidgetPrefs? {
        val widgets = existingPrefs.widgets.filterKeys { it in widgetIds }
        val usedKeys = widgets.values.mapTo(mutableSetOf()) { it.dataKey }
        val chartsData = existingPrefs.chartsData.filterKeys { it in usedKeys }

        return if (widgets.size == existingPrefs.widgets.size && chartsData.size == existingPrefs.chartsData.size)
            null
        else
            existingPrefs.copy(widgets = widgets, chartsData = chartsData)
    }

    private fun logTimestampToFile(event: String) {
        if (!BuildKonfig.DEBUG) return

        val file = File(PlatformStuff.filesDir, "timestamps.txt")
        if (!file.exists()) {
            file.createNewFile()
        }
        file.appendText(
            "$event: ${
                DateFormat.getDateTimeInstance().format(System.currentTimeMillis())
            }\n"
        )
    }

    companion object {

        private const val NAME_ONE_TIME = "charts_widget_updater_one_time"
        private const val NAME_PERIODIC = "charts_widget_updater_periodic"
        private const val WORK_NAME_KEY = "uniqueWorkName"
        private const val WIDGET_ID = "widget_id"

        fun schedule(context: Context, specificWidgetId: Int?) {
            val constraintsBuilder = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)

            if (specificWidgetId != null) {
                val inputData = Data.Builder()
                    .putString(WORK_NAME_KEY, NAME_ONE_TIME)
                    .putInt(WIDGET_ID, specificWidgetId)
                    .build()

                val oneTimeWork = OneTimeWorkRequestBuilder<ChartsWidgetUpdaterWorker>()
                    .setConstraints(constraintsBuilder.build())
                    .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                    .setInputData(inputData)
                    .addTag(NAME_ONE_TIME)
                    .build()

                WorkManager.getInstance(context).enqueueUniqueWork(
                    NAME_ONE_TIME,
                    ExistingWorkPolicy.REPLACE,
                    oneTimeWork
                )

                Logger.i { "scheduling ${ChartsWidgetUpdaterWorker::class.java.simpleName} runImmediately" }
            }

            val inputData = Data.Builder()
                .putString(WORK_NAME_KEY, NAME_PERIODIC)
                .build()

            val periodicWork = PeriodicWorkRequestBuilder<ChartsWidgetUpdaterWorker>(
                Stuff.CHARTS_WIDGET_REFRESH_INTERVAL_HOURS.toLong(),
                TimeUnit.HOURS
            )
                .setConstraints(
                    constraintsBuilder
                        .setRequiresBatteryNotLow(true)
                        .build()
                )
                .setInputData(inputData)
                .addTag(NAME_PERIODIC)
                .setInitialDelay(
                    Stuff.CHARTS_WIDGET_REFRESH_INTERVAL_HOURS.toLong(),
                    TimeUnit.HOURS
                )
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                NAME_PERIODIC,
                ExistingPeriodicWorkPolicy.KEEP,
                periodicWork
            )

            Logger.i { "scheduling ${ChartsWidgetUpdaterWorker::class.java.simpleName}" }
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(NAME_PERIODIC)
            Logger.i { "cancelled ${ChartsWidgetUpdaterWorker::class.java.simpleName}" }
        }
    }
}