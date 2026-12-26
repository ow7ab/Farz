package com.farz.smartorganizer.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.farz.smartorganizer.data.local.FarzDatabase
import com.farz.smartorganizer.data.local.dao.BankingDao
import com.farz.smartorganizer.data.local.dao.ImageLibraryDao
import com.farz.smartorganizer.data.local.dao.MaintenanceDao
import com.farz.smartorganizer.data.local.dao.RecognitionDao
import com.farz.smartorganizer.data.local.entity.*
import com.farz.smartorganizer.data.preferences.FarzSettings
import com.farz.smartorganizer.data.preferences.PreferencesRepository
import com.farz.smartorganizer.engine.BulkSelectionController
import com.farz.smartorganizer.engine.ImageRecognitionEngine
import com.farz.smartorganizer.worker.MediaScanWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class DashboardMetrics(
    val totalImages: Int = 0,
    val recognizedImages: Int = 0,
    val unclassifiedImages: Int = 0,
    val totalNotifications: Int = 0,
    val incomingCount: Int = 0,
    val outgoingCount: Int = 0
)

@HiltViewModel
class FarzViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: FarzDatabase,
    private val recognitionDao: RecognitionDao,
    private val imageDao: ImageLibraryDao,
    private val bankingDao: BankingDao,
    private val maintenanceDao: MaintenanceDao,
    private val recognitionEngine: ImageRecognitionEngine,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    val imageSelection = BulkSelectionController()
    val bankingSelection = BulkSelectionController()

    val settings: StateFlow<FarzSettings> = preferencesRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FarzSettings())

    val categories: StateFlow<List<RecognitionCategoryEntity>> = recognitionDao.observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val images: StateFlow<List<IndexedImageEntity>> = imageDao.observeActiveImages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val results: StateFlow<List<RecognitionResultEntity>> = imageDao.observeAllResults()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bankApps: StateFlow<List<BankApplicationEntity>> = bankingDao.observeBankApps()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notifications: StateFlow<List<BankingNotificationEntity>> = bankingDao.observeActiveNotifications()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val transactions: StateFlow<List<TransactionRecordEntity>> = bankingDao.observeActiveTransactions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val deletedItems: StateFlow<List<DeletedItemEntity>> = maintenanceDao.observeDeletedItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val metrics: StateFlow<DashboardMetrics> = combine(
        imageDao.observeTotalCount(),
        imageDao.observeCountByStatus(RecognitionStatus.HIGH_CONFIDENCE),
        imageDao.observeCountByStatus(RecognitionStatus.UNRECOGNIZED),
        bankingDao.observeNotificationCount(),
        transactions
    ) { totalImg, recognized, unclassified, totalNotif, txList ->
        val incoming = txList.count {
            it.transactionType == TransactionType.INCOMING_TRANSFER || it.transactionType == TransactionType.DEPOSIT
        }
        val outgoing = txList.count {
            it.transactionType == TransactionType.OUTGOING_TRANSFER ||
                it.transactionType == TransactionType.WITHDRAWAL ||
                it.transactionType == TransactionType.PAYMENT ||
                it.transactionType == TransactionType.PURCHASE
        }
        DashboardMetrics(totalImg, recognized, unclassified, totalNotif, incoming, outgoing)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardMetrics())

    fun triggerIncrementalScan() {
        val request = OneTimeWorkRequestBuilder<MediaScanWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "farz_incremental_media_scan",
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    fun addCategoryWithSample(name: String, description: String, threshold: Float, sampleUri: Uri?) {
        if (name.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val categoryId = UUID.randomUUID().toString()
            recognitionDao.upsertCategory(
                RecognitionCategoryEntity(
                    id = categoryId,
                    name = name.trim(),
                    description = description.trim(),
                    sensitivityThreshold = threshold
                )
            )
            if (sampleUri != null) {
                val features = recognitionEngine.extractFeatures(sampleUri) ?: return@launch
                recognitionDao.insertTemplate(
                    RecognitionTemplateEntity(
                        id = UUID.randomUUID().toString(),
                        categoryId = categoryId,
                        uriString = sampleUri.toString(),
                        displayName = "sample_${System.currentTimeMillis()}",
                        contentHash = features.contentHash,
                        dHash = features.dHash,
                        embeddingBlob = ImageRecognitionEngine.encodeEmbedding(features.embedding),
                        ocrText = features.ocrText,
                        width = features.width,
                        height = features.height
                    )
                )
            }
        }
    }

    fun toggleCategory(category: RecognitionCategoryEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            recognitionDao.upsertCategory(category.copy(enabled = !category.enabled, updatedAt = System.currentTimeMillis()))
        }
    }

    fun toggleBankApp(app: BankApplicationEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            bankingDao.updateBankApp(app.copy(enabled = !app.enabled))
        }
    }

    fun softDeleteSelectedImages() {
        val ids = imageSelection.selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            imageDao.setDeletedFlag(ids, true)
            maintenanceDao.insertDeletedItems(
                ids.map { id ->
                    DeletedItemEntity(
                        id = UUID.randomUUID().toString(),
                        itemType = "IMAGE",
                        originalRecordId = id,
                        label = id.take(8),
                        metadataSummary = "Indexed image moved to Recycle Bin"
                    )
                }
            )
            imageSelection.clear()
        }
    }

    fun softDeleteSelectedNotifications() {
        val ids = bankingSelection.selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            bankingDao.setDeletedFlag(ids, true)
            maintenanceDao.insertDeletedItems(
                ids.map { id ->
                    DeletedItemEntity(
                        id = UUID.randomUUID().toString(),
                        itemType = "NOTIFICATION",
                        originalRecordId = id,
                        label = id.take(8),
                        metadataSummary = "Banking notification moved to Recycle Bin"
                    )
                }
            )
            bankingSelection.clear()
        }
    }

    fun restoreDeletedItem(item: DeletedItemEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            if (item.itemType == "IMAGE") {
                imageDao.setDeletedFlag(listOf(item.originalRecordId), false)
            } else {
                bankingDao.setDeletedFlag(listOf(item.originalRecordId), false)
            }
            maintenanceDao.removeDeletedMarkers(listOf(item.originalRecordId))
        }
    }

    fun setLanguage(lang: String) = viewModelScope.launch { preferencesRepository.setLanguage(lang) }
    fun setDarkMode(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setDarkMode(enabled) }
    fun setBlockOtp(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setBlockOtpStorage(enabled) }

    fun clearAllLocalData() {
        viewModelScope.launch(Dispatchers.IO) {
            database.clearAllTables()
            preferencesRepository.setLastScanTimestamp(0L)
        }
    }
}
