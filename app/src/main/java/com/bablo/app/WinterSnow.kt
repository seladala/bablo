package com.bablo.app

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val FLAKE_COUNT = 336
private const val PI_SAMPLES = 4096
private const val FRAME_INTERVAL_NANOS = 32_000_000L
private val IceBlue = Color(0xFF91CDFF)

@Composable
internal fun WinterSnow(modifier: Modifier) {
    val flakes = remember { List(FLAKE_COUNT) { Snowflake(Random.nextInt(), it % 3) } }
    var frame by remember { mutableStateOf<SnowFrame?>(null) }

    LaunchedEffect(flakes) {
        val samples = flakes.map { Random(it.seed) }
        var started = 0L
        var lastFrame = 0L
        while (true) {
            val now = withFrameNanos { it }
            if (now - lastFrame < FRAME_INTERVAL_NANOS) continue
            if (started == 0L) started = now
            lastFrame = now
            val estimates = withContext(Dispatchers.Default) {
                FloatArray(FLAKE_COUNT) { index ->
                    if (index % 8 == 0) ensureActive()
                    estimateSnowPi(samples[index])
                }
            }
            frame = SnowFrame((now - started) / 1e9f, estimates)
        }
    }

    Canvas(modifier) {
        val current = frame ?: return@Canvas
        val margin = 30.dp.toPx()
        val travel = size.height + 2 * margin
        flakes.forEachIndexed { index, flake ->
            val seconds = current.seconds
            val radius = flake.radius.dp.toPx()
            val drift = sin(seconds * flake.sway + flake.phase)
            val x = flake.x * size.width + drift * radius * 2.5f
            val y = (flake.y * travel + seconds * flake.speed.dp.toPx()) % travel - margin
            val accuracy = (1f - abs(current.estimates[index] - PI.toFloat()) * 4f).coerceIn(0f, 1f)
            val alpha = flake.opacity * (0.50f + accuracy * 0.50f)
            withTransform({
                translate(x, y)
                rotate(flake.angle + seconds * flake.spin, Offset.Zero)
                scale(radius, radius, Offset.Zero)
            }) {
                drawPath(flake.branches, IceBlue, alpha = alpha * 0.22f, style = Stroke(0.23f, cap = StrokeCap.Round))
                drawPath(flake.branches, IceBlue, alpha = alpha * 0.84f, style = Stroke(0.079f, cap = StrokeCap.Round))
                drawPath(flake.branches, Color.White, alpha = alpha, style = Stroke(0.033f, cap = StrokeCap.Round))
                drawPath(flake.facets, IceBlue, alpha = alpha * 0.34f)
                drawPath(flake.facets, Color.White, alpha = alpha * 0.9f, style = Stroke(0.035f))
                drawCircle(Color.White, radius = 0.069f, center = Offset.Zero, alpha = alpha)
            }
        }
    }
}

private data class SnowFrame(val seconds: Float, val estimates: FloatArray)

private class Snowflake(val seed: Int, layer: Int) {
    private val random = Random(seed)
    val x = random.nextFloat()
    val y = random.nextFloat()
    val radius = 3.5f + layer * 4.5f + random.nextFloat() * (3f + layer)
    val speed = 16f + layer * 28f + random.nextFloat() * 22f
    val sway = 0.6f + random.nextFloat() * 1.5f
    val phase = random.nextFloat() * (2 * PI).toFloat()
    val angle = random.nextFloat() * 360f
    val spin = (random.nextFloat() - 0.5f) * (30f + layer * 28f)
    val opacity = 0.18f + layer * 0.19f + random.nextFloat() * 0.10f
    val branches = Path()
    val facets = Path()

    init {
        val branchLength = 0.14f + random.nextFloat() * 0.14f
        val branchAngle = 0.65f + random.nextFloat() * 0.42f
        repeat(6) { arm ->
            val theta = arm * PI.toFloat() / 3
            val direction = Offset(cos(theta), sin(theta))
            val side = Offset(-direction.y, direction.x)
            branches.moveTo(0f, 0f)
            branches.lineTo(direction.x, direction.y)
            repeat(3) { twig ->
                val base = direction * (0.35f + twig * 0.19f)
                val length = branchLength * (1f - twig * 0.17f)
                val forward = direction * (length * cos(branchAngle))
                val across = side * (length * sin(branchAngle))
                branches.moveTo(base.x + forward.x + across.x, base.y + forward.y + across.y)
                branches.lineTo(base.x, base.y)
                branches.lineTo(base.x + forward.x - across.x, base.y + forward.y - across.y)
            }
            facets.moveTo(direction.x * 0.19f, direction.y * 0.19f)
            facets.lineTo(direction.x * 0.29f + side.x * 0.07f, direction.y * 0.29f + side.y * 0.07f)
            facets.lineTo(direction.x * 0.42f, direction.y * 0.42f)
            facets.lineTo(direction.x * 0.29f - side.x * 0.07f, direction.y * 0.29f - side.y * 0.07f)
            facets.close()
        }
    }
}

/** Monte Carlo: доля точек внутри четверти единичного круга равна π/4. */
internal fun estimateSnowPi(random: Random): Float {
    var inside = 0
    repeat(PI_SAMPLES) {
        val x = random.nextFloat()
        val y = random.nextFloat()
        if (x * x + y * y <= 1f) inside++
    }
    return 4f * inside / PI_SAMPLES
}
