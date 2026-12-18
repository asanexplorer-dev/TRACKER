package com.example.cardrotator.scan

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.math.max

data class Analysis(
    val barcodeDigits: String?,
    val barcodeFormat: String?,
    val ocrDigits: String?,
)

class CardImporter(private val context: Context) {
    private val barcodeScanner = BarcodeScanning.getClient()
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    /** Copies the picked image into app-private storage so it survives gallery deletion. */
    suspend fun copyToPrivateStorage(uri: Uri): File = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "cards").apply { mkdirs() }
        val out = File(dir, "${UUID.randomUUID()}.img")
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open image")
        input.use { src -> out.outputStream().use { src.copyTo(it) } }
        out
    }

    suspend fun analyze(file: File): Analysis = withContext(Dispatchers.Default) {
        val bmp = BarcodeTools.loadBitmap(file.path, 2000) ?: throw IOException("Unreadable image")

        // Barcode: pad with white so tightly cropped screenshots still have a quiet zone.
        val padded = BarcodeTools.padWhite(bmp, max(40, bmp.width / 10))
        val decoded = decodeBarcode(padded)
        val barcodeDigits = decoded?.first?.filter { it.isDigit() }?.ifEmpty { null }

        val ocr = readPrintedNumber(bmp)
        Analysis(barcodeDigits, decoded?.second, ocr)
    }

    private suspend fun decodeBarcode(bmp: Bitmap): Pair<String, String>? {
        val results = barcodeScanner.process(InputImage.fromBitmap(bmp, 0)).await()
        val best = results
            .filter { !it.rawValue.isNullOrBlank() }
            .sortedByDescending { it.format == Barcode.FORMAT_EAN_13 }
            .firstOrNull()
        if (best != null) return best.rawValue!! to formatName(best.format)
        return BarcodeTools.zxingDecode(bmp)
    }

    /** OCR the whole image, keep digits only per line, prefer a 13-digit line. */
    private suspend fun readPrintedNumber(bmp: Bitmap): String? {
        val text = recognizer.process(InputImage.fromBitmap(bmp, 0)).await()
        val lines = text.textBlocks.flatMap { it.lines }
            .map { line -> line.text.filter { it.isDigit() } }
            .filter { it.isNotEmpty() }
        return lines.firstOrNull { it.length == 13 }
            ?: lines.filter { it.length >= 8 }.maxByOrNull { it.length }
    }

    private fun formatName(f: Int): String = when (f) {
        Barcode.FORMAT_EAN_13 -> "EAN_13"
        Barcode.FORMAT_EAN_8 -> "EAN_8"
        Barcode.FORMAT_UPC_A -> "UPC_A"
        Barcode.FORMAT_UPC_E -> "UPC_E"
        Barcode.FORMAT_CODE_128 -> "CODE_128"
        Barcode.FORMAT_CODE_39 -> "CODE_39"
        Barcode.FORMAT_CODE_93 -> "CODE_93"
        Barcode.FORMAT_ITF -> "ITF"
        Barcode.FORMAT_CODABAR -> "CODABAR"
        Barcode.FORMAT_QR_CODE -> "QR_CODE"
        Barcode.FORMAT_DATA_MATRIX -> "DATA_MATRIX"
        Barcode.FORMAT_PDF417 -> "PDF_417"
        Barcode.FORMAT_AZTEC -> "AZTEC"
        else -> "UNKNOWN"
    }
}
