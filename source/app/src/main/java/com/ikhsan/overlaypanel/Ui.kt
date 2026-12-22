package com.ikhsan.overlaypanel

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue

/** Palet warna + helper drawable panel. Ganti aksen default di sini. */
object Ui {
    val BG: Int = Color.parseColor("#12161D")      // latar panel
    val BG2: Int = Color.parseColor("#1A2029")     // latar bubble / header
    val CARD: Int = Color.parseColor("#1E2631")    // kartu item
    val BORDER: Int = Color.parseColor("#2A3442")  // garis tepi
    val TEXT: Int = Color.parseColor("#F2F5F9")    // teks utama
    val MUTED: Int = Color.parseColor("#8A97A8")   // teks sekunder

    /** Warna aksen aktif (bisa diganti dari tab Pengaturan). */
    var accent: Int = Color.parseColor("#00E5FF")

    val ACCENTS = listOf("#00E5FF", "#8B5CF6", "#22C55E", "#F59E0B")

    fun dp(ctx: Context, v: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), ctx.resources.displayMetrics
    ).toInt()

    fun rounded(
        ctx: Context, color: Int, radiusDp: Int,
        strokeColor: Int? = null, strokeDp: Int = 1
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(ctx, radiusDp).toFloat()
        setColor(color)
        if (strokeColor != null) setStroke(dp(ctx, strokeDp), strokeColor)
    }

    fun circle(ctx: Context, color: Int, strokeColor: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
            if (strokeColor != null) setStroke(dp(ctx, 2), strokeColor)
        }

    /** Warna aksen dengan alpha tertentu (0..255), untuk track switch. */
    fun accentAlpha(alpha: Int): Int = (accent and 0x00FFFFFF) or (alpha shl 24)
}
