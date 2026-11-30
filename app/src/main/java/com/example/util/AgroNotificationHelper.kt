package com.example.util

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
import com.example.MainActivity
import com.example.R
import com.example.data.local.OrderEntity

object AgroNotificationHelper {
    private const val CHANNEL_ID = "agro_order_updates"
    private const val CHANNEL_NAME = "Buyurtma xabarnomalari"
    private const val PREFS_NAME = "agro_order_status_cache"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Buyurtma holati va bekor qilinishi haqida bildirishnomalar"
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    /**
     * Checks newly synced user orders against last cached statuses.
     * Fires a system notification if an order transitions to "Bekor qilindi" (or other updates),
     * and returns the latest cancellation message if any order was just cancelled.
     */
    fun processOrderStatusChanges(
        context: Context,
        userId: String,
        orders: List<OrderEntity>
    ): String? {
        if (userId.isBlank()) return null
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val initializedKey = "initialized_$userId"
        val isInitialized = prefs.getBoolean(initializedKey, false)
        val editor = prefs.edit()

        var cancellationAlert: String? = null

        for (order in orders) {
            val keySuffix = order.documentId.ifBlank { order.orderNumber }
            if (keySuffix.isBlank()) continue
            val statusKey = "status_${userId}_$keySuffix"
            val previousStatus = prefs.getString(statusKey, null)

            if (isInitialized && previousStatus != null && previousStatus != order.status) {
                val (title, body) = when (order.status) {
                    "Bekor qilindi" -> {
                        val msg = "${order.orderNumber} raqamli buyurtmangiz admin tomonidan bekor qilindi."
                        cancellationAlert = "Buyurtmangiz bekor qilindi ($msg)"
                        "Buyurtmangiz bekor qilindi" to msg
                    }
                    "Tasdiqlandi" -> "Buyurtma tasdiqlandi" to "${order.orderNumber} raqamli buyurtmangiz tasdiqlandi."
                    "Yo'lda" -> "Buyurtmangiz yo'lda" to "${order.orderNumber} raqamli buyurtmangiz yetkazilmoqda."
                    "Yetkazildi" -> "Buyurtma yetkazildi" to "${order.orderNumber} raqamli buyurtmangiz yetkazib berildi."
                    else -> null to null
                }
                if (title != null && body != null) {
                    showOrderNotification(
                        context = context,
                        notificationId = keySuffix.hashCode(),
                        title = title,
                        body = body
                    )
                }
            } else if (!isInitialized) {
                // First time caching this account's orders on this device: do not spam historical notifications
            }

            editor.putString(statusKey, order.status)
        }

        if (!isInitialized) {
            editor.putBoolean(initializedKey, true)
        }
        editor.apply()
        return cancellationAlert
    }

    fun showOrderNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String
    ) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }
}
