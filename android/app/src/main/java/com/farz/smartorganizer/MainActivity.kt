package com.farz.smartorganizer

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.farz.smartorganizer.ui.FarzApp
import com.farz.smartorganizer.ui.FarzViewModel
import com.farz.smartorganizer.ui.theme.FarzTheme
import com.farz.smartorganizer.util.LocaleHelper
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val viewModel: FarzViewModel = hiltViewModel()
            val settings = viewModel.settings.collectAsStateWithLifecycle().value
            val lang = LocaleHelper.normalizeLanguage(settings.language)
            val baseContext = LocalContext.current
            val baseConfig = LocalConfiguration.current

            LaunchedEffect(settings.darkMode) {
                enableEdgeToEdge(
                    statusBarStyle = if (settings.darkMode) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (settings.darkMode) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
            }

            LaunchedEffect(lang) {
                LocaleHelper.saveLanguage(baseContext, lang)
            }

            val localizedConfig = remember(baseConfig, lang) {
                LocaleHelper.createLocalizedConfig(baseConfig, lang)
            }
            val localizedContext = remember(baseContext, lang) {
                LocaleHelper.wrapContext(baseContext, lang)
            }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedConfig
            ) {
                FarzTheme(
                    darkTheme = settings.darkMode,
                    isRtl = lang == LocaleHelper.LANG_AR
                ) {
                    FarzApp(viewModel = viewModel)
                }
            }
        }
    }
}
