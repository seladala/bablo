package com.bablo.app

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val TURN = 2f * PI.toFloat()

@Composable
internal fun CosmicBackdrop(mode: CosmicMode, button: Offset, buttonRadius: Float, modifier: Modifier) {
    val transition = rememberInfiniteTransition(label = "cosmic")
    val phase by transition.animateFloat(
        0f, TURN,
        infiniteRepeatable(tween(if (mode == CosmicMode.FOUR_D) 7_000 else 18_000, easing = LinearEasing)),
        label = "rotation",
    )
    val stars = remember {
        val rng = Random(67)
        List(56) { Offset(rng.nextFloat(), rng.nextFloat()) }
    }
    val vertices = remember { Array(16) { Offset.Zero } }
    Canvas(modifier) {
        val angle = phase
        val radius = maxOf(size.minDimension * 0.42f, buttonRadius * 1.65f)
        val origin = if (button == Offset.Zero) center else button
        val glow = if (mode == CosmicMode.FOUR_D) Color(0xFF4648FF) else Color(0xFFC450FF)
        drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.54f), Color.Transparent),
            origin, radius * 1.5f), radius * 1.5f, origin)
        stars.forEachIndexed { index, star ->
            val direction = Offset(cos(star.x * TURN), sin(star.x * TURN))
            val travel = (star.y + angle / TURN * 2f) % 1f
            val point = origin + direction * (radius * (0.32f + travel * travel * 2.4f))
            drawLine(if (index % 2 == 0) Color.White else glow,
                point, point + direction * (radius * travel * 0.09f), 1.dp.toPx(), alpha = sin(travel * PI.toFloat()) * 0.74f)
        }
        when (mode) {
            CosmicMode.FOUR_D -> {
                repeat(5) { layer ->
                    val depth = (layer + angle / TURN * 5f) % 5f / 5f
                    drawCircle(Color(0xFF78DAFF), radius * (0.54f + depth * 0.8f), origin,
                        alpha = sin(depth * PI.toFloat()) * 0.28f, style = Stroke(1.dp.toPx()))
                }
                val cosine = cos(angle)
                val sine = sin(angle)
                for (vertex in vertices.indices) vertices[vertex] = origin + projectVertex(vertex, cosine, sine) * radius
                for (vertex in vertices.indices) {
                    for (axis in 0..3) {
                        val neighbor = vertex xor (1 shl axis)
                        if (neighbor <= vertex) continue
                        val tint = if (axis == 3) Color(0xFFFF7AED) else Color(0xFF61F3FD)
                        val start = vertices[vertex]
                        val end = vertices[neighbor]
                        drawLine(tint, start, end, 6.dp.toPx(), alpha = 0.12f)
                        drawLine(tint, start, end, 1.2.dp.toPx(), alpha = 0.81f)
                        val t = (angle / TURN * 3f + vertex * 0.17f) % 1f
                        drawCircle(Color.White, 1.9.dp.toPx(), start + (end - start) * t)
                    }
                    drawCircle(Color.White.copy(alpha = 0.72f), 2.5.dp.toPx(), vertices[vertex])
                }
            }
            CosmicMode.GALACTIC -> {
                stars.forEachIndexed { index, star ->
                    val alpha = 0.25f + 0.55f * (0.5f + 0.5f * sin(angle + index))
                    drawCircle(Color.White.copy(alpha = alpha), if (index % 7 == 0) 2.6f else 1.4f,
                        Offset(star.x * size.width, star.y * size.height))
                }
                for (index in 0 until 84) {
                    val distance = (index / 3 + 1) / 28f
                    val armAngle = angle + (index % 3) * TURN / 3f + distance * 5.2f
                    val at = origin + Offset(cos(armAngle), sin(armAngle) * 0.64f) * (radius * 1.18f * distance)
                    val tint = if (index % 3 == 0) Color(0xFFFFBD80) else Color(0xFFC7A5FF)
                    drawCircle(tint.copy(alpha = 0.58f), 1.8f + index % 4, at)
                }
            }
        }
    }
}

private fun projectVertex(vertex: Int, cosine: Float, sine: Float): Offset {
    val x = if (vertex and 1 == 0) -1f else 1f
    val y = if (vertex and 2 == 0) -1f else 1f
    val z = if (vertex and 4 == 0) -1f else 1f
    val w = if (vertex and 8 == 0) -1f else 1f
    val rotatedX = x * cosine - w * sine
    val rotatedW = x * sine + w * cosine
    val cos2 = cosine * cosine - sine * sine
    val sin2 = 2f * sine * cosine
    val rotatedY = y * cos2 - z * sin2
    val rotatedZ = y * sin2 + z * cos2
    val depth = 1f / (4f - rotatedW) / (1.3f - rotatedZ * 0.16f)
    return Offset(rotatedX * depth, rotatedY * depth) * 1.7f
}
