package com.example.cardrotator.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cardrotator.data.CardEntity
import com.example.cardrotator.scan.BarcodeTools
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private sealed interface Face {
    data object Loading : Face
    data object Failed : Face
    data class Ready(val bitmap: Bitmap, val generated: Boolean) : Face
}

/** Pushes light greys to pure white while leaving black untouched. */
private val BoostFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            1.2f, 0f, 0f, 0f, 0f,
            0f, 1.2f, 0f, 0f, 0f,
            0f, 0f, 1.2f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
    )
)

/** White panel with the barcode (screenshot or regenerated) and the number underneath. */
@Composable
fun CardFace(card: CardEntity, regenerate: Boolean, modifier: Modifier = Modifier) {
    val face by produceState<Face>(Face.Loading, card.imagePath, card.number, card.format, regenerate) {
        value = withContext(Dispatchers.Default) {
            val generated = if (regenerate) BarcodeTools.generate(card.number, card.format) else null
            when {
                generated != null -> Face.Ready(generated, true)
                else -> BarcodeTools.loadForDisplay(card.imagePath)?.let { Face.Ready(it, false) } ?: Face.Failed
            }
        }
    }

    Column(
        modifier
            .background(Color.White, RoundedCornerShape(12.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (val f = face) {
            Face.Loading -> Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color.Black)
            }
            Face.Failed -> Text("Image missing — use “Regenerated barcode” in Cards", color = Color.Black, fontSize = 18.sp)
            is Face.Ready -> Image(
                bitmap = f.bitmap.asImageBitmap(),
                contentDescription = "Barcode for ${card.nickname}",
                modifier = Modifier.fillMaxWidth(),
                contentScale = ContentScale.FillWidth,
                colorFilter = if (f.generated) null else BoostFilter,
                filterQuality = if (f.generated) FilterQuality.None else FilterQuality.Medium,
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            card.number,
            color = Color.Black,
            fontSize = 36.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun BigButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = modifier.fillMaxWidth().height(88.dp), shape = RoundedCornerShape(16.dp)) {
        Text(text, fontSize = 28.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun TextInputDialog(
    title: String,
    initial: String,
    label: String,
    digitsOnly: Boolean = false,
    error: String? = null,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = if (digitsOnly) it.filter(Char::isDigit) else it },
                    label = { Text(label) },
                    singleLine = true,
                    isError = error != null,
                    keyboardOptions = KeyboardOptions(keyboardType = if (digitsOnly) KeyboardType.Number else KeyboardType.Text),
                )
                if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(text.trim()) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
