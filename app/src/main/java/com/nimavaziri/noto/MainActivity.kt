package com.nimavaziri.noto

import android.os.Bundle
import android.os.SystemClock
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
import kotlinx.coroutines.delay

class MainActivity : AppCompatActivity() {

    companion object {
        // حداقل مدت نمایش صفحه‌ی شروع (میلی‌ثانیه)
        private const val MIN_SPLASH_DURATION_MS = 2000L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val startedAt = SystemClock.elapsedRealtime()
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
                    // اگر اپ زودتر آماده شد، تا رسیدن به ۲ ثانیه صبر کن
                    val elapsed = SystemClock.elapsedRealtime() - startedAt
                    val remaining = MIN_SPLASH_DURATION_MS - elapsed
                    if (remaining > 0) {
                        delay(remaining)
                    }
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
