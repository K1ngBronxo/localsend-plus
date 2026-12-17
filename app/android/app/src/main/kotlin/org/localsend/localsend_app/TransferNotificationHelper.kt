package org.localsend.localsend_app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.concurrent.atomic.AtomicInteger

object TransferNotificationHelper {
    const val CHANNEL_INCOMING_REQUESTS = "localsend_incoming_requests"
    const val CHANNEL_TRANSFER_COMPLETE = "localsend_transfer_complete"

    const val NOTIFICATION_ID_INCOMING_REQUEST = 1001
    private val nextNotificationId = AtomicInteger(2000)

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (manager.getNotificationChannel(CHANNEL_INCOMING_REQUESTS) == null) {
            val incomingChannel = NotificationChannel(
                CHANNEL_INCOMING_REQUESTS,
                "Incoming transfers & messages",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications for incoming file requests and messages"
                enableVibration(true)
            }
            manager.createNotificationChannel(incomingChannel)
        }

        if (manager.getNotificationChannel(CHANNEL_TRANSFER_COMPLETE) == null) {
            val completeChannel = NotificationChannel(
                CHANNEL_TRANSFER_COMPLETE,
                "Completed transfers",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications when files have been received in the background"
            }
            manager.createNotificationChannel(completeChannel)
        }
    }

    private fun createBuilder(context: Context, channelId: String): Notification.Builder {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, channelId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context).setPriority(Notification.PRIORITY_HIGH)
        }
    }

    private fun createOpenAppIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun showIncomingRequestNotification(
        context: Context,
        sessionId: String,
        senderAlias: String,
        summary: String,
    ) {
        ensureChannels(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val acceptIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_ACCEPT
            putExtra(NotificationActionReceiver.EXTRA_SESSION_ID, sessionId)
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, NOTIFICATION_ID_INCOMING_REQUEST)
        }
        val acceptPending = PendingIntent.getBroadcast(
            context,
            101,
            acceptIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val declineIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_DECLINE
            putExtra(NotificationActionReceiver.EXTRA_SESSION_ID, sessionId)
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, NOTIFICATION_ID_INCOMING_REQUEST)
        }
        val declinePending = PendingIntent.getBroadcast(
            context,
            102,
            declineIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = createBuilder(context, CHANNEL_INCOMING_REQUESTS)
            .setSmallIcon(R.mipmap.ic_launcher_monochrome)
            .setContentTitle("Incoming from $senderAlias")
            .setContentText(summary)
            .setStyle(Notification.BigTextStyle().bigText(summary))
            .setContentIntent(createOpenAppIntent(context))
            .setAutoCancel(false)
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_MESSAGE)
            .addAction(
                Notification.Action.Builder(null, "Accept", acceptPending).build()
            )
            .addAction(
                Notification.Action.Builder(null, "Decline", declinePending).build()
            )

        manager.notify(NOTIFICATION_ID_INCOMING_REQUEST, builder.build())
    }

    fun cancelIncomingRequestNotification(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(NOTIFICATION_ID_INCOMING_REQUEST)
    }

    fun showMessageNotification(
        context: Context,
        senderAlias: String,
        message: String,
    ) {
        ensureChannels(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notificationId = nextNotificationId.incrementAndGet()

        val copyIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_COPY_TEXT
            putExtra(NotificationActionReceiver.EXTRA_TEXT, message)
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val copyPending = PendingIntent.getBroadcast(
            context,
            notificationId,
            copyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = createBuilder(context, CHANNEL_INCOMING_REQUESTS)
            .setSmallIcon(R.mipmap.ic_launcher_monochrome)
            .setContentTitle("Message from $senderAlias")
            .setContentText(message)
            .setStyle(Notification.BigTextStyle().bigText(message))
            .setContentIntent(createOpenAppIntent(context))
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_MESSAGE)
            .addAction(
                Notification.Action.Builder(null, "Copy", copyPending).build()
            )

        manager.notify(notificationId, builder.build())
    }

    fun showTransferCompleteNotification(
        context: Context,
        title: String,
        body: String,
        filePath: String?,
        savedToGallery: Boolean,
    ) {
        ensureChannels(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notificationId = nextNotificationId.incrementAndGet()

        val openPending: PendingIntent = if (!filePath.isNullOrBlank() || savedToGallery) {
            val openIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_OPEN_FILE
                putExtra(NotificationActionReceiver.EXTRA_FILE_PATH, filePath)
                putExtra(NotificationActionReceiver.EXTRA_SAVED_TO_GALLERY, savedToGallery)
                putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            }
            PendingIntent.getBroadcast(
                context,
                notificationId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            createOpenAppIntent(context)
        }

        val builder = createBuilder(context, CHANNEL_TRANSFER_COMPLETE)
            .setSmallIcon(R.mipmap.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_STATUS)

        if (!filePath.isNullOrBlank() || savedToGallery) {
            val label = if (savedToGallery) "Open Gallery" else "Open"
            builder.addAction(
                Notification.Action.Builder(null, label, openPending).build()
            )
        }

        manager.notify(notificationId, builder.build())
    }
}
