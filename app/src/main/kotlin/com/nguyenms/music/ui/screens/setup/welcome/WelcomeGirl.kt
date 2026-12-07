// the welcome girl on screen: mesh-animated anime portrait with glowing aura, floating notes, and device-tilt parallax

package com.nguyenms.music.ui.screens.setup.welcome

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.nguyenms.music.ui.component.rememberDeviceTilt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private suspend fun loadPortrait(resources: Resources, scale: Float): Bitmap = withContext(Dispatchers.IO) {
    val layer = GirlArt.Portrait
    var sample = 1
    while (scale * sample * 2 <= 1f) sample *= 2
    val raw = BitmapFactory.decodeResource(resources, layer.res, BitmapFactory.Options().apply { inSampleSize = sample })
    val width = (layer.w * scale).roundToInt().coerceAtLeast(1)
    val height = (layer.h * scale).roundToInt().coerceAtLeast(1)
    val sized = if (raw.width == width && raw.height == height) raw else Bitmap.createScaledBitmap(raw, width, height, true)
    if (sized !== raw) raw.recycle()
    sized.prepareToDraw()
    sized
}

private data class FloatingParticle(
    val xFrac: Float,
    val speed: Float,
    val phase: Float,
    val size: Float,
    val isNote: Boolean,
    val tintCyan: Boolean,
)

private val WelcomeParticles = listOf(
    FloatingParticle(0.16f, 0.11f, 0.0f, 1.0f, isNote = true, tintCyan = true),
    FloatingParticle(0.84f, 0.09f, 0.35f, 0.9f, isNote = true, tintCyan = false),
    FloatingParticle(0.24f, 0.14f, 0.65f, 0.65f, isNote = false, tintCyan = false),
    FloatingParticle(0.76f, 0.12f, 0.18f, 0.75f, isNote = false, tintCyan = true),
    FloatingParticle(0.11f, 0.08f, 0.82f, 0.85f, isNote = true, tintCyan = false),
    FloatingParticle(0.90f, 0.13f, 0.52f, 0.60f, isNote = false, tintCyan = true),
    FloatingParticle(0.32f, 0.10f, 0.44f, 0.55f, isNote = false, tintCyan = true),
    FloatingParticle(0.68f, 0.11f, 0.91f, 0.80f, isNote = true, tintCyan = true),
)

