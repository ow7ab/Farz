package com.farz.smartorganizer.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.farz.smartorganizer.data.local.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface RecognitionDao {
    @Query("SELECT * FROM recognition_categories ORDER BY updatedAt DESC")
    fun observeCategories(): Flow<List<RecognitionCategoryEntity>>

    @Query("SELECT * FROM recognition_categories WHERE enabled = 1")
    suspend fun getEnabledCategories(): List<RecognitionCategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategory(category: RecognitionCategoryEntity)

    @Query("DELETE FROM recognition_categories WHERE id = :id")
    suspend fun deleteCategory(id: String)

    @Query("SELECT * FROM recognition_templates WHERE categoryId = :categoryId ORDER BY createdAt DESC")
    fun observeTemplatesForCategory(categoryId: String): Flow<List<RecognitionTemplateEntity>>

    @Query("SELECT * FROM recognition_templates")
    suspend fun getAllTemplates(): List<RecognitionTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTemplate(template: RecognitionTemplateEntity): Long

    @Query("DELETE FROM recognition_templates WHERE id = :id")
    suspend fun deleteTemplate(id: String)
}

@Dao
interface ImageLibraryDao {
    @Query("SELECT * FROM indexed_images WHERE isDeleted = 0 ORDER BY dateModified DESC")
    fun observeActiveImages(): Flow<List<IndexedImageEntity>>

    @Query("SELECT * FROM indexed_images WHERE isDeleted = 0")
    suspend fun getActiveImages(): List<IndexedImageEntity>

    @Query("SELECT * FROM indexed_images WHERE isDeleted = 1 ORDER BY indexedAt DESC")
    fun observeDeletedImages(): Flow<List<IndexedImageEntity>>

    @Query("SELECT mediaStoreId FROM indexed_images")
    suspend fun getAllMediaStoreIds(): List<Long>

    @Query("SELECT COUNT(*) FROM indexed_images WHERE isDeleted = 0")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM recognition_results rr INNER JOIN indexed_images img ON rr.imageId = img.id WHERE img.isDeleted = 0 AND rr.status = :status")
    fun observeCountByStatus(status: RecognitionStatus): Flow<Int>

    @Query("SELECT * FROM recognition_results")
    fun observeAllResults(): Flow<List<RecognitionResultEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertImage(image: IndexedImageEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertResult(result: RecognitionResultEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertResults(results: List<RecognitionResultEntity>)

    @Query("UPDATE indexed_images SET isDeleted = :deleted WHERE id IN (:ids)")
    suspend fun setDeletedFlag(ids: List<String>, deleted: Boolean)

    @Query("DELETE FROM indexed_images WHERE id IN (:ids)")
    suspend fun deleteImagesPermanently(ids: List<String>)

    @Query("SELECT * FROM scan_history ORDER BY startedAt DESC")
    fun observeScanHistory(): Flow<List<ScanHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScanHistory(entry: ScanHistoryEntity)

    @Query("SELECT COALESCE(MAX(lastMediaStoreTimestamp), 0) FROM scan_history")
    suspend fun getLastScanTimestamp(): Long
}

@Dao
interface BankingDao {
    @Query("SELECT * FROM bank_applications ORDER BY displayName ASC")
    fun observeBankApps(): Flow<List<BankApplicationEntity>>

    @Query("SELECT * FROM bank_applications WHERE enabled = 1")
    suspend fun getEnabledBankApps(): List<BankApplicationEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBankApps(apps: List<BankApplicationEntity>)

    @Update
    suspend fun updateBankApp(app: BankApplicationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBankApp(app: BankApplicationEntity)

    @Query("SELECT * FROM banking_notifications WHERE isDeleted = 0 ORDER BY postedAt DESC")
    fun observeActiveNotifications(): Flow<List<BankingNotificationEntity>>

    @Query("SELECT * FROM banking_notifications WHERE isDeleted = 1 ORDER BY postedAt DESC")
    fun observeDeletedNotifications(): Flow<List<BankingNotificationEntity>>

    @Query("SELECT tr.* FROM transaction_records tr INNER JOIN banking_notifications bn ON tr.notificationId = bn.id WHERE bn.isDeleted = 0 ORDER BY bn.postedAt DESC")
    fun observeActiveTransactions(): Flow<List<TransactionRecordEntity>>

    @Query("SELECT COUNT(*) FROM banking_notifications WHERE isDeleted = 0")
    fun observeNotificationCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNotification(notification: BankingNotificationEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(record: TransactionRecordEntity)

    @Transaction
    suspend fun insertNotificationWithTransaction(
        notification: BankingNotificationEntity,
        transaction: TransactionRecordEntity
    ): Boolean {
        val insertedId = insertNotification(notification)
        if (insertedId == -1L) return false
        insertTransaction(transaction)
        return true
    }

    @Query("UPDATE banking_notifications SET isDeleted = :deleted WHERE id IN (:ids)")
    suspend fun setDeletedFlag(ids: List<String>, deleted: Boolean)

    @Query("DELETE FROM banking_notifications WHERE id IN (:ids)")
    suspend fun deleteNotificationsPermanently(ids: List<String>)
}

@Dao
interface MaintenanceDao {
    @Query("SELECT * FROM deleted_items ORDER BY deletedAt DESC")
    fun observeDeletedItems(): Flow<List<DeletedItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeletedItems(items: List<DeletedItemEntity>)

    @Query("DELETE FROM deleted_items WHERE originalRecordId IN (:originalIds)")
    suspend fun removeDeletedMarkers(originalIds: List<String>)

    @Query("SELECT * FROM saved_searches ORDER BY createdAt DESC")
    fun observeSavedSearches(): Flow<List<SavedSearchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedSearch(search: SavedSearchEntity)

    @Query("DELETE FROM saved_searches WHERE id = :id")
    suspend fun deleteSavedSearch(id: String)

    @Query("SELECT * FROM user_preferences WHERE id = 1")
    fun observePreferences(): Flow<UserPreferencesEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPreferences(prefs: UserPreferencesEntity)
}
