package com.example.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * Defines color palettes to simulate diverse atmospheric animations.
 */
data class GlassWeatherPalette(
    val baseBackground: Color,
    val blobColors: List<Color>,
    val secondaryBackground: Color
) {
    companion object {
        val Sunny = GlassWeatherPalette(
            baseBackground = Color(0xFFFF9E79), // Soft warm peach
            secondaryBackground = Color(0xFFFF6D6D), // Coral orange
            blobColors = listOf(
                Color(0xFFFFDF7A), // Hot sun yellow
                Color(0xFFFF9E49), // Vivid apricot
                Color(0xFFFFE0A0)  // Golden sand
            )
        )

        val Cloudy = GlassWeatherPalette(
            baseBackground = Color(0xFFBAC4D4), // Cool grey-blue
            secondaryBackground = Color(0xFF8191AC), // Slate grey
            blobColors = listOf(
                Color(0xFFE2E9F3), // Pearl mist
                Color(0xFFD3BFFF), // Silver lilac
                Color(0xFFF1F4F9)  // Soft fog white
            )
        )

        val Rainy = GlassWeatherPalette(
            baseBackground = Color(0xFF33587E), // Ocean depth
            secondaryBackground = Color(0xFF1E354F), // Shadow teal
            blobColors = listOf(
                Color(0xFF67B5C8), // Vivid soft turquoise
                Color(0xFF3C7AAB), // Cool cobalt blue
                Color(0xFF8DC6DF)  // Rainy pale steel blue
            )
        )

        val Stormy = GlassWeatherPalette(
            baseBackground = Color(0xFF2C1948), // Midnight purple
            secondaryBackground = Color(0xFF130922), // Eclipse charcoal
            blobColors = listOf(
                Color(0xFF9049FF), // Neon glow violet
                Color(0xFFFF3CAC), // Hot electric magenta
                Color(0xFF4A108F)  // Shadows indigo
            )
        )

        val Snowy = GlassWeatherPalette(
            baseBackground = Color(0xFF9DDCDF), // Glacial cyan
            secondaryBackground = Color(0xFF61AEB2), // Frozen teal
            blobColors = listOf(
                Color(0xFFF0FCFF), // Polar white
                Color(0xFFB5E4FF), // Shimmering frost blue
                Color(0xFFD4FFF1)  // Mint breeze
            )
        )

        val SunnyNight = GlassWeatherPalette(
            baseBackground = Color(0xFF0C192C), // Deep midnight navy
            secondaryBackground = Color(0xFF040A12), // Shadow black
            blobColors = listOf(
                Color(0xFF1E3F66), // Glowing cosmic blue
                Color(0xFF2E5B88), // Starry teal blue
                Color(0xFF1C2C42)  // Dark slate
            )
        )

        val CloudyNight = GlassWeatherPalette(
            baseBackground = Color(0xFF161E29), // Shadow overcast
            secondaryBackground = Color(0xFF0A0F14), // Dusk black
            blobColors = listOf(
                Color(0xFF2C3E50), // Silvery night cloud
                Color(0xFF34495E), // Cool dark slate
                Color(0xFF1B2631)  // Obsidian sky
            )
        )

        val RainyNight = GlassWeatherPalette(
            baseBackground = Color(0xFF0A1C2A), // Dark wet navy
            secondaryBackground = Color(0xFF030A10), // Midnight wet asphalt
            blobColors = listOf(
                Color(0xFF1C4966), // Cold night water
                Color(0xFF2E6B8E), // Glowing electric blue
                Color(0xFF152A3A)  // Eclipse blue shade
            )
        )

        val StormyNight = GlassWeatherPalette(
            baseBackground = Color(0xFF140D24), // Nebula purple
            secondaryBackground = Color(0xFF06030C), // Cosmic void
            blobColors = listOf(
                Color(0xFF3B1E6D), // Mystic glowing indigo
                Color(0xFF220846), // Shadow violet
                Color(0xFF1B033A)  // Phantom purple
            )
        )

        val SnowyNight = GlassWeatherPalette(
            baseBackground = Color(0xFF0E1F24), // Frozen deep pool
            secondaryBackground = Color(0xFF050B0D), // Shaded glacier base
            blobColors = listOf(
                Color(0xFF1E4C56), // Lunar cyan frost
                Color(0xFF265D6A), // Dark aurora green-blue
                Color(0xFF122C32)  // Eclipse arctic
            )
        )

        fun fromCondition(condition: String, isNight: Boolean): GlassWeatherPalette {
            return if (isNight) {
                when (condition.lowercase()) {
                    "sunny", "clear" -> SunnyNight
                    "cloudy", "haze", "mist", "fog" -> CloudyNight
                    "rainy", "drizzle", "shower" -> RainyNight
                    "stormy", "thunderstorm" -> StormyNight
                    "snowy", "snow", "ice" -> SnowyNight
                    else -> SunnyNight
                }
            } else {
                when (condition.lowercase()) {
                    "sunny", "clear" -> Sunny
                    "cloudy", "haze", "mist", "fog" -> Cloudy
                    "rainy", "drizzle", "shower" -> Rainy
                    "stormy", "thunderstorm" -> Stormy
                    "snowy", "snow", "ice" -> Snowy
                    else -> Sunny
                }
            }
        }
    }
}

