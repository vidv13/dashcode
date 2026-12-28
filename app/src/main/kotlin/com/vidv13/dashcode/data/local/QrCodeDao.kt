package com.vidv13.dashcode.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface QrCodeDao {
    @Query("SELECT * FROM qr_codes ORDER BY sortOrder ASC, id ASC")
    fun getAll(): Flow<List<QrCode>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(codes: List<QrCode>)

    @Query("DELETE FROM qr_codes")
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceAll(codes: List<QrCode>) {
        deleteAll()
        insertAll(codes)
    }
}
