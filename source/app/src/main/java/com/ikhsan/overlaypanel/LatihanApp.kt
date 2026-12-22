package com.ikhsan.overlaypanel

import android.app.Application
import android.util.Log
import org.opencv.android.OpenCVLoader
import java.io.File
import kotlin.system.exitProcess

class LatihanApp : Application() {

    companion object {
        @Volatile
        var openCvReady: Boolean = false
            private set
    }

    override fun onCreate() {
        super.onCreate()

        // Crash handler bawaan
        Thread.setDefaultUncaughtExceptionHandler { _, e ->
            try {
                val dir = getExternalFilesDir(null) ?: filesDir
                File(dir, "crash.txt").writeText(
                    "Latihan Biliar crash\n" +
                    Log.getStackTraceString(e)
                )
            } catch (_: Exception) {
            }

            exitProcess(1)
        }

        // Inisialisasi OpenCV
        initializeOpenCV()
    }

    private fun initializeOpenCV() {
        try {
            openCvReady = OpenCVLoader.initLocal()

            val status = if (openCvReady) {
                "OpenCV berhasil dimuat"
            } else {
                "OpenCV gagal dimuat"
            }

            Log.i("LatihanOpenCV", status)

            val dir = getExternalFilesDir(null) ?: filesDir
            File(dir, "opencv_status.txt").writeText(status)

        } catch (e: Exception) {
            openCvReady = false
            Log.e("LatihanOpenCV", "Initialization error", e)

        } catch (e: UnsatisfiedLinkError) {
            openCvReady = false
            Log.e("LatihanOpenCV", "Native library error", e)
        }
    }
}
