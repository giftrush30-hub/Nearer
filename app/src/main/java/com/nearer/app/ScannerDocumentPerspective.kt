package com.nearer.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

internal data class ScannerDocumentCorners(
    val topLeft: Pair<Float, Float>,
    val topRight: Pair<Float, Float>,
    val bottomRight: Pair<Float, Float>,
    val bottomLeft: Pair<Float, Float>
)

internal object ScannerDocumentPerspective {
    private const val MAX_ANALYSIS_EDGE = 360
    private const val THETA_STEPS = 180

    /** Finds four strong, near-straight page boundaries using a bounded Hough transform. */
    fun detect(width: Int, height: Int, pixels: IntArray): ScannerDocumentCorners? {
        if (width < 80 || height < 80 || pixels.size != width * height) return null
        val gray = IntArray(pixels.size) { index ->
            val c = pixels[index]
            ((android.graphics.Color.red(c) * 299 +
                android.graphics.Color.green(c) * 587 +
                android.graphics.Color.blue(c) * 114) / 1000)
        }
        fun fallback() = detectBrightPageQuad(width, height, gray)
        // Prefer the deterministic high-contrast sheet contour when it is clear;
        // use Hough lines for low-contrast or textured scenes.
        fallback()?.let { return it }
        val diag = hypot(width.toDouble(), height.toDouble()).roundToInt()
        val rhoSize = diag * 2 + 1
        val accumulator = IntArray(THETA_STEPS * rhoSize)
        val cosines = DoubleArray(THETA_STEPS) { cos(Math.toRadians(it.toDouble())) }
        val sines = DoubleArray(THETA_STEPS) { sin(Math.toRadians(it.toDouble())) }
        val edgePoints = ArrayList<Pair<Int, Int>>(width * height / 8)

        for (y in 1 until height - 1 step 1) {
            for (x in 1 until width - 1 step 1) {
                val i = y * width + x
                val gx = -gray[i - width - 1] + gray[i - width + 1] -
                    2 * gray[i - 1] + 2 * gray[i + 1] -
                    gray[i + width - 1] + gray[i + width + 1]
                val gy = -gray[i - width - 1] - 2 * gray[i - width] - gray[i - width + 1] +
                    gray[i + width - 1] + 2 * gray[i + width] + gray[i + width + 1]
                val strength = abs(gx) + abs(gy)
                if (strength >= 170) {
                    edgePoints += x to y
                }
            }
        }
        if (edgePoints.size < 40) return fallback()
        val stride = max(1, edgePoints.size / 14_000)
        edgePoints.forEachIndexed { index, point ->
            if (index % stride == 0) {
                for (theta in 0 until THETA_STEPS) {
                    val rho = (point.first * cosines[theta] + point.second * sines[theta]).roundToInt() + diag
                    if (rho in 0 until rhoSize) accumulator[theta * rhoSize + rho]++
                }
            }
        }

        data class Line(val theta: Int, val rho: Int, val votes: Int)
        fun candidates(vertical: Boolean): List<Line> {
            val result = ArrayList<Line>()
            val angleRange = if (vertical) listOf(0..30, 150..179) else listOf(60..120)
            for (range in angleRange) for (theta in range) {
                for (rho in 0 until rhoSize) {
                    val votes = accumulator[theta * rhoSize + rho]
                    if (votes < max(6, min(width, height) / 24)) continue
                    var peak = true
                    for (dt in -2..2) for (dr in -5..5) {
                        if (dt == 0 && dr == 0) continue
                        val t = theta + dt
                        val r = rho + dr
                        if (t in 0 until THETA_STEPS && r in 0 until rhoSize &&
                            accumulator[t * rhoSize + r] > votes) peak = false
                    }
                    if (peak) result += Line(theta, rho - diag, votes)
                }
            }
            return result.sortedByDescending { it.votes }.take(36)
        }

        val verticalLines = candidates(true)
        val horizontalLines = candidates(false)
        fun linePointX(line: Line): Double {
            val theta = Math.toRadians(line.theta.toDouble())
            return line.rho / cos(theta)
        }
        fun linePointY(line: Line): Double {
            val theta = Math.toRadians(line.theta.toDouble())
            return line.rho / sin(theta).coerceAtLeast(0.0001)
        }
        fun bestPair(lines: List<Line>, vertical: Boolean): Pair<Line, Line>? {
            var best: Pair<Line, Line>? = null
            var bestScore = Double.NEGATIVE_INFINITY
            for (i in lines.indices) for (j in i + 1 until lines.size) {
                val a = lines[i]; val b = lines[j]
                // A page's opposite boundaries have parallel normals. Without
                // this guard, two Hough representations of the same edge (near
                // 0° and 180°) can be mistaken for the left/right pair.
                val rawAngleGap = abs(a.theta - b.theta)
                val angleGap = min(rawAngleGap, THETA_STEPS - rawAngleGap)
                if (angleGap > 10) continue
                val av = if (vertical) linePointX(a) else linePointY(a)
                val bv = if (vertical) linePointX(b) else linePointY(b)
                val span = abs(av - bv)
                val dimension = if (vertical) width else height
                if (span < dimension * 0.35 || span > dimension * 1.12) continue
                val score = (a.votes + b.votes).toDouble() + span / dimension * 20.0
                if (score > bestScore) { bestScore = score; best = a to b }
            }
            return best
        }
        val vp = bestPair(verticalLines, true) ?: return fallback()
        val hp = bestPair(horizontalLines, false) ?: return fallback()
        val vertical = listOf(vp.first, vp.second).sortedBy { linePointX(it) }
        val horizontal = listOf(hp.first, hp.second).sortedBy { linePointY(it) }

        fun intersection(v: Line, h: Line): Pair<Float, Float>? {
            val a = cosines[v.theta]; val b = sines[v.theta]
            val c = cosines[h.theta]; val d = sines[h.theta]
            val determinant = a * d - b * c
            if (abs(determinant) < 0.15) return null
            val x = (v.rho * d - b * h.rho) / determinant
            val y = (a * h.rho - v.rho * c) / determinant
            if (!x.isFinite() || !y.isFinite()) return null
            return x.toFloat() to y.toFloat()
        }
        val corners = ScannerDocumentCorners(
            intersection(vertical[0], horizontal[0]) ?: return fallback(),
            intersection(vertical[1], horizontal[0]) ?: return fallback(),
            intersection(vertical[1], horizontal[1]) ?: return fallback(),
            intersection(vertical[0], horizontal[1]) ?: return fallback()
        )
        val points = listOf(corners.topLeft, corners.topRight, corners.bottomRight, corners.bottomLeft)
        if (points.any { it.first !in -width * 0.08f..width * 1.08f || it.second !in -height * 0.08f..height * 1.08f }) return fallback()
        val turns = points.indices.map { i ->
            val a = points[i]
            val b = points[(i + 1) % points.size]
            val c = points[(i + 2) % points.size]
            (b.first - a.first) * (c.second - b.second) -
                (b.second - a.second) * (c.first - b.first)
        }
        if (turns.any { abs(it) < 0.01f } || !(turns.all { it > 0f } || turns.all { it < 0f })) return fallback()
        val area = abs(points.indices.sumOf { i ->
            val a = points[i]; val b = points[(i + 1) % points.size]
            (a.first.toDouble() * b.second - b.first.toDouble() * a.second)
        }) / 2.0
        if (area < width.toDouble() * height * 0.20) return fallback()
        return corners
    }


