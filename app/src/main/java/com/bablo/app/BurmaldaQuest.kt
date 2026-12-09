package com.bablo.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import kotlin.random.Random

internal const val BURMALDA_QUEST_LENGTH = 67
private const val WORD = 0xFFFF

internal data class BurmaldaChallenge(
    val startA: Int,
    val startB: Int,
    val instructions: List<String>,
    val outputB: Boolean,
    val answer: Int,
    val jump: Int,
    val bird: Int,
) {
    companion object {
        fun forStage(stage: Int): BurmaldaChallenge {
            require(stage in 1..BURMALDA_QUEST_LENGTH)
            val rng = Random(67 + stage * 71_087)
            val startA = rng.nextInt(0x10000)
            val startB = rng.nextInt(0x10000)
            val program = mutableListOf<String>()
            var a = startA
            var b = startB
            repeat(3 + stage / 11) { index ->
                val value = rng.nextInt(1, 0x10000)
                val steps = rng.nextInt(1, 16)
                when (rng.nextInt(if (stage < 12) 3 else 6)) {
                    0 -> { program += "A ← A + ${hex(value)}"; a = (a + value) and WORD }
                    1 -> { program += "B ← B XOR ${hex(value)}"; b = b xor value }
                    2 -> { program += "A ← A XOR B"; a = a xor b }
                    3 -> {
                        program += "A ← ROL(A, $steps)"
                        a = ((a shl steps) or (a ushr (16 - steps))) and WORD
                    }
                    4 -> {
                        program += "B ← B × ${hex((value and 15) + 1)} + A"
                        b = (b * ((value and 15) + 1) + a) and WORD
                    }
                    else -> {
                        program += "Поменять A и B"
                        val old = a
                        a = b
                        b = old
                    }
                }
                if (stage == BURMALDA_QUEST_LENGTH && index == 4) {
                    program += "B ← B − A"
                    b = (b - a) and WORD
                }
            }
            val outputB = stage % 2 == 0 || stage == BURMALDA_QUEST_LENGTH
            val goals = when (stage) {
                17 -> 24 to 4
                34 -> 48 to 9
                51 -> 72 to 14
                BURMALDA_QUEST_LENGTH -> 100 to 20
                else -> 0 to 0
            }
            return BurmaldaChallenge(startA, startB, program, outputB, if (outputB) b else a, goals.first, goals.second)
        }
    }
}

private fun hex(value: Int): String = value.toString(16).padStart(4, '0').uppercase()

@Composable
internal fun BurmaldaQuestDialog(game: BabloGame, onDismiss: () -> Unit) {
    if (game.burmaldaHacked) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("БУРМАЛДА разблокирована") },
            text = { Text("Пройдено 67 уровней. Награда за каждый блок майнера удвоена.") },
            confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } },
        )
        return
    }

    val stage = game.burmaldaQuestSolved + 1
    val task = remember(stage) { BurmaldaChallenge.forStage(stage) }
    var code by remember(stage) { mutableStateOf("") }
    var wrong by remember(stage) { mutableStateOf(false) }
    val jump = game.arcadeBest(ArcadeGame.JUMP)
    val bird = game.arcadeBest(ArcadeGame.BIRD)
    val gateOpen = jump >= task.jump && bird >= task.bird
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("БУРМАЛДА‑67 · узел $stage") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LinearProgressIndicator(
                    progress = { game.burmaldaQuestSolved / BURMALDA_QUEST_LENGTH.toFloat() },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Рассчитай код доступа по журналу виртуальных регистров.")
                Text("A = ${hex(task.startA)}    B = ${hex(task.startB)}", fontFamily = FontFamily.Monospace)
                Text(task.instructions.joinToString("\n"), fontFamily = FontFamily.Monospace)
                Text(
                    "Числа в HEX. После каждой операции оставляй младшие 16 бит. ROL — циклический сдвиг влево.",
                    style = MaterialTheme.typography.bodySmall,
                )
                if (task.jump > 0) {
                    Text(
                        "Аркадный допуск\nJump $jump / ${task.jump} · Bird $bird / ${task.bird}",
                        color = if (gateOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                }
                OutlinedTextField(
                    value = code,
                    onValueChange = { input ->
                        code = input.uppercase().filter { it in '0'..'9' || it in 'A'..'F' }.take(4)
                        wrong = false
                    },
                    label = { Text("Регистр ${if (task.outputB) "B" else "A"} · 4 знака HEX") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    isError = wrong,
                    supportingText = if (wrong) { { Text("Код не совпал") } } else null,
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            Button(
                enabled = gateOpen && code.length == 4,
                onClick = { wrong = !game.solveBurmaldaStage(stage, code) },
            ) { Text("Проверить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Позже") } },
    )
}
