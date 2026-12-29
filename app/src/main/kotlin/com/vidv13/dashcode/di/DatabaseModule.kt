package com.vidv13.dashcode.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.Wearable
import com.vidv13.dashcode.data.QrCodeRepository
import com.vidv13.dashcode.data.QrCodeRepositoryImpl
import com.vidv13.dashcode.data.local.QrCodeDao
import com.vidv13.dashcode.data.local.QrCodeDatabase
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

private val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE qr_codes ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
    }
}

private val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE qr_codes ADD COLUMN icon TEXT")
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DatabaseModule {

    @Binds
    abstract fun bindRepository(impl: QrCodeRepositoryImpl): QrCodeRepository

    companion object {
        @Provides
        @Singleton
        fun provideDatabase(@ApplicationContext context: Context): QrCodeDatabase =
            Room.databaseBuilder(context, QrCodeDatabase::class.java, "dashcode.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()

        @Provides
        fun provideDataClient(@ApplicationContext context: Context): DataClient = Wearable.getDataClient(context)

        @Provides
        fun provideDao(db: QrCodeDatabase): QrCodeDao = db.qrCodeDao()
    }
}
