package com.ikhsan.overlaypanel

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.app.Activity
import android.app.AlertDialog
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Simulator biliar mandiri untuk latihan membaca garis:
 * garis bidik, bola hantu (ghost ball), arah bola target,
 * dan garis defleksi cue ball (tangent) — semuanya bisa
 * pantul di bantalan. Tidak terhubung ke
 * game apa pun -- fisika + prediksi dihitung lokal.
 */
class SimulatorActivity : Activity() {

    private lateinit var pool: PoolView
    private lateinit var status: TextView
    private lateinit var scoreText: TextView
    private lateinit var prefs: PanelPrefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = PanelPrefs(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Ui.BG)
            setPadding(Ui.dp(context, 16), Ui.dp(context, 10),
                Ui.dp(context, 16), Ui.dp(context, 16))
        }
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Ui.BG)
            addView(root)
        }
        val titleView = TextView(this).apply {
            text = "Simulator Biliar"
            setTextColor(Ui.TEXT)
            textSize = 16f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        root.addView(titleView)
        val descView = TextView(this).apply {
            text = "Seret di meja untuk membidik. Garis bisa pantul di bantalan: " +
                "cyan = arah bola target, kuning putus-putus = defleksi cue ball. " +
                "Atur English (kiri/kanan) dan Spin (draw/follow) untuk melatih " +
                "kontrol cue ball setelah tabrakan dan pantulan."
            setTextColor(Ui.MUTED)
            textSize = 13f
            setPadding(0, Ui.dp(context, 6), 0, Ui.dp(context, 12))
        }
        root.addView(descView)

        pool = PoolView(this, prefs,
            onStatus = { msg -> status.text = msg },
            onScore = { msg -> scoreText.text = msg })
        root.addView(pool)

        status = TextView(this).apply {
            text = "Siap membidik."
            setTextColor(Ui.MUTED)
            textSize = 13f
            setPadding(0, Ui.dp(context, 8), 0, Ui.dp(context, 8))
        }
        root.addView(status)

        scoreText = TextView(this).apply {
            text = "Tantangan OFF."
            setTextColor(Ui.accent)
            textSize = 13f
            setPadding(0, 0, 0, Ui.dp(context, 8))
        }
        root.addView(scoreText)

        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btnAim = Button(this).apply { text = "\u25CE Bidik" }
        val btnMove = Button(this).apply { text = "\u2725 Atur" }
        val btnLines = Button(this).apply { text = "\u2571 ON" }
        val btnLinesOnly = Button(this).apply { text = "\u25D0 OFF" }
        row1.addView(btnAim); row1.addView(btnMove); row1.addView(btnLines)
        row1.addView(btnLinesOnly)
        root.addView(row1)

        val row2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        row2.addView(TextView(this).apply {
            text = "Pwr"
            setTextColor(Ui.MUTED)
            textSize = 13f
        })
        val powerBar = SeekBar(this).apply {
            max = 95
            progress = prefs.int("sim_power", 55) - 5
            layoutParams = LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val powerVal = TextView(this).apply {
            text = prefs.int("sim_power", 55).toString()
            setTextColor(Ui.accent)
            textSize = 14f
        }
        row2.addView(powerBar); row2.addView(powerVal)
        root.addView(row2)

        val row3 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btnShoot = Button(this).apply { text = "\u25B6 Tembak" }
        val btnReset = Button(this).apply { text = "\u21BA Reset" }
        val btnBounce = Button(this).apply { text = "\u2922 6x" }
        row3.addView(btnShoot); row3.addView(btnReset); row3.addView(btnBounce)
        root.addView(row3)

        val row4 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btnLayout = Button(this).apply { text = "\u25A6 Latihan" }
        val btnChallenge = Button(this).apply { text = "\u2605 OFF" }
        val btnSpinReset = Button(this).apply { text = "\u25CE Spin" }
        row4.addView(btnSpinReset)
        root.addView(row4)

        fun spinXLabel(v: Int): String = when {
            v < 0 -> "Kiri ${-v}"
            v > 0 -> "Kanan $v"
            else -> "0"
        }
        fun spinYLabel(v: Int): String = when {
            v < 0 -> "Draw ${-v}"
            v > 0 -> "Follow $v"
            else -> "Stun"
        }

        val rowSpinX = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        rowSpinX.addView(TextView(this).apply {
            text = "Eng"
            setTextColor(Ui.MUTED)
            textSize = 13f
        })
        val spinXBar = SeekBar(this).apply {
            max = 200
            progress = prefs.int("sim_spin_x", 0).coerceIn(-100, 100) + 100
            layoutParams = LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val spinXVal = TextView(this).apply {
            text = spinXLabel(prefs.int("sim_spin_x", 0))
            setTextColor(Ui.accent)
            textSize = 14f
        }
        rowSpinX.addView(spinXBar); rowSpinX.addView(spinXVal)
        root.addView(rowSpinX)

        val rowSpinY = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        rowSpinY.addView(TextView(this).apply {
            text = "Spin"
            setTextColor(Ui.MUTED)
            textSize = 13f
        })
        val spinYBar = SeekBar(this).apply {
            max = 200
            progress = prefs.int("sim_spin_y", 0).coerceIn(-100, 100) + 100
            layoutParams = LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val spinYVal = TextView(this).apply {
            text = spinYLabel(prefs.int("sim_spin_y", 0))
            setTextColor(Ui.accent)
            textSize = 14f
        }
        rowSpinY.addView(spinYBar); rowSpinY.addView(spinYVal)
        root.addView(rowSpinY)

        val rowFine = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btnFineM1 = Button(this).apply { text = "-1\u00B0" }
        val btnFineM01 = Button(this).apply { text = "-0,1\u00B0" }
        val btnFineP01 = Button(this).apply { text = "+0,1\u00B0" }
        val btnFineP1 = Button(this).apply { text = "+1\u00B0" }
        rowFine.addView(btnFineM1); rowFine.addView(btnFineM01)
        rowFine.addView(btnFineP01); rowFine.addView(btnFineP1)
        root.addView(rowFine)

        // Setting ukuran meja: lebar & tinggi dalam persen layar (40-100%).
        pool.tableScaleW = prefs.int("sim_table_w", 90).coerceIn(40, 100)
        pool.tableScaleH = prefs.int("sim_table_h", 85).coerceIn(40, 100)
        fun tableSizeRow(label: String, awal: Int,
                         simpan: (Int) -> Unit): LinearLayout {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
            }
            row.addView(TextView(this).apply {
                text = label
                setTextColor(Ui.MUTED)
                textSize = 13f
            })
            val valText = TextView(this).apply {
                text = "$awal%"
                setTextColor(Ui.accent)
                textSize = 14f
            }
            val bar = SeekBar(this).apply {
                max = 60
                progress = awal - 40
                layoutParams = LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnSeekBarChangeListener(
                    object : SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(
                            sb: SeekBar?, p: Int, fromUser: Boolean) {
                            val persen = p + 40
                            valText.text = "$persen%"
                            simpan(persen)
                            pool.requestLayout()
                            pool.invalidate()
                        }
                        override fun onStartTrackingTouch(sb: SeekBar?) = Unit
                        override fun onStopTrackingTouch(sb: SeekBar?) = Unit
                    })
            }
            row.addView(bar); row.addView(valText)
            return row
        }
        val rowTableW = tableSizeRow("Lebar meja", pool.tableScaleW) { persen ->
            pool.tableScaleW = persen
            prefs.putInt("sim_table_w", persen)
        }
        val rowTableH = tableSizeRow("Tinggi meja", pool.tableScaleH) { persen ->
            pool.tableScaleH = persen
            prefs.putInt("sim_table_h", persen)
        }
        root.addView(rowTableW)
        root.addView(rowTableH)

        // Geser/resize meja manual, lalu dikunci kalau sudah pas.
        pool.translationX = prefs.int("sim_table_dx", 0).toFloat()
        pool.translationY = prefs.int("sim_table_dy", 0).toFloat()
        val rowEditSize = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val btnEditSize = Button(this).apply {
            text = "\u270B Geser/Resize Meja"
            textSize = 12f
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnLockSize = Button(this).apply {
            text = "\uD83D\uDD12 Kunci Ukuran"
            textSize = 12f
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        rowEditSize.addView(btnEditSize)
        rowEditSize.addView(btnLockSize)
        root.addView(rowEditSize)

        // Gambar tampilan meja dari galeri/file HP.
        val tableImageFile = java.io.File(filesDir, "table_bg.png")
        if (tableImageFile.exists()) {
            pool.tableBitmap = BitmapFactory.decodeFile(tableImageFile.path)
        }
        val rowTableImage = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val btnTableImage = Button(this).apply {
            text = "\uD83D\uDDBC Gambar Meja"
            textSize = 12f
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "image/*"
                }
                startActivityForResult(intent, 4101)
            }
        }
        val btnTableImageReset = Button(this).apply {
            text = "Hapus Gambar"
            textSize = 12f
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                tableImageFile.delete()
                pool.tableBitmap = null
                pool.invalidate()
                status.text = "Gambar meja dihapus, kembali ke meja hijau."
            }
        }
        rowTableImage.addView(btnTableImage)
        rowTableImage.addView(btnTableImageReset)
        root.addView(rowTableImage)

        pool.showBalls = false

        // Menu setting ringkas seperti icon di atas meja.
        // Ukuran meja (PoolView) tidak diubah: tetap selebar layar.
        listOf(btnAim, btnMove, btnLines, btnLinesOnly, btnShoot, btnReset,
            btnBounce, btnLayout, btnChallenge, btnSpinReset,
            btnFineM1, btnFineM01, btnFineP01, btnFineP1).forEach { b ->
            b.textSize = 11f
            b.isAllCaps = false
            b.minHeight = Ui.dp(this, 36)
            b.minimumHeight = Ui.dp(this, 36)
            b.setPadding(Ui.dp(this, 2), Ui.dp(this, 2),
                Ui.dp(this, 2), Ui.dp(this, 2))
            b.layoutParams = LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        // Meja sebesar layar (landscape) seperti file aslinya;
        // semua setting masuk ke tombol Menu.
        // Lepas dulu semua view dari root lama, kalau tidak addView
        // melempar "child already has a parent" dan layar gelap.
        root.removeAllViews()
        val menuContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Ui.BG)
            setPadding(Ui.dp(context, 12), Ui.dp(context, 8),
                Ui.dp(context, 12), Ui.dp(context, 8))
            addView(row1)
            addView(row3)
            addView(row4)
            addView(row2)
            addView(rowSpinX)
            addView(rowSpinY)
            addView(rowFine)
            addView(rowTableW)
            addView(rowTableH)
            addView(rowEditSize)
                        addView(rowTableImage)

            addView(Button(this@SimulatorActivity).apply {
                text = "Auto Snap Cue"
                textSize = 12f
                isAllCaps = false

                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )

                setOnClickListener {
                    pool.autoSnapCue()
                }
            })

            addView(descView)
        }
        val frame = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#14301F"))
        }
        pool.setBackgroundColor(Color.parseColor("#14532D"))
        frame.addView(pool, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT,
            android.view.Gravity.CENTER))
        status.setBackgroundColor(0xAA0B0E13.toInt())
        status.setPadding(Ui.dp(this, 8), Ui.dp(this, 4),
            Ui.dp(this, 8), Ui.dp(this, 4))
        frame.addView(status, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            android.view.Gravity.BOTTOM or android.view.Gravity.START))
        scoreText.setBackgroundColor(0xAA0B0E13.toInt())
        scoreText.setPadding(Ui.dp(this, 8), Ui.dp(this, 4),
            Ui.dp(this, 8), Ui.dp(this, 4))
        frame.addView(scoreText, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            android.view.Gravity.BOTTOM or android.view.Gravity.END))
        val btnMenu = Button(this).apply {
            text = "\u2630 Menu"
            textSize = 12f
            isAllCaps = false
            alpha = 0.9f
            setOnClickListener {
                (menuContent.parent as? android.view.ViewGroup)
                    ?.removeView(menuContent)
                AlertDialog.Builder(this@SimulatorActivity)
                    .setTitle("Setting")
                    .setView(ScrollView(this@SimulatorActivity).apply {
                        addView(menuContent)
                    })
                    .setPositiveButton("Tutup", null)
                    .show()
            }
        }
        frame.addView(btnMenu, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            android.view.Gravity.TOP or android.view.Gravity.END))

        // Tombol Menu bisa digeser/dipindah; ketuk tetap membuka panel.
        btnMenu.translationX = prefs.int("sim_menu_dx", 0).toFloat()
        btnMenu.translationY = prefs.int("sim_menu_dy", 0).toFloat()
        var menuStartRawX = 0f
        var menuStartRawY = 0f
        var menuStartTransX = 0f
        var menuStartTransY = 0f
        var menuMoved = false
        btnMenu.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    menuStartRawX = event.rawX
                    menuStartRawY = event.rawY
                    menuStartTransX = v.translationX
                    menuStartTransY = v.translationY
                    menuMoved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - menuStartRawX
                    val dy = event.rawY - menuStartRawY
                    if (kotlin.math.abs(dx) > 14f ||
                        kotlin.math.abs(dy) > 14f) {
                        menuMoved = true
                    }
                    if (menuMoved) {
                        val maxKiri = -(frame.width - v.width).toFloat()
                        val maxBawah = (frame.height - v.height).toFloat()
                        v.translationX = (menuStartTransX + dx)
                            .coerceIn(maxKiri, 0f)
                        v.translationY = (menuStartTransY + dy)
                            .coerceIn(0f, maxBawah)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (menuMoved) {
                        prefs.putInt("sim_menu_dx", v.translationX.toInt())
                        prefs.putInt("sim_menu_dy", v.translationY.toInt())
                        status.text = "Posisi tombol Menu disimpan."
                    } else if (event.action == MotionEvent.ACTION_UP) {
                        v.performClick()
                    }
                    true
                }
                else -> false
            }
        }

        // Tombol kunci bidik di sebelah Menu, bisa dipindah.
        pool.aimLocked = prefs.bool("sim_aim_locked", false)
        val btnAimLock = Button(this).apply {
            text = if (pool.aimLocked) "\uD83D\uDD12 Bidik"
                else "\uD83D\uDD13 Bidik"
            textSize = 12f
            isAllCaps = false
            alpha = 0.9f
            setOnClickListener {
                pool.aimLocked = !pool.aimLocked
                prefs.putBool("sim_aim_locked", pool.aimLocked)
                text = if (pool.aimLocked) "\uD83D\uDD12 Bidik"
                    else "\uD83D\uDD13 Bidik"
                status.text = if (pool.aimLocked)
                    "Bidik dikunci: sudut tidak berubah saat layar disentuh."
                else "Kunci bidik dibuka."
            }
        }
        frame.addView(btnAimLock, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            android.view.Gravity.TOP or android.view.Gravity.END))
        btnAimLock.translationX = prefs.int("sim_lock_dx", -330).toFloat()
        btnAimLock.translationY = prefs.int("sim_lock_dy", 0).toFloat()
        var lockStartRawX = 0f
        var lockStartRawY = 0f
        var lockStartTransX = 0f
        var lockStartTransY = 0f
        var lockMoved = false
        btnAimLock.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    lockStartRawX = event.rawX
                    lockStartRawY = event.rawY
                    lockStartTransX = v.translationX
                    lockStartTransY = v.translationY
                    lockMoved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - lockStartRawX
                    val dy = event.rawY - lockStartRawY
                    if (kotlin.math.abs(dx) > 14f ||
                        kotlin.math.abs(dy) > 14f) {
                        lockMoved = true
                    }
                    if (lockMoved) {
                        val maxKiri = -(frame.width - v.width).toFloat()
                        val maxBawah = (frame.height - v.height).toFloat()
                        v.translationX = (lockStartTransX + dx)
                            .coerceIn(maxKiri, 0f)
                        v.translationY = (lockStartTransY + dy)
                            .coerceIn(0f, maxBawah)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (lockMoved) {
                        prefs.putInt("sim_lock_dx", v.translationX.toInt())
                        prefs.putInt("sim_lock_dy", v.translationY.toInt())
                        status.text = "Posisi tombol kunci bidik disimpan."
                    } else if (event.action == MotionEvent.ACTION_UP) {
                        v.performClick()
                    }
                    true
                }
                else -> false
            }
        }

        fun refreshModeButtons() {
            btnAim.isEnabled = pool.mode != PoolView.Mode.BIDIK
            btnMove.isEnabled = pool.mode != PoolView.Mode.ATUR
            btnLines.text = if (pool.showLines) "\u2571 ON" else "\u2571 OFF"
            btnLinesOnly.text = if (pool.linesOnly) "\u25D0 ON" else "\u25D0 OFF"
            btnBounce.text = "\u2922 ${pool.maxBounces}x"
            btnLayout.text = "\u25A6 ${pool.layoutLabel()}"
            btnChallenge.text = if (pool.challenge) "\u2605 ON" else "\u2605 OFF"
        }
        btnAim.setOnClickListener {
            pool.mode = PoolView.Mode.BIDIK
            status.text = "Mode Bidik — seret di meja untuk mengarahkan garis."
            refreshModeButtons()
        }
        btnMove.setOnClickListener {
            pool.mode = PoolView.Mode.ATUR
            status.text = "Mode Atur Bola — seret bola untuk memindahkannya."
            refreshModeButtons()
        }
        btnLines.setOnClickListener {
            pool.showLines = !pool.showLines
            prefs.putBool("sim_lines", pool.showLines)
            pool.invalidate()
            refreshModeButtons()
        }
        btnLinesOnly.setOnClickListener {
            pool.linesOnly = !pool.linesOnly
            prefs.putBool("sim_linesonly", pool.linesOnly)
            status.text = if (pool.linesOnly)
                "Mode Garis Saja — meja dan bola disembunyikan, tinggal garisnya."
            else "Meja dan bola ditampilkan lagi."
            pool.invalidate()
            refreshModeButtons()
        }
        powerBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                pool.power = p + 5
                powerVal.text = pool.power.toString()
                prefs.putInt("sim_power", pool.power)
            }
            override fun onStartTrackingTouch(sb: SeekBar?) = Unit
            override fun onStopTrackingTouch(sb: SeekBar?) = Unit
        })
        btnBounce.setOnClickListener {
            // Siklus jatah pantul garis cue ball: 3 -> 6 -> 9 -> 12 -> 3.
            pool.maxBounces = when (pool.maxBounces) {
                3 -> 6; 6 -> 9; 9 -> 12; else -> 3
            }
            prefs.putInt("sim_bounces", pool.maxBounces)
            status.text = "Jatah pantul garis cue ball: ${pool.maxBounces}x " +
                "(bola target & defleksi ${maxOf(2, pool.maxBounces - 2)}x)."
            pool.invalidate()
            refreshModeButtons()
        }
        btnShoot.setOnClickListener { pool.shoot() }
        btnReset.setOnClickListener { pool.reset() }
        btnLayout.setOnClickListener {
            val nama = pool.cycleLayout()
            status.text = "Layout $nama. Meja di-reset, siap membidik."
            refreshModeButtons()
        }
        btnChallenge.setOnClickListener {
            pool.setChallenge(!pool.challenge)
            status.text = if (pool.challenge)
                "Mode Tantangan ON — masukkan bola target (nomor terendah) " +
                    "untuk poin. Bola lain 25, target 100 + bonus streak, scratch -50."
            else "Mode Tantangan OFF."
            refreshModeButtons()
        }
        btnSpinReset.setOnClickListener {
            spinXBar.progress = 100
            spinYBar.progress = 100
            status.text = "Spin direset ke tengah (stun, tanpa english)."
        }
        spinXBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                pool.spinX = p - 100
                spinXVal.text = spinXLabel(pool.spinX)
                prefs.putInt("sim_spin_x", pool.spinX)
                pool.invalidate()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) = Unit
            override fun onStopTrackingTouch(sb: SeekBar?) = Unit
        })
        spinYBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                pool.spinY = p - 100
                spinYVal.text = spinYLabel(pool.spinY)
                prefs.putInt("sim_spin_y", pool.spinY)
                pool.invalidate()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) = Unit
            override fun onStopTrackingTouch(sb: SeekBar?) = Unit
        })
        fun fineAim(deg: Float) {
            pool.nudgeAngle(deg)
            val a = String.format(java.util.Locale.US, "%.1f", pool.angleDegrees())
                .replace('.', ',')
            status.text = "Sudut bidik: $a\u00B0"
        }
        btnFineM1.setOnClickListener { fineAim(-1f) }
        btnFineM01.setOnClickListener { fineAim(-0.1f) }
        btnFineP01.setOnClickListener { fineAim(0.1f) }
        btnFineP1.setOnClickListener { fineAim(1f) }

        // Panel tombol arah untuk geser bidik presisi, bisa dipindah.
        fun nudgeAim(deg: Float) {
            pool.nudgeAngle(deg)
            val a = String.format(java.util.Locale.US, "%.1f",
                pool.angleDegrees()).replace('.', ',')
            status.text = "Sudut bidik: $a\u00B0"
        }
        fun arrowButton(label: String, deg: Float): Button {
            val b = Button(this).apply {
                text = label
                textSize = 16f
                isAllCaps = false
                alpha = 0.92f
                minWidth = 0
                minimumWidth = 0
                setPadding(Ui.dp(context, 10), Ui.dp(context, 4),
                    Ui.dp(context, 10), Ui.dp(context, 4))
                layoutParams = LinearLayout.LayoutParams(
                    Ui.dp(context, 52), Ui.dp(context, 44))
            }
            val handler = android.os.Handler(android.os.Looper.getMainLooper())
            var repeating: Runnable? = null
            b.setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        nudgeAim(deg)
                        repeating = object : Runnable {
                            override fun run() {
                                nudgeAim(deg)
                                handler.postDelayed(this, 90)
                            }
                        }
                        handler.postDelayed(repeating!!, 380)
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        repeating?.let { handler.removeCallbacks(it) }
                        repeating = null
                        true
                    }
                    else -> false
                }
            }
            return b
        }
        val dpad = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER_HORIZONTAL
            setBackgroundColor(0x660B0E13)
            setPadding(Ui.dp(context, 4), Ui.dp(context, 4),
                Ui.dp(context, 4), Ui.dp(context, 4))
        }
        val dpadTop = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER
        }
        dpadTop.addView(arrowButton("\u25B2", -1f))
        val dpadMid = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER
        }
        dpadMid.addView(arrowButton("\u25C0", -0.1f))
        val dpadHandle = TextView(this).apply {
            text = "\u2725"
            textSize = 18f
            gravity = android.view.Gravity.CENTER
            setTextColor(Ui.TEXT)
            layoutParams = LinearLayout.LayoutParams(
                Ui.dp(context, 52), Ui.dp(context, 44))
        }
        dpadMid.addView(dpadHandle)
        dpadMid.addView(arrowButton("\u25B6", 0.1f))
        val dpadBottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER
        }
        dpadBottom.addView(arrowButton("\u25BC", 1f))
        dpad.addView(dpadTop)
        dpad.addView(dpadMid)
        dpad.addView(dpadBottom)
        frame.addView(dpad, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            android.view.Gravity.BOTTOM or android.view.Gravity.START))
        dpad.translationX = prefs.int("sim_dpad_dx", 0).toFloat()
        dpad.translationY = prefs.int("sim_dpad_dy", -140).toFloat()
        var dpadStartRawX = 0f
        var dpadStartRawY = 0f
        var dpadStartTransX = 0f
        var dpadStartTransY = 0f
        dpadHandle.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    dpadStartRawX = event.rawX
                    dpadStartRawY = event.rawY
                    dpadStartTransX = dpad.translationX
                    dpadStartTransY = dpad.translationY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val maxKanan = (frame.width - dpad.width).toFloat()
                    val maxAtas = -(frame.height - dpad.height).toFloat()
                    dpad.translationX = (dpadStartTransX +
                        event.rawX - dpadStartRawX).coerceIn(0f, maxKanan)
                    dpad.translationY = (dpadStartTransY +
                        event.rawY - dpadStartRawY).coerceIn(maxAtas, 0f)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    prefs.putInt("sim_dpad_dx", dpad.translationX.toInt())
                    prefs.putInt("sim_dpad_dy", dpad.translationY.toInt())
                    status.text = "Posisi tombol arah disimpan."
                    true
                }
                else -> false
            }
        }

        btnEditSize.setOnClickListener {
            pool.editSize = true
            pool.invalidate()
            status.text = "Mode geser meja: seret meja untuk memindah, " +
                "tarik pojok kanan bawah untuk mengubah ukuran. " +
                "Kalau sudah pas, tekan \uD83D\uDD12 Kunci Ukuran di Menu."
        }
        btnLockSize.setOnClickListener {
            pool.editSize = false
            pool.invalidate()
            status.text = "Ukuran meja dikunci: lebar ${pool.tableScaleW}%, " +
                "tinggi ${pool.tableScaleH}%."
        }

        pool.power = prefs.int("sim_power", 55)
        if (prefs.int("sim_ui_fix", 0) < 5) {
            // v1.0.5: pastikan meja tampil, bukan mode Garis Saja (layar gelap)
            prefs.putBool("sim_lines", true)
            prefs.putBool("sim_linesonly", false)
            prefs.putInt("sim_ui_fix", 5)
        }
        pool.showLines = prefs.bool("sim_lines", true)
        pool.linesOnly = prefs.bool("sim_linesonly", false)
        pool.maxBounces = prefs.int("sim_bounces", 6)
            .takeIf { it in listOf(3, 6, 9, 12) } ?: 6
        pool.spinX = prefs.int("sim_spin_x", 0).coerceIn(-100, 100)
        pool.spinY = prefs.int("sim_spin_y", 0).coerceIn(-100, 100)
        refreshModeButtons()
        pool.notifyScore()
        val overlayButton = Button(this).apply {
            text = "Overlay"
            setOnClickListener { launchOverlay() }
        }
        frame.addView(overlayButton, FrameLayout.LayoutParams(-2, -2,
            android.view.Gravity.TOP or android.view.Gravity.START))
        setContentView(frame)
    }

    private fun launchOverlay() {
        if (!android.provider.Settings.canDrawOverlays(this)) {
            startActivity(Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                android.net.Uri.parse("package:$packageName")))
            return
        }
        startForegroundService(Intent(this, OverlayService::class.java))
        moveTaskToBack(true)
    }

    override fun onActivityResult(
        requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 4101 || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try {
            val bitmap = contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input)
            }
            if (bitmap == null) {
                status.text = "Gambar tidak bisa dibaca, coba gambar lain."
                return
            }
            java.io.File(filesDir, "table_bg.png").outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            pool.tableBitmap = bitmap
            pool.invalidate()
            status.text = "Tampilan meja diganti dengan gambar pilihanmu."
        } catch (e: Exception) {
            status.text = "Gagal memasang gambar meja: ${e.message}"
        }
    }
}

