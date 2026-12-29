package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.navigation.ExpenseLensRoot
import com.example.ui.screens.OnboardingScreen
import com.example.ui.theme.ExpenseLensTheme
import com.example.ui.viewmodel.ExpenseViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: ExpenseViewModel = viewModel()
            val state by vm.uiState.collectAsStateWithLifecycle()

            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                vm.refreshSmsPermissionStatus()
            }

            ExpenseLensTheme(themeMode = state.preferences.themeMode) {
                when {
                    !state.initialized -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    !state.preferences.onboardingCompleted -> {
                        OnboardingScreen(
                            currentTheme = state.preferences.themeMode,
                            onThemeChange = vm::setThemeMode,
                            onComplete = vm::completeOnboarding
                        )
                    }
                    else -> {
                        ExpenseLensRoot(state = state, viewModel = vm)
                    }
                }
            }
        }
    }
}
