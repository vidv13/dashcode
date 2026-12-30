package com.vidv13.dashcode.mobile.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.google.zxing.common.BitMatrix
import com.vidv13.dashcode.shared.IconCode
import com.vidv13.dashcode.shared.QrEncoder
import java.util.Base64
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val PreviewCorner = 20.dp
private val QuietZone = 16.dp

private class QrPicture(val modules: ImageBitmap, val icon: ImageBitmap? = null, val iconBox: IconCode? = null)

/** Draws the code the way the watch does. */
@Composable
fun CodePreview(content: String, icon: String?, size: Dp, modifier: Modifier = Modifier) {
    val picture by produceState<QrPicture?>(null, content, icon) {
        value = withContext(Dispatchers.Default) { qrPicture(content, icon) }
    }
    val current = picture.takeIf { content.isNotBlank() }
    if (current == null) {
        PreviewPlaceholder(content, size + QuietZone * 2, modifier)
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(PreviewCorner))
                .background(Color.White)
                .padding(QuietZone)
        ) {
            Image(
                bitmap = current.modules,
                contentDescription = "Preview of the QR code",
                filterQuality = FilterQuality.None,
                modifier = Modifier
                    .size(size)
                    .drawWithContent {
                        drawContent()
                        drawIcon(current)
                    }
            )
        }
    }
}

@Composable
private fun PreviewPlaceholder(content: String, height: Dp, modifier: Modifier) {
    val outline = MaterialTheme.colorScheme.outline
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .drawBehind {
                val line = 2.dp.toPx()
                drawRoundRect(
                    color = outline,
                    cornerRadius = CornerRadius(PreviewCorner.toPx()),
                    style = Stroke(line, pathEffect = PathEffect.dashPathEffect(floatArrayOf(line * 4, line * 3)))
                )
            }
            .padding(horizontal = 48.dp)
    ) {
        if (content.isBlank()) {
            Text(
                "Your code appears here as you scan or type",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

internal fun decodeIcon(icon: String): ImageBitmap? = try {
    val bytes = Base64.getDecoder().decode(icon)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
} catch (_: IllegalArgumentException) {
    null
}

private fun qrPicture(content: String, icon: String?): QrPicture? {
    val image = icon?.let(::decodeIcon)
    val box = image?.let { QrEncoder.encodeWithIcon(content, it.width, it.height) }
    if (box != null) return QrPicture(box.matrix.toImage(), image, box)
    return QrEncoder.encode(content)?.let { QrPicture(it.toImage()) }
}

private fun DrawScope.drawIcon(picture: QrPicture) {
    val icon = picture.icon ?: return
    val box = picture.iconBox ?: return
    val module = size.width / picture.modules.width
    // A thin white edge keeps the icon apart from the modules around it
    val scale = minOf(box.width * module / icon.width, box.height * module / icon.height) * 0.94f
    val width = icon.width * scale
    val height = icon.height * scale
    drawImage(
        image = icon,
        dstOffset = IntOffset(((size.width - width) / 2).roundToInt(), ((size.height - height) / 2).roundToInt()),
        dstSize = IntSize(width.roundToInt(), height.roundToInt()),
        filterQuality = FilterQuality.High
    )
}

private fun BitMatrix.toImage(): ImageBitmap {
    val pixels = IntArray(width * height) { i ->
        if (this[i % width, i / width]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
    }
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()
}