/**
 * Animated back-drop portraying organic, moving "liquid glass" blobs
 */
@Composable
fun LiquidGlassBackground(
    condition: String,
    isNightMode: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = remember(condition, isNightMode) { GlassWeatherPalette.fromCondition(condition, isNightMode) }

    // Floating and waving animations
    val infiniteTransition = rememberInfiniteTransition(label = "LiquidGlassTransition")

    // Animate phase offsets in standard 2pi bounds to drive circular drifts
    val phase1 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2 * Math.PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "BlobPhase1"
    )

    val phase2 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2 * Math.PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "BlobPhase2"
    )

    val phase3 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2 * Math.PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(20000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "BlobPhase3"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.baseBackground, palette.secondaryBackground)
                )
            )
    ) {
        val blurModifier = if (android.os.Build.VERSION.SDK_INT >= 31) {
            Modifier.blur(24.dp)
        } else {
            Modifier
        }

        // Draw the organic moving liquid elements
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(blurModifier)
        ) {
            val width = size.width
            val height = size.height

            if (width > 0 && height > 0) {
                // Blob 1: Left Center crawling
                val cx1 = width * 0.25f + sin(phase1) * (width * 0.12f)
                val cy1 = height * 0.40f + cos(phase1 * 1.5f) * (height * 0.10f)
                val radius1 = width * 0.35f + cos(phase2) * (width * 0.05f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.blobColors[0], Color.Transparent),
                        center = Offset(cx1, cy1),
                        radius = radius1
                    ),
                    center = Offset(cx1, cy1),
                    radius = radius1
                )

                // Blob 2: Right Top floating
                val cx2 = width * 0.75f + cos(phase2) * (width * 0.15f)
                val cy2 = height * 0.25f + sin(phase2 * 0.8f) * (height * 0.12f)
                val radius2 = width * 0.40f + sin(phase1) * (width * 0.05f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.blobColors[1], Color.Transparent),
                        center = Offset(cx2, cy2),
                        radius = radius2
                    ),
                    center = Offset(cx2, cy2),
                    radius = radius2
                )

                // Blob 3: Center Bottom rising
                val cx3 = width * 0.50f + sin(phase3 * 1.2f) * (width * 0.18f)
                val cy3 = height * 0.75f + cos(phase3) * (height * 0.15f)
                val radius3 = width * 0.45f + cos(phase1 * 0.7f) * (width * 0.08f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.blobColors.getOrElse(2) { palette.blobColors[0] }, Color.Transparent),
                        center = Offset(cx3, cy3),
                        radius = radius3
                    ),
                    center = Offset(cx3, cy3),
                    radius = radius3
                )
            }
        }

        // Frosted mesh screen grid lines for depth and tactile feedback
        Canvas(
            modifier = Modifier.fillMaxSize()
        ) {
            val spacing = 54.dp.toPx()
            if (spacing > 0f && size.height > 0f && size.width > 0f) {
                val totalRows = (size.height / spacing).toInt().coerceAtMost(60)
                val totalCols = (size.width / spacing).toInt().coerceAtMost(30)

                // Draw soft visual white micro-points
                for (row in 0..totalRows) {
                    for (col in 0..totalCols) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.03f),
                            radius = 1.25f.dp.toPx(),
                            center = Offset(col * spacing, row * spacing)
                        )
                    }
                }
            }
        }

        // Overlay of the actual children views
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            content()
        }
    }
}

/**
 * A beautiful visual glassmorphism container
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.38f),
                        Color.White.copy(alpha = 0.06f)
                    )
                ),
                shape = RoundedCornerShape(cornerRadius)
            ),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(
            containerColor = Color.White.copy(alpha = 0.17f)
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 0.dp
        )
    ) {
        Column(
            modifier = Modifier
                .padding(20.dp)
        ) {
            content()
        }
    }
}
