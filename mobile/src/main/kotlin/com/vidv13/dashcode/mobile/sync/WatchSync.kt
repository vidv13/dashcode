package com.vidv13.dashcode.mobile.sync

import android.content.Context
import android.util.Log
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.vidv13.dashcode.shared.CodeEntry
import com.vidv13.dashcode.shared.SyncContract
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

enum class SyncResult { Sent, NoWatchConnected, WatchAppMissing, Failed }

interface WatchSync {
    suspend fun send(codes: List<CodeEntry>): SyncResult
}

class DataLayerWatchSync @Inject constructor(@ApplicationContext private val context: Context) : WatchSync {

    override suspend fun send(codes: List<CodeEntry>): SyncResult = try {
        val request = PutDataMapRequest.create(SyncContract.DATA_PATH).apply {
            dataMap.putString(SyncContract.KEY_CODES, SyncContract.encodeForWatch(codes))
            dataMap.putLong(SyncContract.KEY_TIMESTAMP, System.currentTimeMillis())
        }.asPutDataRequest().setUrgent()
        Wearable.getDataClient(context).putDataItem(request).await()

        val nodes = Wearable.getNodeClient(context).connectedNodes.await()
        val withApp = Wearable.getCapabilityClient(context)
            .getCapability(SyncContract.WATCH_CAPABILITY, CapabilityClient.FILTER_REACHABLE)
            .await()
            .nodes
        when {
            nodes.isEmpty() -> SyncResult.NoWatchConnected
            withApp.isEmpty() -> SyncResult.WatchAppMissing
            else -> SyncResult.Sent
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("WatchSync", "Sync to watch failed", e)
        SyncResult.Failed
    }
}
