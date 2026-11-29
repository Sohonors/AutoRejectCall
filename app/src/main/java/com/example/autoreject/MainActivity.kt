package com.example.autoreject

import android.Manifest
import android.app.Activity
import android.app.role.RoleManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var toggle: Switch

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pad = (20 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        root.addView(TextView(this).apply {
            text = "Auto Reject Call"
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
        })

        toggle = Switch(this).apply {
            text = "Tolak semua panggilan masuk"
            textSize = 18f
            isChecked = Prefs.isEnabled(this@MainActivity)
            setPadding(0, pad, 0, pad)
            setOnCheckedChangeListener { _, on -> Prefs.setEnabled(this@MainActivity, on) }
        }
        root.addView(toggle)

        root.addView(Button(this).apply {
            text = "1. Beri izin telepon"
            setOnClickListener { requestPhonePermissions() }
        })
        root.addView(Button(this).apply {
            text = "2. Jadikan aplikasi penyaring panggilan"
            setOnClickListener { requestScreeningRole() }
        })

        status = TextView(this).apply {
            textSize = 15f
            setPadding(0, pad, 0, 0)
        }
        root.addView(status)

        root.addView(TextView(this).apply {
            text = "\nCatatan: hanya panggilan telepon biasa (seluler). " +
                "Panggilan WhatsApp/Telegram tidak terpengaruh.\n\n" +
                "Di Realme/ColorOS: Pengaturan > Baterai > aplikasi ini > izinkan " +
                "berjalan di latar belakang, dan aktifkan Auto-start."
            textSize = 13f
            gravity = Gravity.START
        })

        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun hasPhonePermissions() =
        checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(Manifest.permission.ANSWER_PHONE_CALLS) == PackageManager.PERMISSION_GRANTED

    private fun holdsScreeningRole(): Boolean {
        if (Build.VERSION.SDK_INT < 29) return false
        val rm = getSystemService(Context.ROLE_SERVICE) as RoleManager
        return rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
    }

    private fun requestPhonePermissions() {
        requestPermissions(
            arrayOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.ANSWER_PHONE_CALLS), 1
        )
    }

    private fun requestScreeningRole() {
        if (Build.VERSION.SDK_INT < 29) {
            status.text = "Android 9 tidak punya role ini; jalur cadangan (izin telepon) yang dipakai."
            return
        }
        val rm = getSystemService(Context.ROLE_SERVICE) as RoleManager
        if (rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) && !rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
            @Suppress("DEPRECATION")
            startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING), 2)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onRequestPermissionsResult(code: Int, p: Array<out String>, r: IntArray) {
        @Suppress("DEPRECATION")
        super.onRequestPermissionsResult(code, p, r)
        refresh()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        refresh()
    }

    private fun refresh() {
        toggle.isChecked = Prefs.isEnabled(this)
        val perm = if (hasPhonePermissions()) "OK" else "BELUM"
        val role = if (holdsScreeningRole()) "OK (tolak sebelum berdering)" else "belum / tidak tersedia"
        status.text = "Izin telepon: $perm\nPenyaring panggilan: $role"
    }
}