@Composable
internal fun WelcomeGirl(
    motion: GirlMotion,
    seconds: FloatState,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") screen: @Composable BoxScope.() -> Unit = {},
) {
    BoxWithConstraints(modifier) {
        val rawScale = if (constraints.hasBoundedWidth && constraints.maxWidth > 0) {
            constraints.maxWidth / GirlArt.FrameWidth
        } else {
            0.5f
        }
        val scale = rawScale.coerceAtLeast(0.05f)
        val bitmapScale = (ceil(scale * 20f) / 20f).coerceIn(0.05f, 1f)
        val resources = LocalContext.current.resources
        val portrait by produceState<Bitmap?>(null, bitmapScale) { value = loadPortrait(resources, bitmapScale) }
        val appear = remember { Animatable(0f) }
        LaunchedEffect(portrait != null) {
            if (portrait != null) appear.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 95f))
        }
        val painter = remember { GirlPainter() }
        val deviceTilt = rememberDeviceTilt()
        val lift = with(LocalDensity.current) { 44.dp.toPx() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    seconds.floatValue
                    val shown = appear.value
                    alpha = shown.coerceIn(0f, 1f)
                    translationY = (1f - shown) * lift
                    translationX = (deviceTilt.rotationY * 0.45f).dp.toPx()
                    val breath = motion.pose.breath
                    scaleX = (0.96f + 0.04f * shown) * (1f + 0.002f * breath)
                    scaleY = (0.96f + 0.04f * shown) * (1f + 0.005f * breath)
                    transformOrigin = TransformOrigin(0.5f, 1f)
                },
        ) {
            // ambient neon cyan & violet aura pulsing behind her
            Canvas(modifier = Modifier.fillMaxSize()) {
                val t = seconds.floatValue
                val pulse = motion.pose.pulse
                val center = Offset(size.width * 0.50f, size.height * 0.36f)
                val cyanRadius = size.width * (0.48f + 0.04f * pulse)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF38BDF8).copy(alpha = 0.22f + 0.08f * pulse),
                            Color(0xFFA855F7).copy(alpha = 0.12f + 0.05f * (1f - pulse)),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = cyanRadius,
                    ),
                    radius = cyanRadius,
                    center = center,
                )

                // subtle pulsing soundwave ring around her headphones
                val ringPhase = (t * 0.45f) % 1f
                val ringRadius = size.width * (0.28f + 0.30f * ringPhase)
                drawCircle(
                    color = Color(0xFF38BDF8).copy(alpha = (1f - ringPhase) * 0.16f),
                    radius = ringRadius,
                    center = Offset(size.width * 0.50f, size.height * 0.27f),
                    style = Stroke(width = 1.6.dp.toPx()),
                )
            }

            // mesh-animated anime portrait
            Spacer(
                Modifier
                    .fillMaxSize()
                    .drawBehind {
                        seconds.floatValue
                        val loaded = portrait ?: return@drawBehind
                        drawIntoCanvas { painter.drawPortrait(it.nativeCanvas, scale, motion.pose, loaded) }
                    },
            )

            // floating music notes & sparkles rising around her
            Canvas(modifier = Modifier.fillMaxSize()) {
                val t = seconds.floatValue
                for (p in WelcomeParticles) {
                    val progress = (t * p.speed + p.phase) % 1f
                    val y = size.height * (0.85f - 0.72f * progress)
                    val sway = sin(progress * 2f * PI.toFloat() * 1.5f + p.phase * 6f) * size.width * 0.03f
                    val x = size.width * p.xFrac + sway
                    val fade = sin(progress * PI.toFloat()).coerceIn(0f, 1f)
                    val color = (if (p.tintCyan) Color(0xFF38BDF8) else Color(0xFFC084FC)).copy(alpha = fade * 0.72f)
                    val px = 7.dp.toPx() * p.size
                    if (p.isNote) {
                        drawMusicNote(Offset(x, y), px, color)
                    } else {
                        drawSparkle(Offset(x, y), px * 0.75f, color)
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawMusicNote(center: Offset, size: Float, color: Color) {
    val headRadius = size * 0.36f
    val headCenter = Offset(center.x - size * 0.15f, center.y + size * 0.45f)
    drawCircle(color = color, radius = headRadius, center = headCenter)
    val stemX = headCenter.x + headRadius * 0.75f
    drawLine(
        color = color,
        start = Offset(stemX, headCenter.y),
        end = Offset(stemX, center.y - size * 0.55f),
        strokeWidth = (size * 0.18f).coerceAtLeast(1.5f),
    )
    val flag = Path().apply {
        moveTo(stemX, center.y - size * 0.55f)
        quadraticTo(
            stemX + size * 0.55f,
            center.y - size * 0.30f,
            stemX + size * 0.38f,
            center.y + size * 0.05f,
        )
    }
    drawPath(flag, color = color, style = Stroke(width = (size * 0.18f).coerceAtLeast(1.5f)))
}

private fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x, center.y, center.x + radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + radius)
        quadraticTo(center.x, center.y, center.x - radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - radius)
        close()
    }
    drawPath(path, color = color)
}

@Composable
internal fun BoxScope.MochyPhoneScreen() {
    // kept for source compatibility if referenced elsewhere
}

private class GirlPainter {
    private val mesh = BandedMesh(GirlPose.Cols, GirlPose.Rows)

    fun drawPortrait(canvas: Canvas, scale: Float, pose: GirlPose, bitmap: Bitmap) {
        canvas.save()
        canvas.scale(scale, scale)
        mesh.draw(canvas, bitmap, pose.mesh)
        canvas.restore()
    }
}
