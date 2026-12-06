package com.metrodialer.app.telecom

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.metrodialer.app.R

object CallNotificationManager {

    private const val CHANNEL_ID = "metro_active_call"
    private const val NOTIFICATION_ID = 4102

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "진행 중인 통화",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "수신 및 통화 중 상태 알림"
                setSound(null, null)
                enableVibration(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun update(context: Context, state: ActiveCallUiState?) {
        val nm = NotificationManagerCompat.from(context)
        if (state == null || state.status == CallStatus.DISCONNECTED) {
            nm.cancel(NOTIFICATION_ID)
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(context)

        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        val openCallIntent = Intent(context, InCallActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val openPending = PendingIntent.getActivity(context, 100, openCallIntent, piFlags)

        val title = state.callerName ?: state.phoneNumber.ifEmpty { "알 수 없음" }
        val statusText = when (state.status) {
            CallStatus.RINGING -> "수신 전화"
            CallStatus.DIALING -> "연결 중..."
            CallStatus.ACTIVE -> "통화 중"
            CallStatus.HOLDING -> "통화 대기 중"
            CallStatus.DISCONNECTING -> "통화 종료 중"
            CallStatus.DISCONNECTED -> "통화 종료"
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_call)
            .setContentTitle(title)
            .setContentText(statusText)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPending)

        if (state.status == CallStatus.ACTIVE && state.connectedAtMillis != null) {
            builder.setUsesChronometer(true)
            builder.setWhen(state.connectedAtMillis)
        }

        if (state.status == CallStatus.RINGING) {
            builder.setFullScreenIntent(openPending, true)
            val answerIntent = Intent(context, CallActionReceiver::class.java).apply {
                action = CallActionReceiver.ACTION_ANSWER
            }
            val declineIntent = Intent(context, CallActionReceiver::class.java).apply {
                action = CallActionReceiver.ACTION_DECLINE_OR_END
            }
            builder.addAction(
                0,
                "응답",
                PendingIntent.getBroadcast(context, 101, answerIntent, piFlags)
            )
            builder.addAction(
                0,
                "거절",
                PendingIntent.getBroadcast(context, 102, declineIntent, piFlags)
            )
        } else {
            val endIntent = Intent(context, CallActionReceiver::class.java).apply {
                action = CallActionReceiver.ACTION_DECLINE_OR_END
            }
            builder.addAction(
                0,
                "통화 종료",
                PendingIntent.getBroadcast(context, 103, endIntent, piFlags)
            )
        }

        try {
            nm.notify(NOTIFICATION_ID, builder.build())
        } catch (_: SecurityException) {
            // Notification permission revoked at runtime
        }
    }

    fun cancel(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }
}
