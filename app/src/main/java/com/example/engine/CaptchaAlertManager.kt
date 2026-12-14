package com.example.engine

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R

object CaptchaAlertManager {
    const val CHANNEL_AUTOMATION_ID = "rok_scout_automation"
    const val CHANNEL_CAPTCHA_ID = "rok_scout_captcha_alert"
    private const val CAPTCHA_NOTIFICATION_ID = 4099

    @Volatile
    private var activeRingtone: Ringtone? = null

    fun triggerAlert(
        context: Context,
        playSound: Boolean,
        vibrate: Boolean,
        reason: String = "Phát hiện khung xác minh Captcha trong game. Hệ thống đã tạm dừng để bảo vệ tài khoản."
    ) {
        if (playSound) {
            runCatching {
                stopAlertSound()
                val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val ringtone = RingtoneManager.getRingtone(context.applicationContext, alarmUri)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    ringtone?.audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                }
                ringtone?.play()
                activeRingtone = ringtone
            }
        }

        if (vibrate) {
            runCatching {
                val pattern = longArrayOf(0, 350, 150, 350, 150, 500)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    manager?.defaultVibrator?.vibrate(
                        VibrationEffect.createWaveform(pattern, -1)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
                    } else {
                        @Suppress("DEPRECATION")
                        vibrator?.vibrate(pattern, -1)
                    }
                }
            }
        }

        showCaptchaNotification(context, reason)
    }

    fun stopAlertSound() {
        runCatching {
            activeRingtone?.stop()
            activeRingtone = null
        }
    }

    private fun showCaptchaNotification(context: Context, reason: String) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_CAPTCHA_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("CẢNH BÁO CAPTCHA — ĐÃ TẠM DỪNG")
            .setContentText(reason)
            .setStyle(NotificationCompat.BigTextStyle().bigText(reason))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.notify(CAPTCHA_NOTIFICATION_ID, notification)
    }
}
