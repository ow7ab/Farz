package com.farz.smartorganizer.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class RecognitionStatus {
    HIGH_CONFIDENCE,
    REQUIRES_REVIEW,
    NOT_RECOGNIZED
}

enum class TransactionDirection {
    INCOMING,
    OUTGOING,
    UNKNOWN
}

enum class DuplicateResolution {
    PENDING,
    CONFIRMED_DUPLICATE,
    NOT_DUPLICATE
}

@Entity(tableName = "receipt_templates")
data class ReceiptTemplateEntity(
    @PrimaryKey val id: String,
    val name: String,
    val bankName: String,
    val direction: TransactionDirection = TransactionDirection.UNKNOWN,
    val description: String = "",
    val keywordsCsv: String = "",
    val enabled: Boolean = true,
    val sensitivityThreshold: Float = 0.70f,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "receipt_samples",
    foreignKeys = [
        ForeignKey(
            entity = ReceiptTemplateEntity::class,
            parentColumns = ["id"],
            childColumns = ["templateId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["templateId"]),
        Index(value = ["contentHash"])
    ]
)
data class ReceiptSampleEntity(
    @PrimaryKey val id: String,
    val templateId: String,
    val uriString: String,
    val displayName: String,
    val contentHash: String,
    val dHash: String,
    val embeddingBlob: String, // L2-normalized visual + spatial layout vector
    val layoutSignature: String, // Normalized band-density signature
    val ocrText: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "indexed_images",
    indices = [
        Index(value = ["mediaStoreId"], unique = true),
        Index(value = ["contentHash"]),
        Index(value = ["dateModified"]),
        Index(value = ["isMissingFromGallery"])
    ]
)
data class IndexedImageEntity(
    @PrimaryKey val id: String,
    val mediaStoreId: Long,
    val uriString: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val dateModified: Long,
    val contentHash: String,
    val dHash: String,
    val embeddingBlob: String,
    val layoutSignature: String = "",
    val ocrText: String = "",
    val indexedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0") val isMissingFromGallery: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isArchived: Boolean = false
)

@Entity(
    tableName = "recognized_receipts",
    foreignKeys = [
        ForeignKey(
            entity = IndexedImageEntity::class,
            parentColumns = ["id"],
            childColumns = ["imageId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ReceiptTemplateEntity::class,
            parentColumns = ["id"],
            childColumns = ["templateId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["imageId"], unique = true),
        Index(value = ["templateId"]),
        Index(value = ["status"])
    ]
)
data class RecognizedReceiptEntity(
    @PrimaryKey val id: String,
    val imageId: String,
    val templateId: String?,
    val confidence: Float,
    val visualScore: Float,
    val hashScore: Float,
    val layoutScore: Float,
    val ocrScore: Float,
    val status: RecognitionStatus,
    val userOverridden: Boolean = false,
    val evaluatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "financial_transactions",
    foreignKeys = [
        ForeignKey(
            entity = RecognizedReceiptEntity::class,
            parentColumns = ["id"],
            childColumns = ["receiptId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["receiptId"], unique = true),
        Index(value = ["transactionDate"]),
        Index(value = ["bankName"]),
        Index(value = ["currency"]),
        Index(value = ["direction"]),
        Index(value = ["referenceNumber"]),
        Index(value = ["isConfirmed"]),
        Index(value = ["isDuplicateExcluded"]),
        Index(value = ["isArchived"])
    ]
)
data class FinancialTransactionEntity(
    @PrimaryKey val id: String,
    val receiptId: String,
    val bankName: String?,
    val referenceNumber: String?,
    /** Exact integer minor currency units (e.g. halalas/cents; 100 = 1.00 SAR, 1000 = 1.000 KWD). Never Double/Float! */
    val amountMinor: Long?,
    @ColumnInfo(defaultValue = "2") val currencyDecimals: Int = 2,
    val currency: String?,
    /** ISO transaction date yyyy-MM-dd extracted from receipt ONLY (never fabricated from image creation date). */
    val transactionDate: String?,
    val transactionTime: String?,
    val transactionType: String = "TRANSFER",
    val direction: TransactionDirection = TransactionDirection.UNKNOWN,
    val senderName: String? = null,
    val recipientName: String? = null,
    val senderAccount: String? = null,
    val recipientAccount: String? = null,
    val transactionStatus: String? = null,
    val rawOcrText: String = "",
    val confidence: Float = 0f,
    val requiresReview: Boolean = true,
    val isConfirmed: Boolean = false,
    val isDuplicateExcluded: Boolean = false,
    val isArchived: Boolean = false,
    val userCorrected: Boolean = false,
    val missingFieldsCsv: String = "",
    val recordedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "bank_profiles",
    indices = [Index(value = ["bankKey"], unique = true)]
)
data class BankProfileEntity(
    @PrimaryKey val id: String,
    val bankKey: String,
    val displayName: String,
    val displayNameAr: String,
    val keywordsCsv: String,
    val incomingKeywordsCsv: String = "incoming,received,credited,وارد,استلام,إضافة,إيداع",
    val outgoingKeywordsCsv: String = "outgoing,sent,debited,transfer to,صادر,تحويل إلى,خصم,سداد,شراء",
    val defaultCurrency: String = "SAR",
    val enabled: Boolean = true
)

@Entity(
    tableName = "transaction_corrections",
    foreignKeys = [
        ForeignKey(
            entity = FinancialTransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["transactionId"]),
        Index(value = ["correctedAt"])
    ]
)
data class TransactionCorrectionEntity(
    @PrimaryKey val id: String,
    val transactionId: String,
    val fieldName: String,
    val oldValue: String?,
    val newValue: String?,
    val correctedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "duplicate_candidates",
    foreignKeys = [
        ForeignKey(
            entity = FinancialTransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["primaryTransactionId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = FinancialTransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["duplicateTransactionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["primaryTransactionId", "duplicateTransactionId"], unique = true),
        Index(value = ["resolution"])
    ]
)
data class DuplicateCandidateEntity(
    @PrimaryKey val id: String,
    val primaryTransactionId: String,
    val duplicateTransactionId: String,
    val matchReason: String,
    val similarityScore: Float,
    val resolution: DuplicateResolution = DuplicateResolution.PENDING,
    val detectedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "scan_history")
data class ScanHistoryEntity(
    @PrimaryKey val id: String,
    val startedAt: Long,
    val completedAt: Long?,
    val status: String, // RUNNING, COMPLETED, CANCELLED, FAILED
    val scannedCount: Int,
    val newlyIndexedCount: Int,
    val skippedUnchangedCount: Int,
    val matchedReceiptsCount: Int,
    val requiresReviewCount: Int,
    val removedMissingCount: Int,
    val duplicateCandidatesCount: Int,
    val lastMediaStoreTimestamp: Long,
    val rangeStartEpochSec: Long? = null,
    val rangeEndEpochSec: Long? = null,
    val triggerSource: String // MANUAL, RESCAN, WORKER, TEMPLATE_CHANGE
)

@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val language: String = "ar",
    val darkMode: Boolean = false,
    val defaultThreshold: Float = 0.70f,
    val reviewFloor: Float = 0.50f,
    val defaultCurrency: String = "SAR",
    val lastScanTimestamp: Long = 0L
)
