package com.bablo.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import kotlin.math.sin
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.random.Random

internal enum class ArcadeGame(val title: String, val controls: String) {
    JUMP("Bablo Jump", "Веди пальцем влево и вправо. Монета сама отталкивается от платформ."),
    BIRD("Bablo Bird", "Касайся поля, чтобы махать крыльями. Пролетай между астероидами."),
}

private const val WIDTH = 360f
private const val HEIGHT = 600f
private const val PLAYER = 13f
private val Gold = Color(0xFFFFCF61)
private val Mint = Color(0xFF66F0C2)
private val Lilac = Color(0xFFBDA9FF)

internal class ArcadeRun(val mode: ArcadeGame, private val random: Random = Random.Default) {
    data class Platform(val x: Float, val y: Float, val width: Float)
    data class Gate(var x: Float, val y: Float, val gap: Float, var cleared: Boolean = false)

    val platforms = mutableListOf(Platform(180f, 520f, 146f))
    val gates = mutableListOf<Gate>()
    var started = false
        private set
    var ended = false
        private set
    var score = 0
        private set
    var x = if (mode == ArcadeGame.JUMP) 180f else 91f
        private set
    var y = if (mode == ArcadeGame.JUMP) 490f else 290f
        private set
    var camera = 0f
        private set
    var speed = 0f
        private set
    var elapsed = 0f
        private set
    private var targetX = x
    private var nextPlatformX = 180f
    private var nextPlatformY = 520f

    init {
        when (mode) {
            ArcadeGame.JUMP -> fillPlatforms()
            ArcadeGame.BIRD -> repeat(3) { gates += newGate(438f + 199f * it, gates.lastOrNull()?.y ?: 300f) }
        }
    }

    fun start() {
        started = true
        speed = if (mode == ArcadeGame.JUMP) -420f else -225f
    }

    fun input(at: Float, first: Boolean) {
        if (!started || ended) return
        if (mode == ArcadeGame.JUMP) targetX = at.coerceIn(PLAYER, WIDTH - PLAYER)
        else if (first) speed = -260f
    }

    fun step(dt: Float) {
        if (!started || ended || dt <= 0f) return
        elapsed += dt
        if (mode == ArcadeGame.JUMP) jump(dt) else fly(dt)
    }

    private fun fillPlatforms() {
        while (nextPlatformY > camera - 130f) {
            nextPlatformY -= random.nextInt(63, 83)
            nextPlatformX = (nextPlatformX + random.nextInt(-94, 95)).coerceIn(40f, 320f)
            platforms += Platform(nextPlatformX, nextPlatformY, (84f - score * 0.35f).coerceAtLeast(49f))
        }
    }

    private fun jump(dt: Float) {
        x += (targetX - x) * (dt * 13f).coerceAtMost(1f)
        val previous = y
        speed += 825f * dt
        y += speed * dt
        if (speed > 0) {
            val landing = platforms.asSequence().filter {
                previous + PLAYER <= it.y && y + PLAYER >= it.y &&
                    x + PLAYER > it.x - it.width / 2 && x - PLAYER < it.x + it.width / 2
            }.minByOrNull { it.y }
            if (landing != null) {
                y = landing.y - PLAYER
                speed = -420f
            }
        }
        camera = minOf(camera, y - 245f)
        score = maxOf(score, ((490f - y) / 18f).toInt())
        platforms.removeAll { it.y > camera + HEIGHT + 64f }
        fillPlatforms()
        ended = y - camera - PLAYER > HEIGHT
    }

    private fun newGate(x: Float, previousY: Float) = Gate(
        x,
        (previousY + random.nextInt(-128, 129)).coerceIn(146f, 454f),
        (174f - score * 1.6f).coerceAtLeast(119f),
    )

    private fun fly(dt: Float) {
        speed += 730f * dt
        y += speed * dt
        if (y - PLAYER < 0 || y + PLAYER > HEIGHT) {
            ended = true
            return
        }
        for (gate in gates) {
            gate.x -= (126f + score * 3f).coerceAtMost(245f) * dt
            if (x + PLAYER > gate.x && x - PLAYER < gate.x + 54f &&
                (y - PLAYER < gate.y - gate.gap / 2 || y + PLAYER > gate.y + gate.gap / 2)
            ) {
                ended = true
                return
            }
            if (!gate.cleared && x - PLAYER >= gate.x + 54f) {
                gate.cleared = true
                score++
            }
        }
        if (gates.first().x < -54f) {
            gates.removeAt(0)
            val last = gates.last()
            gates += newGate(last.x + 199f, last.y)
        }
    }
}

