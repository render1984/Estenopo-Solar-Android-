package com.example.service

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.EstenopoRepository
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object PickupReminderScheduler {
    const val CHANNEL_ID = "solargraphy_pickup_reminders"
    const val EXTRA_DEPLOYMENT_ID = "deployment_id"
    const val EXTRA_CAMERA_NAME = "camera_name"
    const val EXTRA_LOCATION_LABEL = "location_label"

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val strings = stringsFor(AppLanguage.resolve(EstenopoRepository.getSavedLanguage(context)))
            val channel = NotificationChannel(
                CHANNEL_ID,
                strings.notifChannelName,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = strings.notifChannelDesc
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.createNotificationChannel(channel)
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

    fun schedulePickupReminder(
        context: Context,
        deploymentId: Int,
        cameraName: String,
        locationLabel: String,
        pickupAtMillis: Long
    ) {
        ensureNotificationChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, PickupReminderReceiver::class.java).apply {
            putExtra(EXTRA_DEPLOYMENT_ID, deploymentId)
            putExtra(EXTRA_CAMERA_NAME, cameraName)
            putExtra(EXTRA_LOCATION_LABEL, locationLabel)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            deploymentId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val triggerMillis = maxOf(pickupAtMillis, System.currentTimeMillis() + 60_000L)
        // Use Play-Policy compliant inexact wakeup alarm (no SCHEDULE_EXACT_ALARM needed)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
        } else {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
        }
    }

    fun cancelReminder(context: Context, deploymentId: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, PickupReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            deploymentId,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarmManager.cancel(pi)
        pi.cancel()
    }
}

class PickupReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        PickupReminderScheduler.ensureNotificationChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val strings = stringsFor(AppLanguage.resolve(EstenopoRepository.getSavedLanguage(context)))
        val deploymentId = intent.getIntExtra(PickupReminderScheduler.EXTRA_DEPLOYMENT_ID, 1001)
        val name = intent.getStringExtra(PickupReminderScheduler.EXTRA_CAMERA_NAME) ?: strings.notifDefaultCamera
        val loc = intent.getStringExtra(PickupReminderScheduler.EXTRA_LOCATION_LABEL) ?: strings.notifDefaultLocation

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            deploymentId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, PickupReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(strings.notifTitle(name))
            .setContentText(strings.notifShortText(loc))
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    strings.notifBigText(name, loc)
                )
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(contentPi)
            .setAutoCancel(true)
            .build()

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            try {
                NotificationManagerCompat.from(context).notify(deploymentId, notif)
            } catch (_: SecurityException) {
                // Permission revoked concurrently
            }
        }
    }
}

class PickupReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = com.example.data.EstenopoDatabase.getInstance(context).deployedCameraDao()
                val pending = dao.getPendingReminders(System.currentTimeMillis())
                pending.forEach { dep ->
                    PickupReminderScheduler.schedulePickupReminder(
                        context = context,
                        deploymentId = dep.id,
                        cameraName = dep.name,
                        locationLabel = dep.locationLabel,
                        pickupAtMillis = dep.pickupAtMillis
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
