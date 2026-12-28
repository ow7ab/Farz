package com.farz.smartorganizer.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.farz.smartorganizer.data.local.entity.*
import kotlinx.coroutines.flow.Flow

data class ReceiptArchiveRow(
    val transactionId: String,
    val receiptId: String,
    val imageId: String,
    val uriString: String,
    val displayName: String,
    val contentHash: String,
    val dHash: String,
    val templateId: String?,
    val bankName: String?,
    val referenceNumber: String?,
    val amountMinor: Long?,
    val currencyDecimals: Int,
    val currency: String?,
    val transactionDate: String?,
    val transactionTime: String?,
    val transactionType: String,
    val direction: TransactionDirection,
    val senderName: String?,
    val recipientName: String?,
    val senderAccount: String?,
    val recipientAccount: String?,
    val transactionStatus: String?,
    val rawOcrText: String,
    val confidence: Float,
    val visualScore: Float,
    val hashScore: Float,
    val layoutScore: Float,
    val ocrScore: Float,
    val recognitionStatus: RecognitionStatus,
    val requiresReview: Boolean,
    val isConfirmed: Boolean,
    val isDuplicateExcluded: Boolean,
    val userCorrected: Boolean,
    val missingFieldsCsv: String,
    val isMissingFromGallery: Boolean
)

@Dao
interface TemplateDao {
    @Query("SELECT * FROM receipt_templates ORDER BY updatedAt DESC")
    fun observeTemplates(): Flow<List<ReceiptTemplateEntity>>

    @Query("SELECT * FROM receipt_templates WHERE enabled = 1")
    suspend fun getEnabledTemplates(): List<ReceiptTemplateEntity>

    @Query("SELECT * FROM receipt_templates WHERE id = :id LIMIT 1")
    suspend fun getTemplateById(id: String): ReceiptTemplateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTemplate(template: ReceiptTemplateEntity)

    @Query("DELETE FROM receipt_templates WHERE id = :id")
    suspend fun deleteTemplate(id: String)

    @Query("SELECT * FROM receipt_samples ORDER BY createdAt DESC")
    fun observeAllSamples(): Flow<List<ReceiptSampleEntity>>

    @Query("SELECT * FROM receipt_samples WHERE templateId = :templateId ORDER BY createdAt DESC")
    fun observeSamplesForTemplate(templateId: String): Flow<List<ReceiptSampleEntity>>

    @Query("SELECT * FROM receipt_samples")
    suspend fun getAllSamples(): List<ReceiptSampleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSample(sample: ReceiptSampleEntity)

    @Query("DELETE FROM receipt_samples WHERE templateId = :templateId")
    suspend fun deleteSamplesForTemplate(templateId: String)

    @Query("DELETE FROM receipt_samples WHERE id = :id")
    suspend fun deleteSample(id: String)

    @Query("SELECT * FROM bank_profiles ORDER BY displayName ASC")
    fun observeBankProfiles(): Flow<List<BankProfileEntity>>

    @Query("SELECT * FROM bank_profiles WHERE enabled = 1")
    suspend fun getEnabledBankProfiles(): List<BankProfileEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBankProfiles(profiles: List<BankProfileEntity>)

    @Update
    suspend fun updateBankProfile(profile: BankProfileEntity)
}

@Dao
interface GalleryDao {
    @Query("SELECT * FROM indexed_images ORDER BY dateModified DESC")
    fun observeAllImages(): Flow<List<IndexedImageEntity>>

    @Query("SELECT * FROM indexed_images")
    suspend fun getAllImages(): List<IndexedImageEntity>

    @Query("SELECT * FROM indexed_images WHERE isArchived = 0 AND isMissingFromGallery = 0")
    suspend fun getActiveImages(): List<IndexedImageEntity>

    @Query("SELECT mediaStoreId, dateModified FROM indexed_images")
    suspend fun getIndexedSignatures(): List<MediaStoreSignature>

    @Query("SELECT id, mediaStoreId, dateModified, isArchived FROM indexed_images")
    suspend fun getImageMetaSignatures(): List<ImageMetaSignature>

    @Query("SELECT * FROM indexed_images WHERE mediaStoreId = :mediaStoreId LIMIT 1")
    suspend fun getByMediaStoreId(mediaStoreId: Long): IndexedImageEntity?

    @Query("SELECT COUNT(*) FROM indexed_images WHERE isMissingFromGallery = 0")
    fun observeIndexedCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertImage(image: IndexedImageEntity)

    @Query("UPDATE indexed_images SET isMissingFromGallery = :missing WHERE id IN (:ids)")
    suspend fun markMissingFromGallery(ids: List<String>, missing: Boolean)

    @Query("UPDATE indexed_images SET isArchived = :archived WHERE id IN (:ids)")
    suspend fun setArchived(ids: List<String>, archived: Boolean)

    @Query("DELETE FROM indexed_images WHERE id IN (:ids)")
    suspend fun deleteImagesByIds(ids: List<String>)

    @Query("SELECT * FROM scan_history ORDER BY startedAt DESC")
    fun observeScanHistory(): Flow<List<ScanHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScanHistory(entry: ScanHistoryEntity)

    @Query("SELECT COALESCE(MAX(lastMediaStoreTimestamp), 0) FROM scan_history WHERE status = 'COMPLETED'")
    suspend fun getLastCompletedScanTimestamp(): Long
}

data class MediaStoreSignature(
    val mediaStoreId: Long,
    val dateModified: Long
)

