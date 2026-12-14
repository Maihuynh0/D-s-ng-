package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.data.local.AppDatabase
import com.example.data.local.ExplorationRepository
import com.example.data.local.PreferencesRepository
import com.example.data.local.TemplateStorage
import com.example.engine.AutomationCoordinator
import com.example.engine.CaptchaAlertManager

class RoKScoutApplication : Application() {

    lateinit var preferencesRepository: PreferencesRepository
        private set

    lateinit var explorationRepository: ExplorationRepository
        private set

    lateinit var templateStorage: TemplateStorage
        private set

    lateinit var coordinator: AutomationCoordinator
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        createNotificationChannels()

        val db = AppDatabase.getInstance(this)
        preferencesRepository = PreferencesRepository(this)
        explorationRepository = ExplorationRepository(db.explorationDao())
        templateStorage = TemplateStorage(this)
        coordinator = AutomationCoordinator(
            appContext = this,
            preferencesRepository = preferencesRepository,
            explorationRepository = explorationRepository,
            templateStorage = templateStorage
        )
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return

            val automationChannel = NotificationChannel(
                CaptchaAlertManager.CHANNEL_AUTOMATION_ID,
                getString(R.string.notification_channel_automation),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Hiển thị trạng thái bảng điều khiển nổi và nhận diện màn hình"
            }

            val captchaChannel = NotificationChannel(
                CaptchaAlertManager.CHANNEL_CAPTCHA_ID,
                getString(R.string.notification_channel_captcha),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Báo động tức thì khi phát hiện xác minh Captcha trong game"
                enableVibration(true)
            }

            nm.createNotificationChannel(automationChannel)
            nm.createNotificationChannel(captchaChannel)
        }
    }

    companion object {
        lateinit var instance: RoKScoutApplication
            private set
    }
}
