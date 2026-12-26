package com.farz.smartorganizer.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.farz.smartorganizer.data.local.dao.GalleryDao
import com.farz.smartorganizer.data.local.dao.MaintenanceDao
import com.farz.smartorganizer.data.local.dao.TemplateDao
import com.farz.smartorganizer.data.local.dao.TransactionDao
import com.farz.smartorganizer.data.local.entity.*

class FarzConverters {
    @TypeConverter
    fun fromRecognitionStatus(value: RecognitionStatus): String = value.name

    @TypeConverter
    fun toRecognitionStatus(value: String): RecognitionStatus =
        runCatching { RecognitionStatus.valueOf(value) }.getOrDefault(RecognitionStatus.NOT_RECOGNIZED)

    @TypeConverter
    fun fromTransactionDirection(value: TransactionDirection): String = value.name

    @TypeConverter
    fun toTransactionDirection(value: String): TransactionDirection =
        runCatching { TransactionDirection.valueOf(value) }.getOrDefault(TransactionDirection.UNKNOWN)

    @TypeConverter
    fun fromDuplicateResolution(value: DuplicateResolution): String = value.name

    @TypeConverter
    fun toDuplicateResolution(value: String): DuplicateResolution =
        runCatching { DuplicateResolution.valueOf(value) }.getOrDefault(DuplicateResolution.PENDING)
}

@Database(
    entities = [
        ReceiptTemplateEntity::class,
        ReceiptSampleEntity::class,
        IndexedImageEntity::class,
        RecognizedReceiptEntity::class,
        FinancialTransactionEntity::class,
        BankProfileEntity::class,
        TransactionCorrectionEntity::class,
        DuplicateCandidateEntity::class,
        ScanHistoryEntity::class,
        UserSettingsEntity::class
    ],
    version = 3,
    exportSchema = true
)
@TypeConverters(FarzConverters::class)
abstract class FarzDatabase : RoomDatabase() {
    abstract fun templateDao(): TemplateDao
    abstract fun galleryDao(): GalleryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun maintenanceDao(): MaintenanceDao

