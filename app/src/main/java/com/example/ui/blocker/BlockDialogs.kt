package com.example.ui.blocker

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.database.BlockingScheduleEntity
import com.example.domain.DateUtils
import com.example.ui.theme.LocalLockInColors
import com.example.ui.theme.tabular
import kotlin.math.roundToInt

@Composable
fun ScheduleEditorDialog(
    initial: BlockingScheduleEntity?,
    availableGroups: List<String>,
    onDismiss: () -> Unit,
    onSave: (BlockingScheduleEntity) -> Unit
) {
    val ext = LocalLockInColors.current
    var name by remember { mutableStateOf(initial?.name ?: "Study Block") }
    var startMin by remember { mutableIntStateOf(initial?.startMinuteOfDay ?: (9 * 60)) }
    var endMin by remember { mutableIntStateOf(initial?.endMinuteOfDay ?: (12 * 60)) }
    var mask by remember { mutableIntStateOf(initial?.weekdaysMask ?: 0b0011111) } // Mon-Fri
    var blockApps by remember { mutableStateOf(initial?.blockApps ?: true) }
    var blockWebsites by remember { mutableStateOf(initial?.blockWebsites ?: false) }
    var groupFilter by remember { mutableStateOf(initial?.groupFilter ?: "All") }

    val dayLabels = listOf("M", "T", "W", "T", "F", "S", "S")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New blocking schedule" else "Edit schedule") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Schedule name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("schedule_name_input")
                )

                // Start time slider (15-min increments)
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Start time", style = MaterialTheme.typography.labelMedium)
                        Text(
                            DateUtils.formatMinuteOfDay(startMin),
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = startMin.toFloat(),
                        onValueChange = { startMin = ((it / 15f).roundToInt() * 15).coerceIn(0, 1425) },
                        valueRange = 0f..1425f
                    )
                }

                // End time slider (15-min increments)
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("End time", style = MaterialTheme.typography.labelMedium)
                        Text(
                            DateUtils.formatMinuteOfDay(endMin) +
                                if (endMin < startMin) " (+1 day)" else "",
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = endMin.toFloat(),
                        onValueChange = { endMin = ((it / 15f).roundToInt() * 15).coerceIn(0, 1425) },
                        valueRange = 0f..1425f
                    )
                }

                // Weekdays selector
                Text("Weekdays", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    dayLabels.forEachIndexed { idx, letter ->
                        val bit = 1 shl idx
                        val selected = (mask and bit) != 0
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { mask = if (selected) mask and bit.inv() else mask or bit },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else ext.elevated
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = letter,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Group filter
                Text("App group scope", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableGroups.take(4).forEach { g ->
                        val active = groupFilter == g
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { groupFilter = g },
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) ext.accentMuted else ext.elevated,
                            border = BorderStroke(
                                1.dp,
                                if (active) MaterialTheme.colorScheme.primary else ext.divider
                            )
                        ) {
                            Text(
                                text = g,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Block selected apps", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = blockApps, onCheckedChange = { blockApps = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Include website shield flag", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = blockWebsites, onCheckedChange = { blockWebsites = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        BlockingScheduleEntity(
                            id = initial?.id ?: 0L,
                            name = name.trim().ifEmpty { "Focus Schedule" },
                            startMinuteOfDay = startMin,
                            endMinuteOfDay = endMin,
                            weekdaysMask = mask,
                            isEnabled = initial?.isEnabled ?: true,
                            blockApps = blockApps,
                            blockWebsites = blockWebsites,
                            groupFilter = groupFilter
                        )
                    )
                },
                enabled = mask != 0 && (blockApps || blockWebsites),
                modifier = Modifier.testTag("save_schedule_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun StrictModeReviewDialog(
    durationMinutes: Int,
    blockedAppsCount: Int,
    accessibilityEnabled: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Activate Strict Mode?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "You are about to activate Strict Mode for ${DateUtils.formatDurationMinutes(durationMinutes)} across $blockedAppsCount selected app(s).",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (!accessibilityEnabled) {
                    Text(
                        text = "Note: Accessibility Service is currently off, so app-opening protection will only intercept apps once enabled in Android Settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalLockInColors.current.warning
                    )
                }
                Text(
                    text = "What to expect:\n• Turning Strict Mode off early requires an intentional confirmation phrase.\n• Emergency calls, dialer, and Android Settings are always accessible.\n• LOCKIn does not use device-admin or unbreakable locks — you always keep full device ownership.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_strict_activate_button")
            ) {
                Text("Activate")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun StrictModeRecoveryDialog(
    onDismiss: () -> Unit,
    onConfirmUnlock: () -> Unit
) {
    var phrase by remember { mutableStateOf("") }
    var ackChecked by remember { mutableStateOf(false) }
    val requiredPhrase = "END STRICT"
    val valid = ackChecked && phrase.trim().equals(requiredPhrase, ignoreCase = true)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("End Strict Mode early?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "To prevent accidental deactivation, confirm that you want to end your focus commitment early.",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = phrase,
                    onValueChange = { phrase = it },
                    label = { Text("Type \"$requiredPhrase\"") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("strict_recovery_input")
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { ackChecked = !ackChecked }
                ) {
                    Checkbox(checked = ackChecked, onCheckedChange = { ackChecked = it })
                    Text(
                        "I intentionally choose to stop Strict Mode.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmUnlock,
                enabled = valid,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("confirm_strict_unlock_button")
            ) {
                Text("End Strict Mode")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Stay focused") }
        }
    )
}

@Composable
fun VpnConsentDisclosureDialog(
    enabledDomainCount: Int,
    onDismiss: () -> Unit,
    onProceed: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Local DNS Website Shield") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "LOCKIn uses Android's built-in VpnService solely to filter DNS domain lookups locally on your phone for your $enabledDomainCount enabled domain(s).",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Privacy guarantees:\n• Zero remote VPN servers — web traffic is never tunneled.\n• Does not inspect private page content.\n• Does not log, store, or upload browsing history.\n• Disconnect anytime from LOCKIn or the status notification.\n\nHonest Android limitations:\n• Only one VPN can run at a time on Android.\n• Android Private DNS (DoT) or browser DNS-over-HTTPS (DoH) bypasses port-53 local filtering.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onProceed,
                modifier = Modifier.testTag("vpn_consent_proceed_button")
            ) {
                Text("Continue to VPN consent")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
