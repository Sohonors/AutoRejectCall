package com.example.autoreject

import android.content.Context

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("prefs", Context.MODE_PRIVATE)

    fun isEnabled(c: Context) = sp(c).getBoolean("enabled", true)
    fun setEnabled(c: Context, v: Boolean) = sp(c).edit().putBoolean("enabled", v).apply()

    // true saat sedang ada panggilan aktif (supaya panggilan kedua / call waiting tidak
    // ikut menutup panggilan yang sedang berjalan)
    fun isOffHook(c: Context) = sp(c).getBoolean("offhook", false)
    fun setOffHook(c: Context, v: Boolean) = sp(c).edit().putBoolean("offhook", v).apply()
}
