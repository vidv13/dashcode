package com.vidv13.dashcode.shared

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.ResultPoint
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.common.PerspectiveTransform
import com.google.zxing.qrcode.detector.Detector
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/** ARGB pixels, row by row. */
class IconImage(val pixels: IntArray, val width: Int, val height: Int)

/** Cuts out the picture that many QR codes carry in their centre. */
object QrIconFinder {
    private const val ICON_SIZE = 96
    private const val MAX_HALF_FRACTION = 0.2f

    fun find(pixels: IntArray, width: Int, height: Int): IconImage? {
        val source = RGBLuminanceSource(width, height, pixels)
        return sequenceOf(HybridBinarizer(source), GlobalHistogramBinarizer(source)).firstNotNullOfOrNull {
            try {
                val found = Detector(BinaryBitmap(it).blackMatrix).detect(mapOf(DecodeHintType.TRY_HARDER to true))
                Grid(pixels, width, height, found.bits.width, toImage(found.bits.width, found.points)).icon()
            } catch (_: ReaderException) {
                null
            }
        }
    }

    // Finder patterns are centred 3.5 modules in from three corners, the alignment pattern 6.5 from the fourth
    private fun toImage(dimension: Int, points: Array<ResultPoint>): PerspectiveTransform {
        val (bottomLeft, topLeft, topRight) = points
        val far = dimension - 3.5f
        val alignment = points.getOrNull(3)
        val fourth = if (alignment != null) dimension - 6.5f else far
        return PerspectiveTransform.quadrilateralToQuadrilateral(
            3.5f, 3.5f, far, 3.5f, fourth, fourth, 3.5f, far,
            topLeft.x, topLeft.y, topRight.x, topRight.y,
            alignment?.x ?: (topRight.x + bottomLeft.x - topLeft.x),
            alignment?.y ?: (topRight.y + bottomLeft.y - topLeft.y),
            bottomLeft.x, bottomLeft.y
        )
    }

    private class Grid(
        private val pixels: IntArray,
        private val width: Int,
        private val height: Int,
        private val dimension: Int,
        private val toImage: PerspectiveTransform
    ) {
        private val dark = colorAt(3.5f, 3.5f)
        private val light = colorAt(1.5f, 3.5f)
        private val contrast = distance(dark, light)
        private val middle = dimension / 2

        fun icon(): IconImage? {
            val maxHalf = max(2, (dimension * MAX_HALF_FRACTION).toInt())
            val foreign = Array(dimension) { y -> BooleanArray(dimension) { x -> isForeign(x, y) } }
            fun distanceFromMiddle(x: Int, y: Int) = max(abs(x - middle), abs(y - middle))
            val cells = (0 until dimension).flatMap { y -> (0 until dimension).map { x -> x to y } }
            val (inside, outside) = cells.partition { (x, y) -> distanceFromMiddle(x, y) <= maxHalf }
            // A gradient, a blurry photo or a picture spread over the whole code can't be cut out cleanly
            if (outside.count { (x, y) -> foreign[y][x] } > outside.size / 10) return null
            val seeds = inside.filter { (x, y) -> distanceFromMiddle(x, y) <= 1 && foreign[y][x] }
            if (seeds.size < 3) return null

            val picture = seeds.toMutableSet()
            val queue = ArrayDeque(seeds)
            while (queue.isNotEmpty()) {
                val (x, y) = queue.removeFirst()
                inside.filterTo(ArrayList()) { (nx, ny) ->
                    foreign[ny][nx] && abs(nx - x) <= 2 && abs(ny - y) <= 2
                }.forEach { if (picture.add(it)) queue.add(it) }
            }
            return cut(picture.maxOf { abs(it.first - middle) }, picture.maxOf { abs(it.second - middle) })
        }

        private fun cut(halfWidth: Int, halfHeight: Int): IconImage {
            val modulesWide = 2 * halfWidth + 1
            val modulesHigh = 2 * halfHeight + 1
            val scale = ICON_SIZE.toFloat() / max(modulesWide, modulesHigh)
            val iconWidth = max(1, (modulesWide * scale).toInt())
            val iconHeight = max(1, (modulesHigh * scale).toInt())
            val icon = IntArray(iconWidth * iconHeight) { i ->
                val samples = (0 until 9).map { s ->
                    colorAt(
                        middle - halfWidth + (i % iconWidth + (s % 3 + 0.5f) / 3) / scale,
                        middle - halfHeight + (i / iconWidth + (s / 3 + 0.5f) / 3) / scale
                    )
                }
                fun mean(shift: Int) = samples.sumOf { (it shr shift) and 0xFF } / samples.size
                (0xFF shl 24) or (mean(16) shl 16) or (mean(8) shl 8) or mean(0)
            }
            return IconImage(icon, iconWidth, iconHeight)
        }

        // Neither a solid dark nor a solid light module, so it belongs to a picture
        private fun isForeign(x: Int, y: Int): Boolean {
            var darks = 0
            var lights = 0
            var others = 0
            for (i in 0 until 25) {
                val color = colorAt(x + 0.2f + 0.15f * (i % 5), y + 0.2f + 0.15f * (i / 5))
                val toDark = distance(color, dark)
                val toLight = distance(color, light)
                when {
                    minOf(toDark, toLight) > 0.3f * contrast -> others++
                    toDark < toLight -> darks++
                    else -> lights++
                }
            }
            return others >= 10 || (darks >= 6 && lights >= 6)
        }

        private fun colorAt(moduleX: Float, moduleY: Float): Int {
            val point = floatArrayOf(moduleX, moduleY)
            toImage.transformPoints(point)
            // Result points are pixel edges, so truncating lands on the right pixel
            val x = point[0].toInt().coerceIn(0, width - 1)
            val y = point[1].toInt().coerceIn(0, height - 1)
            return pixels[y * width + x]
        }

        private fun distance(a: Int, b: Int): Float {
            fun squared(shift: Int) = (((a shr shift) and 0xFF) - ((b shr shift) and 0xFF)).let { it * it }
            return sqrt((squared(16) + squared(8) + squared(0)).toFloat())
        }
    }
}
