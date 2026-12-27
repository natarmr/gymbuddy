package com.heracles.coach.ui

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.findViewTreeLifecycleOwner

/** Drawn once into translated layers; content and camera views never move. */
@Composable
internal fun SoftLightSurface(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycle = view.findViewTreeLifecycleOwner()?.lifecycle
    var foreground by remember(lifecycle) { mutableStateOf(lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) ?: true) }
    fun motionEnabled() = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    var motion by remember { mutableStateOf(motionEnabled()) }
    DisposableEffect(lifecycle, context) {
        val observer = LifecycleEventObserver { _, _ -> foreground = lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) ?: true }
        lifecycle?.addObserver(observer)
        val settingObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { motion = motionEnabled() }
        }
        context.contentResolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, settingObserver)
        onDispose {
            lifecycle?.removeObserver(observer)
            context.contentResolver.unregisterContentObserver(settingObserver)
        }
    }
    val blue: State<Float>
    val pink: State<Float>
    if (foreground && motion) {
        val transition = rememberInfiniteTransition(label = "soft light")
        blue = transition.animateFloat(-1f, 1f, infiniteRepeatable(tween(46_000, easing = CubicBezierEasing(.45f, 0f, .55f, 1f)), RepeatMode.Reverse), label = "blue drift")
        pink = transition.animateFloat(1f, -1f, infiniteRepeatable(tween(62_000, easing = CubicBezierEasing(.45f, 0f, .55f, 1f)), RepeatMode.Reverse), label = "faint pink drift")
    } else {
        blue = rememberUpdatedState(0f)
        pink = rememberUpdatedState(0f)
    }
    Surface(modifier.fillMaxSize(), color = Color(0xFFF5F7FC)) {
        Box(Modifier.fillMaxSize().clipToBounds().background(Brush.linearGradient(listOf(Color(0xFFFDFDFB), Color(0xFFEFF4FC), Color(0xFFD7E4F8))))) {
            Box(Modifier.matchParentSize().graphicsLayer {
                scaleX = 1.36f; scaleY = 1.36f
                translationX = size.width * .035f * blue.value
                translationY = size.height * .025f * blue.value
            }.drawWithCache {
                val upper = Brush.radialGradient(listOf(Color(0xA6A9C8F4), Color(0x6BC8DCF6), Color.Transparent), center = Offset(size.width * .76f, size.height * .28f), radius = size.maxDimension * .64f)
                val lower = Brush.radialGradient(listOf(Color(0xA6B6CDF2), Color.Transparent), center = Offset(size.width * .18f, size.height * .78f), radius = size.maxDimension * .58f)
                onDrawBehind { drawRect(upper); drawRect(lower) }
            })
            Box(Modifier.matchParentSize().graphicsLayer {
                scaleX = 1.36f; scaleY = 1.36f
                translationX = size.width * .04f * pink.value
                translationY = size.height * -.025f * pink.value
            }.drawWithCache {
                val upper = Brush.radialGradient(listOf(Color(0x85F8E7EF), Color(0x3DFCEEF4), Color.Transparent), center = Offset(size.width * .24f, size.height * .38f), radius = size.maxDimension * .59f)
                val lower = Brush.radialGradient(listOf(Color(0x70F8E8EF), Color.Transparent), center = Offset(size.width * .82f, size.height * .78f), radius = size.maxDimension * .53f)
                onDrawBehind { drawRect(upper); drawRect(lower) }
            })
            content()
        }
    }
}

@Composable
internal fun SoftPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier, shape = RoundedCornerShape(22.dp), color = Color.White.copy(alpha = .7f)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}
