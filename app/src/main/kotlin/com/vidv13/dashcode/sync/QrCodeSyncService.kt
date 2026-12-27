package com.vidv13.dashcode.sync

import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.WearableListenerService
import com.vidv13.dashcode.shared.SyncContract
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.runBlocking
import javax.inject.Inject

@AndroidEntryPoint
class QrCodeSyncService : WearableListenerService() {

    @Inject lateinit var syncer: CodeSyncer

    // Runs on a background thread. The service can be destroyed as soon as this returns, so finish the write first.
    override fun onDataChanged(events: DataEventBuffer) {
        events
            .filter { it.type == DataEvent.TYPE_CHANGED && it.dataItem.uri.path == SyncContract.DATA_PATH }
            .forEach { event ->
                val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                runBlocking { syncer.apply(dataMap) }
            }
    }
}
