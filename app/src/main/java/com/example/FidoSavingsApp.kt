package com.example

import android.app.Application
import com.example.data.local.FidoSavingsDatabase
import com.example.data.prefs.SessionPreferences
import com.example.data.remote.NetworkModule
import com.example.data.repository.FidoRepository
import com.example.services.FidoNotificationHelper
import com.example.services.PdfReportGenerator

class FidoSavingsApp : Application() {

    lateinit var repository: FidoRepository
        private set

    lateinit var pdfGenerator: PdfReportGenerator
        private set

    lateinit var notificationHelper: FidoNotificationHelper
        private set

    override fun onCreate() {
        super.onCreate()
        val database = FidoSavingsDatabase.getInstance(this)
        val prefs = SessionPreferences(this)
        val networkModule = NetworkModule(prefs)
        notificationHelper = FidoNotificationHelper(this).apply { ensureChannel() }
        pdfGenerator = PdfReportGenerator(this)
        repository = FidoRepository(
            context = this,
            dao = database.dao(),
            prefs = prefs,
            networkModule = networkModule,
            notificationHelper = notificationHelper
        )
    }
}
