package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ChatDatabase
import com.example.data.local.SettingsStore
import com.example.data.model.ThemeMode
import com.example.data.repository.ChatRepository
import com.example.firebase.configureAppCheck
import com.example.ui.ChatScreen
import com.example.ui.ChatViewModel
import com.example.ui.theme.CandidTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModel, or Firebase operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        val database = ChatDatabase.getInstance(applicationContext)
        val repository = ChatRepository(database.chatDao())
        val settingsStore = SettingsStore(applicationContext)
        val viewModel = ViewModelProvider(
            this,
            ChatViewModel.Factory(repository, settingsStore),
        )[ChatViewModel::class.java]

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val darkTheme = when (settings.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            CandidTheme(darkTheme = darkTheme) {
                ChatScreen(viewModel = viewModel)
            }
        }
    }
}
