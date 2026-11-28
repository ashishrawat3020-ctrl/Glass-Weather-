package com.example.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

/**
 * Custom Canvas drawing for a stunning, modern, animated Sun or Moon.
 */
@Composable
fun SunMoonGraphic(
    isNightMode: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "SunMoonGraphic")

    // Sun rotation animation
    val sunRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(24000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "SunRotation"
    )

    // Cosmic moon star twinkling animations
    val alphaStar1 by infiniteTransition.animateFloat(
        initialValue = 0.1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "Star1Twinkle"
    )

    val alphaStar2 by infiniteTransition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "Star2Twinkle"
    )

    val alphaStar3 by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "Star3Twinkle"
    )

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        if (!isNightMode) {
            // SUN GRAPHIC
            Canvas(modifier = Modifier.fillMaxSize()) {
                val width = size.width
                val height = size.height
                val center = Offset(width / 2f, height / 2f)
                val sunRadius = width * 0.28f

                // 1. Heatwave gradient outer glow (corona)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x7CFFAB3C), Color.Transparent),
                        center = center,
                        radius = sunRadius * 1.9f
                    ),
                    radius = sunRadius * 1.9f,
                    center = center
                )

                // 2. Main golden sun body
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFFFF092), Color(0xFFFFAE34)),
                        start = Offset(center.x - sunRadius, center.y - sunRadius),
                        end = Offset(center.x + sunRadius, center.y + sunRadius)
                    ),
                    radius = sunRadius,
                    center = center
                )

                // 3. Mathematical slow-rotating rays
                rotate(degrees = sunRotation, pivot = center) {
                    val numRays = 8
                    val rayInnerRadius = sunRadius * 1.25f
                    val rayOuterRadius = sunRadius * 1.6f
                    val rayWidth = (width * 0.04f).coerceAtLeast(4f)

                    for (i in 0 until numRays) {
                        val angleDeg = (i * 360f / numRays)
                        val angleRad = (angleDeg * Math.PI / 180f).toFloat()
                        val startX = center.x + cos(angleRad) * rayInnerRadius
                        val startY = center.y + sin(angleRad) * rayInnerRadius
                        val endX = center.x + cos(angleRad) * rayOuterRadius
                        val endY = center.y + sin(angleRad) * rayOuterRadius

                        drawLine(
                            color = Color(0xFFFFD043),
                            start = Offset(startX, startY),
                            end = Offset(endX, endY),
                            strokeWidth = rayWidth
                        )
                    }
                }
            }
        } else {
            // MOON GRAPHIC
            Canvas(modifier = Modifier.fillMaxSize()) {
                val width = size.width
                val height = size.height
                val center = Offset(width / 2f, height / 2f)
                val r = width * 0.28f

                // 1. Twinkling little starry environment
                drawFourPointStar(
                    center = Offset(width * 0.15f, height * 0.25f),
                    size = width * 0.06f,
                    color = Color(0xFFE2E8F0),
                    alpha = alphaStar1
                )
                drawFourPointStar(
                    center = Offset(width * 0.22f, height * 0.72f),
                    size = width * 0.05f,
                    color = Color(0xFFCBD5E1),
                    alpha = alphaStar2
                )
                drawFourPointStar(
                    center = Offset(width * 0.85f, height * 0.65f),
                    size = width * 0.07f,
                    color = Color(0xFFFFFDF5),
                    alpha = alphaStar3
                )

                // 2. Celestial silver soft glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x3AA0AEC0), Color.Transparent),
                        center = center,
                        radius = r * 1.7f
                    ),
                    radius = r * 1.7f,
                    center = center
                )

                // 3. Gorgeous silver-white crescent moon path
                val path = Path().apply {
                    moveTo(center.x, center.y - r)

                    // Draw outer curve
                    arcTo(
                        rect = Rect(center.x - r, center.y - r, center.x + r, center.y + r),
                        startAngleDegrees = -90f,
                        sweepAngleDegrees = 180f,
                        forceMoveTo = false
                    )

                    // Draw inner shade curve to form precise crescent
                    quadraticBezierTo(
                        x1 = center.x + r * 0.35f,
                        y1 = center.y,
                        x2 = center.x,
                        y2 = center.y - r
                    )
                    close()
                }

                drawPath(
                    path = path,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFF8FAFC), Color(0xFF94A3B8)),
                        start = Offset(center.x, center.y - r),
                        end = Offset(center.x + r, center.y + r)
                    )
                )
            }
        }
    }
}

/**
 * Beautiful helper for creating a highly detailed four-pointed geometric vector star.
 */
private fun DrawScope.drawFourPointStar(
    center: Offset,
    size: Float,
    color: Color,
    alpha: Float
) {
    val path = Path().apply {
        moveTo(center.x, center.y - size)
        quadraticBezierTo(center.x, center.y, center.x + size, center.y)
        quadraticBezierTo(center.x, center.y, center.x, center.y + size)
        quadraticBezierTo(center.x, center.y, center.x - size, center.y)
        quadraticBezierTo(center.x, center.y, center.x, center.y - size)
        close()
    }
    drawPath(path = path, color = color, alpha = alpha)
}

/**
 * Luxury glass-themed dynamic toggle indicator.
 */
@Composable
fun DayNightThemeSwitcher(
    isNightMode: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable { onToggle() },
        color = Color.White.copy(alpha = 0.12f),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier.size(24.dp),
                contentAlignment = Alignment.Center
            ) {
                SunMoonGraphic(
                    isNightMode = isNightMode,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Text(
                text = if (isNightMode) "Night View" else "Day View",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}
