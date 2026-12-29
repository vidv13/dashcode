@file:OptIn(ExperimentalMaterial3Api::class)

package com.vidv13.dashcode.mobile.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.asImageBitmap
import java.util.Base64
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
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
    val codes by viewModel.codes.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    var codeToDelete by remember { mutableStateOf<CodeEntry?>(null) }
    val listState = rememberLazyListState()
    var draggedIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val snackbarHostState = remember { SnackbarHostState() }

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
                itemsIndexed(codes) { index, code ->
                    val isDragged = draggedIndex == index
                    CodeItem(
                        code = code,
                        modifier = Modifier
                            .zIndex(if (isDragged) 1f else 0f)
                            .offset { IntOffset(0, if (isDragged) dragOffsetY.roundToInt() else 0) },
                        onDragStarted = {
                            draggedIndex = index
                            dragOffsetY = 0f
                        },
                        onDrag = { delta -> dragOffsetY += delta },
                        onDragEnded = {
                            val from = draggedIndex
                            if (from != null && codes.isNotEmpty()) {
                                val visibleItems = listState.layoutInfo.visibleItemsInfo
                                val itemHeight = visibleItems.find { it.index == from }?.size?.toFloat()
                                    ?: visibleItems.map { it.size }.average().toFloat().takeIf { it > 0.0 }
                                    ?: 160f
                                val to = (from + (dragOffsetY / itemHeight).roundToInt())
                                    .coerceIn(0, codes.lastIndex)
                                if (from != to) viewModel.reorderCodes(from, to)
                            }
                            draggedIndex = null
                            dragOffsetY = 0f
                        },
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
    onLongClick: () -> Unit
) {
    val codeType = detectCodeType(code.content)
    val currentOnDragStarted by rememberUpdatedState(onDragStarted)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnded by rememberUpdatedState(onDragEnded)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(onLongClick = onLongClick, onClick = {})
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Icon(
            imageVector = Icons.Default.DragHandle,
            contentDescription = "Drag to reorder",
            modifier = Modifier
                .padding(end = 8.dp)
                .pointerInput(Unit) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { currentOnDragStarted() },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            currentOnDrag(dragAmount.y)
                        },
                        onDragEnd = { currentOnDragEnded() },
                        onDragCancel = { currentOnDragEnded() }
                    )
                }
        )
        Column(modifier = Modifier.weight(1f)) {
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
        title = { Text("Add QR code") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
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
                    isError = problem != null,
                    supportingText = { Text(problem ?: "Filled in when you scan, or type your own") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                draft.icon?.let { DraftIcon(it, onRemove = viewModel::removeDraftIcon) }
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::saveDraft, enabled = draft.canSave) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = viewModel::discardDraft) { Text("Cancel") }
        }
    )
}

@Composable
private fun DraftIcon(icon: String, onRemove: () -> Unit) {
    val image = remember(icon) {
        val bytes = Base64.getDecoder().decode(icon)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    } ?: return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(bitmap = image, contentDescription = "Icon from the image", modifier = Modifier.size(40.dp))
        Spacer(Modifier.width(12.dp))
        Text("Shown in the code", modifier = Modifier.weight(1f))
        TextButton(onClick = onRemove) { Text("Remove") }
    }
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
