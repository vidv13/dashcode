package com.vidv13.dashcode.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.vidv13.dashcode.data.local.QrCode
import com.vidv13.dashcode.data.local.QrCodeDatabase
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

    private fun code(name: String, order: Int) = QrCode(name = name, content = "$name-content", sortOrder = order)
}
