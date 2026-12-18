package com.example.cardrotator.ui

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cardrotator.scan.BarcodeTools
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Returns a function that opens the Photo Picker (no storage permission needed) and imports the result. */
@Composable
fun rememberImportPicker(vm: CardViewModel): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        if (uris.isNotEmpty()) vm.importImages(uris)
    }
    return remember(launcher) {
        { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    }
}

/** Progress, result summary and per-image confirmation. Shown globally so import works from any screen. */
@Composable
fun ImportDialogs(vm: CardViewModel) {
    val state by vm.importUi.collectAsStateWithLifecycle()
    val notice = state.notice
    when {
        state.busy -> AlertDialog(
            onDismissRequest = {},
            title = { Text("Importing") },
            text = { Text(state.progress) },
            confirmButton = {},
        )
        notice != null -> AlertDialog(
            onDismissRequest = { vm.dismissNotice() },
            title = { Text("Import") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { Text(notice) } },
            confirmButton = { TextButton(onClick = { vm.dismissNotice() }) { Text("OK") } },
        )
        state.review.isNotEmpty() -> ReviewDialog(vm, state.review.first(), state.review.size)
    }
}

@Composable
private fun ReviewDialog(vm: CardViewModel, item: ReviewItem, remaining: Int) {
    var text by remember(item.imagePath) { mutableStateOf(item.barcode ?: item.ocr ?: "") }
    val bitmap by produceState<Bitmap?>(null, item.imagePath) {
        value = withContext(Dispatchers.Default) { BarcodeTools.loadForDisplay(item.imagePath) }
    }
    val why = when {
        item.barcode != null && item.ocr != null -> "The barcode and the printed number disagree."
        item.barcode != null -> "Only the barcode could be read."
        item.ocr != null -> "Only the printed number could be read."
        else -> "Neither the barcode nor the number could be read."
    }
    AlertDialog(
        onDismissRequest = {},
        title = { Text("Confirm card ($remaining left)") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth().background(Color.White).padding(8.dp).heightIn(min = 80.dp, max = 220.dp)) {
                    bitmap?.let {
                        Image(it.asImageBitmap(), contentDescription = "Card image", modifier = Modifier.fillMaxWidth(), contentScale = ContentScale.Fit)
                    }
                }
                Text(why)
                Text("Barcode: ${item.barcode ?: "—"}")
                Text("Printed number (OCR): ${item.ocr ?: "—"}")
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter(Char::isDigit) },
                    label = { Text("Card number") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        },
        confirmButton = { TextButton(onClick = { vm.confirmReview(text) }, enabled = text.isNotEmpty()) { Text("Save card") } },
        dismissButton = { TextButton(onClick = { vm.skipReview() }) { Text("Skip image") } },
    )
}
