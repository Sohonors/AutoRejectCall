package com.example.autoreject

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telecom.TelecomManager
import android.telephony.TelephonyManager

/** Jalur cadangan: begitu telepon mulai berdering, langsung tutup. */
class CallStateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        when (intent.getStringExtra(TelephonyManager.EXTRA_STATE)) {
            TelephonyManager.EXTRA_STATE_OFFHOOK -> Prefs.setOffHook(context, true)
            TelephonyManager.EXTRA_STATE_IDLE -> Prefs.setOffHook(context, false)
            TelephonyManager.EXTRA_STATE_RINGING -> {
                if (!Prefs.isEnabled(context)) return
                // Jangan tutup kalau sedang ada panggilan lain yang aktif
                if (Prefs.isOffHook(context)) return
                try {
                    val tm = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
                    @Suppress("DEPRECATION")
                    tm.endCall()
                } catch (_: SecurityException) {
                    // izin ANSWER_PHONE_CALLS belum diberikan
                }
            }
        }
    }
}
