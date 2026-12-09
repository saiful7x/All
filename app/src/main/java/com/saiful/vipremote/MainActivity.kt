package com.saiful.vipremote

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.saiful.vipremote.data.model.RequestStatus
import com.saiful.vipremote.ui.components.AccessibilityConsentDialog
import com.saiful.vipremote.ui.components.ActiveSessionTopBanner
import com.saiful.vipremote.ui.components.FeedbackBanner
import com.saiful.vipremote.ui.components.OfflineWarningBanner
import com.saiful.vipremote.ui.screens.AuthScreen
import com.saiful.vipremote.ui.screens.ConnectScreen
import com.saiful.vipremote.ui.screens.DashboardScreen
import com.saiful.vipremote.ui.screens.SessionScreen
import com.saiful.vipremote.ui.screens.SettingsScreen
import com.saiful.vipremote.ui.theme.DeepViolet
import com.saiful.vipremote.ui.theme.ElectricPurple
import com.saiful.vipremote.ui.theme.MidnightSurface
import com.saiful.vipremote.ui.theme.ObsidianBg
import com.saiful.vipremote.ui.theme.SaifulVipRemoteTheme
import com.saiful.vipremote.ui.theme.SoftLilac
import com.saiful.vipremote.ui.theme.TextMuted
import com.saiful.vipremote.ui.theme.TextPrimary
import com.saiful.vipremote.ui.viewmodel.MainViewModel

