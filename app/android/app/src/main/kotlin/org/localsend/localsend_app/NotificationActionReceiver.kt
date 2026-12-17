package org.localsend.localsend_app

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast

class NotificationActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_ACCEPT = "org.localsend.localsend_app.ACTION_ACCEPT"
        const val ACTION_DECLINE = "org.localsend.localsend_app.ACTION_DECLINE"
        const val ACTION_COPY_TEXT = "org.localsend.localsend_app.ACTION_COPY_TEXT"
        const val ACTION_OPEN_FILE = "org.localsend.localsend_app.ACTION_OPEN_FILE"

        const val EXTRA_SESSION_ID = "session_id"
        const val EXTRA_TEXT = "text"
        const val EXTRA_FILE_PATH = "file_path"
        const val EXTRA_SAVED_TO_GALLERY = "saved_to_gallery"
        const val EXTRA_NOTIFICATION_ID = "notification_id"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        if (notificationId != -1) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.cancel(notificationId)
        }

        when (intent.action) {
            ACTION_ACCEPT -> {
                val sessionId = intent.getStringExtra(EXTRA_SESSION_ID) ?: return
                MainActivity.dispatchNotificationAction(
                    mapOf(
                        "action" to "accept",
                        "sessionId" to sessionId,
                    )
                )
            }

            ACTION_DECLINE -> {
                val sessionId = intent.getStringExtra(EXTRA_SESSION_ID) ?: return
                MainActivity.dispatchNotificationAction(
                    mapOf(
                        "action" to "decline",
                        "sessionId" to sessionId,
                    )
                )
            }

            ACTION_COPY_TEXT -> {
                val text = intent.getStringExtra(EXTRA_TEXT) ?: return
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("LocalSend+", text))
                Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
            }

            ACTION_OPEN_FILE -> {
                val filePath = intent.getStringExtra(EXTRA_FILE_PATH)
                val savedToGallery = intent.getBooleanExtra(EXTRA_SAVED_TO_GALLERY, false)

                if (savedToGallery) {
                    try {
                        val galleryIntent = Intent(Intent.ACTION_VIEW).apply {
                            type = "image/*"
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(galleryIntent)
                        return
                    } catch (_: Exception) {
                        // Fall through to opening file/app
                    }
                }

                if (!filePath.isNullOrBlank() && filePath.startsWith("content://")) {
                    try {
                        openUri(context, filePath)
                        return
                    } catch (_: Exception) {
                        // Fall through to Dart handler
                    }
                }

                if (!filePath.isNullOrBlank()) {
                    MainActivity.dispatchNotificationAction(
                        mapOf(
                            "action" to "open_file",
                            "filePath" to filePath,
                        )
                    )
                } else {
                    val launchIntent = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    context.startActivity(launchIntent)
                }
            }
        }
    }
}
