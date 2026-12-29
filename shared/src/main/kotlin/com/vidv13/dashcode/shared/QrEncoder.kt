package com.vidv13.dashcode.shared

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.ReaderException
import com.google.zxing.WriterException
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.Decoder
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.decoder.Version
import kotlin.math.max
import kotlin.math.roundToInt

/** A code with a blank box, measured in modules, where the icon goes. */
class IconCode(val matrix: BitMatrix, val left: Int, val top: Int, val width: Int, val height: Int)

object QrEncoder {
    private const val MAX_ICON_FRACTION = 0.25f
    private const val MAX_EXTRA_MODULES = 8

    /** One matrix cell per QR module, no quiet zone. Null when the content cannot fit in a QR code. */
    fun encode(content: String): BitMatrix? {
        val smallest = encode(content, ErrorCorrectionLevel.L) ?: return null
        // Spare room in the smallest code goes to damage repair, which costs nothing in module size
        return sequenceOf(ErrorCorrectionLevel.H, ErrorCorrectionLevel.Q, ErrorCorrectionLevel.M)
            .mapNotNull { encode(content, it) }
            .firstOrNull { it.width == smallest.width }
            ?: smallest
    }

    /** Null when no icon of these proportions fits without making the code hard to scan. */
    fun encodeWithIcon(content: String, iconWidth: Int, iconHeight: Int): IconCode? {
        if (iconWidth <= 0 || iconHeight <= 0) return null
        val smallest = encode(content, ErrorCorrectionLevel.L) ?: return null
        return sequenceOf(ErrorCorrectionLevel.H, ErrorCorrectionLevel.Q).firstNotNullOfOrNull { level ->
            encode(content, level)
                ?.takeIf { it.width <= smallest.width + MAX_EXTRA_MODULES }
                ?.let { fitIcon(it, level, content, iconWidth, iconHeight) }
        }
    }

    private fun fitIcon(
        matrix: BitMatrix,
        level: ErrorCorrectionLevel,
        content: String,
        iconWidth: Int,
        iconHeight: Int
    ): IconCode? {
        val longest = max(iconWidth, iconHeight).toFloat()
        val largest = (matrix.width * MAX_ICON_FRACTION).toInt()
        return (largest downTo 3).asSequence()
            .map { odd(it * iconWidth / longest) to odd(it * iconHeight / longest) }
            .distinct()
            .firstOrNull { (width, height) -> survives(matrix, level, content, width, height) }
            ?.let { (width, height) ->
                val left = (matrix.width - width) / 2
                val top = (matrix.height - height) / 2
                val blank = matrix.clone()
                forBox(left, top, width, height) { x, y -> blank.unset(x, y) }
                IconCode(blank, left, top, width, height)
            }
    }

    // Assumes the scanner misreads every module under the icon, and still leaves a third of the repair capacity spare
    private fun survives(
        matrix: BitMatrix,
        level: ErrorCorrectionLevel,
        content: String,
        width: Int,
        height: Int
    ): Boolean {
        val damaged = matrix.clone()
        forBox((matrix.width - width) / 2, (matrix.height - height) / 2, width, height, damaged::flip)
        val repairable = Version.getProvisionalVersionForDimension(matrix.width)
            .getECBlocksForLevel(level).totalECCodewords / 2
        return try {
            val result = Decoder().decode(damaged)
            result.text == content && result.errorsCorrected * 3 <= repairable * 2
        } catch (_: ReaderException) {
            false
        }
    }

    private inline fun forBox(left: Int, top: Int, width: Int, height: Int, action: (Int, Int) -> Unit) {
        for (y in top until top + height) for (x in left until left + width) action(x, y)
    }

    // QR codes are an odd number of modules wide, so only odd boxes can be centred
    private fun odd(size: Float): Int = max(1, size.roundToInt()).let { if (it % 2 == 0) it - 1 else it }

    private fun encode(content: String, level: ErrorCorrectionLevel): BitMatrix? {
        if (content.isEmpty()) return null
        val hints = buildMap<EncodeHintType, Any> {
            put(EncodeHintType.MARGIN, 0)
            put(EncodeHintType.ERROR_CORRECTION, level)
            // The UTF-8 hint adds an ECI header some scanners mishandle, so only use it when needed
            if (content.any { it.code > 127 }) put(EncodeHintType.CHARACTER_SET, "UTF-8")
        }
        return try {
            QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, hints)
        } catch (_: WriterException) {
            null
        }
    }
}
