package com.truwrk.efoy

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.truwrk.efoy.worker.SmsPollingWorker
import com.truwrk.efoy.sms.SmsParser
import java.util.concurrent.TimeUnit

class EfoyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(this)
        SmsParser.initialize(this)
        schedulePolling()
    }

    private fun schedulePolling() {
        val pollingRequest = PeriodicWorkRequestBuilder<SmsPollingWorker>(
            15, TimeUnit.MINUTES
        ).build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "SmsPollingWorker",
            ExistingPeriodicWorkPolicy.KEEP,
            pollingRequest
        )
    }
}
