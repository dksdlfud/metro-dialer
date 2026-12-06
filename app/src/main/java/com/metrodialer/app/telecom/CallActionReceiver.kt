package com.metrodialer.app.telecom

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            ACTION_ANSWER -> CallManager.answer()
            ACTION_DECLINE_OR_END -> CallManager.rejectOrDisconnect()
        }
    }

    companion object {
        const val ACTION_ANSWER = "com.metrodialer.app.action.CALL_ANSWER"
        const val ACTION_DECLINE_OR_END = "com.metrodialer.app.action.CALL_END"
    }
}
