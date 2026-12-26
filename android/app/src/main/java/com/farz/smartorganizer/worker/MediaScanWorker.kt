package com.farz.smartorganizer.worker

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.farz.smartorganizer.data.local.dao.ImageLibraryDao
import com.farz.smartorganizer.data.local.dao.RecognitionDao
import com.farz.smartorganizer.data.local.entity.IndexedImageEntity
import com.farz.smartorganizer.data.local.entity.RecognitionResultEntity
import com.farz.smartorganizer.data.local.entity.RecognitionStatus
import com.farz.smartorganizer.data.local.entity.ScanHistoryEntity
import com.farz.smartorganizer.data.preferences.PreferencesRepository
import com.farz.smartorganizer.engine.ImageRecognitionEngine
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.util.UUID

/**
 * Incremental MediaStore scanner running off the main thread via WorkManager.
 * Remembers last scanned timestamp so already-indexed images are skipped.
 */
@HiltWorker
class MediaScanWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val imageDao: ImageLibraryDao,
    private val recognitionDao: RecognitionDao,
    private val recognitionEngine: ImageRecognitionEngine,
    private val preferencesRepository: PreferencesRepository
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val startedAt = System.currentTimeMillis()
        val prefs = preferencesRepository.settingsFlow.first()
        val lastTimestamp = maxOf(prefs.lastScanTimestamp, imageDao.getLastScanTimestamp())
        val existingIds = imageDao.getAllMediaStoreIds().toHashSet()
        val categories = recognitionDao.getEnabledCategories()
        val templates = recognitionDao.getAllTemplates()

        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.MIME_TYPE,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.Images.Media.DATE_MODIFIED
        )

        val selection = "${MediaStore.Images.Media.DATE_MODIFIED} > ?"
        val selectionArgs = arrayOf((lastTimestamp / 1000L).toString())
        val sortOrder = "${MediaStore.Images.Media.DATE_MODIFIED} ASC"

        var scanned = 0
        var newlyIndexed = 0
        var duplicates = 0
        var highConfidence = 0
        var needsReview = 0
        var maxTimestamp = lastTimestamp

        try {
            applicationContext.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                val modifiedCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)

                while (cursor.moveToNext()) {
                    val mediaId = cursor.getLong(idCol)
                    val dateModMs = cursor.getLong(modifiedCol) * 1000L
                    if (dateModMs > maxTimestamp) maxTimestamp = dateModMs
                    scanned++

                    if (existingIds.contains(mediaId)) {
                        duplicates++
                        continue
                    }

                    val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, mediaId)
                    val features = recognitionEngine.extractFeatures(uri) ?: continue

                    val imgEntity = IndexedImageEntity(
                        id = UUID.randomUUID().toString(),
                        mediaStoreId = mediaId,
                        uriString = uri.toString(),
                        displayName = cursor.getString(nameCol) ?: "image_$mediaId",
                        mimeType = cursor.getString(mimeCol) ?: "image/jpeg",
                        sizeBytes = cursor.getLong(sizeCol),
                        width = features.width,
                        height = features.height,
                        dateModified = dateModMs,
                        contentHash = features.contentHash,
                        dHash = features.dHash,
                        embeddingBlob = ImageRecognitionEngine.encodeEmbedding(features.embedding),
                        ocrText = features.ocrText
                    )

                    val inserted = imageDao.insertImage(imgEntity)
                    if (inserted == -1L) {
                        duplicates++
                        continue
                    }

                    newlyIndexed++
                    val decision = recognitionEngine.classify(
                        embedding = features.embedding,
                        dHash = features.dHash,
                        ocrText = features.ocrText,
                        categories = categories,
                        templates = templates,
                        reviewFloor = prefs.reviewFloor
                    )
                    if (decision.status == RecognitionStatus.HIGH_CONFIDENCE) highConfidence++
                    if (decision.status == RecognitionStatus.NEEDS_REVIEW) needsReview++

                    imageDao.upsertResult(
                        RecognitionResultEntity(
                            id = UUID.randomUUID().toString(),
                            imageId = imgEntity.id,
                            categoryId = decision.categoryId,
                            confidence = decision.confidence,
                            visualScore = decision.visualScore,
                            hashScore = decision.hashScore,
                            ocrScore = decision.ocrScore,
                            status = decision.status
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            return Result.failure()
        }

        preferencesRepository.setLastScanTimestamp(maxTimestamp)
        imageDao.insertScanHistory(
            ScanHistoryEntity(
                id = UUID.randomUUID().toString(),
                startedAt = startedAt,
                completedAt = System.currentTimeMillis(),
                scannedCount = scanned,
                newlyIndexedCount = newlyIndexed,
                skippedDuplicateCount = duplicates,
                highConfidenceCount = highConfidence,
                needsReviewCount = needsReview,
                lastMediaStoreTimestamp = maxTimestamp,
                triggerSource = "WORKER"
            )
        )

        return Result.success()
    }
}
