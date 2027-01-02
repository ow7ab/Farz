package com.farz.smartorganizer.di

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.farz.smartorganizer.data.local.FarzDatabase
import com.farz.smartorganizer.data.local.dao.GalleryDao
import com.farz.smartorganizer.data.local.dao.MaintenanceDao
import com.farz.smartorganizer.data.local.dao.TemplateDao
import com.farz.smartorganizer.data.local.dao.TransactionDao
import com.farz.smartorganizer.engine.DefaultBankProfiles
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): FarzDatabase {
        return Room.databaseBuilder(
            context,
            FarzDatabase::class.java,
            FarzDatabase.DATABASE_NAME
        )
            .addMigrations(FarzDatabase.MIGRATION_1_2, FarzDatabase.MIGRATION_2_3)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    seedBankProfiles(db)
                }

                override fun onOpen(db: SupportSQLiteDatabase) {
                    super.onOpen(db)
                    seedBankProfiles(db)
                }
            })
            .build()
    }

    private fun seedBankProfiles(db: SupportSQLiteDatabase) {
        DefaultBankProfiles.profiles.forEach { profile ->
            val values = ContentValues().apply {
                put("id", profile.id)
                put("bankKey", profile.bankKey)
                put("displayName", profile.displayName)
                put("displayNameAr", profile.displayNameAr)
                put("keywordsCsv", profile.keywordsCsv)
                put("incomingKeywordsCsv", profile.incomingKeywordsCsv)
                put("outgoingKeywordsCsv", profile.outgoingKeywordsCsv)
                put("defaultCurrency", profile.defaultCurrency)
                put("enabled", if (profile.enabled) 1 else 0)
            }
            val inserted = db.insert("bank_profiles", SQLiteDatabase.CONFLICT_IGNORE, values)
            if (inserted == -1L) {
                // Existing user installation: append any new default keywords without changing `enabled`
                db.query(
                    "SELECT keywordsCsv FROM bank_profiles WHERE id = ?",
                    arrayOf(profile.id)
                ).use { cursor ->
                    if (cursor.moveToFirst()) {
                        val existingCsv = cursor.getString(0).orEmpty()
                        val existingTokens = existingCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
                        val existingLower = existingTokens.map { it.lowercase() }.toMutableSet()
                        var changed = false
                        profile.keywordsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { kw ->
                            if (existingLower.add(kw.lowercase())) {
                                existingTokens.add(kw)
                                changed = true
                            }
                        }
                        if (changed) {
                            val update = ContentValues().apply {
                                put("displayName", profile.displayName)
                                put("displayNameAr", profile.displayNameAr)
                                put("keywordsCsv", existingTokens.joinToString(","))
                            }
                            db.update("bank_profiles", SQLiteDatabase.CONFLICT_NONE, update, "id = ?", arrayOf(profile.id))
                        }
                    }
                }
            }
        }
    }

    @Provides
    fun provideTemplateDao(db: FarzDatabase): TemplateDao = db.templateDao()

    @Provides
    fun provideGalleryDao(db: FarzDatabase): GalleryDao = db.galleryDao()

    @Provides
    fun provideTransactionDao(db: FarzDatabase): TransactionDao = db.transactionDao()

    @Provides
    fun provideMaintenanceDao(db: FarzDatabase): MaintenanceDao = db.maintenanceDao()
}
