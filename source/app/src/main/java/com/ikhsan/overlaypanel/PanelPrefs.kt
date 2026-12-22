package com.ikhsan.overlaypanel

import android.content.Context

/** Penyimpanan nilai panel (toggle, slider, posisi, warna) di SharedPreferences. */
class PanelPrefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("overlay_panel", Context.MODE_PRIVATE)

    fun bool(key: String, def: Boolean): Boolean = sp.getBoolean(key, def)
    fun putBool(key: String, v: Boolean) = sp.edit().putBoolean(key, v).apply()

    fun int(key: String, def: Int): Int = sp.getInt(key, def)
    fun putInt(key: String, v: Int) = sp.edit().putInt(key, v).apply()

    fun str(key: String, def: String): String = sp.getString(key, def) ?: def
    fun putStr(key: String, v: String) = sp.edit().putString(key, v).apply()
}
