package com.farz.smartorganizer.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class RecognitionStatus {
    HIGH_CONFIDENCE,
    NEEDS_REVIEW,
    UNRECOGNIZED
}

enum class TransactionType {
    INCOMING_TRANSFER,
    OUTGOING_TRANSFER,
    DEPOSIT,
    WITHDRAWAL,
    PAYMENT,
    PURCHASE,
    BALANCE,
    UNKNOWN
}

@Entity(tableName = "recognition_categories")
data class RecognitionCategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val colorHex: String = "#CA2851",
    val enabled: Boolean = true,
    val sensitivityThreshold: Float = 0.72f,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "recognition_templates",
    foreignKeys = [
        ForeignKey(
            entity = RecognitionCategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["categoryId"]),
        Index(value = ["contentHash"], unique = true)
    ]
)
data class RecognitionTemplateEntity(
    @PrimaryKey val id: String,
    val categoryId: String,
    val uriString: String,
    val displayName: String,
    val contentHash: String,
    val dHash: String,
    val embeddingBlob: String, // Comma-separated L2-normalized float vector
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
        Index(value = ["isDeleted"])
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
    val ocrText: String = "",
    val indexedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "recognition_results",
    foreignKeys = [
        ForeignKey(
            entity = IndexedImageEntity::class,
            parentColumns = ["id"],
            childColumns = ["imageId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = RecognitionCategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["imageId"], unique = true),
        Index(value = ["categoryId"]),
        Index(value = ["status"])
    ]
)
data class RecognitionResultEntity(
    @PrimaryKey val id: String,
    val imageId: String,
    val categoryId: String?,
    val confidence: Float,
    val visualScore: Float,
    val hashScore: Float,
    val ocrScore: Float,
    val status: RecognitionStatus,
    val userOverridden: Boolean = false,
    val evaluatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "bank_applications",
    indices = [Index(value = ["packageName"], unique = true)]
)
data class BankApplicationEntity(
    @PrimaryKey val id: String,
    val packageName: String,
    val displayName: String,
    val displayNameAr: String,
    val keywordsCsv: String,
    val customRegex: String? = null,
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "banking_notifications",
    indices = [
        Index(value = ["dedupKey"], unique = true),
        Index(value = ["packageName"]),
        Index(value = ["postedAt"]),
        Index(value = ["isDeleted"])
    ]
)
data class BankingNotificationEntity(
    @PrimaryKey val id: String,
    val dedupKey: String,
    val packageName: String,
    val bankName: String,
    val originalTitle: String,
    val originalText: String,
    val languageCode: String, // ar, en, mixed
    val postedAt: Long,
    val capturedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "transaction_records",
    foreignKeys = [
        ForeignKey(
            entity = BankingNotificationEntity::class,
            parentColumns = ["id"],
            childColumns = ["notificationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["notificationId"], unique = true),
        Index(value = ["bankName"]),
        Index(value = ["transactionType"]),
        Index(value = ["currency"]),
        Index(value = ["needsReview"])
    ]
)
data class TransactionRecordEntity(
    @PrimaryKey val id: String,
    val notificationId: String,
    val bankName: String,
    val transactionType: TransactionType,
    val amount: Double?,
    val currency: String?,
    val transactionDate: String?,
    val transactionTime: String?,
    val sender: String?,
    val recipient: String?,
    val accountRef: String?,
    val referenceNumber: String?,
    val confidence: Float,
    val needsReview: Boolean,
    val missingFieldsCsv: String = "",
    val recordedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "scan_history")
data class ScanHistoryEntity(
    @PrimaryKey val id: String,
    val startedAt: Long,
    val completedAt: Long,
    val scannedCount: Int,
    val newlyIndexedCount: Int,
    val skippedDuplicateCount: Int,
    val highConfidenceCount: Int,
    val needsReviewCount: Int,
    val lastMediaStoreTimestamp: Long,
    val triggerSource: String // MANUAL, WORKER, TEMPLATE_CHANGE
)

@Entity(
    tableName = "deleted_items",
    indices = [Index(value = ["itemType"]), Index(value = ["deletedAt"])]
)
data class DeletedItemEntity(
    @PrimaryKey val id: String,
    val itemType: String, // IMAGE or NOTIFICATION
    val originalRecordId: String,
    val label: String,
    val metadataSummary: String,
    val deletedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0") val permanentlyDeleted: Boolean = false
)

@Entity(tableName = "saved_searches")
data class SavedSearchEntity(
    @PrimaryKey val id: String,
    val name: String,
    val query: String,
    val scope: String, // ALL, IMAGES, BANKING
    val categoryId: String?,
    val bankName: String?,
    val currency: String?,
    val txType: String?,
    val dateFrom: String?,
    val dateTo: String?,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_preferences")
data class UserPreferencesEntity(
    @PrimaryKey val id: Int = 1,
    val language: String = "ar",
    val darkMode: Boolean = false,
    val defaultThreshold: Float = 0.72f,
    val reviewFloor: Float = 0.56f,
    val lastScanTimestamp: Long = 0L,
    val defaultCurrency: String = "SAR",
    val blockOtpStorage: Boolean = true
)
