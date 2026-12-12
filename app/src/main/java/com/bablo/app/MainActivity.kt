package com.bablo.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

val MONEY_EMOJI = listOf("💸", "💰", "🤑", "💵", "🪙", "💶")
val EMOJI_67 = listOf("6️⃣", "7️⃣", "🤷", "💸", "6️⃣", "7️⃣")
val ULTRA_EMOJI = listOf("💎", "👑", "💰", "🤑", "🔥", "💸", "🏦")
private val FEVER_EMOJI = listOf("6️⃣", "7️⃣", "💥", "⚡", "🔥", "👑", "💎")
private val RAINBOW = listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)

class MainActivity : ComponentActivity() {
    private lateinit var game: BabloGame
    private lateinit var sound: SoundEngine
    private var ready by mutableStateOf(false)
    private var resumed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = SoundEngine(this)
        setContent {
            if (!ready) {
                Box(
                    Modifier.fillMaxSize().background(Color(0xFF082C28)),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = Color(0xFFFFCA65))
                }
                return@setContent
            }
            LaunchedEffect(sound) {
                withFrameNanos { }
                sound.prepare()
            }
            val foreground = game.activityVisible
            val backgroundMining = game.mineInBackground && game.minerRunning
            LaunchedEffect(foreground, backgroundMining) {
                if (!foreground || !backgroundMining) return@LaunchedEffect
                val service = Intent(this@MainActivity, MiningService::class.java)
                if (MiningService.canShowNotification(this@MainActivity)) {
                    try {
                        ContextCompat.startForegroundService(this@MainActivity, service)
                    } catch (_: IllegalStateException) {
                        game.configureBackgroundMining(false)
                    }
                } else {
                    game.configureBackgroundMining(false)
                }
            }
            BabloTheme(game) { BabloScreen(game, sound, foreground) }
        }
        lifecycleScope.launch {
            game = withContext(Dispatchers.IO) { (application as BabloApplication).game }
            game.activityVisible = resumed
            handleOAuth(intent)
            ready = true
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (::game.isInitialized) handleOAuth(intent)
    }

    /** bablo67://oauth?code=...&state=... — DEP ID вернул нас после входа. */
    private fun handleOAuth(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme != "bablo67" || uri.host != "oauth") return
        game.depCallback = DepCallback(
            code = uri.getQueryParameter("code"),
            state = uri.getQueryParameter("state"),
            error = uri.getQueryParameter("error_description") ?: uri.getQueryParameter("error"),
        )
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        if (::game.isInitialized) game.activityVisible = true
    }

    override fun onPause() {
        resumed = false
        if (::game.isInitialized) game.activityVisible = false
        super.onPause()
        if (::game.isInitialized) game.save()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::sound.isInitialized) sound.release()
    }
}

data class Palette(val main: Color, val accent: Color, val bgTop: Color, val bgBottom: Color)

fun paletteFor(game: BabloGame) = when {
    game.cosmicMode == CosmicMode.FOUR_D -> Palette(Color(0xFF61F3FD), Color(0xFFFF7AED), Color(0xFF202054), Color(0xFF08091E))
    game.cosmicMode == CosmicMode.GALACTIC -> Palette(Color(0xFFC7A5FF), Color(0xFFFFBD80), Color(0xFF24113F), Color(0xFF060719))
    game.ultraSuper -> Palette(Color(0xFFFF4081), Color(0xFF00E5FF), Color(0xFF3A0057), Color(0xFF00243A))
    game.fever -> Palette(Color(0xFFFF1744), Color(0xFFFFEA00), Color(0xFF4A0010), Color(0xFF1A0033))
    game.mode67 && game.ultraBablo -> Palette(Color(0xFFFFD600), Color(0xFFE040FB), Color(0xFF2A0845), Color(0xFF3E2723))
    game.mode67 -> Palette(Color(0xFFB388FF), Color(0xFFFFD600), Color(0xFF1A0033), Color(0xFF0D0D2B))
    game.ultraBablo -> Palette(Color(0xFFFFD600), Color(0xFFFF6D00), Color(0xFF3E2000), Color(0xFF1A0F00))
    game.turbo -> Palette(Color(0xFF40C4FF), Color(0xFF00E676), Color(0xFF00213A), Color(0xFF001A12))
    game.winterMode -> Palette(Color(0xFFB5ECFF), Color(0xFFFFDB93), Color(0xFF13355D), Color(0xFF060F24))
    else -> Palette(Color(0xFF00E676), Color(0xFFFFD600), Color(0xFF0B2A14), Color(0xFF050F08))
}

@Composable
private fun BabloTheme(game: BabloGame, content: @Composable () -> Unit) {
    val p = paletteFor(game)
    val primary by animateColorAsState(p.main, tween(600), label = "primary")
    val secondary by animateColorAsState(p.accent, tween(600), label = "secondary")
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = primary,
            onPrimary = Color.Black,
            secondary = secondary,
            onSecondary = Color.Black,
            secondaryContainer = Color(0xFF25334C),
            onSecondaryContainer = Color(0xFFE5EDFF),
            onSurface = Color(0xFFF3F7FF),
            onSurfaceVariant = Color(0xFFC5D1E6),
            tertiary = Color(0xFF80D8FF),
            surface = Color(0xFF0C1221),
            surfaceContainerLow = Color(0xFF141E30),
            surfaceContainer = Color(0xFF19253A),
            surfaceContainerHigh = Color(0xFF22304A),
        ),
        content = content,
    )
}

