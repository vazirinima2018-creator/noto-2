package com.nimavaziri.noto.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nimavaziri.noto.R
import kotlinx.coroutines.delay

/**
 * صفحه‌ی شروع: لوگو + شعار، به مدت [durationMillis] میلی‌ثانیه نمایش داده می‌شود.
 * پس از آن روی [onFinish] صدا زده می‌شود.
 */
@Composable
fun SplashScreen(
    durationMillis: Long = 2000L,
    onFinish: () -> Unit
) {
    var visible by remember { mutableStateOf(true) }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 300),
        label = "splashAlpha"
    )

    LaunchedEffect(Unit) {
        visible = true
        delay(durationMillis)
        visible = false
        delay(300) // انتظار انیمیشن محو
        onFinish()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .alpha(alpha),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(R.drawable.ic_noto_splash),
                contentDescription = null,
                modifier = Modifier.size(120.dp)
            )
            androidx.compose.foundation.layout.Spacer(
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "NOTO",
                style = MaterialTheme.typography.headlineLarge,
                letterSpacing = 4.sp,
                color = MaterialTheme.colorScheme.onBackground
            )
            androidx.compose.foundation.layout.Spacer(
                modifier = Modifier.size(8.dp)
            )
            Text(
                text = "همه چی سر جای خودش",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
            )
        }
    }
}
