package com.example.vpn

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.ReklamasizApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != "android.intent.action.QUICKBOOT_POWERON"
        ) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? ReklamasizApp ?: return@launch
                val settings = app.settingsRepository.settingsFlow.first()
                if (!settings.autoStartOnBoot || !settings.protectionDesired) return@launch

                val vpnPrepared = VpnService.prepare(context) == null
                if (vpnPrepared) {
                    try {
                        AdBlockVpnService.start(context, userInitiated = false)
                    } catch (_: Exception) {
                        // Android 14+ may restrict background FGS start on boot; show tap-to-resume notification
                        showResumeNotification(context)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun showResumeNotification(context: Context) {
        val channelId = "reklamasiz_vpn_channel"
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                context.getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            )
            nm.createNotificationChannel(channel)
        }
        val openIntent = PendingIntent.getActivity(
            context,
            2,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_shield_notif)
            .setContentTitle(context.getString(R.string.notif_boot_title))
            .setContentText(context.getString(R.string.notif_boot_text))
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .build()
        nm.notify(1002, notification)
    }
}
