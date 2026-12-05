package com.example.navigation

import android.net.Uri
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.domain.TimerStatus
import com.example.ui.LockInViewModel
import com.example.ui.blocker.BlockScreen
import com.example.ui.components.AdaptiveSideNavigationRail
import com.example.ui.components.FloatingBottomNavigationBar
import com.example.ui.components.PrimaryDestination
import com.example.ui.focus.FocusScreen
import com.example.ui.home.HomeScreen
import com.example.ui.onboarding.OnboardingScreen
import com.example.ui.profile.ProfileScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.stats.AppUsageDetailScreen
import com.example.ui.stats.StatsScreen
import com.example.ui.theme.rememberReducedMotion

object LockInRoutes {
    const val HOME = "home"
    const val FOCUS = "focus"
    const val BLOCK = "block"
    const val STATS = "stats"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val APP_DETAIL_PATTERN = "app_detail/{pkg}"

    fun appDetail(packageName: String): String = "app_detail/${Uri.encode(packageName)}"
}

@Composable
fun LockInRoot(viewModel: LockInViewModel) {
    val settingsLoaded by viewModel.settingsLoaded.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()

    if (!settingsLoaded) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        )
        return
    }

    if (!settings.onboardingCompleted) {
        OnboardingScreen(
            permissions = permissions,
            onRefreshPermissions = viewModel::refreshPermissionsAndUsage,
            onFinish = { goal -> viewModel.completeOnboarding(goal) }
        )
        return
    }

    LockInMainShell(viewModel = viewModel)
}

