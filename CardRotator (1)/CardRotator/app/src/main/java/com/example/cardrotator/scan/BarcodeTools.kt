package com.example.cardrotator.scan

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import com.example.cardrotator.data.isValidEan13
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.MultiFormatWriter
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import kotlin.math.max

object BarcodeTools {
    private const val QUIET_MODULES = 10

    /** Decodes with inSampleSize so large screenshots don't blow up memory. */
    fun loadBitmap(path: String, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > maxDim) sample *= 2
        return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    fun padWhite(src: Bitmap, pad: Int): Bitmap {
        val out = Bitmap.createBitmap(src.width + 2 * pad, src.height + 2 * pad, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(src, pad.toFloat(), pad.toFloat(), null)
        return out
    }

    /**
     * Crops to the dark content (bars + number) and re-adds a white margin,
     * so the quiet zone is always present however the screenshot was cut.
     */
    fun cropToContent(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)
        var minX = w; var minY = h; var maxX = -1; var maxY = -1
        for (y in 0 until h) for (x in 0 until w) {
            val c = px[y * w + x]
            val lum = (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000
            if (Color.alpha(c) > 20 && lum < 160) {
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                if (y > maxY) maxY = y
            }
        }
        if (maxX < 0) return src
        val cw = maxX - minX + 1
        val ch = maxY - minY + 1
        val margin = max(cw / 12, 20)
        val out = Bitmap.createBitmap(cw + 2 * margin, ch + 2 * margin, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(src, Rect(minX, minY, maxX + 1, maxY + 1), Rect(margin, margin, margin + cw, margin + ch), null)
        return out
    }

    fun loadForDisplay(path: String): Bitmap? = loadBitmap(path, 1600)?.let { cropToContent(it) }

    /** Clean regenerated barcode with a proper quiet zone; null if the number can't be encoded. */
    fun generate(number: String, format: String): Bitmap? {
        val name = if (format == "UNKNOWN" && isValidEan13(number)) "EAN_13" else format
        val bf = runCatching { BarcodeFormat.valueOf(name) }.getOrNull() ?: return null
        return try {
            val is2d = bf == BarcodeFormat.QR_CODE || bf == BarcodeFormat.DATA_MATRIX || bf == BarcodeFormat.AZTEC
            // EAN-13 is 95 modules wide: an integer module size keeps the bars crisp.
            val width = if (bf == BarcodeFormat.EAN_13) (95 + 2 * QUIET_MODULES) * 10 else 1200
            val height = if (is2d) width else 320
            val matrix = MultiFormatWriter().encode(number, bf, width, height, mapOf(EncodeHintType.MARGIN to QUIET_MODULES))
            val w = matrix.width
            val h = matrix.height
            val pixels = IntArray(w * h)
            for (y in 0 until h) for (x in 0 until w) pixels[y * w + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
            Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
        } catch (e: Exception) {
            null // e.g. invalid EAN-13 checksum: caller falls back to the screenshot
        }
    }

    /** ZXing fallback decoder, used when ML Kit finds nothing. Returns (text, formatName). */
    fun zxingDecode(bmp: Bitmap): Pair<String, String>? {
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        val source = RGBLuminanceSource(w, h, pixels)
        return try {
            val r = MultiFormatReader().decode(
                BinaryBitmap(HybridBinarizer(source)),
                mapOf(DecodeHintType.TRY_HARDER to true),
            )
            r.text to r.barcodeFormat.name
        } catch (e: ReaderException) {
            null
        }
    }
}