    /**
     * Conservative fallback for a high-contrast sheet on a darker surface.
     * Uses a dominant bright region and its four diagonal extrema; it rejects
     * low-contrast scenes rather than guessing page corners.
     */
    private fun detectBrightPageQuad(width: Int, height: Int, gray: IntArray): ScannerDocumentCorners? {
        if (gray.size != width * height) return null
        var borderTotal = 0L
        var borderCount = 0
        for (x in 0 until width) {
            borderTotal += gray[x]; borderCount++
            borderTotal += gray[(height - 1) * width + x]; borderCount++
        }
        for (y in 1 until height - 1) {
            borderTotal += gray[y * width]; borderCount++
            borderTotal += gray[y * width + width - 1]; borderCount++
        }
        val borderMean = borderTotal.toDouble() / borderCount.coerceAtLeast(1)
        val peak = gray.maxOrNull() ?: return null
        if (peak - borderMean < 55.0) return null
        val threshold = (borderMean + peak) / 2.0
        var minSum = Int.MAX_VALUE
        var maxSum = Int.MIN_VALUE
        var minDiff = Int.MAX_VALUE
        var maxDiff = Int.MIN_VALUE
        var topLeft = 0 to 0
        var topRight = 0 to 0
        var bottomRight = 0 to 0
        var bottomLeft = 0 to 0
        var brightCount = 0
        for (y in 0 until height) for (x in 0 until width) {
            if (gray[y * width + x] < threshold) continue
            brightCount++
            val sum = x + y
            val diff = x - y
            if (sum < minSum) { minSum = sum; topLeft = x to y }
            if (sum > maxSum) { maxSum = sum; bottomRight = x to y }
            if (diff < minDiff) { minDiff = diff; bottomLeft = x to y }
            if (diff > maxDiff) { maxDiff = diff; topRight = x to y }
        }
        val imageArea = width.toLong() * height
        if (brightCount < imageArea * 0.20 || brightCount > imageArea * 0.92) return null
        val corners = ScannerDocumentCorners(
            topLeft = topLeft.first.toFloat() to topLeft.second.toFloat(),
            topRight = topRight.first.toFloat() to topRight.second.toFloat(),
            bottomRight = bottomRight.first.toFloat() to bottomRight.second.toFloat(),
            bottomLeft = bottomLeft.first.toFloat() to bottomLeft.second.toFloat()
        )
        val points = listOf(corners.topLeft, corners.topRight, corners.bottomRight, corners.bottomLeft)
        if (points.any { it.first !in 0f..(width - 1).toFloat() || it.second !in 0f..(height - 1).toFloat() }) return null
        val area = abs(points.indices.sumOf { i ->
            val a = points[i]; val b = points[(i + 1) % points.size]
            a.first.toDouble() * b.second - b.first.toDouble() * a.second
        }) / 2.0
        if (area < imageArea * 0.20) return null
        return corners
    }