@Composable
internal fun ArcadeDialog(mode: ArcadeGame, game: BabloGame, onDismiss: () -> Unit) {
    var attempt by remember { mutableIntStateOf(0) }
    val run = remember(mode, attempt) { ArcadeRun(mode).also { if (attempt > 0) it.start() } }
    var frame by remember(run) { mutableIntStateOf(0) }
    var score by remember(run) { mutableIntStateOf(0) }
    var started by remember(run) { mutableStateOf(run.started) }
    var ended by remember(run) { mutableStateOf(false) }
    LaunchedEffect(run, started, game.activityVisible) {
        if (!started || !game.activityVisible || run.ended) return@LaunchedEffect
        var previous = withFrameNanos { it }
        while (!run.ended) {
            val now = withFrameNanos { it }
            run.step(((now - previous) / 1e9f).coerceIn(0f, 0.034f))
            previous = now
            score = run.score
            frame++
            game.updateArcadeBest(mode, score)
        }
        ended = true
        game.save()
    }

    val accent = if (mode == ArcadeGame.JUMP) Mint else Lilac
    Dialog(onDismissRequest = {
        game.save()
        onDismiss()
    }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(
            Modifier.fillMaxSize().background(Color(0xFF101425)).safeDrawingPadding().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(mode.title, Modifier.weight(1f), color = accent, fontWeight = FontWeight.Black, style = MaterialTheme.typography.headlineSmall)
                TextButton(onClick = {
                    game.save()
                    onDismiss()
                }) { Text("Выйти") }
            }
            Row(Modifier.fillMaxWidth().background(accent.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("СЧЁТ   $score", color = Color.White, fontWeight = FontWeight.Black)
                Text("РЕКОРД   ${game.arcadeBest(mode)}", color = Gold, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.weight(1f).fillMaxWidth().border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp))) {
                Canvas(Modifier.fillMaxSize().pointerInput(run) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        run.input(down.position.x / size.width * WIDTH, true)
                        down.consume()
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            run.input(change.position.x / size.width * WIDTH, false)
                            change.consume()
                        }
                    }
                }) {
                    @Suppress("UNUSED_VARIABLE") val redraw = frame
                    val sx = size.width / WIDTH
                    val sy = size.height / HEIGHT
                    withTransform({ scale(sx, sy, Offset.Zero) }) { drawArcade(run) }
                }
                if (!started || ended) {
                    Column(
                        Modifier.align(Alignment.Center).padding(14.dp).clip(RoundedCornerShape(20.dp))
                            .background(Color(0xF5101425)).padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(if (ended) "Финиш · $score" else mode.title, color = accent,
                            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                        Text(if (ended) "Личный рекорд · ${game.arcadeBest(mode)}" else mode.controls, color = Color.White)
                        Button(onClick = {
                            if (ended) attempt++ else {
                                run.start()
                                started = true
                            }
                        }) { Text(if (ended) "Ещё раз" else "Играть") }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawArcade(run: ArcadeRun) {
    val jump = run.mode == ArcadeGame.JUMP
    val time = run.elapsed
    val sky = if (jump) listOf(Color(0xFF071634), Color(0xFF195684), Color(0xFF43B7AB))
        else listOf(Color(0xFF100D36), Color(0xFF523678), Color(0xFFE36A88))
    drawRect(Brush.verticalGradient(sky, endY = HEIGHT), size = Size(WIDTH, HEIGHT))
    val planet = Offset(if (jump) 266f else 97f, 124f + 6f * sin(time * 0.5f))
    val light = if (jump) Mint else Color(0xFFFFBC83)
    drawCircle(Brush.radialGradient(listOf(light.copy(alpha = 0.55f), Color.Transparent), planet, 104f), 104f, planet)
    drawCircle(Brush.verticalGradient(listOf(light, sky[1]), planet.y - 42f, planet.y + 42f), 42f, planet)
    rotate(-21f, planet) {
        drawOval(light.copy(alpha = 0.55f), planet - Offset(69f, 12f), Size(138f, 24f), style = Stroke(3f))
    }
    repeat(72) { i ->
        val depth = 1 + i % 3
        val px = (i * 73f - (if (jump) 0f else time * 8f * depth)) % WIDTH
        val py = (i * 131f - run.camera * 0.09f * depth) % HEIGHT
        val star = Offset((px + WIDTH) % WIDTH, py)
        val alpha = 0.5f + 0.28f * sin(time * 2f + i)
        drawCircle(Color.White, depth * 0.48f, star, alpha)
        if (i % 9 == 0) drawLine(Color.White, star - Offset(0f, 3f), star + Offset(0f, 3f), alpha = alpha)
    }
    // Two layers of distant rooftops drift at different speeds.
    repeat(2) { layer ->
        val drift = if (jump) 0f else time * (layer + 1) * 13f
        repeat(23) { i ->
            val x = ((i * 19f - drift) % 437f + 437f) % 437f - 22f
            val h = 20f + (i * 47 + layer * 29) % 85 + (1 - layer) * 48f
            drawRect(sky[0], Offset(x, HEIGHT - h), Size(20f, h), alpha = 0.44f + layer * 0.38f)
            if (layer == 1) repeat(3) { j ->
                drawRect(light, Offset(x + 4f, HEIGHT - h + 6 + j * 7), Size(6f, 2f), alpha = 0.6f)
            }
        }
    }

    val at = Offset(run.x, run.y - run.camera)
    if (jump) {
        for (p in run.platforms) {
            val edge = Offset(p.x - p.width / 2, p.y - run.camera)
            drawRoundRect(Color(0xFF063340), edge, Size(p.width, 13f), CornerRadius(6f))
            drawRoundRect(Mint, edge, Size(p.width, 7f), CornerRadius(4f))
            drawLine(Color.White, edge + Offset(6f, 1f), edge + Offset(p.width - 6, 1f), 2f)
            for (side in listOf(9f, p.width - 9f)) drawCircle(Mint, 1.6f, edge + Offset(side, 10f))
        }
        repeat(6) { i ->
            drawCircle(Gold, 4f - i * 0.5f, at + Offset(sin(time * 12 + i) * 5, -run.speed * (i + 1) * 0.018f),
                alpha = 0.48f - i * 0.07f)
        }
        drawCircle(Color(0xFFAA5315), PLAYER, at)
        drawCircle(Gold, PLAYER - 1f, at - Offset(0f, 1f))
        drawCircle(Color(0xFFBD6912), 8.5f, at, style = Stroke(1.6f))
        rotate(time * 145f, at) {
            drawRoundRect(Color(0xFFFFF3BA), at - Offset(2.5f, 6f), Size(5f, 12f), CornerRadius(2f))
            drawCircle(Color.White, 2.4f, at - Offset(7f, 7f))
        }
    } else {
        for (gate in run.gates) {
            if (gate.x > WIDTH) continue
            val top = gate.y - gate.gap / 2
            val bottom = gate.y + gate.gap / 2
            val rock = Brush.horizontalGradient(listOf(Color(0xFF362652), Color(0xFF80609E), Color(0xFF30234F)),
                gate.x, gate.x + 54f)
            drawRect(rock, Offset(gate.x, 0f), Size(54f, top))
            drawRect(rock, Offset(gate.x, bottom), Size(54f, HEIGHT - bottom))
            for (p in 0..15) {
                val py = p * 38f + (p * 7 % 13)
                if (py < top - 15 || py > bottom + 15) {
                    val crater = Offset(gate.x + 10f + p * 9 % 34, py)
                    val radius = 5f + p % 5
                    drawCircle(Lilac, radius, crater)
                    drawCircle(Color(0xFF392655), radius, crater - Offset(0f, 2f))
                }
            }
            for (y in listOf(top - 6f, bottom)) {
                drawRoundRect(if (gate.cleared) Mint else Lilac, Offset(gate.x, y), Size(54f, 6f), CornerRadius(3f))
            }
        }
        rotate((run.speed * 0.09f).coerceIn(-28f, 45f), at) {
            drawCircle(Color(0xFF612840), PLAYER, at)
            drawCircle(Gold, PLAYER - 1, at)
            drawOval(Color(0xFFFFF1C0), at + Offset(-6f, 2f), Size(16f, 9f))
            drawOval(Color(0xFFFF7846), at + Offset(8f, -1f), Size(10f, 5f))
            drawCircle(Color.White, 5f, at + Offset(6f, -4f))
            drawCircle(sky[0], 2.7f, at + Offset(7f, -4f))
            rotate(38f * sin(time * 22f), at - Offset(5f, 0f)) {
                drawOval(Color(0xFF156775), at - Offset(21f, 4f), Size(18f, 11f))
                drawOval(Mint, at - Offset(21f, 6f), Size(18f, 10f))
            }
        }
    }
}
