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

        val response = if (incoming && Prefs.isEnabled(this)) {
            CallResponse.Builder()
                .setDisallowCall(true)
                .setRejectCall(true)
                .setSkipNotification(true)
                .build()
        } else {
            CallResponse.Builder().build() // biarkan lewat
        }
        respondToCall(callDetails, response)
    }
}
