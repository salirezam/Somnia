package com.salirezam.somnia.graphics

import android.graphics.Bitmap
import android.graphics.Color
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

/**
 * Strips light/uniform borders and splits 2x2 AI-generated storybook grids into borderless JPEG files.
 */
object BitmapBorderTrimmer {

    fun trimUniformOrLightBorder(src: Bitmap, isGridPanel: Boolean = false): Bitmap {
        val w = src.width
        val h = src.height
        if (w < 64 || h < 64) return src

        fun isLightOrWhite(px: Int): Boolean {
            val r = Color.red(px)
            val g = Color.green(px)
            val b = Color.blue(px)
            val maxC = maxOf(r, maxOf(g, b))
            val minC = minOf(r, minOf(g, b))
            return minC >= 218 && (maxC - minC) <= 28
        }

        fun isNearColor(px: Int, refR: Int, refG: Int, refB: Int): Boolean {
            return abs(Color.red(px) - refR) <= 18 &&
                abs(Color.green(px) - refG) <= 18 &&
                abs(Color.blue(px) - refB) <= 18
        }

        fun isBorderRow(y: Int): Boolean {
            val samples = 24
            val refPx = src.getPixel(w / 2, y)
            val refR = Color.red(refPx)
            val refG = Color.green(refPx)
            val refB = Color.blue(refPx)
            var lightCount = 0
            var uniformCount = 0
            for (s in 0 until samples) {
                val x = ((s + 0.5f) * w / samples).toInt().coerceIn(0, w - 1)
                val px = src.getPixel(x, y)
                if (isLightOrWhite(px)) lightCount++
                if (isNearColor(px, refR, refG, refB)) uniformCount++
            }
            return lightCount >= (samples * 0.78f) || uniformCount >= (samples * 0.88f)
        }

        fun isBorderCol(x: Int): Boolean {
            val samples = 24
            val refPx = src.getPixel(x, h / 2)
            val refR = Color.red(refPx)
            val refG = Color.green(refPx)
            val refB = Color.blue(refPx)
            var lightCount = 0
            var uniformCount = 0
            for (s in 0 until samples) {
                val y = ((s + 0.5f) * h / samples).toInt().coerceIn(0, h - 1)
                val px = src.getPixel(x, y)
                if (isLightOrWhite(px)) lightCount++
                if (isNearColor(px, refR, refG, refB)) uniformCount++
            }
            return lightCount >= (samples * 0.78f) || uniformCount >= (samples * 0.88f)
        }

        val maxTrimY = (h * 0.18f).toInt()
        val maxTrimX = (w * 0.18f).toInt()

        var top = 0
        while (top < maxTrimY && isBorderRow(top)) top++
        var bottom = h - 1
        while (bottom > h - 1 - maxTrimY && isBorderRow(bottom)) bottom--
        var left = 0
        while (left < maxTrimX && isBorderCol(left)) left++
        var right = w - 1
        while (right > w - 1 - maxTrimX && isBorderCol(right)) right--

        val shaveY = if (top > 0 || isGridPanel) maxOf(4, (h * 0.025f).toInt()) else 0
        val shaveBottom = if (bottom < h - 1 || isGridPanel) maxOf(4, (h * 0.025f).toInt()) else 0
        val shaveX = if (left > 0 || isGridPanel) maxOf(4, (w * 0.025f).toInt()) else 0
        val shaveRight = if (right < w - 1 || isGridPanel) maxOf(4, (w * 0.025f).toInt()) else 0

        top = (top + shaveY).coerceAtMost(maxTrimY)
        bottom = (bottom - shaveBottom).coerceAtLeast(h - 1 - maxTrimY)
        left = (left + shaveX).coerceAtMost(maxTrimX)
        right = (right - shaveRight).coerceAtLeast(w - 1 - maxTrimX)

        val newW = (right - left + 1).coerceAtLeast(32)
        val newH = (bottom - top + 1).coerceAtLeast(32)
        if (left == 0 && top == 0 && newW == w && newH == h) return src
        return Bitmap.createBitmap(src, left, top, newW, newH)
    }

    fun saveBorderlessJpeg(src: Bitmap, destFile: File, isGridPanel: Boolean = false): Boolean {
        val trimmed = trimUniformOrLightBorder(src, isGridPanel)
        return try {
            FileOutputStream(destFile).use { out ->
                trimmed.compress(Bitmap.CompressFormat.JPEG, 94, out)
                out.flush()
            }
            destFile.exists() && destFile.length() > 1024
        } finally {
            if (trimmed !== src) trimmed.recycle()
        }
    }

    fun splitGridBitmapIntoFiles(fullBmp: Bitmap, destFiles: List<File>): Int {
        val halfW = (fullBmp.width / 2).coerceAtLeast(1)
        val halfH = (fullBmp.height / 2).coerceAtLeast(1)
        val quadrants = listOf(
            Pair(0, 0),
            Pair(halfW, 0),
            Pair(0, halfH),
            Pair(halfW, halfH)
        )
        var saved = 0
        for (i in destFiles.indices) {
            if (i >= quadrants.size) break
            val (x, y) = quadrants[i]
            val cropW = minOf(halfW, fullBmp.width - x).coerceAtLeast(1)
            val cropH = minOf(halfH, fullBmp.height - y).coerceAtLeast(1)
            val panel = Bitmap.createBitmap(fullBmp, x, y, cropW, cropH)
            try {
                if (saveBorderlessJpeg(panel, destFiles[i], isGridPanel = true)) {
                    saved += 1
                }
            } finally {
                panel.recycle()
            }
        }
        return saved
    }
}
