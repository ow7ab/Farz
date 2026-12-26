package com.farz.smartorganizer.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.farz.smartorganizer.data.local.FarzDatabase
import com.farz.smartorganizer.data.local.dao.BankingDao
import com.farz.smartorganizer.data.local.dao.ImageLibraryDao
import com.farz.smartorganizer.data.local.dao.MaintenanceDao
import com.farz.smartorganizer.data.local.dao.RecognitionDao
import com.farz.smartorganizer.data.local.entity.BankApplicationEntity
import com.farz.smartorganizer.engine.DefaultBankCatalog
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): FarzDatabase {
        lateinit var instance: FarzDatabase
        instance = Room.databaseBuilder(
            context,
            FarzDatabase::class.java,
            FarzDatabase.DATABASE_NAME
        )
            .addMigrations(FarzDatabase.MIGRATION_1_2)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                        instance.bankingDao().insertBankApps(DefaultBankCatalog.defaultApps)
                    }
                }
            })
            .build()
        return instance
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
