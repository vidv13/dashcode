package com.vidv13.dashcode.sync

import android.content.Context
import android.net.Uri
import android.util.Log
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataMap
import com.google.android.gms.wearable.DataMapItem
import com.vidv13.dashcode.data.QrCodeRepository
import com.vidv13.dashcode.data.local.QrCode
import com.vidv13.dashcode.shared.SyncContract
import com.vidv13.dashcode.tile.DashCodeTileService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CodeSyncer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dataClient: DataClient,
    private val repository: QrCodeRepository
) {
    private val mutex = Mutex()
    private var lastApplied = 0L

    suspend fun apply(dataMap: DataMap) = mutex.withLock { store(dataMap) }

    // Codes sent before this app was installed never trigger the listener service, so fetch them explicitly
    suspend fun pullLatest() {
        try {
            val uri = Uri.Builder().scheme("wear").authority("*").path(SyncContract.DATA_PATH).build()
            val items = dataClient.getDataItems(uri).await()
            val latest = try {
                items
                    .map { DataMapItem.fromDataItem(it).dataMap }
                    .maxByOrNull { it.getLong(SyncContract.KEY_TIMESTAMP) }
            } finally {
                items.release()
            }
            // An update may have arrived while the lookup was running; never overwrite it with older codes
            mutex.withLock {
                if (latest != null && latest.getLong(SyncContract.KEY_TIMESTAMP) >= lastApplied) store(latest)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not fetch codes from phone", e)
        }
    }

    private suspend fun store(dataMap: DataMap) {
        val payload = dataMap.getString(SyncContract.KEY_CODES) ?: return
        val codes = try {
            SyncContract.decode(payload)
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "Ignoring malformed codes payload", e)
            return
        }
        repository.replaceAll(
            codes.map { QrCode(name = it.name, content = it.content, sortOrder = it.sortOrder, icon = it.icon) }
        )
        lastApplied = dataMap.getLong(SyncContract.KEY_TIMESTAMP)
        DashCodeTileService.requestUpdate(context)
    }

    private companion object {
        const val TAG = "CodeSyncer"
    }
}
