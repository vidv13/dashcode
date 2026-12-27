package com.vidv13.dashcode.shared

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter

object QrEncoder {
    /** One matrix cell per QR module, no quiet zone. Null when the content cannot fit in a QR code. */
    fun encode(content: String): BitMatrix? {
        if (content.isEmpty()) return null
        val hints = buildMap<EncodeHintType, Any> {
            put(EncodeHintType.MARGIN, 0)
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
