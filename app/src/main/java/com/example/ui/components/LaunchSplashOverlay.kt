package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CriaGold
import com.example.ui.theme.CriaGoldWarm
import com.example.ui.theme.CriaPurple
import com.example.ui.theme.Slate300
import com.example.ui.theme.Slate50
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max

@Composable
fun LaunchSplashOverlay(
    onFinished: () -> Unit
) {
    val logoProgress = remember { Animatable(0f) }
    val ring1Progress = remember { Animatable(0f) }
    val ring2Progress = remember { Animatable(0f) }
    val orbitProgress = remember { Animatable(0f) }
    val wordmarkProgress = remember { Animatable(0f) }
    val exitProgress = remember { Animatable(0f) }

    val flowEasing = remember { CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f) }

    LaunchedEffect(Unit) {
        coroutineScope {
            launch {
                logoProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 420, easing = flowEasing)
                )
            }
            launch {
                orbitProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 920, easing = FastOutSlowInEasing)
                )
            }
            launch {
                delay(60)
                ring1Progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 880, easing = LinearOutSlowInEasing)
                )
            }
            launch {
                delay(220)
                ring2Progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 820, easing = LinearOutSlowInEasing)
                )
            }
            launch {
                delay(200)
                wordmarkProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 420, easing = flowEasing)
                )
            }
        }
        delay(120)
        exitProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
        )
        onFinished()
    }

    val overlayAlpha = 1f - exitProgress.value
    val overlayScale = 1f + (exitProgress.value * 0.03f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = overlayAlpha
                scaleX = overlayScale
                scaleY = overlayScale
            }
            .background(Slate50)
            .testTag("launch_splash_overlay"),
        contentAlignment = Alignment.Center
    ) {
        // Full-screen ambient minimalist animation around the compact logo
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f - 20.dp.toPx())
            val logoRadiusPx = 44.dp.toPx()
            val maxReachPx = max(size.width, size.height) * 0.56f

            // Subtle warm halo behind the emblem matching the icon's gold-cream palette
            val haloAlpha = (0.38f * logoProgress.value).coerceIn(0f, 0.38f)
            if (haloAlpha > 0f) {
                val haloRadius = logoRadiusPx * 4.4f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            CriaGold.copy(alpha = haloAlpha),
                            CriaGoldWarm.copy(alpha = haloAlpha * 0.35f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = haloRadius
                    ),
                    radius = haloRadius,
                    center = center
                )
            }

            // Concentric pulse 1 expanding gracefully across tall screens
            val r1 = ring1Progress.value
            if (r1 > 0f && r1 < 1f) {
                val radius1 = logoRadiusPx + (maxReachPx - logoRadiusPx) * r1
                val alpha1 = ((1f - r1) * 0.24f).coerceIn(0f, 0.24f)
                drawCircle(
                    color = CriaPurple.copy(alpha = alpha1),
                    radius = radius1,
                    center = center,
                    style = Stroke(width = 1.4.dp.toPx())
                )
            }

            // Concentric pulse 2 (warm gold cadence wave)
            val r2 = ring2Progress.value
            if (r2 > 0f && r2 < 1f) {
                val radius2 = logoRadiusPx + (maxReachPx * 0.78f - logoRadiusPx) * r2
                val alpha2 = ((1f - r2) * 0.32f).coerceIn(0f, 0.32f)
                drawCircle(
                    color = Slate300.copy(alpha = alpha2),
                    radius = radius2,
                    center = center,
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }

            // Subtle horizontal cadence lines stretching outward along the screen width
            val lineProgress = wordmarkProgress.value
            if (lineProgress > 0f) {
                val innerGap = logoRadiusPx + 18.dp.toPx()
                val outerSpan = (size.width * 0.36f) * lineProgress
                val lineAlpha = 0.14f * lineProgress * (1f - exitProgress.value * 0.5f)
                if (outerSpan > 2f) {
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(CriaPurple.copy(alpha = lineAlpha), Color.Transparent),
                            startX = center.x + innerGap,
                            endX = center.x + innerGap + outerSpan
                        ),
                        start = Offset(center.x + innerGap, center.y),
                        end = Offset(center.x + innerGap + outerSpan, center.y),
                        strokeWidth = 1.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, CriaPurple.copy(alpha = lineAlpha)),
                            startX = center.x - innerGap - outerSpan,
                            endX = center.x - innerGap
                        ),
                        start = Offset(center.x - innerGap - outerSpan, center.y),
                        end = Offset(center.x - innerGap, center.y),
                        strokeWidth = 1.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Precision wheel-like orbit arcs around the 88dp emblem
            val orbit = orbitProgress.value
            if (orbit > 0f) {
                val orbitRadius = logoRadiusPx + 9.dp.toPx()
                val arcTopLeft = Offset(center.x - orbitRadius, center.y - orbitRadius)
                val arcSize = Size(orbitRadius * 2f, orbitRadius * 2f)
                val rotationDeg = -90f + (orbit * 210f)
                val sweepDeg = 72f * (1f - (orbit - 0.5f).coerceAtLeast(0f) * 1.4f).coerceIn(0.25f, 1f)
                val orbitAlpha = (logoProgress.value * (1f - orbit * 0.45f)).coerceIn(0f, 0.7f)

                drawArc(
                    color = CriaPurple.copy(alpha = orbitAlpha),
                    startAngle = rotationDeg,
                    sweepAngle = sweepDeg,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = CriaGoldWarm.copy(alpha = (orbitAlpha * 1.25f).coerceAtMost(0.9f)),
                    startAngle = rotationDeg + 180f,
                    sweepAngle = sweepDeg * 0.85f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        // Compact center emblem (keeps logo restrained at 88.dp) + wordmark
        Column(
            modifier = Modifier.safeDrawingPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            val logoScale = 0.86f + (logoProgress.value * 0.14f)
            Surface(
                modifier = Modifier
                    .size(88.dp)
                    .graphicsLayer {
                        scaleX = logoScale
                        scaleY = logoScale
                        alpha = logoProgress.value
                    },
                shape = CircleShape,
                border = BorderStroke(2.dp, CriaPurple.copy(alpha = 0.25f)),
                shadowElevation = 4.dp
            ) {
                Image(
                    painter = painterResource(id = R.drawable.bikecare_icon_fg),
                    contentDescription = "BikeCare",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            val wordAlpha = wordmarkProgress.value
            val wordOffsetY = (1f - wordAlpha) * 12f
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = wordAlpha
                    translationY = wordOffsetY
                }
            ) {
                Text(
                    text = "BikeCare",
                    style = MaterialTheme.typography.headlineMedium,
                    color = CriaPurple,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .width((32f * wordAlpha).dp)
                        .height(2.5.dp)
                        .clip(CircleShape)
                        .alpha(wordAlpha)
                        .background(CriaGoldWarm)
                )
            }
        }
    }
}
