package com.farz.smartorganizer.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.farz.smartorganizer.data.local.dao.BankingDao
import com.farz.smartorganizer.data.local.dao.ImageLibraryDao
import com.farz.smartorganizer.data.local.dao.MaintenanceDao
import com.farz.smartorganizer.data.local.dao.RecognitionDao
import com.farz.smartorganizer.data.local.entity.*

class FarzConverters {
    @TypeConverter
    fun fromRecognitionStatus(value: RecognitionStatus): String = value.name

    @TypeConverter
    fun toRecognitionStatus(value: String): RecognitionStatus =
        runCatching { RecognitionStatus.valueOf(value) }.getOrDefault(RecognitionStatus.UNRECOGNIZED)

    @TypeConverter
    fun fromTransactionType(value: TransactionType): String = value.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType =
        runCatching { TransactionType.valueOf(value) }.getOrDefault(TransactionType.UNKNOWN)
}

@Database(
    entities = [
        RecognitionCategoryEntity::class,
        RecognitionTemplateEntity::class,
        IndexedImageEntity::class,
        RecognitionResultEntity::class,
        BankApplicationEntity::class,
        BankingNotificationEntity::class,
        TransactionRecordEntity::class,
        ScanHistoryEntity::class,
        DeletedItemEntity::class,
        SavedSearchEntity::class,
        UserPreferencesEntity::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(FarzConverters::class)
abstract class FarzDatabase : RoomDatabase() {
    abstract fun recognitionDao(): RecognitionDao
    abstract fun imageLibraryDao(): ImageLibraryDao
    abstract fun bankingDao(): BankingDao
    abstract fun maintenanceDao(): MaintenanceDao

    companion object {
        const val DATABASE_NAME = "farz_local.db"

        /**
         * Safe non-destructive migration preserving all existing user records and accounts.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS saved_searches (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        query TEXT NOT NULL,
                        scope TEXT NOT NULL,
                        categoryId TEXT,
                        bankName TEXT,
                        currency TEXT,
                        txType TEXT,
                        dateFrom TEXT,
                        dateTo TEXT,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
