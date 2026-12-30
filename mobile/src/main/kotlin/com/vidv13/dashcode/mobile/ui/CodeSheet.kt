@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.vidv13.dashcode.mobile.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private val FieldShape = RoundedCornerShape(14.dp)

@Composable
fun CodeSheet(draft: Draft, viewModel: QrCodeViewModel) {
    // Kept here because the buttons come and go with the keyboard, which would lose the picked image
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(viewModel::readImage)
    }
    // A stray swipe or tap outside must not throw away what was entered. Must stay the same instance,
    // or the sheet state starts over.
    val mayChangeTo = remember(viewModel) {
        { value: SheetValue -> value != SheetValue.Hidden || viewModel.draft.value?.changed != true }
    }

    ModalBottomSheet(
        onDismissRequest = viewModel::discardDraft,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = mayChangeTo),
        containerColor = MaterialTheme.colorScheme.background
    ) {
        // With the keyboard open there is only room for the preview and the fields
        val typing = WindowInsets.isImeVisible
        Column(Modifier.imePadding().padding(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
            SheetTitle(
                text = if (draft.editing == null) "Add QR code" else "Edit QR code",
                onCancel = viewModel::discardDraft
            )
            Column(
                modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CodePreview(draft.savedContent, draft.icon, size = if (typing) 104.dp else 184.dp)
                if (draft.icon != null) IconRow(onRemove = viewModel::removeDraftIcon)
                if (draft.editing == null && !typing) {
                    ReadButtons(
                        enabled = !draft.busy,
                        onScan = viewModel::scanWithCamera,
                        onChooseImage = { imagePicker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }
                    )
                }
                DraftFields(draft, viewModel)
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = viewModel::saveDraft,
                enabled = draft.canSave,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            ) {
                Text(
                    if (draft.editing == null) "Add" else "Save",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@Composable
private fun SheetTitle(text: String, onCancel: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onCancel) {
            Icon(Icons.Default.Close, contentDescription = "Cancel")
        }
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun IconRow(onRemove: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "Icon shown in the code",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onRemove) { Text("Remove icon") }
    }
}

@Composable
private fun ReadButtons(enabled: Boolean, onScan: () -> Unit, onChooseImage: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ReadButton(
            text = "Scan with camera",
            icon = Icons.Default.QrCodeScanner,
            enabled = enabled,
            onClick = onScan,
            modifier = Modifier.weight(1f)
        )
        ReadButton(
            text = "Choose an image",
            icon = Icons.Default.Image,
            enabled = enabled,
            onClick = onChooseImage,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ReadButton(
    text: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
        modifier = modifier
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(6.dp))
            Text(text, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun DraftFields(draft: Draft, viewModel: QrCodeViewModel) {
    val problem = if (draft.tooLong) "Too long for a QR code" else draft.error
    OutlinedTextField(
        value = draft.name,
        onValueChange = viewModel::setDraftName,
        label = { Text("Name (e.g. Gym card)") },
        singleLine = true,
        shape = FieldShape,
        modifier = Modifier.fillMaxWidth()
    )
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
        shape = FieldShape,
        modifier = Modifier.fillMaxWidth()
    )
}