    companion object {
        const val DATABASE_NAME = "farz_receipts.db"

        /**
         * Preserves v1→v2 compatibility without deleting user records.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Legacy v1->v2 step preserved for safe upgrade continuity.
            }
        }

        /**
         * Non-destructive upgrade adding all receipt scanner entities (v2→v3).
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS indexed_images (id TEXT NOT NULL PRIMARY KEY, mediaStoreId INTEGER NOT NULL, uriString TEXT NOT NULL, displayName TEXT NOT NULL, mimeType TEXT NOT NULL, sizeBytes INTEGER NOT NULL, width INTEGER NOT NULL, height INTEGER NOT NULL, dateModified INTEGER NOT NULL, contentHash TEXT NOT NULL, dHash TEXT NOT NULL, embeddingBlob TEXT NOT NULL, layoutSignature TEXT NOT NULL DEFAULT '', ocrText TEXT NOT NULL, indexedAt INTEGER NOT NULL, isMissingFromGallery INTEGER NOT NULL DEFAULT 0, isArchived INTEGER NOT NULL DEFAULT 0)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_indexed_images_mediaStoreId ON indexed_images(mediaStoreId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_indexed_images_contentHash ON indexed_images(contentHash)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_indexed_images_dateModified ON indexed_images(dateModified)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_indexed_images_isMissingFromGallery ON indexed_images(isMissingFromGallery)")
                runCatching { db.execSQL("ALTER TABLE indexed_images ADD COLUMN layoutSignature TEXT NOT NULL DEFAULT ''") }
                runCatching { db.execSQL("ALTER TABLE indexed_images ADD COLUMN isMissingFromGallery INTEGER NOT NULL DEFAULT 0") }
                runCatching { db.execSQL("ALTER TABLE indexed_images ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0") }
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS receipt_templates (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        bankName TEXT NOT NULL,
                        direction TEXT NOT NULL,
                        description TEXT NOT NULL,
                        keywordsCsv TEXT NOT NULL,
                        enabled INTEGER NOT NULL,
                        sensitivityThreshold REAL NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS receipt_samples (
                        id TEXT NOT NULL PRIMARY KEY,
                        templateId TEXT NOT NULL,
                        uriString TEXT NOT NULL,
                        displayName TEXT NOT NULL,
                        contentHash TEXT NOT NULL,
                        dHash TEXT NOT NULL,
                        embeddingBlob TEXT NOT NULL,
                        layoutSignature TEXT NOT NULL,
                        ocrText TEXT NOT NULL,
                        width INTEGER NOT NULL,
                        height INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        FOREIGN KEY(templateId) REFERENCES receipt_templates(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_receipt_samples_templateId ON receipt_samples(templateId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_receipt_samples_contentHash ON receipt_samples(contentHash)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS bank_profiles (
                        id TEXT NOT NULL PRIMARY KEY,
                        bankKey TEXT NOT NULL,
                        displayName TEXT NOT NULL,
                        displayNameAr TEXT NOT NULL,
                        keywordsCsv TEXT NOT NULL,
                        incomingKeywordsCsv TEXT NOT NULL,
                        outgoingKeywordsCsv TEXT NOT NULL,
                        defaultCurrency TEXT NOT NULL,
                        enabled INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_bank_profiles_bankKey ON bank_profiles(bankKey)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS recognized_receipts (
                        id TEXT NOT NULL PRIMARY KEY,
                        imageId TEXT NOT NULL,
                        templateId TEXT,
                        confidence REAL NOT NULL,
                        visualScore REAL NOT NULL,
                        hashScore REAL NOT NULL,
                        layoutScore REAL NOT NULL,
                        ocrScore REAL NOT NULL,
                        status TEXT NOT NULL,
                        userOverridden INTEGER NOT NULL,
                        evaluatedAt INTEGER NOT NULL,
                        FOREIGN KEY(imageId) REFERENCES indexed_images(id) ON DELETE CASCADE,
                        FOREIGN KEY(templateId) REFERENCES receipt_templates(id) ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_recognized_receipts_imageId ON recognized_receipts(imageId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_recognized_receipts_templateId ON recognized_receipts(templateId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_recognized_receipts_status ON recognized_receipts(status)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS financial_transactions (
                        id TEXT NOT NULL PRIMARY KEY,
                        receiptId TEXT NOT NULL,
                        bankName TEXT,
                        referenceNumber TEXT,
                        amountMinor INTEGER,
                        currencyDecimals INTEGER NOT NULL DEFAULT 2,
                        currency TEXT,
                        transactionDate TEXT,
                        transactionTime TEXT,
                        transactionType TEXT NOT NULL,
                        direction TEXT NOT NULL,
                        senderName TEXT,
                        recipientName TEXT,
                        senderAccount TEXT,
                        recipientAccount TEXT,
                        transactionStatus TEXT,
                        rawOcrText TEXT NOT NULL,
                        confidence REAL NOT NULL,
                        requiresReview INTEGER NOT NULL,
                        isConfirmed INTEGER NOT NULL,
                        isDuplicateExcluded INTEGER NOT NULL,
                        isArchived INTEGER NOT NULL,
                        userCorrected INTEGER NOT NULL,
                        missingFieldsCsv TEXT NOT NULL,
                        recordedAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        FOREIGN KEY(receiptId) REFERENCES recognized_receipts(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_financial_transactions_receiptId ON financial_transactions(receiptId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_financial_transactions_transactionDate ON financial_transactions(transactionDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_financial_transactions_bankName ON financial_transactions(bankName)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_financial_transactions_currency ON financial_transactions(currency)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_financial_transactions_direction ON financial_transactions(direction)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_financial_transactions_referenceNumber ON financial_transactions(referenceNumber)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_financial_transactions_isConfirmed ON financial_transactions(isConfirmed)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_financial_transactions_isDuplicateExcluded ON financial_transactions(isDuplicateExcluded)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_financial_transactions_isArchived ON financial_transactions(isArchived)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS transaction_corrections (
                        id TEXT NOT NULL PRIMARY KEY,
                        transactionId TEXT NOT NULL,
                        fieldName TEXT NOT NULL,
                        oldValue TEXT,
                        newValue TEXT,
                        correctedAt INTEGER NOT NULL,
                        FOREIGN KEY(transactionId) REFERENCES financial_transactions(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transaction_corrections_transactionId ON transaction_corrections(transactionId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transaction_corrections_correctedAt ON transaction_corrections(correctedAt)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS duplicate_candidates (
                        id TEXT NOT NULL PRIMARY KEY,
                        primaryTransactionId TEXT NOT NULL,
                        duplicateTransactionId TEXT NOT NULL,
                        matchReason TEXT NOT NULL,
                        similarityScore REAL NOT NULL,
                        resolution TEXT NOT NULL,
                        detectedAt INTEGER NOT NULL,
                        FOREIGN KEY(primaryTransactionId) REFERENCES financial_transactions(id) ON DELETE CASCADE,
                        FOREIGN KEY(duplicateTransactionId) REFERENCES financial_transactions(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_duplicate_candidates_primaryTransactionId_duplicateTransactionId ON duplicate_candidates(primaryTransactionId, duplicateTransactionId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_duplicate_candidates_resolution ON duplicate_candidates(resolution)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS scan_history (
                        id TEXT NOT NULL PRIMARY KEY,
                        startedAt INTEGER NOT NULL,
                        completedAt INTEGER,
                        status TEXT NOT NULL,
                        scannedCount INTEGER NOT NULL,
                        newlyIndexedCount INTEGER NOT NULL,
                        skippedUnchangedCount INTEGER NOT NULL,
                        matchedReceiptsCount INTEGER NOT NULL,
                        requiresReviewCount INTEGER NOT NULL,
                        removedMissingCount INTEGER NOT NULL,
                        duplicateCandidatesCount INTEGER NOT NULL,
                        lastMediaStoreTimestamp INTEGER NOT NULL,
                        rangeStartEpochSec INTEGER,
                        rangeEndEpochSec INTEGER,
                        triggerSource TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS user_settings (
                        id INTEGER NOT NULL PRIMARY KEY,
                        language TEXT NOT NULL,
                        darkMode INTEGER NOT NULL,
                        defaultThreshold REAL NOT NULL,
                        reviewFloor REAL NOT NULL,
                        defaultCurrency TEXT NOT NULL,
                        lastScanTimestamp INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
