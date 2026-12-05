package com.example.blocker

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MainActivity
import com.example.R
import com.example.app.LockInApplication
import com.example.domain.DateUtils
import com.example.domain.ThemeMode
import com.example.ui.theme.LocalLockInColors
import com.example.ui.theme.LockInTheme
import com.example.ui.theme.tabular
import kotlinx.coroutines.delay

/**
 * MODE 1 — Full-Screen Focus Protection blocking experience.
 */
open class BlockOverlayActivity : ComponentActivity() {

    protected open val isMinimalMode: Boolean = false

    companion object {
        const val EXTRA_BLOCKED_APP_NAME = "extra_blocked_app_name"
        const val EXTRA_BLOCKED_PACKAGE = "extra_blocked_package"
        const val EXTRA_REASON = "extra_reason"
        const val EXTRA_REMAINING_SEC = "extra_remaining_sec"
        const val EXTRA_GOAL_MIN = "extra_goal_min"
        const val EXTRA_IS_PREVIEW = "extra_is_preview"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val blockedAppName = intent.getStringExtra(EXTRA_BLOCKED_APP_NAME) ?: "Distracting App"
        val reason = intent.getStringExtra(EXTRA_REASON) ?: "Focus Protection"
        val initialRemaining = intent.getLongExtra(EXTRA_REMAINING_SEC, -1L)
        val goalMin = intent.getIntExtra(EXTRA_GOAL_MIN, 120)
        val isPreview = intent.getBooleanExtra(EXTRA_IS_PREVIEW, false)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (isPreview) {
                    finish()
                } else {
                    goHome()
                }
            }
        })

        val container = (application as? LockInApplication)?.container

        setContent {
            val settings by container?.preferencesManager?.settingsFlow
                ?.collectAsStateWithLifecycle(initialValue = com.example.domain.UserSettings())
                ?: remember { androidx.compose.runtime.mutableStateOf(com.example.domain.UserSettings()) }

            LockInTheme(
                themeMode = if (isMinimalMode) settings.themeMode else ThemeMode.DARK
            ) {
                var remainingSec by remember(initialRemaining) { mutableLongStateOf(initialRemaining) }
                LaunchedEffect(initialRemaining) {
                    if (initialRemaining > 0L) {
                        while (remainingSec > 0L) {
                            delay(1000L)
                            remainingSec--
                        }
                    }
                }

                if (isMinimalMode) {
                    MinimalBlockCardScreen(
                        appName = blockedAppName,
                        reason = reason,
                        remainingSec = remainingSec,
                        isPreview = isPreview,
                        onReturnToLockIn = { if (isPreview) finish() else returnToLockIn() },
                        onGoHome = { if (isPreview) finish() else goHome() }
                    )
                } else {
                    FullScreenBlockScreen(
                        appName = blockedAppName,
                        reason = reason,
                        remainingSec = remainingSec,
                        dailyGoalMinutes = goalMin,
                        isPreview = isPreview,
                        onReturnToLockIn = { if (isPreview) finish() else returnToLockIn() },
                        onGoHome = { if (isPreview) finish() else goHome() }
                    )
                }
            }
        }
    }

    private fun returnToLockIn() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(intent)
        finish()
    }

    private fun goHome() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(homeIntent)
        finish()
    }
}

/**
 * MODE 2 — Minimal translucent blocking reminder experience.
 */
class MinimalBlockOverlayActivity : BlockOverlayActivity() {
    override val isMinimalMode: Boolean = true
}

@Composable
private fun FullScreenBlockScreen(
    appName: String,
    reason: String,
    remainingSec: Long,
    dailyGoalMinutes: Int,
    isPreview: Boolean,
    onReturnToLockIn: () -> Unit,
    onGoHome: () -> Unit
) {
    val ext = LocalLockInColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 460.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Brand Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = ext.accentMuted,
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Text(
                    text = if (isPreview) "LOCKIn · PREVIEW" else "LOCKIn",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
            }

            // Centerpiece
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_focus_shield_1796478285086),
                    contentDescription = "LOCKIn focus shield",
                    modifier = Modifier
                        .size(148.dp)
                        .clip(RoundedCornerShape(32.dp)),
                    contentScale = ContentScale.Crop
                )

                Text(
                    text = stringResource(R.string.block_stay_focused),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )

                Surface(
                    color = ext.card,
                    shape = RoundedCornerShape(100.dp),
                    border = BorderStroke(1.dp, ext.divider)
                ) {
                    Text(
                        text = "$appName is paused · $reason",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }

                if (remainingSec >= 0L) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Text(
                            text = DateUtils.formatTimerClock(remainingSec),
                            style = MaterialTheme.typography.displayLarge.tabular(),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "REMAINING IN PROTECTION WINDOW",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    color = ext.secondaryBackground,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, ext.divider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Daily focus goal",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = DateUtils.formatDurationMinutes(dailyGoalMinutes),
                            style = MaterialTheme.typography.titleMedium.tabular(),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            // Bottom Actions
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onReturnToLockIn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("block_return_focus_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isPreview) "Close preview" else "Return to study",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                if (!isPreview) {
                    OutlinedButton(
                        onClick = onGoHome,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("block_go_home_button"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, ext.divider)
                    ) {
                        Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Go to Home screen")
                    }
                }

                Text(
                    text = stringResource(R.string.block_disclaimer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun MinimalBlockCardScreen(
    appName: String,
    reason: String,
    remainingSec: Long,
    isPreview: Boolean,
    onReturnToLockIn: () -> Unit,
    onGoHome: () -> Unit
) {
    val ext = LocalLockInColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 400.dp),
            shape = RoundedCornerShape(28.dp),
            color = ext.card,
            border = BorderStroke(1.dp, ext.divider),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = ext.accentMuted,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Blocked",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Text(
                    text = appName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = stringResource(R.string.block_minimal_reminder) + " ($reason)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if (remainingSec >= 0L) {
                    Surface(
                        color = ext.elevated,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "${DateUtils.formatTimerClock(remainingSec)} remaining",
                            style = MaterialTheme.typography.titleMedium.tabular(),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }

                Spacer(Modifier.height(2.dp))

                Button(
                    onClick = onReturnToLockIn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("minimal_block_return_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(if (isPreview) "Close preview" else stringResource(R.string.action_return_to_focus))
                }

                if (!isPreview) {
                    OutlinedButton(
                        onClick = onGoHome,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ext.divider)
                    ) {
                        Text("Home screen")
                    }
                }
            }
        }
    }
}
