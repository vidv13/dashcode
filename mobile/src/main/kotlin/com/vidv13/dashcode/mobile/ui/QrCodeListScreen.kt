@file:OptIn(ExperimentalMaterial3Api::class)

package com.vidv13.dashcode.mobile.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.asImageBitmap
import java.util.Base64
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vidv13.dashcode.shared.CodeEntry
import com.vidv13.dashcode.shared.detectCodeType
import kotlin.math.roundToInt

@Composable
fun QrCodeListScreen(modifier: Modifier = Modifier, viewModel: QrCodeViewModel = hiltViewModel()) {
    val savedCodes by viewModel.codes.collectAsStateWithLifecycle()
    // Shows a new order straight away instead of jumping back until it is saved
    var codes by remember(savedCodes) { mutableStateOf(savedCodes) }
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    var codeToDelete by remember { mutableStateOf<CodeEntry?>(null) }
    val listState = rememberLazyListState()
    var draggedIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var rowHeight by remember { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }

    fun dropIndex(): Int? = draggedIndex?.let { from ->
        if (rowHeight == 0) from else (from + (dragOffsetY / rowHeight).roundToInt()).coerceIn(0, codes.lastIndex)
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("DashCode") },
                actions = {
                    IconButton(onClick = viewModel::syncNow) {
                        Icon(Icons.Default.Sync, contentDescription = "Sync to watch")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(onClick = viewModel::startDraft) {
                Icon(Icons.Default.Add, contentDescription = "Add QR code")
            }
        }
    ) { padding ->
        if (codes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("Tap + to add your first QR code")
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                val from = draggedIndex
                val target = dropIndex()
                itemsIndexed(codes) { index, code ->
                    val offsetY = when {
                        from == null || target == null -> 0
                        index == from -> dragOffsetY.roundToInt()
                        index in (from + 1)..target -> -rowHeight
                        index in target until from -> rowHeight
                        else -> 0
                    }
                    CodeItem(
                        code = code,
                        modifier = Modifier
                            .zIndex(if (index == from) 1f else 0f)
                            .offset { IntOffset(0, offsetY) },
                        onDragStarted = {
                            dragOffsetY = 0f
                            // Measured once here: reading layoutInfo while composing the list would never settle
                            rowHeight = listState.layoutInfo.visibleItemsInfo.find { it.index == index }?.size ?: 0
                            draggedIndex = index
                        },
                        onDrag = { delta -> dragOffsetY += delta },
                        onDragEnded = {
                            val to = dropIndex()
                            if (to != null && to != index) {
                                codes = codes.toMutableList().apply { add(to, removeAt(index)) }
                                viewModel.reorderCodes(index, to)
                            }
                            draggedIndex = null
                            dragOffsetY = 0f
                        },
                        onClick = { viewModel.startEditing(code) },
                        onLongClick = { codeToDelete = code }
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    draft?.let { AddCodeDialog(it, viewModel) }

    codeToDelete?.let { code ->
        DeleteConfirmDialog(
            name = code.name,
            onDismiss = { codeToDelete = null },
            onConfirm = {
                viewModel.deleteCode(code)
                codeToDelete = null
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CodeItem(
    code: CodeEntry,
    modifier: Modifier = Modifier,
    onDragStarted: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnded: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val codeType = detectCodeType(code.content)
    val currentOnDragStarted by rememberUpdatedState(onDragStarted)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnded by rememberUpdatedState(onDragEnded)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .combinedClickable(
                onClickLabel = "Edit",
                onLongClickLabel = "Delete",
                onLongClick = onLongClick,
                onClick = onClick
            )
            .padding(end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Icon(
            imageVector = Icons.Default.DragHandle,
            contentDescription = "Drag to reorder",
            modifier = Modifier
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        // Claims the touch at once, or holding still would open the row's delete dialog
                        down.consume()
                        currentOnDragStarted()
                        verticalDrag(down.id) {
                            currentOnDrag(it.positionChange().y)
                            it.consume()
                        }
                        currentOnDragEnded()
                    }
                }
                .padding(12.dp)
        )
        code.icon?.let { CodeIcon(it, contentDescription = "Icon of ${code.name}") }
        Column(modifier = Modifier.weight(1f).padding(start = 8.dp, top = 12.dp, bottom = 12.dp)) {
            Text(text = code.name)
            Text(text = code.content, maxLines = 1)
        }
        SuggestionChip(
            onClick = {},
            label = { Text(codeType.label) }
        )
    }
}

@Composable
private fun AddCodeDialog(draft: Draft, viewModel: QrCodeViewModel) {
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(viewModel::readImage)
    }
    val problem = if (draft.tooLong) "Too long for a QR code" else draft.error

    AlertDialog(
        onDismissRequest = viewModel::discardDraft,
        title = { Text(if (draft.editing == null) "Add QR code" else "Edit QR code") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (draft.editing == null) {
                    FilledTonalButton(
                        onClick = viewModel::scanWithCamera,
                        enabled = !draft.busy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Scan with camera")
                    }
                    FilledTonalButton(
                        onClick = { imagePicker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
                        enabled = !draft.busy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Choose an image")
                    }
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = viewModel::setDraftName,
                    label = { Text("Name (e.g. Gym card)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = draft.content,
                    onValueChange = viewModel::setDraftContent,
                    label = { Text("QR content") },
                    enabled = draft.contentEditable,
                    isError = problem != null,
                    supportingText = {
                        Text(
                            when {
                                problem != null -> problem
                                draft.editing == null -> "Filled in when you scan, or type your own"
                                draft.contentEditable -> "Changing this changes the QR code"
                                else -> "Scanned codes keep their original content"
                            }
                        )
                    },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                draft.icon?.let { DraftIcon(it, onRemove = viewModel::removeDraftIcon) }
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::saveDraft, enabled = draft.canSave) {
                Text(if (draft.editing == null) "Add" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = viewModel::discardDraft) { Text("Cancel") }
        }
    )
}

@Composable
private fun DraftIcon(icon: String, onRemove: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CodeIcon(icon, contentDescription = "Icon from the image")
        Spacer(Modifier.width(12.dp))
        Text("Shown in the code", modifier = Modifier.weight(1f))
        TextButton(onClick = onRemove) { Text("Remove") }
    }
}

@Composable
private fun CodeIcon(icon: String, contentDescription: String) {
    val image = remember(icon) {
        val bytes = Base64.getDecoder().decode(icon)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    } ?: return
    Image(bitmap = image, contentDescription = contentDescription, modifier = Modifier.size(40.dp))
}

@Composable
private fun DeleteConfirmDialog(name: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete \"$name\"?") },
        text = { Text("This will remove it from your watch too.") },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Delete") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
