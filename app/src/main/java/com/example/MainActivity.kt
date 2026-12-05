package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.app.LockInApplication
import com.example.navigation.LockInRoot
import com.example.ui.LockInViewModel
import com.example.ui.theme.LockInTheme

class MainActivity : ComponentActivity() {

    private val viewModel: LockInViewModel by viewModels {
        val app = application as LockInApplication
        LockInViewModel.Factory(applicationContext, app.container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            LockInTheme(themeMode = settings.themeMode) {
                LockInRoot(viewModel = viewModel)
            }
        }
    }
}
