package com.example.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.RoKScoutApplication
import com.example.data.model.AutomationRuntimeState
import com.example.data.model.EnginePhase
import com.example.data.model.ScoutActionStep
import com.example.engine.CaptchaAlertManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

class FloatingOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var stateJob: Job? = null

    private var bubbleView: View? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var bubbleStatusDot: View? = null
    private var bubbleCountLabel: TextView? = null

    private var quickBarView: View? = null
    private var quickBarParams: WindowManager.LayoutParams? = null
    private var quickTitleText: TextView? = null
    private var quickStatsText: TextView? = null
    private var quickToggleBtn: TextView? = null
    private var isQuickBarExpanded = false

    private var pinView: View? = null
    private var pinParams: WindowManager.LayoutParams? = null
    private var pinBarView: View? = null
    private var pinBarParams: WindowManager.LayoutParams? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            removeAllOverlays()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (bubbleView == null) {
            showCompactBubble()
        }
        observeRuntimeState()
        return START_STICKY
    }

    private fun overlayLayoutType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    ).toInt()

    @SuppressLint("ClickableViewAccessibility")
    private fun showCompactBubble() {
        val sizePx = dp(56)
        val container = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#E6141923"))
                setStroke(dp(2), Color.parseColor("#E8B949"))
            }
            elevation = dp(8).toFloat()
        }

        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }

        val dot = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#2EE59D"))
            }
        }
        bubbleStatusDot = dot
        inner.addView(dot, LinearLayout.LayoutParams(dp(10), dp(10)).apply {
            bottomMargin = dp(2)
        })

        val label = TextView(this).apply {
            text = "ROK"
            setTextColor(Color.parseColor("#F3F6FC"))
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        bubbleCountLabel = label
        inner.addView(label)

        container.addView(
            inner,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            overlayLayoutType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(160)
        }

        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 6 || abs(dy) > 6) moved = true
                    params.x = initialX + dx
                    params.y = initialY + dy
                    runCatching { windowManager.updateViewLayout(container, params) }
                    if (isQuickBarExpanded) positionQuickBarNearBubble()
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        toggleQuickBar()
                    } else {
                        snapBubbleToEdge(container, params)
                    }
                    true
                }
                else -> false
            }
        }

        bubbleView = container
        bubbleParams = params
        windowManager.addView(container, params)
    }

    private fun snapBubbleToEdge(view: View, params: WindowManager.LayoutParams) {
        val (screenW, _) = RoKScoutApplication.instance.coordinator.getScreenDimensions()
        val margin = dp(12)
        params.x = if (params.x + view.width / 2 < screenW / 2) margin else (screenW - view.width - margin)
        runCatching { windowManager.updateViewLayout(view, params) }
        if (isQuickBarExpanded) positionQuickBarNearBubble()
    }

    private fun toggleQuickBar() {
        if (isQuickBarExpanded) hideQuickBar() else showQuickBar()
    }

    private fun showQuickBar() {
        if (quickBarView != null) return
        val coordinator = RoKScoutApplication.instance.coordinator

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#F2141923"))
                setStroke(dp(1), Color.parseColor("#2A3447"))
            }
            elevation = dp(10).toFloat()
        }

        val title = TextView(this).apply {
            text = "RoK Scout • Sẵn sàng"
            setTextColor(Color.parseColor("#E8B949"))
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
        }
        quickTitleText = title
        card.addView(title)

        val stats = TextView(this).apply {
            text = "Sương: 0 • Hang: 0 • Làng: 0"
            setTextColor(Color.parseColor("#A7B4C8"))
            textSize = 11f
            setPadding(0, dp(2), 0, dp(8))
        }
        quickStatsText = stats
        card.addView(stats)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        fun makeActionChip(label: String, bgHex: String, fgHex: String, onClick: () -> Unit): TextView {
            return TextView(this).apply {
                text = label
                setTextColor(Color.parseColor(fgHex))
                textSize = 11f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(dp(10), dp(7), dp(10), dp(7))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(10).toFloat()
                    setColor(Color.parseColor(bgHex))
                }
                setOnClickListener { onClick() }
            }
        }

        val toggleBtn = makeActionChip("Bắt đầu", "#2EE59D", "#0B0E14") {
            if (coordinator.runtimeState.value.phase.isActive) {
                coordinator.stopAutomation("Tạm dừng từ thanh nổi")
            } else {
                coordinator.startAutomation()
            }
        }
        quickToggleBtn = toggleBtn
        btnRow.addView(
            toggleBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(6) }
        )

        val scanBtn = makeActionChip("Quét thử", "#1C2331", "#F3F6FC") {
            coordinator.triggerDiagnosticScanAndCaptchaTest(simulateCaptcha = false)
        }
        btnRow.addView(
            scanBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(6) }
        )

        val pinBtn = makeActionChip("Vị trí TS", "#1C2331", "#E8B949") {
            coordinator.togglePinScoutCampOverlay()
            hideQuickBar()
        }
        btnRow.addView(
            pinBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(6) }
        )

        val closeBtn = makeActionChip("Tắt", "#3D1822", "#FF5468") {
            coordinator.stopFloatingOverlay()
        }
        btnRow.addView(closeBtn)

        card.addView(btnRow)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayLayoutType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        quickBarView = card
        quickBarParams = params
        isQuickBarExpanded = true
        windowManager.addView(card, params)
        positionQuickBarNearBubble()
        updateQuickBarVisuals(coordinator.runtimeState.value)
    }

    private fun positionQuickBarNearBubble() {
        val bParams = bubbleParams ?: return
        val qParams = quickBarParams ?: return
        val qView = quickBarView ?: return
        val (screenW, _) = RoKScoutApplication.instance.coordinator.getScreenDimensions()

        qParams.y = bParams.y.coerceAtLeast(dp(24))
        qParams.x = if (bParams.x < screenW / 2) {
            bParams.x + dp(64)
        } else {
            (bParams.x - dp(300)).coerceAtLeast(dp(8))
        }
        runCatching { windowManager.updateViewLayout(qView, qParams) }
    }

    private fun hideQuickBar() {
        quickBarView?.let { runCatching { windowManager.removeView(it) } }
        quickBarView = null
        quickBarParams = null
        isQuickBarExpanded = false
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showPinScoutCampOverlay() {
        val coordinator = RoKScoutApplication.instance.coordinator
        val (screenW, screenH) = coordinator.getScreenDimensions()

        if (pinView == null) {
            val sizePx = dp(52)
            val root = FrameLayout(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#33E8B949"))
                    setStroke(dp(2), Color.parseColor("#E8B949"))
                }
            }
            val dot = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#2EE59D"))
                }
            }
            root.addView(dot, FrameLayout.LayoutParams(dp(12), dp(12), Gravity.CENTER))

            val tag = TextView(this).apply {
                text = "TS"
                setTextColor(Color.parseColor("#FFFFFF"))
                textSize = 10f
                typeface = Typeface.DEFAULT_BOLD
            }
            root.addView(
                tag,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.CENTER_HORIZONTAL
                )
            )

            val params = WindowManager.LayoutParams(
                sizePx,
                sizePx,
                overlayLayoutType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = (screenW * 0.45f - sizePx / 2f).toInt()
                y = (screenH * 0.48f - sizePx / 2f).toInt()
            }

            var initX = 0
            var initY = 0
            var touchX = 0f
            var touchY = 0f

            root.setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initX = params.x
                        initY = params.y
                        touchX = event.rawX
                        touchY = event.rawY
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = (initX + (event.rawX - touchX).toInt()).coerceIn(0, screenW - sizePx)
                        params.y = (initY + (event.rawY - touchY).toInt()).coerceIn(0, screenH - sizePx)
                        runCatching { windowManager.updateViewLayout(root, params) }
                        true
                    }
                    else -> false
                }
            }

            pinView = root
            pinParams = params
            windowManager.addView(root, params)

            serviceScope.launch {
                val profile = RoKScoutApplication.instance.preferencesRepository.calibrationFlow.first()
                val pt = profile.scoutCamp
                params.x = (pt.toPixelX(screenW) - sizePx / 2f).toInt().coerceIn(0, screenW - sizePx)
                params.y = (pt.toPixelY(screenH) - sizePx / 2f).toInt().coerceIn(0, screenH - sizePx)
                runCatching { windowManager.updateViewLayout(root, params) }
            }
        }

        if (pinBarView == null) {
            val bar = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(8), dp(12), dp(8))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.parseColor("#F5141923"))
                    setStroke(dp(1), Color.parseColor("#E8B949"))
                }
            }

            val label = TextView(this).apply {
                text = "Kéo chấm tròn vào Trại Trinh Sát"
                setTextColor(Color.parseColor("#F3F6FC"))
                textSize = 11f
                typeface = Typeface.DEFAULT_BOLD
            }
            bar.addView(
                label,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(10) }
            )

            fun barBtn(textLabel: String, bg: String, fg: String, action: () -> Unit): TextView {
                return TextView(this).apply {
                    text = textLabel
                    setTextColor(Color.parseColor(fg))
                    textSize = 11f
                    typeface = Typeface.DEFAULT_BOLD
                    setPadding(dp(9), dp(6), dp(9), dp(6))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(8).toFloat()
                        setColor(Color.parseColor(bg))
                    }
                    setOnClickListener { action() }
                }
            }

            bar.addView(
                barBtn("Lưu vị trí", "#2EE59D", "#0B0E14") {
                    val pParams = pinParams ?: return@barBtn
                    val pView = pinView ?: return@barBtn
                    val (w, h) = coordinator.getScreenDimensions()
                    val cx = (pParams.x + pView.width / 2f) / w.toFloat()
                    val cy = (pParams.y + pView.height / 2f) / h.toFloat()
                    coordinator.saveScoutCampPosition(cx, cy)
                    Toast.makeText(this@FloatingOverlayService, "Đã lưu vị trí Trại Trinh Sát!", Toast.LENGTH_SHORT).show()
                    coordinator.togglePinScoutCampOverlay()
                },
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(6) }
            )

            bar.addView(
                barBtn("Đóng", "#3D1822", "#FF5468") {
                    coordinator.togglePinScoutCampOverlay()
                }
            )

            val barParams = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayLayoutType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                y = dp(24)
            }

            pinBarView = bar
            pinBarParams = barParams
            windowManager.addView(bar, barParams)
        }
    }

    private fun hidePinScoutCampOverlay() {
        pinView?.let { runCatching { windowManager.removeView(it) } }
        pinView = null
        pinParams = null
        pinBarView?.let { runCatching { windowManager.removeView(it) } }
        pinBarView = null
        pinBarParams = null
    }

    private fun observeRuntimeState() {
        stateJob?.cancel()
        stateJob = serviceScope.launch {
            RoKScoutApplication.instance.coordinator.runtimeState.collect { state ->
                updateBubbleVisuals(state)
                if (isQuickBarExpanded) {
                    updateQuickBarVisuals(state)
                }
                if (state.pinScoutCampOverlayActive) {
                    showPinScoutCampOverlay()
                } else {
                    hidePinScoutCampOverlay()
                }
            }
        }
    }

    private fun updateBubbleVisuals(state: AutomationRuntimeState) {
        val container = bubbleView as? FrameLayout ?: return
        val bg = container.background as? GradientDrawable ?: return
        val dotBg = bubbleStatusDot?.background as? GradientDrawable

        val borderColor = when (state.phase) {
            EnginePhase.CAPTCHA_PAUSED, EnginePhase.ERROR -> Color.parseColor("#FF5468")
            EnginePhase.IDLE -> Color.parseColor("#E8B949")
            else -> Color.parseColor("#2EE59D")
        }
        bg.setStroke(dp(2), borderColor)
        dotBg?.setColor(borderColor)

        val activeSlot = state.scouts.firstOrNull { it.slotNumber == state.activeScoutSlot }
        val stepIndex = activeSlot?.currentStep?.index ?: 0
        bubbleCountLabel?.text = when (state.phase) {
            EnginePhase.CAPTCHA_PAUSED -> "CAP!"
            EnginePhase.IDLE -> "ROK"
            else -> if (state.activeScoutSlot > 0 && stepIndex > 0) {
                "T${state.activeScoutSlot}:$stepIndex/5"
            } else {
                val busy = state.scouts.count { it.status.name != "IDLE" && it.status.name != "DISABLED" }
                val total = state.scouts.count { it.status.name != "DISABLED" }
                "$busy/$total"
            }
        }
    }

    private fun updateQuickBarVisuals(state: AutomationRuntimeState) {
        quickTitleText?.text = "RoK Scout • ${state.phase.labelVi}"
        quickTitleText?.setTextColor(
            when (state.phase) {
                EnginePhase.CAPTCHA_PAUSED, EnginePhase.ERROR -> Color.parseColor("#FF5468")
                EnginePhase.IDLE -> Color.parseColor("#E8B949")
                else -> Color.parseColor("#2EE59D")
            }
        )
        quickStatsText?.text =
            "Sương: ${state.sessionFogsExplored} • Hang: ${state.sessionCavesCollected} • Làng: ${state.sessionVillagesVisited}"

        quickToggleBtn?.apply {
            if (state.phase.isActive) {
                text = "Tạm dừng"
                setTextColor(Color.parseColor("#0B0E14"))
                (background as? GradientDrawable)?.setColor(Color.parseColor("#FFA94D"))
            } else {
                text = "Bắt đầu"
                setTextColor(Color.parseColor("#0B0E14"))
                (background as? GradientDrawable)?.setColor(Color.parseColor("#2EE59D"))
            }
        }
    }

    private fun removeAllOverlays() {
        hideQuickBar()
        hidePinScoutCampOverlay()
        bubbleView?.let { runCatching { windowManager.removeView(it) } }
        bubbleView = null
        bubbleParams = null
    }

    override fun onDestroy() {
        super.onDestroy()
        stateJob?.cancel()
        serviceScope.cancel()
        removeAllOverlays()
        runCatching { RoKScoutApplication.instance.coordinator.setOverlayVisible(false) }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            this,
            11,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CaptchaAlertManager.CHANNEL_AUTOMATION_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Bong bóng điều khiển RoK Scout đang bật")
            .setContentText("Chạm bong bóng trong game để đặt vị trí Trại Trinh Sát hoặc chạy tự động")
            .setOngoing(true)
            .setContentIntent(pending)
            .build()
    }

    companion object {
        const val ACTION_SHOW = "com.example.action.SHOW_OVERLAY"
        const val ACTION_STOP = "com.example.action.STOP_OVERLAY"
        private const val NOTIFICATION_ID = 4022
    }
}
