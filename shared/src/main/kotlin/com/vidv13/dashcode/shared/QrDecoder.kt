package com.vidv13.dashcode.shared

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer

object QrDecoder {
    private val hints = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.ALSO_INVERTED to true
    )

    /** Text of the QR code found in ARGB [pixels], or null when there is none. */
    fun decode(pixels: IntArray, width: Int, height: Int): String? {
        val source = RGBLuminanceSource(width, height, pixels)
        // Hybrid copes with uneven lighting in photos, global with small clean screenshots
        return sequenceOf(HybridBinarizer(source), GlobalHistogramBinarizer(source)).firstNotNullOfOrNull {
            try {
                MultiFormatReader().decode(BinaryBitmap(it), hints).text
            } catch (_: NotFoundException) {
                null
            }
        }
    }
}