private enum class MainRoute(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    DASHBOARD("dashboard", "Dashboard", Icons.Default.Dashboard),
    CONNECT("connect", "Connect", Icons.Default.Group),
    SESSION("session", "Session", Icons.Default.Cast),
    SETTINGS("settings", "Settings", Icons.Default.Settings)
}

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SaifulVipRemoteTheme {
                SaifulVipRemoteAppShell(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun SaifulVipRemoteAppShell(viewModel: MainViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val remoteVideoTrack by viewModel.remoteVideoTrack.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var showAccessibilityExplainer by remember { mutableStateOf(false) }

    var notificationsGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted
    }

    val mediaProjectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        viewModel.onMediaProjectionResult(result.resultCode, result.data)
    }

    val launchScreenCaptureConsent: () -> Unit = {
        val mgr = context.getSystemService(MediaProjectionManager::class.java)
        if (mgr != null) {
            mediaProjectionLauncher.launch(mgr.createScreenCaptureIntent())
        }
    }

    // Refresh OS Accessibility setting whenever returning to app
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshAccessibilityOsStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Automatically trigger Android's official MediaProjection consent dialog when Sharer accepts session
    LaunchedEffect(uiState.awaitingProjectionConsent) {
        if (uiState.awaitingProjectionConsent) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsGranted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            launchScreenCaptureConsent()
        }
    }

    if (!uiState.isSessionInitialized) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = ElectricPurple)
        }
        return
    }

    val currentUser = uiState.currentUser
    if (currentUser == null) {
        AuthScreen(
            isLoading = uiState.isAuthLoading,
            errorMessage = uiState.authError,
            onClearError = viewModel::clearAuthError,
            onSignIn = viewModel::signIn,
            onRegister = viewModel::register
        )
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: MainRoute.DASHBOARD.route

    val pendingRequestsBadge = uiState.incomingRequests.count { it.status == RequestStatus.PENDING }
    val pendingSessionBadge = uiState.sessionInvites.count {
        it.initiatedByUid != currentUser.uid && it.status.name == "REQUESTED"
    }

    val navigateTo: (String) -> Unit = { route ->
        if (currentRoute != route) {
            navController.navigate(route) {
                popUpTo(MainRoute.DASHBOARD.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF140B24), ObsidianBg))
            )
    ) {
        val useNavRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(containerColor = MidnightSurface) {
                        MainRoute.entries.forEach { dest ->
                            val badgeCount = when (dest) {
                                MainRoute.CONNECT -> pendingRequestsBadge
                                MainRoute.SESSION -> pendingSessionBadge
                                else -> 0
                            }
                            NavigationBarItem(
                                selected = currentRoute == dest.route,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (badgeCount > 0) {
                                                Badge(containerColor = ElectricPurple) {
                                                    Text("$badgeCount", color = ObsidianBg)
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(dest.icon, contentDescription = dest.label)
                                    }
                                },
                                label = { Text(dest.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = TextPrimary,
                                    selectedTextColor = SoftLilac,
                                    indicatorColor = DeepViolet,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag("nav_${dest.route}")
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
                    NavigationRail(
                        containerColor = MidnightSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        MainRoute.entries.forEach { dest ->
                            val badgeCount = when (dest) {
                                MainRoute.CONNECT -> pendingRequestsBadge
                                MainRoute.SESSION -> pendingSessionBadge
                                else -> 0
                            }
                            NavigationRailItem(
                                selected = currentRoute == dest.route,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (badgeCount > 0) {
                                                Badge(containerColor = ElectricPurple) {
                                                    Text("$badgeCount", color = ObsidianBg)
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(dest.icon, contentDescription = dest.label)
                                    }
                                },
                                label = { Text(dest.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = TextPrimary,
                                    selectedTextColor = SoftLilac,
                                    indicatorColor = DeepViolet,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    OfflineWarningBanner(visible = !uiState.isRtdbConnected)
                    ActiveSessionTopBanner(
                        session = uiState.activeSession,
                        myUid = currentUser.uid,
                        isControlApproved = uiState.isRemoteControlApproved,
                        onOpenSession = { navigateTo(MainRoute.SESSION.route) },
                        onStopSharing = viewModel::stopActiveSession
                    )
                    FeedbackBanner(
                        message = uiState.statusBanner,
                        isError = uiState.isStatusError,
                        onDismiss = viewModel::dismissBanner
                    )

                    NavHost(
                        navController = navController,
                        startDestination = MainRoute.DASHBOARD.route,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(MainRoute.DASHBOARD.route) {
                            DashboardScreen(
                                uiState = uiState,
                                onNavigateToConnect = { navigateTo(MainRoute.CONNECT.route) },
                                onNavigateToSession = { navigateTo(MainRoute.SESSION.route) },
                                onRespondToSessionInvite = viewModel::respondToSessionInvite,
                                onOpenAccessibilityExplainer = { showAccessibilityExplainer = true }
                            )
                        }
                        composable(MainRoute.CONNECT.route) {
                            ConnectScreen(
                                uiState = uiState,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onSearch = viewModel::searchUser,
                                onSendRequest = viewModel::sendConnectionRequest,
                                onRespondRequest = viewModel::respondToConnectionRequest,
                                onCancelOutgoingRequest = viewModel::cancelOutgoingRequest,
                                onDisconnectPeer = viewModel::disconnectPeer,
                                onShareMyScreen = { peer ->
                                    viewModel.startShareMyScreenInvite(peer)
                                    navigateTo(MainRoute.SESSION.route)
                                },
                                onRequestPeerScreen = { peer ->
                                    viewModel.requestToViewPeerScreen(peer)
                                    navigateTo(MainRoute.SESSION.route)
                                }
                            )
                        }
                        composable(MainRoute.SESSION.route) {
                            SessionScreen(
                                uiState = uiState,
                                remoteVideoTrack = remoteVideoTrack,
                                eglContext = viewModel.eglContext,
                                onAttachSession = viewModel::attachSession,
                                onRespondToSessionInvite = viewModel::respondToSessionInvite,
                                onRequestMediaProjectionNow = launchScreenCaptureConsent,
                                onStopSharing = viewModel::stopActiveSession,
                                onDismissEnded = viewModel::dismissEndedSession,
                                onRequestRemoteControl = viewModel::requestRemoteControl,
                                onSetRemoteControlApproved = viewModel::setRemoteControlApproved,
                                onStopRemoteControl = viewModel::stopRemoteControl,
                                onSendRemoteCommand = viewModel::sendRemoteCommand,
                                onOpenAccessibilityExplainer = { showAccessibilityExplainer = true },
                                onNavigateToConnect = { navigateTo(MainRoute.CONNECT.route) }
                            )
                        }
                        composable(MainRoute.SETTINGS.route) {
                            SettingsScreen(
                                uiState = uiState,
                                notificationsGranted = notificationsGranted,
                                onRequestNotificationPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                onOpenAccessibilityExplainer = { showAccessibilityExplainer = true },
                                onSaveTurnConfig = viewModel::saveTurnConfig,
                                onLogout = viewModel::signOut
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAccessibilityExplainer) {
        AccessibilityConsentDialog(
            onOpenSettings = {
                showAccessibilityExplainer = false
                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            },
            onDismiss = { showAccessibilityExplainer = false }
        )
    }
}
