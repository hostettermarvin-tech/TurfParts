package com.example.di

import android.content.Context
import com.example.data.ai.PartsAiService
import com.example.data.local.AdminPreferences
import com.example.data.local.TurfPartsDatabase
import com.example.data.pdf.PdfStorageManager
import com.example.data.repository.DataSnapshotExporter
import com.example.data.repository.EquipmentRepository
import com.example.data.repository.LocalPdfAssetProvider
import com.example.data.repository.LocalRoomDataSource

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database = TurfPartsDatabase.getInstance(appContext)
    private val pdfStorageManager = PdfStorageManager(appContext)
    private val dataSource = LocalRoomDataSource(database)
    private val pdfAssetProvider = LocalPdfAssetProvider(pdfStorageManager)
    private val snapshotExporter = DataSnapshotExporter(appContext, dataSource)
    val adminPreferences = AdminPreferences(appContext)

    val partsAiService = PartsAiService()
    val serialLookupService = com.example.data.ai.SerialLookupService(partsAiService)
    private val manufacturerPdfFetcher = com.example.data.pdf.ManufacturerPdfFetcher(pdfStorageManager)

    val repository = EquipmentRepository(
        dataSource = dataSource,
        pdfAssets = pdfAssetProvider,
        pdfStorageManager = pdfStorageManager,
        snapshotExporter = snapshotExporter,
        adminPreferences = adminPreferences,
        partsAiService = partsAiService,
        manufacturerPdfFetcher = manufacturerPdfFetcher,
        serialLookupService = serialLookupService
    )
}
