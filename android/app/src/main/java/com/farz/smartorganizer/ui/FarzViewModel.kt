package com.farz.smartorganizer.ui

import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.farz.smartorganizer.R
import com.farz.smartorganizer.data.local.FarzDatabase
import com.farz.smartorganizer.util.LocaleHelper
import com.farz.smartorganizer.data.local.dao.GalleryDao
import com.farz.smartorganizer.data.local.dao.ReceiptArchiveRow
import com.farz.smartorganizer.data.local.dao.TemplateDao
import com.farz.smartorganizer.data.local.dao.TransactionDao
import com.farz.smartorganizer.data.local.entity.*
import com.farz.smartorganizer.data.preferences.FarzSettings
import com.farz.smartorganizer.data.preferences.PreferencesRepository
import com.farz.smartorganizer.engine.*
import com.farz.smartorganizer.worker.ReceiptScanWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject

data class ScanProgressState(
    val running: Boolean = false,
    val scanned: Int = 0,
    val total: Int = 0,
    val matched: Int = 0,
    val lastError: String? = null
)

@HiltViewModel
class FarzViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: FarzDatabase,
    private val templateDao: TemplateDao,
    private val galleryDao: GalleryDao,
    private val transactionDao: TransactionDao,
    private val recognitionEngine: ReceiptRecognitionEngine,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    val selection = BulkSelectionController()

    private val _filter = MutableStateFlow(ReceiptFilter(preset = DateRangePreset.THIS_MONTH))
    val filter: StateFlow<ReceiptFilter> = _filter.asStateFlow()

    private val _scanProgress = MutableStateFlow(ScanProgressState())
    val scanProgress: StateFlow<ScanProgressState> = _scanProgress.asStateFlow()

    private val _accessState = MutableStateFlow(MediaPermissionHelper.getAccessState(context))
    val accessState: StateFlow<GalleryAccessState> = _accessState.asStateFlow()

    private fun localizedCtx(): Context =
        LocaleHelper.localizedContext(context, LocaleHelper.getSavedLanguage(context))

    private val _exportMessage = MutableStateFlow<String?>(null)
    val exportMessage: StateFlow<String?> = _exportMessage.asStateFlow()

    private val _exportIsError = MutableStateFlow(false)
    val exportIsError: StateFlow<Boolean> = _exportIsError.asStateFlow()

    private val _deleteMessage = MutableStateFlow<String?>(null)
    val deleteMessage: StateFlow<String?> = _deleteMessage.asStateFlow()

    private val _deleteConsentSender = MutableStateFlow<IntentSender?>(null)
    val deleteConsentSender: StateFlow<IntentSender?> = _deleteConsentSender.asStateFlow()

    private val _needsLegacyWritePermission = MutableStateFlow(false)
    val needsLegacyWritePermission: StateFlow<Boolean> = _needsLegacyWritePermission.asStateFlow()

    private var pendingDeleteRows: List<ReceiptArchiveRow> = emptyList()
    private var pendingLegacyRemaining: MutableList<Pair<String, Uri>> = mutableListOf()
    private var pendingLegacyDeletedCount: Int = 0

    val settings: StateFlow<FarzSettings> = preferencesRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FarzSettings())

    val templates: StateFlow<List<ReceiptTemplateEntity>> = templateDao.observeTemplates()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val samples: StateFlow<List<ReceiptSampleEntity>> = templateDao.observeAllSamples()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bankProfiles: StateFlow<List<BankProfileEntity>> = templateDao.observeBankProfiles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val archiveRows: StateFlow<List<ReceiptArchiveRow>> = transactionDao.observeArchiveRows()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val duplicateCandidates: StateFlow<List<DuplicateCandidateEntity>> = transactionDao.observeDuplicateCandidates()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingDuplicateCount: StateFlow<Int> = transactionDao.observePendingDuplicateCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val indexedCount: StateFlow<Int> = galleryDao.observeIndexedCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val scanHistory: StateFlow<List<ScanHistoryEntity>> = galleryDao.observeScanHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredRows: StateFlow<List<ReceiptArchiveRow>> = combine(archiveRows, _filter) { rows, f ->
        FinancialAnalyticsEngine.applyFilter(rows, f)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val analytics: StateFlow<AnalyticsSnapshot> = filteredRows
        .map { FinancialAnalyticsEngine.calculateSnapshot(it) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AnalyticsSnapshot(emptyList(), 0, 0, 0, 0))

    val chronologicalGroups: StateFlow<List<YearGroup>> = filteredRows
        .map { FinancialAnalyticsEngine.groupChronologically(it) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            WorkManager.getInstance(context)
                .getWorkInfosForUniqueWorkFlow(ReceiptScanWorker.UNIQUE_WORK_NAME)
                .collect { infos ->
                    val active = infos.firstOrNull { it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED }
                    if (active != null) {
                        _scanProgress.value = ScanProgressState(
                            running = true,
                            scanned = active.progress.getInt("scanned", 0),
                            total = active.progress.getInt("total", 0),
                            matched = active.progress.getInt("matched", 0)
                        )
                    } else {
                        val failed = infos.firstOrNull { it.state == WorkInfo.State.FAILED }
                        _scanProgress.value = ScanProgressState(
                            running = false,
                            lastError = failed?.outputData?.getString("error")
                        )
                    }
                }
        }
    }

    fun refreshAccessState() {
        _accessState.value = MediaPermissionHelper.getAccessState(context)
    }

    fun updateFilter(transform: (ReceiptFilter) -> ReceiptFilter) {
        _filter.update(transform)
    }

    fun setPreset(preset: DateRangePreset) {
        _filter.update { it.copy(preset = preset) }
    }

    fun clearExportMessage() {
        _exportMessage.value = null
        _exportIsError.value = false
    }

    fun clearDeleteMessage() {
        _deleteMessage.value = null
    }

    fun clearDeleteConsentSender() {
        _deleteConsentSender.value = null
    }

    fun clearNeedsLegacyWritePermission() {
        _needsLegacyWritePermission.value = false
    }

    fun cancelScan() {
        WorkManager.getInstance(context).cancelUniqueWork(ReceiptScanWorker.UNIQUE_WORK_NAME)
    }

    fun seedOfficialReferenceTemplatesIfNeeded() {
        viewModelScope.launch(Dispatchers.IO) {
            ReferenceReceiptSeeder.seedIfNeeded(context, templateDao, recognitionEngine)
        }
    }

    fun triggerScan(fullRescan: Boolean = false, rangeStartSec: Long? = null, rangeEndSec: Long? = null) {
        refreshAccessState()
        if (_accessState.value == GalleryAccessState.DENIED) return

        val data = workDataOf(
            ReceiptScanWorker.KEY_FULL_RESCAN to fullRescan,
            ReceiptScanWorker.KEY_RANGE_START_SEC to (rangeStartSec ?: -1L),
            ReceiptScanWorker.KEY_RANGE_END_SEC to (rangeEndSec ?: -1L),
            ReceiptScanWorker.KEY_TRIGGER_SOURCE to if (fullRescan) "RESCAN" else "MANUAL"
        )
        val req = OneTimeWorkRequestBuilder<ReceiptScanWorker>()
            .setInputData(data)
            .build()
        val policy = if (fullRescan) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP
        WorkManager.getInstance(context).enqueueUniqueWork(
            ReceiptScanWorker.UNIQUE_WORK_NAME,
            policy,
            req
        )
    }

    fun createOrUpdateTemplate(
        existingId: String? = null,
        name: String,
        bankName: String,
        direction: TransactionDirection,
        description: String,
        threshold: Float,
        sampleUris: List<Uri>,
        replaceExistingSamples: Boolean = false
    ) {
        if (name.isBlank() || bankName.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val id = existingId ?: UUID.randomUUID().toString()
            val now = System.currentTimeMillis()
            val existingCreatedAt = existingId?.let { templateDao.getTemplateById(it)?.createdAt } ?: now
            templateDao.upsertTemplate(
                ReceiptTemplateEntity(
                    id = id,
                    name = name.trim(),
                    bankName = bankName.trim(),
                    direction = direction,
                    description = description.trim(),
                    enabled = true,
                    sensitivityThreshold = threshold.coerceIn(0.50f, 0.95f),
                    createdAt = existingCreatedAt,
                    updatedAt = now
                )
            )
            if (replaceExistingSamples && sampleUris.isNotEmpty()) {
                templateDao.deleteSamplesForTemplate(id)
            }
            for (uri in sampleUris) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                val features = recognitionEngine.extractFeatures(uri) ?: continue
                templateDao.upsertSample(
                    ReceiptSampleEntity(
                        id = UUID.randomUUID().toString(),
                        templateId = id,
                        uriString = uri.toString(),
                        displayName = "sample_${System.currentTimeMillis()}",
                        contentHash = features.contentHash,
                        dHash = features.dHash,
                        embeddingBlob = ReceiptRecognitionEngine.encodeVector(features.embedding),
                        layoutSignature = features.layoutSignature,
                        ocrText = features.ocrText,
                        width = features.width,
                        height = features.height
                    )
                )
            }
        }
    }

    fun toggleTemplate(template: ReceiptTemplateEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            templateDao.upsertTemplate(template.copy(enabled = !template.enabled, updatedAt = System.currentTimeMillis()))
        }
    }

    fun deleteTemplate(template: ReceiptTemplateEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            templateDao.deleteTemplate(template.id)
        }
    }

    fun deleteSample(sampleId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            templateDao.deleteSample(sampleId)
        }
    }

    fun updateTemplateThreshold(template: ReceiptTemplateEntity, threshold: Float) {
        viewModelScope.launch(Dispatchers.IO) {
            templateDao.upsertTemplate(
                template.copy(
                    sensitivityThreshold = threshold.coerceIn(0.50f, 0.92f),
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun addSamplesToTemplate(templateId: String, sampleUris: List<Uri>) {
        if (sampleUris.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            for (uri in sampleUris) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                val features = recognitionEngine.extractFeatures(uri) ?: continue
                templateDao.upsertSample(
                    ReceiptSampleEntity(
                        id = UUID.randomUUID().toString(),
                        templateId = templateId,
                        uriString = uri.toString(),
                        displayName = "sample_${System.currentTimeMillis()}",
                        contentHash = features.contentHash,
                        dHash = features.dHash,
                        embeddingBlob = ReceiptRecognitionEngine.encodeVector(features.embedding),
                        layoutSignature = features.layoutSignature,
                        ocrText = features.ocrText,
                        width = features.width,
                        height = features.height
                    )
                )
            }
        }
    }

    fun observeCorrections(transactionId: String): Flow<List<TransactionCorrectionEntity>> =
        transactionDao.observeCorrectionsFor(transactionId)

    /**
     * Saves manual corrections, updates recognition status to HIGH_CONFIDENCE/confirmed,
     * and records an immutable audit trail in transaction_corrections.
     */
    fun saveManualCorrection(
        row: ReceiptArchiveRow,
        bankName: String,
        amountText: String,
        currency: String,
        date: String,
        time: String,
        direction: TransactionDirection,
        reference: String,
        sender: String,
        recipient: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = transactionDao.getTransactionById(row.transactionId) ?: return@launch
            val cleanCurr = currency.trim().uppercase().takeIf { it.isNotBlank() }
            val decimals = MoneyUtils.decimalsFor(cleanCurr)
            val newMinor = MoneyUtils.parseToMinorUnits(amountText, cleanCurr)
            val cleanDate = date.trim().takeIf { Regex("^20\\d{2}-\\d{2}-\\d{2}$").matches(it) }
            val cleanTime = time.trim().takeIf { Regex("^\\d{2}:\\d{2}$").matches(it) }
            val cleanBank = bankName.trim().takeIf { it.isNotBlank() }
            val cleanRef = reference.trim().takeIf { it.isNotBlank() }
            val cleanSender = sender.trim().takeIf { it.isNotBlank() }
            val cleanRecipient = recipient.trim().takeIf { it.isNotBlank() }
            val now = System.currentTimeMillis()

            val corrections = mutableListOf<TransactionCorrectionEntity>()
            fun log(field: String, oldV: String?, newV: String?) {
                if (oldV != newV) {
                    corrections += TransactionCorrectionEntity(
                        id = UUID.randomUUID().toString(),
                        transactionId = current.id,
                        fieldName = field,
                        oldValue = oldV,
                        newValue = newV,
                        correctedAt = now
                    )
                }
            }
            log("bankName", current.bankName, cleanBank)
            log("amountMinor", current.amountMinor?.toString(), newMinor?.toString())
            log("currency", current.currency, cleanCurr)
            log("transactionDate", current.transactionDate, cleanDate)
            log("transactionTime", current.transactionTime, cleanTime)
            log("direction", current.direction.name, direction.name)
            log("referenceNumber", current.referenceNumber, cleanRef)
            log("senderName", current.senderName, cleanSender)
            log("recipientName", current.recipientName, cleanRecipient)

            val complete = newMinor != null && cleanCurr != null && cleanDate != null && direction != TransactionDirection.UNKNOWN
            transactionDao.upsertTransaction(
                current.copy(
                    bankName = cleanBank,
                    amountMinor = newMinor,
                    currencyDecimals = decimals,
                    currency = cleanCurr,
                    transactionDate = cleanDate,
                    transactionTime = cleanTime,
                    direction = direction,
                    referenceNumber = cleanRef,
                    senderName = cleanSender,
                    recipientName = cleanRecipient,
                    userCorrected = true,
                    requiresReview = !complete,
                    isConfirmed = complete,
                    missingFieldsCsv = "",
                    updatedAt = now
                )
            )
            transactionDao.overrideReceiptStatus(
                receiptId = row.receiptId,
                status = if (complete) RecognitionStatus.HIGH_CONFIDENCE else RecognitionStatus.REQUIRES_REVIEW,
                updatedAt = now
            )
            if (corrections.isNotEmpty()) {
                transactionDao.insertCorrections(corrections)
            }
        }
    }

    /**
     * Marks an uncertain/possible receipt as confirmed by the user without mutating global
     * recognition thresholds or other templates. Preserved across future rescans via userOverridden.
     */
    fun confirmReceipt(row: ReceiptArchiveRow) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = transactionDao.getTransactionById(row.transactionId) ?: return@launch
            val now = System.currentTimeMillis()
            val cleanedMeta = current.missingFieldsCsv
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("reason:") }
                .joinToString(",")
            transactionDao.upsertTransaction(
                current.copy(
                    isConfirmed = true,
                    requiresReview = false,
                    userCorrected = true,
                    missingFieldsCsv = cleanedMeta,
                    updatedAt = now
                )
            )
            transactionDao.overrideReceiptStatus(
                receiptId = row.receiptId,
                status = RecognitionStatus.HIGH_CONFIDENCE,
                updatedAt = now
            )
            transactionDao.insertCorrections(
                listOf(
                    TransactionCorrectionEntity(
                        id = UUID.randomUUID().toString(),
                        transactionId = current.id,
                        fieldName = "recognitionStatus",
                        oldValue = row.recognitionStatus.name,
                        newValue = RecognitionStatus.HIGH_CONFIDENCE.name,
                        correctedAt = now
                    )
                )
            )
        }
    }

    /**
     * Rejects a false positive (non-receipt) locally and permanently excludes it from
     * financial_transactions views via status = NOT_RECOGNIZED & userOverridden = true.
     * Deliberately does NOT delete the user's photo and does NOT mutate global model weights.
     */
    fun rejectReceiptAsNonReceipt(row: ReceiptArchiveRow) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = transactionDao.getTransactionById(row.transactionId) ?: return@launch
            val now = System.currentTimeMillis()
            transactionDao.upsertTransaction(
                current.copy(
                    isConfirmed = false,
                    requiresReview = false,
                    userCorrected = true,
                    updatedAt = now
                )
            )
            transactionDao.overrideReceiptStatus(
                receiptId = row.receiptId,
                status = RecognitionStatus.NOT_RECOGNIZED,
                updatedAt = now
            )
            transactionDao.insertCorrections(
                listOf(
                    TransactionCorrectionEntity(
                        id = UUID.randomUUID().toString(),
                        transactionId = current.id,
                        fieldName = "recognitionStatus",
                        oldValue = row.recognitionStatus.name,
                        newValue = RecognitionStatus.NOT_RECOGNIZED.name,
                        correctedAt = now
                    )
                )
            )
        }
    }

    fun resolveDuplicate(candidate: DuplicateCandidateEntity, confirmDuplicate: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            transactionDao.updateDuplicateResolution(
                candidate.id,
                if (confirmDuplicate) DuplicateResolution.CONFIRMED_DUPLICATE else DuplicateResolution.NOT_DUPLICATE
            )
            transactionDao.setDuplicateExcluded(candidate.duplicateTransactionId, confirmDuplicate, now)
        }
    }

    fun bulkSetDirection(direction: TransactionDirection) {
        val ids = selection.selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            transactionDao.bulkUpdateDirection(ids, direction, System.currentTimeMillis())
            selection.clear()
        }
    }

    fun bulkSetBank(bankName: String) {
        val ids = selection.selectedIds.value.toList()
        if (ids.isEmpty() || bankName.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            transactionDao.bulkUpdateBank(ids, bankName.trim(), System.currentTimeMillis())
            selection.clear()
        }
    }

    fun bulkArchiveSelected() {
        val ids = selection.selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            transactionDao.bulkArchive(ids, System.currentTimeMillis())
            selection.clear()
        }
    }

    fun archiveSingleReceipt(row: ReceiptArchiveRow) {
        viewModelScope.launch(Dispatchers.IO) {
            transactionDao.bulkArchive(listOf(row.transactionId), System.currentTimeMillis())
        }
    }

    fun requestPermanentDeleteSelected() {
        val selected = selection.selectedIds.value
        if (selected.isEmpty()) return
        val targets = archiveRows.value.filter { selected.contains(it.transactionId) }
        requestPermanentDeleteRows(targets)
    }

    fun requestPermanentDeleteRows(rows: List<ReceiptArchiveRow>) {
        if (rows.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val validPairs = rows.mapNotNull { row ->
                val uri = runCatching { Uri.parse(row.uriString) }.getOrNull()?.takeIf { it.scheme == "content" }
                if (uri != null) row.imageId to uri else null
            }
            val uris = validPairs.map { it.second }.distinct()
            if (uris.isEmpty()) {
                _deleteMessage.value = localizedCtx().getString(R.string.delete_no_valid_uris)
                return@launch
            }

            pendingDeleteRows = rows
            pendingLegacyRemaining = mutableListOf()
            pendingLegacyDeletedCount = 0

            when (val prep = MediaDeleteHelper.preparePermanentDelete(context, uris)) {
                is PermanentDeletePrepResult.RequiresConsent -> {
                    if (prep.remainingLegacyUris.isNotEmpty()) {
                        pendingLegacyRemaining = validPairs
                            .filter { prep.remainingLegacyUris.contains(it.second) }
                            .toMutableList()
                    }
                    _deleteConsentSender.value = prep.intentSender
                }
                is PermanentDeletePrepResult.NeedsLegacyWritePermission -> {
                    _needsLegacyWritePermission.value = true
                }
                is PermanentDeletePrepResult.Completed -> {
                    val imgIds = rows.map { it.imageId }.distinct()
                    galleryDao.deleteImagesByIds(imgIds)
                    selection.clear()
                    pendingDeleteRows = emptyList()
                    _deleteMessage.value = localizedCtx().getString(R.string.delete_completed_count, prep.deletedCount)
                }
                is PermanentDeletePrepResult.Error -> {
                    pendingDeleteRows = emptyList()
                    _deleteMessage.value = prep.message
                }
            }
        }
    }

    fun onLegacyWritePermissionResult(granted: Boolean) {
        _needsLegacyWritePermission.value = false
        if (!granted) {
            pendingDeleteRows = emptyList()
            _deleteMessage.value = localizedCtx().getString(R.string.delete_permission_denied)
            return
        }
        val rows = pendingDeleteRows
        if (rows.isNotEmpty()) {
            requestPermanentDeleteRows(rows)
        }
    }

    fun onPermanentDeleteConsentResult(granted: Boolean) {
        _deleteConsentSender.value = null
        val rows = pendingDeleteRows
        if (!granted) {
            pendingDeleteRows = emptyList()
            pendingLegacyRemaining.clear()
            pendingLegacyDeletedCount = 0
            _deleteMessage.value = localizedCtx().getString(R.string.delete_cancelled)
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            if (pendingLegacyRemaining.isNotEmpty()) {
                val current = pendingLegacyRemaining.removeAt(0)
                val deleted = MediaDeleteHelper.deleteSingleAfterLegacyConsent(context, current.second)
                if (deleted) {
                    galleryDao.deleteImagesByIds(listOf(current.first))
                    pendingLegacyDeletedCount++
                }
                if (pendingLegacyRemaining.isNotEmpty()) {
                    val nextUris = pendingLegacyRemaining.map { it.second }.distinct()
                    when (val nextPrep = MediaDeleteHelper.preparePermanentDelete(context, nextUris)) {
                        is PermanentDeletePrepResult.RequiresConsent -> {
                            if (nextPrep.remainingLegacyUris.isNotEmpty()) {
                                val stillPending = nextPrep.remainingLegacyUris.toSet()
                                val deletedIds = pendingLegacyRemaining
                                    .filter { !stillPending.contains(it.second) }
                                    .map { it.first }
                                    .distinct()
                                if (deletedIds.isNotEmpty()) {
                                    galleryDao.deleteImagesByIds(deletedIds)
                                    pendingLegacyDeletedCount += deletedIds.size
                                }
                                pendingLegacyRemaining = pendingLegacyRemaining
                                    .filter { stillPending.contains(it.second) }
                                    .toMutableList()
                            }
                            _deleteConsentSender.value = nextPrep.intentSender
                            return@launch
                        }
                        is PermanentDeletePrepResult.Completed -> {
                            val remainingIds = pendingLegacyRemaining.map { it.first }.distinct()
                            galleryDao.deleteImagesByIds(remainingIds)
                            pendingLegacyDeletedCount += nextPrep.deletedCount
                        }
                        else -> Unit
                    }
                }
                val totalDeleted = pendingLegacyDeletedCount
                pendingLegacyRemaining.clear()
                pendingLegacyDeletedCount = 0
                pendingDeleteRows = emptyList()
                selection.clear()
                _deleteMessage.value = localizedCtx().getString(R.string.delete_completed_count, totalDeleted)
            } else {
                // Android 11+ MediaStore.createDeleteRequest already deleted the files upon RESULT_OK
                val imageIds = rows.map { it.imageId }.distinct()
                if (imageIds.isNotEmpty()) {
                    galleryDao.deleteImagesByIds(imageIds)
                }
                selection.clear()
                pendingDeleteRows = emptyList()
                _deleteMessage.value = localizedCtx().getString(R.string.delete_completed_count, imageIds.size)
            }
        }
    }

    fun exportReport(format: String, selectedOnly: Boolean = false) {
        viewModelScope.launch {
            val lctx = localizedCtx()
            val lang = LocaleHelper.getSavedLanguage(context)
            val currentFilter = _filter.value
            val (start, end) = FinancialAnalyticsEngine.resolveDateBounds(
                currentFilter.preset,
                currentFilter.startDate,
                currentFilter.endDate
            )
            val periodLabel = if (start != null || end != null) {
                lctx.getString(R.string.reports_period_range, start ?: "...", end ?: "...")
            } else {
                lctx.getString(R.string.common_all)
            }
            val targetRows = if (selectedOnly && selection.selectedIds.value.isNotEmpty()) {
                val selected = selection.selectedIds.value
                filteredRows.value.filter { selected.contains(it.transactionId) }
            } else {
                filteredRows.value
            }
            val snap = FinancialAnalyticsEngine.calculateSnapshot(targetRows)

            val fileResult = withContext(Dispatchers.IO) {
                runCatching {
                    when (format.uppercase()) {
                        "PDF" -> ReportExporter.exportPdf(context, periodLabel, targetRows, snap, lang) to "application/pdf"
                        "XLSX" -> ReportExporter.exportXlsx(context, periodLabel, targetRows, snap, lang) to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                        else -> ReportExporter.exportCsv(context, periodLabel, targetRows, snap, lang) to "text/csv"
                    }
                }
            }
            fileResult.onSuccess { (file, mime) ->
                shareExportedFile(file, mime)
                _exportIsError.value = false
                _exportMessage.value = lctx.getString(R.string.reports_export_success, file.name)
            }.onFailure { err ->
                _exportIsError.value = true
                _exportMessage.value = lctx.getString(R.string.reports_export_failed, err.message ?: "")
            }
        }
    }

    private fun shareExportedFile(file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, file.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun toggleBankProfile(profile: BankProfileEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            templateDao.updateBankProfile(profile.copy(enabled = !profile.enabled))
        }
    }

    fun setLanguage(lang: String) = viewModelScope.launch { preferencesRepository.setLanguage(lang) }
    fun setDarkMode(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setDarkMode(enabled) }
    fun setDefaultCurrency(currency: String) = viewModelScope.launch { preferencesRepository.setDefaultCurrency(currency) }
    fun setThresholds(autoMatch: Float, floor: Float) = viewModelScope.launch { preferencesRepository.setThresholds(autoMatch, floor) }

    fun clearAllLocalData() {
        viewModelScope.launch(Dispatchers.IO) {
            cancelScan()
            database.clearAllTables()
            preferencesRepository.setLastScanTimestamp(0L)
            selection.clear()
        }
    }
}
