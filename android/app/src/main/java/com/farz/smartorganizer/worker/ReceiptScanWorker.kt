package com.farz.smartorganizer.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.farz.smartorganizer.MainActivity
import com.farz.smartorganizer.R
import com.farz.smartorganizer.data.local.dao.GalleryDao
import com.farz.smartorganizer.data.local.dao.TemplateDao
import com.farz.smartorganizer.data.local.dao.TransactionDao
import com.farz.smartorganizer.data.local.entity.*
import com.farz.smartorganizer.data.preferences.PreferencesRepository
import com.farz.smartorganizer.engine.DuplicateDetector
import com.farz.smartorganizer.engine.MediaPermissionHelper
import com.farz.smartorganizer.engine.ReceiptOcrExtractor
import com.farz.smartorganizer.engine.ReceiptRecognitionEngine
import com.farz.smartorganizer.engine.ReceiptVisualStructureAnalyzer
import com.farz.smartorganizer.engine.ReferenceReceiptSeeder
import com.farz.smartorganizer.engine.VisualStructureMetrics
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.util.UUID

/**
 * Fast, background-resilient MediaStore scanner running via WorkManager Foreground Service.
 * - Keeps scanning uninterrupted when the user leaves the app or locks the screen.
 * - Uses the color-agnostic multi-signal financial receipt recognizer (works with or without custom templates).
 * - Preserves user overrides/rejections and keeps rejected images strictly out of financial_transactions.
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

    private val notificationManager: NotificationManager by lazy {
        applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        ensureNotificationChannel()
        return buildForegroundInfo(scanned = 0, total = 0, matched = 0)
    }

    override suspend fun doWork(): Result {
        if (!MediaPermissionHelper.canReadAnyImages(applicationContext)) {
            return Result.failure(workDataOf("error" to "permission_denied"))
        }

        ensureNotificationChannel()
        tryPromoteToForeground(scanned = 0, total = 0, matched = 0)

        val fullRescan = inputData.getBoolean(KEY_FULL_RESCAN, false)
        val rangeStartSec = inputData.getLong(KEY_RANGE_START_SEC, -1L).takeIf { it > 0L }
        val rangeEndSec = inputData.getLong(KEY_RANGE_END_SEC, -1L).takeIf { it > 0L }
        val trigger = inputData.getString(KEY_TRIGGER_SOURCE) ?: if (fullRescan) "RESCAN" else "MANUAL"

        // Ensure the two official unmodified reference receipts are seeded safely on first run
        ReferenceReceiptSeeder.seedIfNeeded(applicationContext, templateDao, recognitionEngine)

        val templates = templateDao.getEnabledTemplates()
        val samples = templateDao.getAllSamples()
        val enabledTemplateIds = templates.map { it.id }.toSet()
        val activeSamples = samples.filter { enabledTemplateIds.contains(it.templateId) }

        val startedAt = System.currentTimeMillis()
        val scanId = UUID.randomUUID().toString()
        val prefs = preferencesRepository.settingsFlow.first()
        val bankProfiles = templateDao.getEnabledBankProfiles()
        val existingMetaMap = galleryDao.getImageMetaSignatures().associateBy { it.mediaStoreId }

        var scanned = 0
        var newlyIndexed = 0
        var skippedUnchanged = 0
        var matchedReceipts = 0
        var requiresReview = 0
        var removedMissing = 0
        var ocrExecuted = 0
        var maxTimestamp = maxOf(prefs.lastScanTimestamp, galleryDao.getLastCompletedScanTimestamp())
        var lastProgressEmitMs = 0L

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
            selectionParts.add("${MediaStore.Images.Media.DATE_MODIFIED} >= ?")
            selectionArgs.add(rangeStartSec.toString())
        }
        if (rangeEndSec != null) {
            selectionParts.add("${MediaStore.Images.Media.DATE_MODIFIED} <= ?")
            selectionArgs.add(rangeEndSec.toString())
        }
        val selection = selectionParts.takeIf { it.isNotEmpty() }?.joinToString(" AND ")
        val args = selectionArgs.takeIf { it.isNotEmpty() }?.toTypedArray()
        val sortOrder = "${MediaStore.Images.Media.DATE_MODIFIED} DESC"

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

                reportProgress(0, total, 0)

                while (cursor.moveToNext()) {
                    if (isStopped) {
                        preferencesRepository.setLastScanTimestamp(maxTimestamp)
                        galleryDao.upsertScanHistory(
                            ScanHistoryEntity(
                                scanId, startedAt, System.currentTimeMillis(), "CANCELLED",
                                scanned, newlyIndexed, skippedUnchanged, matchedReceipts, requiresReview,
                                removedMissing, 0, maxTimestamp, rangeStartSec, rangeEndSec, trigger
                            )
                        )
                        return Result.success(
                            workDataOf(
                                "cancelled" to true,
                                "scanned" to scanned,
                                "matched" to matchedReceipts,
                                "review" to requiresReview
                            )
                        )
                    }

                    val mediaId = cursor.getLong(idCol)
                    val dateModMs = cursor.getLong(modCol) * 1000L
                    seenMediaIds.add(mediaId)
                    if (dateModMs > maxTimestamp) maxTimestamp = dateModMs
                    scanned++

                    val nowMs = System.currentTimeMillis()
                    if (scanned == 1 || scanned == total || scanned % 10 == 0 || (nowMs - lastProgressEmitMs) >= 600L) {
                        lastProgressEmitMs = nowMs
                        reportProgress(scanned, total, matchedReceipts)
                    }
                    if (scanned % 25 == 0) {
                        preferencesRepository.setLastScanTimestamp(maxTimestamp)
                    }

                    val existingMeta = existingMetaMap[mediaId]
                    val unchanged = existingMeta != null && existingMeta.dateModified == dateModMs
                    if (unchanged && !fullRescan) {
                        skippedUnchanged++
                        continue
                    }

                    val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, mediaId)

                    val cachedImage = if (unchanged && existingMeta != null) {
                        galleryDao.getByMediaStoreId(mediaId)
                    } else {
                        null
                    }

                    // Always compute fresh lightweight visual structure metrics for accurate false-positive rejection
                    val fastVisual = recognitionEngine.extractVisualFeatures(uri) ?: continue
                    val visualEmbedding = fastVisual.embedding
                    val visualDHash = fastVisual.dHash
                    val visualLayout = fastVisual.layoutSignature
                    val visualStructure: VisualStructureMetrics = fastVisual.structure
                    val imgWidth = fastVisual.width
                    val imgHeight = fastVisual.height

                    // Color-agnostic visual structure & template pre-filter BEFORE running ML Kit OCR
                    val isCandidate = recognitionEngine.passesVisualPreFilter(
                        embedding = visualEmbedding,
                        dHash = visualDHash,
                        layoutSignature = visualLayout,
                        structure = visualStructure,
                        templates = templates,
                        samples = activeSamples,
                        reviewFloor = prefs.reviewFloor
                    )

                    val ocrText: String
                    val contentHash: String
                    if (isCandidate) {
                        if (cachedImage != null && cachedImage.ocrText.isNotBlank() && cachedImage.contentHash.isNotBlank()) {
                            ocrText = cachedImage.ocrText
                            contentHash = cachedImage.contentHash
                        } else {
                            val ocrAndHash = recognitionEngine.extractOcrAndHash(uri, imgWidth, imgHeight)
                            ocrText = ocrAndHash.ocrText
                            contentHash = ocrAndHash.contentHash
                            ocrExecuted++
                        }
                    } else {
                        ocrText = cachedImage?.ocrText ?: ""
                        contentHash = cachedImage?.contentHash ?: ""
                    }

                    val imageEntity = IndexedImageEntity(
                        id = existingMeta?.id ?: UUID.randomUUID().toString(),
                        mediaStoreId = mediaId,
                        uriString = uri.toString(),
                        displayName = cursor.getString(nameCol) ?: "receipt_$mediaId",
                        mimeType = cursor.getString(mimeCol) ?: "image/jpeg",
                        sizeBytes = cursor.getLong(sizeCol),
                        width = imgWidth,
                        height = imgHeight,
                        dateModified = dateModMs,
                        contentHash = contentHash,
                        dHash = visualDHash,
                        embeddingBlob = ReceiptRecognitionEngine.encodeVector(visualEmbedding),
                        layoutSignature = visualLayout,
                        ocrText = ocrText,
                        isMissingFromGallery = false,
                        isArchived = existingMeta?.isArchived ?: false
                    )
                    galleryDao.upsertImage(imageEntity)
                    if (existingMeta == null) newlyIndexed++

                    if (!isCandidate) continue

                    // Preserve manual user overrides/rejections strictly on rescans
                    val existingReceipt = transactionDao.getReceiptByImageId(imageEntity.id)
                    if (existingReceipt?.userOverridden == true) continue

                    val classification = ReceiptRecognitionEngine.classifyReceipt(
                        embedding = visualEmbedding,
                        dHash = imageEntity.dHash,
                        layoutSignature = imageEntity.layoutSignature,
                        structure = visualStructure,
                        ocrText = imageEntity.ocrText,
                        templates = templates,
                        samples = activeSamples,
                        bankProfiles = bankProfiles,
                        reviewFloor = prefs.reviewFloor,
                        defaultThreshold = prefs.defaultThreshold
                    )

                    // Strictly exclude REJECTED images from financial transactions!
                    if (classification.status == RecognitionStatus.NOT_RECOGNIZED) continue

                    val extracted = classification.extractedData ?: ReceiptOcrExtractor.extract(
                        rawOcrText = imageEntity.ocrText,
                        matchedTemplate = classification.template,
                        bankProfiles = bankProfiles
                    )

                    val finalStatus = when {
                        classification.status == RecognitionStatus.HIGH_CONFIDENCE &&
                            extracted.evidence.hasMonetaryAmount &&
                            (extracted.evidence.hasDate || extracted.evidence.hasIdentifier) -> RecognitionStatus.HIGH_CONFIDENCE
                        else -> RecognitionStatus.REQUIRES_REVIEW
                    }

                    val existingTx = existingReceipt?.let { transactionDao.getTransactionByReceiptId(it.id) }
                    if (existingTx?.userCorrected == true) continue

                    val receiptEntity = RecognizedReceiptEntity(
                        id = existingReceipt?.id ?: UUID.randomUUID().toString(),
                        imageId = imageEntity.id,
                        templateId = classification.template?.id,
                        confidence = classification.confidence,
                        visualScore = classification.visualScore,
                        hashScore = classification.hashScore,
                        layoutScore = classification.layoutScore,
                        ocrScore = classification.ocrScore,
                        status = finalStatus,
                        userOverridden = false
                    )

                    val isConfirmed = finalStatus == RecognitionStatus.HIGH_CONFIDENCE
                    val metaParts = mutableListOf<String>()
                    metaParts.addAll(extracted.missingFields)
                    classification.reviewReasons.forEach { r -> metaParts.add("reason:$r") }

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
                        confidence = classification.confidence,
                        requiresReview = !isConfirmed,
                        isConfirmed = isConfirmed,
                        isDuplicateExcluded = existingTx?.isDuplicateExcluded ?: false,
                        missingFieldsCsv = metaParts.distinct().joinToString(",")
                    )

                    transactionDao.saveReceiptAndTransaction(receiptEntity, txEntity)
                    matchedReceipts++
                    if (!isConfirmed) requiresReview++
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
            val missingIds = existingMetaMap.values
                .filter { !seenMediaIds.contains(it.mediaStoreId) }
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

        runCatching { showCompletionNotification(scanned, matchedReceipts, requiresReview) }

        return Result.success(
            workDataOf(
                "scanned" to scanned,
                "matched" to matchedReceipts,
                "review" to requiresReview,
                "duplicates" to duplicates.size,
                "ocr_runs" to ocrExecuted
            )
        )
    }

    private suspend fun reportProgress(scanned: Int, total: Int, matched: Int) {
        setProgress(workDataOf("scanned" to scanned, "total" to total, "matched" to matched))
        runCatching {
            notificationManager.notify(NOTIFICATION_ID, buildProgressNotification(scanned, total, matched))
        }
    }

    private suspend fun tryPromoteToForeground(scanned: Int, total: Int, matched: Int) {
        runCatching {
            setForeground(buildForegroundInfo(scanned, total, matched))
        }
    }

    private fun localizedCtx(): Context =
        com.farz.smartorganizer.util.LocaleHelper.localizedContext(
            applicationContext,
            com.farz.smartorganizer.util.LocaleHelper.getSavedLanguage(applicationContext)
        )

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val lctx = localizedCtx()
            val channel = NotificationChannel(
                CHANNEL_ID,
                lctx.getString(R.string.scan_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = lctx.getString(R.string.scan_channel_desc)
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun buildProgressNotification(scanned: Int, total: Int, matched: Int): android.app.Notification {
        val lctx = localizedCtx()
        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            applicationContext,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cancelPending = WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)

        val contentText = if (total > 0) {
            "$scanned / $total  •  +$matched"
        } else {
            "$scanned  •  +$matched"
        }

        return NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle(lctx.getString(R.string.scan_notif_title))
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setProgress(total.coerceAtLeast(0), scanned.coerceAtLeast(0), total <= 0)
            .setContentIntent(openPending)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                lctx.getString(R.string.action_stop_scan),
                cancelPending
            )
            .build()
    }

    private fun buildForegroundInfo(scanned: Int, total: Int, matched: Int): ForegroundInfo {
        val notification = buildProgressNotification(scanned, total, matched)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    private fun showCompletionNotification(scanned: Int, matched: Int, review: Int) {
        runCatching {
            val lctx = localizedCtx()
            val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                applicationContext,
                1,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(lctx.getString(R.string.scan_notif_done_title))
                .setContentText(lctx.getString(R.string.scan_notif_done_text, scanned, matched, review))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setContentIntent(openPending)
                .build()
            notificationManager.notify(DONE_NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val KEY_FULL_RESCAN = "full_rescan"
        const val KEY_RANGE_START_SEC = "range_start_sec"
        const val KEY_RANGE_END_SEC = "range_end_sec"
        const val KEY_TRIGGER_SOURCE = "trigger_source"
        const val UNIQUE_WORK_NAME = "farz_receipt_gallery_scan"
        private const val CHANNEL_ID = "farz_scan_channel"
        private const val NOTIFICATION_ID = 4101
        private const val DONE_NOTIFICATION_ID = 4102
    }
}
