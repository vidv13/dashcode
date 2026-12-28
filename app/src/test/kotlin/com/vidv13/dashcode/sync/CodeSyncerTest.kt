package com.vidv13.dashcode.sync

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataItem
import com.google.android.gms.wearable.DataItemBuffer
import com.google.android.gms.wearable.DataMap
import com.vidv13.dashcode.data.QrCodeRepository
import com.vidv13.dashcode.data.local.QrCode
import com.vidv13.dashcode.shared.CodeEntry
import com.vidv13.dashcode.shared.SyncContract
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CodeSyncerTest {

    private val repository: QrCodeRepository = mockk(relaxed = true)
    private val dataClient: DataClient = mockk()
    private val syncer = CodeSyncer(ApplicationProvider.getApplicationContext(), dataClient, repository)

    @Test
    fun `payload written by the phone is stored`() = runBlocking {
        syncer.apply(payload(SyncContract.encode(listOf(CodeEntry("Gym", "gym-1", 0)))))
        coVerify { repository.replaceAll(listOf(QrCode(name = "Gym", content = "gym-1", sortOrder = 0))) }
    }

    @Test
    fun `malformed payload keeps the existing codes`() = runBlocking {
        syncer.apply(payload("not json"))
        syncer.apply(DataMap())
        coVerify(exactly = 0) { repository.replaceAll(any()) }
    }

    @Test
    fun `failure to reach the phone does not crash the app`() = runBlocking {
        every { dataClient.getDataItems(any()) } throws IllegalStateException("no play services")
        syncer.pullLatest()
        coVerify(exactly = 0) { repository.replaceAll(any()) }
    }

    @Test
    fun `codes sent before the watch app was installed are fetched on launch`() = runBlocking {
        phoneHolds(payload(encoded("Old"), timestamp = 1), payload(encoded("New"), timestamp = 2))
        syncer.pullLatest()
        coVerify(exactly = 1) { repository.replaceAll(any()) }
        coVerify { repository.replaceAll(listOf(QrCode(name = "New", content = "x"))) }
    }

    @Test
    fun `a slow lookup does not overwrite a newer update`() = runBlocking {
        phoneHolds(payload(encoded("Old"), timestamp = 1))
        syncer.apply(payload(encoded("New"), timestamp = 2))
        syncer.pullLatest()
        coVerify(exactly = 0) { repository.replaceAll(listOf(QrCode(name = "Old", content = "x"))) }
    }

    private fun phoneHolds(vararg payloads: DataMap) {
        val items = payloads.map { payload ->
            mockk<DataItem> {
                every { uri } returns Uri.parse("wear://phone${SyncContract.DATA_PATH}")
                every { data } returns payload.toByteArray()
                every { assets } returns emptyMap()
            }.also { every { it.freeze() } returns it }
        }
        val buffer = mockk<DataItemBuffer>(relaxed = true) {
            every { iterator() } answers { items.toMutableList().iterator() }
        }
        every { dataClient.getDataItems(any()) } returns Tasks.forResult(buffer)
    }

    private fun encoded(name: String) = SyncContract.encode(listOf(CodeEntry(name, "x")))

    private fun payload(json: String, timestamp: Long = 0) = DataMap().apply {
        putString(SyncContract.KEY_CODES, json)
        putLong(SyncContract.KEY_TIMESTAMP, timestamp)
    }
}
