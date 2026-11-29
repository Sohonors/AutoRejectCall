package com.example.autoreject

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var toggle: Switch
    private lateinit var list: ListView
    private var entries: List<LogStore.Entry> = emptyList()
    private val fmt = SimpleDateFormat("dd MMM yyyy HH:mm:ss", Locale("id", "ID"))

    private val allPermissions = arrayOf(
        Manifest.permission.READ_PHONE_STATE,
        Manifest.permission.ANSWER_PHONE_CALLS,
        Manifest.permission.READ_CALL_LOG,
        Manifest.permission.READ_CONTACTS
    )

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private val adapter = object : BaseAdapter() {
        override fun getCount() = entries.size
        override fun getItem(i: Int) = entries[i]
        override fun getItemId(i: Int) = i.toLong()
        override fun getView(i: Int, convertView: View?, parent: ViewGroup): View {
            val e = entries[i]
            val row = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(10), 0, dp(10))
            }
            val known = e.name != null
            val title = when {
                known -> "${e.name}  (kontak tersimpan)"
                e.number.isEmpty() -> "Nomor tidak terbaca"
                else -> e.number
            }
            row.addView(TextView(this@MainActivity).apply {
                text = title
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                if (known) setTextColor(Color.parseColor("#D32F2F"))
            })
            val sub = buildString {
                if (known || e.number.isEmpty()) {
                    if (e.number.isNotEmpty()) append(e.number).append("  •  ")
                }
                append(fmt.format(Date(e.time)))
                if (e.number.isNotEmpty()) append("  •  ketuk untuk telepon balik")
            }
            row.addView(TextView(this@MainActivity).apply {
                text = sub
                textSize = 12f
                setTextColor(Color.GRAY)
            })
            return row
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(12))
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
            setPadding(0, dp(12), 0, dp(8))
            setOnCheckedChangeListener { _, on -> Prefs.setEnabled(this@MainActivity, on) }
        }
        root.addView(toggle)

        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        buttons.addView(Button(this).apply {
            text = "1. Atur izin"
            setOnClickListener { requestPermissions(allPermissions, 1) }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        buttons.addView(Button(this).apply {
            text = "2. Penyaring panggilan"
            setOnClickListener { requestScreeningRole() }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(buttons)

        status = TextView(this).apply {
            textSize = 13f
            setPadding(0, dp(8), 0, dp(8))
        }
        root.addView(status)

        root.addView(Button(this).apply {
            text = "Cek update"
            setOnClickListener { checkUpdate() }
        })

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(this).apply {
            text = "Panggilan yang ditolak"
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(Button(this).apply {
            text = "Hapus log"
            setOnClickListener {
                LogStore.clear(this@MainActivity)
                refresh()
            }
        })
        root.addView(header)

        val empty = TextView(this).apply {
            text = "Belum ada panggilan yang ditolak."
            setTextColor(Color.GRAY)
            setPadding(0, dp(16), 0, dp(16))
        }
        root.addView(empty)

        list = ListView(this).apply {
            adapter = this@MainActivity.adapter
            emptyView = empty
            setOnItemClickListener { _, _, pos, _ ->
                val number = entries[pos].number
                if (number.isNotEmpty()) {
                    startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number))))
                }
            }
        }
        root.addView(list, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        root.addView(TextView(this).apply {
            text = "Hanya panggilan telepon biasa; WhatsApp/Telegram tidak terpengaruh. " +
                "Aktifkan Auto-start & izinkan berjalan di latar belakang di pengaturan baterai HP."
            textSize = 11f
            setTextColor(Color.GRAY)
            setPadding(0, dp(8), 0, 0)
        })

        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun granted(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    private fun holdsScreeningRole(): Boolean {
        if (Build.VERSION.SDK_INT < 29) return false
        val rm = getSystemService(Context.ROLE_SERVICE) as RoleManager
        return rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
    }

    private fun requestScreeningRole() {
        if (Build.VERSION.SDK_INT < 29) {
            status.text = "Android 9 tidak punya role ini; jalur cadangan (izin telepon) yang dipakai."
            return
        }
        val rm = getSystemService(Context.ROLE_SERVICE) as RoleManager
        if (rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) &&
            !rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
        ) {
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
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        refresh()
    }

    /** Cek rilis terbaru di GitHub; kalau ada yang lebih baru, tawarkan unduh. */
    private fun checkUpdate() {
        Toast.makeText(this, "Mengecek update...", Toast.LENGTH_SHORT).show()
        Thread {
            var message: String
            var downloadUrl: String? = null
            try {
                val conn = URL("https://api.github.com/repos/$REPO/releases/latest")
                    .openConnection() as HttpURLConnection
                conn.connectTimeout = 10_000
                conn.readTimeout = 10_000
                conn.setRequestProperty("Accept", "application/vnd.github+json")
                if (conn.responseCode != 200) {
                    throw IllegalStateException("GitHub membalas ${conn.responseCode} (repo harus publik)")
                }
                val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                val latest = json.getString("tag_name").filter { it.isDigit() }.toIntOrNull() ?: 0
                @Suppress("DEPRECATION")
                val current = packageManager.getPackageInfo(packageName, 0).longVersionCode
                if (latest > current) {
                    val assets = json.optJSONArray("assets")
                    downloadUrl = assets?.optJSONObject(0)?.optString("browser_download_url")
                        ?: json.optString("html_url")
                    message = "Versi baru tersedia (build $latest, terpasang $current). Unduh sekarang?"
                } else {
                    message = "Sudah versi terbaru (build $current)."
                }
            } catch (e: Exception) {
                message = "Gagal cek update: ${e.message}"
            }
            runOnUiThread {
                val b = AlertDialog.Builder(this).setMessage(message)
                if (downloadUrl != null) {
                    b.setPositiveButton("Unduh") { _, _ ->
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(downloadUrl)))
                    }
                    b.setNegativeButton("Nanti", null)
                } else {
                    b.setPositiveButton("OK", null)
                }
                b.show()
            }
        }.start()
    }

    private fun ok(b: Boolean) = if (b) "OK" else "BELUM"

    private companion object {
        const val REPO = "Sohonors/AutoRejectCall"
    }

    private fun refresh() {
        toggle.isChecked = Prefs.isEnabled(this)
        entries = LogStore.all(this)
        adapter.notifyDataSetChanged()
        val basic = granted(Manifest.permission.READ_PHONE_STATE) &&
            granted(Manifest.permission.ANSWER_PHONE_CALLS)
        status.text = "Izin telepon: ${ok(basic)}  |  Nomor: ${ok(granted(Manifest.permission.READ_CALL_LOG))}  |  " +
            "Nama kontak: ${ok(granted(Manifest.permission.READ_CONTACTS))}\n" +
            "Penyaring panggilan: " + if (holdsScreeningRole()) "OK" else "belum / tidak tersedia"
    }
}