@Composable
private fun BabloScreen(game: BabloGame, sound: SoundEngine, foreground: Boolean) {
    val minerRunning = game.minerRunning
    LaunchedEffect(game, foreground, minerRunning) {
        if (foreground && minerRunning) {
            withFrameNanos { }
            game.prepareMiner()
        }
    }
    var arcade by remember { mutableStateOf<ArcadeGame?>(null) }
    val winterEnabled = game.winterMode && foreground && arcade == null
    var showSnow by remember { mutableStateOf(false) }
    LaunchedEffect(winterEnabled) {
        if (winterEnabled) withFrameNanos { }
        showSnow = winterEnabled
    }

    val measurer = rememberTextMeasurer()
    val fx = remember { Fx(measurer) }
    val haptic = LocalHapticFeedback.current

    var buttonTopLeft by remember { mutableStateOf(Offset.Zero) }
    var buttonCenter by remember { mutableStateOf(Offset.Zero) }
    var buttonRadius by remember { mutableFloatStateOf(0f) }
    var screenW by remember { mutableFloatStateOf(1080f) }
    var screenH by remember { mutableFloatStateOf(1920f) }
    var sheetTab by remember { mutableIntStateOf(-1) }
    var showWithdraw by remember { mutableStateOf(false) }
    // Вернулись из браузера после входа в DEP ID — сразу открываем вкладку ДЕП.
    LaunchedEffect(game.depCallback) { if (game.depCallback != null) sheetTab = 6 }
    var callLine by remember { mutableStateOf<String?>(null) }
    var update by remember { mutableStateOf<Updater.Release?>(null) }

    var lastUpdateCheck by remember { mutableLongStateOf(-1L) }
    var lastUpdateOffered by remember { mutableIntStateOf(0) }
    LaunchedEffect(foreground) {
        val now = android.os.SystemClock.elapsedRealtime()
        if (!foreground || Updater.currentBuild <= 0 ||
            (lastUpdateCheck >= 0 && now - lastUpdateCheck < 15 * 60_000L)
        ) return@LaunchedEffect
        val latest = try {
            Updater.latest()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        lastUpdateCheck = now
        if (latest != null && latest.build > maxOf(Updater.currentBuild, lastUpdateOffered)) {
            lastUpdateOffered = latest.build
            update = latest
        }
    }
    var pressed by remember { mutableStateOf(false) }
    var pressStart by remember { mutableLongStateOf(0L) }
    var holdCharge by remember { mutableFloatStateOf(0f) }
    var ultraProgress by remember { mutableFloatStateOf(0f) }
    val bubbles = remember { mutableStateListOf<TurboBubble>() }

    sound.enabled = game.soundOn

    fun buzz(strong: Boolean) {
        if (!game.vibrationOn) return
        haptic.performHapticFeedback(if (strong) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
    }

    fun onBablo(at: Offset, held: Boolean = false) {
        val r = game.click()
        val emojis = when {
            game.cosmicMode == CosmicMode.FOUR_D -> listOf("💠", "🔷", "✨")
            game.cosmicMode == CosmicMode.GALACTIC -> listOf("🌌", "🪐", "✨")
            game.fever -> FEVER_EMOJI
            game.mode67 -> EMOJI_67
            game.ultraBablo -> ULTRA_EMOJI
            else -> MONEY_EMOJI
        }
        val pal = paletteFor(game)
        fx.burst(at, emojis, if (r.crit) 26 else (if (held) 3 else 7) + min(r.combo / 4, 12), if (r.crit) 1.5f else 1f)
        fx.ring(at, pal.main, buttonRadius * 0.9f, 0.45f, 10f)
        if (!held || Random.nextInt(3) == 0) {
            fx.floatingText(
                at,
                (if (r.crit) "КРИТ! " else "") + "+" + formatBablo(r.gain),
                if (r.crit) Color(0xFFFF1744) else pal.accent,
                big = r.crit,
            )
        }
        if (r.crit) {
            fx.kick(30f, 0.9f, Color(0xFFFF1744))
            fx.sparks(at, 30, Color(0xFFFFEA00), 1.3f)
            fx.ring(buttonCenter, Color(0xFFFF1744), buttonRadius * 2.2f, 0.6f, 22f)
            sound.play(Sfx.CRIT)
            buzz(true)
        } else {
            fx.kick(5f + min(r.combo, 40) * 0.3f)
            sound.play(Sfx.COIN, rate = 0.9f + min(r.combo, 60) / 60f, volume = if (held) 0.4f else 0.7f)
            buzz(false)
        }
        if (game.mode67 && game.totalClicks % 67 == 0) {
            fx.burst(buttonCenter, listOf("6️⃣", "7️⃣"), 67, 1.8f)
            fx.floatingText(buttonCenter, "SIX SEVEN!!! 🤷", Color(0xFFFFD600), big = true)
            fx.ring(buttonCenter, Color(0xFFFFD600), screenW, 0.9f, 30f)
            fx.kick(40f, 1f, Color(0xFFB388FF))
            sound.play(Sfx.SIX_SEVEN)
        }
        if (r.fever) {
            fx.burst(buttonCenter, FEVER_EMOJI, 67, 2f)
            fx.confetti(buttonCenter, 80)
            fx.floatingText(buttonCenter, "⚡ ULTRA 6-7 ⚡", Color(0xFFFFEA00), big = true)
            fx.ring(buttonCenter, Color(0xFFFF1744), screenW * 1.2f, 1f, 40f)
            fx.kick(50f, 1f, Color(0xFFFF1744))
            sound.play(Sfx.FEVER)
            buzz(true)
        } else if (r.combo > 0 && r.combo % 25 == 0) {
            fx.floatingText(buttonCenter, "КОМБО x${r.combo} 🔥", Color(0xFFFF9100), big = true)
            fx.sparks(buttonCenter, 40, Color(0xFFFF9100))
        }
        if (r.echo) {
            for (i in 1..3) fx.ring(at, Color(0xFF80D8FF), buttonRadius * (0.6f + 0.5f * i), 0.4f + 0.2f * i, 8f)
            fx.floatingText(at, "🔁 ЭХО x3", Color(0xFF80D8FF))
        }
        r.prize?.let {
            fx.floatingText(buttonCenter, it, Color(0xFFFFD600), big = true)
            fx.confetti(buttonCenter, 40)
            sound.play(Sfx.GOLDEN)
        }
        if (r.goldenSpawned) fx.floatingText(at, "🌯 Шаурма-крит!", Color(0xFFFFD600), big = true)
        if (game.hammamLevel > 0 && Random.nextInt(4) == 0) {
            fx.bubble(at, buttonRadius * 0.3f)
        }
    }

    // Игровой цикл передаёт добычу сервису, когда экран скрыт.
    LaunchedEffect(foreground) {
        if (!foreground) {
            pressed = false
            holdCharge = 0f
            ultraProgress = 0f
            return@LaunchedEffect
        }
        var last = 0L
        var saveAcc = 0f
        var rainAcc = 0f
        var ambientAcc = 0f
        var holdAcc = 0.0
        var lastMinedFx = 0L
        while (true) {
            withFrameNanos { now ->
                if (!game.activityVisible) return@withFrameNanos
                val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.1f)
                last = now
                val tr = game.tick(dt.toDouble())
                if (tr.blocks > 0 && System.currentTimeMillis() - lastMinedFx > 600) {
                    lastMinedFx = System.currentTimeMillis()
                    val at = Offset(screenW * (0.2f + Random.nextFloat() * 0.6f), buttonCenter.y - buttonRadius * 1.1f)
                    fx.floatingText(at, "⛏️ блок +${formatBablo(tr.mined)}", Color(0xFF80D8FF))
                    sound.play(Sfx.COIN, rate = 1.6f, volume = 0.25f)
                }
                if (tr.piSixSeven) {
                    fx.burst(buttonCenter, listOf("6️⃣", "7️⃣", "🥧", "⛏️"), 67, 1.8f)
                    fx.floatingText(buttonCenter, "🥧 «67» В ЧИСЛЕ π! x67", Color(0xFFFFD600), big = true)
                    fx.ring(buttonCenter, Color(0xFFFFD600), screenW, 0.9f, 30f)
                    sound.play(Sfx.SIX_SEVEN)
                }
                if (tr.boiled > 0) {
                    fx.burst(buttonCenter, listOf("♨️", "💨", "🫧", "💰"), 18, 1f)
                    fx.floatingText(buttonCenter, "♨️ Кипение +${formatBablo(tr.boiled)}", Color(0xFFFFCC80), big = true)
                    fx.ring(buttonCenter, Color(0xFFFF7043), buttonRadius * 2f, 0.7f, 18f)
                    sound.play(Sfx.HAMMAM, volume = 0.5f)
                }
                // Турбо-выбулькиватель пускает пузыри — их надо ловить
                val nowMs = System.currentTimeMillis()
                repeat(tr.bubbles) {
                    bubbles += TurboBubble(
                        id = bubbleId++,
                        x = screenW * (0.08f + Random.nextFloat() * 0.84f),
                        startY = buttonCenter.y + buttonRadius * (Random.nextFloat() - 0.2f),
                        born = nowMs,
                        speed = screenH * (0.16f + Random.nextFloat() * 0.12f),
                        golden = Random.nextInt(10) == 0,
                        sizeDp = 54f + Random.nextFloat() * 26f,
                        wobble = 1.5f + Random.nextFloat() * 2f,
                    )
                    fx.bubble(buttonCenter, buttonRadius)
                    sound.play(Sfx.BUBBLE, rate = 0.8f + Random.nextFloat() * 0.6f, volume = 0.3f)
                }
                val escaped = bubbles.filter { it.y(nowMs) < -200f }
                if (escaped.isNotEmpty()) {
                    bubbles.removeAll(escaped)
                    if (game.bubbleStreak > 0) {
                        fx.floatingText(Offset(screenW / 2, 160f), "Пузырь улетел 💨 серия сгорела", Color(0xFF80D8FF))
                    }
                    game.missBubble()
                }
                if (!game.turbo && bubbles.isNotEmpty() && bubbles.all { nowMs - it.born > 6000 }) bubbles.clear()
                // Зажатие кнопки = ручной турбо
                val heldMs = System.currentTimeMillis() - pressStart
                ultraProgress = game.holdProgress(pressStart, pressed)
                if (pressed) {
                    when (game.onHold(pressStart)) {
                        BabloGame.HoldEvent.ULTRA -> {
                            fx.burst(buttonCenter, ULTRA_EMOJI, 60, 2f)
                            fx.ring(buttonCenter, Color(0xFFFFD600), screenW * 1.3f, 1f, 40f)
                            fx.floatingText(buttonCenter, "👑 УЛЬТРА-БАБЛО x5", Color(0xFFFFD600), big = true)
                            fx.kick(45f, 1f, Color(0xFFFFD600))
                            sound.play(Sfx.ULTRA)
                            buzz(true)
                        }
                        BabloGame.HoldEvent.SUPER -> {
                            fx.burst(buttonCenter, listOf("🌈", "💎", "👑", "⚡", "6️⃣", "7️⃣", "💸"), 120, 2.4f)
                            fx.confetti(buttonCenter, 150)
                            for (i in 1..4) fx.ring(buttonCenter, RAINBOW[i], screenW * (0.5f + 0.4f * i), 0.6f + 0.25f * i, 36f)
                            fx.floatingText(buttonCenter, "🌈 УЛЬТРА СУПЕР БАБЛО x25", Color(0xFFFF4081), big = true)
                            fx.kick(70f, 1f, Color(0xFFFF4081))
                            sound.play(Sfx.ULTRA_SUPER)
                            buzz(true)
                        }
                        BabloGame.HoldEvent.NONE -> Unit
                    }
                }
                if (pressed && heldMs > 250) {
                    holdCharge = ((heldMs - 250) / 1500f).coerceAtMost(1f)
                    holdAcc += game.holdRate * (0.5 + holdCharge) * dt
                    while (holdAcc >= 1.0) {
                        holdAcc -= 1.0
                        val a = Random.nextFloat() * 6.2832f
                        val d = Random.nextFloat() * buttonRadius * 0.6f
                        onBablo(buttonCenter + Offset(kotlin.math.cos(a) * d, sin(a) * d), held = true)
                    }
                    if (Random.nextInt(3) == 0) fx.sparks(buttonCenter, 2, Color(0xFF80D8FF), 0.6f)
                } else {
                    holdCharge = 0f
                    holdAcc = 0.0
                }
                if (game.ultraBablo || game.fever) {
                    rainAcc += dt * (if (game.fever || game.ultraSuper) 50f else 22f)
                    while (rainAcc >= 1f) {
                        fx.rain(screenW, if (game.fever || game.ultraSuper) FEVER_EMOJI else ULTRA_EMOJI)
                        rainAcc -= 1f
                    }
                }
                ambientAcc += dt
                if (ambientAcc > 0.7f) {
                    ambientAcc = 0f
                    fx.ambient(screenW, screenH, if (game.mode67) EMOJI_67 else MONEY_EMOJI)
                }
                fx.step(dt)
                saveAcc += dt
                if (saveAcc > 5f) {
                    game.save()
                    saveAcc = 0f
                }
            }
        }
    }

    // ---- Фон ----
    val palette = paletteFor(game)
    val cosmicMode = game.cosmicMode
    val inf = rememberInfiniteTransition(label = "bg")
    val hue by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(4000, easing = LinearEasing)), label = "hue")
    val bgTop by animateColorAsState(palette.bgTop, tween(800), label = "bgTop")
    val bgBottom by animateColorAsState(palette.bgBottom, tween(800), label = "bgBottom")

    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                if (game.cosmicMode == null && (game.ultraBablo || game.fever)) {
                    val h = if (game.fever || game.ultraSuper) (hue * 3f) % 360f else hue
                    drawRect(
                        Brush.verticalGradient(
                            listOf(
                                Color.hsv(h, 0.85f, 0.35f),
                                Color.hsv((h + 90f) % 360f, 0.85f, 0.22f),
                                Color.hsv((h + 180f) % 360f, 0.85f, 0.12f),
                            )
                        )
                    )
                } else {
                    drawRect(Brush.verticalGradient(listOf(bgTop, bgBottom)))
                }
                // Мягкий свет за кнопкой
                drawCircle(
                    Brush.radialGradient(
                        listOf(palette.main.copy(alpha = 0.18f), Color.Transparent),
                        center = buttonCenter,
                        radius = size.width * 0.9f,
                    ),
                    radius = size.width * 0.9f,
                    center = buttonCenter,
                )
            }
            .onGloballyPositioned {
                screenW = it.size.width.toFloat()
                screenH = it.size.height.toFloat()
            }
    ) {
        if (foreground && arcade == null && cosmicMode != null) {
            CosmicBackdrop(cosmicMode, buttonCenter, buttonRadius, Modifier.matchParentSize())
        }
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .graphicsLayer {
                    @Suppress("UNUSED_VARIABLE") val f = fx.frame
                    val s = fx.shake
                    translationX = (Random.nextFloat() - 0.5f) * s
                    translationY = (Random.nextFloat() - 0.5f) * s
                }
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(8.dp))
            StatsPanel(game, onWithdraw = { showWithdraw = true })
            if (game.hammamLevel > 0) {
                Spacer(Modifier.height(6.dp))
                Thermometer(game)
            }
            Spacer(Modifier.height(10.dp))
            ModesRow(
                game,
                onToggle = { emojis, color ->
                    fx.burst(buttonCenter, emojis, 24, 1.3f)
                    fx.ring(buttonCenter, color, screenW, 0.8f, 26f)
                    fx.kick(18f, 0.6f, color)
                    sound.play(Sfx.MODE)
                    buzz(true)
                },
                onDenied = {
                    sound.play(Sfx.DENIED, volume = 0.5f)
                    buzz(false)
                },
                onHint = { text ->
                    fx.floatingText(buttonCenter, text, Color(0xFFFFD600))
                    fx.ring(buttonCenter, Color(0xFFFFD600), buttonRadius * 1.4f, 0.6f, 10f)
                    sound.play(Sfx.DENIED, volume = 0.4f)
                },
            )
            Spacer(Modifier.height(6.dp))
            CosmicModesRow(game) { mode ->
                if (game.activateCosmicMode(mode)) {
                    val color = paletteFor(game).main
                    fx.sparks(buttonCenter, 24, color, 1.1f)
                    fx.ring(buttonCenter, color, screenW * 0.8f, 0.75f, 14f)
                    sound.play(Sfx.ULTRA)
                    buzz(true)
                }
            }

            BoxWithConstraints(
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val size = minOf(maxWidth * 0.86f, maxHeight * 0.86f, 230.dp * game.buttonScale)
                UltimateButton(
                    game = game,
                    palette = palette,
                    pressed = pressed,
                    holdCharge = holdCharge,
                    ultraProgress = ultraProgress,
                    modifier = Modifier
                        .size(size)
                        .onGloballyPositioned {
                            buttonTopLeft = it.positionInRoot()
                            buttonRadius = it.size.width / 2f
                            buttonCenter = buttonTopLeft + Offset(buttonRadius, buttonRadius)
                        }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                pressed = true
                                pressStart = System.currentTimeMillis()
                                onBablo(buttonTopLeft + down.position)
                                waitForUpOrCancellation()
                                pressed = false
                            }
                        },
                )
                if (!pressed && game.ultraUses == 0 && game.totalClicks in 1..300) {
                    Text(
                        "зажми и держи — будет ультра ✊",
                        Modifier.align(Alignment.BottomCenter),
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 12.sp,
                    )
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BottomTab("🏭", "Бизнес", primary = true, Modifier.weight(1f)) { sheetTab = 0 }
                BottomTab("👆", "Кнопка", primary = true, Modifier.weight(1f)) { sheetTab = 1 }
                BottomTab("🧖", "Хаммам", primary = false, Modifier.weight(1f)) { sheetTab = 2 }
                BottomTab("🎲", "Слоты", primary = false, Modifier.weight(1f)) { sheetTab = 7 }
                BottomTab("⛏️", "Майнер", primary = false, Modifier.weight(1f)) { sheetTab = 8 }
                BottomTab("🎰", "Деп", primary = false, Modifier.weight(0.8f)) { sheetTab = 6 }
                BottomTab("⭐", "Ещё", primary = false, Modifier.weight(0.8f)) { sheetTab = 3 }
            }
            Spacer(Modifier.height(10.dp))
        }

        // Пузыри турбо-выбулькивателя
        bubbles.forEach { b ->
            key(b.id) {
                BubbleView(b, fx) {
                    bubbles.remove(b)
                    val gain = game.popBubble(b.golden)
                    val at = Offset(b.x, b.y(System.currentTimeMillis()))
                    fx.burst(at, if (b.golden) listOf("✨", "💰", "🫧") else listOf("💧", "🫧", "💦"), if (b.golden) 24 else 10, 0.8f)
                    fx.ring(at, if (b.golden) Color(0xFFFFD600) else Color(0xFF80D8FF), 160f, 0.35f, 8f)
                    fx.floatingText(
                        at,
                        (if (b.golden) "✨ " else "буль ") + "+${formatBablo(gain)}" +
                            if (game.bubbleStreak >= 3) "  x${game.bubbleStreak}" else "",
                        if (b.golden) Color(0xFFFFD600) else Color(0xFF80D8FF),
                        big = b.golden,
                    )
                    sound.play(Sfx.POP, rate = 0.9f + min(game.bubbleStreak, 30) / 30f)
                    buzz(b.golden)
                }
            }
        }

        // Золотой мешок
        game.golden?.let { bag ->
            GoldenBagView(bag, screenW, screenH) {
                val reward = game.catchGolden() ?: return@GoldenBagView
                val at = Offset(bag.xFrac * screenW, bag.yFrac * screenH)
                fx.burst(at, listOf("✨", "💰", "🌟", "🪙"), 40, 1.4f)
                fx.confetti(at, 50)
                fx.ring(at, Color(0xFFFFD600), screenW * 0.8f, 0.8f, 24f)
                fx.floatingText(at, reward.text, Color(0xFFFFD600), big = true)
                fx.kick(20f, 0.7f, Color(0xFFFFD600))
                sound.play(Sfx.GOLDEN)
                buzz(true)
            }
        }

        // Слой эффектов поверх всего
        Canvas(Modifier.fillMaxSize()) {
            val f = fx.frame
            fx.draw(this)
            if (fx.flash > 0f) drawRect(fx.flashColor.copy(alpha = fx.flash * 0.3f))
            if (game.fever) {
                // радужная рамка лихорадки
                val w = 14f + 10f * sin(f * 0.3f)
                drawRect(
                    Brush.sweepGradient(RAINBOW, center),
                    style = Stroke(width = w * 2f),
                )
            }
        }

        if (winterEnabled && showSnow) WinterSnow(Modifier.matchParentSize())

        // 📞 Входящий звонок от бабла
        game.call?.takeIf { foreground }?.let { c ->
            IncomingCall(
                c,
                sound,
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 80.dp),
                onAnswer = {
                    val r = game.answerCall() ?: return@IncomingCall
                    callLine = r.line
                    fx.burst(buttonCenter, listOf("📞", "☎️", "💸", "💰", "🤝"), 40, 1.4f)
                    fx.ring(buttonCenter, Color(0xFF69F0AE), screenW, 0.8f, 24f)
                    fx.floatingText(buttonCenter, "📞 АЛО! +${formatBablo(r.amount)}", Color(0xFF69F0AE), big = true)
                    fx.kick(20f, 0.7f, Color(0xFF69F0AE))
                    sound.play(Sfx.GOLDEN)
                    buzz(true)
                },
                onDecline = {
                    game.declineCall()
                    sound.play(Sfx.DENIED, volume = 0.4f)
                },
            )
        }

        AchievementBanner(game, sound, Modifier.align(Alignment.TopCenter))
    }

    update?.let { UpdateDialog(it) { update = null } }

    callLine?.let { line ->
        AlertDialog(
            onDismissRequest = { callLine = null },
            icon = { Text("📞", fontSize = 36.sp) },
            title = { Text("Ало?") },
            text = { Text(line) },
            confirmButton = { Button(onClick = { callLine = null }) { Text("Понял, брат 🤝") } },
        )
    }

    if (sheetTab >= 0) {
        BabloSheet(
            game = game,
            initialTab = sheetTab,
            onDismiss = { sheetTab = -1 },
            onBuy = {
                fx.confetti(buttonCenter, 30)
                fx.ring(buttonCenter, palette.main, buttonRadius * 1.6f, 0.5f, 16f)
                sound.play(Sfx.BUY)
                buzz(false)
            },
            onHammamUp = {
                fx.burst(buttonCenter, listOf("🧖", "♨️", "🫧", "💨"), 40, 1.2f)
                fx.kick(15f, 0.8f, Color(0xFFFFCC80))
                sound.play(Sfx.HAMMAM)
                buzz(true)
            },
            onDenied = {
                sound.play(Sfx.DENIED, volume = 0.6f)
                buzz(true)
            },
            onDep = { r ->
                val gain = game.depReward(r.result, r.bet, r.win)
                val jackpot = r.result == "jackpot"
                fx.burst(buttonCenter, listOf("🎰", "🪙", "💸", "6️⃣", "7️⃣"), if (jackpot) 100 else 40, if (jackpot) 2f else 1.3f)
                if (jackpot) fx.confetti(buttonCenter, 120)
                fx.floatingText(buttonCenter, (if (jackpot) "🤑 ДЖЕКПОТ! " else "🎰 ДЕП ") + "+${formatBablo(gain)}", Color(0xFFFFD600), big = true)
                fx.kick(if (jackpot) 50f else 20f, 0.8f, Color(0xFFFFD600))
                sound.play(if (jackpot) Sfx.ULTRA else Sfx.DEP)
                buzz(jackpot)
            },
            onSlotSpin = { sound.play(Sfx.DEP) },
            onSlotResult = { r ->
                if (r.big) {
                    fx.burst(buttonCenter, r.reels + listOf("💸", "💰"), 70, 1.8f)
                    fx.confetti(buttonCenter, 100)
                    fx.ring(buttonCenter, Color(0xFFFFD600), screenW * 1.2f, 0.9f, 30f)
                    fx.kick(40f, 0.9f, Color(0xFFFFD600))
                    sound.play(Sfx.ULTRA)
                    buzz(true)
                } else if (r.win > 0) {
                    fx.burst(buttonCenter, r.reels, 16, 1f)
                    sound.play(Sfx.COIN)
                } else {
                    sound.play(Sfx.DENIED, volume = 0.5f)
                }
                fx.floatingText(buttonCenter, r.title, if (r.win >= r.bet) Color(0xFFFFD600) else Color(0xFFFF8A80), big = r.big)
            },
            onCpuUpgrade = {
                fx.burst(buttonCenter, listOf("⛏️", "🖥️", "💾", "⚡"), 40, 1.3f)
                fx.ring(buttonCenter, Color(0xFF80D8FF), screenW, 0.8f, 24f)
                sound.play(Sfx.BUY)
                buzz(true)
            },
            onPi = { b ->
                fx.floatingText(buttonCenter, "🥧 ${b.digit}  +${formatBablo(b.amount)}", if (b.sixSeven) Color(0xFFFFD600) else Color(0xFF80D8FF), big = b.sixSeven)
                if (b.sixSeven) {
                    fx.burst(buttonCenter, listOf("6️⃣", "7️⃣", "🥧"), 67, 1.8f)
                    sound.play(Sfx.SIX_SEVEN)
                } else {
                    sound.play(Sfx.COIN, rate = 0.8f + b.digit / 9f)
                }
            },
            onArcade = { mode ->
                sheetTab = -1
                arcade = mode
            },
        )
    }

    arcade?.let { mode -> ArcadeDialog(mode, game) { arcade = null } }

    if (showWithdraw) {
        WithdrawDialog(
            game = game,
            onDismiss = { showWithdraw = false },
            onWithdraw = {
                val gained = game.withdraw()
                showWithdraw = false
                if (gained > 0) {
                    fx.confetti(Offset(screenW / 2, screenH), 150)
                    fx.burst(buttonCenter, listOf("💳", "🏦", "💸", "💰", "6️⃣", "7️⃣"), 80, 2f)
                    fx.ring(buttonCenter, Color.White, screenW * 1.5f, 1.2f, 50f)
                    fx.floatingText(buttonCenter, "+$gained ЖЕТОНОВ 67", Color(0xFFFFD600), big = true)
                    fx.kick(60f, 1f, Color(0xFFFFD600))
                    sound.play(Sfx.WITHDRAW)
                    buzz(true)
                }
            },
            onDenied = { sound.play(Sfx.DENIED, volume = 0.6f) },
        )
    }

    game.offlineGain?.let { gain ->
        AlertDialog(
            onDismissRequest = { game.offlineGain = null },
            icon = { Text("😴", fontSize = 36.sp) },
            title = { Text("Пока тебя не было…") },
            text = {
                Text(
                    "Генераторы натыкали +${formatBablo(gain)} бабла " +
                        "(${(game.offlineRate * 100).toInt()}% от обычного дохода, максимум 8 часов).",
                )
            },
            confirmButton = {
                Button(onClick = {
                    game.offlineGain = null
                    fx.burst(buttonCenter, MONEY_EMOJI, 30, 1.3f)
                    sound.play(Sfx.BUY)
                }) { Text("Забрать 💰") }
            },
        )
    }

    // Сохраняем при уходе с экрана
    DisposableEffect(Unit) { onDispose { game.save() } }
}

