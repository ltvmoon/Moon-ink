package com.example.reader

import android.graphics.Bitmap
import kotlin.math.ceil
import kotlin.math.floor

data class CropBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (bottom - top).coerceAtLeast(0)
}

/**
 * Automatic white margin cropper for rendered PDF pages.
 * Scans luminance with stride 2 and threshold 228, filters single-pixel dust (>= 2 ink pixels/line),
 * adds 2.2% safety padding, and skips blank or near-full/tiny bounding boxes.
 */
object PdfMarginCropper {

    private const val LUMINANCE_THRESHOLD = 228
    private const val STRIDE = 2
    private const val MIN_INK_PIXELS_PER_LINE = 2
    private const val PADDING_FRACTION = 0.022f
    private const val MIN_AREA_FRACTION = 0.15f
    private const val MAX_AREA_FRACTION = 0.96f

    /**
     * Pure JVM computation testable without Android Bitmap instances.
     */
    fun computeContentBounds(
        pixels: IntArray,
        width: Int,
        height: Int,
        luminanceThreshold: Int = LUMINANCE_THRESHOLD
    ): CropBounds? {
        if (width <= 0 || height <= 0 || pixels.size < width * height) return null

        var minX = width
        var maxX = -1
        var minY = height
        var maxY = -1

        // Row pass
        var y = 0
        while (y < height) {
            var rowInkCount = 0
            var rowFirstX = -1
            var rowLastX = -1
            var x = 0
            val rowOffset = y * width
            while (x < width) {
                val argb = pixels[rowOffset + x]
                val luma = luminance(argb)
                if (luma < luminanceThreshold) {
                    rowInkCount++
                    if (rowFirstX == -1) rowFirstX = x
                    rowLastX = x
                }
                x += STRIDE
            }
            if (rowInkCount >= MIN_INK_PIXELS_PER_LINE) {
                if (y < minY) minY = y
                if (y > maxY) maxY = y
                if (rowFirstX < minX) minX = rowFirstX
                if (rowLastX > maxX) maxX = rowLastX
            }
            y += STRIDE
        }

        if (maxX <= minX || maxY <= minY) return null

        // Add 2.2% safety padding
        val padX = ceil(width * PADDING_FRACTION).toInt()
        val padY = ceil(height * PADDING_FRACTION).toInt()

        val left = (minX - padX).coerceIn(0, width - 1)
        val top = (minY - padY).coerceIn(0, height - 1)
        val right = (maxX + padX + 1).coerceIn(left + 1, width)
        val bottom = (maxY + padY + 1).coerceIn(top + 1, height)

        val contentArea = (right - left).toFloat() * (bottom - top).toFloat()
        val fullArea = width.toFloat() * height.toFloat()
        val ratio = contentArea / fullArea

        if (ratio < MIN_AREA_FRACTION || ratio > MAX_AREA_FRACTION) {
            return null
        }

        return CropBounds(left = left, top = top, right = right, bottom = bottom)
    }

    fun cropBitmapIfHelpful(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        val bounds = computeContentBounds(pixels, w, h) ?: return source
        return runCatching {
            Bitmap.createBitmap(
                source,
                bounds.left,
                bounds.top,
                bounds.width,
                bounds.height
            )
        }.getOrDefault(source)
    }

    private fun luminance(argb: Int): Int {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return floor(0.2126f * r + 0.7152f * g + 0.0722f * b).toInt()
    }
}
