package com.example.ui.blocker

import android.app.Activity
import android.net.VpnService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.database.BlockedAppEntity
import com.example.database.BlockedWebsiteEntity
import com.example.database.BlockingScheduleEntity
import com.example.domain.BlockingEvaluation
import com.example.domain.DateUtils
import com.example.domain.InstalledAppInfo
import com.example.domain.PermissionStatus
import com.example.domain.UserSettings
import com.example.permissions.PermissionHelper
import com.example.ui.components.AppIconView
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LockInCard
import com.example.ui.components.PermissionBannerCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalLockInColors
import com.example.ui.theme.tabular
import kotlin.math.roundToInt

private enum class BlockerTab(val label: String) {
    APPS("Apps"),
    STRICT("Strict"),
    SCHEDULES("Schedules"),
    WEBSITES("Websites")
}

@Composable
fun BlockScreen(
    settings: UserSettings,
    permissions: PermissionStatus,
    isAccessibilityLive: Boolean,
    evaluation: BlockingEvaluation,
    installedApps: List<InstalledAppInfo>,
    isLoadingApps: Boolean,
    blockedApps: List<BlockedAppEntity>,
    schedules: List<BlockingScheduleEntity>,
    websites: List<BlockedWebsiteEntity>,
    isVpnRunning: Boolean,
    vpnBlockedCount: Int,
    vpnLastError: String?,
    bottomPadding: PaddingValues,
    onRefreshApps: () -> Unit,
    onToggleAppBlocked: (InstalledAppInfo, BlockedAppEntity?) -> Unit,
    onClearAllBlocked: () -> Unit,
    onToggleManualBlocking: (Boolean) -> Unit,
    onActivateStrictMode: (Int) -> Unit,
    onDeactivateStrictMode: () -> Unit,
    onSaveSchedule: (BlockingScheduleEntity) -> Unit,
    onToggleSchedule: (Long, Boolean) -> Unit,
    onDeleteSchedule: (Long) -> Unit,
    onAddWebsite: (String, String) -> Boolean,
    onToggleWebsite: (String, Boolean) -> Unit,
    onDeleteWebsite: (String) -> Unit,
    onStartVpn: () -> Unit,
    onStopVpn: () -> Unit,
    onVpnDenied: () -> Unit
) {
    val ext = LocalLockInColors.current
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(BlockerTab.APPS) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf("All") }
    var showOnlySelected by remember { mutableStateOf(false) }

    var editingSchedule by remember { mutableStateOf<BlockingScheduleEntity?>(null) }
    var showScheduleDialog by remember { mutableStateOf(false) }

    var strictSelectedMinutes by remember { mutableIntStateOf(30) }
    var showStrictReview by remember { mutableStateOf(false) }
    var showStrictRecovery by remember { mutableStateOf(false) }

    var domainInput by remember { mutableStateOf("") }
    var domainListName by remember { mutableStateOf("Social") }
    var domainError by remember { mutableStateOf<String?>(null) }
    var showVpnConsent by remember { mutableStateOf(false) }

    val vpnPrepareLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            onStartVpn()
        } else {
            onVpnDenied()
        }
    }

    val blockedMap = remember(blockedApps) { blockedApps.associateBy { it.packageName } }
    val blockedCount = remember(blockedApps) { blockedApps.count { it.isBlocked } }
    val groups = remember(installedApps, blockedApps) {
        val set = linkedSetOf("All", "Social", "Video", "Games", "Browsers", "General")
        blockedApps.forEach { if (it.groupName.isNotBlank()) set.add(it.groupName) }
        set.toList()
    }

    val filteredApps = remember(installedApps, blockedMap, searchQuery, selectedGroup, showOnlySelected) {
        val q = searchQuery.trim().lowercase()
        installedApps.filter { app ->
            val entity = blockedMap[app.packageName]
            val isBlocked = entity?.isBlocked == true
            val group = entity?.groupName ?: app.categoryHint
            val matchesQuery = q.isEmpty() ||
                app.appName.lowercase().contains(q) ||
                app.packageName.lowercase().contains(q)
            val matchesGroup = selectedGroup == "All" || group.equals(selectedGroup, ignoreCase = true)
            val matchesSelected = !showOnlySelected || isBlocked
            matchesQuery && matchesGroup && matchesSelected
        }.sortedWith(
            compareByDescending<InstalledAppInfo> { blockedMap[it.packageName]?.isBlocked == true }
                .thenBy { it.appName.lowercase() }
        )
    }

    val accessibilityActive = permissions.accessibilityEnabled || isAccessibilityLive

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 12.dp,
                bottom = bottomPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "DISTRACTION SHIELD",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "App & Web Blocker",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = if (evaluation.isActive) ext.accentMuted else ext.card,
                        border = BorderStroke(
                            1.dp,
                            if (evaluation.isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                            else ext.divider
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = if (evaluation.isActive) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (evaluation.isActive) "Active" else "Standby",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (evaluation.isActive) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Segmented tabs
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ext.secondaryBackground,
                    border = BorderStroke(1.dp, ext.divider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        BlockerTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { activeTab = tab }
                                    .testTag("blocker_tab_${tab.name.lowercase()}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else ext.secondaryBackground
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // TAB 1: APPS
            if (activeTab == BlockerTab.APPS) {
                item {
                    PermissionBannerCard(
                        title = "Accessibility Service",
                        description = if (accessibilityActive) {
                            "LOCKIn is listening only for foreground app changes to display your blocking screen. No keystrokes, passwords, or messages are accessed."
                        } else {
                            "Required to detect when a blocked app opens. Open Android Settings → Installed apps → LOCKIn Distraction Blocker to enable manually."
                        },
                        isGranted = accessibilityActive,
                        icon = Icons.Rounded.AccessibilityNew,
                        actionLabel = "Enable in Settings",
                        onAction = { PermissionHelper.openAccessibilitySettings(context) },
                        testTag = "block_enable_accessibility_button"
                    )
                }

                // Quick manual shield toggle
                item {
                    LockInCard(contentPadding = PaddingValues(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Manual App Shield",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (evaluation.isStrictMode) {
                                        "Locked on by Strict Mode (${DateUtils.formatTimerClock(evaluation.remainingSec ?: 0L)})"
                                    } else {
                                        "$blockedCount selected · ${evaluation.reason}"
                                    },
                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.manualBlockingActive || evaluation.isStrictMode,
                                enabled = !evaluation.isStrictMode,
                                onCheckedChange = onToggleManualBlocking,
                                modifier = Modifier.testTag("manual_block_switch")
                            )
                        }
                    }
                }

                // Search & group filters
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search installed apps or package…") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                    }
                                } else {
                                    IconButton(onClick = onRefreshApps) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh apps")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("block_search_input")
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(groups) { group ->
                                val active = selectedGroup == group
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(100.dp))
                                        .clickable { selectedGroup = group },
                                    shape = RoundedCornerShape(100.dp),
                                    color = if (active) ext.accentMuted else ext.card,
                                    border = BorderStroke(
                                        1.dp,
                                        if (active) MaterialTheme.colorScheme.primary else ext.divider
                                    )
                                ) {
                                    Text(
                                        text = group,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (active) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${filteredApps.size} apps · $blockedCount blocked",
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(onClick = { showOnlySelected = !showOnlySelected }) {
                                    Text(if (showOnlySelected) "Show all" else "Selected only")
                                }
                                if (blockedCount > 0 && !evaluation.isStrictMode) {
                                    TextButton(onClick = onClearAllBlocked) { Text("Clear") }
                                }
                            }
                        }
                    }
                }

                if (isLoadingApps && installedApps.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                } else if (filteredApps.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Shield,
                            title = "No matching apps found",
                            subtitle = if (showOnlySelected) "You haven't selected any apps in this filter yet."
                            else "Try clearing your search or switching category groups."
                        )
                    }
                } else {
                    items(filteredApps, key = { it.packageName }) { app ->
                        val entity = blockedMap[app.packageName]
                        val isBlocked = entity?.isBlocked == true
                        val lockedByStrict = evaluation.isStrictMode && isBlocked

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(enabled = !lockedByStrict) {
                                    onToggleAppBlocked(app, entity)
                                }
                                .testTag("app_row_${app.packageName}"),
                            shape = RoundedCornerShape(16.dp),
                            color = if (isBlocked) ext.accentMuted.copy(alpha = 0.45f) else ext.card,
                            border = BorderStroke(
                                1.dp,
                                if (isBlocked) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                                else ext.divider
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AppIconView(bitmap = app.icon, appName = app.appName, size = 42.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.appName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${entity?.groupName ?: app.categoryHint} · ${app.packageName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Checkbox(
                                    checked = isBlocked,
                                    enabled = !lockedByStrict,
                                    onCheckedChange = { onToggleAppBlocked(app, entity) }
                                )
                            }
                        }
                    }
                }
            }

            // TAB 2: STRICT MODE
            if (activeTab == BlockerTab.STRICT) {
                item {
                    val isStrict = settings.isStrictModeActive()
                    LockInCard(
                        contentPadding = PaddingValues(22.dp),
                        borderColor = if (isStrict) MaterialTheme.colorScheme.primary else ext.divider
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (isStrict) ext.accentMuted else ext.elevated,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = if (isStrict) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = if (isStrict) "Strict Mode active" else "Strict Mode",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isStrict) "Distracting apps cannot be deselected lightly."
                                    else "Add intentional friction against impulsive unlocking.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(Modifier.height(20.dp))

                        if (isStrict) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = DateUtils.formatTimerClock(settings.strictModeRemainingSec()),
                                    style = MaterialTheme.typography.displayLarge.tabular(),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "REMAINING · $blockedCount APPS LOCKED",
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(20.dp))
                                OutlinedButton(
                                    onClick = { showStrictRecovery = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("strict_recovery_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                                ) {
                                    Text(
                                        "Recovery deactivation",
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        } else {
                            val presets = listOf(15, 30, 45, 60, 90)
                            Text(
                                text = "Choose duration",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                presets.forEach { min ->
                                    val selected = strictSelectedMinutes == min
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 46.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { strictSelectedMinutes = min }
                                            .testTag("strict_preset_$min"),
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primary else ext.elevated
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "${min}m",
                                                style = MaterialTheme.typography.labelLarge.tabular(),
                                                color = if (selected) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Custom duration", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    DateUtils.formatDurationMinutes(strictSelectedMinutes),
                                    style = MaterialTheme.typography.labelLarge.tabular(),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = strictSelectedMinutes.toFloat(),
                                onValueChange = {
                                    strictSelectedMinutes = ((it / 5f).roundToInt() * 5).coerceIn(5, 240)
                                },
                                valueRange = 5f..240f
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = { showStrictReview = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("strict_review_button"),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Text(
                                    "Review & activate (${DateUtils.formatDurationMinutes(strictSelectedMinutes)})",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                item {
                    LockInCard(containerColor = ext.secondaryBackground, contentPadding = PaddingValues(16.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.Outlined.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Honest design: Strict Mode adds confirmation friction and protects $blockedCount selected app(s), but never uses device-owner locks, hidden admin permissions, or uninstall prevention. Emergency calls and Android Settings always stay accessible.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // TAB 3: SCHEDULES
            if (activeTab == BlockerTab.SCHEDULES) {
                item {
                    SectionHeader(
                        title = "Blocking schedules",
                        actionText = "+ New",
                        onAction = {
                            editingSchedule = null
                            showScheduleDialog = true
                        }
                    )
                }

                if (schedules.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Schedule,
                            title = "No schedules yet",
                            subtitle = "Automatically guard distracting apps during class, deep-work mornings, or late-night wind-down windows.",
                            actionLabel = "Create schedule",
                            onAction = {
                                editingSchedule = null
                                showScheduleDialog = true
                            }
                        )
                    }
                } else {
                    items(schedules, key = { it.id }) { schedule ->
                        val isNowActive = evaluation.activeScheduleName == schedule.name && schedule.isEnabled
                        LockInCard(
                            borderColor = if (isNowActive) MaterialTheme.colorScheme.primary else ext.divider,
                            contentPadding = PaddingValues(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = schedule.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (isNowActive) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = ext.accentMuted
                                            ) {
                                                Text(
                                                    "ACTIVE",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${DateUtils.formatMinuteOfDay(schedule.startMinuteOfDay)} – ${DateUtils.formatMinuteOfDay(schedule.endMinuteOfDay)}" +
                                            if (schedule.endMinuteOfDay < schedule.startMinuteOfDay) " (overnight)" else "",
                                        style = MaterialTheme.typography.bodyMedium.tabular(),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${DateUtils.formatWeekdaysMask(schedule.weekdaysMask)} · Scope: ${schedule.groupFilter}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = schedule.isEnabled,
                                    onCheckedChange = { onToggleSchedule(schedule.id, it) }
                                )
                            }
                            HorizontalDivider(
                                color = ext.divider,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = {
                                    editingSchedule = schedule
                                    showScheduleDialog = true
                                }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Edit")
                                }
                                TextButton(onClick = { onDeleteSchedule(schedule.id) }) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Delete", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            // TAB 4: WEBSITE BLOCKER (Local DNS VpnService)
            if (activeTab == BlockerTab.WEBSITES) {
                item {
                    val enabledCount = websites.count { it.isEnabled }
                    LockInCard(
                        borderColor = if (isVpnRunning) MaterialTheme.colorScheme.primary else ext.divider,
                        contentPadding = PaddingValues(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isVpnRunning) ext.accentMuted else ext.elevated,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.VpnKey,
                                            contentDescription = null,
                                            tint = if (isVpnRunning) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = if (isVpnRunning) "Website Shield active" else "Website Shield off",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isVpnRunning) {
                                            "$enabledCount domains · $vpnBlockedCount blocked DNS queries this session"
                                        } else {
                                            "Local on-device DNS filter · No remote servers"
                                        },
                                        style = MaterialTheme.typography.bodySmall.tabular(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (!vpnLastError.isNullOrBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                color = ext.warningContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = vpnLastError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.warning,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        if (isVpnRunning) {
                            OutlinedButton(
                                onClick = onStopVpn,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("vpn_disconnect_button"),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, ext.divider)
                            ) {
                                Text("Disconnect local VPN")
                            }
                        } else {
                            Button(
                                onClick = { showVpnConsent = true },
                                enabled = enabledCount > 0,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("vpn_connect_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(
                                    if (enabledCount == 0) "Add a domain below first"
                                    else "Enable local DNS shield ($enabledCount)"
                                )
                            }
                        }
                    }
                }

                // Add domain form
                item {
                    LockInCard(contentPadding = PaddingValues(16.dp)) {
                        Text(
                            text = "Add website domain",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            OutlinedTextField(
                                value = domainInput,
                                onValueChange = {
                                    domainInput = it
                                    domainError = null
                                },
                                placeholder = { Text("e.g. reddit.com") },
                                isError = domainError != null,
                                supportingText = domainError?.let { msg -> { Text(msg) } },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("website_domain_input")
                            )
                            Button(
                                onClick = {
                                    val ok = onAddWebsite(domainInput, domainListName)
                                    if (ok) {
                                        domainInput = ""
                                        domainError = null
                                    } else {
                                        domainError = "Enter a valid domain like youtube.com"
                                    }
                                },
                                modifier = Modifier
                                    .height(56.dp)
                                    .testTag("website_add_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Add domain")
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        val lists = listOf("Social", "Video", "News", "Shopping", "Custom")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(lists) { listLabel ->
                                val active = domainListName == listLabel
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { domainListName = listLabel },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (active) ext.accentMuted else ext.elevated
                                ) {
                                    Text(
                                        text = listLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (websites.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Language,
                            title = "No blocked websites yet",
                            subtitle = "Add domains like instagram.com, x.com, or youtube.com to block them via local DNS when the shield is active."
                        )
                    }
                } else {
                    item {
                        LockInCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                            websites.forEachIndexed { idx, site ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = site.domain,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${site.listName} · includes subdomains",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Switch(
                                            checked = site.isEnabled,
                                            onCheckedChange = { onToggleWebsite(site.domain, it) }
                                        )
                                        IconButton(
                                            onClick = { onDeleteWebsite(site.domain) },
                                            modifier = Modifier.defaultMinSize(48.dp, 48.dp)
                                        ) {
                                            Icon(
                                                Icons.Outlined.DeleteOutline,
                                                contentDescription = "Remove ${site.domain}",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                if (idx < websites.lastIndex) {
                                    HorizontalDivider(
                                        color = ext.divider,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Honest technical disclosure
                item {
                    LockInCard(containerColor = ext.secondaryBackground, contentPadding = PaddingValues(16.dp)) {
                        Text(
                            text = "How local DNS filtering works & limitations",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "LOCKIn routes only virtual DNS requests (10.88.0.1) locally and replies NXDOMAIN for blocked domains without logging browsing history. Android allows one active VPN at a time. Private DNS (DoT), browser Secure DNS (DoH), or hardcoded-IP apps may bypass port-53 filtering.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showScheduleDialog) {
        ScheduleEditorDialog(
            initial = editingSchedule,
            availableGroups = groups,
            onDismiss = { showScheduleDialog = false },
            onSave = { sc ->
                onSaveSchedule(sc)
                showScheduleDialog = false
            }
        )
    }

    if (showStrictReview) {
        StrictModeReviewDialog(
            durationMinutes = strictSelectedMinutes,
            blockedAppsCount = blockedCount,
            accessibilityEnabled = accessibilityActive,
            onDismiss = { showStrictReview = false },
            onConfirm = {
                showStrictReview = false
                onActivateStrictMode(strictSelectedMinutes)
            }
        )
    }

    if (showStrictRecovery) {
        StrictModeRecoveryDialog(
            onDismiss = { showStrictRecovery = false },
            onConfirmUnlock = {
                showStrictRecovery = false
                onDeactivateStrictMode()
            }
        )
    }

    if (showVpnConsent) {
        VpnConsentDisclosureDialog(
            enabledDomainCount = websites.count { it.isEnabled },
            onDismiss = { showVpnConsent = false },
            onProceed = {
                showVpnConsent = false
                val prepareIntent = runCatching { VpnService.prepare(context) }.getOrNull()
                if (prepareIntent != null) {
                    vpnPrepareLauncher.launch(prepareIntent)
                } else {
                    onStartVpn()
                }
            }
        )
    }
}