@Composable
private fun GoldenBagView(bag: GoldenBag, screenW: Float, screenH: Float, onCatch: () -> Unit) {
    val inf = rememberInfiniteTransition(label = "bag")
    val bob by inf.animateFloat(-14f, 14f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "bob")
    val spin by inf.animateFloat(-15f, 15f, infiniteRepeatable(tween(450), RepeatMode.Reverse), label = "spin")
    val glow by inf.animateFloat(0.4f, 1f, infiniteRepeatable(tween(300), RepeatMode.Reverse), label = "glow")
    Box(
        Modifier
            .offset { IntOffset((bag.xFrac * screenW).roundToInt() - 90, (bag.yFrac * screenH + bob).roundToInt() - 90) }
            .size(64.dp)
            .graphicsLayer { rotationZ = spin }
            .drawBehind {
                drawCircle(
                    Brush.radialGradient(listOf(Color(0xFFFFD600).copy(alpha = glow), Color.Transparent)),
                    radius = size.minDimension * 0.8f,
                )
            }
            .clip(CircleShape)
            .clickable(onClick = onCatch),
        contentAlignment = Alignment.Center,
    ) {
        Text("💰", fontSize = 42.sp)
    }
}

@Composable
private fun IncomingCall(call: PhoneCall, sound: SoundEngine, modifier: Modifier, onAnswer: () -> Unit, onDecline: () -> Unit) {
    val inf = rememberInfiniteTransition(label = "call")
    val shake by inf.animateFloat(-12f, 12f, infiniteRepeatable(tween(70), RepeatMode.Reverse), label = "shake")
    LaunchedEffect(call) {
        while (true) {
            sound.play(Sfx.RING, volume = 0.6f)
            kotlinx.coroutines.delay(1_300)
        }
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFF1B1B1B),
        border = BorderStroke(2.dp, Color(0xFF69F0AE)),
        shadowElevation = 16.dp,
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("📞", fontSize = 32.sp, modifier = Modifier.graphicsLayer { rotationZ = shake })
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Входящий звонок", fontSize = 12.sp, color = Color.White.copy(alpha = 0.6f))
                Text(call.caller, fontWeight = FontWeight.Black, color = Color.White)
            }
            TextButton(onClick = onDecline) { Text("❌", fontSize = 20.sp) }
            Button(onClick = onAnswer, shape = RoundedCornerShape(16.dp)) { Text("Ало ✅", fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun AchievementBanner(game: BabloGame, sound: SoundEngine, modifier: Modifier) {
    val current = game.pendingAchievements.firstOrNull()
    var shown by remember { mutableStateOf<Achievement?>(null) }
    LaunchedEffect(current) {
        if (current != null) {
            shown = current
            sound.play(Sfx.ACHIEVEMENT)
            kotlinx.coroutines.delay(2600)
            game.pendingAchievements.remove(current)
        }
    }
    AnimatedVisibility(
        visible = current != null,
        modifier = modifier
            .statusBarsPadding()
            .padding(top = 8.dp, start = 16.dp, end = 16.dp),
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
    ) {
        val a = shown ?: return@AnimatedVisibility
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF212121),
            border = BorderStroke(2.dp, Color(0xFFFFD600)),
            shadowElevation = 12.dp,
        ) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(a.emoji, fontSize = 30.sp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("🏆 Достижение!", color = Color(0xFFFFD600), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(a.title, color = Color.White, fontWeight = FontWeight.Black)
                    Text(a.description, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun StatsPanel(game: BabloGame, onWithdraw: () -> Unit) {
    ElevatedCard(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = Color.Black.copy(alpha = 0.35f)),
    ) {
        val tint = MaterialTheme.colorScheme.primary
        Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(tint.copy(alpha = 0.13f), Color(0xD90C1221))))
            .border(1.dp, tint.copy(alpha = 0.26f), RoundedCornerShape(28.dp))) {
            Row(Modifier.align(Alignment.TopEnd)) {
                TextButton(onClick = { game.soundOn = !game.soundOn }) {
                    Text(if (game.soundOn) "🔊" else "🔇", fontSize = 18.sp)
                }
                TextButton(onClick = { game.vibrationOn = !game.vibrationOn }) {
                    Text(if (game.vibrationOn) "📳" else "📴", fontSize = 18.sp)
                }
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    when {
                        game.fever -> "⚡ ULTRA 6-7 ⚡ ${formatTime(game.feverLeftMs)}"
                        game.mode67 -> "УЛЬТИМАТИВНОЕ БАБЛО · 67"
                        else -> "УЛЬТИМАТИВНОЕ БАБЛО"
                    },
                    modifier = Modifier.fillMaxWidth().padding(end = 94.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    letterSpacing = 1.sp,
                )
                Text(
                    "💰 " + formatBablo(game.money),
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.primary,
                    style = TextStyle(shadow = Shadow(MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), blurRadius = 24f)),
                    maxLines = 1,
                )
                Text(
                    "за тык ${formatBablo(game.perClick)} · в сек ${formatBablo(game.perSecond)} · x${formatBablo(game.multiplier)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (game.tokens > 0) {
                        Text("🎟️ ${game.tokens} жетонов 67 ", fontSize = 12.sp, color = Color(0xFFFFD600))
                    }
                    if (game.ultraBablo) Text("👑 x5 ", fontSize = 12.sp, color = Color(0xFFFFD600), fontWeight = FontWeight.Bold)
                    if (game.frenzy) Text("🤪 БЕЗУМИЕ x7 ", fontSize = 12.sp, color = Color(0xFFFFD600), fontWeight = FontWeight.Bold)
                    if (game.combo > 1) {
                        Text(
                            "🔥 x${game.combo} (+${(game.comboBonus * 100).toInt()}%)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFF9100),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "💳 Вывод от 68 квинтиллиардов",
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.7f),
                        )
                        LinearProgressIndicator(
                            progress = { game.withdrawProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = onWithdraw,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.height(34.dp),
                    ) {
                        Text(if (game.canWithdraw) "ВЫВЕСТИ" else "Вывод", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ModesRow(
    game: BabloGame,
    onToggle: (List<String>, Color) -> Unit,
    onDenied: () -> Unit,
    onHint: (String) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val m67Status = when {
            game.mode67 -> "⏳ ${formatTime(game.mode67LeftMs)}"
            game.mode67ReadyInMs == 0L -> "ГОТОВ!"
            else -> "через ${formatTime(game.mode67ReadyInMs)}"
        }
        ModeCard(
            emoji = "6️⃣7️⃣", title = "Режим 67", status = m67Status,
            active = game.mode67, ready = !game.mode67 && game.mode67ReadyInMs == 0L,
            progress = when {
                game.mode67 -> game.mode67LeftMs / game.mode67DurationMs.toFloat()
                else -> 1f - game.mode67ReadyInMs / game.mode67CooldownMs.toFloat()
            },
            modifier = Modifier.weight(1f),
        ) {
            if (game.activate67()) onToggle(listOf("6️⃣", "7️⃣"), Color(0xFFB388FF)) else onDenied()
        }
        ModeCard(
            emoji = if (game.ultraSuper) "🌈" else "👑",
            title = if (game.ultraSuper) "УЛЬТРА СУПЕР" else "Ультра-бабло",
            status = when {
                game.ultraSuper -> "x25 ⏳ ${formatTime(game.superLeftMs)}"
                game.ultraBablo -> "x5 ⏳ ${formatTime(game.ultraLeftMs)}"
                game.ultraReadyInMs > 0 -> "через ${formatTime(game.ultraReadyInMs)}"
                else -> "✊ держи кнопку"
            },
            active = game.ultraBablo, ready = false,
            progress = when {
                game.ultraSuper -> game.superLeftMs / BabloGame.SUPER_DURATION.toFloat()
                game.ultraBablo -> game.ultraLeftMs / BabloGame.ULTRA_DURATION.toFloat()
                game.ultraReadyInMs > 0 -> 1f - game.ultraReadyInMs / BabloGame.ULTRA_COOLDOWN.toFloat()
                else -> 1f
            },
            modifier = Modifier.weight(1f),
        ) {
            onHint(
                if (game.ultraBablo) "Держи БАБЛО ещё ${formatTime(game.superHoldMs)} — будет УЛЬТРА СУПЕР 🌈"
                else "Ультра-бабло не включается кнопкой. Держи БАБЛО ${formatTime(game.ultraHoldMs)} ✊",
            )
        }
        val turboStatus = when {
            game.turbo -> "⏳ ${formatTime(game.turboLeftMs)}"
            game.turboReadyInMs == 0L -> "ГОТОВ!"
            else -> "через ${formatTime(game.turboReadyInMs)}"
        }
        ModeCard(
            emoji = "🫧", title = "Турбо-выбулькиватель", status = turboStatus,
            active = game.turbo, ready = !game.turbo && game.turboReadyInMs == 0L,
            progress = when {
                game.turbo -> game.turboLeftMs / game.turboDurationMs.toFloat()
                else -> 1f - game.turboReadyInMs / game.turboCooldownMs.toFloat()
            },
            modifier = Modifier.weight(1f),
        ) {
            if (game.activateTurbo()) {
                onToggle(listOf("🫧", "💧"), Color(0xFF40C4FF))
                onHint("Лови пузыри! 🫧 Каждый — бабло, серия — больше")
            } else {
                onDenied()
            }
        }
    }
}

@Composable
private fun CosmicModesRow(game: BabloGame, onActivate: (CosmicMode) -> Unit) {
    val current = game.cosmicMode
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (mode in CosmicMode.entries) {
            val active = mode == current
            val cooldown = game.cosmicReadyInMs(mode)
            FilledTonalButton(
                onClick = { onActivate(mode) },
                enabled = current == null && cooldown == 0L,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                colors = if (active) ButtonDefaults.filledTonalButtonColors(
                    disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                    disabledContentColor = Color.White,
                ) else ButtonDefaults.filledTonalButtonColors(),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (mode == CosmicMode.FOUR_D && !active) "Режим 4D" else mode.title,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    Text(
                        when {
                            active -> "×${mode.boost} · ${formatTime(game.cosmicLeftMs)}"
                            cooldown > 0L -> "через ${formatTime(cooldown)}"
                            else -> "×${mode.boost} · ${formatTime(mode.durationMs)}"
                        },
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeCard(
    emoji: String,
    title: String,
    status: String,
    active: Boolean,
    ready: Boolean,
    progress: Float,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val inf = rememberInfiniteTransition(label = "mode")
    val blink by inf.animateFloat(0.4f, 1f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "blink")
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.3f),
        ),
        border = when {
            active -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            ready -> BorderStroke(2.dp, MaterialTheme.colorScheme.secondary.copy(alpha = blink))
            else -> null
        },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(emoji, fontSize = 22.sp)
            Text(
                title,
                fontSize = 12.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                color = Color.White,
            )
            Text(
                status,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (ready) MaterialTheme.colorScheme.secondary else Color.White.copy(alpha = 0.7f),
                maxLines = 1,
            )
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
            )
        }
    }
}

@Composable
private fun UltimateButton(
    game: BabloGame,
    palette: Palette,
    pressed: Boolean,
    holdCharge: Float,
    ultraProgress: Float,
    modifier: Modifier,
) {
    val inf = rememberInfiniteTransition(label = "btn")
    val pulse by inf.animateFloat(
        1f, 1.05f,
        infiniteRepeatable(tween(if (game.turbo || game.fever) 160 else 700), RepeatMode.Reverse),
        label = "pulse",
    )
    val ringAngle by inf.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(if (game.ultraBablo || game.fever) 800 else 3000, easing = LinearEasing)),
        label = "ring",
    )
    val hue by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(2000, easing = LinearEasing)), label = "hue")
    // «Six-seven» покачивание
    val wobble by inf.animateFloat(-6.7f, 6.7f, infiniteRepeatable(tween(167), RepeatMode.Reverse), label = "wobble")
    val pressScale by animateFloatAsState(
        if (pressed) 0.86f else 1f,
        spring(dampingRatio = 0.3f, stiffness = 700f),
        label = "press",
    )

    val core = when {
        game.cosmicMode != null -> listOf(palette.main, palette.bgTop, palette.bgBottom)
        game.fever || game.ultraSuper -> listOf(Color.White, Color.hsv(hue, 1f, 1f), Color.hsv((hue + 120f) % 360f, 1f, 0.5f))
        game.skin == Skin.RAINBOW -> listOf(Color.White, Color.hsv(hue, 0.9f, 1f), Color.hsv((hue + 180f) % 360f, 0.9f, 0.5f))
        game.mode67 && game.skin == Skin.CLASSIC -> listOf(Color(0xFFFFE57F), Color(0xFFFFAB00), Color(0xFF6A1B9A))
        else -> game.skin.colors
    }
    val ring = if (game.ultraBablo || game.fever) RAINBOW else listOf(palette.main, palette.accent, Color.White, palette.main)
    val comboFrac = (game.combo % 67) / 67f

    Box(
        modifier.graphicsLayer {
            val s = pulse * pressScale * (1f + holdCharge * 0.08f)
            scaleX = s
            scaleY = s
            rotationZ = if (game.mode67 || game.fever) wobble else 0f
        },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            drawCircle(
                Brush.radialGradient(
                    listOf(palette.main.copy(alpha = 0.55f + holdCharge * 0.4f), Color.Transparent),
                    center = center,
                    radius = r * 1.3f,
                ),
                radius = r * 1.3f,
            )
            rotate(ringAngle) {
                drawCircle(Brush.sweepGradient(ring, center), radius = r * 0.97f, style = Stroke(width = r * 0.07f))
            }
            rotate(-ringAngle) {
                repeat(36) { tick ->
                    rotate(tick * 10f) {
                        drawLine(Color.White.copy(alpha = if (tick % 3 == 0) 0.84f else 0.35f),
                            center - Offset(0f, r * 0.88f), center - Offset(0f, r * 0.92f), r * 0.012f)
                    }
                }
            }
            // Шкала комбо до ULTRA 6-7
            if (comboFrac > 0f) {
                val rr = r * 1.08f
                drawArc(
                    Color(0xFFFF9100),
                    startAngle = -90f,
                    sweepAngle = 360f * comboFrac,
                    useCenter = false,
                    topLeft = Offset(center.x - rr, center.y - rr),
                    size = Size(rr * 2, rr * 2),
                    style = Stroke(width = r * 0.04f, cap = StrokeCap.Round),
                )
            }
            // До ультра-бабло / ультра супер бабло
            if (ultraProgress > 0f) {
                val rr = r * 1.24f
                drawArc(
                    if (game.ultraBablo) Brush.sweepGradient(RAINBOW, center) else Brush.sweepGradient(listOf(Color(0xFFFFD600), Color(0xFFFF6D00), Color(0xFFFFD600)), center),
                    startAngle = -90f,
                    sweepAngle = 360f * ultraProgress,
                    useCenter = false,
                    topLeft = Offset(center.x - rr, center.y - rr),
                    size = Size(rr * 2, rr * 2),
                    style = Stroke(width = r * 0.06f, cap = StrokeCap.Round),
                )
            }
            // Заряд зажатия
            if (holdCharge > 0f) {
                val rr = r * 1.15f
                drawArc(
                    Color(0xFF80D8FF),
                    startAngle = -90f,
                    sweepAngle = 360f * holdCharge,
                    useCenter = false,
                    topLeft = Offset(center.x - rr, center.y - rr),
                    size = Size(rr * 2, rr * 2),
                    style = Stroke(width = r * 0.05f, cap = StrokeCap.Round),
                )
            }
        }
        Box(
            Modifier
                .fillMaxSize(0.86f)
                .clip(CircleShape)
                .background(Brush.radialGradient(core))
                .border(4.dp, Color.White.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val shadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 6f), 12f)
                when {
                    game.cosmicMode == CosmicMode.FOUR_D -> {
                        Text("УЛЬТРА 4D", fontSize = 24.sp, fontWeight = FontWeight.Black, color = Color.White, style = TextStyle(shadow = shadow))
                        Text("БАБЛО", fontSize = 32.sp, fontWeight = FontWeight.Black, color = Color.White, style = TextStyle(shadow = shadow))
                    }
                    game.cosmicMode == CosmicMode.GALACTIC -> {
                        Text("🌌", fontSize = 34.sp)
                        Text("БАБЛО ×${CosmicMode.GALACTIC.boost}", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color.White, style = TextStyle(shadow = shadow))
                    }
                    game.ultraSuper -> {
                        Text("УЛЬТРА", fontSize = 26.sp, fontWeight = FontWeight.Black, color = Color.White, style = TextStyle(shadow = shadow))
                        Text("СУПЕР", fontSize = 40.sp, fontWeight = FontWeight.Black, color = Color.White, style = TextStyle(shadow = shadow))
                        Text("БАБЛО", fontSize = 26.sp, fontWeight = FontWeight.Black, color = Color.White, style = TextStyle(shadow = shadow))
                    }
                    game.fever -> {
                        Text("ULTRA", fontSize = 30.sp, fontWeight = FontWeight.Black, color = Color.White, style = TextStyle(shadow = shadow))
                        Text("6-7", fontSize = 76.sp, fontWeight = FontWeight.Black, color = Color.White, style = TextStyle(shadow = shadow))
                    }
                    game.mode67 -> {
                        Text("67", fontSize = 84.sp, fontWeight = FontWeight.Black, color = Color.White, style = TextStyle(shadow = shadow))
                        Text("БАБЛО", fontSize = 26.sp, fontWeight = FontWeight.Black, color = Color.White, style = TextStyle(shadow = shadow))
                    }
                    else -> {
                        Text(
                            "БАБЛО",
                            fontSize = 46.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            letterSpacing = 2.sp,
                            style = TextStyle(shadow = shadow),
                        )
                        Text(
                            when {
                                ultraProgress > 0f && game.ultraBablo -> "СУПЕР ${(ultraProgress * 100).toInt()}%"
                                ultraProgress > 0f -> "УЛЬТРА ${(ultraProgress * 100).toInt()}%"
                                holdCharge > 0f -> "ТУРБО ${(holdCharge * 100).toInt()}%"
                                game.ultraBablo -> "УЛЬТРА"
                                else -> "ЖМИ"
                            },
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.85f),
                            letterSpacing = 4.sp,
                        )
                    }
                }
            }
        }
        game.satellite?.let { item ->
            val orbit = rememberInfiniteTransition(label = "satellite")
            val angle by orbit.animateFloat(0f, 6.2831855f,
                infiniteRepeatable(tween(7400, easing = LinearEasing)), label = "orbit")
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val radius = constraints.maxWidth * 0.49f
                Text(item.icon, fontSize = 25.sp, modifier = Modifier.graphicsLayer {
                    translationX = cos(angle) * radius
                    translationY = sin(angle) * radius
                }.background(Color(0xFF111827), CircleShape).border(2.dp, item.tint, CircleShape).padding(5.dp))
            }
        }
    }
}

