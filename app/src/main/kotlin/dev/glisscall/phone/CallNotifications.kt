package dev.glisscall.phone

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Person
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.glisscall.CallActivity
import dev.glisscall.R

internal object CallNotifications {
    private const val CHANNEL_INCOMING = "glisscall_incoming"
    private const val CHANNEL_ONGOING = "glisscall_ongoing"
    private const val CHANNEL_MISSED = "glisscall_missed"
    private const val NOTIFICATION_ACTIVE_CALL = 2001

    const val ACTION_ANSWER = "dev.glisscall.action.ANSWER"
    const val ACTION_DECLINE = "dev.glisscall.action.DECLINE"
    const val ACTION_HANGUP = "dev.glisscall.action.HANGUP"
    const val EXTRA_CALL_ID = "call_id"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(CHANNEL_INCOMING, "Incoming calls", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Full-screen alerts and controls for incoming calls"
                    setSound(null, null)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                },
                NotificationChannel(CHANNEL_ONGOING, "Ongoing calls", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Status and hang-up controls for active calls"
                    lockscreenVisibility = Notification.VISIBILITY_PRIVATE
                },
                NotificationChannel(CHANNEL_MISSED, "Missed calls", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Notifications for missed calls"
                    lockscreenVisibility = Notification.VISIBILITY_PRIVATE
                },
            ),
        )
    }

    fun updateForCalls(context: Context, snapshot: CallsSnapshot) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val call = snapshot.primaryCall
        if (call == null || call.phase == CallPhase.Disconnected || snapshot.isDemo) {
            manager.cancel(NOTIFICATION_ACTIVE_CALL)
            return
        }
        ensureChannels(context)
        val callerLabel = call.callerName ?: call.number
        val person = Person.Builder().setName(callerLabel).setImportant(true).build()
        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, CallActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = if (call.phase == CallPhase.Ringing) {
            val answerIntent = actionPendingIntent(context, 1, ACTION_ANSWER, call.id)
            val declineIntent = actionPendingIntent(context, 2, ACTION_DECLINE, call.id)
            Notification.Builder(context, CHANNEL_INCOMING)
                .setSmallIcon(R.drawable.ic_call_notification)
                .setCategory(Notification.CATEGORY_CALL)
                .setOngoing(true)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(contentIntent)
                .setFullScreenIntent(contentIntent, true)
                .setStyle(Notification.CallStyle.forIncomingCall(person, declineIntent, answerIntent))
        } else {
            val hangupIntent = actionPendingIntent(context, 3, ACTION_HANGUP, call.id)
            val style = Notification.CallStyle.forOngoingCall(person, hangupIntent)
            Notification.Builder(context, CHANNEL_ONGOING)
                .setSmallIcon(R.drawable.ic_call_notification)
                .setCategory(Notification.CATEGORY_CALL)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setContentIntent(contentIntent)
                .setStyle(style)
                .apply {
                    if (call.connectTimeMillis > 0L) {
                        setUsesChronometer(true)
                        setWhen(call.connectTimeMillis)
                    }
                }
        }
        runCatching {
            manager.notify(NOTIFICATION_ACTIVE_CALL, builder.build())
        }
    }

    fun cancel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.cancel(NOTIFICATION_ACTIVE_CALL)
    }

    private fun actionPendingIntent(context: Context, requestCode: Int, action: String, callId: String): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, CallActionReceiver::class.java).apply {
                this.action = action
                putExtra(EXTRA_CALL_ID, callId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}

internal class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val callId = intent.getStringExtra(CallNotifications.EXTRA_CALL_ID) ?: return
        when (intent.action) {
            CallNotifications.ACTION_ANSWER -> {
                CallController.answer(callId)
                context.startActivity(
                    Intent(context, CallActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    },
                )
            }
            CallNotifications.ACTION_DECLINE -> CallController.reject(callId)
            CallNotifications.ACTION_HANGUP -> CallController.disconnect(callId)
        }
    }
}
