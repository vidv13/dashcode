package com.vidv13.dashcode.mobile.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vidv13.dashcode.mobile.data.PhoneQrCodeStore
import com.vidv13.dashcode.mobile.scan.QrResult
import com.vidv13.dashcode.mobile.scan.QrSource
import com.vidv13.dashcode.mobile.sync.SyncResult
import com.vidv13.dashcode.mobile.sync.WatchSync
import com.vidv13.dashcode.shared.CodeEntry
import com.vidv13.dashcode.shared.QrEncoder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

data class Draft(
    val name: String = "",
    val content: String = "",
    val scanned: Boolean = false,
    val icon: String? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val editing: CodeEntry? = null
) {
    val contentEditable = editing?.contentEditable ?: true
    val tooLong = content.isNotBlank() && QrEncoder.encode(content) == null

    // Scanned content is kept exactly as is, so the watch shows the same data as the original code
    val savedContent = if (scanned) content else content.trim()
    val changed = if (editing == null) {
        name.isNotBlank() || content.isNotBlank()
    } else {
        name != editing.name || content != editing.content || icon != editing.icon
    }
    val canSave = name.isNotBlank() && content.isNotBlank() && !tooLong && !busy
}

@HiltViewModel
class QrCodeViewModel @Inject constructor(
    private val store: PhoneQrCodeStore,
    private val watchSync: WatchSync,
    private val qrSource: QrSource
) : ViewModel() {

    /** Null until the saved codes are read, so the empty screen does not flash on launch. */
    val codes: StateFlow<List<CodeEntry>?> = store.codes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val messageChannel = Channel<String>(Channel.CONFLATED)
    val messages: Flow<String> = messageChannel.receiveAsFlow()

    // Keeps syncs in the same order as edits, so an older list never lands last
    private val mutex = Mutex()

    // Lives here rather than in the dialog so it survives the trip to the camera or photo picker
    private val _draft = MutableStateFlow<Draft?>(null)
    val draft: StateFlow<Draft?> = _draft

    fun startDraft() {
        _draft.value = Draft()
    }

    fun startEditing(code: CodeEntry) {
        _draft.value = Draft(
            name = code.name,
            content = code.content,
            scanned = !code.contentEditable,
            icon = code.icon,
            editing = code
        )
    }

    fun discardDraft() {
        _draft.value = null
    }

    fun setDraftName(name: String) = _draft.update { it?.copy(name = name) }

    fun setDraftContent(content: String) = _draft.update {
        it?.copy(content = content, scanned = false, icon = null, error = null)
    }

    fun removeDraftIcon() = _draft.update { it?.copy(icon = null) }

    fun scanWithCamera() = fillDraft { qrSource.fromCamera() }

    fun readImage(uri: Uri) = fillDraft { qrSource.fromImage(uri) }

    fun saveDraft() {
        val draft = _draft.value?.takeIf { it.canSave } ?: return
        _draft.value = null
        val saved = CodeEntry(
            name = draft.name.trim(),
            content = draft.savedContent,
            icon = draft.icon,
            scanned = draft.scanned
        )
        if (draft.editing == null) {
            edit { it + saved }
        } else {
            edit { codes -> codes.map { if (it == draft.editing) saved else it } }
        }
    }

    private fun fillDraft(read: suspend () -> QrResult) {
        viewModelScope.launch {
            _draft.update { it?.copy(busy = true, error = null) }
            val result = read()
            _draft.update {
                when (result) {
                    is QrResult.Found -> it?.copy(
                        content = result.content,
                        scanned = true,
                        icon = result.icon,
                        busy = false
                    )
                    is QrResult.Failed -> it?.copy(error = result.message, busy = false)
                    QrResult.Cancelled -> it?.copy(busy = false)
                }
            }
        }
    }

    fun addCode(name: String, content: String) = edit {
        it + CodeEntry(name = name.trim(), content = content)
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
        SyncResult.WatchAppOutdated -> "Sent. Update DashCode on your watch to see icons."
        SyncResult.Failed -> "Couldn't reach the watch service on this phone"
    }
}