@Composable
private fun LockInMainShell(viewModel: LockInViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val reducedMotion = rememberReducedMotion()

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val completedEvent by viewModel.lastCompletedEvent.collectAsStateWithLifecycle()
    val todayFocusSec by viewModel.todayFocusSeconds.collectAsStateWithLifecycle()
    val todaySessions by viewModel.todayCompletedSessions.collectAsStateWithLifecycle()
    val streak by viewModel.currentStreak.collectAsStateWithLifecycle()
    val weeklyDays by viewModel.weeklyFocusDays.collectAsStateWithLifecycle()
    val recentSessions by viewModel.recentSessions.collectAsStateWithLifecycle()
    val sessions30 by viewModel.sessionsLast30Days.collectAsStateWithLifecycle()
    val totalFocusSec by viewModel.totalFocusSeconds.collectAsStateWithLifecycle()
    val totalSessions by viewModel.totalCompletedSessions.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val isAccessibilityLive by viewModel.isAccessibilityLive.collectAsStateWithLifecycle()
    val blockingEval by viewModel.blockingEvaluation.collectAsStateWithLifecycle()
    val blockedAppsCount by viewModel.blockedAppsCount.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val isLoadingApps by viewModel.isLoadingApps.collectAsStateWithLifecycle()
    val blockedApps by viewModel.blockedApps.collectAsStateWithLifecycle()
    val schedules by viewModel.schedules.collectAsStateWithLifecycle()
    val websites by viewModel.blockedWebsites.collectAsStateWithLifecycle()
    val isVpnRunning by viewModel.isVpnRunning.collectAsStateWithLifecycle()
    val vpnBlockedCount by viewModel.vpnBlockedCount.collectAsStateWithLifecycle()
    val vpnLastError by viewModel.vpnLastError.collectAsStateWithLifecycle()
    val statsRange by viewModel.statsRange.collectAsStateWithLifecycle()
    val customRangeDays by viewModel.customRangeDays.collectAsStateWithLifecycle()
    val usageSnapshot by viewModel.usageSnapshot.collectAsStateWithLifecycle()
    val habits by viewModel.habits.collectAsStateWithLifecycle()
    val habitCompletions by viewModel.habitCompletionsLast14Days.collectAsStateWithLifecycle()
    val achievements by viewModel.achievements.collectAsStateWithLifecycle()
    val appDetail by viewModel.selectedAppDetail.collectAsStateWithLifecycle()
    val isLoadingDetail by viewModel.isLoadingAppDetail.collectAsStateWithLifecycle()
    val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    LaunchedEffect(snackbarMsg) {
        val msg = snackbarMsg ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionsAndUsage()
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isTopLevel = currentRoute in setOf(
        LockInRoutes.HOME,
        LockInRoutes.FOCUS,
        LockInRoutes.BLOCK,
        LockInRoutes.STATS,
        LockInRoutes.PROFILE
    )

    fun navigateTopLevel(dest: PrimaryDestination) {
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useRail = maxWidth >= 700.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail && isTopLevel) {
                AdaptiveSideNavigationRail(
                    currentRoute = currentRoute,
                    onNavigate = ::navigateTopLevel,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                )
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.statusBars,
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(bottom = if (!useRail && isTopLevel) 84.dp else 12.dp)
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = if (isTopLevel) innerPadding.calculateTopPadding() else 0.dp)
                ) {
                    val contentBottom = PaddingValues(
                        bottom = if (!useRail && isTopLevel) 94.dp else 20.dp
                    )

                    NavHost(
                        navController = navController,
                        startDestination = LockInRoutes.HOME,
                        enterTransition = {
                            if (reducedMotion) EnterTransition.None else fadeIn(tween(180))
                        },
                        exitTransition = {
                            if (reducedMotion) ExitTransition.None else fadeOut(tween(140))
                        }
                    ) {
                        composable(LockInRoutes.HOME) {
                            HomeScreen(
                                settings = settings,
                                timerState = timerState,
                                todayFocusSeconds = todayFocusSec,
                                todayCompletedSessions = todaySessions,
                                streakDays = streak,
                                weeklyFocusDays = weeklyDays,
                                usageSnapshot = usageSnapshot,
                                blockingEvaluation = blockingEval,
                                blockedAppsCount = blockedAppsCount,
                                bottomPadding = contentBottom,
                                onStartOrToggleFocus = {
                                    when (timerState.status) {
                                        TimerStatus.IDLE -> viewModel.startTimer()
                                        TimerStatus.RUNNING -> viewModel.pauseTimer()
                                        TimerStatus.PAUSED -> viewModel.resumeTimer()
                                    }
                                },
                                onOpenFocus = { navigateTopLevel(PrimaryDestination.FOCUS) },
                                onOpenBlock = { navigateTopLevel(PrimaryDestination.BLOCK) },
                                onOpenStats = { navigateTopLevel(PrimaryDestination.STATS) },
                                onOpenGoals = { navigateTopLevel(PrimaryDestination.PROFILE) },
                                onOpenSettings = { navController.navigate(LockInRoutes.SETTINGS) }
                            )
                        }

                        composable(LockInRoutes.FOCUS) {
                            FocusScreen(
                                settings = settings,
                                timerState = timerState,
                                recentSessions = recentSessions,
                                completedEvent = completedEvent,
                                blockedAppsCount = blockedAppsCount,
                                accessibilityEnabled = permissions.accessibilityEnabled || isAccessibilityLive,
                                bottomPadding = contentBottom,
                                onSelectMode = viewModel::selectTimerMode,
                                onStart = viewModel::startTimer,
                                onPause = viewModel::pauseTimer,
                                onResume = viewModel::resumeTimer,
                                onEnd = viewModel::endTimer,
                                onUpdateDetails = viewModel::setSessionDetails,
                                onUpdateDurations = viewModel::updateTimerDurations,
                                onSetCustomMinutes = viewModel::setCustomMinutes,
                                onToggleAutoBlock = viewModel::setAutoBlockDuringFocus,
                                onDismissCompleted = viewModel::dismissCompletedEvent,
                                onDeleteSession = viewModel::deleteSession,
                                onOpenBlocker = { navigateTopLevel(PrimaryDestination.BLOCK) }
                            )
                        }

                        composable(LockInRoutes.BLOCK) {
                            BlockScreen(
                                settings = settings,
                                permissions = permissions,
                                isAccessibilityLive = isAccessibilityLive,
                                evaluation = blockingEval,
                                installedApps = installedApps,
                                isLoadingApps = isLoadingApps,
                                blockedApps = blockedApps,
                                schedules = schedules,
                                websites = websites,
                                isVpnRunning = isVpnRunning,
                                vpnBlockedCount = vpnBlockedCount,
                                vpnLastError = vpnLastError,
                                bottomPadding = contentBottom,
                                onRefreshApps = { viewModel.loadInstalledApps(forceRefresh = true) },
                                onToggleAppBlocked = { app, entity -> viewModel.toggleAppBlocked(app, entity) },
                                onClearAllBlocked = viewModel::clearAllBlockedApps,
                                onToggleManualBlocking = viewModel::setManualBlocking,
                                onActivateStrictMode = viewModel::activateStrictMode,
                                onDeactivateStrictMode = viewModel::deactivateStrictMode,
                                onSaveSchedule = viewModel::saveSchedule,
                                onToggleSchedule = viewModel::setScheduleEnabled,
                                onDeleteSchedule = viewModel::deleteSchedule,
                                onAddWebsite = viewModel::addWebsite,
                                onToggleWebsite = viewModel::toggleWebsite,
                                onDeleteWebsite = viewModel::deleteWebsite,
                                onStartVpn = viewModel::startWebsiteVpnService,
                                onStopVpn = viewModel::stopWebsiteVpnService,
                                onVpnDenied = {
                                    viewModel.showMessage("VPN consent was canceled. Website Shield stays off.")
                                }
                            )
                        }

                        composable(LockInRoutes.STATS) {
                            StatsScreen(
                                settings = settings,
                                statsRange = statsRange,
                                customRangeDays = customRangeDays,
                                sessionsLast30Days = sessions30,
                                streakDays = streak,
                                usageSnapshot = usageSnapshot,
                                bottomPadding = contentBottom,
                                onSelectRange = viewModel::setStatsRange,
                                onRefreshUsage = viewModel::refreshUsageStats,
                                onOpenAppDetail = { pkg ->
                                    viewModel.loadSingleAppDetail(pkg)
                                    navController.navigate(LockInRoutes.appDetail(pkg))
                                }
                            )
                        }

                        composable(LockInRoutes.PROFILE) {
                            ProfileScreen(
                                settings = settings,
                                streakDays = streak,
                                totalFocusSeconds = totalFocusSec,
                                totalCompletedSessions = totalSessions,
                                todayFocusSeconds = todayFocusSec,
                                weeklyFocusMinutes = weeklyDays.sumOf { it.focusMinutes },
                                habits = habits,
                                habitCompletions = habitCompletions,
                                achievements = achievements,
                                bottomPadding = contentBottom,
                                onOpenSettings = { navController.navigate(LockInRoutes.SETTINGS) },
                                onUpdateGoals = { d, w ->
                                    viewModel.setDailyFocusGoal(d)
                                    viewModel.setWeeklyFocusGoal(w)
                                    viewModel.showMessage("Study goals updated")
                                },
                                onSaveHabit = viewModel::saveHabit,
                                onDeleteHabit = viewModel::deleteHabit,
                                onToggleHabit = viewModel::toggleHabitToday
                            )
                        }

                        composable(LockInRoutes.SETTINGS) {
                            SettingsScreen(
                                settings = settings,
                                permissions = permissions,
                                onBack = { navController.popBackStack() },
                                onSetDisplayName = viewModel::setUserDisplayName,
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetMasterMute = viewModel::setSoundMasterMuted,
                                onSetSoundStart = viewModel::setSoundSessionStart,
                                onSetSoundComplete = viewModel::setSoundSessionComplete,
                                onSetSoundBreak = viewModel::setSoundBreakStart,
                                onSetSoundTap = viewModel::setSoundButtonTap,
                                onPreviewSound = viewModel::playSoundPreview,
                                onSetHaptics = viewModel::setHapticsEnabled,
                                onUpdateDurations = viewModel::updateTimerDurations,
                                onSetBlockingScreenMode = viewModel::setBlockingScreenMode,
                                onSetAutoBlock = viewModel::setAutoBlockDuringFocus,
                                onSetNotifications = viewModel::setNotificationsEnabled,
                                onSetDailyReminder = viewModel::setDailyReminder,
                                onSetLauncherIcon = viewModel::setLauncherIcon,
                                onRefreshPermissions = viewModel::refreshPermissionsAndUsage,
                                onBuildExportJson = viewModel::buildExportJson,
                                onShowMessage = viewModel::showMessage,
                                onClearAllData = viewModel::clearAllLocalData
                            )
                        }

                        composable(
                            route = LockInRoutes.APP_DETAIL_PATTERN,
                            arguments = listOf(navArgument("pkg") { type = NavType.StringType })
                        ) { entry ->
                            val pkg = entry.arguments?.getString("pkg").orEmpty()
                            LaunchedEffect(pkg) {
                                if (pkg.isNotBlank() && appDetail?.packageName != pkg) {
                                    viewModel.loadSingleAppDetail(pkg)
                                }
                            }
                            AppUsageDetailScreen(
                                detail = appDetail,
                                isLoading = isLoadingDetail,
                                onBack = { navController.popBackStack() },
                                onToggleDistracting = { p, name, current ->
                                    viewModel.toggleAppDistracting(p, name, current)
                                    viewModel.loadSingleAppDetail(p)
                                }
                            )
                        }
                    }

                    // Floating Bottom Nav Bar for Compact/Medium screens
                    if (!useRail && isTopLevel) {
                        FloatingBottomNavigationBar(
                            currentRoute = currentRoute,
                            isTimerRunning = timerState.status == TimerStatus.RUNNING,
                            isShieldActive = blockingEval.isActive || isVpnRunning,
                            onNavigate = ::navigateTopLevel,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }
    }
}
