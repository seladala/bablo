package com.bablo.app

import androidx.compose.foundation.Canvas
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
    private var speed = 0f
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

    Dialog(onDismissRequest = {
        game.save()
        onDismiss()
    }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(
            Modifier.fillMaxSize().background(Color(0xFF101425)).safeDrawingPadding().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(mode.title, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                TextButton(onClick = {
                    game.save()
                    onDismiss()
                }) { Text("Выйти") }
            }
            Text("Счёт $score · рекорд ${game.arcadeBest(mode)}", color = Gold)
            Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(24.dp))) {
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
                        Text(if (ended) "Финиш · $score" else mode.controls, color = Color.White)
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
    drawRect(
        Brush.verticalGradient(
            if (jump) listOf(Color(0xFF102843), Color(0xFF11392F))
            else listOf(Color(0xFF281C50), Color(0xFF10132D)),
            endY = HEIGHT,
        ),
        size = Size(WIDTH, HEIGHT),
    )
    repeat(44) { i ->
        val px = (i * 73 % 357).toFloat()
        val py = (((i * 131 - run.camera * 0.3f) % HEIGHT) + HEIGHT) % HEIGHT
        drawCircle(Color.White.copy(alpha = 0.22f), if (i % 7 == 0) 2.4f else 1.1f, Offset(px, py))
    }
    if (jump) {
        for (p in run.platforms) {
            val at = Offset(p.x - p.width / 2, p.y - run.camera)
            drawRoundRect(Mint.copy(alpha = 0.36f), at.copy(y = at.y + 3), Size(p.width, 12f), CornerRadius(5f))
            drawRoundRect(Mint, at, Size(p.width, 5f), CornerRadius(2f))
        }
        val at = Offset(run.x, run.y - run.camera)
        drawCircle(Gold, PLAYER, at)
        drawCircle(Color(0xFFB87825), 7f, at)
        drawCircle(Gold, 4f, at)
    } else {
        for (gate in run.gates) {
            val top = gate.y - gate.gap / 2
            val bottom = gate.y + gate.gap / 2
            drawRect(Lilac.copy(alpha = 0.44f), Offset(gate.x, 0f), Size(54f, top))
            drawRect(Lilac.copy(alpha = 0.44f), Offset(gate.x, bottom), Size(54f, HEIGHT - bottom))
            for (p in 0..15) {
                val py = p * 38f + (p * 7 % 13)
                if (py < top - 8 || py > bottom + 8) {
                    drawCircle(Lilac.copy(alpha = 0.47f), (4 + p % 5).toFloat(),
                        Offset(gate.x + 9f + p * 9 % 36, py))
                }
            }
        }
        val at = Offset(run.x, run.y)
        drawOval(Mint, at - Offset(22f, 5f), Size(24f, 11f))
        drawOval(Gold, at - Offset(PLAYER, 10f), Size(26f, 20f))
        drawCircle(Color(0xFF13162E), 2.5f, at + Offset(7f, -3f))
    }
}
