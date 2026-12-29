package com.example.lusic

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

@Composable
fun Equalizer(modifier: Modifier = Modifier) {
    val phase = rememberInfiniteTransition(label = "eq").animateFloat(
        0f, (2 * PI).toFloat(), infiniteRepeatable(tween(900, easing = LinearEasing)), label = "phase")
    val color = MaterialTheme.colorScheme.primary
    Canvas(modifier.size(48.dp, 28.dp)) {
        val w = size.width / 9
        repeat(5) { i ->
            val h = size.height * (0.3f + 0.7f * abs(sin(phase.value + i * 0.8f)))
            drawRoundRect(color, Offset(i * 2 * w, (size.height - h) / 2), Size(w, h), CornerRadius(w / 2))
        }
    }
}

/** Écran de chargement : logo centré puis fondu vers l'application. */
@Composable
fun Splash(ready: Boolean) {
    var visible by rememberSaveable { mutableStateOf(true) }
    val scale = remember { Animatable(1f) }
    LaunchedEffect(Unit) { delay(3000.milliseconds); visible = false }
    LaunchedEffect(ready) {
        if (ready && visible) {
            scale.animateTo(1.12f, tween(500))
            scale.animateTo(1f, spring(dampingRatio = 0.4f))
            delay(300.milliseconds)
            visible = false
        }
    }
    AnimatedVisibility(visible, exit = fadeOut(tween(400))) {
        Box(Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) { detectTapGestures { } },
            contentAlignment = Alignment.Center) {
            Image(painterResource(R.drawable.lusic_mark), "Lusic",
                Modifier.size(288.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value })
            Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 90.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text("LUSIC", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = 6.sp)
                Equalizer(Modifier.padding(top = 18.dp))
            }
        }
    }
}
