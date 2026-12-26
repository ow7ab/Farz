package com.farz.smartorganizer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.farz.smartorganizer.ui.FarzApp
import com.farz.smartorganizer.ui.FarzViewModel
import com.farz.smartorganizer.ui.theme.FarzTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val viewModel: FarzViewModel = hiltViewModel()
            val settings = viewModel.settings.collectAsStateWithLifecycle().value
            FarzTheme(
                darkTheme = settings.darkMode,
                isRtl = settings.language == "ar"
            ) {
                FarzApp(viewModel = viewModel)
            }
        }
    }
}
