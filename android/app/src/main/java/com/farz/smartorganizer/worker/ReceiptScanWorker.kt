package com.farz.smartorganizer.worker

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.farz.smartorganizer.data.local.dao.GalleryDao
import com.farz.smartorganizer.data.local.dao.TemplateDao
import com.farz.smartorganizer.data.local.dao.TransactionDao
import com.farz.smartorganizer.data.local.entity.*
import com.farz.smartorganizer.data.preferences.PreferencesRepository
import com.farz.smartorganizer.engine.DuplicateDetector
import com.farz.smartorganizer.engine.MediaPermissionHelper
import com.farz.smartorganizer.engine.ReceiptOcrExtractor
import com.farz.smartorganizer.engine.ReceiptRecognitionEngine
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.util.UUID

/**
 * Incremental MediaStore scanner running off the main thread via WorkManager.
 * - Detects new, modified, and missing/deleted gallery images.
 * - Avoids repeating OCR on unchanged indexed images.
 * - Supports full rescan and optional date-range scanning.
 * - Reports live progress and never crashes when permission is revoked.
 */
@HiltWorker
class ReceiptScanWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val galleryDao: GalleryDao,
    private val templateDao: TemplateDao,
    private val transactionDao: TransactionDao,
    private val recognitionEngine: ReceiptRecognitionEngine,
    private val preferencesRepository: PreferencesRepository
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (!MediaPermissionHelper.canReadAnyImages(applicationContext)) {
            return Result.failure(workDataOf("error" to "permission_denied"))
        }

        val fullRescan = inputData.getBoolean(KEY_FULL_RESCAN, false)
        val rangeStartSec = inputData.getLong(KEY_RANGE_START_SEC, -1L).takeIf { it > 0L }
        val rangeEndSec = inputData.getLong(KEY_RANGE_END_SEC, -1L).takeIf { it > 0L }
        val trigger = inputData.getString(KEY_TRIGGER_SOURCE) ?: if (fullRescan) "RESCAN" else "MANUAL"

        val startedAt = System.currentTimeMillis()
        val scanId = UUID.randomUUID().toString()
        val prefs = preferencesRepository.settingsFlow.first()
        val templates = templateDao.getEnabledTemplates()
        val samples = templateDao.getAllSamples()
        val bankProfiles = templateDao.getEnabledBankProfiles()
        val existingMap = galleryDao.getIndexedSignatures().associate { it.mediaStoreId to it.dateModified }

        var scanned = 0
        var newlyIndexed = 0
        var skippedUnchanged = 0
        var matchedReceipts = 0
        var requiresReview = 0
        var removedMissing = 0
        var maxTimestamp = maxOf(prefs.lastScanTimestamp, galleryDao.getLastCompletedScanTimestamp())

        galleryDao.upsertScanHistory(
            ScanHistoryEntity(
                id = scanId,
                startedAt = startedAt,
                completedAt = null,
                status = "RUNNING",
                scannedCount = 0,
                newlyIndexedCount = 0,
                skippedUnchangedCount = 0,
                matchedReceiptsCount = 0,
                requiresReviewCount = 0,
                removedMissingCount = 0,
                duplicateCandidatesCount = 0,
                lastMediaStoreTimestamp = maxTimestamp,
                rangeStartEpochSec = rangeStartSec,
                rangeEndEpochSec = rangeEndSec,
                triggerSource = trigger
            )
        )

        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.MIME_TYPE,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.DATE_MODIFIED
        )

        val selectionParts = mutableListOf<String>()
        val selectionArgs = mutableListOf<String>()
        if (rangeStartSec != null) {
            selectionParts += "${MediaStore.Images.Media.DATE_MODIFIED} >= ?"
            selectionArgs += rangeStartSec.toString()
        }
        if (rangeEndSec != null) {
            selectionParts += "${MediaStore.Images.Media.DATE_MODIFIED} <= ?"
            selectionArgs += rangeEndSec.toString()
        }
        val selection = selectionParts.takeIf { it.isNotEmpty() }?.joinToString(" AND ")
        val args = selectionArgs.takeIf { it.isNotEmpty() }?.toTypedArray()
        val sortOrder = "${MediaStore.Images.Media.DATE_MODIFIED} ASC"

        val seenMediaIds = mutableSetOf<Long>()

        try {
            applicationContext.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                args,
                sortOrder
            )?.use { cursor ->
                val total = cursor.count
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                val modCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)

                while (cursor.moveToNext()) {
                    if (isStopped) {
                        galleryDao.upsertScanHistory(
                            ScanHistoryEntity(
                                scanId, startedAt, System.currentTimeMillis(), "CANCELLED",
                                scanned, newlyIndexed, skippedUnchanged, matchedReceipts, requiresReview,
                                removedMissing, 0, maxTimestamp, rangeStartSec, rangeEndSec, trigger
                            )
                        )
                        return Result.retry()
                    }

                    val mediaId = cursor.getLong(idCol)
                    val dateModMs = cursor.getLong(modCol) * 1000L
                    seenMediaIds += mediaId
                    if (dateModMs > maxTimestamp) maxTimestamp = dateModMs
                    scanned++

                    val prevMod = existingMap[mediaId]
                    val unchanged = prevMod != null && prevMod == dateModMs
                    if (unchanged && !fullRescan) {
                        skippedUnchanged++
                        continue
                    }

                    val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, mediaId)
                    val existingImage = galleryDao.getByMediaStoreId(mediaId)
                    val features = if (unchanged && existingImage != null) {
                        null
                    } else {
                        recognitionEngine.extractFeatures(uri) ?: continue
                    }

                    val imageEntity = if (features != null) {
                        IndexedImageEntity(
                            id = existingImage?.id ?: UUID.randomUUID().toString(),
                            mediaStoreId = mediaId,
                            uriString = uri.toString(),
                            displayName = cursor.getString(nameCol) ?: "receipt_$mediaId",
                            mimeType = cursor.getString(mimeCol) ?: "image/jpeg",
                            sizeBytes = cursor.getLong(sizeCol),
                            width = features.width,
                            height = features.height,
                            dateModified = dateModMs,
                            contentHash = features.contentHash,
                            dHash = features.dHash,
                            embeddingBlob = ReceiptRecognitionEngine.encodeVector(features.embedding),
                            layoutSignature = features.layoutSignature,
                            ocrText = features.ocrText,
                            isMissingFromGallery = false,
                            isArchived = existingImage?.isArchived ?: false
                        ).also {
                            galleryDao.upsertImage(it)
                            if (existingImage == null) newlyIndexed++
                        }
                    } else {
                        existingImage ?: continue
                    }

                    // Preserve manual user overrides on re-scan
                    val existingReceipt = transactionDao.getReceiptByImageId(imageEntity.id)
                    if (existingReceipt?.userOverridden == true) continue

                    val emb = ReceiptRecognitionEngine.decodeVector(imageEntity.embeddingBlob)
                    val stageA = recognitionEngine.classifyStageA(
                        embedding = emb,
                        dHash = imageEntity.dHash,
                        layoutSignature = imageEntity.layoutSignature,
                        ocrText = imageEntity.ocrText,
                        templates = templates,
                        samples = samples,
                        reviewFloor = prefs.reviewFloor
                    )

                    if (stageA.status == RecognitionStatus.NOT_RECOGNIZED) continue

                    val extracted = ReceiptOcrExtractor.extract(
                        rawOcrText = imageEntity.ocrText,
                        matchedTemplate = stageA.template,
                        bankProfiles = bankProfiles
                    )

                    // Guard against false positives with zero receipt signals
                    val finalStatus = when {
                        stageA.status == RecognitionStatus.HIGH_CONFIDENCE &&
                            extracted.amountMinor != null &&
                            !extracted.currency.isNullOrBlank() &&
                            !extracted.transactionDate.isNullOrBlank() &&
                            extracted.direction != TransactionDirection.UNKNOWN -> RecognitionStatus.HIGH_CONFIDENCE
                        else -> RecognitionStatus.REQUIRES_REVIEW
                    }

                    val existingTx = existingReceipt?.let { transactionDao.getTransactionByReceiptId(it.id) }
                    if (existingTx?.userCorrected == true) continue

                    val receiptEntity = RecognizedReceiptEntity(
                        id = existingReceipt?.id ?: UUID.randomUUID().toString(),
                        imageId = imageEntity.id,
                        templateId = stageA.template?.id,
                        confidence = stageA.confidence,
                        visualScore = stageA.visualScore,
                        hashScore = stageA.hashScore,
                        layoutScore = stageA.layoutScore,
                        ocrScore = stageA.ocrScore,
                        status = finalStatus,
                        userOverridden = false
                    )

                    val isConfirmed = finalStatus == RecognitionStatus.HIGH_CONFIDENCE
                    val txEntity = FinancialTransactionEntity(
                        id = existingTx?.id ?: UUID.randomUUID().toString(),
                        receiptId = receiptEntity.id,
                        bankName = extracted.bankName,
                        referenceNumber = extracted.referenceNumber,
                        amountMinor = extracted.amountMinor,
                        currencyDecimals = extracted.currencyDecimals,
                        currency = extracted.currency,
                        transactionDate = extracted.transactionDate, // NEVER fabricated from image dateModified!
                        transactionTime = extracted.transactionTime,
                        transactionType = extracted.transactionType,
                        direction = extracted.direction,
                        senderName = extracted.senderName,
                        recipientName = extracted.recipientName,
                        senderAccount = extracted.senderAccount,
                        recipientAccount = extracted.recipientAccount,
                        transactionStatus = extracted.transactionStatus,
                        rawOcrText = extracted.rawOcrText,
                        confidence = stageA.confidence,
                        requiresReview = !isConfirmed,
                        isConfirmed = isConfirmed,
                        isDuplicateExcluded = existingTx?.isDuplicateExcluded ?: false,
                        missingFieldsCsv = extracted.missingFields.joinToString(",")
                    )

                    transactionDao.saveReceiptAndTransaction(receiptEntity, txEntity)
                    matchedReceipts++
                    if (!isConfirmed) requiresReview++

                    setProgress(workDataOf("scanned" to scanned, "total" to total, "matched" to matchedReceipts))
                }
            }
        } catch (_: SecurityException) {
            galleryDao.upsertScanHistory(
                ScanHistoryEntity(
                    scanId, startedAt, System.currentTimeMillis(), "FAILED",
                    scanned, newlyIndexed, skippedUnchanged, matchedReceipts, requiresReview,
                    removedMissing, 0, maxTimestamp, rangeStartSec, rangeEndSec, trigger
                )
            )
            return Result.failure(workDataOf("error" to "permission_revoked"))
        }

        // Detect deleted/missing gallery images (only on unbounded full gallery scans)
        if (rangeStartSec == null && rangeEndSec == null) {
            val allIndexed = galleryDao.getAllImages()
            val missingIds = allIndexed
                .filter { !seenMediaIds.contains(it.mediaStoreId) && !it.isMissingFromGallery }
                .map { it.id }
            if (missingIds.isNotEmpty()) {
                galleryDao.markMissingFromGallery(missingIds, true)
                removedMissing = missingIds.size
            }
        }

        // Run duplicate detection across active receipts (never auto-deletes)
        val archiveRows = transactionDao.observeArchiveRows().first()
        val duplicates = DuplicateDetector.detectCandidates(archiveRows)
        if (duplicates.isNotEmpty()) {
            transactionDao.insertDuplicateCandidates(duplicates)
        }

        preferencesRepository.setLastScanTimestamp(maxTimestamp)
        galleryDao.upsertScanHistory(
            ScanHistoryEntity(
                id = scanId,
                startedAt = startedAt,
                completedAt = System.currentTimeMillis(),
                status = "COMPLETED",
                scannedCount = scanned,
                newlyIndexedCount = newlyIndexed,
                skippedUnchangedCount = skippedUnchanged,
                matchedReceiptsCount = matchedReceipts,
                requiresReviewCount = requiresReview,
                removedMissingCount = removedMissing,
                duplicateCandidatesCount = duplicates.size,
                lastMediaStoreTimestamp = maxTimestamp,
                rangeStartEpochSec = rangeStartSec,
                rangeEndEpochSec = rangeEndSec,
                triggerSource = trigger
            )
        )

        return Result.success(
            workDataOf(
                "scanned" to scanned,
                "matched" to matchedReceipts,
                "review" to requiresReview,
                "duplicates" to duplicates.size
            )
        )
    }

    companion object {
        const val KEY_FULL_RESCAN = "full_rescan"
        const val KEY_RANGE_START_SEC = "range_start_sec"
        const val KEY_RANGE_END_SEC = "range_end_sec"
        const val KEY_TRIGGER_SOURCE = "trigger_source"
        const val UNIQUE_WORK_NAME = "farz_receipt_gallery_scan"
    }
}
