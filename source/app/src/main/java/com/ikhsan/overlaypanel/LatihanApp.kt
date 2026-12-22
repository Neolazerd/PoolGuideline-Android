package com.ikhsan.overlaypanel

import android.app.Application
import android.util.Log
import java.io.File
import kotlin.system.exitProcess

/**
 * Penangkap crash: menulis stack trace ke folder file aplikasi
 * (Android/data/com.ikhsan.latihanbiliar/files/crash.txt)
 * supaya error bisa dibaca lewat Termux bila aplikasi gagal dibuka.
 */
class LatihanApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Thread.setDefaultUncaughtExceptionHandler { _, e ->
            try {
                val dir = getExternalFilesDir(null) ?: filesDir
                File(dir, "crash.txt").writeText(
                    "Latihan Biliar crash\n" + Log.getStackTraceString(e)
                )
            } catch (_: Exception) {
            }
            exitProcess(1)
        }
    }
}