    fun straighten(file: File): Boolean {
        require(file.isFile) { "The selected page is missing." }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "The page could not be opened." }
        var sample = 1
        while (max(bounds.outWidth / sample, bounds.outHeight / sample) > 2400) sample *= 2
        val decoded = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }) ?: throw IllegalArgumentException("The page could not be opened.")
        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val orientationMatrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> orientationMatrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> orientationMatrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                orientationMatrix.setRotate(180f)
                orientationMatrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                orientationMatrix.setRotate(90f)
                orientationMatrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> orientationMatrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                orientationMatrix.setRotate(-90f)
                orientationMatrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> orientationMatrix.setRotate(-90f)
        }
        val source = if (orientation == ExifInterface.ORIENTATION_NORMAL ||
            orientation == ExifInterface.ORIENTATION_UNDEFINED
        ) decoded else Bitmap.createBitmap(
            decoded, 0, 0, decoded.width, decoded.height, orientationMatrix, true
        ).also { decoded.recycle() }
        val analysisScale = min(1f, MAX_ANALYSIS_EDGE.toFloat() / max(source.width, source.height))
        val analysis = if (analysisScale < 1f) Bitmap.createScaledBitmap(
            source, (source.width * analysisScale).roundToInt().coerceAtLeast(1),
            (source.height * analysisScale).roundToInt().coerceAtLeast(1), true
        ) else source
        val corners = try {
            val pixels = IntArray(analysis.width * analysis.height)
            analysis.getPixels(pixels, 0, analysis.width, 0, 0, analysis.width, analysis.height)
            detect(analysis.width, analysis.height, pixels)
        } finally {
            if (analysis !== source) analysis.recycle()
        } ?: run { source.recycle(); throw IllegalArgumentException("We could not find all four page edges. Try better light and keep the whole page in view.") }

        val scaleX = source.width.toFloat() / (if (analysisScale < 1f) (source.width * analysisScale).roundToInt() else source.width)
        val scaleY = source.height.toFloat() / (if (analysisScale < 1f) (source.height * analysisScale).roundToInt() else source.height)
        val points = listOf(corners.topLeft, corners.topRight, corners.bottomRight, corners.bottomLeft)
            .map { it.first * scaleX to it.second * scaleY }
        val tl = points[0]; val tr = points[1]; val br = points[2]; val bl = points[3]
        val outWidth = max(hypot((tr.first - tl.first).toDouble(), (tr.second - tl.second).toDouble()),
            hypot((br.first - bl.first).toDouble(), (br.second - bl.second).toDouble())).roundToInt().coerceIn(200, 2400)
        val outHeight = max(hypot((bl.first - tl.first).toDouble(), (bl.second - tl.second).toDouble()),
            hypot((br.first - tr.first).toDouble(), (br.second - tr.second).toDouble())).roundToInt().coerceIn(200, 2400)
        val output = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.RGB_565)
        try {
            val sourcePoints = floatArrayOf(tl.first, tl.second, tr.first, tr.second, br.first, br.second, bl.first, bl.second)
            val destinationPoints = floatArrayOf(0f, 0f, outWidth.toFloat(), 0f, outWidth.toFloat(), outHeight.toFloat(), 0f, outHeight.toFloat())
            val matrix = Matrix()
            check(matrix.setPolyToPoly(sourcePoints, 0, destinationPoints, 0, 4)) { "The page corners could not be corrected." }
            Canvas(output).apply {
                drawColor(Color.WHITE)
                drawBitmap(source, matrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            }
            ScannerAtomicFile.write(file, ".straighten.part") { stream ->
                check(output.compress(Bitmap.CompressFormat.JPEG, 94, stream)) { "The corrected page could not be saved." }
            }
        } finally {
            output.recycle()
            source.recycle()
        }
        return true
    }
}
