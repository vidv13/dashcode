package com.vidv13.dashcode.mobile.sync

import android.content.Context
import android.util.Log
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.Node
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.vidv13.dashcode.shared.CodeEntry
import com.vidv13.dashcode.shared.SyncContract
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

enum class SyncResult { Sent, NoWatchConnected, WatchAppMissing, WatchAppOutdated, Failed }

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
        val withApp = nodesWith(SyncContract.WATCH_CAPABILITY)
        val hasIcons = codes.any { it.icon != null }
        when {
            nodes.isEmpty() -> SyncResult.NoWatchConnected
            withApp.isEmpty() -> SyncResult.WatchAppMissing
            hasIcons && !nodesWith(SyncContract.WATCH_ICONS_CAPABILITY).containsAll(withApp) ->
                SyncResult.WatchAppOutdated
            else -> SyncResult.Sent
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("WatchSync", "Sync to watch failed", e)
        SyncResult.Failed
    }

    private suspend fun nodesWith(capability: String): Set<Node> = Wearable.getCapabilityClient(context)
        .getCapability(capability, CapabilityClient.FILTER_REACHABLE)
        .await()
        .nodes
}
