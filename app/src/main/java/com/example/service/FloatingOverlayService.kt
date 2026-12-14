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
import com.example.data.model.ButtonTemplateKey
import com.example.data.model.EnginePhase
import com.example.data.model.ScoutStatus
import com.example.engine.CaptchaAlertManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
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

    private var captureBoxView: View? = null
    private var captureBoxParams: WindowManager.LayoutParams? = null
    private var captureBoxTagText: TextView? = null
    private var captureBarView: View? = null
    private var captureBarParams: WindowManager.LayoutParams? = null
    private var captureActiveKeyLabel: TextView? = null
    private var captureSizeBtn: TextView? = null
    private var currentBoxSizeLevel: Int = -1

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

        val scanBtn = makeActionChip("Quét game", "#1C2331", "#F3F6FC") {
            coordinator.triggerDiagnosticScanAndCaptchaTest(simulateCaptcha = false)
        }
        btnRow.addView(
            scanBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(6) }
        )

        val capBtn = makeActionChip("Chụp nút", "#1C2331", "#E8B949") {
            coordinator.toggleCaptureOverlay()
            hideQuickBar()
        }
        btnRow.addView(
            capBtn,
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

    private fun boxDimensionsForLevel(level: Int): Pair<Int, Int> = when (level) {
        0 -> dp(74) to dp(58)
        2 -> dp(210) to dp(96)
        else -> dp(126) to dp(68)
    }

    private fun sizeLabelForLevel(level: Int): String = when (level) {
        0 -> "Cỡ: Nhỏ"
        2 -> "Cỡ: Lớn"
        else -> "Cỡ: Vừa"
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showCaptureOverlay(key: ButtonTemplateKey, sizeLevel: Int) {
        val coordinator = RoKScoutApplication.instance.coordinator
        val (screenW, screenH) = coordinator.getScreenDimensions()
        val (boxW, boxH) = boxDimensionsForLevel(sizeLevel)

        if (captureBoxView == null) {
            val boxRoot = FrameLayout(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(10).toFloat()
                    setColor(Color.parseColor("#24E8B949"))
                    setStroke(dp(2), Color.parseColor("#E8B949"), dp(8).toFloat(), dp(4).toFloat())
                }
            }

            val badge = TextView(this).apply {
                text = key.shortCode
                setTextColor(Color.parseColor("#0B0E14"))
                textSize = 10f
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(6), dp(2), dp(6), dp(2))
                background = GradientDrawable().apply {
                    cornerRadius = dp(6).toFloat()
                    setColor(Color.parseColor("#E8B949"))
                }
            }
            captureBoxTagText = badge
            boxRoot.addView(
                badge,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.START
                ).apply {
                    topMargin = dp(4)
                    marginStart = dp(4)
                }
            )

            val savedInfo = RoKScoutApplication.instance.templateStorage.templatesFlow.value[key]
            val initCx = ((savedInfo?.anchorXRatio ?: key.defaultAnchorX) * screenW).toInt()
            val initCy = ((savedInfo?.anchorYRatio ?: key.defaultAnchorY) * screenH).toInt()

            val params = WindowManager.LayoutParams(
                boxW,
                boxH,
                overlayLayoutType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = (initCx - boxW / 2).coerceIn(0, (screenW - boxW).coerceAtLeast(0))
                y = (initCy - boxH / 2).coerceIn(0, (screenH - boxH).coerceAtLeast(0))
            }

            var initX = 0
            var initY = 0
            var touchX = 0f
            var touchY = 0f

            boxRoot.setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initX = params.x
                        initY = params.y
                        touchX = event.rawX
                        touchY = event.rawY
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = (initX + (event.rawX - touchX).toInt()).coerceIn(0, (screenW - params.width).coerceAtLeast(0))
                        params.y = (initY + (event.rawY - touchY).toInt()).coerceIn(0, (screenH - params.height).coerceAtLeast(0))
                        runCatching { windowManager.updateViewLayout(boxRoot, params) }
                        true
                    }
                    else -> false
                }
            }

            captureBoxView = boxRoot
            captureBoxParams = params
            currentBoxSizeLevel = sizeLevel
            windowManager.addView(boxRoot, params)
        } else {
            captureBoxTagText?.text = key.shortCode
            if (currentBoxSizeLevel != sizeLevel) {
                currentBoxSizeLevel = sizeLevel
                val bParams = captureBoxParams
                val bView = captureBoxView
                if (bParams != null && bView != null) {
                    val cx = bParams.x + bParams.width / 2
                    val cy = bParams.y + bParams.height / 2
                    bParams.width = boxW
                    bParams.height = boxH
                    bParams.x = (cx - boxW / 2).coerceIn(0, (screenW - boxW).coerceAtLeast(0))
                    bParams.y = (cy - boxH / 2).coerceIn(0, (screenH - boxH).coerceAtLeast(0))
                    runCatching { windowManager.updateViewLayout(bView, bParams) }
                }
            }
        }

        if (captureBarView == null) {
            val bar = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(8), dp(10), dp(8))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.parseColor("#F5141923"))
                    setStroke(dp(1), Color.parseColor("#E8B949"))
                }
            }

            val label = TextView(this).apply {
                text = key.titleVi
                setTextColor(Color.parseColor("#F3F6FC"))
                textSize = 11f
                typeface = Typeface.DEFAULT_BOLD
            }
            captureActiveKeyLabel = label
            bar.addView(
                label,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(8) }
            )

            fun barBtn(textLabel: String, bg: String, fg: String, action: () -> Unit): TextView {
                return TextView(this).apply {
                    text = textLabel
                    setTextColor(Color.parseColor(fg))
                    textSize = 11f
                    typeface = Typeface.DEFAULT_BOLD
                    setPadding(dp(8), dp(6), dp(8), dp(6))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(8).toFloat()
                        setColor(Color.parseColor(bg))
                    }
                    setOnClickListener { action() }
                }
            }

            bar.addView(
                barBtn("Đổi nút", "#1C2331", "#E8B949") {
                    val entries = ButtonTemplateKey.entries
                    val current = coordinator.runtimeState.value.activeTemplateKey
                    val next = entries[(entries.indexOf(current) + 1) % entries.size]
                    coordinator.selectTemplateKey(next)
                },
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(5) }
            )

            val sizeBtn = barBtn(sizeLabelForLevel(sizeLevel), "#1C2331", "#A7B4C8") {
                coordinator.cycleCaptureBoxSize()
            }
            captureSizeBtn = sizeBtn
            bar.addView(
                sizeBtn,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(5) }
            )

            bar.addView(
                barBtn("Chụp & Lưu", "#2EE59D", "#0B0E14") {
                    performCleanButtonCapture()
                },
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(5) }
            )

            bar.addView(
                barBtn("Đóng", "#3D1822", "#FF5468") {
                    coordinator.toggleCaptureOverlay()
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

            captureBarView = bar
            captureBarParams = barParams
            windowManager.addView(bar, barParams)
        } else {
            captureActiveKeyLabel?.text = key.titleVi
            captureSizeBtn?.text = sizeLabelForLevel(sizeLevel)
        }
    }

    private fun performCleanButtonCapture() {
        val coordinator = RoKScoutApplication.instance.coordinator
        if (!ScreenCaptureService.isProjectionActive()) {
            Toast.makeText(
                this,
                "Hãy cấp quyền Quay chụp màn hình trong app RoK Scout trước khi chụp nút!",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        val bParams = captureBoxParams ?: return
        val activeKey = coordinator.runtimeState.value.activeTemplateKey
        val (screenW, screenH) = coordinator.getScreenDimensions()

        val leftRatio = (bParams.x.toFloat() / screenW.toFloat()).coerceIn(0f, 0.95f)
        val topRatio = (bParams.y.toFloat() / screenH.toFloat()).coerceIn(0f, 0.95f)
        val rightRatio = ((bParams.x + bParams.width).toFloat() / screenW.toFloat()).coerceIn(leftRatio + 0.03f, 1f)
        val bottomRatio = ((bParams.y + bParams.height).toFloat() / screenH.toFloat()).coerceIn(topRatio + 0.03f, 1f)

        serviceScope.launch {
            try {
                // Temporarily hide overlay frames so captured button image is 100% clean
                captureBoxView?.visibility = View.INVISIBLE
                captureBarView?.visibility = View.INVISIBLE
                bubbleView?.visibility = View.INVISIBLE
                quickBarView?.visibility = View.INVISIBLE
                delay(180L)

                val saved = coordinator.captureButtonFromGameScreen(
                    key = activeKey,
                    leftRatio = leftRatio,
                    topRatio = topRatio,
                    rightRatio = rightRatio,
                    bottomRatio = bottomRatio
                )

                val msg = if (saved) {
                    "Đã chụp & lưu mẫu: ${activeKey.titleVi}"
                } else {
                    "Không lấy được khung hình game — thử lại!"
                }
                Toast.makeText(this@FloatingOverlayService, msg, Toast.LENGTH_SHORT).show()
            } finally {
                captureBoxView?.visibility = View.VISIBLE
                captureBarView?.visibility = View.VISIBLE
                bubbleView?.visibility = View.VISIBLE
                quickBarView?.visibility = View.VISIBLE
            }
        }
    }

    private fun hideCaptureOverlay() {
        captureBoxView?.let { runCatching { windowManager.removeView(it) } }
        captureBoxView = null
        captureBoxParams = null
        captureBarView?.let { runCatching { windowManager.removeView(it) } }
        captureBarView = null
        captureBarParams = null
        currentBoxSizeLevel = -1
    }

    private fun observeRuntimeState() {
        stateJob?.cancel()
        stateJob = serviceScope.launch {
            RoKScoutApplication.instance.coordinator.runtimeState.collect { state ->
                updateBubbleVisuals(state)
                if (isQuickBarExpanded) {
                    updateQuickBarVisuals(state)
                }
                if (state.captureOverlayActive) {
                    showCaptureOverlay(state.activeTemplateKey, state.captureBoxSizeLevel)
                } else {
                    hideCaptureOverlay()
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

        val busyCount = state.scouts.count {
            it.status == ScoutStatus.EXPLORING || it.status == ScoutStatus.COLLECTING
        }
        val totalEnabled = state.scouts.count { it.status != ScoutStatus.DISABLED }
        bubbleCountLabel?.text = when (state.phase) {
            EnginePhase.CAPTCHA_PAUSED -> "CAP!"
            EnginePhase.IDLE -> "ROK"
            else -> "$busyCount/$totalEnabled"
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
        hideCaptureOverlay()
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
            .setContentText("Chạm bong bóng trong game để chụp nút hoặc chạy tự động")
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
