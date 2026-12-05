package com.example.ui.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.blocker.BlockOverlayActivity
import com.example.blocker.MinimalBlockOverlayActivity
import com.example.domain.BlockingScreenMode
import com.example.domain.DateUtils
import com.example.domain.LauncherIconStyle
import com.example.domain.PermissionStatus
import com.example.domain.ThemeMode
import com.example.domain.UserSettings
import com.example.permissions.PermissionHelper
import com.example.ui.components.LockInCard
import com.example.ui.focus.CustomizeDurationsDialog
import com.example.ui.theme.LocalLockInColors
import com.example.ui.theme.tabular
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: UserSettings,
    permissions: PermissionStatus,
    onBack: () -> Unit,
    onSetDisplayName: (String) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetMasterMute: (Boolean) -> Unit,
    onSetSoundStart: (Boolean) -> Unit,
    onSetSoundComplete: (Boolean) -> Unit,
    onSetSoundBreak: (Boolean) -> Unit,
    onSetSoundTap: (Boolean) -> Unit,
    onPreviewSound: () -> Unit,
    onSetHaptics: (Boolean) -> Unit,
    onUpdateDurations: (Int, Int, Int, Int, Int) -> Unit,
    onSetBlockingScreenMode: (BlockingScreenMode) -> Unit,
    onSetAutoBlock: (Boolean) -> Unit,
    onSetNotifications: (Boolean) -> Unit,
    onSetDailyReminder: (Boolean, Int?) -> Unit,
    onSetLauncherIcon: (LauncherIconStyle) -> Unit,
    onRefreshPermissions: () -> Unit,
    onBuildExportJson: suspend () -> String,
    onShowMessage: (String) -> Unit,
    onClearAllData: () -> Unit
) {
    val ext = LocalLockInColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showDurationsDialog by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showNameDialog by remember { mutableStateOf(false) }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { onRefreshPermissions() }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val json = onBuildExportJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                    true
                }.getOrDefault(false)
            }
            onShowMessage(if (ok) "Local data exported as JSON" else "Could not write export file")
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.defaultMinSize(48.dp, 48.dp).testTag("settings_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // APPEARANCE
                item {
                    SettingsSectionLabel("APPEARANCE")
                    Spacer(Modifier.height(8.dp))
                    LockInCard(contentPadding = PaddingValues(16.dp)) {
                        Text("Theme", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                val selected = settings.themeMode == mode
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSetThemeMode(mode) }
                                        .testTag("theme_mode_${mode.name.lowercase()}"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary else ext.elevated
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = mode.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = ext.divider, modifier = Modifier.padding(vertical = 14.dp))

                        SettingsNavRow(
                            title = "Greeting name",
                            subtitle = settings.userDisplayName.ifBlank { "Optional local name" },
                            onClick = { showNameDialog = true }
                        )
                    }
                }

                // LAUNCHER ICON (Activity Aliases)
                item {
                    SettingsSectionLabel("LOCKIn LAUNCHER ICON")
                    Spacer(Modifier.height(8.dp))
                    LockInCard(contentPadding = PaddingValues(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LauncherIconStyle.entries.forEach { style ->
                                val selected = settings.launcherIconStyle == style
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSetLauncherIcon(style) }
                                        .testTag("launcher_icon_${style.name.lowercase()}"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) ext.accentMuted else ext.elevated,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else ext.divider
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                style.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = if (selected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                style.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (selected) {
                                            Icon(
                                                Icons.Rounded.Check,
                                                contentDescription = "Selected",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                text = "Uses standard Android activity aliases for LOCKIn's own icon only. Never modifies icons of other apps. Some home-screen launchers take a few seconds to refresh.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // SOUND & HAPTICS
                item {
                    SettingsSectionLabel("SOUND & HAPTICS")
                    Spacer(Modifier.height(8.dp))
                    LockInCard(contentPadding = PaddingValues(16.dp)) {
                        SettingsSwitchRow(
                            title = "Master mute",
                            subtitle = "Silence all LOCKIn sound chimes",
                            checked = settings.soundMasterMuted,
                            onCheckedChange = onSetMasterMute,
                            testTag = "settings_master_mute"
                        )
                        HorizontalDivider(color = ext.divider, modifier = Modifier.padding(vertical = 8.dp))
                        SettingsSwitchRow(
                            title = "Session started chime",
                            checked = settings.soundSessionStart,
                            enabled = !settings.soundMasterMuted,
                            onCheckedChange = onSetSoundStart
                        )
                        SettingsSwitchRow(
                            title = "Session completed chime",
                            checked = settings.soundSessionComplete,
                            enabled = !settings.soundMasterMuted,
                            onCheckedChange = onSetSoundComplete
                        )
                        SettingsSwitchRow(
                            title = "Break started chime",
                            checked = settings.soundBreakStart,
                            enabled = !settings.soundMasterMuted,
                            onCheckedChange = onSetSoundBreak
                        )
                        SettingsSwitchRow(
                            title = "Subtle button feedback",
                            checked = settings.soundButtonTap,
                            enabled = !settings.soundMasterMuted,
                            onCheckedChange = onSetSoundTap
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = onPreviewSound,
                            enabled = !settings.soundMasterMuted,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ext.divider),
                            modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Preview chime")
                        }
                        HorizontalDivider(color = ext.divider, modifier = Modifier.padding(vertical = 10.dp))
                        SettingsSwitchRow(
                            title = "Haptic feedback",
                            subtitle = "Gentle vibration on timer and shield actions",
                            checked = settings.hapticsEnabled,
                            onCheckedChange = onSetHaptics,
                            testTag = "settings_haptics_switch"
                        )
                    }
                }

                // TIMER & BLOCKING
                item {
                    SettingsSectionLabel("TIMER & BLOCKING")
                    Spacer(Modifier.height(8.dp))
                    LockInCard(contentPadding = PaddingValues(16.dp)) {
                        SettingsNavRow(
                            title = "Timer durations",
                            subtitle = "Pomodoro ${settings.pomodoroFocusMinutes}m · Short ${settings.shortBreakMinutes}m · Long ${settings.longBreakMinutes}m · Custom ${settings.customCountdownMinutes}m",
                            onClick = { showDurationsDialog = true }
                        )
                        HorizontalDivider(color = ext.divider, modifier = Modifier.padding(vertical = 10.dp))
                        SettingsSwitchRow(
                            title = "Auto-block during focus",
                            subtitle = "Automatically protect selected apps when a focus timer runs",
                            checked = settings.autoBlockDuringFocus,
                            onCheckedChange = onSetAutoBlock
                        )
                        HorizontalDivider(color = ext.divider, modifier = Modifier.padding(vertical = 10.dp))
                        Text("Blocking screen style", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        BlockingScreenMode.entries.forEach { mode ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSetBlockingScreenMode(mode) }
                                    .padding(vertical = 6.dp)
                                    .testTag("block_style_${mode.name.lowercase()}"),
                                verticalAlignment = Alignment.Top
                            ) {
                                RadioButton(
                                    selected = settings.blockingScreenMode == mode,
                                    onClick = { onSetBlockingScreenMode(mode) }
                                )
                                Column(modifier = Modifier.weight(1f).padding(top = 6.dp)) {
                                    Text(mode.label, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        mode.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = {
                                val target = if (settings.blockingScreenMode == BlockingScreenMode.FULL_SCREEN) {
                                    BlockOverlayActivity::class.java
                                } else MinimalBlockOverlayActivity::class.java
                                val intent = Intent(context, target).apply {
                                    putExtra(BlockOverlayActivity.EXTRA_BLOCKED_APP_NAME, "Example App")
                                    putExtra(BlockOverlayActivity.EXTRA_REASON, "Focus · Deep Work")
                                    putExtra(BlockOverlayActivity.EXTRA_REMAINING_SEC, 24L * 60L + 15L)
                                    putExtra(BlockOverlayActivity.EXTRA_GOAL_MIN, settings.dailyFocusGoalMinutes)
                                    putExtra(BlockOverlayActivity.EXTRA_IS_PREVIEW, true)
                                }
                                context.startActivity(intent)
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ext.divider),
                            modifier = Modifier.defaultMinSize(minHeight = 46.dp).testTag("preview_block_screen_button")
                        ) {
                            Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Preview selected blocking screen")
                        }
                    }
                }

                // NOTIFICATIONS & REMINDERS
                item {
                    SettingsSectionLabel("NOTIFICATIONS")
                    Spacer(Modifier.height(8.dp))
                    LockInCard(contentPadding = PaddingValues(16.dp)) {
                        SettingsSwitchRow(
                            title = "Session & schedule alerts",
                            subtitle = "Notify on session start, completion, breaks, and schedules",
                            checked = settings.notificationsEnabled,
                            onCheckedChange = onSetNotifications
                        )
                        HorizontalDivider(color = ext.divider, modifier = Modifier.padding(vertical = 8.dp))
                        SettingsSwitchRow(
                            title = "Daily focus reminder",
                            subtitle = if (settings.dailyReminderEnabled) {
                                "Scheduled daily around ${DateUtils.formatMinuteOfDay(settings.dailyReminderMinuteOfDay)}"
                            } else "Off",
                            checked = settings.dailyReminderEnabled,
                            onCheckedChange = { onSetDailyReminder(it, null) }
                        )
                        if (settings.dailyReminderEnabled) {
                            Slider(
                                value = settings.dailyReminderMinuteOfDay.toFloat(),
                                onValueChange = { raw ->
                                    val snapped = ((raw / 15f).roundToInt() * 15).coerceIn(0, 1425)
                                    onSetDailyReminder(true, snapped)
                                },
                                valueRange = 0f..1425f
                            )
                        }
                    }
                }

                // PERMISSIONS
                item {
                    SettingsSectionLabel("PERMISSIONS & SYSTEM")
                    Spacer(Modifier.height(8.dp))
                    LockInCard(contentPadding = PaddingValues(16.dp)) {
                        PermissionLinkRow(
                            title = "Accessibility Service",
                            granted = permissions.accessibilityEnabled,
                            onClick = { PermissionHelper.openAccessibilitySettings(context) }
                        )
                        HorizontalDivider(color = ext.divider, modifier = Modifier.padding(vertical = 8.dp))
                        PermissionLinkRow(
                            title = "Usage Access",
                            granted = permissions.usageAccessGranted,
                            onClick = { PermissionHelper.openUsageAccessSettings(context) }
                        )
                        HorizontalDivider(color = ext.divider, modifier = Modifier.padding(vertical = 8.dp))
                        PermissionLinkRow(
                            title = "Notifications",
                            granted = permissions.notificationsGranted,
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissions.notificationsGranted) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    PermissionHelper.openAppNotificationSettings(context)
                                }
                            }
                        )
                        HorizontalDivider(color = ext.divider, modifier = Modifier.padding(vertical = 8.dp))
                        PermissionLinkRow(
                            title = "Unrestricted battery",
                            granted = permissions.ignoringBatteryOptimizations,
                            grantedLabel = "Unrestricted",
                            deniedLabel = "Optimized",
                            onClick = { PermissionHelper.openBatteryOptimizationSettings(context) }
                        )
                        HorizontalDivider(color = ext.divider, modifier = Modifier.padding(vertical = 8.dp))
                        SettingsNavRow(
                            title = "Android VPN settings",
                            subtitle = "Manage system VPN slot and Private DNS",
                            onClick = { PermissionHelper.openVpnSettings(context) }
                        )
                    }
                }

                // PRIVACY & DATA
                item {
                    SettingsSectionLabel("PRIVACY & DATA")
                    Spacer(Modifier.height(8.dp))
                    LockInCard(contentPadding = PaddingValues(16.dp)) {
                        SettingsActionRow(
                            title = "Export local data (JSON)",
                            subtitle = "Save sessions, blocked lists, schedules, and habits via Android file picker",
                            icon = Icons.Outlined.Download,
                            onClick = {
                                val fileName = "lockin_backup_${DateUtils.dateKeyFor()}.json"
                                exportLauncher.launch(fileName)
                            },
                            testTag = "settings_export_button"
                        )
                        HorizontalDivider(color = ext.divider, modifier = Modifier.padding(vertical = 10.dp))
                        SettingsActionRow(
                            title = "Privacy commitments",
                            subtitle = "Zero accounts, zero ads, zero remote tracking",
                            icon = Icons.Outlined.PrivacyTip,
                            onClick = { showPrivacyDialog = true }
                        )
                        HorizontalDivider(color = ext.divider, modifier = Modifier.padding(vertical = 10.dp))
                        SettingsActionRow(
                            title = "Clear all local data",
                            subtitle = "Permanently delete local sessions, schedules, lists, and habits",
                            icon = Icons.Outlined.DeleteForever,
                            destructive = true,
                            onClick = { showClearDialog = true },
                            testTag = "settings_clear_data_button"
                        )
                    }
                }

                // ABOUT
                item {
                    LockInCard(
                        contentPadding = PaddingValues(16.dp),
                        onClick = { showAboutDialog = true }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = ext.accentMuted,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("About LOCKIn", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Version 1.0 · Take control. Stay focused.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDurationsDialog) {
        CustomizeDurationsDialog(
            settings = settings,
            onDismiss = { showDurationsDialog = false },
            onSave = { p, sb, lb, cy, cu ->
                onUpdateDurations(p, sb, lb, cy, cu)
                showDurationsDialog = false
            }
        )
    }

    if (showNameDialog) {
        var name by remember { mutableStateOf(settings.userDisplayName) }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            title = { Text("Greeting name") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("First name or nickname") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onSetDisplayName(name)
                    showNameDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy & Security") },
            text = {
                Text(
                    stringResource(R.string.privacy_summary) +
                        "\n\n• AccessibilityService monitors ONLY foreground window package changes (canRetrieveWindowContent = false). It never reads keystrokes, messages, or passwords.\n• Local DNS Website Shield never tunnels HTTP/HTTPS traffic or logs browsing history.\n• Usage statistics come strictly from Android's on-device UsageStatsManager.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(onClick = { showPrivacyDialog = false }) { Text("Got it") }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("LOCKIn") },
            text = {
                Text(
                    "Take control. Stay focused.\n\nLOCKIn is a 100% free, native Android productivity and digital-wellbeing application with no subscriptions, no ads, no locked features, and no mandatory registration.\n\nBuilt with Kotlin, Jetpack Compose, Material 3, Room, DataStore, AccessibilityService, UsageStatsManager, and local VpnService.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(onClick = { showAboutDialog = false }) { Text("Close") }
            }
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear all local data?") },
            text = {
                Text("This permanently deletes all focus sessions, blocked app selections, schedules, websites, habits, usage summaries, and achievement progress on this device. Consider exporting a JSON backup first.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearDialog = false
                        onClearAllData()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_clear_data_button")
                ) {
                    Text("Delete everything")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    testTag: String? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
        )
    }
}

@Composable
private fun SettingsNavRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PermissionLinkRow(
    title: String,
    granted: Boolean,
    grantedLabel: String = "Enabled",
    deniedLabel: String = "Off",
    onClick: () -> Unit
) {
    val ext = LocalLockInColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Surface(
            shape = RoundedCornerShape(100.dp),
            color = if (granted) ext.accentMuted else ext.elevated
        ) {
            Text(
                text = if (granted) grantedLabel else deniedLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (granted) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        Spacer(Modifier.width(4.dp))
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = "Open $title settings",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    destructive: Boolean = false,
    testTag: String? = null,
    onClick: () -> Unit
) {
    val tint = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = tint)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
