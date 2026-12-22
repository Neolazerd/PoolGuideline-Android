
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
import kotlin.math.hypot

/**
 * Deteksi bola pada gambar latihan lokal.
 */
object BallDetector {

    data class DetectedBall(
        val x: Float,
        val y: Float,
        val radius: Float
    )

    // Deteksi bola putih (fungsi sebelumnya).
    fun detectCue(bitmap: Bitmap): DetectedBall? {
        return detect(bitmap, null, null, true)
    }

    // Deteksi bola terdekat dari posisi ketukan.
    fun detectNearestBall(
        bitmap: Bitmap,
        tapX: Float,
        tapY: Float
    ): DetectedBall? {
        return detect(bitmap, tapX, tapY, false)
    }

    private fun detect(
        bitmap: Bitmap,
        tapX: Float?,
        tapY: Float?,
        whiteOnly: Boolean
    ): DetectedBall? {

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

            if (whiteOnly) {
                Imgproc.cvtColor(
                    rgb,
                    hsv,
                    Imgproc.COLOR_RGB2HSV
                )

                Core.inRange(
                    hsv,
                    Scalar(0.0, 0.0, 190.0),
                    Scalar(180.0, 65.0, 255.0),
                    mask
                )
            } else {
                Imgproc.cvtColor(
                    rgb,
                    mask,
                    Imgproc.COLOR_RGB2GRAY
                )
            }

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
                if (whiteOnly) 15.0 else 18.0,
                minRadius,
                maxRadius
            )

            if (circles.empty()) return null

            if (whiteOnly && circles.cols() != 1) {
                return null
            }

            var nearest: DetectedBall? = null
            var nearestDistance = Float.MAX_VALUE

            for (i in 0 until circles.cols()) {

                val result = circles.get(0, i)
                    ?: continue

                if (result.size < 3) continue

                val ball = DetectedBall(
                    x = result[0].toFloat(),
                    y = result[1].toFloat(),
                    radius = result[2].toFloat()
                )

                if (tapX == null || tapY == null) {
                    return ball
                }

                val distance = hypot(
                    ball.x - tapX,
                    ball.y - tapY
                )

                val snapDistance = ball.radius * 2f

                if (distance <= snapDistance &&
                    distance < nearestDistance
                ) {
                    nearestDistance = distance
                    nearest = ball
                }
            }

            return nearest

        } finally {
            rgba.release()
            rgb.release()
            hsv.release()
            mask.release()
            circles.release()
        }
    }
}
