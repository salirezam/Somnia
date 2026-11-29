package com.salirezam.somnia.graphics

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.salirezam.somnia.model.IllustrationMotif
import java.io.File
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * On-device procedural 4-stage bedtime storybook cartoon renderer.
 */
object ProceduralCartoonCoverRenderer {

    fun render(
        prompt: String,
        motif: IllustrationMotif,
        sceneIndex: Int,
        totalScenes: Int,
        variationSeed: Int,
        destFile: File
    ): Boolean {
        val size = 768
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val seed = (prompt.hashCode() xor (variationSeed * 7919) xor (sceneIndex * 104729)).toLong()
        val rng = Random(seed)
        val stage = sceneIndex.mod(4)

        val skyTop = when (stage) {
            0 -> Color.rgb(42, 34, 68)
            1 -> Color.rgb(20, 32, 66)
            2 -> Color.rgb(18, 38, 48)
            else -> Color.rgb(14, 18, 36)
        }
        val skyBottom = when (stage) {
            0 -> Color.rgb(138, 78, 76)
            1 -> Color.rgb(52, 68, 108)
            2 -> Color.rgb(46, 72, 66)
            else -> Color.rgb(34, 38, 58)
        }

        paint.shader = LinearGradient(
            0f, 0f, 0f, size.toFloat(),
            skyTop, skyBottom, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        paint.shader = null

        val progress = if (totalScenes > 1) sceneIndex.toFloat() / (totalScenes - 1).toFloat() else 0.5f
        val moonX = size * (0.20f + progress * 0.58f)
        val moonY = size * (0.34f - sin(progress * Math.PI).toFloat() * 0.14f)
        val moonRadius = size * (0.095f + stage * 0.008f)

        paint.shader = RadialGradient(
            moonX, moonY, moonRadius * 3.6f,
            if (stage == 0) Color.argb(135, 250, 176, 110) else Color.argb(115, 245, 217, 150),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(moonX, moonY, moonRadius * 3.6f, paint)
        paint.shader = null

        paint.color = if (stage == 0) Color.rgb(252, 202, 138) else Color.rgb(245, 221, 162)
        canvas.drawCircle(moonX, moonY, moonRadius, paint)
        if (stage > 0) {
            paint.color = skyTop
            canvas.drawCircle(moonX + moonRadius * 0.36f, moonY - moonRadius * 0.16f, moonRadius * 0.84f, paint)
        }

        val starCount = 16 + (stage * 10)
        var prevStarX = -1f
        var prevStarY = -1f
        for (i in 0 until starCount) {
            val sx = rng.nextFloat() * size
            val sy = rng.nextFloat() * (size * 0.54f)
            val sr = 2.2f + rng.nextFloat() * 4.5f
            paint.color = Color.argb(150 + rng.nextInt(100), 248, 228, 176)
            canvas.drawCircle(sx, sy, sr, paint)
            if (stage == 1 && i < 6) {
                if (prevStarX >= 0f) {
                    paint.strokeWidth = 2.2f
                    paint.color = Color.argb(95, 248, 228, 176)
                    canvas.drawLine(prevStarX, prevStarY, sx, sy, paint)
                }
                prevStarX = sx
                prevStarY = sy
            }
        }

        paint.style = Paint.Style.FILL
        paint.color = when (stage) {
            0 -> Color.rgb(64, 48, 66)
            1 -> Color.rgb(36, 48, 74)
            2 -> Color.rgb(30, 52, 48)
            else -> Color.rgb(34, 38, 54)
        }
        canvas.drawOval(RectF(-size * 0.2f, size * 0.54f, size * 0.78f, size * 0.92f), paint)
        paint.color = when (stage) {
            0 -> Color.rgb(82, 58, 68)
            1 -> Color.rgb(46, 58, 84)
            2 -> Color.rgb(38, 62, 56)
            else -> Color.rgb(44, 48, 64)
        }
        canvas.drawOval(RectF(size * 0.22f, size * 0.56f, size * 1.2f, size * 0.96f), paint)

        val treeCount = if (stage == 2) 8 else 5
        paint.color = if (stage == 2) Color.rgb(24, 40, 38) else Color.rgb(32, 37, 48)
        for (t in 0 until treeCount) {
            val tx = (t + 0.35f) * (size / treeCount.toFloat()) + (rng.nextFloat() - 0.5f) * 28f
            val baseH = size * (0.65f + (t % 2) * 0.03f)
            val topY = baseH - size * (if (stage == 2) 0.24f else 0.15f)
            val treePath = Path().apply {
                moveTo(tx, topY)
                lineTo(tx - 42f, baseH)
                lineTo(tx + 42f, baseH)
                close()
            }
            canvas.drawPath(treePath, paint)
        }

        paint.color = when (stage) {
            0 -> Color.rgb(86, 68, 56)
            1 -> Color.rgb(64, 72, 92)
            2 -> Color.rgb(58, 74, 56)
            else -> Color.rgb(70, 62, 54)
        }
        canvas.drawOval(RectF(size * 0.04f, size * 0.62f, size * 0.96f, size * 0.96f), paint)

        if (stage == 0) {
            val brookPath = Path().apply {
                moveTo(size * 0.08f, size * 0.88f)
                quadTo(size * 0.36f, size * 0.74f, size * 0.62f, size * 0.82f)
                quadTo(size * 0.82f, size * 0.88f, size * 0.95f, size * 0.75f)
                lineTo(size * 0.95f, size * 0.94f)
                quadTo(size * 0.52f, size * 0.96f, size * 0.08f, size * 0.94f)
                close()
            }
            paint.color = Color.argb(185, 132, 174, 214)
            canvas.drawPath(brookPath, paint)
        }

        if (stage == 1) {
            paint.color = Color.argb(230, 236, 232, 224)
            canvas.drawOval(RectF(size * 0.22f, size * 0.64f, size * 0.78f, size * 0.82f), paint)
            canvas.drawCircle(size * 0.34f, size * 0.66f, 64f, paint)
            canvas.drawCircle(size * 0.50f, size * 0.63f, 76f, paint)
            canvas.drawCircle(size * 0.66f, size * 0.66f, 60f, paint)
        }

        val creatureMain = when (motif) {
            IllustrationMotif.SLEEPING_FOX -> Color.rgb(186, 116, 72)
            IllustrationMotif.MOON_BEAR -> Color.rgb(134, 98, 76)
            IllustrationMotif.SILVER_BUNNY -> Color.rgb(228, 222, 214)
            IllustrationMotif.STARLIGHT_OWL -> Color.rgb(148, 118, 94)
        }
        val creatureLight = Color.rgb(242, 228, 208)

        val cx = when (stage) {
            0 -> size * 0.36f
            1 -> size * 0.50f
            2 -> size * 0.44f
            else -> size * 0.48f
        }
        val cy = if (stage == 1) size * 0.58f else size * 0.66f

        if (stage == 3) {
            paint.color = Color.rgb(98, 78, 56)
            canvas.drawOval(RectF(cx - 195f, cy + 5f, cx + 195f, cy + 115f), paint)
            paint.color = creatureMain
            canvas.drawOval(RectF(cx - 155f, cy - 65f, cx + 155f, cy + 90f), paint)
            paint.color = creatureLight
            canvas.drawOval(RectF(cx + 35f, cy - 10f, cx + 145f, cy + 72f), paint)
            paint.color = creatureMain
            canvas.drawCircle(cx - 80f, cy - 15f, 72f, paint)

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 5f
            paint.color = Color.rgb(54, 44, 38)
            canvas.drawArc(RectF(cx - 115f, cy - 25f, cx - 85f, cy - 5f), 15f, 150f, false, paint)
            canvas.drawArc(RectF(cx - 72f, cy - 25f, cx - 42f, cy - 5f), 15f, 150f, false, paint)
            paint.style = Paint.Style.FILL
        } else {
            paint.color = creatureMain
            canvas.drawOval(RectF(cx - 110f, cy - 90f, cx + 110f, cy + 92f), paint)
            paint.color = creatureLight
            canvas.drawOval(RectF(cx - 64f, cy - 50f, cx + 64f, cy + 74f), paint)

            val headY = cy - 122f
            paint.color = creatureMain

            when (motif) {
                IllustrationMotif.SILVER_BUNNY -> {
                    canvas.drawOval(RectF(cx - 54f, headY - 155f, cx - 12f, headY - 15f), paint)
                    canvas.drawOval(RectF(cx + 12f, headY - 155f, cx + 54f, headY - 15f), paint)
                    paint.color = Color.rgb(232, 182, 182)
                    canvas.drawOval(RectF(cx - 42f, headY - 135f, cx - 22f, headY - 30f), paint)
                    canvas.drawOval(RectF(cx + 22f, headY - 135f, cx + 42f, headY - 30f), paint)
                    paint.color = creatureMain
                }
                IllustrationMotif.MOON_BEAR -> {
                    canvas.drawCircle(cx - 54f, headY - 52f, 28f, paint)
                    canvas.drawCircle(cx + 54f, headY - 52f, 28f, paint)
                    paint.color = Color.rgb(212, 118, 68)
                    canvas.drawRoundRect(RectF(cx - 72f, headY + 42f, cx + 72f, headY + 72f), 16f, 16f, paint)
                    paint.color = creatureMain
                }
                IllustrationMotif.STARLIGHT_OWL -> {
                    canvas.drawOval(RectF(cx - 132f, cy - 65f, cx - 70f, cy + 55f), paint)
                    canvas.drawOval(RectF(cx + 70f, cy - 65f, cx + 132f, cy + 55f), paint)
                }
                IllustrationMotif.SLEEPING_FOX -> {
                    val earPath = Path().apply {
                        moveTo(cx - 58f, headY - 25f)
                        lineTo(cx - 34f, headY - 124f)
                        lineTo(cx - 6f, headY - 35f)
                        close()
                        moveTo(cx + 6f, headY - 35f)
                        lineTo(cx + 34f, headY - 124f)
                        lineTo(cx + 58f, headY - 25f)
                        close()
                    }
                    canvas.drawPath(earPath, paint)
                    canvas.drawOval(RectF(cx + 65f, cy - 10f, cx + 175f, cy + 75f), paint)
                }
            }

            canvas.drawCircle(cx, headY, 66f, paint)

            paint.color = Color.rgb(44, 36, 32)
            canvas.drawCircle(cx - 24f, headY - 6f, 7.5f, paint)
            canvas.drawCircle(cx + 24f, headY - 6f, 7.5f, paint)
            paint.color = Color.rgb(252, 246, 232)
            canvas.drawCircle(cx - 22f, headY - 8f, 2.8f, paint)
            canvas.drawCircle(cx + 26f, headY - 8f, 2.8f, paint)

            if (stage == 2) {
                val lanternX = cx + 165f
                val lanternY = cy - 55f
                paint.shader = RadialGradient(
                    lanternX, lanternY, 130f,
                    Color.argb(185, 248, 194, 106),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(lanternX, lanternY, 130f, paint)
                paint.shader = null
                paint.color = Color.rgb(252, 214, 132)
                canvas.drawRoundRect(RectF(lanternX - 18f, lanternY - 26f, lanternX + 18f, lanternY + 26f), 8f, 8f, paint)
            }
        }

        val fireflies = if (stage == 2) 14 else 6 + stage * 2
        for (f in 0 until fireflies) {
            val angle = (f.toFloat() / fireflies) * (Math.PI * 2.0) + variationSeed + stage
            val radiusX = 140 + (f % 3) * 48
            val fx = (cx + cos(angle) * radiusX).toFloat()
            val fy = (cy - 65 + sin(angle) * 90).toFloat()
            paint.color = Color.argb(215, 248, 210, 122)
            canvas.drawCircle(fx, fy, 6.0f, paint)
        }

        FileOutputStream(destFile).use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
            out.flush()
        }
        bmp.recycle()
        return destFile.exists() && destFile.length() > 1024
    }
}
