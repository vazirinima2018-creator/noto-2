package com.nimavaziri.noto.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nimavaziri.noto.R
import kotlinx.coroutines.delay

private val SplashBackground = Color(0xFFF7F8F5)
private val SplashSlogan = Color(0xFF286B5D)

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
        delay(durationMillis)
        visible = false
        delay(300)
        onFinish()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SplashBackground)
            .alpha(alpha),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(R.drawable.ic_noto_lockup),
            contentDescription = null,
            modifier = Modifier.width(160.dp)
        )
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "همه‌چی سر جای خودش",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            color = SplashSlogan
        )
    }
}
