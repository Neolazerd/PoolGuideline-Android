
package com.ikhsan.overlaypanel

import android.graphics.Bitmap
import org.opencv.android.Utils
import org.opencv.android.OpenCVLoader
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.min

/**
 * Deteksi bola putih dari gambar latihan lokal.
 */
object BallDetector {

    data class DetectedBall(
        val x: Float,
        val y: Float,
        val radius: Float
    )

    fun detectCue(bitmap: Bitmap): DetectedBall? {

        if (!OpenCVLoader.initLocal()) return null
        if (bitmap.width < 32 || bitmap.height < 32) return null

        val rgba = Mat()
        val rgb = Mat()
        val hsv = Mat()
        val mask = Mat()
        val circles = Mat()

        try {

            Utils.bitmapToMat(bitmap, rgba)

            Imgproc.cvtColor(
                rgba,
                rgb,
                Imgproc.COLOR_RGBA2RGB
            )

            Imgproc.cvtColor(
                rgb,
                hsv,
                Imgproc.COLOR_RGB2HSV
            )

            // Seleksi warna putih.
            Core.inRange(
                hsv,
                Scalar(0.0, 0.0, 190.0),
                Scalar(180.0, 65.0, 255.0),
                mask
            )

            Imgproc.GaussianBlur(
                mask,
                mask,
                Size(5.0, 5.0),
                1.5
            )

            val scale = min(
                bitmap.width / 800.0,
                bitmap.height / 420.0
            )

            val minRadius =
                (8.0 * scale).toInt().coerceAtLeast(2)

            val maxRadius =
                (18.0 * scale).toInt()
                    .coerceAtLeast(minRadius + 1)

            Imgproc.HoughCircles(
                mask,
                circles,
                Imgproc.HOUGH_GRADIENT,
                1.2,
                maxRadius * 2.0,
                100.0,
                15.0,
                minRadius,
                maxRadius
            )

            if (circles.empty()) return null

            // Jika ambigu, jangan memilih bola sembarangan.
            if (circles.cols() != 1) return null

            val result = circles.get(0, 0)
                ?: return null

            if (result.size < 3) return null

            return DetectedBall(
                x = result[0].toFloat(),
                y = result[1].toFloat(),
                radius = result[2].toFloat()
            )

        } finally {

            rgba.release()
            rgb.release()
            hsv.release()
            mask.release()
            circles.release()
        }
    }
}
