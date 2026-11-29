package com.example.autoreject

import android.os.Build
import android.telecom.Call
import android.telecom.CallScreeningService

/** Menolak panggilan masuk sebelum sempat berdering. */
class CallBlockerService : CallScreeningService() {

    override fun onScreenCall(callDetails: Call.Details) {
        val incoming = if (Build.VERSION.SDK_INT >= 29) {
            callDetails.callDirection == Call.Details.DIRECTION_INCOMING
        } else true

        if (incoming && Prefs.isEnabled(this)) {
            respondToCall(
                callDetails,
                CallResponse.Builder()
                    .setDisallowCall(true)
                    .setRejectCall(true)
                    .setSkipNotification(true)
                    .build()
            )
            try {
                LogStore.add(this, callDetails.handle?.schemeSpecificPart, "penyaring")
            } catch (_: Exception) {
            }
        } else {
            respondToCall(callDetails, CallResponse.Builder().build()) // biarkan lewat
        }
    }
}