/** Meja biliar + fisika + garis prediksi. Koordinat logis 800x420. */
class PoolView(
    ctx: Context,
    private val prefs: PanelPrefs,
    private val onStatus: (String) -> Unit,
    private val onScore: (String) -> Unit
) : View(ctx) {

    enum class Mode { BIDIK, ATUR }
    enum class Layout(val label: String) {
        LATIHAN("Latihan"), SEMBILAN("9-Ball"), DELAPAN("8-Ball")
    }

    var mode: Mode = Mode.BIDIK
    var showLines: Boolean = true
    var transparentOverlay: Boolean = false
    var tapMoveCue: Boolean = false
    var overlayShowTable: Boolean = true
    var overlayTableAlpha: Int = 100
    var overlayLineScale: Float = 1f
    var overlayLineColor: Int = Color.WHITE
    private var lastCueTap = 0L
    private var lastCueX = 0f
    private var lastCueY = 0f
    private var cueDownX = 0f
    private var cueDownY = 0f
    private var cueTapValid = false
    private var cueDragArmed = false
    private var cueDragging = false
    private var cueRotateArmed = false
    private var cueRotating = false
    private var cueRotateOffset = 0f
    private var cueOffsetX = 0f
    private var cueOffsetY = 0f
    var linesOnly: Boolean = false
    var power: Int = 55
    /** Jatah pantul garis cue ball; bola target & defleksi = ini - 2. */
    var maxBounces: Int = 6
    /** English kiri (-100) .. kanan (+100). Mengubah sudut pantul bantalan. */
    var spinX: Int = 0
    /** Draw (-100) .. stun (0) .. follow (+100). Mengubah defleksi cue ball. */
    var spinY: Int = 0
    /** Ukuran meja dalam persen lebar/tinggi layar (40-100). */
    var tableScaleW: Int = 90
    var tableScaleH: Int = 85
    /** Mode geser/resize meja manual; mati = terkunci. */
    var editSize: Boolean = false
    /** Gambar tampilan meja pilihan pengguna; null = meja hijau bawaan. */
    var tableBitmap: Bitmap? = null
    private val overlayPocketBitmap: Bitmap by lazy { BitmapFactory.decodeResource(resources, com.ikhsan.overlaypanel.R.drawable.overlay_pockets) }
    /** Bidik dikunci: sentuhan tidak mengubah sudut bidik. */
    var aimLocked: Boolean = false
    /** Tampilkan bola; mati = meja + garis saja tanpa bola. */
    var showBalls: Boolean = false
    private var editStartRawX = 0f
    private var editStartRawY = 0f
    private var editStartScaleW = 90
    private var editStartScaleH = 85
    private var editStartTransX = 0f
    private var editStartTransY = 0f
    private var editResize = false
    private var edgeX = 0
    private var edgeY = 0
    private var startWidthPx = 0
    private var startHeightPx = 0
    var overlayWidthPx = 0
    var overlayHeightPx = 0
    private val singleAim = Runnable {
        if (!editSize && !aimLocked && tapMoveCue && lastCueTap != 0L) {
            angle = atan2(lastCueY / (height / H) - cue.y, lastCueX / (width / W) - cue.x)
            lastCueTap = 0L
            save(); invalidate()
        }
    }
    var layout: Layout = Layout.LATIHAN
        private set
    var challenge: Boolean = false
        private set

    private data class Ball(
        val n: Int, var x: Float, var y: Float,
        var vx: Float = 0f, var vy: Float = 0f,
        var pocketed: Boolean = false
    )

    companion object {
        const val W = 800f
        const val H = 420f
        const val RAIL = 20f
        const val R = 12f
        const val LEFT = RAIL
        const val RIGHT = W - RAIL
        const val TOP = RAIL
        const val BOTTOM = H - RAIL
    }

    private val pockets = listOf(
        LEFT to TOP, W / 2 to TOP, RIGHT to TOP,
        LEFT to BOTTOM, W / 2 to BOTTOM, RIGHT to BOTTOM
    )
    private val ballColors = mapOf(
        1 to Color.parseColor("#F6C90E"), 2 to Color.parseColor("#2456C8"),
        3 to Color.parseColor("#D63A2F"), 4 to Color.parseColor("#6D28A8"),
        5 to Color.parseColor("#F07818"), 6 to Color.parseColor("#12805C"),
        7 to Color.parseColor("#8C2B23"), 8 to Color.parseColor("#1B1B1F"),
        9 to Color.parseColor("#F6C90E"), 10 to Color.parseColor("#2456C8"),
        11 to Color.parseColor("#D63A2F"), 12 to Color.parseColor("#6D28A8"),
        13 to Color.parseColor("#F07818"), 14 to Color.parseColor("#12805C"),
        15 to Color.parseColor("#8C2B23")
    )

    private var cue = Ball(0, 200f, 210f)
    private var balls = defaultBalls()
    private var angle = 0f
    private var shooting = false
    private var scratch = false
    private val pocketedThisShot = mutableListOf<Int>()
    private var dragBall: Ball? = null
    private var aiming = false
    private var lastTs = 0L
    // Spin yang sedang hidup selama bola berjalan (meluruh seiring waktu).
    private var liveSpinX = 0f
    private var liveSpinY = 0f
    private var spinApplied = false
    // Mode Tantangan.
    private var score = 0
    private var shots = 0
    private var streak = 0
    private var bestScore = 0
    private var targetAtShot: Int? = null

    // Double tap khusus gambar latihan lokal, terpisah dari overlay.
    private var practiceTapTime = 0L
    private var practiceTapX = 0f
    private var practiceTapY = 0f
    private var practiceDownX = 0f
    private var practiceDownY = 0f
    private var practiceTapValid = false

    private fun snapPracticeCue(lx: Float, ly: Float) {
        if (shooting || editSize || transparentOverlay || aimLocked) return
        val bitmap = tableBitmap ?: return
        try {
            val ball = BallDetector.detectNearestBall(
                bitmap, lx * bitmap.width / W, ly * bitmap.height / H
            )
            if (ball == null) {
                onStatus("Bola tidak terdeteksi. Posisi cue tetap.")
                return
            }
            val x = ball.x * W / bitmap.width
            val y = ball.y * H / bitmap.height
            if (x !in (LEFT + R)..(RIGHT - R) ||
                y !in (TOP + R)..(BOTTOM - R)) {
                onStatus("Pusat bola di luar batas meja latihan.")
                return
            }
            cue.x = x
            cue.y = y
            cue.vx = 0f
            cue.vy = 0f
            cue.pocketed = false
            save()
            invalidate()
            onStatus("Precision Snap: X=${x.toInt()}, Y=${y.toInt()}")
        } catch (e: Exception) {
            onStatus("Precision Snap gagal: ${e.message}")
        }
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    fun capturePracticeFrame(): Bitmap? {
    if (width <= 0 || height <= 0) return null

    val bitmap = Bitmap.createBitmap(
        width,
        height,
        Bitmap.Config.ARGB_8888
    )

    val canvas = Canvas(bitmap)
    draw(canvas)

    return bitmap
}

    init {
        restore()
    }

    /** Bola di posisi rack: baris ke-[row], urutan ke-[idx] dari [count] bola. */
    private fun rackBall(n: Int, apexX: Float, row: Int, idx: Int, count: Int): Ball {
        val x = apexX + row * 20.8f
        val y = H / 2 + (idx - (count - 1) / 2f) * 24.5f
        return Ball(n, x, y)
    }

    // Logic bola dihapus: meja hanya cue + line predict.
    private fun ballsFor(l: Layout): MutableList<Ball> = mutableListOf()

    private fun defaultBalls() = ballsFor(layout)

    fun layoutLabel(): String = layout.label

    /** Ganti layout (Latihan -> 9-Ball -> 8-Ball), meja di-reset. */
    fun cycleLayout(): String {
        if (shooting) return layout.label
        layout = when (layout) {
            Layout.LATIHAN -> Layout.SEMBILAN
            Layout.SEMBILAN -> Layout.DELAPAN
            Layout.DELAPAN -> Layout.LATIHAN
        }
        prefs.putStr("sim_layout", layout.name)
        reset()
        return layout.label
    }

    // ---------- Mode Tantangan ----------

    private fun currentTarget(): Int? =
        balls.filter { !it.pocketed }.minByOrNull { it.n }?.n

    fun setChallenge(on: Boolean) {
        if (shooting) return
        challenge = on
        score = 0
        shots = 0
        streak = 0
        notifyScore()
        invalidate()
    }

    fun scoreText(): String {
        if (!challenge) return ""
        val t = currentTarget()
        val target = if (t != null) "bola $t" else "\u2014"
        return "Skor $score \u2022 Tembakan $shots \u2022 Streak $streak " +
            "\u2022 Target: $target \u2022 Terbaik $bestScore"
    }

    fun notifyScore() = onScore(scoreText())

    /** Geser sudut bidik halus (derajat), untuk latihan presisi. */
    fun nudgeAngle(deg: Float) {
        if (shooting) return
        angle += deg * (Math.PI / 180.0).toFloat()
        save()
        invalidate()
    }
    
fun autoSnapCue(): Boolean {
    if (shooting || editSize || transparentOverlay) return false

    val bitmap = tableBitmap

    if (bitmap == null) {
        onStatus("Masukkan gambar meja latihan terlebih dahulu.")
        return false
    }

    return try {
        val detected = BallDetector.detectCue(bitmap)

        if (detected == null) {
            onStatus("Bola putih tidak terdeteksi secara meyakinkan.")
            false
        } else {
            val logicalX = detected.x * W / bitmap.width
            val logicalY = detected.y * H / bitmap.height

            cue.x = logicalX.coerceIn(LEFT + R, RIGHT - R)
            cue.y = logicalY.coerceIn(TOP + R, BOTTOM - R)

            cue.vx = 0f
            cue.vy = 0f
            cue.pocketed = false

            save()
            invalidate()

            onStatus(
                "Auto Snap berhasil: X=${cue.x.toInt()}, Y=${cue.y.toInt()}"
            )

            true
        }
    } catch (e: Exception) {
        onStatus("Auto Snap gagal: ${e.message}")
        false
    }
}

    fun angleDegrees(): Float {
        var d = Math.toDegrees(angle.toDouble()) % 360.0
        if (d < 0) d += 360.0
        return d.toFloat()
    }


    private fun restore() {
        layout = try {
            Layout.valueOf(prefs.str("sim_layout", Layout.LATIHAN.name))
        } catch (_: Exception) {
            Layout.LATIHAN
        }
        bestScore = prefs.int("sim_best", 0)
        val raw = prefs.str("sim_balls", "")
        if (raw.isNotEmpty()) {
            try {
                val parts = raw.split(";")
                cue = Ball(0, parts[0].split(",")[0].toFloat(),
                    parts[0].split(",")[1].toFloat())
                balls = mutableListOf()
            } catch (_: Exception) {
                cue = Ball(0, 200f, 210f)
                balls = defaultBalls()
            }
        }
        angle = prefs.int("sim_angle_mrad", 0) / 1000f
    }

    private fun save() {
        val sb = StringBuilder()
        sb.append("${cue.x},${cue.y}")
        balls.forEach { sb.append(";${it.n},${it.x},${it.y},${if (it.pocketed) 1 else 0}") }
        prefs.putStr("sim_balls", sb.toString())
        prefs.putInt("sim_angle_mrad", (angle * 1000).toInt())
    }

    fun reset() {
        if (shooting) return
        cue = Ball(0, 200f, 210f)
        balls = defaultBalls()
        angle = 0f
        if (challenge) {
            score = 0
            shots = 0
            streak = 0
            notifyScore()
        }
        save()
        onStatus("Meja di-reset. Siap membidik.")
        invalidate()
    }

    fun shoot() {
        if (shooting || cue.pocketed) return
        val speed = 220f + (power / 100f) * 1250f
        cue.vx = cos(angle) * speed
        cue.vy = sin(angle) * speed
        scratch = false
        pocketedThisShot.clear()
        liveSpinX = spinX.toFloat()
        liveSpinY = spinY.toFloat()
        spinApplied = false
        targetAtShot = if (challenge) currentTarget() else null
        if (challenge) {
            shots++
            notifyScore()
        }
        shooting = true
        lastTs = 0L
        onStatus("Bola berjalan…")
        postOnAnimation(frameRunnable)
    }

    private val frameRunnable = object : Runnable {
        override fun run() {
            if (!shooting) return
            val now = System.nanoTime()
            val dt = if (lastTs == 0L) 0.016f
                else min(0.033f, (now - lastTs) / 1_000_000_000f)
            lastTs = now
            repeat(4) { step(dt / 4) }
            invalidate()
            if (anyMoving()) postOnAnimation(this) else finishShot()
        }
    }

    private fun anyMoving(): Boolean =
        (listOf(cue) + balls).any { !it.pocketed && (it.vx != 0f || it.vy != 0f) }

    private fun finishShot() {
        shooting = false
        val msgs = mutableListOf<String>()
        if (pocketedThisShot.isNotEmpty())
            msgs.add("Bola ${pocketedThisShot.joinToString(", ")} masuk!")
        if (scratch) {
            cue.pocketed = false
            cue.x = 200f; cue.y = 210f; cue.vx = 0f; cue.vy = 0f
            msgs.add("Cue ball masuk (scratch) — dipasang ulang.")
        }
        if (challenge) {
            var gained = 0
            val target = targetAtShot
            if (target != null && pocketedThisShot.contains(target)) {
                gained += 100 + streak * 25
                gained += (pocketedThisShot.size - 1) * 25
                streak++
            } else if (pocketedThisShot.isNotEmpty()) {
                gained += pocketedThisShot.size * 25
                streak = 0
            } else {
                streak = 0
            }
            if (scratch) gained -= 50
            score = max(0, score + gained)
            if (balls.all { it.pocketed } && score > bestScore) {
                bestScore = score
                prefs.putInt("sim_best", bestScore)
            }
            val tanda = if (gained >= 0) "+" else ""
            msgs.add("Tantangan: $tanda$gained poin (skor $score).")
            notifyScore()
        }
        if (msgs.isEmpty()) msgs.add("Siap membidik lagi.")
        if (balls.all { it.pocketed }) msgs.add("Semua bola habis — tekan Reset.")
        onStatus(msgs.joinToString(" "))
        save()
        invalidate()
    }

    /**
     * Sudut belok arah pantul karena english. Tanda bergantung
     * bantalan mana yang kena (normal masuk meja nx, ny), supaya
     * english kanan selalu membelokkan pantulan ke sisi yang sama
     * relatif terhadap arah datang. Dipakai fisika DAN prediksi,
     * jadi garis yang digambar sama dengan yang dijalankan bola.
     */
    private fun englishAngle(spin: Float, nx: Float, ny: Float): Float =
        spin / 100f * 0.35f * (nx - ny)

    /** Putar kecepatan cue ball setelah pantul bantalan + luruhkan english. */
    private fun applyEnglish(b: Ball, nx: Float, ny: Float) {
        if (b !== cue || liveSpinX == 0f) return
        val a = englishAngle(liveSpinX, nx, ny)
        val c = cos(a)
        val sn = sin(a)
        val vx = b.vx * c - b.vy * sn
        val vy = b.vx * sn + b.vy * c
        b.vx = vx
        b.vy = vy
        liveSpinX *= 0.65f
    }

    private fun step(dt: Float) {
        // Follow/draw mendorong cue ball sepanjang arah jalannya
        // sebelum tabrakan pertama; spin meluruh seiring waktu.
        if (!cue.pocketed && !spinApplied && liveSpinY != 0f) {
            val sp = hypot(cue.vx, cue.vy)
            if (sp > 1f) {
                val acc = liveSpinY / 100f * 55f * dt
                cue.vx += cue.vx / sp * acc
                cue.vy += cue.vy / sp * acc
            }
        }
        liveSpinY *= max(0f, 1f - 0.45f * dt)
        liveSpinX *= max(0f, 1f - 0.25f * dt)

        val all = listOf(cue) + balls
        for (b in all) {
            if (b.pocketed) continue
            b.x += b.vx * dt
            b.y += b.vy * dt
            val sp = hypot(b.vx, b.vy)
            if (sp > 0f) {
                val ns = max(0f, sp - 140f * dt)
                b.vx *= ns / sp
                b.vy *= ns / sp
                if (ns < 6f) { b.vx = 0f; b.vy = 0f }
            }
            if (b.x < LEFT + R) {
                b.x = LEFT + R; b.vx = abs(b.vx) * 0.72f; applyEnglish(b, 1f, 0f)
            }
            if (b.x > RIGHT - R) {
                b.x = RIGHT - R; b.vx = -abs(b.vx) * 0.72f; applyEnglish(b, -1f, 0f)
            }
            if (b.y < TOP + R) {
                b.y = TOP + R; b.vy = abs(b.vy) * 0.72f; applyEnglish(b, 0f, 1f)
            }
            if (b.y > BOTTOM - R) {
                b.y = BOTTOM - R; b.vy = -abs(b.vy) * 0.72f; applyEnglish(b, 0f, -1f)
            }
            for ((px, py) in pockets) {
                if (hypot(b.x - px, b.y - py) < 20f) {
                    b.pocketed = true
                    b.vx = 0f; b.vy = 0f
                    if (b === cue) scratch = true else pocketedThisShot.add(b.n)
                    break
                }
            }
        }
        for (i in all.indices) for (j in i + 1 until all.size) {
            val a = all[i]
            val b = all[j]
            if (a.pocketed || b.pocketed) continue
            val dx = b.x - a.x
            val dy = b.y - a.y
            val d = hypot(dx, dy)
            if (d > 0f && d < 2 * R) {
                val nx = dx / d
                val ny = dy / d
                val overlap = (2 * R - d) / 2
                a.x -= nx * overlap; a.y -= ny * overlap
                b.x += nx * overlap; b.y += ny * overlap
                val vn = (b.vx - a.vx) * nx + (b.vy - a.vy) * ny
                if (vn < 0f) {
                    // Simpan kecepatan cue ball sebelum tabrakan untuk
                    // impuls follow/draw setelahnya.
                    val cuePreVx = cue.vx
                    val cuePreVy = cue.vy
                    val cueInvolved = (a === cue || b === cue)
                    val imp = -(1 + 0.95f) * vn / 2
                    a.vx -= imp * nx; a.vy -= imp * ny
                    b.vx += imp * nx; b.vy += imp * ny
                    if (cueInvolved && !spinApplied) {
                        val preSp = hypot(cuePreVx, cuePreVy)
                        if (preSp > 1f && liveSpinY != 0f) {
                            val push = liveSpinY / 100f * preSp * 0.45f
                            cue.vx += cuePreVx / preSp * push
                            cue.vy += cuePreVy / preSp * push
                        }
                        spinApplied = true
                        liveSpinY = 0f
                    }
                }
            }
        }
    }

    // ---------- Prediksi (garis bisa pantul) ----------

    /** Satu jalur garis; titik-titik tengahnya adalah titik pantul. */
    private data class TracedPath(
        val points: List<Pair<Float, Float>>,
        val bounces: Int,
        val hitBall: Ball?,
        val endDx: Float, val endDy: Float
    )

    private data class Prediction(
        val cuePath: TracedPath,
        val ball: Ball?,
        val gx: Float, val gy: Float,
        val objectPath: TracedPath?,
        val tangentPath: TracedPath?
    )

    /**
     * Telusuri garis yang bisa pantul di bantalan. Di tiap segmen
     * dicari yang duluan: nabrak bola, nabrak bantalan, atau
     * kehabisan maxLength. Bantalan duluan + jatah pantul masih
     * ada = arah dipantulkan, lalu ditelusuri lagi. Jadi bank
     * shot (kena bola setelah pantul) ikut terprediksi.
     */
    private fun tracePath(
        startX: Float, startY: Float, dirX: Float, dirY: Float,
        obstacles: List<Ball>, maxBounces: Int, maxLength: Float,
        english: Float = 0f
    ): TracedPath {
        val points = mutableListOf(startX to startY)
        var px = startX
        var py = startY
        var dx = dirX
        var dy = dirY
        var remaining = maxLength
        var bounces = 0
        var liveEnglish = english
        while (true) {
            var bestT = Float.MAX_VALUE
            var bestBall: Ball? = null
            for (b in obstacles) {
                if (b.pocketed) continue
                val ox = b.x - px
                val oy = b.y - py
                val tca = ox * dx + oy * dy
                if (tca <= 0f) continue
                val d2 = ox * ox + oy * oy - tca * tca
                val rr = 2 * R
                if (d2 > rr * rr) continue
                val t = tca - sqrt(rr * rr - d2)
                if (t > 0.001f && t < bestT) {
                    bestT = t
                    bestBall = b
                }
            }
            var tWall = Float.MAX_VALUE
            var nx = 0f
            var ny = 0f
            if (dx > 0f) { val t = (RIGHT - R - px) / dx; if (t < tWall) { tWall = t; nx = -1f; ny = 0f } }
            if (dx < 0f) { val t = (LEFT + R - px) / dx; if (t < tWall) { tWall = t; nx = 1f; ny = 0f } }
            if (dy > 0f) { val t = (BOTTOM - R - py) / dy; if (t < tWall) { tWall = t; nx = 0f; ny = -1f } }
            if (dy < 0f) { val t = (TOP + R - py) / dy; if (t < tWall) { tWall = t; nx = 0f; ny = 1f } }
            tWall = max(0f, tWall)

            val bb = bestBall
            if (bb != null && bestT <= tWall && bestT <= remaining) {
                points.add((px + dx * bestT) to (py + dy * bestT))
                return TracedPath(points, bounces, bb, dx, dy)
            }
            if (remaining <= tWall) {
                points.add((px + dx * remaining) to (py + dy * remaining))
                return TracedPath(points, bounces, null, dx, dy)
            }
            val ex = px + dx * tWall
            val ey = py + dy * tWall
            val last = points.last()
            if (hypot(ex - last.first, ey - last.second) > 0.05f) {
                points.add(ex to ey)
            }
            remaining -= tWall
            if (bounces >= maxBounces) {
                return TracedPath(points, bounces, null, dx, dy)
            }
            val dn = dx * nx + dy * ny
            dx -= 2 * dn * nx
            dy -= 2 * dn * ny
            // English membelokkan arah pantul, lalu meluruh.
            if (liveEnglish != 0f) {
                val a = englishAngle(liveEnglish, nx, ny)
                val c = cos(a)
                val sn = sin(a)
                val ndx = dx * c - dy * sn
                val ndy = dx * sn + dy * c
                dx = ndx
                dy = ndy
                liveEnglish *= 0.65f
            }
            bounces++
            px = ex + dx * 0.01f
            py = ey + dy * 0.01f
            remaining -= 0.01f
        }
    }

    private fun predict(): Prediction {
        val sideBounces = max(2, maxBounces - 2)
        val cuePath = tracePath(
            cue.x, cue.y, cos(angle), sin(angle),
            balls, maxBounces = maxBounces,
            maxLength = 850f * (maxBounces + 1),
            english = spinX.toFloat()
        )
        val bb = cuePath.hitBall
            ?: return Prediction(cuePath, null, 0f, 0f, null, null)

        val ghost = cuePath.points.last()
        var ox = bb.x - ghost.first
        var oy = bb.y - ghost.second
        val olen = max(1f, hypot(ox, oy))
        ox /= olen; oy /= olen

        val others = balls.filter { it !== bb }
        val objectPath = tracePath(
            bb.x, bb.y, ox, oy, others,
            maxBounces = sideBounces,
            maxLength = 850f * (sideBounces + 1)
        )

        // Defleksi dari arah segmen terakhir cue ball, jadi
        // bank shot pun defleksinya benar. Follow/draw menambah
        // komponen searah/berlawanan arah datang: follow penuh
        // pada tembakan lurus = cue ball lanjut maju, draw penuh
        // = cue ball mundur, stun = murni garis tangent.
        val dot = cuePath.endDx * ox + cuePath.endDy * oy
        val follow = spinY / 100f * 0.85f
        var tx = (cuePath.endDx - dot * ox) + cuePath.endDx * follow
        var ty = (cuePath.endDy - dot * oy) + cuePath.endDy * follow
        val tl = hypot(tx, ty)
        // English yang tersisa setelah pantulan sebelum tabrakan.
        var engLeft = spinX.toFloat()
        repeat(cuePath.bounces) { engLeft *= 0.65f }
        val tangentPath = if (tl > 0.05f) {
            tx /= tl; ty /= tl
            tracePath(
                ghost.first, ghost.second, tx, ty, others,
                maxBounces = sideBounces,
                maxLength = 700f * (sideBounces + 1),
                english = engLeft
            )
        } else null

        return Prediction(cuePath, bb, ghost.first, ghost.second,
            objectPath, tangentPath)
    }

    // ---------- Gambar ----------

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val maxW = MeasureSpec.getSize(widthMeasureSpec) * tableScaleW / 100
        val maxH = MeasureSpec.getSize(heightMeasureSpec) * tableScaleH / 100
        if (transparentOverlay) { setMeasuredDimension(overlayWidthPx.takeIf { it > 0 } ?: maxW, overlayHeightPx.takeIf { it > 0 } ?: maxH); return }
        var w = maxW
        var h = (w * H / W).toInt()
        if (maxH > 0 && h > maxH) {
            h = maxH
            w = (h * W / H).toInt()
        }
        setMeasuredDimension(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val s = width / W
        canvas.save()
        canvas.scale(s, if (transparentOverlay) height / H else s)

        if (linesOnly) {
            // Mode garis saja: tanpa meja, tanpa bola.
            paint.style = Paint.Style.FILL
            paint.color = Color.parseColor("#0B0E13")
            if (!transparentOverlay) canvas.drawRect(0f, 0f, W, H, paint)
            if (!shooting && showLines && !cue.pocketed) {
                drawPrediction(canvas, withStick = false)
                paint.style = Paint.Style.FILL
                paint.color = Color.WHITE
                if (transparentOverlay) drawCueDial(canvas) else canvas.drawCircle(cue.x, cue.y, 3f, paint)
                drawSpinDot(canvas)
            }
            canvas.restore()
            return
        }

        if (!transparentOverlay || overlayShowTable) {
        val bmp = tableBitmap
        if (bmp != null) {
            // Gambar memenuhi seluruh area meja termasuk bantalan dan
            // pocket-nya; pocket bawaan tidak digambar lagi di atasnya.
            paint.style = Paint.Style.FILL
            paint.alpha = if (transparentOverlay) overlayTableAlpha * 255 / 100 else 255
            canvas.drawBitmap(bmp, null,
                if (transparentOverlay) android.graphics.RectF(
                    LEFT - (494.5f - 452f) * (RIGHT - LEFT) / 1754f,
                    TOP - (250.5f - 192f) * (BOTTOM - TOP) / 921f,
                    LEFT + (2287f - 494.5f) * (RIGHT - LEFT) / 1754f,
                    TOP + (1226f - 250.5f) * (BOTTOM - TOP) / 921f
                ) else android.graphics.RectF(0f, 0f, W, H), paint)
            paint.alpha = 255
        } else {
            paint.style = Paint.Style.FILL
            paint.color = Color.parseColor("#5A3D22")
            canvas.drawRect(0f, 0f, W, H, paint)

            paint.shader = RadialGradient(
                W / 2, H / 2, 520f,
                Color.parseColor("#22A35C"), Color.parseColor("#14703D"),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(LEFT, TOP, RIGHT, BOTTOM, paint)
            paint.shader = null

            paint.color = Color.argb(36, 255, 255, 255)
            paint.strokeWidth = 1f
            canvas.drawLine(LEFT + 190, TOP, LEFT + 190, BOTTOM, paint)

            for ((px, py) in pockets) {
                paint.style = Paint.Style.FILL
                paint.color = Color.parseColor("#05070A")
                canvas.drawCircle(px, py, 21f, paint)
                paint.style = Paint.Style.STROKE
                paint.color = Color.parseColor("#4A3421")
                paint.strokeWidth = 3f
                canvas.drawCircle(px, py, 21f, paint)
            }
            paint.style = Paint.Style.FILL
        }

        } // Table visibility is independent of prediction and cue.
        if (transparentOverlay && !overlayShowTable) {
            paint.style = Paint.Style.FILL
            paint.shader = null
            paint.pathEffect = null
            paint.alpha = 255
            canvas.drawBitmap(overlayPocketBitmap, null, android.graphics.RectF(
                LEFT - (494.5f - 452f) * (RIGHT - LEFT) / 1754f,
                TOP - (250.5f - 192f) * (BOTTOM - TOP) / 921f,
                LEFT + (2287f - 494.5f) * (RIGHT - LEFT) / 1754f,
                TOP + (1226f - 250.5f) * (BOTTOM - TOP) / 921f
            ), paint)
        }


        if (!shooting && showLines && !cue.pocketed) drawPrediction(canvas)

        // Penanda bola target mode Tantangan.
        if (challenge) {
            val t = currentTarget()
            val tb = balls.firstOrNull { it.n == t && !it.pocketed }
            if (tb != null) {
                paint.style = Paint.Style.STROKE
                paint.color = Ui.accent
                paint.strokeWidth = 2f
                paint.pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f)
                canvas.drawCircle(tb.x, tb.y, R + 6f, paint)
                paint.pathEffect = null
                paint.style = Paint.Style.FILL
                paint.textSize = 11f
                paint.textAlign = Paint.Align.CENTER
                paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
                canvas.drawText("TARGET", tb.x, tb.y - R - 12f, paint)
            }
        }

        if (showBalls) {
            for (b in balls) if (!b.pocketed) drawBall(canvas, b, false)
            if (!cue.pocketed && !transparentOverlay) {
                drawBall(canvas, cue, true)
                drawSpinDot(canvas)
            }
        }

        if (transparentOverlay && !cue.pocketed) drawCueDial(canvas)

        if (editSize) {
            paint.style = Paint.Style.STROKE
            paint.color = Color.YELLOW
            paint.strokeWidth = 3f
            paint.pathEffect = DashPathEffect(floatArrayOf(10f, 7f), 0f)
            canvas.drawRect(2f, 2f, W - 2f, H - 2f, paint)
            paint.pathEffect = null
            paint.style = Paint.Style.FILL
            if (transparentOverlay) {
                for (x in listOf(10f, W/2, W-10f)) for (y in listOf(10f,H/2,H-10f)) {
                    if (x != W/2 || y != H/2) canvas.drawRect(x-9f,y-9f,x+9f,y+9f,paint)
                }
            } else canvas.drawRect(W - 30f, H - 30f, W, H, paint)
            paint.color = Color.BLACK
            paint.textSize = 20f
            paint.textAlign = Paint.Align.CENTER
            paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
            canvas.drawText("\u2922", W - 15f, H - 8f, paint)
            paint.color = Color.YELLOW
            paint.textSize = 17f
            paint.textAlign = Paint.Align.LEFT
            canvas.drawText(if (transparentOverlay) "TARIK SISI / POJOK - GESER TENGAH" else "GESER MEJA / TARIK POJOK", 12f, 24f, paint)
        }

        canvas.restore()
    }

    private fun drawLine(
        canvas: Canvas, x1: Float, y1: Float, x2: Float, y2: Float,
        color: Int, width: Float, dash: FloatArray? = null
    ) {
        paint.style = Paint.Style.STROKE
        paint.color = color
        paint.strokeWidth = width * (if (transparentOverlay) overlayLineScale else 1f)
        paint.pathEffect = if (!transparentOverlay && dash != null) DashPathEffect(dash, 0f) else null
        canvas.drawLine(x1, y1, x2, y2, paint)
        paint.pathEffect = null
        paint.style = Paint.Style.FILL
    }

    private fun drawArrow(canvas: Canvas, x: Float, y: Float, dx: Float, dy: Float, color: Int) {
        val a = atan2(dy, dx)
        val path = android.graphics.Path()
        path.moveTo(x, y)
        path.lineTo(x - 11f * cos(a - 0.42f), y - 11f * sin(a - 0.42f))
        path.lineTo(x - 11f * cos(a + 0.42f), y - 11f * sin(a + 0.42f))
        path.close()
        paint.style = Paint.Style.FILL
        paint.color = color
        canvas.drawPath(path, paint)
    }

    /** Gambar satu jalur pantulan; segmen makin pudar tiap pantul. */
    private fun drawPath(
        canvas: Canvas, path: TracedPath, color: Int, width: Float,
        dash: FloatArray? = null, arrow: Boolean = false
    ) {
        val baseAlpha = Color.alpha(color)
        for (i in 0 until path.points.size - 1) {
            val a = path.points[i]
            val b = path.points[i + 1]
            val factor = max(0.35f, 1f - i * 0.08f)
            val segColor = Color.argb(
                (baseAlpha * factor).toInt(),
                Color.red(color), Color.green(color), Color.blue(color)
            )
            drawLine(canvas, a.first, a.second, b.first, b.second,
                segColor, width, dash)
        }
        // Titik pantul di bantalan.
        paint.style = Paint.Style.FILL
        paint.color = color
        for (i in 1 until path.points.size - 1) {
            canvas.drawCircle(path.points[i].first, path.points[i].second, 3f, paint)
        }
        if (arrow && path.points.size >= 2) {
            val end = path.points.last()
            drawArrow(canvas, end.first, end.second, path.endDx, path.endDy, color)
        }
    }

    private fun drawPrediction(canvas: Canvas, withStick: Boolean = true) {
        val dx = cos(angle)
        val dy = sin(angle)
        val p = predict()
        val white = if (transparentOverlay) overlayLineColor else Color.argb(230, 255, 255, 255)
        drawPath(canvas, p.cuePath, white, 2f,
            floatArrayOf(7f, 6f), arrow = p.ball == null)
        if (p.ball != null) {
            if (showBalls) {
                // Lingkaran ghost ball hanya tampil bila bola ditampilkan.
                paint.style = Paint.Style.STROKE
                paint.color = Color.argb(217, 255, 255, 255)
                paint.strokeWidth = 1.6f
                canvas.drawCircle(p.gx, p.gy, R, paint)
                paint.style = Paint.Style.FILL
            }
            p.objectPath?.let {
                drawPath(canvas, it, if (transparentOverlay) overlayLineColor else Ui.accent, 2.6f, arrow = true)
            }
            p.tangentPath?.let {
                drawPath(canvas, it, if (transparentOverlay) overlayLineColor else Color.parseColor("#F59E0B"), 2.2f,
                    floatArrayOf(5f, 5f), arrow = true)
            }
        }
        // stik
        if (withStick && !transparentOverlay) {
            drawLine(canvas,
                cue.x - dx * (R + 10), cue.y - dy * (R + 10),
                cue.x - dx * (R + 130), cue.y - dy * (R + 130),
                Color.parseColor("#C89B6A"), 5f)
            drawLine(canvas,
                cue.x - dx * (R + 10), cue.y - dy * (R + 10),
                cue.x - dx * (R + 26), cue.y - dy * (R + 26),
                Color.parseColor("#3E6FB5"), 5f)
        }
    }

    /** Titik merah = titik pukul spin di cue ball (english + follow/draw). */
    private fun drawSpinDot(canvas: Canvas) {
        if (spinX == 0 && spinY == 0) return
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#E5484D")
        canvas.drawCircle(
            cue.x + spinX / 100f * 6f,
            cue.y - spinY / 100f * 6f,
            2.6f, paint
        )
    }

    private fun drawCueDial(canvas: Canvas) {
        val radius = R + 13f
        paint.shader = null
        paint.pathEffect = null
        paint.style = Paint.Style.STROKE
        paint.color = overlayLineColor
        paint.strokeWidth = 1.5f
        canvas.drawCircle(cue.x, cue.y, radius, paint)
        for (degree in 0 until 360 step 10) {
            val a = Math.toRadians(degree.toDouble())
            val dx = kotlin.math.cos(a).toFloat()
            val dy = kotlin.math.sin(a).toFloat()
            val inner = if (degree % 30 == 0) 0f else radius * 0.78f
            paint.strokeWidth = if (degree % 30 == 0) 1.1f else 0.7f
            canvas.drawLine(cue.x + dx * inner, cue.y + dy * inner,
                cue.x + dx * radius, cue.y + dy * radius, paint)
        }
        paint.strokeWidth = 2f
        canvas.drawLine(cue.x, cue.y, cue.x + cos(angle)*radius, cue.y + sin(angle)*radius, paint)
        paint.style = Paint.Style.FILL
        canvas.drawCircle(cue.x, cue.y, 2f, paint)
        canvas.drawCircle(cue.x + cos(angle)*radius, cue.y + sin(angle)*radius, 4f, paint)
    }

    private fun drawBall(canvas: Canvas, b: Ball, isCue: Boolean) {
        paint.style = Paint.Style.FILL
        paint.color = if (isCue) Color.parseColor("#F7F7F2")
            else ballColors[b.n] ?: Color.GRAY
        canvas.drawCircle(b.x, b.y, R, paint)
        paint.style = Paint.Style.STROKE
        paint.color = Color.argb(89, 0, 0, 0)
        paint.strokeWidth = 1f
        canvas.drawCircle(b.x, b.y, R, paint)
        paint.style = Paint.Style.FILL
        if (!isCue) {
            if (b.n > 8) {
                canvas.save()
                val clip = android.graphics.Path()
                clip.addCircle(b.x, b.y, R, android.graphics.Path.Direction.CW)
                canvas.clipPath(clip)
                paint.color = Color.parseColor("#F7F7F2")
                canvas.drawRect(b.x - R, b.y - R, b.x + R, b.y - R + 7, paint)
                canvas.drawRect(b.x - R, b.y + R - 7, b.x + R, b.y + R, paint)
                canvas.restore()
            }
            paint.color = Color.parseColor("#F7F7F2")
            canvas.drawCircle(b.x, b.y, 7.5f, paint)
            paint.color = Color.parseColor("#15181D")
            paint.textSize = if (b.n >= 10) 7.5f else 9f
            paint.textAlign = Paint.Align.CENTER
            paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
            canvas.drawText(b.n.toString(), b.x, b.y + 3.2f, paint)
        }
        paint.color = Color.argb(140, 255, 255, 255)
        canvas.drawCircle(b.x - 4, b.y - 4, 3f, paint)
    }

    // ---------- Sentuhan ----------

    override fun onTouchEvent(event: MotionEvent): Boolean {
        parent?.requestDisallowInterceptTouchEvent(true)
        if (editSize) {
            practiceTapTime = 0L
            practiceTapValid = false
        }
        if (editSize && transparentOverlay) {
            removeCallbacks(singleAim); lastCueTap = 0L
            val pw = (parent as? View)?.width?.coerceAtLeast(1) ?: width
            val ph = (parent as? View)?.height?.coerceAtLeast(1) ?: height
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    editStartRawX = event.rawX; editStartRawY = event.rawY
                    editStartTransX = translationX; editStartTransY = translationY
                    startWidthPx = width; startHeightPx = height
                    val hit = 28f * resources.displayMetrics.density
                    edgeX = when { event.x < minOf(hit, width / 3f) -> -1; event.x > width - minOf(hit, width / 3f) -> 1; else -> 0 }
                    edgeY = when { event.y < minOf(hit, height / 3f) -> -1; event.y > height - minOf(hit, height / 3f) -> 1; else -> 0 }
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - editStartRawX; val dy = event.rawY - editStartRawY
                    if (edgeX == 0 && edgeY == 0) {
                        translationX = editStartTransX + dx; translationY = editStartTransY + dy
                    } else {
                        if (edgeX != 0) {
                            overlayWidthPx = (startWidthPx + edgeX * dx).toInt().coerceIn((pw / 5).coerceAtLeast(1), pw)
                            translationX = editStartTransX + edgeX * (overlayWidthPx - startWidthPx) / 2f
                            tableScaleW = (overlayWidthPx * 100 / pw).coerceIn(20,100)
                        }
                        if (edgeY != 0) {
                            overlayHeightPx = (startHeightPx + edgeY * dy).toInt().coerceIn((ph / 5).coerceAtLeast(1), ph)
                            translationY = editStartTransY + edgeY * (overlayHeightPx - startHeightPx) / 2f
                            tableScaleH = (overlayHeightPx * 100 / ph).coerceIn(20,100)
                        }
                        requestLayout()
                    }
                    invalidate()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    prefs.putInt("overlay_width_px", overlayWidthPx); prefs.putInt("overlay_height_px", overlayHeightPx)
                    prefs.putInt("sim_table_w", tableScaleW); prefs.putInt("sim_table_h", tableScaleH)
                    prefs.putInt("sim_table_dx", translationX.toInt()); prefs.putInt("sim_table_dy", translationY.toInt())
                }
            }
            return true
        }
        if (editSize) {
            val parentW = (parent as? View)?.width?.takeIf { it > 0 } ?: width
            val parentH = (parent as? View)?.height?.takeIf { it > 0 } ?: height
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    editStartRawX = event.rawX
                    editStartRawY = event.rawY
                    editStartScaleW = tableScaleW
                    editStartScaleH = tableScaleH
                    editStartTransX = translationX
                    editStartTransY = translationY
                    // Pojok kanan bawah = resize, bagian lain = geser.
                    editResize = event.x > width - 140f &&
                        event.y > height - 140f
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - editStartRawX
                    val dy = event.rawY - editStartRawY
                    if (editResize) {
                        tableScaleW = (editStartScaleW +
                            dx * 100f / parentW).toInt().coerceIn(40, 100)
                        tableScaleH = (editStartScaleH +
                            dy * 100f / parentH).toInt().coerceIn(40, 100)
                        if (transparentOverlay) {
                            translationX = editStartTransX + (tableScaleW - editStartScaleW) * parentW / 200f
                            translationY = editStartTransY + (tableScaleH - editStartScaleH) * parentH / 200f
                        }
                        requestLayout()
                    } else {
                        translationX = editStartTransX + dx
                        translationY = editStartTransY + dy
                    }
                    invalidate()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    prefs.putInt("sim_table_w", tableScaleW)
                    prefs.putInt("sim_table_h", tableScaleH)
                    prefs.putInt("sim_table_dx", translationX.toInt())
                    prefs.putInt("sim_table_dy", translationY.toInt())
                    onStatus("Meja: lebar $tableScaleW%, tinggi $tableScaleH%. " +
                        "Kalau sudah pas, kunci di Menu.")
                }
            }
            return true
        }
        if (shooting || width <= 0 || height <= 0) {
            practiceTapTime = 0L
            practiceTapValid = false
            return true
        }
        val s = width / W
        val lx = event.x / s
        val ly = event.y / (if (transparentOverlay) height / H else s)
        if (transparentOverlay && tapMoveCue) {
            val slop = android.view.ViewConfiguration.get(context).scaledTouchSlop.toFloat()
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    cueDownX = event.x; cueDownY = event.y; cueTapValid = true
                    aiming = false; dragBall = null
                    val distance = hypot(lx - cue.x, ly - cue.y)
                    cueDragArmed = !aimLocked && !cue.pocketed && distance <= R + 3f
                    cueRotateArmed = !cue.pocketed && distance > R + 3f && distance <= R + 25f
                    cueRotating = false
                    cueRotateOffset = angle - atan2(ly - cue.y, lx - cue.x)
                    cueDragging = false
                    cueOffsetX = cue.x - lx; cueOffsetY = cue.y - ly
                }
                MotionEvent.ACTION_MOVE -> if (hypot(event.x - cueDownX, event.y - cueDownY) > slop) {
                    cueTapValid = false; lastCueTap = 0L; removeCallbacks(singleAim)
                    if (cueRotateArmed) {
                        cueRotating = true
                        angle = atan2(ly - cue.y, lx - cue.x) + cueRotateOffset
                        invalidate()
                    } else if (cueDragArmed) {
                        cueDragging = true
                        cue.x = (lx + cueOffsetX).coerceIn(LEFT + R, RIGHT - R)
                        cue.y = (ly + cueOffsetY).coerceIn(TOP + R, BOTTOM - R)
                        invalidate()
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (cueDragging || cueRotating) { save(); invalidate() }
                    cueRotateArmed = false; cueRotating = false
                    cueDragArmed = false; cueDragging = false
                    if (cueTapValid && hypot(event.x - cueDownX, event.y - cueDownY) <= slop) {
                        val now = event.eventTime
                        if (lastCueTap != 0L && now - lastCueTap <= android.view.ViewConfiguration.getDoubleTapTimeout() &&
                            hypot(event.x - lastCueX, event.y - lastCueY) <= slop * 4f) {
                            if (!aimLocked) {
                                cue.x = lx.coerceIn(LEFT + R, RIGHT - R)
                                cue.y = ly.coerceIn(TOP + R, BOTTOM - R)
                                cue.pocketed = false
                            }; lastCueTap = 0L; removeCallbacks(singleAim); save(); invalidate()
                        } else {
                            removeCallbacks(singleAim)
                            lastCueTap = now; lastCueX = event.x; lastCueY = event.y
                            postDelayed(singleAim, android.view.ViewConfiguration.getDoubleTapTimeout().toLong())
                        }
                    }
                    cueTapValid = false
                }
                MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> { if (cueDragging || cueRotating) save(); cueRotateArmed = false; cueRotating = false; cueDragArmed = false; cueDragging = false; cueTapValid = false; lastCueTap = 0L; removeCallbacks(singleAim) }
            }
            return true
        }
        // Kenali dua ketukan tanpa mengganggu gesture seret yang lama.
        if (!transparentOverlay && tableBitmap != null && !aimLocked) {
            val config = android.view.ViewConfiguration.get(context)
            val slop = config.scaledTouchSlop.toFloat()
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    practiceDownX = event.x
                    practiceDownY = event.y
                    practiceTapValid = true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (hypot(event.x - practiceDownX, event.y - practiceDownY) > slop) {
                        practiceTapValid = false
                        practiceTapTime = 0L
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (practiceTapValid &&
                        hypot(event.x - practiceDownX, event.y - practiceDownY) <= slop) {
                        val now = event.eventTime
                        if (practiceTapTime != 0L &&
                            now - practiceTapTime <= android.view.ViewConfiguration.getDoubleTapTimeout() &&
                            hypot(event.x - practiceTapX, event.y - practiceTapY) <= config.scaledDoubleTapSlop) {
                            practiceTapTime = 0L
                            practiceTapValid = false
                            dragBall = null
                            aiming = false
                            snapPracticeCue(lx, ly)
                            return true
                        }
                        practiceTapTime = now
                        practiceTapX = event.x
                        practiceTapY = event.y
                    } else {
                        practiceTapTime = 0L
                    }
                    practiceTapValid = false
                }
                MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> {
                    practiceTapValid = false
                    practiceTapTime = 0L
                }
            }
        } else {
            practiceTapTime = 0L
            practiceTapValid = false
        }
        // Cue fleksibel: sentuh dekat cue/stik untuk memindah posisi cue,
        // sentuh area lain untuk membidik. Jalan juga saat bidik terkunci.
        fun nearCueOrStick(): Boolean {
            if (cue.pocketed) return false
            if (hypot(lx - cue.x, ly - cue.y) < R + 42) return true
            val tipX = cue.x - cos(angle) * (R + 10)
            val tipY = cue.y - sin(angle) * (R + 10)
            val endX = cue.x - cos(angle) * (R + 190)
            val endY = cue.y - sin(angle) * (R + 190)
            val vx = endX - tipX
            val vy = endY - tipY
            val len2 = vx * vx + vy * vy
            if (len2 <= 0f) return false
            val t = (((lx - tipX) * vx + (ly - tipY) * vy) / len2)
                .coerceIn(0f, 1f)
            val px = tipX + vx * t
            val py = tipY + vy * t
            return hypot(lx - px, ly - py) < 34
        }
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                if (transparentOverlay) {
                    if (!aimLocked) { aiming = true; angle = atan2(ly - cue.y, lx - cue.x); invalidate() }
                } else if (mode == Mode.ATUR) {
                    dragBall = (listOf(cue) + balls).firstOrNull {
                        !it.pocketed && hypot(lx - it.x, ly - it.y) < R + 14
                    }
                    if (tableBitmap == null) dragBall?.let { it.x = lx; it.y = ly; invalidate() }
                } else if (nearCueOrStick()) {
                    dragBall = cue
                    onStatus("Memindah cue: seret ke posisi yang diinginkan.")
                } else if (!aimLocked) {
                    aiming = true
                    angle = atan2(ly - cue.y, lx - cue.x)
                    invalidate()
                }
            }
            MotionEvent.ACTION_MOVE -> {
                val db = dragBall
                if (db != null) {
                    db.x = lx.coerceIn(LEFT + R, RIGHT - R)
                    db.y = ly.coerceIn(TOP + R, BOTTOM - R)
                    if (db === cue) {
                        onStatus("Posisi cue: ${db.x.toInt()}, ${db.y.toInt()}")
                    }
                    invalidate()
                } else if (aiming && !aimLocked) {
                    angle = atan2(ly - cue.y, lx - cue.x)
                    invalidate()
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragBall != null || aiming) save()
                dragBall = null
                aiming = false
            }
        }
        return true
    }
}
