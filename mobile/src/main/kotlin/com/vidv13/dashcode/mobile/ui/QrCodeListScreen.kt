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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.util.Base64
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vidv13.dashcode.shared.CodeEntry
import com.vidv13.dashcode.shared.CodeType
import com.vidv13.dashcode.shared.describeContent
import com.vidv13.dashcode.shared.detectCodeType
import kotlin.math.roundToInt

private val CardShape = RoundedCornerShape(20.dp)
private val IconShape = RoundedCornerShape(14.dp)
private val IconSize = 48.dp

@Composable
fun QrCodeListScreen(modifier: Modifier = Modifier, viewModel: QrCodeViewModel = hiltViewModel()) {
    val savedCodes by viewModel.codes.collectAsStateWithLifecycle()
    // Shows a new order straight away instead of jumping back until it is saved
    var codes by remember(savedCodes) { mutableStateOf(savedCodes.orEmpty()) }
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    var codeToDelete by remember { mutableStateOf<CodeEntry?>(null) }
    val listState = rememberLazyListState()
    var draggedIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var rowHeight by remember { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    fun dropIndex(): Int? = draggedIndex?.let { from ->
        if (rowHeight == 0) from else (from + (dragOffsetY / rowHeight).roundToInt()).coerceIn(0, codes.lastIndex)
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = { LandscapeHeader(scrollBehavior, onSync = viewModel::syncNow) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (codes.isNotEmpty()) {
                FloatingActionButton(
                    onClick = viewModel::startDraft,
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add QR code")
                }
            }
        }
    ) { padding ->
        if (codes.isEmpty()) {
            if (savedCodes != null) {
                EmptyCodes(onAdd = viewModel::startDraft, modifier = Modifier.padding(padding))
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                // Leaves room to scroll the last card clear of the add button
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp)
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
                        dragged = index == from,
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
    dragged: Boolean,
    modifier: Modifier = Modifier,
    onDragStarted: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnded: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val icon = rememberIcon(code.icon)
    val currentOnDragStarted by rememberUpdatedState(onDragStarted)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnded by rememberUpdatedState(onDragEnded)

    Row(
        modifier = modifier
            .fillMaxWidth()
            // Inside the row, so that the measured row height covers the gap between cards
            .padding(vertical = 5.dp)
            .shadow(if (dragged) 8.dp else 0.dp, CardShape)
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .combinedClickable(
                onClickLabel = "Edit",
                onLongClickLabel = "Delete",
                onLongClick = onLongClick,
                onClick = onClick
            )
            .padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon == null) {
            TypeSymbol(detectCodeType(code.content))
        } else {
            CodeIcon(icon, contentDescription = "Icon of ${code.name}")
        }
        Column(modifier = Modifier.weight(1f).padding(start = 14.dp, top = 14.dp, bottom = 14.dp)) {
            Text(
                text = code.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = describeContent(code.content),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Default.DragHandle,
            contentDescription = "Drag to reorder",
            tint = MaterialTheme.colorScheme.outline,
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
                .padding(horizontal = 12.dp, vertical = 16.dp)
        )
    }
}

@Composable
private fun TypeSymbol(type: CodeType) {
    val symbol = when (type) {
        CodeType.Url -> Icons.Default.Link
        CodeType.Wifi -> Icons.Default.Wifi
        CodeType.Text -> Icons.AutoMirrored.Filled.Notes
    }
    Box(
        modifier = Modifier
            .size(IconSize)
            .clip(IconShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Icon(symbol, contentDescription = type.label, tint = MaterialTheme.colorScheme.onPrimaryContainer)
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
        rememberIcon(icon)?.let { CodeIcon(it, contentDescription = "Icon from the image") }
        Spacer(Modifier.width(12.dp))
        Text("Shown in the code", modifier = Modifier.weight(1f))
        TextButton(onClick = onRemove) { Text("Remove") }
    }
}

@Composable
private fun rememberIcon(icon: String?): ImageBitmap? = remember(icon) {
    icon?.let {
        val bytes = Base64.getDecoder().decode(it)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }
}

@Composable
private fun CodeIcon(image: ImageBitmap, contentDescription: String) {
    Image(
        bitmap = image,
        contentDescription = contentDescription,
        // Icons can be see-through, and are cut out of codes that are usually on white
        modifier = Modifier.size(IconSize).clip(IconShape).background(Color.White)
    )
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
