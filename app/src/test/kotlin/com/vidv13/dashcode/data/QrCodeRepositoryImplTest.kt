package com.vidv13.dashcode.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.vidv13.dashcode.data.local.QrCode
import com.vidv13.dashcode.data.local.QrCodeDatabase
import com.vidv13.dashcode.di.DatabaseModule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class QrCodeRepositoryImplTest {

    private val db = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext(),
        QrCodeDatabase::class.java
    ).build()
    private val repo = QrCodeRepositoryImpl(db.qrCodeDao())

    @After
    fun tearDown() = db.close()

    @Test
    fun `codes come back in the order chosen on the phone`() = runBlocking {
        repo.replaceAll(listOf(code("B", 1), code("A", 0)))
        assertEquals(listOf("A", "B"), repo.getAll().first().map { it.name })
    }

    @Test
    fun `replaceAll drops codes that were deleted on the phone`() = runBlocking {
        repo.replaceAll(listOf(code("Old", 0), code("Kept", 1)))
        repo.replaceAll(listOf(code("Kept", 0)))
        assertEquals(listOf("Kept"), repo.getAll().first().map { it.name })
    }

    @Test
    fun `codes saved before icons existed survive the app update`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = context.getDatabasePath("dashcode.db").apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use {
            it.execSQL(
                "CREATE TABLE qr_codes (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, " +
                    "content TEXT NOT NULL, sortOrder INTEGER NOT NULL)"
            )
            it.execSQL("INSERT INTO qr_codes (name, content, sortOrder) VALUES ('Gym', 'gym-1', 0)")
            it.version = 2
        }
        val updated = DatabaseModule.provideDatabase(context)
        assertEquals(listOf(QrCode(1, "Gym", "gym-1", 0, null)), updated.qrCodeDao().getAll().first())
        updated.close()
    }

    private fun code(name: String, order: Int) = QrCode(name = name, content = "$name-content", sortOrder = order)
}