@Composable
private fun BottomTab(emoji: String, label: String, primary: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val content: @Composable () -> Unit = {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(emoji, fontSize = 18.sp)
            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
    val shape = RoundedCornerShape(18.dp)
    val pad = PaddingValues(horizontal = 2.dp, vertical = 4.dp)
    if (primary) {
        Button(onClick = onClick, modifier = modifier.height(58.dp), shape = shape, contentPadding = pad) { content() }
    } else {
        FilledTonalButton(onClick = onClick, modifier = modifier.height(58.dp), shape = shape, contentPadding = pad) { content() }
    }
}

@Composable
private fun Thermometer(game: BabloGame) {
    val t = game.temperature
    val frac = (t / game.maxTemperature).coerceIn(0f, 1f)
    val color = when {
        t >= 90f -> Color(0xFFFF1744)
        t >= 67f -> Color(0xFFFF6D00)
        else -> Color(0xFFFFB74D)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black.copy(alpha = 0.3f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("♨️ ${t.toInt()}°", fontWeight = FontWeight.Bold, color = color, fontSize = 13.sp, modifier = Modifier.width(64.dp))
        LinearProgressIndicator(
            progress = { frac },
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = color,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            "тык x${"%.2f".format(game.tempMult)}" + if (game.hammamHas(6) && t >= 90f) " · КИПИТ" else "",
            fontSize = 12.sp,
            color = Color.White.copy(alpha = 0.8f),
        )
    }
}

/** Пузырь турбо-выбулькивателя: летит вверх, его надо поймать пальцем. */
class TurboBubble(
    val id: Long,
    val x: Float,
    val startY: Float,
    val born: Long,
    val speed: Float,
    val golden: Boolean,
    val sizeDp: Float,
    val wobble: Float,
) {
    fun age(now: Long) = (now - born) / 1000f
    fun y(now: Long) = startY - speed * age(now)
    fun xAt(now: Long) = x + sin(age(now) * wobble) * 40f
}

private var bubbleId = 0L

@Composable
private fun BubbleView(b: TurboBubble, fx: Fx, onPop: () -> Unit) {
    val density = LocalDensity.current
    val sizePx = with(density) { b.sizeDp.dp.toPx() }
    Box(
        Modifier
            .offset {
                @Suppress("UNUSED_VARIABLE") val f = fx.frame
                val now = System.currentTimeMillis()
                IntOffset((b.xAt(now) - sizePx / 2).roundToInt(), (b.y(now) - sizePx / 2).roundToInt())
            }
            .size(b.sizeDp.dp)
            .clip(CircleShape)
            .drawBehind {
                drawCircle(
                    Brush.radialGradient(
                        if (b.golden) listOf(Color(0xFFFFF59D).copy(alpha = 0.9f), Color(0xFFFFD600).copy(alpha = 0.35f))
                        else listOf(Color.White.copy(alpha = 0.55f), Color(0xFF80D8FF).copy(alpha = 0.2f)),
                        center = Offset(size.width * 0.35f, size.height * 0.35f),
                        radius = size.minDimension * 0.8f,
                    )
                )
                drawCircle(
                    if (b.golden) Color(0xFFFFD600) else Color.White.copy(alpha = 0.8f),
                    style = Stroke(width = 3f),
                )
            }
            .pointerInput(b.id) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    onPop()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(if (b.golden) "💰" else "🫧", fontSize = (b.sizeDp * 0.4f).sp)
    }
}
