package com.vidv13.dashcode.mobile.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vidv13.dashcode.mobile.data.PhoneQrCodeStore
import com.vidv13.dashcode.mobile.sync.SyncResult
import com.vidv13.dashcode.mobile.sync.WatchSync
import com.vidv13.dashcode.shared.CodeEntry
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

@HiltViewModel
class QrCodeViewModel @Inject constructor(private val store: PhoneQrCodeStore, private val watchSync: WatchSync) :
    ViewModel() {

    val codes: StateFlow<List<CodeEntry>> = store.codes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val messageChannel = Channel<String>(Channel.CONFLATED)
    val messages: Flow<String> = messageChannel.receiveAsFlow()

    // Keeps syncs in the same order as edits, so an older list never lands last
    private val mutex = Mutex()

    fun addCode(name: String, content: String) = edit {
        it + CodeEntry(name = name.trim(), content = content.trim())
    }

    fun deleteCode(code: CodeEntry) = edit { it - code }

    fun reorderCodes(from: Int, to: Int) = edit { codes ->
        if (from !in codes.indices || to !in codes.indices) {
            codes
        } else {
            codes.toMutableList().apply { add(to, removeAt(from)) }
        }
    }

    fun syncNow() = edit { it }

    private fun edit(transform: (List<CodeEntry>) -> List<CodeEntry>) {
        viewModelScope.launch {
            val result = mutex.withLock { watchSync.send(store.update(transform)) }
            messageChannel.trySend(result.message())
        }
    }

    private fun SyncResult.message() = when (this) {
        SyncResult.Sent -> "Sent to watch"
        SyncResult.NoWatchConnected -> "No watch connected. Codes will sync when it reconnects."
        SyncResult.WatchAppMissing -> "DashCode isn't installed on your watch yet"
        SyncResult.Failed -> "Couldn't reach the watch service on this phone"
    }
}
