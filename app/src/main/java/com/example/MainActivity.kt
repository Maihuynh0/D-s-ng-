package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.service.ScreenCaptureService
import com.example.ui.MainViewModel
import com.example.ui.navigation.NavRoutes
import com.example.ui.screens.CalibrationScreen
import com.example.ui.screens.ConfigScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LogsScreen
import com.example.ui.theme.CommanderGold
import com.example.ui.theme.CommanderGoldContainer
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.RoKScoutTheme
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TextSecondary

private data class TopTabItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RoKScoutTheme {
                RoKScoutRootApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoKScoutRootApp(
    viewModel: MainViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val runtimeState by viewModel.runtimeState.collectAsStateWithLifecycle()
    val config by viewModel.config.collectAsStateWithLifecycle()
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val totals by viewModel.totals.collectAsStateWithLifecycle()

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val mediaProjectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val serviceIntent = Intent(context, ScreenCaptureService::class.java).apply {
                action = ScreenCaptureService.ACTION_START
                putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, result.data)
            }
            ContextCompat.startForegroundService(context, serviceIntent)
        } else {
            Toast.makeText(context, "Bạn đã từ chối quyền nhận diện màn hình.", Toast.LENGTH_SHORT).show()
        }
        viewModel.refreshPermissions()
    }

    val settingsReturnLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshPermissions()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    fun requestAccessibility() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        settingsReturnLauncher.launch(intent)
    }

    fun requestOverlay() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
        settingsReturnLauncher.launch(intent)
    }

    fun requestScreenCapture() {
        val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        mediaProjectionLauncher.launch(mpm.createScreenCaptureIntent())
    }

    fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val tabs = listOf(
        TopTabItem(NavRoutes.ROUTE_DASHBOARD, "Điều Khiển", Icons.Filled.Radar, Icons.Outlined.Radar, "tab_dashboard"),
        TopTabItem(NavRoutes.ROUTE_CONFIG, "Cấu Hình", Icons.Filled.Tune, Icons.Outlined.Tune, "tab_config"),
        TopTabItem(NavRoutes.ROUTE_CALIBRATION, "Mẫu Nút", Icons.Filled.PhotoCamera, Icons.Outlined.PhotoCamera, "tab_calibration"),
        TopTabItem(NavRoutes.ROUTE_LOGS, "Nhật Ký", Icons.Filled.History, Icons.Outlined.History, "tab_logs")
    )

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: NavRoutes.ROUTE_DASHBOARD

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 700.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "RoK Scout Tactical",
                            style = MaterialTheme.typography.titleLarge,
                            color = CommanderGold
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = TacticalSurface
                    )
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = TacticalSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                modifier = Modifier.testTag(tab.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = CommanderGold,
                                    selectedTextColor = CommanderGold,
                                    indicatorColor = CommanderGoldContainer,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(containerColor = TacticalSurface) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                modifier = Modifier.testTag(tab.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = CommanderGold,
                                    selectedTextColor = CommanderGold,
                                    indicatorColor = CommanderGoldContainer,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = NavRoutes.ROUTE_DASHBOARD
                    ) {
                        composable(NavRoutes.ROUTE_DASHBOARD) {
                            DashboardScreen(
                                runtimeState = runtimeState,
                                config = config,
                                templates = templates,
                                totals = totals,
                                onRequestAccessibility = ::requestAccessibility,
                                onRequestOverlay = ::requestOverlay,
                                onRequestScreenCapture = ::requestScreenCapture,
                                onRequestNotifications = ::requestNotifications,
                                onToggleOverlay = {
                                    if (runtimeState.overlayVisible) {
                                        viewModel.stopFloatingOverlay()
                                    } else {
                                        val started = viewModel.startFloatingOverlay()
                                        if (!started) {
                                            Toast.makeText(
                                                context,
                                                "Cần cấp quyền Hiển thị trên ứng dụng khác trước.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                            requestOverlay()
                                        }
                                    }
                                },
                                onToggleAutomation = {
                                    if (!runtimeState.permissions.accessibilityEnabled && !runtimeState.phase.isActive) {
                                        Toast.makeText(
                                            context,
                                            "Vui lòng bật quyền Trợ năng cho RoK Scout.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        requestAccessibility()
                                    } else if (!runtimeState.permissions.mediaProjectionGranted && !runtimeState.phase.isActive) {
                                        Toast.makeText(
                                            context,
                                            "Vui lòng bật quyền Quay chụp màn hình để quét trực tiếp trong game.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        requestScreenCapture()
                                    } else {
                                        viewModel.toggleAutomation()
                                    }
                                },
                                onLaunchRoK = {
                                    if (!viewModel.launchRiseOfKingdoms()) {
                                        Toast.makeText(
                                            context,
                                            "Không tìm thấy Rise of Kingdoms trên thiết bị này.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                onOpenTemplatesTab = { navigateToTab(NavRoutes.ROUTE_CALIBRATION) },
                                onTestScreenScan = { viewModel.testScreenScan() },
                                onTestCaptchaAlert = { viewModel.testCaptchaAlert() }
                            )
                        }

                        composable(NavRoutes.ROUTE_CONFIG) {
                            ConfigScreen(
                                config = config,
                                onScoutCountChange = viewModel::setScoutCount,
                                onModeChange = viewModel::setExplorationMode,
                                onSweepPatternChange = viewModel::setSweepPattern,
                                onCollectCavesChange = viewModel::setCollectCaves,
                                onCollectVillagesChange = viewModel::setCollectVillages,
                                onStepTimingChange = viewModel::setStepTiming,
                                onTemplateMatchSettingsChange = viewModel::setTemplateMatchSettings,
                                onJitterChange = viewModel::setJitterRadius,
                                onAutoBreakChange = viewModel::setAutoBreak,
                                onCaptchaSettingsChange = viewModel::setCaptchaSettings
                            )
                        }

                        composable(NavRoutes.ROUTE_CALIBRATION) {
                            CalibrationScreen(
                                templates = templates,
                                runtimeState = runtimeState,
                                onSelectTemplateKey = viewModel::selectTemplateKey,
                                onToggleCaptureOverlay = { key ->
                                    if (!runtimeState.permissions.overlayEnabled) {
                                        Toast.makeText(
                                            context,
                                            "Cần quyền Hiển thị trên ứng dụng khác để mở khung chụp nút.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        requestOverlay()
                                    } else if (!runtimeState.permissions.mediaProjectionGranted) {
                                        Toast.makeText(
                                            context,
                                            "Cần quyền Quay chụp màn hình để chụp ảnh nút trong game.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        requestScreenCapture()
                                    } else {
                                        viewModel.toggleCaptureOverlay(key)
                                    }
                                },
                                onDeleteTemplate = viewModel::deleteTemplate,
                                onTestLiveScan = { viewModel.testScreenScan() }
                            )
                        }

                        composable(NavRoutes.ROUTE_LOGS) {
                            LogsScreen(
                                totals = totals,
                                sessions = sessions,
                                logs = logs,
                                onClearHistory = viewModel::clearHistory
                            )
                        }
                    }
                }
            }
        }
    }
}
