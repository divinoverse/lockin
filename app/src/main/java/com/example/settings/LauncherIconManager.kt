package com.example.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.example.domain.LauncherIconStyle

/**
 * Switches LOCKIn's own launcher icon using supported Android activity-alias entries.
 * Never touches or modifies icons of any other installed application.
 * Note: Some third-party Android launchers refresh cached home-screen icons after a few seconds
 * or require restarting the launcher.
 */
object LauncherIconManager {

    fun applyLauncherIcon(context: Context, selected: LauncherIconStyle): Boolean {
        return runCatching {
            val pm = context.packageManager
            LauncherIconStyle.entries.forEach { style ->
                val component = ComponentName(context.packageName, style.aliasClassName)
                val targetState = if (style == selected) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                }
                pm.setComponentEnabledSetting(
                    component,
                    targetState,
                    PackageManager.DONT_KILL_APP
                )
            }
            true
        }.getOrDefault(false)
    }
}