data class ImageMetaSignature(
    val id: String,
    val mediaStoreId: Long,
    val dateModified: Long,
    val isArchived: Boolean
)

@Dao
interface TransactionDao {
    @Query(
        """
        SELECT
            ft.id AS transactionId,
            rr.id AS receiptId,
            img.id AS imageId,
            img.uriString AS uriString,
            img.displayName AS displayName,
            img.contentHash AS contentHash,
            img.dHash AS dHash,
            rr.templateId AS templateId,
            ft.bankName AS bankName,
            ft.referenceNumber AS referenceNumber,
            ft.amountMinor AS amountMinor,
            ft.currencyDecimals AS currencyDecimals,
            ft.currency AS currency,
            ft.transactionDate AS transactionDate,
            ft.transactionTime AS transactionTime,
            ft.transactionType AS transactionType,
            ft.direction AS direction,
            ft.senderName AS senderName,
            ft.recipientName AS recipientName,
            ft.senderAccount AS senderAccount,
            ft.recipientAccount AS recipientAccount,
            ft.transactionStatus AS transactionStatus,
            ft.rawOcrText AS rawOcrText,
            ft.confidence AS confidence,
            rr.visualScore AS visualScore,
            rr.hashScore AS hashScore,
            rr.layoutScore AS layoutScore,
            rr.ocrScore AS ocrScore,
            rr.status AS recognitionStatus,
            ft.requiresReview AS requiresReview,
            ft.isConfirmed AS isConfirmed,
            ft.isDuplicateExcluded AS isDuplicateExcluded,
            ft.userCorrected AS userCorrected,
            ft.missingFieldsCsv AS missingFieldsCsv,
            img.isMissingFromGallery AS isMissingFromGallery
        FROM financial_transactions ft
        INNER JOIN recognized_receipts rr ON ft.receiptId = rr.id
        INNER JOIN indexed_images img ON rr.imageId = img.id
        WHERE ft.isArchived = 0 AND img.isArchived = 0 AND rr.status != 'NOT_RECOGNIZED'
        ORDER BY COALESCE(ft.transactionDate, '0000-00-00') DESC, COALESCE(ft.transactionTime, '00:00') DESC, ft.recordedAt DESC
        """
    )
    fun observeArchiveRows(): Flow<List<ReceiptArchiveRow>>

    @Query("SELECT * FROM recognized_receipts WHERE imageId = :imageId LIMIT 1")
    suspend fun getReceiptByImageId(imageId: String): RecognizedReceiptEntity?

    @Query("SELECT * FROM financial_transactions WHERE receiptId = :receiptId LIMIT 1")
    suspend fun getTransactionByReceiptId(receiptId: String): FinancialTransactionEntity?

    @Query("SELECT * FROM financial_transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: String): FinancialTransactionEntity?

    @Query("SELECT * FROM financial_transactions WHERE isArchived = 0")
    suspend fun getAllActiveTransactions(): List<FinancialTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReceipt(receipt: RecognizedReceiptEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(transaction: FinancialTransactionEntity)

    @Transaction
    suspend fun saveReceiptAndTransaction(
        receipt: RecognizedReceiptEntity,
        transaction: FinancialTransactionEntity
    ) {
        upsertReceipt(receipt)
        upsertTransaction(transaction)
    }

    @Query("UPDATE financial_transactions SET direction = :direction, userCorrected = 1, isConfirmed = 1, requiresReview = 0, updatedAt = :updatedAt WHERE id IN (:ids)")
    suspend fun bulkUpdateDirection(ids: List<String>, direction: TransactionDirection, updatedAt: Long)

    @Query("UPDATE financial_transactions SET bankName = :bankName, userCorrected = 1, updatedAt = :updatedAt WHERE id IN (:ids)")
    suspend fun bulkUpdateBank(ids: List<String>, bankName: String, updatedAt: Long)

    @Query("UPDATE financial_transactions SET isArchived = 1, updatedAt = :updatedAt WHERE id IN (:ids)")
    suspend fun bulkArchive(ids: List<String>, updatedAt: Long)

    @Query("UPDATE financial_transactions SET isDuplicateExcluded = :excluded, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setDuplicateExcluded(id: String, excluded: Boolean, updatedAt: Long)

    @Query("UPDATE recognized_receipts SET status = :status, userOverridden = 1, evaluatedAt = :updatedAt WHERE id = :receiptId")
    suspend fun overrideReceiptStatus(receiptId: String, status: RecognitionStatus, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCorrections(corrections: List<TransactionCorrectionEntity>)

    @Query("SELECT * FROM transaction_corrections WHERE transactionId = :transactionId ORDER BY correctedAt DESC")
    fun observeCorrectionsFor(transactionId: String): Flow<List<TransactionCorrectionEntity>>

    @Query("SELECT * FROM duplicate_candidates ORDER BY detectedAt DESC")
    fun observeDuplicateCandidates(): Flow<List<DuplicateCandidateEntity>>

    @Query("SELECT COUNT(*) FROM duplicate_candidates WHERE resolution = 'PENDING'")
    fun observePendingDuplicateCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDuplicateCandidates(candidates: List<DuplicateCandidateEntity>)

    @Query("UPDATE duplicate_candidates SET resolution = :resolution WHERE id = :id")
    suspend fun updateDuplicateResolution(id: String, resolution: DuplicateResolution)
}

@Dao
interface MaintenanceDao {
    @Query("SELECT * FROM user_settings WHERE id = 1")
    fun observeUserSettings(): Flow<UserSettingsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserSettings(settings: UserSettingsEntity)
}
