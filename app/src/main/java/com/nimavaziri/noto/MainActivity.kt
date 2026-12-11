package com.nimavaziri.noto

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.os.LocaleListCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nimavaziri.noto.online.FlavorOnlineGateway
import com.nimavaziri.noto.ui.NotoApp
import com.nimavaziri.noto.ui.NotoViewModel
import com.nimavaziri.noto.ui.theme.NotoTheme

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as NotoApplication
        var keepSplashVisible = true
        splashScreen.setKeepOnScreenCondition { keepSplashVisible }

        setContent {
            val vm: NotoViewModel = viewModel(
                factory = NotoViewModel.Factory(
                    app = app,
                    repository = app.repository,
                    preferencesRepository = app.preferencesRepository,
                    onlineGateway = FlavorOnlineGateway
                )
            )
            val appReady by vm.appReady.collectAsStateWithLifecycle()
            val prefs by vm.preferences.collectAsStateWithLifecycle()

            LaunchedEffect(appReady, prefs.isLoaded) {
                if (appReady && prefs.isLoaded) {
                    keepSplashVisible = false
                }
            }

            LaunchedEffect(prefs.languageTag) {
                val desired = LocaleListCompat.forLanguageTags(prefs.languageTag)
                if (AppCompatDelegate.getApplicationLocales() != desired) {
                    AppCompatDelegate.setApplicationLocales(desired)
                }
            }

            NotoTheme(
                themePreference = prefs.theme,
                isPersian = prefs.languageTag.startsWith("fa")
            ) {
                NotoApp(
                    viewModel = vm,
                    onlineGateway = FlavorOnlineGateway
                )
            }
        }
    }
}
