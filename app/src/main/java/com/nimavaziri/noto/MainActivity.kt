package com.nimavaziri.noto

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.os.LocaleListCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nimavaziri.noto.online.FlavorOnlineGateway
import com.nimavaziri.noto.ui.NotoApp
import com.nimavaziri.noto.ui.NotoViewModel
import com.nimavaziri.noto.ui.SplashScreen
import com.nimavaziri.noto.ui.theme.NotoTheme

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // صفحه‌ی شروع سیستمی فقط چند ثانیه کوتاه دیده شود
        val systemSplash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        var showSystemSplash = true
        systemSplash.setKeepOnScreenCondition { showSystemSplash }

        val app = application as NotoApplication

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

            // پس از آماده شدن، صفحه‌ی شروع سیستمی را ببند
            LaunchedEffect(appReady, prefs.isLoaded) {
                if (appReady && prefs.isLoaded) {
                    showSystemSplash = false
                }
            }

            LaunchedEffect(prefs.languageTag) {
                val desired = LocaleListCompat.forLanguageTags(prefs.languageTag)
                if (AppCompatDelegate.getApplicationLocales() != desired) {
                    AppCompatDelegate.setApplicationLocales(desired)
                }
            }

            // نمایش صفحه‌ی شروع سفارشی خودمان به مدت ۲ ثانیه
            var customSplashDone by remember { mutableStateOf(false) }

            NotoTheme(
                themePreference = prefs.theme,
                isPersian = prefs.languageTag.startsWith("fa")
            ) {
                if (!customSplashDone) {
                    SplashScreen(
                        durationMillis = 2000L,
                        onFinish = { customSplashDone = true }
                    )
                } else {
                    NotoApp(
                        viewModel = vm,
                        onlineGateway = FlavorOnlineGateway
                    )
                }
            }
        }
    }
}
