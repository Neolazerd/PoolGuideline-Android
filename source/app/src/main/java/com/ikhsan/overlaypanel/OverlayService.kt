package com.ikhsan.overlaypanel

import android.app.*
import android.content.Intent
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.*
import android.widget.*
import android.content.res.Configuration

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private lateinit var pool: PoolView
    private lateinit var board: FrameLayout
    private lateinit var panel: LinearLayout
    private lateinit var bp: WindowManager.LayoutParams
    private lateinit var mp: WindowManager.LayoutParams
    private var locked = false
    private var quick: LinearLayout? = null
    private var quickLock: Button? = null
    private val repeatHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var hidden = false
    private var boardAdded = false
    private var panelAdded = false
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP") { stopSelf(); return START_NOT_STICKY }
        if (panelAdded) return START_NOT_STICKY
        if (!android.provider.Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("overlay", "Overlay latihan", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this, 1, Intent(this, OverlayService::class.java).setAction("STOP"), PendingIntent.FLAG_IMMUTABLE)
        startForeground(19, Notification.Builder(this, "overlay").setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("Latihan Biliar Overlay").setContentText("Overlay aktif").setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Tutup", stop).build()).build())
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val ctx = ContextThemeWrapper(this, R.style.Theme_OverlayPanel)
        val prefs = PanelPrefs(this)
        pool = PoolView(ctx, prefs, {}, {}).apply {
            overlayTableAlpha = prefs.int("overlay_table_alpha", 40).coerceIn(0,100)
            overlayLineColor = prefs.int("overlay_line_color", android.graphics.Color.WHITE)
            overlayLineScale = prefs.int("overlay_line_scale", 100).coerceIn(50,400) / 100f
            tapMoveCue = true; transparentOverlay = true; linesOnly = false; showLines = prefs.bool("overlay_show_lines", true); overlayShowTable = prefs.bool("overlay_show_table", true)
            tableBitmap = android.graphics.BitmapFactory.decodeResource(resources, R.drawable.overlay_table)
            tableScaleW = prefs.int("sim_table_w", 90).coerceIn(20,100); tableScaleH = prefs.int("sim_table_h", 85).coerceIn(20,100)
            overlayWidthPx = prefs.int("overlay_width_px", 0); overlayHeightPx = prefs.int("overlay_height_px", 0)
            translationX = prefs.int("sim_table_dx", 0).toFloat(); translationY = prefs.int("sim_table_dy", 0).toFloat()
            maxBounces = prefs.int("sim_bounces", 6)
            spinX = prefs.int("sim_spin_x", 0); spinY = prefs.int("sim_spin_y", 0)
        }
        board = FrameLayout(ctx).apply { addView(pool, FrameLayout.LayoutParams(-1,-1,Gravity.CENTER)) }
        bp = params(-1,-1).apply { alpha = if (android.os.Build.VERSION.SDK_INT >= 31) 0.8f else 1f }
        panel = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(0xDD20242A.toInt()) }
        mp = params(-2,-2).apply { x = 8; y = 8 }
        val controls = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(ctx).apply { addView(controls); isFillViewport = false }
        panel.addView(scroll, LinearLayout.LayoutParams(-2, (resources.displayMetrics.heightPixels * 0.72f).toInt()))
        fun button(label: String, action: (Button)->Unit): Button = Button(ctx).apply {
            text = label; textSize = 11f; minHeight = 0; minimumHeight = 0
            setOnClickListener { action(this) }; controls.addView(this)
        }
        val bubble = ImageButton(ctx).apply {
            setImageDrawable(applicationInfo.loadIcon(packageManager))
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Buka pengaturan overlay"
            visibility = View.GONE
        }
        val bubbleSize = (48 * resources.displayMetrics.density).toInt()
        panel.addView(bubble, LinearLayout.LayoutParams(bubbleSize, bubbleSize))
        fun minimize(value: Boolean) {
            for (i in 0 until panel.childCount) {
                val child = panel.getChildAt(i)
                child.visibility = if (child === bubble) {
                    if (value) View.VISIBLE else View.GONE
                } else if (value) View.GONE else View.VISIBLE
            }
        }
        val handle = button("Geser menu") {}
        button("Minimize") { minimize(true) }
        bubble.setOnClickListener { minimize(false) }
        var bx = 0; var by = 0; var brx = 0f; var bry = 0f; var moved = false
        bubble.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { bx=mp.x; by=mp.y; brx=e.rawX; bry=e.rawY; moved=false; true }
                MotionEvent.ACTION_MOVE -> {
                    val dx=e.rawX-brx; val dy=e.rawY-bry
                    if (kotlin.math.abs(dx)>8 || kotlin.math.abs(dy)>8) moved=true
                    if (moved) {
                        val dm=android.util.DisplayMetrics(); wm.defaultDisplay.getMetrics(dm)
                        mp.x=(bx+dx).toInt().coerceIn(0,(dm.widthPixels-bubbleSize).coerceAtLeast(0))
                        mp.y=(by+dy).toInt().coerceIn(0,(dm.heightPixels-bubbleSize).coerceAtLeast(0))
                        wm.updateViewLayout(panel,mp)
                    }; true
                }
                MotionEvent.ACTION_UP -> { if (!moved) v.performClick(); true }
                MotionEvent.ACTION_CANCEL -> true
                else -> false
            }
        }
        var x = 0; var y = 0; var rx = 0f; var ry = 0f
        handle.setOnTouchListener { _, e ->
            when(e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { x=mp.x; y=mp.y; rx=e.rawX; ry=e.rawY; true }
                MotionEvent.ACTION_MOVE -> { mp.x=(x+e.rawX-rx).toInt().coerceAtLeast(0); mp.y=(y+e.rawY-ry).toInt().coerceAtLeast(0); wm.updateViewLayout(panel,mp); true }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> true
                else -> false
            }
        }

        button("Hide") { b -> hidden = !hidden; board.visibility=if(hidden) View.GONE else View.VISIBLE; b.text=if(hidden) "Show" else "Hide" }
        button("Resize / geser meja") { b ->
            pool.editSize = !pool.editSize
            if (pool.editSize) {
                locked = false; pool.aimLocked = false; quickLock?.text = "🔓"
                bp.flags = baseFlags()
                wm.updateViewLayout(board,bp)
            }
            b.text = if(pool.editSize) "Selesai resize" else "Resize / geser meja"
            pool.invalidate()
        }
        fun sizeSlider(label: String, horizontal: Boolean) {
            val title = TextView(ctx)
            val bar = SeekBar(ctx)
            bar.max = 80
            bar.progress = (if(horizontal) pool.tableScaleW else pool.tableScaleH) - 20
            title.text = "$label ${bar.progress+20}%"
            controls.addView(title)
            controls.addView(bar, LinearLayout.LayoutParams(180,-2))
            bar.setOnSeekBarChangeListener(object: SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val v = progress + 20
                    if(horizontal) { pool.tableScaleW=v; pool.overlayWidthPx=0; prefs.putInt("overlay_width_px",0) }
                    else { pool.tableScaleH=v; pool.overlayHeightPx=0; prefs.putInt("overlay_height_px",0) }
                    prefs.putInt(if(horizontal) "sim_table_w" else "sim_table_h",v)
                    title.text = "$label $v%"
                    pool.requestLayout(); pool.invalidate()
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        sizeSlider("Lebar", true); sizeSlider("Tinggi", false)
        button(if (pool.overlayShowTable) "Meja ON" else "Meja OFF") { b ->
            pool.overlayShowTable = !pool.overlayShowTable
            prefs.putBool("overlay_show_table", pool.overlayShowTable)
            b.text = if (pool.overlayShowTable) "Meja ON" else "Meja OFF"
            pool.invalidate()
        }
        button(if (pool.showLines) "Line ON" else "Line OFF") { b ->
            pool.showLines = !pool.showLines
            prefs.putBool("overlay_show_lines", pool.showLines)
            b.text = if (pool.showLines) "Line ON" else "Line OFF"
            pool.invalidate()
        }
        button("Cue: tap 2x / drag ON") { b ->
            pool.tapMoveCue = !pool.tapMoveCue
            if (pool.tapMoveCue) {
                pool.editSize = false
                locked = false; pool.aimLocked = false; quickLock?.text = "🔓"
                bp.flags = baseFlags()
                if (boardAdded) wm.updateViewLayout(board,bp)
            }
            b.text = if (pool.tapMoveCue) "Cue: tap 2x / drag ON" else "Cue: tap 2x / drag OFF"
            pool.invalidate()
        }
        button("Pantul ${pool.maxBounces}x") { b -> pool.maxBounces=when(pool.maxBounces){3->6;6->9;9->12;else->3}; pool.invalidate(); b.text="Pantul ${pool.maxBounces}x" }
        fun appearanceSlider(label: String, min: Int, max: Int, initial: Int, update: (Int)->Unit) {
            val title = TextView(ctx).apply { text = "$label $initial%" }
            val bar = SeekBar(ctx).apply { this.max = max - min; progress = initial - min }
            controls.addView(title); controls.addView(bar, LinearLayout.LayoutParams(180,-2))
            bar.setOnSeekBarChangeListener(object: SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val value = progress + min; title.text = "$label $value%"; update(value); pool.invalidate()
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        appearanceSlider("Opacity meja", 0, 100, pool.overlayTableAlpha) { value ->
            pool.overlayTableAlpha = value; prefs.putInt("overlay_table_alpha", value)
        }
        appearanceSlider("Ketebalan line", 50, 400, (pool.overlayLineScale*100).toInt()) { value ->
            pool.overlayLineScale = value / 100f; prefs.putInt("overlay_line_scale", value)
        }
        val colors = intArrayOf(android.graphics.Color.WHITE, android.graphics.Color.YELLOW, android.graphics.Color.GREEN, android.graphics.Color.CYAN, android.graphics.Color.RED, android.graphics.Color.MAGENTA)
        val names = arrayOf("Putih", "Kuning", "Hijau", "Cyan", "Merah", "Ungu")
        var colorIndex = colors.indexOf(pool.overlayLineColor).coerceAtLeast(0)
        button("Warna line: ${names[colorIndex]}") { b ->
            colorIndex = (colorIndex + 1) % colors.size
            pool.overlayLineColor = colors[colorIndex]
            prefs.putInt("overlay_line_color", colors[colorIndex]); pool.invalidate()
            b.text = "Warna line: ${names[colorIndex]}"
        }
        fun nudge(dx: Int, dy: Int) {
            pool.translationX += dx; pool.translationY += dy
            prefs.putInt("sim_table_dx", pool.translationX.toInt())
            prefs.putInt("sim_table_dy", pool.translationY.toInt())
        }
        button("Meja kiri 1 px") { nudge(-1,0) }
        button("Meja kanan 1 px") { nudge(1,0) }
        button("Meja atas 1 px") { nudge(0,-1) }
        button("Meja bawah 1 px") { nudge(0,1) }
        button("Tutup") { stopSelf() }
        val qp = params(-2,-2).apply { x = prefs.int("overlay_quick_x", 8); y = prefs.int("overlay_quick_y", 160) }
        val pad = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setBackgroundColor(0x660B0E13) }
        quick = pad
        fun small(label: String): Button = Button(ctx).apply {
            text = label; textSize = 14f; isAllCaps = false; minWidth = 0; minimumWidth = 0
            setPadding(0,0,0,0)
            layoutParams = LinearLayout.LayoutParams(Ui.dp(ctx,52), Ui.dp(ctx,44))
        }
        fun arrow(label: String, deg: Float): Button = small(label).apply {
            var repeat: Runnable? = null
            setOnTouchListener { _, e ->
                when(e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        pool.nudgeAngle(deg)
                        repeat = object : Runnable { override fun run() { pool.nudgeAngle(deg); repeatHandler.postDelayed(this,90) } }
                        repeatHandler.postDelayed(repeat!!,380); true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { repeat?.let { repeatHandler.removeCallbacks(it) }; repeat=null; true }
                    else -> true
                }
            }
        }
        val lockButton = small("🔓").apply {
            contentDescription = "Kunci bidik dan sentuhan"
            setOnClickListener {
                locked = !locked; pool.aimLocked = locked
                if (locked) pool.editSize = false
                bp.flags = baseFlags() or (if (locked) WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else 0)
                if (boardAdded) wm.updateViewLayout(board,bp)
                text = if (locked) "🔒" else "🔓"
                pool.invalidate()
            }
        }
        quickLock = lockButton
        pad.addView(lockButton)
        pad.addView(arrow("▲",-1f))
        val middle = LinearLayout(ctx).apply { gravity = Gravity.CENTER }
        middle.addView(arrow("◀",-0.1f))
        val grip = small("✥")
        middle.addView(grip); middle.addView(arrow("▶",0.1f)); pad.addView(middle)
        pad.addView(arrow("▼",1f))
        var qx=0; var qy=0; var qrx=0f; var qry=0f
        grip.setOnTouchListener { _, e ->
            when(e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { qx=qp.x; qy=qp.y; qrx=e.rawX; qry=e.rawY; true }
                MotionEvent.ACTION_MOVE -> {
                    val dm=android.util.DisplayMetrics(); wm.defaultDisplay.getMetrics(dm)
                    qp.x=(qx+e.rawX-qrx).toInt().coerceIn(0,(dm.widthPixels-pad.width).coerceAtLeast(0))
                    qp.y=(qy+e.rawY-qry).toInt().coerceIn(0,(dm.heightPixels-pad.height).coerceAtLeast(0))
                    wm.updateViewLayout(pad,qp); true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { prefs.putInt("overlay_quick_x",qp.x); prefs.putInt("overlay_quick_y",qp.y); true }
                else -> false
            }
        }
        try { wm.addView(board,bp); boardAdded=true; wm.addView(panel,mp); panelAdded=true; wm.addView(pad,qp) } catch(e: Exception) { stopSelf() }
        return START_NOT_STICKY
    }
    private fun baseFlags() = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
    private fun params(w:Int,h:Int) = WindowManager.LayoutParams(w,h,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,baseFlags(),PixelFormat.TRANSLUCENT).apply { gravity=Gravity.TOP or Gravity.START }
    override fun onDestroy() {
        repeatHandler.removeCallbacksAndMessages(null)
        quick?.let { runCatching { wm.removeViewImmediate(it) } }
        if(panelAdded) runCatching { wm.removeViewImmediate(panel) }
        if(boardAdded) runCatching { wm.removeViewImmediate(board) }
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}
