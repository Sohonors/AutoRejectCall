package com.example.autoreject

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import org.json.JSONArray
import org.json.JSONObject

/** Menyimpan riwayat panggilan yang berhasil ditolak. number kosong = nomor tidak terbaca. */
object LogStore {

    data class Entry(val number: String, val name: String?, val time: Long, val via: String)

    private const val KEY = "log"
    private const val MAX = 200
    private const val DEDUP_MS = 15_000L

    private fun sp(c: Context) = c.getSharedPreferences("calllog", Context.MODE_PRIVATE)

    private fun key(n: String) = n.filter { it.isDigit() }.takeLast(9)

    @Synchronized
    fun all(c: Context): List<Entry> {
        val raw = sp(c).getString(KEY, "[]") ?: "[]"
        val arr = try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
        val out = ArrayList<Entry>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                Entry(
                    o.optString("n"),
                    if (o.isNull("nm")) null else o.optString("nm"),
                    o.optLong("t"),
                    o.optString("v")
                )
            )
        }
        return out
    }

    private fun save(c: Context, list: List<Entry>) {
        val arr = JSONArray()
        for (e in list) {
            arr.put(
                JSONObject()
                    .put("n", e.number)
                    .put("nm", e.name ?: JSONObject.NULL)
                    .put("t", e.time)
                    .put("v", e.via)
            )
        }
        sp(c).edit().putString(KEY, arr.toString()).apply()
    }

    /**
     * Mencatat satu panggilan ditolak. Dua jalur (penyaring & cadangan) bisa melaporkan
     * panggilan yang sama, jadi entri yang sama dalam 15 detik tidak dicatat dua kali.
     * requireRecentUnknown = true: hanya melengkapi entri "nomor tidak terbaca" yang baru saja dicatat.
     */
    @Synchronized
    fun add(c: Context, number: String?, via: String, requireRecentUnknown: Boolean = false) {
        val num = number?.trim().orEmpty()
        val now = System.currentTimeMillis()
        val list = all(c).toMutableList()
        val last = list.firstOrNull()
        val recent = last != null && now - last.time < DEDUP_MS

        if (requireRecentUnknown && !(recent && last!!.number.isEmpty() && num.isNotEmpty())) return

        if (recent) {
            if (num.isEmpty()) return
            if (last!!.number.isNotEmpty() && key(last.number) == key(num)) return
            if (last.number.isEmpty()) list.removeAt(0)
        }

        val name = if (num.isEmpty()) null else lookupName(c, num)
        list.add(0, Entry(num, name, now, via))
        while (list.size > MAX) list.removeAt(list.size - 1)
        save(c, list)
    }

    @Synchronized
    fun clear(c: Context) = sp(c).edit().remove(KEY).apply()

    private fun lookupName(c: Context, number: String): String? {
        if (c.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        return try {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)
            )
            c.contentResolver.query(
                uri, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null
            )?.use { if (it.moveToFirst()) it.getString(0) else null }
        } catch (_: Exception) {
            null
        }
    }
}
