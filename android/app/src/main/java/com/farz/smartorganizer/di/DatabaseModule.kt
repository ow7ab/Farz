package com.farz.smartorganizer.di

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.farz.smartorganizer.data.local.FarzDatabase
import com.farz.smartorganizer.data.local.dao.BankingDao
import com.farz.smartorganizer.data.local.dao.ImageLibraryDao
import com.farz.smartorganizer.data.local.dao.MaintenanceDao
import com.farz.smartorganizer.data.local.dao.RecognitionDao
import com.farz.smartorganizer.engine.DefaultBankCatalog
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
            .addMigrations(FarzDatabase.MIGRATION_1_2)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    DefaultBankCatalog.defaultApps.forEach { app ->
                        val values = ContentValues().apply {
                            put("id", app.id)
                            put("packageName", app.packageName)
                            put("displayName", app.displayName)
                            put("displayNameAr", app.displayNameAr)
                            put("keywordsCsv", app.keywordsCsv)
                            put("customRegex", app.customRegex)
                            put("enabled", if (app.enabled) 1 else 0)
                            put("createdAt", app.createdAt)
                        }
                        db.insert("bank_applications", SQLiteDatabase.CONFLICT_IGNORE, values)
                    }
                }
            })
            .build()
    }

    @Provides
    fun provideRecognitionDao(db: FarzDatabase): RecognitionDao = db.recognitionDao()

    @Provides
    fun provideImageLibraryDao(db: FarzDatabase): ImageLibraryDao = db.imageLibraryDao()

    @Provides
    fun provideBankingDao(db: FarzDatabase): BankingDao = db.bankingDao()

    @Provides
    fun provideMaintenanceDao(db: FarzDatabase): MaintenanceDao = db.maintenanceDao()
}
